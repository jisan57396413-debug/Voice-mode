package com.example.ui

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

val LocalAppContext = compositionLocalOf<Context> {
    error("LocalAppContext not provided")
}

@Composable
fun rememberLocalizedContext(isBengali: Boolean): Context {
    val base = LocalContext.current
    return remember(base, isBengali) {
        val locale = if (isBengali) Locale("bn") else Locale.ENGLISH
        val config = Configuration(base.resources.configuration)
        config.setLocale(locale)
        base.createConfigurationContext(config)
    }
}

@Composable
@ReadOnlyComposable
fun locString(@StringRes id: Int): String {
    return LocalAppContext.current.getString(id)
}
