package com.quit.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Keeps home-screen widgets fresh without relying on the system's 30-minute updatePeriod
 * (which launchers often skip). Wakes at the next moment a widget's number changes
 * (day/hour boundary, midnight for reduce plans), and at least every 15 minutes.
 */
object WidgetTicker {
    private val receivers = listOf(SmallWidgetReceiver::class.java, WideWidgetReceiver::class.java, TinyWidgetReceiver::class.java, SlimWidgetReceiver::class.java)

    fun hasWidgets(ctx: Context): Boolean {
        val m = AppWidgetManager.getInstance(ctx)
        return receivers.any { m.getAppWidgetIds(ComponentName(ctx, it)).isNotEmpty() }
    }

    private fun pi(ctx: Context) = PendingIntent.getBroadcast(ctx, 77, Intent(ctx, WidgetTickReceiver::class.java).setAction("tick"),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun nextTick(d: AppData, now: Long = System.currentTimeMillis()): Long {
        var t = now - now % (15 * MIN) + 15 * MIN
        for (h in d.habits) {
            val e = Stats(h, now).elapsed
            t = minOf(t, now + (DAY - e % DAY))                       // day counter changes
            if (e < DAY) t = minOf(t, now + (HOUR - e % HOUR))         // first day shows hours
            if (h.reducing) t = minOf(t, startOfDay(now) + DAY)        // new daily limit
        }
        return t + 1500
    }

    fun schedule(ctx: Context, d: AppData) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val p = pi(ctx)
        am.cancel(p)
        if (!d.onboarded || d.habits.isEmpty() || !hasWidgets(ctx)) return
        val at = nextTick(d)
        // Non-wakeup alarm: widgets are only visible when the screen is on, so there's no need to wake the phone.
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExact(AlarmManager.RTC, at, p) else am.set(AlarmManager.RTC, at, p)
    }

    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.Default)
    private var pendingJob: kotlinx.coroutines.Job? = null

    /**
     * Glance runs widget sessions through WorkManager. When WorkManager has no work left it disables its
     * internal receivers; Android treats that as a package change and re-sends APPWIDGET_UPDATE to every
     * widget, which starts new work… an endless loop that keeps the CPU busy. A single far-future
     * no-op job keeps WorkManager from toggling those components.
     */
    fun keepWorkManagerStable(ctx: Context) {
        runCatching {
            androidx.work.WorkManager.getInstance(ctx.applicationContext).enqueueUniqueWork(
                "svoboda_keepalive", androidx.work.ExistingWorkPolicy.KEEP,
                androidx.work.OneTimeWorkRequestBuilder<NoopWorker>().setInitialDelay(3650, java.util.concurrent.TimeUnit.DAYS).build())
        }
    }

    /** Coalesces bursts of requests (several Store updates in a row) into one widget refresh. */
    fun refreshNow(ctx: Context, done: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        keepWorkManagerStable(app)
        if (done == null) {
            pendingJob?.cancel()
            pendingJob = scope.launch { kotlinx.coroutines.delay(400); doRefresh(app) }
        } else scope.launch { doRefresh(app); done() }
    }

    private suspend fun doRefresh(app: Context) {
        if (!hasWidgets(app)) { schedule(app, Store.read(app)); return }
        run {
            runCatching { SmallWidget().updateAll(app) }
            runCatching { WideWidget().updateAll(app) }
            runCatching { TinyWidget().updateAll(app) }
            runCatching { SlimWidget().updateAll(app) }
            schedule(app, Store.read(app))
        }
    }
}

class WidgetTickReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val pending = goAsync()
        WidgetTicker.refreshNow(ctx) { pending.finish() }
    }
}

class NoopWorker(ctx: Context, params: androidx.work.WorkerParameters) : androidx.work.Worker(ctx, params) {
    override fun doWork(): Result = Result.success()
}
