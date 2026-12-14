package com.toolbox.allinone.domain

sealed interface ModuleResult<out T> {
    data class Success<T>(val value: T) : ModuleResult<T>
    data class Failure(val message: String, val cause: Throwable? = null) : ModuleResult<Nothing>
}
