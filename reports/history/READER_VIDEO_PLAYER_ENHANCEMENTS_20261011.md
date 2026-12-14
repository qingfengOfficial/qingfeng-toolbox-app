# 清风工具箱 v2.2 阅读器与视频播放器增强记录

日期：2026-10-11  
基础版本：`清风工具箱_v2.2_视频客户端进阶功能闭环_20261011.tar.gz`  
设计依据：`docs/reader-video-design/` 下的小说阅读 App 功能实现方案、开源视频客户端 UI 方案、开源视频客户端零服务端方案。

## 本轮落地范围

### 阅读器：纸本风格独立保留

- 新增按书保存的左右页边距（8–42 dp）、段首缩进、正文两端/左对齐设置。
- 新增本机阅读亮度调节；默认可恢复跟随系统。离开阅读页或恢复系统亮度时，将窗口亮度还原，避免影响其他页面。
- 新增系统 TTS 朗读速度（0.7×–1.6×），保存为每本书的设置，并提供全局默认值。
- 新增阅读页沉浸显示：轻触正文收起/显示阅读工具栏。
- 新增可拖动的本章进度条，可快速跳到章节内位置。
- 阅读设置底部面板改为可滚动，适配较矮屏幕；字号、行距、边距、缩进和对齐变化时，以字符锚点尝试恢复到原阅读位置。
- 全局阅读设置同步增加上述默认排版选项；老版本偏好缺少新增字段时会使用默认值，不需要迁移旧数据。

### 视频播放器：影院深色／蓝紫配色独立保留

- 播放时间与进度条改为约每 500 ms 刷新，避免时间显示等待外层最近播放列表刷新。
- 增加上一条、下一条控制；在自动下一条关闭时仍可手动切换。
- 增加可选自动播放下一条，并保存在本机；顺序沿用当前搜索结果或最近播放列表，不声称是独立的播放队列系统。
- 增加 15 / 30 / 45 / 60 / 90 分钟定时暂停，支持取消；全屏与普通播放页都可进入该面板。
- 倍速（0.5×–2×）与画面比例（适应、填满、裁切）保存在本机，下次打开时恢复。
- 内嵌字幕选择面板增加“关闭内嵌字幕”。
- 播放状态消息区区分错误与普通状态，错误时提供重新准备播放器的操作。
- 两个 PlayerView 不再在每次进度刷新时重复设置同一播放器实例。

### 模块隔离

本轮只修改阅读器与视频模块相关文件。没有更改音乐 UI、音乐主题配置、音乐播放链路，也没有把音乐、阅读和视频抽成同一个主题或导航组件。阅读保留暖纸本风格；视频保留独立影院深色/蓝紫风格。

## 本轮修改的 Kotlin 文件

- `app/src/main/java/com/toolbox/allinone/reader/ReaderModels.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderDefaultPreferencesStore.kt`
- `app/src/main/java/com/toolbox/allinone/data/reader/ReaderPreferencesRepository.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderHubScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`

## 验证结果

静态质量门禁：

- XML 解析：143 / 143
- Kotlin 源文件扫描：265
- Compose 导航目标：71，重复路由：0
- Android 资源引用：135，未解析引用：0
- 静态检查错误：0；警告：0

已再次尝试 `./gradlew :app:compileDebugKotlin --no-daemon --stacktrace`。Gradle Wrapper 在下载 Gradle 8.11.1 前因 `UnknownHostException: mirrors.cloud.tencent.com` 失败，尚未进入 Kotlin 编译阶段；本执行环境也未配置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`。没有更改项目镜像源，没有生成 APK，也没有声称编译或真机验证通过。

Kotlin 的独立语法扫描未发现 `expecting`、`Unexpected tokens` 等解析诊断；由于缺少 Android、Compose 和 Media3 classpath，此检查不能替代 Gradle 编译或类型检查。

## 仍未覆盖的设计范围

本轮是功能增量而非宣称整份设计文档所有条目完成。阅读器仍缺少真正基于 `StaticLayout` / 字符偏移索引的仿真翻页/分页引擎、划线批注/批注导出、后台持续听书与锁屏媒体控件、TTS 定时关闭、字体库和完整 EPUB3/CSS 兼容。视频播放器仍缺少自定义双击/滑动手势 HUD、画中画、投屏、离线下载、独立可编辑播放队列、TV/平板焦点布局，以及完整的字幕外观/位置记忆。需要在能运行 Android 构建的环境中完成编译与逐项集成测试后，再判定为发布级完成。
