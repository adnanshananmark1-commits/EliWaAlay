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
import com.eliwaalay.app.data.Currency
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.ExpenseCategory
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.data.PayCycle
import com.eliwaalay.app.databinding.FragmentHomeBinding
import com.eliwaalay.app.databinding.ItemExpenseBinding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore
    private var detailsExpanded = false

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
        binding.btnToggleDetails.setOnClickListener {
            detailsExpanded = !detailsExpanded
            binding.detailsContainer.isVisible = detailsExpanded
            binding.tvToggleDetailsLabel.setText(
                if (detailsExpanded) R.string.home_hide_details else R.string.home_show_details
            )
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
        if (store.salaryAmount > 0.0 && (cur == Currency.USD || cur == Currency.EUR)) {
            val baseMonthly = if (store.payCycle == PayCycle.WEEKLY) store.salaryAmount * 4.0 else store.salaryAmount
            val (tierRes, fgColorRes, bgColorRes) = when {
                baseMonthly < 400.0 -> Triple(R.string.tier_poor_pro_max, R.color.coral, R.color.coral_dim)
                baseMonthly < 500.0 -> Triple(R.string.tier_begging, R.color.primary, R.color.primary_dim)
                baseMonthly < 900.0 -> Triple(R.string.tier_working, R.color.tier_silver, R.color.tier_silver_bg)
                else -> Triple(R.string.tier_bourgeois, R.color.tier_gold, R.color.tier_gold_bg)
            }
            b.tvSalaryTier.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 16f * resources.displayMetrics.density
                setColor(ContextCompat.getColor(ctx, bgColorRes))
            }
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

        val displayedDailyLimit = if (snap.todayExpenses <= 0.001) snap.dailyLimit else snap.newDailyLimit
        b.tvDailyLimit.text = MoneyFormatter.formatWhole(displayedDailyLimit, cur)
        b.tvTodaySpent.text = getString(
            R.string.home_today_spent,
            MoneyFormatter.format(snap.todayExpenses + snap.dailyGoalReserve, cur)
        )
        b.tvStatIncome.text = MoneyFormatter.format(snap.monthlyIncome, cur)
        b.tvStatBills.text = MoneyFormatter.format(snap.totalFixedBills, cur)
        b.tvStatSpent.text = MoneyFormatter.format(snap.totalMonthExpenses + snap.monthlyGoalReserve, cur)

        // Show friendly warning + recalculated daily limit (90% spent takes priority)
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
                MoneyFormatter.formatWhole(snap.newDailyLimit, cur)
            )
        } else {
            b.warningBanner.isVisible = false
        }

        // --- Recent Activity grouped by day (including active Savings Goals daily reserve!) ---
        data class RowItem(
            val id: String,
            val title: String,
            val subtitle: String,
            val dateKey: String,
            val amount: Double,
            val currency: Currency,
            val amountStr: String,
            val isIncome: Boolean,
            val isAutoGoal: Boolean,
            val ts: Long
        )

        val todayKey = store.todayKey()
        val yestCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(yestCal.time)

        val rows = mutableListOf<RowItem>()

        // Show active savings goals' daily reserved amount right inside Today's expenses
        store.getGoals().filter { it.remaining > 0.001 }.forEach { goal ->
            val dailyAmt = goal.neededPerDay
            rows.add(
                RowItem(
                    id = "goal_${goal.id}",
                    title = getString(R.string.goal_auto_row_title, goal.name),
                    subtitle = getString(R.string.goal_auto_row_sub),
                    dateKey = todayKey,
                    amount = dailyAmt,
                    currency = goal.currency,
                    amountStr = "-" + MoneyFormatter.format(dailyAmt, goal.currency),
                    isIncome = false,
                    isAutoGoal = true,
                    ts = Long.MAX_VALUE - 1
                )
            )
        }

        store.getExpenses().forEach { e ->
            rows.add(RowItem(e.id, e.title, e.dateKey, e.dateKey, e.amount, e.currency, "-" + MoneyFormatter.format(e.amount, e.currency), false, false, e.timestamp))
        }
        store.getExtraIncomes().forEach { i ->
            rows.add(RowItem(i.id, i.title, i.dateKey, i.dateKey, i.amount, i.currency, "+" + MoneyFormatter.format(i.amount, i.currency), true, false, i.timestamp))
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

            val dayTotals = dayItems.filter { !it.isIncome }
                .groupBy { it.currency }
                .map { (c, list) -> "-" + MoneyFormatter.format(list.sumOf { it.amount }, c) }
            if (dayTotals.isNotEmpty()) {
                headerRow.addView(android.widget.TextView(ctx).apply {
                    text = dayTotals.joinToString(" • ")
                    setTextColor(ContextCompat.getColor(ctx, R.color.coral))
                    textSize = 12f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                })
            }
            b.recentExpensesContainer.addView(headerRow)

            dayItems.forEach { item ->
                val row = ItemExpenseBinding.inflate(inflater, b.recentExpensesContainer, false)
                row.tvItemTitle.text = item.title
                row.tvItemSubtitle.text = item.subtitle
                row.tvItemAmount.text = item.amountStr
                row.tvItemAmount.setTextColor(
                    ContextCompat.getColor(
                        ctx,
                        when {
                            item.isAutoGoal -> R.color.primary
                            item.isIncome -> R.color.emerald
                            else -> R.color.coral
                        }
                    )
                )
                row.btnItemDelete.isVisible = !item.isAutoGoal
                if (!item.isAutoGoal) {
                    row.btnItemDelete.setOnClickListener {
                        if (item.isIncome) {
                            store.deleteExtraIncome(item.id)
                        } else {
                            store.deleteExpense(item.id)
                            Toast.makeText(ctx, R.string.expense_deleted, Toast.LENGTH_SHORT).show()
                        }
                        refresh()
                    }
                }
                b.recentExpensesContainer.addView(row.root)
            }
        }

        // --- Collapsible Details & Insights ---
        val uni = store.calculateUnifiedTotals()
        val wealthText = MoneyFormatter.format(uni.netWealth, uni.displayCurrency)
        b.tvNetWealthPreview.text = wealthText
        b.tvNetWealthAmount.text = wealthText
        b.tvNetWealthAmount.setTextColor(
            ContextCompat.getColor(ctx, if (uni.netWealth < 0) R.color.coral else R.color.primary)
        )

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

        fun catLabel(cat: ExpenseCategory): String = getString(
            when (cat) {
                ExpenseCategory.FOOD -> R.string.cat_food
                ExpenseCategory.TRANSPORT -> R.string.cat_transport
                ExpenseCategory.SHOPPING -> R.string.cat_shopping
                ExpenseCategory.BILLS -> R.string.cat_bills
                ExpenseCategory.HEALTH -> R.string.cat_health
                ExpenseCategory.FUN -> R.string.cat_fun
                ExpenseCategory.OTHER -> R.string.cat_other
            }
        )

        val topCat = insights.topCategory
        b.tvInsightTopCat.isVisible = topCat != null
        if (topCat != null) {
            b.tvInsightTopCat.text =
                "${getString(R.string.insights_top_category)}: ${catLabel(topCat)} (${MoneyFormatter.format(insights.topCategoryAmount, uCur)})"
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
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
