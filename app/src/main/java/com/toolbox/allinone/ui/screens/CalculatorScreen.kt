package com.toolbox.allinone.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Backspace
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Functions
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.ButtonDefaults
import com.toolbox.allinone.ui.theme.QfFilledTonalButton as FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.toolbox.allinone.ui.theme.QfTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.toolbox.allinone.ui.theme.FeatureHero
import com.toolbox.allinone.ui.theme.NativeSurfaceCard
import com.toolbox.allinone.ui.theme.QfSurface
import com.toolbox.allinone.ui.theme.QfSpacing
import com.toolbox.allinone.ui.theme.QfSectionHeader
import com.toolbox.allinone.ui.theme.QfQuickAction
import com.toolbox.allinone.ui.theme.QfQuickActionRail
import com.toolbox.allinone.ui.theme.QfMetricGrid
import com.toolbox.allinone.ui.theme.QfMetricItem
import com.toolbox.allinone.ui.theme.QfCompletionCard

/**
 * 独立计算器界面。
 * 不再嵌套 Material3 Scaffold，减少与主壳层之间的布局/动画组合，保证进入页面立即有可测量的内容区域。
 */
@Composable
fun CalculatorScreen(
    navController: NavController,
    viewModel: CalculatorViewModel = viewModel()
) {
    val state = viewModel.state
    val keys = listOf(
        "C", "(", ")", "⌫",
        "%", "±", "÷", "×",
        "7", "8", "9", "-",
        "4", "5", "6", "+",
        "1", "2", "3", "=",
        "0", "00", ".", "π"
    )

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(QfSpacing.sm)
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(QfSpacing.sm),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 4.dp)
        ) {
            item {
                FeatureHero(
                    title = "快速计算",
                    subtitle = "输入、结果和历史集中在一个稳定的操作区域。",
                    icon = Icons.Default.Calculate,
                    eyebrow = "效率工具",
                    trailing = {
                        IconButton(onClick = { navController.popBackStack() }) {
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
            item { DisplayPanel(state) }
            item {
                QfMetricGrid(
                    listOf(
                        QfMetricItem("计算历史", "${state.history.size}", Icons.Default.History, "最多保留 20 条"),
                        QfMetricItem("角度模式", if (state.degrees) "DEG" else "RAD", Icons.Default.Straighten, "三角函数输入"),
                        QfMetricItem("科学函数", "7", Icons.Default.Functions, "sin · cos · tan · log"),
                        QfMetricItem("圆周常量", "π", Icons.Default.Functions, "可直接插入表达式")
                    )
                )
            }
            if (state.scientific) {
                item {
                    QfSectionHeader("科学函数", "三角函数默认使用 ${if (state.degrees) "角度" else "弧度"}制")
                }
                item {
                    val functions = listOf("sin", "cos", "tan", "sqrt", "log", "ln", "abs")
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        functions.forEach { fn ->
                            FilledTonalButton(onClick = { viewModel.onAction(CalculatorAction.Function(fn)) }) {
                                Text(fn)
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
            if (state.history.isNotEmpty()) {
                item { HistoryPanel(state, onClear = { viewModel.onAction(CalculatorAction.ClearHistory) }, onUseHistory = { viewModel.onAction(CalculatorAction.UseHistory(it)) }) }
            }
            item {
                QfCompletionCard(
                    title = if (state.lastResult != null) "计算完成" else "准备就绪",
                    message = if (state.lastResult != null) "结果已经进入历史记录，可点击历史结果继续计算。" else "输入表达式后按等号计算；科学模式可以继续使用三角函数和常量。"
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
private fun DisplayPanel(state: CalculatorState) {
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            // 输入表达式行（小号、灰色、可换行）
            Text(
                text = state.expression.ifBlank { "准备计算" },
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2,
                fontFamily = FontFamily.Monospace,
                fontSize = 15.sp,
                softWrap = true,
            )
            Spacer(Modifier.height(6.dp))
            // 结果大数字（自适应字号 + 自动缩放 + 单行防重叠）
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
        }
    }
}

@Composable
private fun HistoryPanel(
    state: CalculatorState,
    onClear: () -> Unit,
    onUseHistory: (com.toolbox.allinone.ui.screens.calculator.CalculationRecord) -> Unit
) {
    NativeSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("最近计算", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onClear) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = "清空历史")
                }
            }
            LazyColumn(modifier = Modifier.height(74.dp), userScrollEnabled = false) {
                items(state.history.take(5), key = { "${it.expression}=${it.result}" }) { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                        Text(item.expression, modifier = Modifier.weight(1f), maxLines = 1, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { onUseHistory(item) }) {
                            Text(item.result, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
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
