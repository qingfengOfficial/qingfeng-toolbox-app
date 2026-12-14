# Round164 音乐平台接口升级

日期：2026-12-06  
版本：2.7.0 / versionCode 38  
状态：源码修改完成，上游端点已用 curl 验证；未编译、未实机验证

## 为什么改

旧默认代理 `https://netease-cloud-music-api-eta-woad.vercel.app` 在 2026-12-06 实测三个核心路由全部 `HTTP 503`：

- `/search`
- `/cloudsearch`
- `/song/url/v1`

网易云直连搜索、QQ 搜索、酷我、酷狗仍返回 200，所以这轮不是把整层推翻，而是：

1. 换掉死掉的默认代理节点；
2. 网易云代理/直连补新版路由；
3. 新老字段同时兼容；
4. 空结果继续降级，不再被“200 但空数组”卡住。

## 代理节点

- 默认：`https://zm.wwoyun.cn`
- 备用：`https://api.neteasemusic.davidblackcn.online`
- 旧默认地址在 `loadBase()` 时自动迁移到新节点，老用户不会继续吃 503。
- 自动切换只对默认/托管节点生效；用户自建代理地址不会把请求串到第三方。
- 首次失败后会记住最近成功的托管节点，后续请求不再反复撞 503 主节点。
- 设置页预设同步替换，移除已失效的 GDStudio、RichardLiu 预设。

## 网易云接口变化

| 能力 | 新版优先 | 老版兜底 |
| --- | --- | --- |
| 代理搜索 | `/cloudsearch` | `/search` |
| 直连搜索 | `/api/cloudsearch/pc` | `/api/search/get/web` |
| weapi 搜索 | `/weapi/cloudsearch/get/web` | `/weapi/search/get` |
| 代理歌单 | `/playlist/track/all` | `/playlist/detail` |
| 直连歌单/榜单 | `/api/v6/playlist/detail` | `/api/playlist/detail` |
| 代理播放地址 | `/song/url/v1` | `/song/url` |
| 直连播放地址 | `/api/song/enhance/player/url/v1` + `encodeType=mp3` | `/api/song/enhance/player/url` |

解析器统一兼容：

- 新版：`ar`、`al`、`dt`
- 老版：`artists`、`album`、`duration`

## 实测记录

- 旧默认代理 `/cloudsearch`：HTTP 503，确认已不可用。
- `https://zm.wwoyun.cn/cloudsearch`：HTTP 200。
- `https://zm.wwoyun.cn/playlist/track/all`：HTTP 200，返回 `songs`。
- `https://zm.wwoyun.cn/toplist/detail`：HTTP 200。
- `https://music.163.com/api/cloudsearch/pc`：HTTP 200，返回 `ar/al/dt`。
- `https://music.163.com/api/v6/playlist/detail`：HTTP 200。
- `https://music.163.com/api/song/enhance/player/url/v1?ids=[id]&level=exhigh&encodeType=mp3`：HTTP 200，有 `url`。
- QQ `musicu.fcg` 搜索：HTTP 200，返回 songmid/interval。
- 酷我 `search.kuwo.cn/r.s`：HTTP 200。
- 酷狗 `songsearch.kugou.com/song_search_v2`：HTTP 200。

## 保留通道说明

- QQ 搜索已是 `musicu.fcg` 的 `music.search.SearchCgiService`，不是旧的 smartbox，保留。
- 酷我公开接口仍返回 200，但新版 `www.kuwo.cn/api/www` 需要 csrf/cookie，强行改会更容易 403，暂不切换。
- 酷狗新版 `complexsearch` 需要签名，未签名请求返回 `error_code 20006`；现有 `song_search_v2` 仍可用，保留。
- 网易云直连 v1 播放地址在沙箱返回 128k（未登录），但接口结构正确；实际音质仍以真实返回 `br` 为准。

## 改动文件

- `app/src/main/java/com/toolbox/allinone/media/MusicApiClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/NcmDirectClient.kt`
- `app/src/main/java/com/toolbox/allinone/media/MusicApiSettingsSheet.kt`
- `app/build.gradle.kts`
- `CHANGELOG_v2.3.md`

## 验证状态

- 改动 Kotlin 文件括号/圆括号/方括号平衡检查通过；
- 上游端点用 curl 实测，结果见上；
- 未运行 Gradle、未生成 APK、未实机回归。
