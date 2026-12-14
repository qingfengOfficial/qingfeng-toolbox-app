package com.toolbox.allinone.infrared

import android.content.Context
import android.hardware.ConsumerIrManager
import com.toolbox.allinone.data.db.AppDatabase
import com.toolbox.allinone.infrared.domain.IrCarrierRange
import com.toolbox.allinone.infrared.domain.IrTransmitter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Android framework adapter. UI code should use IrTransmitter/InfraredService instead. */
class InfraredManager(context: Context) : IrTransmitter {
    private val appContext = context.applicationContext
    private val ir = appContext.getSystemService(ConsumerIrManager::class.java)
    private val db = AppDatabase.get(appContext)
    private val historyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val supported: Boolean get() = ir?.hasIrEmitter() == true

    override fun carrierRanges(): List<IrCarrierRange> =
        if (supported) runCatching {
            ir?.carrierFrequencies?.map { IrCarrierRange(it.minFrequency, it.maxFrequency) }.orEmpty()
        }.getOrDefault(emptyList()) else emptyList()

    override fun transmit(controllerId: Long?, key: RemoteKeyEntity): Result<Unit> {
        if (!supported || ir == null) return Result.failure(IllegalStateException("本机无红外发射器"))
        val pattern = parsePattern(key.rawIrData)
            ?: return Result.failure(IllegalArgumentException("红外脉冲数据无效：无法解析 rawIrData"))
        if (pattern.size < 20) {
            return Result.failure(IllegalArgumentException("红外码库疑似无效（仅 ${pattern.size} 个脉冲，真实 NEC 帧 ≥ 68）。请从在线码库导入真实型号码"))
        }
        val requested = key.carrierFrequency.coerceIn(20_000, 500_000)
        val supportedRanges = carrierRanges()
        val candidates = buildList {
            // Always attempt the requested carrier first, even when framework ranges are missing or oddly reported.
            add(requested)
            supportedRanges.forEach { range ->
                add(requested.coerceIn(range.minFrequency, range.maxFrequency))
                add(((range.minFrequency + range.maxFrequency) / 2).coerceIn(range.minFrequency, range.maxFrequency))
                add(range.minFrequency)
            }
        }.distinct().filter { it in 20_000..500_000 }
        var lastError: Throwable? = null
        // 每个候选频率最多连发 3 次（间隔 90ms）——多数红外接收端需要重复帧才响应
        for (frequency in candidates) {
            var sent = false
            for (attempt in 1..3) {
                val result = runCatching { ir.transmit(frequency, pattern) }
                if (result.isSuccess) {
                    sent = true
                    if (attempt > 1) Thread.sleep(90L)
                    continue
                }
                lastError = result.exceptionOrNull()
                break
            }
            if (sent) {
                historyScope.launch {
                    db.irHistoryDao().add(IrHistoryEntity(controllerId = controllerId, keyName = key.keyName, carrierFrequency = frequency, pulseCount = pattern.size, success = true))
                }
                return Result.success(Unit)
            }
        }
        val message = lastError?.message ?: "硬件发射失败，请检查红外发射器是否被系统限制"
        historyScope.launch {
            db.irHistoryDao().add(IrHistoryEntity(controllerId = controllerId, keyName = key.keyName, carrierFrequency = key.carrierFrequency, pulseCount = pattern.size, success = false, error = message))
        }
        return Result.failure(lastError ?: IllegalStateException(message))
    }

    private fun parsePattern(raw: String): IntArray? {
        val values = raw.split(Regex("[,\\s]+"))
            .filter { it.isNotBlank() }
            .mapNotNull { it.toLongOrNull() }
            .filter { it in 1..1_000_000 }
            .map { it.toInt() }
        // 注意：NEC/Samsung32 标准帧以结束位 mark 结尾，脉冲数为奇数（引导2 + 32bit×2 + 结束位1 = 67）；
        // Flipper raw 数据也常见奇数结尾。ConsumerIrManager 以 mark 开始，奇数结束合法（末尾 mark 后自然静默），
        // 因此只要求至少 2 个有效脉冲，不再强制偶数。
        if (values.size < 2) return null
        return values.toIntArray()
    }

    /**
     * 生成真实 NEC 红外帧（38kHz，LSB first，标准 32bit 数据）。
     * 返回 "引导码,引导间隔,bit0..bit31,结束位" 共 67 个脉冲。
     * NEC 编码：逻辑1 = 560us 载波 + 1690us 间隔；逻辑0 = 560us 载波 + 560us 间隔。
     */
    private fun necFrame(addr: Int, cmd: Int): String {
        val builder = StringBuilder("9000,4500,")
        val payload = ((addr and 0xFF) shl 24) or ((addr and 0xFF).inv() and 0xFF shl 16) or ((cmd and 0xFF) shl 8) or ((cmd and 0xFF).inv() and 0xFF)
        for (bit in 31 downTo 0) {
            if ((payload shr bit) and 1 == 1) {
                builder.append("560,1690,")
            } else {
                builder.append("560,560,")
            }
        }
        builder.append("560")
        return builder.toString()
    }

    suspend fun seedBuiltInLibrary() {
        // 已存在旧版内置遥控器（占位码）时，校验并升级为真实 NEC 码
        val existing = db.remoteControllerDao().getAll().firstOrNull { it.name == "通用电视遥控" }
        if (existing != null) {
            val oldKeys = db.remoteKeyDao().getForController(existing.id)
            val hasInvalid = oldKeys.any { key -> (key.rawIrData.split(Regex("[,\\s]+")).filter { it.isNotBlank() }.size) < 20 }
            if (hasInvalid) {
                // 旧占位码 → 升级为真实 NEC 帧
                val now = System.currentTimeMillis()
                db.remoteControllerDao().upsert(existing.copy(updatedAt = now))
                buildNecCommands().forEachIndexed { index, (name, raw) ->
                    val existed = oldKeys.firstOrNull { it.keyName == name }
                    db.remoteKeyDao().upsert(
                        RemoteKeyEntity(
                            controllerId = existing.id,
                            keyName = name,
                            rawIrData = raw,
                            repeatEnable = name.startsWith("音量") || name.startsWith("频道"),
                            repeatDelay = 120L,
                            sortOrder = index
                        ).let { if (existed != null) it.copy(id = existed.id) else it }
                    )
                }
            }
            return
        }
        val now = System.currentTimeMillis()
        val controllerId = db.remoteControllerDao().upsert(
            RemoteControllerEntity(
                name = "通用电视遥控",
                deviceType = "电视",
                brand = "通用",
                favorite = true,
                createdAt = now,
                updatedAt = now
            )
        )
        buildNecCommands().forEachIndexed { index, (name, raw) ->
            db.remoteKeyDao().upsert(
                RemoteKeyEntity(
                    controllerId = controllerId,
                    keyName = name,
                    rawIrData = raw,
                    repeatEnable = name.startsWith("音量") || name.startsWith("频道"),
                    repeatDelay = 120L,
                    sortOrder = index
                )
            )
        }
    }

    private fun buildNecCommands(): List<Pair<String, String>> = listOf(
        // 真实 NEC 帧（38kHz，代码生成）：引导码 + 32bit(LSB first) + 结束位 = 67 脉冲
        "电源" to necFrame(0x00, 0x45),
        "音量 +" to necFrame(0x00, 0x46),
        "音量 -" to necFrame(0x00, 0x47),
        "频道 +" to necFrame(0x00, 0x43),
        "频道 -" to necFrame(0x00, 0x44),
        "确认" to necFrame(0x00, 0x0D),
        "上" to necFrame(0x00, 0x40),
        "下" to necFrame(0x00, 0x41),
        "左" to necFrame(0x00, 0x07),
        "右" to necFrame(0x00, 0x09),
        "菜单" to necFrame(0x00, 0x5A),
        "返回" to necFrame(0x00, 0x55),
        "主页" to necFrame(0x00, 0x0A),
    )
}
