package com.rafiq.app.ui.settings

import android.Manifest
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.rafiq.app.Notifications
import com.rafiq.app.R
import com.rafiq.app.data.Backup
import com.rafiq.app.data.Bg
import com.rafiq.app.data.Prefs
import com.rafiq.app.data.Repo
import com.rafiq.app.databinding.FragmentSettingsBinding
import com.rafiq.app.reminders.Reminders
import com.rafiq.app.ui.BaseActivity
import com.rafiq.app.ui.Dialogs
import com.rafiq.app.util.Dates

class SettingsFragment : Fragment() {

    private var binding: FragmentSettingsBinding? = null

    private val createBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@registerForActivityResult
        exportTo(uri)
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        importFrom(uri)
    }

    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) toast("الإشعارات مرفوضة من إعدادات النظام. التذكير مش هيظهر.")
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val b = FragmentSettingsBinding.inflate(inflater, container, false)
        binding = b
        bindAppearance(b)
        bindReminders(b)
        b.btnExport.setOnClickListener {
            createBackup.launch("rafiq-backup-${System.currentTimeMillis()}.json")
        }
        b.btnRestore.setOnClickListener {
            Dialogs.confirm(
                requireContext(),
                "استعادة نسخة",
                "الاستعادة هتستبدل كل بياناتك الحالية باللي في الملف. متأكد؟",
                "اختار الملف"
            ) { openBackup.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }
        b.btnReset.setOnClickListener { confirmReset() }
        b.version.text = "رفيق 1.0.0 · يشتغل أوفلاين بالكامل، مفيش حساب ولا سيرفر."
        return b.root
    }

    override fun onResume() {
        super.onResume()
        binding?.let {
            bindAppearanceValues(it)
            bindReminderValues(it)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    // ---------------------------------------------------------------- appearance

    private fun bindAppearance(b: FragmentSettingsBinding) {
        b.themeGroup.setOnCheckedChangeListener { _, checkedId ->
            val mode = when (checkedId) {
                R.id.themeLight -> Prefs.THEME_LIGHT
                R.id.themeDark -> Prefs.THEME_DARK
                else -> Prefs.THEME_SYSTEM
            }
            if (mode == Repo.prefs.themeMode) return@setOnCheckedChangeListener
            Repo.prefs.themeMode = mode
            (requireActivity().application as com.rafiq.app.RafiqApp).applyNightMode()
            requireActivity().recreate()
        }

        val colors = BaseActivity.COLOR_OVERLAYS
        for (index in colors.indices) {
            val chip = Chip(requireContext()).apply {
                text = BaseActivity.COLOR_NAMES[index]
                isCheckable = true
                isCheckedIconVisible = true
                setOnClickListener {
                    Repo.prefs.colorIndex = index
                    requireActivity().recreate()
                }
            }
            b.colorsContainer.addView(chip)
        }

        b.fontSlider.addOnChangeListener { _, value, fromUser ->
            if (!fromUser) return@addOnChangeListener
            Repo.prefs.fontScale = value
            b.fontValue.text = "${(value * 100).toInt()}%"
            requireActivity().recreate()
        }
    }

    private fun bindAppearanceValues(b: FragmentSettingsBinding) {
        b.themeGroup.check(
            when (Repo.prefs.themeMode) {
                Prefs.THEME_LIGHT -> R.id.themeLight
                Prefs.THEME_DARK -> R.id.themeDark
                else -> R.id.themeSystem
            }
        )
        for (i in 0 until b.colorsContainer.childCount) {
            (b.colorsContainer.getChildAt(i) as? Chip)?.isChecked = i == Repo.prefs.colorIndex
        }
        b.fontSlider.value = Repo.prefs.fontScale.coerceIn(0.85f, 1.35f)
        b.fontValue.text = "${(Repo.prefs.fontScale * 100).toInt()}%"
    }

    // ----------------------------------------------------------------- reminders

    private fun bindReminders(b: FragmentSettingsBinding) {
        b.remindersSwitch.setOnCheckedChangeListener { _, checked ->
            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Repo.prefs.remindersEnabled = checked
            Reminders.schedule(requireContext())
            b.timeRow.alpha = if (checked) 1f else 0.5f
        }

        b.timeRow.setOnClickListener {
            if (!Repo.prefs.remindersEnabled) {
                toast("شغّل التذكير الأول.")
                return@setOnClickListener
            }
            TimePickerDialog(
                requireContext(),
                { _, hour, minute ->
                    Repo.prefs.reminderHour = hour
                    Repo.prefs.reminderMinute = minute
                    b.timeValue.text = formatTime(hour, minute)
                    Reminders.schedule(requireContext())
                },
                Repo.prefs.reminderHour,
                Repo.prefs.reminderMinute,
                false
            ).show()
        }

        for (day in 0..6) {
            val chip = Chip(requireContext()).apply {
                text = Dates.dayName(day)
                isCheckable = true
                setOnCheckedChangeListener { _, _ ->
                    val mask = currentMask(b)
                    Repo.prefs.reminderDays = mask
                    Reminders.schedule(requireContext())
                }
            }
            b.daysContainer.addView(chip)
        }

        b.btnTestNotification.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                return@setOnClickListener
            }
            Notifications.show(
                requireContext(),
                getString(R.string.reminder_test_title),
                getString(R.string.reminder_test_body)
            )
        }
    }

    private fun currentMask(b: FragmentSettingsBinding): Int {
        var mask = 0
        for (i in 0 until b.daysContainer.childCount) {
            val chip = b.daysContainer.getChildAt(i) as? Chip ?: continue
            if (chip.isChecked) mask = mask or (1 shl i)
        }
        return mask
    }

    private fun bindReminderValues(b: FragmentSettingsBinding) {
        b.remindersSwitch.isChecked = Repo.prefs.remindersEnabled
        b.timeValue.text = formatTime(Repo.prefs.reminderHour, Repo.prefs.reminderMinute)
        b.timeRow.alpha = if (Repo.prefs.remindersEnabled) 1f else 0.5f
        val mask = Repo.prefs.reminderDays
        for (i in 0 until b.daysContainer.childCount) {
            (b.daysContainer.getChildAt(i) as? Chip)?.isChecked = (mask and (1 shl i)) != 0
        }
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val h = if (hour % 12 == 0) 12 else hour % 12
        val suffix = if (hour < 12) "ص" else "م"
        return "%d:%02d %s".format(h, minute, suffix)
    }

    // -------------------------------------------------------------------- backup

    private fun exportTo(uri: Uri) {
        Bg.async({
            val json = Backup.export(requireContext())
            requireContext().contentResolver.openOutputStream(uri)?.use { out ->
                out.write(json.toByteArray(Charsets.UTF_8))
            } ?: false
        }) { _ ->
            toast("تم تصدير النسخة. الملف محفوظ في المكان اللي اخترته.")
        }
    }

    private fun importFrom(uri: Uri) {
        Bg.async({
            val text = requireContext().contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            }.orEmpty()
            val result = Backup.import(requireContext(), text)
            result
        }) { result ->
            if (result.ok) {
                toast("تمت الاستعادة. ${result.counts["subjects"] ?: 0} مادة، ${result.counts["topics"] ?: 0} موضوع.")
                requireActivity().recreate()
            } else {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle("الاستعادة ما تمتش")
                    .setMessage(result.message)
                    .setPositiveButton("تمام", null)
                    .show()
            }
        }
    }

    private fun confirmReset() {
        Dialogs.confirm(
            requireContext(),
            "إعادة ضبط البيانات",
            "هتتشال كل المواد والخرايط والبطاقات والتقدم. الخطوة دي مش بترجع.",
            "امسح كل حاجة"
        ) {
            Dialogs.confirm(
                requireContext(),
                "تأكيد أخير",
                "متأكد؟ اعمل نسخة احتياطية الأول لو محتاجها.",
                "امسح"
            ) {
                Bg.async({
                    Repo.wipeAllData()
                }) {
                    Repo.prefs.lastSubjectId = -1
                    toast("تم مسح كل البيانات.")
                    requireActivity().recreate()
                }
            }
        }
    }

    private fun toast(text: String) {
        if (isAdded) Toast.makeText(requireContext(), text, Toast.LENGTH_LONG).show()
    }
}
