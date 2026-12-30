package com.example.ui.theme

import android.content.Context
import android.content.res.Configuration
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.util.Calendar

/**
 * Silent backend theme controller.
 * Automatically resolves light/dark appearance with no user-facing settings UI.
 * Respects system night mode and automatically shifts to dark theme after 19:00 / before 06:00.
 */
object AutoThemeEngine {
    private const val CHECK_INTERVAL_MS = 60_000L

    fun observeIsDark(context: Context): Flow<Boolean> = flow {
        val appContext = context.applicationContext
        while (true) {
            emit(resolveIsDark(appContext))
            delay(CHECK_INTERVAL_MS)
        }
    }.distinctUntilChanged()

    fun resolveIsDark(context: Context): Boolean {
        val uiMode = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (uiMode == Configuration.UI_MODE_NIGHT_YES) {
            return true
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= 19 || hour < 6
    }
}
