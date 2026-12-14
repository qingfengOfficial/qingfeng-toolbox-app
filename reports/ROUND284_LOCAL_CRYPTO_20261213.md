# Round284：本机加密与哈希工具箱

日期：2026-12-13
状态：源码完成；静态审计 49/49、`CryptoEngineTest` 10/10、`:app:compileDebugKotlin` 通过；版本升到 96 / 2.6；尚未真机验收。

## 做了什么

按 Round281 清单 B 组第 5 项 `PersonX-46/CryptX`（MIT）的功能组合，在「密码与验证」合集里补一个纯本机的加密/哈希页面。**只借功能组合与交互，不复制代码**；密码学全部走 JDK/Android 自带 `javax.crypto`、`java.security`，不新增任何依赖、不申请新权限、不联网。

### 1. 算法引擎 `CryptoEngine.kt`

纯 Kotlin、无 Android 依赖，JVM 单测可直接跑。

对称加解密（5 种）：

| 算法 | 变换 | 密钥 | IV | 说明 |
|---|---|---:|---:|---|
| AES-256-GCM（默认） | `AES/GCM/NoPadding` | 32 B | 12 B | 带完整性校验 |
| AES-256-CBC | `AES/CBC/PKCS5Padding` | 32 B | 16 B | 兼容老系统，无完整性校验 |
| 3DES | `DESede/CBC/PKCS5Padding` | 24 B | 8 B | 旧算法，仅兼容 |
| DES | `DES/CBC/PKCS5Padding` | 8 B | 8 B | 旧算法，仅兼容/教学 |
| Blowfish | `Blowfish/CBC/PKCS5Padding` | 16 B | 8 B | 旧算法，仅兼容 |

密钥派生：`PBKDF2WithHmacSHA256`，随机 16 字节 salt，默认 12 万次迭代（可 1 万–100 万），口令用完即 `PBEKeySpec.clearPassword()`。

密文信封 `QFC1.<算法>.<迭代>.<salt>.<iv>.<密文>`，6 段点分隔、各段 base64url。解密只凭信封就能还原算法与参数，不需要用户重新选；解析严格校验段数、算法名、迭代范围、IV 长度，错误给具体字段名。

失败语义：

- 口令错、GCM 认证失败、CBC padding 错，统一报「口令不正确或密文已损坏，无法解密」，不返回半截明文；
- 解密结果再做可打印性粗检，控制字符超过 10% 直接判为「不像文本」，避免把二进制噪声当正文。

哈希：MD5、SHA-1、SHA-256、SHA-512、HMAC-SHA256（密钥为空直接报错），支持大小写输出。

编码：Base64（标准 / URL-safe 无 padding）、宽松解码（自动补 padding、先试 URL 再试标准）；Hex 编解码校验非法字符与奇偶长度。

文件摘要：`fileDigests(InputStream)` 一次 64 KB 缓冲读取，同时喂 MD5/SHA-1/SHA-256/SHA-512，返回字节数、耗时与四个摘要，不整包进内存。

### 2. 界面 `CryptoHashScreen.kt`

四个分页 chips：

- **加密解密**：算法 chips、口令框（可隐藏/显示）、明文或密文输入、加密/解密两个按钮、结果区（等宽字体 + 一键复制）；运算在 `Dispatchers.Default`，避免 12 万次 PBKDF2 卡主线程。
- **哈希**：算法 chips、HMAC 密钥框（仅 HMAC 显示）、输入、计算、大小写 chip、结果复制。
- **编码**：Base64 编码/解码、Hex 编码/解码、URL-safe chip、结果复制。
- **文件摘要**：SAF 选文件，流式计算，显示文件名、大小、耗时、四路摘要，每行单独复制。

每页底部都写明边界：不联网、不落盘、Base64 不是加密、MD5/SHA-1 只能校验完整性、旧算法只用于旧数据。

### 3. 注册

- `QfRoutes.TOOL_CRYPTO = "tool_crypto"`；
- `MainScreen` 注册 `composable(QfRoutes.TOOL_CRYPTO)`；
- `ToolHubs` 的 security 合集新增「加密与哈希」条目（离线标签）；
- `ToolsScreen` 新增同名 `ToolItem`，`hiddenInGrid = true`，走合集入口，不占一级网格。

### 4. 版本

`app/build.gradle.kts` 从 `95 / 2.5` 升到 `96 / 2.6`。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_crypto_tool.py
# 49/49 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:testDebugUnitTest --tests com.toolbox.allinone.security.CryptoEngineTest \
  --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL；tests=10 failures=0 errors=0 time=0.672

./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

单测覆盖了标准向量，不是只测「能跑通」：

| 用例 | 依据 |
|---|---|
| MD5/SHA-1/SHA-256/SHA-512("abc") | 公开标准向量 |
| HMAC-SHA256 | RFC 4231 test case 2 |
| PBKDF2-HMAC-SHA256("password","salt",1,32) | 公开已知向量 `120fb6cf…be17b` |
| 五种算法加解密往返 | 含中文与换行 |
| 错误口令 / GCM 篡改 1 字节 | 必须抛错，不返回明文 |
| 信封非法输入（错头/未知算法/迭代越界/IV 长度错） | 逐项拒绝 |
| Base64/Hex 往返与非法输入 | 双向 + 拒绝 |
| 文件摘要（"abc" 流） | 与标准向量一致 |

产物：

| APK | 大小 | 版本 |
|---|---:|---|
| `app-arm64-v8a-debug.apk` | 约 200 MB | 96 / 2.6 |
| `app-universal-debug.apk` | 约 259 MB | 96 / 2.6 |
| `app-x86_64-debug.apk` | 约 207 MB | 96 / 2.6 |

## 没做什么 / 风险

- **未真机验收**：没有 ADB 设备/模拟器，页面实际渲染、软键盘遮挡、长密文滚动、SAF 选文件权限、DES/3DES/Blowfish 在具体 ROM 上的可用性均未设备验证。部分定制 ROM 可能缺旧算法实现，届时界面会显示「当前设备不支持」而不是崩溃。
- **不是审计过的密码学产品**：用 JDK 标准实现做了正确的组合（PBKDF2 + 随机 salt/IV + GCM），但没有做侧信道、密钥生命周期、内存清零等生产级加固；不适合当企业密码管理器。
- **只有对称加密**：不做 RSA/ECC 公私钥、不做数字签名、不做证书解析；这些继续走系统/AndroidX 能力。
- **不做文件加密**：本轮文件只做摘要，不做整文件加解密与隐写；CryptX 的 JPG/PNG 隐写未移植。
- **不做哈希识别**：没有「粘贴一串哈希自动判断类型/算法」的功能，后续可加。
- **密文可分发性**：`QFC1` 信封能复制到任何地方，但口令必须另行传递；界面没有做二维码/分享。
- **未做全量 QA**：只跑与本轮改动直接相关的静态审计、加密单测、编译与 debug 打包；未跑全量单元测试、lint、仪器测试。

## 下一步

- 有真机后先做五项冒烟：短文本 AES-GCM 往返、错误口令、篡改密文、中文长文本、SAF 大文件摘要。
- 再决定是否补：哈希类型识别、文件 AES-GCM 加解密、密文二维码分享、批量文件校验（多选对比）。
