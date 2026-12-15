package com.va1kyrie.myploomlite.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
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
import android.os.SystemClock
import com.va1kyrie.myploomlite.core.HeatProfile
import com.va1kyrie.myploomlite.core.s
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
    private val writeQueue: ArrayDeque<ByteArray> = ArrayDeque()
    private var writing = false
    private var writeWaitStartedAt: Long? = null
    private var writeDeadline: Runnable? = null

    private var notifyChar: BluetoothGattCharacteristic? = null
    private var writeChar: BluetoothGattCharacteristic? = null

    private var scanListener: ((FoundDevice) -> Unit)? = null
    private var scanError: ((String) -> Unit)? = null
    private var connectedResult: ((Boolean, String) -> Unit)? = null
    private var connectDeadline: Runnable? = null
    val isConnecting: Boolean get() = connectedResult != null
    private var batteryResult: ((Int?) -> Unit)? = null
    private var batteryDeadline: Runnable? = null

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!scanning) return
            val name = result.device.name ?: result.scanRecord?.deviceName ?: ""
            if (name.startsWith(GattConfig.NAME_PREFIX, ignoreCase = true)) {
                lastRssi = result.rssi
                scanListener?.invoke(
                    FoundDevice(result.device.address, name, result.rssi, name)
                )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            val onError = scanError ?: return
            scanning = false
            scanListener = null
            scanError = null
            onError(s("扫描失败，错误码 $errorCode", "Scan failed ($errorCode)"))
        }
    }

    private fun withCurrentGatt(g: BluetoothGatt, delayMs: Long = 0, action: () -> Unit) {
        main.postDelayed({
            if (gatt !== g) return@postDelayed
            try {
                action()
            } catch (_: SecurityException) {
                failConnection(s("请允许蓝牙连接权限", "Allow Bluetooth connections in system settings"))
            }
        }, delayMs)
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            withCurrentGatt(g) {
                if (newState == BluetoothProfile.STATE_DISCONNECTED || status != BluetoothGatt.GATT_SUCCESS) {
                    failConnection(s("蓝牙连接已断开（$status）", "Bluetooth disconnected ($status)"))
                } else if (newState == BluetoothProfile.STATE_CONNECTED && isConnecting) {
                    if (g.discoverServices()) {
                        waitForConnection(g, s("查找设备服务超时", "Service discovery timed out"), 10_000L)
                    } else {
                        failConnection(s("无法查找设备服务", "Could not start service discovery"))
                    }
                }
            }
        }

        override fun onMtuChanged(g: BluetoothGatt, newMtu: Int, status: Int) {
            withCurrentGatt(g) {
                if (status == BluetoothGatt.GATT_SUCCESS) mtu = newMtu
            }
        }

        override fun onReadRemoteRssi(g: BluetoothGatt, rssi: Int, status: Int) {
            withCurrentGatt(g) {
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    lastRssi = rssi
                    onLinkRssi?.invoke(rssi)
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            withCurrentGatt(g) {
                if (!isConnecting) return@withCurrentGatt
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    failConnection(s("查找设备服务失败（$status）", "Service discovery failed ($status)"))
                } else {
                    subscribeToDevice(g)
                }
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            withCurrentGatt(g) {
                if (!isConnecting || d.uuid != CLIENT_CONFIG || d.characteristic.uuid != notifyChar?.uuid) {
                    return@withCurrentGatt
                }
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    failConnection(s("无法订阅设备上报（$status）", "Device subscription failed ($status)"))
                } else {
                    finishConnection(g)
                }
            }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val value = c.value?.copyOf()
            withCurrentGatt(g) { handleIncoming(value) }
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            withCurrentGatt(g) { handleIncoming(value) }
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            @Suppress("DEPRECATION")
            val value = c.value?.copyOf()
            withCurrentGatt(g) { handleCharacteristicRead(c, value, status) }
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            withCurrentGatt(g) { handleCharacteristicRead(c, value, status) }
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            status: Int
        ) {
            withCurrentGatt(g) {
                if (!writing || c.uuid != writeChar?.uuid) return@withCurrentGatt
                clearWriteDeadline()
                writing = false
                if (status == BluetoothGatt.GATT_SUCCESS) {
                    if (writeQueue.isEmpty()) onWritesDrained?.invoke() else writeNext()
                } else {
                    failWrites()
                }
            }
        }
    }

    private fun handleCharacteristicRead(
        c: BluetoothGattCharacteristic, value: ByteArray?, status: Int
    ) {
        if (status != BluetoothGatt.GATT_SUCCESS || value == null || value.isEmpty()) return
        if (c.uuid == GattConfig.BATTERY_LEVEL) {
            reportBattery(value[0].toInt() and 0xFF)
        }
        gattLine("READ ${c.uuid} ($status) = ${value.joinToString(" ") { "%02X".format(it) }}")
        catchDeviceInfo(c.uuid, value)
    }

    private fun subscribeToDevice(g: BluetoothGatt) {
        val onlyService = GattConfig.service(context)
        val services = g.services.filter { onlyService == null || it.uuid == onlyService }
        val wantWrite = GattConfig.write(context)
        val wantNotify = GattConfig.notify(context)
        val tx = services.firstNotNullOfOrNull { it.getCharacteristic(wantWrite) }
        val rx = services.firstNotNullOfOrNull { it.getCharacteristic(wantNotify) }
        if (tx == null || rx == null ||
            tx.properties and (BluetoothGattCharacteristic.PROPERTY_WRITE or
                BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) == 0
        ) {
            failConnection(s("缺少 AURA 蓝牙通道，请确认设备型号", "AURA characteristics are missing. Check the device model."))
            return
        }

        val value = when {
            rx.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0 ->
                BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
            rx.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0 ->
                BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            else -> null
        }
        val descriptor = rx.getDescriptor(CLIENT_CONFIG)
        if (value == null || descriptor == null || !g.setCharacteristicNotification(rx, true)) {
            failConnection(s("无法订阅设备上报", "Could not subscribe to device updates"))
            return
        }
        writeChar = tx
        notifyChar = rx
        val started = if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(descriptor, value) == 0
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = value
            @Suppress("DEPRECATION")
            g.writeDescriptor(descriptor)
        }
        if (started) {
            waitForConnection(g, s("订阅设备上报超时", "Device subscription timed out"), 10_000L)
        } else {
            failConnection(s("无法订阅设备上报", "Could not subscribe to device updates"))
        }
    }

    private fun finishConnection(g: BluetoothGatt) {
        val onResult = connectedResult ?: return
        g.requestMtu(247)
        connectedResult = null
        clearConnectDeadline()
        readDeviceInfo(g)
        onResult(true, s("已连接", "Connected"))
        if (gatt === g) onLinkReady?.invoke()
    }

    private fun readDeviceInfo(g: BluetoothGatt) {
        val infoChars = listOf(
            "00002a24-0000-1000-8000-00805f9b34fb",
            "00002a29-0000-1000-8000-00805f9b34fb",
            "00002a28-0000-1000-8000-00805f9b34fb",
            "00002a25-0000-1000-8000-00805f9b34fb"
        )
        var delay = 400L
        for (uuid in infoChars) {
            val characteristic = g.services.firstNotNullOfOrNull {
                it.getCharacteristic(UUID.fromString(uuid))
            }
            if (characteristic != null && characteristic.properties and BluetoothGattCharacteristic.PROPERTY_READ != 0) {
                postForCurrentLink(delay) { g.readCharacteristic(characteristic) }
                delay += 250
            }
        }
    }

    fun postForCurrentLink(delayMs: Long, action: () -> Unit) {
        val g = gatt ?: return
        withCurrentGatt(g, delayMs) { if (!isConnecting) action() }
    }

    /** 设备上报的帧回调（AppCore 用它更新仪表盘状态） */
    var onFrame: ((AuraProtocol.Frame) -> Unit)? = null
    var onBatteryLevel: ((Int) -> Unit)? = null

    /** 链路 RSSI 回调（每次 readRemoteRssi 的结果） */
    var onLinkRssi: ((Int) -> Unit)? = null

    /** 通道就绪（订好上报特征）后回调一次：这里发官方那条握手 02 E3 00 */
    var onLinkReady: (() -> Unit)? = null

    var onLinkConnecting: (() -> Unit)? = null
    var onLinkStopped: ((String?) -> Unit)? = null
    var onWriteFailed: (() -> Unit)? = null
    var onWritesDrained: (() -> Unit)? = null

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
        for (f in frames) {
            if (f.cmd == AuraProtocol.Stm.BAT_LEVEL) {
                AuraProtocol.le16(f.data)?.let(::reportBattery)
            }
            onFrame?.invoke(f)
        }
    }

    private fun reportBattery(percent: Int) {
        if (percent !in 0..100) return
        if (batteryResult != null) finishBatteryRead(percent)
        else onBatteryLevel?.invoke(percent)
    }

    private fun finishBatteryRead(percent: Int?) {
        batteryDeadline?.let(main::removeCallbacks)
        batteryDeadline = null
        val result = batteryResult
        batteryResult = null
        result?.invoke(percent)
    }

    override fun startScan(onFound: (FoundDevice) -> Unit, onError: (String) -> Unit) {
        try {
            val adapter = manager?.adapter
            if (adapter == null || !adapter.isEnabled) {
                onError(s("蓝牙未开启", "Bluetooth is off"))
                return
            }
            val scanner = adapter.bluetoothLeScanner ?: run {
                onError(s("手机不支持低功耗蓝牙", "This phone does not support Bluetooth LE"))
                return
            }
            scanListener = onFound
            scanError = onError
            scanning = true
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                scanCallback
            )
        } catch (e: SecurityException) {
            scanning = false
            scanListener = null
            scanError = null
            onError(s("请允许蓝牙扫描权限", "Allow Bluetooth scanning in system settings"))
        }
    }

    override fun stopScan() {
        if (!scanning) return
        scanning = false
        scanListener = null
        scanError = null
        try {
            manager?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        } catch (_: SecurityException) {
            // Permission may have been revoked since the scan started.
        }
    }

    override fun connect(address: String, onResult: (Boolean, String) -> Unit) {
        stopScan()
        closeLink(null)
        connectedResult = onResult
        onLinkConnecting?.invoke()
        try {
            val adapter = manager?.adapter
            if (adapter == null || !adapter.isEnabled) {
                failConnection(s("蓝牙未开启", "Bluetooth is off"))
                return
            }
            if (!BluetoothAdapter.checkBluetoothAddress(address)) {
                failConnection(s("蓝牙地址无效，请重新配对", "Invalid Bluetooth address. Pair the device again."))
                return
            }
            val link = adapter.getRemoteDevice(address)
                .connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
            if (link == null) {
                failConnection(s("无法建立蓝牙连接", "Could not open a Bluetooth connection"))
                return
            }
            gatt = link
            waitForConnection(link, s("连接设备超时", "Connecting to the device timed out"), 15_000L)
        } catch (_: SecurityException) {
            failConnection(s("请允许蓝牙连接权限", "Allow Bluetooth connections in system settings"))
        }
    }

    override fun disconnect() {
        closeLink(null)
    }

    fun onAdapterOff() {
        val reason = s("蓝牙已关闭", "Bluetooth was turned off")
        val onScanError = scanError
        stopScan()
        onScanError?.invoke(reason)
        failConnection(reason)
    }

    private fun waitForConnection(g: BluetoothGatt, message: String, timeoutMs: Long) {
        clearConnectDeadline()
        val deadline = Runnable { if (gatt === g && isConnecting) failConnection(message) }
        connectDeadline = deadline
        main.postDelayed(deadline, timeoutMs)
    }

    private fun clearConnectDeadline() {
        connectDeadline?.let { main.removeCallbacks(it) }
        connectDeadline = null
    }

    private fun failConnection(reason: String) {
        val onResult = connectedResult
        closeLink(reason)
        onResult?.invoke(false, reason)
    }

    private fun closeLink(reason: String?) {
        val link = gatt
        if (link == null && !isConnecting) return
        gatt = null
        connectedResult = null
        clearConnectDeadline()
        clearWriteDeadline()
        main.removeCallbacksAndMessages(null)
        writeQueue.clear()
        writing = false
        writeWaitStartedAt = null
        notifyChar = null
        writeChar = null
        mtu = 23
        lastRssi = 0
        infoVals.clear()
        if (link != null) {
            try {
                link.disconnect()
            } catch (_: SecurityException) {
                // The permission can be revoked while a connection is active.
            }
            try {
                link.close()
            } catch (_: SecurityException) {
                // All local references have already been cleared.
            }
        }
        onLinkStopped?.invoke(reason)
        finishBatteryRead(null)
    }

    override fun readBattery(onResult: (Int?) -> Unit) {
        val g = gatt ?: run {
            onResult(null)
            return
        }
        finishBatteryRead(null)
        batteryResult = onResult
        val deadline = Runnable { finishBatteryRead(null) }
        batteryDeadline = deadline
        // AURA 没有标准电量服务，先试一次标准的（有就更快），再按候选帧请求设备上报
        val standardReadStarted = g.getService(GattConfig.BATTERY_SERVICE)
            ?.getCharacteristic(GattConfig.BATTERY_LEVEL)
            ?.let { g.readCharacteristic(it) } == true

        val candidates = listOf(
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x00)),
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL),
            AuraProtocol.encode(AuraProtocol.Apl.BAT_LEVEL, byteArrayOf(0x01))
        )
        val delayForStandardRead = if (standardReadStarted) 400L else 0L
        candidates.forEachIndexed { i, bytes ->
            main.postDelayed({
                if (gatt === g && batteryDeadline === deadline) sendRaw(bytes)
            }, delayForStandardRead + 200L * i)
        }
        main.postDelayed(deadline, delayForStandardRead + 1400)
    }

    override fun setProfile(profile: HeatProfile, onResult: (Boolean, String) -> Unit) {
        val ok = write(PloomProtocol.encode(PloomProtocol.Cmd.SET_PROFILE, byteArrayOf(profile.ordinal.toByte())))
        onResult(ok, if (ok) "命令已下发（帧格式仍待对齐真机）" else "写入失败")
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
        if (gatt == null || isConnecting || writeChar == null) return false
        val chunk = (mtu - 3).coerceIn(20, GattConfig.CHUNK)
        bytes.toList().chunked(chunk).forEach { writeQueue.addLast(it.toByteArray()) }
        if (!writing) writeNext()
        return true
    }

    private fun writeNext() {
        if (writing || writeDeadline != null) return
        val g = gatt ?: return
        val ch = writeChar ?: return
        val next = writeQueue.removeFirstOrNull() ?: return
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
            val now = SystemClock.elapsedRealtime()
            val startedAt = writeWaitStartedAt ?: now.also { writeWaitStartedAt = it }
            if (now - startedAt >= 1_000) {
                failWrites()
                return
            }
            writeQueue.addFirst(next)
            scheduleWriteDeadline(120) { writeNext() }
            return
        }
        writeWaitStartedAt = null
        writing = true
        scheduleWriteDeadline(2_000) {
            failWrites()
            failConnection(s("设备写入超时，连接已断开", "A device write timed out. The connection was closed."))
        }
    }

    private fun scheduleWriteDeadline(delayMs: Long, action: () -> Unit) {
        val deadline = Runnable {
            writeDeadline = null
            action()
        }
        writeDeadline = deadline
        main.postDelayed(deadline, delayMs)
    }

    private fun clearWriteDeadline() {
        writeDeadline?.let { main.removeCallbacks(it) }
        writeDeadline = null
    }

    private fun failWrites() {
        clearWriteDeadline()
        writeQueue.clear()
        writing = false
        writeWaitStartedAt = null
        onWriteFailed?.invoke()
    }

    private companion object {
        val CLIENT_CONFIG: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
