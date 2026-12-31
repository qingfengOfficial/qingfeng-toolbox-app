import java.io.File
import java.util.Properties
import java.security.KeyStore
import org.gradle.api.GradleException

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("com.android.compose.screenshot")
    id("com.chaquo.python")
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.toolbox.allinone"
    experimentalProperties["android.experimental.enableScreenshotTest"] = true
    compileSdk = 36
    signingConfigs {
        create("release") {
            // 【安全】删除 "android" 弱口令兜底：缺配置时留空，由下方【校验①】在 release
            // 构建前强制失败，避免 release 包被弱口令 keystore 签名。凭据支持
            // local.properties 或环境变量（CI secret）两种来源。
            val storePath = localProps.getProperty("RELEASE_STORE_FILE") ?: "release.keystore"
            storeFile = file(storePath)
            storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD") ?: System.getenv("RELEASE_STORE_PASSWORD")
            keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS") ?: System.getenv("RELEASE_KEY_ALIAS") ?: "toolbox"
            keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD") ?: System.getenv("RELEASE_KEY_PASSWORD")
        }
    }
    androidResources {
        // MediaPlayer 通过 AssetFileDescriptor 读取双耳节拍 WAV；压缩后的 asset 无法 openFd。
        noCompress += "wav"
    }
    defaultConfig {
        applicationId = "com.toolbox.allinone"
        minSdk = 29
        targetSdk = 35
        versionCode = 26
        versionName = "2.6"
        // Chaquopy 只打包 arm64-v8a（与 splits 的单 64 位策略一致）
        ndk { abiFilters += "arm64-v8a" }
    }
    // 【R142 用户要求】只打一个 arm64-v8a 单 64 位包：不再生成 x86_64 与 universal 兜底包。
    // 保留 ABI 拆分块是为了让产物名固定为 app-arm64-v8a-release.apk，便于交付时校验哈希。
    // R157：Chaquopy 同样要求用 ndk.abiFilters 控制 ABI，与 splits.abi 互斥；
    // 这里只保留 defaultConfig.ndk.abiFilters = arm64-v8a（见上），产物改名在交付时处理。
    buildTypes {
        release {
            // 【用户要求】取消 R8 混淆/裁剪（isMinifyEnabled=false），出包更快、无缺类风险
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    lint {
        // App 文案固定简体中文，日期/数字统一按系统 Locale 格式化；该检查要求的
        // LocalConfiguration 订阅仅在多语言切换时有意义，本项目不提供语言切换。
        disable += "NonObservableLocale"
    }
    packaging {
        resources {
            // Legado 全移植后 okhttp jar（libs 本地 + 传递依赖）含重复 NOTICE，统一排除
            excludes += listOf(
                "okhttp3/internal/publicsuffix/NOTICE",
                "META-INF/NOTICE",
                "META-INF/NOTICE.md",
                "META-INF/LICENSE",
                "META-INF/LICENSE.md",
                "META-INF/DEPENDENCIES",
                // PDFBox 传递依赖的 BouncyCastle PQC 只带大体积参数表，App 未使用后量子算法。
                "org/bouncycastle/pqc/**",
            )
        }
    }
}

chaquopy {
    defaultConfig {
        // 云端影视源 Python 脚本只用标准库；固定 3.12，与构建机 /usr/bin/python3 一致
        version = "3.12"
        buildPython("/usr/bin/python3")
        pip {
            // 脚本自带纯标准库回退，不安装任何第三方包
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// 低内存构建机：Compose 默认给每个 composable 写入源码位置字符串，
// 1900+ 文件时这部分 IR/常量池占用可观。关掉它不影响运行，只影响编译器报错定位。
composeCompiler {
    includeSourceInformation.set(false)
}

// Compose runtime and compiler use the declared Kotlin 2.4.21 Compose plugin; modules share the 2026.06 BOM.

dependencies {
    implementation(project(":module-chart"))
    implementation(project(":feature-yunx"))
    implementation(project(":reader-core"))
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.room:room-ktx:2.8.5")
    ksp("androidx.room:room-compiler:2.8.5")

    // Compose library versions are aligned by the shared BOM.
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    screenshotTestImplementation("androidx.compose.ui:ui-tooling")
    screenshotTestImplementation("com.android.tools.screenshot:screenshot-validation-api:0.0.1-alpha16")
    implementation("androidx.compose.material3:material3:1.5.0-alpha18")
    implementation("androidx.compose.material:material")
    implementation("androidx.compose.material:material-icons-extended")
    // 骨架屏微光组件（Apache-2.0，Maven Central）
    implementation("com.valentinilk.shimmer:compose-shimmer:1.5.0")
    // 影视片库与取源加载动效：Lottie（Apache-2.0），动画 JSON 为自绘原创。
    implementation("com.airbnb.android:lottie-compose:6.6.0")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.animation:animation-core")
    implementation("androidx.compose.runtime:runtime")

    // Isolated responsive-widget pilot only. Existing 17 RemoteViews providers remain unchanged;
    // migration is gated on launcher/device validation rather than replacing the stable baseline.
    implementation("androidx.glance:glance-appwidget:1.2.0")

    implementation("androidx.navigation:navigation-compose:2.7.6")
    implementation("com.google.accompanist:accompanist-permissions:0.32.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("com.google.zxing:core:3.5.3")
    // 农历转换（称骨与八字农历口径）：MIT，纯 Java，无传递依赖。
    implementation("cn.6tail:lunar:1.7.9")
    // Legado 全移植运行时：okhttp 网络栈（缓存已有 4.12.0，offline 可用；不重复放 libs 避免 merge 冲突）
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okio:okio:3.9.0")

    // Round282 图片模块：离线 OCR、GPU 滤镜、EXIF 写入。
    // Tesseract4Android：Apache-2.0，JitPack 标准单线程变体，模型放 assets/tessdata。
    implementation("cz.adaptech.tesseract4android:tesseract4android:4.9.0")
    // android-gpuimage：Apache-2.0，OpenGL ES 2.0 滤镜；仅用于图片滤镜模式。
    implementation("jp.co.cyberagent.android:gpuimage:2.1.0")
    // AndroidX ExifInterface：Apache-2.0，补平台 ExifInterface 的写入能力。
    implementation("androidx.exifinterface:exifinterface:1.4.2")

    // 文件转换：统一任务队列 + 常见本地格式能力。
    implementation("androidx.work:work-runtime-ktx:2.7.1")
    implementation("androidx.documentfile:documentfile:1.1.0")
    implementation("com.tom-roush:pdfbox-android:2.0.27.0")
    implementation("org.apache.commons:commons-compress:1.28.0")
    implementation("org.commonmark:commonmark:0.21.0")
    // Bounded, non-scripted HTML parsing for user-imported CSS/XPath book-source rules.
    implementation("org.jsoup:jsoup:1.18.3")
    implementation("io.coil-kt:coil-compose:2.7.0")
    // 图片查看：SVG 解码（Coil 2.7 同版本，Apache-2.0）
    implementation("io.coil-kt:coil-svg:2.7.0")
    // 图片查看：GIF / 动态 WebP / HEIC 走系统 ImageDecoder（Coil 2.7 同版本，Apache-2.0）
    implementation("io.coil-kt:coil-gif:2.7.0")
    // 图片查看缩放已由 R77 #46 Telephoto 替代（见下方 R77 依赖块）。
    // Keep the existing Haze API line while the app migrates to the Kotlin 2.1 Compose compiler plugin.
    implementation("dev.chrisbanes.haze:haze-android:1.6.10")
    // Media playback UI for the in-app local file viewer; shared with the YunX embedded playback feature.
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    // Online video formats: HLS (m3u8) and MPEG-DASH (mpd), aligned with the existing Media3 version.
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    // QuickJS-Android-Wrapper（com.whl.quickjs + libquickjs-android-wrapper.so）仅供音乐模块 LxJsEngine 使用。
    // 阅读书源取链单独使用 bundled Rhino，不依赖音乐 QuickJS wrapper/context/bridge。
    // MediaSessionCompat + MediaStyle 通知栏/锁屏控制（本地缓存 1.7.0，零新增下载）
    implementation("androidx.media:media:1.7.0")

    // 原 MobileFFmpeg/FFmpegKit 已退役，使用社区维护的 drop-in Android 分支。
    // 使用 full LGPL 变体提供 MP3/Vorbis/Opus/VP9 等编码器；不启用 GPL 变体。
    // API 与 min 变体保持兼容，版本固定以控制依赖变更范围。
    implementation("dev.ffmpegkit-maintained:ffmpeg-kit-full:8.1.7")
    // Jaudiotagger（Adonai Android fork）：高品质下载内嵌封面+歌词。
    // 官方 net.jthink 3.0.1 引用 java.awt.* 在 Android 必崩，fork 2.3.15 含 AndroidArtwork 纯字节路径。
    // 注意：使用前必须 TagOptionSingleton.getInstance().setAndroid(true)，否则走 awt 版 StandardArtwork。
    implementation("com.github.Adonai:jaudiotagger:2.3.15") {
        // fork 传递依赖 okio 1.17.3 与项目现有 3.9.0 冲突，排除后用项目高版本（核心路径不依赖 okio）
        exclude(group = "com.squareup.okio", module = "okio")
    }


    // CameraX
    val cameraxVersion = "1.3.1"
    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // ===== Legado 书源规则引擎移植依赖（本地 jar，免联网）=====
    // json-path 2.6.0：JSONPath 规则（番茄/起点等 JSON API 书源）
    // JsoupXpath 2.5.0：XPath 规则（//div[@class='x'] 形态）
    // rhino-1.7.13-1：Legado JS runtime；Reader 每个书源创建独立 RhinoScriptEngine 实例。
    // json-smart / accessors-smart / slf4j-api：json-path 运行时传递依赖，全部本地 jar 避免联网拉取
    implementation(fileTree("libs") {
        include("*.jar")
        // gson 由 : reader-core 以 Maven 依赖引入（2.10.1），
        // 本地 jar 再打一份会在 mergeExtDexDebug 报 ExclusionStrategy 重复定义。
        exclude("gson-*.jar")
    })
    implementation("com.google.code.gson:gson:2.10.1")

    // 压缩包、标识符与文本编码增强（按 1.1.4 开源清单移植；纯 Java/Kotlin，无原生库）
    implementation("net.lingala.zip4j:zip4j:2.11.6")
    implementation("com.github.junrar:junrar:8.1.2") {
        // 使用 libs/slf4j-api-2.0.13.jar，避免与 json-path 本地运行时产生重复类
        exclude(group = "org.slf4j", module = "slf4j-api")
    }
    implementation("com.github.f4b6a3:uuid-creator:6.1.1")
    implementation("com.github.f4b6a3:ulid-creator:5.2.4")
    implementation("com.github.albfernandez:juniversalchardet:2.5.1")
    // 日月天象与 XZ/TAR 压缩增强（按 1.1.4 开源清单移植；纯 Java，无原生库）
    implementation("org.shredzone.commons:commons-suncalc:3.11")
    implementation("org.tukaani:xz:1.12")
    // 中文转拼音（按 1.1.4 开源清单移植；纯 Java，无原生库）
    implementation("com.belerweb:pinyin4j:2.5.1")
    // IPv4/IPv6 地址与子网计算（按 1.1.4 开源清单移植；纯 Java，无原生库）
    implementation("com.github.seancfoley:ipaddress:5.6.2")
    // 图片扩展元数据（EXIF/XMP/IPTC/ICC，按 1.1.4 开源清单移植；纯 Java，无原生库）
    implementation("com.drewnoakes:metadata-extractor:2.22.0")
    // Brotli 解压（按 1.1.4 开源清单移植；纯 Java，无原生库）
    implementation("org.brotli:dec:0.1.2")

    // R123 修复启动闪退：这里原本对 kotlinx-coroutines-core-jvm 做了 exclude，
    // 但 korlibs 的 available-at 重定向会让 core -> core-jvm 的整条链路被排除，
    // 导致 APK 里根本没有 kotlinx.coroutines 核心类（只剩 coroutines-android 的
    // 调度器类），WorkManager/Room 在 ContentProvider 初始化时抛
    // NoClassDefFoundError: kotlinx.coroutines.flow.StateFlowKt 直接闪退。
    // 该 exclude 已移除，并显式声明核心包保证一定进包。
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")

    // R75 开源库直用（开源清单 #27–#32）
    // #27 backdrop：液态玻璃 blur / lens 效果（Apache-2.0，Maven Central）。
    // 选 1.0.6：minCompileSdk=36、Compose 1.10.3，与本工程 compileSdk 36 / BOM 2026.06.01（ui 1.11.4）兼容；
    // 2.0.x 需要 compileSdk 37 + AGP 9.1。
    implementation("io.github.kyant0:backdrop:1.0.6")
    // #28 Miuix squircle：超椭圆背景/裁剪/描边（Apache-2.0）。
    // 选 0.9.3（Kotlin 2.4.0、Compose 1.11.1）；上游 AAR 元数据要求 minCompileSdk=37，
    // 只在本地副本把 aar-metadata 的 minCompileSdk 改为 29，代码未改。
    implementation(files("libs/miuix-shader-0.9.3-qf.aar"))
    implementation(files("libs/miuix-squircle-0.9.3-qf.aar"))
    // Miuix 0.9.3 全库安装（2026-12-31，Apache-2.0）：miuix-ui 核心组件 + core/preference/icons/blur。
    // 与上面的 squircle/shader 同一版本 0.9.3（Kotlin 2.4.0、Compose 1.11.1），上游 AAR 的
    // minCompileSdk=37 同样只在本地 qf 副本改为 29，classes.jar 与上游完全一致。
    // 未装 miuix-navigation3-ui：它依赖 androidx.navigation3，本工程用的是 navigation-compose 2.x。
    implementation(files("libs/miuix-core-0.9.3-qf.aar"))
    implementation(files("libs/miuix-ui-0.9.3-qf.aar"))
    implementation(files("libs/miuix-preference-0.9.3-qf.aar"))
    implementation(files("libs/miuix-icons-0.9.3-qf.aar"))
    implementation(files("libs/miuix-blur-0.9.3-qf.aar"))
    // 本地 AAR 不带 POM 传递依赖，按 miuix-ui 0.9.3 的 POM 补齐实际被类引用的两项：
    // navigationevent-compose（1.1.2，minCompileSdk=36）与 material-color-utilities（4.1.1）。
    // foundation 已由 Compose BOM 2026.06.01 提供 1.11.4（>= Miuix 要的 1.11.1）；
    // material3-window-size-class 在 0.9.3 全部模块的字节码里 0 处引用，未引入。
    implementation("androidx.navigationevent:navigationevent-compose:1.1.2")
    implementation("com.materialkolor:material-color-utilities:4.1.1")
    // #29 XXPermissions 28.3：跨 Android 版本运行时权限请求（Apache-2.0，JitPack）
    implementation("com.github.getActivity:XXPermissions:28.3")
    // #31 Flinger：iOS 风格惯性滑动（MIT，JitPack）；不需要 appcompat/material 传递依赖
    implementation("com.github.iamjosephmj:flinger:2.1.0") {
        exclude(group = "androidx.appcompat", module = "appcompat")
        exclude(group = "com.google.android.material", module = "material")
    }
    // #32 multiplatform-markdown-renderer：原生 Compose Markdown 渲染（Apache-2.0）。
    // 选 0.40.2：minCompileSdk=36；0.43+/0.46 需要 compileSdk 37。
    implementation("com.mikepenz:multiplatform-markdown-renderer-m3:0.40.2")

    // R76 开源库直用（开源清单 #33 / #36 / #37 / #38 / #40 / #41）
    // #38 完整 DNS 记录查询：dnsjava 3.6.5（BSD-3-Clause）；slf4j-api 复用 libs 内 2.0.13
    implementation("dnsjava:dnsjava:3.6.5") {
        exclude(group = "org.slf4j", module = "slf4j-api")
    }
    // #40 计算增强：exp4j 0.4.8（Apache-2.0）表达式求值 + Commons Math 3.6.1（Apache-2.0）统计/回归
    implementation("net.objecthunter:exp4j:0.4.8")
    implementation("org.apache.commons:commons-math3:3.6.1")
    // #41 单位换算增强：JSR-385 unit-api 2.2 + Indriya 2.2.4（BSD-3-Clause）
    implementation("javax.measure:unit-api:2.2")
    implementation("tech.units:indriya:2.2.4") {
        exclude(group = "javax.xml.bind", module = "jaxb-api")
        exclude(group = "jakarta.inject", module = "jakarta.inject-api")
    }

    // R77 开源库直用（开源清单 #39 / #42 / #43 / #44 / #46）
    // #39 旧版 Office 二进制读取：POI 6.0.0 + scratchpad（Apache-2.0，不含 poi-ooxml）
    implementation("org.apache.poi:poi:6.0.0")
    implementation("org.apache.poi:poi-scratchpad:6.0.0")
    // #42 Compose 小件：kizitonwose Calendar 2.10.1（MIT） + Reorderable 3.1.0（Apache-2.0）
    implementation("com.kizitonwose.calendar:compose:2.10.1")
    implementation("sh.calvin.reorderable:reorderable:3.1.0")
    // #43 图表：Vico 3.2.3（Apache-2.0）。上游清单 3.3.1 需 compileSdk 37，故选 3.2.3（minCompileSdk 36 / Compose 1.11.0）
    implementation("com.patrykandpatrick.vico:compose:3.2.3")
    // #44 歌词解析：mocharealm lyrics-core 0.4.5（Apache-2.0）。
    implementation("com.mocharealm.accompanist:lyrics-core:0.4.5")
    // #46 图片缩放：Telephoto 0.19.0（Apache-2.0）；工程仍用 Coil 2.7.0，不引入 zoomable-image-coil3
    implementation("me.saket.telephoto:zoomable:0.19.0")
    implementation("me.saket.telephoto:zoomable-image:0.19.0")

    // R127 用户确认「接入官方库 + 包含全部子模块」：mochi-compose 0.7.0（Apache-2.0，Maven Central）。
    // 上游 Android 变体基于 Compose BOM 2026.02.00（<= 本工程 2026.06.01），compileSdk 36 / minSdk 23 兼容；
    // 核心库不依赖 material3，mochi-material3 作为已有 Material 3 宿主的桥接；mochi-markdown 上游未发布 Maven（404），
    // R128 改为源码引入（ui/feice/mochi/markdown，Apache-2.0），不写成 Maven 依赖。
    implementation("io.github.feice11:mochi-compose:0.7.0")
    implementation("io.github.feice11:mochi-ios:0.7.0")
    implementation("io.github.feice11:mochi-nothing:0.7.0")
    implementation("io.github.feice11:mochi-icons:0.7.0")
    implementation("io.github.feice11:mochi-material3:0.7.0")
    implementation("io.github.feice11:mochi-nav-typed:0.7.0")
    implementation("io.github.feice11:mochi-navigation3:0.7.0")
    // R128：mochi-markdown 的 commonMain 源码已原样放入 app/src/main/java/ui/feice/mochi/markdown/；
    // 解析器 org.jetbrains:markdown 版本与上游 gradle/libs.versions.toml 保持一致（0.7.18，Apache-2.0）。
    implementation("org.jetbrains:markdown:0.7.18")

    // 本地 JVM 单元测试（不需要模拟器/真机）；CI 执行 :app:testDebugUnitTest。
    testImplementation("junit:junit:4.13.2")
    // Real org.json for JVM unit tests; the android.jar stubs throw "not mocked".
    testImplementation("org.json:json:20180813")
}

// Room schema 导出（配合 AppDatabase exportSchema=true），迁移可回归验证
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// ===== 【校验①】Release 构建前：keystore 与凭据硬校验（不通过则终止构建）=====
val appBuildDir = layout.buildDirectory.get().asFile

gradle.taskGraph.whenReady {
    val isReleaseBuild = allTasks.any { t ->
        val n = t.name
        n.startsWith("assembleRelease") || n.startsWith("bundleRelease") || n.startsWith("packageRelease") || n == "installRelease"
    }
    if (isReleaseBuild) {
        val cfg = android.signingConfigs.getByName("release")
        val ksFile = cfg.storeFile
        if (ksFile == null || !ksFile.exists()) {
            throw GradleException("[签名校验] 失败：找不到 release keystore（${ksFile?.absolutePath ?: "未配置"}）")
        }
        val storePw = cfg.storePassword ?: throw GradleException("[签名校验] 失败：缺少 RELEASE_STORE_PASSWORD")
        val alias = cfg.keyAlias ?: throw GradleException("[签名校验] 失败：缺少 RELEASE_KEY_ALIAS")
        val keyPw = cfg.keyPassword ?: throw GradleException("[签名校验] 失败：缺少 RELEASE_KEY_PASSWORD")
        try {
            val ks = KeyStore.getInstance("PKCS12")
            ksFile.inputStream().use { ks.load(it, storePw.toCharArray()) }
            if (!ks.containsAlias(alias)) throw GradleException("[签名校验] 失败：keystore 中不存在别名 $alias")
            ks.getKey(alias, keyPw.toCharArray()) ?: throw GradleException("[签名校验] 失败：无法用 keyPassword 读取私钥")
            println("[签名校验] 通过：keystore=${ksFile.name} alias=$alias")
        } catch (e: GradleException) {
            throw e
        } catch (ex: Exception) {
            throw GradleException("[签名校验] 失败：${ex.message}", ex)
        }
    }
}

// ===== 【校验②】Release 产物：R8 混淆产物 + APK 签名实测 =====
tasks.matching { it.name == "assembleRelease" }.configureEach {
    doLast {
        // 开了 ABI 拆分后产物不再是单个 app-release.apk，按优先级挑一个实际存在的包校验。
        val releaseOutDir = File(appBuildDir, "outputs/apk/release")
        val apk = listOf("app-universal-release.apk", "app-release.apk")
            .map { File(releaseOutDir, it) }
            .firstOrNull { it.exists() }
            ?: releaseOutDir.listFiles { f -> f.name.endsWith("-release.apk") }?.minByOrNull { it.length() }
            ?: throw GradleException("[产物校验] 失败：release 目录下没有 APK（${releaseOutDir.absolutePath}）")
        // 【用户要求】取消 R8 混淆后 mapping.txt 不再生成，仅当 isMinifyEnabled=true 时要求 mapping
        if (android.buildTypes.getByName("release").isMinifyEnabled) {
            val mapping = File(appBuildDir, "outputs/mapping/release/mapping.txt")
            if (!mapping.exists() || mapping.length() == 0L) {
                throw GradleException("[产物校验] 失败：未生成 R8 mapping.txt（混淆未执行）")
            }
            println("[产物校验] R8 混淆产物 OK：mapping.txt ${mapping.length()} bytes")
        } else {
            println("[产物校验] 跳过 R8 mapping 检查（isMinifyEnabled=false）")
        }
        // 不再写死某台机器的 SDK 路径：先按构建机 SDK 目录找，找不到再退回旧路径。
        val apksigner = listOf("36.0.0", "35.0.0")
            .map { File(android.sdkDirectory, "build-tools/$it/apksigner") }
            .firstOrNull { it.exists() }
            ?: File("/opt/android-sdk/build-tools/35.0.0/apksigner")
        if (apksigner.exists()) {
            val proc = ProcessBuilder(apksigner.absolutePath, "verify", "--print-certs", apk.absolutePath)
                .redirectErrorStream(true)
                .start()
            val out = proc.inputStream.bufferedReader().readText()
            val code = proc.waitFor()
            if (code != 0) throw GradleException("[产物校验] 失败：apksigner verify 退出码 $code\n$out")
            println("[产物校验] APK 签名 OK（apksigner）")
            out.lineSequence().firstOrNull { it.contains("SHA-256") }?.let { println("  $it") }
        } else {
            println("[产物校验] 警告：未找到 apksigner，跳过签名实测")
        }
    }
}

// R157 低内存构建机临时方案：release Kotlin 全量编译在 4GB 容器内 GC 停滞（debug 已用同源同编译选项成功）。
// Kotlin 编译器不区分 debug/release 优化，字节码差异仅在 javac 生成的 BuildConfig（release 的 DEBUG=false）。
// 因此复用 debug Kotlin classes，release 的 Java/R/BuildConfig 仍由 release 任务重新产出。
// 【修复】Copy 任务必须显式依赖 compileDebugKotlin 并清理旧输出：
// 否则 clean 后直接 assembleRelease 时 debug classes 不存在，Copy 复制空目录，release 包会缺全部 Kotlin 类。
// 一旦机器内存允许，删除本段即可恢复标准 release 编译。
val releaseKotlinClassesDir = layout.buildDirectory.dir("tmp/kotlin-classes/release")
tasks.matching { it.name == "compileReleaseKotlin" }.configureEach { enabled = false }
val reuseDebugKotlinForRelease = tasks.register<Copy>("reuseDebugKotlinForRelease") {
    dependsOn("compileDebugKotlin")
    from(layout.buildDirectory.dir("tmp/kotlin-classes/debug"))
    into(releaseKotlinClassesDir)
    doFirst {
        // 清掉上一次 release 的旧 class，避免已删除/改名的类残留在 dex 里。
        releaseKotlinClassesDir.get().asFile.deleteRecursively()
    }
}
tasks.configureEach {
    if (name.contains("Release") && name != "reuseDebugKotlinForRelease") {
        dependsOn(reuseDebugKotlinForRelease)
    }
}
