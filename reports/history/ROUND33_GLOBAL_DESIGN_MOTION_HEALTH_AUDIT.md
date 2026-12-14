# 清风工具箱 v2.2：全局设计系统、类原生转场与健康检查

日期：2026-10-10  
范围：在现有 v2.2 源码上继续完成“全局资源配置 / 页面转场 / 入口与路由审查 / 性能风险 / 回归门禁”。本轮保留音乐、阅读、视频三套独立视觉体系，不改 Gradle 镜像源。

## 已实施

### 1. 全局资源配置

- `app/src/main/res/values/dimens.xml` 增加公共间距、页面边距、卡片内边距、图标尺寸、圆角、顶部栏留白、描边和表面层级配置。
- `app/src/main/res/values/integers.xml` 集中配置启动页、页面转场、按压反馈、列表入场错峰和成功反馈的时长。
- 新增 `app/src/main/res/values/colors.xml`，将成功、提醒、错误的语义颜色分别提供浅色/深色版本。
- `QfSpacing` / `QfShape` / `QfSurface`、共享顶部栏和状态颜色改为读取资源 Token。具体页面和媒体模块仍可覆盖模块色与专属形状。

### 2. 类原生动效

- 主导航启用短时、轻量的淡入与小距离横向过渡；返回时方向相反，避免夸张缩放和大幅位移。
- 启动覆盖层读取统一动效开关；关闭动效后跳过启动覆盖层与 NavHost 自定义转场。
- 设置页新增“页面转场动画”开关；共享按压、列表入场、脉冲、呼吸、成功提示和进度组件遵守开关。
- 动效时长在 `integers.xml` 修改，不必逐个编辑动画实现。

### 3. 设计规范预览

新增 `design_preview` 路由与设置入口。预览页展示当前主题的主色/次色/强调色、语义状态色、按钮、状态芯片、输入框、开关、圆角和表面层级，并提供真实可操作的示例控件。它是组件检查页，不会将音乐、阅读、视频强行改成统一皮肤。

### 4. 入口健康检查与路由治理

- “清风诊断”新增包版本与 `AppVersion` 配置一致性、应用私有目录可写、AppContainer 可创建、网络状态、动画开关、通知/定位权限和红外硬件检测。
- 新增“重新检测”操作；最近异常记录可刷新。
- 新增 `tools/qf_quality_gate.py`，使用 Python 标准库离线检查 XML、版本一致性、Composable 目的地重复、静态导航字符串及资源引用，不更改源码、不访问网络。

### 5. 主线程性能风险

- 红外发射依赖同步硬件调用，失败/重试路径可能包含短暂等待。本轮将遥控按键和长按连发的同步发射调用移至 `Dispatchers.IO`，避免延迟直接占用 Compose 主线程。
- 复查了 AppContainer 的惰性初始化结构；本轮没有强制提前初始化数据库或所有功能模块。

## 验证

已执行：

```text
python3 tools/qf_quality_gate.py
XML files parsed: 143/143
Kotlin source files scanned: 264
Composable destination declarations inspected: 71; duplicate destination routes: 0
Android resource references inspected: 135; unresolved resource references: 0
Performance hotspot scan: runBlocking and synchronous sleep sites checked
Errors: 0; warnings: 0
Static checks passed.
```

已尝试：

```text
./gradlew :app:compileDebugKotlin --no-daemon --stacktrace
```

构建在下载 Gradle 8.11.1 时中断：`java.net.UnknownHostException: mirrors.cloud.tencent.com`。因此没有进入 Gradle/Kotlin 编译、没有生成 APK，也未完成真机视觉与快速连续导航回归。项目的 `gradle-wrapper.properties` 镜像地址没有修改；当前环境也没有设置 `ANDROID_HOME` / `ANDROID_SDK_ROOT`，没有发现本地 Android SDK platform 目录。

## 仍需真机回归的重点

1. 连续快速执行“设置 → 首页 → 工具 → 返回”时，观察 Compose 导航转场稳定性；若旧设备或特定 Compose 组合再次出现导航栈异常，可先在设置关闭动效继续使用，并优先将问题收敛到转场生命周期。
2. 验证设计预览页在横竖屏、深浅色和大字体下不溢出。
3. 在实际具备消费级红外发射器的设备上验证连续发送与长按连发。
4. Gradle 镜像可解析且 Android SDK 可用后，重新运行 `:app:compileDebugKotlin`、`assembleDebug` 并安装测试。

## 结论

静态质量门禁全部通过；完整 Android 构建和真机回归仍未完成，不能将本轮标记为“编译成功”。
