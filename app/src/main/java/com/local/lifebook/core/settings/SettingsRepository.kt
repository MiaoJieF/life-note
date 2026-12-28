package com.local.lifebook.core.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** 设置文件单独存放，与数据库互不影响 */
private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    @Provides
    @Singleton
    fun provideSettingsDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        context.settingsDataStore
}

/**
 * 设置的唯一读写入口。读取走 Flow，写入走 edit，不做缓存副本，避免状态不一致。
 */
@Singleton
class SettingsRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        val themeSchemeMigrated = prefs[Keys.THEME_PRESET_V2] == true
        AppSettings(
            // 旧版主题序号在新版本中已没有意义，未完成迁移前一律按默认「墨白」展示
            themePreset = if (themeSchemeMigrated) {
                (prefs[Keys.THEME_PRESET] ?: AppSettings.DEFAULT_THEME_PRESET)
                    .coerceIn(0, AppSettings.THEME_PRESET_COUNT - 1)
            } else {
                AppSettings.DEFAULT_THEME_PRESET
            },
            darkMode = prefs[Keys.DARK_MODE]?.let { name ->
                runCatching { DarkModePreference.valueOf(name) }.getOrDefault(DarkModePreference.SYSTEM)
            } ?: DarkModePreference.SYSTEM,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            readingGridMode = prefs[Keys.READING_GRID_MODE] ?: true,
            excerptByBook = prefs[Keys.EXCERPT_BY_BOOK] ?: false,
            homeModuleOrder = prefs[Keys.HOME_MODULE_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.takeIf { it.isNotEmpty() }
                ?: DefaultHomeModuleOrder,
            homeHiddenModules = prefs[Keys.HOME_HIDDEN_MODULES]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            buttonSoundEnabled = prefs[Keys.BUTTON_SOUND_ENABLED] ?: true,
            buttonHapticEnabled = prefs[Keys.BUTTON_HAPTIC_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: true,
            backupFolderUri = prefs[Keys.BACKUP_FOLDER_URI],
            backupIntervalHours = prefs[Keys.BACKUP_INTERVAL_HOURS] ?: 24,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            notificationPromptShown = prefs[Keys.NOTIFICATION_PROMPT_SHOWN] ?: false,
            makeupWindowDays = prefs[Keys.MAKEUP_WINDOW_DAYS] ?: 7,
            defaultRemindMinutes = prefs[Keys.DEFAULT_REMIND_MINUTES] ?: 0,
            preciseAlarmPrompted = prefs[Keys.PRECISE_ALARM_PROMPTED] ?: false,
            focusDurationMinutes = prefs[Keys.FOCUS_DURATION_MINUTES] ?: 25,
            shortBreakMinutes = prefs[Keys.SHORT_BREAK_MINUTES] ?: 5,
            longBreakMinutes = prefs[Keys.LONG_BREAK_MINUTES] ?: 15,
            pomodorosBeforeLongBreak = prefs[Keys.POMODOROS_BEFORE_LONG_BREAK] ?: 4,
            autoStartBreak = prefs[Keys.AUTO_START_BREAK] ?: false,
            focusKeepScreenOn = prefs[Keys.FOCUS_KEEP_SCREEN_ON] ?: true,
            focusVibrate = prefs[Keys.FOCUS_VIBRATE] ?: true,
            focusNoise = prefs[Keys.FOCUS_NOISE] ?: "SILENCE",
            weightUnit = prefs[Keys.WEIGHT_UNIT] ?: "kg",
            heightCm = prefs[Keys.HEIGHT_CM],
            // 兼容上一版以 0.1kg 保存的目标体重
            targetWeightGram = prefs[Keys.TARGET_WEIGHT_GRAM]
                ?: prefs[Keys.TARGET_WEIGHT_DECI_KG]?.times(100),
            launchTab = prefs[Keys.LAUNCH_TAB]?.let { name ->
                runCatching { LaunchTab.valueOf(name) }.getOrNull()
            } ?: LaunchTab.TODAY,
        )
    }

    suspend fun setThemePreset(preset: Int) = edit {
        it[Keys.THEME_PRESET] = preset.coerceIn(0, AppSettings.THEME_PRESET_COUNT - 1)
        it[Keys.THEME_PRESET_V2] = true
    }

    /**
     * 主题方案从旧版预设切换为全新配色后执行一次：清掉旧序号并回到默认「墨白」，
     * 避免老用户原先保存的序号（如 5=经典蓝白）被误读成新方案。
     */
    suspend fun migrateThemePresetIfNeeded() = edit { prefs ->
        if (prefs[Keys.THEME_PRESET_V2] != true) {
            prefs[Keys.THEME_PRESET] = AppSettings.DEFAULT_THEME_PRESET
            prefs[Keys.THEME_PRESET_V2] = true
        }
    }

    suspend fun setDarkMode(mode: DarkModePreference) = edit { it[Keys.DARK_MODE] = mode.name }

    suspend fun setDynamicColor(enabled: Boolean) = edit { it[Keys.DYNAMIC_COLOR] = enabled }

    suspend fun setLaunchTab(tab: LaunchTab) = edit { it[Keys.LAUNCH_TAB] = tab.name }

    suspend fun setReadingGridMode(enabled: Boolean) =
        edit { it[Keys.READING_GRID_MODE] = enabled }

    suspend fun setExcerptByBook(enabled: Boolean) =
        edit { it[Keys.EXCERPT_BY_BOOK] = enabled }

    suspend fun setHomeModuleOrder(order: List<String>) =
        edit { it[Keys.HOME_MODULE_ORDER] = order.joinToString(",") }

    suspend fun setHomeHiddenModules(hidden: List<String>) = edit { prefs ->
        if (hidden.isEmpty()) {
            prefs.remove(Keys.HOME_HIDDEN_MODULES)
        } else {
            prefs[Keys.HOME_HIDDEN_MODULES] = hidden.joinToString(",")
        }
    }

    /** 恢复首页默认顺序并显示全部模块 */
    suspend fun resetHomeLayout() = edit { prefs ->
        prefs.remove(Keys.HOME_MODULE_ORDER)
        prefs.remove(Keys.HOME_HIDDEN_MODULES)
    }

    suspend fun setButtonSoundEnabled(enabled: Boolean) =
        edit { it[Keys.BUTTON_SOUND_ENABLED] = enabled }

    suspend fun setButtonHapticEnabled(enabled: Boolean) =
        edit { it[Keys.BUTTON_HAPTIC_ENABLED] = enabled }

    suspend fun setAutoBackupEnabled(enabled: Boolean) = edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }

    suspend fun setBackupFolderUri(uri: String?) = edit {
        if (uri == null) it.remove(Keys.BACKUP_FOLDER_URI) else it[Keys.BACKUP_FOLDER_URI] = uri
    }

    suspend fun setBackupIntervalHours(hours: Int) = edit { it[Keys.BACKUP_INTERVAL_HOURS] = hours }

    suspend fun setNotificationsEnabled(enabled: Boolean) = edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }

    suspend fun setNotificationPromptShown(shown: Boolean) =
        edit { it[Keys.NOTIFICATION_PROMPT_SHOWN] = shown }

    suspend fun setMakeupWindowDays(days: Int) = edit { it[Keys.MAKEUP_WINDOW_DAYS] = days }

    suspend fun setDefaultRemindMinutes(minutes: Int) = edit { it[Keys.DEFAULT_REMIND_MINUTES] = minutes }

    suspend fun setPreciseAlarmPrompted(prompted: Boolean) = edit { it[Keys.PRECISE_ALARM_PROMPTED] = prompted }

    suspend fun setFocusDurationMinutes(minutes: Int) =
        edit { it[Keys.FOCUS_DURATION_MINUTES] = minutes.coerceIn(5, 120) }

    suspend fun setShortBreakMinutes(minutes: Int) =
        edit { it[Keys.SHORT_BREAK_MINUTES] = minutes.coerceIn(1, 30) }

    suspend fun setLongBreakMinutes(minutes: Int) =
        edit { it[Keys.LONG_BREAK_MINUTES] = minutes.coerceIn(5, 60) }

    suspend fun setPomodorosBeforeLongBreak(count: Int) =
        edit { it[Keys.POMODOROS_BEFORE_LONG_BREAK] = count.coerceIn(2, 8) }

    suspend fun setAutoStartBreak(enabled: Boolean) =
        edit { it[Keys.AUTO_START_BREAK] = enabled }

    suspend fun setFocusKeepScreenOn(enabled: Boolean) =
        edit { it[Keys.FOCUS_KEEP_SCREEN_ON] = enabled }

    suspend fun setFocusVibrate(enabled: Boolean) =
        edit { it[Keys.FOCUS_VIBRATE] = enabled }

    suspend fun setFocusNoise(value: String) = edit { it[Keys.FOCUS_NOISE] = value }

    suspend fun setWeightUnit(value: String) = edit { it[Keys.WEIGHT_UNIT] = value }

    suspend fun setHeightCm(cm: Int?) = edit {
        if (cm == null) it.remove(Keys.HEIGHT_CM) else it[Keys.HEIGHT_CM] = cm
    }

    suspend fun setTargetWeightGram(value: Int?) = edit {
        it.remove(Keys.TARGET_WEIGHT_DECI_KG)
        if (value == null) {
            it.remove(Keys.TARGET_WEIGHT_GRAM)
        } else {
            it[Keys.TARGET_WEIGHT_GRAM] = value
        }
    }

    /** 从备份恢复全部设置，一次性写入，避免中间状态被界面读到 */
    suspend fun restore(settings: AppSettings) = edit { prefs ->
        prefs[Keys.THEME_PRESET] = settings.themePreset.coerceIn(0, AppSettings.THEME_PRESET_COUNT - 1)
        prefs[Keys.THEME_PRESET_V2] = true
        prefs[Keys.DARK_MODE] = settings.darkMode.name
        prefs[Keys.DYNAMIC_COLOR] = settings.dynamicColor
        prefs[Keys.LAUNCH_TAB] = settings.launchTab.name
        prefs[Keys.READING_GRID_MODE] = settings.readingGridMode
        prefs[Keys.EXCERPT_BY_BOOK] = settings.excerptByBook
        prefs[Keys.HOME_MODULE_ORDER] = settings.homeModuleOrder.joinToString(",")
        if (settings.homeHiddenModules.isEmpty()) {
            prefs.remove(Keys.HOME_HIDDEN_MODULES)
        } else {
            prefs[Keys.HOME_HIDDEN_MODULES] = settings.homeHiddenModules.joinToString(",")
        }
        prefs[Keys.BUTTON_SOUND_ENABLED] = settings.buttonSoundEnabled
        prefs[Keys.BUTTON_HAPTIC_ENABLED] = settings.buttonHapticEnabled
        prefs[Keys.AUTO_BACKUP_ENABLED] = settings.autoBackupEnabled
        if (settings.backupFolderUri == null) {
            prefs.remove(Keys.BACKUP_FOLDER_URI)
        } else {
            prefs[Keys.BACKUP_FOLDER_URI] = settings.backupFolderUri
        }
        prefs[Keys.BACKUP_INTERVAL_HOURS] = settings.backupIntervalHours
        prefs[Keys.NOTIFICATIONS_ENABLED] = settings.notificationsEnabled
        prefs[Keys.NOTIFICATION_PROMPT_SHOWN] = settings.notificationPromptShown
        prefs[Keys.MAKEUP_WINDOW_DAYS] = settings.makeupWindowDays
        prefs[Keys.DEFAULT_REMIND_MINUTES] = settings.defaultRemindMinutes
        prefs[Keys.PRECISE_ALARM_PROMPTED] = settings.preciseAlarmPrompted
        prefs[Keys.FOCUS_DURATION_MINUTES] = settings.focusDurationMinutes
        prefs[Keys.SHORT_BREAK_MINUTES] = settings.shortBreakMinutes
        prefs[Keys.LONG_BREAK_MINUTES] = settings.longBreakMinutes
        prefs[Keys.POMODOROS_BEFORE_LONG_BREAK] = settings.pomodorosBeforeLongBreak
        prefs[Keys.AUTO_START_BREAK] = settings.autoStartBreak
        prefs[Keys.FOCUS_KEEP_SCREEN_ON] = settings.focusKeepScreenOn
        prefs[Keys.FOCUS_VIBRATE] = settings.focusVibrate
        prefs[Keys.FOCUS_NOISE] = settings.focusNoise
        prefs[Keys.WEIGHT_UNIT] = settings.weightUnit
        if (settings.heightCm == null) {
            prefs.remove(Keys.HEIGHT_CM)
        } else {
            prefs[Keys.HEIGHT_CM] = settings.heightCm
        }
        prefs.remove(Keys.TARGET_WEIGHT_DECI_KG)
        if (settings.targetWeightGram == null) {
            prefs.remove(Keys.TARGET_WEIGHT_GRAM)
        } else {
            prefs[Keys.TARGET_WEIGHT_GRAM] = settings.targetWeightGram
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }

    private object Keys {
        val THEME_PRESET = intPreferencesKey("theme_preset")
        val THEME_PRESET_V2 = booleanPreferencesKey("theme_preset_v2")
        val DARK_MODE = stringPreferencesKey("dark_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val LAUNCH_TAB = stringPreferencesKey("launch_tab")
        val READING_GRID_MODE = booleanPreferencesKey("reading_grid_mode")
        val EXCERPT_BY_BOOK = booleanPreferencesKey("excerpt_by_book")
        val HOME_MODULE_ORDER = stringPreferencesKey("home_module_order")
        val HOME_HIDDEN_MODULES = stringPreferencesKey("home_hidden_modules")
        val BUTTON_SOUND_ENABLED = booleanPreferencesKey("button_sound_enabled")
        val BUTTON_HAPTIC_ENABLED = booleanPreferencesKey("button_haptic_enabled")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_uri")
        val BACKUP_INTERVAL_HOURS = intPreferencesKey("backup_interval_hours")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
        val MAKEUP_WINDOW_DAYS = intPreferencesKey("makeup_window_days")
        val DEFAULT_REMIND_MINUTES = intPreferencesKey("default_remind_minutes")
        val PRECISE_ALARM_PROMPTED = booleanPreferencesKey("precise_alarm_prompted")
        val FOCUS_DURATION_MINUTES = intPreferencesKey("focus_duration_minutes")
        val SHORT_BREAK_MINUTES = intPreferencesKey("short_break_minutes")
        val LONG_BREAK_MINUTES = intPreferencesKey("long_break_minutes")
        val POMODOROS_BEFORE_LONG_BREAK = intPreferencesKey("pomodoros_before_long_break")
        val AUTO_START_BREAK = booleanPreferencesKey("auto_start_break")
        val FOCUS_KEEP_SCREEN_ON = booleanPreferencesKey("focus_keep_screen_on")
        val FOCUS_VIBRATE = booleanPreferencesKey("focus_vibrate")
        val FOCUS_NOISE = stringPreferencesKey("focus_noise")
        val WEIGHT_UNIT = stringPreferencesKey("weight_unit")
        val HEIGHT_CM = intPreferencesKey("height_cm")
        val TARGET_WEIGHT_GRAM = intPreferencesKey("target_weight_gram")

        /** 旧版以 0.1kg 保存的目标体重，仅用于读取兼容 */
        val TARGET_WEIGHT_DECI_KG = intPreferencesKey("target_weight_deci_kg")
    }
}
