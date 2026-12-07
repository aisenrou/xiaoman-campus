package com.xiaoman.campus.ui.settings

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.theme.palettes
import kotlinx.coroutines.launch

@Composable
fun ThemeScreen(container: AppContainer, onBack: () -> Unit) {
    val settings by container.settingsStore.flow.collectAsStateWithLifecycle(initialValue = com.xiaoman.campus.data.AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember(settings.uiTheme) { mutableStateOf(settings.uiTheme) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            PageHeader(
                title = "外观主题",
                subtitle = "换一套颜色和圆角，布局不变，气质完全不一样",
                onBack = onBack
            )
        }
        items(palettes.size) { index ->
            val p = palettes[index]
            val active = selected == p.id
            Surface(
                onClick = {
                    selected = p.id
                    XColor.applyTheme(p.id)
                    scope.launch {
                        container.settingsStore.edit { it[SK.UI_THEME] = p.id }
                        Toast.makeText(context, "已切换到「${p.name}」", Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(20.dp),
                color = p.surface,
                border = androidx.compose.foundation.BorderStroke(if (active) 2.dp else 1.dp, if (active) p.pine else p.line)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.name, style = MaterialTheme.typography.titleLarge, color = p.ink, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf(p.pine, p.wheat, p.info, p.berry, p.cream).forEach { c ->
                                Box(Modifier.size(18.dp).clip(CircleShape).background(c))
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(p.description, style = MaterialTheme.typography.bodySmall, color = p.inkSecondary)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(p.cream).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(p.pine), contentAlignment = Alignment.Center) {
                            Text("满", style = MaterialTheme.typography.titleSmall, color = Color.White)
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
                "主题只影响颜色、圆角和深浅，不会改动课表、账本或聊天数据。",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}
