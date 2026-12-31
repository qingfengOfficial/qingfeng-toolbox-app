package com.toolbox.allinone.life

import android.content.Context
import android.os.Handler
import android.os.HandlerThread
import com.whl.quickjs.android.QuickJSLoader
import com.whl.quickjs.wrapper.QuickJSContext
import java.io.Closeable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONObject

/**
 * R79：直接移植 SylarLong/iztro 2.6.5（MIT）的 UMD 构建产物。
 * 脚本原样存放于 assets/life/iztro-2.6.5.min.js，仅在 QuickJS 中执行排盘并取回 JSON；
 * Kotlin 层不做紫微算法改写，避免与上游结果漂移。
 */
class ZiweiEngine(context: Context) : Closeable {
    private val appContext = context.applicationContext
    private val initLock = Any()
    @Volatile private var thread: HandlerThread? = null
    @Volatile private var handler: Handler? = null
    @Volatile private var jsContext: QuickJSContext? = null

    private fun <T> onJsThread(h: Handler, block: () -> T): T {
        val latch = CountDownLatch(1)
        val value = AtomicReference<T?>()
        val error = AtomicReference<Throwable?>()
        if (!h.post {
                try {
                    value.set(block())
                } catch (t: Throwable) {
                    error.set(t)
                } finally {
                    latch.countDown()
                }
            }
        ) {
            throw IllegalStateException("QuickJS 线程已停止")
        }
        if (!latch.await(20, TimeUnit.SECONDS)) throw IllegalStateException("紫微排盘计算超时")
        error.get()?.let { throw it }
        @Suppress("UNCHECKED_CAST")
        return value.get() as T
    }

    private fun ensureReady(): Triple<Handler, QuickJSContext, String> {
        synchronized(initLock) {
            val existing = handler
            val ctx = jsContext
            if (existing != null && ctx != null) {
                val version = onJsThread(existing) { ctx.evaluate("typeof iztro !== 'undefined' && iztro.version ? iztro.version : ''") as? String }
                if (!version.isNullOrBlank()) return Triple(existing, ctx, version)
            }
            close()
            QuickJSLoader.init()
            val jsThread = HandlerThread("QuickJS-Ziwei").also { it.start() }
            val h = Handler(jsThread.looper)
            val created = onJsThread(h) { QuickJSContext.create() }
            onJsThread(h) {
                created.setConsole(object : QuickJSContext.Console {
                    override fun error(str: String) = Unit
                    override fun info(str: String) = Unit
                    override fun log(str: String) = Unit
                    override fun warn(str: String) = Unit
                })
                // UMD 尾部以 self 作为全局对象；QuickJS 没有浏览器 self，先映射到 globalThis。
                created.evaluate("var self = globalThis; var window = globalThis;", "iztro-bootstrap.js")
            }
            val script = appContext.assets.open("life/iztro-2.6.5.min.js").bufferedReader(Charsets.UTF_8).use { it.readText() }
            onJsThread(h) { created.evaluate(script, "iztro-2.6.5.min.js") }
            val version = onJsThread(h) {
                created.evaluate("typeof iztro !== 'undefined' && iztro.version ? iztro.version : ''") as? String
            } ?: ""
            if (version.isBlank()) {
                runCatching { onJsThread(h) { created.destroy() } }
                jsThread.quitSafely()
                throw IllegalStateException("iztro 脚本加载失败")
            }
            thread = jsThread
            handler = h
            jsContext = created
            return Triple(h, created, version)
        }
    }

    /** 用公历生日与 0..12 时辰序号排盘；targetDate 为 yyyy-M-d 的流年日期。 */
    @Synchronized
    fun chart(
        year: Int,
        month: Int,
        day: Int,
        timeIndex: Int,
        gender: String,
        fixLeap: Boolean,
        targetDate: String,
    ): JSONObject {
        val (h, ctx, _) = ensureReady()
        val date = JSONObject.quote("$year-$month-$day")
        val genderJs = JSONObject.quote(if (gender == "女") "女" else "男")
        val targetJs = JSONObject.quote(targetDate)
        val script = """
            (function () {
              var astrolabe = iztro.astro.bySolar($date, ${timeIndex.coerceIn(0, 12)}, $genderJs, ${if (fixLeap) "true" else "false"}, 'zh-CN');
              var h = null;
              try { h = astrolabe.horoscope($targetJs); } catch (e) { h = null; }
              function stars(list) {
                return (list || []).map(function (s) {
                  return {name: s.name || '', brightness: s.brightness || '', mutagen: s.mutagen || ''};
                });
              }
              function stage(v) {
                if (!v) return null;
                return {
                  name: v.name || '',
                  heavenlyStem: v.heavenlyStem || '',
                  earthlyBranch: v.earthlyBranch || '',
                  mutagen: v.mutagen || [],
                  palaceNames: v.palaceNames || [],
                  index: typeof v.index === 'number' ? v.index : -1
                };
              }
              return JSON.stringify({
                version: iztro.version || '',
                solarDate: astrolabe.solarDate || '',
                lunarDate: astrolabe.lunarDate || '',
                chineseDate: astrolabe.chineseDate || '',
                time: astrolabe.time || '',
                timeRange: astrolabe.timeRange || '',
                gender: astrolabe.gender || '',
                sign: astrolabe.sign || '',
                zodiac: astrolabe.zodiac || '',
                soul: astrolabe.soul || '',
                body: astrolabe.body || '',
                fiveElementsClass: astrolabe.fiveElementsClass || '',
                soulPalaceBranch: astrolabe.earthlyBranchOfSoulPalace || '',
                bodyPalaceBranch: astrolabe.earthlyBranchOfBodyPalace || '',
                palaces: (astrolabe.palaces || []).map(function (p) {
                  return {
                    index: p.index,
                    name: p.name || '',
                    isBodyPalace: !!p.isBodyPalace,
                    isOriginalPalace: !!p.isOriginalPalace,
                    heavenlyStem: p.heavenlyStem || '',
                    earthlyBranch: p.earthlyBranch || '',
                    majorStars: stars(p.majorStars),
                    minorStars: stars(p.minorStars),
                    adjectiveStars: stars(p.adjectiveStars),
                    changsheng12: p.changsheng12 || '',
                    boshi12: p.boshi12 || '',
                    jiangqian12: p.jiangqian12 || '',
                    suiqian12: p.suiqian12 || '',
                    decadal: p.decadal && p.decadal.range ? (p.decadal.range[0] + '-' + p.decadal.range[1]) : '',
                    ages: p.ages || []
                  };
                }),
                horoscope: h ? {
                  solarDate: h.solarDate || '',
                  lunarDate: h.lunarDate || '',
                  decadal: stage(h.decadal),
                  yearly: stage(h.yearly),
                  age: stage(h.age),
                  monthly: stage(h.monthly),
                  daily: stage(h.daily),
                  hourly: stage(h.hourly)
                } : null
              });
            })()
        """.trimIndent()
        val raw = onJsThread(h) { ctx.evaluate(script, "ziwei-chart.js") } as? String
            ?: throw IllegalStateException("紫微排盘未返回 JSON")
        return JSONObject(raw)
    }

    override fun close() {
        synchronized(initLock) {
            val h = handler
            val ctx = jsContext
            val t = thread
            handler = null
            jsContext = null
            thread = null
            if (h != null && ctx != null) {
                runCatching {
                    h.post {
                        runCatching { ctx.destroy() }
                        t?.quitSafely()
                    }
                }
            } else {
                t?.quitSafely()
            }
        }
    }
}