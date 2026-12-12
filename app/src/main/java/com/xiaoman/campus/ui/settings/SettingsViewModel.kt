package com.xiaoman.campus.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.SK
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings = container.settingsStore.flow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    fun saveProfile(userNickname: String, aiNickname: String) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.USER_NICKNAME] = userNickname.ifBlank { "同学" }
                p[SK.AI_NICKNAME] = aiNickname.ifBlank { "小满" }
            }
            AppLogger.i("Settings", "昵称已更新")
        }
    }

    fun saveCalorieTarget(target: Double) {
        viewModelScope.launch {
            container.settingsStore.setDouble(SK.CALORIE_TARGET, target.coerceIn(1000.0, 4000.0))
            AppLogger.i("Settings", "每日热量目标：${target.toInt()} kcal")
        }
    }

    fun setClassReminder(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setBool(SK.CLASS_REMINDER, enabled)
            container.rescheduleWork(container.settingsStore.current())
            AppLogger.i("Settings", "上课提醒：${if (enabled) "开启" else "关闭"}")
        }
    }

    fun setDeveloperMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.setBool(SK.DEVELOPER_MODE, enabled)
            AppLogger.i("Settings", "开发者模式：${if (enabled) "开启" else "关闭"}")
        }
    }

    fun setDarkFollowSystem(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.DARK_FOLLOW_SYSTEM] = enabled
                if (!enabled) p[SK.DARK_MODE] = com.xiaoman.campus.ui.theme.XColor.isDark
            }
        }
    }

    fun setUserAvatar(path: String) {
        viewModelScope.launch { container.settingsStore.setString(SK.USER_AVATAR_PATH, path) }
    }

    fun setAiAvatar(path: String) {
        viewModelScope.launch { container.settingsStore.setString(SK.AI_AVATAR_PATH, path) }
    }

    fun setHomeBackground(path: String) {
        viewModelScope.launch { container.settingsStore.setString(SK.HOME_BACKGROUND_PATH, path) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.DARK_FOLLOW_SYSTEM] = false
                p[SK.DARK_MODE] = enabled
            }
        }
    }
}
