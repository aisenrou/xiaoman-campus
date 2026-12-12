package com.xiaoman.campus.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xiaoman.campus.data.model.DEFAULT_ACCOUNTS
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppSettings(
    val userNickname: String = "同学",
    val aiNickname: String = "小满",
    val monthAllowance: Double = 1500.0,
    val allowanceDay: Int = 1,
    val allowanceAutoRecord: Boolean = true,
    val monthlyBudget: Double = 1500.0,
    val categoryBudgets: Map<String, Double> = emptyMap(),
    val accounts: List<String> = DEFAULT_ACCOUNTS,
    val semesterStart: String = "",
    val totalWeeks: Int = 20,
    val lockEnabled: Boolean = false,
    val lockType: String = "pin",
    val lockHash: String = "",
    val lockSalt: String = "",
    val lockTimeoutSec: Int = 300,
    val aiBaseUrl: String = "https://api.openai.com/v1",
    val aiApiKey: String = "",
    val aiModel: String = "gpt-4o-mini",
    val aiProtocol: String = "openai",
    val aiCustomEndpoint: String = "",
    val aiCustomHeaders: String = "",
    val aiCustomExtraBody: String = "",
    val aiCustomResponsePath: String = "choices.0.message.content",
    val aiTemperature: Float = 0.8f,
    val maxReplyTokens: Int = 900,
    val proactiveEnabled: Boolean = false,
    val proactiveIntervalMin: Int = 60,
    val chatterMode: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val autoBackupEnabled: Boolean = true,
    val autoBackupHour: Int = 22,
    val autoBackupKeep: Int = 7,
    val lastBackupTime: Long = 0L,
    val backupIncludeApiKey: Boolean = false,
    val calorieTarget: Double = 2000.0,
    val vitaminAlertsEnabled: Boolean = true,
    val firstOpen: Long = 0L,
    val lastProactiveTime: Long = 0L,
    val chatContextEnabled: Boolean = true,
    val aiSystemExtra: String = "",
    val onboarded: Boolean = false,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val weatherCity: String = "",
    val weatherLat: Double = 0.0,
    val weatherLon: Double = 0.0,
    val weatherCache: String = "",
    val weatherCacheAt: Long = 0L,
    val eduUrl: String = "",
    val chatDataEnabled: Boolean = true,
    val chatAutoWrite: Boolean = true,
    val memoryAutoExtract: Boolean = true,
    val memoryLevel: String = "summary", // full / summary / digest
    val maxMode: Boolean = false,
    val classReminderEnabled: Boolean = false,
    val notificationLedgerEnabled: Boolean = false,
    val notificationLedgerAutoConfirm: Boolean = false,
    val lastClassNotice: String = "",
    val heightCm: Double = 0.0,
    val weightKg: Double = 0.0,
    val age: Int = 0,
    val gender: String = "male",
    val activityLevel: String = "moderate",
    val sectionTimes: String = "",
    val specialPeriods: String = "",
    val uiTheme: String = "warm",
    val darkFollowSystem: Boolean = true,
    val darkMode: Boolean = false,
    val aiAvatarPath: String = "",
    val userAvatarPath: String = "",
    val homeBackgroundPath: String = "",
    val healthManualSnapshot: String = "",
    val visionEnabled: Boolean = false,
    val visionUseMain: Boolean = true,
    val visionBaseUrl: String = "",
    val visionApiKey: String = "",
    val visionModel: String = "",
    val voiceInputEnabled: Boolean = false,
    val voiceUseMain: Boolean = false,
    val voiceBaseUrl: String = "",
    val voiceApiKey: String = "",
    val voiceModel: String = "whisper-1",
    val developerMode: Boolean = false,
    val externalPromptEnabled: Boolean = false,
    val externalPrompt: String = "",
    val builtinPromptOverride: String = ""
) {
    val aiConfigured: Boolean
        get() = aiApiKey.isNotBlank() && aiModel.isNotBlank() && (aiBaseUrl.isNotBlank() || aiCustomEndpoint.isNotBlank())

    fun todayLabel(): String = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())
}

object SK {
    val USER_NICKNAME = stringPreferencesKey("user_nickname")
    val AI_NICKNAME = stringPreferencesKey("ai_nickname")
    val MONTH_ALLOWANCE = doublePreferencesKey("month_allowance")
    val ALLOWANCE_DAY = intPreferencesKey("allowance_day")
    val ALLOWANCE_AUTO = booleanPreferencesKey("allowance_auto")
    val MONTHLY_BUDGET = doublePreferencesKey("monthly_budget")
    val CATEGORY_BUDGETS = stringPreferencesKey("category_budgets")
    val ACCOUNTS = stringPreferencesKey("accounts")
    val SEMESTER_START = stringPreferencesKey("semester_start")
    val TOTAL_WEEKS = intPreferencesKey("total_weeks")
    val LOCK_ENABLED = booleanPreferencesKey("lock_enabled")
    val LOCK_TYPE = stringPreferencesKey("lock_type")
    val LOCK_HASH = stringPreferencesKey("lock_hash")
    val LOCK_SALT = stringPreferencesKey("lock_salt")
    val LOCK_TIMEOUT = intPreferencesKey("lock_timeout")
    val AI_BASE_URL = stringPreferencesKey("ai_base_url")
    val AI_API_KEY = stringPreferencesKey("ai_api_key")
    val AI_MODEL = stringPreferencesKey("ai_model")
    val AI_PROTOCOL = stringPreferencesKey("ai_protocol")
    val AI_CUSTOM_ENDPOINT = stringPreferencesKey("ai_custom_endpoint")
    val AI_CUSTOM_HEADERS = stringPreferencesKey("ai_custom_headers")
    val AI_CUSTOM_EXTRA_BODY = stringPreferencesKey("ai_custom_extra_body")
    val AI_CUSTOM_RESPONSE_PATH = stringPreferencesKey("ai_custom_response_path")
    val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
    val MAX_REPLY_TOKENS = intPreferencesKey("max_reply_tokens")
    val PROACTIVE_ENABLED = booleanPreferencesKey("proactive_enabled")
    val PROACTIVE_INTERVAL = intPreferencesKey("proactive_interval")
    val CHATTER_MODE = booleanPreferencesKey("chatter_mode")
    val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
    val AUTO_BACKUP = booleanPreferencesKey("auto_backup")
    val AUTO_BACKUP_HOUR = intPreferencesKey("auto_backup_hour")
    val AUTO_BACKUP_KEEP = intPreferencesKey("auto_backup_keep")
    val LAST_BACKUP_TIME = longPreferencesKey("last_backup_time")
    val BACKUP_INCLUDE_API_KEY = booleanPreferencesKey("backup_include_api_key")
    val CALORIE_TARGET = doublePreferencesKey("calorie_target")
    val VITAMIN_ALERTS = booleanPreferencesKey("vitamin_alerts")
    val FIRST_OPEN = longPreferencesKey("first_open")
    val LAST_PROACTIVE_TIME = longPreferencesKey("last_proactive_time")
    val CHAT_CONTEXT = booleanPreferencesKey("chat_context")
    val AI_SYSTEM_EXTRA = stringPreferencesKey("ai_system_extra")
    val ONBOARDED = booleanPreferencesKey("onboarded")
    val POMODORO_FOCUS_MIN = intPreferencesKey("pomodoro_focus_min")
    val POMODORO_BREAK_MIN = intPreferencesKey("pomodoro_break_min")
    val WEATHER_CITY = stringPreferencesKey("weather_city")
    val WEATHER_LAT = doublePreferencesKey("weather_lat")
    val WEATHER_LON = doublePreferencesKey("weather_lon")
    val WEATHER_CACHE = stringPreferencesKey("weather_cache")
    val WEATHER_CACHE_AT = longPreferencesKey("weather_cache_at")
    val EDU_URL = stringPreferencesKey("edu_url")
    val CHAT_DATA_ENABLED = booleanPreferencesKey("chat_data_enabled")
    val CHAT_AUTO_WRITE = booleanPreferencesKey("chat_auto_write")
    val MEMORY_AUTO = booleanPreferencesKey("memory_auto")
    val MEMORY_LEVEL = stringPreferencesKey("memory_level")
    val MAX_MODE = booleanPreferencesKey("max_mode")
    val CLASS_REMINDER = booleanPreferencesKey("class_reminder")
    val NOTIFICATION_LEDGER = booleanPreferencesKey("notification_ledger")
    val NOTIFICATION_LEDGER_AUTO = booleanPreferencesKey("notification_ledger_auto")
    val LAST_CLASS_NOTICE = stringPreferencesKey("last_class_notice")
    val HEIGHT_CM = doublePreferencesKey("height_cm")
    val WEIGHT_KG = doublePreferencesKey("weight_kg")
    val AGE = intPreferencesKey("age")
    val GENDER = stringPreferencesKey("gender")
    val ACTIVITY_LEVEL = stringPreferencesKey("activity_level")
    val SECTION_TIMES = stringPreferencesKey("section_times")
    val SPECIAL_PERIODS = stringPreferencesKey("special_periods")
    val UI_THEME = stringPreferencesKey("ui_theme")
    val DARK_FOLLOW_SYSTEM = booleanPreferencesKey("dark_follow_system")
    val DARK_MODE = booleanPreferencesKey("dark_mode")
    val AI_AVATAR_PATH = stringPreferencesKey("ai_avatar_path")
    val USER_AVATAR_PATH = stringPreferencesKey("user_avatar_path")
    val HOME_BACKGROUND_PATH = stringPreferencesKey("home_background_path")
    val HEALTH_MANUAL_SNAPSHOT = stringPreferencesKey("health_manual_snapshot")
    val VISION_ENABLED = booleanPreferencesKey("vision_enabled")
    val VISION_USE_MAIN = booleanPreferencesKey("vision_use_main")
    val VISION_BASE_URL = stringPreferencesKey("vision_base_url")
    val VISION_API_KEY = stringPreferencesKey("vision_api_key")
    val VISION_MODEL = stringPreferencesKey("vision_model")
    val VOICE_INPUT_ENABLED = booleanPreferencesKey("voice_input_enabled")
    val VOICE_USE_MAIN = booleanPreferencesKey("voice_use_main")
    val VOICE_BASE_URL = stringPreferencesKey("voice_base_url")
    val VOICE_API_KEY = stringPreferencesKey("voice_api_key")
    val VOICE_MODEL = stringPreferencesKey("voice_model")
    val DEVELOPER_MODE = booleanPreferencesKey("developer_mode")
    val EXTERNAL_PROMPT_ENABLED = booleanPreferencesKey("external_prompt_enabled")
    val EXTERNAL_PROMPT = stringPreferencesKey("external_prompt")
    val BUILTIN_PROMPT_OVERRIDE = stringPreferencesKey("builtin_prompt_override")
}

private val Context.dataStore by preferencesDataStore(name = "xiaoman_settings")

class SettingsStore(private val context: Context) {

    val flow: Flow<AppSettings> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw e
            AppLogger.e("Settings", "读取设置失败", e)
        }
        .map { it.toSettings() }

    suspend fun current(): AppSettings = flow.first()

    /**
     * 1.4.2 之前没有 onboarding 标记：
     * 已有 firstOpen 的是老用户，直接跳过引导；全新安装则进入分步引导。
     */
    suspend fun prepareOnboardingFlag() {
        context.dataStore.edit { p ->
            if (p[SK.ONBOARDED] == null) {
                // 老版本可能没写过 FIRST_OPEN，用其它已有设置判断是不是老用户。
                val hasHistory = (p[SK.FIRST_OPEN] ?: 0L) > 0L ||
                    p[SK.USER_NICKNAME] != null || p[SK.AI_NICKNAME] != null ||
                    p[SK.AI_API_KEY] != null || p[SK.SEMESTER_START] != null ||
                    p[SK.MONTH_ALLOWANCE] != null || p[SK.UI_THEME] != null ||
                    p[SK.CALORIE_TARGET] != null || p[SK.WEATHER_CITY] != null
                p[SK.ONBOARDED] = hasHistory
            }
            if ((p[SK.FIRST_OPEN] ?: 0L) == 0L) {
                p[SK.FIRST_OPEN] = System.currentTimeMillis()
            }
            // 老版本选「夜墨」的用户本来就在用深色，升级后继续保持深色。
            if (p[SK.UI_THEME] == "night" && p[SK.DARK_FOLLOW_SYSTEM] == null) {
                p[SK.DARK_FOLLOW_SYSTEM] = false
                p[SK.DARK_MODE] = true
            }
        }
    }

    suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }

    suspend fun setString(key: Preferences.Key<String>, value: String) = edit { it[key] = value }
    suspend fun setInt(key: Preferences.Key<Int>, value: Int) = edit { it[key] = value }
    suspend fun setLong(key: Preferences.Key<Long>, value: Long) = edit { it[key] = value }
    suspend fun setBool(key: Preferences.Key<Boolean>, value: Boolean) = edit { it[key] = value }
    suspend fun setDouble(key: Preferences.Key<Double>, value: Double) = edit { it[key] = value }
    suspend fun setFloat(key: Preferences.Key<Float>, value: Float) = edit { it[key] = value }

    suspend fun setCategoryBudgets(map: Map<String, Double>) {
        val json = org.json.JSONObject().apply { map.forEach { (k, v) -> put(k, v) } }.toString()
        setString(SK.CATEGORY_BUDGETS, json)
    }

    suspend fun setAccounts(list: List<String>) {
        setString(SK.ACCOUNTS, JSONArray(list).toString())
    }

    private fun Preferences.toSettings(): AppSettings {
        val budgetsRaw = this[SK.CATEGORY_BUDGETS] ?: "{}"
        val budgets = runCatching {
            val obj = org.json.JSONObject(budgetsRaw)
            obj.keys().asSequence().associateWith { obj.optDouble(it, 0.0) }
        }.getOrDefault(emptyMap())
        val accounts = runCatching {
            val arr = JSONArray(this[SK.ACCOUNTS] ?: JSONArray(DEFAULT_ACCOUNTS).toString())
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(DEFAULT_ACCOUNTS)
        return AppSettings(
            userNickname = this[SK.USER_NICKNAME] ?: "同学",
            aiNickname = this[SK.AI_NICKNAME] ?: "小满",
            monthAllowance = this[SK.MONTH_ALLOWANCE] ?: 1500.0,
            allowanceDay = (this[SK.ALLOWANCE_DAY] ?: 1).coerceIn(1, 28),
            allowanceAutoRecord = this[SK.ALLOWANCE_AUTO] ?: true,
            monthlyBudget = this[SK.MONTHLY_BUDGET] ?: 1500.0,
            categoryBudgets = budgets,
            accounts = accounts.ifEmpty { DEFAULT_ACCOUNTS },
            semesterStart = this[SK.SEMESTER_START] ?: "",
            totalWeeks = this[SK.TOTAL_WEEKS] ?: 20,
            lockEnabled = this[SK.LOCK_ENABLED] ?: false,
            lockType = this[SK.LOCK_TYPE] ?: "pin",
            lockHash = this[SK.LOCK_HASH] ?: "",
            lockSalt = this[SK.LOCK_SALT] ?: "",
            lockTimeoutSec = this[SK.LOCK_TIMEOUT] ?: 300,
            aiBaseUrl = this[SK.AI_BASE_URL] ?: "https://api.openai.com/v1",
            aiApiKey = this[SK.AI_API_KEY] ?: "",
            aiModel = this[SK.AI_MODEL] ?: "gpt-4o-mini",
            aiProtocol = this[SK.AI_PROTOCOL] ?: "openai",
            aiCustomEndpoint = this[SK.AI_CUSTOM_ENDPOINT] ?: "",
            aiCustomHeaders = this[SK.AI_CUSTOM_HEADERS] ?: "",
            aiCustomExtraBody = this[SK.AI_CUSTOM_EXTRA_BODY] ?: "",
            aiCustomResponsePath = this[SK.AI_CUSTOM_RESPONSE_PATH] ?: "choices.0.message.content",
            aiTemperature = this[SK.AI_TEMPERATURE] ?: 0.8f,
            maxReplyTokens = (this[SK.MAX_REPLY_TOKENS] ?: 900).coerceIn(100, 7000),
            proactiveEnabled = this[SK.PROACTIVE_ENABLED] ?: false,
            proactiveIntervalMin = (this[SK.PROACTIVE_INTERVAL] ?: 60).coerceAtLeast(10),
            chatterMode = this[SK.CHATTER_MODE] ?: false,
            notificationsEnabled = this[SK.NOTIFICATIONS_ENABLED] ?: false,
            autoBackupEnabled = this[SK.AUTO_BACKUP] ?: true,
            autoBackupHour = (this[SK.AUTO_BACKUP_HOUR] ?: 22).coerceIn(0, 23),
            autoBackupKeep = (this[SK.AUTO_BACKUP_KEEP] ?: 7).coerceIn(1, 30),
            lastBackupTime = this[SK.LAST_BACKUP_TIME] ?: 0L,
            backupIncludeApiKey = this[SK.BACKUP_INCLUDE_API_KEY] ?: false,
            calorieTarget = this[SK.CALORIE_TARGET] ?: 2000.0,
            vitaminAlertsEnabled = this[SK.VITAMIN_ALERTS] ?: true,
            firstOpen = this[SK.FIRST_OPEN] ?: 0L,
            lastProactiveTime = this[SK.LAST_PROACTIVE_TIME] ?: 0L,
            chatContextEnabled = this[SK.CHAT_CONTEXT] ?: true,
            aiSystemExtra = this[SK.AI_SYSTEM_EXTRA] ?: "",
            onboarded = this[SK.ONBOARDED] ?: false,
            pomodoroFocusMinutes = (this[SK.POMODORO_FOCUS_MIN] ?: 25).coerceIn(1, 180),
            pomodoroBreakMinutes = (this[SK.POMODORO_BREAK_MIN] ?: 5).coerceIn(1, 60),
            weatherCity = this[SK.WEATHER_CITY] ?: "",
            weatherLat = this[SK.WEATHER_LAT] ?: 0.0,
            weatherLon = this[SK.WEATHER_LON] ?: 0.0,
            weatherCache = this[SK.WEATHER_CACHE] ?: "",
            weatherCacheAt = this[SK.WEATHER_CACHE_AT] ?: 0L,
            eduUrl = this[SK.EDU_URL] ?: "",
            chatDataEnabled = this[SK.CHAT_DATA_ENABLED] ?: true,
            chatAutoWrite = this[SK.CHAT_AUTO_WRITE] ?: true,
            memoryAutoExtract = this[SK.MEMORY_AUTO] ?: true,
            memoryLevel = (this[SK.MEMORY_LEVEL] ?: "summary").let {
                if (it in setOf("full", "summary", "digest")) it else "summary"
            },
            maxMode = this[SK.MAX_MODE] ?: false,
            classReminderEnabled = this[SK.CLASS_REMINDER] ?: false,
            notificationLedgerEnabled = this[SK.NOTIFICATION_LEDGER] ?: false,
            notificationLedgerAutoConfirm = this[SK.NOTIFICATION_LEDGER_AUTO] ?: false,
            lastClassNotice = this[SK.LAST_CLASS_NOTICE] ?: "",
            heightCm = this[SK.HEIGHT_CM] ?: 0.0,
            weightKg = this[SK.WEIGHT_KG] ?: 0.0,
            age = this[SK.AGE] ?: 0,
            gender = this[SK.GENDER] ?: "male",
            activityLevel = this[SK.ACTIVITY_LEVEL] ?: "moderate",
            sectionTimes = this[SK.SECTION_TIMES] ?: "",
            specialPeriods = this[SK.SPECIAL_PERIODS] ?: "",
            uiTheme = (this[SK.UI_THEME] ?: "warm").let {
                if (it in setOf("warm", "mist", "night")) it else "warm"
            },
            darkFollowSystem = this[SK.DARK_FOLLOW_SYSTEM] ?: true,
            darkMode = this[SK.DARK_MODE] ?: false,
            aiAvatarPath = this[SK.AI_AVATAR_PATH] ?: "",
            userAvatarPath = this[SK.USER_AVATAR_PATH] ?: "",
            homeBackgroundPath = this[SK.HOME_BACKGROUND_PATH] ?: "",
            healthManualSnapshot = this[SK.HEALTH_MANUAL_SNAPSHOT] ?: "",
            visionEnabled = this[SK.VISION_ENABLED] ?: false,
            visionUseMain = this[SK.VISION_USE_MAIN] ?: true,
            visionBaseUrl = this[SK.VISION_BASE_URL] ?: "",
            visionApiKey = this[SK.VISION_API_KEY] ?: "",
            visionModel = this[SK.VISION_MODEL] ?: "",
            voiceInputEnabled = this[SK.VOICE_INPUT_ENABLED] ?: false,
            voiceUseMain = this[SK.VOICE_USE_MAIN] ?: false,
            voiceBaseUrl = this[SK.VOICE_BASE_URL] ?: "",
            voiceApiKey = this[SK.VOICE_API_KEY] ?: "",
            voiceModel = this[SK.VOICE_MODEL] ?: "whisper-1",
            developerMode = this[SK.DEVELOPER_MODE] ?: false,
            externalPromptEnabled = this[SK.EXTERNAL_PROMPT_ENABLED] ?: false,
            externalPrompt = this[SK.EXTERNAL_PROMPT] ?: "",
            builtinPromptOverride = this[SK.BUILTIN_PROMPT_OVERRIDE] ?: ""
        )
    }
}
