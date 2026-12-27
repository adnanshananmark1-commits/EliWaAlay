package com.eliwaalay.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.eliwaalay.app.R
import com.eliwaalay.app.data.Currency
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.DebtEntry
import com.eliwaalay.app.data.DebtType
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.databinding.FragmentDebtsBinding
import com.eliwaalay.app.databinding.ItemDebtBinding
import java.net.URLEncoder

class DebtsFragment : Fragment() {

    private var _binding: FragmentDebtsBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore
    private var filterMode = 0 // 0=all, 1=oweMe, 2=iOwe

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDebtsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = DataStore(requireContext())

        binding.btnAddDebt.setOnClickListener {
            Dialogs.showAddDebt(requireContext()) { refresh() }
        }

        binding.toggleDebtFilter.check(R.id.btnFilterAll)
        binding.toggleDebtFilter.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            filterMode = when (checkedId) {
                R.id.btnFilterOweMe -> 1
                R.id.btnFilterIOwe -> 2
                else -> 0
            }
            refresh()
        }

        binding.etSearchDebts.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) = refresh()
        })

        refresh()
    }

    fun refresh() {
        val b = _binding ?: return
        val ctx = requireContext()
        val all = store.getDebts()

        // Summary per active currency
        b.debtsSummaryCard.removeAllViews()
        val activeCurrencies = all.filterNot { it.settled }.map { it.currency }.distinct()
            .ifEmpty { listOf(store.salaryCurrency) }

        activeCurrencies.forEach { cur ->
            val oweMe = all.filter { !it.settled && it.currency == cur && it.type == DebtType.OWE_ME }.sumOf { it.amount }
            val iOwe = all.filter { !it.settled && it.currency == cur && it.type == DebtType.I_OWE }.sumOf { it.amount }

            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, 6, 0, 6)
            }
            val tvLabel = TextView(ctx).apply {
                text = cur.code
                setTextColor(ContextCompat.getColor(ctx, R.color.text_primary))
                textSize = 13f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f)
            }
            val tvOweMe = TextView(ctx).apply {
                text = "${getString(R.string.debts_owe_me)}: ${MoneyFormatter.format(oweMe, cur)}"
                setTextColor(ContextCompat.getColor(ctx, R.color.emerald))
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            }
            val tvIOwe = TextView(ctx).apply {
                text = "${getString(R.string.debts_i_owe)}: ${MoneyFormatter.format(iOwe, cur)}"
                setTextColor(ContextCompat.getColor(ctx, R.color.coral))
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f)
            }
            row.addView(tvLabel)
            row.addView(tvOweMe)
            row.addView(tvIOwe)
            b.debtsSummaryCard.addView(row)
        }

        // Unified totals converted using manual exchange rates (originals untouched)
        if (activeCurrencies.size > 1 || all.any { !it.settled }) {
            val uni = store.calculateUnifiedTotals()
            val divider = View(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
                    topMargin = 10
                    bottomMargin = 8
                }
                setBackgroundColor(ContextCompat.getColor(ctx, R.color.divider))
            }
            val tvUni = TextView(ctx).apply {
                text = "${getString(R.string.unified_debts_label, uni.displayCurrency.code)}:  " +
                    "${getString(R.string.debts_net)} ${MoneyFormatter.format(uni.netDebts, uni.displayCurrency)}"
                setTextColor(ContextCompat.getColor(ctx, R.color.primary))
                textSize = 12.5f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            }
            b.debtsSummaryCard.addView(divider)
            b.debtsSummaryCard.addView(tvUni)
        }

        val query = b.etSearchDebts.text?.toString()?.trim()?.lowercase().orEmpty()
        val filtered = all.filter { entry ->
            val matchFilter = when (filterMode) {
                1 -> entry.type == DebtType.OWE_ME
                2 -> entry.type == DebtType.I_OWE
                else -> true
            }
            val matchQuery = query.isEmpty() ||
                entry.personName.lowercase().contains(query) ||
                entry.note.lowercase().contains(query)
            matchFilter && matchQuery
        }

        b.debtsListContainer.removeAllViews()
        b.tvDebtsEmpty.isVisible = filtered.isEmpty()
        val inflater = LayoutInflater.from(ctx)

        filtered.forEach { entry ->
            val item = ItemDebtBinding.inflate(inflater, b.debtsListContainer, false)
            item.tvDebtPerson.text = entry.personName
            val typeStr = getString(if (entry.type == DebtType.OWE_ME) R.string.debts_owe_me else R.string.debts_i_owe)
            val settledSuffix = if (entry.settled) " • ${getString(R.string.debt_settled)}" else ""
            val noteSuffix = if (entry.note.isNotBlank()) " • ${entry.note}" else ""
            item.tvDebtMeta.text = "$typeStr • ${entry.dateKey}$noteSuffix$settledSuffix"
            item.tvDebtAmount.text = MoneyFormatter.format(entry.amount, entry.currency)
            item.tvDebtAmount.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    when {
                        entry.settled -> R.color.text_muted
                        entry.type == DebtType.OWE_ME -> R.color.emerald
                        else -> R.color.coral
                    }
                )
            )
            item.root.alpha = if (entry.settled) 0.6f else 1f
            item.btnDebtSettle.setText(if (entry.settled) R.string.debt_settled else R.string.debt_settle)
            item.btnDebtSettle.setOnClickListener {
                store.toggleDebtSettled(entry.id)
                refresh()
            }
            item.btnDebtWhatsApp.setOnClickListener { sendWhatsApp(entry) }
            item.btnDebtDelete.setOnClickListener {
                store.deleteDebt(entry.id)
                Toast.makeText(ctx, R.string.debt_deleted, Toast.LENGTH_SHORT).show()
                refresh()
            }
            b.debtsListContainer.addView(item.root)
        }
    }

    private fun sendWhatsApp(entry: DebtEntry) {
        val ctx = requireContext()
        val formatted = MoneyFormatter.format(entry.amount, entry.currency)
        val msg = getString(
            if (entry.type == DebtType.OWE_ME) R.string.debt_whatsapp_msg_owe_me else R.string.debt_whatsapp_msg_i_owe,
            entry.personName,
            formatted
        )
        val cleanPhone = entry.phone.replace(Regex("[^0-9]"), "")
        val waIntent = if (cleanPhone.isNotEmpty()) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$cleanPhone?text=${URLEncoder.encode(msg, "UTF-8")}"))
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
                setPackage("com.whatsapp")
            }
        }
        try {
            startActivity(waIntent)
        } catch (_: Exception) {
            Toast.makeText(ctx, R.string.debt_whatsapp_not_found, Toast.LENGTH_SHORT).show()
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, msg)
            }
            runCatching { startActivity(Intent.createChooser(fallback, getString(R.string.debt_whatsapp))) }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
