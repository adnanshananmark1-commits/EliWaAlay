package com.eliwaalay.app.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.widget.Toast
import androidx.core.view.isVisible
import com.eliwaalay.app.R
import com.eliwaalay.app.data.Currency
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.DebtEntry
import com.eliwaalay.app.data.DebtType
import com.eliwaalay.app.data.FixedBill
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.data.PayCycle
import com.eliwaalay.app.databinding.DialogAddBillBinding
import com.eliwaalay.app.databinding.DialogAddDebtBinding
import com.eliwaalay.app.databinding.DialogAddExpenseBinding
import com.eliwaalay.app.databinding.DialogLanguagePickerBinding
import com.eliwaalay.app.databinding.DialogWizardStepBinding
import java.util.UUID

object Dialogs {

    private fun makeDialog(context: Context, root: ViewGroup, widthFraction: Double = 0.92): Dialog {
        val d = Dialog(context)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        d.setContentView(root)
        d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        d.window?.setLayout(
            (context.resources.displayMetrics.widthPixels * widthFraction).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return d
    }

    private fun currencyIdFor(cur: Currency, usd: Int, eur: Int, syp: Int, lbp: Int): Int = when (cur) {
        Currency.USD -> usd
        Currency.EUR -> eur
        Currency.SYP -> syp
        Currency.LBP -> lbp
    }

    private fun currencyFromId(id: Int, @Suppress("UNUSED_PARAMETER") usd: Int, eur: Int, syp: Int, lbp: Int): Currency = when (id) {
        eur -> Currency.EUR
        syp -> Currency.SYP
        lbp -> Currency.LBP
        else -> Currency.USD
    }

    /**
     * Step 0: Always asked first in Arabic: Choose Arabic or English.
     */
    fun showLanguagePicker(context: Context, onLanguageSelected: (String) -> Unit) {
        val b = DialogLanguagePickerBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup, 0.90)
        dialog.setCancelable(false)
        b.btnChooseArabic.setOnClickListener {
            dialog.dismiss()
            onLanguageSelected("ar")
        }
        b.btnChooseEnglish.setOnClickListener {
            dialog.dismiss()
            onLanguageSelected("en")
        }
        dialog.show()
    }

    /**
     * Sequential one-question-per-popup wizard:
     * 1. Salary + Currency (USD, EUR, SYP, LBP)
     * 2. Pay Cycle (Monthly / Weekly)
     * 3. House rent (skip allowed)
     * 4. Private electricity subscription (skip allowed)
     * 5. State electricity (skip allowed)
     * 6. Water subscription (skip allowed)
     * 7. State water (skip allowed)
     */
    fun showSetupWizard(context: Context, salaryOnly: Boolean = false, onDone: () -> Unit) {
        val store = DataStore(context)
        val totalSteps = if (salaryOnly) 2 else 6

        val billSteps = listOf(
            Triple("tpl_rent", R.string.wizard_q_rent, R.string.bill_rent),
            Triple("tpl_water_sub", R.string.wizard_q_water_sub, R.string.bill_water_sub),
            Triple("tpl_elec_sub", R.string.wizard_q_elec_sub, R.string.bill_elec_sub)
        )

        var chosenCurrency = store.salaryCurrency

        fun showAddMoreStep() {
            val b = DialogWizardStepBinding.inflate(LayoutInflater.from(context))
            val dialog = makeDialog(context, b.root as ViewGroup, 0.90)
            dialog.setCancelable(false)

            b.tvWizardStep.text = context.getString(R.string.wizard_step_format, 6, totalSteps)
            b.tvWizardQuestion.setText(R.string.wizard_q_add_more)
            b.etWizardAmount.isVisible = false
            b.toggleWizardCurrency.isVisible = false
            b.toggleWizardCycle.isVisible = false
            b.btnWizardSkip.setText(R.string.wizard_no_finish_btn)
            b.btnWizardNext.setText(R.string.wizard_add_bill_btn)

            b.btnWizardSkip.setOnClickListener {
                store.setupCompleted = true
                dialog.dismiss()
                onDone()
            }
            b.btnWizardNext.setOnClickListener {
                dialog.dismiss()
                showAddBill(context) {
                    showAddMoreStep()
                }
            }
            dialog.show()
        }

        fun showBillStep(billIdx: Int) {
            if (billIdx >= billSteps.size) {
                showAddMoreStep()
                return
            }
            val (id, qRes, labelRes) = billSteps[billIdx]
            val stepNum = billIdx + 3
            val b = DialogWizardStepBinding.inflate(LayoutInflater.from(context))
            val dialog = makeDialog(context, b.root as ViewGroup, 0.90)
            dialog.setCancelable(false)

            b.tvWizardStep.text = context.getString(R.string.wizard_step_format, stepNum, totalSteps)
            b.tvWizardQuestion.setText(qRes)
            b.etWizardAmount.isVisible = true
            AmountInputHelper.attach(b.etWizardAmount)
            b.etWizardAmount.hint = "${context.getString(R.string.bill_amount_hint)} (${chosenCurrency.symbol})"
            b.toggleWizardCurrency.isVisible = false
            b.toggleWizardCycle.isVisible = false
            b.btnWizardSkip.isVisible = true
            b.btnWizardNext.setText(R.string.onboarding_next)

            b.btnWizardSkip.setOnClickListener {
                dialog.dismiss()
                showBillStep(billIdx + 1)
            }
            b.btnWizardNext.setOnClickListener {
                val amt = AmountInputHelper.parse(b.etWizardAmount.text?.toString()) ?: 0.0
                if (amt > 0) {
                    store.addOrUpdateBill(
                        FixedBill(
                            id = id,
                            name = context.getString(labelRes),
                            amount = amt,
                            currency = chosenCurrency,
                            paidThisMonth = true
                        )
                    )
                }
                dialog.dismiss()
                showBillStep(billIdx + 1)
            }
            dialog.show()
        }

        fun afterSalaryFlow() {
            if (salaryOnly) {
                onDone()
            } else {
                showBillStep(0)
            }
        }

        fun showPaydayStep() {
            val b = DialogWizardStepBinding.inflate(LayoutInflater.from(context))
            val dialog = makeDialog(context, b.root as ViewGroup, 0.90)
            dialog.setCancelable(false)

            b.tvWizardStep.text = context.getString(R.string.wizard_step_format, 2, totalSteps)
            b.tvWizardQuestion.setText(R.string.wizard_q_payday)
            b.etWizardAmount.isVisible = true
            b.etWizardAmount.inputType = android.text.InputType.TYPE_CLASS_NUMBER
            b.etWizardAmount.setHint(R.string.wizard_payday_hint)
            b.etWizardAmount.setText(store.paydayDay.toString())
            b.toggleWizardCurrency.isVisible = false
            b.toggleWizardCycle.isVisible = false
            b.btnWizardSkip.isVisible = true
            b.btnWizardNext.setText(if (salaryOnly) R.string.save else R.string.onboarding_next)

            b.btnWizardSkip.setOnClickListener {
                store.paydayDay = 1
                dialog.dismiss()
                afterSalaryFlow()
            }
            b.btnWizardNext.setOnClickListener {
                val day = b.etWizardAmount.text?.toString()?.trim()?.toIntOrNull() ?: 1
                store.paydayDay = day.coerceIn(1, 31)
                dialog.dismiss()
                afterSalaryFlow()
            }
            dialog.show()
        }

        fun showCycleStep() {
            val b = DialogWizardStepBinding.inflate(LayoutInflater.from(context))
            val dialog = makeDialog(context, b.root as ViewGroup, 0.90)
            dialog.setCancelable(false)

            b.tvWizardStep.text = context.getString(R.string.wizard_step_format, 2, totalSteps)
            b.tvWizardQuestion.setText(R.string.wizard_q_cycle)
            b.etWizardAmount.isVisible = false
            b.toggleWizardCurrency.isVisible = false
            b.toggleWizardCycle.isVisible = true
            b.toggleWizardCycle.check(
                if (store.payCycle == PayCycle.WEEKLY) R.id.btnWizWeekly else R.id.btnWizMonthly
            )
            b.btnWizardSkip.isVisible = false
            b.btnWizardNext.setText(R.string.onboarding_next)

            b.btnWizardNext.setOnClickListener {
                val isWeekly = b.toggleWizardCycle.checkedButtonId == R.id.btnWizWeekly
                store.payCycle = if (isWeekly) PayCycle.WEEKLY else PayCycle.MONTHLY
                dialog.dismiss()
                if (isWeekly) {
                    afterSalaryFlow()
                } else {
                    showPaydayStep()
                }
            }
            dialog.show()
        }

        // Step 1: Salary + Currency (USD, EUR, SYP, LBP)
        val b = DialogWizardStepBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup, 0.92)
        dialog.setCancelable(salaryOnly)

        b.tvWizardStep.text = context.getString(R.string.wizard_step_format, 1, totalSteps)
        b.tvWizardQuestion.setText(R.string.wizard_q_salary)
        b.etWizardAmount.isVisible = true
        AmountInputHelper.attach(b.etWizardAmount)
        b.etWizardAmount.setHint(R.string.salary_amount_hint)
        if (store.salaryAmount > 0) {
            b.etWizardAmount.setText(AmountInputHelper.formatValue(store.salaryAmount))
        }
        b.toggleWizardCurrency.isVisible = true
        b.toggleWizardCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnWizUsd, R.id.btnWizEur, R.id.btnWizSyp, R.id.btnWizLbp)
        )
        b.toggleWizardCycle.isVisible = false
        b.btnWizardSkip.isVisible = false
        b.btnWizardNext.setText(R.string.onboarding_next)

        b.btnWizardNext.setOnClickListener {
            val salary = AmountInputHelper.parse(b.etWizardAmount.text?.toString()) ?: 0.0
            if (salary <= 0.0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            chosenCurrency = currencyFromId(
                b.toggleWizardCurrency.checkedButtonId,
                R.id.btnWizUsd, R.id.btnWizEur, R.id.btnWizSyp, R.id.btnWizLbp
            )
            store.salaryAmount = salary
            store.salaryCurrency = chosenCurrency
            dialog.dismiss()
            showCycleStep()
        }
        dialog.show()
    }

    fun showAddExpense(
        context: Context,
        existing: com.eliwaalay.app.data.DailyExpense? = null,
        onSaved: () -> Unit
    ) {
        val store = DataStore(context)
        val b = DialogAddExpenseBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.catSection.isVisible = true
        val initialCatId = when (existing?.category) {
            com.eliwaalay.app.data.ExpenseCategory.TRANSPORT -> R.id.btnCatTransport
            com.eliwaalay.app.data.ExpenseCategory.SHOPPING -> R.id.btnCatShopping
            com.eliwaalay.app.data.ExpenseCategory.BILLS -> R.id.btnCatBills
            com.eliwaalay.app.data.ExpenseCategory.HEALTH -> R.id.btnCatHealth
            com.eliwaalay.app.data.ExpenseCategory.FUN -> R.id.btnCatFun
            com.eliwaalay.app.data.ExpenseCategory.OTHER -> R.id.btnCatOther
            else -> R.id.btnCatFood
        }
        b.toggleExpCategory.check(initialCatId)
        b.toggleExpCurrency.check(
            currencyIdFor(existing?.currency ?: store.salaryCurrency, R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp)
        )
        AmountInputHelper.attach(b.etExpenseAmount)
        if (existing != null) {
            b.tvDialogTitle.setText(R.string.edit)
            b.etExpenseTitle.setText(existing.title)
            b.etExpenseAmount.setText(AmountInputHelper.formatValue(existing.amount))
        }
        b.btnExpCancel.setOnClickListener { dialog.dismiss() }
        b.btnExpSave.setOnClickListener {
            val amount = AmountInputHelper.parse(b.etExpenseAmount.text?.toString())
            if (amount == null || amount <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val title = b.etExpenseTitle.text?.toString()?.trim().orEmpty()
                .ifEmpty { context.getString(R.string.home_spent_label) }
            val cur = currencyFromId(
                b.toggleExpCurrency.checkedButtonId,
                R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp
            )
            val cat = when (b.toggleExpCategory.checkedButtonId) {
                R.id.btnCatFood -> com.eliwaalay.app.data.ExpenseCategory.FOOD
                R.id.btnCatTransport -> com.eliwaalay.app.data.ExpenseCategory.TRANSPORT
                R.id.btnCatShopping -> com.eliwaalay.app.data.ExpenseCategory.SHOPPING
                R.id.btnCatBills -> com.eliwaalay.app.data.ExpenseCategory.BILLS
                R.id.btnCatHealth -> com.eliwaalay.app.data.ExpenseCategory.HEALTH
                R.id.btnCatFun -> com.eliwaalay.app.data.ExpenseCategory.FUN
                else -> com.eliwaalay.app.data.ExpenseCategory.OTHER
            }
            if (existing != null) {
                store.updateExpense(existing.copy(title = title, amount = amount, currency = cur, category = cat))
                Toast.makeText(context, R.string.save, Toast.LENGTH_SHORT).show()
            } else {
                store.addExpense(title, amount, cur, cat)
                val snap = store.calculateBudgetSnapshot()
                if (cur == snap.currency && snap.isNinetyPercentSpent) {
                    Toast.makeText(context, R.string.home_ninety_percent_warning, Toast.LENGTH_LONG).show()
                } else if (cur == snap.currency && (snap.isOverspentToday || snap.isOverMonthlyBudget)) {
                    val msg = context.getString(R.string.home_overspent_warning) + "\n" +
                        context.getString(R.string.home_recalc_limit, MoneyFormatter.formatWhole(snap.newDailyLimit, snap.currency))
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, R.string.expense_added, Toast.LENGTH_SHORT).show()
                }
            }
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddIncome(
        context: Context,
        existing: com.eliwaalay.app.data.ExtraIncome? = null,
        onSaved: () -> Unit
    ) {
        val store = DataStore(context)
        val b = DialogAddExpenseBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.tvDialogTitle.setText(if (existing != null) R.string.edit else R.string.income_dialog_title)
        b.catSection.isVisible = false
        b.etExpenseTitle.setHint(R.string.income_title_hint)
        b.toggleExpCurrency.check(
            currencyIdFor(existing?.currency ?: store.salaryCurrency, R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp)
        )
        AmountInputHelper.attach(b.etExpenseAmount)
        if (existing != null) {
            b.etExpenseTitle.setText(existing.title)
            b.etExpenseAmount.setText(AmountInputHelper.formatValue(existing.amount))
        }
        b.btnExpCancel.setOnClickListener { dialog.dismiss() }
        b.btnExpSave.setOnClickListener {
            val amount = AmountInputHelper.parse(b.etExpenseAmount.text?.toString())
            if (amount == null || amount <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val title = b.etExpenseTitle.text?.toString()?.trim().orEmpty()
                .ifEmpty { context.getString(R.string.home_add_income) }
            val cur = currencyFromId(
                b.toggleExpCurrency.checkedButtonId,
                R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp
            )
            if (existing != null) {
                store.updateExtraIncome(existing.copy(title = title, amount = amount, currency = cur))
                Toast.makeText(context, R.string.save, Toast.LENGTH_SHORT).show()
            } else {
                store.addExtraIncome(title, amount, cur)
                Toast.makeText(context, R.string.income_added, Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddDebt(
        context: Context,
        existing: DebtEntry? = null,
        onSaved: () -> Unit
    ) {
        val store = DataStore(context)
        val b = DialogAddDebtBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.toggleDebtType.check(if (existing?.type == DebtType.I_OWE) R.id.btnTypeIOwe else R.id.btnTypeOweMe)
        b.toggleDebtCurrency.check(
            currencyIdFor(existing?.currency ?: store.salaryCurrency, R.id.btnDebtUsd, R.id.btnDebtEur, R.id.btnDebtSyp, R.id.btnDebtLbp)
        )
        AmountInputHelper.attach(b.etDebtAmount)
        if (existing != null) {
            b.etDebtPerson.setText(existing.personName)
            b.etDebtPhone.setText(existing.phone)
            b.etDebtAmount.setText(AmountInputHelper.formatValue(existing.amount))
            b.etDebtNote.setText(existing.note)
        }
        b.btnDebtCancel.setOnClickListener { dialog.dismiss() }
        b.btnDebtSave.setOnClickListener {
            val person = b.etDebtPerson.text?.toString()?.trim().orEmpty()
            if (person.isEmpty()) {
                Toast.makeText(context, R.string.invalid_name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val amount = AmountInputHelper.parse(b.etDebtAmount.text?.toString())
            if (amount == null || amount <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val type = if (b.toggleDebtType.checkedButtonId == R.id.btnTypeIOwe) DebtType.I_OWE else DebtType.OWE_ME
            val cur = currencyFromId(
                b.toggleDebtCurrency.checkedButtonId,
                R.id.btnDebtUsd, R.id.btnDebtEur, R.id.btnDebtSyp, R.id.btnDebtLbp
            )
            if (existing != null) {
                store.updateDebt(
                    existing.copy(
                        personName = person,
                        phone = b.etDebtPhone.text?.toString()?.trim().orEmpty(),
                        type = type,
                        amount = amount,
                        currency = cur,
                        note = b.etDebtNote.text?.toString()?.trim().orEmpty()
                    )
                )
            } else {
                store.addDebt(
                    DebtEntry(
                        id = UUID.randomUUID().toString(),
                        personName = person,
                        phone = b.etDebtPhone.text?.toString()?.trim().orEmpty(),
                        type = type,
                        amount = amount,
                        currency = cur,
                        note = b.etDebtNote.text?.toString()?.trim().orEmpty(),
                        dateKey = store.todayKey(),
                        settled = false,
                        timestamp = System.currentTimeMillis()
                    )
                )
            }
            Toast.makeText(context, R.string.debt_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddBill(
        context: Context,
        existing: FixedBill? = null,
        onSaved: () -> Unit
    ) {
        val store = DataStore(context)
        val b = DialogAddBillBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.toggleBillCurrency.check(
            currencyIdFor(existing?.currency ?: store.salaryCurrency, R.id.btnBillUsd, R.id.btnBillEur, R.id.btnBillSyp, R.id.btnBillLbp)
        )
        AmountInputHelper.attach(b.etBillAmount)
        if (existing != null) {
            b.etBillName.setText(existing.name)
            b.etBillAmount.setText(AmountInputHelper.formatValue(existing.amount))
        }
        b.btnBillCancel.setOnClickListener { dialog.dismiss() }
        b.btnBillSave.setOnClickListener {
            val name = b.etBillName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(context, R.string.invalid_name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val amount = AmountInputHelper.parse(b.etBillAmount.text?.toString())
            if (amount == null || amount <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val cur = currencyFromId(
                b.toggleBillCurrency.checkedButtonId,
                R.id.btnBillUsd, R.id.btnBillEur, R.id.btnBillSyp, R.id.btnBillLbp
            )
            store.addOrUpdateBill(
                FixedBill(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    name = name,
                    amount = amount,
                    currency = cur,
                    paidThisMonth = true
                )
            )
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showExchangeRates(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = com.eliwaalay.app.databinding.DialogExchangeRatesBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup, 0.94)

        b.toggleUnifiedCurrency.check(
            currencyIdFor(store.unifiedCurrency, R.id.btnUniUsd, R.id.btnUniEur, R.id.btnUniSyp, R.id.btnUniLbp)
        )
        AmountInputHelper.attach(b.etRateUsdLbp)
        AmountInputHelper.attach(b.etRateUsdSyp)
        b.etRateEurUsd.setText(store.rateEurToUsd.toString())
        b.etRateUsdLbp.setText(AmountInputHelper.formatValue(store.rateUsdToLbp))
        b.etRateUsdSyp.setText(AmountInputHelper.formatValue(store.rateUsdToSyp))

        b.switchAutoRates.isChecked = store.autoRatesEnabled
        b.switchAutoRates.setOnCheckedChangeListener { _, checked ->
            store.autoRatesEnabled = checked
        }

        fun updateStatusLabel() {
            val ts = store.lastRatesUpdateTs
            if (ts > 0L) {
                val fmt = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
                b.tvRatesUpdatedStatus.text = context.getString(R.string.rates_last_updated, fmt.format(java.util.Date(ts)))
                b.tvRatesUpdatedStatus.isVisible = true
            } else {
                b.tvRatesUpdatedStatus.isVisible = false
            }
        }
        updateStatusLabel()

        b.btnFetchRatesOnline.setOnClickListener {
            b.btnFetchRatesOnline.isEnabled = false
            b.btnFetchRatesOnline.setText(R.string.rates_fetching)
            com.eliwaalay.app.data.ExchangeRateFetcher.fetchAndSave(context) { result ->
                b.btnFetchRatesOnline.isEnabled = true
                b.btnFetchRatesOnline.setText(R.string.rates_fetch_now)
                result.onSuccess { fetched ->
                    b.etRateEurUsd.setText(fetched.eurToUsd.toString())
                    b.etRateUsdLbp.setText(AmountInputHelper.formatValue(fetched.usdToLbp))
                    b.etRateUsdSyp.setText(AmountInputHelper.formatValue(fetched.usdToSyp))
                    updateStatusLabel()
                    Toast.makeText(context, R.string.rates_fetch_ok, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, R.string.rates_fetch_fail, Toast.LENGTH_SHORT).show()
                }
            }
        }

        b.btnRatesCancel.setOnClickListener { dialog.dismiss() }
        b.btnRatesSave.setOnClickListener {
            val eurUsd = b.etRateEurUsd.text?.toString()?.trim()?.toDoubleOrNull() ?: store.rateEurToUsd
            val usdLbp = AmountInputHelper.parse(b.etRateUsdLbp.text?.toString()) ?: store.rateUsdToLbp
            val usdSyp = AmountInputHelper.parse(b.etRateUsdSyp.text?.toString()) ?: store.rateUsdToSyp
            store.unifiedCurrency = currencyFromId(
                b.toggleUnifiedCurrency.checkedButtonId,
                R.id.btnUniUsd, R.id.btnUniEur, R.id.btnUniSyp, R.id.btnUniLbp
            )
            store.rateEurToUsd = eurUsd
            store.rateUsdToLbp = usdLbp
            store.rateUsdToSyp = usdSyp
            store.autoRatesEnabled = b.switchAutoRates.isChecked
            Toast.makeText(context, R.string.rates_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddGoal(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = com.eliwaalay.app.databinding.DialogAddGoalBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup, 0.94)

        b.toggleGoalCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnGoalUsd, R.id.btnGoalEur, R.id.btnGoalSyp, R.id.btnGoalLbp)
        )
        b.toggleGoalDuration.check(R.id.btnDur1y)

        AmountInputHelper.attach(b.etGoalTarget)
        b.btnGoalCancel.setOnClickListener { dialog.dismiss() }
        b.btnGoalSave.setOnClickListener {
            val name = b.etGoalName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(context, R.string.invalid_name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val target = AmountInputHelper.parse(b.etGoalTarget.text?.toString())
            if (target == null || target <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val cur = currencyFromId(
                b.toggleGoalCurrency.checkedButtonId,
                R.id.btnGoalUsd, R.id.btnGoalEur, R.id.btnGoalSyp, R.id.btnGoalLbp
            )
            val customMonths = b.etGoalCustomMonths.text?.toString()?.trim()?.toIntOrNull()
            val months = if (customMonths != null && customMonths > 0) {
                customMonths
            } else {
                when (b.toggleGoalDuration.checkedButtonId) {
                    R.id.btnDur1m -> 1
                    R.id.btnDur3m -> 3
                    R.id.btnDur6m -> 6
                    else -> 12
                }
            }
            val startCal = java.util.Calendar.getInstance().apply {
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            val endCal = (startCal.clone() as java.util.Calendar).apply {
                add(java.util.Calendar.MONTH, months)
            }
            val targetDays = ((endCal.timeInMillis - startCal.timeInMillis) / (24L * 60 * 60 * 1000L))
                .toInt()
                .coerceAtLeast(1)
            store.addGoal(name, target, cur, targetDays)
            Toast.makeText(context, R.string.goal_saved_ok, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddGoalSaving(context: Context, goal: com.eliwaalay.app.data.SavingsGoal, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = DialogAddExpenseBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.tvDialogTitle.text = "${context.getString(R.string.goal_add_saving)} • ${goal.name}"
        b.etExpenseTitle.isVisible = false
        b.toggleExpCurrency.isVisible = false
        b.catSection.isVisible = false
        b.etExpenseAmount.hint = "${context.getString(R.string.goal_add_saving_hint)} (${goal.currency.symbol})"
        AmountInputHelper.attach(b.etExpenseAmount)
        b.btnExpCancel.setOnClickListener { dialog.dismiss() }
        b.btnExpSave.setOnClickListener {
            val amt = AmountInputHelper.parse(b.etExpenseAmount.text?.toString())
            if (amt == null || amt <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            store.addToGoal(goal.id, amt)
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }
}
