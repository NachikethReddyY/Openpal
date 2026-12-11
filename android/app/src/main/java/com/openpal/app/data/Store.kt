package com.openpal.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Single source of truth. Persisted as JSON in SharedPreferences.
 * Shared by the UI (MainActivity), the accessibility blocker service and BlockActivity
 * — all run in the same process, so one in-memory StateFlow is enough.
 */
object Store {
    private const val PREFS = "openpal"
    private const val KEY = "state_v1"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private lateinit var prefs: SharedPreferences
    private val _state = MutableStateFlow(AppState())
    val state: StateFlow<AppState> = _state.asStateFlow()
    val value: AppState get() = _state.value

    @Volatile private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY, null)
            _state.value = raw?.let { runCatching { json.decodeFromString(AppState.serializer(), it) }.getOrNull() }
                ?: AppState()
            initialized = true
        }
        housekeeping()
    }

    @Synchronized
    fun update(transform: (AppState) -> AppState) {
        val next = transform(_state.value)
        if (next == _state.value) return
        _state.value = next
        if (initialized) prefs.edit().putString(KEY, json.encodeToString(AppState.serializer(), next)).apply()
    }

    /** Drop expired grants, stale open counters, and close a finished focus session. */
    fun housekeeping(now: Long = System.currentTimeMillis()) {
        val today = dayKey(now)
        update { s ->
            var st = s.copy(
                grants = s.grants.filter { it.until > now },
                opens = s.opens.filterKeys { it.startsWith(today) },
                unblocksToday = s.unblocksToday.filterKeys { it == today },
            )
            val sess = st.session
            if (sess != null && sess.endsAt <= now) {
                val mins = ((sess.endsAt - sess.startedAt) / 60_000L).coerceAtLeast(0)
                st = st.copy(
                    session = null,
                    totalFocusMinutes = st.totalFocusMinutes + mins,
                    completedSessions = st.completedSessions + 1,
                    focusDays = st.focusDays + dayKey(sess.endsAt),
                )
            }
            st
        }
    }

    // ---------- Focus sessions ----------

    fun startSession(
        minutes: Int,
        hardMode: Boolean,
        name: String = "Focus session",
        blockApps: Boolean = true,
        apps: List<String>? = null,
        mode: ListMode = ListMode.BLOCK,
    ) {
        val now = System.currentTimeMillis()
        update {
            it.copy(
                session = FocusSession(
                    name = name,
                    startedAt = now,
                    endsAt = now + minutes * 60_000L,
                    apps = apps ?: it.distracting,
                    websites = it.distractingSites,
                    mode = mode,
                    hardMode = hardMode,
                    blockApps = blockApps,
                ),
            )
        }
    }

    /** Ends the session early. Returns false if hard mode forbids it. */
    fun endSession(force: Boolean = false): Boolean {
        val s = value.session ?: return true
        if (s.hardMode && !force) return false
        val now = System.currentTimeMillis()
        update {
            val mins = ((now - s.startedAt) / 60_000L).coerceAtLeast(0)
            it.copy(
                session = null,
                totalFocusMinutes = it.totalFocusMinutes + mins,
                focusDays = if (mins >= 5) it.focusDays + dayKey(now) else it.focusDays,
            )
        }
        return true
    }

    // ---------- Rules ----------

    fun upsertRule(rule: Rule) = update { s ->
        val exists = s.rules.any { it.id == rule.id }
        s.copy(rules = if (exists) s.rules.map { if (it.id == rule.id) rule else it } else s.rules + rule)
    }

    fun deleteRule(id: String) = update { s -> s.copy(rules = s.rules.filterNot { it.id == id }) }

    fun togglePause(id: String) = update { s ->
        s.copy(rules = s.rules.map { if (it.id == id && !it.hardMode) it.copy(paused = !it.paused) else it })
    }

    fun newRuleId(): String = UUID.randomUUID().toString()

    // ---------- Groups ----------

    fun setDistracting(apps: List<String>, sites: List<String>? = null) = update {
        it.copy(distracting = apps.distinct(), distractingSites = sites ?: it.distractingSites)
    }
    fun setAlwaysAllowed(apps: List<String>) = update { it.copy(alwaysAllowed = apps.distinct()) }
    fun setNeverAllowed(apps: List<String>, sites: List<String>? = null) = update {
        it.copy(neverAllowed = apps.distinct(), neverAllowedSites = sites ?: it.neverAllowedSites)
    }
    fun setBlockAdult(on: Boolean) = update { it.copy(blockAdultSites = on) }

    // ---------- Unblocks / opens ----------

    fun grantUnblock(pkg: String, minutes: Int) {
        val now = System.currentTimeMillis()
        val today = dayKey(now)
        update {
            it.copy(
                grants = it.grants.filterNot { g -> g.pkg == pkg } + UnblockGrant(pkg, now + minutes * 60_000L),
                unblocksToday = it.unblocksToday + (today to ((it.unblocksToday[today] ?: 0) + 1)),
            )
        }
    }

    fun recordOpen(pkg: String) {
        val key = "${dayKey(System.currentTimeMillis())}|$pkg"
        update { it.copy(opens = it.opens + (key to ((it.opens[key] ?: 0) + 1))) }
    }

    fun opensToday(pkg: String): Int = value.opens["${dayKey(System.currentTimeMillis())}|$pkg"] ?: 0

    // ---------- Streak ----------

    /** Consecutive days (ending today or yesterday) with a completed focus session. */
    fun streak(s: AppState = value, now: Long = System.currentTimeMillis()): Int {
        var count = 0
        var t = now
        if (dayKey(t) !in s.focusDays) t -= DAY
        while (dayKey(t) in s.focusDays) { count++; t -= DAY }
        return count
    }

    fun completeOnboarding(distracting: List<String>, allowed: List<String>) = update {
        it.copy(onboarded = true, distracting = distracting, alwaysAllowed = allowed, rules = it.rules.ifEmpty { starterRules(distracting) })
    }

    private fun starterRules(apps: List<String>) = listOf(
        Rule(newRuleId(), "Study Time", RuleType.SCHEDULE, apps.take(6), DEFAULT_SITES.take(7),
            days = setOf(1, 2, 3, 4, 5), startMinute = 9 * 60, endMinute = 12 * 60, paused = true),
        Rule(newRuleId(), "Weekend Zen", RuleType.SCHEDULE, apps.take(6), DEFAULT_SITES.take(7),
            days = setOf(6, 7), startMinute = 8 * 60, endMinute = 11 * 60),
        Rule(newRuleId(), "Time Keeper", RuleType.TIME_LIMIT, apps.take(2), DEFAULT_SITES.take(3), limitMinutes = 60),
    )

    const val DAY = 24 * 60 * 60 * 1000L
    private val dayFmt = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMdd", Locale.US) }
    fun dayKey(t: Long): String = dayFmt.get()!!.format(Date(t))
}
