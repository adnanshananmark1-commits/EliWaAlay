package com.eliwaalay.app.data

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class Currency(val code: String, val symbol: String) {
    USD("USD", "$"),
    EUR("EUR", "€"),
    SYP("SYP", "ل.س"),
    LBP("LBP", "ل.ل");

    companion object {
        fun fromCode(code: String?): Currency =
            entries.find { it.code.equals(code, ignoreCase = true) } ?: USD
    }
}

enum class PayCycle(val key: String) {
    MONTHLY("monthly"),
    WEEKLY("weekly");

    companion object {
        fun fromKey(key: String?): PayCycle =
            entries.find { it.key == key } ?: MONTHLY
    }
}

enum class DebtType(val key: String) {
    OWE_ME("owe_me"),   // إلي
    I_OWE("i_owe");     // عليّ

    companion object {
        fun fromKey(key: String?): DebtType =
            entries.find { it.key == key } ?: OWE_ME
    }
}

enum class ExpenseCategory(val key: String) {
    FOOD("food"),
    TRANSPORT("transport"),
    SHOPPING("shopping"),
    BILLS("bills"),
    HEALTH("health"),
    FUN("fun"),
    OTHER("other");

    companion object {
        fun fromKey(key: String?): ExpenseCategory =
            entries.find { it.key == key } ?: OTHER
    }
}

data class FixedBill(
    val id: String,
    val name: String,
    val amount: Double,
    val currency: Currency,
    val paidThisMonth: Boolean = false
)

data class DailyExpense(
    val id: String,
    val title: String,
    val amount: Double,
    val currency: Currency,
    val dateKey: String,
    val timestamp: Long,
    val category: ExpenseCategory = ExpenseCategory.OTHER
)

data class DebtEntry(
    val id: String,
    val personName: String,
    val phone: String = "",
    val type: DebtType,
    val amount: Double,
    val currency: Currency,
    val note: String = "",
    val dateKey: String,
    val settled: Boolean = false,
    val timestamp: Long
)

data class ExtraIncome(
    val id: String,
    val title: String,
    val amount: Double,
    val currency: Currency,
    val dateKey: String,
    val timestamp: Long
)

data class SavingsGoal(
    val id: String,
    val name: String,
    val targetAmount: Double,
    val savedAmount: Double,
    val currency: Currency,
    val targetDays: Int,
    val createdAt: Long
) {
    val remaining: Double get() = (targetAmount - savedAmount).coerceAtLeast(0.0)
    val progressPercent: Int get() = if (targetAmount > 0) ((savedAmount / targetAmount) * 100.0).toInt().coerceIn(0, 100) else 0
    val neededPerDay: Double get() = remaining / targetDays.coerceAtLeast(1)
    val neededPerWeek: Double get() = neededPerDay * 7.0
    val neededPerMonth: Double
        get() {
            val daysInMonth = java.util.Calendar.getInstance().getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            return minOf(remaining, neededPerDay * daysInMonth)
        }
}

data class UnifiedTotals(
    val displayCurrency: Currency,
    val totalOweMe: Double,
    val totalIOwe: Double,
    val netDebts: Double,
    val totalGoalSavings: Double,
    val netWealth: Double
)

data class MonthlyInsights(
    val currency: Currency,
    val thisMonthIncome: Double,
    val thisMonthSpent: Double,
    val lastMonthSpent: Double,
    val monthDiffPercent: Int?,
    val savingsRatePercent: Int,
    val topCategory: ExpenseCategory?,
    val topCategoryAmount: Double,
    val topSpendDays: List<Pair<String, Double>>
)

data class BudgetSnapshot(
    val currency: Currency,
    val monthlyIncome: Double,
    val extraIncomeTotal: Double,
    val totalFixedBills: Double,
    val totalMonthExpenses: Double,
    val dailyGoalReserve: Double,
    val monthlyGoalReserve: Double,
    val todayExpenses: Double,
    val remainingForMonth: Double,
    val daysLeftInMonth: Int,
    val dailyLimit: Double,
    val newDailyLimit: Double,
    val isOverspentToday: Boolean,
    val isOverMonthlyBudget: Boolean,
    val isNinetyPercentSpent: Boolean
)

object MoneyFormatter {
    private val symbols = DecimalFormatSymbols(Locale.US)
    private val decimalFmt = DecimalFormat("#,##0.##", symbols)
    private val wholeFmt = DecimalFormat("#,##0", symbols)

    fun format(amount: Double, currency: Currency): String {
        val abs = kotlin.math.abs(amount)
        val num = when (currency) {
            Currency.LBP, Currency.SYP -> wholeFmt.format(abs)
            Currency.USD, Currency.EUR -> decimalFmt.format(abs)
        }
        val sign = if (amount < -0.004) "-" else ""
        return if (currency == Currency.USD || currency == Currency.EUR) {
            "\u2066$sign${currency.symbol}$num\u2069"
        } else {
            "\u2066$sign$num ${currency.symbol}\u2069"
        }
    }

    /** Formats as a whole number with zero decimal places (BiDi-safe for Arabic RTL). */
    fun formatWhole(amount: Double, currency: Currency): String {
        val rounded = kotlin.math.floor(kotlin.math.abs(amount) + 0.0001).toLong()
        val num = wholeFmt.format(rounded)
        val sign = if (amount < -0.5) "-" else ""
        return if (currency == Currency.USD || currency == Currency.EUR) {
            "\u2066$sign${currency.symbol}$num\u2069"
        } else {
            "\u2066$sign$num ${currency.symbol}\u2069"
        }
    }
}
