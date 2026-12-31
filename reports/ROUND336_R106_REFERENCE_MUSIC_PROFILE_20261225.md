# ROUND336 · R106 参考 Voyage 1.1.5 music_profile_*（25 条）听歌画像

## 目标
- 对齐 1.1.5 `music_profile_*` 25 条中文文案，基于本机播放会话落地听歌画像与「清除听歌数据」。

## 落地
- 新增 `MusicProfileText.kt`（25 条）、`MusicProfile.kt`（`MusicProfileRules` 聚合活跃天数/连续天数/播放次数/听歌分钟/完播率/跳过率/最多时段/音源分布/星期分布/Top 歌手与歌曲）、`MusicProfileScreen.kt`（指标网格、榜单、分布条、二次确认清除）。
- 数据层新增 `PreviewUsageDao.deleteMediaSessions`、`PreviewUsageRepository.clearMediaSessions`、`PreviewUsageGateway.clearMediaSessions` 默认实现。
- `QfRoutes.MUSIC_PROFILE` 与 `MainScreen` 路由、`MusicMineScreen`「听歌画像」入口完成接线；清除同时清空最近播放/不感兴趣记录并重置每日推荐与喜欢的歌手/语种。
- 公告 `v2_6_music_profile_r106_2026_12_25`、OpenSource R106 分组、README、CHANGELOG `CHANGELOG_v2.6_R106.md`。

## 边界 / 未做
- 无登录本机模式：登录/云同步未接入，不伪造服务器数据；`SIGNED_OUT`/`SIGN_IN` 仅保留文案；清除只删本机 `media` 会话，不动阅读记录。
- 画像仅统计已有本机 Room 会话；清除失败保留数据并提示失败；无会话显示空态。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round336_music_profile.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round336_music_profile.py`：文案 25 条全覆盖、画像聚合规则与格式化、清除方法/路由/入口接线、公告/文档、括号配平通过。