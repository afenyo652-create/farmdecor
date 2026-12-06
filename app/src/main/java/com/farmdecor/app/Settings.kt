package com.farmdecor.app
import android.content.Context

/** HOME shows the simple app; BUSINESS shows every management tool. It only changes what is displayed, never the data. */
enum class UiMode { HOME, BUSINESS }

object AppSettings {
    private fun p(c: Context) = c.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun mode(c: Context) = if (p(c).getString("mode", "HOME") == "BUSINESS") UiMode.BUSINESS else UiMode.HOME
    fun onboarded(c: Context) = p(c).getBoolean("onboarded", false)
    fun setMode(c: Context, m: UiMode) { p(c).edit().putString("mode", m.name).apply() }
    fun todayHintSeen(c: Context) = p(c).getBoolean("todayHint", false)
    fun dismissTodayHint(c: Context) { p(c).edit().putBoolean("todayHint", true).apply() }
    fun finishOnboarding(c: Context, m: UiMode) { p(c).edit().putString("mode", m.name).putBoolean("onboarded", true).apply() }
}
