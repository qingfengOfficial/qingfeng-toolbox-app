package com.toolbox.allinone.domain

/**
 * 统一状态系统 — 所有模块共享的状态机。
 *
 * 状态流转：
 *   Idle → Loading → Running → Success / Failed / Cancelled / Timeout
 *
 * 每个状态携带可选的 progress（0..1f）和 message，
 * UI 层只需 when(state) 即可决定展示什么，不再各自一套状态。
 */
sealed interface ModuleState {
    data object Idle : ModuleState
    data class Loading(val message: String? = null) : ModuleState
    data class Running(
        val progress: Float? = null,
        val message: String? = null
    ) : ModuleState
    data class Success(
        val message: String? = null
    ) : ModuleState
    data class Failed(
        val message: String,
        val cause: Throwable? = null,
        val retry: (() -> Unit)? = null
    ) : ModuleState
    data class Cancelled(val message: String? = null) : ModuleState
    data class Timeout(val message: String? = null) : ModuleState

    companion object {
        fun fromUiState(uiState: com.toolbox.allinone.core.UiState<*>): ModuleState = when (uiState) {
            is com.toolbox.allinone.core.UiState.Loading -> Loading()
            is com.toolbox.allinone.core.UiState.Empty -> Idle
            is com.toolbox.allinone.core.UiState.Success -> Success()
            is com.toolbox.allinone.core.UiState.Error -> Failed(uiState.message, uiState.cause)
        }
    }
}