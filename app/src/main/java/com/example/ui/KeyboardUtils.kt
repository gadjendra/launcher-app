package com.example.ui

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

internal fun hideImeHard(view: View) {
    val imm = view.context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
    val token = view.windowToken ?: view.rootView?.windowToken
    if (imm != null && token != null) {
        runCatching { imm.hideSoftInputFromWindow(token, 0) }
    }
    runCatching {
        @Suppress("DEPRECATION")
        ViewCompat.getWindowInsetsController(view)?.hide(WindowInsetsCompat.Type.ime())
    }
}
