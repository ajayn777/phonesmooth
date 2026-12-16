package com.example.phonesmooth

import android.content.Context
import android.os.BatteryManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class BatteryActivity : AppCompatActivity() {

    companion object {
        fun statusText(ctx: Context, status: Int): String = ctx.getString(
            when (status) {
                BatteryManager.BATTERY_STATUS_CHARGING -> R.string.status_charging
                BatteryManager.BATTERY_STATUS_DISCHARGING -> R.string.status_discharging
                BatteryManager.BATTERY_STATUS_FULL -> R.string.status_full
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> R.string.status_notcharging
                else -> R.string.status_unknown
            }
        )

        fun healthText(ctx: Context, health: Int): String = ctx.getString(
            when (health) {
                BatteryManager.BATTERY_HEALTH_GOOD -> R.string.health_good
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> R.string.health_overheat
                BatteryManager.BATTERY_HEALTH_DEAD -> R.string.health_dead
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> R.string.health_overvoltage
                BatteryManager.BATTERY_HEALTH_COLD -> R.string.health_cold
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> R.string.health_failure
                else -> R.string.health_unknown
            }
        )

        fun sourceText(ctx: Context, plugged: Int): String = ctx.getString(
            when (plugged) {
                BatteryManager.BATTERY_PLUGGED_AC -> R.string.src_ac
                BatteryManager.BATTERY_PLUGGED_USB -> R.string.src_usb
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> R.string.src_wireless
                else -> R.string.src_none
            }
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_battery)
        findViewById<View>(R.id.headerBack).setOnClickListener { finish() }
        findViewById<TextView>(R.id.headerTitle).text = getString(R.string.title_battery)
    }

    override fun onResume() {
        super.onResume()
        val container = findViewById<LinearLayout>(R.id.container)
        container.removeAllViews()
        val b = Utils.battery(this)
        addRow(container, R.string.bat_level, getString(R.string.bat_level_value, b.level))
        addRow(container, R.string.bat_status, statusText(this, b.status))
        addRow(container, R.string.bat_source, sourceText(this, b.plugged))
        addRow(container, R.string.bat_health, healthText(this, b.health))
        addRow(container, R.string.bat_temp, getString(R.string.bat_temp_value, b.tempC))
        addRow(container, R.string.bat_voltage, getString(R.string.bat_voltage_value, b.voltageV))
        addRow(container, R.string.bat_tech, b.tech)
    }

    private fun addRow(parent: LinearLayout, labelRes: Int, value: String) {
        val v = LayoutInflater.from(this).inflate(R.layout.item_kv, parent, false)
        v.findViewById<TextView>(R.id.tvKey).text = getString(labelRes)
        v.findViewById<TextView>(R.id.tvValue).text = value
        parent.addView(v)
    }
}
