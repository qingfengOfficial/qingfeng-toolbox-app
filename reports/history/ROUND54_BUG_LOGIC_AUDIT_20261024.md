# Round54：跨模块 Bug 与设计逻辑审查

日期：2026-10-24  
基线：Round53 `清风工具箱_v2.2_统一设计系统与性能优化_Round53_20261024.tar.gz`  
范围：公告与已读状态、阅读器/视频专项回归、生活工具、主题/导航、文件分析与安全静态质量门禁。

## 本轮发现与修复

### 1. 公告历史日期顺序不正确

**现象：**公告列表的 UI 说明“最新在前”，但 2026-10-05 的音乐公告排在 2026-09-25 的小组件公告之后，历史列表不完全按日期倒序。

**修复：**`AppVersion.ANNOUNCEMENTS` 在构建后统一按 `date` 倒序排序。相同日期使用稳定排序，保留源码中的先后关系；最新的 2026-10-24 审查公告仍排在最前。

### 2. 首页与设置页使用不同的公告已读记录逻辑

**现象：**首页关闭公告时会记录已读版本代码和最新公告 ID；设置页关闭同一个公告抽屉时只记录最新 ID。两个入口的持久化规则不一致，未来版本升级或深链接进入设置页时可能形成重复弹窗风险。

**修复：**新增 `AppVersion.markLatestAnnouncementSeen(prefs)`，统一写入 `PREF_LAST_SEEN_ANNOUNCEMENT_CODE` 和最新公告 ID，并让 Home 与 Settings 两个入口调用同一函数。公告列表中的“知道了”仍会逐条标记历史公告，再执行统一的关闭处理。

### 3. 更新公告已同步

新增 2026-10-24 的公告条目，包含本轮实际修改和近期模块状态：书源导入保持宽松、视频沉浸式播放与转场、时间胶囊/知识库/决策器、本地主题状态和壁纸设置。公告明确说明静态测试通过不等同于 Kotlin 编译或真机验收通过。应用版本名与版本代码保持不变。

## 检查结果

- 新增 Round54 专项脚本：7/7 项通过（公告 ID 唯一、日期排序规则、最新公告位置、共享已读 helper、首页/设置页调用一致、构建声明准确）。
- `tools/test_*.py`：19 个脚本通过，累计 266 项静态断言通过。
- 质量门禁：143/143 XML 文件解析；275 个 Kotlin 文件扫描；75 个导航目的地声明，无重复路由；135 个资源引用，无未解析资源。
- 安全回归：17/17 通过。
- 阅读器/视频 UI 聚焦回归：11/11 通过。

这些都是源码级检查，不代表自动覆盖了所有设备行为、网络服务或真实媒体格式。

## 构建状态与限制

已实际运行 `./gradlew :app:compileDebugKotlin --no-daemon`。Wrapper 在下载既有配置的 `gradle-8.11.1-all.zip` 时因 `UnknownHostException: mirrors.cloud.tencent.com` 退出，Kotlin 编译阶段未启动。本轮没有修改 Gradle 镜像源；APK 构建和 Android 10–16 真机验收仍未完成。

## 修改文件

- `app/src/main/java/com/toolbox/allinone/core/AppVersion.kt`
- `app/src/main/java/com/toolbox/allinone/ui/HomeScreen.kt`
- `app/src/main/java/com/toolbox/allinone/ui/screens/SettingsScreen.kt`
- `tools/test_round54_bug_audit.py`
