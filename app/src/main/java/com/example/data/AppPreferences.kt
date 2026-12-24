package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

enum class ThemeMode { FOLLOW_PHONE, LIGHT, DARK }
enum class AccentChoice { AMBER, TEAL, INDIGO }

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.FOLLOW_PHONE,
    val accentChoice: AccentChoice = AccentChoice.AMBER,
    val textSizeScale: Float = 1.0f,
    val highContrast: Boolean = false,
    val reduceMotion: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val quizTimerEnabled: Boolean = true,
    val dailyGoalMinutes: Int = 30,
    val timerLengthMinutes: Int = 25,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 17,
    val reminderMinute: Int = 30,
    val reminderDays: Set<Int> = setOf(
        Calendar.MONDAY,
        Calendar.TUESDAY,
        Calendar.WEDNESDAY,
        Calendar.THURSDAY,
        Calendar.FRIDAY
    ),
    val languageCode: String = "en"
)

/**
 * Local device preferences persisted immediately with SharedPreferences so theme,
 * accessibility, study goals, and reminders survive app restarts without network access.
 */
class AppPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<AppPreferencesState> = _state.asStateFlow()

    private fun load(): AppPreferencesState {
        val themeName = prefs.getString(KEY_THEME, ThemeMode.FOLLOW_PHONE.name)
        val accentName = prefs.getString(KEY_ACCENT, AccentChoice.AMBER.name)
        val daysRaw = prefs.getStringSet(KEY_REMINDER_DAYS, null)
        val days = daysRaw?.mapNotNull { it.toIntOrNull() }?.toSet()
            ?: setOf(
                Calendar.MONDAY,
                Calendar.TUESDAY,
                Calendar.WEDNESDAY,
                Calendar.THURSDAY,
                Calendar.FRIDAY
            )
        return AppPreferencesState(
            themeMode = ThemeMode.entries.firstOrNull { it.name == themeName } ?: ThemeMode.FOLLOW_PHONE,
            accentChoice = AccentChoice.entries.firstOrNull { it.name == accentName } ?: AccentChoice.AMBER,
            textSizeScale = prefs.getFloat(KEY_TEXT_SCALE, 1.0f).coerceIn(0.9f, 1.35f),
            highContrast = prefs.getBoolean(KEY_HIGH_CONTRAST, false),
            reduceMotion = prefs.getBoolean(KEY_REDUCE_MOTION, false),
            ttsSpeed = prefs.getFloat(KEY_TTS_SPEED, 1.0f).coerceIn(0.5f, 2.0f),
            quizTimerEnabled = prefs.getBoolean(KEY_QUIZ_TIMER, true),
            dailyGoalMinutes = prefs.getInt(KEY_DAILY_GOAL, 30).coerceIn(10, 240),
            timerLengthMinutes = prefs.getInt(KEY_TIMER_LENGTH, 25).coerceIn(5, 120),
            reminderEnabled = prefs.getBoolean(KEY_REMINDER_ENABLED, false),
            reminderHour = prefs.getInt(KEY_REMINDER_HOUR, 17).coerceIn(0, 23),
            reminderMinute = prefs.getInt(KEY_REMINDER_MINUTE, 30).coerceIn(0, 59),
            reminderDays = days,
            languageCode = "en"
        )
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME, mode.name).apply()
        _state.value = _state.value.copy(themeMode = mode)
    }

    fun setAccentChoice(accent: AccentChoice) {
        prefs.edit().putString(KEY_ACCENT, accent.name).apply()
        _state.value = _state.value.copy(accentChoice = accent)
    }

    fun setTextSizeScale(scale: Float) {
        val safe = scale.coerceIn(0.9f, 1.35f)
        prefs.edit().putFloat(KEY_TEXT_SCALE, safe).apply()
        _state.value = _state.value.copy(textSizeScale = safe)
    }

    fun setHighContrast(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIGH_CONTRAST, enabled).apply()
        _state.value = _state.value.copy(highContrast = enabled)
    }

    fun setReduceMotion(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
        _state.value = _state.value.copy(reduceMotion = enabled)
    }

    fun setTtsSpeed(speed: Float) {
        val safe = speed.coerceIn(0.5f, 2.0f)
        prefs.edit().putFloat(KEY_TTS_SPEED, safe).apply()
        _state.value = _state.value.copy(ttsSpeed = safe)
    }

    fun setQuizTimerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_QUIZ_TIMER, enabled).apply()
        _state.value = _state.value.copy(quizTimerEnabled = enabled)
    }

    fun setDailyGoalMinutes(minutes: Int) {
        val safe = minutes.coerceIn(10, 240)
        prefs.edit().putInt(KEY_DAILY_GOAL, safe).apply()
        _state.value = _state.value.copy(dailyGoalMinutes = safe)
    }

    fun setTimerLengthMinutes(minutes: Int) {
        val safe = minutes.coerceIn(5, 120)
        prefs.edit().putInt(KEY_TIMER_LENGTH, safe).apply()
        _state.value = _state.value.copy(timerLengthMinutes = safe)
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int, days: Set<Int>) {
        val safeHour = hour.coerceIn(0, 23)
        val safeMin = minute.coerceIn(0, 59)
        prefs.edit()
            .putBoolean(KEY_REMINDER_ENABLED, enabled)
            .putInt(KEY_REMINDER_HOUR, safeHour)
            .putInt(KEY_REMINDER_MINUTE, safeMin)
            .putStringSet(KEY_REMINDER_DAYS, days.map { it.toString() }.toSet())
            .apply()
        _state.value = _state.value.copy(
            reminderEnabled = enabled,
            reminderHour = safeHour,
            reminderMinute = safeMin,
            reminderDays = days
        )
    }

    companion object {
        const val PREFS_NAME = "scoreup_preferences"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_ACCENT = "accent_choice"
        private const val KEY_TEXT_SCALE = "text_scale"
        private const val KEY_HIGH_CONTRAST = "high_contrast"
        private const val KEY_REDUCE_MOTION = "reduce_motion"
        private const val KEY_TTS_SPEED = "tts_speed"
        private const val KEY_QUIZ_TIMER = "quiz_timer_enabled"
        private const val KEY_DAILY_GOAL = "daily_goal_minutes"
        private const val KEY_TIMER_LENGTH = "timer_length_minutes"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_REMINDER_DAYS = "reminder_days"
    }
}
