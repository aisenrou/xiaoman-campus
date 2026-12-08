package com.xiaoman.campus.ui.settings

data class DevDoc(val title: String, val body: String)

val developerDocs = listOf(
    DevDoc(
        "0. 作者与投稿信息",
        "开发者：senrou\n" +
            "本软件投稿 TRAE 高校大赛\n" +
            "投稿人：@senrou\n" +
            "抖音号：senrou\n" +
            "GitHub：aisenrou\n\n" +
            "小满的初衷是做一个纯本地、用户自备 API 的大学生活朋友，而不是一个收集用户数据的云端工具。"
    ),
    DevDoc(
        "1. 产品定位与底线",
        "小满是一个纯本地优先的安卓大学生活 App：课表、账本、饮食、身体档案、番茄钟、长期记忆和日记都在本机。\n" +
            "没有开发者云端账号，没有中转服务器；AI 和识图请求直接发到用户自己填写的接口。\n" +
            "识图可以完全关闭；关闭后聊天只保留文本。天气使用 Open-Meteo，只按用户手动选择的城市取天气，不采集定位。\n" +
            "开发者：senrou。目标不是把用户变成数据，而是让一个本地朋友更了解用户的生活。"
    ),
    DevDoc(
        "2. 技术栈与构建",
        "语言：Kotlin\nUI：Jetpack Compose Material3\n数据：Room + DataStore Preferences\n后台：WorkManager + Alarm/通知\n网络：OkHttp + 官方 JSON\n解析：Jsoup（教务 HTML）+ ICS/文本/JSON 解析\n图片：系统相册 + Bitmap 压缩 + Base64 data URL\n\n" +
            "构建环境：JDK 17、Android SDK 34、Gradle 8.7。\n" +
            "项目路径包含中文时，gradle.properties 使用 android.overridePathCheck=true；构建机也可复制到 ASCII 路径。\n" +
            "常用命令：\n" +
            "gradle :app:compileDebugKotlin --no-daemon --console=plain\n" +
            "gradle :app:assembleDebug --no-daemon --console=plain\n" +
            "产物：app/build/outputs/apk/debug/app-debug.apk"
    ),
    DevDoc(
        "3. 代码结构与分层",
        "data/db：Room 实体、DAO、AppDatabase 与迁移。\n" +
            "data/*Repository：账本、饮食、课表、待办、记忆、身体、人情账等仓库。\n" +
            "data/ai：AiClient、AiPrompts、QuickRecordService、ChatActionService、ChatActionExecutor、XiaomanDiaryService、AiContextBuilder。\n" +
            "data/schedule：SectionTimes、ScheduleParsers（ICS/HTML/文本/JSON）。\n" +
            "data/work：主动消息、备份、上课提醒、小满日记 Worker。\n" +
            "ui/*Screen + ViewModel：Compose 页面；ui/components 放通用卡片、标签、头像等。\n" +
            "ui/theme：三套 XPalette（暖纸/清雾/夜墨），XColor 通过 Compose State 动态换色。\n" +
            "AppContainer：手动依赖注入，所有仓库、AI 服务、Worker 和备份由它组装。"
    ),
    DevDoc(
        "4. 数据库表与版本",
        "当前数据库版本 5，数据库名 xiaoman.db。\n" +
            "transactions：普通账本，不包含人情账。\n" +
            "meals：饮食记录（早餐/午餐/晚餐/夜宵/奶茶/加餐/饮品）。\n" +
            "courses：基础课程；schedule_exceptions：调休、放假、停课、窜课、换天、补课。\n" +
            "notes：旧便签表（保留数据，主界面已改为作业/待办）；diaries：用户手账；todos：作业待办。\n" +
            "memories：长期记忆；chat_messages：聊天原文；chat_actions：聊天提取动作与写入结果；xiaoman_diaries：小满日记。\n" +
            "body_metrics：身高体重历史；supplement_logs：补剂记录；social_ledger：人情账/AA，不影响普通账本。\n" +
            "pomodoro_sessions：番茄钟记录；water_logs：喝水记录。\n" +
            "迁移链：1→2、2→3、3→4、4→5；升级前建议先导出 ZIP 备份。"
    ),
    DevDoc(
        "5. AI 接口与识图",
        "主接口支持 OpenAI 兼容协议和完全自定义协议。字段：baseUrl、apiKey、model、customEndpoint、customHeaders、customExtraBody、customResponsePath。\n" +
            "请求体是标准 messages/stream=false；兼容接口异常时会尝试去掉 temperature/max_tokens 重试。\n" +
            "识图：visionEnabled 控制聊天页图片按钮；visionUseMain=true 时复用主接口，否则使用 visionBaseUrl/visionApiKey/visionModel。\n" +
            "识图请求把图片压缩成 JPEG，以 data:image/jpeg;base64,... 放进 OpenAI 兼容的 image_url content。\n" +
            "所有 Key 只保存在 DataStore 本机设置中；开发者没有接收端。"
    ),
    DevDoc(
        "6. 提示词链",
        "最终系统提示词顺序（开发模式可改）：\n" +
            "外置提示词（若开启）→ 内置朋友人设（可被开发者模式覆盖）→ 校园上下文（时间/天气/账本/饮食/课表/番茄钟/待办/身体档案/记忆/日记）→ 用户补充设定 → 动作提示。\n" +
            "内置人设来源：data/ai/AiPrompts.kt 的 PERSONA_RAW。\n" +
            "聊天动作提取使用 AiPrompts.chatActionSystem；它输出严格 JSON（quick_record/schedule/todo/memories）。\n" +
            "AI 速记使用 AiPrompts.quickRecordSystem；未知食物会再走一次营养估算兜底。\n" +
            "MAX 模式日记使用 XiaomanDiaryService 的日记提示词，写给自己、不发给用户。"
    ),
    DevDoc(
        "7. 核心功能实现",
        "课表：EduWebActivity（WebView 登录）取 HTML；ScheduleParsers 识别课程/老师/教室/周次/节次；SectionTimes 支持 12 节自定义时间；ScheduleRepository 用 effectiveCoursesForDate 应用调休与窜课。\n" +
            "课程拖动：ScheduleScreen 的 TimetableGrid 长按拖动，松手询问只改本周还是以后每周；只改本周写 CANCEL/ADD 或 MOVE，以后每周更新 courses。\n" +
            "饮食：FoodRepository + 本地 foods.json + brand_foods.json；MealType 支持夜宵和奶茶；身体目标由 BodyCalculator 计算。\n" +
            "记账：LedgerRepository；账单导入 BillImporter 支持微信/支付宝 CSV 和 ZIP；人情账在 SocialLedgerRepository，完全不写入 transactions。\n" +
            "番茄钟：PomodoroManager + FocusActivity；STRICT 尝试屏幕固定，OVERLAY 用画中画。\n" +
            "聊天改正：ChatCorrection 识别“不对/不是/改一下”；ChatActionExecutor.undo 按 chat_actions.result 删除上一条 meal/transaction，再写入新动作。\n" +
            "长期记忆：每条聊天至少写一条对话记忆；三档 full/summary/digest；AiContextBuilder 还每天写一条数据快照。\n" +
            "MAX 日记：XiaomanDiaryWorker 每天约 23:30 生成；日记页直接展示日记列表。"
    ),
    DevDoc(
        "8. 权限与兼容",
        "minSdk 26，targetSdk 34；面向 Android 8+，不支持 iOS。\n" +
            "INTERNET：AI、天气和识图；POST_NOTIFICATIONS：主动消息/上课提醒；RECEIVE_BOOT_COMPLETED、WAKE_LOCK：WorkManager。\n" +
            "画中画需要设备支持；屏幕固定依赖系统设置。WorkManager 在省电模式下会有延迟，所以上课提醒是“约 15 分钟”，不是精确闹钟。\n" +
            "桌面小组件使用经典 RemoteViews，兼容 Android 8+ 桌面；不同厂商桌面可能需要手动允许自启动或刷新。\n" +
            "三套 UI 风格（暖纸/清雾/墨色）各有浅色和深色 Palette，由 XColor.applyTheme(styleId, dark) 动态切换；深色可跟随系统或手动选择，首次加载会有极短默认色闪动，这是 DataStore 异步读取导致的。"
    ),
    DevDoc(
        "9. 备份、日志与排错",
        "备份：BackupManager 把 Room 数据、设置和自定义食物打包成 ZIP；可手动导入/导出或每日自动备份。备份包含聊天、记忆、小满日记、身体和人情账。\n" +
            "日志：AppLogger 写入本地日志，可从「我的 → 运行日志」查看；AI 请求失败、Worker 异常、导入失败都会记录。\n" +
            "常见问题：\n" +
            "· 教务解析错：先看导入预览里的“缺老师/教室”提示，逐门点开修改；早自习等非正课行会跳过。\n" +
            "· 聊天说改了但数据没变：确认 chatAutoWrite 是否开启；新版本会撤回上一条已写入的饮食/账本再写新的，旧版本写入的记录需要手动删。\n" +
            "· 图片按钮不出现：AI 设置 → 识图 → 允许小满看图片。\n" +
            "· 上课提醒不响：检查通知权限、电池优化和“我的 → 上课提醒”。"
    ),
    DevDoc(
        "10. 隐私与发布检查清单",
        "发布前检查：\n" +
            "1) 不添加任何开发者云端上传逻辑；AI/识图只能走用户配置的接口。\n" +
            "2) 不申请定位权限，天气只使用用户选择的城市坐标。\n" +
            "3) API Key、头像路径、聊天、记忆、日记都在本机；日志不要打印完整 Key。\n" +
            "4) 关闭识图时聊天页不显示图片按钮。\n" +
            "5) 备份用户可带走、可删除；卸载会清除应用私有数据。\n" +
            "6) 关于页保留开发者信息：senrou、投稿人 @senrou、抖音号 senrou、GitHub aisenrou；保留用户协议、隐私政策、致谢名单和开发日志。\n" +
            "7) 升级数据库必须提供 Migration，并提醒用户先备份。"
    )
)
