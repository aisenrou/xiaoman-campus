package com.xiaoman.campus.ui.quick

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.MoneyUtils
import com.xiaoman.campus.data.ai.CommitResult
import com.xiaoman.campus.data.model.Nutrition
import com.xiaoman.campus.data.model.ParsedMeal
import com.xiaoman.campus.data.model.QuickParseResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QuickUiState(
    val input: String = "",
    val parsing: Boolean = false,
    val result: QuickParseResult? = null,
    val error: String? = null,
    val writeLedger: Boolean = true,
    val writeMeal: Boolean = true,
    val writeNote: Boolean = true,
    val committing: Boolean = false,
    val commit: CommitResult? = null
)

class QuickRecordViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(QuickUiState())
    val state = _state.asStateFlow()

    fun setInput(text: String) {
        _state.update { it.copy(input = text) }
    }

    fun parse() {
        val text = _state.value.input.trim()
        if (text.isBlank()) {
            _state.update { it.copy(error = "先说点什么吧，比如：中午吃黄焖鸡花了14.88") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(parsing = true, error = null, commit = null) }
            runCatching { container.quickRecordService.parse(text) }
                .onSuccess { result ->
                    val actionable = result.ledger != null || result.meal != null || result.note != null
                    if (!actionable) {
                        _state.update {
                            it.copy(parsing = false, result = null, error = "这次没提取到记账、饮食或便签信息，换个说法再试试")
                        }
                    } else {
                        _state.update {
                            it.copy(
                                parsing = false,
                                result = result,
                                error = null,
                                writeLedger = result.ledger != null,
                                writeMeal = result.meal != null,
                                writeNote = result.note != null
                            )
                        }
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(parsing = false, error = e.message ?: "解析失败，再试一次") }
                }
        }
    }

    fun updateLedgerAmount(amount: Double) {
        _state.update { s ->
            val r = s.result ?: return@update s
            val newResult = refreshSummary(r.copy(ledger = r.ledger?.copy(amount = amount)))
            s.copy(result = newResult)
        }
    }

    fun updateLedgerType(type: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            val ledger = r.ledger ?: return@update s
            val categories = if (type == "income") com.xiaoman.campus.data.model.INCOME_CATEGORIES else com.xiaoman.campus.data.model.EXPENSE_CATEGORIES
            val category = if (ledger.category in categories) ledger.category else categories.first()
            s.copy(result = refreshSummary(r.copy(ledger = ledger.copy(type = type, category = category))))
        }
    }

    fun updateLedgerNote(note: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = r.copy(ledger = r.ledger?.copy(note = note)))
        }
    }

    fun updateLedgerCategory(category: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = refreshSummary(r.copy(ledger = r.ledger?.copy(category = category))))
        }
    }

    fun updateLedgerAccount(account: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = refreshSummary(r.copy(ledger = r.ledger?.copy(account = account))))
        }
    }

    fun updateMealType(type: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = refreshSummary(r.copy(meal = r.meal?.copy(mealType = type))))
        }
    }

    fun updateItemGrams(index: Int, grams: Double) {
        if (grams <= 0) return
        _state.update { s ->
            val r = s.result ?: return@update s
            val meal: ParsedMeal = r.meal ?: return@update s
            val items = meal.items.mapIndexed { i, item ->
                if (i != index) item else {
                    val nutrition = item.per100g?.let { Nutrition.from(it, grams / 100.0) }
                    item.copy(grams = grams, nutrition = nutrition)
                }
            }
            s.copy(result = refreshSummary(r.copy(meal = meal.copy(items = items))))
        }
    }

    fun removeItem(index: Int) {
        _state.update { s ->
            val r = s.result ?: return@update s
            val meal = r.meal ?: return@update s
            val items = meal.items.filterIndexed { i, _ -> i != index }
            val newMeal = if (items.isEmpty()) null else meal.copy(items = items)
            s.copy(result = refreshSummary(r.copy(meal = newMeal)), writeMeal = newMeal != null)
        }
    }

    fun updateNote(note: String) {
        _state.update { s ->
            val r = s.result ?: return@update s
            s.copy(result = r.copy(note = note))
        }
    }

    fun toggleWriteLedger(enabled: Boolean) = _state.update { it.copy(writeLedger = enabled) }
    fun toggleWriteMeal(enabled: Boolean) = _state.update { it.copy(writeMeal = enabled) }
    fun toggleWriteNote(enabled: Boolean) = _state.update { it.copy(writeNote = enabled) }

    fun confirm() {
        val s = _state.value
        val r = s.result ?: return
        if (s.committing) return
        val draft = r.copy(
            ledger = if (s.writeLedger) r.ledger else null,
            meal = if (s.writeMeal) r.meal else null,
            note = if (s.writeNote) r.note else null
        )
        viewModelScope.launch {
            _state.update { it.copy(committing = true) }
            runCatching { container.quickRecordService.commit(draft) }
                .onSuccess { result ->
                    _state.update { it.copy(committing = false, commit = result) }
                }
                .onFailure { e ->
                    _state.update { it.copy(committing = false, error = e.message ?: "写入失败") }
                }
        }
    }

    fun reset() {
        _state.value = QuickUiState()
    }

    private fun refreshSummary(result: QuickParseResult): QuickParseResult {
        val parts = mutableListOf<String>()
        result.ledger?.let {
            parts.add(
                (if (it.type == "income") "收入" else "支出") + " ¥" + MoneyUtils.format(it.amount) +
                    " · " + it.category + " · " + it.account
            )
        }
        result.meal?.let { m ->
            val foods = m.items.joinToString("、") { "${it.name} ${it.grams.toInt()}g" }
            val kcal = m.items.sumOf { it.nutrition?.kcal ?: 0.0 }
            parts.add(m.mealType + " · " + foods + if (kcal > 0) " · 约 ${kcal.toInt()} kcal" else "")
        }
        return result.copy(summary = parts.joinToString("；").ifBlank { result.summary })
    }
}
