# Round194 · 云枢只读分享打磨（源码轮，未编译）

日期：2026-12-07
版本：v2.9.12 / versionCode 65
约束：按用户要求只改源码，**未执行 Gradle 编译**，因此没有 APK，也没有编译结论。

## 本轮改动

### 1. 云枢页面接入（文件传输 → 云枢局域网共享）

- `/files` 列表缓存从 `JSONArray` 改为序列化后的 JSON 字符串：
  - 多浏览器并发请求不再共享可变 `JSONArray`；
  - 缓存签名由 `registry.size` 改为 `registry.size * 31 + rootKey.hashCode()`，避免「条目数不变但目录换绑」时读到旧列表；
  - TTL 仍为 8 秒。
- `streamDocument` 新增 `withDigest: Boolean = true`：
  - 浏览器通道（`/files/<id>/content`、`/files/<id>/preview`、`/files/<id>/download`、旧 `/download`）传 `false`，不再为每张缩略图、每个视频分片把整个文件读一遍算 SHA-256；
  - 原生 TLS 通道保持 `true`，继续返回 `X-Content-SHA256`，`CloudLanShareClient.validDigestHeader` 的强制校验不受影响；
  - 空 digest 时按条件拼接响应头，chunked / 206 两条路径都覆盖。
- 新增只读端点：
  - `GET /me` 返回 `{name, quota:0, used:0, readOnly:true}`；
  - `GET /downloads` 返回 `{jobs:[]}`；
  - 页面侧栏配额与下载队列不再因 404 报错。
- 注入脚本（`YunshuShareWebPage`）：
  - 访问码字面量把 `<` 转成 `\u003c`，避免 `</script>` 提前闭合；
  - `window.fetch` 补丁只接管同源 **GET/HEAD**；带 body 的 `Request` 不再重建（重建会消费已读流触发 TypeError，导致访问码丢失）；
  - 去掉无必要的 `Authorization` 头，鉴权统一走 query `t`/`token` 与 `Set-Cookie: qf_share`；
  - 只读样式补充隐藏「我的收藏 / 分享给我 / 回收站 / 标签分组 / 存储配额」。
- 共享界面：分开显示「原生客户端：host:port（TLS 双向认证）」与「浏览器：http://host:webPort/s/<token>」，避免把 TLS 端口误当网页入口。

### 2. 在线影视细节

- 竖屏页保持 `settledPage` 驱动自动下一集与进度保存，长按 2 倍速与倍速按钮互不干扰。
- 发现榜单保持请求序号丢弃过期响应，切换筛选/分类源时旧结果不再覆盖新结果。

## 未验证项（明确遗留）

1. 以上 Kotlin 改动未经过 `:app:compileDebugKotlin`，编译风险需下一轮确认。
2. 云枢页面仍会请求 `/zip`、`/files/<id>/zip`（打包下载）与 `POST /downloads`，服务端未实现，会返回 405/404；只读样式未隐藏文件夹多选打包入口。
3. TLS 旁路仍只接受 `Authorization: Bearer`，浏览器走 HTTPS 时页面与 `/files` 仍不可用。
4. 真实浏览器（含老 WebView）、超大目录、Range 视频拖动尚未真机验收。

## 静态检查

`python3 tools/qf_quality_gate.py`：1 ERROR（`style/Theme.ToolboxApp` 多限定符重复，既有问题）、1 WARNING（版本期望 2.3，既有问题）。改动文件括号配平检查通过。

## 版本

`app/build.gradle.kts` 37/38 行改为 `versionCode = 65`、`versionName = "2.9.12"`；`AppVersion.NAME/CODE/ANNOUNCEMENT_ID/ANNOUNCEMENT/ANNOUNCEMENTS` 首项同步为 Round194。
