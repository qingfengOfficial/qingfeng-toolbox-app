# CHANGELOG v2.6 · R121 · 云端音源列表按日期列出、用户自己勾选

> 版本号仍为 **2.6 / versionCode 26**，工具中心仍 **125 项**，未新增依赖 / 权限 / Service。
> 按约束**未运行 Gradle 编译与打包、未真机点按**；以下为源码 + 静态核对 + 可复现的网络实测。

## 一句话

进音乐页的音源提醒改成「把云端清单整份列出来、按收录日期倒序、勾几个装几个」，
顺带修掉两处会让这套列表看起来「不可用」的真实缺陷：**弹窗读的是代码内置清单**、
**含中文的脚本地址没做百分号编码（GitHub raw 直接 400）**。

## 1. 列表按收录日期倒序（`MusicCloudSources.kt`）

| 项 | 做法 | 为什么这么做 |
| --- | --- | --- |
| 新字段 `added` | `YYYY-MM-DD`，清单手工维护，`parseCatalog` 读取 | 只做排序与展示，**不参与**「要不要更新」的判定（那是 R120 内容哈希的事） |
| 新字段 `risk` | 自由文本，如「混淆加密不可审计」「许可未声明」 | 自选的前提是看得见代价，不能只把好处摆在勾选框旁边 |
| `sortedByDate()` | `sortedWith(compareByDescending { normalizeDate(added) })` | `YYYY-MM-DD` 定长，字典序等于时间序，不用解析日期；`sortedWith` 是**稳定排序**，同一天的多条保持清单原顺序 |
| `normalizeDate()` | 只认 10 位且第 5、8 位是 `-`、其余全是数字 | `2026/12/26`、`12-26`、`近期` 一律判「未标」，不给它们编造位置 |
| 未标日期 | 空串参与降序比较 → 自然沉到末尾，UI 显式写「未标日期」 | 不拿今天顶上，也不按版本号假装顺序 |
| `dateLabel()` / `latestDate()` | `12-26 收录` / 列表头「最近收录 2026-12-26」 | 面板与弹窗共用同一套文案，避免两处各写一份 |

## 2. 进音乐页提醒：从「一键推荐」改成「云端清单 + 多选」（`MusicSourcePrompt.kt`）

改之前（R109 起）：

- 列的是 `MusicCloudSources.FALLBACK.filter { it.recommended }`——**代码内置**清单，往仓库加源对这个弹窗无效；
- 按钮是「一键获取推荐」，装哪几个由代码替你决定。

改之后：

- `LaunchedEffect` 里**真读** `MusicCloudSources.loadCatalog(context)`，读不到才回退兜底并在弹窗里写明「云端清单没取到」；
- 全部条目按 `sortedByDate` 排列，每条一个 `Checkbox`，行内显示 `名称 v版本 · 12-26 收录` 与 `平台 · 许可`，`risk` 非空时红字单列一行；
- 默认只勾 `recommended` 的条目（给个起点），用户改动后完全按用户的勾选走；
- 按钮文案随状态变化：`读取中…` → `请勾选` → `获取选中 N 个` → `获取中…`；
- 列表区 `heightIn(max = 300.dp)` + `verticalScroll`：条目会越加越多，不设上限会把按钮挤出屏幕；
- 勾选状态按 `source.id` 存 `Set<String>`，**不按下标**——清单刷新后顺序会变，按下标存会错位到别的源上；
- 串行安装：并发下载同一个 GitHub 前缀会互相抢探活缓存，串行还能让第一条先可用。

## 3. 面板同步（`MusicEcosystemSheet.kt`）

- `applyCatalog` 里统一 `sortedByDate(catalog.sources)`，面板、`更新全部`、自检遍历共用同一份日期序，避免三处各排一次还排得不一样；
- 卡片 meta 追加 `dateLabel()`；新增 `risk` 参数并在状态行上方红字渲染（获取之前就该看到）。

## 4. 清单（`deploy/music-sources.json`）

三条补 `"added": "2026-12-26"`（R108/R111 实际收录日），`note` 里补上新字段说明。文件 2436 B → **2698 B**，仍需重新签名后才能被 App 采用（R115 fail closed）。

## 5. 顺带修掉的真 bug：含中文路径的 URL 没编码 → GitHub raw 400

**现象**：清单里墨澜两条的路径是 `墨澜音乐源v2.4.0.js`（中文未编码）。`java.net.URL` 不会替调用方编码，
`HttpURLConnection` 把字符按平台编码直接写进请求行，GitHub raw 收到原始 UTF-8 字节就回 **400**。
用户在 App 里只会看到「服务器返回 400（请求失败）」，最容易被误判成**源失效**。

**复现**（本机 2026-12-27）：

```
# 1) curl 未编码
curl -s -o /dev/null -w "%{http_code}\n" \
  "https://raw.githubusercontent.com/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js"
# → 400

# 2) 原始 socket 复刻 HttpURLConnection（请求行里直接写 UTF-8 路径）
python3 - <<'PY'
import socket, ssl
host="raw.githubusercontent.com"
raw_path="/baiji6/molanyinyueyuan/main/墨澜音乐源v2.4.0.js"
req=("GET "+raw_path+" HTTP/1.1\r\nHost: "+host+
     "\r\nUser-Agent: Dalvik/2.1.0\r\nAccept: text/javascript, */*\r\nConnection: close\r\n\r\n").encode("utf-8")
ctx=ssl.create_default_context()
with socket.create_connection((host,443),timeout=20) as s:
    with ctx.wrap_socket(s,server_hostname=host) as ss:
        ss.sendall(req); print(ss.recv(200).split(b"\r\n")[0].decode("latin1"))
PY
# → HTTP/1.1 400 Bad Request

# 3) 百分号编码后
# → 200 / 126,684 B（raw 与 jsDelivr 均一致）
```

**修法**（`MusicSourceStore.encodeUrlForRequest` / `encodeUrlPart`）：

1. 纯 ASCII 的 URL 原样返回——绝大多数地址不走这段，零风险零开销；
2. 已存在的 `%XX` 原样保留，**不二次编码**成 `%25XX`（否则 jsDelivr 的 `@main`、已编码的中文路径全废）；
3. 只编码 `path` / `query` / `fragment`，`scheme://authority` 段原样（主机名不会有中文）；
4. 按**码点**编码，代理对被拆成两个半字符时不会写出乱码字节。

## 6. 未做 / 边界

- **未编译、未真机**：勾选框点击、300dp 列表滚动、`Checkbox` 在 360dp 下与名称换行的关系，全部待真机验收。
- **日期排序暂时看不出差异**：清单仅 3 条且同日收录（2026-12-26 是它们真实进清单的日子）。日期字段的价值在以后加源自动置顶、以及让用户看见某条多久没更新，不是这一轮就能「看得见的效果」。
- **墨澜 2.4.1 加不进清单**：上游仓库实测 404（raw 与 jsDelivr 都 404），用户本地那份 `墨澜音乐源v2.4.1.js` 属未发布版本，不列入云端清单。
- **未扩容清单**：用户此前上传的栖弦 / 宇宙 / 洛雪等 ZIP 仍缺公网可分发的稳定地址与许可声明，镜像到本仓库涉及再分发，需用户明确表态后再做。
- `sha256Hex(content)` 仍无记忆化（R120 遗留）：十几条源时每张卡片每次重组都算一遍 74–127KB 的哈希，可能掉帧。
