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
