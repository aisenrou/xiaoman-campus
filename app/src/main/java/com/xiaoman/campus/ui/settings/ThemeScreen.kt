package com.xiaoman.campus.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.ui.components.PageHeader
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.theme.styles
import kotlinx.coroutines.launch

@Composable
fun ThemeScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsStore.flow.collectAsStateWithLifecycle(initialValue = com.xiaoman.campus.data.AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = if (settings.darkFollowSystem) systemDark else settings.darkMode
    var selected by remember(settings.uiTheme) { mutableStateOf(settings.uiTheme) }

    fun apply(styleId: String, follow: Boolean, manualDark: Boolean) {
        val dark = if (follow) systemDark else manualDark
        XColor.applyTheme(styleId, dark)
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "外观主题",
                subtitle = "三套 UI 风格，每套都有深色和浅色",
                onBack = onBack
            )
        }
        item {
            XiaomanCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (effectiveDark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                        contentDescription = null,
                        tint = XColor.Pine,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("深色模式跟随系统", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                        Text(
                            if (settings.darkFollowSystem) "系统切深色，小满自动跟着切" else "手动选择深色或浅色",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkSecondary
                        )
                    }
                    PillSwitch(settings.darkFollowSystem) { follow ->
                        scope.launch {
                            container.settingsStore.edit {
                                it[SK.DARK_FOLLOW_SYSTEM] = follow
                                // 从跟随切到手动时保持当前观感，不突然闪一下。
                                if (!follow) it[SK.DARK_MODE] = effectiveDark
                            }
                            apply(selected, follow, if (follow) settings.darkMode else effectiveDark)
                        }
                    }
                }
                if (!settings.darkFollowSystem) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (settings.darkMode) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                            contentDescription = null,
                            tint = XColor.WheatDeep,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("深色模式", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                            Text(
                                if (settings.darkMode) "当前使用深色界面" else "当前使用浅色界面",
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkSecondary
                            )
                        }
                        PillSwitch(settings.darkMode) { dark ->
                            scope.launch {
                                container.settingsStore.edit {
                                    it[SK.DARK_FOLLOW_SYSTEM] = false
                                    it[SK.DARK_MODE] = dark
                                }
                                apply(selected, false, dark)
                            }
                        }
                    }
                }
            }
        }
        item {
            Text("UI 风格", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Text(
                "切换风格只改变颜色、圆角和深浅，不会动你的数据",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
        }
        items(styles.size) { index ->
            val style = styles[index]
            val p = style.palette(effectiveDark)
            val active = selected == style.id
            Surface(
                onClick = {
                    selected = style.id
                    XColor.applyTheme(style.id, effectiveDark)
                    scope.launch {
                        container.settingsStore.edit {
                            it[SK.UI_THEME] = style.id
                            // 明确写一次深浅选择，避免下次启动被旧主题迁移逻辑误判。
                            it[SK.DARK_FOLLOW_SYSTEM] = settings.darkFollowSystem
                            it[SK.DARK_MODE] = settings.darkMode
                        }
                        Toast.makeText(context, "已切换到「${style.name}」", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(20.dp),
                color = p.surface,
                border = androidx.compose.foundation.BorderStroke(if (active) 2.dp else 1.dp, if (active) p.pine else p.line)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(style.name, style = MaterialTheme.typography.titleLarge, color = p.ink, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(7.dp), color = p.cream) {
                            Text(
                                if (effectiveDark) "深色" else "浅色",
                                style = MaterialTheme.typography.labelSmall,
                                color = p.inkSecondary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(p.pine, p.wheat, p.info, p.berry, p.cream).forEach { c ->
                                Box(Modifier.size(18.dp).clip(CircleShape).background(c))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(style.description, style = MaterialTheme.typography.bodySmall, color = p.inkSecondary)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.cream).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(p.pine), contentAlignment = Alignment.Center) {
                            Text("满", style = MaterialTheme.typography.titleSmall, color = if (effectiveDark) p.cream else Color.White)
                        }
                        Spacer(Modifier.size(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("小满", style = MaterialTheme.typography.titleSmall, color = p.ink)
                            Text("今天也在这里", style = MaterialTheme.typography.labelSmall, color = p.inkSecondary)
                        }
                        Box(Modifier.size(26.dp).clip(CircleShape).background(p.wheatSoft))
                    }
                    if (active) {
                        Spacer(Modifier.height(8.dp))
                        Text("当前使用中", style = MaterialTheme.typography.labelSmall, color = p.pine)
                    }
                }
            }
        }
        item {
            Text(
                "深色模式开启时，三套风格都会切换成各自的夜间配色；关闭跟随系统后可以手动选择深浅。",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
