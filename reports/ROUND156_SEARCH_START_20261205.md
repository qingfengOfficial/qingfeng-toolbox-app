# Round156 · 搜索起始页 + 源码参考页模块头（2.6.2，未编译）

日期：2026-12-05
范围：`ui/screens/GlobalSearchScreen.kt`、`ui/screens/OpenSourceScreen.kt`

## 1. 为什么改全局搜索

上一轮首页搜索框右侧的「搜索全部内容」直接落到 `GlobalSearchScreen`。这个页面之前的空关键词状态是：**把整份索引（最多 300 条）从第一条铺到最后一条**。问题是——

- 用户看不出「索引里有什么」，只看到一长串同名工具；
- 没有搜索历史，同一个词每周都要重新输入；
- 有结果和没结果的标题都叫「本机内容索引 / 搜索结果」，层级不清晰。

## 2. 改成什么样

### 搜索起始页（空关键词）

| 区块 | 内容 | 行为 |
|---|---|---|
| 最近搜索 | 最多 8 条，去重，新的在前 | 点词直接填入搜索框；右上「清空」删掉整段历史 |
| 常用入口 | 计算器 / 文件工具 / 小说阅读 / 音乐 / 备忘 / 天气，两行三列 | 直接跳转，不经过搜索 |
| 本机索引 | `本机索引 47 项` + 工具 36 · 备忘 3 · 音乐 2 · 视频 1 · 书籍 1 · 生活 5 | 只做概况，不再铺全量 |

写入时机：键盘 `ImeAction.Search`、或点开任意搜索结果。存储键 `toolbox_prefs / global_search_history`（JSONArray，`org.json`），不新增数据库表。

### 有结果时

- 顶部才出现「搜索结果 · n 项」，分类 chips 仍然只收窄结果、不改关键词；
- 结果卡保持分组图标 + 标题 + 说明 + 「打开」，与上一轮深色稿一致。

## 3. 源码参考页

`OpenSourceScreen` 是 46 个页面里最后一个「有返回箭头但没有统一顶栏」的页面。本轮：

- 自绘的 `Row { IconButton + Column(三行标题) }` → `QfTopAppBarBack(title = "开源与合规", subtitle = "上游项目、许可证与本地改动")`；
- 下面补 `FeatureHero(title = "源码参考与使用", icon = Code, eyebrow = "透明与可追溯")`，模块头高度、圆角、图标底色与其它模块一致；
- 许可卡、界面与基础、解析与网络等分组内容一字未改。

顺带确认：日历、指南针、天气 V3 属于沉浸式页面，**不**给它们套顶栏；首页/设置/工具/索引/备份/收藏已有 `FeatureHero`，模块头至此没有缺口。

## 4. 设计参照

- M3 · App bars：搜索型页面使用 search app bar 的时机、小号顶栏只放 1–2 个动作 —— <https://m3.material.io/components/app-bars/guidelines>
- Jetpack Compose · 应用栏：`TopAppBar` 的 title / navigationIcon / actions 参数边界 —— <https://developer.android.com/develop/ui/compose/components/app-bars?hl=zh-cn>

## 5. 验证

- `GlobalSearchScreen.kt`、`OpenSourceScreen.kt` 括号配平：`{}` 0 / `()` 0。
- 新增存储只写 `toolbox_prefs`，无迁移、无新表。
- **未执行 Gradle 编译、未出 APK**。
- 遗留：搜索历史暂无「单条删除」，只有整段清空；如需要下一轮补长按删除。
