# Round261 补充 12-12 更新公告（未打包）

日期：2026-12-12

## 背景

应用内公告此前最新一条仍是 2026-12-09 的 v2.3 修复与功能更新，12-10 至 12-12 的首页四主题、iOS 导航、清理信息面板与清理报告等改动没有进入公告，用户从首页/设置打开公告只能看到旧内容。

## 处理

在 `AppVersion.kt` 新增并置顶 `v2_3_experience_2026_12_12`：

- 标题：v2.3 体验增强更新
- 日期：2026-12-12
- 正文按界面、清理、音乐、阅读与视频、文件与工具、修复六组组织。
- 覆盖首页/导航四主题、四主题动效、清理信息面板与报告、音乐平台隔离与榜单扩容、阅读器书源兼容、在线影视合并、文件管理器双窗口与快传迁移。
- 保留 2026-12-09、2026-11-12、2026-11-08、2026-10-23、2026-10-18 全部历史公告。

同步更新：

- `ANNOUNCEMENT_ID` → `v2_3_experience_2026_12_12`
- `ANNOUNCEMENT_TITLE` → `v2.3 体验增强更新`
- `ANNOUNCEMENT` → 新公告正文

## 触发逻辑

- `ANNOUNCEMENTS.first()` 现在是 12-12 公告。
- 首页仍按“版本代码变化或最新公告未读”自动展示；新 ID 未读会弹一次。
- `markLatestAnnouncementSeen` 仍把最新 ID 写入已读，并从首页/设置两个入口保持一致。
- 版本号保持 2.3 / versionCode 93，没有为了公告单独升版本。

## 验收

- 新公告位于列表首位，历史公告数量和内容不变。
- 公告 ID 与最新常量一致。
- `:app:compileDebugKotlin` 退出码 0。

## 编译

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL in 2m 55s`，退出码 0。

## 未做

- 未改公告弹窗 UI、首页触发逻辑和版本号。
- 未打包 APK，未真机验证自动弹出与已读同步。
