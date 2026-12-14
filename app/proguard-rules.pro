# 清风工具箱 ProGuard / R8 规则

# PDFBox 可选 JPEG2000 解码器（com.gemalto.jp2），Android 上不存在该库，
# PDFBox 运行时仅在解析 JPX 图像时反射加载，Android 场景用不到。
-dontwarn com.gemalto.jp2.JP2Decoder
#
# 【安全】不再使用 `-keep class com.toolbox.allinone.** { *; }` 全量保留：
# 那会让 R8 混淆/裁剪完全失效。Manifest 中声明的组件（Activity/Receiver/Service）
# 由 AGP 自动生成 keep 规则，无需手工保留；此处只保留真正会被反射/JNI 命中的部分。

# ===== QuickJS-Android-Wrapper（从 MobMusic 提取的 JNI 桥）=====
# native 层通过 FindClass/GetMethodID 按原名回调 Java，混淆会导致 UnsatisfiedLinkError。
-keep class com.whl.quickjs.** { *; }
-dontwarn com.whl.quickjs.**

# ===== Room：实体/DAO 经 kapt 生成代码直接引用，仅保留反射入口 =====
-keep class * extends androidx.room.RoomDatabase { <init>(); }

# ===== 保留枚举（跨模块 valueOf/values 反射）=====
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ===== 保留 Parcelable =====
-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ===== 保留 Serializable =====
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# ===== 保留 R8 优化 =====
-allowaccessmodification
-repackageclasses

# ===== 可选/未引用库的告警屏蔽 =====
-dontwarn androidx.compose.**
-dontwarn androidx.camera.**
-dontwarn com.kyant.backdrop.**
-dontwarn com.google.zxing.**
-dontwarn com.google.accompanist.**
-dontwarn kotlinx.coroutines.**

# ===== FFmpegKit 可选依赖（smart-exception 未引入，仅用于美化异常信息）=====
-dontwarn com.arthenica.smartexception.**
