@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

val TRIGGERS = listOf(
    "stress" to ("Стресс" to "Стрес"), "boredom" to ("Скука" to "Нудьга"), "coffee" to ("Кофе" to "Кава"),
    "alcohol" to ("Алкоголь" to "Алкоголь"), "meal" to ("После еды" to "Після їжі"), "company" to ("Компания" to "Компанія"),
    "work" to ("Работа/учёба" to "Робота/навчання"), "phone" to ("Телефон" to "Телефон"), "tired" to ("Усталость" to "Втома"),
    "morning" to ("Утро" to "Ранок"), "evening" to ("Вечер" to "Вечір"), "anger" to ("Злость" to "Злість"),
    "sad" to ("Грусть" to "Сум"), "joy" to ("Радость/праздник" to "Радість/свято"),
)

fun triggerName(id: String, l: L) = TRIGGERS.firstOrNull { it.first == id }?.second?.let { l.s(it.first, it.second) } ?: id

/** Dialog for logging a craving: intensity + triggers. */
@Composable
fun LogDialog(beaten: Boolean, onDismiss: () -> Unit, onSave: (CravingLog) -> Unit) {
    val l = LocalL.current
    var intensity by remember { mutableFloatStateOf(3f) }
    var sel by remember { mutableStateOf(setOf<String>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (beaten) l.s("Отлично! Запишем?", "Чудово! Запишемо?") else l.s("Что случилось?", "Що сталося?")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(l.s("Насколько сильно тянуло: ${intensity.toInt()} из 5", "Наскільки сильно тягнуло: ${intensity.toInt()} з 5"), style = MaterialTheme.typography.bodyMedium)
                Slider(intensity, { intensity = it }, valueRange = 1f..5f, steps = 3)
                Text(l.s("Что спровоцировало", "Що спровокувало"), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TRIGGERS.forEach { (id, n) ->
                        FilterChip(id in sel, { sel = if (id in sel) sel - id else sel + id }, label = { Text(l.s(n.first, n.second)) })
                    }
                }
            }
        },
        confirmButton = { TextButton({ onSave(CravingLog(intensity = intensity.toInt(), triggers = sel.toList(), beaten = beaten)) }) { Text(l.s("Сохранить", "Зберегти")) } },
        dismissButton = { TextButton({ onSave(CravingLog(intensity = intensity.toInt(), beaten = beaten)) }) { Text(l.s("Пропустить", "Пропустити")) } },
    )
}

@Composable
fun BarChart(values: List<Float>, labels: List<String>, modifier: Modifier = Modifier, limits: List<Float>? = null, highlight: Int = -1) {
    val c = MaterialTheme.colorScheme
    val max = (values + (limits ?: emptyList())).maxOrNull()?.coerceAtLeast(1f) ?: 1f
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = values.size; if (n == 0) return@Canvas
            val slot = size.width / n; val bw = slot * 0.62f
            values.forEachIndexed { i, v ->
                val h = size.height * (v / max)
                val x = i * slot + (slot - bw) / 2
                drawRoundRect(c.surfaceContainerHighest, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2))
                if (v > 0) drawRoundRect(if (i == highlight) c.tertiary else c.primary, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2))
                limits?.getOrNull(i)?.takeIf { it >= 0 }?.let { lim ->
                    val y = size.height - size.height * (lim / max)
                    drawLine(c.error, Offset(x - 2, y), Offset(x + bw + 2, y), strokeWidth = 3f, cap = StrokeCap.Round)
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            labels.forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 1) }
        }
    }
}

@Composable
fun LineChart(values: List<Float>, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxWidth().height(110.dp)) {
        if (values.size < 2) return@Canvas
        val max = values.max().coerceAtLeast(1f)
        val step = size.width / (values.size - 1)
        val p = Path(); val fill = Path()
        values.forEachIndexed { i, v ->
            val x = i * step; val y = size.height - size.height * (v / max) * 0.92f
            if (i == 0) { p.moveTo(x, y); fill.moveTo(x, size.height); fill.lineTo(x, y) } else { p.lineTo(x, y); fill.lineTo(x, y) }
        }
        fill.lineTo(size.width, size.height); fill.close()
        drawPath(fill, c.primary.copy(alpha = 0.18f))
        drawPath(p, c.primary, style = Stroke(width = 6f, cap = StrokeCap.Round))
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
fun JournalTab(d: AppData, h: Habit, now: Long) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val logs = h.logs.sortedByDescending { it.at }
    val today = startOfDay(now)
    val days = (13 downTo 0).map { today - it * DAY }
    val dayFmt = SimpleDateFormat("d", l.locale)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (logs.isEmpty() && !h.reducing) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Rounded.Lightbulb, null); Spacer(Modifier.width(12.dp))
                    Text(l.s("Когда тянет, нажимай «Тянет», а потом отмечай силу и причину. Здесь появятся графики и твои главные триггеры.",
                        "Коли тягне, натискай «Тягне», а потім відзначай силу та причину. Тут з'являться графіки й твої головні тригери."))
                }
            }
        }
        if (h.reducing) {
            SectionCard(l.s("Употребление и лимит за 14 дней", "Вживання й ліміт за 14 днів")) {
                BarChart(days.map { h.usesOn(it).toFloat() }, days.map { dayFmt.format(Date(it)) },
                    limits = days.map { if (it < startOfDay(h.quitAt)) -1f else h.limitOn(it).toFloat() }, highlight = 13)
                Spacer(Modifier.height(6.dp))
                Text(l.s("Красная черта — лимит по плану", "Червона риска — ліміт за планом"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (logs.isNotEmpty()) {
            val beaten = logs.count { it.beaten }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(R.drawable.ic_journal, logs.size.toString(), l.s("записей", "записів"), Modifier.weight(1f))
                StatCard(R.drawable.h_energy, "${beaten * 100 / logs.size}%", l.s("тяги побеждено", "тяги переможено"), Modifier.weight(1f))
            }
            SectionCard(l.s("Тяга по дням", "Тяга по днях")) {
                BarChart(days.map { d0 -> logs.count { it.at >= d0 && it.at < d0 + DAY }.toFloat() }, days.map { dayFmt.format(Date(it)) }, highlight = 13)
            }
            val byHour = (0..23).map { hr -> logs.count { Calendar.getInstance().apply { timeInMillis = it.at }.get(Calendar.HOUR_OF_DAY) == hr } }
            val peak = byHour.indices.maxBy { byHour[it] }
            SectionCard(l.s("Время суток", "Час доби")) {
                BarChart((0..23 step 2).map { (byHour[it] + byHour[it + 1]).toFloat() }, (0..23 step 2).map { "$it" }, highlight = peak / 2)
                Spacer(Modifier.height(6.dp))
                Text(l.s("Чаще всего тянет около ${peak}:00–${peak + 1}:00", "Найчастіше тягне близько ${peak}:00–${peak + 1}:00"), style = MaterialTheme.typography.bodyMedium)
            }
            val trig = logs.flatMap { it.triggers }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6)
            if (trig.isNotEmpty()) SectionCard(l.s("Главные триггеры", "Головні тригери")) {
                val mx = trig.first().value.toFloat()
                trig.forEach { (id, n) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Text(triggerName(id, l), Modifier.width(120.dp), style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(progress = { n / mx }, modifier = Modifier.weight(1f).height(10.dp), strokeCap = StrokeCap.Round, gapSize = 0.dp, drawStopIndicator = {})
                        Text("  $n", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            val avg = logs.map { it.intensity }.average()
            val recent = logs.filter { it.at > now - 7 * DAY }.map { it.intensity }
            val before = logs.filter { it.at <= now - 7 * DAY && it.at > now - 14 * DAY }.map { it.intensity }
            SectionCard(l.s("Сила тяги", "Сила тяги")) {
                Text(l.s("В среднем ${String.format("%.1f", avg)} из 5", "У середньому ${String.format("%.1f", avg)} з 5"), style = MaterialTheme.typography.bodyLarge)
                if (recent.isNotEmpty() && before.isNotEmpty()) {
                    val diff = recent.average() - before.average()
                    Text(if (diff < 0) l.s("За неделю тяга ослабла 👏", "За тиждень тяга послабшала 👏") else l.s("На этой неделе тяга сильнее — это нормально, продолжай", "Цього тижня тяга сильніша — це нормально, продовжуй"),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
        if (h.unitCost > 0) {
            val start = startOfDay(h.quitAt); val n = ((today - start) / DAY).toInt().coerceIn(1, 60)
            val pts = (0..n).map { i -> Stats(h, minOf(now, today - (n - i) * DAY + DAY)).money.toFloat() }
            SectionCard(l.s("Рост экономии", "Зростання економії")) {
                LineChart(pts)
                Spacer(Modifier.height(6.dp))
                Text(l.s("За последние $n ${l.days(n.toLong())}: ${fmtMoney(Stats(h, now).money, d.currency)}", "За останні $n ${l.days(n.toLong())}: ${fmtMoney(Stats(h, now).money, d.currency)}"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (logs.isNotEmpty() || h.slips.isNotEmpty()) {
            val fmt = SimpleDateFormat("d MMM, HH:mm", l.locale)
            SectionCard(l.s("Записи", "Записи")) {
                val entries = (logs.map { it.at to it } + h.slips.map { it to null }).sortedByDescending { it.first }.take(30)
                entries.forEach { (at, lg) ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (lg == null) Icons.Rounded.Undo else if (lg.beaten) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel, null,
                            tint = if (lg?.beaten == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(fmt.format(Date(at)) + if (lg != null) " · ${"●".repeat(lg.intensity)}${"○".repeat(5 - lg.intensity)}" else "", style = MaterialTheme.typography.bodyMedium)
                            Text(when {
                                lg == null -> l.s("Оступился", "Оступився")
                                lg.triggers.isEmpty() -> if (lg.beaten) l.s("Тяга побеждена", "Тягу переможено") else l.s("Не удержался", "Не втримався")
                                else -> lg.triggers.joinToString(", ") { triggerName(it, l) }
                            }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton({
                            Store.updateHabit(ctx, h.id) { hb -> if (lg == null) hb.copy(slips = hb.slips - at) else hb.copy(logs = hb.logs - lg) }
                        }) { Icon(Icons.Rounded.Close, l.s("Удалить", "Видалити"), Modifier.size(18.dp)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(72.dp))
    }
}

@Composable
fun ArticlesTab(h: Habit) {
    val l = LocalL.current
    var open by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        articlesFor(h).forEachIndexed { i, a ->
            Card(onClick = { open = if (open == i) -1 else i }, shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = if (open == i) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier.animateContentSize()) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AutoStories, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(l.s(a.titleRu, a.titleUk), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Icon(if (open == i) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
                    }
                    if (open == i) {
                        Spacer(Modifier.height(10.dp))
                        Text(l.s(a.bodyRu, a.bodyUk), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        Text(l.s("Это общая информация, а не медицинская консультация.", "Це загальна інформація, а не медична консультація."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
