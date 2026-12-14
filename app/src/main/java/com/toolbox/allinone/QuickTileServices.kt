package com.toolbox.allinone

import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * 快捷设置磁贴：不复制页面逻辑，只把用户带到现有路由。
 * 磁贴的 label/icon 由 Manifest 提供，点击后以 singleTop 方式打开 MainActivity。
 */
abstract class BaseQuickTileService : TileService() {
    protected abstract val route: String
    protected abstract val tileLabel: String
    protected abstract val tileIcon: Int

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.label = tileLabel
            tile.icon = Icon.createWithResource(this, tileIcon)
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_ROUTE, route)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pending = PendingIntent.getActivity(
                this,
                route.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}

class SearchQuickTileService : BaseQuickTileService() {
    override val route: String = "global_search"
    override val tileLabel: String = "工具搜索"
    override val tileIcon: Int = R.drawable.ic_widget_tools
}

class MemoQuickTileService : BaseQuickTileService() {
    override val route: String = "tool_memo"
    override val tileLabel: String = "新建备忘"
    override val tileIcon: Int = R.drawable.ic_widget_memo
}
