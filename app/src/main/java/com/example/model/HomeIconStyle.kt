package com.example.model

enum class HomeIconStyle(val storageValue: String) {
    GEOMETRY("geometry"),
    CIRCLE_IN_CIRCLE("circle_in_circle"),
    MONOGRAM("monogram"),
    SYSTEM("system");

    companion object {
        fun fromStorage(value: String?): HomeIconStyle {
            return entries.firstOrNull { it.storageValue == value } ?: GEOMETRY
        }
    }
}
