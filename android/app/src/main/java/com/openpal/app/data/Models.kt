package com.openpal.app.data

import kotlinx.serialization.Serializable

/** How a rule decides when apps are blocked. */
@Serializable
enum class RuleType { SCHEDULE, TIME_LIMIT, OPEN_LIMIT }

/** Block = block the listed apps. ALLOW_ONLY = block everything except the listed apps (+ always-allowed). */
@Serializable
enum class ListMode { BLOCK, ALLOW_ONLY }

@Serializable
data class Rule(
    val id: String,
    val name: String,
    val type: RuleType,
    val apps: List<String> = emptyList(),        // package names
    val websites: List<String> = emptyList(),    // domains like "youtube.com"
    val mode: ListMode = ListMode.BLOCK,
    /** ISO days 1=Mon..7=Sun on which the rule applies. */
    val days: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    /** SCHEDULE: minutes since midnight. End may be < start (overnight). */
    val startMinute: Int = 9 * 60,
    val endMinute: Int = 17 * 60,
    /** TIME_LIMIT: daily minutes allowed across the rule's apps. */
    val limitMinutes: Int = 60,
    /** OPEN_LIMIT: daily opens allowed per app. */
    val maxOpens: Int = 5,
    val hardMode: Boolean = false,
    val paused: Boolean = false,
)

@Serializable
data class FocusSession(
    val name: String = "Focus session",
    val startedAt: Long,
    val endsAt: Long,
    val apps: List<String>,
    val websites: List<String> = emptyList(),
    val mode: ListMode = ListMode.BLOCK,
    val hardMode: Boolean = false,
    val blockApps: Boolean = true,
)

/** Temporary permission to use a blocked app (the "Unblock for 5 min" flow). */
@Serializable
data class UnblockGrant(val pkg: String, val until: Long)

@Serializable
data class AppState(
    val onboarded: Boolean = false,
    /** User's "Distracting" group: the default app set for focus sessions. */
    val distracting: List<String> = emptyList(),
    val distractingSites: List<String> = DEFAULT_SITES,
    /** Never blocked by anything (phone, messages, maps...). */
    val alwaysAllowed: List<String> = emptyList(),
    /** Always blocked, no unblocks, no matter what. */
    val neverAllowed: List<String> = emptyList(),
    val neverAllowedSites: List<String> = emptyList(),
    val blockAdultSites: Boolean = false,
    val rules: List<Rule> = emptyList(),
    val session: FocusSession? = null,
    val grants: List<UnblockGrant> = emptyList(),
    /** Opens per app for the current day: key = "yyyyMMdd|pkg". Pruned daily. */
    val opens: Map<String, Int> = emptyMap(),
    /** Days (yyyyMMdd) on which the user completed at least one focus session. */
    val focusDays: Set<String> = emptySet(),
    val totalFocusMinutes: Long = 0,
    val completedSessions: Int = 0,
    val dismissedMilestonesPromo: Boolean = false,
    val focusDurationMinutes: Int = 20,
    val focusHardMode: Boolean = false,
    val timerMinutes: Int = 30,
    val timerBlockApps: Boolean = false,
    val unblocksToday: Map<String, Int> = emptyMap(), // "yyyyMMdd" -> count
)

val DEFAULT_SITES = listOf(
    "youtube.com", "instagram.com", "tiktok.com", "x.com", "twitter.com", "reddit.com",
    "facebook.com", "netflix.com", "twitch.tv", "amazon.com", "discord.com", "linkedin.com",
)

/** Default "Distracting" packages, preselected on first run if installed. */
val DEFAULT_DISTRACTING = listOf(
    "com.google.android.youtube", "com.instagram.android", "com.zhiliaoapp.musically",
    "com.ss.android.ugc.trill", "com.twitter.android", "com.reddit.frontpage",
    "com.facebook.katana", "com.snapchat.android", "com.discord", "com.netflix.mediaclient",
    "tv.twitch.android.app", "com.amazon.mShop.android.shopping", "com.linkedin.android",
    "com.epicgames.fortnite", "com.pinterest", "com.facebook.orca", "com.tinder",
    "com.king.candycrushsaga", "com.supercell.clashofclans", "com.roblox.client",
)

/** Default "Always allowed" packages (essentials). */
val DEFAULT_ALLOWED = listOf(
    "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
    "com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging",
    "com.google.android.apps.maps", "com.google.android.calculator", "com.android.calculator2",
    "com.google.android.calendar", "com.google.android.deskclock", "com.android.camera",
    "com.google.android.GoogleCamera", "com.google.android.apps.authenticator2",
    "com.azure.authenticator", "com.android.settings", "com.google.android.apps.walletnfcrel",
)
