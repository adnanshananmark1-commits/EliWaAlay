package com.eliwaalay.app.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.eliwaalay.app.R
import com.eliwaalay.app.data.Currency
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.data.PayCycle
import com.eliwaalay.app.databinding.FragmentHomeBinding
import com.eliwaalay.app.databinding.ItemExpenseBinding
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore

    private data class RowItem(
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
        binding.btnViewAllExpenses.setOnClickListener {
            showAllExpensesDialog()
        }
        binding.rankBadgePill.setOnClickListener {
            RankDialogs.showAllRanks(requireContext())
        }
        binding.cardSypRate.setOnClickListener {
            Dialogs.showExchangeRates(requireContext()) { refresh() }
        }

        refresh()
    }

    private fun buildAllRows(): List<RowItem> {
        val todayKey = store.todayKey()
        val rows = mutableListOf<RowItem>()

        val baseCur = store.salaryCurrency
        fun subtitleWithConversion(baseSub: String, amount: Double, cur: Currency): String {
            return if (cur != baseCur) {
                val converted = store.convertAmount(amount, cur, baseCur)
                "$baseSub • ≈ ${MoneyFormatter.format(converted, baseCur)}"
            } else {
                baseSub
            }
        }

        // Active savings goals' daily reserved amount shown under Today (ts=0 so real expenses always come first!)
        store.getGoals().filter { it.remaining > 0.001 }.forEach { goal ->
            val dailyAmt = goal.neededPerDay
            rows.add(
                RowItem(
                    id = "goal_${goal.id}",
                    title = getString(R.string.goal_auto_row_title, goal.name),
                    subtitle = subtitleWithConversion(getString(R.string.goal_auto_row_sub), dailyAmt, goal.currency),
                    dateKey = todayKey,
                    amount = dailyAmt,
                    currency = goal.currency,
                    amountStr = "-" + MoneyFormatter.format(dailyAmt, goal.currency),
                    isIncome = false,
                    isAutoGoal = true,
                    ts = 0L
                )
            )
        }

        store.getExpenses().forEach { e ->
            rows.add(
                RowItem(
                    e.id, e.title, subtitleWithConversion(e.dateKey, e.amount, e.currency), e.dateKey, e.amount, e.currency,
                    "-" + MoneyFormatter.format(e.amount, e.currency), false, false, e.timestamp
                )
            )
        }
        store.getExtraIncomes().forEach { i ->
            rows.add(
                RowItem(
                    i.id, i.title, subtitleWithConversion(i.dateKey, i.amount, i.currency), i.dateKey, i.amount, i.currency,
                    "+" + MoneyFormatter.format(i.amount, i.currency), true, false, i.timestamp
                )
            )
        }
        return rows.sortedByDescending { it.ts }
    }

    fun refresh() {
        val b = _binding ?: return
        val ctx = requireContext()
        val snap = store.calculateBudgetSnapshot()
        val cur = snap.currency

        b.setupBanner.isVisible = store.salaryAmount <= 0.0

        // Financial Rank Badge (computed strictly from monthly income converted to USD for ALL currencies)
        if (store.salaryAmount > 0.0) {
            val (rank, _) = com.eliwaalay.app.data.RankSystem.getCurrentRank(store)
            val isAr = RankDialogs.isArabic(ctx)
            val isDark = RankDialogs.isDarkMode(ctx)
            b.rankBadgePill.background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                cornerRadius = 18f * resources.displayMetrics.density
                setColor(if (isDark) rank.bgDarkHex else rank.bgLightHex)
                setStroke((1f * resources.displayMetrics.density).toInt(), rank.accentHex)
            }
            b.ivRankBadge.setImageResource(rank.badgeRes)
            b.tvSalaryTier.setTextColor(if (isDark) android.graphics.Color.WHITE else rank.accentHex)
            b.tvSalaryTier.text = rank.title(isAr)
            b.rankBadgePill.isVisible = true

            val prev = store.lastRankLevel
            if (prev in 1 until rank.level) {
                store.lastRankLevel = rank.level
                RankDialogs.showRankUpCelebration(ctx, rank)
            } else if (prev != rank.level) {
                store.lastRankLevel = rank.level
            }
        } else {
            b.rankBadgePill.isVisible = false
        }

        b.tvDaysLeft.text = getString(R.string.home_days_left_format, snap.daysLeftInMonth)
        val rawRem = MoneyFormatter.format(snap.remainingForMonth, cur)
            .replace("\u2066", "")
            .replace("\u2069", "")
            .replace(cur.symbol, "")
            .trim()
        val remTextColor = ContextCompat.getColor(
            ctx,
            if (snap.isOverMonthlyBudget) R.color.coral else R.color.text_primary
        )
        b.tvRemainingAmount.text = rawRem
        b.tvRemainingAmount.setTextColor(remTextColor)
        b.tvRemainingCurrency.text = cur.symbol
        // Slightly reduce font size for very long numbers (millions) so it never wraps or overlaps currency
        val numSp = when {
            rawRem.length >= 11 -> 28f
            rawRem.length >= 9 -> 34f
            rawRem.length >= 7 -> 38f
            else -> 44f
        }
        b.tvRemainingAmount.textSize = numSp

        val displayedDailyLimit = if (snap.todayExpenses <= 0.001) snap.dailyLimit else snap.newDailyLimit
        b.tvDailyLimit.text = "${getString(R.string.home_daily_budget_label)}: ${MoneyFormatter.formatWhole(displayedDailyLimit, cur)}"
        b.tvTodaySpent.text = getString(
            R.string.home_today_spent,
            MoneyFormatter.format(snap.todayExpenses + snap.dailyGoalReserve, cur)
        )
        val totalSpentCombined = snap.totalMonthExpenses + snap.monthlyGoalReserve
        b.tvStatIncome.text = MoneyFormatter.format(snap.monthlyIncome, cur)
        b.tvStatBills.text = MoneyFormatter.format(snap.totalFixedBills, cur)
        b.tvStatSpent.text = MoneyFormatter.format(totalSpentCombined, cur)

        val isSypSalary = cur == Currency.SYP
        b.tvStatIncomeUsd.isVisible = isSypSalary
        b.tvStatBillsUsd.isVisible = isSypSalary
        b.tvStatSpentUsd.isVisible = isSypSalary
        if (isSypSalary) {
            val incUsd = store.convertAmount(snap.monthlyIncome, Currency.SYP, Currency.USD)
            val billsUsd = store.convertAmount(snap.totalFixedBills, Currency.SYP, Currency.USD)
            val spentUsd = store.convertAmount(totalSpentCombined, Currency.SYP, Currency.USD)
            b.tvStatIncomeUsd.text = "≈ ${MoneyFormatter.format(incUsd, Currency.USD)}"
            b.tvStatBillsUsd.text = "≈ ${MoneyFormatter.format(billsUsd, Currency.USD)}"
            b.tvStatSpentUsd.text = "≈ ${MoneyFormatter.format(spentUsd, Currency.USD)}"
        }

        // Friendly warning + recalculated daily limit (90% spent takes priority)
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

        // Latest real expense/income immediately; if none logged yet, show one auto savings goal row
        val allRows = buildAllRows()
        val latest = allRows.firstOrNull { !it.isAutoGoal } ?: allRows.firstOrNull()
        b.tvExpenseCountBadge.text = allRows.size.toString()
        b.btnViewAllExpenses.isVisible = allRows.isNotEmpty()
        b.recentExpensesContainer.removeAllViews()

        b.tvNoExpenses.isVisible = latest == null
        if (latest != null) {
            bindRowView(LayoutInflater.from(ctx), b.recentExpensesContainer, latest) { refresh() }
        }

        // Famous Arabic Fusha quote about money (rotates automatically every 3 hours, NO authors)
        val threeHourSlot = (System.currentTimeMillis() / (3L * 60L * 60L * 1000L)).toInt()
        val idx = ((threeHourSlot % DAILY_QUOTES_AR.size) + DAILY_QUOTES_AR.size) % DAILY_QUOTES_AR.size
        b.tvDailyQuote.text = "«${DAILY_QUOTES_AR[idx]}»"

        // SYP / USD live market rate card (ONLY when salary is set in Syrian Pound)
        val isSyp = store.salaryCurrency == Currency.SYP
        b.cardSypRate.isVisible = isSyp
        if (isSyp) {
            val sypFormatted = MoneyFormatter.formatWhole(store.rateUsdToSyp, Currency.SYP)
                .replace("\u2066", "").replace("\u2069", "")
            b.tvSypRateValue.text = "1$ = $sypFormatted"
            val ts = store.lastRatesUpdateTs
            b.tvSypRateSub.text = if (ts > 0L) {
                val timeStr = SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date(ts))
                getString(R.string.home_syp_rate_sub_updated, timeStr)
            } else {
                getString(R.string.home_syp_rate_sub_default)
            }
        }

        com.eliwaalay.app.widget.ExpenseWidgetProvider.updateAll(ctx)
    }

    private fun bindRowView(
        inflater: LayoutInflater,
        parent: ViewGroup,
        item: RowItem,
        onChanged: () -> Unit
    ) {
        val ctx = requireContext()
        val row = ItemExpenseBinding.inflate(inflater, parent, false)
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
            row.root.setOnClickListener {
                if (item.isIncome) {
                    val found = store.getExtraIncomes().firstOrNull { it.id == item.id }
                    if (found != null) Dialogs.showAddIncome(ctx, existing = found) { onChanged() }
                } else {
                    val found = store.getExpenses().firstOrNull { it.id == item.id }
                    if (found != null) Dialogs.showAddExpense(ctx, existing = found) { onChanged() }
                }
            }
            row.btnItemDelete.setOnClickListener {
                if (item.isIncome) {
                    store.deleteExtraIncome(item.id)
                } else {
                    store.deleteExpense(item.id)
                    Toast.makeText(ctx, R.string.expense_deleted, Toast.LENGTH_SHORT).show()
                }
                onChanged()
            }
        }
        parent.addView(row.root)
    }

    private fun showAllExpensesDialog() {
        val ctx = requireContext()
        val dp = resources.displayMetrics.density
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_card)
            setPadding((18 * dp).toInt(), (18 * dp).toInt(), (18 * dp).toInt(), (14 * dp).toInt())
        }

        val title = TextView(ctx).apply {
            text = getString(R.string.home_all_expenses_title)
            setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        }
        root.addView(title)

        val scroll = ScrollView(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.58).toInt()
            ).apply {
                topMargin = (12 * dp).toInt()
            }
        }
        val listContainer = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(listContainer)
        root.addView(scroll)

        fun populate() {
            listContainer.removeAllViews()
            val allRows = buildAllRows()
            val todayKey = store.todayKey()
            val yestCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val yesterdayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(yestCal.time)
            val grouped = allRows.groupBy { it.dateKey }.toSortedMap(compareByDescending { it })
            val inflater = LayoutInflater.from(ctx)

            grouped.forEach { (dateKey, dayItems) ->
                val headerRow = LinearLayout(ctx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = android.view.Gravity.CENTER_VERTICAL
                    setPadding((4 * dp).toInt(), (10 * dp).toInt(), (4 * dp).toInt(), (6 * dp).toInt())
                }
                val dateLabel = when (dateKey) {
                    todayKey -> "${getString(R.string.label_today)} • $dateKey"
                    yesterdayKey -> "${getString(R.string.label_yesterday)} • $dateKey"
                    else -> dateKey
                }
                headerRow.addView(TextView(ctx).apply {
                    text = dateLabel
                    setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                    textSize = 12.5f
                    setTypeface(typeface, android.graphics.Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                val dayTotals = dayItems.filter { !it.isIncome }
                    .groupBy { it.currency }
                    .map { (c, list) -> "-" + MoneyFormatter.format(list.sumOf { it.amount }, c) }
                if (dayTotals.isNotEmpty()) {
                    headerRow.addView(TextView(ctx).apply {
                        text = dayTotals.joinToString(" • ")
                        setTextColor(ContextCompat.getColor(ctx, R.color.coral))
                        textSize = 12f
                        setTypeface(typeface, android.graphics.Typeface.BOLD)
                    })
                }
                listContainer.addView(headerRow)

                dayItems.forEach { item ->
                    bindRowView(inflater, listContainer, item) {
                        refresh()
                        populate()
                    }
                }
            }
        }
        populate()

        val btnClose = MaterialButton(ctx).apply {
            text = getString(R.string.close)
            setTextColor(ContextCompat.getColor(ctx, R.color.on_primary))
            setBackgroundColor(ContextCompat.getColor(ctx, R.color.primary))
            cornerRadius = (12 * dp).toInt()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (44 * dp).toInt()
            ).apply {
                topMargin = (12 * dp).toInt()
            }
            setOnClickListener { dialog.dismiss() }
        }
        root.addView(btnClose)

        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.92).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private val DAILY_QUOTES_AR = listOf(
            "القرش الذي توفّره هو قرش تكسبه.",
            "لا تدّخر ما يتبقّى بعد الإنفاق، بل أنفق ما يتبقّى بعد الادّخار.",
            "لا تضع كل بيضك في سلة واحدة.",
            "المال خادمٌ جيد، لكنه سيّدٌ سيّئ.",
            "الغنيّ ليس من يملك الكثير، بل من يحتاج إلى القليل.",
            "إن لم تجد طريقةً تجني بها المال وأنت نائم، فستعمل حتى تموت.",
            "المهمّ ليس مقدار المال الذي تكسبه، بل مقدار ما تحتفظ به.",
            "احذر النفقات الصغيرة؛ فثقبٌ صغير يُغرق سفينةً عظيمة.",
            "الوقت أكثر قيمةً من المال؛ يمكنك الحصول على مزيد من المال، لكن لا يمكنك الحصول على مزيد من الوقت.",
            "الفقير من يملك عقلاً فقيراً، لا من يملك جيباً فارغاً.",
            "الاقتصاد نصف المعيشة.",
            "قليلٌ دائمٌ خيرٌ من كثيرٍ منقطع.",
            "إذا اشتريت أشياءً لا تحتاج إليها، فسرعان ما ستبيع أشياءً تحتاج إليها.",
            "المعرفة بالمال استثمارٌ يدرّ أفضل العوائد.",
            "كثرةُ الديون تُثقل الكاهل ولو كانت صغيرة.",
            "التخطيطُ للمال نصفُ الطريق إلى الأمان المالي.",
            "المالُ مثل الوقت؛ إن لم تُحسن إدارته ضاع من بين يديك.",
            "السعادةُ لا تُشترى بالمال، لكن حسن تدبيره يمنحك راحةَ البال.",
            "كلما زادت معرفتك قلّ اعتمادك على الحظ في أمور المال.",
            "لا تقس ثروتك بما تنفقه، بل بما يمكنك العيش عليه دون قلق.",
            "العادةُ الحسنة في الادّخار تصنع ثروةً على المدى الطويل.",
            "الاستثمارُ في نفسك هو الاستثمارُ الذي لا يخسر أبداً.",
            "التسرّع في الشراء يليه ندمٌ عند مراجعة الحسابات.",
            "حفظُ المال في وقت الرخاء هو السندُ في وقت الشدّة.",
            "لا تُراهن أبداً على ما لا يمكنك تحمّل خسارته.",
            "الميزانيةُ ليست قيداً على حريّتك، بل هي طريقك نحوها.",
            "الإنفاقُ بعاطفة يفرغ الجيب، والإنفاقُ بعقل يملؤه.",
            "الفارقُ بين الغنيّ والفقير يبدأ من طريقة التعامل مع آخر قطعة نقدية.",
            "اجعل مدخراتك عادةً شهرية قبل أن تفكّر في الكماليات.",
            "من أتقن الصبر في الادّخار، أتقن فنّ بناء الثروة.",
            "الثراءُ الحقيقي أن تملك خيارك ووقتك لا مجرّد أرقام كبيرة.",
            "لا تستهن بما تدّخره اليوم، فالقطراتُ المتتابعة تصنع نهراً.",
            "أفضل وقت لبدء الادّخار كان بالأمس، وثاني أفضل وقت هو الآن.",
            "التوازنُ بين الكرم والتدبير هو قمة الحكمة في المال.",
            "من ينفق لإبهار الآخرين، يرهن مستقبله لإرضاء عيون عابرة.",
            "البساطةُ في العيش ثروةٌ لا تُقدّر بثمن.",
            "اعرف أين يذهب كل قرش قبل أن تتساءل أين اختفى راتبك.",
            "الديونُ المتراكمة تأكل من راحتك قبل أن تأكل من دخلك.",
            "الفائضُ الصغير كل شهر خيرٌ من وعود كبيرة بلا تنفيذ.",
            "العاقلُ لا يُنفق أكثر مما يكسب، ولو اضطرّ إلى تأجيل رغباته."
        )
    }
}
