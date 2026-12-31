# Voyage 1.1.4 APK 开源清单参考

- APK：`voyage-release-1.1.4-arm64-v8a.apk`（214 MB，SHA-256 `348d7efd46f3c381477772c9629d5e9eb51a889d529716c49e2493ecad7088fe`）
- 提取日期：2026-12-18

## 数量总览

- **AboutLibraries 全量依赖：733 个**（`uniqueId` 去重后 733 个，`res/M7.json` 447 KB→648 KB）
- **许可文本键：60 个**；未标注许可证 11 个
- **手写许可条目：17 个**（`assets/licenses/`，比 1.0.17 新增 7 个）
- **open_source 条目：3 个**（`airplay2-rs`、`lobe-icons`、`navigation-transitions`）
- **其他资产许可**：`assets/tarot/LICENSE.tarot-lab.txt`（LookFate，MIT）、`assets/weather/icons/LICENSE`（Bas Milius / Meteocons，MIT）、Readium 字体许可、jLaTeXMath 字体许可

## 较 1.0.17 的数量与内容变化

- 依赖条目 **589 → 733（净增 144）**：新增 153、移除 9、版本变化 163。完整表格见 `CHANGES_vs_1.0.17.md`。
- 新增 7 个手写许可文件：
  - `doudizhu.txt`：Kenney 素材包（CC0）+ earlygrey/shapedrawer（MIT）
  - `ingredient.txt`：FoodGuard（MIT）、opencosmetics（MIT）、Open Food Facts / Open Beauty Facts（ODbL 1.0）、EU CosIng、GB 2760-2024 食品添加剂数据
  - `ir-remote.txt`：irext（MIT）、LuaJ 3.0.1（MIT）、Flipper-IRDB、SmartIR、IRremoteESP8266（LGPL-2.1，仅参考协议位布局）
  - `mc-box.txt`：cubiomes（MIT）、PrismarineJS/minecraft-data（MIT）、Minecraft 官方语言文件、Blocktopograph（GPL-3.0，仅格式参考）
  - `mota.txt`：MagicTowerPlus、tacthgin/MagicTower（均 MIT）
  - `warzone.txt`：hev-socks5-tunnel、hev-socks5-core、hev-task-system、lwIP、libyaml（MIT/BSD 风格）
  - `zhajinhua.txt`：Kenney 素材包（CC0）
- 新增开源条目：`assets/open_source/lobe-icons.txt`（LobeHub Icons，MIT）。
- 重新提取的许可原文副本：`licenses/`（17 个 + 天气图标许可）、`open_source/`（3 个）。

## 附件

- `aboutlibraries.json`：原始 AboutLibraries JSON
- `dependencies.csv`：733 行全量表
- `DEPENDENCIES.md`：733 项可读清单
- `CHANGES_vs_1.0.17.md`：新增/移除/版本变化与新许可条目摘要
