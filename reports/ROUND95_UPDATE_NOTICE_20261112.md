# 清风工具箱 v2.2 · Round95 更新公告

**本轮主题：云枢改为局域网手机共享；清风快传转向完整 LocalSend 上游集成。**

## 云枢局域网共享

- 不再要求邮箱账号或云端登录。
- 发起者主动选择手机目录，开启后生成局域网地址和二维码。
- 同一 Wi-Fi / 局域网的手机、电脑可浏览目录、按类型查看文件、搜索、预览图片/视频/PDF 和下载。
- 默认只读，不提供远端删除、修改或上传接口。
- 共享使用前台通知；停止共享后访问令牌立即失效。
- 目前使用局域网 HTTP 明文，只建议在可信网络使用。

## 清风快传

- 已将 LocalSend 1.18.2+64 完整 Flutter/Rust 源码及 Apache-2.0 许可证纳入工程。
- 已准备 Android SAF / 文件描述符 / 外部分享 Intent 桥接模板和 Flutter add-to-app 构建脚本。
- 上游 Flutter AAR 尚未构建，当前旧 Kotlin 兼容引擎仍作为临时回退；尚不能宣称已完成完整 LocalSend 替换。

## 本轮验证

- 静态断言：29/29 通过；LocalSend finalizer 模拟 POM 合并与幂等性测试通过。
- Manifest XML、浏览器 JavaScript、集成脚本语法检查通过。
- Android Gradle 编译未能启动：Gradle 8.11.1 Wrapper 下载时，现有 Tencent 镜像域名 DNS 解析失败。
- 未生成 APK，未进行真机或双设备互传测试。

**下一阶段重点：** 使用 LocalSend 锁定工具链生成 AAR，完成宿主集成和双向互操作验收；随后移除旧 Kotlin 快传引擎。云枢需继续进行真实设备 Range 下载、热点、目录授权撤销和屏幕关闭测试。
