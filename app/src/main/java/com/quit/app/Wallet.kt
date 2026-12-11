@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val WISH_EMOJI = listOf("🎁", "🎧", "📱", "💻", "🎮", "👟", "👕", "⌚", "📷", "🚲", "🛴", "✈️", "🏖️", "🎸", "📚", "🪴", "🛋️", "🍽️", "💍", "🚗")

/** days until balance reaches price, or null if never (no savings per day) */
fun daysToAfford(d: AppData, w: WishItem, now: Long): Double? {
    val left = w.price - balance(d, now)
    if (left <= 0) return 0.0
    val perDay = totalMoneyPerDay(d)
    return if (perDay > 0) left / perDay else null
}

@Composable
private fun WishIcon(e: String, size: Int = 48) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        Text(e, style = if (size >= 48) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun WalletPreview(d: AppData, now: Long, onClick: () -> Unit) {
    val l = LocalL.current
    val bal = balance(d, now)
    val w = d.wishes.filter { !it.bought }.minByOrNull { it.price - bal } ?: return
    val p = (bal / w.price).toFloat()
    Card(onClick = onClick, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(w.emoji, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.width(10.dp))
                Text(w.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${(p.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(10.dp))
            ProgressBar(p)
            Spacer(Modifier.height(6.dp))
            Text(leftText(d, w, now, l), style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun leftText(d: AppData, w: WishItem, now: Long, l: L): String {
    val left = w.price - balance(d, now)
    if (left <= 0) return l.s("Денег хватает — можно покупать!", "Грошей вистачає — можна купувати!")
    val days = daysToAfford(d, w, now)
    return l.s("Осталось ${fmtMoney(left, d.currency)}", "Залишилось ${fmtMoney(left, d.currency)}") +
        if (days != null) l.s(" · ещё ~${Math.ceil(days).toLong()} ${l.days(Math.ceil(days).toLong())}", " · ще ~${Math.ceil(days).toLong()} ${l.days(Math.ceil(days).toLong())}") else ""
}

@Composable
fun WalletTab(d: AppData) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val now by rememberNow(5_000L)
    var edit by remember { mutableStateOf<WishItem?>(null) }
    var buy by remember { mutableStateOf<WishItem?>(null) }
    val view = haptic()
    val bal = balance(d, now)
    val active = d.wishes.filter { !it.bought }.sortedBy { it.price }
    val bought = d.wishes.filter { it.bought }.sortedByDescending { it.boughtAt }

    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(20.dp)) {
                    Text(l.s("Баланс", "Баланс"), style = MaterialTheme.typography.labelLarge)
                    RollingText(fmtMoney(bal.coerceAtLeast(0.0), d.currency), MaterialTheme.typography.displaySmall, FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    val perDay = totalMoneyPerDay(d)
                    if (perDay > 0) Text(l.s("+${fmtMoney(perDay, d.currency)} в день · +${fmtMoney(perDay * 30, d.currency)} в месяц",
                        "+${fmtMoney(perDay, d.currency)} на день · +${fmtMoney(perDay * 30, d.currency)} на місяць"), style = MaterialTheme.typography.bodyMedium)
                    Text(l.s("Сэкономлено ${fmtMoney(totalMoney(d, now), d.currency)} · потрачено на цели ${fmtMoney(spent(d), d.currency)}",
                        "Заощаджено ${fmtMoney(totalMoney(d, now), d.currency)} · витрачено на цілі ${fmtMoney(spent(d), d.currency)}"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                }
            }
        }
        if (active.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🎯", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(8.dp))
                Text(l.s("Добавь вещь, на которую хочешь накопить. Деньги, которые ты не тратишь на привычки, пойдут на неё.",
                    "Додай річ, на яку хочеш накопичити. Гроші, які ти не витрачаєш на звички, підуть на неї."),
                    textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else item { Text(l.s("Цели", "Цілі"), style = MaterialTheme.typography.titleMedium) }
        items(active, key = { it.id }) { w ->
            val p = (bal / w.price).toFloat()
            val ready = bal >= w.price
            Card(Modifier.animateItem().appear(active.indexOf(w) + 1), shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(
                containerColor = if (ready) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WishIcon(w.emoji)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(w.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(fmtMoney(w.price, d.currency), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${(p.coerceIn(0f, 1f) * 100).toInt()}%", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                        IconButton({ edit = w }) { Icon(Icons.Rounded.Edit, l.s("Изменить", "Змінити")) }
                    }
                    Spacer(Modifier.height(12.dp))
                    ProgressBar(p)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(leftText(d, w, now, l), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        if (ready) FilledTonalButton({ buy = w }) {
                            Icon(Icons.Rounded.ShoppingBag, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(l.s("Купил", "Купив"))
                        }
                    }
                }
            }
        }
        if (bought.isNotEmpty()) {
            item { Text(l.s("Куплено", "Куплено"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
            items(bought, key = { "b" + it.id }) { w ->
                ListItem(
                    headlineContent = { Text(w.name) },
                    supportingContent = { Text(l.dateShort(w.boughtAt)) },
                    leadingContent = { WishIcon(w.emoji, 40) },
                    trailingContent = { Text(fmtMoney(w.price, d.currency), style = MaterialTheme.typography.titleSmall) },
                    modifier = Modifier.animateItem().clip(MaterialTheme.shapes.large).clickable { edit = w },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                )
            }
        }
    }
    edit?.let { w -> WishDialog(d, w) { edit = null } }
    buy?.let { w ->
        AlertDialog(onDismissRequest = { buy = null },
            icon = { Text(w.emoji, style = MaterialTheme.typography.headlineMedium) },
            title = { Text(l.s("Поздравляем!", "Вітаємо!")) },
            text = { Text(l.s("«${w.name}» куплено на деньги, которые раньше ушли бы на привычки. ${fmtMoney(w.price, d.currency)} спишется с баланса.",
                "«${w.name}» куплено за гроші, які раніше пішли б на звички. ${fmtMoney(w.price, d.currency)} спишеться з балансу.")) },
            confirmButton = { Button({ Haptics.confirm(view); Store.update(ctx) { it.copy(wishes = it.wishes.map { x -> if (x.id == w.id) x.copy(boughtAt = System.currentTimeMillis()) else x }) }; buy = null }) {
                Text(l.s("Купил", "Купив")) } },
            dismissButton = { TextButton({ buy = null }) { Text(l.s("Ещё нет", "Ще ні")) } })
    }
}

@Composable
fun WishDialog(d: AppData, w: WishItem?, onDismiss: () -> Unit) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(w?.name ?: "") }
    var price by remember { mutableStateOf(w?.let { numStr(it.price) } ?: "") }
    var emoji by remember { mutableStateOf(w?.emoji ?: "🎁") }
    val pv = price.replace(',', '.').toDoubleOrNull()
    val ok = name.isNotBlank() && pv != null && pv > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (w == null) l.s("Новая цель", "Нова мета") else l.s("Цель", "Мета")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text(l.s("Что хочешь купить", "Що хочеш купити")) }, singleLine = true,
                    placeholder = { Text(l.s("Наушники", "Навушники")) })
                OutlinedTextField(price, { price = it }, label = { Text(l.s("Цена", "Ціна")) }, singleLine = true, suffix = { Text(d.currency) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WISH_EMOJI.forEach { e ->
                        Box(Modifier.size(40.dp).clip(CircleShape)
                            .background(if (e == emoji) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { emoji = e }, contentAlignment = Alignment.Center) { Text(e) }
                    }
                }
                if (w != null) Row {
                    if (w.bought) TextButton({
                        Store.update(ctx) { it.copy(wishes = it.wishes.map { x -> if (x.id == w.id) x.copy(boughtAt = 0) else x }) }; onDismiss()
                    }) { Text(l.s("Вернуть в цели", "Повернути в цілі")) }
                    TextButton({ Store.update(ctx) { it.copy(wishes = it.wishes.filter { x -> x.id != w.id }) }; onDismiss() },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(l.s("Удалить", "Видалити")) }
                }
            }
        },
        confirmButton = {
            TextButton({
                val item = (w ?: WishItem()).copy(name = name.trim(), price = pv ?: 0.0, emoji = emoji)
                Store.update(ctx) { st -> st.copy(wishes = if (w == null) st.wishes + item else st.wishes.map { if (it.id == w.id) item else it }) }
                onDismiss()
            }, enabled = ok) { Text(l.s("Сохранить", "Зберегти")) }
        },
        dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
    )
}
