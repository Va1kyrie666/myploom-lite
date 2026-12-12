package com.va1kyrie.myploomlite.core

import android.content.Context
import com.va1kyrie.myploomlite.ble.AuraProtocol
import com.va1kyrie.myploomlite.ble.PloomTransport
import com.va1kyrie.myploomlite.ble.RealBleTransport

/** 进程级单例：状态 + 真实蓝牙通道 */
object AppCore {

    lateinit var ctx: Context
        private set

    val state = AppState()

    lateinit var transport: PloomTransport
        private set

    fun init(context: Context) {
        ctx = context.applicationContext
        state.load(ctx)
        val real = RealBleTransport(ctx)
        real.onFrame = ::handleFrame
        real.onLinkRssi = { r -> state.linkRssi = r }
        real.onLinkReady = {
            // 与官方一致：连上就握手（等通道稳一点再发，失败重试一次）
            state.stepAckCount = 0
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                val ok = sendFrame(AuraProtocol.encode(AuraProtocol.Apl.INIT_COMM_SEQ, byteArrayOf(0x00)))
                if (!ok) {
                    android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                        sendFrame(AuraProtocol.encode(AuraProtocol.Apl.INIT_COMM_SEQ, byteArrayOf(0x00)))
                    }, 800)
                }
            }, 900)
        }
        real.onGattLine = { line -> pushFrameLog("GATT  $line") }
        real.onDeviceInfo = { model, manu, sw, serial ->
            if (model.isNotBlank()) state.model = model
            if (manu.isNotBlank()) state.manufacturer = manu
            if (sw.isNotBlank()) state.swRevision = sw
            if (serial.isNotBlank()) state.serial = serial.uppercase()
            pushFrameLog("设备信息：型号 $model / 厂商 $manu / 软件 $sw")
        }
        transport = real
    }

    /** 找烟杆：发 RSSI 命令候选 + 轮询链路 RSSI，返回停止函数 */
    fun startFind(): () -> Unit {
        val real = transport as? RealBleTransport ?: return {}
        if (!state.connected) return {}
        state.finding = true
        real.findDevice { r -> if (r != 0) state.rssi = r }
        return real.startRssiPolling()
    }

    fun persist() = state.save(ctx)

    /** 手工下发一帧，并记进流水 */
    fun sendFrame(bytes: ByteArray): Boolean {
        val ok = transport.sendRaw(bytes)
        val frames = AuraProtocol.parse(bytes)
        val desc = if (frames.isEmpty()) bytes.joinToString(" ") { "%02X".format(it) }
        else frames.joinToString(" | ") { "${it.name} ${it.hex()}" }
        pushFrameLog("TX  $desc${if (ok) "" else "  （发送失败）"}")
        return ok
    }

    /**
     * 改写单个配方段，然后 A4 激活，再 A5 回读。
     * 用来验证「写真的生效了吗」——写回同样的值看不出来，必须改一个值再读。
     */
    fun writeSegment(index: Int, value: Int, onDone: () -> Unit = {}) {
        if (index !in 0..19) {
            pushFrameLog("段号必须是 0–19")
            onDone()
            return
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val lo = (value and 0xFF).toByte()
        val hi = ((value shr 8) and 0xFF).toByte()
        pushFrameLog("== 改写 S%02d = %d（%02X %02X）==".format(index, value, lo.toInt() and 0xFF, hi.toInt() and 0xFF))
        sendFrame(AuraProtocol.encode(AuraProtocol.Apl.SET_HEAT_PROF_S00 + index, byteArrayOf(lo, hi)))
        handler.postDelayed({
            pushFrameLog("== 激活 A4 00 ==")
            sendFrame(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_REQ, byteArrayOf(0x00)))
        }, 600)
        handler.postDelayed({
            pushFrameLog("== 回读 A5 00 ==")
            sendFrame(AuraProtocol.encode(AuraProtocol.Apl.MASTER_PROF_REQ, byteArrayOf(0x00)))
        }, 1400)
        handler.postDelayed({ onDone() }, 2600)
    }

    /**
     * 跑一组「候选写法」：每个候选 = 若干帧，候选之间留 gapMs。
     * 用来一次性试完所有可能的写格式，报告里按分隔符对齐看。
     */
    fun runCandidates(
        candidates: List<Pair<String, List<ByteArray>>>,
        gapMs: Long = 2200,
        onDone: () -> Unit = {}
    ) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        var delay = 0L
        candidates.forEachIndexed { ci, (label, frames) ->
            handler.postDelayed({
                pushFrameLog("======== 候选 ${ci + 1}：$label ========")
            }, delay)
            delay += 120
            frames.forEach { bytes ->
                handler.postDelayed({ sendFrame(bytes) }, delay)
                delay += 320
            }
            delay += gapMs
        }
        handler.postDelayed({ onDone() }, delay + 400)
    }

    /** 按顺序发一串帧，每帧间隔 gapMs（探测用） */
    fun probe(steps: List<Pair<String, ByteArray>>, gapMs: Long = 1500, onDone: () -> Unit = {}) {
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        steps.forEachIndexed { index, (label, bytes) ->
            handler.postDelayed({
                pushFrameLog("== 探测 $label ==")
                val ok = sendFrame(bytes)
                if (!ok) pushFrameLog("   （写失败：设备可能没连上）")
                if (index == steps.lastIndex) handler.postDelayed({ onDone() }, gapMs)
            }, gapMs * index)
        }
    }

    /** 把最近的收发流水拼成一段可复制的报告 */
    fun buildReport(): String {
        val s = state
        val heatInfo = if (s.heatStartedAt > 0) {
            val end = if (s.heatEndedAt > 0) s.heatEndedAt else System.currentTimeMillis()
            "加热：已抓到（约 ${(end - s.heatStartedAt) / 1000} 秒，最高步进 ${s.heatPeakStep}）"
        } else if (s.autoWatching) {
            "加热：还没开始（自动观测在等）"
        } else {
            "加热：本份报告未包含"
        }
        val head = buildString {
            appendLine("My Ploom Lite 探测报告 (${com.va1kyrie.myploomlite.BuildConfig.VERSION_NAME})")
            appendLine("设备：${s.deviceName} / ${s.model} / ${s.serial}")
            appendLine("连接：${if (s.connected) "已连接" else "未连接"}")
            appendLine("电量：${s.battery}%  状态：${s.deviceState}  步进：${s.heatStep}")
            appendLine("固件：${s.fwVersion}")
            appendLine(heatInfo)
            appendLine("自动观测：${s.autoStage.ifBlank { "未启动" }}")
            appendLine("---- 流水（新→旧，共 ${s.frameLog.size} 条）----")
        }
        return head + s.frameLog.joinToString("\n")
    }

    private fun pushFrameLog(line: String) {
        val stamp = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date())
        state.frameLog.add(0, "$stamp  $line")
        while (state.frameLog.size > 1200) state.frameLog.removeAt(state.frameLog.size - 1)
    }

    // ───────────────────────── 1.6.0 自动观测 ─────────────────────────

    private enum class AutoStage { IDLE, COLD, ARMED, HEATING, DONE }

    private var autoReadProfile = false
    private var autoStage = AutoStage.IDLE
    private val main = android.os.Handler(android.os.Looper.getMainLooper())

    /**
     * 一次点完：先冷机采样（A5 + GATT 勘探 + 参数全扫），然后挂起等加热。
     * 检测到加热自动再勘探一次，加热结束自动把整份报告复制到剪贴板。
     */
    fun startAutoWatch() {
        if (!state.connected) {
            pushFrameLog("自动观测取消：设备未连接")
            return
        }
        autoStage = AutoStage.COLD
        state.autoWatching = true
        state.autoCopied = false
        state.heatStartedAt = 0L
        state.heatEndedAt = 0L
        state.heatPeakStep = -1
        state.stepAckCount = 0
        state.autoStage = "冷机采样中…"
        pushFrameLog("======== 自动观测开始（冷机采样）========")

        probe(
            listOf("A5 00" to AuraProtocol.encode(AuraProtocol.Apl.MASTER_PROF_REQ, byteArrayOf(0x00))),
            gapMs = 2200
        ) {
            pushFrameLog("---- 冷机：GATT 全量勘探 ----")
            exploreGatt()
            main.postDelayed({
                pushFrameLog("---- 冷机：A2 / A6 参数全扫 ----")
                val steps = (0..7).map { i ->
                    "A2 %02X".format(i) to AuraProtocol.encode(
                        AuraProtocol.Apl.SET_PROF_NUM_REQ, byteArrayOf(i.toByte())
                    )
                } + (0..7).map { i ->
                    "A6 %02X".format(i) to AuraProtocol.encode(
                        AuraProtocol.Apl.SET_PROF_NUM_INIT, byteArrayOf(i.toByte())
                    )
                }
                probe(steps, gapMs = 1100) {
                    autoStage = AutoStage.ARMED
                    state.autoStage = "等待加热（现在插烟弹）"
                    pushFrameLog("======== 已就绪：插烟弹进入加热，我会自动抓 ========")
                }
            }, 26000)
        }
    }

    fun stopAutoWatch() {
        autoStage = AutoStage.IDLE
        state.autoWatching = false
        state.autoStage = "已停止"
    }

    private fun onHeatDetected() {
        if (autoStage != AutoStage.ARMED) return
        autoStage = AutoStage.HEATING
        state.heatStartedAt = System.currentTimeMillis()
        state.autoStage = "检测到加热，正在抓加热数据…"
        pushFrameLog("★ 检测到加热开始（自动）")
        main.postDelayed({
            pushFrameLog("---- 加热中：GATT 全量勘探 ----")
            exploreGatt()
        }, 2500)
    }

    private fun onHeatFinished() {
        if (autoStage != AutoStage.HEATING) return
        autoStage = AutoStage.DONE
        state.heatEndedAt = System.currentTimeMillis()
        state.autoStage = "加热结束，报告已生成"
        val seconds = (state.heatEndedAt - state.heatStartedAt) / 1000
        pushFrameLog("★ 检测到加热结束（自动），本次加热约 ${seconds} 秒，最高步进 ${state.heatPeakStep}")
        main.postDelayed({
            copyReportToClipboard()
            state.autoCopied = true
            state.autoStage = "报告已复制到剪贴板，直接粘给助手"
            pushFrameLog("======== 报告已复制到剪贴板（冷机 + 参数全扫 + 加热勘探 + 加热时间线）========")
            state.autoWatching = false
        }, 2500)
    }

    private fun copyReportToClipboard() {
        runCatching {
            val cm = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
                as? android.content.ClipboardManager
            cm?.setPrimaryClip(android.content.ClipData.newPlainText("Ploom 探测报告", buildReport()))
        }
    }

    /** 0x31 状态码：0 待机/合盖、1 开盖、2 插弹、4 加热 */
    private fun watchStatus(code: Int) {
        when {
            code == 4 -> {
                heatBegin()
                onHeatDetected()
            }
            code == 0 && autoStage == AutoStage.HEATING -> {
                heatEnd()
                onHeatFinished()
            }
            code == 0 -> heatEnd()
        }
    }

    /** 0xF0 步进：出现即视为加热中；走到 6 之后等状态归零收尾 */
    private fun watchStep(step: Int) {
        if (step >= 0) {
            heatStepMark(step)
            if (autoStage == AutoStage.ARMED) onHeatDetected()
        }
    }

    // ── 加热过程记录（只读，App 连着就一直记）──
    private var heatTraceStart = 0L

    private fun heatBegin() {
        if (state.heatRunning) return
        state.heatRunning = true
        heatTraceStart = System.currentTimeMillis()
        state.heatTrace = listOf("0.0s　开始")
        if (state.heatPeakStep < 0) state.heatPeakStep = 0
        pushFrameLog("★ 加热开始（记录中）")
    }

    private fun heatStepMark(step: Int) {
        if (!state.heatRunning) heatBegin()
        val t = (System.currentTimeMillis() - heatTraceStart) / 1000.0
        if (step > state.heatPeakStep) state.heatPeakStep = step
        val line = "%.1fs　步进 %d".format(t, step)
        if (state.heatTrace.lastOrNull() != line) {
            state.heatTrace = state.heatTrace + line
        }
    }

    private fun heatEnd() {
        if (!state.heatRunning) return
        state.heatRunning = false
        val sec = (System.currentTimeMillis() - heatTraceStart) / 1000.0
        state.lastHeatSummary = "上次加热 %.0f 秒 · 最高步进 %d · %d 段变化"
            .format(sec, state.heatPeakStep, (state.heatTrace.size - 1).coerceAtLeast(0))
        pushFrameLog("★ " + state.lastHeatSummary)
    }

    /** 0x30 状态块第 7 字节（index 6）是状态位：bit0 插弹 / bit1 预热 / bit2 吸烟 / bit3 充电 */
    private fun watchStatusBlock(data: ByteArray) {
        val bits = data.getOrNull(6)?.toInt()?.and(0xFF) ?: return
        val heating = bits and 0x06 != 0
        if (heating) onHeatDetected()
    }

    /**
     * 发官方「完整事务」：20 段正长帧 + OTHER_DAT01–10 + LEAFLET1/2 + P2P + A4 01。
     *
     * 值全部来自当前回读到的配方（电阻）+ 反解出的温度；其余未知字段用最保守的默认。
     * variant 0 = 全零保守；variant 1 = 时长3秒/抽吸1/leaflet1（更像真实配方）。
     */
    fun writeFullTransaction(variant: Int, onDone: () -> Unit = {}) {
        val src = state.profileValues
        if (src.size < 20) {
            // 没读过配方就先自动读一次，读不到就不硬发
            if (!autoReadProfile) {
                autoReadProfile = true
                pushFrameLog("完整事务：先自动读一次 A5…")
                sendFrame(AuraProtocol.encode(AuraProtocol.Apl.MASTER_PROF_REQ, byteArrayOf(0x00)))
                main.postDelayed({
                    autoReadProfile = false
                    writeFullTransaction(variant, onDone)
                }, 2800)
            } else {
                pushFrameLog("完整事务取消：读不到配方（设备没回 0x44/0x45/0x46）")
                onDone()
            }
            return
        }
        val temps = src.map { AuraProtocol.ProfileMath.temperatureOf(it, src) ?: 0 }
        val frames = if (variant == 0) {
            AuraProtocol.fullProfileTransaction(
                resistances = src, temperatures = temps,
                stepTimeSec = 0, puffThreshold = 0, vibeStart = 0, leaflet = 0
            )
        } else {
            AuraProtocol.fullProfileTransaction(
                resistances = src, temperatures = temps,
                stepTimeSec = 3, puffThreshold = 1, vibeStart = 0, leaflet = 1
            )
        }
        // 变体 2：先 A6 01（初始化）再发事务 —— 官方会话可能要先 INIT
        // 变体 3：FB 00 开 P2P → 事务 → FB 01 关 P2P —— 也许写入必须在 P2P 会话里
        val pre = when (variant) {
            2 -> listOf(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_NUM_INIT, byteArrayOf(0x01)))
            3 -> listOf(AuraProtocol.encode(AuraProtocol.Apl.P2P, byteArrayOf(0x00)))
            else -> emptyList()
        }
        val post = when (variant) {
            3 -> listOf(AuraProtocol.encode(AuraProtocol.Apl.P2P, byteArrayOf(0x01)))
            else -> emptyList()
        }
        val all = pre + frames + post
        pushFrameLog("======== 完整事务 v$variant：${all.size} 帧 ========")
        probe(all.mapIndexed { i, b -> "帧 ${i + 1}/${all.size}" to b }, gapMs = 380) {
            pushFrameLog("======== 事务发完，3 秒后回读 A5 ========")
            main.postDelayed({
                sendFrame(AuraProtocol.encode(AuraProtocol.Apl.MASTER_PROF_REQ, byteArrayOf(0x00)))
                onDone()
            }, 3000)
        }
    }

    /**
     * 写通道扫描：把同一帧 S19（0xBA）分别写到 0xFEF5 下 4 个可写特征 + 主写特征，
     * 看哪条通道会得到回帧。用来判断「配方写入是不是换了通道」。
     */
    fun scanWriteChannels() {
        val real = transport as? RealBleTransport
        if (real == null) {
            pushFrameLog("通道扫描取消：没有真实通道")
            return
        }
        if (!state.connected) {
            pushFrameLog("通道扫描取消：未连接")
            return
        }
        val r19 = state.profileValues.getOrNull(19) ?: 3509
        val frame = AuraProtocol.stepFrame(19, r19, 0, 0, 0, 0)
        val targets = listOf(
            "主写特征 53654011" to "53654011-a391-4a65-83fa-bc58084aca28",
            "fef5 / 457871e8" to "457871e8-d516-4ca1-9116-57d0b17b9cb2",
            "fef5 / 9d84b9a3" to "9d84b9a3-000c-49d8-9183-855b673fda31",
            "fef5 / 724249f0" to "724249f0-5ec3-4b5f-8804-42345af08651",
            "fef5 / 8082caa8" to "8082caa8-41a6-4021-91c6-56f9b954cc34"
        )
        pushFrameLog("======== 写通道扫描开始（帧 ${frame.size} 字节）========")
        var delay = 0L
        for ((label, uuid) in targets) {
            main.postDelayed({
                pushFrameLog("== 通道 $label ==")
                real.writeToChannel(uuid, frame) { ok, msg ->
                    pushFrameLog("   → $msg")
                }
            }, delay)
            delay += 1500
        }
        main.postDelayed({
            pushFrameLog("======== 扫描结束：看上面哪条有回帧 ========")
        }, delay + 500)
    }

    /**
     * 按 ploom-rs 的实现写入一个加热模式（38 帧）。
     * 需要先读到主配方（A5）当标定表；没读到会自动读一次。
     */
    private var profileRetry = 0

    fun writeMode(preset: com.va1kyrie.myploomlite.ble.PloomModeWriter.Preset, onDone: () -> Unit = {}) {
        val s = state
        if (s.modeWriting) return
        val masters = s.profileValues
        if (masters.size < 16) {
            if (profileRetry >= 2) {
                profileRetry = 0
                s.modeWriting = false
                pushFrameLog("切模式失败：读不到 A5 标定表（设备未连接或不在范围内）")
                onDone()
                return
            }
            profileRetry++
            s.modeWriting = true
            s.modeWriteTarget = preset.id
            s.modeWriteProgress = 0
            pushFrameLog("切模式：先读 A5 标定表（第 $profileRetry 次）…")
            sendFrame(AuraProtocol.encode(AuraProtocol.Apl.MASTER_PROF_REQ, byteArrayOf(0x00)))
            main.postDelayed({ s.modeWriting = false; writeMode(preset, onDone) }, 2600)
            return
        }
        profileRetry = 0
        val frames = com.va1kyrie.myploomlite.ble.PloomModeWriter.frames(preset, masters)
        if (frames == null) {
            pushFrameLog("切模式失败：标定表不完整或 leaflet 常量超出范围（主配方[7]=${masters.getOrElse(7) { -1 }}）")
            onDone()
            return
        }
        s.modeWriting = true
        s.modeWriteTarget = preset.id
        s.modeWriteProgress = 0
        s.modeWriteTotal = frames.size
        pushFrameLog("======== 切换模式 ${preset.title}（${frames.size} 帧）========")
        frames.forEachIndexed { i, b ->
            main.postDelayed({
                if (!sendFrame(b)) pushFrameLog("  帧 ${i + 1} 写失败")
                s.modeWriteProgress = i + 1
                if (i == frames.lastIndex) {
                    pushFrameLog("======== 发完，1.5 秒后回读 A3 / A2 ========")
                    main.postDelayed({
                        sendFrame(AuraProtocol.encode(AuraProtocol.Apl.DL_PROF_NUM_REQ, byteArrayOf(0x00)))
                        main.postDelayed({
                            sendFrame(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_NUM_REQ, byteArrayOf(0x00)))
                            s.modeWriting = false
                            s.lastWrittenPresetId = preset.id
                            s.lastWrittenAt = System.currentTimeMillis()
                            persist()
                            onDone()
                        }, 1200)
                    }, 1500)
                }
            }, 60L * i)
        }
    }

    /** 回到出厂模式（Balanced）：A4 00 */
    fun activateFactoryMode(onDone: () -> Unit = {}) {
        pushFrameLog("======== 切回出厂模式（A4 00）========")
        probe(
            listOf("A4 00" to AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_REQ, byteArrayOf(0x00))),
            gapMs = 1200
        ) { onDone() }
    }
    /** GATT 全量勘探：把所有 service/characteristic 打出来，可读全读、可通知全订阅 */
    fun exploreGatt() {
        val real = transport as? RealBleTransport
        if (real == null) {
            pushFrameLog("勘探取消：没有真实通道")
            return
        }
        if (!state.connected) {
            pushFrameLog("勘探取消：设备未连接")
            return
        }
        pushFrameLog("======== GATT 全量勘探开始 ========")
        real.exploreServices()
    }

    /** 主配方是 0x44/0x45/0x46 三帧拼起来的 20 个 16 位值 */
    private val profileBuf = java.io.ByteArrayOutputStream()

    /** 最近一次读到的配方原始字节（回写测试用） */
    var profileBytes: ByteArray = ByteArray(0)
        private set

    /**
     * 原样回写：把刚才 A5 读到的 20 个 16 位值，用 0xA7–0xBA 一段一段写回去，
     * 最后 A4 00 激活。目的是验证「写配方」这条路的帧格式，值本身不变，所以是安全的。
     */
    fun writeBackProfile(onDone: (Int) -> Unit = {}) {
        val src = profileBytes
        if (src.size < 40) {
            pushFrameLog("回写取消：还没读到完整配方")
            onDone(0)
            return
        }
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        for (i in 0 until 20) {
            val lo = src[i * 2]
            val hi = src[i * 2 + 1]
            handler.postDelayed({
                pushFrameLog("== 回写 S%02d = %d ==".format(i, (lo.toInt() and 0xFF) or ((hi.toInt() and 0xFF) shl 8)))
                sendFrame(AuraProtocol.encode(AuraProtocol.Apl.SET_HEAT_PROF_S00 + i, byteArrayOf(lo, hi)))
            }, 320L * i)
        }
        handler.postDelayed({
            pushFrameLog("== 回写完成，A4 00 激活 ==")
            sendFrame(AuraProtocol.encode(AuraProtocol.Apl.SET_PROF_REQ, byteArrayOf(0x00)))
            onDone(20)
        }, 320L * 20 + 500)
    }

    /** 设备主动上报的一帧：把电量/状态/步进/日志数落到界面状态上 */
    private fun handleFrame(f: AuraProtocol.Frame) {
        val s = state
        s.lastFrame = "${AuraProtocol.nameOf(f.cmd)}  ${f.hex()}"
        val desc = AuraProtocol.describe(f)
        pushFrameLog("RX  ${f.name} ${desc}  [${f.hex()}]")

        when (f.cmd) {
            AuraProtocol.Stm.DEVICE_STATUS_INFO -> watchStatusBlock(f.data)

            AuraProtocol.Stm.PROF_CHUNK1 -> {
                profileBuf.reset()
                profileBuf.write(f.data)
            }

            AuraProtocol.Stm.PROF_CHUNK2 -> profileBuf.write(f.data)

            AuraProtocol.Stm.PROF_CHUNK3 -> {
                profileBuf.write(f.data)
                val bytes = profileBuf.toByteArray()
                val values = AuraProtocol.decodeProfileValues(bytes)
                s.profileValues = values
                s.profileHex = bytes.joinToString(" ") { "%02X".format(it) }
                profileBytes = bytes
                s.log("主配方 ${values.size} 个值：${values.joinToString(",")}")
                profileBuf.reset()
            }

            AuraProtocol.Stm.PROF_NUM -> {
                s.profNumRaw = f.data.firstOrNull()?.toInt() ?: -1
            }

            AuraProtocol.Stm.DL_PROF -> {
                s.dlProfSlots = f.data.map { it.toInt() and 0xFF }
            }

            AuraProtocol.Stm.SET_PROF_ACK -> {
                val ok = f.data.firstOrNull() == 0.toByte()
                s.lastProfAck = if (ok) "成功（00）" else "拒绝（${f.data.joinToString(" ") { "%02X".format(it) }}）"
                s.log(s("A4 结果：", "A4 result: ") + s.lastProfAck)
            }
        }
        when (f.cmd) {
            AuraProtocol.Stm.BAT_LEVEL -> AuraProtocol.le16(f.data)?.let { b ->
                if (b != s.battery) {
                    s.battery = b
                    s.sticksLeft = s.sticksEstimate(b)
                    persist()
                }
            }

            AuraProtocol.Stm.BAT_CONDITION -> f.data.firstOrNull()?.let { it0 ->
                val v = it0.toInt() and 0xFF
                s.batteryHealth = if (v >= 90) "良好（$v）" else "一般（$v）"
            }

            AuraProtocol.Stm.DEVICE_STATUS_CHG -> {
                val now = f.data.getOrNull(0)?.toInt() ?: -1
                if (now != s.deviceState) {
                    s.deviceState = now
                    s.log(s("设备状态 ", "State ") + AuraProtocol.stateName(now))
                    persist()
                }
                watchStatus(now)
            }

            AuraProtocol.Stm.HEAT_STEP_CHANGE -> {
                val step = f.data.firstOrNull()?.toInt() ?: -1
                s.heatStep = step
                watchStep(step)
            }

            AuraProtocol.Stm.CHARGE_CONDITION -> {
                val v = f.data.firstOrNull()?.toInt() ?: -1
                s.chargeState = v
                s.charging = v != 0
                s.log(if (v == 0) s("设备上报：未充电", "Device reports: not charging") else s("设备上报：充电中（$v）", "Device reports: charging ($v)"))
            }

            AuraProtocol.Stm.RSSI_SEND -> {
                val raw = f.data.firstOrNull()?.toInt() ?: 0
                val dbm = if (raw > 127) raw - 256 else raw
                s.rssi = dbm
            }

            AuraProtocol.Stm.LOG_COUNT -> {
                AuraProtocol.le16(f.data, 0)?.let { s.smokeLogs = it }
                AuraProtocol.le16(f.data, 2)?.let { s.chargeLogs = it }
            }

            // ── 1.4.0：写入链路的应答，单独记账，报告里一眼能看出「设备到底认不认」 ──
            AuraProtocol.Stm.HEAT_PROF_SAVE -> {
                val v = f.data.firstOrNull()?.toInt()?.and(0xFF)
                if (v == 0) {
                    s.lastProfAck = "★ 配方已保存（0x87 00）"
                    s.log("★ 设备确认配方已落盘（0x87 00）")
                } else {
                    s.lastProfAck = "0x87 ${v?.let { "%02X".format(it) } ?: "--"}"
                    s.log("配方状态 0x87 ${v?.let { "%02X".format(it) } ?: "--"}（未保存/槽为空）")
                }
            }

            AuraProtocol.Stm.SET_PROF_COMPLETE -> {
                s.log("提交应答 0x43：${f.data.joinToString(" ") { "%02X".format(it) }}")
            }

            AuraProtocol.Stm.LEAFLET_ACK1, AuraProtocol.Stm.LEAFLET_ACK2,
            AuraProtocol.Stm.P2P_COMPLETE -> {
                s.log("链路应答 ${"%02X".format(f.cmd)}：${f.data.joinToString(" ") { "%02X".format(it) }}")
            }

            in AuraProtocol.Stm.STEP_ACK_S00..AuraProtocol.Stm.STEP_ACK_S19 -> {
                val idx = f.cmd - AuraProtocol.Stm.STEP_ACK_S00
                s.stepAckCount++
                s.lastProfAck = "S%02d 被受理（共 %d 段）".format(idx, s.stepAckCount)
                s.log("★ S%02d 段写入被受理".format(idx))
            }
        }
    }

    /** 冷启动/回到前台时尝试恢复连接，避免每次打开都显示「未连接」 */
    fun reconnectIfNeeded(onDone: () -> Unit = {}) {
        val s = state
        if (!s.paired || s.connected) {
            onDone()
            return
        }
        val addr = s.serial.chunked(2).joinToString(":")
        transport.connect(addr) { ok, msg ->
            s.connected = ok
            s.log(if (ok) s("已自动重连", "Reconnected automatically") else s("自动重连失败：$msg", "Auto reconnect failed: $msg"))
            if (ok) {
                transport.readBattery { b ->
                    if (b > 0) {
                        s.battery = b
                        s.sticksLeft = s.sticksEstimate(b)
                        s.lastSeen = System.currentTimeMillis()
                        persist()
                    }
                }
            }
            onDone()
        }
    }
}
