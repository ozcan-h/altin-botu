package com.honeyday.app.domain

import com.honeyday.app.core.Money
import com.honeyday.app.data.db.SavingsGoalEntity
import com.honeyday.app.data.db.SavingsTransactionEntity

data class GoalProgress(
    val goal: SavingsGoalEntity,
    val saved: Long,
    val transactions: List<SavingsTransactionEntity>,
) {
    val remaining: Long get() = (goal.targetAmount - saved).coerceAtLeast(0)
    val percent: Int get() = Money.percent(saved, goal.targetAmount).coerceAtMost(100)
    val ratio: Float get() = Money.ratio(saved, goal.targetAmount).coerceIn(0f, 1f)
    val isReached: Boolean get() = saved >= goal.targetAmount
}

/**
 * Birikim hedefleri SANALDIR: gerçek hesap bakiyelerini değiştirmez ve net varlığa
 * eklenmez (para zaten bir hesapta duruyor; tekrar saymak çift sayım olur).
 */
object SavingsCalculator {
    fun progress(goals: List<SavingsGoalEntity>, txs: List<SavingsTransactionEntity>): List<GoalProgress> {
        val grouped = txs.groupBy { it.goalId }
        return goals.map { g ->
            val list = grouped[g.id].orEmpty().sortedByDescending { it.date }
            GoalProgress(g, list.sumOf { it.amount }, list)
        }
    }

    /** Çekilmek istenen tutar mevcut birikimi aşamaz. */
    fun canWithdraw(saved: Long, amount: Long): Boolean = amount in 1..saved
}
