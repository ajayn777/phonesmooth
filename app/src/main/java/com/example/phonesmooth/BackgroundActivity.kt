package com.example.phonesmooth

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BackgroundActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_background)
        findViewById<View>(R.id.headerBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.headerTitle).text = getString(R.string.title_bg)

        findViewById<View>(R.id.btnRecent).setOnClickListener {
            startActivity(
                Intent(this, AppListActivity::class.java)
                    .putExtra(AppListActivity.EXTRA_MODE, AppListActivity.MODE_RECENT)
            )
        }
        findViewById<View>(R.id.btnBattery).setOnClickListener {
            open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        findViewById<View>(R.id.btnServices).setOnClickListener {
            open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }
        findViewById<View>(R.id.btnData).setOnClickListener {
            open(Intent(Settings.ACTION_DATA_USAGE_SETTINGS))
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(intent)
        } catch (e: Exception) {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
