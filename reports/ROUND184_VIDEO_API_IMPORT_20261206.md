# Round184：视频接口批量导入

- 日期：2026-12-06
- 版本：v2.9.2 / versionCode 55
- 模块：清风影厅 / 视频中心
- 前置：Round183 已加入苹果CMS V10 与首页接口信息

## 本轮新增

1. **批量导入入口**
   - 首页「视频接口」卡：无接口时显示「批量导入」，有接口时底部提供「批量」。
   - 接口管理页：新增「批量导入接口」按钮，保留 `.ovp` 配置包导入。

2. **支持的输入格式**
   - 每行 `名称,https://host/api.php/provide/vod`。
   - 每行只写 `https://host/api.php/provide/vod`，名称从主机名生成。
   - 每行 `名称|https://host/api.php/provide/vod|CMS`。
   - JSON 数组、`{"sources":[...]}`、`{"data":[...]}`、`{"list":[...]}` 或单个对象。
   - JSON 字段兼容 `endpoint` / `url` / `api` / `address` / `host`，名称兼容 `name` / `title` / `label` / `sourceName`，类型兼容 `kind` / `type` / `apiType`。
   - 支持从系统剪贴板粘贴。

3. **识别与合并规则**
   - 地址含 `provide/vod`、`apijson.php` 或 `ac=videolist` 时自动识别为苹果CMS V10；显式 `CMS` / `JSON` 优先。
   - 只接受现有 `isHttpUrl` 规则：公开 HTTPS，或本机/私有局域网 HTTP；批量导入中的私有 HTTP 默认拒绝，需在对话框勾选「允许私有局域网 HTTP」后才纳入。
   - 最多合并 30 个接口；重复地址跳过；单次导入不携带请求头，不覆盖已有凭据。
   - 导入后继续进入首页接口信息卡、测试状态和搜索流程。

## 源码变更

- `app/src/main/java/com/toolbox/allinone/media/VideoApiImport.kt`（新增批量解析与导入对话框）
- `app/src/main/java/com/toolbox/allinone/media/VideoApiHome.kt`（入口与文案）
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`（状态、导入合并、接口管理入口）
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/build.gradle.kts`

## 验证

- `:app:compileDebugKotlin`：通过。
- `:app:assembleDebug`：通过。
- 离线质量门禁：XML 157/157，Kotlin 521 个文件扫描，重复路由 0，资源引用错误 0；仍显示项目原有的主题重复资源错误和过期“期望版本 2.3”警告。
- `aapt2 dump badging`：versionCode 55 / versionName 2.9.2。
- 未逐条请求真实第三方接口；批量解析不联网，导入后由用户在首页/接口管理页主动测试。

## 边界

- 没有把 Voyage APK 内硬编码的第三方 `api.php/provide/vod` 域名复制到项目；只实现导入能力，避免把不可控片源写死。
- 批量导入不接受请求头和 POST 模板，避免从文本批量注入凭据；需要鉴权的 JSON 接口仍用单接口编辑器配置。
- 多集/多线路仍只取第一条可播放直链，未实现选集切换。
