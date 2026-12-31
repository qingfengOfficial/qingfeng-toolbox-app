清风工具箱离线词典数据（R75）
来源与许可：
- ECDICT (skywind3000/ECDICT, MIT)：英汉词条 38,243 条（考试标签/牛津/柯林斯/高频词筛选，翻译最长 500 字）
- chinese-xinhua (pwxcoo/chinese-xinhua, MIT)：汉字 16,142 条去重后 14,810 条、成语 30,895 条、歇后语 14,032 条去重后 14,031 条
- chinese-dictionary (DoubleLabyrinth/chinese-dictionary, MIT)：word.json 词条去重整理 304,228 条（含“苹果/电脑/手机/音乐”等现代常用词与古汉语词），另提供 3500 常用字笔顺包
表与规模（offline_dict.db，VACUUM 后约 54.1MB，gzip 后约 26.7MB）：
- en       38,243   英汉（word / phonetic / translation / definition / tag / exchange）
- hanzi    14,810   汉字（word / pinyin / radicals / strokes / explanation / more）
- ci       304,228  词语（word 主键 / pinyin / explanation）
- idiom    30,895   成语（word 主键 / pinyin / explanation / example / derivation）
- xiehouyu 14,031   歇后语（riddle / answer）
本文件由上游原始数据整理为 SQLite 数据库并 gzip 压缩，首次打开词典工具时解压到应用私有目录（filesDir/dict/offline_dict.db），
版本标记 filesDir/dict/version = r75-2；升级后首次打开会自动重新解压。
查询优化：词语/成语/非单字汉字走主键 BINARY 排序范围扫描（q <= word < q+U+FFFF）实现前缀匹配，避免 LIKE 全表扫描；
英汉与歇后语保留 LIKE（en 38k / xiehouyu 14k，量级较小）。