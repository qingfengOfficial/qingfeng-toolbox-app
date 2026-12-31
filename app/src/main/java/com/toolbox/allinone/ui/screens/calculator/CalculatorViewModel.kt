package com.toolbox.allinone.ui.screens.calculator

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.objecthunter.exp4j.ExpressionBuilder
import net.objecthunter.exp4j.function.Function as ExpFunction
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.util.Locale

/**
 * Calculator state/event flow adapted to the UDF pattern documented by
 * Inheritance-Michael/Compose-Calculator-ViewModel (MIT).
 * The implementation is intentionally native to Qingfeng's minSdk 29 / Kotlin 1.9 line.
 */
class CalculatorViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("toolbox_calculator", Context.MODE_PRIVATE)

    var state by mutableStateOf(
        CalculatorState(
            history = loadHistory(),
            scientific = prefs.getBoolean("scientific", false),
            degrees = prefs.getBoolean("degrees", true),
            memory = prefs.getString("memory", null)?.toDoubleOrNull(),
        )
    )
        private set

    fun onAction(action: CalculatorAction) {
        when (action) {
            is CalculatorAction.Digit -> enterDigit(action.value)
            CalculatorAction.Decimal -> enterDecimal()
            is CalculatorAction.Operator -> enterOperator(action.symbol)
            is CalculatorAction.Function -> enterFunction(action.name)
            CalculatorAction.Percent -> enterPercent()
            CalculatorAction.ToggleSign -> toggleSign()
            CalculatorAction.Delete -> delete()
            CalculatorAction.Clear -> state = state.copy(expression = "", display = "0", lastResult = null)
            CalculatorAction.Calculate -> calculate()
            CalculatorAction.ClearHistory -> {
                state = state.copy(history = emptyList())
                persistHistory(emptyList())
            }
            CalculatorAction.ToggleScientific -> {
                val next = !state.scientific
                prefs.edit().putBoolean("scientific", next).apply()
                state = state.copy(scientific = next)
            }
            CalculatorAction.ToggleAngleMode -> {
                val next = !state.degrees
                prefs.edit().putBoolean("degrees", next).apply()
                state = state.copy(degrees = next)
            }
            is CalculatorAction.UseHistory -> state = state.copy(
                expression = action.record.result,
                display = action.record.result,
                lastResult = null
            )
            is CalculatorAction.InsertText -> insertText(action.value)
            CalculatorAction.MemoryAdd -> {
                val value = currentValue() ?: return
                updateMemory((state.memory ?: 0.0) + value)
            }
            CalculatorAction.MemorySubtract -> {
                val value = currentValue() ?: return
                updateMemory((state.memory ?: 0.0) - value)
            }
            CalculatorAction.MemoryRecall -> {
                val memory = state.memory ?: return
                val text = memory.formatNumber()
                state = state.copy(expression = text, display = text, lastResult = null)
            }
            CalculatorAction.MemoryClear -> {
                prefs.edit().remove("memory").apply()
                state = state.copy(memory = null)
            }
        }
    }

    fun preview(): String? {
        val source = state.expression.trim()
        if (source.isEmpty() || state.lastResult != null) return null
        return runCatching {
            val value = ExpressionParser.evaluate(source, state.degrees)
            if (value.isFinite()) value.formatNumber() else null
        }.getOrNull()
    }

    private fun currentValue(): Double? {
        state.lastResult?.toDoubleOrNull()?.let { return it }
        val source = state.expression.trim()
        if (source.isEmpty()) return null
        return runCatching { ExpressionParser.evaluate(source, state.degrees) }
            .getOrNull()
            ?.takeIf { it.isFinite() }
    }

    private fun updateMemory(value: Double) {
        if (!value.isFinite()) return
        prefs.edit().putString("memory", value.toString()).apply()
        state = state.copy(memory = value)
    }

    private fun loadHistory(): List<CalculationRecord> {
        val raw = prefs.getString("history", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { index ->
                val obj = array.optJSONObject(index) ?: return@mapNotNull null
                val expression = obj.optString("expression")
                val result = obj.optString("result")
                if (expression.isBlank() || result.isBlank()) null else CalculationRecord(expression, result)
            }
        }.getOrDefault(emptyList())
    }

    private fun persistHistory(records: List<CalculationRecord>) {
        val array = JSONArray()
        records.forEach { record ->
            array.put(
                JSONObject().apply {
                    put("expression", record.expression)
                    put("result", record.result)
                }
            )
        }
        prefs.edit().putString("history", array.toString()).apply()
    }

    private fun insertText(value: String) {
        if (value.isBlank()) return
        val base = if (state.lastResult != null && state.expression.isEmpty()) "" else state.expression
        val next = base + value
        state = state.copy(expression = next, display = next, lastResult = null)
    }

    private fun enterDigit(value: Int) {
        if (value !in 0..9) return
        if (state.lastResult != null && state.expression.isEmpty()) {
            state = state.copy(expression = value.toString(), display = value.toString(), lastResult = null)
            return
        }
        val next = if (state.expression == "0") value.toString() else state.expression + value
        state = state.copy(expression = next, display = currentDisplay(next), lastResult = null)
    }

    private fun enterDecimal() {
        if (state.lastResult != null && state.expression.isEmpty()) {
            state = state.copy(expression = "0.", display = "0.", lastResult = null)
            return
        }
        val tail = currentNumberSegment(state.expression)
        if (tail.contains('.')) return
        val next = when {
            state.expression.isEmpty() -> "0."
            state.expression.last().isDigit() -> state.expression + "."
            state.expression.lastOrNull() == ')' -> state.expression + "*0."
            else -> state.expression + "0."
        }
        state = state.copy(expression = next, display = currentDisplay(next), lastResult = null)
    }

    private fun enterOperator(symbol: String) {
        if (symbol !in listOf("+", "-", "×", "÷")) return
        val raw = state.expression
        if (raw.isEmpty()) {
            if (symbol == "-") state = state.copy(expression = "-", display = "-")
            return
        }
        val normalized = raw.trimEnd('×', '÷', '+', '-')
        if (normalized.isEmpty()) return
        val next = normalized + symbol
        state = state.copy(expression = next, display = next, lastResult = null)
    }

    private fun enterFunction(name: String) {
        if (name == "pow") {
            insertText("^")
            return
        }
        if (name == "(" || name == ")") {
            val next = if (name == "(" && state.expression.lastOrNull()?.isDigit() == true) {
                state.expression + "*("
            } else {
                state.expression + name
            }
            state = state.copy(expression = next, display = next, lastResult = null)
            return
        }
        if (name == "pi") {
            val next = if (state.expression.lastOrNull()?.isDigit() == true) state.expression + "*" + Math.PI.toString() else Math.PI.toString()
            state = state.copy(expression = next, display = next, lastResult = null)
            return
        }
        val allowed = setOf(
            "sin", "cos", "tan", "asin", "acos", "atan",
            "sinh", "cosh", "tanh", "sqrt", "cbrt", "log", "ln", "abs",
            "exp", "floor", "ceil", "round", "square", "cube", "inv", "fact", "pow"
        )
        if (name !in allowed) return
        val next = when {
            state.lastResult != null && state.expression.isEmpty() -> "$name(${state.lastResult})"
            state.expression.isEmpty() -> "$name("
            state.expression.last().isDigit() || state.expression.last() == ')' -> "$name(${state.expression})"
            else -> state.expression + "$name("
        }
        state = state.copy(expression = next, display = next, lastResult = null)
    }

    private fun enterPercent() {
        val expression = state.expression
        val segment = currentNumberSegment(expression)
        val value = segment.toDoubleOrNull() ?: return
        val prefixLength = expression.length - segment.length
        val parentExpression = expression.take(prefixLength)
        val operator = parentExpression.lastOrNull()
        if ((operator == '+' || operator == '-') && parentExpression.length > 1) {
            val baseExpression = parentExpression.dropLast(1)
            val base = runCatching { ExpressionParser.evaluate(baseExpression, state.degrees) }
                .getOrNull()
                ?.takeIf { it.isFinite() }
            if (base != null) {
                val delta = base * value / 100.0
                if (delta.isFinite()) {
                    val updated = baseExpression + operator + delta.formatNumber()
                    state = state.copy(expression = updated, display = updated, lastResult = null)
                    return
                }
            }
        }
        val updated = parentExpression + value.div(100.0).formatNumber()
        state = state.copy(expression = updated, display = updated, lastResult = null)
    }

    private fun toggleSign() {
        val expression = state.expression
        if (expression.isBlank()) {
            state = state.copy(expression = "-", display = "-")
            return
        }
        if (expression.endsWith(')')) {
            val updated = if (expression.startsWith("-(") && expression.endsWith(")")) {
                expression.removePrefix("-(").dropLast(1)
            } else {
                "-($expression)"
            }
            state = state.copy(expression = updated, display = updated, lastResult = null)
            return
        }
        val start = findCurrentNumberStart(expression)
        val current = expression.substring(start)
        val replacement = when {
            current.startsWith("-") -> current.removePrefix("-")
            current.isNotEmpty() -> "-$current"
            else -> ""
        }
        val next = expression.substring(0, start) + replacement
        state = state.copy(expression = next, display = next.ifBlank { "0" }, lastResult = null)
    }

    private fun delete() {
        if (state.lastResult != null && state.expression.isEmpty()) {
            state = state.copy(display = "0", lastResult = null)
            return
        }
        val next = state.expression.dropLast(1)
        val normalized = if (next.matches(Regex("^-0(?:\\.0*)?$"))) "0" else next
        state = state.copy(expression = normalized, display = normalized.ifBlank { "0" }, lastResult = null)
    }

    private fun calculate() {
        val source = state.expression
        if (source.isBlank()) return
        try {
            val result = ExpressionParser.evaluate(source, state.degrees)
            if (!result.isFinite()) throw ArithmeticException("invalid")
            val formatted = result.formatNumber()
            val record = CalculationRecord(source, formatted)
            val nextHistory = (listOf(record) + state.history).take(20)
            persistHistory(nextHistory)
            state = state.copy(
                expression = "",
                display = formatted,
                lastResult = formatted,
                history = nextHistory
            )
        } catch (_: Exception) {
            state = state.copy(display = "错误", lastResult = null)
        }
    }

    private fun currentDisplay(expression: String): String {
        if (expression.isEmpty()) return "0"
        return expression
    }

    private fun currentNumberSegment(expression: String): String =
        expression.substring(expression.indexOfLast { it == '×' || it == '÷' || it == '+' || it == '-' } + 1)

    private fun findCurrentNumberStart(expression: String): Int {
        if (expression.endsWith(')')) return expression.lastIndex
        for (index in expression.lastIndex downTo 0) {
            if (index == 0) continue
            if (expression[index] == '+' || expression[index] == '×' || expression[index] == '÷') return index + 1
            if (expression[index] == '-' && expression[index - 1] != 'E') return index
        }
        return 0
    }
}

private fun Double.formatNumber(): String {
    if (this == 0.0) return "0"
    if (this.isFinite() && this == toLong().toDouble()) return toLong().toString()
    return DecimalFormat("0.##########", DecimalFormatSymbolsCompat(Locale.getDefault())).format(this)
}

private class DecimalFormatSymbolsCompat(locale: Locale) : java.text.DecimalFormatSymbols(locale)

private object ExpressionParser {
    private const val MAX_LENGTH = 2000

    private fun custom(name: String, argumentCount: Int, block: (DoubleArray) -> Double): ExpFunction =
        object : ExpFunction(name, argumentCount) {
            override fun apply(vararg args: Double): Double = block(args)
        }

    private fun functions(degrees: Boolean): List<ExpFunction> = buildList {
        add(custom("ln", 1) { a -> kotlin.math.ln(a[0]) })
        add(custom("log", 1) { a -> kotlin.math.log10(a[0]) })
        add(custom("log10", 1) { a -> kotlin.math.log10(a[0]) })
        add(custom("log2", 1) { a -> kotlin.math.log2(a[0]) })
        add(custom("floor", 1) { a -> kotlin.math.floor(a[0]) })
        add(custom("ceil", 1) { a -> kotlin.math.ceil(a[0]) })
        add(custom("round", 1) { a -> kotlin.math.round(a[0]) })
        add(custom("abs", 1) { a -> kotlin.math.abs(a[0]) })
        add(custom("exp", 1) { a -> kotlin.math.exp(a[0]) })
        add(custom("sqrt", 1) { a -> kotlin.math.sqrt(a[0]) })
        add(custom("cbrt", 1) { a -> Math.cbrt(a[0]) })
        add(custom("square", 1) { a -> a[0] * a[0] })
        add(custom("cube", 1) { a -> a[0] * a[0] * a[0] })
        add(custom("inv", 1) { a ->
            if (a[0] == 0.0) Double.NaN else 1.0 / a[0]
        })
        add(custom("fact", 1) { a -> factorial(a[0]) })
        add(custom("signum", 1) { a -> Math.signum(a[0]) })
        if (degrees) {
            add(custom("sin", 1) { a -> kotlin.math.sin(Math.toRadians(a[0])) })
            add(custom("cos", 1) { a -> kotlin.math.cos(Math.toRadians(a[0])) })
            add(custom("tan", 1) { a -> kotlin.math.tan(Math.toRadians(a[0])) })
            add(custom("asin", 1) { a -> Math.toDegrees(kotlin.math.asin(a[0])) })
            add(custom("acos", 1) { a -> Math.toDegrees(kotlin.math.acos(a[0])) })
            add(custom("atan", 1) { a -> Math.toDegrees(kotlin.math.atan(a[0])) })
        }
    }

    fun evaluate(expression: String, degrees: Boolean): Double {
        val source = expression
            .replace("×", "*")
            .replace("÷", "/")
            .replace("π", "pi")
            .replace("−", "-")
            .replace(" ", "")
            .trim()
        if (source.isEmpty()) return 0.0
        if (source.length > MAX_LENGTH) throw IllegalArgumentException("表达式过长")
        return ExpressionBuilder(source)
            .functions(functions(degrees))
            .build()
            .evaluate()
    }

    private fun factorial(value: Double): Double {
        if (!value.isFinite() || value < 0.0 || value > 170.0) return Double.NaN
        if (value == kotlin.math.floor(value)) {
            var result = 1.0
            var index = 2
            while (index <= value.toInt()) {
                result *= index
                index++
            }
            return result
        }
        return gammaLanczos(value + 1.0)
    }

    private fun gammaLanczos(x: Double): Double {
        val coefficients = doubleArrayOf(
            676.5203681218851,
            -1259.1392167224028,
            771.3234287776531,
            -176.6150291621406,
            12.507343278686905,
            -0.13857109526572012,
            9.984369578019572e-6,
            1.5056327351493116e-7
        )
        val g = 7.0
        val z = x - 1.0
        var a = 0.9999999999998099
        for (index in coefficients.indices) {
            a += coefficients[index] / (z + index + 1.0)
        }
        val t = z + g + 0.5
        return kotlin.math.sqrt(2.0 * Math.PI) * Math.pow(t, z + 0.5) * kotlin.math.exp(-t) * a
    }
}
