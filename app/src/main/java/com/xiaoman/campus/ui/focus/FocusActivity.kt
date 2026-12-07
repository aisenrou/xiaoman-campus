@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.xiaoman.campus.ui.focus

import android.app.PictureInPictureParams
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.NotificationUtils
import com.xiaoman.campus.data.pomodoro.PomodoroManager
import com.xiaoman.campus.data.pomodoro.PomodoroMode
import com.xiaoman.campus.data.pomodoro.PomodoroPhase
import com.xiaoman.campus.ui.theme.XiaomanTheme
import kotlinx.coroutines.delay

class FocusActivity : ComponentActivity() {

    private lateinit var manager: PomodoroManager
    private var isPip by mutableStateOf(false)
    private var lockTaskActive by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = (application as XiaomanApp).container.pomodoroManager
        if (!manager.state.value.isRunning) {
            finish()
            return
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (manager.state.value.mode == PomodoroMode.STRICT) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        hideSystemBars()
        if (manager.state.value.mode == PomodoroMode.STRICT) {
            runCatching {
                startLockTask()
                lockTaskActive = true
            }.onFailure { AppLogger.w("Focus", "屏幕固定不可用：${it.message}") }
        }
        setContent {
            XiaomanTheme {
                FocusOverlay(
                    manager = manager,
                    isPip = isPip,
                    lockTaskActive = lockTaskActive,
                    onEnterPip = { enterPipIfPossible() },
                    onExit = { finishFocus() }
                )
            }
        }
        if (manager.state.value.mode == PomodoroMode.OVERLAY) {
            window.decorView.postDelayed({ enterPipIfPossible() }, 700)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!lockTaskActive && manager.state.value.mode == PomodoroMode.STRICT) {
            runCatching {
                startLockTask()
                lockTaskActive = true
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && !isPip) hideSystemBars()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (manager.state.value.mode == PomodoroMode.OVERLAY && !isInPictureInPictureMode) {
            enterPipIfPossible()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isPip = isInPictureInPictureMode
        if (!isInPictureInPictureMode) hideSystemBars()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && !isInPictureInPictureMode) {
            val s = manager.state.value
            if (s.isRunning && s.mode == PomodoroMode.STRICT) {
                manager.markInterruption()
                NotificationUtils.postNormal(this, "专注被打断了", "你离开了专注页面，小满记了一次中断")
            }
        }
    }

    override fun onDestroy() {
        runCatching { if (lockTaskActive) stopLockTask() }
        if (isFinishing && !isChangingConfigurations) {
            val s = manager.state.value
            if (s.isRunning) manager.giveUp()
        }
        super.onDestroy()
    }

    private fun finishFocus() {
        runCatching { if (lockTaskActive) stopLockTask() }
        lockTaskActive = false
        finish()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (isInPictureInPictureMode) return
        runCatching {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(1, 1))
                    .build()
            )
        }.onFailure { AppLogger.w("Focus", "进入小窗失败：${it.message}") }
    }
}

@Composable
private fun FocusOverlay(
    manager: PomodoroManager,
    isPip: Boolean,
    lockTaskActive: Boolean,
    onEnterPip: () -> Unit,
    onExit: () -> Unit
) {
    val state by manager.state.collectAsStateWithLifecycle()
    var confirmEnd by remember { mutableStateOf(false) }

    LaunchedEffect(state.phase) {
        if (state.phase == PomodoroPhase.IDLE) {
            delay(500)
            onExit()
        }
    }

    BackHandler(enabled = !isPip) {
        if (state.phase == PomodoroPhase.FOCUS) confirmEnd = true
        else manager.giveUp()
    }

    if (isPip) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFF1E2C24)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    state.remainingText,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    if (state.phase == PomodoroPhase.FOCUS) "专注 · ${state.category}" else "休息",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!state.paused) {
                        SmallCircleButton(Icons.Rounded.Pause) { manager.pause() }
                    } else {
                        SmallCircleButton(Icons.Rounded.PlayArrow) { manager.resume() }
                    }
                    if (state.phase == PomodoroPhase.BREAK) {
                        SmallCircleButton(Icons.Rounded.Fullscreen) { manager.skipBreak() }
                    }
                }
            }
        }
        return
    }

    val focus = state.phase == PomodoroPhase.FOCUS
    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    if (focus) listOf(Color(0xFF17251C), Color(0xFF2A3D2E), Color(0xFF1E2C22))
                    else listOf(Color(0xFF2B2418), Color(0xFF3D3424), Color(0xFF2A251B))
                )
            )
    ) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(70.dp))
            Text(
                when {
                    state.phase == PomodoroPhase.BREAK -> "休息一下"
                    state.mode == PomodoroMode.STRICT -> "锁屏专注"
                    else -> "小窗专注"
                },
                fontSize = 14.sp,
                color = Color.White.copy(alpha = 0.65f)
            )
            Spacer(Modifier.height(20.dp))
            Text(
                state.remainingText,
                fontSize = 76.sp,
                lineHeight = 82.sp,
                fontWeight = FontWeight.Light,
                color = Color.White
            )
            Text(
                "${state.category} · ${state.task}",
                fontSize = 16.sp,
                color = Color.White.copy(alpha = 0.85f)
            )
            if (state.interruptions > 0) {
                Spacer(Modifier.height(6.dp))
                Text("已离开 ${state.interruptions} 次", fontSize = 12.sp, color = Color(0xFFE0B070))
            }
            Spacer(Modifier.height(26.dp))
            Box(Modifier.fillMaxWidth(0.7f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.15f))) {
                Box(
                    Modifier
                        .fillMaxWidth(state.progress)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.8f))
                )
            }
            Spacer(Modifier.height(32.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (focus) {
                    Surface(
                        onClick = { if (state.paused) manager.resume() else manager.pause() },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (state.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(if (state.paused) "继续" else "暂停", color = Color.White, fontSize = 14.sp)
                        }
                    }
                    Surface(
                        onClick = { confirmEnd = true },
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFFE07A5F).copy(alpha = 0.85f)
                    ) {
                        Row(Modifier.padding(horizontal = 16.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("结束", color = Color.White, fontSize = 14.sp)
                        }
                    }
                    if (state.mode == PomodoroMode.OVERLAY) {
                        Surface(
                            onClick = onEnterPip,
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White.copy(alpha = 0.14f)
                        ) {
                            Row(Modifier.padding(horizontal = 12.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.Fullscreen, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("小窗", color = Color.White, fontSize = 14.sp)
                            }
                        }
                    }
                } else {
                    Surface(
                        onClick = { manager.skipBreak() },
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text("跳过休息", color = Color.White, modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp))
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                when {
                    state.mode == PomodoroMode.OVERLAY -> "小窗模式：可以切换到其他 App，计时不会停"
                    lockTaskActive -> "已请求固定屏幕，请专注这一小段时间"
                    else -> "系统未开启屏幕固定时，请自觉别切走；切走会记录中断"
                },
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.42f),
                modifier = Modifier.padding(bottom = 38.dp)
            )
        }
    }

    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("要结束这次专注吗？") },
            text = { Text("结束后会记录已经专注的时间，但会标记为提前结束。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmEnd = false
                    manager.giveUp()
                }) { Text("结束", color = Color(0xFFC25B4E)) }
            },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("再坚持一下") } }
        )
    }
}

@Composable
private fun SmallCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(onClick = onClick, shape = CircleShape, color = Color.White.copy(alpha = 0.16f), modifier = Modifier.size(28.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}
