# Round285：加密模块深化——哈希识别与文件加解密

日期：2026-12-13
状态：源码完成；静态审计 69/69、`CryptoEngineTest` 13/13、`:app:compileDebugKotlin` 通过；版本升到 97 / 2.7；尚未真机验收。

## 做了什么

Round284 把 CryptX（MIT）的「文本加解密 + 摘要 + 编解码 + 文件摘要」做完了，本轮回补它剩下的两块：**哈希类型识别**与**整文件加解密**。继续只在 `CryptoEngine` / `CryptoHashScreen` 上扩展，不新增页面、不新增依赖、不申请权限、不联网。

### 1. 哈希类型识别 `identifyHash`

纯函数，按形态给「可能是」而不是「已确认」：

| 输入形态 | 猜测 |
|---|---|
| 8 位 hex | CRC32 |
| 32 位 hex | MD5 |
| 40 位 hex | SHA-1 |
| 56 位 hex | SHA-224 |
| 64 位 hex | SHA-256 |
| 96 位 hex | SHA-384 |
| 128 位 hex | SHA-512 |
| Base64 → 16/20/28/32/48/64 字节 | MD5 / SHA-1 / SHA-224 / SHA-256 / SHA-384 / SHA-512 |
| `$2a$` / `$2b$` / `$2y$` | bcrypt |
| `$argon2` | Argon2 |
| `$6$` | Unix SHA-512 crypt |
| `$1$` | Unix MD5 crypt |

关键防误报：**纯 hex 命中位数表后不再做 Base64 猜测**，否则 64 位 hex 会被同时报成「48 字节 → SHA-384」。空串与中文串返回空列表，界面显示「没认出来」。

### 2. 文件加解密 `QFF1`

格式（写死在 `CryptoEngine`，解密只认这个头）：

```
magic "QFF1"(4B) | version(1B) | salt(16B) | iterations(4B) | chunkSize(4B)
重复块：iv(12B) | payloadLen(4B) | payload(payloadLen)
```

- 密钥：PBKDF2-HMAC-SHA256，salt 随机 16 字节，迭代默认 12 万；
- 每块独立 `AES/GCM/NoPadding` + 12 字节随机 IV + 128 位认证标签；
- 默认块 256 KB（可在 4 KB–4 MB 间调整，仅引擎参数，界面固定默认）；
- 流式读写：`readFully` 读满一块即加密写出，从不把整个文件读进内存；每 1 MB 回调一次进度；
- 解密逐块认证；口令错、任意块被改、magic 被改都抛错，不会静默产出错误明文；
- 空文件也能正常加解密（0 块，只有头部）。

### 3. 界面

「文件工具」页（原「文件摘要」页改名）新增第二张卡：

- SAF 选源文件（`OpenDocument("*/*")`），显示文件名；
- 口令复用页面顶部的显示/隐藏开关；
- 「加密为 .qfenc」与「解密 QFF1」分别走 `CreateDocument("application/octet-stream")`，默认文件名 `原名.qfenc` / 去掉 `.qfenc`；
- 加密/解密在 `Dispatchers.IO`，显示不确定进度条 + 已处理字节；
- 成功显示「已加密/已解密 X」，失败尝试 `contentResolver.delete` 删除半成品并显示错误；
- 卡片写明：输出是 QFF1 二进制，原文件始终不改。

哈希页底部新增「哈希类型识别」：输入框 + 识别按钮 + 结果列表（算法名、位长、说明），并提示「只按格式猜测，不能证明内容真的由该算法生成」。

### 4. 版本

`app/build.gradle.kts` 从 `96 / 2.6` 升到 `97 / 2.7`。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_crypto_tool.py
# 69/69 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:testDebugUnitTest --tests com.toolbox.allinone.security.CryptoEngineTest \
  --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL；tests=13 failures=0 errors=0 time=0.728

./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

本轮新增的三个用例：

| 用例 | 覆盖 |
|---|---|
| `identifyHashGuessesByShape` | hex 32/40/64/128 位、bcrypt、Argon2、空串、中文串、纯 hex 不误报 Base64 |
| `fileEncryptionRoundTripsAcrossChunks` | 7 KB 数据 + 4 KB 块 → 两块；`QFF1` 头；解密逐字节一致 |
| `fileEncryptionRejectsWrongPassphraseAndTamper` | 错误口令统一文案、翻转末字节必须拒绝、篡改 magic 必须拒绝且提示 QFF1 |

产物：

| APK | 大小 | 版本 |
|---|---:|---|
| `app-arm64-v8a-debug.apk` | 约 200 MB | 97 / 2.7 |
| `app-universal-debug.apk` | 约 259 MB | 97 / 2.7 |
| `app-x86_64-debug.apk` | 约 207 MB | 97 / 2.7 |

## 没做什么 / 风险

- **未真机验收**：`CreateDocument` 在部分 ROM 上可能改写后缀（`.qfenc` 变成 `.bin`），文件仍可解密但命名不理想；SAF 输出流不支持 seek，本实现也不需要 seek，但极端 ROM 的流行为仍需实测。
- **失败已写出的半成品**：解密逐块写出，若第 3 块认证失败，前 2 块明文已在目标文件中；代码会尝试删除目标，但 SAF provider 不一定允许删除，必要时需用户手动清理。报告中如实标注，不宣称「不会写出任何明文」。
- **格式不兼容 age/GPG**：`QFF1` 是本项目私有容器，别的工具打不开；也不做密钥文件、不做多接收者。
- **哈希识别只按形态**：不能证明内容真由该算法生成；不做「哈希库反查」、不联网查询。
- **不做分块并行**：单线程顺序加密，速度受 PBKDF2 与磁盘限制；未测超大文件（GB 级）的实际耗时。
- **未做全量 QA**：只跑与本轮改动直接相关的静态审计、加密单测、编译与 debug 打包。

## 下一步

- 真机冒烟：5 MB / 50 MB / 500 MB 文件加解密、错误口令、`.qfenc` 命名、跨 SAF provider（本地/网盘）读写。
- 可继续补：批量文件校验（多选对比摘要）、加密文件二维码传递口令提示、`QFF1` 元信息查看器。
