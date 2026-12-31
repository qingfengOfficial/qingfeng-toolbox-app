package com.toolbox.allinone.life

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** R78：参考版 生活功能的统一调度入口，路由 life_voyage/{toolId}。 */
@Composable
fun LifeVoyageScreen(toolId: String?, onBack: () -> Unit) {
    when (toolId) {
        "period" -> PeriodScreen(onBack)
        "bmi" -> BmiScreen(onBack)
        "woodfish" -> WoodfishScreen(onBack)
        "lifegrid" -> LifeGridScreen(onBack)
        "almanac" -> AlmanacScreen(onBack)
        "perpetual" -> PerpetualCalendarScreen(onBack)
        "kinship" -> KinshipScreen(onBack)
        "danmaku" -> DanmakuScreen(onBack)
        "scoreboard" -> ScoreboardScreen(onBack)
        "subscription" -> SubscriptionScreen(onBack)
        "stopwatch" -> StopwatchScreen(onBack)
        "recipe" -> RecipeScreen(onBack)
        "extras" -> LifeExtrasScreen(onBack)
        "daily_brief" -> DailyBriefScreen(onBack)
        "today_in_history" -> HistoryTodayScreen(onBack)
        "hotboard" -> HotBoardScreen(onBack)
        "gold_price" -> GoldPriceScreen(onBack)
        "oil_price" -> OilPriceScreen(onBack)
        "railway" -> RailwayScreen(onBack)
        else -> LifePage("生活工具", "R78 · 生活工具", onBack) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    LifeCard {
                        Text("未找到生活工具：$toolId", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                        Text("可用入口：经期助手 / BMI 计算 / 电子木鱼 / 人生小格 / 今日黄历 / 万年历 / 亲戚称谓 / 手持弹幕 / 计分板 / 订阅管理 / 秒表 / 菜谱大全 / 生活百宝箱 / 每日简报 / 历史上的今天 / 今日热榜 / 金价行情 / 今日油价 / 铁路余票", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}