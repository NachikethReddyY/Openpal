package com.openpal.app.engine

import android.content.Context
import com.openpal.app.data.AppState
import com.openpal.app.data.ListMode
import com.openpal.app.data.Rule
import com.openpal.app.data.RuleType
import com.openpal.app.data.Store
import com.openpal.app.data.UsageRepo
import java.util.Calendar

enum class BlockKind { SESSION, SCHEDULE, TIME_LIMIT, OPEN_LIMIT, NEVER_ALLOWED }

data class BlockDecision(
    val kind: BlockKind,
    val sourceName: String,
    /** When the block lifts, if known (millis). */
    val until: Long? = null,
    val hardMode: Boolean = false,
    val detail: String = "",
) {
    val canUnblock: Boolean get() = !hardMode && kind != BlockKind.NEVER_ALLOWED
}

object BlockEngine {

    /** Packages that are never blocked so the phone stays usable. */
    private val SYSTEM_SAFE = setOf(
        "com.android.systemui", "com.android.settings", "com.google.android.permissioncontroller",
        "com.android.permissioncontroller", "com.android.phone", "com.android.server.telecom",
        "com.google.android.dialer", "com.android.dialer", "com.android.emergency",
        "com.google.android.inputmethod.latin", "com.samsung.android.honeyboard",
    )

    private var usageCache: Pair<Long, Map<String, Long>> = 0L to emptyMap()

    fun isLauncherOrSafe(pkg: String, own: String): Boolean =
        pkg == own || pkg in SYSTEM_SAFE || pkg.contains("launcher") || pkg.contains("inputmethod")

    fun decideApp(context: Context, pkg: String, now: Long = System.currentTimeMillis()): BlockDecision? {
        val s = Store.value
        if (isLauncherOrSafe(pkg, context.packageName)) return null
        if (pkg in s.neverAllowed) return BlockDecision(BlockKind.NEVER_ALLOWED, "Never allowed", hardMode = true)
        if (pkg in s.alwaysAllowed) return null
        val granted = s.grants.any { it.pkg == pkg && it.until > now }

        val session = s.session
        if (session != null && session.blockApps && session.endsAt > now) {
            val hit = when (session.mode) {
                ListMode.BLOCK -> pkg in session.apps
                ListMode.ALLOW_ONLY -> pkg !in session.apps
            }
            if (hit && !(granted && !session.hardMode)) {
                return BlockDecision(BlockKind.SESSION, session.name, session.endsAt, session.hardMode)
            }
        }

        for (rule in s.rules) {
            if (rule.paused || !appliesToday(rule, now)) continue
            val listed = when (rule.mode) {
                ListMode.BLOCK -> pkg in rule.apps
                ListMode.ALLOW_ONLY -> pkg !in rule.apps
            }
            if (!listed) continue
            val d = evaluate(context, rule, pkg, s, now) ?: continue
            if (granted && !rule.hardMode) continue
            return d
        }
        return null
    }

    fun decideSite(url: String, now: Long = System.currentTimeMillis()): BlockDecision? {
        val host = hostOf(url) ?: return null
        val s = Store.value
        fun match(list: Collection<String>) = list.any { d -> host == d || host.endsWith(".$d") }
        if (match(s.neverAllowedSites) || (s.blockAdultSites && isAdult(host)))
            return BlockDecision(BlockKind.NEVER_ALLOWED, "Never allowed", hardMode = true, detail = host)
        val granted = s.grants.any { it.pkg == "site:$host" && it.until > now }
        val session = s.session
        if (session != null && session.endsAt > now && match(session.websites) && !(granted && !session.hardMode))
            return BlockDecision(BlockKind.SESSION, session.name, session.endsAt, session.hardMode, host)
        for (rule in s.rules) {
            if (rule.paused || !appliesToday(rule, now) || !match(rule.websites)) continue
            if (rule.type == RuleType.SCHEDULE && inWindow(rule, now)) {
                if (granted && !rule.hardMode) continue
                return BlockDecision(BlockKind.SCHEDULE, rule.name, windowEnd(rule, now), rule.hardMode, host)
            }
        }
        return null
    }

    private fun evaluate(context: Context, rule: Rule, pkg: String, s: AppState, now: Long): BlockDecision? =
        when (rule.type) {
            RuleType.SCHEDULE -> if (inWindow(rule, now))
                BlockDecision(BlockKind.SCHEDULE, rule.name, windowEnd(rule, now), rule.hardMode) else null
            RuleType.TIME_LIMIT -> {
                val used = usedMinutes(context, rule.apps, now)
                if (used >= rule.limitMinutes)
                    BlockDecision(BlockKind.TIME_LIMIT, rule.name, UsageRepo.startOfDay(now) + Store.DAY, rule.hardMode,
                        "You've used ${used}m of your ${rule.limitMinutes}m today")
                else null
            }
            RuleType.OPEN_LIMIT -> {
                val opens = s.opens["${Store.dayKey(now)}|$pkg"] ?: 0
                if (opens > rule.maxOpens)
                    BlockDecision(BlockKind.OPEN_LIMIT, rule.name, UsageRepo.startOfDay(now) + Store.DAY, rule.hardMode,
                        "You can open this app ${rule.maxOpens} times a day")
                else null
            }
        }

    private fun usedMinutes(context: Context, pkgs: List<String>, now: Long): Long {
        if (now - usageCache.first > 30_000) {
            val u = UsageRepo.usage(context)
            usageCache = now to u.apps.associate { it.pkg to it.millis }
        }
        return pkgs.sumOf { usageCache.second[it] ?: 0L } / 60_000L
    }

    fun appliesToday(rule: Rule, now: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        var iso = cal.get(Calendar.DAY_OF_WEEK) - 1; if (iso == 0) iso = 7
        if (rule.type != RuleType.SCHEDULE) return iso in rule.days
        // Overnight windows that started yesterday still count.
        if (rule.endMinute < rule.startMinute && minuteOfDay(now) < rule.endMinute) {
            val y = if (iso == 1) 7 else iso - 1
            return y in rule.days
        }
        return iso in rule.days
    }

    fun minuteOfDay(now: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = now }
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
    }

    fun inWindow(rule: Rule, now: Long): Boolean {
        val m = minuteOfDay(now)
        return if (rule.startMinute <= rule.endMinute) m in rule.startMinute until rule.endMinute
        else m >= rule.startMinute || m < rule.endMinute
    }

    fun windowEnd(rule: Rule, now: Long): Long {
        val m = minuteOfDay(now)
        var delta = rule.endMinute - m
        if (delta <= 0) delta += 24 * 60
        return now - (now % 60_000) + delta * 60_000L
    }

    /** Is this rule currently blocking something (for UI "active" state)? */
    fun isRuleActive(context: Context, rule: Rule, now: Long = System.currentTimeMillis()): Boolean {
        if (rule.paused || !appliesToday(rule, now)) return false
        return when (rule.type) {
            RuleType.SCHEDULE -> inWindow(rule, now)
            RuleType.TIME_LIMIT -> true
            RuleType.OPEN_LIMIT -> true
        }
    }

    /** Human status chip for a rule card: "Paused", "Active", "2h left", "Starts in 17h". */
    fun ruleStatus(context: Context, rule: Rule, now: Long = System.currentTimeMillis()): String {
        if (rule.paused) return "Paused"
        return when (rule.type) {
            RuleType.SCHEDULE -> if (appliesToday(rule, now) && inWindow(rule, now))
                "${formatDuration(windowEnd(rule, now) - now)} left"
            else nextStart(rule, now)?.let { "Starts in ${formatDuration(it - now)}" } ?: "Off"
            RuleType.TIME_LIMIT -> {
                val left = rule.limitMinutes - usedMinutes(context, rule.apps, now)
                if (left <= 0) "Limit reached" else "${formatDuration(left * 60_000)} left"
            }
            RuleType.OPEN_LIMIT -> "${rule.maxOpens} opens/day"
        }
    }

    private fun nextStart(rule: Rule, now: Long): Long? {
        if (rule.days.isEmpty()) return null
        val base = UsageRepo.startOfDay(now)
        for (d in 0..7) {
            val dayStart = base + d * Store.DAY
            val t = dayStart + rule.startMinute * 60_000L
            if (t <= now) continue
            val cal = Calendar.getInstance().apply { timeInMillis = dayStart }
            var iso = cal.get(Calendar.DAY_OF_WEEK) - 1; if (iso == 0) iso = 7
            if (iso in rule.days) return t
        }
        return null
    }

    fun formatDuration(ms: Long): String {
        val m = (ms / 60_000L).coerceAtLeast(0)
        return when {
            m >= 24 * 60 -> "${m / (24 * 60)}d"
            m >= 60 -> if (m % 60 == 0L || m >= 600) "${m / 60}h" else "${m / 60}h ${m % 60}m"
            m >= 1 -> "${m}m"
            else -> "${(ms / 1000).coerceAtLeast(0)}s"
        }
    }

    fun hostOf(url: String): String? {
        val t = url.trim().lowercase()
        if (t.isEmpty() || t.contains(' ')) return null
        val noScheme = t.substringAfter("://")
        val host = noScheme.substringBefore('/').substringBefore('?').substringBefore(':').removePrefix("www.").removePrefix("m.")
        return host.takeIf { it.contains('.') }
    }

    private val ADULT_HINTS = listOf("porn", "xxx", "xvideos", "xnxx", "xhamster", "redtube", "youporn", "onlyfans", "brazzers", "chaturbate", "stripchat")
    private fun isAdult(host: String) = ADULT_HINTS.any { host.contains(it) }
}
