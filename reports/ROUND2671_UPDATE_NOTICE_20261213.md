# Round267.1 补充 12-13 更新公告（未打包）

日期：2026-12-13

## 背景

应用内最新一条公告仍是 2026-12-12 的“v2.3 体验增强更新”。Round267 已完成 iOS 分组式主题、解析页去公告、音乐排行榜分批上拉与视觉重做，但公告页仍看不到这些内容。本次只更新应用内公告数据，不改公告 UI、触发逻辑和版本号。

## 处理

在 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt` 新增并置顶：

- ID：`v2_3_ios_music_2026_12_13`
- 标题：`v2.3 iOS 与音乐榜更新`
- 日期：`2026-12-13`
- 正文按 iOS、音乐、网盘、验证四组组织：
  - iOS：`#F2F2F7` 分组底、白色 12dp 卡片、0.5dp 发丝线、0dp 阴影；34sp 大标题 + 三列统计白卡；分段式分类控件；导航去选中色块；14dp 按钮/弹窗。
  - 音乐：100 首拉取、20 首首屏、滚到底追加 20 首；渐变榜头、平台胶囊、四段分类条、2/1/3 领奖台、紧凑歌曲行、官方榜/歌手榜横滑。
  - 网盘：解析页顶栏移除公告图标，入口收拢到主界面与设置。
  - 验证：6 张 Compose 截图，`:app:updateDebugScreenshotTest` 通过；版本仍为 2.3 / 93。

同步更新：

- `ANNOUNCEMENT_ID` → `v2_3_ios_music_2026_12_13`
- `ANNOUNCEMENT_TITLE` → `v2.3 iOS 与音乐榜更新`
- `ANNOUNCEMENT` → 新公告正文
- `ANNOUNCEMENTS.first()` → 12-13 公告
- 12-12 及更早历史公告全部保留

## 触发逻辑

- 首页仍按“版本代码变化或最新公告未读”展示公告 Sheet。
- 新公告 ID 未读时自动弹一次；`markLatestAnnouncementSeen` 仍把最新 ID 写入已读，首页与设置两个入口一致。
- 版本号保持 `2.3 / versionCode 93`，没有为了公告单独升版本。

## 验收

1. `ANNOUNCEMENTS` 首条 ID 为 `v2_3_ios_music_2026_12_13`，日期 `2026-12-13`。
2. 12-12、12-09、11-12、11-08、10-23、10-18 六条历史公告仍在。
3. `:app:compileDebugKotlin` 退出码 0。
4. 公告 Sheet 条数从 6 条变为 7 条，最新公告展开显示新正文。

## 编译

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL in 2m 55s`，退出码 0。

## 未做

- 未调用远程公告管理端 `/api/v1/admin/` 接口；远程公告需要 `ADMIN_TOKEN`，本轮只更新应用内本地公告。
- 未改公告 Sheet UI、首页触发逻辑、版本号。
- 未打包 APK，未真机验证自动弹出与已读同步。
