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
    val timestamp: Long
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

data class BudgetSnapshot(
    val currency: Currency,
    val monthlyIncome: Double,
    val extraIncomeTotal: Double,
    val totalFixedBills: Double,
    val totalMonthExpenses: Double,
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
            "$sign${currency.symbol}$num"
        } else {
            "$sign$num ${currency.symbol}"
        }
    }
}
