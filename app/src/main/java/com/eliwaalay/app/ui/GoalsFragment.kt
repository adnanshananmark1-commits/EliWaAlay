package com.eliwaalay.app.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.eliwaalay.app.R
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.databinding.FragmentGoalsBinding
import com.eliwaalay.app.databinding.ItemGoalBinding

class GoalsFragment : Fragment() {

    private var _binding: FragmentGoalsBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentGoalsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = DataStore(requireContext())
        binding.btnAddGoal.setOnClickListener {
            Dialogs.showAddGoal(requireContext()) { refresh() }
        }
        refresh()
    }

    fun refresh() {
        val b = _binding ?: return
        val ctx = requireContext()
        val goals = store.getGoals()
        val uni = store.calculateUnifiedTotals()

        b.tvGoalsTotalSaved.text = MoneyFormatter.format(uni.totalGoalSavings, uni.displayCurrency)
        b.goalsListContainer.removeAllViews()
        b.tvGoalsEmpty.isVisible = goals.isEmpty()

        val inflater = LayoutInflater.from(ctx)
        goals.forEach { goal ->
            val gItem = ItemGoalBinding.inflate(inflater, b.goalsListContainer, false)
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
            b.goalsListContainer.addView(gItem.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
