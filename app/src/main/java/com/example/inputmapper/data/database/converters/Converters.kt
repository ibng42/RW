package com.example.inputmapper.data.database.converters

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>?): String? {
        return value?.joinToString(separator = "\u0001")
    }

    @TypeConverter
    fun toStringList(value: String?): List<String>? {
        return value?.takeIf { it.isNotEmpty() }?.split("\u0001")
    }
}
