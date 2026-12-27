package com.eliwaalay.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

class DataStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val monthFmt = SimpleDateFormat("yyyy-MM", Locale.US)

    fun todayKey(): String = dateFmt.format(Date())
    fun currentMonthKey(): String = monthFmt.format(Date())

    // --- Setup & Salary ---
    var setupCompleted: Boolean
        get() = prefs.getBoolean(KEY_SETUP_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_SETUP_DONE, value).apply()

    var languageChosen: Boolean
        get() = prefs.getBoolean(KEY_LANG_CHOSEN, false)
        set(value) = prefs.edit().putBoolean(KEY_LANG_CHOSEN, value).apply()

    var pendingSetupWizard: Boolean
        get() = prefs.getBoolean(KEY_PENDING_WIZARD, false)
        set(value) = prefs.edit().putBoolean(KEY_PENDING_WIZARD, value).apply()

    var salaryAmount: Double
        get() = prefs.getString(KEY_SALARY_AMOUNT, "0")?.toDoubleOrNull() ?: 0.0
        set(value) = prefs.edit().putString(KEY_SALARY_AMOUNT, value.toString()).apply()

    var salaryCurrency: Currency
        get() = Currency.fromCode(prefs.getString(KEY_SALARY_CURRENCY, Currency.USD.code))
        set(value) = prefs.edit().putString(KEY_SALARY_CURRENCY, value.code).apply()

    var payCycle: PayCycle
        get() = PayCycle.fromKey(prefs.getString(KEY_PAY_CYCLE, PayCycle.MONTHLY.key))
        set(value) = prefs.edit().putString(KEY_PAY_CYCLE, value.key).apply()

    var paydayDay: Int
        get() = prefs.getInt(KEY_PAYDAY_DAY, 1).coerceIn(1, 31)
        set(value) = prefs.edit().putInt(KEY_PAYDAY_DAY, value.coerceIn(1, 31)).apply()

    // --- Manual Exchange Rates (display-only; never mutates saved transactions) ---
    var unifiedCurrency: Currency
        get() = Currency.fromCode(prefs.getString(KEY_UNIFIED_CURRENCY, Currency.USD.code))
        set(value) = prefs.edit().putString(KEY_UNIFIED_CURRENCY, value.code).apply()

    var rateEurToUsd: Double
        get() = prefs.getString(KEY_RATE_EUR_USD, "1.08")?.toDoubleOrNull()?.takeIf { it > 0 } ?: 1.08
        set(value) = prefs.edit().putString(KEY_RATE_EUR_USD, value.coerceAtLeast(0.01).toString()).apply()

    var rateUsdToLbp: Double
        get() = prefs.getString(KEY_RATE_USD_LBP, "89500")?.toDoubleOrNull()?.takeIf { it > 0 } ?: 89500.0
        set(value) = prefs.edit().putString(KEY_RATE_USD_LBP, value.coerceAtLeast(1.0).toString()).apply()

    var rateUsdToSyp: Double
        get() = prefs.getString(KEY_RATE_USD_SYP, "13000")?.toDoubleOrNull()?.takeIf { it > 0 } ?: 13000.0
        set(value) = prefs.edit().putString(KEY_RATE_USD_SYP, value.coerceAtLeast(1.0).toString()).apply()

    var autoRatesEnabled: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RATES_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RATES_ENABLED, value).apply()

    var lastRatesUpdateTs: Long
        get() = prefs.getLong(KEY_LAST_RATES_UPDATE_TS, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_RATES_UPDATE_TS, value).apply()

    var lastRankLevel: Int
        get() = prefs.getInt(KEY_LAST_RANK_LEVEL, 0)
        set(value) = prefs.edit().putInt(KEY_LAST_RANK_LEVEL, value).apply()

    fun convertAmount(amount: Double, from: Currency, to: Currency): Double {
        if (from == to) return amount
        val inUsd = when (from) {
            Currency.USD -> amount
            Currency.EUR -> amount * rateEurToUsd
            Currency.LBP -> amount / rateUsdToLbp
            Currency.SYP -> amount / rateUsdToSyp
        }
        return when (to) {
            Currency.USD -> inUsd
            Currency.EUR -> inUsd / rateEurToUsd
            Currency.LBP -> inUsd * rateUsdToLbp
            Currency.SYP -> inUsd * rateUsdToSyp
        }
    }

    // --- Theme & Reminders ---
    var themeMode: String
        get() = prefs.getString(KEY_THEME, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var reminderEnabled: Boolean
        get() = prefs.getBoolean(KEY_REMINDER_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_REMINDER_ENABLED, value).apply()

    var reminderHour: Int
        get() = prefs.getInt(KEY_REMINDER_HOUR, 20).coerceIn(0, 23)
        set(value) = prefs.edit().putInt(KEY_REMINDER_HOUR, value.coerceIn(0, 23)).apply()

    var reminderMinute: Int
        get() = prefs.getInt(KEY_REMINDER_MINUTE, 0).coerceIn(0, 59)
        set(value) = prefs.edit().putInt(KEY_REMINDER_MINUTE, value.coerceIn(0, 59)).apply()

    // --- Fixed Bills ---
    fun getBills(): List<FixedBill> {
        val raw = prefs.getString(KEY_BILLS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                FixedBill(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    amount = o.optDouble("amount", 0.0),
                    currency = Currency.fromCode(o.optString("currency")),
                    paidThisMonth = true
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBills(list: List<FixedBill>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("name", b.name)
                put("amount", b.amount)
                put("currency", b.currency.code)
                put("paid", b.paidThisMonth)
            })
        }
        prefs.edit().putString(KEY_BILLS, arr.toString()).apply()
    }

    fun addOrUpdateBill(bill: FixedBill) {
        val current = getBills().filterNot { it.id == bill.id }.toMutableList()
        current.add(bill)
        saveBills(current)
    }

    fun deleteBill(id: String) {
        saveBills(getBills().filterNot { it.id == id })
    }

    // --- Daily Expenses ---
    fun getExpenses(): List<DailyExpense> {
        val raw = prefs.getString(KEY_EXPENSES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DailyExpense(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    amount = o.optDouble("amount", 0.0),
                    currency = Currency.fromCode(o.optString("currency")),
                    dateKey = o.getString("dateKey"),
                    timestamp = o.optLong("timestamp", 0L),
                    category = ExpenseCategory.fromKey(o.optString("category", ExpenseCategory.OTHER.key))
                )
            }.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveExpenses(list: List<DailyExpense>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("amount", e.amount)
                put("currency", e.currency.code)
                put("dateKey", e.dateKey)
                put("timestamp", e.timestamp)
                put("category", e.category.key)
            })
        }
        prefs.edit().putString(KEY_EXPENSES, arr.toString()).apply()
    }

    fun addExpense(
        title: String,
        amount: Double,
        currency: Currency,
        category: ExpenseCategory = ExpenseCategory.OTHER
    ): DailyExpense {
        val entry = DailyExpense(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            amount = amount,
            currency = currency,
            dateKey = todayKey(),
            timestamp = System.currentTimeMillis(),
            category = category
        )
        val current = getExpenses().toMutableList()
        current.add(0, entry)
        saveExpenses(current)
        return entry
    }

    fun updateExpense(updated: DailyExpense) {
        saveExpenses(getExpenses().map { if (it.id == updated.id) updated else it })
    }

    fun deleteExpense(id: String) {
        saveExpenses(getExpenses().filterNot { it.id == id })
    }

    // --- Debts (Eli Wa Alay) ---
    fun getDebts(): List<DebtEntry> {
        val raw = prefs.getString(KEY_DEBTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DebtEntry(
                    id = o.getString("id"),
                    personName = o.getString("personName"),
                    phone = o.optString("phone", ""),
                    type = DebtType.fromKey(o.optString("type")),
                    amount = o.optDouble("amount", 0.0),
                    currency = Currency.fromCode(o.optString("currency")),
                    note = o.optString("note", ""),
                    dateKey = o.getString("dateKey"),
                    settled = o.optBoolean("settled", false),
                    timestamp = o.optLong("timestamp", 0L)
                )
            }.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveDebts(list: List<DebtEntry>) {
        val arr = JSONArray()
        list.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("personName", d.personName)
                put("phone", d.phone)
                put("type", d.type.key)
                put("amount", d.amount)
                put("currency", d.currency.code)
                put("note", d.note)
                put("dateKey", d.dateKey)
                put("settled", d.settled)
                put("timestamp", d.timestamp)
            })
        }
        prefs.edit().putString(KEY_DEBTS, arr.toString()).apply()
    }

    fun addDebt(entry: DebtEntry) {
        val current = getDebts().toMutableList()
        current.add(0, entry)
        saveDebts(current)
    }

    fun updateDebt(updated: DebtEntry) {
        saveDebts(getDebts().map { if (it.id == updated.id) updated else it })
    }

    fun toggleDebtSettled(id: String) {
        saveDebts(getDebts().map { if (it.id == id) it.copy(settled = !it.settled) else it })
    }

    fun deleteDebt(id: String) {
        saveDebts(getDebts().filterNot { it.id == id })
    }

    // --- Extra Income Sources ---
    fun getExtraIncomes(): List<ExtraIncome> {
        val raw = prefs.getString(KEY_EXTRA_INCOMES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ExtraIncome(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    amount = o.optDouble("amount", 0.0),
                    currency = Currency.fromCode(o.optString("currency")),
                    dateKey = o.getString("dateKey"),
                    timestamp = o.optLong("timestamp", 0L)
                )
            }.sortedByDescending { it.timestamp }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveExtraIncomes(list: List<ExtraIncome>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(JSONObject().apply {
                put("id", e.id)
                put("title", e.title)
                put("amount", e.amount)
                put("currency", e.currency.code)
                put("dateKey", e.dateKey)
                put("timestamp", e.timestamp)
            })
        }
        prefs.edit().putString(KEY_EXTRA_INCOMES, arr.toString()).apply()
    }

    fun addExtraIncome(title: String, amount: Double, currency: Currency): ExtraIncome {
        val entry = ExtraIncome(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            amount = amount,
            currency = currency,
            dateKey = todayKey(),
            timestamp = System.currentTimeMillis()
        )
        val current = getExtraIncomes().toMutableList()
        current.add(0, entry)
        saveExtraIncomes(current)
        return entry
    }

    fun updateExtraIncome(updated: ExtraIncome) {
        saveExtraIncomes(getExtraIncomes().map { if (it.id == updated.id) updated else it })
    }

    fun deleteExtraIncome(id: String) {
        saveExtraIncomes(getExtraIncomes().filterNot { it.id == id })
    }

    // --- Budget Calculation (in Salary Currency) ---
    fun calculateBudgetSnapshot(): BudgetSnapshot {
        val currency = salaryCurrency
        val baseIncome = if (payCycle == PayCycle.WEEKLY) salaryAmount * 4.0 else salaryAmount
        val monthPrefix = currentMonthKey()
        val extraTotal = getExtraIncomes()
            .filter { it.dateKey.startsWith(monthPrefix) }
            .sumOf { convertAmount(it.amount, it.currency, currency) }
        val monthlyIncome = baseIncome + extraTotal

        val totalBills = getBills()
            .sumOf { convertAmount(it.amount, it.currency, currency) }

        val today = todayKey()
        val monthExpenses = getExpenses()
            .filter { it.dateKey.startsWith(monthPrefix) }
        val totalSpentMonth = monthExpenses.sumOf { convertAmount(it.amount, it.currency, currency) }
        val todaySpent = monthExpenses
            .filter { it.dateKey == today }
            .sumOf { convertAmount(it.amount, it.currency, currency) }

        val cal = Calendar.getInstance()
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        val daysLeftInclusive = if (payCycle == PayCycle.MONTHLY && paydayDay > 1) {
            val nextPay = (cal.clone() as Calendar).apply {
                val maxThis = getActualMaximum(Calendar.DAY_OF_MONTH)
                val targetThis = paydayDay.coerceAtMost(maxThis)
                if (todayDay < targetThis) {
                    set(Calendar.DAY_OF_MONTH, targetThis)
                } else {
                    add(Calendar.MONTH, 1)
                    val maxNext = getActualMaximum(Calendar.DAY_OF_MONTH)
                    set(Calendar.DAY_OF_MONTH, paydayDay.coerceAtMost(maxNext))
                }
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val todayStart = (cal.clone() as Calendar).apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffDays = ((nextPay.timeInMillis - todayStart.timeInMillis) / (24L * 60 * 60 * 1000)).toInt()
            diffDays.coerceIn(1, 31)
        } else {
            val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            (maxDay - todayDay + 1).coerceAtLeast(1)
        }
        val remainingDaysAfterToday = (daysLeftInclusive - 1).coerceAtLeast(1)

        // Automatically reserve active savings goals' daily share as part of committed expenses
        val activeGoals = getGoals().filter { it.remaining > 0.001 }
        val dailyGoalReserve = activeGoals.sumOf { g ->
            convertAmount(g.neededPerDay, g.currency, currency)
        }
        val monthlyGoalReserve = activeGoals.sumOf { g ->
            val reserved = minOf(g.remaining, g.neededPerDay * daysLeftInclusive)
            convertAmount(reserved, g.currency, currency)
        }

        // Fair allowance at start of today (before today's spending)
        val spentBeforeToday = totalSpentMonth - todaySpent
        val remainingBeforeToday = monthlyIncome - totalBills - monthlyGoalReserve - spentBeforeToday
        val remainingNow = monthlyIncome - totalBills - monthlyGoalReserve - totalSpentMonth

        val dailyLimit = if (remainingBeforeToday > 0) remainingBeforeToday / daysLeftInclusive else 0.0
        val newDailyLimit = if (remainingNow > 0) remainingNow / remainingDaysAfterToday else 0.0
        val isOverspentToday = monthlyIncome > 0 && todaySpent > dailyLimit + 0.001
        val isOverMonthly = monthlyIncome > 0 && remainingNow < 0
        val totalCommitted = totalBills + monthlyGoalReserve + totalSpentMonth
        val isNinetyPercentSpent = monthlyIncome > 0 &&
            remainingDaysAfterToday >= 1 &&
            totalCommitted >= monthlyIncome * 0.90 &&
            daysLeftInclusive > 1

        return BudgetSnapshot(
            currency = currency,
            monthlyIncome = monthlyIncome,
            extraIncomeTotal = extraTotal,
            totalFixedBills = totalBills,
            totalMonthExpenses = totalSpentMonth,
            dailyGoalReserve = dailyGoalReserve,
            monthlyGoalReserve = monthlyGoalReserve,
            todayExpenses = todaySpent,
            remainingForMonth = remainingNow,
            daysLeftInMonth = daysLeftInclusive,
            dailyLimit = dailyLimit,
            newDailyLimit = newDailyLimit,
            isOverspentToday = isOverspentToday,
            isOverMonthlyBudget = isOverMonthly,
            isNinetyPercentSpent = isNinetyPercentSpent
        )
    }

    // --- Savings Goals ---
    fun getGoals(): List<SavingsGoal> {
        val raw = prefs.getString(KEY_GOALS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                SavingsGoal(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    targetAmount = o.optDouble("targetAmount", 0.0),
                    savedAmount = o.optDouble("savedAmount", 0.0),
                    currency = Currency.fromCode(o.optString("currency")),
                    targetDays = o.optInt("targetDays", 30).coerceAtLeast(1),
                    createdAt = o.optLong("createdAt", 0L)
                )
            }.sortedByDescending { it.createdAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveGoals(list: List<SavingsGoal>) {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(JSONObject().apply {
                put("id", g.id)
                put("name", g.name)
                put("targetAmount", g.targetAmount)
                put("savedAmount", g.savedAmount)
                put("currency", g.currency.code)
                put("targetDays", g.targetDays)
                put("createdAt", g.createdAt)
            })
        }
        prefs.edit().putString(KEY_GOALS, arr.toString()).apply()
    }

    fun addGoal(name: String, targetAmount: Double, currency: Currency, targetDays: Int): SavingsGoal {
        val goal = SavingsGoal(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            targetAmount = targetAmount,
            savedAmount = 0.0,
            currency = currency,
            targetDays = targetDays.coerceAtLeast(1),
            createdAt = System.currentTimeMillis()
        )
        val current = getGoals().toMutableList()
        current.add(0, goal)
        saveGoals(current)
        return goal
    }

    fun addToGoal(goalId: String, amount: Double) {
        saveGoals(getGoals().map { g ->
            if (g.id == goalId) g.copy(savedAmount = (g.savedAmount + amount).coerceAtLeast(0.0)) else g
        })
    }

    fun deleteGoal(goalId: String) {
        saveGoals(getGoals().filterNot { it.id == goalId })
    }

    // --- Unified Totals (on-the-fly conversion; NEVER alters original transactions) ---
    fun calculateUnifiedTotals(): UnifiedTotals {
        val target = unifiedCurrency
        val debts = getDebts().filterNot { it.settled }
        val oweMe = debts.filter { it.type == DebtType.OWE_ME }
            .sumOf { convertAmount(it.amount, it.currency, target) }
        val iOwe = debts.filter { it.type == DebtType.I_OWE }
            .sumOf { convertAmount(it.amount, it.currency, target) }
        val goalSavings = getGoals()
            .sumOf { convertAmount(it.savedAmount, it.currency, target) }
        val budgetSnap = calculateBudgetSnapshot()
        val remainingUnified = convertAmount(budgetSnap.remainingForMonth, budgetSnap.currency, target)
        val netDebts = oweMe - iOwe
        val netWealth = remainingUnified + netDebts + goalSavings
        return UnifiedTotals(
            displayCurrency = target,
            totalOweMe = oweMe,
            totalIOwe = iOwe,
            netDebts = netDebts,
            totalGoalSavings = goalSavings,
            netWealth = netWealth
        )
    }

    // --- Monthly Insights (converted on-the-fly to unified currency) ---
    fun calculateMonthlyInsights(): MonthlyInsights {
        val cur = unifiedCurrency
        val thisMonthKey = currentMonthKey()
        val prevCal = Calendar.getInstance().apply { add(Calendar.MONTH, -1) }
        val lastMonthKey = monthFmt.format(prevCal.time)

        val allExpenses = getExpenses()
        val thisMonthExpenses = allExpenses.filter { it.dateKey.startsWith(thisMonthKey) }
        val lastMonthExpenses = allExpenses.filter { it.dateKey.startsWith(lastMonthKey) }

        val billsUnified = getBills().sumOf { convertAmount(it.amount, it.currency, cur) }
        val thisSpent = thisMonthExpenses.sumOf { convertAmount(it.amount, it.currency, cur) } + billsUnified
        val lastSpent = lastMonthExpenses.sumOf { convertAmount(it.amount, it.currency, cur) } +
            (if (lastMonthExpenses.isNotEmpty()) billsUnified else 0.0)

        val baseIncome = if (payCycle == PayCycle.WEEKLY) salaryAmount * 4.0 else salaryAmount
        val extraThisMonth = getExtraIncomes()
            .filter { it.dateKey.startsWith(thisMonthKey) }
            .sumOf { convertAmount(it.amount, it.currency, cur) }
        val totalIncome = convertAmount(baseIncome, salaryCurrency, cur) + extraThisMonth

        val diffPercent = if (lastSpent > 0.01) {
            (((thisSpent - lastSpent) / lastSpent) * 100.0).toInt()
        } else null

        val savingsRate = if (totalIncome > 0.01) {
            (((totalIncome - thisSpent) / totalIncome) * 100.0).toInt().coerceIn(-100, 100)
        } else 0

        val byCategory = thisMonthExpenses
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { convertAmount(it.amount, it.currency, cur) } }
        val topCatEntry = byCategory.maxByOrNull { it.value }

        val topDays = thisMonthExpenses
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { convertAmount(it.amount, it.currency, cur) } }
            .entries
            .sortedByDescending { it.value }
            .take(3)
            .map { it.key to it.value }

        return MonthlyInsights(
            currency = cur,
            thisMonthIncome = totalIncome,
            thisMonthSpent = thisSpent,
            lastMonthSpent = lastSpent,
            monthDiffPercent = diffPercent,
            savingsRatePercent = savingsRate,
            topCategory = topCatEntry?.key,
            topCategoryAmount = topCatEntry?.value ?: 0.0,
            topSpendDays = topDays
        )
    }

    fun getCategoryTotalsThisMonth(): List<Pair<ExpenseCategory, Double>> {
        val cur = unifiedCurrency
        val thisMonthKey = currentMonthKey()
        return getExpenses()
            .filter { it.dateKey.startsWith(thisMonthKey) }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { convertAmount(it.amount, it.currency, cur) } }
            .entries
            .sortedByDescending { it.value }
            .map { it.key to it.value }
    }

    // --- JSON Backup Export / Import ---
    fun exportBackupJson(): String {
        return JSONObject().apply {
            put("version", 4)
            put("setupCompleted", setupCompleted)
            put("salaryAmount", salaryAmount)
            put("salaryCurrency", salaryCurrency.code)
            put("payCycle", payCycle.key)
            put("paydayDay", paydayDay)
            put("unifiedCurrency", unifiedCurrency.code)
            put("rateEurToUsd", rateEurToUsd)
            put("rateUsdToLbp", rateUsdToLbp)
            put("rateUsdToSyp", rateUsdToSyp)
            put("bills", JSONArray(prefs.getString(KEY_BILLS, "[]")))
            put("expenses", JSONArray(prefs.getString(KEY_EXPENSES, "[]")))
            put("extraIncomes", JSONArray(prefs.getString(KEY_EXTRA_INCOMES, "[]")))
            put("debts", JSONArray(prefs.getString(KEY_DEBTS, "[]")))
            put("goals", JSONArray(prefs.getString(KEY_GOALS, "[]")))
        }.toString(2)
    }

    fun importBackupJson(raw: String): Boolean {
        return try {
            val o = JSONObject(raw)
            setupCompleted = o.optBoolean("setupCompleted", true)
            salaryAmount = o.optDouble("salaryAmount", 0.0)
            salaryCurrency = Currency.fromCode(o.optString("salaryCurrency"))
            payCycle = PayCycle.fromKey(o.optString("payCycle"))
            paydayDay = o.optInt("paydayDay", 1)
            if (o.has("unifiedCurrency")) unifiedCurrency = Currency.fromCode(o.optString("unifiedCurrency"))
            if (o.has("rateEurToUsd")) rateEurToUsd = o.optDouble("rateEurToUsd", 1.08)
            if (o.has("rateUsdToLbp")) rateUsdToLbp = o.optDouble("rateUsdToLbp", 89500.0)
            if (o.has("rateUsdToSyp")) rateUsdToSyp = o.optDouble("rateUsdToSyp", 13000.0)
            prefs.edit()
                .putString(KEY_BILLS, o.optJSONArray("bills")?.toString() ?: "[]")
                .putString(KEY_EXPENSES, o.optJSONArray("expenses")?.toString() ?: "[]")
                .putString(KEY_EXTRA_INCOMES, o.optJSONArray("extraIncomes")?.toString() ?: "[]")
                .putString(KEY_DEBTS, o.optJSONArray("debts")?.toString() ?: "[]")
                .putString(KEY_GOALS, o.optJSONArray("goals")?.toString() ?: "[]")
                .apply()
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        const val THEME_SYSTEM = "system"
        const val THEME_LIGHT = "light"
        const val THEME_DARK = "dark"

        private const val PREFS_NAME = "eliwaalay_store"
        private const val KEY_SETUP_DONE = "setup_completed"
        private const val KEY_LANG_CHOSEN = "language_chosen"
        private const val KEY_PENDING_WIZARD = "pending_setup_wizard"
        private const val KEY_SALARY_AMOUNT = "salary_amount"
        private const val KEY_SALARY_CURRENCY = "salary_currency"
        private const val KEY_PAY_CYCLE = "pay_cycle"
        private const val KEY_PAYDAY_DAY = "payday_day"
        private const val KEY_UNIFIED_CURRENCY = "unified_currency"
        private const val KEY_RATE_EUR_USD = "rate_eur_usd"
        private const val KEY_RATE_USD_LBP = "rate_usd_lbp"
        private const val KEY_RATE_USD_SYP = "rate_usd_syp"
        private const val KEY_AUTO_RATES_ENABLED = "auto_rates_enabled"
        private const val KEY_LAST_RATES_UPDATE_TS = "last_rates_update_ts"
        private const val KEY_LAST_RANK_LEVEL = "last_rank_level"
        private const val KEY_THEME = "theme_mode"
        private const val KEY_REMINDER_ENABLED = "reminder_enabled"
        private const val KEY_REMINDER_HOUR = "reminder_hour"
        private const val KEY_REMINDER_MINUTE = "reminder_minute"
        private const val KEY_BILLS = "fixed_bills"
        private const val KEY_EXPENSES = "daily_expenses"
        private const val KEY_EXTRA_INCOMES = "extra_incomes"
        private const val KEY_DEBTS = "debts"
        private const val KEY_GOALS = "savings_goals"
    }
}
