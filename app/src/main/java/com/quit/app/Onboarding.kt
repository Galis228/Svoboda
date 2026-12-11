@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun Onboarding(d: AppData) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(d.name) }
    var currency by remember { mutableStateOf(d.currency) }
    var picked by remember { mutableStateOf(listOf<String>()) }
    val drafts = remember { mutableStateMapOf<String, Habit>() }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    val total = 2 + picked.size
    val canNext = when (step) { 1 -> picked.isNotEmpty(); else -> true }
    BackHandler(step > 0) { step-- }

    fun finish() {
        val habits = picked.map { drafts[it] ?: Habit.newOf(it) }
        Store.update(ctx) { it.copy(onboarded = true, name = name.trim(), currency = currency, habits = habits) }
        if (Build.VERSION.SDK_INT >= 33) perm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(bottomBar = {
        Column(Modifier.navigationBarsPadding().padding(16.dp)) {
            LinearProgressIndicator(progress = { (step + 1f) / total }, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            Row {
                if (step > 0) TextButton({ step-- }) { Text(l.s("Назад", "Назад")) }
                Spacer(Modifier.weight(1f))
                Button({ if (step >= total - 1) finish() else step++ }, enabled = canNext) {
                    Text(if (step >= total - 1) l.s("Начать", "Почати") else l.s("Далее", "Далі"))
                }
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
            when {
                step == 0 -> {
                    Spacer(Modifier.height(24.dp))
                    Box(Modifier.size(112.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).align(Alignment.CenterHorizontally),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_spa), null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(l.s("Свобода от вредных привычек", "Свобода від шкідливих звичок"), style = MaterialTheme.typography.headlineMedium,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text(l.s("Считай дни, деньги и победы. Следи, как восстанавливается здоровье.", "Рахуй дні, гроші й перемоги. Стеж, як відновлюється здоров'я."),
                        style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(28.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(d.lang == "ru", { Store.update(ctx) { it.copy(lang = "ru") } }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Русский") }
                        SegmentedButton(d.lang == "uk", { Store.update(ctx) { it.copy(lang = "uk") } }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Українська") }
                    }
                    Spacer(Modifier.height(16.dp))
                    OutlinedTextField(name, { name = it }, label = { Text(l.s("Как тебя зовут?", "Як тебе звати?")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                    Text(l.s("Валюта", "Валюта"), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CURRENCIES.forEach { c -> FilterChip(currency == c, { currency = c }, label = { Text(c) }) }
                    }
                }
                step == 1 -> {
                    Text(l.s("От чего хочешь избавиться?", "Від чого хочеш позбутися?"), style = MaterialTheme.typography.headlineSmall)
                    Text(l.s("Можно выбрать несколько. Добавить другие можно потом.", "Можна обрати кілька. Додати інші можна потім."),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    TypeGrid(picked.toSet(), emptySet()) { id -> picked = if (id in picked) picked - id else picked + id }
                }
                else -> {
                    val id = picked[step - 2]
                    val h = drafts.getOrPut(id) { Habit.newOf(id) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HabitIcon(h.t, 48.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(h.title(l), style = MaterialTheme.typography.headlineSmall)
                    }
                    Spacer(Modifier.height(16.dp))
                    key(id) { HabitForm(h, currency) { drafts[id] = it } }
                }
            }
        }
    }
}
