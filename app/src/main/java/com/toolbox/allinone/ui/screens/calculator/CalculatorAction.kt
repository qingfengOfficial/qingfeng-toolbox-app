package com.toolbox.allinone.ui.screens.calculator

sealed interface CalculatorAction {
    data class Digit(val value: Int) : CalculatorAction
    data object Decimal : CalculatorAction
    data class Operator(val symbol: String) : CalculatorAction
    data class Function(val name: String) : CalculatorAction
    data object Percent : CalculatorAction
    data object ToggleSign : CalculatorAction
    data object Delete : CalculatorAction
    data object Clear : CalculatorAction
    data object Calculate : CalculatorAction
    data object ClearHistory : CalculatorAction
    data object ToggleScientific : CalculatorAction
    data object ToggleAngleMode : CalculatorAction
    data class UseHistory(val record: CalculationRecord) : CalculatorAction
    data class InsertText(val value: String) : CalculatorAction
    data object MemoryAdd : CalculatorAction
    data object MemorySubtract : CalculatorAction
    data object MemoryRecall : CalculatorAction
    data object MemoryClear : CalculatorAction
}