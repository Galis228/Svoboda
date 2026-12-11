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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.animation.core.spring

@Composable
fun HabitScreen(d: AppData, h: Habit, snack: SnackbarHostState, onBack: () -> Unit, onEdit: () -> Unit, onCraving: () -> Unit) {
    val l = LocalL.current
    val pager = androidx.compose.foundation.pager.rememberPagerState { 5 }
    val tab = pager.currentPage
    val scope = rememberCoroutineScope()
    val view = haptic()
    LaunchedEffect(pager.settledPage) { Haptics.tick(view) }
    val now by rememberNow(30_000L)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(h.title(l)) },
                navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
                actions = {
                    val ctx = LocalContext.current
                    IconButton({ shareCard(ctx, d, h) }) { Icon(Icons.Rounded.Share, l.s("Поделиться", "Поділитися")) }
                    IconButton(onEdit) { Icon(Icons.Rounded.Edit, l.s("Изменить", "Змінити")) }
                },
            )
        },
        floatingActionButton = {
            androidx.compose.animation.AnimatedVisibility(tab <= 1, enter = androidx.compose.animation.scaleIn(spring(0.6f, 400f)) + fadeIn(),
                exit = androidx.compose.animation.scaleOut() + fadeOut()) { ExtendedFloatingActionButton(onClick = { Haptics.confirm(view); onCraving() }, icon = { Icon(Icons.Rounded.Air, null) },
                text = { Text(l.s("Тянет", "Тягне")) }, containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary) }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            PrimaryScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                listOf(l.s("Обзор", "Огляд"), l.s("Дневник", "Щоденник"), l.s("Прогресс", "Прогрес"), l.s("Награды", "Нагороди"), l.s("Статьи", "Статті")).forEachIndexed { i, t ->
                    Tab(selected = tab == i, onClick = { scope.launch { pager.animateScrollToPage(i) } }, text = { Text(t) })
                }
            }
            androidx.compose.foundation.pager.HorizontalPager(pager, beyondViewportPageCount = 1) { page -> when (page) {
                0 -> Overview(d, h, now)
                1 -> JournalTab(d, h, now)
                2 -> ProgressTab(h, now)
                4 -> ArticlesTab(h)
                else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp)) {
                    val st = Stats(h, now); val list = achievements(h)
                    Text(l.s("Получено ${list.count { it.done(h, st) }} из ${list.size}", "Отримано ${list.count { it.done(h, st) }} з ${list.size}"),
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 12.dp))
                    AchGrid(h, now)
                }
            } }
        }
    }
}

@Composable
private fun Overview(d: AppData, h: Habit, now: Long) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val st = Stats(h, now)
    var relapse by remember { mutableStateOf(false) }
    val view = haptic()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (h.reducing) ReduceCard(d, h, now)
        else Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(l.s("Ты свободен уже", "Ти вільний уже"), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.Bottom) {
                    RollingText(Stats(h, rememberNow(5_000L).value).days.toString(), MaterialTheme.typography.displayLarge, FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(l.days(st.days), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(bottom = 10.dp))
                }
                HeroClock(h)
                Spacer(Modifier.height(8.dp))
                Text(l.s("с ${l.date(h.quitAt)}", "з ${l.date(h.quitAt)}"), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f))
            }
        }
        val cards = buildList<@Composable (Modifier) -> Unit> {
            if (h.unitCost > 0) add { m -> StatCard(R.drawable.ic_savings, fmtMoney(st.money, d.currency), l.s("сэкономлено", "заощаджено"), m) }
            if (!h.t.unitsAreMinutes) add { m -> StatCard(h.t.icon, fmtNum(st.units), "${l.unit(h.t, st.units.toLong())} ${l.s(h.t.avoidedRu, h.t.avoidedUk)}", m) }
            if (h.minutesPerUnit > 0) add { m -> StatCard(R.drawable.ic_schedule, fmtHours(st.minutes, l), l.s("времени возвращено", "часу повернуто"), m) }
            add { m -> StatCard(R.drawable.h_energy, h.cravingsBeaten.toString(), l.s("побед над тягой", "перемог над тягою"), m) }
            if (!h.reducing) add { m -> StatCard(R.drawable.ic_trophy, l.dur(maxOf(h.bestStreakMs, st.elapsed)),
                l.s("лучшая серия · попытка ${h.attempts}", "найкраща серія · спроба ${h.attempts}") +
                    (h.slips.count { it >= h.quitAt }.takeIf { it > 0 }?.let { l.s(" · оступился $it", " · оступився $it") } ?: ""), m) }
        }
        cards.chunked(2).forEachIndexed { ri, row ->
            Row(Modifier.appear(ri + 1), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { it(Modifier.weight(1f)) }
            }
        }
        if (h.reason.isNotBlank()) {
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Row(Modifier.padding(16.dp)) {
                    Icon(Icons.Rounded.FormatQuote, null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(l.s("Моя причина", "Моя причина"), style = MaterialTheme.typography.labelLarge)
                        Text(h.reason, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
        LetterCard(h, now)
        nextMilestone(h, now)?.let { nx ->
            val prev = prevMilestoneMs(h, now)
            Card(shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp)) {
                    Text(l.s("Следующий этап", "Наступний етап"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Text(l.s(nx.titleRu, nx.titleUk), style = MaterialTheme.typography.titleMedium)
                    Text(l.s(nx.descRu, nx.descUk), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    ProgressBar((st.elapsed - prev).toFloat() / (nx.ms - prev))
                    Spacer(Modifier.height(6.dp))
                    Text(l.s("через ${l.dur(nx.ms - st.elapsed)}", "через ${l.dur(nx.ms - st.elapsed)}"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (!h.reducing) TextButton({ relapse = true }, Modifier.align(Alignment.CenterHorizontally)) {
            Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(l.s("Я сорвался", "Я зірвався"))
        }
        Spacer(Modifier.height(72.dp))
    }
    if (relapse) AlertDialog(
        onDismissRequest = { relapse = false },
        icon = { Icon(Icons.Rounded.Favorite, null) },
        title = { Text(l.s("Ничего страшного", "Нічого страшного")) },
        text = {
            Text(l.s("Если это был один раз — отметь «Оступился»: счётчик продолжится, а деньги пересчитаются. Если вернулся к привычке — начни заново, лучший результат (${l.dur(maxOf(h.bestStreakMs, st.elapsed))}) сохранится.",
                "Якщо це був один раз — відзнач «Оступився»: лічильник продовжиться, а гроші перерахуються. Якщо повернувся до звички — почни знову, найкращий результат (${l.dur(maxOf(h.bestStreakMs, st.elapsed))}) збережеться."))
        },
        confirmButton = {
            Button({
                relapse = false
                Haptics.reject(view)
                Store.updateHabit(ctx, h.id) { it.copy(bestStreakMs = maxOf(it.bestStreakMs, System.currentTimeMillis() - it.quitAt), quitAt = System.currentTimeMillis(), attempts = it.attempts + 1) }
            }) { Text(l.s("Начать заново", "Почати знову")) }
        },
        dismissButton = {
            Row {
                TextButton({ relapse = false }) { Text(l.s("Отмена", "Скасувати")) }
                FilledTonalButton({ relapse = false; Haptics.reject(view); Store.updateHabit(ctx, h.id) { it.copy(slips = it.slips + System.currentTimeMillis()) } }) {
                    Text(l.s("Оступился", "Оступився")) }
            }
        },
    )
}

@Composable
private fun ProgressTab(h: Habit, now: Long) {
    val l = LocalL.current
    val e = Stats(h, now).elapsed
    val ms = h.t.milestones
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(l.s("Пройдено ${ms.count { it.ms <= e }} из ${ms.size} этапов", "Пройдено ${ms.count { it.ms <= e }} з ${ms.size} етапів"), style = MaterialTheme.typography.titleMedium)
        ms.forEachIndexed { i, m ->
            val prev = if (i == 0) 0L else ms[i - 1].ms
            val p = ((e - prev).toFloat() / (m.ms - prev)).coerceIn(0f, 1f)
            val done = e >= m.ms
            Card(Modifier.appear(i), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(
                containerColor = if (done) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                        val ap = animatedProgress(if (done) 1f else p)
                        CircularProgressIndicator(progress = { ap }, modifier = Modifier.fillMaxSize(), strokeWidth = 5.dp,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, gapSize = 0.dp)
                        if (done) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.primary)
                        else Text("${(p * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(l.s(m.titleRu, m.titleUk), style = MaterialTheme.typography.titleMedium)
                        Text(l.s(m.descRu, m.descUk), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (done) l.s("Достигнуто", "Досягнуто") else l.s("через ${l.dur(m.ms - e)}", "через ${l.dur(m.ms - e)}"),
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
        Text(l.s("Сроки примерные и у всех разные. Это не медицинская консультация.", "Терміни приблизні й у всіх різні. Це не медична консультація."),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Form body for configuring a habit; used in onboarding, add and edit. */
@Composable
fun HabitForm(h: Habit, currency: String, onChange: (Habit) -> Unit) {
    val l = LocalL.current
    val t = h.t
    var pickDate by remember { mutableStateOf(false) }
    var amount by remember(h.id) { mutableStateOf(numStr(h.amount)) }
    var pack by remember(h.id) { mutableStateOf(h.packSize.toString()) }
    var price by remember(h.id) { mutableStateOf(if (h.packPrice > 0) numStr(h.packPrice) else "") }
    var minutes by remember(h.id) { mutableStateOf(if (h.minutesPerUnit > 0) h.minutesPerUnit.toString() else "") }
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()
    val unit1 = if (l.uk) t.unitUk[2] else t.unitRu[2]
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (t.warnRu != null) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Row(Modifier.padding(14.dp)) {
                    Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(l.s(t.warnRu, t.warnUk ?: t.warnRu), color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (t.id == "custom") OutlinedTextField(h.customName, { onChange(h.copy(customName = it)) }, label = { Text(l.s("Название привычки", "Назва звички")) },
            singleLine = true, modifier = Modifier.fillMaxWidth())

        Text(l.s("Как бросаем", "Як кидаємо"), style = MaterialTheme.typography.titleSmall)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            SegmentedButton(!h.reducing, { onChange(h.copy(reduceWeeks = 0)) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(l.s("Сразу", "Одразу")) }
            SegmentedButton(h.reducing, { onChange(h.copy(reduceWeeks = if (h.reducing) h.reduceWeeks else 4)) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(l.s("Постепенно", "Поступово")) }
        }
        if (h.reducing) {
            Text(l.s("План: от текущего количества до нуля за ${h.reduceWeeks} нед. Каждый день лимит чуть ниже.",
                "План: від поточної кількості до нуля за ${h.reduceWeeks} тиж. Щодня ліміт трохи нижчий."), style = MaterialTheme.typography.bodyMedium)
            Slider(h.reduceWeeks.toFloat(), { onChange(h.copy(reduceWeeks = it.toInt())) }, valueRange = 1f..12f, steps = 10)
        }
        Text(if (h.reducing) l.s("Когда начинаем план?", "Коли починаємо план?") else l.s("Когда ты остановился?", "Коли ти зупинився?"), style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val isNow = System.currentTimeMillis() - h.quitAt < 2 * MIN
            FilterChip(isNow, { onChange(h.copy(quitAt = System.currentTimeMillis())) }, label = { Text(l.s("Прямо сейчас", "Просто зараз")) })
            FilterChip(!isNow, { pickDate = true }, label = { Text(if (isNow) l.s("Выбрать дату", "Обрати дату") else l.date(h.quitAt)) },
                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, null, Modifier.size(18.dp)) })
        }

        Text(l.s("Сколько было", "Скільки було"), style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(amount, { amount = it; num(it)?.let { v -> onChange(h.copy(amount = v)) } }, singleLine = true,
                label = { Text(unit1.replaceFirstChar { it.uppercase() }) }, isError = num(amount) == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            SingleChoiceSegmentedButtonRow {
                SegmentedButton(!h.perWeek, { onChange(h.copy(perWeek = false)) }, SegmentedButtonDefaults.itemShape(0, 2)) { Text(l.s("в день", "на день")) }
                SegmentedButton(h.perWeek, { onChange(h.copy(perWeek = true)) }, SegmentedButtonDefaults.itemShape(1, 2)) { Text(l.s("в неделю", "на тиждень")) }
            }
        }
        if (t.hasPack) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(pack, { pack = it; it.toIntOrNull()?.let { v -> onChange(h.copy(packSize = v.coerceAtLeast(1))) } }, singleLine = true,
                    label = { Text(l.s("Штук в пачке", "Штук у пачці")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                OutlinedTextField(price, { price = it; onChange(h.copy(packPrice = num(it) ?: 0.0)) }, singleLine = true, suffix = { Text(currency) },
                    label = { Text(l.s("Цена пачки", "Ціна пачки")) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            }
        } else {
            OutlinedTextField(price, { price = it; onChange(h.copy(packPrice = num(it) ?: 0.0, packSize = 1)) }, singleLine = true, suffix = { Text(currency) },
                label = { Text(l.s("Цена (1 ${t.unitRu[0]})", "Ціна (1 ${t.unitUk[0]})")) },
                supportingText = { Text(l.s("Оставь пустым, если бесплатно", "Залиш порожнім, якщо безкоштовно")) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
        }
        if (!t.unitsAreMinutes) OutlinedTextField(minutes, { minutes = it; onChange(h.copy(minutesPerUnit = it.toIntOrNull() ?: 0)) }, singleLine = true,
            label = { Text(l.s("Минут уходит на 1 раз", "Хвилин іде на 1 раз")) }, suffix = { Text(l.s("мин", "хв")) },
            supportingText = { Text(l.s("Чтобы считать возвращённое время", "Щоб рахувати повернутий час")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
        OutlinedTextField(h.reason, { onChange(h.copy(reason = it)) }, label = { Text(l.s("Моя причина", "Моя причина")) },
            placeholder = { Text(l.s("Ради здоровья и семьи", "Заради здоров'я та родини")) }, minLines = 2, modifier = Modifier.fillMaxWidth())
    }
    if (pickDate) DateTimePicker(h.quitAt, { pickDate = false }) { onChange(h.copy(quitAt = it)); pickDate = false }
}

@Composable
fun HabitEditScreen(d: AppData, h: Habit, onBack: () -> Unit, onDeleted: () -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var draft by remember(h.id) { mutableStateOf(h) }
    var del by remember { mutableStateOf(false) }
    Scaffold(topBar = {
        TopAppBar(title = { Text(h.title(l)) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
            actions = { TextButton({ Store.updateHabit(ctx, h.id) { draft }; onBack() }) { Text(l.s("Сохранить", "Зберегти")) } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            HabitForm(draft, d.currency) { draft = it }
            Spacer(Modifier.height(24.dp))
            OutlinedButton({ del = true }, colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error), modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Delete, null); Spacer(Modifier.width(8.dp)); Text(l.s("Удалить привычку", "Видалити звичку"))
            }
        }
    }
    if (del) AlertDialog(
        onDismissRequest = { del = false },
        title = { Text(l.s("Удалить «${h.title(l)}»?", "Видалити «${h.title(l)}»?")) },
        text = { Text(l.s("Весь прогресс по этой привычке будет удалён.", "Увесь прогрес цієї звички буде видалено.")) },
        confirmButton = { TextButton({ del = false; Store.update(ctx) { it.copy(habits = it.habits.filter { x -> x.id != h.id }) }; onDeleted() }) { Text(l.s("Удалить", "Видалити")) } },
        dismissButton = { TextButton({ del = false }) { Text(l.s("Отмена", "Скасувати")) } },
    )
}

@Composable
fun TypeGrid(selected: Set<String>, disabled: Set<String>, onClick: (String) -> Unit) {
    val l = LocalL.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 2) {
        TYPES.forEach { t ->
            val sel = t.id in selected; val dis = t.id in disabled
            val (src, press) = rememberPress()
            val view = haptic()
            Card(onClick = { Haptics.tick(view); onClick(t.id) }, enabled = !dis, interactionSource = src, modifier = Modifier.weight(1f).then(press), shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Row(Modifier.padding(12.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    HabitIcon(t, 40.dp,
                        if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer,
                        if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(l.s(t.ru, t.uk), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (dis) Icon(Icons.Rounded.Check, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
fun AddHabitScreen(d: AppData, onBack: () -> Unit, onAdded: (String) -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var draft by remember { mutableStateOf<Habit?>(null) }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(draft?.let { it.title(l) } ?: l.s("Новая привычка", "Нова звичка")) },
            navigationIcon = { IconButton({ if (draft != null) draft = null else onBack() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
            actions = {
                draft?.let { dr ->
                    TextButton({
                        val nh = dr.copy(id = java.util.UUID.randomUUID().toString().take(8))
                        Store.update(ctx) { it.copy(habits = it.habits + nh) }
                        onAdded(nh.id)
                    }) { Text(l.s("Добавить", "Додати")) }
                }
            },
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            val dr = draft
            if (dr == null) {
                Text(l.s("От чего хочешь избавиться?", "Від чого хочеш позбутися?"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                TypeGrid(emptySet(), d.habits.map { it.type }.filter { it != "custom" }.toSet()) { draft = Habit.newOf(it) }
            } else HabitForm(dr, d.currency) { draft = it }
        }
    }
}


/** The only part of the habit screen that ticks every second. */
@Composable
private fun HeroClock(h: Habit) {
    val now by rememberNow(1000L)
    val e = Stats(h, now).elapsed
    RollingText(String.format("%02d:%02d:%02d", (e % DAY) / HOUR, (e % HOUR) / MIN, (e % MIN) / 1000), MaterialTheme.typography.headlineSmall)
}
