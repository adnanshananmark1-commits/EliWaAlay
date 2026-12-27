package com.eliwaalay.app

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.fragment.app.Fragment
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.databinding.ActivityMainBinding
import com.eliwaalay.app.reminders.ExpenseReminderScheduler
import com.eliwaalay.app.ui.BillsFragment
import com.eliwaalay.app.ui.DebtsFragment
import com.eliwaalay.app.ui.Dialogs
import com.eliwaalay.app.ui.GoalsFragment
import com.eliwaalay.app.ui.HomeFragment
import com.eliwaalay.app.ui.SettingsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var store: DataStore
    private var activeTab = TAB_HOME

    private val notifPermLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ExpenseReminderScheduler.schedule(this)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        store = DataStore(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(sys.left, sys.top, sys.right, sys.bottom)
            insets
        }

        binding.tabDebts.setOnClickListener { switchTab(TAB_DEBTS) }
        binding.tabSavings.setOnClickListener { switchTab(TAB_SAVINGS) }
        binding.tabHome.setOnClickListener { switchTab(TAB_HOME) }
        binding.tabBills.setOnClickListener { switchTab(TAB_BILLS) }
        binding.tabSettings.setOnClickListener { switchTab(TAB_SETTINGS) }

        if (savedInstanceState == null) {
            switchTab(TAB_HOME)
        } else {
            activeTab = savedInstanceState.getInt(KEY_TAB, TAB_HOME)
            updateNavColors(activeTab)
        }

        if (!store.languageChosen) {
            binding.root.post {
                if (!isFinishing && !isDestroyed) {
                    Dialogs.showLanguagePicker(this) { langTag ->
                        store.languageChosen = true
                        store.pendingSetupWizard = true
                        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                            androidx.core.os.LocaleListCompat.forLanguageTags(langTag)
                        )
                    }
                }
            }
        } else if (store.pendingSetupWizard || !store.setupCompleted) {
            store.pendingSetupWizard = false
            binding.root.post {
                if (!isFinishing && !isDestroyed) {
                    Dialogs.showSetupWizard(this) {
                        refreshCurrent()
                        ensureNotificationPermissionIfNeeded()
                    }
                }
            }
        } else {
            ensureNotificationPermissionIfNeeded()
        }

        handleReminderIntent(intent)
    }

    private fun ensureNotificationPermissionIfNeeded() {
        if (!store.reminderEnabled) return
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            } else {
                ExpenseReminderScheduler.schedule(this)
            }
        } else {
            ExpenseReminderScheduler.schedule(this)
        }
    }

    override fun onResume() {
        super.onResume()
        com.eliwaalay.app.data.ExchangeRateFetcher.refreshIfDue(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleReminderIntent(intent)
    }

    private fun handleReminderIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ExpenseReminderScheduler.EXTRA_OPEN_ADD_EXPENSE, false) == true) {
            intent.removeExtra(ExpenseReminderScheduler.EXTRA_OPEN_ADD_EXPENSE)
            switchTab(TAB_HOME)
            binding.root.post {
                if (!isFinishing && !isDestroyed) {
                    Dialogs.showAddExpense(this) { refreshCurrent() }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_TAB, activeTab)
    }

    private fun switchTab(tab: Int) {
        activeTab = tab
        updateNavColors(tab, animate = true)
        val frag: Fragment = when (tab) {
            TAB_DEBTS -> DebtsFragment()
            TAB_SAVINGS -> GoalsFragment()
            TAB_BILLS -> BillsFragment()
            TAB_SETTINGS -> SettingsFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragmentContainer, frag)
            .commit()
    }

    private fun refreshCurrent() {
        val current = supportFragmentManager.findFragmentById(R.id.fragmentContainer)
        if (current is HomeFragment) current.refresh()
        if (current is GoalsFragment) current.refresh()
        if (current is BillsFragment) current.refresh()
        if (current is DebtsFragment) current.refresh()
        if (current is SettingsFragment) current.refresh()
    }

    private fun updateNavColors(tab: Int, animate: Boolean = false) {
        val activeColor = ContextCompat.getColor(this, R.color.primary)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

        fun apply(ic: ImageView, tv: TextView, selected: Boolean) {
            val c = if (selected) activeColor else inactiveColor
            ic.setColorFilter(c)
            tv.setTextColor(c)
            if (animate) {
                ic.animate().cancel()
                if (selected) {
                    ic.scaleX = 0.85f
                    ic.scaleY = 0.85f
                    ic.translationY = 4f
                    ic.animate()
                        .scaleX(1.12f)
                        .scaleY(1.12f)
                        .translationY(-2f)
                        .setDuration(140)
                        .withEndAction {
                            ic.animate()
                                .scaleX(1f)
                                .scaleY(1f)
                                .translationY(0f)
                                .setDuration(120)
                                .start()
                        }
                        .start()
                } else {
                    ic.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .translationY(0f)
                        .setDuration(120)
                        .start()
                }
            }
        }

        apply(binding.icTabDebts, binding.tvTabDebts, tab == TAB_DEBTS)
        apply(binding.icTabSavings, binding.tvTabSavings, tab == TAB_SAVINGS)
        apply(binding.icTabHome, binding.tvTabHome, tab == TAB_HOME)
        apply(binding.icTabBills, binding.tvTabBills, tab == TAB_BILLS)
        apply(binding.icTabSettings, binding.tvTabSettings, tab == TAB_SETTINGS)
    }

    companion object {
        private const val TAB_DEBTS = 0
        private const val TAB_SAVINGS = 1
        private const val TAB_HOME = 2
        private const val TAB_BILLS = 3
        private const val TAB_SETTINGS = 4
        private const val KEY_TAB = "active_tab"
    }
}
