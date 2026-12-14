# Round183：视频接口、首页接口信息与播放页来源

- 日期：2026-12-06
- 版本：v2.9.1 / versionCode 54
- 模块：清风影厅 / 视频中心
- 对照：Voyage 1.0.17-alpha.01 在线影视的接口结构（苹果CMS V10 字段）

## 本轮交付

1. **新增苹果CMS V10 视频接口类型**
   - `VideoApiSource` 新增 `kind` 字段，旧配置缺省为 `JSON`，不需要迁移。
   - 编辑接口时可在「JSON 目录 / 苹果CMS V10」之间选择。
   - CMS 请求：`接口地址?ac=videolist&wd=关键词&pg=1`。
   - 解析字段：`vod_name`、`vod_pic`、`vod_content`、`vod_play_url`、`vod_year`、`vod_area`、`vod_remarks`。
   - `vod_play_url` 兼容 `第01集$https://...#第02集$https://...` 以及 `$$$` 多线路分段；列表取第一条可播放 HTTP(S) 直链。

2. **首页新增「视频接口」信息卡**
   - 显示接口数量、当前默认接口、CMS/JSON 类型、脱敏主机路径、最近测试状态、条目数和最近测试时间。
   - 支持添加接口、导入 `.ovp`、单个测试、去搜索和查看接口详情。
   - 无接口时显示空状态，引导添加 JSON 目录或苹果CMS 接口。
   - 最多在首页直接展开 3 个接口，更多接口进入「接口管理」。

3. **播放页接口来源**
   - 播放页显示「接口 · 来源名」标签，非全屏和全屏都有接口信息入口。
   - 接口详情展示类型、请求结构、字段映射、最近测试结果。
   - 直链或本地视频没有绑定接口时，不伪造来源。

4. **接口状态持久化**
   - 新增 `video_source_status` 本机键，记录 `sourceId / ok / message / checkedAt / itemCount`。
   - 不把状态混入 `SecureVaultStore` 的请求头或 endpoint 密文。
   - 编辑或删除接口时清除对应状态；测试接口时同步更新首页卡和搜索页反馈。

5. **安全边界**
   - 继续使用现有 HTTPS / 私有 HTTP 校验、最多 4 MiB 响应、阻止 3xx 自动跳转、请求头加密保存。
   - 首页和接口详情只展示脱敏后的主机与路径，不显示查询参数和请求头。
   - 未内置 Voyage APK 中的第三方 `api.php/provide/vod` 地址列表；接口由用户添加并确认访问授权。
   - CMS 适配只取播放直链，不执行接口响应中的脚本，不绕过登录、付费或 DRM。

## 源码变更

- `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoCenterStore.kt`
- `app/src/main/java/com/toolbox/allinone/media/VideoApiHome.kt`（新增首页接口卡和接口详情对话框）
- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/build.gradle.kts`

## 验证

- `:app:compileDebugKotlin`：通过。
- `:app:assembleDebug`：通过，debug APK 生成于 `app/build/outputs/apk/debug/app-debug.apk`。
- 离线质量门禁：XML 157/157 解析通过，Kotlin 520 个文件扫描，重复路由 0，资源引用错误 0；仍显示项目原有的 `Theme.ToolboxApp` 重复资源错误和“期望版本 2.3”的过期门禁警告。
- 未完成真机首页卡、播放页接口详情和真实第三方 CMS 接口的逐站验收。

## 已知边界

- 苹果CMS 多集/多线路目前只在搜索结果中取第一条可播放直链，没有做选集列表和线路切换；后续如需完整剧集播放，需要扩展 `VideoEntry` 的剧集模型。
- 第三方接口可用性取决于服务端、网络、授权和反爬策略；应用不保证任意 `api.php/provide/vod` 地址都能返回内容。
- 首页状态是最近一次本机测试结果，不是持续监控。
