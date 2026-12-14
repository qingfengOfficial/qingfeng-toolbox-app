# Round198 · 双击快进、HTTPS 访问码与打包兜底（源码轮，未编译）

日期：2026-12-08
版本：v2.9.16 / versionCode 69

## 改动

### 点播播放器双击快进（`OnlineCinemaPlayerScreen.kt`）

- 在 `AndroidView` 工厂里给 `PlayerView` 挂 `GestureDetector`，双击左 1/3 快退 10 秒、右 1/3 快进 10 秒，中间不响应。
- `setOnTouchListener` 始终返回 `false`，单击暂停、控制条拖动等原生交互不受影响。
- 播放位置按 `[0, duration]` 夹取；直播不启用。
- 顶部短暂显示“快进 10 秒 / 快退 10 秒”，900ms 后自动消失。

### TLS 通道访问码统一（`CloudLanShareService.kt`）

- TLS handler 的 `supplied` 依次取：`Authorization: Bearer`（非空才生效）→ query `t` → query `token` → `qf_share` Cookie（URLDecode）。
- 浏览器走 HTTPS 时页面与 `/api/list`、`/download` 不再因为只认 Bearer 而 401；原生客户端仍走 Bearer。
- 现有 Cookie 种值只在明文页面/`/files` 响应，TLS 页面若后续需要可直接复用同一读取逻辑。

### 云枢打包下载兜底

- 把 `uri`/`path` 解析提前到方法判断之前。
- `POST /zip` 返回 `501` + JSON `{"error":"只读分享暂不支持打包下载，请逐个文件下载"}`，页面 `e10Fetch` 会把它显示为 toast 文案；其他非 GET/HEAD 仍返回 405。

## 未验证项

1. 未执行 `:app:compileDebugKotlin`。
2. 双击判定与 PlayerView 控制条单击的兼容未真机验证。
3. TLS 通道仍提供旧的 `CloudLanWebPage`，未切到云枢页面；HTTPS 页面协议尚未覆盖 `/files`。
4. `POST /zip` 只做拒绝提示，没有真正生成压缩包。
