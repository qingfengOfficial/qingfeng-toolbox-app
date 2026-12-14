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
        versionCode = 25
        versionName = "2.5"
    }
    // 【性能】按 ABI 拆分：arm64 设备不再携带 x86_64 的 ffmpeg 动态库，安装包显著缩小。
    // universalApk 保留一个全架构兜底包，模拟器/特殊设备仍可安装。
    splits {
        abi {
            isEnable = true
            reset()
            include("arm64-v8a", "x86_64")
            isUniversalApk = true
        }
    }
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
    // 图片查看：缩放/平移/双击（Compose 原生，Apache-2.0）
    implementation("net.engawapg.lib:zoomable:1.6.1")
    // Keep the existing Haze API line while the app migrates to the Kotlin 2.1 Compose compiler plugin.
    implementation("dev.chrisbanes.haze:haze-android:0.4.0")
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
