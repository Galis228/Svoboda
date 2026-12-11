package com.quit.app

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.widget.Toast
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat

/** +1 victory over a craving from a shortcut, notification action or tile. */
fun winFor(ctx: Context, habitId: String?) {
    val d = Store.load(ctx)
    val h = d.habit(habitId) ?: d.main() ?: return
    Store.updateHabit(ctx, h.id) { it.copy(cravingsBeaten = it.cravingsBeaten + 1, logs = it.logs + CravingLog()) }
    Toast.makeText(ctx, if (d.lang == "uk") "Ще одна перемога над тягою!" else "Ещё одна победа над тягой!", Toast.LENGTH_SHORT).show()
}

class WinReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        winFor(ctx.applicationContext, intent.getStringExtra("habit"))
        intent.getIntExtra("notif", -1).takeIf { it >= 0 }?.let { NotificationManagerCompat.from(ctx).cancel(it) }
    }
}

object Shortcuts {
    private fun icon(ctx: Context, res: Int): IconCompat {
        val px = (108 * ctx.resources.displayMetrics.density).toInt()
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(0xFFC4EED0.toInt())
        val dr = ContextCompat.getDrawable(ctx, res)!!.mutate()
        dr.colorFilter = PorterDuffColorFilter(0xFF1B5E3B.toInt(), PorterDuff.Mode.SRC_IN)
        val s = (px * 0.30f).toInt()
        dr.setBounds(px / 2 - s, px / 2 - s, px / 2 + s, px / 2 + s)
        dr.draw(c)
        return IconCompat.createWithAdaptiveBitmap(bmp)
    }

    private fun intent(ctx: Context, key: String, value: String) =
        Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(key, value).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)

    private var lastSig: String? = null

    fun update(ctx: Context, d: AppData) {
        val l0 = L(d.lang == "uk")
        val sig = "${d.onboarded}|${d.lang}|${d.main()?.id}|${d.main()?.title(l0)}"
        if (sig == lastSig) return
        lastSig = sig
        if (!d.onboarded) { runCatching { ShortcutManagerCompat.removeAllDynamicShortcuts(ctx) }; return }
        val l = L(d.lang == "uk")
        val h = d.main()
        val list = buildList {
            if (h != null) {
                add(ShortcutInfoCompat.Builder(ctx, "craving").setShortLabel(l.s("Тянет", "Тягне"))
                    .setLongLabel(l.s("Переждать тягу: ${h.title(l)}", "Перечекати тягу: ${h.title(l)}"))
                    .setIcon(icon(ctx, R.drawable.ic_tile)).setIntent(intent(ctx, "craving", h.id)).setRank(0).build())
                add(ShortcutInfoCompat.Builder(ctx, "win").setShortLabel(l.s("+1 победа", "+1 перемога"))
                    .setLongLabel(l.s("Тяга побеждена", "Тягу переможено"))
                    .setIcon(icon(ctx, R.drawable.h_energy)).setIntent(intent(ctx, "win", h.id)).setRank(1).build())
            }
            add(ShortcutInfoCompat.Builder(ctx, "wallet").setShortLabel(l.s("Кошелёк", "Гаманець"))
                .setIcon(icon(ctx, R.drawable.ic_savings)).setIntent(intent(ctx, "nav", "tab:1")).setRank(2).build())
            add(ShortcutInfoCompat.Builder(ctx, "add").setShortLabel(l.s("Новая привычка", "Нова звичка"))
                .setIcon(icon(ctx, R.drawable.h_custom)).setIntent(intent(ctx, "nav", "add")).setRank(3).build())
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(ctx, list.take(ShortcutManagerCompat.getMaxShortcutCountPerActivity(ctx).coerceAtLeast(1))) }
    }
}

object PinWidget {
    fun supported(ctx: Context) = AppWidgetManager.getInstance(ctx).isRequestPinAppWidgetSupported

    fun request(ctx: Context, receiver: Class<*>) {
        runCatching { AppWidgetManager.getInstance(ctx).requestPinAppWidget(ComponentName(ctx, receiver), null, null) }
    }
}
