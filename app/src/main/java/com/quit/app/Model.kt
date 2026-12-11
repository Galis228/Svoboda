package com.quit.app

import android.content.Context
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.floor

const val MIN = 60_000L
const val HOUR = 60 * MIN
const val DAY = 24 * HOUR

data class CravingLog(
    val at: Long = System.currentTimeMillis(),
    val intensity: Int = 3,
    val triggers: List<String> = emptyList(),
    val beaten: Boolean = true,
) {
    fun toJson() = JSONObject().apply { put("at", at); put("i", intensity); put("t", JSONArray(triggers)); put("b", beaten) }
    companion object {
        fun fromJson(o: JSONObject) = CravingLog(o.optLong("at"), o.optInt("i", 3),
            o.optJSONArray("t")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(), o.optBoolean("b", true))
    }
}

private fun longs(a: JSONArray?) = a?.let { x -> (0 until x.length()).map { x.getLong(it) } } ?: emptyList()

data class Habit(
    val id: String = UUID.randomUUID().toString().take(8),
    val type: String = "smoking",
    val customName: String = "",
    val quitAt: Long = System.currentTimeMillis(),   // quit moment, or plan start in reduce mode
    val amount: Double = 20.0,       // units per period
    val perWeek: Boolean = false,    // period: day or week
    val packSize: Int = 1,
    val packPrice: Double = 0.0,     // price of a pack (or of one unit if packSize == 1)
    val minutesPerUnit: Int = 0,
    val reason: String = "",
    val cravingsBeaten: Int = 0,
    val bestStreakMs: Long = 0,
    val attempts: Int = 1,
    val slips: List<Long> = emptyList(),
    val logs: List<CravingLog> = emptyList(),
    val letter: String = "",
    val letterOpenAt: Long = 0L,
    val reduceWeeks: Int = 0,        // 0 = quit at once
    val uses: List<Long> = emptyList(),
) {
    val t: HabitType get() = typeOf(type)
    val perDay: Double get() = if (perWeek) amount / 7.0 else amount
    val unitCost: Double get() = packPrice / packSize.coerceAtLeast(1)
    val reducing: Boolean get() = reduceWeeks > 0
    fun without(l: L) = if (type == "custom" && customName.isNotBlank()) l.s("без «$customName»", "без «$customName»") else l.s(t.withoutRu, t.withoutUk)
    fun title(l: L) = if (type == "custom" && customName.isNotBlank()) customName else l.s(t.ru, t.uk)

    /** reduce mode: planned limit for the day containing [now] */
    fun limitOn(now: Long): Int {
        val day = ((startOfDay(now) - startOfDay(quitAt)) / DAY).toInt()
        val total = reduceWeeks * 7
        val left = 1.0 - day.toDouble() / total
        return if (left <= 0) 0 else kotlin.math.ceil(perDay * left).toInt()
    }
    fun planDay(now: Long) = ((startOfDay(now) - startOfDay(quitAt)) / DAY).toInt() + 1
    fun usesOn(dayStart: Long) = uses.count { it >= dayStart && it < dayStart + DAY }

    fun toJson() = JSONObject().apply {
        put("id", id); put("type", type); put("customName", customName); put("quitAt", quitAt)
        put("amount", amount); put("perWeek", perWeek); put("packSize", packSize); put("packPrice", packPrice)
        put("minutesPerUnit", minutesPerUnit); put("reason", reason); put("cravingsBeaten", cravingsBeaten)
        put("bestStreakMs", bestStreakMs); put("attempts", attempts)
        put("slips", JSONArray(slips)); put("logs", JSONArray().apply { logs.forEach { put(it.toJson()) } })
        put("letter", letter); put("letterOpenAt", letterOpenAt); put("reduceWeeks", reduceWeeks); put("uses", JSONArray(uses))
    }

    companion object {
        fun fromJson(o: JSONObject) = Habit(
            id = o.optString("id", UUID.randomUUID().toString().take(8)),
            type = o.optString("type", "custom"),
            customName = o.optString("customName"),
            quitAt = o.optLong("quitAt", System.currentTimeMillis()),
            amount = o.optDouble("amount", 1.0),
            perWeek = o.optBoolean("perWeek"),
            packSize = o.optInt("packSize", 1),
            packPrice = o.optDouble("packPrice", 0.0),
            minutesPerUnit = o.optInt("minutesPerUnit", 0),
            reason = o.optString("reason"),
            cravingsBeaten = o.optInt("cravingsBeaten"),
            bestStreakMs = o.optLong("bestStreakMs"),
            attempts = o.optInt("attempts", 1),
            slips = longs(o.optJSONArray("slips")),
            logs = o.optJSONArray("logs")?.let { a -> (0 until a.length()).map { CravingLog.fromJson(a.getJSONObject(it)) } } ?: emptyList(),
            letter = o.optString("letter"),
            letterOpenAt = o.optLong("letterOpenAt"),
            reduceWeeks = o.optInt("reduceWeeks"),
            uses = longs(o.optJSONArray("uses")),
        )

        fun newOf(type: String): Habit {
            val t = typeOf(type)
            return Habit(
                type = type, amount = t.defAmount, perWeek = t.defPerWeek, packSize = t.defPack,
                packPrice = t.defPrice, minutesPerUnit = t.defMinutes,
            )
        }
    }
}

fun startOfDay(ms: Long): Long = java.util.Calendar.getInstance().apply {
    timeInMillis = ms; set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
}.timeInMillis

data class WishItem(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String = "",
    val price: Double = 0.0,
    val emoji: String = "🎁",
    val createdAt: Long = System.currentTimeMillis(),
    val boughtAt: Long = 0L,
) {
    val bought get() = boughtAt > 0
    fun toJson() = JSONObject().apply { put("id", id); put("name", name); put("price", price); put("emoji", emoji); put("createdAt", createdAt); put("boughtAt", boughtAt) }
    companion object {
        fun fromJson(o: JSONObject) = WishItem(o.optString("id"), o.optString("name"), o.optDouble("price", 0.0), o.optString("emoji", "🎁"),
            o.optLong("createdAt", System.currentTimeMillis()), o.optLong("boughtAt", 0L))
    }
}

data class AppData(
    val onboarded: Boolean = false,
    val habits: List<Habit> = emptyList(),
    val wishes: List<WishItem> = emptyList(),
    val currency: String = "₴",
    val name: String = "",
    val avatarEmoji: String = "🌿",
    val avatarFile: Boolean = false,
    val avatarVersion: Long = 0,
    val goalName: String = "",
    val goalPrice: Double = 0.0,
    val theme: Int = 0,          // 0 system, 1 light, 2 dark
    val accent: Int = 0,         // 0 wallpaper (dynamic), 1.. presets
    val lang: String = "ru",
    val notifyAchievements: Boolean = true,
    val notifyDaily: Boolean = false,
    val dailyHour: Int = 10,
    val dailyMinute: Int = 0,
    val widgetStyle: Int = 0,
    val pinHash: String = "",
    val bio: Boolean = false,
    val breath: Int = 0,          // 0 box, 1 4-7-8, 2 long exhale
    val breathMin: Int = 3,
    val seenAch: Set<String> = emptySet(),
    val seenInit: Boolean = false,
    val mainHabit: String = "",
) {
    fun main(): Habit? = habit(mainHabit) ?: habits.firstOrNull()
    fun toJson(): JSONObject = JSONObject().apply {
        put("onboarded", onboarded)
        put("habits", JSONArray().apply { habits.forEach { put(it.toJson()) } })
        put("wishes", JSONArray().apply { wishes.forEach { put(it.toJson()) } })
        put("currency", currency); put("name", name); put("avatarEmoji", avatarEmoji)
        put("avatarFile", avatarFile); put("avatarVersion", avatarVersion)
        put("goalName", goalName); put("goalPrice", goalPrice)
        put("theme", theme); put("accent", accent); put("lang", lang)
        put("notifyAchievements", notifyAchievements); put("notifyDaily", notifyDaily); put("dailyHour", dailyHour); put("dailyMinute", dailyMinute); put("widgetStyle", widgetStyle)
        put("pinHash", pinHash); put("bio", bio); put("breath", breath); put("breathMin", breathMin)
        put("seenAch", JSONArray(seenAch.toList())); put("seenInit", seenInit); put("mainHabit", mainHabit)
    }

    fun habit(id: String?) = habits.firstOrNull { it.id == id }

    companion object {
        fun fromJson(o: JSONObject): AppData {
            val arr = o.optJSONArray("habits") ?: JSONArray()
            val wa = o.optJSONArray("wishes")
            var wishes = if (wa == null) emptyList() else (0 until wa.length()).map { WishItem.fromJson(wa.getJSONObject(it)) }
            val gp = o.optDouble("goalPrice", 0.0)
            if (wa == null && gp > 0) wishes = listOf(WishItem(name = o.optString("goalName").ifBlank { "Цель" }, price = gp))
            return AppData(
                wishes = wishes,
                onboarded = o.optBoolean("onboarded"),
                habits = (0 until arr.length()).map { Habit.fromJson(arr.getJSONObject(it)) },
                currency = o.optString("currency", "₴"),
                name = o.optString("name"),
                avatarEmoji = o.optString("avatarEmoji", "🌿"),
                avatarFile = o.optBoolean("avatarFile"),
                avatarVersion = o.optLong("avatarVersion"),
                theme = o.optInt("theme"),
                accent = o.optInt("accent"),
                lang = o.optString("lang", "ru"),
                notifyAchievements = o.optBoolean("notifyAchievements", true),
                notifyDaily = o.optBoolean("notifyDaily"),
                dailyHour = o.optInt("dailyHour", 10),
                dailyMinute = o.optInt("dailyMinute", 0),
                widgetStyle = o.optInt("widgetStyle", 0),
                pinHash = o.optString("pinHash"), bio = o.optBoolean("bio"),
                breath = o.optInt("breath"), breathMin = o.optInt("breathMin", 3),
                seenAch = o.optJSONArray("seenAch")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet(),
                seenInit = o.optBoolean("seenInit"), mainHabit = o.optString("mainHabit"),
            )
        }
    }
}

object Store {
    val state = MutableStateFlow(AppData())

    fun read(ctx: Context): AppData {
        val s = ctx.getSharedPreferences("data", 0).getString("json", null)
        return if (s == null) AppData(lang = if (Locale.getDefault().language == "uk") "uk" else "ru")
        else runCatching { AppData.fromJson(JSONObject(s)) }.getOrElse { AppData() }
    }

    fun load(ctx: Context): AppData = read(ctx).also { state.value = it }

    fun update(ctx: Context, f: (AppData) -> AppData) {
        val app = ctx.applicationContext
        val d = f(state.value)
        state.value = d
        app.getSharedPreferences("data", 0).edit().putString("json", d.toJson().toString()).apply()
        refreshOutside(app)
    }

    fun updateHabit(ctx: Context, id: String, f: (Habit) -> Habit) =
        update(ctx) { d -> d.copy(habits = d.habits.map { if (it.id == id) f(it) else it }) }

    fun refreshOutside(app: Context) {
        Notify.scheduleAll(app, state.value)
        runCatching { Shortcuts.update(app, state.value) }
        WidgetTicker.refreshNow(app)
    }
}

class Stats(h: Habit, now: Long = System.currentTimeMillis()) {
    /** time since quitting (quit mode) or since last use (reduce mode) */
    val elapsed = (now - if (h.reducing) maxOf(h.quitAt, h.uses.filter { it <= now }.maxOrNull() ?: 0L) else h.quitAt).coerceAtLeast(0)
    val days = elapsed / DAY
    val units: Double = (((now - h.quitAt).coerceAtLeast(0)).toDouble() / DAY * h.perDay -
        (if (h.reducing) h.uses.count { it >= h.quitAt } else h.slips.count { it >= h.quitAt })).coerceAtLeast(0.0)
    val money: Double = units * h.unitCost
    val minutes: Double = units * h.minutesPerUnit
    val moneyPerDay = h.perDay * h.unitCost
}

fun totalMoney(d: AppData, now: Long = System.currentTimeMillis()) = d.habits.sumOf { Stats(it, now).money }
fun totalMoneyPerDay(d: AppData) = d.habits.sumOf { it.perDay * it.unitCost }
fun spent(d: AppData) = d.wishes.filter { it.bought }.sumOf { it.price }
fun balance(d: AppData, now: Long = System.currentTimeMillis()) = totalMoney(d, now) - spent(d)

class L(val uk: Boolean) {
    fun s(ru: String, ukS: String) = if (uk) ukS else ru
    val locale: Locale get() = Locale(if (uk) "uk" else "ru")
    fun days(n: Long) = plural(n, s("день", "день"), s("дня", "дні"), s("дней", "днів"))
    fun hours(n: Long) = plural(n, s("час", "година"), s("часа", "години"), s("часов", "годин"))
    fun mins(n: Long) = plural(n, s("минута", "хвилина"), s("минуты", "хвилини"), s("минут", "хвилин"))
    fun unit(t: HabitType, n: Long) = if (uk) plural(n, t.unitUk[0], t.unitUk[1], t.unitUk[2]) else plural(n, t.unitRu[0], t.unitRu[1], t.unitRu[2])

    fun dur(ms: Long): String {
        val d = ms / DAY; val h = (ms % DAY) / HOUR; val m = (ms % HOUR) / MIN
        return when {
            d >= 1 -> "$d ${s("дн", "дн")} $h ${s("ч", "год")}"
            h >= 1 -> "$h ${s("ч", "год")} $m ${s("мин", "хв")}"
            else -> "${m.coerceAtLeast(1)} ${s("мин", "хв")}"
        }
    }

    fun date(ms: Long): String = SimpleDateFormat("d MMMM yyyy, HH:mm", locale).format(Date(ms))
    fun dateShort(ms: Long): String = SimpleDateFormat("d MMMM yyyy", locale).format(Date(ms))
}

val LocalL = staticCompositionLocalOf { L(false) }

fun plural(n: Long, one: String, few: String, many: String): String {
    val a = kotlin.math.abs(n); val n10 = a % 10; val n100 = a % 100
    return when {
        n10 == 1L && n100 != 11L -> one
        n10 in 2..4 && n100 !in 12..14 -> few
        else -> many
    }
}

fun fmtNum(v: Double): String {
    val n = floor(v).toLong()
    return String.format(Locale("ru"), "%,d", n).replace(' ', ' ')
}

fun fmtMoney(v: Double, cur: String): String {
    val s = if (v < 100) String.format(Locale("ru"), "%,.2f", v) else String.format(Locale("ru"), "%,.0f", floor(v))
    return s.replace(' ', ' ') + " " + cur
}

fun fmtHours(min: Double, l: L): String {
    val m = min.toLong()
    return if (m < 60) "$m ${l.s("мин", "хв")}" else if (m < 60 * 48) "${m / 60} ${l.s("ч", "год")} ${m % 60} ${l.s("мин", "хв")}"
    else "${m / 60 / 24} ${l.s("дн", "дн")} ${(m / 60) % 24} ${l.s("ч", "год")}"
}
