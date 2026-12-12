@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)
package com.xiaoman.campus.ui.quick

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.model.EXPENSE_CATEGORIES
import com.xiaoman.campus.data.model.INCOME_CATEGORIES
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.ui.components.GradientOrb
import com.xiaoman.campus.ui.components.PillSwitch
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

@Composable
fun QuickRecordScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenBody: () -> Unit = {}
) {
    val vm: QuickRecordViewModel = viewModel(factory = SimpleVmFactory { QuickRecordViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by container.settingsStore.flow.collectAsStateWithLifecycle(
        initialValue = com.xiaoman.campus.data.AppSettings()
    )
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recognizing by remember { mutableStateOf(false) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (!settings.visionEnabled) {
            Toast.makeText(context, "识图没开启，先去 AI 设置打开", Toast.LENGTH_SHORT).show()
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            recognizing = true
            runCatching {
                val bitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    ?: error("图片读不出来")
                val maxSide = 1280
                val scale = minOf(1f, maxSide.toFloat() / maxOf(bitmap.width, bitmap.height))
                val scaled = if (scale < 1f) {
                    Bitmap.createScaledBitmap(
                        bitmap,
                        (bitmap.width * scale).toInt().coerceAtLeast(1),
                        (bitmap.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                } else bitmap
                val bos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, bos)
                val dataUrl = "data:image/jpeg;base64," + Base64.encodeToString(bos.toByteArray(), Base64.NO_WRAP)
                container.visionRecordService.record(dataUrl, state.input).getOrThrow()
            }.onSuccess { message ->
                Toast.makeText(
                    context,
                    message.ifBlank { "识图完成，结果已写入对应页面" },
                    Toast.LENGTH_LONG
                ).show()
            }.onFailure {
                Toast.makeText(context, "识图失败：${it.message?.take(60) ?: "再试一张"}", Toast.LENGTH_LONG).show()
            }
            recognizing = false
        }
    }
    BackHandler { onBack() }

    when {
        state.commit != null -> QuickSuccess(
            state = state,
            onAgain = vm::reset,
            onDone = onBack,
            onOpenBody = onOpenBody
        )
        state.result != null -> QuickConfirm(
            state = state,
            onBack = { vm.reset() },
            onDismiss = onBack,
            vm = vm,
            accounts = settings.accounts
        )
        else -> QuickInput(
            state = state,
            onBack = onBack,
            onInput = vm::setInput,
            onParse = vm::parse,
            onPickImage = { imagePicker.launch("image/*") },
            recognizing = recognizing,
            visionEnabled = settings.visionEnabled
        )
    }
}

@Composable
private fun QuickInput(
    state: QuickUiState,
    onBack: () -> Unit,
    onInput: (String) -> Unit,
    onParse: () -> Unit,
    onPickImage: () -> Unit,
    recognizing: Boolean,
    visionEnabled: Boolean
) {
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("AI 速记", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                Text("说一句，账和饭都帮你记好", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                XiaomanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientOrb(44.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("你随便说，我来整理", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                            Text(
                                "会先提取概要，等你确认后才写入",
                                style = MaterialTheme.typography.bodySmall,
                                color = XColor.InkSecondary
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedTextField(
                        value = state.input,
                        onValueChange = onInput,
                        placeholder = {
                            Text(
                                "比如：我今天中午吃的黄焖鸡 花费14.88元\n或者：下午喝了杯蜜雪冰城 8块",
                                color = XColor.InkTertiary
                            )
                        },
                        minLines = 5,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onParse,
                        enabled = !state.parsing && state.input.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine, disabledContainerColor = XColor.Track),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        if (state.parsing) {
                            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("正在听懂你的话…")
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("帮我整理一下")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onPickImage,
                        enabled = visionEnabled && !recognizing && !state.parsing,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (recognizing) {
                            CircularProgressIndicator(Modifier.size(16.dp), color = XColor.Pine, strokeWidth = 2.dp)
                            Spacer(Modifier.width(7.dp))
                            Text("正在看图…")
                        } else {
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (visionEnabled) "传图片识别（课表 / 食物 / 账单）"
                                else "识图没开启，先去 AI 设置打开"
                            )
                        }
                    }
                    if (state.error != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(state.error, style = MaterialTheme.typography.bodySmall, color = XColor.Danger)
                    }
                }
            }
            item {
                Text("试试这样说", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary)
                Spacer(Modifier.height(8.dp))
                val examples = listOf(
                    "今天中午吃的黄焖鸡，花费14.88元",
                    "下午喝了杯蜜雪冰城奶茶，8块",
                    "兼职发了300工资",
                    "记一下：周五交高数作业",
                    "晚饭吃了螺蛳粉和一杯冰美式"
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    examples.forEach { example ->
                        Surface(
                            onClick = { onInput(example) },
                            shape = RoundedCornerShape(12.dp),
                            color = XColor.Surface,
                            border = BorderStroke(1.dp, XColor.Line)
                        ) {
                            Text(
                                example,
                                style = MaterialTheme.typography.labelMedium,
                                color = XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
            item {
                XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                    Text("它会帮你做什么", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Spacer(Modifier.height(8.dp))
                    listOf(
                        "1. 把一句话整理成「账本 + 饮食」两条记录",
                        "2. 计算蛋白质、脂肪、碳水、糖、钠、纤维和维生素",
                        "3. 你确认后才写入，不会自己乱记",
                        "4. 没配置 AI 也能用本地规则识别常见说法"
                    ).forEach {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickConfirm(
    state: QuickUiState,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
    vm: QuickRecordViewModel,
    accounts: List<String>
) {
    val result = state.result ?: return
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(19.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("确认一下", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                Text("没问题再写入", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
            TextButton(onClick = onBack) { Text("重新说", color = XColor.Pine) }
        }
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                XiaomanCard(background = XColor.PineSoft.copy(alpha = 0.45f), borderColor = Color.Transparent) {
                    Row(verticalAlignment = Alignment.Top) {
                        GradientOrb(36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("听懂了", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                                Spacer(Modifier.width(6.dp))
                                Tag(
                                    if (result.source == "ai") "AI 提取" else "本地提取",
                                    XColor.Surface.copy(alpha = 0.8f),
                                    XColor.PineDeep
                                )
                                if (result.ledger != null && result.meal != null) {
                                    Spacer(Modifier.width(5.dp))
                                    Tag("账本 + 饮食", XColor.WheatSoft, XColor.WheatDeep)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(result.summary, style = MaterialTheme.typography.bodyMedium, color = XColor.Ink)
                            if (result.reply.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text("“${result.reply}”", style = MaterialTheme.typography.bodySmall, color = XColor.PineDeep)
                            }
                        }
                    }
                }
            }

            if (result.ledger != null) {
                item {
                    LedgerConfirmCard(state, result.ledger, vm, accounts)
                }
            }
            if (result.meal != null) {
                item {
                    MealConfirmCard(state, result.meal, vm)
                }
            }
            if (result.note != null) {
                item {
                    NoteConfirmCard(state, result.note, vm)
                }
            }
            item {
                if (state.error != null) {
                    Text(state.error, style = MaterialTheme.typography.bodySmall, color = XColor.Danger)
                }
                Button(
                    onClick = vm::confirm,
                    enabled = !state.committing && (state.writeLedger || state.writeMeal || state.writeNote),
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine, disabledContainerColor = XColor.Track),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    if (state.committing) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("确认写入")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "确认后才会写进账本 / 饮食记录，不会自己乱记。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun LedgerConfirmCard(
    state: QuickUiState,
    ledger: com.xiaoman.campus.data.model.ParsedLedger,
    vm: QuickRecordViewModel,
    accounts: List<String>
) {
    var amountText by remember { mutableStateOf(MoneyUtils.formatShort(ledger.amount)) }
    var noteText by remember { mutableStateOf(ledger.note) }
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Wallet, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text("账本", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Spacer(Modifier.weight(1f))
            Text(if (state.writeLedger) "写入" else "不写", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            Spacer(Modifier.width(4.dp))
            PillSwitch(state.writeLedger) { vm.toggleWriteLedger(it) }
        }
        if (state.writeLedger) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("expense" to "支出", "income" to "收入").forEach { (value, label) ->
                    val active = ledger.type == value
                    Surface(
                        onClick = { vm.updateLedgerType(value) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) XColor.Pine else XColor.Surface,
                        border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) Color.White else XColor.InkSecondary, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = {
                        amountText = it.filter { c -> c.isDigit() || c == '.' }
                        amountText.toDoubleOrNull()?.let { v -> vm.updateLedgerAmount(v) }
                    },
                    label = { Text("金额") },
                    prefix = { Text("¥") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("分类", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                    Text(ledger.category, style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("分类", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            Spacer(Modifier.height(5.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (if (ledger.type == "income") INCOME_CATEGORIES else EXPENSE_CATEGORIES).forEach { cat ->
                    SmallChoice(cat, ledger.category == cat) { vm.updateLedgerCategory(cat) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("账户", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            Spacer(Modifier.height(5.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                accounts.forEach { acc ->
                    SmallChoice(acc, ledger.account == acc) { vm.updateLedgerAccount(acc) }
                }
            }
            if (ledger.tags.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    ledger.tags.forEach { Tag(it, XColor.PineSoft, XColor.PineDeep) }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it; vm.updateLedgerNote(it) },
                label = { Text("备注") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Text("时间 ${DateUtils.formatTime(ledger.time)}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
        }
    }
}

@Composable
private fun MealConfirmCard(
    state: QuickUiState,
    meal: com.xiaoman.campus.data.model.ParsedMeal,
    vm: QuickRecordViewModel
) {
    val total = meal.items.fold(Nutrition.ZERO) { acc, item -> acc + (item.nutrition ?: Nutrition.ZERO) }
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Restaurant, contentDescription = null, tint = XColor.WheatDeep, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text("饮食", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Spacer(Modifier.weight(1f))
            Text(if (state.writeMeal) "写入" else "不写", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            Spacer(Modifier.width(4.dp))
            PillSwitch(state.writeMeal) { vm.toggleWriteMeal(it) }
        }
        if (state.writeMeal) {
            Spacer(Modifier.height(10.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MealType.entries.forEach { type ->
                    SmallChoice("${type.emoji} ${type.label}", meal.mealType == type.label) { vm.updateMealType(type.label) }
                }
            }
            Spacer(Modifier.height(10.dp))
            meal.items.forEachIndexed { index, item ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.6f)))
                }
                androidx.compose.runtime.key(item.name, index) {
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.width(5.dp))
                                if (item.matchedFoodId == null && item.per100g != null) {
                                    Tag("AI估算", XColor.WheatSoft, XColor.WheatDeep)
                                } else if (item.matchedFoodId != null) {
                                    Tag("本地库", XColor.PineSoft, XColor.PineDeep)
                                }
                            }
                            Text(
                                if (item.nutrition != null) {
                                    "${item.nutrition.kcal.toInt()} kcal · 蛋白 ${item.nutrition.protein.roundToInt()}g · 脂肪 ${item.nutrition.fat.roundToInt()}g · 碳水 ${item.nutrition.carbs.roundToInt()}g"
                                } else {
                                    "本地食物库没找到，这条不会计入营养"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.nutrition == null) XColor.Danger else XColor.InkTertiary
                            )
                        }
                        ItemGramsField(item.grams) { vm.updateItemGrams(index, it) }
                        IconButton(onClick = { vm.removeItem(index) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(17.dp))
                        }
                    }
                }
                }
            }
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(XColor.PineSoft.copy(alpha = 0.45f)).padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("这顿合计", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                    Spacer(Modifier.weight(1f))
                    Text("${total.kcal.toInt()} kcal", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    "蛋白质 ${total.protein.roundToInt()}g · 脂肪 ${total.fat.roundToInt()}g · 碳水 ${total.carbs.roundToInt()}g · 糖 ${total.sugar.roundToInt()}g · 钠 ${total.sodium.toInt()}mg",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "纤维 ${total.fiber.roundToInt()}g · 维C ${total.vc.roundToInt()}mg · 钙 ${total.calcium.toInt()}mg · 铁 ${total.iron.roundToInt()}mg",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
            Spacer(Modifier.height(4.dp))
            Text("时间 ${DateUtils.formatTime(meal.time)}", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
        }
    }
}

@Composable
private fun ItemGramsField(grams: Double, onChange: (Double) -> Unit) {
    var text by remember { mutableStateOf(grams.toInt().toString()) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it.filter { c -> c.isDigit() || c == '.' }
                text.toDoubleOrNull()?.let(onChange)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.width(76.dp)
        )
        Text("g", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun NoteConfirmCard(
    state: QuickUiState,
    note: String,
    vm: QuickRecordViewModel
) {
    var text by remember { mutableStateOf(note) }
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EditNote, contentDescription = null, tint = XColor.Info, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(7.dp))
            Text("便签", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Spacer(Modifier.weight(1f))
            Text(if (state.writeNote) "写入" else "不写", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
            Spacer(Modifier.width(4.dp))
            PillSwitch(state.writeNote) { vm.toggleWriteNote(it) }
        }
        if (state.writeNote) {
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; vm.updateNote(it) },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SmallChoice(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = if (selected) XColor.Pine else XColor.Surface,
        border = BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) Color.White else XColor.InkSecondary,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun QuickSuccess(
    state: QuickUiState,
    onAgain: () -> Unit,
    onDone: () -> Unit,
    onOpenBody: () -> Unit
) {
    val commit = state.commit ?: return
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Box(
                Modifier.size(74.dp).clip(CircleShape).background(XColor.PineSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = XColor.Pine, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("记好了", style = MaterialTheme.typography.headlineMedium, color = XColor.Ink)
            Text(commit.message, style = MaterialTheme.typography.bodyMedium, color = XColor.InkSecondary)
        }
        if (commit.alerts.isNotEmpty()) {
            item {
                XiaomanCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌿", fontSize = 18.sp)
                        Spacer(Modifier.width(7.dp))
                        Text("今天已经够了", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    }
                    Spacer(Modifier.height(6.dp))
                    commit.alerts.forEach {
                        Text("· $it", style = MaterialTheme.typography.bodySmall, color = XColor.PineDeep, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
        }
        if (commit.skippedFoods.isNotEmpty()) {
            item {
                XiaomanCard(background = XColor.WheatSoft.copy(alpha = 0.5f), borderColor = Color.Transparent) {
                    Text("这几样没算营养", style = MaterialTheme.typography.titleSmall, color = XColor.Ink)
                    Text(
                        "${commit.skippedFoods.joinToString("、")} 在本地库没找到，可以到「食物库 → 自定义食物」补上营养信息。",
                        style = MaterialTheme.typography.bodySmall,
                        color = XColor.InkSecondary
                    )
                }
            }
        }
        item {
            Button(
                onClick = onOpenBody,
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text("看看身体数据") }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(onClick = onAgain, shape = RoundedCornerShape(14.dp), color = XColor.Surface, border = BorderStroke(1.dp, XColor.Line), modifier = Modifier.weight(1f)) {
                    Text("再记一笔", style = MaterialTheme.typography.labelLarge, color = XColor.Pine, modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
                Surface(onClick = onDone, shape = RoundedCornerShape(14.dp), color = XColor.Surface, border = BorderStroke(1.dp, XColor.Line), modifier = Modifier.weight(1f)) {
                    Text("完成", style = MaterialTheme.typography.labelLarge, color = XColor.InkSecondary, modifier = Modifier.fillMaxWidth().padding(vertical = 13.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}
