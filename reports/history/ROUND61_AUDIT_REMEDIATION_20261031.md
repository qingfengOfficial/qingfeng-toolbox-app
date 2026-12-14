# 清风工具箱 v2.2 · Round61 审议问题整改记录

日期：2026-10-31  
基线：`清风工具箱_v2.2_Round60_首页入口回退_强制双栏文件管理_转换器安全增强_20261030_src.tar.gz`  
范围：根据 Round60 深度设计审议报告与 2026-10-31 补充复核，落实可在本轮安全修改的 P1/P2 项。  
验证边界：本轮未运行 Gradle/Kotlin 编译、APK 构建或真机测试；只运行静态回归。

## 一、本轮修改

### P1 修复

1. **权限说明弹窗重复出现**：`PermissionGate` 区分首次解释与系统设置返回；拒绝后关闭说明，不在生命周期恢复时循环弹出。页面仍可显示功能内容。
2. **SAF 持久授权失败**：只有 `takePersistableUriPermission` 成功且目录可读时才保存根 URI；失败给出提示，空目录/不可读目录不进入双栏根状态；只读目录明确提示。
3. **计步服务状态与重置基线**：页面读取持久服务状态并在服务停止后刷新；Service 启动/注册失败回写状态；重置通过 Service 在下一次传感器事件中重设硬件基线，同步归零距离、估算消耗、活动分钟、小组件和当天 Room 记录。
4. **书源 JS 网络桥**：`java.ajax` 限制 HTTP(S)、拒绝 URL user-info、非标准端口和本机/私网/回环/链路本地/常见保留地址目标；关闭自动重定向并逐跳验证，最多 3 次；响应体最多 4 MiB，连接/读取超时 5 秒。
5. **QuickJS 线程排队**：把 `Thread.sleep` 轮询改为 `CountDownLatch`；单实例同一时间只允许一个 JS 任务，调用方超时后原生执行尚未返回前拒绝新任务，避免无限堆积。
6. **精确闹钟权限变化**：新增 `ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED` 接收，并复用既有闹钟重排逻辑。
7. **Android 14+ 全屏通知回退**：只有 `canUseFullScreenIntent()` 允许时设置全屏意图；否则仍发送高优先级闹钟通知并保留点击进入闹钟页面的 ContentIntent。

### P2 修复

1. **小组件配置 Provider 校验**：检查 appWidgetId 对应实例、Provider 包名与本应用支持列表；保存前重新核验，未知 Provider 不再落入默认 route。
2. **二维码生成与回读校验**：放到 `Dispatchers.Default`，增加生成中状态并防止重复操作；失败/取消路径回收临时 Bitmap。清理重复的生成 Tab 声明。
3. **源码声明与维护文档**：补充 README、架构、隐私、安全、第三方依赖台账、兼容矩阵、发布检查清单和自有源码文件头模板。根 LICENSE 改为“自定义限制性源码授权协议”，明确不是 OSI 开源许可，且不覆盖第三方组件。

## 二、验证结果

- `tools/qf_quality_gate.py`：XML 150/150；Kotlin 文件扫描 377；导航路由 76 且无重复；资源引用 155 且无未解析；质量门禁 0 errors / 0 warnings。
- Round61 新增专项断言：15/15 PASS。
- Round41–60 既有功能/安全/回归脚本及阅读/视频 UI 检查：26/26 EXIT_CODE=0。
- Manifest XML 单独解析通过。

以上仅为静态源码验证，不代表 Kotlin 编译、APK 或设备运行通过。

## 三、仍未完成 / 不得宣称已解决

1. **QuickJS 强制中断**：当前 wrapper 未确认支持 interrupt handler；超时只能停止等待并阻止新任务排队，无法证明底层同步 JS 已停止。需核对 wrapper native API，或替换为可中断运行时/隔离进程。URLConnection 的 DNS 解析校验也不能完全消除 DNS rebinding 风险。
2. **第三方授权链**：Gradle 注释说明 QuickJS wrapper 从 MobMusic APK 提取，三种 ABI 的授权、上游源码、版本和可复现构建证明仍缺失，属于公开分发阻塞项。Legado 移植源码与部分本地 JAR 也需逐项补齐上游 commit、许可证、NOTICE 和再分发证明。
3. **LAN 快传加密**：本轮补齐风险说明与台账，但未将 HTTP/TCP 改为 TLS/会话密钥加密；PIN 和 SHA-256 不等于链路加密。
4. **FFmpeg 真正取消与实时进度**：本轮未改造 FFmpeg session 的异步取消；Worker 取消可能仍无法中止同步 native 转换。
5. **PDF 早期资源预算**：仍需在加载前限制文件大小/页数，并分页提取、达到字符预算即停止。
6. **二维码扫描逐帧内存优化**：仅完成生成/校验异步化；扫描帧灰度数据复用、分辨率/帧率优化仍待性能测量。
7. **文件管理超大目录**：当前 200 项是 Compose 分批显示，不是真正的 SAF Provider 分页；需进一步做后台增量枚举和取消。
8. **真机验证**：Android 10–16、无计步传感器、权限拒绝/撤销、SAF 云盘、闹钟锁屏、低存储、二维码连续扫描、媒体转换取消、LAN 网络切换均未实测。

## 四、下一阶段优先级

- **P0 发布阻塞**：QuickJS/Legado/JAR/native 授权链与 SBOM。
- **P1 安全/可靠性**：QuickJS 可中断执行、LAN 加密、FFmpeg 可取消、PDF 早期预算。
- **P2 性能/体验**：二维码扫描零拷贝灰度、文件目录增量枚举、120Hz Macrobenchmark。

本轮没有修改 Gradle 镜像源，没有合并旧 ADB 工具箱，也没有统一音乐/阅读/视频的页面主题。
