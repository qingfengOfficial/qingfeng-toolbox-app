package com.toolbox.allinone.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.action.clickable
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.LocalSize
import com.toolbox.allinone.MainActivity

/**
 * Responsive Glance pilot. This is deliberately separate from the existing RemoteViews widgets:
 * it validates size-aware Compose-style widget layouts without replacing production providers.
 */
object QfGlancePilotWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(110.dp, 100.dp),
            DpSize(180.dp, 110.dp),
            DpSize(260.dp, 160.dp),
        ),
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            QfGlancePilotContent()
        }
    }
}

class QfGlancePilotReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QfGlancePilotWidget
}

@Composable
private fun QfGlancePilotContent() {
    val size = LocalSize.current
    val darkNavy = Color(0xFF17263D)
    val lightText = Color(0xFFF3F7FF)
    val secondaryText = Color(0xFFC2D0E5)
    val wide = size.width >= 180.dp
    val tall = size.height >= 140.dp

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(darkNavy))
            .cornerRadius(22.dp)
            .clickable(actionStartActivity<MainActivity>())
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "清风工具箱",
                style = TextStyle(color = ColorProvider(lightText), fontSize = 13.sp, fontWeight = FontWeight.Bold),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "Glance 试点",
                style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp),
            )
        }
        Spacer(modifier = GlanceModifier.height(8.dp))
        Text(
            text = if (wide) "响应式桌面小组件" else "快捷入口",
            style = TextStyle(color = ColorProvider(lightText), fontSize = if (wide) 16.sp else 14.sp, fontWeight = FontWeight.Bold),
        )
        if (wide) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Text(
                text = if (tall) "根据组件尺寸自动显示更多信息" else "宽度自适配 · 点击打开应用",
                style = TextStyle(color = ColorProvider(secondaryText), fontSize = 11.sp),
            )
        }
        if (tall) {
            Spacer(modifier = GlanceModifier.height(8.dp))
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("小尺寸", style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp))
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text("中尺寸", style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp))
                Spacer(modifier = GlanceModifier.defaultWeight())
                Text("宽屏", style = TextStyle(color = ColorProvider(secondaryText), fontSize = 10.sp))
            }
        }
    }
}
