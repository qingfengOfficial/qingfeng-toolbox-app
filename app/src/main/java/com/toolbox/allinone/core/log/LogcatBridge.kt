package com.toolbox.allinone.core.log

import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 本进程 logcat 捕获。
 *
 * 说明：Android 4.1 起，应用无需 READ_LOGS 也能通过 `logcat --pid=<自身 pid>` 读到
 * 本进程的输出（含系统框架为你的进程打的 tag、Compose/OkHttp 等三方库日志）。
 * 部分定制 ROM 会裁剪 logcat 可执行文件或限制读取，此时 [isRunning] 保持 false，
 * 控制台会明确提示“logcat 不可用”，并回退到应用自身日志。
 */
object LogcatBridge {

    private const val CAPACITY = 5000

    private val lines = ArrayDeque<String>(CAPACITY)
    private val lock = Any()
    private val running = AtomicBoolean(false)
    private val _version = MutableStateFlow(0L)
    val version: StateFlow<Long> = _version.asStateFlow()

    @Volatile
    private var process: java.lang.Process? = null

    @Volatile
    var lastError: String? = null
        private set

    val isRunning: Boolean get() = running.get() && process?.isAlive == true

    fun lineCount(): Int = synchronized(lock) { lines.size }

    fun snapshot(limit: Int = CAPACITY): List<String> = synchronized(lock) {
        if (lines.size <= limit) lines.toList() else lines.drop(lines.size - limit)
    }

    fun start(level: Char = 'V') {
        if (isRunning) return
        try {
            val cmd = arrayOf(
                "logcat", "-v", "threadtime",
                "--pid=${android.os.Process.myPid()}",
                "-T", "1",
                "*:$level"
            )
            val p = ProcessBuilder(*cmd).redirectErrorStream(true).start()
            process = p
            running.set(true)
            lastError = null
            Thread({ pump(p) }, "qf-logcat").apply { isDaemon = true }.start()
        } catch (t: Throwable) {
            running.set(false)
            lastError = t.message ?: t.javaClass.simpleName
            QfLog.w("Logcat", "启动 logcat 捕获失败: $lastError")
        }
    }

    fun stop() {
        running.set(false)
        runCatching { process?.destroy() }
        process = null
    }

    fun clear() {
        synchronized(lock) { lines.clear() }
        _version.value = System.nanoTime()
    }

    private fun pump(p: java.lang.Process) {
        try {
            BufferedReader(InputStreamReader(p.inputStream)).use { reader ->
                var count = 0
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    synchronized(lock) {
                        if (lines.size >= CAPACITY) lines.pollFirst()
                        lines.addLast(line)
                    }
                    count++
                    // 每 8 行推一次版本号，减少 StateFlow 更新压力。
                    if (count % 8 == 0) _version.value = System.nanoTime()
                }
            }
            // 进程退出：若一行都没读到，说明该 ROM 不支持按 pid 读取。
            if (lineCount() == 0) lastError = "设备不允许读取 logcat（可能被 ROM 限制）"
        } catch (t: Throwable) {
            lastError = t.message ?: "读取中断"
        } finally {
            running.set(false)
            _version.value = System.nanoTime()
        }
    }

    /** 一次性抓取当前进程最近日志（用于崩溃快照/导出）。 */
    fun dump(tail: Int = 800): String = runCatching {
        val p = ProcessBuilder("logcat", "-d", "-v", "threadtime", "--pid=${android.os.Process.myPid()}", "-t", tail.toString())
            .redirectErrorStream(true)
            .start()
        val text = p.inputStream.bufferedReader().use { it.readText() }
        p.waitFor()
        text
    }.getOrElse { "logcat dump 失败: ${it.message}" }
}