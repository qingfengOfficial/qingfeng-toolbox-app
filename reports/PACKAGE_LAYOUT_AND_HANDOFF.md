# 源码包整理说明

## 目录结构
- `app/`：Android 主应用源码与资源。
- `module-chart/`：独立图表模块。
- `gradle/`、`build.gradle.kts`、`settings.gradle.kts`：构建配置。
- `docs/`：架构、功能与兼容说明；`docs/audits/` 存放历史专项设计审查，`docs/release/` 存放版本说明。
- `third_party/`、`licenses/`：第三方参考材料、许可证和声明。
- `tools/`：静态检查与回归测试脚本。
- `reports/MASTER_MIGRATION_REPORT.md`：跨轮次合并整改报告。
- `reports/MASTER_VALIDATION_INDEX.md`：Round71–78 合并验证索引。
- `reports/ROUND78_PERFORMANCE_OPTIMIZATION_20261104.md`：本轮流畅度优化细节与验证边界。
- `reports/history/`：按原文件名保存的历史轮次报告、日志和编译记录。

## 当前基线
本轮交付包以 Round105 为当前源码基线，承接 Round104 双模式局域网传输中心。Round104 已有的 LocalSend / 云枢目录共享两种模式保留；Round105 新增的网盘解析使用独立路由，不覆盖旧 `CLOUD_DRIVE` 兼容别名。历史报告保留用于追溯。

## 编译提示
此前 Round104 的 `:app:compileDebugKotlin` 因 Gradle Wrapper 下载 `8.11.1` 时 `mirrors.cloud.tencent.com` DNS 解析失败而未进入编译阶段；Round105 的实际构建状态以本轮验证日志为准。请在具备 Android SDK 且能访问原有分发地址的环境中执行 `./gradlew :app:compileDebugKotlin`，随后 `./gradlew :app:assembleDebug`。不要因静态验证通过而跳过编译和真机验收。

## 变更边界
未更换 Gradle 镜像源或依赖版本；未主动升级依赖；未合并独立 ADB 工具箱工程；未删除业务源码。Round105 只增加独立网盘解析入口和 YunX 深链交接，不修改 Round104 的局域网传输协议；实际验证范围以 `reports/ROUND105_PAN_RESOLVER_YUNX_INTEGRATION_20261120.md` 为准。
