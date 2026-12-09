// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.runtime.Immutable
import com.ichi2.anki.libanki.Collection
import com.ichi2.anki.libanki.DeckId
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Immutable
data class AchievementItem(
    val id: String,
    val name: String,
    val description: String,
    val icon: String,
    val category: String,
    val unlockedAtEpochSec: Long?,
) {
    val isUnlocked: Boolean get() = unlockedAtEpochSec != null
}

@Immutable
data class WeekDayBar(
    val dayOfWeek: String,
    val isoDate: String,
    val shortLabel: String,
    val cards: Int?,
    val isFuture: Boolean,
    val isToday: Boolean,
    val goalMet: Boolean,
    val xp: Int,
)

@Immutable
data class HeatmapCell(
    val isoDate: String,
    val cards: Int,
    val isFuture: Boolean,
    val heatLevel: Int,
    val xp: Int,
)

@Immutable
data class YearHeatmapSnapshot(
    val year: Int,
    val firstYear: Int,
    val lastYear: Int,
    val mondayOffset: Int,
    val cells: List<HeatmapCell>,
    val goal: Int,
    val totalCards: Int,
    val activeDays: Int,
    val totalXp: Int,
    val currentStreak: Int,
    val bestStreak: Int,
)

@Immutable
data class MilestoneCelebration(
    val level: Int,
    val title: String,
    val message: String,
)

@Immutable
data class GamifyToast(
    val kind: String,
    val text: String,
    val icon: String = "",
)

@Immutable
data class GamifySnapshot(
    val level: Int = 1,
    val xp: Int = 0,
    val xpIntoLevel: Int = 0,
    val xpNeededForNext: Int = 113,
    val maxed: Boolean = false,
    val goal: Int = GamifyEngine.DEFAULT_GOAL,
    val todayCards: Int = 0,
    val xpGained: Int = 0,
    val levelUpFrom: Int? = null,
    val goalPct: Int = 0,
    val goalDone: Boolean = false,
    val celebrateGoal: Boolean = false,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val totalReviews: Int = 0,
    val week: List<WeekDayBar> = emptyList(),
    val achievements: List<AchievementItem> = emptyList(),
    val toasts: List<GamifyToast> = emptyList(),
    val celebrations: List<MilestoneCelebration> = emptyList(),
)

@Immutable
data class DeckCardRow(
    val cardId: Long,
    val noteId: Long,
    val frontText: String,
    val due: Long,
    val intervalDays: Int,
    val queue: Int,
)

/**
 * Kotlin port of AnkiBattleDragon's `gamify.py` + `deckbrowser` collection helpers.
 * Reads `revlog` incrementally using a watermark (`wm`) and persists `dcProgress`
 * and `dcFavorites` inside `col.config` so progress travels with AnkiWeb sync.
 */
object GamifyEngine {
    const val STATE_KEY = "dcProgress"
    const val FAVORITES_KEY = "dcFavorites"
    const val MAX_LEVEL = 1000
    const val DAY_MS = 86_400_000L

    const val XP_PASS = 10
    const val XP_AGAIN = 4
    const val PER_CARD_DAILY = 2
    const val DAILY_REVIEW_XP_CAP = 3000
    const val GOAL_BONUS = 100
    const val STREAK_BONUS_PER_DAY = 10
    const val STREAK_BONUS_MAX_DAYS = 30
    const val DEFAULT_GOAL = 250
    const val CURVE_VERSION = 2

    private val WEEKDAYS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    private val MONTHS_SHORT = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    private data class AchDef(
        val id: String,
        val name: String,
        val desc: String,
        val icon: String,
        val cat: String,
    )

    private val ACHIEVEMENTS =
        listOf(
            AchDef("first_card", "First Card", "Complete your first flashcard.", "🎓", "Study milestones"),
            AchDef("cards_100", "Getting Started", "Complete 100 cards.", "📚", "Study milestones"),
            AchDef("cards_500", "Knowledge Seeker", "Complete 500 cards.", "🔎", "Study milestones"),
            AchDef("cards_1000", "Study Machine", "Complete 1,000 cards.", "⚙️", "Study milestones"),
            AchDef("cards_5000", "Knowledge Master", "Complete 5,000 cards.", "🧠", "Study milestones"),
            AchDef("cards_10000", "Legendary Learner", "Complete 10,000 cards.", "📜", "Study milestones"),
            AchDef("cards_25000", "Unstoppable", "Complete 25,000 cards.", "🚀", "Study milestones"),
            AchDef("streak_2", "First Step", "Study 2 days in a row.", "👣", "Consistency"),
            AchDef("streak_7", "Week Warrior", "Keep a 7-day streak.", "🔥", "Consistency"),
            AchDef("streak_30", "Monthly Dedication", "Keep a 30-day streak.", "🗓️", "Consistency"),
            AchDef("streak_60", "Consistency King", "Keep a 60-day streak.", "👑", "Consistency"),
            AchDef("streak_100", "Unbreakable Habit", "Keep a 100-day streak.", "💎", "Consistency"),
            AchDef("goal_first", "Goal Getter", "Complete your daily goal for the first time.", "🎯", "Daily goal"),
            AchDef("goal_week", "Perfect Week", "Complete your daily goal 7 days in a row.", "🌟", "Daily goal"),
            AchDef("goal_30", "Goal Champion", "Complete 30 daily goals.", "🏅", "Daily goal"),
            AchDef("goal_100", "Century Club", "Complete 100 daily goals.", "💯", "Daily goal"),
            AchDef("level_10", "Rising Star", "Reach Level 10.", "⭐", "Levels"),
            AchDef("level_25", "Dedicated Learner", "Reach Level 25.", "📖", "Levels"),
            AchDef("level_50", "Expert", "Reach Level 50.", "💫", "Levels"),
            AchDef("level_100", "Elite", "Reach Level 100.", "🌠", "Levels"),
            AchDef("level_250", "Master", "Reach Level 250.", "🏆", "Levels"),
            AchDef("level_500", "Legendary", "Reach Level 500.", "🔱", "Levels"),
            AchDef("level_1000", "Ultimate Learner", "Reach the maximum level.", "🌌", "Levels"),
        )

    private val CARDS_AT =
        mapOf(
            "first_card" to 1,
            "cards_100" to 100,
            "cards_500" to 500,
            "cards_1000" to 1000,
            "cards_5000" to 5000,
            "cards_10000" to 10000,
            "cards_25000" to 25000,
        )
    private val STREAK_AT = mapOf("streak_2" to 2, "streak_7" to 7, "streak_30" to 30, "streak_60" to 60, "streak_100" to 100)
    private val GOALS_AT = mapOf("goal_first" to 1, "goal_30" to 30, "goal_100" to 100)
    private val LEVEL_AT = mapOf("level_10" to 10, "level_25" to 25, "level_50" to 50, "level_100" to 100, "level_250" to 250, "level_500" to 500, "level_1000" to 1000)

    private val tablesCache = HashMap<Int, IntArray>()

    fun needV1(level: Int): Int = (100.0 + 2.6 * level + 0.006 * level * level).roundToInt()

    fun need(level: Int): Int = (110.0 + 3.1 * level + 0.0072 * level * level).roundToInt()

    private fun cumulativeTable(base: Int = 1): IntArray {
        val safeBase = base.coerceIn(1, MAX_LEVEL)
        return tablesCache.getOrPut(safeBase) {
            val cum = IntArray(MAX_LEVEL + 2)
            for (lv in 1 until MAX_LEVEL) {
                cum[lv + 1] = cum[lv] + if (lv < safeBase) needV1(lv) else need(lv)
            }
            cum
        }
    }

    fun levelForXp(
        xp: Int,
        base: Int = 1,
    ): Int {
        val t = cumulativeTable(base)
        val safeXp = max(0, xp)
        var lo = 1
        var hi = MAX_LEVEL
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (t[mid] <= safeXp) lo = mid else hi = mid - 1
        }
        return lo.coerceIn(1, MAX_LEVEL)
    }

    fun levelProgress(
        xp: Int,
        base: Int = 1,
    ): Triple<Int, Int, Int> {
        val t = cumulativeTable(base)
        val lvl = levelForXp(xp, base)
        if (lvl >= MAX_LEVEL) return Triple(lvl, 0, 0)
        return Triple(lvl, max(0, xp - t[lvl]), t[lvl + 1] - t[lvl])
    }

    fun heatLevel(cards: Int): Int =
        when {
            cards <= 0 -> 0
            cards <= 10 -> 1
            cards <= 30 -> 2
            cards <= 60 -> 3
            cards <= 100 -> 4
            else -> 5
        }

    fun dayIndex(
        cutoffSec: Long,
        revIdMs: Long,
    ): Int = ((cutoffSec * 1000L - 1L - revIdMs) / DAY_MS).toInt()

    fun dateOf(
        cutoffSec: Long,
        daysAgo: Int,
    ): LocalDate =
        Instant.ofEpochSecond(cutoffSec)
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
            .minusDays(1L + daysAgo)

    private fun streakFrom(
        active: Set<Int>,
        start: Int,
    ): Int {
        var n = 0
        while ((start + n) in active) n++
        return n
    }

    fun currentStreak(active: Set<Int>): Int =
        when {
            0 in active -> streakFrom(active, 0)
            1 in active -> streakFrom(active, 1)
            else -> 0
        }

    fun bestStreak(active: Set<Int>): Int {
        var best = 0
        var run = 0
        var prev: Int? = null
        for (d in active.sorted()) {
            run = if (prev != null && d == prev + 1) run + 1 else 1
            best = max(best, run)
            prev = d
        }
        return best
    }

    private fun goalRun(goalDays: JSONObject): Int {
        val dates =
            buildList {
                val keys = goalDays.keys()
                while (keys.hasNext()) {
                    runCatching { add(LocalDate.parse(keys.next())) }
                }
            }.sorted()
        var best = 0
        var run = 0
        var prev: LocalDate? = null
        for (d in dates) {
            run = if (prev != null && prev.plusDays(1) == d) run + 1 else 1
            best = max(best, run)
            prev = d
        }
        return best
    }

    private fun activeDays(
        col: Collection,
        cutoffSec: Long,
    ): Set<Int> {
        val days = HashSet<Int>()
        col.db.query(
            "SELECT DISTINCT (? - 1 - id) / ? FROM revlog WHERE type != 4 AND ease > 0",
            cutoffSec * 1000L,
            DAY_MS,
        ).use { cur ->
            while (cur.moveToNext()) {
                val d = cur.getInt(0)
                if (d >= 0) days.add(d)
            }
        }
        return days
    }

    private fun cardsOnDay(
        col: Collection,
        cutoffSec: Long,
        daysAgo: Int,
    ): Int {
        val end = cutoffSec * 1000L - daysAgo * DAY_MS
        return col.db.queryScalar(
            "SELECT COUNT(DISTINCT cid) FROM revlog WHERE id >= ? AND id < ? AND type != 4 AND ease > 0",
            end - DAY_MS,
            end,
        )
    }

    private fun newState(
        col: Collection,
        nowSec: Long,
        goal: Int,
        cutoffSec: Long,
    ): JSONObject {
        val maxId = col.db.queryLongScalar("SELECT COALESCE(MAX(id), 0) FROM revlog")
        val total = col.db.queryScalar("SELECT COUNT() FROM revlog WHERE type != 4 AND ease > 0")
        val todayIso = dateOf(cutoffSec, 0).toString()
        return JSONObject().apply {
            put("v", 1)
            put("xp", 0)
            put("wm", maxId)
            put("total", total)
            put("goal", goal)
            put(
                "ledger",
                JSONObject().apply {
                    put("date", "")
                    put("cards", JSONObject())
                    put("rxp", 0)
                },
            )
            put("goal_days", JSONObject())
            put("milestones", JSONObject())
            put("ach", JSONObject())
            put("ach_shown", JSONArray())
            put("seen_level", 1)
            put("goal_cel", "")
            put("curve", CURVE_VERSION)
            put("base", 1)
            put("ach_ver", 2)
            put("xp_by_day", JSONObject())
            put("xp_from", todayIso)
            put("goal_from", todayIso)
            put("init", nowSec)
        }
    }

    fun refresh(
        col: Collection,
        defaultGoal: Int = DEFAULT_GOAL,
        quick: Boolean = false,
        modalEveryLevel: Boolean = false,
    ): GamifySnapshot {
        val nowSec = System.currentTimeMillis() / 1000L
        val cutoffSec = col.sched.dayCutoff
        val existing = col.config.getObject(STATE_KEY, JSONObject())
        val freshInstall = !existing.has("wm")
        val st = if (freshInstall) newState(col, nowSec, defaultGoal, cutoffSec) else JSONObject(existing.toString())
        val beforeJson = st.toString()

        if (st.optInt("curve", 1) != CURVE_VERSION) {
            st.put("curve", CURVE_VERSION)
        }
        val base = st.optInt("base", 1).coerceIn(1, MAX_LEVEL)
        val goal = defaultGoal.coerceIn(1, 10000)
        st.put("goal", goal)
        val xpStart = st.optInt("xp", 0)

        val xpByDay = st.optJSONObject("xp_by_day") ?: JSONObject().also { st.put("xp_by_day", it) }
        var ledger = st.optJSONObject("ledger") ?: JSONObject().also { st.put("ledger", it) }
        var wm = st.optLong("wm", 0L)
        var total = st.optInt("total", 0)
        var xp = xpStart

        while (true) {
            var count = 0
            col.db.query(
                "SELECT id, cid, ease FROM revlog WHERE id > ? AND type != 4 AND ease > 0 ORDER BY id LIMIT 20000",
                wm,
            ).use { cur ->
                while (cur.moveToNext()) {
                    count++
                    val rid = cur.getLong(0)
                    val cid = cur.getLong(1)
                    val ease = cur.getInt(2)
                    val dateIso = dateOf(cutoffSec, dayIndex(cutoffSec, rid)).toString()
                    if (ledger.optString("date") != dateIso) {
                        ledger =
                            JSONObject().apply {
                                put("date", dateIso)
                                put("cards", JSONObject())
                                put("rxp", 0)
                            }
                        st.put("ledger", ledger)
                    }
                    val cardsObj = ledger.optJSONObject("cards") ?: JSONObject().also { ledger.put("cards", it) }
                    val key = cid.toString()
                    val seen = cardsObj.optInt(key, 0)
                    cardsObj.put(key, seen + 1)
                    val rxp = ledger.optInt("rxp", 0)
                    if (seen < PER_CARD_DAILY && rxp < DAILY_REVIEW_XP_CAP) {
                        val gain = if (ease >= 2) XP_PASS else XP_AGAIN
                        ledger.put("rxp", rxp + gain)
                        xp += gain
                        xpByDay.put(dateIso, xpByDay.optInt(dateIso, 0) + gain)
                    }
                    total++
                    wm = rid
                }
            }
            if (count < 20000) break
        }
        st.put("wm", wm)
        st.put("total", total)
        st.put("xp", xp)

        val active = activeDays(col, cutoffSec)
        val dayCounts = HashMap<Int, Int>()
        fun cardsOn(d: Int): Int = dayCounts.getOrPut(d) { cardsOnDay(col, cutoffSec, d) }

        val goalDays = st.optJSONObject("goal_days") ?: JSONObject().also { st.put("goal_days", it) }
        val goalFrom = st.optString("goal_from", "")
        val daysToCheck = if (quick) listOf(0) else listOf(1, 0)
        for (d in daysToCheck) {
            val dateIso = dateOf(cutoffSec, d).toString()
            if (dateIso >= goalFrom && !goalDays.has(dateIso) && cardsOn(d) >= goal) {
                val streakAtDay = streakFrom(active, d)
                goalDays.put(dateIso, goal)
                if (!freshInstall) {
                    val bonus = GOAL_BONUS + STREAK_BONUS_PER_DAY * min(streakAtDay, STREAK_BONUS_MAX_DAYS)
                    xp += bonus
                    st.put("xp", xp)
                    xpByDay.put(dateIso, xpByDay.optInt(dateIso, 0) + bonus)
                }
            }
        }

        val level = levelForXp(xp, base)
        val milestones = st.optJSONObject("milestones") ?: JSONObject().also { st.put("milestones", it) }
        val step = if (modalEveryLevel) 1 else 10
        val startLv = if (modalEveryLevel) 2 else 10
        for (lv in startLv..level step step) {
            val k = lv.toString()
            if (!milestones.has(k)) {
                milestones.put(
                    k,
                    JSONObject().apply {
                        put("at", nowSec)
                        put("shown", freshInstall)
                    },
                )
            }
        }

        val best = bestStreak(active)
        val goalsMet = goalDays.length()
        val run = goalRun(goalDays)
        val achObj = st.optJSONObject("ach") ?: JSONObject().also { st.put("ach", it) }
        val achShownArr = st.optJSONArray("ach_shown") ?: JSONArray().also { st.put("ach_shown", it) }
        val achShownSet = HashSet<String>()
        for (i in 0 until achShownArr.length()) {
            achShownSet.add(achShownArr.optString(i))
        }
        val silentAch = freshInstall || st.optInt("ach_ver", 1) != 2

        val cond = HashMap<String, Boolean>()
        CARDS_AT.forEach { (k, n) -> cond[k] = total >= n }
        STREAK_AT.forEach { (k, n) -> cond[k] = best >= n }
        GOALS_AT.forEach { (k, n) -> cond[k] = goalsMet >= n }
        cond["goal_week"] = run >= 7
        LEVEL_AT.forEach { (k, n) -> cond[k] = level >= n }

        val toasts = ArrayList<GamifyToast>()
        for (def in ACHIEVEMENTS) {
            if (cond[def.id] == true && !achObj.has(def.id)) {
                achObj.put(def.id, nowSec)
                if (silentAch) {
                    if (achShownSet.add(def.id)) achShownArr.put(def.id)
                }
            }
            if (achObj.has(def.id) && def.id !in achShownSet) {
                achShownSet.add(def.id)
                achShownArr.put(def.id)
                toasts.add(GamifyToast("ach", "Achievement unlocked: ${def.name}", def.icon))
            }
        }
        st.put("ach_ver", 2)

        val seenLevel = st.optInt("seen_level", 1)
        if (level > seenLevel && level % 10 != 0) {
            toasts.add(GamifyToast("level", "Level up! You're now Level $level", "⚡"))
        }
        st.put("seen_level", max(seenLevel, level))

        val todayCards = cardsOn(0)
        val todayIso = dateOf(cutoffSec, 0).toString()
        var celebrateGoal = false
        if (todayCards >= goal && st.optString("goal_cel") != todayIso) {
            st.put("goal_cel", todayIso)
            if (!freshInstall) {
                celebrateGoal = true
                toasts.add(GamifyToast("goal", "Daily goal complete!", "🎯"))
            }
        }

        val celebrations = ArrayList<MilestoneCelebration>()
        val milestoneKeys = milestones.keys().asSequence().mapNotNull { it.toIntOrNull() }.sorted().toList()
        for (lv in milestoneKeys) {
            val m = milestones.optJSONObject(lv.toString()) ?: continue
            if (!m.optBoolean("shown", false)) {
                m.put("shown", true)
                celebrations.add(
                    MilestoneCelebration(
                        level = lv,
                        title = milestoneTitle(lv),
                        message = milestoneMessage(lv),
                    ),
                )
            }
        }

        val afterJson = st.toString()
        if (afterJson != beforeJson) {
            col.config.set(STATE_KEY, st)
        }

        val (lvl, into, nxt) = levelProgress(xp, base)
        val week =
            if (!quick) {
                val todayDate = dateOf(cutoffSec, 0)
                val mondayAgo = todayDate.dayOfWeek.value - 1
                val monday = todayDate.minusDays(mondayAgo.toLong())
                (0 until 7).map { i ->
                    val d = monday.plusDays(i.toLong())
                    val iso = d.toString()
                    val future = d.isAfter(todayDate)
                    val ago = java.time.temporal.ChronoUnit.DAYS.between(d, todayDate).toInt()
                    val cards = if (future) null else cardsOn(ago)
                    WeekDayBar(
                        dayOfWeek = WEEKDAYS[i],
                        isoDate = iso,
                        shortLabel = "${MONTHS_SHORT[d.monthValue - 1]} ${d.dayOfMonth}",
                        cards = cards,
                        isFuture = future,
                        isToday = d == todayDate,
                        goalMet = goalDays.has(iso),
                        xp = xpByDay.optInt(iso, 0),
                    )
                }
            } else {
                emptyList()
            }

        val achievementItems =
            ACHIEVEMENTS.map { def ->
                AchievementItem(
                    id = def.id,
                    name = def.name,
                    description = def.desc,
                    icon = def.icon,
                    category = def.cat,
                    unlockedAtEpochSec = if (achObj.has(def.id)) achObj.optLong(def.id) else null,
                )
            }

        return GamifySnapshot(
            level = lvl,
            xp = xp,
            xpIntoLevel = into,
            xpNeededForNext = nxt,
            maxed = lvl >= MAX_LEVEL,
            goal = goal,
            todayCards = todayCards,
            xpGained = xp - xpStart,
            levelUpFrom = if (lvl > seenLevel) seenLevel else null,
            goalPct = if (goal > 0) min(100, todayCards * 100 / goal) else 0,
            goalDone = todayCards >= goal,
            celebrateGoal = celebrateGoal,
            streak = currentStreak(active),
            bestStreak = best,
            totalReviews = total,
            week = week,
            achievements = achievementItems,
            toasts = toasts,
            celebrations = celebrations,
        )
    }

    fun yearView(
        col: Collection,
        requestedYear: Int? = null,
        defaultGoal: Int = DEFAULT_GOAL,
    ): YearHeatmapSnapshot {
        val cutoffSec = col.sched.dayCutoff
        val today = dateOf(cutoffSec, 0)
        val firstRevMs = col.db.queryLongScalar("SELECT COALESCE(MIN(id), 0) FROM revlog")
        val firstYear =
            if (firstRevMs <= 0L) {
                today.year
            } else {
                min(
                    today.year,
                    Instant.ofEpochMilli(firstRevMs).atZone(ZoneId.systemDefault()).year,
                )
            }
        val year = (requestedYear ?: today.year).coerceIn(firstYear, today.year)
        val jan1 = LocalDate.of(year, 1, 1)
        val dec31 = LocalDate.of(year, 12, 31)
        val nDays = java.time.temporal.ChronoUnit.DAYS.between(jan1, dec31).toInt() + 1
        val agoOldest = java.time.temporal.ChronoUnit.DAYS.between(jan1, today).toInt()
        val agoNewest = max(0, java.time.temporal.ChronoUnit.DAYS.between(dec31, today).toInt())

        val counts = HashMap<Int, Int>()
        col.db.query(
            "SELECT (? - 1 - id) / ? AS d, COUNT(DISTINCT cid) FROM revlog " +
                "WHERE id >= ? AND id < ? AND type != 4 AND ease > 0 GROUP BY d",
            cutoffSec * 1000L,
            DAY_MS,
            cutoffSec * 1000L - (agoOldest + 1L) * DAY_MS,
            cutoffSec * 1000L - agoNewest * DAY_MS,
        ).use { cur ->
            while (cur.moveToNext()) {
                counts[cur.getInt(0)] = cur.getInt(1)
            }
        }

        val st = col.config.getObject(STATE_KEY, JSONObject())
        val xpByDay = st.optJSONObject("xp_by_day") ?: JSONObject()
        val cells =
            (0 until nDays).map { i ->
                val d = jan1.plusDays(i.toLong())
                val iso = d.toString()
                val future = d.isAfter(today)
                val ago = java.time.temporal.ChronoUnit.DAYS.between(d, today).toInt()
                val cards = if (future) 0 else counts[ago] ?: 0
                HeatmapCell(
                    isoDate = iso,
                    cards = cards,
                    isFuture = future,
                    heatLevel = if (future) 0 else heatLevel(cards),
                    xp = xpByDay.optInt(iso, 0),
                )
            }

        val active = activeDays(col, cutoffSec)
        val pastCells = cells.filterNot { it.isFuture }
        return YearHeatmapSnapshot(
            year = year,
            firstYear = firstYear,
            lastYear = today.year,
            mondayOffset = jan1.dayOfWeek.value - 1,
            cells = cells,
            goal = st.optInt("goal", defaultGoal),
            totalCards = pastCells.sumOf { it.cards },
            activeDays = pastCells.count { it.cards > 0 },
            totalXp = pastCells.sumOf { it.xp },
            currentStreak = currentStreak(active),
            bestStreak = bestStreak(active),
        )
    }

    fun getFavorites(col: Collection): Set<DeckId> {
        val raw = col.config.get<List<Long>>(FAVORITES_KEY) ?: return emptySet()
        return raw.toSet()
    }

    fun toggleFavorite(
        col: Collection,
        deckId: DeckId,
    ): Set<DeckId> {
        val next = getFavorites(col).toMutableSet()
        if (!next.add(deckId)) {
            next.remove(deckId)
        }
        col.config.set(FAVORITES_KEY, next.toList())
        return next
    }

    fun reparentDeck(
        col: Collection,
        deckId: DeckId,
        newParentFullName: String?,
    ): Boolean {
        val deck = col.decks.getLegacy(deckId) ?: return false
        val leafName = deck.name.substringAfterLast("::")
        val targetName =
            if (newParentFullName.isNullOrBlank()) {
                leafName
            } else {
                "$newParentFullName::$leafName"
            }
        if (targetName == deck.name) return false
        col.decks.rename(deck, targetName)
        return true
    }

    fun searchCardsInDeck(
        col: Collection,
        deckId: DeckId,
        query: String,
        limit: Int = 50,
        offset: Int = 0,
    ): List<DeckCardRow> {
        val deckIds =
            buildList {
                add(deckId)
                addAll(col.decks.children(deckId).values)
            }
        if (deckIds.isEmpty()) return emptyList()
        val idList = deckIds.joinToString(",")
        val trimmed = query.trim().lowercase()
        val sql =
            if (trimmed.isEmpty()) {
                "SELECT c.id, c.nid, n.sfld, c.due, c.ivl, c.queue " +
                    "FROM cards c JOIN notes n ON n.id = c.nid " +
                    "WHERE c.did IN ($idList) " +
                    "ORDER BY c.id DESC LIMIT ? OFFSET ?"
            } else {
                "SELECT c.id, c.nid, n.sfld, c.due, c.ivl, c.queue " +
                    "FROM cards c JOIN notes n ON n.id = c.nid " +
                    "WHERE c.did IN ($idList) AND LOWER(n.sfld) LIKE ? " +
                    "ORDER BY c.id DESC LIMIT ? OFFSET ?"
            }
        val out = ArrayList<DeckCardRow>()
        val cursor =
            if (trimmed.isEmpty()) {
                col.db.query(sql, limit, offset)
            } else {
                col.db.query(sql, "%$trimmed%", limit, offset)
            }
        cursor.use { cur ->
            while (cur.moveToNext()) {
                val rawFront = cur.getString(2).replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                out.add(
                    DeckCardRow(
                        cardId = cur.getLong(0),
                        noteId = cur.getLong(1),
                        frontText = rawFront.ifEmpty { "(Empty front)" },
                        due = cur.getLong(3),
                        intervalDays = cur.getInt(4),
                        queue = cur.getInt(5),
                    ),
                )
            }
        }
        return out
    }

    private fun milestoneTitle(level: Int): String =
        when {
            level >= MAX_LEVEL -> "Legendary!"
            level >= 500 -> "Epic Milestone!"
            level >= 100 -> "Incredible Milestone!"
            level >= 50 -> "Amazing Milestone!"
            else -> "Milestone Reached!"
        }

    private fun milestoneMessage(level: Int): String =
        when (level) {
            10 -> "You've earned your first milestone! You deserve a little treat."
            20 -> "Twenty levels of dedication! Your consistency is paying off."
            30 -> "You're building something impressive. Take a moment to celebrate!"
            40 -> "Forty levels strong. Your future self is already thanking you."
            50 -> "Level 50! Halfway to triple digits, and you're unstoppable."
            60 -> "Sixty levels of pure momentum. This is what commitment looks like!"
            100 -> "Triple digits! That's an incredible achievement."
            MAX_LEVEL -> "Level 1000. The summit. Legendary!"
            else -> "Level $level reached! Keep that momentum going!"
        }
}
