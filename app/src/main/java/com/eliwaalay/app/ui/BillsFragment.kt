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

        val totalsByCurrency = bills.groupBy { it.currency }.map { (cur, list) ->
            MoneyFormatter.format(list.sumOf { it.amount }, cur)
        }
        b.tvBillsTotal.text = if (totalsByCurrency.isEmpty()) {
            MoneyFormatter.format(0.0, store.salaryCurrency)
        } else {
            totalsByCurrency.joinToString(" • ")
        }

        b.billsListContainer.removeAllViews()
        b.tvBillsEmpty.isVisible = bills.isEmpty()
        val inflater = LayoutInflater.from(ctx)

        bills.forEach { bill ->
            val item = ItemBillBinding.inflate(inflater, b.billsListContainer, false)
            item.tvBillName.text = bill.name
            item.tvBillAmount.text = MoneyFormatter.format(bill.amount, bill.currency)
            item.cbBillPaid.isChecked = bill.paidThisMonth
            item.tvBillStatus.text = if (bill.paidThisMonth) getString(R.string.bill_paid_badge) else bill.currency.code
            item.cbBillPaid.setOnCheckedChangeListener { _, isChecked ->
                store.addOrUpdateBill(bill.copy(paidThisMonth = isChecked))
                refresh()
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
