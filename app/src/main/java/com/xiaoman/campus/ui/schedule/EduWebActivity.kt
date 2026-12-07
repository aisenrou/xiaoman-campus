package com.xiaoman.campus.ui.schedule

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.lifecycleScope
import com.xiaoman.campus.XiaomanApp
import com.xiaoman.campus.data.AppLogger
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.theme.XiaomanTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONTokener

class EduWebActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var currentUrl by mutableStateOf("")
    private var pageTitle by mutableStateOf("教务系统")
    private var loadProgress by mutableStateOf(0)
    private var reading by mutableStateOf(false)
    private var showUrlDialog by mutableStateOf(false)
    private var urlInput by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as XiaomanApp).container
        val initial = intent.getStringExtra("url")?.trim().orEmpty()
        if (initial.isNotBlank()) {
            currentUrl = initial
            urlInput = initial
        }
        setContent {
            XiaomanTheme {
                EduWebScreen(
                    url = currentUrl,
                    title = pageTitle,
                    progress = loadProgress,
                    reading = reading,
                    showUrlDialog = showUrlDialog,
                    urlInput = urlInput,
                    onUrlInput = { urlInput = it },
                    onOpenUrl = { openUrl(urlInput) },
                    onDismissUrl = { showUrlDialog = false },
                    onBack = { goBackOrFinish() },
                    onRefresh = { webView?.reload() },
                    onRead = { readTimetable() },
                    onEditUrl = {
                        urlInput = currentUrl
                        showUrlDialog = true
                    },
                    onWebView = { view ->
                        webView = view
                        configureWebView(view)
                    },
                    onPage = { if (it.isNotBlank()) currentUrl = it },
                    onTitle = { pageTitle = it.ifBlank { "教务系统" } },
                    onProgress = { loadProgress = it }
                )
            }
        }
        if (initial.isBlank()) {
            lifecycleScope.launch {
                val saved = container.settingsStore.current().eduUrl
                if (saved.isNotBlank()) {
                    currentUrl = saved
                    urlInput = saved
                    webView?.loadUrl(saved)
                } else {
                    showUrlDialog = true
                }
            }
        }
    }

    override fun onDestroy() {
        webView?.let {
            runCatching {
                it.stopLoading()
                it.clearHistory()
                it.destroy()
            }
        }
        webView = null
        super.onDestroy()
    }

    private fun goBackOrFinish() {
        val view = webView
        if (view != null && view.canGoBack()) view.goBack() else finish()
    }

    private fun openUrl(input: String) {
        var url = input.trim()
        if (url.isBlank()) {
            Toast.makeText(this, "先填教务系统地址", Toast.LENGTH_SHORT).show()
            return
        }
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
        currentUrl = url
        urlInput = url
        showUrlDialog = false
        webView?.loadUrl(url)
        lifecycleScope.launch(Dispatchers.IO) {
            (application as XiaomanApp).container.settingsStore.setString(SK.EDU_URL, url)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configureWebView(view: WebView) {
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(view, true)
        with(view.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(false)
        }
        view.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(webView: WebView?, newProgress: Int) {
                loadProgress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) pageTitle = title
            }
        }
        view.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                loadProgress = 2
                if (!url.isNullOrBlank()) currentUrl = url
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                loadProgress = 100
                if (!url.isNullOrBlank()) currentUrl = url
            }
        }
        if (currentUrl.isNotBlank()) view.loadUrl(currentUrl)
    }

    private fun readTimetable() {
        val view = webView ?: return
        if (reading) return
        if (view.url.isNullOrBlank()) {
            Toast.makeText(this, "先登录教务系统并打开课表页", Toast.LENGTH_SHORT).show()
            return
        }
        reading = true
        val js = """
            (function(){
              try {
                var out = document.documentElement.outerHTML;
                var frames = document.querySelectorAll('iframe');
                for (var i = 0; i < frames.length; i++) {
                  try {
                    var d = frames[i].contentDocument;
                    if (d && d.documentElement) out += '\n<!--IFRAME-->' + d.documentElement.outerHTML;
                  } catch(e) {}
                }
                return out;
              } catch(e) { return ''; }
            })();
        """.trimIndent()
        view.evaluateJavascript(js) { result ->
            reading = false
            val html = runCatching {
                val value = JSONTokener(result).nextValue()
                value as? String
            }.getOrNull().orEmpty()
            if (html.isBlank()) {
                Toast.makeText(this, "没读到页面内容，请在课表页面再试一次", Toast.LENGTH_SHORT).show()
            } else {
                AppLogger.i("EduWeb", "读取教务页面 ${html.length} 字符")
                setResult(RESULT_OK, Intent().putExtra("html", html).putExtra("title", pageTitle))
                finish()
            }
        }
    }
}

@Composable
private fun EduWebScreen(
    url: String,
    title: String,
    progress: Int,
    reading: Boolean,
    showUrlDialog: Boolean,
    urlInput: String,
    onUrlInput: (String) -> Unit,
    onOpenUrl: () -> Unit,
    onDismissUrl: () -> Unit,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onRead: () -> Unit,
    onEditUrl: () -> Unit,
    onWebView: (WebView) -> Unit,
    onPage: (String) -> Unit,
    onTitle: (String) -> Unit,
    onProgress: (Int) -> Unit
) {
    BackHandler { onBack() }

    Column(Modifier.fillMaxSize().background(XColor.Cream).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = XColor.Ink, maxLines = 1)
                Text(url.ifBlank { "登录教务系统" }, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, maxLines = 1)
            }
            IconButton(onClick = onEditUrl) {
                Icon(Icons.Rounded.Search, contentDescription = "更改地址", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "刷新", tint = XColor.InkSecondary, modifier = Modifier.size(20.dp))
            }
            Button(
                onClick = onRead,
                enabled = !reading,
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (reading) "读取中" else "读取课表", style = MaterialTheme.typography.labelMedium)
            }
        }
        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = progress / 100f,
                modifier = Modifier.fillMaxWidth(),
                color = XColor.Pine,
                trackColor = XColor.Track
            )
        }
        Box(Modifier.weight(1f)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        onWebView(this)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            Surface(
                color = XColor.WheatSoft.copy(alpha = 0.94f),
                modifier = Modifier.align(Alignment.TopCenter).padding(10.dp),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(
                    "登录后打开课表页面，再点右上角「读取课表」",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.WheatDeep,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }

    if (showUrlDialog) {
        AlertDialog(
            onDismissRequest = onDismissUrl,
            title = { Text("教务系统地址") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "填学校教务系统的网址。登录后打开课表页，小满会读取页面内容自动识别课程、教室、老师、时间。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = onUrlInput,
                        placeholder = { Text("https://jw.example.edu.cn") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = { TextButton(onClick = onOpenUrl) { Text("打开") } },
            dismissButton = { TextButton(onClick = onDismissUrl) { Text("取消") } }
        )
    }
}
