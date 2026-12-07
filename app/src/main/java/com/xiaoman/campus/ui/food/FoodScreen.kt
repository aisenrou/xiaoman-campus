@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
package com.xiaoman.campus.ui.food

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBackIosNew
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.db.BodyMetricEntity
import com.xiaoman.campus.data.db.CustomFoodEntity
import com.xiaoman.campus.data.db.MealEntryEntity
import com.xiaoman.campus.data.model.FOOD_CATEGORIES
import com.xiaoman.campus.data.model.FoodItem
import com.xiaoman.campus.data.model.FoodNutrients
import com.xiaoman.campus.data.model.MealType
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.ui.components.EmptyHint
import com.xiaoman.campus.ui.components.MacroBar
import com.xiaoman.campus.ui.components.RingProgress
import com.xiaoman.campus.ui.components.SectionTitle
import com.xiaoman.campus.ui.components.SegmentedTabs
import com.xiaoman.campus.ui.components.Tag
import com.xiaoman.campus.ui.components.XiaomanCard
import com.xiaoman.campus.ui.theme.XColor
import com.xiaoman.campus.ui.util.SimpleVmFactory
import java.time.LocalTime
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun FoodScreen(
    container: AppContainer,
    initialAdd: Boolean = false,
    onNavigate: (String) -> Unit = {}
) {
    val vm: FoodViewModel = viewModel(factory = SimpleVmFactory { FoodViewModel(container) })
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val bodyHistory by container.bodyMetricsRepository.observeAll()
        .collectAsStateWithLifecycle(initialValue = emptyList<BodyMetricEntity>())
    var showBodyDialog by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(initialAdd) }
    var presetMeal by remember { mutableStateOf(MealType.atHour(LocalTime.now().hour)) }
    var presetFood by remember { mutableStateOf<FoodItem?>(null) }
    var showCustomFood by remember { mutableStateOf(false) }
    var alerts by remember { mutableStateOf<List<String>>(emptyList()) }
    var detail by remember { mutableStateOf<MealEntryEntity?>(null) }

    LaunchedEffect(Unit) {
        vm.alerts.collect { alerts = it }
    }

    Box(Modifier.fillMaxSize().statusBarsPadding()) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("饮食", style = MaterialTheme.typography.headlineMedium, color = XColor.Ink)
                        Text(
                            "记下今天吃了什么 · 本地食物库 ${state.allFoods.size} 种",
                            style = MaterialTheme.typography.bodySmall,
                            color = XColor.InkSecondary
                        )
                    }
                    Surface(
                        onClick = { onNavigate("body") },
                        shape = RoundedCornerShape(12.dp),
                        color = XColor.PineSoft
                    ) {
                        Row(Modifier.padding(horizontal = 11.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, tint = XColor.PineDeep, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("身体", style = MaterialTheme.typography.labelMedium, color = XColor.PineDeep)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            TodayFoodTab(
                state = state,
                bodyHistory = bodyHistory,
                onShiftDate = vm::shiftDate,
                onToday = vm::goToday,
                onAdd = { type ->
                    presetMeal = type
                    presetFood = null
                    showAdd = true
                },
                onEntry = { detail = it },
                onEditBody = { showBodyDialog = true },
                onOpenBody = { onNavigate("body") }
            )
        }
        FloatingActionButton(
            onClick = {
                presetFood = null
                presetMeal = MealType.atHour(LocalTime.now().hour)
                showAdd = true
            },
            containerColor = XColor.Pine,
            contentColor = Color.White,
            shape = CircleShape,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 22.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "记饮食")
        }
    }

    if (showAdd) {
        AddMealSheet(
            dateLabel = if (state.isToday) "今天" else "${state.dateObj.monthValue}月${state.dateObj.dayOfMonth}日",
            foods = state.allFoods,
            initialFood = presetFood,
            initialMealType = presetMeal,
            search = vm::searchFoods,
            onDismiss = { showAdd = false; presetFood = null },
            onAdd = { food, grams, meal ->
                vm.addMeal(food, grams, meal)
                showAdd = false
                presetFood = null
                Toast.makeText(context, "记好了", Toast.LENGTH_SHORT).show()
            },
            onAddCustom = { showCustomFood = true }
        )
    }
    if (showBodyDialog) {
        BodyQuickDialog(
            state = state,
            onDismiss = { showBodyDialog = false },
            onSave = { height, weight, age, gender, activity ->
                scope.launch {
                    container.settingsStore.edit {
                        it[SK.HEIGHT_CM] = height
                        it[SK.WEIGHT_KG] = weight
                        it[SK.AGE] = age
                        it[SK.GENDER] = gender
                        it[SK.ACTIVITY_LEVEL] = activity
                    }
                    container.bodyMetricsRepository.add(height, weight, "${age}岁 · $gender")
                    showBodyDialog = false
                    Toast.makeText(context, "身体档案更新了", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
    if (showCustomFood) {
        CustomFoodDialog(
            onDismiss = { showCustomFood = false },
            onSave = { food ->
                vm.saveCustom(food) {
                    Toast.makeText(context, "已加入本地食物库", Toast.LENGTH_SHORT).show()
                }
                showCustomFood = false
            }
        )
    }
    if (alerts.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { alerts = emptyList() },
            title = { Text("${state.settings.aiNickname} 提醒") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    alerts.forEach { Text("· $it", style = MaterialTheme.typography.bodyMedium) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    alerts = emptyList()
                    onNavigate("body")
                }) { Text("去身体看看") }
            },
            dismissButton = { TextButton(onClick = { alerts = emptyList() }) { Text("知道啦") } }
        )
    }
    if (detail != null) {
        MealDetailDialog(
            entry = detail!!,
            onDismiss = { detail = null },
            onUpdateGrams = { entry, grams ->
                vm.updateGrams(entry, grams)
                detail = null
            },
            onDelete = { entry ->
                vm.deleteMeal(entry)
                detail = null
            }
        )
    }
}

@Composable
private fun TodayFoodTab(
    state: FoodUiState,
    bodyHistory: List<BodyMetricEntity>,
    onShiftDate: (Int) -> Unit,
    onToday: () -> Unit,
    onAdd: (MealType) -> Unit,
    onEntry: (MealEntryEntity) -> Unit,
    onEditBody: () -> Unit,
    onOpenBody: () -> Unit
) {
    val mealTypes = remember(state.meals) {
        MealType.entries.filter {
            it in listOf(
                MealType.BREAKFAST, MealType.LUNCH, MealType.DINNER,
                MealType.LATE_NIGHT, MealType.MILK_TEA
            ) || state.meals.any { m -> m.mealType == it.label }
        }
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            DateNavigator(state, onShiftDate, onToday)
        }
        item {
            NutritionSummaryCard(state)
        }
        item {
            BodyProfileCard(
                state = state,
                history = bodyHistory,
                onEdit = onEditBody,
                onOpenBody = onOpenBody
            )
        }
        if (state.meals.isEmpty()) {
            item {
                XiaomanCard {
                    EmptyHint("🥢", "今天还没记吃的", "吃了什么，点右下角记一下")
                }
            }
        }
        items(mealTypes, key = { it.name }) { type ->
            MealSection(
                type = type,
                meals = state.meals.filter { it.mealType == type.label },
                onAdd = { onAdd(type) },
                onEntry = onEntry
            )
        }
        item {
            HealthCard(state)
        }
        item {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(XColor.PineSoft.copy(alpha = 0.45f)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🌱", fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "营养数据来自本地食物库，未联网也能算。缺的食物可以在食物库里自己加。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.PineDeep
                )
            }
        }
    }
}

@Composable
private fun DateNavigator(state: FoodUiState, onShiftDate: (Int) -> Unit, onToday: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = XColor.Surface, border = BorderStroke(1.dp, XColor.Line)) {
            IconButton(onClick = { onShiftDate(-1) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ChevronLeft, contentDescription = "前一天", tint = XColor.InkSecondary, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (state.isToday) "今天" else "${state.dateObj.monthValue}月${state.dateObj.dayOfMonth}日",
                style = MaterialTheme.typography.titleMedium,
                color = XColor.Ink
            )
            Text(
                "${DateUtils.weekdayCn(state.dateObj)} · ${if (state.meals.isEmpty()) "还没有记录" else "已记录 ${state.meals.size} 项"}",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkSecondary
            )
        }
        if (!state.isToday) {
            Text(
                "回到今天",
                style = MaterialTheme.typography.labelMedium,
                color = XColor.Pine,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onToday).padding(8.dp)
            )
        }
        Surface(shape = CircleShape, color = XColor.Surface, border = BorderStroke(1.dp, XColor.Line)) {
            IconButton(onClick = { onShiftDate(1) }, enabled = !state.isToday, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ChevronRight, contentDescription = "后一天", tint = if (state.isToday) XColor.Track else XColor.InkSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun NutritionSummaryCard(state: FoodUiState) {
    val n = state.nutrition
    val targets = state.bodyTargets
    val ratio = (n.kcal / targets.kcal.coerceAtLeast(1.0)).toFloat().coerceIn(0f, 1f)
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RingProgress(ratio, 88.dp, 9.dp, if (ratio >= 1f) XColor.Wheat else XColor.Pine) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${n.kcal.toInt()}", style = MaterialTheme.typography.titleLarge, color = XColor.Ink, fontWeight = FontWeight.Bold)
                    Text("/ ${targets.kcal.toInt()} kcal", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MacroBar("蛋白质", n.protein, targets.protein, "g", XColor.Pine, Modifier.fillMaxWidth())
                MacroBar("碳水", n.carbs, targets.carbs, "g", XColor.Wheat, Modifier.fillMaxWidth())
                MacroBar("脂肪", n.fat, targets.fat, "g", XColor.Berry, Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Tag(
                "健康 ${state.health.grade}",
                if (state.health.score >= 78) XColor.PineSoft else XColor.WheatSoft,
                if (state.health.score >= 78) XColor.PineDeep else XColor.WheatDeep
            )
            Spacer(Modifier.width(8.dp))
            Text(state.health.headline, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary, modifier = Modifier.weight(1f))
            Text("${state.health.score} 分", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
        }
        val over = state.statuses.filter { it.overLimit }
        if (over.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                over.take(3).forEach { Tag("${it.def.label}偏高", XColor.DangerSoft, XColor.Danger) }
            }
        }
    }
}

@Composable
private fun BodyProfileCard(
    state: FoodUiState,
    history: List<BodyMetricEntity>,
    onEdit: () -> Unit,
    onOpenBody: () -> Unit
) {
    val targets = state.bodyTargets
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("身体档案", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text(
                    if (targets.hasProfile) "按你的身高、体重、年龄和活动量算的" else "填一次，小满才知道你每天大概需要多少",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
            Tag(
                if (targets.hasProfile) "个性化" else "未填写",
                if (targets.hasProfile) XColor.PineSoft else XColor.WheatSoft,
                if (targets.hasProfile) XColor.PineDeep else XColor.WheatDeep
            )
        }
        if (!targets.hasProfile) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onEdit,
                colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                shape = RoundedCornerShape(13.dp),
                modifier = Modifier.fillMaxWidth()
            ) { Text("填写身高、体重和年龄") }
        } else {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProfileStat("身高", "${state.settings.heightCm.toInt()} cm")
                ProfileStat("体重", String.format("%.1f kg", state.settings.weightKg))
                ProfileStat("BMI", String.format("%.1f", targets.bmi))
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "建议每天 ${targets.kcal.toInt()} kcal · 蛋白 ${targets.protein.toInt()}g · 碳水 ${targets.carbs.toInt()}g · 脂肪 ${targets.fat.toInt()}g",
                style = MaterialTheme.typography.labelSmall,
                color = XColor.InkTertiary
            )
            val latest = history.firstOrNull()
            val previous = history.getOrNull(1)
            if (latest != null) {
                val diff = if (previous != null) latest.weightKg - previous.weightKg else 0.0
                Text(
                    if (previous == null) "初始记录：${String.format("%.1f", latest.weightKg)} kg"
                    else "上次记录后 ${if (diff >= 0) "+" else ""}${String.format("%.1f", diff)} kg",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (diff == 0.0) XColor.InkTertiary else XColor.WheatDeep,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    onClick = onEdit,
                    shape = RoundedCornerShape(11.dp),
                    color = XColor.PineSoft
                ) {
                    Text(
                        "记录变化",
                        style = MaterialTheme.typography.labelMedium,
                        color = XColor.PineDeep,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
                Surface(
                    onClick = onOpenBody,
                    shape = RoundedCornerShape(11.dp),
                    color = XColor.Surface,
                    border = BorderStroke(1.dp, XColor.Line)
                ) {
                    Text(
                        "看身体数据",
                        style = MaterialTheme.typography.labelMedium,
                        color = XColor.InkSecondary,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(XColor.Cream)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
        Text(value, style = MaterialTheme.typography.labelLarge, color = XColor.Ink)
    }
}

@Composable
private fun BodyQuickDialog(
    state: FoodUiState,
    onDismiss: () -> Unit,
    onSave: (height: Double, weight: Double, age: Int, gender: String, activity: String) -> Unit
) {
    var height by remember(state.settings.heightCm) {
        mutableStateOf(state.settings.heightCm.takeIf { it > 0 }?.let { it.toInt().toString() } ?: "")
    }
    var weight by remember(state.settings.weightKg) {
        mutableStateOf(state.settings.weightKg.takeIf { it > 0 }?.let { String.format("%.1f", it) } ?: "")
    }
    var age by remember(state.settings.age) {
        mutableStateOf(state.settings.age.takeIf { it > 0 }?.toString() ?: "")
    }
    var gender by remember(state.settings.gender) { mutableStateOf(state.settings.gender) }
    var activity by remember(state.settings.activityLevel) { mutableStateOf(state.settings.activityLevel) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("身体档案") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "小满会用这些算你每天大概需要多少热量和三大营养素，不会发给任何云端。",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = height,
                        onValueChange = { height = it.filter(Char::isDigit).take(3) },
                        label = { Text("身高 cm") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = weight,
                        onValueChange = { weight = it.filter { c -> c.isDigit() || c == '.' }.take(5) },
                        label = { Text("体重 kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = age,
                    onValueChange = { age = it.filter(Char::isDigit).take(2) },
                    label = { Text("年龄") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("性别", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("male" to "男", "female" to "女").forEach { (key, label) ->
                        Surface(
                            onClick = { gender = key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (gender == key) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (gender == key) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (gender == key) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Text("日常活动量", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("low" to "久坐", "moderate" to "正常", "high" to "运动多").forEach { (key, label) ->
                        Surface(
                            onClick = { activity = key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (activity == key) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (activity == key) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (activity == key) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                error?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = XColor.Danger) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val h = height.toDoubleOrNull()
                val w = weight.toDoubleOrNull()
                val a = age.toIntOrNull() ?: 20
                if (h == null || h !in 100.0..250.0) {
                    error = "身高填 100-250 cm"
                } else if (w == null || w !in 25.0..300.0) {
                    error = "体重填 25-300 kg"
                } else if (a !in 10..100) {
                    error = "年龄填 10-100"
                } else {
                    onSave(h, w, a, gender, activity)
                }
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun MealSection(
    type: MealType,
    meals: List<MealEntryEntity>,
    onAdd: () -> Unit,
    onEntry: (MealEntryEntity) -> Unit
) {
    XiaomanCard(padding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(type.emoji, fontSize = 19.sp)
            Spacer(Modifier.width(8.dp))
            Text(type.label, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Spacer(Modifier.weight(1f))
            if (meals.isNotEmpty()) {
                Text("${meals.sumOf { it.kcal }.toInt()} kcal", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
            }
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onAdd, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "添加到${type.label}", tint = XColor.Pine, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        if (meals.isEmpty()) {
            Text("还没记", style = MaterialTheme.typography.bodySmall, color = XColor.InkTertiary, modifier = Modifier.padding(vertical = 6.dp))
        } else {
            meals.forEachIndexed { index, entry ->
                if (index > 0) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(XColor.Line.copy(alpha = 0.5f)))
                }
                Row(
                    Modifier.fillMaxWidth().clickable { onEntry(entry) }.padding(vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(entry.foodName, style = MaterialTheme.typography.bodyLarge, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${entry.grams.toInt()}g · 蛋白 ${entry.protein.roundToInt()}g · 脂肪 ${entry.fat.roundToInt()}g",
                            style = MaterialTheme.typography.labelSmall,
                            color = XColor.InkTertiary
                        )
                    }
                    Text("${entry.kcal.toInt()} kcal", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                }
            }
        }
    }
}

@Composable
private fun HealthCard(state: FoodUiState) {
    XiaomanCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("这餐吃得怎么样", style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
                Text(
                    if (state.meals.isEmpty()) "记了才看得出来" else state.health.headline,
                    style = MaterialTheme.typography.bodySmall,
                    color = XColor.InkSecondary
                )
            }
            RingProgress((state.health.score / 100f).coerceIn(0f, 1f), 52.dp, 6.dp, XColor.Wheat) {
                Text("${state.health.score}", style = MaterialTheme.typography.labelLarge, color = XColor.Ink)
            }
        }
        Spacer(Modifier.height(8.dp))
        state.health.suggestions.forEach {
            Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("·", color = XColor.Wheat, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        }
    }
}

@Composable
private fun FoodLibraryTab(
    state: FoodUiState,
    search: (String, String) -> List<FoodItem>,
    onPick: (FoodItem) -> Unit,
    onAddCustom: () -> Unit,
    onDeleteCustom: (CustomFoodEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    val results = remember(query, category, state.allFoods) { search(query, category) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("搜黄焖鸡、螺蛳粉、奶茶…") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(18.dp)) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空", tint = XColor.InkTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FOOD_CATEGORIES) { cat ->
                    val selected = category == cat
                    Surface(
                        onClick = { category = cat },
                        shape = RoundedCornerShape(11.dp),
                        color = if (selected) XColor.Pine else XColor.Surface,
                        border = BorderStroke(1.dp, if (selected) XColor.Pine else XColor.Line)
                    ) {
                        Text(
                            cat,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Color.White else XColor.InkSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("共 ${results.size} 种", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary, modifier = Modifier.weight(1f))
                Surface(onClick = onAddCustom, shape = RoundedCornerShape(10.dp), color = XColor.WheatSoft) {
                    Text("＋ 自定义食物", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                }
            }
        }
        if (results.isEmpty()) {
            item { XiaomanCard { EmptyHint("🔍", "没找到这个食物", "换个说法，或者自己加一个") } }
        }
        items(results, key = { it.id }) { food ->
            val custom = state.customFoods.firstOrNull { "c${it.id}" == food.id }
            FoodLibraryRow(food, custom, onClick = { onPick(food) }, onDeleteCustom = { custom?.let { entity -> onDeleteCustom(entity) } })
        }
    }
}

@Composable
private fun FoodLibraryRow(
    food: FoodItem,
    custom: CustomFoodEntity?,
    onClick: () -> Unit,
    onDeleteCustom: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = XColor.Surface,
        border = BorderStroke(1.dp, XColor.Line.copy(alpha = 0.8f))
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(XColor.WheatSoft.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) { Text(foodEmoji(food.category), fontSize = 17.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(food.name, style = MaterialTheme.typography.bodyLarge, color = XColor.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (custom != null) {
                        Spacer(Modifier.width(5.dp))
                        Tag("自定义", XColor.PineSoft, XColor.PineDeep)
                    }
                }
                Text(
                    "${food.category} · 一份约${food.servingGrams}g · ${food.per100g.kcal.toInt()} kcal/100g",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkTertiary
                )
            }
            if (custom != null) {
                IconButton(onClick = onDeleteCustom, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "删除", tint = XColor.InkTertiary, modifier = Modifier.size(17.dp))
                }
            } else {
                Text(
                    "蛋白 ${food.per100g.protein.toInt()}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = XColor.InkSecondary
                )
            }
        }
    }
}

@Composable
private fun AddMealSheet(
    dateLabel: String,
    foods: List<FoodItem>,
    initialFood: FoodItem?,
    initialMealType: MealType,
    search: (String, String) -> List<FoodItem>,
    onDismiss: () -> Unit,
    onAdd: (FoodItem, Double, MealType) -> Unit,
    onAddCustom: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selected by remember { mutableStateOf(initialFood) }
    var grams by remember { mutableStateOf(initialFood?.servingGrams?.toString() ?: "100") }
    var mealType by remember { mutableStateOf(initialMealType) }
    var query by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("全部") }
    val results = remember(query, category, foods) { search(query, category) }
    val scrollState = rememberScrollState()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = XColor.Paper,
        dragHandle = { Box(Modifier.padding(top = 10.dp, bottom = 4.dp).width(36.dp).height(4.dp).clip(CircleShape).background(XColor.Line)) }
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .imePadding()
                .then(if (selected != null) Modifier.verticalScroll(scrollState) else Modifier)
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            if (selected == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("记饮食", style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                        Text("$dateLabel · 从本地食物库选", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    Surface(onClick = onAddCustom, shape = RoundedCornerShape(10.dp), color = XColor.WheatSoft) {
                        Text("自定义", style = MaterialTheme.typography.labelMedium, color = XColor.WheatDeep, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("今天吃了什么？") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = XColor.InkTertiary, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    items(FOOD_CATEGORIES) { cat ->
                        val active = category == cat
                        Surface(
                            onClick = { category = cat },
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) {
                    EmptyHint("😳", "没找到", "换个名字，或者加个自定义食物")
                } else {
                    LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(results, key = { it.id }) { food ->
                            Surface(
                                onClick = {
                                    selected = food
                                    grams = food.servingGrams.toString()
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = XColor.Surface
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(foodEmoji(food.category), fontSize = 17.sp)
                                    Spacer(Modifier.width(9.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(food.name, style = MaterialTheme.typography.bodyLarge, color = XColor.Ink)
                                        Text(
                                            "${food.category} · 一份约${food.servingGrams}g",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = XColor.InkTertiary
                                        )
                                    }
                                    Text("${food.per100g.kcal.toInt()} kcal", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                                }
                            }
                        }
                    }
                }
            } else {
                val food = selected!!
                val gramsValue = grams.toDoubleOrNull() ?: 0.0
                val nutrition = Nutrition.from(food.per100g, gramsValue / 100.0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selected = null }) {
                        Icon(Icons.Rounded.ArrowBackIosNew, contentDescription = "返回", tint = XColor.Ink, modifier = Modifier.size(18.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(food.name, style = MaterialTheme.typography.headlineSmall, color = XColor.Ink)
                        Text("${food.category} · ${food.unit}", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
                    }
                    Text("${nutrition.kcal.toInt()} kcal", style = MaterialTheme.typography.titleMedium, color = XColor.Pine)
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = grams,
                    onValueChange = { grams = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("吃了多少") },
                    suffix = { Text("克 / 毫升") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { mul ->
                        val value = (food.servingGrams * mul).roundToInt()
                        Surface(
                            onClick = { grams = value.toString() },
                            shape = RoundedCornerShape(10.dp),
                            color = XColor.Surface,
                            border = BorderStroke(1.dp, XColor.Line)
                        ) {
                            Text(
                                when (mul) { 0.5 -> "半份 "; 1.0 -> "一份 "; 1.5 -> "一份半 "; else -> "两份 " } + "${value}g",
                                style = MaterialTheme.typography.labelSmall,
                                color = XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                XiaomanCard(padding = PaddingValues(14.dp), background = XColor.PineSoft.copy(alpha = 0.4f), borderColor = Color.Transparent) {
                    Row {
                        MacroMini("热量", "${nutrition.kcal.toInt()}", "kcal", Modifier.weight(1f))
                        MacroMini("蛋白质", "${nutrition.protein.roundToInt()}", "g", Modifier.weight(1f))
                        MacroMini("脂肪", "${nutrition.fat.roundToInt()}", "g", Modifier.weight(1f))
                        MacroMini("碳水", "${nutrition.carbs.roundToInt()}", "g", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "糖 ${nutrition.sugar.roundToInt()}g · 钠 ${nutrition.sodium.toInt()}mg · 纤维 ${nutrition.fiber.roundToInt()}g · 维C ${nutrition.vc.roundToInt()}mg",
                        style = MaterialTheme.typography.labelSmall,
                        color = XColor.InkSecondary
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text("记在哪一顿", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                Spacer(Modifier.height(7.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MealType.entries.forEach { type ->
                        val active = mealType == type
                        Surface(
                            onClick = { mealType = type },
                            shape = RoundedCornerShape(11.dp),
                            color = if (active) XColor.Pine else XColor.Surface,
                            border = BorderStroke(1.dp, if (active) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                "${type.emoji} ${type.label}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { if (gramsValue > 0) onAdd(food, gramsValue, mealType) },
                    enabled = gramsValue > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = XColor.Pine),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("记下这顿", style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

@Composable
private fun MacroMini(label: String, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, style = MaterialTheme.typography.titleMedium, color = XColor.Ink)
            Text(" $unit", style = MaterialTheme.typography.labelSmall, color = XColor.InkTertiary)
        }
    }
}

@Composable
private fun MealDetailDialog(
    entry: MealEntryEntity,
    onDismiss: () -> Unit,
    onUpdateGrams: (MealEntryEntity, Double) -> Unit,
    onDelete: (MealEntryEntity) -> Unit
) {
    var grams by remember { mutableStateOf(entry.grams.toInt().toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(entry.foodName)
                Text("${entry.mealType} · ${entry.category}", style = MaterialTheme.typography.bodySmall, color = XColor.InkSecondary)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    MacroMini("热量", "${entry.kcal.toInt()}", "kcal", Modifier.weight(1f))
                    MacroMini("蛋白质", "${entry.protein.roundToInt()}", "g", Modifier.weight(1f))
                    MacroMini("脂肪", "${entry.fat.roundToInt()}", "g", Modifier.weight(1f))
                }
                Row {
                    MacroMini("碳水", "${entry.carbs.roundToInt()}", "g", Modifier.weight(1f))
                    MacroMini("糖", "${entry.sugar.roundToInt()}", "g", Modifier.weight(1f))
                    MacroMini("钠", "${entry.sodium.toInt()}", "mg", Modifier.weight(1f))
                }
                Row {
                    MacroMini("纤维", "${entry.fiber.roundToInt()}", "g", Modifier.weight(1f))
                    MacroMini("维C", "${entry.vc.roundToInt()}", "mg", Modifier.weight(1f))
                    MacroMini("钙", "${entry.calcium.toInt()}", "mg", Modifier.weight(1f))
                }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(
                    value = grams,
                    onValueChange = { grams = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("份量（克）") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onDelete(entry) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = XColor.Danger, modifier = Modifier.size(17.dp))
                        Text("删除", color = XColor.Danger)
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        grams.toDoubleOrNull()?.let { onUpdateGrams(entry, it) }
                    }) { Text("更新份量") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } }
    )
}

@Composable
private fun CustomFoodDialog(
    onDismiss: () -> Unit,
    onSave: (FoodItem) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("小吃") }
    var serving by remember { mutableStateOf("100") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var sugar by remember { mutableStateOf("") }
    var sodium by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    var vc by remember { mutableStateOf("") }
    var calcium by remember { mutableStateOf("") }
    var iron by remember { mutableStateOf("") }
    var advanced by remember { mutableStateOf(false) }
    var va by remember { mutableStateOf("") }
    var ve by remember { mutableStateOf("") }
    var vb1 by remember { mutableStateOf("") }
    var vb2 by remember { mutableStateOf("") }
    var zinc by remember { mutableStateOf("") }
    var potassium by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义食物") },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("营养值按每 100 克填写，参考包装上的营养成分表。", style = MaterialTheme.typography.labelSmall, color = XColor.InkSecondary)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("食物名称") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("分类", style = MaterialTheme.typography.labelMedium, color = XColor.InkSecondary)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FOOD_CATEGORIES.drop(1).forEach { cat ->
                        Surface(
                            onClick = { category = cat },
                            shape = RoundedCornerShape(9.dp),
                            color = if (category == cat) XColor.Pine else Color.Transparent,
                            border = BorderStroke(1.dp, if (category == cat) XColor.Pine else XColor.Line)
                        ) {
                            Text(
                                cat,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (category == cat) Color.White else XColor.InkSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(value = serving, onValueChange = { serving = it.filter { c -> c.isDigit() } }, label = { Text("一份大约多少克") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("热量 kcal", kcal, { kcal = it }, Modifier.weight(1f))
                    NumField("蛋白质 g", protein, { protein = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("脂肪 g", fat, { fat = it }, Modifier.weight(1f))
                    NumField("碳水 g", carbs, { carbs = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("糖 g", sugar, { sugar = it }, Modifier.weight(1f))
                    NumField("钠 mg", sodium, { sodium = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("纤维 g", fiber, { fiber = it }, Modifier.weight(1f))
                    NumField("维C mg", vc, { vc = it }, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumField("钙 mg", calcium, { calcium = it }, Modifier.weight(1f))
                    NumField("铁 mg", iron, { iron = it }, Modifier.weight(1f))
                }
                TextButton(onClick = { advanced = !advanced }) {
                    Text(if (advanced) "收起更多营养" else "填写更多营养（可选）")
                }
                if (advanced) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("维A μg", va, { va = it }, Modifier.weight(1f))
                        NumField("维E mg", ve, { ve = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("维B1 mg", vb1, { vb1 = it }, Modifier.weight(1f))
                        NumField("维B2 mg", vb2, { vb2 = it }, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField("锌 mg", zinc, { zinc = it }, Modifier.weight(1f))
                        NumField("钾 mg", potassium, { potassium = it }, Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val food = FoodItem(
                        id = "custom-${System.currentTimeMillis()}",
                        name = name.trim(),
                        category = category,
                        unit = "份",
                        servingGrams = serving.toIntOrNull() ?: 100,
                        per100g = FoodNutrients(
                            kcal = kcal.toDoubleOrNull() ?: 0.0,
                            protein = protein.toDoubleOrNull() ?: 0.0,
                            fat = fat.toDoubleOrNull() ?: 0.0,
                            carbs = carbs.toDoubleOrNull() ?: 0.0,
                            sugar = sugar.toDoubleOrNull() ?: 0.0,
                            sodium = sodium.toDoubleOrNull() ?: 0.0,
                            fiber = fiber.toDoubleOrNull() ?: 0.0,
                            va = va.toDoubleOrNull() ?: 0.0,
                            vc = vc.toDoubleOrNull() ?: 0.0,
                            ve = ve.toDoubleOrNull() ?: 0.0,
                            vb1 = vb1.toDoubleOrNull() ?: 0.0,
                            vb2 = vb2.toDoubleOrNull() ?: 0.0,
                            calcium = calcium.toDoubleOrNull() ?: 0.0,
                            iron = iron.toDoubleOrNull() ?: 0.0,
                            zinc = zinc.toDoubleOrNull() ?: 0.0,
                            potassium = potassium.toDoubleOrNull() ?: 0.0
                        ),
                        tags = listOf("自定义")
                    )
                    onSave(food)
                }
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onChange(v.filter { c -> c.isDigit() || c == '.' }) },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}

private fun foodEmoji(category: String): String = when (category) {
    "主食" -> "🍚"; "早餐" -> "🥟"; "食堂荤菜" -> "🍗"; "食堂素菜" -> "🥬"
    "汤粥" -> "🥣"; "快餐外卖" -> "🥡"; "面食" -> "🍜"; "小吃" -> "🍢"
    "水果" -> "🍎"; "饮品" -> "🥤"; "奶茶咖啡" -> "🧋"; "零食甜品" -> "🍪"
    "乳制品" -> "🥛"; "蛋豆制品" -> "🥚"; "方便速食" -> "🍜"; "西式快餐" -> "🍔"
    else -> "🍽️"
}
