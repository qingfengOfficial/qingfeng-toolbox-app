package com.toolbox.allinone.ui.screens
import com.toolbox.allinone.ui.LocalQfBottomChromeVisible
import com.toolbox.allinone.ui.rememberQfBackAction

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.toolbox.allinone.ui.screens.calculator.CalculatorAction
import com.toolbox.allinone.ui.screens.calculator.CalculatorState
import com.toolbox.allinone.ui.screens.calculator.CalculatorViewModel
import com.toolbox.allinone.ui.screens.calculator.StatisticsCard
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.QfCompletionCard
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfSpacing
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.qfClickable
import java.text.DecimalFormat
import ui.feice.mochi.list.MochiListCard


private val SCIENTIFIC_FUNCTIONS = listOf(
    "sin" to "sin", "cos" to "cos", "tan" to "tan",
    "asin" to "asin", "acos" to "acos", "atan" to "atan",
    "sinh" to "sinh", "cosh" to "cosh", "tanh" to "tanh",
    "√" to "sqrt", "∛" to "cbrt", "x²" to "square",
    "x³" to "cube", "xʸ" to "pow", "1/x" to "inv", "x!" to "fact",
    "log" to "log", "ln" to "ln", "abs" to "abs",
    "exp" to "exp", "floor" to "floor", "ceil" to "ceil",
    "round" to "round"
)

/**
 * 独立计算器界面。
 * 不再嵌套 Material3 Scaffold，减少与主壳层之间的布局/动画组合，保证进入页面立即有可测量的内容区域。
 */
@Composable
fun CalculatorScreen(
    navController: NavController,
    viewModel: CalculatorViewModel = viewModel()
) {
    val context = LocalContext.current
    val qfBack = rememberQfBackAction(navController)
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    val state = viewModel.state
    val preview = remember(state.expression, state.degrees, state.lastResult) { viewModel.preview() }
    val keys = listOf(
        "C", "(", ")", "⌫",
        "%", "±", "÷", "×",
        "7", "8", "9", "-",
        "4", "5", "6", "+",
        "1", "2", "3", "=",
        "0", "00", ".", "π"
    )

    fun copyText(label: String, value: String) {
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "已复制结果", Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp).padding(bottom = if (LocalQfBottomChromeVisible.current) 84.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(QfSpacing.sm),
            contentPadding = PaddingValues(bottom = 4.dp)
        ) {
            item {
                FeatureHero(
                    title = "快速计算",
                    subtitle = "普通与科学计算、记忆运算、自动保存历史，结果一键复制。",
                    icon = Icons.Default.Calculate,
                    eyebrow = "效率工具",
                    trailing = {
                        IconButton(onClick = qfBack) {
                            Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                        }
                    }
                )
            }
            item {
                QfQuickActionRail(
                    actions = listOf(
                        QfQuickAction("科学模式", Icons.Default.Functions) { viewModel.onAction(CalculatorAction.ToggleScientific) },
                        QfQuickAction(if (state.degrees) "切换 RAD" else "切换 DEG", Icons.Default.Tune) { viewModel.onAction(CalculatorAction.ToggleAngleMode) },
                        QfQuickAction("清空", Icons.Default.DeleteSweep) { viewModel.onAction(CalculatorAction.Clear) }
                    ),
                    title = "计算工作流"
                )
            }
            item {
                DisplayPanel(
                    state = state,
                    preview = preview,
                    onCopy = { copyText("计算结果", state.display) }
                )
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "记忆",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        "M+" to CalculatorAction.MemoryAdd,
                        "M-" to CalculatorAction.MemorySubtract,
                        "MR" to CalculatorAction.MemoryRecall,
                        "MC" to CalculatorAction.MemoryClear
                    ).forEach { (label, action) ->
                        FilledTonalButton(
                            onClick = { viewModel.onAction(action) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) { Text(label) }
                    }
                    if (state.memory != null) {
                        Text(
                            "= ${formatMemoryValue(state.memory)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
            item {
                QfMetricGrid(
                    listOf(
                        QfMetricItem("计算历史", "${state.history.size}", Icons.Default.History, "自动保存，最多 20 条"),
                        QfMetricItem("角度模式", if (state.degrees) "DEG" else "RAD", Icons.Default.Straighten, "三角函数输入"),
                        QfMetricItem("科学函数", "${SCIENTIFIC_FUNCTIONS.size}", Icons.Default.Functions, "三角 · 对数 · 阶乘 · 幂"),
                        QfMetricItem("记忆值", state.memory?.let { formatMemoryValue(it) } ?: "未设置", Icons.Default.Calculate, "M+ / M- / MR / MC")
                    )
                )
            }
            if (state.scientific) {
                item {
                    QfSectionHeader("科学函数", "三角函数使用 ${if (state.degrees) "角度 DEG" else "弧度 RAD"} 制")
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SCIENTIFIC_FUNCTIONS.chunked(8).forEach { rowFunctions ->
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowFunctions.forEach { (label, fn) ->
                                    FilledTonalButton(
                                        onClick = { viewModel.onAction(CalculatorAction.Function(fn)) },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) { Text(label) }
                                }
                            }
                        }
                    }
                }
                item {
                    QfSectionHeader("常量", "一键插入常用数学常量")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("π" to Math.PI.toString(), "e" to Math.E.toString(), "φ" to "1.6180339887", "g" to "9.80665").forEach { (label, value) ->
                            FilledTonalButton(onClick = { viewModel.onAction(CalculatorAction.InsertText(value)) }) { Text(label) }
                        }
                    }
                }
            }
            item {
                StatisticsCard()
            }
            if (state.history.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QfSectionHeader(
                            title = "最近计算",
                            subtitle = "自动保存，点击结果继续计算",
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.onAction(CalculatorAction.ClearHistory) }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "清空历史")
                        }
                    }
                }
                itemsIndexed(
                    state.history,
                    key = { index, item -> "${item.expression}=${item.result}#$index" }
                ) { _, item ->
                    MochiListCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .qfClickable { viewModel.onAction(CalculatorAction.UseHistory(item)) }
                                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    item.expression,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "= ${item.result}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { copyText("计算结果", item.result) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "复制结果", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
            item {
                QfCompletionCard(
                    title = if (state.lastResult != null) "计算完成" else "准备就绪",
                    message = if (state.lastResult != null) {
                        "结果已自动保存到历史记录，可复制、存入记忆，或点击历史结果继续计算。"
                    } else {
                        "输入表达式后按等号计算；科学模式支持三角函数、对数、阶乘和幂运算。"
                    }
                )
            }
        }

        // 数字键盘：独立于滚动区，固定高度不挤压，避免数字重叠
        CalculatorKeypad(
            keys = keys,
            onKey = { dispatchKey(viewModel, it) }
        )
    }
}

@Composable
private fun CalculatorKeypad(
    keys: List<String>,
    onKey: (String) -> Unit,
) {
    // 6 行 × 4 列，每行用 Row + weight，高度按比例自适应
    val rows = keys.chunked(4)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        rows.forEach { rowKeys ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowKeys.forEach { key ->
                    CalculatorButton(
                        label = key,
                        modifier = Modifier.weight(1f).aspectRatio(1.25f),
                        tone = when {
                            key == "=" -> CalculatorButtonTone.Primary
                            key in listOf("C", "⌫") -> CalculatorButtonTone.Danger
                            key in listOf("÷", "×", "-", "+", "%", "±", "(", ")") -> CalculatorButtonTone.Operator
                            else -> CalculatorButtonTone.Number
                        },
                        onClick = { onKey(key) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DisplayPanel(
    state: CalculatorState,
    preview: String?,
    onCopy: () -> Unit,
) {
    // 结果数字自适应缩放：先按 44sp 尝试，溢出则逐级缩小，保证长数字不重叠/不裁剪
    val resultFontSize = remember(state.display) {
        when {
            state.display.length > 24 -> 18.sp
            state.display.length > 16 -> 22.sp
            state.display.length > 12 -> 26.sp
            state.display.length > 8 -> 32.sp
            else -> 44.sp
        }
    }
    QfSurface(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.End
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (state.memory != null) {
                    Text(
                        "M ${formatMemoryValue(state.memory)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.weight(1f))
                if (state.display != "0" && state.display != "错误" && state.display.isNotBlank()) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(44.dp)) {
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "复制结果",
                            modifier = Modifier.size(17.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Text(
                text = state.expression.ifBlank { if (state.lastResult != null) "上次结果" else "准备计算" },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                fontFamily = FontFamily.Monospace,
                fontSize = 15.sp,
                softWrap = true,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.display,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
                color = MaterialTheme.colorScheme.onSurface,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = resultFontSize,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
            )
            if (preview != null && preview != state.display && preview != "错误") {
                Text(
                    "= $preview",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private enum class CalculatorButtonTone { Number, Operator, Danger, Primary }

@Composable
private fun CalculatorButton(
    label: String,
    modifier: Modifier,
    tone: CalculatorButtonTone,
    onClick: () -> Unit
) {
    val colors = when (tone) {
        CalculatorButtonTone.Primary -> ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
        CalculatorButtonTone.Danger -> ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer
        )
        CalculatorButtonTone.Operator -> ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
        CalculatorButtonTone.Number -> ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurface
        )
    }

    FilledTonalButton(
        onClick = onClick,
        modifier = modifier,
        colors = colors,
        shape = MaterialTheme.shapes.large,
        contentPadding = ButtonDefaults.ContentPadding
    ) {
        if (label == "⌫") {
            Icon(Icons.Default.Backspace, contentDescription = null)
        } else {
            Text(label, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun formatMemoryValue(value: Double): String {
    if (value == 0.0) return "0"
    if (value.isFinite() && value == value.toLong().toDouble()) return value.toLong().toString()
    return DecimalFormat("0.######").format(value)
}

private fun dispatchKey(viewModel: CalculatorViewModel, key: String) {
    when (key) {
        "C" -> viewModel.onAction(CalculatorAction.Clear)
        "π" -> viewModel.onAction(CalculatorAction.Function("pi"))
        "00" -> { viewModel.onAction(CalculatorAction.Digit(0)); viewModel.onAction(CalculatorAction.Digit(0)) }
        "(" -> viewModel.onAction(CalculatorAction.Function("("))
        ")" -> viewModel.onAction(CalculatorAction.Function(")"))
        "⌫" -> viewModel.onAction(CalculatorAction.Delete)
        "%" -> viewModel.onAction(CalculatorAction.Percent)
        "±" -> viewModel.onAction(CalculatorAction.ToggleSign)
        "." -> viewModel.onAction(CalculatorAction.Decimal)
        "=" -> viewModel.onAction(CalculatorAction.Calculate)
        "+", "-", "×", "÷" -> viewModel.onAction(CalculatorAction.Operator(key))
        else -> key.toIntOrNull()?.let { viewModel.onAction(CalculatorAction.Digit(it)) }
    }
}