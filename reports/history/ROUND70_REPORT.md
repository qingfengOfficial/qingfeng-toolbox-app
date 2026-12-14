# 清风工具箱 v2.2 · Round70 整改报告

**基线源码：** `清风工具箱_v2.2_Round69_阅读器分页队列与视频轨道及小组件增强_20261101.tar.gz`  
**日期：** 2026-11-01  
**性质：** 基于 Round69 的增量源码整改与离线静态回归。

## 1. 本轮完成内容

### 1.1 阅读分页上限与章节末尾
- 原分页锚点循环在达到 `maxPages` 后停止，而追加最终滚动位置又要求仍有空余预算；极长章节刚好耗尽预算时，索引可能没有最后一个滚动锚点。
- 现在将预算夹紧到 2–20,000，并在生成正文锚点时保留一个槽位，最终滚动位置可在预算内追加。
- 总锚点数不会超过上限；保留原有行对齐、视口重叠、零进度保护和重复锚点过滤。
- 仍然是 Compose 实测行位置上的滚动分页导航，不是完整 EPUB 固定页重排引擎。

### 1.2 视频内嵌字幕轨道识别
- 字幕轨道现在显示语言与 MIME 类型提示。
- 标记并展示默认字幕、强制字幕和可自动选择状态，帮助用户区分同一视频的多个字幕轨。
- 保留原有自动选择、关闭内嵌字幕、指定轨道选择行为；没有增加 Media3 依赖。

### 1.3 天气小组件时间可信度
- 新增 5 分钟设备时钟偏差容忍值；缓存更新时间若明显位于当前时间之后，状态标记为“时间异常”。
- 桌面组件元信息提示“设备时间异常”，应用内原生预览显示相同状态。
- 既有 3 小时陈旧阈值与待同步/缓存/实时区分保持不变。

## 2. 源码变更范围

修改既有文件：
- `app/src/main/java/com/toolbox/allinone/reader/ReaderPageMap.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/widget/WidgetDataSource.kt`
- `app/src/main/java/com/toolbox/allinone/widget/ExtraWidgets.kt`
- `app/src/main/java/com/toolbox/allinone/widget/NativeWidgetPreview.kt`
- `tools/test_round69_paging_queue_tracks_widgets.py`（将旧断言更新为预算预留后的行为）

新增文件：
- `tools/test_round70_reader_tracks_weather.py`
- 本轮报告、变更清单和 `reports/` 回归日志。

未删除源码文件；未改动 `AndroidManifest.xml`、Gradle 镜像源、依赖版本或项目架构。音乐、阅读、视频各自独立主题的约定未改变。

## 3. 静态验证结果

- `tools/test_*.py`：34 个脚本。
- 另执行质量门禁、阅读/视频 UI 专项、安全专项：3 个命令。
- 总计 37 个命令全部退出码 0；587 条 PASS；0 条失败断言。
- Round70 新增专项：23/23；Round69 既有专项：25/25。
- 阅读/视频 UI 专项：11/11；安全专项：17/17。
- 质量门禁：XML 151/151；扫描 Kotlin 源文件 380 个；Composable 导航目标 76 个、重复 0；Android 资源引用 157 个、未解析 0；0 errors / 0 warnings。

## 4. 尚未完成的设备验收

- 没有运行 `compileDebugKotlin`、`assembleDebug`、APK 安装、模拟器或真机测试；静态测试不等同于 Kotlin 编译成功或运行期行为正确。
- 没有验证 20,000 锚点上限下超长章节的实际翻页手感；需在超长文本、超大字号和不同屏幕尺寸下测试。
- 字幕轨元信息是否由实际媒体容器提供，取决于视频源；不同字幕编码、forced/default 标记需要多格式样本验收。
- 设备时间偏差提示依赖系统墙上时钟；时区变化与网络授时后的状态刷新需要真机验收。
- 未执行 60/90/120Hz 帧时间基准测试。

## 5. 项目约束

保持清风工具箱与旧 ADB 工具箱代码库分离；不更换 Gradle 镜像源，不升级依赖，不合并音乐/阅读/视频主题。
