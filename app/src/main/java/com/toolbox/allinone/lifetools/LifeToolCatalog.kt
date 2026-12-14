package com.toolbox.allinone.lifetools

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.CorporateFare
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.TrackChanges
import androidx.compose.material.icons.filled.WorkHistory
import androidx.compose.ui.graphics.vector.ImageVector

enum class LifeToolCategory(val title: String) {
    HEALING("脑洞治愈工坊"),
    DECISION("生活决策模拟器"),
    GROWTH("成长复盘体系"),
    FUN("趣味轻娱乐"),
    GAOKAO("高考备考"),
    SOCIAL("社交辅助"),
    LIFE("生活痛点")
}

data class LifeToolDefinition(
    val id: String,
    val title: String,
    val description: String,
    val category: LifeToolCategory,
    val icon: ImageVector,
    val mvpRoute: String? = null
)

object LifeToolCatalog {
    val all = listOf(
        LifeToolDefinition("wish_capsule", "愿望胶囊", "把愿望与想说的话封存到未来某一天。", LifeToolCategory.HEALING, Icons.Default.FavoriteBorder, "life_wish_capsule"),
        LifeToolDefinition("life_restart", "人生重启模拟器", "用本地参数生成一段人生分支故事。", LifeToolCategory.HEALING, Icons.Default.History),
        LifeToolDefinition("self_dialogue", "自我对话树洞", "输入烦恼，得到本地模板化回应并归档。", LifeToolCategory.HEALING, Icons.Default.Psychology),
        LifeToolDefinition("time_budget", "时间开销可视化", "记录一天的时间分配并生成结构化统计。", LifeToolCategory.HEALING, Icons.Default.Schedule),
        LifeToolDefinition("decision_weight", "现实权衡决策器", "把收益、代价和内心倾向拆开比较。", LifeToolCategory.DECISION, Icons.Default.Assessment, "life_decision"),
        LifeToolDefinition("life_cost", "现实成本计算器", "把一件物品换算成工作时间与储蓄机会成本。", LifeToolCategory.DECISION, Icons.Default.WorkHistory),
        LifeToolDefinition("stress_check", "状态自检", "做非医疗性质的压力状态自检，记录变化趋势。", LifeToolCategory.DECISION, Icons.Default.Psychology),
        LifeToolDefinition("holiday_plan", "假期规划生成器", "根据学习、休息和娱乐目标快速生成计划草案。", LifeToolCategory.DECISION, Icons.Default.FlightTakeoff),
        LifeToolDefinition("weekly_review", "每周复盘模板", "用学生版或普通人版模板完成一周复盘。", LifeToolCategory.GROWTH, Icons.Default.EventNote, "life_weekly_review"),
        LifeToolDefinition("knowledge_base", "个人知识库", "收纳知识、灵感与经验，支持标签、收藏、编辑和本地搜索。", LifeToolCategory.GROWTH, Icons.Default.EventNote, "life_knowledge_base"),
        LifeToolDefinition("goal_breakdown", "目标拆解", "把大目标拆成月、周、日三级行动。", LifeToolCategory.GROWTH, Icons.Default.TrackChanges),
        LifeToolDefinition("forgive_day", "宽恕日记", "记录状态低谷与原因，并给第二天留一个重启点。", LifeToolCategory.GROWTH, Icons.Default.Create),
        LifeToolDefinition("growth_tree", "技能打卡成长树", "累计习惯打卡，形成可视化成长阶段。", LifeToolCategory.GROWTH, Icons.Default.AutoGraph, "life_growth_tree"),
        LifeToolDefinition("inspiration", "随机灵感生成器", "生成周末、晚饭、阅读和娱乐灵感。", LifeToolCategory.FUN, Icons.Default.Lightbulb),
        LifeToolDefinition("text_oracle", "文字占卜", "娱乐性质随机启示文案，不作为现实判断依据。", LifeToolCategory.FUN, Icons.Default.Celebration),
        LifeToolDefinition("mood_color", "情绪色彩日记", "用颜色记录当天状态，逐月形成热力图。", LifeToolCategory.FUN, Icons.Default.Psychology),
        LifeToolDefinition("life_timeline", "人生大事时间轴", "把重要节点整理成可分享的时间轴。", LifeToolCategory.FUN, Icons.Default.Timeline, "life_timeline"),
        LifeToolDefinition("exam_mindset", "模拟考场心态", "模拟考试前后的状态记录与提醒。", LifeToolCategory.GAOKAO, Icons.Default.Assessment),
        LifeToolDefinition("wrong_answer_review", "错题周期复盘", "建立错题复习节奏并写入时间底座。", LifeToolCategory.GAOKAO, Icons.Default.History),
        LifeToolDefinition("score_goal", "分数目标拆解", "把总分目标转换成各科与周计划。", LifeToolCategory.GAOKAO, Icons.Default.TrackChanges),
        LifeToolDefinition("mood_copy", "文案情绪适配", "按心情生成可直接编辑的社交文案。", LifeToolCategory.SOCIAL, Icons.Default.Create),
        LifeToolDefinition("reply_library", "聊天回复预案库", "保存常见场景的回复草稿，随时检索。", LifeToolCategory.SOCIAL, Icons.Default.EventNote),
        LifeToolDefinition("rental_eval", "租房生活评估", "把房租、通勤、噪音和环境整理成比较表。", LifeToolCategory.LIFE, Icons.Default.CorporateFare),
        LifeToolDefinition("idle_items", "闲置物品记录", "管理闲置物品和出售提醒。", LifeToolCategory.LIFE, Icons.Default.Map)
    )

    val mvp = all.filter { it.mvpRoute != null }
}
