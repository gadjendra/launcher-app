package com.example.model

enum class HomeIconStyle(val storageValue: String) {
    SYSTEM("system"),
    CIRCLE_IN_CIRCLE("circle_in_circle"),
    MONOGRAM("monogram"),
    DASH("dash"),
    DOT("dot"),
    BRACKETS("brackets"),
    NUMBER("number"),
    COLOR_DOT("color_dot"),
    ACCENT_LINE("accent_line"),
    TEXT_ONLY("text_only");

    companion object {
        fun fromStorage(value: String?): HomeIconStyle {
            if (value == null || value == "geometry") return SYSTEM
            return entries.firstOrNull { it.storageValue == value } ?: SYSTEM
        }
    }
}
