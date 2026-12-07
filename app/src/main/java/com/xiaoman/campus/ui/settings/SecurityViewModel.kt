package com.xiaoman.campus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.SecurityUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SecurityViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.settingsStore.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun setPin(pin: String) {
        viewModelScope.launch {
            val salt = SecurityUtils.newSalt()
            val hash = SecurityUtils.hash(pin, salt)
            container.settingsStore.edit { p ->
                p[SK.LOCK_ENABLED] = true
                p[SK.LOCK_TYPE] = "pin"
                p[SK.LOCK_SALT] = salt
                p[SK.LOCK_HASH] = hash
            }
            AppLogger.i("Lock", "已开启数字密码锁屏")
        }
    }

    fun setPattern(pattern: String) {
        viewModelScope.launch {
            val salt = SecurityUtils.newSalt()
            val hash = SecurityUtils.hash(pattern, salt)
            container.settingsStore.edit { p ->
                p[SK.LOCK_ENABLED] = true
                p[SK.LOCK_TYPE] = "pattern"
                p[SK.LOCK_SALT] = salt
                p[SK.LOCK_HASH] = hash
            }
            AppLogger.i("Lock", "已开启手势锁屏")
        }
    }

    fun disableLock() {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.LOCK_ENABLED] = false
                p[SK.LOCK_HASH] = ""
                p[SK.LOCK_SALT] = ""
            }
            AppLogger.i("Lock", "已关闭锁屏")
        }
    }

    fun setTimeout(seconds: Int) {
        viewModelScope.launch {
            container.settingsStore.setInt(SK.LOCK_TIMEOUT, seconds)
        }
    }
}
