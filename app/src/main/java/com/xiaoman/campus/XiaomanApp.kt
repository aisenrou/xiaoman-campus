package com.xiaoman.campus

import android.app.Application
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.NotificationUtils

class XiaomanApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        AppLogger.init(this)
        NotificationUtils.createChannels(this)
        container = AppContainer(this)
        container.start()
        AppLogger.i("App", "小满初始化完成")
    }
}
