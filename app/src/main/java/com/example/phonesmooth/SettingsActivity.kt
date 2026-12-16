package com.example.phonesmooth

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.android.material.materialswitch.MaterialSwitch
import java.util.Date
import java.util.concurrent.TimeUnit

class SettingsActivity : AppCompatActivity() {

    private lateinit var swReminder: MaterialSwitch

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) enableReminder() else swReminder.isChecked = false
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        findViewById<View>(R.id.headerBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.headerTitle).text = getString(R.string.title_settings)

        // Language
        val rg = findViewById<RadioGroup>(R.id.rgLang)
        val isHindi = resources.configuration.locales[0].language == "hi"
        rg.check(if (isHindi) R.id.rbHi else R.id.rbEn)
        rg.setOnCheckedChangeListener { _, id ->
            val tag = if (id == R.id.rbHi) "hi" else "en"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }

        // Reminder
        swReminder = findViewById(R.id.swReminder)
        swReminder.isChecked = Prefs.reminderOn(this)
        swReminder.setOnCheckedChangeListener { _, on ->
            if (on) {
                val needsAsk = Build.VERSION.SDK_INT >= 33 &&
                    ContextCompat.checkSelfPermission(
                        this, Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                if (needsAsk) {
                    notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    enableReminder()
                }
            } else {
                disableReminder()
            }
        }

        // History
        findViewById<Button>(R.id.btnClearHistory).setOnClickListener {
            History.clear(this)
            renderHistory()
        }
        renderHistory()
    }

    private fun enableReminder() {
        Prefs.setReminder(this, true)
        val req = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS).build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "phonesmooth_reminder", ExistingPeriodicWorkPolicy.UPDATE, req
        )
    }

    private fun disableReminder() {
        Prefs.setReminder(this, false)
        WorkManager.getInstance(this).cancelUniqueWork("phonesmooth_reminder")
    }

    private fun renderHistory() {
        findViewById<TextView>(R.id.tvHistTotal).text =
            getString(R.string.hist_total, Utils.fmt(this, History.totalFreed(this)))

        val box = findViewById<android.widget.LinearLayout>(R.id.histList)
        box.removeAllViews()
        val items = History.entries(this).take(30)
        if (items.isEmpty()) {
            val tv = TextView(this)
            tv.text = getString(R.string.hist_empty)
            tv.setPadding(0, 8, 0, 8)
            box.addView(tv)
            return
        }
        val df = DateFormat.getMediumDateFormat(this)
        for (e in items) {
            val tv = TextView(this)
            tv.text = getString(
                R.string.hist_item,
                df.format(Date(e.time)), e.label, Utils.fmt(this, e.bytes)
            )
            tv.setPadding(0, 8, 0, 8)
            box.addView(tv)
        }
    }
}
