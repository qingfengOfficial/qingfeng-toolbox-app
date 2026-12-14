# Round258 iOS 主题导航材质（未打包）

日期：2026-12-12

## 目标

默认的液态胶囊导航此前在 iOS 主题下仍使用玻璃渐变与白色高光，和首页的 iOS 分组卡不一致。本轮让导航跟随主题：iOS 为实色分组表面、细描边、2dp 阴影与蓝色容器指示块；暖纸/玻璃/原生保持各自材质。

## 设计判断

- iOS 的分组导航应是一块安静的白/浅灰卡，而不是液态玻璃；选中态使用 `primaryContainer` 蓝色浅底 + `onPrimaryContainer` 深蓝文字，避免白字在 #007AFF 上只有 4.02:1。
- 暖纸继续使用纸卡 + 陶土选中块，保留纸线描边。
- 液态玻璃继续使用 `glassBrush`，不因 iOS 分支改变。
- 原生仍走原有中性悬浮条。

## 实现

`LiquidCapsuleNav.kt`：

- 读取 `LocalThemeStyle`，新增 `isIos` 分支；不改 tab 数据与路由。
- iOS 圆角 22dp、阴影 2dp、实色 `surface` 渐变、`outlineVariant` 55% 描边。
- iOS 指示块 `primaryContainer`；选中图标/文字 `onPrimaryContainer`，未选中 `onSurfaceVariant`。
- 暖纸、玻璃分支保持原逻辑。

## 验收

- iOS 主题导航不再是玻璃高光，表面/阴影/描边与首页 iOS 卡片一致。
- tab 数量、图标、标题、路由与点击行为不变。
- `:app:compileDebugKotlin` 退出码 0。

## 编译

```bash
cd /home/user/Doubao/chats/38458298403296514/src
export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=640m -XX:ReservedCodeCacheSize=256m -XX:+UseSerialGC"
```

结果：`BUILD SUCCESSFUL in 2m 57s`，退出码 0。

## 边界与未做

- 只改默认液态胶囊导航；未改 capsule 导航样式、底部导航设置页与二级页。
- 未打包 APK，未真机截图验收。
