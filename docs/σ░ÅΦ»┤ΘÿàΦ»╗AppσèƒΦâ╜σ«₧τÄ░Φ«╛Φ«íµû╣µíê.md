# 小说阅读 App 功能实现设计方案

> 本文档整合「阅读器核心功能设计」与「免费开源书源（Legado 规则）模块」两部分内容，形成一份可开发级的完整规格说明。

---

## 一、项目边界（先定，否则需求无限膨胀）

| 决策点 | 选项 | 影响 |
|---|---|---|
| 内容来源 | ① 正版授权/自运营书库 ② 用户导入本地文件（txt/epub） ③ 聚合爬虫（高风险） | 决定是否需要 DRM、章节表结构、审核系统，以及法律风险等级。**强烈建议避开③** |
| 形态 | 原生 App / Flutter 跨端 / Web + PWA | 阅读器涉及大量文本渲染与手势，Flutter 性价比高；若追求极致排版（EPUB3 复杂布局），iOS/Android 需各写一层 |
| 商业模式 | 免费+广告 / 单本购买 / 包月会员 / 打赏作者 | 决定支付、会员权益、章节解锁、防破解的设计复杂度 |

同时兼容三种内容获取方式：

| 内容来源 | 优先级 | 说明 |
|---|---|---|
| 开源书源（用户导入） | 核心差异化功能 | 兼容 Legado 书源规则，聚合全网免费内容 |
| 本地文件导入 | 基础功能 | txt/epub 本地阅读 |
| 正版书库（可选） | 增值功能 | 后续商业化时接入 |

核心优势：零内容成本、零版权风险（App 只提供解析工具）、社区驱动内容更新。

---

## 二、功能地图（按模块拆分）

### 2.1 书架（首页，最高频入口）
- 书籍封面网格/列表切换、分组（自定义书架或文件夹）
- 排序：最近阅读、更新时间、加入书架时间、手动拖拽排序
- 阅读进度条 + 「继续阅读」一键跳转
- 本地导入入口 + 扫码/链接传书
- 更新提醒：追更红点、批量下载最新章节
- 长按操作：置顶、移出、删除、多选批量管理

### 2.2 阅读器（核心）
- 翻页方式：仿真翻页 / 滑动 / 滚动（长章必须支持滚动，否则内存爆炸）
- 排版设置：字号、字体（内置+导入）、行距、段距、页边距、对齐、首行缩进
- 主题：白天 / 夜间 / 护眼（羊皮纸）/ 自定义背景色与文字色
- 目录跳转、书签、进度百分比、本章剩余时间估算
- 搜索本书内容（全文检索）
- 划线标注、批注、摘抄导出
- TTS 听书（系统语音 + 云端高品质音色）、定时关闭、后台播放
- 横竖屏适配、亮度调节、音量键翻页
- 记忆位置：退出重进精准回到上一行

### 2.3 书城 / 发现
- 分类体系：题材标签（玄幻、都市、言情…）+ 完结状态 + 字数区间 + 更新频率
- 榜单：热搜榜、新书榜、完结榜、飙升榜、编辑推荐榜
- 搜索：书名/作者模糊匹配、拼音首字母、错别字容错、历史与热搜词
- 详情页：简介、目录预览、作者信息、评分评论、相似推荐、加入书架/开始阅读
- 个性化推荐：基于阅读历史的协同过滤（v2 再做，MVP 用规则推荐即可）

### 2.4 章节与追更
- 目录懒加载（万章小说不能一次拉全）
- 缓存预加载：自动下载后 N 章，离线可读
- 更新推送：订阅作品有新章时推送通知

### 2.5 用户与账号
- 手机号/第三方登录、游客模式（本地数据，登录后合并）
- 多端同步：阅读进度、书架、书签、标注、设置偏好
- 阅读统计：时长、字数、连续打卡天数

### 2.6 社区与互动（可选，v2）
- 章评/段评（类似「本章说」，高粘性功能）
- 书评区、书单分享、打赏月票、作者互动

### 2.7 商业化
- 会员体系：免广告、全站畅读、专属字体/TTS 音色
- 虚拟货币：书币充值、章节解锁、余额流水
- 广告位：开屏、章节间插屏、激励视频解锁章节（控制密度）
- 订单、退款、对账、防刷

### 2.8 后台管理系统（占开发量 20%）
- 书籍/章节/作者管理、批量导入、封面上传
- 内容审核（敏感词库 + 人工审核队列）
- 用户管理、封禁、举报处理
- 运营位配置：Banner、榜单、活动
- 数据看板：DAU、留存、阅读时长、完读率、付费转化

---

## 三、阅读器技术难点拆解

### 3.1 文本解析
- **TXT**：需处理编码（GBK/UTF-8 自动识别）、BOM，以及章节目录智能识别（正则匹配 `第[一二三四五六七八九十百千万\d]+章`）。
- **EPUB**：本质是 ZIP + HTML/CSS + OPF 清单。解析 `content.opf` 取 spine 顺序，`toc.ncx`/`nav.xhtml` 取目录。注意盗版 epub 结构残缺，要做容错降级。
- **架构决策**：服务端统一转成自有中间格式（每章存为带段落标记的纯文本 + 分页索引），客户端只负责渲染，避免客户端解析逻辑失控。

### 3.2 分页算法（最容易踩坑）
不要一次性算完整本书的分页。推荐方案：

```
章节文本 → 按段落切分 → 逐段测量高度 → 填入当前页 → 溢出则新开页
→ 生成「页偏移索引」(chapter_id, page_no, char_offset)
→ 仅缓存当前章 ±2 章的索引，其余惰性计算
```

- 使用 Canvas/TextLayout 或 Android `StaticLayout`、iOS `TextKit` 做精确测量，不能用「估算字号×行数」，否则不同机型必定错位。
- 字号/行距/边距任一变化 → 索引失效 → 需异步重排；重排期间显示 loading，但用旧的 `char_offset` 恢复位置，避免跳回第一页。
- 超长章（5 万字+）：切分为多个子块渲染，防止 OOM。

### 3.3 进度同步与冲突
- 进度锚点用 `(book_id, chapter_id, char_offset)` 三元组，而非百分比。
- 上传时带时间戳；服务端采用「最新时间戳胜出」，并保留最近 N 条供冲突回查。
- 弱网：本地 SQLite 写队列 + 指数退避重试，失败不丢数据。

### 3.4 缓存与离线
- 章节文件按 `book_id/chapter_id.bin` 分片存储，配合 LRU 淘汰（总上限如 2GB）。
- 预加载：当前章读完 70% 时静默下载下一章；WiFi 下自动缓存追更书籍的新章。
- 加密存储：正版内容用 AES 分片加密 + 密钥绑定设备，防止直接拷贝 txt。

### 3.5 TTS 听书
- MVP：系统 AVSpeechSynthesizer / TextToSpeech，零成本但音色一般。
- 进阶：云端流式语音合成，边合成边播放，做音频分段交叉淡入淡出消除停顿感。
- 必做：后台播放、锁屏控件、车载蓝牙兼容、定时关闭、倍速。

---

## 四、免费开源书源模块（技术核心）

### 4.1 兼容 Legado 书源格式
Legado 书源本质是一个 JSON 配置文件，需实现规则解析引擎读取并执行。示例：

```json
{
  "bookSourceName": "示例小说网",
  "bookSourceUrl": "https://example.com",
  "bookSourceType": 0,
  "bookSourceGroup": "综合",
  "searchUrl": "https://example.com/search?q={{key}}",
  "ruleSearch": {
    "bookList": ".result-list > li",
    "name": "a.book-name@text",
    "author": "span.author@text",
    "coverUrl": "img@src",
    "bookUrl": "a@href",
    "intro": "p.intro@text",
    "lastChapter": "span.last@text"
  },
  "ruleToc": {
    "chapterList": "ul.chapter-list li",
    "chapterName": "a@text",
    "chapterUrl": "a@href"
  },
  "ruleContent": {
    "content": "div#content@html",
    "nextContentUrl": "a.next@href"
  },
  "ruleExplore": {
    "exploreUrl": "分类::https://example.com/cat/{tag}\n榜单::https://example.com/rank",
    "bookList": ".book-item",
    "name": "h2@text",
    "coverUrl": "img@src",
    "bookUrl": "a@href"
  }
}
```

### 4.2 规则解析引擎能力

| 能力 | 说明 | 实现要点 |
|---|---|---|
| CSS 选择器 | `class.xxx`、`id.xxx`、`tag.xxx` | Jsoup（Java/Kotlin）或 `html` 库（Dart） |
| 属性提取 | `@text`、`@href`、`@src`、`@html` | 选择器后接 `@` 指定提取类型 |
| 多规则合并 | `\|` 取第一个命中、`&` 合并所有 | 容错降级，A 失败则试 B |
| 正则替换 | `##正则##替换内容` | 去除广告、多余标签 |
| JS 脚本扩展 | `@js:` 前缀执行 JavaScript | 处理动态渲染，Rhino/Nashorn 引擎 |
| 编码处理 | `charset` 字段指定 GBK/UTF-8 | 自动检测 + 手动指定双保险 |
| 分页处理 | `nextContentUrl` 规则 | 正文分页自动拼接下一章 |
| WebView 渲染 | `render: true` | JS 动态页面内嵌 WebView 等待渲染后提取 |

### 4.3 引擎架构

```
用户输入搜索关键词
       ↓
  书源管理器（遍历启用的书源）
       ↓
  HTTP 请求层（统一请求池，控制并发/频率）
       ↓
  HTML 解析层（Jsoup → 应用 CSS/XPath 规则）
       ↓
  规则执行层（提取 name/author/coverUrl/bookUrl）
       ↓
  结果标准化（统一映射为 Book 数据模型）
       ↓
  返回给 UI 层展示
```

### 4.4 书源管理功能（用户侧）
- 导入方式：网络导入（粘贴链接）、本地导入（.json 文件）、二维码导入、剪贴板智能识别。
- 管理界面：列表展示（名称/分组/状态/检测时间）、分组管理、批量操作、优先级拖拽排序、可视化编辑器（语法高亮 + 搜索/目录/正文调试）、一键检测可用性。
- 书源仓库/市场：内置精选书源、在线书源列表定时拉取、一键导入、更新提醒、用户分享（二维码/链接）。

### 4.5 搜索与发现（基于书源）
```
用户输入关键词 → 并行请求所有启用的书源 → 汇总去重 → 按相关度排序展示
```
- 并发控制：默认 3～5 线程，避免触发限流。
- 超时处理：单书源 5 秒自动跳过。
- 结果去重：按书名+作者模糊去重，同一本书展示多来源（换源）。
- 发现/分类：利用 `ruleExplore` 展示各书源提供的分类与榜单。

### 4.6 换源机制
- 自动换源：当前书源章节加载失败时自动尝试其他可用书源。
- 手动换源：阅读页/目录页提供「更换书源」按钮。
- 书源对比：展示章节数、更新速度、内容完整度。
- 源绑定：记住用户偏好，下次默认使用该书源。

### 4.7 内容净化与排版
- 书源级净化：每个书源可配置 `replaceRegex` 规则。
- 全局净化规则：用户自定义通用替换。
- 智能去广告：启发式识别并移除含「充值/VIP/扫码」等关键词的孤立短段落。
- 正文格式化：统一缩进、去多余空行、修复断行。

---

## 五、核心数据模型

业务模型：

```
User          (user_id, phone, nickname, vip_level, coin_balance)
Book          (book_id, title, author, cover_url, intro, status, word_count, category_id)
Category      (category_id, name, parent_id)
Chapter       (chapter_id, book_id, title, order_no, word_count, content_url, created_at)
Bookshelf     (user_id, book_id, last_chapter_id, char_offset, added_at, sort_order)
Bookmark      (id, user_id, book_id, chapter_id, char_offset, note)
Highlight     (id, user_id, book_id, chapter_id, start_offset, end_offset, text, color)
ReadProgress  (user_id, book_id, chapter_id, char_offset, sync_time)
Order         (order_id, user_id, amount, type, status, pay_channel)
ContentCache  (chapter_id, local_path, expire_at, encrypted)
```

书源扩展模型：

```sql
BookSource (
  source_id, bookSourceName, bookSourceUrl, bookSourceType,
  bookSourceGroup, enabled, priority,
  ruleSearch, ruleToc, ruleContent, ruleExplore, ruleBookInfo,
  customOrder, lastCheckTime, isAvailable, sourceVersion, createdAt, updatedAt
)

BookSourceBinding (
  id, book_id, source_id, remote_book_url, remote_book_id,
  is_preferred, chapter_count, last_update_time,
  UNIQUE(book_id, source_id)
)

SourceRepository (
  repo_id, repo_name, repo_url, source_count, last_sync_time, is_subscribed
)
```

---

## 六、技术选型建议

| 层 | 推荐 | 理由 |
|---|---|---|
| 客户端 | Flutter（一套代码覆盖双端，文本渲染可控）；仅 iOS 可优先 SwiftUI | CustomPainter/CustomScrollView 支撑翻页动画 |
| 本地库 | SQLite（isar/hive 亦可）+ 文件沙盒分片 | 书架、进度、缓存元数据必须离线可用 |
| 后端 | Go / Java(Spring Boot) / Node(Nest) | 读多写少，重点是缓存 |
| 缓存 | Redis（章节热点）+ CDN（正文静态化） | 章节内容几乎不变，适合 CDN 缓存 |
| 搜索 | Elasticsearch / Meilisearch | 支持拼音、同义词、权重 |
| 推荐 | 初期规则引擎，后期召回+排序 | 别一开始就上深度学习 |
| 监控 | 崩溃上报 + 阅读时长埋点 + 漏斗分析 | 完读率、弃书节点是核心指标 |

---

## 七、性能与稳定性保障

| 问题 | 解决方案 |
|---|---|
| 书源频繁失效 | 后台每天检测一次，失效标记并通知，提供一键更新 |
| 请求频率限制 | 全局请求队列 + 每书源独立频率控制（1～3 秒），支持代理 |
| 编码乱码 | chardet 自动检测 + 书源级 `charset` 手动指定 |
| JS 动态渲染 | 内嵌 WebView 等待渲染完成再提取，或配置预渲染 API |
| 大并发搜索 | 限制最大并发书源数（默认 5），超时跳过，结果流式返回 |
| 内存管理 | 章节按需加载，读完即释放；缓存上限默认 500MB |

---

## 八、法律风险与合规设计

- **App 定位声明**：用户协议和启动页明确「仅为阅读工具，不提供任何内容，内容来源于用户自行导入的书源」。
- **不预置侵权书源**：内置仓库只收录指向合法免费内容（公版书、作者授权作品）的书源。
- **DMCA 投诉通道**：提供版权投诉入口，收到投诉后 24 小时内下架相关书源。
- **书源审核机制**：用户分享的书源需关键词过滤（检测是否指向已知盗版站点）。
- **免责声明**：书源管理页显著位置提示「书源由第三方提供，使用者需自行判断内容合法性」。
- **分发策略**：国内应用商店审核极严，建议官网/APK 分发或走海外 Google Play（需更严格合规设计）。

---

## 九、落地节奏（三阶段）

**MVP（4～6 周）**：书源规则解析引擎（搜索+目录+正文）+ 书源导入（网络/本地）+ 基础书源管理 + 全网搜索 + 阅读页换源 + 本地 txt/epub 导入 + 基础阅读器（翻页、字号、夜间、目录）+ 简易书架 + 离线缓存。

**v1.0（+6～8 周）**：账号体系 + 正版书库 + 书城分类搜索 + 追更推送 + 多端进度同步 + 书签标注 + 后台管理 + 书源编辑器（可视化调试）+ 书源检测与失效标记 + 发现/分类浏览 + 内容净化引擎 + 预置精选书源。

**v2.0**：TTS 听书 + 段评社区 + 会员付费 + 个性化推荐 + 阅读统计 + 广告变现 + 书源订阅与自动更新 + 用户书源分享 + 书源市场 + 漫画书源支持。

---

## 十、容易忽略的坑

1. **版权**：无授权聚合内容有刑事风险（侵犯著作权罪），本地导入模式需在协议中明确「仅限用户自有内容」。
2. **内容审核**：只要有 UGC，必须有敏感词过滤 + 人工审核 + 举报入口。
3. **大文件章节**：单章 10 万字真实存在，需流式/分块渲染，接口支持分页拉取正文。
4. **深色模式对比度**：纯黑底纯白字刺眼，夜间建议 `#1a1a1a` + `#b0b0b0`。
5. **iOS 后台音频**：听书需正确配置 Audio Session 和 Background Modes。
6. **隐私合规**：读取本地文件按需申请权限，启动时不强制索权。
7. **字体版权**：内置字体必须可免费商用或有授权（如思源系列）。

---

## 十一、开发调试用开源书源参考

| 书源包 | 数量 | 导入地址 |
|---|---|---|
| XIU2 精品书源 | 30 个（高稳定性） | https://legado.aoaostar.com/sources/71e56d4f.json |
| Yuedu 官方书源 | 26 个 | https://jsd.onmicrosoft.cn/gh/XIU2/Yuedu/shuyuan |
| 流情无水书源 | 300 个 | https://liuqingwushui.top/book.json |
