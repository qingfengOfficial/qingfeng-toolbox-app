package com.toolbox.allinone.lifetools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shuffle
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.toolbox.allinone.core.AppContainer
import com.toolbox.allinone.data.db.LifeToolRecordEntity
import com.toolbox.allinone.ui.theme.qfClickable
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random
import com.toolbox.allinone.ui.theme.QfSlider
import ui.feice.mochi.basic.MochiTextField


/**
 * 二期生活工具统一工作台：不再显示“锁定/只完成产品定义”，而是把目录中的工具全部落成可操作的小工具。
 * 每个工具使用本地状态与 LifeToolRepository 保存，不依赖网络。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LifeToolWorkspaceScreen(navController: NavController, toolId: String) {
    val tool = remember(toolId) { LifeToolCatalog.all.firstOrNull { it.id == toolId } }
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var inputA by remember(toolId) { mutableStateOf("") }
    var inputB by remember(toolId) { mutableStateOf("") }
    var inputC by remember(toolId) { mutableStateOf("") }
    var amount by remember(toolId) { mutableFloatStateOf(60f) }
    var result by remember(toolId) { mutableStateOf<String?>(null) }
    var saved by remember(toolId) { mutableStateOf(false) }
    var favorite by remember(toolId) { mutableStateOf(LifeToolActionKit.isFavorite(context, toolId)) }
    val lifeToolGateway = remember(context) { AppContainer.from(context).lifeTools }
    var records by remember(toolId) { mutableStateOf<List<LifeToolRecordEntity>>(emptyList()) }
    val recordTimeFormatter = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }

    LaunchedEffect(toolId) {
        records = runCatching { lifeToolGateway.byTool(toolId) }.getOrDefault(emptyList())
    }

    if (tool == null) {
        Scaffold(topBar = { TopAppBar(title = { Text("生活工具") }, navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } }) }) { padding ->
            Text("未找到这个生活工具", modifier = Modifier.padding(padding).padding(24.dp))
        }
        return
    }

    fun generate() {
        result = when (tool.id) {
            "life_restart" -> {
                val direction = inputA.ifBlank { "一个自己真正想尝试的方向" }
                val constraint = inputB.ifBlank { "保持目前最重要的生活底线" }
                val action = inputC.ifBlank { "从本周开始安排一个最小动作" }
                "人生分支 A\n方向：$direction\n底线：$constraint\n首个动作：$action\n\n这是一个情境模拟，不是对未来的预测。"
            }
            "self_dialogue" -> {
                val worry = inputA.ifBlank { "把此刻最困扰你的事情写下来" }
                "树洞记录\n\n我在担心：$worry\n\n把事实、感受、可控的一步分开写下：\n① 事实：目前已经发生的事情\n② 感受：我现在的主观体验\n③ 下一步：今天能做的一件小事"
            }
            "time_budget" -> {
                val task = inputA.ifBlank { "学习/阅读" }
                val minutes = amount.toInt()
                "时间预算\n$task：$minutes 分钟\n\n建议先记录实际用时，再和预算对比；不会自动替你安排时间。"
            }
            "life_cost" -> {
                val price = inputA.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                val hourly = inputB.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                val hours = if (hourly > 0) price / hourly else 0.0
                "现实成本\n价格：¥${String.format(Locale.US, "%.2f", price)}\n时薪：¥${String.format(Locale.US, "%.2f", hourly)}\n换算时间：${String.format(Locale.US, "%.1f", hours)} 小时\n\n仅用于结构化比较。"
            }
            "holiday_plan" -> {
                val goal = inputA.ifBlank { "休息 + 兴趣 + 一点必要任务" }
                "假期计划草案\n\n目标：$goal\n上午：恢复精力 + 轻量任务\n下午：主任务/外出\n晚上：娱乐 + 次日准备\n\n可以继续编辑后保存到备忘。"
            }
            "goal_breakdown", "score_goal" -> {
                val goal = inputA.ifBlank { "本阶段最重要的目标" }
                "目标拆解：$goal\n\n月：确定可衡量结果\n周：拆成 2～4 个可执行节点\n日：只保留今天真正要做的 1～3 件事\n\n下一步动作：${inputB.ifBlank { "写下第一步" }}"
            }
            "forgive_day", "stress_check" -> {
                val state = inputA.ifBlank { "今天的状态" }
                "状态记录\n\n当前：$state\n影响最大的事情：${inputB.ifBlank { "未填写" }}\n明天的重启点：${inputC.ifBlank { "先做好一件最小可控的事" }}\n\n这不是医疗诊断，只是一份日常自我记录。"
            }
            "inspiration" -> {
                val ideas = listOf("去一个没走过的地方散步", "读 20 页一直想读的书", "做一道新菜", "整理一个最小角落", "给未来自己写 5 句话", "找朋友玩一个简单桌游")
                "今日灵感：${ideas.random()}"
            }
            "text_oracle" -> {
                val lines = listOf("先完成最小的一步", "保留弹性，不必一次定死", "把复杂问题拆成两个简单问题", "给自己留一点试错空间", "今天适合收尾一个小事项")
                "娱乐启示：${lines.random()}\n\n仅供娱乐，不作为现实判断依据。"
            }
            "mood_color" -> {
                "今天的色彩记录：${listOf("天空蓝", "薄荷绿", "暖橙", "星紫", "雾灰").random()}\n备注：${inputA.ifBlank { "今天值得记住的一件事" }}"
            }
            "exam_mindset", "wrong_answer_review" -> {
                val subject = inputA.ifBlank { "今天的科目/错题主题" }
                "学习复盘\n\n主题：$subject\n卡点：${inputB.ifBlank { "未填写" }}\n下一轮：${inputC.ifBlank { "安排 20～30 分钟集中复习" }}"
            }
            "mood_copy" -> {
                "可编辑文案\n\n${inputA.ifBlank { "今天的心情" }}\n\n不是一定要马上解决一切，先把今天过好。"
            }
            "reply_library" -> {
                "回复草稿\n\n场景：${inputA.ifBlank { "普通聊天" }}\n核心内容：${inputB.ifBlank { "我看到你的消息了，等我整理好再认真回复。" }}"
            }
            "rental_eval" -> {
                val rent = inputA.toDoubleOrNull() ?: 0.0
                val commute = inputB.toDoubleOrNull() ?: 0.0
                "租房评估\n房租：¥${String.format(Locale.US, "%.0f", rent)} / 月\n通勤：${String.format(Locale.US, "%.0f", commute)} 分钟 / 天\n环境备注：${inputC.ifBlank { "未填写" }}\n\n建议把价格、时间、环境分别记录，再自行比较。"
            }
            "idle_items" -> "闲置记录\n物品：${inputA.ifBlank { "未填写" }}\n状态：${inputB.ifBlank { "待处理" }}\n计划：${inputC.ifBlank { "出售 / 捐赠 / 继续使用" }}"
            else -> "工具记录\n主题：${inputA.ifBlank { tool.title }}\n补充：${inputB.ifBlank { "填写你的下一步行动" }}\n备注：${inputC.ifBlank { "今天完成一个最小动作" }}"
        }
        saved = false
    }

    val labels = when (tool.id) {
        "life_cost" -> Triple("物品价格（元）", "你的时薪（元）", "备注")
        "rental_eval" -> Triple("月租（元）", "通勤分钟/天", "环境备注")
        "time_budget" -> Triple("活动名称", "备注", "执行计划")
        "inspiration", "text_oracle", "mood_color" -> Triple("输入备注", "补充", "目标")
        else -> Triple("主题/目标", "情况/约束", "下一步")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(tool.title) },
                navigationIcon = { IconButton(onClick = { navController.popBackStack() }) { Icon(Icons.Default.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { favorite = LifeToolActionKit.toggleFavorite(context, tool.id) }) {
                        Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, "收藏")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(tool.icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(tool.description, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text("本地运行 · 不需要登录", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
                        }
                    }
                }
            }
            if (tool.id != "inspiration" && tool.id != "text_oracle") {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MochiTextField(
                            value = inputA,
                            onValueChange = { inputA = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = labels.first,
                            singleLine = tool.id == "life_cost" || tool.id == "rental_eval",
                        )
                        MochiTextField(
                            value = inputB,
                            onValueChange = { inputB = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = labels.second,
                            singleLine = tool.id == "life_cost" || tool.id == "rental_eval",
                        )
                        MochiTextField(
                            value = inputC,
                            onValueChange = { inputC = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = labels.third,
                            singleLine = false,
                        )
                    }
                }
            } else if (tool.id == "mood_color") {
                item { MochiTextField(
                    value = inputA,
                    onValueChange = { inputA = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = "今天想记录什么",
                    singleLine = false,
                ) }
            }
            if (tool.id == "time_budget") {
                item {
                    Text("预算 ${amount.toInt()} 分钟", fontWeight = FontWeight.SemiBold)
                    QfSlider(value = amount, onValueChange = { amount = it }, valueRange = 5f..240f, steps = 46)
                }
            }
            item {
                Button(onClick = { generate() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(if (tool.id == "inspiration" || tool.id == "text_oracle") Icons.Default.Shuffle else Icons.Default.AutoGraph, null)
                    Spacer(Modifier.size(6.dp)); Text(if (tool.id == "inspiration" || tool.id == "text_oracle") "生成一次" else "生成工具结果")
                }
            }
            result?.let { value ->
                item {
                    Surface(shape = MaterialTheme.shapes.large, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("结果", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(value)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = {
                                    scope.launch {
                                        LifeToolActionKit.saveToMemo(context, tool.title, value)
                                        runCatching {
                                            lifeToolGateway.save(
                                                toolId = tool.id,
                                                title = tool.title,
                                                payload = value,
                                                reminderAt = null,
                                                lockedUntil = null,
                                                favorite = favorite,
                                                id = ""
                                            )
                                        }
                                        records = runCatching { lifeToolGateway.byTool(tool.id) }
                                            .getOrDefault(records)
                                        saved = true
                                    }
                                }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Save, null); Spacer(Modifier.size(4.dp)); Text("存备忘")
                                }
                                Button(onClick = { LifeToolActionKit.openCalendar(context, tool.title) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.size(4.dp)); Text("日历")
                                }
                                Button(onClick = { LifeToolActionKit.scheduleReminder(context, tool.title, null) }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.NotificationsActive, null); Spacer(Modifier.size(4.dp)); Text("提醒")
                                }
                            }
                        }
                    }
                }
            }
            if (saved) {
                item { Text("已保存到备忘，并写入本机记录", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold) }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("本机记录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${records.size} 条", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (records.isEmpty()) {
                item {
                    Text(
                        "还没有保存记录。生成结果后点“存备忘”，会在这里留下可回看的历史。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(records.take(8), key = { it.id }) { record ->
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth().qfClickable {
                            result = record.payload
                            saved = false
                        }
                    ) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(record.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.size(6.dp))
                                    Text(recordTimeFormatter.format(Date(record.createdAt)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    record.payload.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = {
                                scope.launch {
                                    runCatching { lifeToolGateway.delete(record.id) }
                                    records = runCatching { lifeToolGateway.byTool(tool.id) }.getOrDefault(records)
                                }
                            }) {
                                Icon(Icons.Default.Delete, "删除记录", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
