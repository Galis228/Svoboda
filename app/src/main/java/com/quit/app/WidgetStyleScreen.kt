@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.quit.app

import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class MockFonts(val num: FontFamily, val numW: FontWeight, val label: FontFamily, val labelW: FontWeight)

private fun mockFonts(style: Int) = when (style) {
    1 -> MockFonts(FontFamily(Typeface.create("sans-serif-thin", Typeface.NORMAL)), FontWeight.Normal, FontFamily(Typeface.create("sans-serif-light", Typeface.NORMAL)), FontWeight.Normal)
    2 -> MockFonts(FontFamily.SansSerif, FontWeight.Bold, FontFamily(Typeface.create("sans-serif-medium", Typeface.NORMAL)), FontWeight.Medium)
    3 -> MockFonts(FontFamily.Monospace, FontWeight.Bold, FontFamily.Monospace, FontWeight.Normal)
    else -> MockFonts(FontFamily(Typeface.create("sans-serif-condensed", Typeface.BOLD)), FontWeight.Bold,
        FontFamily(Typeface.create("sans-serif-condensed", Typeface.NORMAL)), FontWeight.Medium)
}

@Composable
private fun MockBox(w: Dp?, h: Dp, content: @Composable BoxScope.() -> Unit) {
    val m = if (w != null) Modifier.size(w, h) else Modifier.fillMaxWidth().height(h)
    Box(m.clip(RoundedCornerShape(22.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center, content = content)
}

@Composable
private fun WidgetMocks(d: AppData, h: Habit, style: Int) {
    val l = LocalL.current
    val now by rememberNow(30_000L)
    val st = Stats(h, now)
    val f = mockFonts(style)
    val inHours = st.days == 0L
    val n = if (inHours) st.elapsed / HOUR else st.days
    val unitLong = if (inHours) l.hours(n) else l.days(n)
    val unitShort = if (inHours) l.s("ч", "год") else l.s("дн", "дн")
    val clock = String.format("%02d:%02d", (st.elapsed % DAY) / HOUR, (st.elapsed % HOUR) / MIN)
    val numColor = MaterialTheme.colorScheme.primary
    val sub = MaterialTheme.colorScheme.onSurfaceVariant
    val main = MaterialTheme.colorScheme.onSurface
    val numScale = when (style) { 1 -> 1.1f; 3 -> 0.85f; else -> 1f }
    val nx = nextMilestone(h, now)
    val prog = nx?.let { val p = prevMilestoneMs(h, now); ((st.elapsed - p).toFloat() / (it.ms - p)).coerceIn(0f, 1f) }
    @Composable fun num(size: Float) = Text(n.toString(), style = TextStyle(color = numColor, fontSize = size.sp, fontWeight = f.numW, fontFamily = f.num, lineHeight = size.sp))
    @Composable fun lab(t: String, size: Float, strong: Boolean = false) = Text(t, maxLines = 1, textAlign = TextAlign.Center,
        style = TextStyle(color = if (strong) main else sub, fontSize = size.sp, fontFamily = f.label, fontWeight = if (strong) FontWeight.Medium else f.labelW))
    @Composable fun bar(mod: Modifier) { if (prog != null) LinearProgressIndicator(progress = { prog }, modifier = mod.height(5.dp), gapSize = 3.dp, drawStopIndicator = {}) }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        MockBox(130.dp, 130.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(10.dp)) {
                num(46f * numScale)
                lab("$unitLong ${h.without(l)}", 10f)
                if (style == 3) lab(clock, 11f, true)
                if (style == 2) { Spacer(Modifier.height(6.dp)); bar(Modifier.fillMaxWidth()) }
                else if (h.unitCost > 0) { Spacer(Modifier.height(3.dp)); lab(fmtMoney(st.money, d.currency), 12f, true) }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MockBox(null, 60.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    num(32f * numScale)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(unitLong, style = TextStyle(color = numColor, fontSize = 12.sp, fontFamily = f.label, fontWeight = FontWeight.Medium))
                        lab(if (style == 3) clock else h.without(l), 9f)
                        if (style == 2) { Spacer(Modifier.height(3.dp)); bar(Modifier.width(60.dp)) }
                    }
                }
            }
            MockBox(60.dp, 60.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    num(24f * numScale * (if (n >= 100) 0.8f else 1f))
                    lab(unitShort, 9f)
                }
            }
        }
    }
}

@Composable
fun WidgetStyleScreen(d: AppData, onBack: () -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val h = d.habits.firstOrNull() ?: Habit.newOf("smoking").copy(quitAt = System.currentTimeMillis() - 12 * DAY - 5 * HOUR)
    Scaffold(topBar = {
        TopAppBar(title = { Text(l.s("Стиль виджетов", "Стиль віджетів")) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } })
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (PinWidget.supported(ctx)) item {
                Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(l.s("Добавить виджет на главный экран", "Додати віджет на головний екран"), style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(10.dp))
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("1×1" to TinyWidgetReceiver::class.java, "2×1" to SlimWidgetReceiver::class.java, "2×2" to SmallWidgetReceiver::class.java,
                                "4×2" to WideWidgetReceiver::class.java, l.s("Кнопка «Тянет»", "Кнопка «Тягне»") to CravingWidgetReceiver::class.java).forEach { (n, c) ->
                                FilledTonalButton({ PinWidget.request(ctx, c) }) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(n) }
                            }
                        }
                    }
                }
            }
            item {
                Text(l.s("Стиль меняется сразу у всех виджетов на главном экране.", "Стиль змінюється одразу в усіх віджетах на головному екрані."),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            itemsIndexed(widgetStyleNames(l)) { i, name ->
                val sel = d.widgetStyle == i
                val (src, press) = rememberPress()
                val view = haptic()
                Card(onClick = { Haptics.tick(view); Store.update(ctx) { it.copy(widgetStyle = i) } }, shape = MaterialTheme.shapes.extraLarge, interactionSource = src,
                    colors = CardDefaults.cardColors(containerColor = if (sel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer),
                    modifier = press.then(if (sel) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.extraLarge) else Modifier)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (sel) Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary)
                            else RadioButton(false, { Store.update(ctx) { it.copy(widgetStyle = i) } })
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f))))
                            .padding(12.dp)) {
                            WidgetMocks(d, h, i)
                        }
                    }
                }
            }
        }
    }
}
