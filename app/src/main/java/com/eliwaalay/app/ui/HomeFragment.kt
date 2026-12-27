package com.eliwaalay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.eliwaalay.app.R
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.databinding.FragmentHomeBinding
import com.eliwaalay.app.databinding.ItemExpenseBinding

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = DataStore(requireContext())

        binding.btnBannerSetup.setOnClickListener {
            Dialogs.showSetupWizard(requireContext()) { refresh() }
        }
        binding.btnAddExpense.setOnClickListener {
            Dialogs.showAddExpense(requireContext()) { refresh() }
        }
        binding.btnAddIncome.setOnClickListener {
            Dialogs.showAddIncome(requireContext()) { refresh() }
        }
        binding.btnAddGoal.setOnClickListener {
            Dialogs.showAddGoal(requireContext()) { refresh() }
        }

        refresh()
    }

    fun refresh() {
        val b = _binding ?: return
        val ctx = requireContext()
        val snap = store.calculateBudgetSnapshot()
        val cur = snap.currency

        b.setupBanner.isVisible = store.salaryAmount <= 0.0

        // Salary class tier badge (for USD / EUR monthly equivalent)
        if (store.salaryAmount > 0.0 && (cur == com.eliwaalay.app.data.Currency.USD || cur == com.eliwaalay.app.data.Currency.EUR)) {
            val baseMonthly = if (store.payCycle == com.eliwaalay.app.data.PayCycle.WEEKLY) store.salaryAmount * 4.0 else store.salaryAmount
            val (tierRes, fgColorRes, bgColorRes) = when {
                baseMonthly < 400.0 -> Triple(R.string.tier_poor_pro_max, R.color.coral, R.color.coral_dim)
                baseMonthly < 500.0 -> Triple(R.string.tier_begging, R.color.primary, R.color.primary_dim)
                baseMonthly < 900.0 -> Triple(R.string.tier_working, R.color.tier_silver, R.color.tier_silver_bg)
                else -> Triple(R.string.tier_bourgeois, R.color.tier_gold, R.color.tier_gold_bg)
            }
            val pill = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 16f * resources.displayMetrics.density
                setColor(ContextCompat.getColor(ctx, bgColorRes))
            }
            b.tvSalaryTier.background = pill
            b.tvSalaryTier.setTextColor(ContextCompat.getColor(ctx, fgColorRes))
            b.tvSalaryTier.setText(tierRes)
            b.tvSalaryTier.isVisible = true
        } else {
            b.tvSalaryTier.isVisible = false
        }

        b.tvDaysLeft.text = getString(R.string.home_days_left_format, snap.daysLeftInMonth)
        b.tvRemainingAmount.text = MoneyFormatter.format(snap.remainingForMonth, cur)
        b.tvRemainingAmount.setTextColor(
            ContextCompat.getColor(
                ctx,
                if (snap.isOverMonthlyBudget) R.color.coral else R.color.text_primary
            )
        )

        b.tvDailyLimit.text = MoneyFormatter.format(snap.newDailyLimit, cur)
        b.tvTodaySpent.text = getString(R.string.home_today_spent, MoneyFormatter.format(snap.todayExpenses, cur))
        b.tvStatIncome.text = MoneyFormatter.format(snap.monthlyIncome, cur)
        b.tvStatBills.text = MoneyFormatter.format(snap.totalFixedBills, cur)
        b.tvStatSpent.text = MoneyFormatter.format(snap.totalMonthExpenses, cur)

        // Show friendly warning + recalculated daily limit (90% spent takes priority!)
        if (snap.isNinetyPercentSpent || snap.isOverspentToday || snap.isOverMonthlyBudget) {
            b.warningBanner.isVisible = true
            b.tvWarningText.setText(
                when {
                    snap.isNinetyPercentSpent -> R.string.home_ninety_percent_warning
                    snap.isOverMonthlyBudget -> R.string.home_over_budget
                    else -> R.string.home_overspent_warning
                }
            )
            b.tvRecalcLimit.text = getString(
                R.string.home_recalc_limit,
                MoneyFormatter.format(snap.newDailyLimit, cur)
            )
        } else {
            b.warningBanner.isVisible = false
        }

        // Group expenses & extra incomes separately by day (newest day first)
        data class RowItem(
            val id: String,
            val title: String,
            val dateKey: String,
            val amount: Double,
            val currency: com.eliwaalay.app.data.Currency,
            val amountStr: String,
            val isIncome: Boolean,
            val ts: Long
        )

        val rows = mutableListOf<RowItem>()
        store.getExpenses().forEach { e ->
            rows.add(RowItem(e.id, e.title, e.dateKey, e.amount, e.currency, "-" + MoneyFormatter.format(e.amount, e.currency), false, e.timestamp))
        }
        store.getExtraIncomes().forEach { i ->
            rows.add(RowItem(i.id, i.title, i.dateKey, i.amount, i.currency, "+" + MoneyFormatter.format(i.amount, i.currency), true, i.timestamp))
        }

        val todayKey = store.todayKey()
        val yestCal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(yestCal.time)

        // Highest & lowest spend day table (in salary currency)
        val totalsByDay = store.getExpenses()
            .filter { it.currency == cur }
            .groupBy { it.dateKey }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        if (totalsByDay.isNotEmpty()) {
            val highest = totalsByDay.maxByOrNull { it.value }!!
            val lowest = totalsByDay.minByOrNull { it.value }!!
            fun friendlyDay(key: String) = when (key) {
                todayKey -> getString(R.string.label_today)
                yesterdayKey -> getString(R.string.label_yesterday)
                else -> key
            }
            b.spendStatsCard.isVisible = true
            b.tvHighestDayDate.text = friendlyDay(highest.key)
            b.tvHighestDayAmount.text = MoneyFormatter.format(highest.value, cur)
            b.tvLowestDayDate.text = friendlyDay(lowest.key)
            b.tvLowestDayAmount.text = MoneyFormatter.format(lowest.value, cur)
        } else {
            b.spendStatsCard.isVisible = false
        }

        val grouped = rows.sortedByDescending { it.ts }.groupBy { it.dateKey }
            .toSortedMap(compareByDescending { it })

        b.recentExpensesContainer.removeAllViews()
        b.tvNoExpenses.isVisible = grouped.isEmpty()
        val inflater = LayoutInflater.from(ctx)
        val dp = resources.displayMetrics.density

        grouped.forEach { (dateKey, dayItems) ->
            val headerRow = android.widget.LinearLayout(ctx).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding((4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt(), (6 * dp).toInt())
            }
            val dateLabel = when (dateKey) {
                todayKey -> "${getString(R.string.label_today)} • $dateKey"
                yesterdayKey -> "${getString(R.string.label_yesterday)} • $dateKey"
                else -> dateKey
            }
            val tvDate = android.widget.TextView(ctx).apply {
                text = dateLabel
                setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = android.widget.LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            headerRow.addView(tvDate)

            // Show daily expense totals grouped per currency
            val dayTotals = dayItems.filter { !it.isIncome }
                .groupBy { it.currency }
                .map { (c, list) -> "-" + MoneyFormatter.format(list.sumOf { it.amount }, c) }
            if (dayTotals.isNotEmpty()) {
                val tvTotal = android.widget.TextView(ctx).apply {
                    text = dayTotals.joinToString(" • ")
                    setTextColor(ContextCompat.getColor(ctx, R.color.coral))
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                }
                headerRow.addView(tvTotal)
            }
            b.recentExpensesContainer.addView(headerRow)

            dayItems.forEach { item ->
                val row = ItemExpenseBinding.inflate(inflater, b.recentExpensesContainer, false)
                row.tvItemTitle.text = item.title
                row.tvItemSubtitle.text = item.dateKey
                row.tvItemAmount.text = item.amountStr
                row.tvItemAmount.setTextColor(
                    ContextCompat.getColor(ctx, if (item.isIncome) R.color.emerald else R.color.coral)
                )
                row.btnItemDelete.setOnClickListener {
                    if (item.isIncome) {
                        store.deleteExtraIncome(item.id)
                    } else {
                        store.deleteExpense(item.id)
                        Toast.makeText(ctx, R.string.expense_deleted, Toast.LENGTH_SHORT).show()
                    }
                    refresh()
                }
                b.recentExpensesContainer.addView(row.root)
            }
        }

        // --- Unified Net Wealth ---
        val uni = store.calculateUnifiedTotals()
        b.tvNetWealthAmount.text = MoneyFormatter.format(uni.netWealth, uni.displayCurrency)
        b.tvNetWealthAmount.setTextColor(
            ContextCompat.getColor(ctx, if (uni.netWealth < 0) R.color.coral else R.color.primary)
        )

        // --- Monthly Insights & Donut Chart ---
        val insights = store.calculateMonthlyInsights()
        val uCur = insights.currency
        b.tvInsightSavingsRate.text = "${insights.savingsRatePercent}%"
        b.tvInsightSavingsRate.setTextColor(
            ContextCompat.getColor(ctx, if (insights.savingsRatePercent >= 0) R.color.emerald else R.color.coral)
        )
        b.tvInsightVsLastMonth.text = insights.monthDiffPercent?.let { diff ->
            if (diff >= 0) "+$diff%" else "$diff%"
        } ?: getString(R.string.insights_no_last_month)

        b.tvInsightIncomeVsSpent.text =
            "${getString(R.string.insights_income_vs_spent)}:  ${MoneyFormatter.format(insights.thisMonthIncome, uCur)}  /  ${MoneyFormatter.format(insights.thisMonthSpent, uCur)}"

        fun catLabel(cat: com.eliwaalay.app.data.ExpenseCategory): String = getString(
            when (cat) {
                com.eliwaalay.app.data.ExpenseCategory.FOOD -> R.string.cat_food
                com.eliwaalay.app.data.ExpenseCategory.TRANSPORT -> R.string.cat_transport
                com.eliwaalay.app.data.ExpenseCategory.SHOPPING -> R.string.cat_shopping
                com.eliwaalay.app.data.ExpenseCategory.BILLS -> R.string.cat_bills
                com.eliwaalay.app.data.ExpenseCategory.HEALTH -> R.string.cat_health
                com.eliwaalay.app.data.ExpenseCategory.FUN -> R.string.cat_fun
                com.eliwaalay.app.data.ExpenseCategory.OTHER -> R.string.cat_other
            }
        )

        val topCat = insights.topCategory
        b.tvInsightTopCat.isVisible = topCat != null
        if (topCat != null) {
            b.tvInsightTopCat.text =
                "${getString(R.string.insights_top_category)}: ${catLabel(topCat)} (${MoneyFormatter.format(insights.topCategoryAmount, uCur)})"
        }

        val palette = intArrayOf(
            0xFF5FB3A8.toInt(),
            0xFF63B892.toInt(),
            0xFFDF8484.toInt(),
            0xFFD8B268.toInt(),
            0xFF7B9CC9.toInt(),
            0xFFA68CC8.toInt(),
            0xFF8FA1AC.toInt()
        )
        val catTotals = store.getCategoryTotalsThisMonth()
        val chartSlices = catTotals.mapIndexed { idx, (cat, total) ->
            SpendingChartView.Slice(catLabel(cat), total.toFloat(), palette[idx % palette.size])
        }
        b.spendingChart.setData(chartSlices)
        b.chartLegendContainer.removeAllViews()
        if (catTotals.isEmpty()) {
            b.chartLegendContainer.addView(android.widget.TextView(ctx).apply {
                text = getString(R.string.chart_empty)
                setTextColor(ContextCompat.getColor(ctx, R.color.text_muted))
                textSize = 12f
            })
        } else {
            val grandTotal = catTotals.sumOf { it.second }.coerceAtLeast(0.01)
            catTotals.forEachIndexed { idx, (cat, amt) ->
                val pct = ((amt / grandTotal) * 100.0).toInt()
                val lRow = android.widget.LinearLayout(ctx).apply {
                    orientation = android.widget.LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding(0, (3 * dp).toInt(), 0, (3 * dp).toInt())
                }
                val dot = View(ctx).apply {
                    layoutParams = android.widget.LinearLayout.LayoutParams((10 * dp).toInt(), (10 * dp).toInt()).apply {
                        marginEnd = (8 * dp).toInt()
                    }
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.OVAL
                        setColor(palette[idx % palette.size])
                    }
                }
                val tv = android.widget.TextView(ctx).apply {
                    text = "${catLabel(cat)} • $pct% (${MoneyFormatter.format(amt, uCur)})"
                    setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                    textSize = 11.5f
                }
                lRow.addView(dot)
                lRow.addView(tv)
                b.chartLegendContainer.addView(lRow)
            }
        }

        if (insights.topSpendDays.isNotEmpty()) {
            b.tvTopDaysList.isVisible = true
            val daysText = insights.topSpendDays.joinToString("  •  ") { (d, amt) ->
                "$d (${MoneyFormatter.format(amt, uCur)})"
            }
            b.tvTopDaysList.text = "${getString(R.string.insights_top_days)}: $daysText"
        } else {
            b.tvTopDaysList.isVisible = false
        }

        // --- Savings Goals ---
        val goals = store.getGoals()
        b.goalsContainer.removeAllViews()
        b.tvGoalsEmpty.isVisible = goals.isEmpty()
        goals.forEach { goal ->
            val gItem = com.eliwaalay.app.databinding.ItemGoalBinding.inflate(inflater, b.goalsContainer, false)
            gItem.tvGoalName.text = goal.name
            gItem.tvGoalProgress.text = getString(
                R.string.goal_progress_format,
                MoneyFormatter.format(goal.savedAmount, goal.currency),
                MoneyFormatter.format(goal.targetAmount, goal.currency),
                goal.progressPercent
            )
            gItem.pbGoal.max = 100
            gItem.pbGoal.progress = goal.progressPercent
            if (goal.remaining <= 0.001) {
                gItem.tvGoalNeed.setText(R.string.goal_completed)
                gItem.tvGoalNeed.setTextColor(ContextCompat.getColor(ctx, R.color.emerald))
            } else {
                gItem.tvGoalNeed.text = getString(
                    R.string.goal_need_format,
                    MoneyFormatter.format(goal.neededPerDay, goal.currency),
                    MoneyFormatter.format(goal.neededPerWeek, goal.currency),
                    MoneyFormatter.format(goal.neededPerMonth, goal.currency)
                )
            }
            gItem.btnGoalAddSaving.setOnClickListener {
                Dialogs.showAddGoalSaving(ctx, goal) { refresh() }
            }
            gItem.btnGoalDelete.setOnClickListener {
                store.deleteGoal(goal.id)
                refresh()
            }
            b.goalsContainer.addView(gItem.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
