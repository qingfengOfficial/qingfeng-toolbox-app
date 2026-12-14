# reader-core 移植来源

- 上游：`https://github.com/dlgt7/legado`（Legado 社区 fork，官方 `gedoor/legado` 仓库已清空）
- 许可：GNU GPL-3.0，全文见 `LEGADO_GPL-3.0.txt`
- 移植范围：`io.legado.app.model.localBook.TextFile` 的 TXT 分章算法、`EpubFile` 的目录/元数据解析语义、
  `io.legado.app.utils.EncodingDetect` 的编码探测、`assets/defaultData/txtTocRule.json` 的 26 条内置目录规则。
- 改动：去掉 Room（`appDb`）、`AppConfig`、`BookHelp`、epublib 依赖，改为纯 JVM 可测实现；
  字符区间语义（`chapter.start` 含标题、`end` 为下一章起点）与上游保持一致。
