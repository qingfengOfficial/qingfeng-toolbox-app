package com.toolbox.allinone.media

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * R94 音频焦点回调：由播放仓库实现。
 *
 * 焦点导致的暂停/恢复只改变临时播放状态，不清空队列，也不等同于用户手动暂停。
 */
internal interface MusicFocusCallbacks {
    fun onFocusPause()
    fun onFocusResume()
    fun onFocusDuck(scale: Float)
}

/**
 * R94 音频焦点控制器：按「播放方式 / 打断与恢复」设置管理 AudioFocusRequest。
 *
 * - 播放方式：混音不申请焦点；独占申请 AUDIOFOCUS_GAIN；降低其他应用音量申请
 *   AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK（与混音叠加时同样只请求短暂 duck，失败仍可播放）。
 * - 打断响应：分别处理 LOSS / LOSS_TRANSIENT / LOSS_TRANSIENT_CAN_DUCK，按设置暂停、降低音量或照常播放。
 * - 通话/响铃（AudioManager.mode 为 IN_CALL / IN_COMMUNICATION / RINGTONE）期间始终暂停，不受“照常播放”影响。
 * - 「打断结束后继续」在收到 AUDIOFOCUS_GAIN 后按设置恢复；「其他应用停止后继续」在永久丢失焦点后
 *   于设定分钟数内轮询 isMusicActive，其他应用停止后重新申请焦点并恢复。
 * - 所有状态回调都在主线程 Handler 上执行；本类不直接操作播放器。
 */
internal class MusicFocusController(
    context: Context,
    private val callbacks: MusicFocusCallbacks,
) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val handler = Handler(Looper.getMainLooper())

    private var focusRequest: AudioFocusRequest? = null
    private var playIntent: Boolean = false
    private var playerPlaying: Boolean = false
    private var ducked: Boolean = false
    private var pausedByInterruption: Boolean = false
    private var pausedByCall: Boolean = false
    private var pausedByLoss: Boolean = false
    private var pendingPlayAfterFocus: Boolean = false
    private var pausedAtElapsedMs: Long = 0L

    private val focusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        handleFocusChange(focusChange)
    }

    private val resumeOthersRunnable = object : Runnable {
        override fun run() {
            pollResumeAfterOthers()
        }
    }

    /** 由播放器的 onIsPlayingChanged 同步，用于判断设置刷新时是否正在出声。 */
    fun setPlaying(playing: Boolean) {
        playerPlaying = playing
    }

    /**
     * 用户主动播放前调用：按当前播放方式申请焦点。
     * @return true 表示允许开始播放；false 表示焦点被拒，调用方应保持暂停并等待焦点恢复回调。
     */
    fun onUserPlay(): Boolean {
        val config = MusicFocusRuntime.config
        cancelResumeOthers()
        clearDucked()
        pausedByInterruption = false
        pausedByCall = false
        pausedByLoss = false
        pausedAtElapsedMs = 0L
        pendingPlayAfterFocus = false
        playIntent = true
        val allowed = acquireFocus(config, forPlaybackStart = true)
        return allowed && !pausedByLoss && !pausedByInterruption && !pausedByCall
    }

    /** 用户主动暂停：撤回焦点请求、停止等待恢复并恢复音量。 */
    fun onUserPause() {
        playIntent = false
        playerPlaying = false
        cancelResumeOthers()
        clearDucked()
        abandonFocusRequest()
        resetInterruptionState()
    }

    /** 用户停止播放/清空队列。 */
    fun onUserStop() {
        onUserPause()
    }

    /** 队列自然播完：释放焦点但不清空队列。 */
    fun onPlaybackEnded() {
        playIntent = false
        playerPlaying = false
        cancelResumeOthers()
        clearDucked()
        abandonFocusRequest()
        resetInterruptionState()
    }

    /**
     * 设置面板保存后立即重算当前焦点请求：
     * 仅在正在出声时重算；修改设置本身不会自动恢复已被打断暂停的播放。
     */
    fun refresh() {
        clearDucked()
        if (!playIntent || !playerPlaying) return
        val config = MusicFocusRuntime.config
        cancelResumeOthers()
        abandonFocusRequest()
        val allowed = acquireFocus(config, forPlaybackStart = false)
        if (!allowed) {
            pausedByCall = isCallMode()
            pausedByInterruption = !pausedByCall
            pausedByLoss = false
            pausedAtElapsedMs = 0L
            callbacks.onFocusPause()
            MusicLog.i("player", "新播放方式未获焦点，已暂停等待恢复")
        }
    }

    private fun resetInterruptionState() {
        pausedByInterruption = false
        pausedByCall = false
        pausedByLoss = false
        pendingPlayAfterFocus = false
        pausedAtElapsedMs = 0L
    }

    private fun acquireFocus(config: MusicFocusConfig, forPlaybackStart: Boolean): Boolean {
        val mode = MusicFocusRules.mode(config)
        if (mode == MusicFocusMode.MIX) {
            abandonFocusRequest()
            pendingPlayAfterFocus = false
            return true
        }
        val manager = audioManager ?: run {
            pendingPlayAfterFocus = false
            return true
        }
        val gain = when (mode) {
            MusicFocusMode.PAUSE_OTHERS -> AudioManager.AUDIOFOCUS_GAIN
            MusicFocusMode.DUCK_OTHERS, MusicFocusMode.MIX_DUCK ->
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            MusicFocusMode.MIX -> return true
        }
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val request = AudioFocusRequest.Builder(gain)
            .setAudioAttributes(attributes)
            // 始终由本控制器判断是否 duck（onDuck 可配置暂停/降低/照常），不让系统直接改发 LOSS_TRANSIENT。
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener, handler)
            .build()
        abandonFocusRequest()
        focusRequest = request
        val result = runCatching {
            manager.requestAudioFocus(request)
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        val granted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (!granted) {
            MusicLog.w("player", "音频焦点未获批准：mode=${mode.name}，result=$result")
            pendingPlayAfterFocus = forPlaybackStart && !config.mixWithOthers
            return config.mixWithOthers
        }
        pendingPlayAfterFocus = false
        return true
    }

    private fun abandonFocusRequest() {
        val request = focusRequest
        focusRequest = null
        if (request != null) {
            runCatching { audioManager?.abandonAudioFocusRequest(request) }
        }
    }

    private fun isCallMode(): Boolean {
        val mode = audioManager?.mode ?: return false
        return mode == AudioManager.MODE_IN_CALL ||
            mode == AudioManager.MODE_IN_COMMUNICATION ||
            mode == AudioManager.MODE_RINGTONE
    }

    private fun handleFocusChange(focusChange: Int) {
        val config = MusicFocusRuntime.config
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> handleFocusGain(config)
            AudioManager.AUDIOFOCUS_LOSS -> handleFocusLoss(config)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> handleTransient(config)
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> handleCanDuck(config)
        }
    }

    private fun handleFocusGain(config: MusicFocusConfig) {
        val wasCall = pausedByCall
        val wasTransient = pausedByInterruption
        val wasLoss = pausedByLoss
        val wasPending = pendingPlayAfterFocus
        val pausedAt = pausedAtElapsedMs
        pausedByCall = false
        pausedByInterruption = false
        pausedByLoss = false
        pendingPlayAfterFocus = false
        pausedAtElapsedMs = 0L
        cancelResumeOthers()
        clearDucked()
        if (!playIntent) return
        val shouldResume = when {
            wasCall || wasTransient -> MusicFocusRules.shouldResumeAfterInterruption(config)
            wasLoss -> MusicFocusRules.shouldAutoResumeOthers(config, pausedAt, SystemClock.elapsedRealtime())
            wasPending -> true
            else -> false
        }
        if (shouldResume) {
            callbacks.onFocusResume()
            MusicLog.i("player", "音频焦点恢复，继续播放")
        } else if (wasCall || wasTransient || wasLoss) {
            playIntent = false
            MusicLog.i("player", "音频焦点已恢复，按设置保持暂停")
        }
    }

    private fun handleFocusLoss(config: MusicFocusConfig) {
        pendingPlayAfterFocus = false
        cancelResumeOthers()
        if (isCallMode()) {
            forcePauseForCall()
            return
        }
        when (config.onLoss) {
            MusicFocusReaction.PAUSE -> {
                if (!playIntent) {
                    abandonFocusRequest()
                    return
                }
                clearDucked()
                pausedByInterruption = false
                pausedByCall = false
                pausedByLoss = true
                pausedAtElapsedMs = SystemClock.elapsedRealtime()
                abandonFocusRequest()
                callbacks.onFocusPause()
                MusicLog.i("player", "其他应用开始播放，按设置暂停")
                if (config.resumeAfterOthers) scheduleResumeOthersPoll()
            }
            MusicFocusReaction.DUCK -> {
                pausedByLoss = false
                if (playIntent) duck(config)
            }
            MusicFocusReaction.IGNORE -> clearDucked()
        }
    }

    private fun handleTransient(config: MusicFocusConfig) {
        if (isCallMode()) {
            forcePauseForCall()
            return
        }
        when (config.onTransient) {
            MusicFocusReaction.PAUSE -> pauseForTransient()
            MusicFocusReaction.DUCK -> if (playIntent) duck(config)
            MusicFocusReaction.IGNORE -> clearDucked()
        }
    }

    private fun handleCanDuck(config: MusicFocusConfig) {
        if (isCallMode()) {
            forcePauseForCall()
            return
        }
        when (config.onDuck) {
            MusicFocusReaction.PAUSE -> pauseForTransient()
            MusicFocusReaction.DUCK -> if (playIntent) duck(config)
            MusicFocusReaction.IGNORE -> clearDucked()
        }
    }

    private fun pauseForTransient() {
        if (!playIntent) return
        clearDucked()
        pausedByInterruption = true
        pausedByCall = false
        pausedByLoss = false
        pausedAtElapsedMs = 0L
        callbacks.onFocusPause()
        MusicLog.i("player", "短暂打断开始，按设置暂停")
    }

    private fun forcePauseForCall() {
        if (!playIntent) {
            abandonFocusRequest()
            return
        }
        clearDucked()
        pausedByInterruption = false
        pausedByCall = true
        pausedByLoss = false
        pausedAtElapsedMs = 0L
        callbacks.onFocusPause()
        MusicLog.i("player", "通话/响铃期间按设置暂停")
    }

    private fun duck(config: MusicFocusConfig) {
        ducked = true
        callbacks.onFocusDuck(MusicFocusRules.duckScale(config))
    }

    private fun clearDucked() {
        if (!ducked) return
        ducked = false
        callbacks.onFocusDuck(1f)
    }

    private fun scheduleResumeOthersPoll() {
        handler.removeCallbacks(resumeOthersRunnable)
        handler.postDelayed(resumeOthersRunnable, MusicFocusRules.RESUME_POLL_INTERVAL_MS)
    }

    private fun cancelResumeOthers() {
        handler.removeCallbacks(resumeOthersRunnable)
    }

    private fun pollResumeAfterOthers() {
        if (!pausedByLoss || !playIntent) return
        val config = MusicFocusRuntime.config
        val now = SystemClock.elapsedRealtime()
        if (!MusicFocusRules.shouldAutoResumeOthers(config, pausedAtElapsedMs, now)) {
            MusicLog.i("player", "等待其他应用停止已超过时限，不再自动恢复")
            pausedByLoss = false
            playIntent = false
            return
        }
        val manager = audioManager ?: return
        if (manager.mode != AudioManager.MODE_NORMAL || manager.isMusicActive) {
            handler.postDelayed(resumeOthersRunnable, MusicFocusRules.RESUME_POLL_INTERVAL_MS)
            return
        }
        val allowed = acquireFocus(config, forPlaybackStart = false)
        if (!allowed) {
            handler.postDelayed(resumeOthersRunnable, MusicFocusRules.RESUME_POLL_INTERVAL_MS)
            return
        }
        // 若 requestAudioFocus 同步回调了 AUDIOFOCUS_GAIN，handleFocusGain 已恢复并清掉标记。
        if (!pausedByLoss) return
        pausedByLoss = false
        pausedByInterruption = false
        pausedByCall = false
        pausedAtElapsedMs = 0L
        callbacks.onFocusResume()
        MusicLog.i("player", "其他应用停止后继续播放")
    }
}