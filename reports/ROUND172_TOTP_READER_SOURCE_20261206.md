# Round172：TOTP 验证器 + 阅读换源 / 更新提醒

日期：2026-12-06  
版本：2.8.0 / versionCode 43（源码，未编译 APK）  
状态：源码已写入；TOTP 引擎完成 RFC 6238 向量测试，页面与阅读换源页面完成本地 Kotlin/Compose 编译检查；未运行 Gradle 全工程编译、未出 APK、未真机验收

## 1. TOTP 验证器

新增独立的安全工具，入口为工具中心「TOTP 验证器」，路由 `tool_totp`。

- 算法：SHA1 / SHA256 / SHA512。
- 位数：6 位或 8 位。
- 周期：30 秒或 60 秒。
- 密钥：RFC 4648 Base32，自动忽略空格、连字符和填充。
- 导入：
  - 粘贴 `otpauth://totp/...` 链接后解析服务名、账号、secret、算法、位数、周期。
  - 从相册选择二维码图片，用 ZXing 解码后导入；不申请相机权限。
- 展示：服务名 / 账号、动态验证码、剩余秒数、进度条、复制与删除。
- 存储：`TotpStore` 使用 Android Keystore AES-256/GCM 加密整个账户 JSON，再写入 SharedPreferences；不保存明文密钥，不联网。

文件：

- `app/src/main/java/com/toolbox/allinone/security/Totp.kt`
- `app/src/main/java/com/toolbox/allinone/security/TotpStore.kt`
- `app/src/main/java/com/toolbox/allinone/security/TotpScreen.kt`

## 2. 阅读换源与更新提醒

新增「换源与更新」页面，路由 `reader_source_center`；阅读中心书架顶部也增加「换源」入口。

- 只处理自定义书源书架中带 `qfbook://...?sourceId=...&bookUrl=...` 的书；本地书和公共领域书不参与。
- 更新检查：读取当前书源目录，比较最新章节标题和章节数，把基线保存在独立的 `ReaderUpdateStore`，不改旧书架 JSON。
- 手动检查：单本检查、全部检查；有更新时显示「有更新」徽标，并发一条本地通知。
- 后台检查：可开启每 12 小时一次，使用 WorkManager，仅在有网络时执行；一次最多检查 8 本，只拉目录不下载正文。
- 换源：在最多 16 个启用书源中按书名搜索，按标题/作者过滤同名候选；选中后读取新旧目录，按当前章节标题匹配位置，匹配不到则沿用原章节索引。
- 换源写回：用 `ReaderLibraryRepository.replace()` 一次写入替换旧书架行，保留加入时间、置顶和分组；清除旧更新基线，建立新书源基线。

文件：

- `app/src/main/java/com/toolbox/allinone/reader/ReaderSourceTools.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderSourceCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/reader/ReaderUpdateWorker.kt`
- 修改 `ReaderLibraryRepository.kt`（新增原子替换）、`ReaderHubScreen.kt`（书架入口）、`QfRoutes.kt`、`MainScreen.kt`、`ToolsScreen.kt`。

## 3. 验证

已做：

- TOTP 引擎用 RFC 6238 测试向量验证：
  - secret `GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ`，T=59s，8 位 SHA1 → `94287082`。
  - T=1111111109s，8 位 SHA1 → `07081804`。
  - `otpauth://totp/ACME%20Co:john@example.com?...` 解析出 issuer、account、secret、算法、位数、周期。
- TOTP 引擎 + Keystore 存储 + 页面完成 Kotlin/Compose 编译检查；只有 `ArrowBack` 等弃用警告。
- 阅读换源引擎、更新存储、WorkManager、换源页面完成 Kotlin/Compose 编译检查；`ReaderHubScreen.kt` 用工程 classpath + friend path 编译通过，只有既有弃用警告。
- 工具入口和路由完成静态接入；未运行 Gradle，未生成 APK。

未做 / 限制：

- 未在真机验证 Keystore 首次生成、应用卸载重装后的密钥失效、系统时间偏差、二维码图片过大、输入法遮挡。
- 未验证 WorkManager 在国产 ROM 后台限制下的实际触发时间；12 小时是请求间隔，系统可能延后。
- 换源搜索按书名和作者过滤，不能识别别名、繁体/简体差异或作者缺失的站点；搜索最多 16 个启用书源，慢站点可能等待较久。
- 只支持自定义书源书籍；Gutenberg / Wikisource 书不参与换源。
- 换源按章节标题精确匹配（忽略空格和标点），找不到时沿用原索引，可能偏移。
- TOTP 密钥加密依赖 Android Keystore；已 root 或已解锁设备仍可能读取应用私有数据，本功能不提供生物识别锁或截屏保护。

## 4. 下一步

1. 若用户要求，再做 TOTP 账户分组、备份导入/导出（加密）、桌面快捷方式。
2. 阅读换源增加「手动输入书源书籍地址」和「保留多个候选」。
3. 真机验收阅读换源后的目录、正文和进度恢复，尤其是 30 秒超时与国产 ROM 后台限制。
