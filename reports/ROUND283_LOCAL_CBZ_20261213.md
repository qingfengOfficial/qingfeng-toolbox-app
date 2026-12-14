# Round283：本地 CBZ 漫画阅读

日期：2026-12-13
状态：源码完成；静态审计 43/43、`ReaderCbzOrderTest` 4/4、`:app:compileDebugKotlin` 通过；版本升到 95 / 2.5；尚未真机验收。

## 做了什么

按用户选定的“纯本地 CBZ 阅读”做，不接在线漫画源、不接云端/WebDAV、不申请新权限。方案 A：复用现有 `ReaderScreen`、书架、进度、翻页、主题与 Coil，不另造独立阅读器。

### 1. CBZ 解包与缓存

新增 `ReaderCbzLoader.kt`：

- `ZipInputStream` 逐条读取，只接受 `jpg/jpeg/jfif/png/webp/gif/bmp/avif/heic/heif`。
- 忽略 `__MACOSX`、`.DS_Store`、`Thumbs.db`、`desktop.ini` 和所有隐藏路径段。
- 拒绝绝对路径、`.`、`..` 与 `../`，缓存路径用 `canonicalFile` 再做一次越界检查。
- 解包到应用私有缓存 `cacheDir/reader_cbz/<sha24(uri)>/item-<sha16>.<ext>`，不修改原 CBZ。
- 每页用 `BitmapFactory.inJustDecodeBounds` 取原始宽高，写进 HTML 的 `width/height`，避免布局时按 1:1 猜比例。
- 生成 HTML，每张图带 `data-qf-page-break="true"`；文本用每页一个 `\uFFFC` 占位符，`chapterTitles` 为空，交给现有阅读器按单章多页处理。
- `trustedLocalAssetRoot` 指向本次缓存目录，HTML 里的 `file://` 图片只有在该目录内才允许加载。

安全上限：

| 项目 | 上限 |
|---|---:|
| ZIP 条目数 | 2,000 |
| 图片页数 | 1,200 |
| 单张图片 | 24 MB |
| 总解压字节 | 512 MB |

损坏、加密或非标准 ZIP 会提示“CBZ 无法解压：文件可能加密、损坏或不是标准 ZIP”，不再抛原始异常。

### 2. 自然排序

新增 `ReaderCbzOrder.kt`：

- `page-2` 排在 `page-10` 前。
- 支持多段数字（`v2/page-10`、`v10/page-1`）。
- 前导零与大小写不敏感；数字相同再按剩余字典序比较。

`ReaderCbzLoader` 用 `sortedWith { left, right -> ReaderCbzOrder.compare(...) }` 排序，不依赖 ZIP 原始顺序。

### 3. 一图一页

`ReaderHtmlPagination.kt`：

- `Token.Image`、`Block.Image` 增加 `pageBreakBefore/pageBreakAfter`。
- 解析 `data-qf-page-break` 并传给 `ReaderMeasuredBlock.Image`。
- 现有 `ReaderPaginator` 在 `pageBreakBefore && pageBreakAfter` 时走整页图分支：按内容区宽高做 `minOf` 缩放并居中，横竖图都不裁切、不拉伸。

### 4. 导入、封面与文件预览

`ReaderHubScreen.kt`：

- 本地导入 MIME 增加 `application/vnd.comicbook+zip`、`application/x-cbz`，保留 `text/*`、`application/epub+zip`、`application/octet-stream`。
- `openLocal` 对 `.cbz` 标记作者“本地漫画”，异步生成封面；封面完成时先确认书架条目仍存在，避免用户已删除后又被回写。
- 导入提示改为“TXT、EPUB、CBZ、HTML 与 Markdown”。

`ReaderCbzLoader.cover`：

- 只读压缩包里第一张图片，采样解码后最长边压到 480px，写 `cacheDir/reader_cbz_covers/<sha24(uri)>.jpg`。
- 封面失败不影响阅读，调用方按 null 处理。

`FileSecurityGuard.kt`：

- `ARCHIVE` 且扩展名 `.cbz` 时检查 ZIP 头 `PK`。

`FilePreviewScreen.kt`：

- 归档预览里只有 `.cbz` 显示“进入阅读器”，其他 ZIP/归档不显示。

### 5. 版本

`app/build.gradle.kts` 从 `94 / 2.4` 升到 `95 / 2.5`。

## 怎么验的

```bash
cd /home/user/Doubao/chats/38458298403296514/src
python3 tools/audit_reader_cbz.py
# 43/43 passed

export JAVA_HOME=/home/user/android-build/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
./gradlew :app:testDebugUnitTest --tests com.toolbox.allinone.reader.ReaderCbzOrderTest \
  --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL；TEST-com.toolbox.allinone.reader.ReaderCbzOrderTest.xml tests="4" failures="0" errors="0"

./gradlew :app:compileDebugKotlin --offline --no-daemon --console=plain \
  -Dorg.gradle.jvmargs="-Xmx1792m -XX:MaxMetaspaceSize=512m -XX:ReservedCodeCacheSize=128m -Dfile.encoding=UTF-8"
# BUILD SUCCESSFUL
```

产物：

| APK | 大小 | 版本 |
|---|---:|---|
| `app-arm64-v8a-debug.apk` | 约 200 MB | 95 / 2.5 |
| `app-universal-debug.apk` | 约 259 MB | 95 / 2.5 |
| `app-x86_64-debug.apk` | 约 207 MB | 95 / 2.5 |

## 没做什么 / 风险

- **未真机验收**：当前无 ADB 真机/模拟器。CBZ 实际导入、ZIP 解包、HTML 图片分页、封面加载、进度恢复都没有设备级验证。
- **没有真实 CBZ 样本的端到端运行**：已做自然排序 JVM 单测、43 项静态审计和编译；真实压缩包里的文件名编码、损坏包、加密包、超大包仍建议真机复测。
- **一图一页依赖现有分页器**：`data-qf-page-break` 已接到 `ReaderPaginator` 的 `singleImage` 分支，但未在真实屏幕尺寸上确认横竖图居中与页边距。
- **EXIF 旋转**：宽高来自 `inJustDecodeBounds` 的原始尺寸，未处理 EXIF 旋转；Coil 显示时可能自行处理方向，分页框比例可能不完美。
- **封面缓存键只含 URI**：原地替换同名 CBZ 后可能继续显示旧封面；当前没有按文件修改时间/大小失效。
- **CBZ 文本功能**：正文是 `\uFFFC` 占位符，`ReaderScreen` 仍会显示 TTS/搜索等入口，这些功能不会读出漫画正文。
- **格式范围**：只做本地 CBZ，不接在线漫画源、不接 WebDAV/云端、不做 PDF 漫画、不做压缩包内嵌套目录的章节切分。
- **未做全量 QA**：只跑与本轮直接相关的静态审计、CBZ 排序单测和 Kotlin 编译；未跑全量单元测试、lint、仪器测试。

## 下一步

- 有真机后先拿一个 20–50 页的 CBZ 做导入、翻页、退出重进、封面、损坏包五项冒烟。
- 再决定是否补“阅读器内页码/总页数”“CBZ 封面按文件指纹失效”“图片-only 模式隐藏 TTS/搜索”。
