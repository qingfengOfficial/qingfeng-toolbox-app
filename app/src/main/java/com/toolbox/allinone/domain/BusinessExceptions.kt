package com.toolbox.allinone.domain

sealed class BusinessException(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class FileParse(message: String, cause: Throwable? = null) : BusinessException(message, cause)
    class FileAccess(message: String, cause: Throwable? = null) : BusinessException(message, cause)
    class AlarmSchedule(message: String, cause: Throwable? = null) : BusinessException(message, cause)
    class Backup(message: String, cause: Throwable? = null) : BusinessException(message, cause)
}
