package com.toolbox.allinone.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.toolbox.allinone.MainActivity

/**
 * R73：快捷设置磁贴（参考 ImageToolbox feature/quick-tiles 的 QuickTile 结构直移适配）。
 *
 * 上游 QuickTile 通过 TileServiceCompat.startActivityAndCollapse + PendingIntent 打开应用或指定页面；
 * 本工程不引入 androidx.core 的 TileServiceCompat 包装，按系统版本分别调用
 * startActivityAndCollapse(PendingIntent)（Android 14+）与旧版 Intent 重载。
 * 当前仅保留「打开主界面」磁贴；可在系统「编辑快捷设置」里拖入通知栏。
 */
abstract class QfRouteTileService(private val route: String?) : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            label = "清风工具箱"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        runCatching {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (route != null) {
                    putExtra("com.toolbox.allinone.widget.ROUTE", route)
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pending = PendingIntent.getActivity(
                    this,
                    (route ?: "main").hashCode(),
                    intent,
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                startActivityAndCollapse(pending)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        }
    }
}

class QfOpenAppTile : QfRouteTileService(null)
