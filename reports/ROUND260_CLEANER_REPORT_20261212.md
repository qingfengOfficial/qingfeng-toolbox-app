# Round260 清理报告导出（未打包）

日期：2026-12-12

## 目标

让垃圾清理结果可以带出页面：用户扫描后能生成一份可复制、可系统分享的纯文本报告，便于自己留档或发给别人判断。

## 入口

- 顶部栏新增分享图标，扫描结果为空时禁用。
- “垃圾构成分析”标题右侧新增“报告”文字按钮。

两处都打开同一个 Material3 `AlertDialog` 预览，报告过长时在对话框内滚动。

## 报告内容

- 生成时间。
- 共享存储已用 / 可用 / 总计。
- 本次扫描覆盖字节、项目数、耗时。
- 可回收总额，以及安全项 / 复核项拆分。
- 深度扫描是否开启。
- 分类构成：每类字节、项目数、占可回收比例、安全/复核属性。
- 重点文件前 6 项：文件名、大小、分类、安全属性、父路径、修改时间。
- 受保护目录与二次确认说明。

## 操作

- **复制**：写入系统剪贴板，关闭对话框并在页面显示“清理报告已复制到剪贴板”。
- **分享**：`Intent.ACTION_SEND` + `text/plain` 调起系统分享面板；没有可用应用时在页面提示。
- **关闭**：不改变扫描结果、勾选状态与滚动位置。

## 验收

- 报告文本由当前 `ScanSummary` + `StorageSnapshot` 实时生成，不是写死示例。
- 入口在有结果时可用，无结果时禁用；复制/分享不触发重新扫描或删除。
- `:app:compileDebugKotlin` 退出码 0。

## 编译

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL in 5m 34s`，退出码 0。

## 边界与未做

- 只改 `FileCleanerScreen.kt` 的报告入口、报告文本、预览与分享辅助；未改扫描/删除逻辑。
- 不使用 FileProvider，不落临时文件；分享内容为纯文本，不包含文件本体。
- 未打包 APK，未真机调起分享面板验收。
