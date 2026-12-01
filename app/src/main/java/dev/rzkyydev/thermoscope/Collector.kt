package dev.rzkyydev.thermoscope

import android.app.AppOpsManager
import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.os.BatteryManager
import android.os.PowerManager
import android.os.Process

data class Snapshot(val tempC: Float, val level: Int, val health: String, val charging: Boolean, val thermal: String, val screenOn: Boolean)
data class Suspect(val pkg: String, val label: String, val score: Int, val reasons: List<String>)

fun hasUsageAccess(c: Context): Boolean {
    val ops = c.getSystemService(AppOpsManager::class.java)
    return ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), c.packageName) == AppOpsManager.MODE_ALLOWED
}

fun snapshot(c: Context): Snapshot {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))!!
    val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
    val health = when (i.getIntExtra(BatteryManager.EXTRA_HEALTH, 1)) {
        2 -> "Good"; 3 -> "Overheat"; 4 -> "Dead"; 5 -> "Over voltage"; 7 -> "Cold"; else -> "Unknown"
    }
    val st = i.getIntExtra(BatteryManager.EXTRA_STATUS, 1)
    val pm = c.getSystemService(PowerManager::class.java)
    val thermal = listOf("None", "Light", "Moderate", "Severe", "Critical", "Emergency", "Shutdown").getOrElse(pm.currentThermalStatus) { "?" }
    return Snapshot(
        i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f, level, health,
        st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL,
        thermal, pm.isInteractive
    )
}

data class ShellData(val cpu: Map<String, Double>, val wake: Set<String>)

/** Needs an active ADB connection: parses `dumpsys cpuinfo` and wake locks from `dumpsys power`. */
fun shellData(c: Context, a: AdbManager): ShellData {
    val cpu = Regex("""^\s*([\d.]+)%\s+\d+/([\w.]+)""", RegexOption.MULTILINE)
        .findAll(a.shell("dumpsys cpuinfo")).toList()
        .groupBy({ it.groupValues[2] }, { it.groupValues[1].toDouble() })
        .mapValues { it.value.sum() }
    val pm = c.packageManager
    val wake = Regex("""WAKE_LOCK '[^']*'.*?\(uid=(\d+)""")
        .findAll(a.shell("dumpsys power")).toList()
        .flatMap { pm.getPackagesForUid(it.groupValues[1].toInt()).orEmpty().toList() }.toSet()
    return ShellData(cpu, wake)
}

fun suspects(c: Context, access: Boolean, sd: ShellData?): List<Suspect> {
    val pm = c.packageManager
    val now = System.currentTimeMillis()
    val usage: Map<String, List<UsageStats>> = if (access)
        c.getSystemService(UsageStatsManager::class.java)
            .queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 86_400_000L, now).groupBy { it.packageName }
    else emptyMap()
    val pkgs = usage.keys + (sd?.cpu?.keys ?: emptySet()) + (sd?.wake ?: emptySet())
    return pkgs.mapNotNull { pkg ->
        val info = runCatching { pm.getApplicationInfo(pkg, 0) }.getOrNull() ?: return@mapNotNull null
        if (pkg == c.packageName || (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0) return@mapNotNull null
        val list = usage[pkg].orEmpty()
        val fg = list.sumOf { it.totalTimeInForeground } / 60_000
        val svc = list.sumOf { it.totalTimeForegroundServiceUsed } / 60_000
        val cpu = sd?.cpu?.get(pkg) ?: 0.0
        val wl = sd?.wake?.contains(pkg) == true
        val fgPts = when { fg >= 120 -> 10; fg >= 60 -> 7; fg >= 30 -> 4; fg >= 10 -> 2; else -> 0 }
        val svcPts = when { svc >= 60 -> 6; svc >= 15 -> 3; else -> 0 }
        val cpuPts = when { cpu >= 50 -> 12; cpu >= 20 -> 8; cpu >= 5 -> 4; cpu >= 1 -> 1; else -> 0 }
        val reasons = buildList {
            if (cpuPts > 0) add("CPU $cpu%")
            if (wl) add("Holds wakelock")
            if (fgPts > 0) add("Screen time $fg min")
            if (svcPts > 0) add("Foreground service $svc min")
        }
        Suspect(pkg, pm.getApplicationLabel(info).toString(), fgPts + svcPts + cpuPts + (if (wl) 6 else 0), reasons)
    }.filter { it.score >= 2 }.sortedByDescending { it.score }.take(10)
}
