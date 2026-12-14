package com.toolbox.allinone.infrared

import androidx.room.TypeConverter

class InfraredConverters {
    @TypeConverter
    fun encode(value: IntArray?): String = value?.joinToString(",") ?: ""

    @TypeConverter
    fun decode(value: String?): IntArray = value.orEmpty().split(',').filter { it.isNotBlank() }.mapNotNull { it.toIntOrNull() }.toIntArray()
}
