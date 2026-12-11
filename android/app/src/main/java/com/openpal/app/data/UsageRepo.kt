package com.openpal.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import java.util.Calendar

data class AppUsage(val pkg: String, val millis: Long)

data class UsageSummary(
    val totalMillis: Long = 0,
    val apps: List<AppUsage> = emptyList(),
    /** Number of app launches today (rough "pickups"). */
    val launches: Int = 0,
)

object UsageRepo {

    fun hasPermission(context: Context): Boolean {
        val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun startOfDay(t: Long = System.currentTimeMillis()): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Foreground time per app between [from] and [to], computed from raw events (accurate). */
    fun usage(context: Context, from: Long = startOfDay(), to: Long = System.currentTimeMillis()): UsageSummary {
        if (!hasPermission(context)) return UsageSummary()
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(from, to)
        val totals = HashMap<String, Long>()
        val started = HashMap<String, Long>()
        var launches = 0
        val e = UsageEvents.Event()
        val own = context.packageName
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val pkg = e.packageName ?: continue
            when (e.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (started[pkg] == null) launches++
                    started[pkg] = e.timeStamp
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val s = started.remove(pkg) ?: continue
                    totals[pkg] = (totals[pkg] ?: 0) + (e.timeStamp - s)
                }
            }
        }
        // Apps still in the foreground.
        started.forEach { (pkg, s) -> totals[pkg] = (totals[pkg] ?: 0) + (to - s).coerceAtMost(60 * 60_000L) }
        val launcherish = setOf(own, "com.android.systemui")
        val list = totals.filter { it.value > 30_000 && it.key !in launcherish && !it.key.contains("launcher") }
            .map { AppUsage(it.key, it.value) }
            .sortedByDescending { it.millis }
        return UsageSummary(list.sumOf { it.millis }, list, launches)
    }

    /** Today's usage of one set of packages, in minutes (used by time-limit rules). */
    fun minutesToday(context: Context, pkgs: Collection<String>): Long {
        if (pkgs.isEmpty()) return 0
        val u = usage(context)
        return u.apps.filter { it.pkg in pkgs }.sumOf { it.millis } / 60_000L
    }

    /** Daily totals (minutes) for the last [days] days, oldest first. */
    fun week(context: Context, days: Int = 7): List<Long> {
        if (!hasPermission(context)) return List(days) { 0L }
        val today = startOfDay()
        return (days - 1 downTo 0).map { i ->
            val from = today - i * Store.DAY
            val to = if (i == 0) System.currentTimeMillis() else from + Store.DAY
            usage(context, from, to).totalMillis / 60_000L
        }
    }

    /** A friendly 0-100 score: 100 at <=30m/day, dropping as usage grows. */
    fun score(totalMinutes: Long, distractingMinutes: Long): Int {
        val penalty = (totalMinutes - 30).coerceAtLeast(0) * 0.08 + distractingMinutes * 0.25
        return (100 - penalty).toInt().coerceIn(1, 100)
    }
}
