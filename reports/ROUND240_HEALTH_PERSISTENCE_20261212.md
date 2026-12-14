# R240 · 健康模块持久化与进度动效

日期：2026-12-12
版本：2.3（versionCode 93，debug）

## 本轮目标

继续补齐健康模块“离开页面就丢数据”的缺口，并让饮水进度与睡眠进度使用同一套动效进度组件。

## 改动

### 睡眠记录持久化

- 新增 `health/HealthMetricsStore.kt`，使用应用内 `SharedPreferences` 保存睡眠分钟数、身高和体重。
- `SleepTrackerTab` 初始化读取本机记录，调整 15 分钟步长时自动保存。
- 增加 7–9 小时参考区间、当前状态说明与 `QfAnimatedProgress` 进度条。

### BMI 持久化与结果信息

- 身高、体重输入自动保存；重新进入页面后恢复。
- BMI 结果按偏瘦/正常/超重/肥胖使用主题色区分。
- 增加基于 18.5–23.9 BMI 的身高对应参考体重范围。
- 明确标注 BMI 只是粗略参考，不替代体脂率、腰围或医疗判断。

### 饮水进度

- 今日饮水进度从静态 `LinearProgressIndicator` 改为 `QfAnimatedProgress`，与睡眠模块统一，并继续受全局动效开关控制。

## 验证

- `:app:compileDebugKotlin`：BUILD SUCCESSFUL（`build_r240_compile2.log`）
- `:app:testDebugUnitTest`：56 tests / 0 failures / 0 errors（`build_r240_assemble1.log`）
- `:app:assembleDebug`：BUILD SUCCESSFUL，9m 53s
- arm64-v8a 与 universal APK 均通过 `zipalign -c -v 4`
- 两包均通过 `apksigner verify`，仅 v2 scheme，debug 证书

## 产物

| 文件 | 大小 | SHA256 |
|---|---:|---|
| 清风工具箱_v2.3_R240_健康持久化_20261212_arm64-v8a-debug.apk | 189,734,335 B | e14779ddc7385f0e1c27e998f8ee36ac24b2368a6606d13acc59de027e2181d4 |
| 清风工具箱_v2.3_R240_健康持久化_20261212_universal-debug.apk | 230,463,173 B | 5484ef5fdb4f754342480718c5188babf80b2e38206777708bf2a9139075dc31 |

## 边界

- 仅 debug 构建，无 release 签名。
- 未安装真机，未验证睡眠/BMI 重启恢复、通知权限和实际动效手感。
- 本轮没有修改阅读器、视频中心或文件传输底层。
