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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** 实验台里看到的一台设备 */
data class BleDev(
    val address: String,
    val name: String,
    val rssi: Int,
    val services: List<String> = emptyList(),
    val manufacturer: String = ""
)

/** 一个特征及其属性 */
data class CharInfo(
    val uuid: UUID,
    val service: UUID,
    val readable: Boolean,
    val writable: Boolean,
    val writableNoResp: Boolean,
    val notifiable: Boolean,
    val indicate: Boolean
) {
    val props: String
        get() = buildList {
            if (readable) add("R")
            if (writable) add("W")
            if (writableNoResp) add("Wn")
            if (notifiable) add("N")
            if (indicate) add("I")
        }.joinToString("/")
}

data class ServiceInfo(val uuid: UUID, val chars: List<CharInfo>)

/**
 * 蓝牙实验台内核：扫描 → 连接 → 枚举 GATT → 订阅 / 读 / 写任意特征，
 * 所有收发的原始字节按时间戳记进日志。用来在没有官方协议文档的情况下摸真机。
 */
@SuppressLint("MissingPermission")
class BleExplorer(private val ctx: Context) {

    private val main = Handler(Looper.getMainLooper())
    private val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    private val manager: BluetoothManager? =
        ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private var gatt: BluetoothGatt? = null
    private var scanning = false

    var onLog: ((String) -> Unit)? = null
    var onDevices: ((List<BleDev>) -> Unit)? = null
    var onServices: ((List<ServiceInfo>) -> Unit)? = null
    var onConnected: ((Boolean, String) -> Unit)? = null

    private val devices = LinkedHashMap<String, BleDev>()
    private val services = mutableListOf<ServiceInfo>()
    private var writeChunk = GattConfig.CHUNK

    val adapterEnabled: Boolean
        get() = manager?.adapter?.isEnabled == true

    fun log(msg: String) = main.post { onLog?.invoke("${ts.format(Date())}  $msg") }

    private fun hex(bytes: ByteArray?): String =
        if (bytes == null) "(null)" else bytes.joinToString(" ") { "%02X".format(it) }

    /** 按 AURA 帧格式把收到的字节翻译成人话，解析不出就返回空串 */
    private fun decode(bytes: ByteArray): String {
        val frames = AuraProtocol.parse(bytes)
        if (frames.isEmpty()) return ""
        return "   ← " + frames.joinToString(" | ") { f ->
            val extra = AuraProtocol.describe(f)
            if (extra.isEmpty()) f.name else "${f.name} ${extra}"
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val name = result.device.name ?: result.scanRecord?.deviceName ?: ""
            val rec = result.scanRecord
            val svc = rec?.serviceUuids?.map { it.uuid.toString() } ?: emptyList()
            val man = rec?.manufacturerSpecificData?.let { data ->
                (0 until data.size()).joinToString(", ") { i ->
                    val id = data.keyAt(i)
                    "%04X:%s".format(id, data.valueAt(i).joinToString("") { b -> "%02X".format(b) })
                }
            } ?: ""
            val d = BleDev(result.device.address, name.ifBlank { "(无名)" }, result.rssi, svc, man)
            devices[d.address] = d
            main.post { onDevices?.invoke(devices.values.toList()) }
        }

        override fun onScanFailed(errorCode: Int) {
            log("扫描失败 code=$errorCode")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {

        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    log("连接成功，开始发现服务（status=$status）")
                    g.discoverServices()
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    log("连接断开（status=$status）")
                    gatt = null
                    main.post { onConnected?.invoke(false, "已断开") }
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            services.clear()
            g.services.forEach { s ->
                val chars = s.characteristics.map { c ->
                    val p = c.properties
                    CharInfo(
                        uuid = c.uuid,
                        service = s.uuid,
                        readable = p and BluetoothGattCharacteristic.PROPERTY_READ != 0,
                        writable = p and BluetoothGattCharacteristic.PROPERTY_WRITE != 0,
                        writableNoResp = p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0,
                        notifiable = p and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0,
                        indicate = p and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
                    )
                }
                services.add(ServiceInfo(s.uuid, chars))
                log("服务 ${s.uuid}（${chars.size} 个特征）")
            }
            main.post {
                onServices?.invoke(services.toList())
                onConnected?.invoke(true, "已连接")
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            log("订阅完成 ${d.characteristic.uuid}（status=$status）")
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val v = c.value
            log("RX ${short(c.uuid)}  ${hex(v)}" + decode(v))
        }

        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) {
            log("RX ${short(c.uuid)}  ${hex(value)}" + decode(value))
        }

        @Deprecated("Deprecated in API 33")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            @Suppress("DEPRECATION")
            log("RD ${short(c.uuid)}  ${hex(c.value)}（status=$status）")
        }

        override fun onCharacteristicRead(
            g: BluetoothGatt,
            c: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            log("RD ${short(c.uuid)}  ${hex(value)}（status=$status）")
        }

        override fun onCharacteristicWrite(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) {
            log("TX 完成 ${short(c.uuid)}（status=$status）")
        }
    }

    private fun short(u: UUID): String {
        val s = u.toString()
        return if (s.startsWith("0000") && s.endsWith("-0000-1000-8000-00805f9b34fb")) s.substring(4, 8)
        else s.substring(0, 8) + "…"
    }

    fun startScan() {
        val adapter = manager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            log("蓝牙未开启")
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            log("设备不支持 BLE")
            return
        }
        devices.clear()
        onDevices?.invoke(emptyList())
        scanning = true
        log("开始扫描…")
        try {
            scanner.startScan(
                null,
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
                scanCallback
            )
        } catch (e: SecurityException) {
            scanning = false
            log("缺蓝牙权限：$e")
        } catch (e: Throwable) {
            scanning = false
            log("扫描异常：$e")
        }
    }

    fun stopScan() {
        if (!scanning) return
        scanning = false
        manager?.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
        log("停止扫描")
    }

    fun connect(address: String) {
        val device = manager?.adapter?.getRemoteDevice(address) ?: run {
            log("地址无效")
            return
        }
        stopScan()
        log("连接 $address → 请求 MTU 247")
        try {
            gatt = device.connectGatt(ctx, false, gattCallback, 2)
            gatt?.requestMtu(247)
        } catch (e: SecurityException) {
            log("缺蓝牙权限：$e")
        }
    }

    fun disconnect() {
        gatt?.disconnect()
        gatt?.close()
        gatt = null
        services.clear()
        onServices?.invoke(emptyList())
        log("主动断开")
    }

    fun subscribe(char: CharInfo) {
        val g = gatt ?: run { log("未连接"); return }
        val c = g.getService(char.service)?.getCharacteristic(char.uuid) ?: run {
            log("找不到特征")
            return
        }
        g.setCharacteristicNotification(c, true)
        val cccd = c.getDescriptor(UUID.fromString("00002902-0000-1000-8000-00805f9b34fb"))
            ?: run {
                log("该特征没有 CCCD，无法订阅")
                return
            }
        val value = if (char.indicate && !char.notifiable)
            BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeDescriptor(cccd, value)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = value
            @Suppress("DEPRECATION")
            g.writeDescriptor(cccd)
        }
        log("已请求订阅 ${short(char.uuid)}")
    }

    fun read(char: CharInfo) {
        val g = gatt ?: run { log("未连接"); return }
        val c = g.getService(char.service)?.getCharacteristic(char.uuid) ?: return
        g.readCharacteristic(c)
    }

    /** 支持 "01 02 FF" / "0102FF" 两种写法 */
    fun writeHex(char: CharInfo, text: String): Boolean {
        val bytes = parseHex(text) ?: return false
        val g = gatt ?: run { log("未连接"); return false }
        val c = g.getService(char.service)?.getCharacteristic(char.uuid) ?: run {
            log("找不到特征")
            return false
        }
        return writeChar(c, bytes)
    }

    /** 实验台试错用：按特征 UUID 写，不关心它挂在哪个 service 上 */
    fun writeTo(uuid: UUID, bytes: ByteArray): Boolean {
        val g = gatt ?: run { log("未连接"); return false }
        var target: BluetoothGattCharacteristic? = null
        for (s in g.services) {
            s.getCharacteristic(uuid)?.let { target = it }
        }
        val c = target ?: run {
            log("找不到特征 $uuid（先在 GATT 列表里确认它存在）")
            return false
        }
        return writeChar(c, bytes)
    }

    private fun parseHex(text: String): ByteArray? {
        val clean = text.replace("0x", "", ignoreCase = true).replace(" ", "").replace(",", "")
        if (clean.isEmpty() || clean.length % 2 != 0) {
            log("十六进制格式不对：$text")
            return null
        }
        return runCatching {
            ByteArray(clean.length / 2) { i ->
                clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrElse {
            log("十六进制格式不对：$text")
            null
        }
    }

    private fun writeChar(c: BluetoothGattCharacteristic, bytes: ByteArray): Boolean {
        val g = gatt ?: return false
        val props = c.properties
        val type = if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0)
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        else BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE

        log("TX ${short(c.uuid)}  ${hex(bytes)}" + txDecode(bytes))
        bytes.toList().chunked(writeChunk).forEach { chunk ->
            val arr = chunk.toByteArray()
            if (Build.VERSION.SDK_INT >= 33) {
                g.writeCharacteristic(c, arr, type)
            } else {
                @Suppress("DEPRECATION")
                c.writeType = type
                @Suppress("DEPRECATION")
                c.value = arr
                @Suppress("DEPRECATION")
                g.writeCharacteristic(c)
            }
        }
        return true
    }

    private fun txDecode(bytes: ByteArray): String {
        val frames = AuraProtocol.parse(bytes)
        if (frames.isEmpty()) return ""
        return "   → " + frames.joinToString(" | ") { it.name }
    }

    fun setChunk(size: Int) {
        writeChunk = size.coerceIn(1, 512)
    }
}
