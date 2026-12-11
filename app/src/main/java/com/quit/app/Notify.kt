package com.quit.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

class Event(val at: Long, val ru: String, val uk: String)

object Notify {
    private const val CH_M = "milestones"
    private const val CH_D = "daily"

    fun channels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val uk = Store.state.value.lang == "uk"
        nm.createNotificationChannel(NotificationChannel(CH_M, if (uk) "Етапи й нагороди" else "Этапы и награды", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_D, if (uk) "Щоденна підтримка" else "Ежедневная поддержка", NotificationManager.IMPORTANCE_LOW))
    }

    fun events(d: AppData): List<Event> = wishEvents(d) + d.habits.flatMap { h ->
        val ru = typeOf(h.type).ru; val name = if (h.type == "custom" && h.customName.isNotBlank()) h.customName else null
        (if (h.reducing) emptyList() else h.t.milestones).map { m -> Event(h.quitAt + m.ms, "${name ?: h.t.ru}: ${m.titleRu}. ${m.descRu}", "${name ?: h.t.uk}: ${m.titleUk}. ${m.descUk}") } +
            achievements(h).filter { !h.reducing || it.key.startsWith("u") }.mapNotNull { a ->
                a.at(h)?.let { Event(it, "${name ?: ru}: новая награда «${a.titleRu}»", "${name ?: h.t.uk}: нова нагорода «${a.titleUk}»") }
            }
    }

    private fun wishEvents(d: AppData): List<Event> {
        val now = System.currentTimeMillis()
        return d.wishes.filter { !it.bought }.mapNotNull { w ->
            val days = daysToAfford(d, w, now) ?: return@mapNotNull null
            if (days <= 0) null else Event(now + (days * DAY).toLong(), "Хватает на «${w.name}»! Загляни в кошелёк.", "Вистачає на «${w.name}»! Зазирни в гаманець.")
        }
    }

    private fun last(ctx: Context) = ctx.getSharedPreferences("notif", 0).getLong("last", 0L)
    private fun setLast(ctx: Context, v: Long) = ctx.getSharedPreferences("notif", 0).edit().putLong("last", v).apply()

    private fun pi(ctx: Context, code: Int, action: String) = PendingIntent.getBroadcast(
        ctx, code, Intent(ctx, AlarmReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private var lastSig: String? = null

    fun scheduleAll(ctx: Context, d: AppData, force: Boolean = false) {
        val sig = "${d.onboarded}|${d.notifyAchievements}|${d.notifyDaily}|${d.dailyHour}:${d.dailyMinute}|" +
            d.habits.joinToString { "${it.id}/${it.quitAt}/${it.amount}/${it.perWeek}/${it.reduceWeeks}/${it.slips.size}/${it.uses.size}/${it.cravingsBeaten}/${it.logs.size}/${it.letter.length}" } +
            "|" + d.wishes.joinToString { "${it.id}/${it.price}/${it.boughtAt}" } + "|" + System.currentTimeMillis() / (10 * MIN)
        if (!force && sig == lastSig) return
        lastSig = sig
        val am = ctx.getSystemService(AlarmManager::class.java)
        val piM = pi(ctx, 1, "m"); val piD = pi(ctx, 2, "d")
        am.cancel(piM); am.cancel(piD)
        if (!d.onboarded) return
        val now = System.currentTimeMillis()
        if (last(ctx) == 0L) setLast(ctx, now)
        if (d.notifyAchievements) {
            val from = maxOf(now, last(ctx))
            events(d).filter { it.at > from }.minByOrNull { it.at }?.let { setAlarm(am, it.at + 1000, piM) }
        }
        if (d.notifyDaily) {
            val c = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, d.dailyHour); set(Calendar.MINUTE, d.dailyMinute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                if (timeInMillis <= now) add(Calendar.DAY_OF_YEAR, 1)
            }
            setAlarm(am, c.timeInMillis, piD)
        }
    }

    fun canExact(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    private fun setAlarm(am: AlarmManager, at: Long, pi: PendingIntent) {
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    fun show(ctx: Context, id: Int, ch: String, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        val b = NotificationCompat.Builder(ctx, ch).setSmallIcon(R.drawable.ic_spa).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true)
            .setColor(0xFF2E7D50.toInt())
        val d = Store.state.value
        d.main()?.let { h ->
            val uk = d.lang == "uk"
            val crave = PendingIntent.getActivity(ctx, 100 + id, Intent(ctx, MainActivity::class.java).putExtra("craving", h.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val win = PendingIntent.getBroadcast(ctx, 200 + id, Intent(ctx, WinReceiver::class.java).putExtra("habit", h.id).putExtra("notif", id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            b.addAction(R.drawable.ic_tile, if (uk) "Тягне" else "Тянет", crave)
            b.addAction(R.drawable.h_energy, if (uk) "+1 перемога" else "+1 победа", win)
        }
        val n = b.build()
        runCatching { NotificationManagerCompat.from(ctx).notify(id, n) }
    }

    fun onAlarm(ctx: Context, action: String?) {
        val d = Store.load(ctx)
        val l = L(d.lang == "uk")
        val now = System.currentTimeMillis()
        if (action == "m" && d.notifyAchievements) {
            val due = events(d).filter { it.at > last(ctx) && it.at <= now + 60_000 }.sortedBy { it.at }.takeLast(3)
            due.forEachIndexed { i, e -> show(ctx, 100 + (e.at % 10000).toInt() + i, CH_M, l.s("Новое достижение 🎉", "Нове досягнення 🎉"), l.s(e.ru, e.uk)) }
            setLast(ctx, now + 60_000)
        }
        if (action == "d" && d.notifyDaily && d.habits.isNotEmpty()) {
            val best = d.habits.maxBy { now - it.quitAt }
            val money = totalMoney(d, now)
            val days = (now - best.quitAt) / DAY
            val text = l.s("${best.title(l)}: $days ${l.days(days)} без срывов.", "${best.title(l)}: $days ${l.days(days)} без зривів.") +
                if (money > 0) l.s(" Всего сэкономлено ${fmtMoney(money, d.currency)}.", " Усього заощаджено ${fmtMoney(money, d.currency)}.") else ""
            show(ctx, 2, CH_D, l.s("Так держать!", "Так тримати!"), text)
        }
        scheduleAll(ctx, d, force = true)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        val app = ctx.applicationContext
        Notify.onAlarm(app, intent.action)
        WidgetTicker.refreshNow(app) { pending.finish() }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val d = Store.load(ctx.applicationContext)
        Notify.scheduleAll(ctx.applicationContext, d, force = true)
        WidgetTicker.refreshNow(ctx.applicationContext)
    }
}
