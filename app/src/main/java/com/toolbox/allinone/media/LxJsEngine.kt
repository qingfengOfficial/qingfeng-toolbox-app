package com.toolbox.allinone.media

import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Base64
import com.whl.quickjs.android.QuickJSLoader
import com.whl.quickjs.wrapper.JSCallFunction
import com.whl.quickjs.wrapper.JSObject
import com.whl.quickjs.wrapper.QuickJSContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import org.json.JSONObject
import org.json.JSONArray
import java.io.BufferedReader
import java.math.BigInteger
import java.net.URL
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.SecureRandom
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap

/**
 * LX 音源 JS 引擎桥接层 —— 基于 QuickJS-Android-Wrapper（提取自 MobMusic APK）。
 *
 * 关键差异（vs taoweiji quickjs-android）：
 * - wrapper 的 evaluate 每次执行后驱动 JS_ExecutePendingJob → async/await 微任务能跑（屿溪/K×H 脚本正常取链）。
 * - wrapper 强制单线程（checkSameThread 抛异常）→ 所有 JS 操作通过 HandlerThread post 串行执行。
 * - JSFunction.call(Object...) 是标准多参数语义 → 无 taoweiji 的 JSArray 单参黑盒。
 */
class LxJsEngine : AutoCloseable {

    data class LxSourceMeta(
        val id: String,
        val name: String,
        val type: String,
        val actions: List<String>,
        val qualitys: List<String>,
    )

    private var context: QuickJSContext? = null
    private var jsThread: HandlerThread? = null
    private var jsHandler: Handler? = null
    private val engineLock = Mutex()
    /** Serialize action lifetimes per engine so JS async continuations keep the correct trace context. */
    private val sourceActionLock = Mutex()
    /** 当前持有 sourceActionLock 的取链请求，用于日志定位“谁把锁占满了 6-8 秒”。 */
    @Volatile private var actionOwnerTrace: String? = null
    @Volatile private var actionOwnerAction: String? = null
    @Volatile private var actionOwnerSince: Long = 0L
    private val lastOutcomes = ConcurrentHashMap<String, String>()
    /** 引擎级协程作用域（替代 GlobalScope，随 close 取消，防泄漏） */
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var loadedScriptFingerprint: String? = null

    /** JS setTimeout 回调句柄：id → Runnable，供 clear_timeout 真正取消（原先“已忽略”）。 */
    private val timeoutCallbacks = ConcurrentHashMap<String, Runnable>()

    @Volatile
    var lastSources: List<LxSourceMeta> = emptyList()
        private set

    @Volatile
    var initError: String? = null
        private set

    /** 桥接密钥。 */
    private val bridgeKey: String = "qf_lx_" + System.currentTimeMillis().toString(16)

    /** JS 桥接层（完整版：request 走 Java HTTP + md5 同步 + inited 捕获）。 */
    private val bridgeJs = """
        (function() {
        'use strict'
        const _KEY = '__BRIDGE_KEY__'
        const EVENT_NAMES = { request: 'request', inited: 'inited' }
        const events = { request: null }
        const _callbacks = {}
        let _seq = 0
        // Java → JS 回调（HTTP 完成/失败）。wrapper 的 call(Object...) 传标准多参数。
        globalThis.__lx_js_call__ = function(id, ok, errMsg, bodyText, statusCode, headersJson) {
          const cb = _callbacks[id]
          if (!cb) { return }
          delete _callbacks[id]
          const code = Number(statusCode) || 0
          // 只有网络层失败（无 HTTP 状态码）才 reject。429/403/404/5xx 都是有效 HTTP 响应，
          // 必须把 statusCode/ok/body 交给 LX 脚本，让脚本按平台规则决定是否重试或降级。
          if (code <= 0) { try { cb(new Error(errMsg || 'network request failed'), null, null) } catch(e){}; return }
          let body = bodyText
          try { body = JSON.parse(bodyText) } catch (e) {}
          let headers = {}
          try { headers = JSON.parse(headersJson || '{}') } catch (e) {}
          try { cb(null, { statusCode: code, ok: !!ok, statusMessage: '', headers: headers, body: body }, body) } catch(e){}
        }
        const request = (url, options, callback) => {
          const opts = options || {}
          const cb = typeof callback === 'function' ? callback : function(){}
          const id = String(++_seq)
          _callbacks[id] = cb
          let aborted = false
          const headers = Object.assign({}, opts.headers || {})
          let body = opts.body == null ? null : (typeof opts.body === 'string' ? opts.body : JSON.stringify(opts.body))
          if (body == null && opts.form && typeof opts.form === 'object') {
            body = Object.keys(opts.form).map(k => encodeURIComponent(k) + '=' + encodeURIComponent(String(opts.form[k] == null ? '' : opts.form[k]))).join('&')
            if (!Object.keys(headers).some(k => k.toLowerCase() === 'content-type')) headers['Content-Type'] = 'application/x-www-form-urlencoded'
          }
          if (body == null && opts.formData && typeof opts.formData === 'object') {
            const boundary = '----QFLX' + String(Date.now()) + String(++_seq)
            const fields = []
            Object.keys(opts.formData).forEach(k => {
              const v = opts.formData[k]
              if (v == null || typeof v === 'object') return
              fields.push('--' + boundary + '\r\nContent-Disposition: form-data; name="' + String(k).replace(/["\r\n]/g, '') + '"\r\n\r\n' + String(v) + '\r\n')
            })
            fields.push('--' + boundary + '--\r\n')
            body = fields.join('')
            if (!Object.keys(headers).some(k => k.toLowerCase() === 'content-type')) headers['Content-Type'] = 'multipart/form-data; boundary=' + boundary
          }
          globalThis.__lx_native__(_KEY, 'request', JSON.stringify({
            requestKey: id,
            url: String(url),
            traceId: String(globalThis.__lx_active_trace_id__ || ''),
            options: {
              method: opts.method || 'get',
              headers: headers,
              body: body,
              timeout: (typeof opts.timeout === 'number' && opts.timeout > 0) ? Math.min(opts.timeout, 60000) : 0
            }
          }))
          return { abort: function() {
            if (aborted) return
            aborted = true
            delete _callbacks[id]
            globalThis.__lx_native__(_KEY, 'cancel_request', JSON.stringify({ requestKey: id }))
          } }
        }
        // setTimeout/clearTimeout 桥（MobMusic preload 同款）：native 定时器，脚本限流/重试依赖
        const _timers = {}
        let _timerSeq = 0
        const _setTimeout = (callback, ms) => {
          if (typeof callback !== 'function') throw new Error('callback required a function')
          const id = String(++_timerSeq)
          _timers[id] = callback
          globalThis.__lx_native__(_KEY, 'set_timeout', JSON.stringify({ id: id, ms: (typeof ms === 'number' && ms >= 0) ? Math.floor(ms) : 0 }))
          return id
        }
        const _clearTimeout = (id) => {
          delete _timers[id]
          globalThis.__lx_native__(_KEY, 'clear_timeout', JSON.stringify({ id: id }))
        }
        globalThis.__lx_js_timeout__ = function(id) {
          const cb = _timers[id]
          if (!cb) return
          delete _timers[id]
          try { cb() } catch(e) { console.error('timer ' + e) }
        }
        globalThis.setTimeout = _setTimeout
        globalThis.clearTimeout = _clearTimeout
        const on = (eventName, handler) => {
          if (eventName !== EVENT_NAMES.request) return Promise.reject(new Error('unsupported event: ' + eventName))
          events.request = handler
          return Promise.resolve()
        }
        let _inited = false
        const send = (eventName, data) => new Promise(function(resolve, reject) {
          if (eventName === EVENT_NAMES.inited) {
            if (_inited) return reject(new Error('already inited'))
            _inited = true
            globalThis.__lx_native__(_KEY, 'inited', JSON.stringify({ info: data }))
            resolve()
          } else reject(new Error('unsupported send: ' + eventName))
        })
        // LX Mobile 风格的 Buffer/crypto 兼容层。二进制内容由 native Base64 桥传输，
        // 避免把任意字节误当 UTF-8 字符串，网易云/酷我脚本的签名与编码才能保持一致。
        const _native = (action, value) => globalThis.__lx_native__(_KEY, action, value == null ? '' : String(value))
        const _bytesFromB64 = value => {
          const raw = _native('b64_decode_bytes', JSON.stringify({ value: String(value || '') }))
          try { return JSON.parse(raw || '[]').map(v => Number(v) & 255) } catch(e) { return [] }
        }
        const _bytesToB64 = value => _native('b64_encode_bytes', JSON.stringify({ bytes: Array.from(value || [], v => Number(v) & 255) })) || ''
        const _utf8Bytes = value => {
          const raw = unescape(encodeURIComponent(String(value)))
          const out = new Array(raw.length)
          for (let i = 0; i < raw.length; i++) out[i] = raw.charCodeAt(i) & 255
          return out
        }
        const _utf8String = value => {
          const bytes = Array.from(value || [], v => Number(v) & 255)
          let encoded = ''
          for (let i = 0; i < bytes.length; i++) encoded += '%' + bytes[i].toString(16).padStart(2, '0')
          try { return decodeURIComponent(encoded) } catch(e) { return bytes.map(v => String.fromCharCode(v)).join('') }
        }
        const _makeBuffer = value => {
          const out = new Uint8Array(Array.from(value || [], v => Number(v) & 255))
          out.toString = function(encoding) { return _bufToString(this, encoding || 'utf8') }
          return out
        }
        const _bufToString = (buf, format) => {
          const bytes = Array.from(buf || [], v => Number(v) & 255)
          switch (String(format || 'utf8').toLowerCase()) {
            case 'hex': return bytes.map(v => v.toString(16).padStart(2, '0')).join('')
            case 'base64': return _bytesToB64(bytes)
            case 'binary': return bytes.map(v => String.fromCharCode(v)).join('')
            case 'utf-8':
            case 'utf8':
            default: return _utf8String(bytes)
          }
        }
        const _bufferFrom = (input, encoding) => {
          const enc = String(encoding || 'utf8').toLowerCase()
          if (Array.isArray(input) || (input && ArrayBuffer.isView(input))) return _makeBuffer(input)
          if (typeof input !== 'string') throw new Error('Unsupported buffer input')
          if (enc === 'base64') return _makeBuffer(_bytesFromB64(input))
          if (enc === 'hex') {
            const clean = input.replace(/\s+/g, '')
            if (clean.length % 2) throw new Error('Invalid hex string')
            const out = []
            for (let i = 0; i < clean.length; i += 2) out.push(parseInt(clean.slice(i, i + 2), 16))
            return _makeBuffer(out)
          }
          if (enc === 'binary') {
            const out = []
            for (let i = 0; i < input.length; i++) out.push(input.charCodeAt(i) & 255)
            return _makeBuffer(out)
          }
          return _makeBuffer(_utf8Bytes(input))
        }
        const _dataToB64 = value => {
          if (typeof value === 'string') return _native('str2b64', value) || ''
          if (Array.isArray(value) || (value && ArrayBuffer.isView(value))) return _bytesToB64(value)
          throw new Error('data type error: ' + typeof value)
        }
        const _md5 = value => {
          if (typeof value !== 'string') throw new Error('param required a string')
          const result = _native('md5', encodeURIComponent(value))
          return typeof result === 'string' ? result : ''
        }
        const _aesEncrypt = (buffer, mode, key, iv) => {
          const cipherMode = String(mode || '').toLowerCase()
          let nativeMode = ''
          if (cipherMode === 'aes-128-cbc') nativeMode = 'AES/CBC/PKCS5Padding'
          else if (cipherMode === 'aes-128-ecb') nativeMode = 'AES/ECB/NoPadding'
          else throw new Error('unsupported AES mode: ' + cipherMode)
          const payload = JSON.stringify({ data: _dataToB64(buffer), key: _dataToB64(key), iv: nativeMode.indexOf('/CBC/') >= 0 ? _dataToB64(iv || '') : '', mode: nativeMode })
          const result = _native('aes_b64', payload)
          if (!result) throw new Error('AES encryption failed')
          return _bufferFrom(result, 'base64')
        }
        const _rsaEncrypt = (buffer, key, legacyExponent) => {
          if (typeof key !== 'string') throw new Error('Invalid RSA key')
          if (legacyExponent != null) {
            const legacy = _native('rsa', JSON.stringify({ data: String(buffer), modulus: String(key), exponent: String(legacyExponent) }))
            return legacy || ''
          }
          const pem = key.replace(/-----BEGIN PUBLIC KEY-----|-----END PUBLIC KEY-----|\s+/g, '')
          const result = _native('rsa_public_b64', JSON.stringify({ data: _dataToB64(buffer), key: pem }))
          if (!result) throw new Error('RSA encryption failed')
          return _bufferFrom(result, 'base64')
        }
        const _randomBytes = size => {
          const n = Math.max(0, Math.min(65536, Math.floor(Number(size) || 0)))
          const raw = _native('random_bytes', JSON.stringify({ size: n }))
          try { return _makeBuffer(JSON.parse(raw || '[]')) } catch(e) { return _makeBuffer([]) }
        }
        const _buffer = {
          from: _bufferFrom,
          bufToString: _bufToString,
          alloc: (size, fill) => _makeBuffer(new Array(Math.max(0, Math.min(65536, Number(size) || 0))).fill(Number(fill) & 255)),
          allocUnsafe: size => _makeBuffer(new Array(Math.max(0, Math.min(65536, Number(size) || 0))).fill(0)),
          concat: list => _makeBuffer((list || []).reduce((all, item) => all.concat(Array.from(item || [])), [])),
          isBuffer: value => value instanceof Uint8Array,
          byteLength: value => _utf8Bytes(String(value)).length,
        }
        const utils = {
          crypto: { md5: _md5, aesEncrypt: _aesEncrypt, rsaEncrypt: _rsaEncrypt, randomBytes: _randomBytes },
          buffer: _buffer,
        }
        // 部分打包脚本会直接访问 Buffer；保持 Buffer 与 utils.buffer 同一套字节语义。
        globalThis.Buffer = _buffer
        globalThis.btoa = value => _bytesToB64(Array.from(String(value), ch => ch.charCodeAt(0) & 255))
        globalThis.atob = value => _bytesFromB64(String(value)).map(v => String.fromCharCode(v)).join('')
        globalThis.lx = {
          EVENT_NAMES: EVENT_NAMES,
          request: request,
          on: on,
          send: send,
          utils: utils,
          version: '2.0.0',
          env: 'mobile',
          currentScriptInfo: { id: 'qf', name: 'qf', description: '', version: '1.0', author: '', homepage: '', rawScript: '' },
        }
        globalThis.__lx_get_request_handler__ = function() { return events.request }
        // LX script actions share one promise bridge. musicUrl/pic return URL strings;
        // lyric returns the structured LX lyric object. The native side validates each shape.
        globalThis.__lx_call_async__ = function(id, req) {
          const h = events.request
          if (!h) return null
          const action = req && req.action ? String(req.action) : ''
          const previousTrace = String(globalThis.__lx_active_trace_id__ || '')
          globalThis.__lx_active_trace_id__ = String(req && req._qfTraceId || previousTrace || '')
          const restoreTrace = () => { globalThis.__lx_active_trace_id__ = previousTrace }
          const finish = value => {
            let result = null
            try {
              if (action === 'musicUrl' || action === 'pic') {
                if (typeof value === 'string' && value.length <= 2048 && /^https?:\/\//i.test(value.trim())) result = value.trim()
                else if (value && typeof value === 'object' && typeof value.url === 'string' && /^https?:\/\//i.test(value.url.trim())) {
                  // 有的源（如 QMCv2 系）返回 { url, ekey, qmc2_ekey, format } 对象；桥接只认字符串，
                  // 这里打包成 JSON 交原生判定：带加密标记时不当作可播地址，避免把 .qmc2 当音频播。
                  const enc = Boolean(value.qmc2_ekey) || Boolean(value.ekey) || value.encrypted === true
                  result = JSON.stringify({ url: value.url.trim(), encrypted: enc })
                }
              } else if (action === 'lyric') {
                if (value && typeof value === 'object' && typeof value.lyric === 'string' && value.lyric.length <= 51200 && (value.lyric.trim().length > 0 || (typeof value.lxlyric === 'string' && value.lxlyric.trim().length > 0))) {
                  result = JSON.stringify({
                    lyric: value.lyric,
                    tlyric: (typeof value.tlyric === 'string' && value.tlyric.length <= 5120) ? value.tlyric : '',
                    rlyric: (typeof value.rlyric === 'string' && value.rlyric.length <= 5120) ? value.rlyric : '',
                    lxlyric: (typeof value.lxlyric === 'string' && value.lxlyric.length <= 8192) ? value.lxlyric : ''
                  })
                }
              }
            } catch(e) { result = null }
            globalThis.__lx_native__(_KEY, 'async_result', JSON.stringify({ id: id, result: result }))
            restoreTrace()
          }
          try {
            Promise.resolve(h.call(globalThis.lx, req)).then(finish, err => {
              try { console.error(action + ' rejected: ' + String(err && (err.stack || err.message || err))) } catch(e) {}
              globalThis.__lx_native__(_KEY, 'async_result', JSON.stringify({ id: id, result: null }))
              restoreTrace()
            })
            return null
          } catch (e) {
            try { console.error(action + ' failed: ' + String(e && (e.stack || e.message || e))) } catch(ignore) {}
            globalThis.__lx_native__(_KEY, 'async_result', JSON.stringify({ id: id, result: null }))
            restoreTrace()
            return null
          }
        }
        })()
    """.trimIndent()
        .replace("__BRIDGE_KEY__", bridgeKey)

    /** 取链结果槽 id 生成器：每次 resolveMusicUrl 分配唯一 id，结果写 __lx_async_result_<id>，并发不互踩。 */
    private val asyncSeq = java.util.concurrent.atomic.AtomicLong(0)
    /** 仿 MobMusic 事件驱动：id → CompletableFuture，JS 取链完成后主动回调完成（不再轮询读槽，避免并发互踩） */
    private val asyncResultMap = ConcurrentHashMap<String, CompletableFuture<String?>>()
    /** async slot -> playback trace, retained until result/timeout/cancellation cleanup. */
    private val asyncActionTraceIds = ConcurrentHashMap<String, String>()

    /** JS 音源会依赖多跳请求之间的 Cookie（登录态、会话 token、风控 cookie）。按 host 隔离，
     * 不把一个站点的 Cookie 泄露给其它域名。 */
    private val cookieJar = ConcurrentHashMap<String, ConcurrentHashMap<String, String>>()

    /**
     * LX source HTTP is isolated from account/network clients. Redirects are handled manually so
     * explicit Cookie/Authorization headers cannot leak to a different origin.
     */
    private val lxHttpClient = OkHttpClient.Builder()
        .followRedirects(false)
        .followSslRedirects(false)
        .retryOnConnectionFailure(true)
        .build()
    private val activeHttpCalls = ConcurrentHashMap<String, Call>()
    private val activeHttpTraceIds = ConcurrentHashMap<String, String>()
    private val activeHttpRequestKeys = ConcurrentHashMap.newKeySet<String>()
    private val cancelledHttpRequestKeys = ConcurrentHashMap.newKeySet<String>()
    private data class HostRateLimit(val untilElapsedMs: Long)

    private companion object {
        /** 所有 QuickJS 引擎共享 host 冷却，避免同一平台被多个自定义脚本同时重复轰炸。 */
        val hostRateLimits = ConcurrentHashMap<String, HostRateLimit>()
        const val MAX_LX_HTTP_REDIRECTS = 8
        const val MAX_LX_HTTP_BODY_BYTES = 4 * 1024 * 1024
        const val DEFAULT_LX_HTTP_TIMEOUT_MS = 12_000L
        const val DEFAULT_RATE_LIMIT_COOLDOWN_SECONDS = 15L
        const val MAX_RATE_LIMIT_COOLDOWN_SECONDS = 120L
        const val MAX_RATE_LIMIT_HOSTS = 128
    }

    /** 在 JS 线程同步执行一段代码，返回结果（wrapper 强制单线程）。 */
    private fun <T> onJsThread(block: () -> T): T? {
        val handler = jsHandler ?: return null
        // 【ANR 防护】绝不在主线程同步等 JS 线程：JS 线程一忙（如 init 正在 evaluate 脚本），
        // 下方有界等待会把主线程挂住最多 5s，直接触发 ANR。
        // 主线程调用一律降级为“只派发不等结果”，调用方不应期望拿到返回值。
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
            MusicLog.e("lx", "onJsThread 被主线程调用，已降级为异步派发（不阻塞主线程）")
            handler.post { runCatching { block() } }
            return null
        }
        var result: T? = null
        var err: Throwable? = null
        val completed = java.util.concurrent.CountDownLatch(1)
        val posted = try {
            handler.post {
                try {
                    result = block()
                } catch (e: Throwable) {
                    err = e
                } finally {
                    // CountDownLatch 建立工作线程写入 result/err 与调用线程读取之间的 happens-before。
                    completed.countDown()
                }
            }
        } catch (e: Throwable) {
            err = e
            false
        }
        if (!posted) {
            throw IllegalStateException("QuickJS handler 已停止，无法派发任务", err)
        }
        // 有界等待（最多 5s）；不再依赖未同步的局部 Boolean + notify/wait 时序。
        val finished = try {
            completed.await(5, TimeUnit.SECONDS)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            throw e
        }
        if (!finished) {
            MusicLog.e("lx", "QuickJS 线程任务等待超时")
            return null
        }
        err?.let { throw it }
        return result
    }

    /**
     * 加载并执行 LX 脚本，捕获 inited 握手的源清单。
     */
    suspend fun init(script: String): List<LxSourceMeta> = engineLock.withLock {
        val fp = MessageDigest.getInstance("SHA-256")
            .digest(script.toByteArray(Charsets.UTF_8))
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
        if (loadedScriptFingerprint == fp && context != null) {
            return@withLock lastSources
        }
        val result = withContext(Dispatchers.Default) {
            try {
                closeQuietly()
                        // 初始化 wrapper 引擎（加载 libquickjs-android-wrapper.so）
                QuickJSLoader.init()
                jsThread = HandlerThread("QuickJS-Lx").also { it.start() }
                jsHandler = Handler(jsThread!!.looper)
                val captured = mutableListOf<LxSourceMeta>()
                val ctx = onJsThread { QuickJSContext.create() } ?: throw IllegalStateException("QuickJSContext.create 返回 null")
                context = ctx
                // 关键：wrapper 引擎必须显式挂 console.stdout，否则脚本里 console.log/error 会抛
                // UnhandledPromiseRejectionException（console.js:239 stdout 未设置）→ init 失败 → 取链全 null
                onJsThread {
                    ctx.setConsole(object : QuickJSContext.Console {
                        override fun error(str: String) = MusicLog.e("lx", "console.error: $str")
                        override fun info(str: String) = MusicLog.d("lx", "console.info: $str")
                        override fun log(str: String) = MusicLog.d("lx", "console.log: $str")
                        override fun warn(str: String) = MusicLog.i("lx", "console.warn: $str")
                    })
                }
                // 注册 native 入口 __lx_native__：JSCallFunction 由 wrapper 标准 varargs 调用
                onJsThread {
                    val g = ctx.getGlobalObject()
                    g.setProperty("__lx_native__", JSCallFunction { args ->
                        val key = args.getOrNull(0) as? String ?: return@JSCallFunction null
                        val action = args.getOrNull(1) as? String ?: return@JSCallFunction null
                        val dataRaw = args.getOrNull(2) as? String
                        if (key != bridgeKey) null
                        else {
                            if (action == "inited") {
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    val info = obj.optJSONObject("info")
                                    val srcObj = info?.optJSONObject("sources") ?: return@runCatching
                                    captured.clear()
                                    val keys = srcObj.keys()
                                    while (keys.hasNext()) {
                                        val k = keys.next()
                                        val meta = srcObj.optJSONObject(k) ?: continue
                                        captured.add(
                                            LxSourceMeta(
                                                id = k,
                                                name = meta.optString("name").ifBlank { k },
                                                type = meta.optString("type").ifBlank { "music" },
                                                actions = (meta.optJSONArray("actions")?.let { arr ->
                                                    (0 until arr.length()).mapNotNull { arr.optString(it).ifBlank { null } }
                                                } ?: emptyList()),
                                                qualitys = (meta.optJSONArray("qualitys")?.let { arr ->
                                                    (0 until arr.length()).mapNotNull { arr.optString(it).ifBlank { null } }
                                                } ?: emptyList()),
                                            )
                                        )
                                    }
                                }
                                null
                            } else if (action == "request") {
                                if (dataRaw != null) {
                                    runCatching {
                                        val obj = JSONObject(dataRaw)
                                        val requestKey = obj.optString("requestKey")
                                        val traceId = obj.optString("traceId")
                                        if (requestKey.isNotBlank() && traceId.isNotBlank()) activeHttpTraceIds[requestKey] = traceId
                                        val url = obj.optString("url")
                                        val opts = obj.optJSONObject("options") ?: JSONObject()
                                        val method = opts.optString("method").ifBlank { "get" }.uppercase()
                                        val headers = opts.optJSONObject("headers")
                                        val body = opts.optString("body").ifBlank { null }
                                        val timeoutMs = opts.optInt("timeout", 0)
                                        // 请求键先登记，覆盖 JS 立即 abort 与 IO 协程尚未启动之间的竞态。
                                        if (requestKey.isNotBlank()) activeHttpRequestKeys.add(requestKey)
                                        // 引擎级作用域（随引擎 close 自动取消，不再 GlobalScope 泄漏）
                                        engineScope.launch {
                                            val (status, text, respHeaders) = httpRequest(
                                                requestKey = requestKey,
                                                url = url,
                                                method = method,
                                                headers = headers,
                                                body = body,
                                                timeoutMs = timeoutMs,
                                                traceId = traceId,
                                            )
                                            MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} HTTP完成 host=${runCatching { URL(url).host }.getOrDefault("?")} method=$method status=$status bodyLen=${text.length}")
                                            engineLock.withLock {
                                                if (context !== ctx) {
                                                    MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} HTTP回调丢弃 engine已重载")
                                                    return@withLock
                                                }
                                                runCatching {
                                                    // wrapper：JSFunction.call(Object...) 标准多参数，无 JSArray 黑盒
                                                    val ok = status in 200..299
                                                    val errMsg = if (ok) "" else "HTTP $status"
                                                    val headersJson = JSONObject(respHeaders).toString()
                                                    onJsThread {
                                                        val g = ctx.getGlobalObject()
                                                        val fn = g.getJSFunction("__lx_js_call__")
                                                        if (fn != null) {
                                                            fn.call(requestKey, ok, errMsg, text, status, headersJson)
                                                        }
                                                    }
                                                    MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} HTTP回调已调JS ok=$ok status=$status")
                                                }.onFailure { e ->
                                                    MusicLog.e("lx", "trace=${traceId.ifBlank { "-" }} HTTP回调异常 type=${e.javaClass.simpleName}")
                                                }
                                            }
                                        }
                                    }
                                }
                                null
                            } else if (action == "cancel_request") {
                                if (dataRaw != null) {
                                    runCatching {
                                        val requestKey = JSONObject(dataRaw).optString("requestKey")
                                        val traceId = activeHttpTraceIds[requestKey].orEmpty()
                                        if (requestKey.isNotBlank() && requestKey in activeHttpRequestKeys) {
                                            cancelledHttpRequestKeys.add(requestKey)
                                            activeHttpCalls[requestKey]?.cancel()
                                        }
                                        MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} cancel_request active=${activeHttpCalls.containsKey(requestKey)}")
                                    }
                                }
                                null
                            } else if (action == "set_timeout") {
                                if (dataRaw != null) {
                                    runCatching {
                                        val obj = JSONObject(dataRaw)
                                        val id = obj.optString("id")
                                        val ms = obj.optLong("ms", 0L).coerceIn(0L, 60_000L)
                                        // 【ANR 修复】原实现在主 Looper 上 postDelayed，回调内再 onJsThread
                                        // 同步等 JS 线程（最长 5s）→ JS 线程一忙主线程就挂住 → ANR。
                                        // 现改为派发到 JS 线程自己的 handler，到点后直接在 JS 线程调用，
                                        // 零主线程参与、零跨线程同步等待。
                                        val task = Runnable {
                                            timeoutCallbacks.remove(id)
                                            if (context === ctx) {
                                                runCatching {
                                                    val g = ctx.getGlobalObject()
                                                    val fn = g.getJSFunction("__lx_js_timeout__")
                                                    if (fn != null) fn.call(id)
                                                }.onFailure { e ->
                                                    MusicLog.e("lx", "set_timeout 回调异常 ${e.javaClass.simpleName}: ${e.message}")
                                                }
                                            }
                                        }
                                        // 同 id 重新设定：先作废旧句柄（对齐 JS setTimeout 的覆盖语义）
                                        timeoutCallbacks.put(id, task)?.let { jsHandler?.removeCallbacks(it) }
                                        jsHandler?.postDelayed(task, ms)
                                    }
                                }
                                null
                            } else if (action == "clear_timeout") {
                                if (dataRaw != null) {
                                    runCatching {
                                        val obj = JSONObject(dataRaw)
                                        val id = obj.optString("id")
                                        // 【修复】原先「无精确取消句柄，已忽略」，定时器永远停不掉。
                                        timeoutCallbacks.remove(id)?.let { jsHandler?.removeCallbacks(it) }
                                        MusicLog.d("lx", "clear_timeout id=$id")
                                    }
                                }
                                null
                            } else if (action == "md5") {
                                // LX 协议要求 JS 侧先 encodeURIComponent，再交给 native 做 MD5。
                                NcmCrypto.md5Hex(dataRaw ?: "")
                            } else if (action == "str2b64") {
                                Base64.encodeToString((dataRaw ?: "").toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                            } else if (action == "b64_encode_bytes") {
                                runCatching {
                                    val arr = JSONObject(dataRaw ?: "{}").optJSONArray("bytes") ?: JSONArray()
                                    val bytes = ByteArray(arr.length()) { i -> arr.optInt(i).toByte() }
                                    Base64.encodeToString(bytes, Base64.NO_WRAP)
                                }.getOrDefault("")
                            } else if (action == "b64_decode_bytes") {
                                runCatching {
                                    val encoded = JSONObject(dataRaw ?: "{}").optString("value")
                                    val bytes = Base64.decode(encoded, Base64.DEFAULT)
                                    JSONArray().apply { bytes.forEach { put(it.toInt() and 0xff) } }.toString()
                                }.getOrDefault("[]")
                            } else if (action == "random_bytes") {
                                runCatching {
                                    val size = JSONObject(dataRaw ?: "{}").optInt("size").coerceIn(0, 65_536)
                                    val bytes = ByteArray(size).also { SecureRandom().nextBytes(it) }
                                    JSONArray().apply { bytes.forEach { put(it.toInt() and 0xff) } }.toString()
                                }.getOrDefault("[]")
                            } else if (action == "aes_b64") {
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    aesEncryptBase64Native(
                                        obj.optString("data"), obj.optString("mode"),
                                        obj.optString("key"), obj.optString("iv")
                                    )
                                }.getOrNull() ?: ""
                            } else if (action == "rsa_public_b64") {
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    rsaEncryptPublicBase64Native(obj.optString("data"), obj.optString("key"))
                                }.getOrNull() ?: ""
                            } else if (action == "aes") {
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    val data = obj.optString("data")
                                    val mode = obj.optString("mode").ifBlank { "CBC" }
                                    val key = obj.optString("key")
                                    val iv = obj.optString("iv")
                                    aesEncryptNative(data, mode, key, iv)
                                }.getOrNull() ?: ""
                            } else if (action == "rsa") {
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    val data = obj.optString("data")
                                    val modulus = obj.optString("modulus").ifBlank { null }
                                    val exponent = obj.optString("exponent").ifBlank { "10001" }
                                    rsaEncryptNative(data, modulus, exponent)
                                }.getOrNull() ?: ""
                            } else if (action == "async_result") {
                                // 仿 MobMusic 事件驱动：JS 取链 Promise 完成后主动推结果（不再轮询读槽）
                                runCatching {
                                    val obj = JSONObject(dataRaw ?: "{}")
                                    val id = obj.optString("id")
                                    val resultValue = if (obj.isNull("result")) null else obj.optString("result").takeIf { it.isNotBlank() }
                                    if (id.isNotBlank()) {
                                        val traceId = asyncActionTraceIds.remove(id).orEmpty()
                                        MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} async_result 回调 present=${!resultValue.isNullOrBlank()} chars=${resultValue?.length ?: 0}")
                                        asyncResultMap.remove(id)?.complete(resultValue)
                                    }
                                }.onFailure { e ->
                                    MusicLog.e("lx", "async_result 解析异常 ${e.javaClass.simpleName}: ${e.message}")
                                }
                                null
                            } else {
                                null
                            }
                        }
                    })
                }
                // 加载 bridge + 脚本
                onJsThread {
                    ctx.evaluate(bridgeJs, "lx-bridge.js")
                    ctx.evaluate(script, "lx-source.js")
                }
                // 等 inited 回调（最多 3s，事件驱动；慢设备/脚本初始化慢也能等到，不再 delay(300) 猜）
                val initDeadline = SystemClock.elapsedRealtime() + 3_000L
                while (captured.isEmpty() && SystemClock.elapsedRealtime() < initDeadline) {
                    kotlinx.coroutines.delay(50)
                }
                lastSources = captured.toList()
                initError = null
                if (captured.isNotEmpty()) loadedScriptFingerprint = fp
                captured.toList()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Throwable) {
                initError = e.message ?: e.javaClass.simpleName
                MusicLog.e("lx", "init 异常 ${e.javaClass.simpleName}: ${e.message}")
                emptyList()
            }
        }
        result
    }

    /** LX 原生协议：输入/密钥/IV 均为 Base64 字节串，输出同样为 Base64 密文。 */
    private fun aesEncryptBase64Native(dataB64: String, transformation: String, keyB64: String, ivB64: String): String {
        val data = Base64.decode(dataB64, Base64.DEFAULT)
        val key = Base64.decode(keyB64, Base64.DEFAULT)
        require(key.size == 16) { "AES-128 key must be 16 bytes" }
        val cipher = Cipher.getInstance(transformation)
        val keySpec = SecretKeySpec(key, "AES")
        if (transformation.contains("/CBC/", ignoreCase = true)) {
            val iv = Base64.decode(ivB64, Base64.DEFAULT)
            require(iv.size == 16) { "AES-CBC IV must be 16 bytes" }
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, IvParameterSpec(iv))
        } else {
            require(data.size % 16 == 0) { "AES-ECB NoPadding input must be block aligned" }
            cipher.init(Cipher.ENCRYPT_MODE, keySpec)
        }
        return Base64.encodeToString(cipher.doFinal(data), Base64.NO_WRAP)
    }

    /** LX RSA NoPadding：接收 Base64 明文字节与 X.509 公钥 DER Base64。 */
    private fun rsaEncryptPublicBase64Native(dataB64: String, publicKeyB64: String): String {
        val data = Base64.decode(dataB64, Base64.DEFAULT)
        val keyBytes = Base64.decode(publicKeyB64, Base64.DEFAULT)
        val key = java.security.KeyFactory.getInstance("RSA")
            .generatePublic(java.security.spec.X509EncodedKeySpec(keyBytes))
        val modulusBytes = ( (key as java.security.interfaces.RSAPublicKey).modulus.bitLength() + 7) / 8
        require(data.size <= modulusBytes) { "RSA input exceeds modulus" }
        val block = ByteArray(modulusBytes)
        data.copyInto(block, modulusBytes - data.size)
        val cipher = Cipher.getInstance("RSA/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return Base64.encodeToString(cipher.doFinal(block), Base64.NO_WRAP)
    }

    /** 通用 AES 加密（旧版兼容入口）。 */
    private fun aesEncryptNative(data: String, mode: String, key: String, iv: String): String {
        val cipher = when (mode.uppercase()) {
            "ECB" -> Cipher.getInstance("AES/ECB/PKCS5Padding").apply {
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"))
            }
            else -> Cipher.getInstance("AES/CBC/PKCS5Padding").apply {
                val ivBytes = if (iv.isNotBlank()) iv.toByteArray(Charsets.UTF_8)
                else ByteArray(16)
                init(Cipher.ENCRYPT_MODE, SecretKeySpec(key.toByteArray(Charsets.UTF_8), "AES"), IvParameterSpec(ivBytes))
            }
        }
        return Base64.encodeToString(cipher.doFinal(data.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    /** 通用 RSA 加密（utils.crypto.rsaEncrypt 惯例）：data → hex 密文（PKCS#1 v1.5）。 */
    private fun rsaEncryptNative(data: String, modulusHex: String?, exponentHex: String?): String {
        val mod = modulusHex?.takeIf { it.isNotBlank() }?.let { BigInteger(it, 16) }
            ?: error("RSA modulus required")
        val exp = exponentHex?.takeIf { it.isNotBlank() }?.let { BigInteger(it, 16) }
            ?: BigInteger.valueOf(65537L)
        val block = data.toByteArray(Charsets.UTF_8)
        val k = (mod.bitLength() + 7) / 8
        require(block.size <= k - 11) { "RSA data too long" }
        val padLen = k - 3 - block.size
        val ps = ByteArray(padLen)
        val rnd = java.security.SecureRandom()
        for (i in ps.indices) { var v: Int; do { v = rnd.nextInt(256) } while (v == 0); ps[i] = v.toByte() }
        val full = ByteArray(k).also {
            it[0] = 0x00; it[1] = 0x02
            ps.copyInto(it, 2)
            it[2 + padLen] = 0x00
            block.copyInto(it, 3 + padLen)
        }
        val c = BigInteger(1, full).modPow(exp, mod).toByteArray()
        val out = if (c.size > k) { if (c.size == k + 1 && c[0] == 0.toByte()) c.copyOfRange(1, c.size) else c } else c
        val hex = out.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
        return if (out.size == k) hex else ByteArray(k - out.size) { 0 }.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') } + hex
    }

    /** 执行一次 LX HTTP 请求；支持主动取消、受控重定向和按 host 隔离 Cookie。 */
    private suspend fun httpRequest(
        requestKey: String,
        url: String,
        method: String,
        headers: JSONObject?,
        body: String?,
        timeoutMs: Int = 0,
        traceId: String = "",
    ): Triple<Int, String, Map<String, String>> = withContext(Dispatchers.IO) {
        val requestStartedAt = SystemClock.elapsedRealtime()
        val initialHost = runCatching { URL(url).host }.getOrDefault("?")
        var currentUrl = url
        var currentMethod = method.uppercase(java.util.Locale.ROOT).ifBlank { "GET" }
        var currentBody = body
        var allowOriginCredentials = true
        val requestHeaders = LinkedHashMap<String, String>()
        var explicitCookie = ""
        if (headers != null) {
            val keys = headers.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = headers.optString(key)
                when {
                    key.equals("Cookie", true) -> explicitCookie = value
                    key.equals("Accept-Encoding", true) || key.equals("Connection", true) ||
                        key.equals("Host", true) || key.equals("Content-Length", true) ||
                        key.equals("Transfer-Encoding", true) -> Unit
                    key.isNotBlank() && value.isNotBlank() -> requestHeaders[key] = value
                }
            }
        }
        val requestTimeout = timeoutMs.takeIf { it > 0 }?.coerceIn(1_000, 60_000)?.toLong()
            ?: DEFAULT_LX_HTTP_TIMEOUT_MS
        MusicLog.d("lx_http", "trace=${traceId.ifBlank { "-" }} start method=${method.uppercase()} host=$initialHost timeout=${requestTimeout}ms requestedTimeout=${timeoutMs.coerceAtLeast(0)}ms")

        try {
            val initialOrigin = runCatching { originOf(URL(url)) }.getOrNull()
                ?: return@withContext Triple(0, "", emptyMap())
            for (redirectCount in 0..MAX_LX_HTTP_REDIRECTS) {
                if (requestKey in cancelledHttpRequestKeys) {
                    return@withContext Triple(0, "", emptyMap())
                }
                val target = URL(currentUrl)
                val protocol = target.protocol.lowercase(java.util.Locale.ROOT)
                if (protocol != "http" && protocol != "https") {
                    throw IOException("Unsupported script-source request protocol")
                }
                if (initialOrigin.scheme == "https" && protocol == "http") {
                    throw IOException("Refusing HTTPS to HTTP redirect")
                }
                val targetOrigin = originOf(target)
                val targetHost = target.host.lowercase(java.util.Locale.ROOT)
                val nowElapsed = SystemClock.elapsedRealtime()
                val rateLimit = hostRateLimits[targetHost]
                if (rateLimit != null) {
                    if (rateLimit.untilElapsedMs > nowElapsed) {
                        val retryAfter = ((rateLimit.untilElapsedMs - nowElapsed + 999L) / 1_000L)
                            .coerceAtLeast(1L)
                        val bodyText = JSONObject().put("code", 429)
                            .put("message", "host is cooling down after HTTP 429")
                            .put("retryAfter", retryAfter).toString()
                        MusicLog.w("lx_http", "trace=${traceId.ifBlank { "-" }} cooldown host=$targetHost retryAfter=${retryAfter}s")
                        return@withContext Triple(
                            429,
                            bodyText,
                            mapOf("retry-after" to retryAfter.toString(), "x-qf-rate-limit" to "cooldown"),
                        )
                    } else {
                        hostRateLimits.remove(targetHost, rateLimit)
                    }
                }
                val builder = Request.Builder()
                    .url(sanitizeHttpUrl(target) ?: run {
                        MusicLog.w("lx", "trace=${traceId.ifBlank { "-" }} HTTP URL非法 host=${target.host} pathSegments=${target.path.split('/').count { it.isNotBlank() }}")
                        return@withContext Triple(0, "", emptyMap())
                    })
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) QingFengToolbox")
                    .header("Accept-Encoding", "identity")

                requestHeaders.forEach { (name, value) ->
                    // OkHttp 4.12 对非 ASCII header 名/值在 build() 抛 IllegalArgumentException（GET 秒败根因）。
                    // 名需可打印 ASCII 无空格(0x21..0x7E)，值需可打印 ASCII(0x20..0x7E)；非法项跳过并记诊断。
                    val nameOk = name.isNotBlank() && !name.equals("Cookie", true) &&
                        name.all { it.code in 0x21..0x7E }
                    val valueOk = value.all { it.code in 0x20..0x7E }
                    if (nameOk && valueOk) {
                        builder.header(name, value)
                    } else {
                        MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} 跳过非法HTTP header name=${runCatching { name.take(30) }.getOrDefault("?")} valueLen=${value.length}")
                    }
                }

                val storedCookies = cookieJar[targetHost]?.entries
                    ?.joinToString("; ") { "${it.key}=${it.value}" }
                    .orEmpty()
                val originCookie = explicitCookie.takeIf {
                    allowOriginCredentials && targetOrigin == initialOrigin
                }.orEmpty()
                val mergedCookie = listOf(storedCookies, originCookie)
                    .filter { it.isNotBlank() }
                    .joinToString("; ")
                if (mergedCookie.isNotBlank()) {
                    // OkHttp 4.12 对非 ASCII header 值在 build() 抛 IllegalArgumentException（fix2: Cookie 通道漏网）。
                    if (mergedCookie.all { it.code in 0x20..0x7E }) {
                        builder.header("Cookie", mergedCookie)
                    } else {
                        MusicLog.d("lx", "trace=${traceId.ifBlank { "-" }} 跳过非法Cookie valueLen=${mergedCookie.length}")
                    }
                }

                val contentType = requestHeaders.entries.firstOrNull { it.key.equals("Content-Type", true) }
                    ?.value?.toMediaTypeOrNull()
                // OkHttp 4.12 的 Request.Builder.method() 在 build() 抛
                // IllegalArgumentException("method GET must not have a request body")——
                // JS 音源 httpFetch 对 GET 也透传 body（含空串），必须对 GET/HEAD 强制 null body。
                val requestBody = if (currentMethod in setOf("GET", "HEAD")) {
                    null
                } else {
                    currentBody?.toRequestBody(contentType)
                        ?: if (currentMethod in setOf("POST", "PUT", "PATCH")) {
                            ByteArray(0).toRequestBody(contentType)
                        } else null
                }
                builder.method(currentMethod, requestBody)

                val call = lxHttpClient.newCall(builder.build())
                call.timeout().timeout(requestTimeout, TimeUnit.MILLISECONDS)
                if (requestKey.isNotBlank()) activeHttpCalls[requestKey] = call
                if (requestKey in cancelledHttpRequestKeys) call.cancel()

                val response = try {
                    executeCancellable(call)
                } finally {
                    if (requestKey.isNotBlank()) activeHttpCalls.remove(requestKey, call)
                }

                var redirectUrl: String? = null
                var redirectMethod = currentMethod
                var redirectBody = currentBody
                var statusCode = response.code
                val responseHeaders = linkedMapOf<String, String>()
                try {
                    // Cookie jar is host-scoped; cookies from one provider never enter another provider.
                    val setCookies = response.headers.values("Set-Cookie")
                    if (setCookies.isNotEmpty()) {
                        val jar = cookieJar.getOrPut(targetHost) { ConcurrentHashMap() }
                        setCookies.forEach { raw ->
                            val pair = raw.substringBefore(';').trim()
                            val name = pair.substringBefore('=', "").trim()
                            val value = pair.substringAfter('=', "").trim()
                            if (name.isNotBlank() && '=' in pair) {
                                if (raw.contains("max-age=0", ignoreCase = true)) jar.remove(name)
                                else jar[name] = value
                            }
                        }
                    }
                    for (index in 0 until response.headers.size) {
                        val name = response.headers.name(index).lowercase(java.util.Locale.ROOT)
                        val value = response.headers.value(index)
                        responseHeaders[name] = listOfNotNull(responseHeaders[name], value)
                            .joinToString("\n")
                    }
                    if (response.code == 429) {
                        val retryAfter = parseRetryAfterSeconds(response.header("Retry-After"))
                            .coerceIn(1L, MAX_RATE_LIMIT_COOLDOWN_SECONDS)
                        pruneRateLimitHosts()
                        hostRateLimits[targetHost] = HostRateLimit(
                            untilElapsedMs = SystemClock.elapsedRealtime() + retryAfter * 1_000L,
                        )
                        MusicLog.w("lx", "trace=${traceId.ifBlank { "-" }} HTTP 429 host=$targetHost cooldown=${retryAfter}s")
                    }
                    val location = response.header("Location")
                    if (response.code in setOf(301, 302, 303, 307, 308) && !location.isNullOrBlank()) {
                        MusicLog.d("lx_http", "trace=${traceId.ifBlank { "-" }} redirect status=${response.code} from=$targetHost hop=${redirectCount + 1}")
                        if (redirectCount >= MAX_LX_HTTP_REDIRECTS) {
                            throw IOException("Too many script-source HTTP redirects")
                        }
                        val next = URL(target, location)
                        val nextProtocol = next.protocol.lowercase(java.util.Locale.ROOT)
                        if (nextProtocol != "http" && nextProtocol != "https") {
                            throw IOException("Unsupported script-source redirect protocol")
                        }
                        val nextOrigin = originOf(next)
                        if (targetOrigin.scheme == "https" && nextProtocol == "http") {
                            throw IOException("Refusing HTTPS to HTTP redirect")
                        }
                        if (nextOrigin != targetOrigin) {
                            if (currentMethod !in setOf("GET", "HEAD") && currentBody != null) {
                                throw IOException("Refusing cross-origin redirect for request body")
                            }
                            allowOriginCredentials = false
                            requestHeaders.keys.removeAll { key ->
                                key.equals("Authorization", true) ||
                                    key.equals("Proxy-Authorization", true) ||
                                    key.equals("Referer", true)
                            }
                            explicitCookie = ""
                        }
                        if (response.code == 303 ||
                            (response.code in setOf(301, 302) && currentMethod !in setOf("GET", "HEAD"))
                        ) {
                            redirectMethod = "GET"
                            redirectBody = null
                            requestHeaders.keys.removeAll { it.equals("Content-Type", true) || it.equals("Content-Length", true) }
                        }
                        redirectUrl = next.toExternalForm()
                    } else {
                        val responseBody = response.body
                        val bytes = if (responseBody == null) ByteArray(0) else {
                            val output = ByteArrayOutputStream()
                            responseBody.byteStream().use { input ->
                                val buffer = ByteArray(8 * 1024)
                                var total = 0
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    total += read
                                    if (total > MAX_LX_HTTP_BODY_BYTES) {
                                        throw IOException("Script-source HTTP response exceeds ${MAX_LX_HTTP_BODY_BYTES} bytes")
                                    }
                                    output.write(buffer, 0, read)
                                }
                            }
                            output.toByteArray()
                        }
                        val charset = responseBody?.contentType()?.charset(Charsets.UTF_8) ?: Charsets.UTF_8
                        MusicLog.d("lx_http", "trace=${traceId.ifBlank { "-" }} method=$currentMethod status=$statusCode bytes=${bytes.size} redirects=$redirectCount elapsed=${SystemClock.elapsedRealtime() - requestStartedAt}ms host=$targetHost")
                        return@withContext Triple(statusCode, String(bytes, charset), responseHeaders)
                    }
                } finally {
                    response.close()
                }

                if (redirectUrl != null) {
                    currentUrl = redirectUrl!!
                    currentMethod = redirectMethod
                    currentBody = redirectBody
                    continue
                }
                return@withContext Triple(statusCode, "", responseHeaders)
            }
            Triple(0, "", emptyMap())
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            MusicLog.d("lx_http", "trace=${traceId.ifBlank { "-" }} cancelled elapsed=${SystemClock.elapsedRealtime() - requestStartedAt}ms")
            throw cancelled
        } catch (error: Exception) {
            val failureKind = when (error) {
                is java.net.SocketTimeoutException -> "timeout"
                is java.net.UnknownHostException -> "dns"
                is javax.net.ssl.SSLException -> "tls"
                is IOException -> "io"
                else -> "unexpected"
            }
            MusicLog.w("lx_http", "trace=${traceId.ifBlank { "-" }} failed kind=$failureKind host=${runCatching { URL(currentUrl).host }.getOrDefault("?")} method=$currentMethod type=${error.javaClass.simpleName} msg=${runCatching { error.message?.take(160) }.getOrDefault("?")} elapsed=${SystemClock.elapsedRealtime() - requestStartedAt}ms")
            Triple(0, "", emptyMap())
        } finally {
            if (requestKey.isNotBlank()) {
                activeHttpCalls.remove(requestKey)
                activeHttpRequestKeys.remove(requestKey)
                cancelledHttpRequestKeys.remove(requestKey)
                activeHttpTraceIds.remove(requestKey)
            }
        }
    }

    /**
     * okhttp 4.12 的 HttpUrl.get 对含空格/中文/控制符的 URL 直接抛 IllegalArgumentException（GET 秒败根因）。
     * 先原样解析，失败后做宽容百分号编码再试一次；仍失败返回 null 由调用方记录诊断。
     */
    private fun sanitizeHttpUrl(raw: URL): HttpUrl? {
        raw.toString().toHttpUrlOrNull()?.let { return it }
        val encoded = percentEncodeUrl(raw.toString())
        encoded.toHttpUrlOrNull()?.let { return it }
        return null
    }

    /** 仅编码 URL 中非法字符（空格/中文/控制符等），保留 RFC 3986 合法可见字符与已有 % 转义。 */
    private fun percentEncodeUrl(raw: String): String {
        val sb = StringBuilder(raw.length)
        val allowed = "-._~:/?#[]@!$&'()*+,;=%"
        for (ch in raw) {
            val c = ch.code
            when {
                c in 'A'.code..'Z'.code || c in 'a'.code..'z'.code || c in '0'.code..'9'.code ||
                    (c < 0x80 && allowed.indexOf(ch) >= 0) -> sb.append(ch)
                c < 0x80 -> sb.append('%').append("%02X".format(c))
                else -> for (b in ch.toString().toByteArray(Charsets.UTF_8)) {
                    sb.append('%').append("%02X".format(b.toInt() and 0xFF))
                }
            }
        }
        return sb.toString()
    }

    private fun parseRetryAfterSeconds(raw: String?): Long {
        val value = raw?.trim().orEmpty()
        value.toLongOrNull()?.let { return it.coerceAtLeast(1L) }
        if (value.isNotBlank()) {
            val retryAt = runCatching {
                java.time.ZonedDateTime.parse(value, java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME)
                    .toInstant().toEpochMilli()
            }.getOrNull()
            if (retryAt != null) {
                return ((retryAt - System.currentTimeMillis() + 999L) / 1_000L).coerceAtLeast(1L)
            }
        }
        return DEFAULT_RATE_LIMIT_COOLDOWN_SECONDS
    }

    private fun pruneRateLimitHosts() {
        val now = SystemClock.elapsedRealtime()
        hostRateLimits.entries.removeAll { it.value.untilElapsedMs <= now }
        if (hostRateLimits.size >= MAX_RATE_LIMIT_HOSTS) {
            hostRateLimits.entries.minByOrNull { it.value.untilElapsedMs }
                ?.let { hostRateLimits.remove(it.key, it.value) }
        }
    }

    private data class HttpOrigin(val scheme: String, val host: String, val port: Int)

    private fun originOf(url: URL): HttpOrigin {
        val scheme = url.protocol.lowercase(java.util.Locale.ROOT)
        val defaultPort = if (scheme == "https") 443 else 80
        return HttpOrigin(scheme, url.host.lowercase(java.util.Locale.ROOT), if (url.port >= 0) url.port else defaultPort)
    }

    private suspend fun executeCancellable(call: Call): Response = suspendCancellableCoroutine { continuation ->
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, error: IOException) {
                if (continuation.isActive) {
                    runCatching { continuation.resumeWithException(error) }
                }
            }

            override fun onResponse(call: Call, response: Response) {
                if (continuation.isActive) {
                    val resumed = runCatching { continuation.resume(response) }.isSuccess
                    if (!resumed) response.close()
                } else response.close()
            }
        })
    }

    /**
     * 调用 LX 标准 request 事件动作。musicUrl / lyric / pic 共用同一个请求队列与 Promise 完成桥。
     * 返回值为 URL 原文（musicUrl/pic）或 JSON 字符串（lyric）；调用方负责动作级解析。
     */
    suspend fun invokeSourceAction(
        sourceId: String,
        action: String,
        musicInfo: JSONObject,
        type: String = "music",
        traceId: String? = null,
    ): String? {
        val queuedAt = SystemClock.elapsedRealtime()
        val holderTraceAtQueue = actionOwnerTrace ?: "-"
        val holderActionAtQueue = actionOwnerAction ?: "-"
        val holderHeldAtQueueMs = if (actionOwnerSince > 0L) (queuedAt - actionOwnerSince).coerceAtLeast(0L) else 0L
        if (sourceActionLock.isLocked) {
            MusicLog.trace(
                traceId, "lx.action.lock", "waiting",
                "sourceId=$sourceId action=$action holder=$holderTraceAtQueue holderAction=$holderActionAtQueue holderHeldMs=${holderHeldAtQueueMs}ms",
            )
        }
        return try {
            sourceActionLock.withLock {
                val waitMs = SystemClock.elapsedRealtime() - queuedAt
                actionOwnerTrace = traceId ?: "-"
                actionOwnerAction = action
                actionOwnerSince = SystemClock.elapsedRealtime()
                MusicLog.trace(
                    traceId, "lx.action.lock", "acquired",
                    "sourceId=$sourceId action=$action wait=${waitMs}ms holder=$holderTraceAtQueue holderAction=$holderActionAtQueue holderHeldMs=${holderHeldAtQueueMs}ms",
                )
                try {
                    invokeSourceActionLocked(sourceId, action, musicInfo, type, traceId)
                } finally {
                    actionOwnerTrace = null
                    actionOwnerAction = null
                    actionOwnerSince = 0L
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            MusicLog.trace(
                traceId, "lx.action.lock", "cancelled",
                "sourceId=$sourceId action=$action wait=${SystemClock.elapsedRealtime() - queuedAt}ms holder=${actionOwnerTrace ?: "-"} holderAction=${actionOwnerAction ?: "-"}",
            )
            throw cancelled
        }
    }

    private suspend fun invokeSourceActionLocked(
        sourceId: String,
        action: String,
        musicInfo: JSONObject,
        type: String,
        traceId: String?,
    ): String? {
        if (action !in setOf("musicUrl", "lyric", "pic")) return null
        val actionStartedAt = SystemClock.elapsedRealtime()
        MusicLog.trace(traceId, "lx.action.start", "running", "sourceId=$sourceId action=$action quality=$type")
        val asyncId = asyncSeq.incrementAndGet().toString()
        val future = CompletableFuture<String?>()
        asyncResultMap[asyncId] = future
        if (!traceId.isNullOrBlank()) asyncActionTraceIds[asyncId] = traceId

        class Trigger(val syncResult: String?, val ctx: QuickJSContext?)
        val trigger = try {
            engineLock.withLock {
                withContext(Dispatchers.Default) {
                try {
                    val ctx = context ?: return@withContext Trigger(null, null)
                    val reqJson = JSONObject().apply {
                        put("source", sourceId)
                        put("action", action)
                        put("_qfTraceId", traceId.orEmpty())
                        put("info", JSONObject().apply {
                            put("type", type)
                            put("musicInfo", musicInfo)
                        })
                    }.toString()
                    onJsThread {
                        val g = ctx.getGlobalObject()
                        val call = g.getJSFunction("__lx_call_async__") ?: return@onJsThread null
                        val req = ctx.parse(reqJson) as? JSObject ?: return@onJsThread null
                        call.call(asyncId, req)
                    }
                    Trigger(null, ctx)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    MusicLog.e("lx", "trace=${traceId ?: "-"} invokeSourceAction trigger failed sourceId=$sourceId action=$action ${error.javaClass.simpleName}")
                    Trigger(null, null)
                }
                }
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            asyncResultMap.remove(asyncId)
            asyncActionTraceIds.remove(asyncId)
            MusicLog.trace(traceId, "lx.action.end", "cancelled_before_wait", "sourceId=$sourceId action=$action elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
            throw cancelled
        }

        trigger.syncResult?.let {
            asyncResultMap.remove(asyncId)
            asyncActionTraceIds.remove(asyncId)
            return it
        }
        val waitCtx = trigger.ctx ?: run {
            asyncResultMap.remove(asyncId)
            asyncActionTraceIds.remove(asyncId)
            MusicLog.trace(traceId, "lx.action.end", "engine_unavailable", "action=$action elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
            return null
        }

        var pumpJob: kotlinx.coroutines.Job? = null
        try {
            val resultValue = withTimeoutOrNull(10_000) {
                suspendCancellableCoroutine { cont ->
                    cont.invokeOnCancellation { asyncResultMap.remove(asyncId) }
                    future.whenComplete { value, error ->
                        if (cont.isActive) {
                            if (error != null) cont.resumeWithException(error)
                            else cont.resume(value)
                        }
                    }
                    pumpJob = engineScope.launch {
                        while (cont.isActive && !future.isDone) {
                            delay(60)
                            val current = context
                            if (current === waitCtx) {
                                runCatching { onJsThread { current.evaluate("void 0", "lx-pump.js") } }
                            } else break
                        }
                    }
                }
            }
            val validated = when (action) {
                "musicUrl", "pic" -> normalizeUrlResult(resultValue)
                "lyric" -> resultValue?.takeIf { raw ->
                    runCatching {
                        val obj = JSONObject(raw)
                        obj.optString("lyric").length <= 51_200 &&
                            (obj.optString("lyric").isNotBlank() || obj.optString("lxlyric").isNotBlank())
                    }.getOrDefault(false)
                }
                else -> null
            }
            val outcome = when {
                validated != null -> "success"
                resultValue == null && !future.isDone -> "timeout"
                resultValue == null -> "empty"
                isEncryptedUrlResult(resultValue) -> "encrypted_unsupported"
                else -> "invalid_result"
            }
            lastOutcomes[sourceId + "|" + action] = outcome
            MusicLog.trace(traceId, "lx.action.end", outcome, "sourceId=$sourceId action=$action resultChars=${resultValue?.length ?: 0} elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
            return validated
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            MusicLog.trace(traceId, "lx.action.end", "cancelled", "sourceId=$sourceId action=$action elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
            throw cancelled
        } catch (error: Exception) {
            MusicLog.trace(traceId, "lx.action.end", "error", "sourceId=$sourceId action=$action type=${error.javaClass.simpleName} elapsed=${SystemClock.elapsedRealtime() - actionStartedAt}ms")
            throw error
        } finally {
            pumpJob?.cancel()
            asyncResultMap.remove(asyncId)
            asyncActionTraceIds.remove(asyncId)
        }
    }

    /** 最近一次指定动作的结局；未调用过返回 null。 */
    fun lastActionOutcome(sourceId: String, action: String = "musicUrl"): String? =
        lastOutcomes[sourceId + "|" + action]

    /** 兼容旧入口：调用脚本 musicUrl(song, quality)。 */
    suspend fun resolveMusicUrl(sourceId: String, song: Map<String, String>, quality: String): String? {
        val musicInfo = JSONObject().apply {
            song.forEach { (key, value) -> put(key, value) }
            song["artist"]?.let { put("singer", it) }
        }
        return invokeSourceAction(sourceId, "musicUrl", musicInfo, quality)
    }

    /** 可用的音质选项（取第一个源的 qualitys，通常全部一致） */
    fun availableQualities(): List<String> =
        lastSources.firstOrNull()?.qualitys ?: listOf("128k", "320k", "flac")

    override fun close() {
        closeQuietly()
    }

    private fun closeQuietly() {
        // 注意：不能 cancel engineScope —— LxJsEngine 是单例，init 重载会先 closeQuietly，
        // 取消后的 scope 无法再 launch（HTTP 请求永不发出 → 脚本 request 回调永不回来 → 取链全 null）。
        // engineScope 只承载 HTTP 请求，随引擎单例存活，回调时用 context===ctx 校验防错。
        val ctx = context
        val handler = jsHandler
        val thread = jsThread
        context = null
        jsHandler = null
        jsThread = null
        timeoutCallbacks.clear()
        asyncResultMap.clear()
        asyncActionTraceIds.clear()
        activeHttpCalls.values.toList().forEach { call -> runCatching { call.cancel() } }
        activeHttpCalls.clear()
        activeHttpTraceIds.clear()
        cancelledHttpRequestKeys.clear()
        activeHttpRequestKeys.clear()
        // 先清掉 pending 的 setTimeout 回调，再排队 destroy，最后 quitSafely
        runCatching { handler?.removeCallbacksAndMessages(null) }
        if (ctx != null) {
            val destroy = Runnable { runCatching { ctx.destroy() } }
            // 【泄漏修复】wrapper 强制单线程（checkSameThread 抛异常），destroy 必须在 JS 线程执行，
            // 否则异常被吞、QuickJS runtime 永不释放；随后 quitSafely 又把能释放它的线程停了。
            if (handler == null) {
                runCatching { ctx.destroy() }
            } else if (android.os.Looper.myLooper() == handler.looper) {
                destroy.run()
            } else {
                handler.post(destroy)
            }
        }
        // quitSafely 会先处理已到期消息，因此上面 post 的 destroy 能执行完再退出
        runCatching { thread?.quitSafely() }
    }

    /**
     * 归一化 musicUrl / pic 的返回值：
     * 纯 URL 直接用；对象形态（`{url, encrypted}`）解出 url，但**加密结果一律不接受**——
     * QMCv2 的 url 指向加密文件，需要 ekey 解密，直接交给播放器只会得到一个放不出来的文件。
     */
    private fun normalizeUrlResult(raw: String?): String? {
        val text = raw?.trim().orEmpty()
        if (text.startsWith("http://") || text.startsWith("https://")) return text
        if (!text.startsWith("{")) return null
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return null
        if (obj.optBoolean("encrypted", false)) return null
        if (obj.optString("qmc2_ekey").isNotBlank() || obj.optString("ekey").isNotBlank()) return null
        val url = obj.optString("url").trim()
        return url.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }

    /** 供日志判定用：本次返回是不是「加密地址」。 */
    private fun isEncryptedUrlResult(raw: String?): Boolean {
        val text = raw?.trim().orEmpty()
        if (!text.startsWith("{")) return false
        val obj = runCatching { JSONObject(text) }.getOrNull() ?: return false
        return obj.optBoolean("encrypted", false) || obj.optString("qmc2_ekey").isNotBlank() || obj.optString("ekey").isNotBlank()
    }
}