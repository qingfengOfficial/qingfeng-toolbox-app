package com.toolbox.allinone.ui.screens.calculator

data class CalculatorState(
    val expression: String = "",
    val display: String = "0",
    val lastResult: String? = null,
    val history: List<CalculationRecord> = emptyList(),
    val scientific: Boolean = false,
    val degrees: Boolean = true,
    val memory: Double? = null,
)

data class CalculationRecord(
    val expression: String,
    val result: String,
)