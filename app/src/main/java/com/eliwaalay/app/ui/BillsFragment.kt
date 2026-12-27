package com.eliwaalay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.eliwaalay.app.R
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.databinding.FragmentBillsBinding
import com.eliwaalay.app.databinding.ItemBillBinding

class BillsFragment : Fragment() {

    private var _binding: FragmentBillsBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBillsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = DataStore(requireContext())
        binding.btnAddBill.setOnClickListener {
            Dialogs.showAddBill(requireContext()) { refresh() }
        }
        refresh()
    }

    fun refresh() {
        val b = _binding ?: return
        val ctx = requireContext()
        val bills = store.getBills()

        val baseCur = store.salaryCurrency
        val totalInSalaryCur = bills.sumOf { store.convertAmount(it.amount, it.currency, baseCur) }
        b.tvBillsTotal.text = MoneyFormatter.format(totalInSalaryCur, baseCur)

        b.billsListContainer.removeAllViews()
        b.tvBillsEmpty.isVisible = bills.isEmpty()
        val inflater = LayoutInflater.from(ctx)

        bills.forEach { bill ->
            val item = ItemBillBinding.inflate(inflater, b.billsListContainer, false)
            item.tvBillName.text = bill.name
            item.tvBillAmount.text = MoneyFormatter.format(bill.amount, bill.currency)
            item.tvBillStatus.text = if (bill.currency != baseCur) {
                val conv = store.convertAmount(bill.amount, bill.currency, baseCur)
                "${getString(R.string.bill_paid_badge)} • ≈ ${MoneyFormatter.format(conv, baseCur)}"
            } else {
                getString(R.string.bill_paid_badge)
            }
            item.root.setOnClickListener {
                Dialogs.showAddBill(ctx, existing = bill) { refresh() }
            }
            item.btnBillDelete.setOnClickListener {
                store.deleteBill(bill.id)
                refresh()
            }
            b.billsListContainer.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
