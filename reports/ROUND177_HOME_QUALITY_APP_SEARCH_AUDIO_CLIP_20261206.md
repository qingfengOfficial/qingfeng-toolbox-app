# Round177：首页高质量工具区 + 应用搜索 + 音频片段提取

日期：2026-12-06  
版本：2.8.5 / versionCode 48（源码包，未出 APK）  
状态：首页新增「高质量工具」精选区；新增「应用搜索」工具；视频提取音频支持片段；全工程编译通过；未出 APK、未真机验收

## 1. 这轮针对的反馈

用户指出三件事：

1. 主界面有几个功能入口设计太简单，几乎没有设计。
2. 「高质量工具」区域被删了。
3. 继续移植实用功能。

这轮没有再把首页铺成一层同尺寸小卡，而是把完成度最高、最常用的入口单独抬成**高质量工具精选区**；同时补了两个实用能力：应用搜索、音频片段提取。

## 2. 首页：高质量工具精选区

位置：快捷入口下方、「全部工具」上方，仅在首页默认视图出现；搜索或切分类时自动隐藏，避免干扰筛选。

精选 8 项：

- 小说阅读
- 音乐播放器
- 视频处理
- 在线影视
- PDF 工具箱
- 图片工具箱
- 应用搜索
- 高吸引力生活工具

卡片设计：

- 238×156dp 横向大卡，横滑浏览；
- 按分类取强调色，做双段渐变底，不再是统一白底；
- 右上角 116dp 淡色功能图标作水印，卡片有识别度但不压文字；
- 左上角 38dp 功能图标 + 右上角「精选」徽标；
- 标题、两行说明、分类色点、右侧「进入 →」形成完整信息层级；
- 保留 `qfClickable`，点击区域是整张卡。

这样处理的理由：

- 不把 8 张精选卡再塞进两列网格，避免首页变成「大卡 + 小卡」两层重复；
- 不恢复此前被收拢的 5 个生活二级页，避免同一聚合入口在首页重复占 6 格；
- 「高吸引力生活工具」仍作为精选入口出现，原来的愿望胶囊、现实权衡、每周复盘、成长树、人生时间轴没有被删，只是收在聚合页里。

## 3. 新工具：应用搜索

入口：工具中心 → 系统 →「应用搜索」，路由 `tool_app_search`。

能力：

- 读取所有带 Launcher 入口的已安装应用；
- 按应用名称或包名搜索；
- 全部 / 用户应用 / 系统应用三档筛选，并显示数量；
- 点击整行或右侧按钮直接启动；
- 右侧信息按钮跳到系统「应用信息」页；
- 显示应用图标、名称、包名、系统应用标记；
- 全部本地查询，不申请通讯录、存储或网络权限；Manifest 已有 `MAIN/LAUNCHER` queries，不需要新增敏感权限。

实现：

- 新增 `ui/screens/AppSearchScreen.kt`
- `PackageManager.queryIntentActivities()` 读取 Launcher 应用；
- 应用图标在 IO 线程转成 96×96 `ImageBitmap`，避免列表滚动时反复加载 Drawable；
- 用户应用排前、系统应用排后，同组按名称排序；
- 启动失败、应用信息打不开都用 Toast 给出原因，不静默失败。

## 4. 视频提取音频：支持片段

上一轮只能整段提取，这轮补上时间范围：

- 「提取音频」面板新增开始/结束双滑杆；
- FFmpeg 命令在输入前加 `-ss`，输入后加 `-t`；
- 进度按片段时长计算，不再按整段视频时长；
- 全段提取时行为与上一轮一致。

命令骨架：

```bash
ffmpeg -y -hide_banner [-ss 开始秒] -i <input> -t <片段秒> \
  -map 0:a:0 -vn -c:a <编码> ... -map_metadata 0 <output>
```

## 5. 代码改动

新增：

- `app/src/main/java/com/toolbox/allinone/ui/screens/AppSearchScreen.kt`

修改：

- `ui/HomeScreen.kt`：新增 `qualityTools` 数据与 `QualityToolCard`，首页插入「高质量工具」横滑区
- `ui/QfRoutes.kt`：新增 `APP_SEARCH`
- `ui/MainScreen.kt`：注册 `AppSearchScreen`
- `ui/screens/ToolsScreen.kt`：新增「应用搜索」入口
- `media/videotools/VideoToolkitEngine.kt`：音频提取命令支持 `-ss/-t`，进度按片段计算
- `media/videotools/VideoToolkitScreen.kt`：音频提取面板新增片段双滑杆
- `app/build.gradle.kts`、`core/AppVersion.kt`：2.8.5 / 48

## 6. 验证

已做：

```bash
cd src
JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2 \
./gradlew :app:compileDebugKotlin --offline --console=plain --no-daemon \
  -Dorg.gradle.jvmargs="-Xmx2560m -XX:MaxMetaspaceSize=512m -Dfile.encoding=UTF-8"
```

结果：`BUILD SUCCESSFUL`，全工程 Kotlin/Compose 编译通过；只有工程既有弃用/可空性警告。

未做：

- 未出 APK，未真机验收。
- 未在低端机检查应用列表 200+ 时的首屏加载和滚动；图标已做 96×96 降采样，但仍是内存换速度。
- 未验证 Android 11+ 各 ROM 的包可见性差异；如果某些 ROM 返回列表偏少，需要在系统设置里允许「应用列表」权限或改用 `QUERY_ALL_PACKAGES`（不建议）。
- 未验证音频片段提取在 MKV/TS 等容器上的 `-ss` 定位精度。

## 7. 下一步

1. 继续统一「视频处理 / PDF / 图片」三个工具箱的二级面板视觉，避免只有首页有设计、进页后又回到普通表单。
2. 移植「通知历史」或「订阅管理」中的一个，作为下一个实用工具。
3. 如果确认要恢复生活工具二级入口到首页网格，需要先决定是否接受首页增加 5 张卡；当前保留聚合入口，避免重复。
