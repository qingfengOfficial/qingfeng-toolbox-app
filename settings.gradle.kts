pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // JitPack：jaudiotagger 的 Android fork（com.github.Adonai:jaudiotagger:2.3.15）
        // 官方 net.jthink:jaudiotagger:3.0.1 引用 java.awt.*，Android 上必崩（NoClassDefFoundError），故用 Android 专项 fork
        maven("https://jitpack.io")
    }
}
rootProject.name = "ToolboxApp"
include(":app", ":module-chart", ":feature-yunx", ":reader-core")
