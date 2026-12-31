# ROUND351 · R121 · 云端音源列表按日期列出、用户自己勾选

- 轮次：R121
- 日期：2026-12-27
- 版本：v2.6 / versionCode 26（不变）
- 状态：**源码 + 静态核对 + 网络实测完成；未运行 Gradle 编译、未真机**（版本仍 2.6 / versionCode 26，工具中心 125 项）

## 1. 需求原话与拆解

> 「直接列出增加云端音乐列表，按照日期排序，用户自己选择」

拆成四条可验收的事实：

1. **列出**——弹窗里能看到云端清单的全部条目（不是只有代码内置的推荐项）；
2. **增加**——清单要能加条目，加完下次进音乐就能看到（不需要发版）；
3. **按日期排序**——有日期字段，列表按它倒序；
4. **用户自己选择**——每条能勾/能取消，装哪几个由用户决定。

## 2. 改前状态（先读代码确认，不靠记忆）

| 位置 | 事实 | 结论 |
| --- | --- | --- |
| `MusicSourcePrompt.kt:46` | `val recommended = remember { MusicCloudSources.FALLBACK.filter { it.recommended } }` | 弹窗读的是**代码内置**清单，往仓库加源对它无效 → 需求 1、2 都不成立 |
| `MusicSourcePrompt.kt:97` | `installRecommended(context, recommended, onlyRecommended = false)` | 一键装全部推荐，用户不能选 → 需求 4 不成立 |
| `MusicCloudSource` | 无日期字段 | 无从排序 → 需求 3 不成立 |
| `MusicEcosystemSheet.kt` | `cloudSources = catalog.sources`，按 JSON 书写顺序 | 面板本身也是「谁先写谁在前」 |

## 3. 改动

### 3.1 数据层（`media/MusicCloudSources.kt`）

- `MusicCloudSource` 增 `added: String = ""`、`risk: String = ""`；`parseCatalog` 读取；`FALLBACK` 三条补 `added = "2026-12-26"`。
- `sortedByDate()`：`sortedWith(compareByDescending { normalizeDate(it.added) })`——稳定排序 + 空串沉底。
- `normalizeDate()`：只认 10 位 `YYYY-MM-DD`；`dateLabel()`：`12-26 收录` / `未标日期`；`latestDate()`：列表头用。
- **日期不参与安装判定**：`stateOf` 仍按 R120 的内容哈希优先，`added` 只影响顺序与展示。

### 3.2 弹窗（`media/MusicSourcePrompt.kt`）

重写：真读 `loadCatalog` → `sortedByDate` → 逐条 `Checkbox`（默认勾 recommended）→ 串行装选中项。
列表 `heightIn(max = 300.dp) + verticalScroll`；勾选状态按 `id` 存 `Set`；按钮文案随状态切换。

### 3.3 面板（`media/MusicEcosystemSheet.kt`）

`applyCatalog` 统一排序（面板 / 更新全部 / 自检同源）；卡片 meta 加日期；新增 `risk` 参数并红字渲染。

### 3.4 清单（`deploy/music-sources.json`）

三条补 `added`，`note` 补字段说明；2436 B → 2698 B；**需重签**（R115 fail closed）。

### 3.5 顺带修复（`media/MusicSourceStore.kt`）

`encodeUrlForRequest()` / `encodeUrlPart()`，`fetchUrlText` 取前统一编码。

## 4. 网络实测（可复现）

| 检查 | 方法 | 结果 |
| --- | --- | --- |
| 未编码中文路径 | `curl -w "%{http_code}"` 取墨澜 2.4.0 raw | **400**（1440 B 错误页） |
| 复刻 `HttpURLConnection` | 原始 socket 发未编码 UTF-8 请求行 | `HTTP/1.1 400 Bad Request` |
| 百分号编码后 | raw / jsDelivr 各一次 | 均 **200 / 126,684 B**（与 `sha256 0caf26e8…` 记录一致） |
| 墨澜 2.4.1 是否已发布 | raw 与 jsDelivr | 均 **404** → 不列入清单 |

## 5. 静态核对

`python3 tools/test_round351_cloud_list_pick.py`：

1. 字段 / 解析 / 排序函数结构断言；
2. **排序行为复刻**（Python 侧真跑一份等价实现）：日期倒序、同日保持原序、未标日期沉底、非法日期判未标；
3. **编码行为复刻**：纯 ASCII 不变、中文变 `%XX` 大写、`%20` 不二次编码、query/fragment 分段编码、authority 不动、码点（emoji）正确；
4. 弹窗必须读 `loadCatalog` 且**不得**再出现 `FALLBACK.filter`；
5. 面板 `applyCatalog` 走 `sortedByDate`、`risk` 渲染存在；
6. `check_common` 17 参口径（公告 / OpenSource / README / CHANGELOG / 报告 / 经验）。

## 6. 未做

- 未编译、未打包、未真机点按（勾选、滚动、360dp 换行均待验收）。
- 清单未扩容（栖弦 / 宇宙 / 洛雪缺稳定公网地址与许可声明，镜像=再分发，需用户表态）。
- `sha256Hex(content)` 记忆化仍未做（R120 遗留性能项）。
