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

        binding.viewPager.adapter = object : androidx.viewpager2.adapter.FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 5
            override fun createFragment(position: Int): Fragment = when (position) {
                TAB_DEBTS -> DebtsFragment()
                TAB_SAVINGS -> GoalsFragment()
                TAB_BILLS -> BillsFragment()
                TAB_SETTINGS -> SettingsFragment()
                else -> HomeFragment()
            }
        }
        binding.viewPager.offscreenPageLimit = 4
        binding.viewPager.registerOnPageChangeCallback(
            object : androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    val changed = activeTab != position
                    activeTab = position
                    updateNavColors(position, animate = changed)
                    refreshTab(position)
                }
            }
        )

        binding.tabDebts.setOnClickListener { switchTab(TAB_DEBTS) }
        binding.tabSavings.setOnClickListener { switchTab(TAB_SAVINGS) }
        binding.tabHome.setOnClickListener { switchTab(TAB_HOME) }
        binding.tabBills.setOnClickListener { switchTab(TAB_BILLS) }
        binding.tabSettings.setOnClickListener { switchTab(TAB_SETTINGS) }

        val initialTab = savedInstanceState?.getInt(KEY_TAB, TAB_HOME) ?: TAB_HOME
        activeTab = initialTab
        binding.viewPager.setCurrentItem(initialTab, false)
        updateNavColors(initialTab, animate = false)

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
        if (binding.viewPager.currentItem != tab) {
            binding.viewPager.setCurrentItem(tab, false)
        } else {
            updateNavColors(tab, animate = true)
            refreshTab(tab)
        }
    }

    private fun refreshTab(tab: Int) {
        val frag = supportFragmentManager.findFragmentByTag("f$tab") ?: return
        when (frag) {
            is HomeFragment -> frag.refresh()
            is GoalsFragment -> frag.refresh()
            is BillsFragment -> frag.refresh()
            is DebtsFragment -> frag.refresh()
            is SettingsFragment -> frag.refresh()
        }
    }

    private fun refreshCurrent() {
        refreshTab(activeTab)
    }

    private fun updateNavColors(tab: Int, animate: Boolean = false) {
        val activeColor = ContextCompat.getColor(this, R.color.primary)
        val inactiveColor = ContextCompat.getColor(this, R.color.text_secondary)

        fun apply(pill: android.view.View, ic: ImageView, selected: Boolean) {
            val c = if (selected) activeColor else inactiveColor
            ic.setColorFilter(c)
            if (selected) {
                pill.setBackgroundResource(R.drawable.bg_nav_active_pill)
            } else {
                pill.background = null
            }
            if (animate) {
                ic.animate().cancel()
                if (selected) {
                    ic.scaleX = 0.85f
                    ic.scaleY = 0.85f
                    pill.scaleX = 0.88f
                    pill.scaleY = 0.88f
                    ic.animate()
                        .scaleX(1.1f)
                        .scaleY(1.1f)
                        .setDuration(140)
                        .withEndAction {
                            ic.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                        }
                        .start()
                    pill.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                } else {
                    ic.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                    pill.animate().scaleX(1f).scaleY(1f).setDuration(120).start()
                }
            }
        }

        apply(binding.pillTabDebts, binding.icTabDebts, tab == TAB_DEBTS)
        apply(binding.pillTabSavings, binding.icTabSavings, tab == TAB_SAVINGS)
        apply(binding.pillTabHome, binding.icTabHome, tab == TAB_HOME)
        apply(binding.pillTabBills, binding.icTabBills, tab == TAB_BILLS)
        apply(binding.pillTabSettings, binding.icTabSettings, tab == TAB_SETTINGS)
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
