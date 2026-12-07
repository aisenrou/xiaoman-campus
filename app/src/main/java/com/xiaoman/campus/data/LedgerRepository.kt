package com.xiaoman.campus.data

import com.xiaoman.campus.data.db.TransactionDao
import com.xiaoman.campus.data.db.TransactionEntity
import com.xiaoman.campus.data.model.QuickParseResult
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

data class MonthSummary(
    val expense: Double = 0.0,
    val income: Double = 0.0,
    val count: Int = 0,
    val byCategory: List<Pair<String, Double>> = emptyList(),
    val byDay: Map<Int, Double> = emptyMap(),
    val byAccount: List<Pair<String, Double>> = emptyList()
) {
    val balance: Double get() = income - expense
}

class LedgerRepository(
    private val dao: TransactionDao,
    private val settingsStore: SettingsStore
) {
    fun observeAll(): Flow<List<TransactionEntity>> = dao.observeAll()

    fun observeMonth(month: String): Flow<List<TransactionEntity>> {
        val (start, end) = DateUtils.monthRange(month)
        return dao.observeBetween(start, end)
    }

    fun observeBetween(start: Long, end: Long): Flow<List<TransactionEntity>> = dao.observeBetween(start, end)

    suspend fun add(t: TransactionEntity): Long {
        val id = dao.insert(t)
        AppLogger.i("Ledger", "新增${if (t.type == "income") "收入" else "支出"} ${MoneyUtils.format(t.amount)} 元 · ${t.category}")
        return id
    }

    suspend fun addResult(result: QuickParseResult): Long? {
        val ledger = result.ledger ?: return null
        return add(
            TransactionEntity(
                type = ledger.type,
                amount = ledger.amount,
                category = ledger.category,
                account = ledger.account,
                tags = ledger.tags.joinToString(","),
                note = ledger.note.ifBlank { result.summary },
                time = ledger.time,
                source = "ai"
            )
        )
    }

    suspend fun update(t: TransactionEntity) = dao.update(t)

    suspend fun delete(t: TransactionEntity) {
        dao.delete(t)
        AppLogger.i("Ledger", "删除一笔记录")
    }

    suspend fun deleteById(id: Long) {
        dao.getById(id)?.let { dao.delete(it) }
        AppLogger.i("Ledger", "撤回一笔记录 #$id")
    }

    suspend fun getBetween(start: Long, end: Long): List<TransactionEntity> = dao.getBetween(start, end)

    suspend fun importBills(list: List<TransactionEntity>): Int {
        val existing = dao.getExternalIds().toSet()
        val fresh = list.filter { it.externalId.isNotBlank() && it.externalId !in existing }
        if (fresh.isNotEmpty()) dao.insertAll(fresh)
        AppLogger.i("Ledger", "导入账单 ${fresh.size} 笔（跳过重复 ${list.size - fresh.size} 笔）")
        return fresh.size
    }

    suspend fun getAll(): List<TransactionEntity> = dao.getAll()

    suspend fun clear() = dao.clear()

    suspend fun importAll(list: List<TransactionEntity>) {
        dao.clear()
        dao.insertAll(list)
    }

    fun summarize(list: List<TransactionEntity>): MonthSummary {
        val expenseList = list.filter { it.type == "expense" }
        val incomeList = list.filter { it.type == "income" }
        val byCategory = expenseList.groupBy { it.category }
            .mapValues { e -> e.value.sumOf { it.amount } }
            .toList().sortedByDescending { it.second }
        val byAccount = expenseList.groupBy { it.account }
            .mapValues { e -> e.value.sumOf { it.amount } }
            .toList().sortedByDescending { it.second }
        val byDay = expenseList.groupBy {
            java.time.Instant.ofEpochMilli(it.time)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDate().dayOfMonth
        }.mapValues { e -> e.value.sumOf { it.amount } }
        return MonthSummary(
            expense = expenseList.sumOf { it.amount },
            income = incomeList.sumOf { it.amount },
            count = list.size,
            byCategory = byCategory,
            byDay = byDay,
            byAccount = byAccount
        )
    }

    /** 每月赈灾粮自动入账（默认开启，可在设置里关闭） */
    suspend fun ensureMonthlyAllowance() {
        val s = settingsStore.current()
        if (!s.allowanceAutoRecord || s.monthAllowance <= 0) return
        val now = LocalDate.now()
        if (now.dayOfMonth < s.allowanceDay) return
        val month = DateUtils.monthKey(now)
        val (start, end) = DateUtils.monthRange(month)
        val list = dao.getBetween(start, end)
        val exists = list.any { it.type == "income" && it.category == "赈灾粮" }
        if (exists) return
        val time = now.withDayOfMonth(s.allowanceDay)
            .atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() + 9 * 3600_000
        dao.insert(
            TransactionEntity(
                type = "income",
                amount = s.monthAllowance,
                category = "赈灾粮",
                account = s.accounts.firstOrNull() ?: "微信",
                tags = "固定收入",
                note = "本月的赈灾粮到账啦",
                time = time,
                source = "fixed"
            )
        )
        AppLogger.i("Ledger", "赈灾粮自动入账 ${MoneyUtils.format(s.monthAllowance)} 元")
    }

    /** 本月剩余可支配 / 每日建议 */
    fun dailyBudgetHint(summary: MonthSummary, monthlyBudget: Double): Pair<Double, Double> {
        val remaining = (monthlyBudget - summary.expense).coerceAtLeast(0.0)
        val now = LocalDate.now()
        val daysLeft = (now.lengthOfMonth() - now.dayOfMonth + 1).coerceAtLeast(1)
        return remaining to remaining / daysLeft
    }
}
