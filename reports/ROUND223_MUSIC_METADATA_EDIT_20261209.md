# Round223 — 本地音乐信息编辑与来源纠偏

- 日期：2026-12-09
- 版本：2.3 / versionCode 93（对外版本仍为 2.3）
- 范围：本地音乐信息编辑、封面覆盖、播放队列/恢复、本地库扫描；已完成 `:app:compileDebugKotlin` 编译验证（BUILD SUCCESSFUL），未 assembleDebug、未构建 APK。

## 完成内容

### 1. 播放页“编辑歌曲信息”
`MediaPlayerScreen.kt` 的 `TrackInfoSheet` 在本地曲目下新增“编辑歌曲信息”入口：

- 可编辑标题、歌手、专辑、专辑艺术家、年份、曲风、曲目编号、作曲。
- 可通过系统 `OpenDocument` 选择自定义封面，并尝试取得持久读权限。
- 编辑面板明确提示“只修改本机显示，不写入音频文件；留空表示沿用原值”。
- 保存后立即更新当前播放状态、当前队列项和歌曲信息面板；封面预览同步刷新。

### 2. 本机覆盖层
新增 `MusicMetadataOverrides.kt`：

- 使用 `music_metadata_overrides_v1` SharedPreferences + JSON 保存覆盖，按稳定 `content://`、`file://` 或无 scheme 本地 URI 归档。
- 在线流 URL 不参与覆盖，避免 URL 过期或换链后错配。
- 最多保留 200 条，按更新时间裁剪；文本字段有长度上限。
- `loadAll` 使用原始 JSON 字符串做内存缓存，避免本地库扫描和队列构建时反复解析。
- 覆盖层只影响本机显示，不修改原始音频文件、MediaStore 记录或标签二进制。

### 3. 播放链路应用覆盖
`MediaPlaybackRepository` 扩展：

- `setMedia`、`setQueue`、`appendQueue`、`restoreSavedQueue` 和队列切歌都应用标题/歌手/专辑/封面覆盖。
- `refreshAudioDetails` 把覆盖的专辑艺术家/年份/曲风/曲目编号/作曲合并进实际标签读取结果。
- 新增 `MediaRepository.updateCurrentIdentity(...)`；覆盖写入本机偏好并同步更新内存缓存，刷新标签时优先读取新覆盖。
- 重启恢复队列时能从覆盖层还原编辑后的展示信息。

### 4. 本地音乐库
`MusicLibraryScreen`：

- `LibrarySong` 增加 `coverUri`；扫描时一次性读取覆盖层，应用标题/歌手/专辑和自定义封面。
- 列表封面优先使用用户自定义封面，否则回落到内嵌/联网封面。
- 建立播放队列时继续使用覆盖后的标题/歌手/专辑。

### 5. 来源标签纠偏
修复两个会污染歌曲信息的来源标签问题：

- 歌词匹配回调原先会把歌词平台写入 `playbackSource`、把歌词音质写入 `playbackQuality`；现在只补封面，不改实际音频来源。
- 本地歌曲联网补封面原先会把在线平台写成音源/音质；现在只更新封面，音源仍显示“本地文件”，音质仍显示本地音频。已有自定义封面时跳过联网封面补全，避免覆盖用户选择。

## 涉及文件

- `app/src/main/java/com/toolbox/allinone/media/MusicMetadataOverrides.kt`（新增）
- `app/src/main/java/com/toolbox/allinone/media/MediaPlayerScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicLibraryScreen.kt`
- `app/src/main/java/com/toolbox/allinone/domain/MediaRepository.kt`
- `app/src/main/java/com/toolbox/allinone/data/media/MediaPlaybackRepository.kt`
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetBackdropRenderer.kt`（`Color.transparent` → `Color.TRANSPARENT`，编译修复）
- `app/build.gradle.kts`
- `README.md`、`docs/release/RELEASE_NOTES_v2.3.md`、`CHANGELOG_v2.3.md`

## 编译验证（2026-12-09 补做）

- 环境：JDK 17.0.21.1（`/home/user/android-build/jdk-17.0.21.1+2`）、本地 Android SDK（`local.properties` → `/home/user/android-build/sdk`）、Gradle 9.0.0 Wrapper，单次构建使用 `--no-daemon`。
- 命令：`./gradlew :app:compileDebugKotlin --no-daemon --console=plain -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"`。
- 结果：**BUILD SUCCESSFUL in 6m 20s**，73 个任务（1 executed / 72 up-to-date），Kotlin 错误 0 条、警告 365 条（均为既有代码的废弃 API、冗余类型转换、可空性提示等），已重新产出 `app/build/tmp/kotlin-classes/debug/.../MediaPlayerScreenKt.class` 等 class 文件（完整日志见 `reports/ROUND223_GRADLE_COMPILE_20261209.log`；两次失败尝试的原始日志保留在本地 `build_r223_compile.log` / `build_r223_compile3.log`，未入包）。
- 编译暴露并已修复的缺陷：`WidgetBackdropRenderer.kt` 第 106/117/129 行把不存在的 `Color.transparent` 当作常量使用，首次编译直接报 3 条 `Unresolved reference 'transparent'`；已改为 Compose 常量 `Color.TRANSPARENT`，修复后编译通过。
- 中途一次失败不是源码问题：Kotlin 后端 codegen 阶段抛出 `CompilationException: Couldn't transform method node: MediaPlayerScreen(...)`，根因为 `java.lang.OutOfMemoryError: Java heap space`——`~/.gradle/gradle.properties` 把构建堆限制在 1100m，而 `MediaPlayerScreen` 的 Compose 函数体（约 780 行、MAXLOCALS 203）codegen 需要更多堆；把 `org.gradle.jvmargs` 提到 2560m 后同一源码即通过，未改动该函数结构。历史遗留的构建卡住进程（wrapper 2379 / daemon 2430）已随环境重置消失，本轮确认无残留守护进程。
- 边界：编译链路只验证到 `:app:compileDebugKotlin`；Lint 未执行，真机/模拟器功能验收未做；既有 365 条 warning 未清理。

## APK 构建（2026-12-09 补做）

- 命令：`./gradlew :app:assembleDebug --offline --no-daemon --console=plain -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"`，**BUILD SUCCESSFUL in 5m 22s**，123 个任务（5 executed / 118 up-to-date），Kotlin 错误 0。
- 产物（`app/build/outputs/apk/debug/`）：`app-arm64-v8a-debug.apk` 181,111,425 B、`app-universal-debug.apk` 221,840,263 B、`app-x86_64-debug.apk` 187,874,770 B。
- 校验：`aapt2 dump badging` 得到 `package='com.toolbox.allinone' versionCode='93' versionName='2.3'`，应用名“清风工具箱”，targetSdk 35；`apksigner verify -v` 报 `Verifies`，仅 APK Signature Scheme v2 生效（v1/v3/v4 为 false）；证书 DN `C=US, O=Android, CN=Android Debug`（SHA-256 `5cfceee497bd4d49f1162bd00754ae1104c5658b8c732423db98373261b0d929`），即 **debug 签名**，不是 release 签名；`zipalign -c -v 4` 通过。
- arm64-v8a 包 SHA-256：`4359411dab9e9699c65dcdc5a6707d8458b707317ebfacc6db6ef962d07fc3de`；universal 包 SHA-256：`68945b573d49ffaf1f818965eec95f7ebfce41b0f2c7f6c7f2523271fdaccc62`。构建日志见 `reports/ROUND223_GRADLE_ASSEMBLE_20261209.log`。
- 边界：debug 构建、未签名 release、未做 Lint、未安装到设备、未做真机功能验收。

## 验证与边界

- `python3 tools/qf_quality_gate.py`：XML 160/160，Kotlin 533 文件扫描，路由/资源错误 0，警告 0；保留既有 `style/Theme.ToolboxApp` 多限定符重复错误 1 条（非本轮新增）。
- `:app:compileDebugKotlin` 与 `:app:assembleDebug` 均已通过（见上两节）；debug 签名 APK 已产出，未做真机安装与功能验收，本报告不声称设备验收通过。
- 覆盖信息是“本机显示层”，不写入音频文件；卸载应用或清除数据后丢失。
- 自定义封面依赖系统持久 URI 权限；提供方不支持持久授权或用户移动/删除图片时会回落到内嵌/联网封面。
- 留空字段表示沿用原值，不能把已有标签强制清空；标签写回文件、批量编辑、封面裁剪尚未实现。
- 本地音乐库列表在编辑后若已处于内存中，需要刷新/重进页面才能看到最新标题；播放页和重启恢复会立即应用。
