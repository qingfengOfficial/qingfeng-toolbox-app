package com.toolbox.allinone.ui.screens.calculator

import androidx.lifecycle.ViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.text.DecimalFormat
import java.util.Locale

/**
 * Calculator state/event flow adapted to the UDF pattern documented by
 * Inheritance-Michael/Compose-Calculator-ViewModel (MIT).
 * The implementation is intentionally native to Qingfeng's minSdk 29 / Kotlin 1.9 line.
 */
class CalculatorViewModel : ViewModel() {
    var state by mutableStateOf(CalculatorState())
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
            CalculatorAction.ClearHistory -> state = state.copy(history = emptyList())
            CalculatorAction.ToggleScientific -> state = state.copy(scientific = !state.scientific)
            CalculatorAction.ToggleAngleMode -> state = state.copy(degrees = !state.degrees)
            is CalculatorAction.UseHistory -> state = state.copy(expression = action.record.result, display = action.record.result, lastResult = null)
            is CalculatorAction.InsertText -> insertText(action.value)
        }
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
        val allowed = setOf("sin", "cos", "tan", "sqrt", "log", "ln", "abs")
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
        val updated = expression.take(prefixLength) + value.div(100.0).formatNumber()
        state = state.copy(expression = updated, display = updated, lastResult = null)
    }

    private fun toggleSign() {
        val expression = state.expression
        if (expression.isBlank()) {
            state = state.copy(expression = "-", display = "-")
            return
        }
        val start = findCurrentNumberStart(expression)
        val current = expression.substring(start)
        val replacement = when {
            current.startsWith("-") -> current.removePrefix("-")
            current.isNotEmpty() && current != ")" -> "-$current"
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
            state = state.copy(
                expression = "",
                display = formatted,
                lastResult = formatted,
                history = (listOf(record) + state.history).take(20)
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
    private var position = 0
    private var input = ""

    fun evaluate(expression: String, degrees: Boolean): Double {
        input = expression.replace("×", "*").replace("÷", "/").replace(" ", "")
        position = 0
        if (input.isEmpty()) return 0.0
        val result = parseExpression(degrees)
        if (position != input.length) throw IllegalArgumentException("invalid expression")
        return result
    }

    private fun parseExpression(degrees: Boolean): Double {
        var value = parseTerm(degrees)
        while (position < input.length) {
            when (input[position]) {
                '+' -> { position++; value += parseTerm(degrees) }
                '-' -> { position++; value -= parseTerm(degrees) }
                else -> return value
            }
        }
        return value
    }

    private fun parseTerm(degrees: Boolean): Double {
        var value = parseFactor(degrees)
        while (position < input.length) {
            when (input[position]) {
                '*' -> { position++; value *= parseFactor(degrees) }
                '/' -> { position++; val divisor = parseFactor(degrees); if (divisor == 0.0) throw ArithmeticException("divide by zero"); value /= divisor }
                else -> return value
            }
        }
        return value
    }

    private fun parseFactor(degrees: Boolean): Double {
        if (position < input.length && input[position] == '-') {
            position++
            return -parseFactor(degrees)
        }
        if (position < input.length && input[position] == '(') {
            position++
            val value = parseExpression(degrees)
            if (position >= input.length || input[position] != ')') throw IllegalArgumentException("missing parenthesis")
            position++
            return value
        }
        val start = position
        while (position < input.length && input[position].isLetter()) position++
        if (start != position) {
            val name = input.substring(start, position)
            if (position >= input.length || input[position] != '(') throw IllegalArgumentException("missing function parenthesis")
            position++
            val value = parseExpression(degrees)
            if (position >= input.length || input[position] != ')') throw IllegalArgumentException("missing function parenthesis")
            position++
            return when (name) {
                "sin" -> kotlin.math.sin(if (degrees) Math.toRadians(value) else value)
                "cos" -> kotlin.math.cos(if (degrees) Math.toRadians(value) else value)
                "tan" -> kotlin.math.tan(if (degrees) Math.toRadians(value) else value)
                "sqrt" -> kotlin.math.sqrt(value)
                "log" -> kotlin.math.log10(value)
                "ln" -> kotlin.math.ln(value)
                "abs" -> kotlin.math.abs(value)
                else -> throw IllegalArgumentException("unknown function")
            }
        }
        while (position < input.length && (input[position].isDigit() || input[position] == '.')) position++
        if (start == position) throw IllegalArgumentException("invalid number")
        return input.substring(start, position).toDouble()
    }
}
