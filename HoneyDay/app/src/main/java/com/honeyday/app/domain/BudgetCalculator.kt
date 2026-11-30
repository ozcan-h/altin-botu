package com.honeyday.app.domain

import com.honeyday.app.core.Money
import com.honeyday.app.data.db.BudgetEntity
import com.honeyday.app.data.db.CategoryEntity

enum class BudgetLevel { OK, WARNING, EXCEEDED }

data class BudgetStatus(
    val budget: BudgetEntity,
    val category: CategoryEntity?,
    val spent: Long,
) {
    val limit: Long get() = budget.monthlyLimit
    val remaining: Long get() = limit - spent
    val ratio: Float get() = Money.ratio(spent, limit)
    val percent: Int get() = Money.percent(spent, limit)
    val level: BudgetLevel get() = BudgetCalculator.level(spent, limit)
}

object BudgetCalculator {
    /** Bütçenin %80'i aşıldığında uyarı verilir. */
    const val WARNING_PERCENT = 80

    fun level(spent: Long, limit: Long): BudgetLevel = when {
        limit <= 0 -> BudgetLevel.OK
        spent > limit -> BudgetLevel.EXCEEDED
        spent * 100 >= limit * WARNING_PERCENT -> BudgetLevel.WARNING
        else -> BudgetLevel.OK
    }

    fun statuses(
        budgets: List<BudgetEntity>,
        categories: List<CategoryEntity>,
        spendingByCategory: Map<Long?, Long>,
    ): List<BudgetStatus> {
        val catById = categories.associateBy { it.id }
        return budgets.map { b ->
            BudgetStatus(b, catById[b.categoryId], (spendingByCategory[b.categoryId] ?: 0L).coerceAtLeast(0))
        }.sortedByDescending { it.ratio }
    }
}
