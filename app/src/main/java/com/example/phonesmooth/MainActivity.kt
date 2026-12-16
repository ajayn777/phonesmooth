package com.example.phonesmooth

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.os.Process
import android.provider.Settings
import android.text.format.Formatter
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private val unusedDays = 30

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btnStorage).setOnClickListener {
            // Android ka apna cleaner / storage page
            openSafely(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS))
        }
        findViewById<Button>(R.id.btnApps).setOnClickListener {
            openSafely(Intent(Settings.ACTION_MANAGE_ALL_APPLICATIONS_SETTINGS))
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            openSafely(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        findViewById<Button>(R.id.btnDev).setOnClickListener {
            // Running services (Developer options ke andar). Na khule to Settings khulegi.
            val i = Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            if (i.resolveActivity(packageManager) != null) openSafely(i)
            else openSafely(Intent(Settings.ACTION_SETTINGS))
        }
        findViewById<Button>(R.id.btnPermission).setOnClickListener {
            openSafely(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshHealth()
        refreshUnusedApps()
    }

    private fun openSafely(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }

    // ---------- Storage + RAM ----------
    private fun refreshHealth() {
        // Storage
        val stat = Environment.getDataDirectory()
        val sf = android.os.StatFs(stat.path)
        val total = sf.totalBytes
        val free = sf.availableBytes
        val usedPct = (((total - free) * 100) / total).toInt()
        findViewById<ProgressBar>(R.id.pbStorage).progress = usedPct
        findViewById<TextView>(R.id.tvStorage).text =
            "${fmt(total - free)} istemal / ${fmt(total)} kul  (${fmt(free)} khali)"

        // RAM
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val ramUsedPct = (((mi.totalMem - mi.availMem) * 100) / mi.totalMem).toInt()
        findViewById<ProgressBar>(R.id.pbRam).progress = ramUsedPct
        findViewById<TextView>(R.id.tvRam).text =
            "${fmt(mi.totalMem - mi.availMem)} istemal / ${fmt(mi.totalMem)} kul  (${fmt(mi.availMem)} khali)"

        // Simple verdict
        val freePct = 100 - usedPct
        val tv = findViewById<TextView>(R.id.tvVerdict)
        when {
            freePct < 10 -> tv.text = "Storage bahut bhara hai - phone slow hoga. Neeche se saaf karein."
            freePct < 20 -> tv.text = "Storage thoda kam hai. Kuch apps/files hatayein."
            ramUsedPct > 85 -> tv.text = "RAM zyada bhari hai. Ek baar restart karke dekhein."
            else -> tv.text = "Aapka phone theek hai."
        }
    }

    private fun fmt(bytes: Long): String = Formatter.formatShortFileSize(this, bytes)

    // ---------- Unused apps ----------
    private fun hasUsageAccess(): Boolean {
        val ops = getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    private fun refreshUnusedApps() {
        val info = findViewById<TextView>(R.id.tvUnusedInfo)
        val btn = findViewById<Button>(R.id.btnPermission)
        val list = findViewById<LinearLayout>(R.id.unusedList)
        list.removeAllViews()

        if (!hasUsageAccess()) {
            info.text = "Yeh dekhne ke liye ki kaun si app $unusedDays din se use nahi hui, " +
                "ek baar 'Phone Smooth' ko Usage access dein. Aapka data phone se bahar nahi jaata."
            btn.visibility = View.VISIBLE
            return
        }
        btn.visibility = View.GONE

        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val since = now - 90L * 24 * 60 * 60 * 1000
        val lastUsed = HashMap<String, Long>()
        usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, since, now)?.forEach {
            val prev = lastUsed[it.packageName] ?: 0L
            if (it.lastTimeUsed > prev) lastUsed[it.packageName] = it.lastTimeUsed
        }

        val cutoff = now - unusedDays * 24L * 60 * 60 * 1000
        val pm = packageManager
        val apps = pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }   // sirf user ki apps
            .filter { it.packageName != packageName }
            .filter { (lastUsed[it.packageName] ?: 0L) < cutoff }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }

        if (apps.isEmpty()) {
            info.text = "Badhiya! Koi bhi app $unusedDays din se bekaar nahi padi."
            return
        }
        info.text = "${apps.size} apps $unusedDays din se use nahi hui. Tap karke hatayein:"

        apps.forEach { app ->
            val b = Button(this)
            b.text = pm.getApplicationLabel(app).toString() + "   (uninstall)"
            b.isAllCaps = false
            b.setOnClickListener {
                val i = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                try {
                    startActivity(i)
                } catch (e: Exception) {
                    Toast.makeText(this, "Yeh app yahan se nahi hat sakti", Toast.LENGTH_SHORT).show()
                }
            }
            list.addView(b)
        }
    }
}
