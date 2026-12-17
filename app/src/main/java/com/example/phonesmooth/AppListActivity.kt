package com.example.phonesmooth

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class AppListActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_MODE = "mode"
        const val MODE_STORAGE = "storage"
        const val MODE_UNUSED = "unused"
        const val MODE_RECENT = "recent"
    }

    private lateinit var mode: String
    private val rows = mutableListOf<AppRow>()
    private lateinit var adapter: AppAdapter
    private lateinit var panelPerm: View
    private lateinit var panelProgress: View
    private lateinit var tvEmpty: TextView
    private lateinit var list: RecyclerView
    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_app_list)
        mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_STORAGE

        findViewById<View>(R.id.headerBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.headerTitle).text = getString(
            when (mode) {
                MODE_UNUSED -> R.string.title_unused
                MODE_RECENT -> R.string.title_recent
                else -> R.string.title_appstorage
            }
        )
        findViewById<TextView>(R.id.tvDesc).text = getString(
            when (mode) {
                MODE_UNUSED -> R.string.desc_unused
                MODE_RECENT -> R.string.desc_recent
                else -> R.string.desc_appstorage
            }
        )

        panelPerm = findViewById(R.id.panelPerm)
        panelProgress = findViewById(R.id.panelProgress)
        tvEmpty = findViewById(R.id.tvEmpty)
        list = findViewById(R.id.list)

        adapter = AppAdapter(rows) { onAppTap(it) }
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        findViewById<Button>(R.id.btnGrant).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!Utils.hasUsageAccess(this)) {
            panelPerm.visibility = View.VISIBLE
            panelProgress.visibility = View.GONE
            list.visibility = View.GONE
            tvEmpty.visibility = View.GONE
        } else {
            panelPerm.visibility = View.GONE
            if (!loading) load()
        }
    }

    private fun onAppTap(r: AppRow) {
        try {
            if (mode == MODE_UNUSED) {
                startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${r.pkg}")))
            } else {
                startActivity(
                    Intent(
                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:${r.pkg}")
                    )
                )
            }
        } catch (e: Exception) {
            Toast.makeText(this, R.string.cant_uninstall, Toast.LENGTH_SHORT).show()
        }
    }

    private fun load() {
        loading = true
        panelProgress.visibility = View.VISIBLE
        list.visibility = View.GONE
        tvEmpty.visibility = View.GONE

        Thread {
            val built = when (mode) {
                MODE_UNUSED -> buildUnused()
                MODE_RECENT -> buildRecent()
                else -> buildStorage()
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                loading = false
                rows.clear()
                rows.addAll(built)
                adapter.notifyDataSetChanged()
                panelProgress.visibility = View.GONE
                if (rows.isEmpty()) {
                    tvEmpty.text = getString(
                        when (mode) {
                            MODE_UNUSED -> R.string.no_unused
                            MODE_RECENT -> R.string.no_recent
                            else -> R.string.nothing_found
                        }
                    )
                    tvEmpty.visibility = View.VISIBLE
                    list.visibility = View.GONE
                } else {
                    tvEmpty.visibility = View.GONE
                    list.visibility = View.VISIBLE
                }
            }
        }.start()
    }

    private fun buildUnused(): List<AppRow> {
        val pm = packageManager
        val now = System.currentTimeMillis()
        val out = ArrayList<AppRow>()
        for (u in Utils.unusedApps(this, 30) ?: emptyList()) {
            val sub = if (u.lastUsed <= 0L) {
                getString(R.string.app_sub_unused_never)
            } else {
                val days = ((now - u.lastUsed) / (24L * 60 * 60 * 1000)).toInt()
                getString(R.string.app_sub_unused_days, days)
            }
            out.add(
                AppRow(
                    pm.getApplicationLabel(u.info).toString(),
                    sub,
                    u.info.packageName,
                    pm.getApplicationIcon(u.info)
                )
            )
        }
        return out
    }

    private fun buildRecent(): List<AppRow> {
        val pm = packageManager
        val now = System.currentTimeMillis()
        val out = ArrayList<AppRow>()
        for (u in Utils.recentApps(this, 6) ?: emptyList()) {
            val mins = ((now - u.lastUsed) / (60L * 1000)).toInt().coerceAtLeast(0)
            val sub = if (mins < 60) {
                getString(R.string.app_sub_recent_min, mins)
            } else {
                getString(R.string.app_sub_recent_hr, mins / 60)
            }
            out.add(
                AppRow(
                    pm.getApplicationLabel(u.info).toString(),
                    sub,
                    u.info.packageName,
                    pm.getApplicationIcon(u.info)
                )
            )
        }
        return out
    }

    private fun buildStorage(): List<AppRow> {
        val pm = packageManager
        val ssm = getSystemService(Context.STORAGE_STATS_SERVICE) as StorageStatsManager
        val tmp = ArrayList<Pair<Long, AppRow>>()
        for (ai in pm.getInstalledApplications(0)) {
            val isUserApp = (ai.flags and ApplicationInfo.FLAG_SYSTEM) == 0 ||
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (!isUserApp || ai.packageName == packageName) continue
            try {
                val s = ssm.queryStatsForPackage(
                    StorageManager.UUID_DEFAULT, ai.packageName, Process.myUserHandle()
                )
                val total = s.appBytes + s.dataBytes + s.cacheBytes
                val row = AppRow(
                    pm.getApplicationLabel(ai).toString(),
                    getString(
                        R.string.app_sub_storage,
                        Utils.fmt(this, total), Utils.fmt(this, s.cacheBytes)
                    ),
                    ai.packageName,
                    pm.getApplicationIcon(ai)
                )
                tmp.add(Pair(total, row))
            } catch (e: Exception) {
                // skip apps whose size cannot be read
            }
        }
        return tmp.sortedByDescending { it.first }.take(100).map { it.second }
    }
}
