package com.example.model

import androidx.compose.runtime.Immutable

@Immutable
data class InstalledApp(
    val label: String,
    val packageName: String,
    val activityName: String,
    val isPinned: Boolean = false,
    val isSystemApp: Boolean = false,
) {
    val componentKey: String = "$packageName/$activityName"

    val seedKey: String = "$packageName|$label"

    val indexBucket: Char = computeIndexBucket(label)

    companion object {
        const val FAVORITES_BUCKET: Char = '☆'
        const val SYMBOL_BUCKET: Char = '#'
        const val OTHER_BUCKET: Char = '◦'

        val CYRILLIC_ALPHABET: List<Char> = listOf(
            'А', 'Б', 'В', 'Г', 'Д', 'Е', 'Ё', 'Ж', 'З', 'И', 'Й',
            'К', 'Л', 'М', 'Н', 'О', 'П', 'Р', 'С', 'Т', 'У', 'Ф',
            'Х', 'Ц', 'Ч', 'Ш', 'Щ', 'Ъ', 'Ы', 'Ь', 'Э', 'Ю', 'Я',
        )

        private val CYRILLIC_SET: Set<Char> = CYRILLIC_ALPHABET.toHashSet()

        private fun computeIndexBucket(label: String): Char {
            val first = label.trim().firstOrNull()?.uppercaseChar() ?: return SYMBOL_BUCKET
            return when {
                first in CYRILLIC_SET -> first
                first in 'A'..'Z' -> first
                first.isDigit() || !first.isLetter() -> SYMBOL_BUCKET
                else -> OTHER_BUCKET
            }
        }
    }
}
