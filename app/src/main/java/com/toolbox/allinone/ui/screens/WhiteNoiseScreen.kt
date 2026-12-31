@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.toolbox.allinone.ui.screens

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Waves
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfSwitch as Switch
import com.toolbox.allinone.ui.theme.QfSlider as Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfTopAppBarBack
import com.toolbox.allinone.ui.theme.qfClickable
import kotlinx.coroutines.delay
import kotlin.math.sin
import kotlin.random.Random
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.basic.MochiChip
import ui.feice.mochi.basic.MochiTextField




private enum class NoiseType(
    val label: String,
    val desc: String,
    val binauralAsset: String? = null,
) {
    WHITE("白噪音", "均匀覆盖，掩蔽环境杂音"),
    PINK("粉红噪音", "低频更厚，接近下雨声"),
    BROWN("棕噪音", "更深沉，适合放松"),
    FAN("风扇声", "棕噪音 + 缓慢起伏"),
    BINAURAL_DELTA("δ 波 · 深睡", "双耳差频 · 需耳机", "whitenoise/binaural/binaural-delta.wav"),
    BINAURAL_THETA("θ 波 · 冥想", "双耳差频 · 需耳机", "whitenoise/binaural/binaural-theta.wav"),
    BINAURAL_ALPHA("α 波 · 放松", "双耳差频 · 需耳机", "whitenoise/binaural/binaural-alpha.wav"),
    BINAURAL_BETA("β 波 · 专注", "双耳差频 · 需耳机", "whitenoise/binaural/binaural-beta.wav"),
    BINAURAL_GAMMA("γ 波 · 认知", "双耳差频 · 需耳机", "whitenoise/binaural/binaural-gamma.wav"),
    ;

    val isBinaural: Boolean get() = binauralAsset != null
}

private val noiseIcons = mapOf(
    NoiseType.WHITE to Icons.Default.GraphicEq,
    NoiseType.PINK to Icons.Default.Waves,
    NoiseType.BROWN to Icons.Default.Air,
    NoiseType.FAN to Icons.Default.Waves,
    NoiseType.BINAURAL_DELTA to Icons.Default.GraphicEq,
    NoiseType.BINAURAL_THETA to Icons.Default.GraphicEq,
    NoiseType.BINAURAL_ALPHA to Icons.Default.GraphicEq,
    NoiseType.BINAURAL_BETA to Icons.Default.GraphicEq,
    NoiseType.BINAURAL_GAMMA to Icons.Default.GraphicEq
)

private const val NOISE_PREFS = "toolbox_white_noise"
private const val FADE_OUT_MS = 15_000L
private val SLEEP_PRESETS = listOf(0, 10, 15, 20, 30, 45, 60, 90)

@Composable
fun WhiteNoiseScreen(navController: NavController) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences(NOISE_PREFS, Context.MODE_PRIVATE) }
    val player = remember { NoisePlayer() }
    val binauralPlayer = remember { BinauralPlayer(context) }
    var type by remember {
        mutableStateOf(
            runCatching { NoiseType.valueOf(prefs.getString("type", NoiseType.WHITE.name) ?: NoiseType.WHITE.name) }
                .getOrDefault(NoiseType.WHITE)
        )
    }
    var playing by remember { mutableStateOf(false) }
    var volume by remember { mutableFloatStateOf(prefs.getFloat("volume", 0.6f).coerceIn(0f, 1f)) }
    var timerMinutes by remember { mutableIntStateOf(prefs.getInt("timer", 0).coerceIn(0, 240)) }
    var fadeOutEnabled by remember { mutableStateOf(prefs.getBoolean("fade_out", true)) }
    var endAt by remember { mutableLongStateOf(0L) }
    var remainingMinutes by remember { mutableIntStateOf(0) }
    var customMinutes by remember { mutableStateOf("") }
    var timerInputError by remember { mutableStateOf<String?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "noisePulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "noisePulseScale"
    )

    LaunchedEffect(type, volume, timerMinutes, fadeOutEnabled) {
        prefs.edit()
            .putString("type", type.name)
            .putFloat("volume", volume)
            .putInt("timer", timerMinutes)
            .putBoolean("fade_out", fadeOutEnabled)
            .apply()
    }

    fun stopPlayback() {
        playing = false
        player.stop()
        binauralPlayer.stop()
        endAt = 0L
        remainingMinutes = 0
    }

    fun startType(target: NoiseType): Boolean =
        if (target.isBinaural) binauralPlayer.start(target.binauralAsset.orEmpty(), volume)
        else {
            player.start(target, volume)
            true
        }

    fun applyTimer(minutes: Int) {
        val safe = minutes.coerceIn(0, 240)
        timerMinutes = safe
        timerInputError = null
        if (playing) {
            if (safe > 0) {
                endAt = SystemClock.elapsedRealtime() + safe * 60_000L
                remainingMinutes = safe
            } else {
                endAt = 0L
                remainingMinutes = 0
                player.setVolume(volume)
                binauralPlayer.setVolume(volume)
            }
        }
    }

    fun selectType(item: NoiseType) {
        if (item == type) return
        val wasPlaying = playing
        if (wasPlaying) {
            player.stop()
            binauralPlayer.stop()
        }
        type = item
        if (wasPlaying) {
            if (startType(item)) {
                player.setVolume(volume)
                binauralPlayer.setVolume(volume)
            } else {
                playing = false
                endAt = 0L
                remainingMinutes = 0
            }
        }
    }

    fun toggle() {
        if (playing) {
            stopPlayback()
        } else {
            if (!startType(type)) {
                playing = false
                return
            }
            playing = true
            if (timerMinutes > 0) {
                endAt = SystemClock.elapsedRealtime() + timerMinutes * 60_000L
                remainingMinutes = timerMinutes
            } else {
                endAt = 0L
                remainingMinutes = 0
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            player.stop()
            binauralPlayer.stop()
        }
    }

    LaunchedEffect(playing, endAt, volume, fadeOutEnabled) {
        if (!playing || endAt <= 0L) return@LaunchedEffect
        while (playing) {
            val leftMillis = endAt - SystemClock.elapsedRealtime()
            remainingMinutes = ((leftMillis + 59_999L) / 60_000L).coerceAtLeast(0L).toInt()
            if (leftMillis <= 0L) {
                if (fadeOutEnabled) {
                    player.setVolume(0f)
                    binauralPlayer.setVolume(0f)
                }
                stopPlayback()
                break
            }
            val fading = fadeOutEnabled && leftMillis <= FADE_OUT_MS
            val gain = if (fading) {
                volume * (leftMillis.toFloat() / FADE_OUT_MS.toFloat()).coerceIn(0f, 1f)
            } else {
                volume
            }
            player.setVolume(gain)
            binauralPlayer.setVolume(gain)
            delay(if (fading) 100L else 500L)
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        QfTopAppBarBack(
            onBack = {
                player.stop()
                navController.popBackStack()
            },
            title = "白噪音",
            subtitle = "本地合成 · 不占存储 · 无需联网"
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            modifier = Modifier.graphicsLayer {
                                val scale = if (playing) pulse else 1f
                                scaleX = scale
                                scaleY = scale
                            }
                        ) {
                            Icon(
                                noiseIcons[type] ?: Icons.Default.GraphicEq,
                                null,
                                Modifier.padding(18.dp).size(42.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        AnimatedContent(
                            targetState = type,
                            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                            label = "noiseTypeTransition"
                        ) { current ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(current.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text(current.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (playing) {
                            Text(
                                if (endAt > 0) {
                                    "播放中 · 剩余 $remainingMinutes 分钟" + if (fadeOutEnabled) " · 结束前渐弱" else ""
                                } else {
                                    "播放中 · 不限时"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(onClick = { toggle() }, modifier = Modifier.fillMaxWidth(0.62f).height(50.dp)) {
                            Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, Modifier.size(22.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(if (playing) "停止" else "开始播放")
                        }
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("音量", fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.weight(1f))
                            Text("${(volume * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        QfSlider(
                            value = volume,
                            onValueChange = {
                                volume = it
                                player.setVolume(it)
                                binauralPlayer.setVolume(it)
                            }
                        )
                    }
                }
            }
            item {
                QfSectionHeader("实时合成", "白/粉/棕噪音与风扇声，本地生成，不读取音频文件")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    NoiseType.entries.filterNot { it.isBinaural }.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            row.forEach { item ->
                                NoiseCard(
                                    item = item,
                                    selected = type == item,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    selectType(item)
                                }
                            }
                        }
                    }
                }
            }
            item {
                QfSectionHeader("双耳节拍", "需佩戴耳机；左右耳差频生成节拍感，音量从低开始")
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    NoiseType.entries.filter { it.isBinaural }.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            row.forEach { item ->
                                NoiseCard(
                                    item = item,
                                    selected = type == item,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    selectType(item)
                                }
                            }
                        }
                    }
                }
            }
            item {
                QfSectionHeader("定时关闭", "到点自动停止，适合睡前；可选结束前 15 秒渐弱")
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    SLEEP_PRESETS.forEach { minutes ->
                        MochiChip(
                            label = if (minutes == 0) "不限时" else "$minutes 分钟",
                            selected = timerMinutes == minutes,
                            onClick = { applyTimer(minutes) },
                        )
                    }
                }
            }
            item {
                MochiListCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("结束前 15 秒渐弱", fontWeight = FontWeight.SemiBold)
                            Text(
                                "倒计时最后 15 秒平滑降低音量，避免突然静音",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = fadeOutEnabled, onCheckedChange = { fadeOutEnabled = it })
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MochiTextField(
                        value = customMinutes,
                        onValueChange = {
                            customMinutes = it.filter(Char::isDigit).take(3)
                            timerInputError = null
                        },
                        modifier = Modifier.weight(1f),
                        placeholder = "自定义分钟",
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = {
                            val value = customMinutes.toIntOrNull()
                            if (value == null || value !in 1..240) {
                                timerInputError = "请输入 1–240 分钟"
                            } else {
                                applyTimer(value)
                                customMinutes = ""
                            }
                        },
                        modifier = Modifier.height(56.dp)
                    ) { Text("设置") }
                }
                if (timerMinutes > 0 && timerMinutes !in SLEEP_PRESETS) {
                    Text(
                        "当前自定义定时：$timerMinutes 分钟",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                timerInputError?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
            item {
                Text(
                    "实时噪音通过 AudioTrack 生成；双耳节拍播放内置的 5 段音频，需耳机才能听到差频。定时结束前可平滑渐弱；锁屏后是否继续取决于系统对后台音频的策略，当前版本离开本页会停止。双耳节拍不是医疗手段，不适请立即停止。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NoiseCard(item: NoiseType, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    MochiListCard(modifier = modifier.qfClickable(onClick)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(11.dp),
                    color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                ) {
                    Icon(
                        noiseIcons[item] ?: Icons.Default.GraphicEq,
                        null,
                        Modifier.padding(8.dp).size(19.dp),
                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                if (selected) {
                    Text("●", fontSize = 10.sp, color = accent)
                }
            }
            Text(item.label, fontWeight = FontWeight.SemiBold)
            Text(item.desc, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

/**
 * 实时噪声合成：AudioTrack 流式写入 16bit 单声道 PCM，不落文件、不联网。
 * 停止时先置 running=false，再短暂 join，最后释放，避免 write 阻塞导致 ANR。
 */
private class NoisePlayer {
    private var track: AudioTrack? = null
    private var thread: Thread? = null

    @Volatile
    private var running = false

    @Volatile
    private var type: NoiseType = NoiseType.WHITE

    fun start(noiseType: NoiseType, volume: Float) {
        stop()
        type = noiseType
        val minBuffer = AudioTrack.getMinBufferSize(
            44_100,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val bufferSize = if (minBuffer > 0) minBuffer * 2 else 8_192
        val audio = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(44_100)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
        audio.setVolume(volume)
        audio.play()
        track = audio
        running = true
        thread = Thread {
            val buffer = ShortArray(2_048)
            var b0 = 0.0
            var b1 = 0.0
            var b2 = 0.0
            var b3 = 0.0
            var b4 = 0.0
            var b5 = 0.0
            var b6 = 0.0
            var brown = 0.0
            var phase = 0.0
            while (running) {
                for (index in buffer.indices) {
                    val white = Random.nextDouble(-1.0, 1.0)
                    val sample = when (type) {
                        NoiseType.WHITE -> white * 0.32
                        NoiseType.PINK -> {
                            b0 = 0.99886 * b0 + white * 0.0555179
                            b1 = 0.99332 * b1 + white * 0.0750759
                            b2 = 0.96900 * b2 + white * 0.1538520
                            b3 = 0.86650 * b3 + white * 0.3104856
                            b4 = 0.55000 * b4 + white * 0.5329522
                            b5 = -0.7616 * b5 - white * 0.0168980
                            val pink = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.09
                            b6 = white * 0.115926
                            pink.coerceIn(-1.0, 1.0)
                        }
                        NoiseType.BROWN -> {
                            brown = (brown + 0.02 * white) / 1.02
                            (brown * 3.2).coerceIn(-1.0, 1.0)
                        }
                        NoiseType.FAN -> {
                            brown = (brown + 0.02 * white) / 1.02
                            phase += 0.00045
                            val mod = 0.68 + 0.32 * sin(phase)
                            (brown * 3.2 * mod).coerceIn(-1.0, 1.0)
                        }
                        // 双耳节拍由 BinauralPlayer 播放内置 WAV，不进入实时合成分支。
                        else -> 0.0
                    }
                    buffer[index] = (sample * Short.MAX_VALUE).toInt().toShort()
                }
                runCatching { audio.write(buffer, 0, buffer.size) }
            }
        }.also {
            it.isDaemon = true
            it.start()
        }
    }

    fun setVolume(volume: Float) {
        runCatching { track?.setVolume(volume) }
    }

    fun stop() {
        running = false
        runCatching { thread?.join(300) }
        thread = null
        runCatching {
            track?.pause()
            track?.flush()
            track?.release()
        }
        track = null
    }
}


/**
 * 双耳节拍播放器：读取 APK 内置 WAV，循环播放。
 * 与实时合成 NoisePlayer 分开，避免把音频文件路径塞进 AudioTrack 生成分支。
 */
private class BinauralPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun start(assetPath: String, volume: Float): Boolean {
        stop()
        if (assetPath.isBlank()) return false
        val mp = MediaPlayer()
        return runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            context.assets.openFd(assetPath).use { afd ->
                mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            mp.isLooping = true
            mp.setVolume(volume, volume)
            mp.prepare()
            mp.start()
            player = mp
            true
        }.getOrElse {
            player = null
            runCatching { mp.release() }
            false
        }
    }

    fun setVolume(volume: Float) {
        runCatching { player?.setVolume(volume, volume) }
    }

    fun stop() {
        val current = player
        player = null
        runCatching { current?.stop() }
        runCatching { current?.release() }
    }
}
