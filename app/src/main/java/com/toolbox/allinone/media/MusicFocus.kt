package com.toolbox.allinone.media

/**
 * R94：与其他应用一起播放 / 打断与恢复（音频焦点）纯模型。
 *
 * 27 条中文文案与参考 1.1.5 的 `music_focus_*` 语义一一对应，仅依赖 Kotlin 标准库，
 * 不引用 Android API，便于静态核对与复用。实际 AudioFocusRequest 管理在
 * [MusicFocusController] 中完成。
 */
object MusicFocusText {
    const val TITLE = "与其他应用一起播放"
    const val MODE = "播放方式"
    const val MIX = "与其他应用一起播放"
    const val MIX_DESC = "不打断其他应用的声音，两边同时播放"
    const val DUCK_OTHERS = "降低其他应用的音量"
    const val DUCK_OTHERS_DESC = "播放时请系统调低其他应用的声音"
    const val SUMMARY_MIX = "与其他应用同时播放"
    const val SUMMARY_DUCK = "其他应用播放时降低音量"
    const val SUMMARY_PAUSE = "其他应用播放时暂停"
    const val SUMMARY_MIX_DUCK = "同时播放，并降低其他应用的音量"
    const val INTERRUPTIONS = "打断与恢复"
    const val OTHERS = "其他应用发声时"
    const val ON_LOSS = "其他应用开始播放"
    const val ON_DUCK = "提示音（通知、消息）"
    const val ON_TRANSIENT = "短暂打断（导航播报、语音消息）"
    const val ACTION_PAUSE = "暂停"
    const val ACTION_DUCK = "降低音量"
    const val ACTION_IGNORE = "照常播放"
    const val DUCK_LEVEL = "降低后的音量"
    const val CALLS = "通话时暂停"
    const val CALLS_DESC = "来电响铃、电话与网络语音通话期间始终暂停"
    const val RESUME = "打断结束后继续"
    const val RESUME_DESC = "短暂打断或通话结束后自动继续播放"
    const val RESUME_OTHERS = "其他应用停止后继续"
    const val RESUME_OTHERS_DESC = "因其他应用播放而暂停后，它在 %1\$d 分钟内停止时继续播放"
    const val NOISY = "耳机断开时暂停"
    const val NOISY_DESC = "拔出有线耳机或蓝牙断开时暂停，避免外放"

    // 以下为清风自有面板文案（不属于参考 27 条）。
    const val CALLS_LOCKED = "始终开启"
    const val RESUME_WINDOW = "等待恢复时限"
    const val DONE = "确定"
}

/** 其他应用发声时，本应用可选的处理方式。 */
enum class MusicFocusReaction {
    /** 暂停播放。 */
    PAUSE,
    /** 降低本应用播放音量。 */
    DUCK,
    /** 照常播放（忽略本次打断）。 */
    IGNORE,
}

/** 由「与其他应用一起播放」与「降低其他应用的音量」两个开关组合出的播放方式。 */
enum class MusicFocusMode {
    MIX,
    MIX_DUCK,
    DUCK_OTHERS,
    PAUSE_OTHERS,
}

data class MusicFocusConfig(
    /** 与其他应用一起播放：不请求打断/独占焦点。 */
    val mixWithOthers: Boolean = false,
    /** 降低其他应用的音量：播放时请系统调低其他应用的声音。 */
    val duckOthers: Boolean = false,
    /** 其他应用开始播放（AUDIOFOCUS_LOSS）时。 */
    val onLoss: MusicFocusReaction = MusicFocusReaction.PAUSE,
    /** 提示音/通知（AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK）时。 */
    val onDuck: MusicFocusReaction = MusicFocusReaction.DUCK,
    /** 短暂打断/导航/语音（AUDIOFOCUS_LOSS_TRANSIENT）时。 */
    val onTransient: MusicFocusReaction = MusicFocusReaction.PAUSE,
    /** 降低后的音量百分比（5–80）。 */
    val duckLevelPercent: Int = 20,
    /** 短暂打断或通话结束后自动继续播放。 */
    val resumeAfterInterruption: Boolean = true,
    /** 因其他应用播放而暂停后，它停止时继续播放。 */
    val resumeAfterOthers: Boolean = false,
    /** 等待其他应用停止的最长分钟数（1–30）。 */
    val resumeOthersWindowMinutes: Int = 5,
    /** 耳机拔出或蓝牙断开时暂停。 */
    val pauseOnNoisy: Boolean = true,
) {
    fun sanitized(): MusicFocusConfig = MusicFocusRules.sanitize(this)
}

object MusicFocusRules {
    const val DUCK_MIN_PERCENT = 5
    const val DUCK_MAX_PERCENT = 80
    const val DUCK_DEFAULT_PERCENT = 20
    val DUCK_PRESETS: List<Int> = listOf(10, 20, 30, 50)

    const val RESUME_WINDOW_MIN_MINUTES = 1
    const val RESUME_WINDOW_MAX_MINUTES = 30
    const val RESUME_WINDOW_DEFAULT_MINUTES = 5
    val RESUME_WINDOW_PRESETS: List<Int> = listOf(1, 3, 5, 10)

    /** 等待「其他应用停止后继续」的轮询间隔。 */
    const val RESUME_POLL_INTERVAL_MS = 1_000L

    fun sanitize(config: MusicFocusConfig): MusicFocusConfig = config.copy(
        duckLevelPercent = config.duckLevelPercent.coerceIn(DUCK_MIN_PERCENT, DUCK_MAX_PERCENT),
        resumeOthersWindowMinutes = sanitizeWindowMinutes(config.resumeOthersWindowMinutes),
    )

    fun sanitizeWindowMinutes(minutes: Int): Int =
        minutes.coerceIn(RESUME_WINDOW_MIN_MINUTES, RESUME_WINDOW_MAX_MINUTES)

    fun sanitizeDuckPercent(percent: Int): Int =
        percent.coerceIn(DUCK_MIN_PERCENT, DUCK_MAX_PERCENT)

    fun mode(config: MusicFocusConfig): MusicFocusMode = when {
        config.mixWithOthers && config.duckOthers -> MusicFocusMode.MIX_DUCK
        config.mixWithOthers -> MusicFocusMode.MIX
        config.duckOthers -> MusicFocusMode.DUCK_OTHERS
        else -> MusicFocusMode.PAUSE_OTHERS
    }

    fun summary(config: MusicFocusConfig): String = when (mode(config)) {
        MusicFocusMode.MIX -> MusicFocusText.SUMMARY_MIX
        MusicFocusMode.MIX_DUCK -> MusicFocusText.SUMMARY_MIX_DUCK
        MusicFocusMode.DUCK_OTHERS -> MusicFocusText.SUMMARY_DUCK
        MusicFocusMode.PAUSE_OTHERS -> MusicFocusText.SUMMARY_PAUSE
    }

    fun duckScale(config: MusicFocusConfig): Float =
        sanitizeDuckPercent(config.duckLevelPercent) / 100f

    fun duckPercentLabel(percent: Int): String = "${sanitizeDuckPercent(percent)}%"

    fun resumeWindowLabel(minutes: Int): String = "${sanitizeWindowMinutes(minutes)} 分钟"

    fun resumeOthersText(minutes: Int): String =
        MusicFocusText.RESUME_OTHERS_DESC.replace("%1\$d", sanitizeWindowMinutes(minutes).toString())

    fun reactionLabel(reaction: MusicFocusReaction): String = when (reaction) {
        MusicFocusReaction.PAUSE -> MusicFocusText.ACTION_PAUSE
        MusicFocusReaction.DUCK -> MusicFocusText.ACTION_DUCK
        MusicFocusReaction.IGNORE -> MusicFocusText.ACTION_IGNORE
    }

    fun reactionOptions(): List<MusicFocusReaction> = listOf(
        MusicFocusReaction.PAUSE,
        MusicFocusReaction.DUCK,
        MusicFocusReaction.IGNORE,
    )

    fun shouldPauseOnNoisy(config: MusicFocusConfig): Boolean = config.pauseOnNoisy

    fun shouldResumeAfterInterruption(config: MusicFocusConfig): Boolean = config.resumeAfterInterruption

    fun shouldAutoResumeOthers(
        config: MusicFocusConfig,
        pausedAtElapsedMs: Long,
        nowElapsedMs: Long,
    ): Boolean {
        if (!config.resumeAfterOthers) return false
        if (pausedAtElapsedMs <= 0L) return false
        val elapsed = nowElapsedMs - pausedAtElapsedMs
        val windowMs = sanitizeWindowMinutes(config.resumeOthersWindowMinutes) * 60_000L
        return elapsed in 0L..windowMs
    }
}

/** 当前音频焦点设置的进程内快照；由设置存储与播放仓库共同刷新。 */
object MusicFocusRuntime {
    @Volatile
    var config: MusicFocusConfig = MusicFocusConfig()
        private set

    fun update(config: MusicFocusConfig) {
        this.config = MusicFocusRules.sanitize(config)
    }

    fun snapshot(): MusicFocusConfig = config
}