package com.toolbox.allinone.filetools.panresolver

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PanResolverUiState(
    val input: String = "",
    val extractionCode: String = "",
    val message: String? = null,
)

class PanResolverViewModel : ViewModel() {
    private val mutableState = MutableStateFlow(PanResolverUiState())
    val state: StateFlow<PanResolverUiState> = mutableState.asStateFlow()

    fun onInputChanged(value: String) = mutableState.update {
        it.copy(input = value, message = null)
    }

    fun onExtractionCodeChanged(value: String) = mutableState.update {
        it.copy(extractionCode = value.filter(Char::isLetterOrDigit).take(12), message = null)
    }

    fun setMessage(value: String) = mutableState.update { it.copy(message = value) }

    fun clear() {
        mutableState.value = PanResolverUiState()
    }
}
