package com.toolbox.allinone.life

import android.media.ToneGenerator
import android.media.AudioManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.toolbox.allinone.ui.theme.QfButton as Button
import androidx.compose.material3.MaterialTheme
import com.toolbox.allinone.ui.theme.QfOutlinedButton as OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.util.Locale
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiTextField


private val extraTabs = listOf("油费油耗", "随机文案", "闲鱼黑话", "周公解梦", "模拟来电", "防晕车")

private val randomCopies = listOf(
    "生活不是等待暴风雨过去，而是学会在雨中跳舞。",
    "慢慢来，比较快。",
    "把今天过好，就是给明天最好的礼物。",
    "不必追赶日落，你可以等星辰升起。",
    "允许一切发生，然后专注于能改变的部分。",
    "山高路远，看世界，也找自己。",
    "你走的每一步，都算数。",
    "有些路很远，走下去会很累，可是不走，会后悔。",
    "保持热爱，奔赴山海。",
    "真正的强大，是允许自己偶尔脆弱。",
    "与其焦虑未来，不如把眼前的小事做好。",
    "认真吃饭，好好睡觉，是成年人最顶级的自律。",
    "情绪来了先接住，再慢慢放下。",
    "不被定义，不受限制，做自己的光。",
    "此刻的平凡，是未来回望时的闪闪发光。",
    "别慌，月亮也正在大海某处迷茫。",
    "愿你有前进一寸的勇气，亦有后退一尺的从容。",
    "生活明朗，万物可爱，人间值得，未来可期。",
    "凡事发生，皆有利于我。",
    "把复杂的事做简单，把简单的事做认真。",
    "不要因为走得太远，而忘记为什么出发。",
    "心若向阳，无畏悲伤。",
    "今天的努力，是幸运的伏笔。",
    "世界很大，先照顾好自己的一亩三分地。",
    "温柔半两，从容一生。",
    "答案在风里，路在脚下。",
    "与其抱怨黑暗，不如点亮一支蜡烛。",
    "少想一点，多做一点，日子就顺了。",
    "不必事事完美，及格也很了不起。",
    "愿所有的遗憾，都是未来惊喜的铺垫。",
)

private val xianyuSlang = listOf(
    "大刀" to "砍价幅度很大，如“可大刀”表示愿意大幅议价。",
    "小刀" to "小幅砍价。",
    "指甲刀" to "象征性地便宜一点点。",
    "不刀 / 刀勿扰" to "价格不接受议价。",
    "包邮" to "卖家承担运费。",
    "面交" to "同城线下当面交易。",
    "秒拍" to "希望买家立即下单。",
    "鸽子" to "拍下或约好后不履约、失联的买家/卖家。",
    "到手刀" to "收货后再以瑕疵等理由要求退部分款。",
    "验货宝" to "平台提供的先验货再确认收货服务。",
    "箱说全" to "原包装盒、说明书等配件齐全。",
    "仅拆封" to "拆过外包装但基本未使用。",
    "伊拉克成色" to "外观磨损非常严重、成色差。",
    "传家宝" to "调侃价格虚高、卖不出去的旧物。",
    "白菜价" to "形容价格很便宜。",
    "捡漏" to "以明显低于市场价买到好东西。",
    "翻车" to "买到有暗病或与描述不符的商品。",
    "矿卡" to "曾用于加密货币挖矿的显卡，寿命风险较高。",
    "暗病" to "外观不易发现的隐藏故障。",
    "无修" to "未经拆修。",
    "官换机" to "官方售后更换后流出的机器。",
    "有锁 / 无锁" to "指手机是否有运营商网络锁。",
    "卡贴机" to "有锁机配合卡贴使用。",
    "扩容机" to "通过更换存储芯片扩大容量的机器。",
    "妖机" to "经过非官方改装、序列号或硬件异常的机器。",
    "接刀" to "接受买家砍价。",
    "走闲鱼" to "通过闲鱼平台担保交易，不走私下转账。",
)

private val dreamDictionary = listOf(
    "蛇" to "传统解梦多与变化、压力或潜在机遇有关，也可能反映对某人的戒备。",
    "水" to "常被解读为情绪与财运的象征；清水多指顺畅，浑水多指烦扰。",
    "火" to "可能对应情绪激动、压力释放或事情进展迅速。",
    "掉牙" to "民间常解读为对容貌、表达或失去的担忧，也常与成长变化相关。",
    "飞" to "多与渴望自由、突破现状或掌控感增强有关。",
    "坠落" to "常反映失控感、不安全感或近期压力。",
    "考试" to "常与现实中的评价焦虑、准备不足或自我要求高有关。",
    "迷路" to "可能代表对方向、选择的犹豫，或现实目标不够清晰。",
    "被追" to "常与逃避压力、回避冲突有关。",
    "死亡" to "传统解梦多视为结束与新生，象征阶段转换而非字面含义。",
    "结婚" to "可能象征承诺、合作或身份角色的变化。",
    "怀孕" to "常被解读为新计划、新想法正在孕育。",
    "下雨" to "多与情绪宣泄、环境变化或压力释放有关。",
    "洪水" to "可能反映被情绪或事务淹没的失控感。",
    "猫" to "常与独立、敏感或人际中的微妙感受有关。",
    "狗" to "多象征忠诚、陪伴与安全感，也可能提醒留意人际信任。",
    "鱼" to "传统上常与富足、机会和潜意识中的想法有关。",
    "龙" to "多象征抱负、力量或对成功的期待。",
    "桥" to "常代表过渡、选择与连接两个阶段的通道。",
    "房子" to "常被看作自我状态与安全感的投射，不同房间可对应不同心理面向。",
    "找不到东西" to "常反映注意力分散、焦虑或对遗漏的担心。",
    "迟到" to "多与时间压力、害怕错过机会有关。",
    "前任" to "可能代表未处理完的情绪或对过去经验的回望。",
    "名人" to "常与理想自我、崇拜特质或对认可的渴望有关。",
    "光" to "多象征希望、清晰感与认知上的顿悟。",
    "黑夜" to "可能对应迷茫、未知或需要独处的阶段。",
)

@Composable
fun LifeExtrasScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf(extraTabs.first()) }
    LifePage("生活百宝箱", "油费油耗、文案、黑话、解梦与防晕车", onBack) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    extraTabs.forEach { t -> LifeChip(t, selected = tab == t, onClick = { tab = t }) }
                }
            }
            item {
                when (tab) {
                    "油费油耗" -> FuelCostCard()
                    "随机文案" -> RandomCopyCard()
                    "闲鱼黑话" -> DictionaryCard("闲鱼黑话词典", "交易暗语仅供沟通参考，请通过平台担保交易。", xianyuSlang)
                    "周公解梦" -> DictionaryCard("周公解梦（传统文化）", "内容为民间传统说法整理，仅供文化娱乐，不构成科学解释。", dreamDictionary)
                    "模拟来电" -> FakeCallCard()
                    else -> MotionSicknessCard()
                }
            }
        }
    }
}

@Composable
private fun FuelCostCard() {
    var distance by remember { mutableStateOf("100") }
    var consumption by remember { mutableStateOf("7.5") }
    var price by remember { mutableStateOf("7.8") }
    var liters by remember { mutableStateOf("30") }
    val d = distance.toDoubleOrNull() ?: 0.0
    val c = consumption.toDoubleOrNull() ?: 0.0
    val p = price.toDoubleOrNull() ?: 0.0
    val l = liters.toDoubleOrNull() ?: 0.0
    val totalLiters = d / 100.0 * c
    val cost = totalLiters * p
    val actualConsumption = if (d > 0) l / d * 100.0 else 0.0
    val perKm = if (d > 0) cost / d else 0.0

    LifeCard {
        Text("油费估算", fontWeight = FontWeight.SemiBold)
        MochiTextField(
            value = distance,
            onValueChange = { distance = it.filter { ch -> ch.isDigit() || ch == '.' } },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "行驶里程（公里）",
            singleLine = true,
        )
        LifeRow {
            MochiTextField(
                value = consumption,
                onValueChange = { consumption = it.filter { ch -> ch.isDigit() || ch == '.' } },
                modifier = Modifier.weight(1f),
                placeholder = "油耗 L/100km",
                singleLine = true,
            )
            MochiTextField(
                value = price,
                onValueChange = { price = it.filter { ch -> ch.isDigit() || ch == '.' } },
                modifier = Modifier.weight(1f),
                placeholder = "油价 元/L",
                singleLine = true,
            )
        }
        Text("预计耗油 ${String.format(Locale.CHINA, "%.2f", totalLiters)} L · 油费 ¥${String.format(Locale.CHINA, "%.2f", cost)} · 每公里 ¥${String.format(Locale.CHINA, "%.2f", perKm)}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("百公里油耗反算", fontWeight = FontWeight.SemiBold)
        MochiTextField(
            value = liters,
            onValueChange = { liters = it.filter { ch -> ch.isDigit() || ch == '.' } },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "加油量（升）",
            singleLine = true,
        )
        Text("实际百公里油耗 ${String.format(Locale.CHINA, "%.2f", actualConsumption)} L", fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun RandomCopyCard() {
    val clipboard = LocalClipboardManager.current
    var index by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    LifeCard {
        Text(randomCopies[index], style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        LifeRow {
            Button(onClick = {
                var next = index
                while (randomCopies.size > 1 && next == index) next = (0 until randomCopies.size).random()
                index = next; copied = false
            }, modifier = Modifier.weight(1f)) { Text("换一条") }
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString(randomCopies[index]))
                copied = true
            }, modifier = Modifier.weight(1f)) { Text(if (copied) "已复制" else "复制文案") }
        }
        Text("共 ${randomCopies.size} 条内置文案，完全离线随机抽取。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DictionaryCard(title: String, note: String, entries: List<Pair<String, String>>) {
    var query by remember { mutableStateOf("") }
    val filtered = entries.filter { query.isBlank() || it.first.contains(query.trim()) || it.second.contains(query.trim()) }
    LifeCard {
        Text(title, fontWeight = FontWeight.SemiBold)
        Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MochiTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "搜索词条",
            singleLine = true,
        )
        filtered.forEach { (term, meaning) ->
            Text(term, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(meaning, style = MaterialTheme.typography.bodySmall)
        }
        if (filtered.isEmpty()) Text("没有找到相关词条。", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun FakeCallCard() {
    val context = LocalContext.current
    val prefs = remember { lifePrefs(context) }
    var caller by remember { mutableStateOf(prefs.getString("fakecall_name", "妈妈") ?: "妈妈") }
    var delaySec by remember { mutableIntStateOf(3) }
    var countdown by remember { mutableIntStateOf(-1) }
    var incoming by remember { mutableStateOf(false) }
    var answered by remember { mutableStateOf(false) }
    var callSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(countdown) {
        if (countdown > 0) {
            delay(1000)
            if (countdown == 1) {
                countdown = -1
                incoming = true
                prefs.edit().putString("fakecall_name", caller).apply()
            } else countdown -= 1
        }
    }
    LaunchedEffect(answered, incoming) {
        if (incoming && answered) {
            callSec = 0
            while (incoming && answered) {
                delay(1000); callSec += 1
            }
        }
    }
    LaunchedEffect(incoming) {
        if (incoming && !answered) {
            val tone = runCatching { ToneGenerator(AudioManager.STREAM_RING, 85) }.getOrNull()
            var n = 0
            while (incoming && !answered && n < 30) {
                runCatching { tone?.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700) }
                delay(1300); n += 1
            }
            runCatching { tone?.release() }
        }
    }
    DisposableEffect(Unit) { onDispose { incoming = false; answered = false } }

    LifeCard {
        Text("模拟来电", fontWeight = FontWeight.SemiBold)
        MochiTextField(
            value = caller,
            onValueChange = { caller = it.take(20) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "来电人姓名",
            singleLine = true,
        )
        LifeRow {
            Text("延迟", style = MaterialTheme.typography.bodySmall)
            listOf(3, 5, 10, 30).forEach { s -> LifeChip("${s}秒", selected = delaySec == s, onClick = { delaySec = s }) }
        }
        Button(onClick = {
            if (caller.isNotBlank() && countdown <= 0 && !incoming) {
                countdown = delaySec
                answered = false
            }
        }, enabled = countdown <= 0 && !incoming, modifier = Modifier.fillMaxWidth()) {
            Text(if (countdown > 0) "将在 $countdown 秒后响铃…" else "安排模拟来电")
        }
        Text("用来演示或礼貌脱身：到点后本应用内会全屏显示来电界面并播放提示音，不会真的拨打电话。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (countdown > 0) {
        Text("模拟来电倒计时：$countdown 秒", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
    }
    if (incoming) {
        Dialog(onDismissRequest = { }) {
            Surface(shape = RoundedCornerShape(24.dp), color = Color(0xFF111827)) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(if (answered) "通话中" else "来电", color = Color(0xFF9CA3AF), fontSize = 16.sp)
                    Box(
                        modifier = Modifier.fillMaxWidth().height(84.dp).background(Color(0xFF374151), RoundedCornerShape(18.dp)),
                        contentAlignment = Alignment.Center,
                    ) { Text(caller.ifBlank { "未知号码" }, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold) }
                    if (answered) {
                        Text("%02d:%02d".format(callSec / 60, callSec % 60), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Medium)
                        Button(onClick = { incoming = false; answered = false }, modifier = Modifier.fillMaxWidth()) { Text("挂断") }
                    } else {
                        LifeRow {
                            OutlinedButton(onClick = { incoming = false; answered = false }, modifier = Modifier.weight(1f)) { Text("挂断") }
                            Button(onClick = { answered = true; callSec = 0 }, modifier = Modifier.weight(1f)) { Text("接听") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MotionSicknessCard() {
    val transition = rememberInfiniteTransition(label = "sickness")
    val focus by transition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Reverse),
        label = "focus",
    )
    val tips = listOf(
        "尽量坐前排，视线看向远处稳定的地平线，不要低头看手机或书。",
        "保持车内通风，空调温度不要太热，避免浓烈气味。",
        "出发前不要空腹，也不要吃得过饱或饮酒。",
        "可尝试按压内关穴（手腕横纹上约三横指、两筋之间），以酸胀感为宜。",
        "闭眼时更容易晕车的人可尝试看向前方固定点并做缓慢深呼吸。",
        "若症状明显（持续呕吐、头晕、胸闷），请靠边停车休息并就医；驾车者不要服用致困晕车药。",
    )
    LifeCard {
        Text("跟焦小点：视线轻轻追随它，做缓慢均匀的呼吸", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
            val x = size.width * focus
            val y = size.height / 2f
            drawLine(Color(0xFF37474F), start = androidx.compose.ui.geometry.Offset(0f, y), end = androidx.compose.ui.geometry.Offset(size.width, y), strokeWidth = 2f)
            drawCircle(Color(0xFF26A69A), radius = 14f, center = androidx.compose.ui.geometry.Offset(x, y))
            drawCircle(Color.White, radius = 5f, center = androidx.compose.ui.geometry.Offset(x, y))
        }
        Text("防晕车小贴士", fontWeight = FontWeight.SemiBold)
        tips.forEachIndexed { i, tip -> Text("${i + 1}. $tip", style = MaterialTheme.typography.bodyMedium) }
        Text("以上为日常经验整理，不替代医生建议。", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}