package com.quit.app

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement as CArr
import androidx.compose.foundation.layout.Column as CColumn
import androidx.compose.foundation.layout.Spacer as CSpacer
import androidx.compose.foundation.layout.fillMaxSize as cFillMaxSize
import androidx.compose.foundation.layout.height as cHeight
import androidx.compose.foundation.layout.padding as cPadding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.FontFamily
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

object WidgetPrefs {
    fun habitFor(ctx: Context, wid: Int): String? = ctx.getSharedPreferences("widgets", 0).getString("w_$wid", null)
    fun set(ctx: Context, wid: Int, habitId: String) = ctx.getSharedPreferences("widgets", 0).edit().putString("w_$wid", habitId).apply()
}

@Composable
private fun WidgetTheme(d: AppData, content: @Composable () -> Unit) {
    if (d.accent == 0 && dynamicAvailable) GlanceTheme(content = content)
    else {
        val a = accentOf(d.accent)
        GlanceTheme(colors = ColorProviders(light = schemeFrom(a, false), dark = schemeFrom(a, true)), content = content)
    }
}

abstract class BaseWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val wid = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            // Reading LocalState subscribes this content to every update() call,
            // so a running session re-reads the data and the clock instead of keeping stale numbers.
            @Suppress("UNUSED_VARIABLE") val tick = androidx.glance.LocalState.current
            val d = Store.read(context)
            val h = d.habit(WidgetPrefs.habitFor(context, wid)) ?: d.habits.firstOrNull()
            WidgetTheme(d) {
                Box(
                    GlanceModifier.fillMaxSize().appWidgetBackground().background(GlanceTheme.colors.widgetBackground)
                        .cornerRadius(28.dp).clickable(actionStartActivity(
                            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                .putExtra(if (this@BaseWidget is CravingWidget) "craving" else "habit", h?.id ?: ""))),
                    contentAlignment = Alignment.Center,
                ) {
                    if (h == null) Text(L(d.lang == "uk").s("Открой «Свободу» и добавь привычку", "Відкрий «Свободу» і додай звичку"),
                        style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 13.sp, textAlign = TextAlign.Center),
                        modifier = GlanceModifier.padding(12.dp))
                    else if (this@BaseWidget is CravingWidget) CravingBody(d, h)
                    else WidgetBody(d, h)
                }
            }
        }
    }

}

class SmallWidget : BaseWidget()
class WideWidget : BaseWidget()
class TinyWidget : BaseWidget()
class SlimWidget : BaseWidget()
class CravingWidget : BaseWidget()

@Composable
private fun CravingBody(d: AppData, h: Habit) {
    val l = L(d.lang == "uk")
    val size = LocalSize.current
    val m = minOf(size.width.value, size.height.value)
    Column(GlanceModifier.fillMaxSize().background(GlanceTheme.colors.tertiaryContainer).padding(4.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
        Image(ImageProvider(R.drawable.ic_tile), null, GlanceModifier.size((m * 0.4f).dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.onTertiaryContainer))
        Text(l.s("Тянет", "Тягне"), maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onTertiaryContainer, fontSize = (m * 0.16f).coerceIn(10f, 16f).sp, fontWeight = FontWeight.Medium))
    }
}

/** Widget style: 0 bold condensed, 1 thin, 2 with progress, 3 mono */
object WStyle {
    var override: Int? = null   // for previews/tests
}

private class Fonts(val num: FontFamily, val numWeight: FontWeight, val label: FontFamily, val labelWeight: FontWeight)

private fun fontsFor(style: Int) = when (style) {
    1 -> Fonts(FontFamily("sans-serif-thin"), FontWeight.Normal, FontFamily("sans-serif-light"), FontWeight.Normal)
    2 -> Fonts(FontFamily("sans-serif"), FontWeight.Bold, FontFamily("sans-serif-medium"), FontWeight.Medium)
    3 -> Fonts(FontFamily.Monospace, FontWeight.Bold, FontFamily.Monospace, FontWeight.Normal)
    else -> Fonts(FontFamily("sans-serif-condensed"), FontWeight.Bold, FontFamily("sans-serif-condensed"), FontWeight.Medium)
}

@Composable
private fun NumText(text: String, size: Float, f: Fonts) =
    Text(text, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = size.sp, fontWeight = f.numWeight, fontFamily = f.num, textAlign = TextAlign.Center))

@Composable
private fun LabelText(text: String, size: Float, f: Fonts, strong: Boolean = false) =
    Text(text, maxLines = 1, style = TextStyle(
        color = if (strong) GlanceTheme.colors.onSurface else GlanceTheme.colors.onSurfaceVariant,
        fontSize = size.sp, fontWeight = if (strong) FontWeight.Medium else f.labelWeight, fontFamily = f.label, textAlign = TextAlign.Center))

@Composable
private fun Progress(h: Habit, st: Stats, l: L, f: Fonts, labelSize: Float, showLabel: Boolean) {
    val now = System.currentTimeMillis()
    val nx = nextMilestone(h, now) ?: return
    val prev = prevMilestoneMs(h, now)
    if (showLabel) {
        LabelText(l.s("далее: ${nx.titleRu.lowercase()}", "далі: ${nx.titleUk.lowercase()}"), labelSize, f)
        Spacer(GlanceModifier.height(4.dp))
    }
    LinearProgressIndicator(((st.elapsed - prev).toFloat() / (nx.ms - prev)).coerceIn(0f, 1f), GlanceModifier.fillMaxWidth().height(6.dp),
        color = GlanceTheme.colors.primary, backgroundColor = GlanceTheme.colors.secondaryContainer)
}

/** One adaptive, centered layout for every widget size. */
@Composable
fun WidgetBody(d: AppData, h: Habit) {
    val l = L(d.lang == "uk"); val st = Stats(h)
    val style = WStyle.override ?: d.widgetStyle
    val f = fontsFor(style)
    val size = LocalSize.current
    val w = size.width.value; val hh = size.height.value
    val inHours = st.days == 0L
    val n = if (inHours) st.elapsed / HOUR else st.days
    val unitLong = if (inHours) l.hours(n) else l.days(n)
    val unitShort = if (inHours) l.s("ч", "год") else l.s("дн", "дн")
    val mono = style == 3
    val clock = if (inHours) h.without(l) else "+ ${(st.elapsed % DAY) / HOUR} ${l.s("ч", "год")}"
    val numScale = when (style) { 1 -> 1.1f; 3 -> 0.85f; else -> 1f }
    val money = if (h.unitCost > 0) fmtMoney(st.money, d.currency) else null

    when {
        // 1x1
        w < 110 && hh < 110 -> Column(GlanceModifier.fillMaxSize().padding(4.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            NumText(n.toString(), minOf(w, hh) * 0.42f * numScale * (if (n >= 100) 0.8f else 1f), f)
            LabelText(unitShort, minOf(w, hh) * 0.15f, f)
        }
        // 2x1 and other short ones
        hh < 110 -> Row(GlanceModifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            NumText(n.toString(), hh * 0.55f * numScale, f)
            Spacer(GlanceModifier.width(10.dp))
            Column(verticalAlignment = Alignment.CenterVertically) {
                Text(unitLong, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.primary, fontSize = (hh * 0.2f).sp, fontWeight = FontWeight.Medium, fontFamily = f.label))
                LabelText(if (mono) clock else h.without(l), hh * 0.15f, f)
                if (style == 2) { Spacer(GlanceModifier.height(4.dp)); Box(GlanceModifier.width((w * 0.35f).dp)) { Progress(h, st, l, f, 10f, false) } }
            }
        }
        // 2x2 and other narrow tall ones
        w < 230 -> Column(GlanceModifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
            NumText(n.toString(), minOf(hh * 0.36f, w * 0.38f) * numScale, f)
            LabelText("$unitLong ${h.without(l)}", minOf(w * 0.075f, 15f), f)
            if (mono) LabelText(clock, minOf(w * 0.08f, 16f), f, strong = true)
            if (money != null && style != 2) { Spacer(GlanceModifier.height(6.dp)); LabelText(money, minOf(w * 0.09f, 18f), f, strong = true) }
            if (style == 2) { Spacer(GlanceModifier.height(8.dp)); Progress(h, st, l, f, minOf(w * 0.065f, 12f), true) }
        }
        // 4x2 and larger
        else -> Row(GlanceModifier.fillMaxSize().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                NumText(n.toString(), hh * 0.42f * numScale, f)
                LabelText(unitLong, minOf(hh * 0.1f, 18f), f, strong = true)
                LabelText(if (mono) clock else h.without(l), minOf(hh * 0.085f, 14f), f)
            }
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                val big = minOf(hh * 0.14f, 24f); val small = minOf(hh * 0.075f, 12f)
                if (money != null) {
                    Text(money, maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = big.sp, fontWeight = FontWeight.Bold, fontFamily = f.num, textAlign = TextAlign.Center))
                    LabelText(l.s("сэкономлено", "заощаджено"), small, f)
                    Spacer(GlanceModifier.height(8.dp))
                }
                if (h.t.unitsAreMinutes) {
                    Text(fmtHours(st.minutes, l), maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = big.sp, fontWeight = FontWeight.Bold, fontFamily = f.num, textAlign = TextAlign.Center))
                    LabelText(l.s("возвращено", "повернуто"), small, f)
                } else {
                    Text(fmtNum(st.units), maxLines = 1, style = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = big.sp, fontWeight = FontWeight.Bold, fontFamily = f.num, textAlign = TextAlign.Center))
                    LabelText("${l.unit(h.t, st.units.toLong())} ${l.s(h.t.avoidedRu, h.t.avoidedUk)}", small, f)
                }
                if (style == 2) { Spacer(GlanceModifier.height(8.dp)); Progress(h, st, l, f, small, true) }
            }
        }
    }
}

class CravingWidgetReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget: GlanceAppWidget = CravingWidget() }
class TinyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TinyWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetTicker.keepWorkManagerStable(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context.applicationContext, Store.read(context))
    }
}
class SlimWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SlimWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetTicker.keepWorkManagerStable(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context.applicationContext, Store.read(context))
    }
}
class SmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SmallWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetTicker.keepWorkManagerStable(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context.applicationContext, Store.read(context))
    }
}
class WideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WideWidget()
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetTicker.keepWorkManagerStable(context)
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetTicker.schedule(context.applicationContext, Store.read(context))
    }
}

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val wid = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
        if (wid == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        enableEdgeToEdge()
        val d = Store.load(this)
        setContent {
            val dark = when (d.theme) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
            val l = L(d.lang == "uk")
            CompositionLocalProvider(LocalL provides l) {
                AppTheme(d, dark) {
                    Surface(Modifier.cFillMaxSize()) {
                        CColumn(Modifier.safeDrawingPadding().cPadding(16.dp), verticalArrangement = CArr.spacedBy(8.dp)) {
                            androidx.compose.material3.Text(l.s("Какую привычку показывать?", "Яку звичку показувати?"), style = MaterialTheme.typography.headlineSmall)
                            CSpacer(Modifier.cHeight(8.dp))
                            if (d.habits.isEmpty()) androidx.compose.material3.Text(l.s("Сначала добавь привычку в приложении.", "Спершу додай звичку в застосунку."))
                            d.habits.forEach { h ->
                                androidx.compose.material3.Card(onClick = { pick(wid, h.id) }) {
                                    ListItem(
                                        headlineContent = { androidx.compose.material3.Text(h.title(l)) },
                                        supportingContent = { androidx.compose.material3.Text(l.dur(Stats(h).elapsed)) },
                                        leadingContent = { HabitIcon(h.t, 40.dp) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun pick(wid: Int, habitId: String) {
        WidgetPrefs.set(this, wid, habitId)
        lifecycleScope.launch {
            runCatching { SmallWidget().updateAll(applicationContext) }
            runCatching { WideWidget().updateAll(applicationContext) }
            runCatching { TinyWidget().updateAll(applicationContext) }
            runCatching { SlimWidget().updateAll(applicationContext) }
            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, wid))
            finish()
        }
    }
}
