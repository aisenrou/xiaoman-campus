package com.xiaoman.campus.data

import android.content.Context
import com.xiaoman.campus.data.ai.AiClient
import com.xiaoman.campus.data.ai.AiContextBuilder
import com.xiaoman.campus.data.ai.ChatActionExecutor
import com.xiaoman.campus.data.ai.ChatActionService
import com.xiaoman.campus.data.ai.ProactiveChatService
import com.xiaoman.campus.data.ai.QuickRecordService
import com.xiaoman.campus.data.ai.XiaomanDiaryService
import com.xiaoman.campus.data.db.AppDatabase
import com.xiaoman.campus.data.pomodoro.PomodoroManager
import com.xiaoman.campus.data.pomodoro.PomodoroRepository
import com.xiaoman.campus.data.weather.WeatherRepository
import com.xiaoman.campus.data.work.BackupWorker
import com.xiaoman.campus.data.work.ClassReminderWorker
import com.xiaoman.campus.data.work.ProactiveWorker
import com.xiaoman.campus.data.work.XiaomanDiaryWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(private val context: Context) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val db: AppDatabase = AppDatabase.get(context)
    val settingsStore = SettingsStore(context)
    val ledgerRepository = LedgerRepository(db.transactionDao(), settingsStore)
    val journalRepository = JournalRepository(db.noteDao(), db.diaryDao())
    val foodRepository = FoodRepository(context, db.mealDao(), db.customFoodDao())
    val scheduleRepository = ScheduleRepository(db.courseDao(), db.scheduleExceptionDao(), settingsStore)
    val chatRepository = ChatRepository(db.chatDao())
    val xiaomanDiaryRepository = XiaomanDiaryRepository(db.xiaomanDiaryDao())
    val bodyMetricsRepository = BodyMetricsRepository(db.bodyMetricDao())
    val supplementRepository = SupplementRepository(db.supplementLogDao())
    val socialLedgerRepository = SocialLedgerRepository(db.socialLedgerDao())
    val todoRepository = TodoRepository(db.todoDao())
    val memoryRepository = MemoryRepository(db.memoryDao())
    val chatActionRepository = ChatActionRepository(db.chatActionDao())
    val pomodoroRepository = PomodoroRepository(db.pomodoroDao())
    val pomodoroManager = PomodoroManager(context, pomodoroRepository, appScope)
    val weatherRepository = WeatherRepository(context, settingsStore)
    val aiClient = AiClient(settingsStore)
    val contextBuilder = AiContextBuilder(
        ledgerRepository, foodRepository, journalRepository, scheduleRepository,
        memoryRepository, weatherRepository, todoRepository, pomodoroRepository, pomodoroManager,
        xiaomanDiaryRepository, supplementRepository, socialLedgerRepository
    )
    val xiaomanDiaryService = XiaomanDiaryService(
        settingsStore, chatRepository, aiClient, xiaomanDiaryRepository, contextBuilder
    )
    val quickRecordService = QuickRecordService(settingsStore, foodRepository, ledgerRepository, journalRepository, aiClient)
    val chatActionService = ChatActionService(
        settingsStore, aiClient, quickRecordService, foodRepository, scheduleRepository,
        memoryRepository, chatActionRepository
    )
    val chatActionExecutor = ChatActionExecutor(
        quickRecordService, scheduleRepository, todoRepository, chatActionRepository,
        ledgerRepository, foodRepository
    )
    val proactiveService = ProactiveChatService(context, settingsStore, chatRepository, aiClient, contextBuilder)
    val backupManager = BackupManager(context, db, settingsStore)

    fun start() {
        appScope.launch {
            runCatching {
                foodRepository.loadBuiltin()
                val s = settingsStore.current()
                if (s.firstOpen == 0L) {
                    settingsStore.setLong(SK.FIRST_OPEN, System.currentTimeMillis())
                }
                if (s.semesterStart.isBlank()) {
                    settingsStore.setString(SK.SEMESTER_START, DateUtils.semesterStartDefault())
                }
                ledgerRepository.ensureMonthlyAllowance()
                weatherRepository.start(appScope)
                com.xiaoman.campus.data.schedule.SectionTimes.configure(settingsStore.current().sectionTimes)
                ProactiveWorker.schedule(context, settingsStore.current())
                BackupWorker.schedule(context, settingsStore.current())
                ClassReminderWorker.schedule(context, settingsStore.current())
                XiaomanDiaryWorker.schedule(context, settingsStore.current())
                backupManager.runAutoBackupIfNeeded()
                com.xiaoman.campus.data.widget.TodayWidgetProvider.refresh(context)
                appScope.launch { xiaomanDiaryService.ensureRecent() }
                AppLogger.i("App", "数据初始化完成 · 食物库 ${foodRepository.builtin.value.size} 条")
            }.onFailure { AppLogger.e("App", "启动初始化失败", it) }
        }
    }

    fun rescheduleWork(settings: AppSettings) {
        ProactiveWorker.schedule(context, settings)
        BackupWorker.schedule(context, settings)
        ClassReminderWorker.schedule(context, settings)
        XiaomanDiaryWorker.schedule(context, settings)
    }
}
