#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""APK 运行时必需类自检（R123 起）。

背景：R122 的 debug 包因为一条 `exclude(module = "kotlinx-coroutines-core-jvm")`
把整个 coroutines 核心包从运行时依赖里排掉，APK 能编译、能安装，但点图标就在
`androidx.startup.InitializationProvider`（WorkManager/Room 初始化）抛
`NoClassDefFoundError: kotlinx.coroutines.flow.StateFlowKt` 闪退。

所以交付前跑一遍本脚本：直接读 APK 里的 dex 的 class_defs，确认关键类**真的被定义**，
而不是只出现在字符串表里（`strings` 检查会漏判，因为引用也会留下描述符字符串）。

用法：
    python3 tools/check_dex_runtime_classes.py app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
"""
import struct
import sys
import zipfile

# 启动链 + 三方库初始化必须存在的类（按 R123 闪退现场固化）
REQUIRED = [
    "Lkotlinx/coroutines/CoroutineScope;",
    "Lkotlinx/coroutines/flow/StateFlowKt;",
    "Lkotlinx/coroutines/flow/FlowKt;",
    "Lkotlinx/coroutines/android/HandlerContext;",
    "Landroidx/work/impl/WorkDatabase_Impl;",
    "Landroidx/room/RoomDatabase;",
    "Landroidx/startup/InitializationProvider;",
    "Lcom/toolbox/allinone/ToolboxApp;",
    "Lcom/toolbox/allinone/MainActivity;",
    "Lcom/toolbox/allinone/ui/QfTypedRoute;",
    "Lcom/toolbox/allinone/ui/QfTypedRoute$Companion;",
    "Lcom/toolbox/allinone/core/storage/SafePrefsKt;",
    "Lcom/toolbox/allinone/core/log/CrashExport;",
    "Lcom/toolbox/allinone/core/log/LogGuard;",
    "Lcom/toolbox/allinone/core/log/CrashReportStore;",
]


def dex_class_names(data: bytearray):
    """解析 dex 的 string_ids，反查 class_defs 里的类描述符（只取定义，不取引用）。"""
    string_ids_size, string_ids_off = struct.unpack_from("<II", data, 0x38)
    type_ids_size, type_ids_off = struct.unpack_from("<II", data, 0x40)
    class_defs_size, class_defs_off = struct.unpack_from("<II", data, 0x60)
    if class_defs_size == 0:
        return set()

    def string_at(idx):
        off = struct.unpack_from("<I", data, string_ids_off + idx * 4)[0]
        # uleb128 长度前缀
        pos, shift = off, 0
        while True:
            b = data[pos]
            pos += 1
            shift += 7
            if b < 0x80:
                break
        end = data.index(b"\x00", pos)
        return bytes(data[pos:end]).decode("utf-8", "replace")

    names = set()
    for i in range(class_defs_size):
        type_idx = struct.unpack_from("<I", data, class_defs_off + i * 32)[0]
        if type_idx >= type_ids_size:
            continue
        string_idx = struct.unpack_from("<I", data, type_ids_off + type_idx * 4)[0]
        names.add(string_at(string_idx))
    return names


def main(apk_path):
    found = set()
    with zipfile.ZipFile(apk_path) as z:
        for name in z.namelist():
            if name.startswith("classes") and name.endswith(".dex"):
                found |= dex_class_names(bytearray(z.read(name)))
    missing = [c for c in REQUIRED if c not in found]
    total = len([n for n in found if n.startswith("Lkotlinx/coroutines/")])
    print(f"dex 定义的 kotlinx/coroutines 类数：{total}")
    if missing:
        print("缺失关键类（运行时会 NoClassDefFoundError）：")
        for m in missing:
            print("  -", m)
        return 1
    print("全部关键类已定义，OK")
    return 0


if __name__ == "__main__":
    if len(sys.argv) != 2:
        print(__doc__)
        sys.exit(2)
    sys.exit(main(sys.argv[1]))
