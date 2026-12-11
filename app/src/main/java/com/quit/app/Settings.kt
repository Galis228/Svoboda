@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.io.File

val CURRENCIES = listOf("₴", "₽", "$", "€", "zł", "₸", "Br", "₾", "£")

@Composable
private fun Item(icon: ImageVector, title: String, sub: String? = null, trailing: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = sub?.let { { Text(it) } },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = trailing,
        modifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
    )
}

@Composable
private fun <T> ChoiceDialog(title: String, options: List<Pair<T, String>>, selected: T, onDismiss: () -> Unit, onPick: (T) -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text(title) }, confirmButton = {},
        dismissButton = { TextButton(onDismiss) { Text(LocalL.current.s("Отмена", "Скасувати")) } },
        text = {
            Column {
                options.forEach { (v, label) ->
                    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).selectable(v == selected) { onPick(v) }.padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(v == selected, null); Spacer(Modifier.width(12.dp)); Text(label)
                    }
                }
            }
        })
}

@Composable
fun SettingsScreen(d: AppData, onBack: () -> Unit, onWidgetStyle: () -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var dlg by remember { mutableStateOf<String?>(null) }
    var exactOk by remember { mutableStateOf(Notify.canExact(ctx)) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) { exactOk = Notify.canExact(ctx); Store.refreshOutside(ctx.applicationContext) }
        }
        lifecycle.addObserver(obs); onDispose { lifecycle.removeObserver(obs) }
    }
    fun upd(f: (AppData) -> AppData) = Store.update(ctx, f)

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun ensureNotif() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching { ctx.contentResolver.openOutputStream(uri)?.use { it.write(d.toJson().toString(2).toByteArray()) } }.isSuccess
            Toast.makeText(ctx, if (ok) l.s("Данные сохранены", "Дані збережено") else l.s("Не получилось сохранить", "Не вдалося зберегти"), Toast.LENGTH_SHORT).show()
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val nd = runCatching { ctx.contentResolver.openInputStream(uri)?.use { AppData.fromJson(JSONObject(it.readBytes().decodeToString())) } }.getOrNull()
            if (nd != null && nd.habits.isNotEmpty()) {
                upd { nd.copy(onboarded = true, avatarFile = it.avatarFile, avatarVersion = it.avatarVersion) }
                Toast.makeText(ctx, l.s("Данные загружены", "Дані завантажено"), Toast.LENGTH_SHORT).show()
            } else Toast.makeText(ctx, l.s("Файл не подходит", "Файл не підходить"), Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(l.s("Настройки", "Налаштування")) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle(l.s("Оформление", "Оформлення"))
            Item(Icons.Rounded.DarkMode, l.s("Тема", "Тема"),
                themeNames(l)[d.theme]) { dlg = "theme" }
            ListItem(
                headlineContent = { Text(l.s("Цвет", "Колір")) },
                supportingContent = {
                    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ACCENTS.forEachIndexed { i, a ->
                            if (i == 0 && !dynamicAvailable) return@forEachIndexed
                            val sel = d.accent == i || (d.accent == 0 && !dynamicAvailable && i == 1)
                            val c = if (i == 0) MaterialTheme.colorScheme.primary.takeIf { d.accent == 0 } ?: schemeFrom(a, false).primary
                            else schemeFrom(a, false).primary
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(44.dp).clip(CircleShape).background(c)
                                    .then(if (sel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                    .clickable { upd { it.copy(accent = i) } }, contentAlignment = Alignment.Center) {
                                    if (i == 0) Icon(Icons.Rounded.Wallpaper, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                                    else if (sel) Icon(Icons.Rounded.Check, null, tint = MaterialTheme.colorScheme.surface)
                                }
                                Text(l.s(a.ru, a.uk), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                },
                leadingContent = { Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface),
            )
            Item(Icons.Rounded.Widgets, l.s("Стиль виджетов", "Стиль віджетів"), widgetStyleNames(l)[d.widgetStyle]) { onWidgetStyle() }
            Item(Icons.Rounded.Language, l.s("Язык", "Мова"), if (d.lang == "uk") "Українська" else "Русский") { dlg = "lang" }
            Item(Icons.Rounded.Payments, l.s("Валюта", "Валюта"), d.currency) { dlg = "cur" }

            if (d.habits.size > 1) Item(Icons.Rounded.Star, l.s("Основная привычка", "Основна звичка"),
                (d.main()?.title(l) ?: "") + l.s(" · для плиток в шторке", " · для плиток у шторці")) { dlg = "main" }

            SectionTitle(l.s("Защита", "Захист"))
            Item(Icons.Rounded.Lock, l.s("Вход по PIN-коду", "Вхід за PIN-кодом"), l.s("Спрашивать код при открытии", "Питати код при відкритті"),
                trailing = { HSwitch(d.pinHash.isNotEmpty(), { v -> if (v) dlg = "pin" else upd { it.copy(pinHash = "", bio = false) } }) })
            if (d.pinHash.isNotEmpty() && Build.VERSION.SDK_INT >= 28) Item(Icons.Rounded.Fingerprint, l.s("Вход по отпечатку", "Вхід за відбитком"),
                l.s("Вместо кода, если доступно", "Замість коду, якщо доступно"),
                trailing = { HSwitch(d.bio, { v -> upd { it.copy(bio = v) } }) })

            SectionTitle(l.s("Уведомления", "Сповіщення"))
            Item(Icons.Rounded.EmojiEvents, l.s("Новые этапы и награды", "Нові етапи й нагороди"), l.s("Сообщать, когда что-то достигнуто", "Повідомляти, коли щось досягнуто"),
                trailing = { HSwitch(d.notifyAchievements, { v -> if (v) ensureNotif(); upd { it.copy(notifyAchievements = v) } }) })
            Item(Icons.Rounded.WbSunny, l.s("Ежедневная поддержка", "Щоденна підтримка"), l.s("Короткое сообщение с прогрессом", "Коротке повідомлення з прогресом"),
                trailing = { HSwitch(d.notifyDaily, { v -> if (v) ensureNotif(); upd { it.copy(notifyDaily = v) } }) })
            if (d.notifyDaily) Item(Icons.Rounded.Schedule, l.s("Время напоминания", "Час нагадування"), String.format("%02d:%02d", d.dailyHour, d.dailyMinute)) { dlg = "hour" }
            if ((d.notifyDaily || d.notifyAchievements) && !exactOk) Item(Icons.Rounded.AlarmOn, l.s("Разрешить точное время", "Дозволити точний час"),
                l.s("Без этого Android может присылать уведомления с опозданием", "Без цього Android може надсилати сповіщення із запізненням")) {
                if (Build.VERSION.SDK_INT >= 31) runCatching {
                    ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + ctx.packageName)))
                }
            }

            SectionTitle(l.s("Данные", "Дані"))
            Item(Icons.Rounded.Upload, l.s("Экспорт в файл", "Експорт у файл"), l.s("Резервная копия всех привычек", "Резервна копія всіх звичок")) { exporter.launch("svoboda-backup.json") }
            Item(Icons.Rounded.Download, l.s("Импорт из файла", "Імпорт із файлу")) { importer.launch(arrayOf("application/json", "*/*")) }
            Item(Icons.Rounded.DeleteForever, l.s("Сбросить всё", "Скинути все"), l.s("Удалить все данные и начать сначала", "Видалити всі дані й почати спочатку")) { dlg = "reset" }

            SectionTitle(l.s("О приложении", "Про застосунок"))
            Item(Icons.Rounded.Info, "Свобода 0.7.3", l.s("Все данные хранятся только на этом телефоне", "Усі дані зберігаються лише на цьому телефоні"))
            Spacer(Modifier.height(24.dp))
        }
    }

    when (dlg) {
        "theme" -> ChoiceDialog(l.s("Тема", "Тема"), themeNames(l).mapIndexed { i, n -> i to n },
            d.theme, { dlg = null }) { v -> upd { it.copy(theme = v) }; dlg = null }
        "pin" -> SetPinDialog({ dlg = null }) { p -> upd { it.copy(pinHash = sha(p)) }; dlg = null }
        "main" -> ChoiceDialog(l.s("Основная привычка", "Основна звичка"), d.habits.map { it.id to it.title(l) }, d.main()?.id ?: "", { dlg = null }) { v ->
            upd { it.copy(mainHabit = v) }; dlg = null }
        "wstyle" -> ChoiceDialog(l.s("Стиль виджетов", "Стиль віджетів"), widgetStyleNames(l).mapIndexed { i, n -> i to n }, d.widgetStyle, { dlg = null }) { v -> upd { it.copy(widgetStyle = v) }; dlg = null }
        "lang" -> ChoiceDialog(l.s("Язык", "Мова"), listOf("ru" to "Русский", "uk" to "Українська"), d.lang, { dlg = null }) { v ->
            upd { it.copy(lang = v) }; dlg = null
            if (Build.VERSION.SDK_INT >= 33) runCatching { ctx.getSystemService(android.app.LocaleManager::class.java).applicationLocales = android.os.LocaleList.forLanguageTags(v) }
        }
        "cur" -> ChoiceDialog(l.s("Валюта", "Валюта"), CURRENCIES.map { it to it }, d.currency, { dlg = null }) { v -> upd { it.copy(currency = v) }; dlg = null }
        "hour" -> TimeOfDayPicker(d.dailyHour, d.dailyMinute, { dlg = null }) { hh, mm -> upd { it.copy(dailyHour = hh, dailyMinute = mm) }; dlg = null }
        "reset" -> AlertDialog(onDismissRequest = { dlg = null },
            title = { Text(l.s("Сбросить всё?", "Скинути все?")) },
            text = { Text(l.s("Привычки, прогресс и профиль будут удалены без возможности восстановления.", "Звички, прогрес і профіль буде видалено без можливості відновлення.")) },
            confirmButton = { TextButton({ File(ctx.filesDir, "avatar.jpg").delete(); upd { AppData(lang = it.lang) }; dlg = null; onBack() }) { Text(l.s("Сбросить", "Скинути")) } },
            dismissButton = { TextButton({ dlg = null }) { Text(l.s("Отмена", "Скасувати")) } })
    }
}

fun widgetStyleNames(l: L) = listOf(l.s("Крупный", "Великий"), l.s("Тонкий", "Тонкий"), l.s("С прогрессом", "З прогресом"), l.s("Моно", "Моно"))

fun themeNames(l: L) = listOf(l.s("Как в системе", "Як у системі"), l.s("Светлая", "Світла"), l.s("Тёмная", "Темна"), l.s("Чёрная (AMOLED)", "Чорна (AMOLED)"))

@Composable
fun HSwitch(checked: Boolean, onChange: (Boolean) -> Unit) {
    val v = haptic()
    Switch(checked, { Haptics.toggle(v, it); onChange(it) },
        thumbContent = if (checked) ({ Icon(Icons.Rounded.Check, null, Modifier.size(SwitchDefaults.IconSize)) }) else null)
}
