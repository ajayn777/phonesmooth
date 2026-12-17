package com.example.phonesmooth

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.text.format.Formatter

data class StorageInfo(val total: Long, val free: Long) {
    val used: Long get() = total - free
    val usedPct: Int get() = if (total > 0) ((used * 100) / total).toInt() else 0
    val freePct: Int get() = 100 - usedPct
}

data class RamInfo(val total: Long, val avail: Long) {
    val used: Long get() = total - avail
    val usedPct: Int get() = if (total > 0) ((used * 100) / total).toInt() else 0
}

data class BatteryData(
    val level: Int,
    val health: Int,
    val tempC: Float,
    val voltageV: Float,
    val status: Int,
    val plugged: Int,
    val tech: String
)

data class UnusedApp(val info: ApplicationInfo, val lastUsed: Long)

data class HistoryEntry(val time: Long, val bytes: Long, val label: String)

object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("phonesmooth", Context.MODE_PRIVATE)

    fun lastUnused(ctx: Context): Int = sp(ctx).getInt("last_unused", -1)
    fun setLastUnused(ctx: Context, v: Int) {
        sp(ctx).edit().putInt("last_unused", v).apply()
    }

    fun reminderOn(ctx: Context): Boolean = sp(ctx).getBoolean("reminder", false)
    fun setReminder(ctx: Context, v: Boolean) {
        sp(ctx).edit().putBoolean("reminder", v).apply()
    }
}

object History {
    private const val KEY = "history"

    private fun sp(ctx: Context) =
        ctx.getSharedPreferences("phonesmooth_history", Context.MODE_PRIVATE)

    private fun rawLines(ctx: Context): List<String> =
        (sp(ctx).getString(KEY, "") ?: "").split("\n").filter { it.isNotBlank() }

    fun entries(ctx: Context): List<HistoryEntry> = rawLines(ctx).mapNotNull { line ->
        val p = line.split("|", limit = 3)
        if (p.size < 3) {
            null
        } else {
            val t = p[0].toLongOrNull()
            val b = p[1].toLongOrNull()
            if (t == null || b == null) null else HistoryEntry(t, b, p[2])
        }
    }

    fun add(ctx: Context, label: String, bytes: Long) {
        if (bytes <= 0) return
        val clean = label.replace("|", " ").replace("\n", " ")
        val line = "${System.currentTimeMillis()}|$bytes|$clean"
        val all = (listOf(line) + rawLines(ctx)).take(200)
        sp(ctx).edit().putString(KEY, all.joinToString("\n")).apply()
    }

    fun totalFreed(ctx: Context): Long {
        var sum = 0L
        for (e in entries(ctx)) sum += e.bytes
        return sum
    }

    fun clear(ctx: Context) {
        sp(ctx).edit().remove(KEY).apply()
    }
}

object Utils {
    private const val DAY = 24L * 60 * 60 * 1000

    fun fmt(ctx: Context, bytes: Long): String = Formatter.formatShortFileSize(ctx, bytes)

    fun storage(): StorageInfo {
        val sf = StatFs(Environment.getDataDirectory().path)
        return StorageInfo(sf.totalBytes, sf.availableBytes)
    }

    fun ram(ctx: Context): RamInfo {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return RamInfo(mi.totalMem, mi.availMem)
    }

    fun battery(ctx: Context): BatteryData {
        val i = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        return BatteryData(
            level = pct,
            health = i?.getIntExtra(
                BatteryManager.EXTRA_HEALTH,
                BatteryManager.BATTERY_HEALTH_UNKNOWN
            ) ?: BatteryManager.BATTERY_HEALTH_UNKNOWN,
            tempC = (i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f,
            voltageV = (i?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0) / 1000f,
            status = i?.getIntExtra(
                BatteryManager.EXTRA_STATUS,
                BatteryManager.BATTERY_STATUS_UNKNOWN
            ) ?: BatteryManager.BATTERY_STATUS_UNKNOWN,
            plugged = i?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0,
            tech = i?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "-"
        )
    }

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Null means usage access has not been given yet. */
    fun unusedApps(ctx: Context, days: Int): List<UnusedApp>? {
        if (!hasUsageAccess(ctx)) return null
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val lastUsed = HashMap<String, Long>()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_BEST, now - 90L * DAY, now)
        if (stats != null) {
            for (s in stats) {
                val prev = lastUsed[s.packageName] ?: 0L
                if (s.lastTimeUsed > prev) lastUsed[s.packageName] = s.lastTimeUsed
            }
        }
        val cutoff = now - days * DAY
        val pm = ctx.packageManager
        val out = ArrayList<UnusedApp>()
        for (ai in pm.getInstalledApplications(0)) {
            if ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
            if (ai.packageName == ctx.packageName) continue
            if (pm.getLaunchIntentForPackage(ai.packageName) == null) continue
            val last = lastUsed[ai.packageName] ?: 0L
            if (last >= cutoff) continue
            val installed = try {
                pm.getPackageInfo(ai.packageName, 0).firstInstallTime
            } catch (e: Exception) {
                0L
            }
            if (installed >= cutoff) continue
            out.add(UnusedApp(ai, last))
        }
        return out.sortedBy { it.lastUsed }
    }

    /** Apps opened in the last [hours] hours (they may still run in background). Null = no usage access. */
    fun recentApps(ctx: Context, hours: Int): List<UnusedApp>? {
        if (!hasUsageAccess(ctx)) return null
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val now = System.currentTimeMillis()
        val lastUsed = HashMap<String, Long>()
        val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 2 * DAY, now)
        if (stats != null) {
            for (s in stats) {
                val prev = lastUsed[s.packageName] ?: 0L
                if (s.lastTimeUsed > prev) lastUsed[s.packageName] = s.lastTimeUsed
            }
        }
        val cutoff = now - hours * 60L * 60 * 1000
        val pm = ctx.packageManager
        val out = ArrayList<UnusedApp>()
        for ((pkg, last) in lastUsed) {
            if (last < cutoff) continue
            if (pkg == ctx.packageName) continue
            val ai = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (e: Exception) {
                continue
            }
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            if (isSystem && !isUpdatedSystem) continue
            if (pm.getLaunchIntentForPackage(pkg) == null) continue
            out.add(UnusedApp(ai, last))
        }
        return out.sortedByDescending { it.lastUsed }
    }

    /** 0-100. unusedCount = null when it is not known. */
    fun healthScore(ctx: Context, unusedCount: Int?): Int {
        var s = 100
        val st = storage()
        s -= when {
            st.freePct < 10 -> 35
            st.freePct < 20 -> 20
            st.freePct < 30 -> 8
            else -> 0
        }
        val r = ram(ctx)
        s -= when {
            r.usedPct > 92 -> 10
            r.usedPct > 85 -> 5
            else -> 0
        }
        if (unusedCount != null) {
            s -= when {
                unusedCount > 10 -> 15
                unusedCount > 5 -> 8
                unusedCount > 0 -> 3
                else -> 0
            }
        }
        val b = battery(ctx)
        if (b.health != BatteryManager.BATTERY_HEALTH_GOOD &&
            b.health != BatteryManager.BATTERY_HEALTH_UNKNOWN
        ) s -= 10
        if (b.tempC > 40f) s -= 5
        return s.coerceIn(0, 100)
    }
}
