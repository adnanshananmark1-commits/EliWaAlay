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
            val tierRes = when {
                baseMonthly < 400.0 -> R.string.tier_poor_pro_max
                baseMonthly < 500.0 -> R.string.tier_begging
                baseMonthly < 900.0 -> R.string.tier_working
                else -> R.string.tier_bourgeois
            }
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

        // Combined recent expenses & extra incomes (sorted newest first)
        data class RowItem(
            val id: String,
            val title: String,
            val subtitle: String,
            val amountStr: String,
            val isIncome: Boolean,
            val ts: Long
        )

        val rows = mutableListOf<RowItem>()
        store.getExpenses().take(20).forEach { e ->
            rows.add(RowItem(e.id, e.title, e.dateKey, "-" + MoneyFormatter.format(e.amount, e.currency), false, e.timestamp))
        }
        store.getExtraIncomes().take(10).forEach { i ->
            rows.add(RowItem(i.id, i.title, i.dateKey, "+" + MoneyFormatter.format(i.amount, i.currency), true, i.timestamp))
        }
        val sorted = rows.sortedByDescending { it.ts }

        b.recentExpensesContainer.removeAllViews()
        b.tvNoExpenses.isVisible = sorted.isEmpty()
        val inflater = LayoutInflater.from(ctx)
        sorted.forEach { item ->
            val row = ItemExpenseBinding.inflate(inflater, b.recentExpensesContainer, false)
            row.tvItemTitle.text = item.title
            row.tvItemSubtitle.text = item.subtitle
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
