# ROUND332 · R102 参考 Voyage 1.1.5 music_account_*（81 条）平台账号工具

## 目标
- 对齐 1.1.5 `music_account_*` 81 条中文文案，落平台账号核实登录、Cookie 导入解析、错误映射与状态面板。

## 落地
- 新增 `MusicAccountText.kt`（81 条）、`MusicAccount.kt`（模型 + 规则 + `MusicAccountStore` + `MusicAccountController`）、`MusicAccountSheet.kt`。
- `verify` 真实调用 `MusicAccountRepository.forceRefreshProfile`；`importCookies` 支持请求头/cookies.txt/JSON 并复用仓库 `saveCookies` 加密保存；错误统一映射；退出走既有仓库。
- `MusicAccountCenterSheet.kt` 平台列表下新增「平台账号工具」入口并挂载面板。
- 公告 `v2_6_music_account_r102_2026_12_25`、OpenSource R102 分组、README、CHANGELOG `CHANGELOG_v2.6_R102.md`。

## 边界 / 未做
- 扫码登录（App/概念版/QQ/微信）、短信验证码与短信上行验证未接入，面板仅展示网页登录说明与导入 Cookie；「全部导入」仅保留文案/模型，未新增一键导入全部平台歌单流程。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round332_music_account.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round332_music_account.py`：文案 81 条全覆盖、错误映射/Cookie 解析/主机校验、面板/接线、公告/文档、括号配平通过。
