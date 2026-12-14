package com.toolbox.allinone.reader

/**
 * 阅读器硬件按键路由。
 *
 * Activity 的 `dispatchKeyEvent` 在 Compose 焦点体系之外，音量键不会自动进入
 * 阅读页；这里用一个进程级回调把按键转交给当前活跃的阅读界面。未注册或返回
 * false 时按键继续走系统音量逻辑，不影响其他页面。
 */
object ReaderHardwareKeys {
    @Volatile
    var handler: ((keyCode: Int) -> Boolean)? = null
}
