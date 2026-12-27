package com.eliwaalay.app.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.InputType
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.Window
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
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
import com.eliwaalay.app.databinding.DialogSetupWizardBinding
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

    private fun currencyFromId(id: Int, usd: Int, eur: Int, syp: Int, lbp: Int): Currency = when (id) {
        eur -> Currency.EUR
        syp -> Currency.SYP
        lbp -> Currency.LBP
        else -> Currency.USD
    }

    fun showSetupWizard(context: Context, onDone: () -> Unit) {
        val store = DataStore(context)
        val b = DialogSetupWizardBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup, 0.94)

        if (store.salaryAmount > 0) {
            b.etSalary.setText(
                if (store.salaryAmount % 1.0 == 0.0) store.salaryAmount.toLong().toString()
                else store.salaryAmount.toString()
            )
        }
        b.toggleCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnCurUsd, R.id.btnCurEur, R.id.btnCurSyp, R.id.btnCurLbp)
        )
        b.toggleCycle.check(
            if (store.payCycle == PayCycle.WEEKLY) R.id.btnCycleWeekly else R.id.btnCycleMonthly
        )

        // Pre-built fixed bill templates
        val templates = listOf(
            "tpl_rent" to R.string.bill_rent,
            "tpl_internet" to R.string.bill_internet,
            "tpl_elec_sub" to R.string.bill_elec_sub,
            "tpl_elec_state" to R.string.bill_elec_state,
            "tpl_water_sub" to R.string.bill_water_sub,
            "tpl_water_state" to R.string.bill_water_state
        )
        val existingById = store.getBills().associateBy { it.id }
        val dp = context.resources.displayMetrics.density
        val rows = mutableListOf<Triple<String, String, Pair<CheckBox, EditText>>>()

        templates.forEach { (id, nameRes) ->
            val label = context.getString(nameRes)
            val existing = existingById[id]
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, (4 * dp).toInt(), 0, (4 * dp).toInt())
            }
            val cb = CheckBox(context).apply {
                text = label
                isChecked = existing != null
                setTextColor(context.getColor(R.color.text_primary))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            }
            val et = EditText(context).apply {
                hint = context.getString(R.string.bill_amount_hint)
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                setBackgroundResource(R.drawable.bg_input)
                setPadding((10 * dp).toInt(), (8 * dp).toInt(), (10 * dp).toInt(), (8 * dp).toInt())
                setTextColor(context.getColor(R.color.text_primary))
                setHintTextColor(context.getColor(R.color.text_muted))
                textSize = 13.5f
                if (existing != null && existing.amount > 0) {
                    setText(if (existing.amount % 1.0 == 0.0) existing.amount.toLong().toString() else existing.amount.toString())
                }
                layoutParams = LinearLayout.LayoutParams(0, (40 * dp).toInt(), 1f)
            }
            row.addView(cb)
            row.addView(et)
            b.setupBillsContainer.addView(row)
            rows.add(Triple(id, label, cb to et))
        }

        b.btnSetupSkip.setOnClickListener {
            store.setupCompleted = true
            dialog.dismiss()
            onDone()
        }

        b.btnSetupSave.setOnClickListener {
            val salary = b.etSalary.text?.toString()?.trim()?.toDoubleOrNull() ?: 0.0
            val currency = currencyFromId(
                b.toggleCurrency.checkedButtonId,
                R.id.btnCurUsd, R.id.btnCurEur, R.id.btnCurSyp, R.id.btnCurLbp
            )
            val cycle = if (b.toggleCycle.checkedButtonId == R.id.btnCycleWeekly) {
                PayCycle.WEEKLY
            } else {
                PayCycle.MONTHLY
            }
            store.salaryAmount = salary
            store.salaryCurrency = currency
            store.payCycle = cycle
            store.setupCompleted = true

            // Keep custom bills untouched; update template bills
            val templateIds = templates.map { it.first }.toSet()
            val updatedBills = store.getBills().filterNot { it.id in templateIds }.toMutableList()
            rows.forEach { (id, label, pair) ->
                val (cb, et) = pair
                val amt = et.text?.toString()?.trim()?.toDoubleOrNull() ?: 0.0
                if (cb.isChecked && amt > 0) {
                    val prev = existingById[id]
                    updatedBills.add(
                        FixedBill(
                            id = id,
                            name = label,
                            amount = amt,
                            currency = currency,
                            paidThisMonth = prev?.paidThisMonth ?: false
                        )
                    )
                }
            }
            store.saveBills(updatedBills)
            dialog.dismiss()
            onDone()
        }

        dialog.show()
    }

    fun showAddExpense(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = DialogAddExpenseBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.toggleExpCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp)
        )
        b.btnExpCancel.setOnClickListener { dialog.dismiss() }
        b.btnExpSave.setOnClickListener {
            val amount = b.etExpenseAmount.text?.toString()?.trim()?.toDoubleOrNull()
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
            store.addExpense(title, amount, cur)
            val snap = store.calculateBudgetSnapshot()
            if (cur == snap.currency && (snap.isOverspentToday || snap.isOverMonthlyBudget)) {
                val msg = context.getString(R.string.home_overspent_warning) + "\n" +
                    context.getString(R.string.home_recalc_limit, MoneyFormatter.format(snap.newDailyLimit, snap.currency))
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(context, R.string.expense_added, Toast.LENGTH_SHORT).show()
            }
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddIncome(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = DialogAddExpenseBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.etExpenseTitle.setHint(R.string.income_title_hint)
        b.toggleExpCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnExpUsd, R.id.btnExpEur, R.id.btnExpSyp, R.id.btnExpLbp)
        )
        b.btnExpCancel.setOnClickListener { dialog.dismiss() }
        b.btnExpSave.setOnClickListener {
            val amount = b.etExpenseAmount.text?.toString()?.trim()?.toDoubleOrNull()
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
            store.addExtraIncome(title, amount, cur)
            Toast.makeText(context, R.string.income_added, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddDebt(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = DialogAddDebtBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.toggleDebtType.check(R.id.btnTypeOweMe)
        b.toggleDebtCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnDebtUsd, R.id.btnDebtEur, R.id.btnDebtSyp, R.id.btnDebtLbp)
        )
        b.btnDebtCancel.setOnClickListener { dialog.dismiss() }
        b.btnDebtSave.setOnClickListener {
            val person = b.etDebtPerson.text?.toString()?.trim().orEmpty()
            if (person.isEmpty()) {
                Toast.makeText(context, R.string.invalid_name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val amount = b.etDebtAmount.text?.toString()?.trim()?.toDoubleOrNull()
            if (amount == null || amount <= 0) {
                Toast.makeText(context, R.string.invalid_amount, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val type = if (b.toggleDebtType.checkedButtonId == R.id.btnTypeIOwe) DebtType.I_OWE else DebtType.OWE_ME
            val cur = currencyFromId(
                b.toggleDebtCurrency.checkedButtonId,
                R.id.btnDebtUsd, R.id.btnDebtEur, R.id.btnDebtSyp, R.id.btnDebtLbp
            )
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
            Toast.makeText(context, R.string.debt_saved, Toast.LENGTH_SHORT).show()
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }

    fun showAddBill(context: Context, onSaved: () -> Unit) {
        val store = DataStore(context)
        val b = DialogAddBillBinding.inflate(LayoutInflater.from(context))
        val dialog = makeDialog(context, b.root as ViewGroup)
        b.toggleBillCurrency.check(
            currencyIdFor(store.salaryCurrency, R.id.btnBillUsd, R.id.btnBillEur, R.id.btnBillSyp, R.id.btnBillLbp)
        )
        b.btnBillCancel.setOnClickListener { dialog.dismiss() }
        b.btnBillSave.setOnClickListener {
            val name = b.etBillName.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                Toast.makeText(context, R.string.invalid_name, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val amount = b.etBillAmount.text?.toString()?.trim()?.toDoubleOrNull()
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
                    id = UUID.randomUUID().toString(),
                    name = name,
                    amount = amount,
                    currency = cur,
                    paidThisMonth = false
                )
            )
            dialog.dismiss()
            onSaved()
        }
        dialog.show()
    }
}
