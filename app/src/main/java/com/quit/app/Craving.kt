@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.launch

private class Phase(val label: Int, val sec: Int, val scale: Float?)

private fun technique(i: Int): List<Phase> = when (i) {
    1 -> listOf(Phase(0, 4, 1f), Phase(1, 7, null), Phase(2, 8, 0.55f))
    2 -> listOf(Phase(0, 4, 1f), Phase(2, 6, 0.55f))
    else -> listOf(Phase(0, 4, 1f), Phase(1, 4, null), Phase(2, 4, 0.55f), Phase(3, 4, null))
}

fun techniqueNames(l: L) = listOf(l.s("Квадрат 4-4-4-4", "Квадрат 4-4-4-4"), "4-7-8", l.s("Долгий выдох", "Довгий видих"))

@Composable
fun CravingScreen(d: AppData, h: Habit, onClose: (Boolean) -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var tech by remember { mutableIntStateOf(d.breath) }
    var logFor by remember { mutableStateOf<Boolean?>(null) }
    var showLetter by remember { mutableStateOf(false) }
    val view = haptic()

    var startAt by remember(tech, d.breathMin) { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }

    val tips = if (l.uk) h.t.tipsUk else h.t.tipsRu
    val tipTick by rememberNow(10_000L)
    val tip = tips[((tipTick / 10_000) % tips.size).toInt()]
    Scaffold(topBar = {
        TopAppBar(title = { Text(l.s("Переждать тягу", "Перечекати тягу")) },
            navigationIcon = { IconButton({ onClose(false) }) { Icon(Icons.Rounded.Close, null) } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                techniqueNames(l).forEachIndexed { i, n ->
                    FilterChip(tech == i, { tech = i; Store.update(ctx) { it.copy(breath = i) } }, label = { Text(n) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Timer, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(1, 3, 5).forEach { m ->
                    FilterChip(d.breathMin == m, { Store.update(ctx) { it.copy(breathMin = m) } }, label = { Text(l.s("$m мин", "$m хв")) })
                }
            }
            Spacer(Modifier.height(12.dp))
            BreathCircle(tech, d.breathMin, startAt) { startAt = android.os.SystemClock.elapsedRealtime() }
            Spacer(Modifier.height(16.dp))
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    AnimatedContent(tip, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "tip") { Text(it, style = MaterialTheme.typography.bodyLarge) }
                }
            }
            if (h.reason.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text(l.s("Помни, зачем ты это делаешь", "Пам'ятай, навіщо ти це робиш"), style = MaterialTheme.typography.labelLarge)
                        Text(h.reason, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (h.letter.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton({ showLetter = true }, Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.MailOutline, null); Spacer(Modifier.width(8.dp)); Text(l.s("Прочитать письмо себе", "Прочитати лист собі"))
                }
            }
            val st = Stats(h)
            Spacer(Modifier.height(10.dp))
            Text(l.s("Ты держишься уже ${l.dur(st.elapsed)}", "Ти тримаєшся вже ${l.dur(st.elapsed)}") +
                if (h.unitCost > 0) l.s(" и сэкономил ${fmtMoney(st.money, d.currency)}", " і заощадив ${fmtMoney(st.money, d.currency)}") else "",
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(16.dp))
            Button({ Haptics.confirm(view); logFor = true }, Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Rounded.Check, null); Spacer(Modifier.width(8.dp)); Text(l.s("Тяга прошла", "Тяга минула"))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton({ Haptics.reject(view); logFor = false }, Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(l.s("Не удержался", "Не втримався"))
            }
            TextButton({ onClose(false) }) { Text(l.s("Закрыть", "Закрити")) }
            Spacer(Modifier.height(16.dp))
        }
    }
    logFor?.let { beaten ->
        LogDialog(beaten, { logFor = null }) { log ->
            val t = System.currentTimeMillis()
            Store.updateHabit(ctx, h.id) {
                var x = it.copy(logs = it.logs + log.copy(at = t))
                x = if (beaten) x.copy(cravingsBeaten = x.cravingsBeaten + 1) else if (x.reducing) x.copy(uses = x.uses + t) else x.copy(slips = x.slips + t)
                x
            }
            logFor = null
            onClose(beaten)
        }
    }
    if (showLetter) AlertDialog(onDismissRequest = { showLetter = false },
        icon = { Icon(Icons.Rounded.MailOutline, null) },
        title = { Text(l.s("Письмо от тебя", "Лист від тебе")) },
        text = { Text(h.letter, style = MaterialTheme.typography.bodyLarge) },
        confirmButton = { TextButton({ showLetter = false }) { Text("OK") } })
}

/**
 * Breathing circle driven by one clock. Only this small block recomposes every frame,
 * and the frame loop stops as soon as the session ends.
 */
@Composable
private fun BreathCircle(tech: Int, minutes: Int, startAt: Long, onRestart: () -> Unit) {
    val l = LocalL.current
    val view = haptic()
    val phases = technique(tech)
    val cycleMs = phases.sumOf { it.sec } * 1000L
    val cycles = kotlin.math.max(1, kotlin.math.round(minutes * 60_000f / cycleMs).toInt())
    val totalMs = cycles * cycleMs
    var clock by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(startAt, totalMs) {
        while (android.os.SystemClock.elapsedRealtime() - startAt <= totalMs) {
            withFrameMillis { }
            clock = android.os.SystemClock.elapsedRealtime()
        }
    }
    val el = (clock - startAt).coerceIn(0L, totalMs)
    val done = el >= totalMs
    val inCycle = if (done) 0L else el % cycleMs
    val cycleNo = if (done) cycles else (el / cycleMs).toInt() + 1
    var acc = 0L; var s0 = 0.55f
    var phaseIdx = 0; var scaleNow = 0.55f; var left = 0
    for ((i, p) in phases.withIndex()) {
        val dur = p.sec * 1000L
        val target = p.scale ?: s0
        if (inCycle < acc + dur) {
            val t = ((inCycle - acc).toFloat() / dur).coerceIn(0f, 1f)
            val e = if (t < 0.5f) 2 * t * t else 1 - (-2 * t + 2) * (-2 * t + 2) / 2
            phaseIdx = i; scaleNow = s0 + (target - s0) * e
            left = kotlin.math.ceil((acc + dur - inCycle) / 1000.0).toInt()
            break
        }
        acc += dur; s0 = target
    }
    if (done) scaleNow = 0.55f
    val phase = phases[phaseIdx].label
    LaunchedEffect(phaseIdx, cycleNo, done) { if (done) Haptics.confirm(view) else Haptics.tick(view) }
    val labels = listOf(l.s("Вдох", "Вдих"), l.s("Задержи", "Затримай"), l.s("Выдох", "Видих"), l.s("Пауза", "Пауза"))
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(progress = { el.toFloat() / totalMs }, modifier = Modifier.fillMaxSize(), strokeWidth = 4.dp,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp)
        Box(Modifier.fillMaxSize().padding(12.dp).graphicsLayer { scaleX = scaleNow; scaleY = scaleNow }.clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(if (done) -1 else phase, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "ph") {
                Text(if (it < 0) l.s("Готово!", "Готово!") else labels[it], style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            if (!done) Text(left.toString(), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Light, color = MaterialTheme.colorScheme.onPrimaryContainer)
            val r = kotlin.math.ceil((totalMs - el) / 1000.0).toLong()
            Text(String.format("%d:%02d", r / 60, r % 60), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onPrimaryContainer)
            Text(l.s("цикл $cycleNo из $cycles", "цикл $cycleNo з $cycles"), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
        }
    }
    if (done) {
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onRestart) {
            Icon(Icons.Rounded.Replay, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(l.s("Ещё раз", "Ще раз"))
        }
    }
}

@Composable
fun ReduceCard(d: AppData, h: Habit, now: Long) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val today = startOfDay(now)
    val used = h.usesOn(today)
    val limit = h.limitOn(now)
    val total = h.reduceWeeks * 7
    val day = h.planDay(now)
    val st = Stats(h, now)
    val over = used > limit
    val view = haptic()
    Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(
        containerColor = if (over) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (day > total) {
                Text("🎉", style = MaterialTheme.typography.displaySmall)
                Text(l.s("План снижения завершён!", "План зниження завершено!"), style = MaterialTheme.typography.titleLarge)
                Text(l.s("Ты дошёл до нуля. Переходи к полному отказу — счётчик начнётся отсюда.", "Ти дійшов до нуля. Переходь до повної відмови — лічильник почнеться звідси."),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Button({ Store.updateHabit(ctx, h.id) { it.copy(reduceWeeks = 0, quitAt = System.currentTimeMillis()) } }) { Text(l.s("Бросить полностью", "Кинути повністю")) }
                return@Column
            }
            Text(l.s("План снижения · день $day из $total", "План зниження · день $day з $total"), style = MaterialTheme.typography.labelLarge)
            Row(verticalAlignment = Alignment.Bottom) {
                RollingText("$used", MaterialTheme.typography.displayLarge, FontWeight.Bold)
                Text(" / $limit", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(bottom = 8.dp))
            }
            Text(if (over) l.s("Лимит на сегодня превышен — завтра новый шанс", "Ліміт на сьогодні перевищено — завтра новий шанс")
                else l.s("сегодня из лимита · осталось ${limit - used}", "сьогодні з ліміту · залишилось ${limit - used}"), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Text(l.s("С последнего раза: ${l.dur(st.elapsed)}", "З останнього разу: ${l.dur(st.elapsed)}"), style = MaterialTheme.typography.bodySmall)
            Text(l.s("Завтра лимит: ${h.limitOn(now + DAY)}", "Завтра ліміт: ${h.limitOn(now + DAY)}"), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ Haptics.confirm(view); Store.updateHabit(ctx, h.id) { it.copy(uses = it.uses + System.currentTimeMillis()) } }) {
                    Icon(Icons.Rounded.Add, null); Spacer(Modifier.width(6.dp)); Text(l.s("Отметить раз", "Відзначити раз"))
                }
                if (used > 0) OutlinedButton({
                    Store.updateHabit(ctx, h.id) { hb -> hb.uses.filter { it >= today }.maxOrNull()?.let { last -> hb.copy(uses = hb.uses - last) } ?: hb }
                }) { Icon(Icons.Rounded.Undo, null) }
            }
        }
    }
}

@Composable
fun LetterCard(h: Habit, now: Long) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var write by remember { mutableStateOf(false) }
    when {
        h.letter.isBlank() -> OutlinedCard(onClick = { write = true }, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EditNote, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(l.s("Письмо себе в будущее", "Лист собі в майбутнє"), style = MaterialTheme.typography.titleMedium)
                    Text(l.s("Напиши, зачем ты это начал. Оно откроется позже — или когда будет тяжело.", "Напиши, навіщо ти це почав. Він відкриється пізніше — або коли буде важко."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        now < h.letterOpenAt -> Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(l.s("Письмо откроется через ${l.dur(h.letterOpenAt - now)}", "Лист відкриється через ${l.dur(h.letterOpenAt - now)}"), style = MaterialTheme.typography.titleSmall)
                    Text(l.s("Если станет тяжело, его можно прочитать на экране «Тянет».", "Якщо стане важко, його можна прочитати на екрані «Тягне»."),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        else -> Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MarkEmailRead, null); Spacer(Modifier.width(10.dp))
                    Text(l.s("Письмо от себя", "Лист від себе"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    IconButton({ write = true }) { Icon(Icons.Rounded.Edit, null) }
                }
                Text(h.letter, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    if (write) {
        var text by remember { mutableStateOf(h.letter) }
        var days by remember { mutableIntStateOf(30) }
        AlertDialog(onDismissRequest = { write = false },
            title = { Text(l.s("Письмо себе", "Лист собі")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(text, { text = it }, minLines = 5, placeholder = { Text(l.s("Привет! Если ты это читаешь…", "Привіт! Якщо ти це читаєш…")) })
                    Text(l.s("Открыть через", "Відкрити через"), style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(7, 30, 90).forEach { n -> FilterChip(days == n, { days = n }, label = { Text("$n ${l.s("дн", "дн")}") }) }
                    }
                }
            },
            confirmButton = { TextButton({ Store.updateHabit(ctx, h.id) { it.copy(letter = text.trim(), letterOpenAt = System.currentTimeMillis() + days * DAY) }; write = false },
                enabled = text.isNotBlank()) { Text(l.s("Запечатать", "Запечатати")) } },
            dismissButton = { TextButton({ write = false }) { Text(l.s("Отмена", "Скасувати")) } })
    }
}
