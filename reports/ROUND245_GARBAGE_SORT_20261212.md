# Round245 · Voyage 垃圾分类词库移植

日期：2026-12-12
状态：代码与资源已写入，**未编译、未打包 APK**（用户要求先不编译）

## 来源

- Voyage APK：`voyage-release-1.0.17-alpha.01-arm64-v8a.apk`
- 词库：`assets/garbage/dictionary.tsv`（APK 内 5,596 行，含 3 行注释）
- 许可说明：`assets/licenses/garbage-sort.txt`
- 上游开放数据：
  - Lee-Jp/RefuseClassification（Apache-2.0）
  - rangyue624/GarbageClassificationSystem（MIT）
  - WinriseF/WEB-garbage-sort（MIT）
  - chriswangweb/KGData（MIT）
  - BoYanZh/QQ-Group-Repeater（MIT）

## 本地位移

| 文件 | 内容 |
|---|---|
| `app/src/main/assets/garbage/dictionary.tsv` | 5,593 条数据行；去掉上游注释行，保留名称、分类码、说明 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/GarbageSortScreen.kt` | Compose 查询页：搜索、四类筛选、计数、结果列表、加载/空/错态、来源说明 |
| `app/src/main/java/com/toolbox/allinone/ui/QfRoutes.kt` | 新增 `TOOL_GARBAGE_SORT` |
| `app/src/main/java/com/toolbox/allinone/ui/MainScreen.kt` | 注册 `GarbageSortScreen` 路由 |
| `app/src/main/java/com/toolbox/allinone/ui/screens/ToolsScreen.kt` | 工具中心新增“垃圾分类”（生活分类） |
| `app/src/main/java/com/toolbox/allinone/ui/screens/ToolIndexScreen.kt` | 索引英文键 `garbage` |
| `app/src/main/java/com/toolbox/allinone/ui/screens/OpenSourceScreen.kt` | 开源来源条目 |
| `licenses/GarbageSort/NOTICE.txt` | 来源清单 + Apache-2.0 + MIT 全文 |
| `app/src/main/assets/licenses/GARBAGE_SORT_NOTICE.txt` | 运行时许可副本 |

## 分类码

1. 可回收物
2. 有害垃圾
3. 厨余垃圾
4. 其他垃圾

## 未完成

- 未执行 `:app:compileDebugKotlin` / `assembleDebug`。
- 未在真机验证词库读取、搜索性能、分类筛选与返回栈。
- 页面当前一次最多渲染 300 条结果；词库全量 5,593 条，分类计数为全量统计。
- 各地环卫口径可能不同，页面已注明仅作日常参考。
