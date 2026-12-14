# Round166：Lyrico QRC / KRC 歌词移植

日期：2026-12-06  
版本：2.7.2 / versionCode 40  
状态：源码已写入，**未运行 Gradle、未实机验证**

## 1. 这轮解决什么

清风工具箱原来的歌词链路只把 `.lrc` 当文本读，在线接口也只按 LRC/YRC 解析。Voyage 1.0.17 的音乐歌词来自 Lyrico 0.3.x，支持 QQ QRC、酷狗 KRC、网易云 YRC/eapi。本轮先把“拿到 QRC/KRC 字节后能还原成逐字歌词”这一段补齐。

## 2. 格式与算法

| 格式 | 外壳 | 解码 | 逐字时间戳 |
|---|---|---|---|
| LRC | 纯文本 | 无 | 行级 |
| YRC | 纯文本 | 无 | `(start,dur,0)` 在文字前，绝对时间 |
| QRC | 十六进制密文或 XML | QQ 24 字节 key → 非标准 3DES/ECB → zlib/raw deflate → XML `LyricContent` | `(start,dur)` 在文字后，绝对时间 |
| KRC | Base64 或原始字节 | 跳过 4 字节 → 16 字节 XOR → zlib/raw deflate → 跳过 BOM/首字节 | `<offset,dur,0>` 在文字前，offset 相对行首 |

QRC key：`!@#)(*$%123ZXC!@!@#)(NHL`（24 字节）。  
KRC key：`40 47 61 77 5E 32 74 47 51 36 31 2D CE D2 6E 69`。

QRC 的 DES 实现按 Lyrix（Apache-2.0）的 `qrc.rs` 逐表移植：SBOX1–8、PC/PD、KEY_COMPRESSION、KEY_RND_SHIFT、IP/FP、f 函数、key schedule 与 3DES 解密顺序。KRC 用相同 key/流程做过 Python 加密→解密 roundtrip。

## 3. 代码落点

- 新增 `app/src/main/java/com/toolbox/allinone/media/LyricCodec.kt`
  - `decodeBytes()`：按字节识别 KRC 魔数 → UTF-8 → QRC hex/XML → Base64 KRC。
  - `decodeAuto()`：按字符串识别 XML / 十六进制 QRC / Base64 KRC；识别不了原样返回。
  - `decodeQrc()` / `decodeKrcBase64()` / `decodeKrcBytes()` / `extractQrcContent()`。
- 修改 `LyricParser.kt`
  - `parseAny()` 自动分流；`parseKrc()` 修正为“时间戳在前、文字在后”，词时间 = 行首 + offset；`parseQrc()` 为“文字在前、时间戳在后”，词时间 = 绝对时间。
  - `parseMerged()` 的 yrc/lrc、翻译、罗马音、二级轨统一走 `parseAny`。
- 修改 `MediaPlayerScreen.kt`
  - `loadLrc()` 改为 `readBytes()` + `LyricCodec.decodeBytes()` + `LyricParser.parseAny()`。
  - `findLrcUri()` 同名文件查找从 `.lrc` 扩展到 `.lrc` / `.qrc` / `.krc`；内嵌歌词也走 `parseAny`。
  - 手动绑定入口、空歌词提示同步支持三格式。
- 修改 `LxMusicResolver.kt`
  - 新增 `lyricDetailed(item)`：QQ `musicu.fcg` 的 `GetPlayLyricInfo` 取 QRC/翻译/罗马音；酷狗 `fmt=krc` 取 KRC，失败再取 Base64 LRC；旧 QQ/酷狗 LRC 作为兜底。
  - `crypt=1` 的 QQ EncV2 退回旧 LRC，不把未识别密文当歌词。
- 修改 `MusicApiClient.kt`
  - `lyricDetailedAny` 优先平台结构化歌词；LX 伪 ID 不再先等 AMLL 的 6 秒 404；LX 网易云条目用 `sourceSongId` 取网易云歌词。

## 4. 验证情况

已做：
- 真实 QQ QRC：`songmid=004aJoYT3ia7al`，`GetPlayLyricInfo` 返回十六进制 QRC；`LyricCodec.decodeQrc` 解出 6409 字 XML，`LyricParser.parseAny` 得到 58 行，首行 `timeMs=0`、15 个逐字片段。
- 真实酷狗 KRC：`hash=B3A52A7A958BF0AED0EBFBA2E9A818B7`，`fmt=krc` 返回 Base64；`decodeKrcBase64` 解出 8405 字，`parseAny` 得到 63 行，首行 `timeMs=0`、14 个逐字片段。
- 独立 Kotlin 编译器 + Android 36 `android.jar` 编译 `LyricCodec.kt` / `LyricParser.kt`，真实样本 smoke 通过；KRC 修复了“首字节 `[` 被误跳过”导致缺开头 `[ti:]` 的问题。
- 用真实网络请求验证 `LxMusicResolver.lyricDetailed`：QQ `GetPlayLyricInfo` 返回 7168 字 QRC，`parseAny` 得到 58 行；酷狗 `fmt=krc` 返回 5592 字 Base64 KRC，`parseAny` 得到 63 行。运行环境为独立 Kotlin + `org.json`（非 Android 界面）。
- QRC 的 SBOX/置换/轮移表与 `/tmp/qrc.rs` 逐项比对一致。
- Kotlin 源文件括号/字符串静态扫描通过；未运行 Gradle。

未做：
- 未运行 Android Gradle 全工程编译、未打包 APK、未真机播放/逐字高亮验收。
- 在线集成 smoke 只验证“网络请求 + 解码 + 解析”，不覆盖播放页 Compose 状态与高亮动画。
- 未接 Lyrico 的 eapi 请求加密与 `/eapi/song/lyric/v1` 主动抓取；沙箱实测该路径返回 `404 接口未找到`，未强行接入。
- 未移植墨澜多音源取链/候选评分、Signalsmith 变速变调、EBU R128 响度、afp 识曲。

## 5. 下一步建议

1. 设备上验收 QQ QRC / 酷狗 KRC 的逐字高亮、翻译/罗马音对齐与本地 `.qrc/.krc` 读取。
2. eapi 路径当前沙箱返回 404，先不接；若你的网络/账号环境能打开，再补 AES-ECB 参数加密与 `/eapi/song/lyric/v1`。
3. 最后做墨澜多音源取链与候选评分；`libvoyagemusic.so` 是 native 核心，不能直接复用。

## 6. 授权

- `LyricCodec.kt` 标注 Apache-2.0，QRC 3DES 表来自 Lyrix（Apache-2.0）；已在 `THIRD_PARTY_NOTICES.md` 登记。
- `LyricParser.kt` / `MediaPlayerScreen.kt` 仍按项目原有 GPL-3.0 标记；根目录自定义限制性 LICENSE 与 GPL-3.0 的组合分发冲突仍未解决，对外分发前需权利人处理。
