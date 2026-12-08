package com.xiaoman.campus.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.xiaoman.campus.data.db.AppDatabase
import com.xiaoman.campus.data.db.AutoLedgerCandidateEntity
import com.xiaoman.campus.data.db.ChatActionEntity
import com.xiaoman.campus.data.db.ChatMessageEntity
import com.xiaoman.campus.data.db.CountdownEntity
import com.xiaoman.campus.data.db.CourseEntity
import com.xiaoman.campus.data.db.CustomFoodEntity
import com.xiaoman.campus.data.db.DiaryEntity
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.db.MemoryEntity
import com.xiaoman.campus.data.db.NoteEntity
import com.xiaoman.campus.data.db.PomodoroSessionEntity
import com.xiaoman.campus.data.db.ScheduleExceptionEntity
import com.xiaoman.campus.data.db.TodoEntity
import com.xiaoman.campus.data.db.BodyMetricEntity
import com.xiaoman.campus.data.db.SocialLedgerEntity
import com.xiaoman.campus.data.db.SupplementLogEntity
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.db.WaterLogEntity
import com.xiaoman.campus.data.db.XiaomanDiaryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupSettings(
    val userNickname: String = "同学",
    val aiNickname: String = "小满",
    val monthAllowance: Double = 1500.0,
    val allowanceDay: Int = 1,
    val allowanceAutoRecord: Boolean = true,
    val monthlyBudget: Double = 1500.0,
    val categoryBudgets: Map<String, Double> = emptyMap(),
    val accounts: List<String> = emptyList(),
    val semesterStart: String = "",
    val totalWeeks: Int = 20,
    val aiBaseUrl: String = "",
    val aiModel: String = "",
    val aiProtocol: String = "openai",
    val aiCustomEndpoint: String = "",
    val aiCustomResponsePath: String = "choices.0.message.content",
    val aiCustomExtraBody: String = "",
    val aiTemperature: Float = 0.8f,
    val maxReplyTokens: Int = 900,
    val proactiveEnabled: Boolean = false,
    val proactiveIntervalMin: Int = 60,
    val chatterMode: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val autoBackupEnabled: Boolean = true,
    val autoBackupHour: Int = 22,
    val autoBackupKeep: Int = 7,
    val calorieTarget: Double = 2000.0,
    val vitaminAlertsEnabled: Boolean = true,
    val chatContextEnabled: Boolean = true,
    val aiSystemExtra: String = "",
    val firstOpen: Long = 0L,
    val aiApiKey: String? = null,
    val aiCustomHeaders: String? = null,
    val pomodoroFocusMinutes: Int = 25,
    val pomodoroBreakMinutes: Int = 5,
    val weatherCity: String = "",
    val weatherLat: Double = 0.0,
    val weatherLon: Double = 0.0,
    val eduUrl: String = "",
    val chatDataEnabled: Boolean = true,
    val chatAutoWrite: Boolean = true,
    val memoryAutoExtract: Boolean = true,
    val memoryLevel: String = "summary",
    val maxMode: Boolean = false,
    val classReminderEnabled: Boolean = false,
    val notificationLedgerEnabled: Boolean = false,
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
    val visionEnabled: Boolean = false,
    val visionUseMain: Boolean = true,
    val visionBaseUrl: String = "",
    val visionModel: String = "",
    val visionApiKey: String? = null,
    val developerMode: Boolean = false,
    val externalPromptEnabled: Boolean = false,
    val externalPrompt: String = "",
    val builtinPromptOverride: String = ""
)

@Serializable
data class BackupPayload(
    val app: String = "xiaoman",
    val version: Int = 1,
    val createdAt: Long = System.currentTimeMillis(),
    val transactions: List<TransactionEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val diaries: List<DiaryEntity> = emptyList(),
    val customFoods: List<CustomFoodEntity> = emptyList(),
    val meals: List<MealEntryEntity> = emptyList(),
    val courses: List<CourseEntity> = emptyList(),
    val chatMessages: List<ChatMessageEntity> = emptyList(),
    val waterLogs: List<WaterLogEntity> = emptyList(),
    val scheduleExceptions: List<ScheduleExceptionEntity> = emptyList(),
    val pomodoroSessions: List<PomodoroSessionEntity> = emptyList(),
    val todos: List<TodoEntity> = emptyList(),
    val memories: List<MemoryEntity> = emptyList(),
    val chatActions: List<ChatActionEntity> = emptyList(),
    val xiaomanDiaries: List<XiaomanDiaryEntity> = emptyList(),
    val bodyMetrics: List<BodyMetricEntity> = emptyList(),
    val supplementLogs: List<SupplementLogEntity> = emptyList(),
    val socialLedger: List<SocialLedgerEntity> = emptyList(),
    val autoLedgerCandidates: List<AutoLedgerCandidateEntity> = emptyList(),
    val countdowns: List<CountdownEntity> = emptyList(),
    val settings: BackupSettings? = null
)

data class ImportReport(
    val transactions: Int,
    val notes: Int,
    val diaries: Int,
    val meals: Int,
    val courses: Int,
    val chatMessages: Int,
    val settingsRestored: Boolean,
    val backupFileName: String
) {
    fun summary(): String = "账本 $transactions 条、日记 $diaries 篇、便签 $notes 条、饮食 $meals 条、课程 $courses 门、聊天 $chatMessages 条"
}

class BackupManager(
    private val context: Context,
    private val db: AppDatabase,
    private val settingsStore: SettingsStore
) {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val backupDir: File get() = File(context.filesDir, "backups").apply { mkdirs() }

    suspend fun createBackup(
        includeApiKey: Boolean? = null,
        fileNameHint: String? = null,
        silent: Boolean = false
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = settingsStore.current()
            val includeKey = includeApiKey ?: settings.backupIncludeApiKey
            val transactions = db.transactionDao().getAll()
            val notes = db.noteDao().getAll()
            val diaries = db.diaryDao().getAll()
            val customFoods = db.customFoodDao().getAll()
            val meals = db.mealDao().getAll()
            val courses = db.courseDao().getAll()
            val chats = db.chatDao().getAll()
            val waters = db.waterDao().getAll()
            val scheduleExceptions = db.scheduleExceptionDao().getAll()
            val pomodoroSessions = db.pomodoroDao().getAll()
            val todos = db.todoDao().getAll()
            val memories = db.memoryDao().getAll()
            val chatActions = db.chatActionDao().getAll()
            val xiaomanDiaries = db.xiaomanDiaryDao().getAll()
            val bodyMetrics = db.bodyMetricDao().getAll()
            val supplementLogs = db.supplementLogDao().getAll()
            val socialLedger = db.socialLedgerDao().getAll()
            val autoLedgerCandidates = db.autoLedgerDao().getAll()
            val countdowns = db.countdownDao().getAll()
            val payload = BackupPayload(
                transactions = transactions, notes = notes, diaries = diaries, customFoods = customFoods,
                meals = meals, courses = courses, chatMessages = chats, waterLogs = waters,
                scheduleExceptions = scheduleExceptions, pomodoroSessions = pomodoroSessions,
                todos = todos, memories = memories, chatActions = chatActions,
                xiaomanDiaries = xiaomanDiaries,
                bodyMetrics = bodyMetrics, supplementLogs = supplementLogs, socialLedger = socialLedger,
                autoLedgerCandidates = autoLedgerCandidates,
                countdowns = countdowns,
                settings = BackupSettings(
                    userNickname = settings.userNickname,
                    aiNickname = settings.aiNickname,
                    monthAllowance = settings.monthAllowance,
                    allowanceDay = settings.allowanceDay,
                    allowanceAutoRecord = settings.allowanceAutoRecord,
                    monthlyBudget = settings.monthlyBudget,
                    categoryBudgets = settings.categoryBudgets,
                    accounts = settings.accounts,
                    semesterStart = settings.semesterStart,
                    totalWeeks = settings.totalWeeks,
                    aiBaseUrl = settings.aiBaseUrl,
                    aiModel = settings.aiModel,
                    aiProtocol = settings.aiProtocol,
                    aiCustomEndpoint = settings.aiCustomEndpoint,
                    aiCustomResponsePath = settings.aiCustomResponsePath,
                    aiCustomExtraBody = settings.aiCustomExtraBody,
                    aiTemperature = settings.aiTemperature,
                    maxReplyTokens = settings.maxReplyTokens,
                    proactiveEnabled = settings.proactiveEnabled,
                    proactiveIntervalMin = settings.proactiveIntervalMin,
                    chatterMode = settings.chatterMode,
                    notificationsEnabled = settings.notificationsEnabled,
                    autoBackupEnabled = settings.autoBackupEnabled,
                    autoBackupHour = settings.autoBackupHour,
                    autoBackupKeep = settings.autoBackupKeep,
                    calorieTarget = settings.calorieTarget,
                    vitaminAlertsEnabled = settings.vitaminAlertsEnabled,
                    chatContextEnabled = settings.chatContextEnabled,
                    aiSystemExtra = settings.aiSystemExtra,
                    firstOpen = settings.firstOpen,
                    aiApiKey = if (includeKey) settings.aiApiKey else null,
                    aiCustomHeaders = if (includeKey) settings.aiCustomHeaders else null,
                    pomodoroFocusMinutes = settings.pomodoroFocusMinutes,
                    pomodoroBreakMinutes = settings.pomodoroBreakMinutes,
                    weatherCity = settings.weatherCity,
                    weatherLat = settings.weatherLat,
                    weatherLon = settings.weatherLon,
                    eduUrl = settings.eduUrl,
                    chatDataEnabled = settings.chatDataEnabled,
                    chatAutoWrite = settings.chatAutoWrite,
                    memoryAutoExtract = settings.memoryAutoExtract,
                    memoryLevel = settings.memoryLevel,
                    maxMode = settings.maxMode,
                    classReminderEnabled = settings.classReminderEnabled,
                    notificationLedgerEnabled = settings.notificationLedgerEnabled,
                    heightCm = settings.heightCm,
                    weightKg = settings.weightKg,
                    age = settings.age,
                    gender = settings.gender,
                    activityLevel = settings.activityLevel,
                    sectionTimes = settings.sectionTimes,
                    specialPeriods = settings.specialPeriods,
                    uiTheme = settings.uiTheme,
                    darkFollowSystem = settings.darkFollowSystem,
                    darkMode = settings.darkMode,
                    visionEnabled = settings.visionEnabled,
                    visionUseMain = settings.visionUseMain,
                    visionBaseUrl = settings.visionBaseUrl,
                    visionModel = settings.visionModel,
                    visionApiKey = settings.visionApiKey,
                    developerMode = settings.developerMode,
                    externalPromptEnabled = settings.externalPromptEnabled,
                    externalPrompt = settings.externalPrompt,
                    builtinPromptOverride = settings.builtinPromptOverride
                )
            )
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val name = fileNameHint ?: "xiaoman_backup_$stamp.zip"
            val file = File(backupDir, name)
            BufferedOutputStream(file.outputStream()).use { bos ->
                ZipOutputStream(bos).use { zip ->
                    fun put(name: String, content: String) {
                        zip.putNextEntry(ZipEntry(name))
                        zip.write(content.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                    }
                    put("data.json", json.encodeToString(payload))
                    put("账本.csv", buildCsv(transactions, meals))
                    put("饮食记录.csv", buildMealCsv(meals))
                    put("日记.md", buildDiaryMarkdown(diaries))
                    put("便签.md", buildNoteMarkdown(notes))
                    put("课表.csv", buildCourseCsv(courses))
                    put("说明.txt", "这是小满 App 导出的数据备份，数据完整保存在 data.json 中。\n导出时间：${DateUtils.formatFull(System.currentTimeMillis())}\n包含 API 密钥：${if (includeKey) "是" else "否"}\n")
                }
            }
            settingsStore.setLong(SK.LAST_BACKUP_TIME, System.currentTimeMillis())
            prune(settings.autoBackupKeep)
            AppLogger.i("Backup", "备份完成：${file.name} · ${file.length() / 1024} KB")
            file
        }.onFailure { AppLogger.e("Backup", "备份失败", it) }
    }

    suspend fun runAutoBackupIfNeeded(force: Boolean = false): File? {
        val settings = settingsStore.current()
        if (!settings.autoBackupEnabled) return null
        if (!force && System.currentTimeMillis() - settings.lastBackupTime < 20 * 3600_000L) return null
        return createBackup(silent = true).getOrNull()
    }

    fun listBackups(): List<File> =
        backupDir.listFiles()?.filter { it.extension == "zip" }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun deleteBackup(file: File): Boolean = file.delete()

    suspend fun exportTo(uri: Uri, file: File): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } ?: error("无法写入目标位置")
            AppLogger.i("Backup", "备份已导出到系统文件")
        }.onFailure { AppLogger.e("Backup", "导出备份失败", it) }
    }

    suspend fun importFrom(uri: Uri): Result<ImportReport> = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: error("无法读取这个文件")
            importStream(input)
        }.onFailure { AppLogger.e("Backup", "导入备份失败", it) }
    }

    suspend fun importFile(file: File): Result<ImportReport> = withContext(Dispatchers.IO) {
        runCatching { file.inputStream().use { importStream(it) } }
            .onFailure { AppLogger.e("Backup", "导入备份失败", it) }
    }

    private suspend fun importStream(input: InputStream): ImportReport {
        // 先做一份安全备份，导入错了还能回来
        createBackup(fileNameHint = "xiaoman_before_restore_${System.currentTimeMillis()}.zip", silent = true)
        var data: String? = null
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (entry.name == "data.json") {
                    data = zip.readBytes().toString(Charsets.UTF_8)
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val raw = data ?: error("压缩包里没有 data.json，可能不是小满的备份")
        val payload = json.decodeFromString<BackupPayload>(raw)
        db.withTransaction {
            db.transactionDao().clear()
            db.noteDao().clear()
            db.diaryDao().clear()
            db.customFoodDao().clear()
            db.mealDao().clear()
            db.courseDao().clear()
            db.chatDao().clear()
            db.waterDao().clear()
            db.scheduleExceptionDao().clear()
            db.pomodoroDao().clear()
            db.todoDao().clear()
            db.memoryDao().clear()
            db.chatActionDao().clear()
            db.xiaomanDiaryDao().clear()
            db.bodyMetricDao().clear()
            db.supplementLogDao().clear()
            db.socialLedgerDao().clear()
            db.autoLedgerDao().clear()
            db.countdownDao().clear()
            db.transactionDao().insertAll(payload.transactions)
            db.noteDao().insertAll(payload.notes)
            db.diaryDao().insertAll(payload.diaries)
            db.customFoodDao().insertAll(payload.customFoods)
            db.mealDao().insertAll(payload.meals)
            db.courseDao().insertAll(payload.courses)
            db.chatDao().insertAll(payload.chatMessages)
            db.waterDao().insertAll(payload.waterLogs)
            db.scheduleExceptionDao().insertAll(payload.scheduleExceptions)
            db.pomodoroDao().insertAll(payload.pomodoroSessions)
            db.todoDao().insertAll(payload.todos)
            db.memoryDao().insertAll(payload.memories)
            db.chatActionDao().insertAll(payload.chatActions)
            db.xiaomanDiaryDao().insertAll(payload.xiaomanDiaries)
            db.bodyMetricDao().insertAll(payload.bodyMetrics)
            db.supplementLogDao().insertAll(payload.supplementLogs)
            db.socialLedgerDao().insertAll(payload.socialLedger)
            db.autoLedgerDao().insertAll(payload.autoLedgerCandidates)
            db.countdownDao().insertAll(payload.countdowns)
        }
        var settingsRestored = false
        payload.settings?.let { s ->
            restoreSettings(s)
            settingsRestored = true
            val restored = settingsStore.current()
            com.xiaoman.campus.data.work.ProactiveWorker.schedule(context, restored)
            com.xiaoman.campus.data.work.BackupWorker.schedule(context, restored)
            com.xiaoman.campus.data.work.ClassReminderWorker.schedule(context, restored)
            com.xiaoman.campus.data.work.XiaomanDiaryWorker.schedule(context, restored)
        }
        val report = ImportReport(
            transactions = payload.transactions.size,
            notes = payload.notes.size,
            diaries = payload.diaries.size,
            meals = payload.meals.size,
            courses = payload.courses.size,
            chatMessages = payload.chatMessages.size,
            settingsRestored = settingsRestored,
            backupFileName = "data.json"
        )
        AppLogger.i("Backup", "导入完成：${report.summary()}")
        return report
    }

    private suspend fun restoreSettings(s: BackupSettings) {
        settingsStore.edit { p ->
            p[SK.USER_NICKNAME] = s.userNickname
            p[SK.AI_NICKNAME] = s.aiNickname
            p[SK.MONTH_ALLOWANCE] = s.monthAllowance
            p[SK.ALLOWANCE_DAY] = s.allowanceDay
            p[SK.ALLOWANCE_AUTO] = s.allowanceAutoRecord
            p[SK.MONTHLY_BUDGET] = s.monthlyBudget
            p[SK.SEMESTER_START] = s.semesterStart
            p[SK.TOTAL_WEEKS] = s.totalWeeks
            p[SK.AI_BASE_URL] = s.aiBaseUrl
            p[SK.AI_MODEL] = s.aiModel
            p[SK.AI_PROTOCOL] = s.aiProtocol
            p[SK.AI_CUSTOM_ENDPOINT] = s.aiCustomEndpoint
            p[SK.AI_CUSTOM_RESPONSE_PATH] = s.aiCustomResponsePath
            p[SK.AI_CUSTOM_EXTRA_BODY] = s.aiCustomExtraBody
            p[SK.AI_TEMPERATURE] = s.aiTemperature
            p[SK.MAX_REPLY_TOKENS] = s.maxReplyTokens.coerceIn(100, 7000)
            p[SK.PROACTIVE_ENABLED] = s.proactiveEnabled
            p[SK.PROACTIVE_INTERVAL] = s.proactiveIntervalMin
            p[SK.CHATTER_MODE] = s.chatterMode
            p[SK.NOTIFICATIONS_ENABLED] = s.notificationsEnabled
            p[SK.AUTO_BACKUP] = s.autoBackupEnabled
            p[SK.AUTO_BACKUP_HOUR] = s.autoBackupHour
            p[SK.AUTO_BACKUP_KEEP] = s.autoBackupKeep
            p[SK.CALORIE_TARGET] = s.calorieTarget
            p[SK.VITAMIN_ALERTS] = s.vitaminAlertsEnabled
            p[SK.CHAT_CONTEXT] = s.chatContextEnabled
            p[SK.AI_SYSTEM_EXTRA] = s.aiSystemExtra
            if (s.firstOpen > 0) p[SK.FIRST_OPEN] = s.firstOpen
            // 能导入备份说明已经用过小满，不再走首次引导。
            p[SK.ONBOARDED] = true
            s.aiApiKey?.let { p[SK.AI_API_KEY] = it }
            s.aiCustomHeaders?.let { p[SK.AI_CUSTOM_HEADERS] = it }
            p[SK.POMODORO_FOCUS_MIN] = s.pomodoroFocusMinutes
            p[SK.POMODORO_BREAK_MIN] = s.pomodoroBreakMinutes
            p[SK.WEATHER_CITY] = s.weatherCity
            p[SK.WEATHER_LAT] = s.weatherLat
            p[SK.WEATHER_LON] = s.weatherLon
            p[SK.EDU_URL] = s.eduUrl
            p[SK.CHAT_DATA_ENABLED] = s.chatDataEnabled
            p[SK.CHAT_AUTO_WRITE] = s.chatAutoWrite
            p[SK.MEMORY_AUTO] = s.memoryAutoExtract
            p[SK.MEMORY_LEVEL] = s.memoryLevel
            p[SK.MAX_MODE] = s.maxMode
            p[SK.CLASS_REMINDER] = s.classReminderEnabled
            p[SK.NOTIFICATION_LEDGER] = s.notificationLedgerEnabled
            p[SK.HEIGHT_CM] = s.heightCm
            p[SK.WEIGHT_KG] = s.weightKg
            p[SK.AGE] = s.age
            p[SK.GENDER] = s.gender
            p[SK.ACTIVITY_LEVEL] = s.activityLevel
            p[SK.SECTION_TIMES] = s.sectionTimes
            p[SK.SPECIAL_PERIODS] = s.specialPeriods
            p[SK.UI_THEME] = s.uiTheme
            p[SK.DARK_FOLLOW_SYSTEM] = s.darkFollowSystem
            p[SK.DARK_MODE] = s.darkMode
            p[SK.VISION_ENABLED] = s.visionEnabled
            p[SK.VISION_USE_MAIN] = s.visionUseMain
            p[SK.VISION_BASE_URL] = s.visionBaseUrl
            p[SK.VISION_API_KEY] = s.visionApiKey.orEmpty()
            p[SK.VISION_MODEL] = s.visionModel
            p[SK.DEVELOPER_MODE] = s.developerMode
            p[SK.EXTERNAL_PROMPT_ENABLED] = s.externalPromptEnabled
            p[SK.EXTERNAL_PROMPT] = s.externalPrompt
            p[SK.BUILTIN_PROMPT_OVERRIDE] = s.builtinPromptOverride
        }
        settingsStore.setCategoryBudgets(s.categoryBudgets)
        if (s.accounts.isNotEmpty()) settingsStore.setAccounts(s.accounts)
    }

    private fun prune(keep: Int) {
        listBackups().drop(keep.coerceAtLeast(1)).forEach { it.delete() }
    }

    private fun buildCsv(list: List<TransactionEntity>, meals: List<MealEntryEntity>): String {
        val sb = StringBuilder("\uFEFF时间,类型,金额,分类,账户,标签,备注\n")
        list.sortedBy { it.time }.forEach { t ->
            sb.append(csvLine(DateUtils.formatFull(t.time), if (t.type == "income") "收入" else "支出",
                t.amount.toString(), t.category, t.account, t.tags, t.note))
        }
        return sb.toString()
    }

    private fun buildMealCsv(meals: List<MealEntryEntity>): String {
        val sb = StringBuilder("\uFEFF日期,时间,餐次,食物,克数,热量kcal,蛋白质g,脂肪g,碳水g,糖g,钠mg,纤维g,维Cmg,钙mg,铁mg\n")
        meals.sortedBy { it.time }.forEach { m ->
            sb.append(csvLine(m.date, DateUtils.formatTime(m.time), m.mealType, m.foodName, m.grams.toInt().toString(),
                m.kcal.toInt().toString(), String.format("%.1f", m.protein), String.format("%.1f", m.fat),
                String.format("%.1f", m.carbs), String.format("%.1f", m.sugar), m.sodium.toInt().toString(),
                String.format("%.1f", m.fiber), String.format("%.1f", m.vc), m.calcium.toInt().toString(),
                String.format("%.1f", m.iron)))
        }
        return sb.toString()
    }

    private fun buildDiaryMarkdown(diaries: List<DiaryEntity>): String {
        val sb = StringBuilder("# 小满 · 日记\n\n")
        diaries.sortedByDescending { it.date }.forEach { d ->
            sb.append("## ${d.date} ${if (d.title.isNotBlank()) "· ${d.title}" else ""}\n")
            sb.append("心情：${d.mood}　天气：${d.weather}\n\n")
            sb.append(d.content).append("\n\n---\n\n")
        }
        return sb.toString()
    }

    private fun buildNoteMarkdown(notes: List<NoteEntity>): String {
        val sb = StringBuilder("# 小满 · 便签\n\n")
        notes.sortedByDescending { it.updatedAt }.forEach { n ->
            sb.append("## ${if (n.title.isNotBlank()) n.title else "无标题"}\n\n")
            sb.append(n.content).append("\n\n---\n\n")
        }
        return sb.toString()
    }

    private fun buildCourseCsv(courses: List<CourseEntity>): String {
        val sb = StringBuilder("\uFEFF星期,节次,课程,教师,地点,周次\n")
        courses.sortedWith(compareBy({ it.dayOfWeek }, { it.startSlot })).forEach { c ->
            val weekText = when (c.weekType) {
                "ODD" -> "单周"
                "EVEN" -> "双周"
                else -> "每周"
            }
            sb.append(csvLine(
                ScheduleRepository.dayLabel(c.dayOfWeek),
                "第${c.startSlot}-${c.endSlot}节",
                c.name, c.teacher, c.location, "${c.startWeek}-${c.endWeek}周 $weekText"
            ))
        }
        return sb.toString()
    }

    private fun csvLine(vararg values: Any?): String =
        values.joinToString(",") { v -> "\"" + v.toString().replace("\"", "\"\"") + "\"" } + "\n"
}
