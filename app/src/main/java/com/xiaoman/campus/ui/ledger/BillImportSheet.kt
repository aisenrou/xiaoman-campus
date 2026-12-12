@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.xiaoman.campus.ui.ledger

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.bill.BillImporter
import com.xiaoman.campus.data.bill.BillParseResult
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BillImportSheet(
    onDismiss: () -> Unit,
    onImport: (List<TransactionEntity>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BillParseResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            loading = true
            error = null
            result = null
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: error("读不到文件")
                    val name = runCatching {
                        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                            if (cursor.moveToFirst()) {
                                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                                if (index >= 0) cursor.getString(index) else null
                            } else null
                        }
                    }.getOrNull() ?: uri.lastPathSegment.orEmpty()
                    BillImporter.parse(bytes, name)
                }
            }
            parsed.onSuccess { result = it }
                .onFailure { error = it.message ?: "账单解析失败"; }
            loading = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = XColor.Paper,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(CircleShape).background(XColor.Line)) }
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding()
                .padding(horizontal = 20.dp).padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("导入旧账本 / 支付账单", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                    Text("支持 XLSX、CSV、TSV，没有表头也能自动识别", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "关闭", tint = XColor.InkSecondary)
                }
            }
            Spacer(Modifier.height(8.dp))
            XiaomanCard(padding = PaddingValues(14.dp), background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                Text("微信：我 → 服务 → 钱包 → 账单 → 常见问题 → 下载账单 → 用于个人对账", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Text("支付宝：我的 → 账单 → 右上角… → 开具交易流水证明 → 用于个人对账", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Text("其他记账 App：在「设置 / 数据 / 导出」里导出 XLSX、CSV 或 TSV。有没有表头都可以，每行带时间和金额就能导入。", style = MaterialTheme.typography.bodySmall, color = XColor.Ink)
                Text("微信新版账单默认是 XLSX，直接选即可；下载到的是压缩包时先解压（有密码的需要自己解压）。重复导入会自动跳过。", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { picker.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel", "application/octet-stream", "*/*")) },
                enabled = !loading,
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (loading) {
                    CircularProgressIndicator(Modifier.size(17.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(7.dp))
                    Text("正在解析…")
                } else {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("选择 XLSX / CSV / TSV 文件")
                }
            }
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = XColor.Danger)
            }
            result?.let { data ->
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Tag(data.source, XColor.PineSoft, XColor.PineDeep)
                    Spacer(Modifier.width(6.dp))
                    Text("${data.transactions.size} 笔", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "支出 ¥${MoneyUtils.formatShort(data.totalExpense)} · 收入 ¥${MoneyUtils.formatShort(data.totalIncome)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                data.warnings.forEach {
                    Text("· $it", style = MaterialTheme.typography.labelSmall, color = XColor.WheatDeep, modifier = Modifier.padding(top = 3.dp))
                }
                Spacer(Modifier.height(8.dp))
                if (data.transactions.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().heightIn(max = 300.dp).clip(RoundedCornerShape(14.dp))
                            .background(XColor.Surface).padding(10.dp).verticalScroll(rememberScrollState())
                    ) {
                        data.transactions.take(60).forEach { tx ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        categoryEmoji(tx.category, tx.type) + " " + (tx.note.ifBlank { tx.category }),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = XColor.Ink,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        DateUtils.formatDateTime(tx.time) + " · " + tx.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = XColor.InkTertiary
                                    )
                                }
                                Text(
                                    (if (tx.type == "income") "+" else "-") + MoneyUtils.formatShort(tx.amount),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (tx.type == "income") XColor.Pine else XColor.Ink
                                )
                            }
                        }
                        if (data.transactions.size > 60) {
                            Text("…还有 ${data.transactions.size - 60} 笔", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            onImport(data.transactions)
                            Toast.makeText(context, "账单已导入", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("导入这些记录") }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
