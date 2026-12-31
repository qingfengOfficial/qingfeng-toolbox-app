# 清风工具箱 v2.6 · R102 变更记录（2026-12-25）

## 主题：参考 Voyage 1.1.5 `music_account_*`（81 条）落地「平台账号工具与 Cookie 导入」

### 新增
- `media/MusicAccountText.kt`：81 条 `music_account_*` 中文文案常量（登录/退出/校验、二维码、网页登录、验证码与短信验证、错误文案、歌单导入、会员与安全验证等）。
- `media/MusicAccount.kt`
  - `MusicAccountMethod` / `CookieParseResult` / `MusicAccountVerifyState` 模型。
  - `MusicAccountRules`：15 类错误文案映射；平台登录方式清单（网页登录/导入 Cookie 为当前可用，App/概念版/QQ/微信扫码标为未接入）；二维码状态文案；安全验证提示/倒计时/短信指令文案；登录成功/导入进度/导入成功/导入失败文案；平台主机校验与登录态 Cookie 标记校验；Cookie 输入解析（Cookie 请求头、cookies.txt、JSON 对象/数组）；Cookie 脱敏；核实状态文案。
  - `MusicAccountStore`：`qf_music_account` 本机持久化（各平台核实状态与首选登录方式；不保存 Cookie 明文，Cookie 继续由既有仓库 Keystore AES-GCM 加密保存）。
  - `MusicAccountController`：`verify` 真实调用 `MusicAccountRepository.forceRefreshProfile` 核实登录（成功=登录有效，失败且仍有会话=暂时无法核实、登录信息已保留）；`importCookies` 解析后调用既有 `saveCookies`；`logout` 退出并写状态；错误统一映射。
- `media/MusicAccountSheet.kt`：平台账号工具面板（各平台登录/核实状态、核实登录、首选登录方式切换、Cookie 文本导入、退出二次确认、未接入方式说明）。

### 接线
- `media/MusicAccountCenterSheet.kt`：平台列表下方新增「平台账号工具」入口并挂载 `MusicAccountSheet`，面板操作后刷新平台列表/资料。

### 边界与未做
- 扫码登录（App/概念版/QQ/微信）、短信验证码与短信上行验证、账号密码登录**未接入**，面板只提供网页登录方式展示与导入 Cookie；相关状态/文案/解析规则已落模型，供后续接入。
- Cookie 输入支持三种常见文本格式并做主机/登录标记校验，解析失败直接展示统一错误文案，不打印或回显 Cookie 明文；「全部导入」只提供进度/结果文案工具，未新增一键导入全部平台歌单的流程（既有平台歌单浏览/下载/导入逻辑保持不变）。
- 不新增工具（工具中心仍 125 项）、不新增依赖/权限/Service/资产；未复制 APK 代码或资源，未接入参考在线接口；版本仍为 2.6 / versionCode 26。
- 本轮**未运行 Gradle 编译 / 测试 / 打包**，静态核对（`tools/test_round332_music_account.py`）不能替代编译与真机验收。
