# 清风工具箱 v2.6 · R101 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_lx_*`（107 条）落地「自定义音源检测、优选与运行日志」

### 新增
- `media/MusicLxText.kt`：107 条 `music_lx_*` 中文文案常量。其中 `music_lx.sealed_value` 参考原文含品牌词，按源码品牌禁用约束写入「加密格式」（**非逐字**，已在测试中说明唯一例外）。
- `media/MusicLx.kt`
  - `MusicLxSettings` / `MusicLxLogEntry` / `MusicLxQualityCell` / `MusicLxSourceCheck` 模型。
  - `MusicLxRules`：自动优选/固定使用模式与摘要、优选池计算（排除停用与手动退出项）、能力指纹与过期判定、加密格式后缀识别（mflac/mgg/qmc/tkm/xm，仅识别不破解）、导入链接校验、握手结果转音质矩阵（仅「可参与播放」来源保留「待测」，失败来源标失败，不伪造通过）、矩阵/统计/测速/日志/删除确认/更新提醒/延迟标签等文案、日志脱敏（token/key/cookie 与 URL 查询串）、日志环形追加与筛选。
  - `MusicLxStore`：`qf_music_lx` 持久化（模式、退出优选的源 id、检测时间/指纹、测速记录、日志容量），日志最多 500 条默认 200 条。
  - `MusicLxController`：调用既有 `LxRuntime.inspectCompatibility` 做脚本握手检测（不触发搜索/取链外部请求），逐源写运行日志，记录检测时间与指纹；读取 `MusicSourceHealthManager.summary` 统计。
- `media/MusicLxSheet.kt`：自定义音源详情面板（模式切换、脚本启用/设为主源/参与或退出优选、能力检测与重新测试、音质矩阵与耗时详情展开、测速结果/连续失败提示、协议日志筛选与清空确认、加密格式说明）。

### 接线
- `media/MusicEcosystemSheet.kt`：音源工作台新增「音质检测 · 运行日志」入口并挂载 `MusicLxSheet`。

### 边界与未做
- 本面板不实现脚本导入/删除/在线更新逻辑（沿用既有音源生态的导入、内置安装与删除）；仅新增检测、优选设置、统计与日志视图。
- 音质检测只执行现有 LX 脚本初始化握手与能力声明读取，**不搜索歌曲、不取链、不发外部 HTTP 请求**，因此各平台音质格不伪造「通过」，保持「待测」；失败来源按握手状态标「失败」。
- 测速按钮未提供真实取链测速（需正在播放歌曲与外部请求），仅展示既有健康统计；测速相关文案/模型已备但未发请求。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round331_music_lx.py`）不能替代编译与真机验收。
