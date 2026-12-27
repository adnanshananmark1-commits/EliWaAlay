package com.eliwaalay.app.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.fragment.app.Fragment
import com.eliwaalay.app.EliWaAlayApp
import com.eliwaalay.app.R
import com.eliwaalay.app.data.DataStore
import com.eliwaalay.app.data.MoneyFormatter
import com.eliwaalay.app.data.PayCycle
import com.eliwaalay.app.databinding.FragmentSettingsBinding
import com.eliwaalay.app.reminders.ExpenseReminderScheduler
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var store: DataStore
    private var suppress = false

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            store.reminderEnabled = true
            ExpenseReminderScheduler.schedule(requireContext())
        } else {
            store.reminderEnabled = false
            suppress = true
            binding.switchDailyReminder.isChecked = false
            suppress = false
            Toast.makeText(requireContext(), R.string.notification_permission_needed, Toast.LENGTH_SHORT).show()
        }
    }

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(store.exportBackupJson().toByteArray(Charsets.UTF_8))
            }
            Toast.makeText(requireContext(), R.string.backup_export_ok, Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(requireContext(), R.string.backup_fail, Toast.LENGTH_SHORT).show()
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        runCatching {
            val content = requireContext().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: ""
            if (store.importBackupJson(content)) {
                Toast.makeText(requireContext(), R.string.backup_import_ok, Toast.LENGTH_SHORT).show()
                refresh()
            } else {
                Toast.makeText(requireContext(), R.string.backup_fail, Toast.LENGTH_SHORT).show()
            }
        }.onFailure {
            Toast.makeText(requireContext(), R.string.backup_fail, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        store = DataStore(requireContext())

        binding.btnEditBudget.setOnClickListener {
            Dialogs.showSetupWizard(requireContext(), salaryOnly = true) { refresh() }
        }
        binding.cardRankProfile.setOnClickListener {
            RankDialogs.showAllRanks(requireContext())
        }
        binding.btnEditRates.setOnClickListener {
            Dialogs.showExchangeRates(requireContext()) { refresh() }
        }

        binding.switchDailyReminder.setOnCheckedChangeListener { _, isChecked ->
            if (suppress) return@setOnCheckedChangeListener
            if (isChecked) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                ) {
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    return@setOnCheckedChangeListener
                }
                store.reminderEnabled = true
                ExpenseReminderScheduler.schedule(requireContext())
            } else {
                store.reminderEnabled = false
                ExpenseReminderScheduler.cancel(requireContext())
            }
        }

        binding.rowReminderTime.setOnClickListener {
            TimePickerDialog(
                requireContext(),
                { _, h, m ->
                    store.reminderHour = h
                    store.reminderMinute = m
                    updateTimeLabel()
                    if (store.reminderEnabled) ExpenseReminderScheduler.schedule(requireContext())
                },
                store.reminderHour,
                store.reminderMinute,
                true
            ).show()
        }

        binding.btnTestReminder.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return@setOnClickListener
            }
            ExpenseReminderScheduler.showNotification(requireContext())
            Toast.makeText(requireContext(), R.string.reminder_test_sent, Toast.LENGTH_SHORT).show()
        }

        suppress = true
        binding.toggleTheme.check(
            when (store.themeMode) {
                DataStore.THEME_LIGHT -> R.id.btnThemeLight
                DataStore.THEME_DARK -> R.id.btnThemeDark
                else -> R.id.btnThemeSystem
            }
        )
        val lang = AppCompatDelegate.getApplicationLocales().get(0)?.language ?: Locale.getDefault().language
        binding.toggleLang.check(if (lang.startsWith("ar")) R.id.btnLangAr else R.id.btnLangEn)
        suppress = false

        binding.toggleTheme.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppress) return@addOnButtonCheckedListener
            val mode = when (checkedId) {
                R.id.btnThemeLight -> DataStore.THEME_LIGHT
                R.id.btnThemeDark -> DataStore.THEME_DARK
                else -> DataStore.THEME_SYSTEM
            }
            store.themeMode = mode
            EliWaAlayApp.applyTheme(mode)
        }

        binding.toggleLang.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked || suppress) return@addOnButtonCheckedListener
            val tag = if (checkedId == R.id.btnLangAr) "ar" else "en"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }

        binding.btnBackupExport.setOnClickListener {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
            exportLauncher.launch("Dinar_Backup_$stamp.json")
        }
        binding.btnBackupImport.setOnClickListener {
            importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
        }

        binding.btnShareLink.setOnClickListener { showShareOptionsDialog() }

        binding.btnInstagram.setOnClickListener {
            runCatching {
                val intent = android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    Uri.parse("https://www.instagram.com/adnan_shanan.b?lqvp=Z294NDF3cm41NjFl")
                )
                startActivity(intent)
            }
        }

        binding.btnWhatsApp.setOnClickListener {
            val uri = Uri.parse("https://wa.me/96178937500")
            for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
                val direct = android.content.Intent(android.content.Intent.ACTION_VIEW, uri).apply {
                    setPackage(pkg)
                }
                if (runCatching { startActivity(direct) }.isSuccess) return@setOnClickListener
            }
            runCatching {
                startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri))
            }
        }

        refresh()
    }

    fun refresh() {
        val b = _binding ?: return
        val cycleStr = getString(if (store.payCycle == PayCycle.WEEKLY) R.string.cycle_weekly else R.string.cycle_monthly)
        b.tvSalarySummary.text = "${MoneyFormatter.format(store.salaryAmount, store.salaryCurrency)} • $cycleStr"
        b.tvRatesSummary.text = "${store.unifiedCurrency.code}  •  1€ = ${store.rateEurToUsd}$  •  1$ = ${store.rateUsdToLbp.toLong()} ل.ل  •  1$ = ${store.rateUsdToSyp.toLong()} ل.س"

        val ctx = requireContext()
        val (rank, monthlyUsd) = com.eliwaalay.app.data.RankSystem.getCurrentRank(store)
        val isAr = RankDialogs.isArabic(ctx)
        val isDark = RankDialogs.isDarkMode(ctx)
        b.ivSettingsRankBadge.setImageResource(rank.badgeRes)
        b.tvSettingsRankTitle.text = "${rank.emoji} ${rank.title(isAr)}"
        b.tvSettingsRankDesc.text = "«${rank.desc(isAr)}»"
        b.tvSettingsRankMeta.text = "${rank.category(isAr)} • ${MoneyFormatter.formatWhole(monthlyUsd, com.eliwaalay.app.data.Currency.USD)} / ${getString(R.string.ranks_per_month)}"
        b.tvSettingsRankMeta.setTextColor(if (isDark) 0xFFD4D4E0.toInt() else rank.accentHex)

        if (store.salaryAmount > 0.0) {
            val prev = store.lastRankLevel
            if (prev in 1 until rank.level) {
                store.lastRankLevel = rank.level
                RankDialogs.showRankUpCelebration(ctx, rank)
            } else if (prev != rank.level) {
                store.lastRankLevel = rank.level
            }
        }

        suppress = true
        b.switchDailyReminder.isChecked = store.reminderEnabled
        suppress = false
        updateTimeLabel()
    }

    private fun updateTimeLabel() {
        _binding?.tvReminderTime?.text = String.format(Locale.US, "%02d:%02d", store.reminderHour, store.reminderMinute)
    }

    private fun showShareOptionsDialog() {
        val ctx = requireContext()
        val msg = getString(R.string.share_link_message, SHARE_DOWNLOAD_URL)
        val sheet = com.google.android.material.bottomsheet.BottomSheetDialog(ctx)
        val view = layoutInflater.inflate(R.layout.dialog_share_sheet, null)
        sheet.setContentView(view)
        // Transparent outer frame so rounded top corners of bg_bottom_sheet show cleanly
        (view.parent as? android.view.View)?.setBackgroundColor(android.graphics.Color.TRANSPARENT)

        view.findViewById<android.view.View>(R.id.btnSheetWhatsApp).setOnClickListener {
            sheet.dismiss()
            shareToPackage(msg, listOf("com.whatsapp", "com.whatsapp.w4b"))
        }
        view.findViewById<android.view.View>(R.id.btnSheetTelegram).setOnClickListener {
            sheet.dismiss()
            shareToPackage(msg, listOf("org.telegram.messenger", "org.thunderdog.challegram"))
        }
        view.findViewById<android.view.View>(R.id.btnSheetSms).setOnClickListener {
            sheet.dismiss()
            shareToSms(msg)
        }
        view.findViewById<android.view.View>(R.id.btnSheetCopy).setOnClickListener {
            sheet.dismiss()
            copyShareText(msg)
        }
        sheet.show()
    }

    private fun shareToPackage(msg: String, packages: List<String>) {
        val ctx = requireContext()
        for (pkg in packages) {
            val direct = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_TEXT, msg)
                setPackage(pkg)
            }
            val started = runCatching { startActivity(direct) }.isSuccess
            if (started) return
        }
        val fallback = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, msg)
        }
        runCatching {
            startActivity(android.content.Intent.createChooser(fallback, getString(R.string.section_share)))
        }.onFailure {
            Toast.makeText(ctx, R.string.share_fail, Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareToSms(msg: String) {
        val smsIntent = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:")
            putExtra("sms_body", msg)
        }
        runCatching {
            startActivity(smsIntent)
        }.onFailure {
            shareToPackage(msg, emptyList())
        }
    }

    private fun copyShareText(msg: String) {
        val ctx = requireContext()
        val clipboard = ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Dinar", msg))
        Toast.makeText(ctx, R.string.share_copied, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val SHARE_DOWNLOAD_URL =
            "https://github.com/adnanshananmark1-commits/EliWaAlay/raw/main/Dinar-v2.4.0.apk"
    }
}
