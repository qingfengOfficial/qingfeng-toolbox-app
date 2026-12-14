# Round271 全 App 功能补齐（第一批）2026-12-13

## 本轮范围

用户要求从“只做主界面 UI”扩展到“全 App 所有页面功能补齐”。本轮不重做导航，也不把文档里所有外部依赖缺口都算进来；先把盘点中四个**有页面、但功能深度明显不足**的高频链路补成可实际操作：

1. 八字：大运 / 流年；
2. 生活工具：生成结果写入 Room 并展示本机记录；
3. 设备信息：IP、DNS、带宽估算、Wi-Fi 细项；
4. PDF：第 17 种操作“提取文字”。

## 实现

### 1. 八字大运 / 流年

- `BaziCalculator.kt`
  - 新增 `BaziAnnual`、`BaziLuckCycle`；`BaziResult` 增加 `luckDirection`、`luckStartAge`、`luckStartMonths`、`luckCycles`，带默认值，避免破坏旧调用。
  - `calculate()` 增加 `gender: String = "男"`。
  - 顺逆排：阳年男、阴年女顺排；阴年男、阳年女逆排。
  - 起运：出生时刻到最近节令的天数 × 4 个月（“三天折一年”），拆成岁 + 月。
  - 以月柱为起点，顺/逆推 8 步大运；每步 10 个流年，流年干支按公历年计算，十神相对日干计算。
- `BaziScreen.kt`
  - 出生日期/时间下方新增性别 `FilterChip`（Qf 包装）。
  - 新增 `BaziLuckCard`：8 步大运横向卡（年龄、干支、十神、起止年），点击切换；下方展示该步 10 个流年；卡片底部注明“起运为近似值，只作传统文化参考”。

### 2. 生活工具本机记录

- `LifeToolWorkspaceScreen.kt`
  - 通过 `AppContainer.from(context).lifeTools` 接入现有 `LifeToolGateway`。
  - 点“存备忘”时同时写 `LifeToolRecordEntity`，并刷新本工具记录。
  - 新增“本机记录”区：显示条数、时间、首行内容；点击回填结果，垃圾桶删除；无记录时显示说明。
  - 只保存生成结果，不自动创建日历/提醒。

### 3. 设备网络细项

- `DeviceScreen.kt`
  - 读取 `ConnectivityManager.activeNetwork` 的 `LinkProperties`：本机 IP、DNS。
  - 读取 `NetworkCapabilities`：下行/上行带宽估算。
  - 读取 `WifiManager.connectionInfo`：SSID、RSSI（附 0–4 级）、频段（2.4/5/6 GHz）、链接速率。
  - 全部 `runCatching` 回退；未授权时 SSID 显示“未授权或系统隐藏”，不新增权限、不阻断页面。

### 4. PDF 提取文字

- `PdfToolbox.kt`
  - 新增 `extractText()`：`PDFTextStripper` 按页提取，`sortByPosition = true`；输出 UTF-8，每页写 `===== 第 N 页 =====`。
  - 复用现有 `openDocument()`、`parsePageSelection()`、`CountingOutputStream`；加密 PDF 走原密码参数。
- `PdfToolboxScreen.kt`
  - `PdfOutputKind` 增加 `TXT`；`PdfMode` 增加 `EXTRACT_TEXT`；模式数从 16 变 17。
  - 归入“转换与标注”组；设置区提供“提取范围”；输出按钮按类型启动 `text/plain` 保存器；默认文件名 `.txt`。
  - 页面文案提示：扫描件没有文字层时需要先 OCR。

## 验证

任务卡：`.tasks/round271-full-app-functions/`，`run` 6 条命令全部退出码 0。

- `python3 tools/audit_full_app_features.py`：42/42。
- `python3 tools/audit_component_theme.py`：通过（BaziScreen 改用 QfFilterChip 后无直接 Material3 组件导入）。
- `python3 tools/audit_theme_language.py`：通过。
- `python3 tools/audit_popup_shapes.py`：通过（AlertDialog 102、ModalBottomSheet 18、DatePicker 1、TimePicker 1、Dialog 4）。
- `python3 tools/audit_ios_controls.py`：通过。
- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（增量 3m23s）。

## 未做 / 边界

- 未打包 APK、未真机安装；当前环境无 ADB 设备、无模拟器。
- 未做 PDF OCR；只提取已有文字层。
- 未做八字真太阳时以外的新历法校核；大运起运是常用近似口径，未与专业排盘软件逐例比对。
- 未把生活工具记录做成跨工具总历史页；当前按 toolId 分工具展示。
- 设备 Wi-Fi 细项受 Android 版本、定位权限和厂商 ROM 影响；未申请新权限。
- 视频 HLS/DASH 离线、DRM、投屏、第三方书源、LocalSend 双机、Gopeed native kernel 等外部依赖缺口不在本轮范围。
- 版本号仍为 2.3 / 93，未改。
