package com.xiaoman.campus

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.ui.AppRoot
import com.xiaoman.campus.ui.theme.XiaomanTheme

class MainActivity : ComponentActivity() {

    private val openChatRequest = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleIntent(intent)
        setContent {
            XiaomanTheme {
                AppRoot(
                    container = (application as XiaomanApp).container,
                    openChat = openChatRequest.value,
                    onOpenChatHandled = { openChatRequest.value = false }
                )
            }
        }
        AppLogger.i("UI", "MainActivity 创建")
    }

    override fun onResume() {
        super.onResume()
        // 用户回到 App 后顺手刷新三个小组件，避免刚记完账桌面还显示旧数字。
        com.xiaoman.campus.data.widget.WidgetRefresh.refreshAll(this)
    }

    override fun onStop() {
        super.onStop()
        // 离开 App 时再刷一次，覆盖在应用内新增账本、待办、倒数日的情况。
        com.xiaoman.campus.data.widget.WidgetRefresh.refreshAll(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra("open_chat", false) == true) {
            openChatRequest.value = true
        }
    }
}
