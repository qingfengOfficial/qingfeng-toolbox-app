# 清风工具箱构建说明（Round134 可构建基线）

本文是 `清风工具箱 v2.3 / versionCode 5` 的本机构建与验证入口。源码包按项目约定不包含 `local.properties`、签名材料、`build/`、`.gradle/` 和 `.git`，因此首次构建需要先配置本机 SDK。

## 1. 环境要求

| 项目 | 版本 |
|---|---|
| JDK | 17（`JAVA_HOME` 指向 JDK 17） |
| Android SDK Platform | `android-36` |
| Android SDK Build-Tools | `36.0.0`（如本机没有，AGP 会尝试从 Google Maven 下载） |
| Gradle | 9.0.0（Wrapper 已固定；也可用本机同版本 Gradle） |
| 内存 | 建议至少 4 GB 可用；`gradle.properties` 已设置 2560 MB Gradle 堆 |

`local.properties.example` 是模板。复制为 `local.properties` 并写入本机 SDK 路径：

```properties
sdk.dir=/path/to/your/android-sdk
```

`local.properties` 已被 `.gitignore` 排除，不要提交或打进源码包。

## 2. 首次构建

在包含 `settings.gradle.kts` 的工程根目录执行：

```bash
./gradlew :app:assembleDebug
```

Windows：

```bat
gradlew.bat :app:assembleDebug
```

产物：

```text
app/build/outputs/apk/debug/app-debug.apk
```

## 3. 单元测试

本地 JVM 单元测试不需要模拟器或真机：

```bash
./gradlew :app:testDebugUnitTest
```

当前已覆盖的纯逻辑：

- `Updater` 版本比较（数值段、预发布、非法版本回退）；
- `ReaderSourceResponseDecoder`（BOM、GBK、gzip、zlib/raw deflate、压缩/解压上限、未知编码）；
- `MusicLogSanitizer`（URL 脱敏、Authorization、token、Cookie、换行注入）。

报告位置：`app/build/reports/tests/testDebugUnitTest/index.html`。

### 3.1 首次真实构建记录（2026-12-03）

隔离 Linux 构建环境实测组合：JDK 17.0.21.1 + Gradle 9.0.0 + Android SDK Platform 36 + Build-Tools 36.0.0（AGP 另自动安装了 35.0.0）。执行结果：

- `:app:assembleDebug`：通过，约 5 分 48 秒，产出 `app/build/outputs/apk/debug/app-debug.apk`；
- APK：213 MB，`com.toolbox.allinone`，versionCode 5 / versionName 2.3；
- `:app:testDebugUnitTest`：通过，19 个测试、0 失败、0 错误；
- `feature-yunx/schemas/com.yunx.app.data.db.AppDatabase/24.json` 已生成；
- `:app:lintDebug` 已执行但未通过（80 errors/950 warnings，未清零）；安装、真机、双设备、真实账号均未执行。

若你的机器内存低于 4 GB，可用下面的参数降低堆占用（不要修改工程默认值）：

```bash
./gradlew :app:assembleDebug --no-daemon --max-workers=2 \
  -Dorg.gradle.jvmargs="-Xmx1800m -XX:MaxMetaspaceSize=512m" \
  -Pkotlin.daemon.jvmargs="-Xmx1024m"
```

> 这些测试只覆盖不依赖 Android 框架的纯 Kotlin 逻辑。Compose、Room、SAF、DownloadManager 等仍需要仪器测试或真机验证。

## 4. Lint

```bash
./gradlew :app:lintDebug
```

首次运行建议先只看 `Error`，不要为了清零历史 warning 大面积改代码。报告位置：`app/build/reports/lint-results-debug.html`。

## 5. CI

仓库提供 `.github/workflows/android-ci.yml`：

- 使用 JDK 17、Android SDK 36；
- 用 `gradle/actions/setup-gradle` 安装 Gradle 9.0.0，**不依赖源码包内指向腾讯镜像的 Wrapper**；
- 执行 `:app:assembleDebug` 与 `:app:testDebugUnitTest`；
- 上传 debug APK 和测试报告。

当前源码已完成首次真实编译，CI 作为回归门禁使用；若 CI 变红，按日志定位编译/测试回归，不要把它当成工程不可用。

## 6. Release 签名

Release 构建要求真实签名配置，缺失会由 `app/build.gradle.kts` 的签名校验任务直接终止。推荐放在 `local.properties`（不要提交）：

```properties
RELEASE_STORE_FILE=/absolute/path/to/release.keystore
RELEASE_STORE_PASSWORD=<store-password>
RELEASE_KEY_ALIAS=<key-alias>
RELEASE_KEY_PASSWORD=<key-password>
```

也可以使用同名环境变量。`RELEASE_STORE_FILE` 缺省为工程根目录的 `release.keystore`，该文件已被 `.gitignore` 排除。

```bash
./gradlew :app:assembleRelease
```

## 7. 常见问题

### 7.1 Wrapper 下载失败（DNS / 镜像不可达）

`gradle/wrapper/gradle-wrapper.properties` 指向腾讯镜像。若本机或 CI 无法访问：

- 优先用本机已安装的 Gradle 9.0.0 执行 `gradle :app:assembleDebug`；
- 或提前把 `gradle-9.0.0-all.zip` 放入 `~/.gradle/wrapper/dists/` 对应目录；
- **不要**为了绕过网络问题修改镜像 URL 或升级 Gradle/AGP/Kotlin 版本；构建配置变更需要单独评审。

### 7.2 找不到 `android-36`

```bash
sdkmanager --install "platforms;android-36" "build-tools;36.0.0" "platform-tools"
```

### 7.3 AAPT2 报错

Round134 已从 `gradle.properties` 移除机器特定的 `android.aapt2FromMavenOverride=/opt/android-sdk/...`。AAPT2 现在由 AGP 从本地 SDK 或 Google Maven 解析。若某台机器确实需要覆盖，请写在**本机** `~/.gradle/gradle.properties`，不要写进工程。

### 7.4 Room / KSP schema

- 主应用与 `feature-yunx` 均使用 KSP（Round134 起主应用从 KAPT 迁移到 KSP；Room 2.8.5 的 KAPT 处理器不支持 Kotlin 2.4 元数据），主应用 schema 输出到 `app/schemas/`，YunX schema 输出到 `feature-yunx/schemas/`。

首次构建后应能看到对应 `*.json`。新增 Entity 或改表时必须同时提交 schema 与迁移。

### 7.5 QuickJS `.so` 或 ABI 报错

`app/src/main/jniLibs/` 只包含 `arm64-v8a`、`armeabi-v7a`、`x86_64` 三个 ABI 的 `libquickjs-android-wrapper.so`。x86 模拟器或未覆盖的 ABI 会在音乐取链时失败。该二进制的来源/授权仍是发布 blocker，见 `THIRD_PARTY_NOTICES.md`。

### 7.6 内存不足

`gradle.properties` 默认 `-Xmx2560m`。低内存机器可在**本机** `~/.gradle/gradle.properties` 调低，不要改工程默认值。

## 8. 验证顺序（建议）

1. `:app:assembleDebug` 编译通过；
2. `:app:testDebugUnitTest` 全绿；
3. 安装 debug APK，冷启动无崩溃；
4. 10 条主路由可达：首页、工具、音乐、阅读、视频、文件、快传、网盘解析、天气、设置；
5. 再跑 `:app:lintDebug`，按 Error 逐项修；
6. 最后才做 release 签名与真机矩阵。

## 9. 不要做的事

- 不要把 `local.properties`、keystore、密码、Token 提交或打进源码包；
- 不要修改 `gradle-wrapper.properties` 的镜像 URL 来"碰运气"；
- 不要在未编译前继续堆新功能；
- 不要把静态 `tools/` 检查结果写成"编译通过/真机通过"。
