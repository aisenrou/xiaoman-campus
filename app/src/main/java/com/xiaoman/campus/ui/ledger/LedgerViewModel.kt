package com.xiaoman.campus.ui.ledger

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.xiaoman.campus.data.AppContainer
import com.xiaoman.campus.data.AppSettings
import com.xiaoman.campus.data.DateUtils
import com.xiaoman.campus.data.MonthSummary
import com.xiaoman.campus.data.SK
import com.xiaoman.campus.data.db.TransactionEntity
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class LedgerUiState(
    val settings: AppSettings = AppSettings(),
    val month: String = DateUtils.monthKey(),
    val transactions: List<TransactionEntity> = emptyList(),
    val summary: MonthSummary = MonthSummary(),
    val prevSummary: MonthSummary = MonthSummary(),
    val budget: Double = 0.0,
    val allowanceReceived: Boolean = false
) {
    val prevMonthLabel: String
        get() {
            val d = LocalDate.parse("$month-01")
            return "${d.minusMonths(1).monthValue}月"
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class LedgerViewModel(private val container: AppContainer) : ViewModel() {

    private val month = MutableStateFlow(DateUtils.monthKey())
    private val settings = container.settingsStore.flow
    private val transactions = month.flatMapLatest { m -> container.ledgerRepository.observeMonth(m) }
    private val prevTransactions = month.flatMapLatest { m ->
        container.ledgerRepository.observeMonth(DateUtils.prevMonth(m))
    }

    val pendingAutoLedger = container.autoLedgerRepository.pending()
        .map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val state = combine(settings, month, transactions, prevTransactions) { s, m, tx, prev ->
        LedgerUiState(
            settings = s,
            month = m,
            transactions = tx.sortedByDescending { it.time },
            summary = container.ledgerRepository.summarize(tx),
            prevSummary = container.ledgerRepository.summarize(prev),
            budget = if (s.monthlyBudget > 0) s.monthlyBudget else s.monthAllowance,
            allowanceReceived = tx.any { it.type == "income" && it.category == "赈灾粮" }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LedgerUiState())

    fun changeMonth(delta: Int) {
        val d = LocalDate.parse("${month.value}-01").plusMonths(delta.toLong())
        val now = LocalDate.now()
        if (d.isAfter(now.withDayOfMonth(1))) return
        month.value = d.format(DateUtils.monthFmt)
    }

    fun save(entity: TransactionEntity) {
        viewModelScope.launch {
            if (entity.id == 0L) container.ledgerRepository.add(entity)
            else container.ledgerRepository.update(entity)
            container.ledgerRepository.ensureMonthlyAllowance()
            com.xiaoman.campus.data.widget.WidgetRefresh.refreshExpense(container.appContext)
        }
    }

    fun delete(entity: TransactionEntity) {
        viewModelScope.launch {
            container.ledgerRepository.delete(entity)
            com.xiaoman.campus.data.widget.WidgetRefresh.refreshExpense(container.appContext)
        }
    }

    fun saveBudget(
        monthlyBudget: Double,
        allowance: Double,
        allowanceDay: Int,
        autoAllowance: Boolean,
        categoryBudgets: Map<String, Double>
    ) {
        viewModelScope.launch {
            container.settingsStore.edit { p ->
                p[SK.MONTHLY_BUDGET] = monthlyBudget
                p[SK.MONTH_ALLOWANCE] = allowance
                p[SK.ALLOWANCE_DAY] = allowanceDay.coerceIn(1, 28)
                p[SK.ALLOWANCE_AUTO] = autoAllowance
            }
            container.settingsStore.setCategoryBudgets(categoryBudgets)
            if (autoAllowance) container.ledgerRepository.ensureMonthlyAllowance()
            com.xiaoman.campus.data.AppLogger.i("Ledger", "预算与赈灾粮设置已保存")
        }
    }

    fun importBills(list: List<TransactionEntity>, onDone: (Int) -> Unit) {
        viewModelScope.launch {
            val count = container.ledgerRepository.importBills(list)
            com.xiaoman.campus.data.widget.WidgetRefresh.refreshExpense(container.appContext)
            onDone(count)
        }
    }

    fun recordAllowanceNow() {
        viewModelScope.launch {
            val s = container.settingsStore.current()
            container.ledgerRepository.add(
                TransactionEntity(
                    type = "income",
                    amount = s.monthAllowance,
                    category = "赈灾粮",
                    account = s.accounts.firstOrNull() ?: "微信",
                    tags = "固定收入",
                    note = "本月的赈灾粮到账啦",
                    time = System.currentTimeMillis(),
                    source = "manual"
                )
            )
        }
    }
}
