package com.va1kyrie.myploomlite.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.va1kyrie.myploomlite.core.HeatProfile
import java.util.UUID

/**
 * 真实 BLE 客户端。
 *
 * 已按原 App 的实现对齐：
 *  - 不依赖固定服务 UUID，遍历所有 service 按特征 UUID 找目标（官方 C4433p.i0 就是这么干的）
 *  - 写入特征 `53654011-…`，上报特征 `53654012-…`，上报用 **INDICATE**（CCCD = ENABLE_INDICATION_VALUE）
 *  - 连接后请求 MTU 247，按 mtu-3 分片写
 *
 * 尚未对齐：命令帧内容（原 App 的帧由 JS 侧拼好后交给 native 写，帧格式见 README）。
 */
@SuppressLint("MissingPermission")
class RealBleTransport(private val context: Context) : PloomTransport {

    private val main = Handler(Looper.getMainLooper())
    private val manager: BluetoothManager? =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private var gatt: BluetoothGatt? = null
    private var scanning = false
    private var mtu = 23
    private var lastRssi = 0
    private var writeQueue: ArrayDeque<ByteArray> = ArrayDeque()
    private var writing = false

    private var notifyChar: BluetoothGattCharacteristic? = null
    private var writeChar: BluetoothGattCharacteristic? = null

    private var scanListener: ((FoundDevice) -> Unit)? = null
    private var scanError: ((String) -> Unit)? = null
    private var connectedResult: ((Boolean, String) -> Unit)? = null
    private var batteryResult: ((Int) -> Unit)? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.device.name ?: result.scanRecord?.deviceName ?: ""
            if (name.startsWith(GattConfig.NAME_PREFIX, ignoreCase = true)) {
                lastRssi = result.rssi
                scanListener?.invoke(
                    FoundDevice(result.device.address, name, result.rssi, name)
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            scanError?.invoke("扫描失败，错误码 $errorCode")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    gatt = null
                    notifyChar = null
                    writeChar = null
                    connectedResult?.invoke(false, "连接已断开")
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, newMtu: Int, status: Int) {
            mtu = newMtu
        }

        override fun onReadRemoteRssi(g: BluetoothGatt, rssi: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                lastRssi = rssi
                onLinkRssi?.invoke(rssi)
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val wantWrite = GattConfig.write(context)
            val wantNotify = GattConfig.notify(context)
            val onlyService = GattConfig.service(context)

            writeChar = null
            notifyChar = null
            for (s in g.services) {
                if (onlyService != null && s.uuid != onlyService) continue
                s.getCharacteristic(wantWrite)?.let { writeChar = it }
                s.getCharacteristic(wantNotify)?.let { notifyChar = it }
            }

            if (writeChar == null && notifyChar == null) {
                // 退一步：找标准电量服务，至少能读电量
                val batt = g.getService(GattConfig.BATTERY_SERVICE)
                    ?.getCharacteristic(GattConfig.BATTERY_LEVEL)
                connectedResult?.invoke(
                    batt != null,
                    if (batt != null) "已连接，但没找到命令/上报特征（只读得到标准电量）"
                    else "已连接，但没有匹配的特征：请到实验台确认 UUID"
                )
                return
            }

            notifyChar?.let { c ->
                g.setCharacteristicNotification(c, true)
                val cccd = c.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
                val value = if (c.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0)
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                cccd?.let { d ->
                    if (Build.VERSION.SDK_INT >= 33) {
                        g.writeDescriptor(d, value)
                    } else {
                        @Suppress("DEPRECATION")
                        d.value = value
                        @Suppress("DEPRECATION")
                        g.writeDescriptor(d)
                    }
                }
            }
            connectedResult?.invoke(
                true,
                "已连接（STX ${if (notifyChar != null) "就绪" else "缺失"} / " +
                    "写 ${if (writeChar != null) "就绪" else "缺失"}）"
            )
            // 官方 App 连上后的第一条就是 02 E3 00（REQ_INIT_COMM_SEQ），这里对齐
            main.postDelayed({ onLinkReady?.invoke() }, 450)

            // 顺手把标准设备信息读出来（型号/厂商/软件版本/序列号）
            val infoChars = listOf(
                "00002a24-0000-1000-8000-00805f9b34fb",
                "00002a29-0000-1000-8000-00805f9b34fb",
                "00002a28-0000-1000-8000-00805f9b34fb",
                "00002a25-0000-1000-8000-00805f9b34fb"
            )
            var d = 400L
            for (u in infoChars) {
                val c = g.services.firstNotNullOfOrNull { it.getCharacteristic(UUID.fromString(u)) }
                if (c != null && c.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
                    main.postDelayed({ runCatching { g.readCharacteristic(c) } }, d)
                    d += 250
                }
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            handleIncoming(c.value)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleIncoming(value)
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            if (c.uuid == GattConfig.BATTERY_LEVEL) {
                @Suppress("DEPRECATION")
                batteryResult?.invoke((c.value?.firstOrNull() ?: 0).toInt() and 0xFF)
            }
            @Suppress("DEPRECATION")
            val v = c.value
            if (v != null && v.isNotEmpty()) {
                gattLine("READ ${c.uuid} (${status}) = ${v.joinToString(" ") { "%02X".format(it) }}")
                catchDeviceInfo(c.uuid, v)
            }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            if (c.uuid == GattConfig.BATTERY_LEVEL) {
                batteryResult?.invoke((value.firstOrNull() ?: 0).toInt() and 0xFF)
            }
            if (value.isNotEmpty()) {
                gattLine("READ ${c.uuid} ($status) = ${value.joinToString(" ") { "%02X".format(it) }}")
                catchDeviceInfo(c.uuid, value)
            }
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            status: Int
        ) {
            writing = false
            writeNext()
        }
    }

    /** 设备上报的帧回调（AppCore 用它更新仪表盘状态） */
    var onFrame: ((AuraProtocol.Frame) -> Unit)? = null

    /** 链路 RSSI 回调（每次 readRemoteRssi 的结果） */
    var onLinkRssi: ((Int) -> Unit)? = null

    /** 通道就绪（订好上报特征）后回调一次：这里发官方那条握手 02 E3 00 */
    var onLinkReady: (() -> Unit)? = null

    /** 标准设备信息：型号 / 厂商 / 软件版本 / 序列号（0x2A24 / 0x2A29 / 0x2A28 / 0x2A25） */
    var onDeviceInfo: ((String, String, String, String) -> Unit)? = null

    /** GATT 勘探时的逐行输出（AppCore 转到流水里） */
    var onGattLine: ((String) -> Unit)? = null

    private fun gattLine(s: String) {
        onGattLine?.invoke(s)
    }

    /** 标准设备信息的四个特征值 */
    private val infoVals = HashMap<String, String>()

    private fun asciiOf(v: ByteArray): String =
        v.map { if (it in 32..126) it.toInt().toChar() else ' ' }.joinToString("").trim()

    private fun catchDeviceInfo(uuid: UUID, value: ByteArray) {
        val key = uuid.toString().lowercase()
        if (key !in setOf(
                "00002a24-0000-1000-8000-00805f9b34fb",
                "00002a29-0000-1000-8000-00805f9b34fb",
                "00002a28-0000-1000-8000-00805f9b34fb",
                "00002a25-0000-1000-8000-00805f9b34fb"
            )
        ) return
        infoVals[key] = asciiOf(value)
        if (infoVals.size >= 4) {
            onDeviceInfo?.invoke(
                infoVals["00002a24-0000-1000-8000-00805f9b34fb"] ?: "",
                infoVals["00002a29-0000-1000-8000-00805f9b34fb"] ?: "",
                infoVals["00002a28-0000-1000-8000-00805f9b34fb"] ?: "",
                infoVals["00002a25-0000-1000-8000-00805f9b34fb"] ?: ""
            )
        }
    }

    private fun propText(p: Int): String {        val out = ArrayList<String>(4)
        if (p and BluetoothGattCharacteristic.PROPERTY_READ != 0) out.add("R")
        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) out.add("W")
        if (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) out.add("Wn")
        if (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) out.add("N")
        if (p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) out.add("I")
        if (p and BluetoothGattCharacteristic.PROPERTY_BROADCAST != 0) out.add("B")
        return if (out.isEmpty()) "-" else out.joinToString(",")
    }

    /**
     * 把全部 service / characteristic 打出来：可读的全读一遍、可通知的全订阅。
     * 目的：找 0xFEF5 那 10 个从没被碰过的特征，看有没有隐藏通道或配置下发。
     */
    fun exploreServices() {
        val g = gatt ?: run {
            gattLine("勘探失败：没连上设备")
            return
        }
        gattLine("=== GATT 勘探开始 ===")
        var delay = 0L
        for (svc in g.services) {
            gattLine("SVC ${svc.uuid}")
            for (c in svc.characteristics) {
                gattLine("  CHR ${c.uuid}  [${propText(c.properties)}]")
                if (c.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
                    main.postDelayed({ runCatching { g.readCharacteristic(c) } }, delay)
                    delay += 300
                }
                if (c.properties and
                    (BluetoothGattCharacteristic.PROPERTY_NOTIFY or
                        BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                ) {
                    val indicate = c.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
                    main.postDelayed({
                        runCatching {
                            g.setCharacteristicNotification(c, true)
                            val cccd = c.getDescriptor(
                                UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
                            )
                            val v = if (indicate) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                            else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                            if (cccd != null) {
                                if (Build.VERSION.SDK_INT >= 33) {
                                    g.writeDescriptor(cccd, v)
                                } else {
                                    @Suppress("DEPRECATION")
                                    cccd.value = v
                                    @Suppress("DEPRECATION")
                                    g.writeDescriptor(cccd)
                                }
                            }
                        }
                    }, delay)
                    delay += 300
                }
            }
        }
        main.postDelayed({
            gattLine("=== 勘探结束：读数见上面的 READ 行 ===")
            gattLine("=== 现在请开合盖 / 插一次烟弹，盯后面有没有新帧 ===")
        }, delay + 300)
    }

    private var lastBatteryAt = 0L

    /** 直接下发一帧（已按 AURA 帧格式组好） */
    override fun sendRaw(bytes: ByteArray): Boolean {
        logTx(bytes)
        return write(bytes)
    }

    private fun logTx(bytes: ByteArray) {
        // 实验室看得到，正常流程静默
    }

    /** 设备上报：按 [LEN][CMD][DATA] 切帧，逐帧回调 */
    private fun handleIncoming(value: ByteArray?) {
        if (value == null || value.isEmpty()) return
        val frames = AuraProtocol.parse(value)
        if (frames.isEmpty()) {
            // 兼容早期自定义帧（避免旧数据把逻辑带崩）
            val legacy = PloomProtocol.decode(value)
            if (legacy != null && legacy.cmd == PloomProtocol.Cmd.ACK && legacy.payload.size == 2) {
                batteryResult?.invoke(PloomProtocol.bytesToInt(legacy.payload))
            }
            return
        }
        for (f in frames) {
            if (f.cmd == AuraProtocol.Stm.BAT_LEVEL) {
                val v = AuraProtocol.le16(f.data) ?: continue
                lastBatteryAt = System.currentTimeMillis()
                batteryResult?.invoke(v)
            }
            onFrame?.invoke(f)
        }
    }

    override fun startScan(onFound: (FoundDevice) -> Unit, onError: (String) -> Unit) {
        val adapter = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            onError("蓝牙未开启")
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            onError("设备不支持 BLE")
            return
        }
        scanListener = onFound
        scanError = onError
        scanning = true
        try {
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                scanCallback
            )
        } catch (e: SecurityException) {
            scanning = false
            onError("缺蓝牙权限：${e.message}")
        }
    }

    override fun stopScan() {
        if (!scanning) return
        scanning = false
        manager?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
    }

    override fun connect(address: String, onResult: (Boolean, String) -> Unit) {
        stopScan()
        connectedResult = onResult
        try {
            val device = manager?.adapter?.getRemoteDevice(address)
            if (device == null) {
                onResult(false, "地址无效")
                return
            }
            gatt = device.connectGatt(context, false, gattCallback, 2)
            gatt?.requestMtu(247)
        } catch (e: SecurityException) {
            onResult(false, "缺蓝牙权限：${e.message}")
        } catch (e: Throwable) {
            onResult(false, "连接失败：${e.message}")
        }
    }

    override fun disconnect() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        notifyChar = null
        writeChar = null
    }

    override fun readBattery(onResult: (Int) -> Unit) {
        batteryResult = onResult
        val g = gatt
        // AURA 没有标准电量服务，先试一次标准的（有就更快），再按候选帧请求设备上报
        g?.getService(GattConfig.BATTERY_SERVICE)
            ?.getCharacteristic(GattConfig.BATTERY_LEVEL)
            ?.let { g.readCharacteristic(it) }

        val before = lastBatteryAt
        val candidates = listOf(
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x00)),
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL),
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x01))
        )
        candidates.forEachIndexed { i, bytes ->
            main.postDelayed({ if (lastBatteryAt == before) sendRaw(bytes) }, 200L * i)
        }
        main.postDelayed({
            if (lastBatteryAt == before) onResult(0)
        }, 1400)
    }

    override fun setProfile(profile: HeatProfile, onResult: (Boolean, String) -> Unit) {
        val ok = write(PloomProtocol.encode(PloomProtocol.Cmd.SET_PROFILE, byteArrayOf(profile.ordinal.toByte())))
        onResult(ok, if (ok) "命令已下发（帧格式仍待对齐真机）" else "写入失败")
    }

    override fun setLock(locked: Boolean, onResult: (Boolean, String) -> Unit) {
        val ok = write(PloomProtocol.encode(PloomProtocol.Cmd.SET_LOCK, byteArrayOf(if (locked) 1 else 0)))
        onResult(ok, if (ok) "命令已下发" else "写入失败")
    }

    override fun findDevice(onResult: (Int) -> Unit) {
        val g = gatt ?: run {
            onResult(0)
            return
        }
        // 先试官方那条「找设备」命令的几种参数形态
        sendRssiCandidates()
        // 同时轮询链路 RSSI：真机即使不回应命令，走近也会变强
        g.readRemoteRssi()
        main.post { onResult(lastRssi) }
    }

    /** APL_RSSI_REQ(0xFD) 的三种候选写法，一次都发出去，哪种有回应用户自己看日志 */
    fun sendRssiCandidates() {
        sendRaw(AuraProtocol.encode(AuraProtocol.Apl.RSSI_REQ, byteArrayOf(0x00)))
        main.postDelayed({ sendRaw(AuraProtocol.encode(AuraProtocol.Apl.RSSI_REQ)) }, 250)
        main.postDelayed({ sendRaw(AuraProtocol.encode(AuraProtocol.Apl.RSSI_REQ, byteArrayOf(0x01))) }, 500)
    }

    /** 轮询链路 RSSI（找烟杆对话框用），返回取消函数 */
    fun startRssiPolling(intervalMs: Long = 500, times: Int = 40): () -> Unit {
        var count = 0
        var cancelled = false
        val runnable = object : Runnable {
            override fun run() {
                if (cancelled || count++ >= times) return
                gatt?.readRemoteRssi()
                main.postDelayed(this, intervalMs)
            }
        }
        main.post(runnable)
        return {
            cancelled = true
            main.removeCallbacks(runnable)
        }
    }

    override fun updateFirmware(
        version: String,
        onProgress: (Float) -> Unit,
        onResult: (Boolean, String) -> Unit
    ) {
        if (gatt == null) {
            onResult(false, "未连接")
            return
        }
        write(PloomProtocol.encode(PloomProtocol.Cmd.FW_BEGIN, version.toByteArray()))
        onProgress(0.1f)
        main.postDelayed({
            write(PloomProtocol.encode(PloomProtocol.Cmd.FW_END))
            onResult(false, "真实固件协议未还原，已中止（模拟模式可完整演示）")
        }, 900)
    }

    /**
     * 把一帧写到指定特征（不走主队列）。用于「写通道扫描」：
     * 0xFEF5 下有 4 个可写特征，也许配方写入走的是其中某一条而不是 53654011。
     */
    fun writeToChannel(uuidStr: String, data: ByteArray, onResult: (Boolean, String) -> Unit) {
        val g = gatt ?: run { onResult(false, "未连接"); return }
        val ch = g.services.firstNotNullOfOrNull {
            it.getCharacteristic(UUID.fromString(uuidStr))
        } ?: run { onResult(false, "特征不存在"); return }
        val ok = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(ch, data, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT) == 0
        } else {
            @Suppress("DEPRECATION")
            ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            ch.value = data
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
        onResult(ok, if (ok) "已写入" else "写入被拒（busy/属性不支持）")
    }

    /**
     * 真正的发送队列。
     *
     * 以前每次 write() 都 writeQueue.clear()：上一帧还在等 onCharacteristicWrite 时，
     * 下一帧进来直接把队列清了（或者因为 busy 直接失败）—— 这就是整条事务里
     * 一半帧「发送失败」的原因。现在改成先进先出、一次只发一帧、收到回调再发下一帧。
     */
    private fun write(bytes: ByteArray): Boolean {
        val g = gatt ?: return false
        if (writeChar == null) return false
        val chunk = (mtu - 3).coerceIn(20, GattConfig.CHUNK)
        bytes.toList().chunked(chunk).forEach { writeQueue.addLast(it.toByteArray()) }
        if (!writing) writeNext()
        return true
    }

    private fun writeNext(): Boolean {
        if (writing) return true
        val g = gatt ?: return false
        val ch = writeChar ?: return false
        val next = writeQueue.removeFirstOrNull() ?: return true
        val type = if (ch.properties and BluetoothGattCharacteristic.PROPERTY_WRITE != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        val ok = if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(ch, next, type) == 0
        } else {
            @Suppress("DEPRECATION")
            ch.writeType = type
            @Suppress("DEPRECATION")
            ch.value = next
            @Suppress("DEPRECATION")
            g.writeCharacteristic(ch)
        }
        if (!ok) {
            // 设备忙：把这一帧放回队首，稍后重试，避免整条事务缺帧
            writeQueue.addFirst(next)
            writing = false
            main.postDelayed({ writeNext() }, 120)
            return false
        }
        writing = true
        // 回调丢了也别卡死：600ms 后强制继续
        main.postDelayed({
            if (writing) {
                writing = false
                writeNext()
            }
        }, 600)
        return true
    }
}
