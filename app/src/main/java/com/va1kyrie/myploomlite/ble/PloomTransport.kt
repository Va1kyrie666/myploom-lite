package com.va1kyrie.myploomlite.ble

import com.va1kyrie.myploomlite.core.HeatProfile

/** 扫描到的设备 */
data class FoundDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val model: String = "Ploom X"
)

/**
 * 设备通道抽象。
 * 目前只有一个实现：RealBleTransport（真实 BLE GATT 客户端）。
 * 契约保留成接口，是为了以后要加「录制回放」之类的测试实现时不用改 UI。
 */
interface PloomTransport {

    fun startScan(onFound: (FoundDevice) -> Unit, onError: (String) -> Unit)
    fun stopScan()

    fun connect(address: String, onResult: (Boolean, String) -> Unit)
    fun disconnect()

    fun readBattery(onResult: (Int) -> Unit)

    fun setProfile(profile: HeatProfile, onResult: (Boolean, String) -> Unit)

    fun setLock(locked: Boolean, onResult: (Boolean, String) -> Unit)

    fun findDevice(onResult: (Int) -> Unit)

    /** 直接下发一帧（实验台/试错页用） */
    fun sendRaw(bytes: ByteArray): Boolean

    fun updateFirmware(
        version: String,
        onProgress: (Float) -> Unit,
        onResult: (Boolean, String) -> Unit
    )
}

/**
 * 帧格式（本工程自定义，用于把「配对 / 状态 / 固件」这些命令走真实字节通道）：
 *
 *   0x02 | LEN | CMD | DATA... | CRC8
 *
 * LEN = CMD + DATA + CRC 的字节数，CRC8 多项式 0x07。
 * 注意：这不是 Ploom 真机的私有协议格式；真机协议在 BLEModule 里被混淆，见 README。
 */
object PloomProtocol {

    const val START: Byte = 0x02

    object Cmd {
        const val GET_BATTERY = 0x10
        const val SET_PROFILE = 0x11
        const val SET_LOCK = 0x12
        const val FIND_DEVICE = 0x13
        const val FW_BEGIN = 0x20
        const val FW_DATA = 0x21
        const val FW_END = 0x22
        const val ACK = 0x7F
        const val NACK = 0x7E
    }

    data class Frame(val cmd: Int, val payload: ByteArray)

    fun encode(cmd: Int, payload: ByteArray = ByteArray(0)): ByteArray {
        val body = byteArrayOf(cmd.toByte()) + payload
        val len = body.size + 1
        return byteArrayOf(START, len.toByte()) + body + byteArrayOf(crc8(body))
    }

    fun decode(bytes: ByteArray): Frame? {
        if (bytes.size < 3 || bytes[0] != START) return null
        val len = bytes[1].toInt() and 0xFF
        if (bytes.size < 2 + len) return null
        val body = bytes.copyOfRange(2, 2 + len - 1)
        val crc = bytes[2 + len - 1]
        if (crc8(body) != crc) return null
        return Frame(body[0].toInt() and 0xFF, body.copyOfRange(1, body.size))
    }

    fun crc8(data: ByteArray): Byte {
        var crc = 0
        for (b in data) {
            crc = crc xor (b.toInt() and 0xFF)
            repeat(8) {
                crc = if (crc and 0x80 != 0) ((crc shl 1) xor 0x07) and 0xFF
                else (crc shl 1) and 0xFF
            }
        }
        return crc.toByte()
    }

    fun bytesToInt(bytes: ByteArray): Int {
        var v = 0
        for (b in bytes) v = (v shl 8) or (b.toInt() and 0xFF)
        return v
    }

    fun intToBytes(value: Int, size: Int = 2): ByteArray {
        val out = ByteArray(size)
        for (i in 0 until size) out[size - 1 - i] = ((value shr (8 * i)) and 0xFF).toByte()
        return out
    }
}
