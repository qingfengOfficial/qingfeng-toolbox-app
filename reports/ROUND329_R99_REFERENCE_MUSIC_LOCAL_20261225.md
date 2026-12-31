# ROUND329 · R99 参考 Voyage 1.1.5 music_local_*（112 条）本机音乐库

## 目标
- 对齐 1.1.5 `music_local_*` 112 条中文文案，落本机音乐库设置、筛选与规则模型，不改既有扫描/播放核心。

## 落地
- 新增 `MusicLocalText.kt`（112 条）、`MusicLocal.kt`（模型 + 规则）、`MusicLocalStore.kt`（`qf_music_local`）、`MusicLocalSheet.kt`（设置面板）。
- `MusicLibraryScreen.kt` 顶栏新增本地音乐设置入口；扫描记录时间/数量；按最短时长与隐藏文件夹过滤列表。
- 公告 `v2_6_music_local_r99_2026_12_25`、OpenSource R99 分组、README、CHANGELOG `CHANGELOG_v2.6_R99.md`。

## 边界 / 未做
- 未实现 SAF 文件夹/文件选择器、标签写回、自动补全调度、系统媒体变化自动扫描与封面/歌词批量读取；相关规则文案已备。
- 不新增工具（仍 125 项）、依赖、权限、Service、资产；未复制 APK 代码/资源；未接参考在线接口；版本 2.6 / 26。
- **未运行 Gradle 编译/测试/打包**，静态测试 `tools/test_round329_music_local.py` 通过，不能替代编译与真机验收。

## 静态验证
`python3 tools/test_round329_music_local.py`：文案 112 条全覆盖、源码契约、接线、公告/文档、括号配平通过。
