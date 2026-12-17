package com.example.phonesmooth

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.progressindicator.LinearProgressIndicator

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        bindTile(R.id.tileLarge) { openFiles(FileListActivity.MODE_LARGE) }
        bindTile(R.id.tileDup) { openFiles(FileListActivity.MODE_DUP) }
        bindTile(R.id.tileWa) { openFiles(FileListActivity.MODE_WA) }
        bindTile(R.id.tileAppStorage) { openApps(AppListActivity.MODE_STORAGE) }
        bindTile(R.id.tileUnused) { openApps(AppListActivity.MODE_UNUSED) }
        bindTile(R.id.tileBattery) { startActivity(Intent(this, BatteryActivity::class.java)) }
        bindTile(R.id.tileBackground) { startActivity(Intent(this, BackgroundActivity::class.java)) }
        bindTile(R.id.btnSettings) { startActivity(Intent(this, SettingsActivity::class.java)) }

        val isHindi = resources.configuration.locales[0].language == "hi"
        val btnLang = findViewById<TextView>(R.id.btnLang)
        btnLang.text = if (isHindi) "EN" else "हि"
        btnLang.setOnClickListener {
            val tag = if (isHindi) "en" else "hi"
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStats()
        refreshScore()
    }

    private fun bindTile(id: Int, action: () -> Unit) {
        findViewById<View>(id).setOnClickListener { action() }
    }

    private fun openFiles(mode: String) {
        startActivity(
            Intent(this, FileListActivity::class.java).putExtra(FileListActivity.EXTRA_MODE, mode)
        )
    }

    private fun openApps(mode: String) {
        startActivity(
            Intent(this, AppListActivity::class.java).putExtra(AppListActivity.EXTRA_MODE, mode)
        )
    }

    private fun refreshStats() {
        val st = Utils.storage()
        findViewById<LinearProgressIndicator>(R.id.pbStorage).setProgressCompat(st.usedPct, true)
        findViewById<TextView>(R.id.tvStorage).text = getString(
            R.string.storage_detail,
            Utils.fmt(this, st.used), Utils.fmt(this, st.total), Utils.fmt(this, st.free)
        )

        val ram = Utils.ram(this)
        findViewById<LinearProgressIndicator>(R.id.pbRam).setProgressCompat(ram.usedPct, true)
        findViewById<TextView>(R.id.tvRam).text = getString(
            R.string.ram_detail,
            Utils.fmt(this, ram.used), Utils.fmt(this, ram.total), Utils.fmt(this, ram.avail)
        )

        val bat = Utils.battery(this)
        findViewById<LinearProgressIndicator>(R.id.pbBattery).setProgressCompat(bat.level, true)
        findViewById<TextView>(R.id.tvBattery).text =
            getString(R.string.battery_detail, bat.level, BatteryActivity.statusText(this, bat.status))

        findViewById<TextView>(R.id.tvFreed).text =
            getString(R.string.freed_total, Utils.fmt(this, History.totalFreed(this)))
    }

    private fun refreshScore() {
        // Quick score first (without unused apps), then the full one in the background.
        showScore(Utils.healthScore(this, null), null)
        Thread {
            val unused = Utils.unusedApps(this, 30)?.size
            val score = Utils.healthScore(this, unused)
            Prefs.setLastUnused(this, unused ?: -1)
            HealthWidget.updateAll(this)
            runOnUiThread {
                if (!isFinishing && !isDestroyed) showScore(score, unused)
            }
        }.start()
    }

    private fun showScore(score: Int, unused: Int?) {
        val color = when {
            score >= 80 -> Color.parseColor("#2E9E6B")
            score >= 60 -> Color.parseColor("#E0A100")
            else -> Color.parseColor("#D64545")
        }
        val ring = findViewById<CircularProgressIndicator>(R.id.ringScore)
        ring.setIndicatorColor(color)
        ring.setProgressCompat(score, true)
        findViewById<TextView>(R.id.tvScore).text = score.toString()

        findViewById<TextView>(R.id.tvVerdict).text = getString(
            when {
                score >= 80 -> R.string.verdict_good
                score >= 60 -> R.string.verdict_ok
                else -> R.string.verdict_bad
            }
        )

        val st = Utils.storage()
        val ram = Utils.ram(this)
        findViewById<TextView>(R.id.tvTip).text = when {
            st.freePct < 20 -> getString(R.string.tip_storage)
            unused != null && unused > 5 -> getString(R.string.tip_unused, unused)
            ram.usedPct > 88 -> getString(R.string.tip_ram)
            else -> getString(R.string.tip_none)
        }
    }
}
