@file:OptIn(ExperimentalMaterial3Api::class)

package com.quit.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.util.Calendar
import java.util.TimeZone

@Composable
fun rememberNow(periodMs: Long = 1000L): State<Long> = produceState(System.currentTimeMillis(), periodMs) {
    while (true) {
        value = System.currentTimeMillis()
        delay(periodMs - System.currentTimeMillis() % periodMs)
    }
}

@Composable
fun Avatar(d: AppData, size: Dp) {
    val ctx = LocalContext.current
    val bmp = remember(d.avatarFile, d.avatarVersion) {
        if (d.avatarFile) runCatching { BitmapFactory.decodeFile(File(ctx.filesDir, "avatar.jpg").path)?.asImageBitmap() }.getOrNull() else null
    }
    if (bmp != null) {
        Image(bmp, null, Modifier.size(size).clip(CircleShape), contentScale = ContentScale.Crop)
    } else {
        Box(Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            Text(d.avatarEmoji, fontSize = (size.value * 0.48f).sp)
        }
    }
}

fun saveAvatar(ctx: Context, uri: Uri): Boolean = runCatching {
    val cr = ctx.contentResolver
    val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o) }
    var sample = 1
    while (o.outWidth / sample > 1024 || o.outHeight / sample > 1024) sample *= 2
    var bmp = cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return false
    val rot = cr.openInputStream(uri)?.use {
        when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f; ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f; else -> 0f
        }
    } ?: 0f
    if (rot != 0f) bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rot) }, true)
    File(ctx.filesDir, "avatar.jpg").outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    true
}.getOrDefault(false)

@Composable
fun HabitIcon(t: HabitType, size: Dp = 44.dp, container: Color = MaterialTheme.colorScheme.secondaryContainer, content: Color = MaterialTheme.colorScheme.onSecondaryContainer) {
    Box(Modifier.size(size).clip(CircleShape).background(container), contentAlignment = Alignment.Center) {
        Icon(painterResource(t.icon), null, Modifier.size(size * 0.5f), tint = content)
    }
}

@Composable
fun StatCard(icon: Int, value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Spacer(Modifier.height(12.dp))
            Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 4.dp))
}

@Composable
fun NumberDialog(title: String, initial: String, decimal: Boolean, onDismiss: () -> Unit, onOk: (Double) -> Unit) {
    val l = LocalL.current
    var text by remember { mutableStateOf(initial) }
    val v = text.replace(',', '.').toDoubleOrNull()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(text, { text = it }, singleLine = true, isError = v == null || v < 0,
                keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number))
        },
        confirmButton = { TextButton({ if (v != null && v >= 0) onOk(v) }, enabled = v != null && v >= 0) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
    )
}

fun numStr(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()

private fun localToUtcMidnight(ms: Long): Long {
    val c = Calendar.getInstance().apply { timeInMillis = ms }
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear(); set(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
    }.timeInMillis
}

@Composable
fun DateTimePicker(initial: Long, onDismiss: () -> Unit, onDone: (Long) -> Unit) {
    val l = LocalL.current
    var step by remember { mutableIntStateOf(0) }
    val cal = remember { Calendar.getInstance().apply { timeInMillis = initial } }
    val dateState = rememberDatePickerState(
        initialSelectedDateMillis = localToUtcMidnight(initial),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis()
        },
    )
    val timeState = rememberTimePickerState(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), is24Hour = true)
    if (step == 0) {
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = { TextButton({ step = 1 }) { Text(l.s("Далее", "Далі")) } },
            dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
        ) { DatePicker(dateState) }
    } else {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(l.s("Время", "Час")) },
            text = { TimePicker(timeState) },
            confirmButton = {
                TextButton({
                    val u = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = dateState.selectedDateMillis ?: localToUtcMidnight(initial) }
                    val res = Calendar.getInstance().apply {
                        clear(); set(u.get(Calendar.YEAR), u.get(Calendar.MONTH), u.get(Calendar.DAY_OF_MONTH), timeState.hour, timeState.minute)
                    }.timeInMillis
                    onDone(minOf(res, System.currentTimeMillis()))
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
        )
    }
}

@Composable
fun TimeOfDayPicker(hour: Int, minute: Int, onDismiss: () -> Unit, onDone: (Int, Int) -> Unit) {
    val l = LocalL.current
    val st = rememberTimePickerState(hour, minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(l.s("Время напоминания", "Час нагадування")) },
        text = { TimePicker(st) },
        confirmButton = { TextButton({ onDone(st.hour, st.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
    )
}

@Composable
fun ProgressBar(p: Float, modifier: Modifier = Modifier) {
    val ap = animatedProgress(p)
    LinearProgressIndicator(
        progress = { ap },
        modifier = modifier.fillMaxWidth().height(8.dp),
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        gapSize = 4.dp,
        drawStopIndicator = {},
    )
}

/** next milestone for a habit, or null if all reached */
fun nextMilestone(h: Habit, now: Long): Milestone? {
    val e = Stats(h, now).elapsed
    return h.t.milestones.firstOrNull { it.ms > e }
}

fun prevMilestoneMs(h: Habit, now: Long): Long {
    val e = Stats(h, now).elapsed
    return h.t.milestones.lastOrNull { it.ms <= e }?.ms ?: 0L
}
