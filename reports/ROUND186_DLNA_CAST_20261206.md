# Round186：DLNA 投屏移植

- 日期：2026-12-06
- 版本：v2.9.4 / versionCode 57
- 模块：清风影厅 / 播放器
- 前置：Round185 完成苹果CMS 剧集/线路与跨接口聚合搜索

## 1. 来源与取舍

Round185 用沙箱内 `opencode 1.19.6` 对 `src` 视频中心做了只读审查，并对照 Voyage 1.0.17-alpha.01 的 `videosearch` 包。审查把 `DlnaCast` 列在 IPTV/多线路之后的 P1 项；本轮先取其中可独立闭环的“DLNA 投屏”，没有复制 Voyage 的第三方片源域名、WebView 嗅探、广告绕过或 DRM 绕过。

## 2. 本轮新增

### 2.1 DLNA 发现

- 新增 `DlnaCast.kt`：SSDP `M-SEARCH` 搜索 `urn:schemas-upnp-org:device:MediaRenderer:1`。
- 使用 `WifiManager.MulticastLock` 接收组播；单次发现 2.8 秒，最多 20 台设备。
- 读取设备描述 XML，提取 `friendlyName`、`modelName`、`URLBase`，在 `serviceList` 中查找 `AVTransport` 的 `controlURL`。
- XML 解析关闭 DOCTYPE、外部实体和外部参数实体；设备描述最多 512 KiB，SOAP 响应最多 64 KiB。

### 2.2 投屏控制

- `SetAVTransportURI` 先发送 DIDL-Lite 元数据（标题、`object.item.videoItem`、视频直链），再发送 `Play`。
- 部分老电视拒绝 DIDL 时，自动改用空 `CurrentURIMetaData` 重试一次。
- 提供 `Stop` 能力；当前 UI 只做“发送并播放”，停止由电视遥控器或退出投屏完成。
- 只发送 HTTP(S) 视频直链；不发送请求头、Cookie 或登录信息。`content://`、本地文件和需要私有请求头的视频会直接提示无法投屏。

### 2.3 播放器入口

- 非全屏标题栏新增电视图标；全屏顶部控制条新增同一入口。
- 新增 `DlnaCastSheet`：
  - 打开即搜索，显示电视名称、型号。
  - 支持刷新、逐台投屏、显示“已发送/失败原因”。
  - 明确提示“同一 Wi-Fi、电视需支持 DLNA、电视必须能直接访问视频直链”。
- 返回播放页时自动关闭投屏面板，避免面板悬挂。

## 3. 源码变更

- 新增 `app/src/main/java/com/toolbox/allinone/media/DlnaCast.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/media/VideoCenterScreen.kt`
- 修改 `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- 修改 `app/build.gradle.kts`
- `AndroidManifest.xml` 已有 `INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`，本轮无需新增权限。

## 4. 验证

- `:app:compileDebugKotlin`：通过（Round186 首次接入与版本/回退逻辑各一次）。
- `:app:assembleDebug`：通过（BUILD SUCCESSFUL，5m 51s）。
- 产物：`app/build/outputs/apk/debug/app-arm64-v8a-debug.apk`，172 MB。
- `aapt2 dump badging`：`com.toolbox.allinone`，versionCode 57，versionName 2.9.4，minSdk 29，targetSdk 35。
- 离线质量门禁：XML 157/157 解析通过，Kotlin 524 个文件扫描，101 个 Composable 目的地无重复路由，146 个资源引用无未解析项；`style/Theme.ToolboxApp` 在 values/values-night/values-v31 的多限定符重复是项目既有告警，不是本轮引入。
- 未做真实电视逐机型验收；SSDP 组播在不同路由器“AP 隔离”、访客 Wi-Fi、Mesh 子网下可能不可达。
- 未做 DRM/付费/登录视频投屏；这类视频需要电视端 App 或额外的受权播放链路。

## 5. 边界

- 只实现 MediaRenderer 的 AVTransport，不实现完整 UPnP 浏览、RenderingControl 音量、Seek、暂停/继续。
- 不保证所有电视都接受 DIDL 或 `video/*` protocolInfo；失败时会显示电视返回的 HTTP 状态。
- 投屏 URL 可能是临时签名地址；电视开始播放后，手机端退出不会续签，长片可能中途失效。
- 没有内置 Voyage 的第三方片源域名，也没有复制其 WebView 嗅探/自动解析。

## 6. 下一步

1. P0：HTML/CSS 规则源 v2 + 规则测试器。
2. P1：离线下载队列 + 离线片库。
3. P1：IPTV EPG + 健康巡检 + 多线路。
4. P1：发现/榜单/想看。
5. P2：短剧竖屏连续播放。
