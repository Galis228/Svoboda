@file:OptIn(ExperimentalMaterial3Api::class)

package com.quit.app

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.security.MessageDigest
import kotlin.random.Random

/** Navigation requests from tiles / widgets / notifications. */
object Nav { val pending = MutableStateFlow<String?>(null) }

fun sha(s: String): String = MessageDigest.getInstance("SHA-256").digest(("svoboda:" + s).toByteArray()).joinToString("") { "%02x".format(it) }

// ---------- Lock ----------

object Lock {
    val locked = MutableStateFlow(false)
    var backgroundAt = 0L
}

@Composable
fun LockScreen(d: AppData) {
    val l = LocalL.current
    val ctx = LocalContext.current
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    val view = haptic()
    val shake = remember { Animatable(0f) }
    fun tryBio() {
        if (!d.bio || Build.VERSION.SDK_INT < 28) return
        val act = ctx as? android.app.Activity ?: return
        runCatching {
            BiometricPrompt.Builder(ctx).setTitle(l.s("Вход в «Свободу»", "Вхід у «Свободу»"))
                .setNegativeButton(l.s("PIN-код", "PIN-код"), ctx.mainExecutor) { _, _ -> }
                .build().authenticate(CancellationSignal(), ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { Lock.locked.value = false }
                })
        }
    }
    LaunchedEffect(Unit) { tryBio() }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            if (sha(pin) == d.pinHash) Lock.locked.value = false else { error = true; Haptics.reject(view); shake.animateTo(0f, keyframes { durationMillis = 400; 24f at 50; -20f at 120; 14f at 200; -8f at 280 }); pin = "" }
        }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).systemBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Lock, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(12.dp))
        Text(if (error) l.s("Неверный PIN", "Невірний PIN") else l.s("Введи PIN-код", "Введи PIN-код"), style = MaterialTheme.typography.titleLarge,
            color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(20.dp))
        Row(Modifier.graphicsLayer { translationX = shake.value }, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(4) { i ->
                val sc by animateFloatAsState(if (i < pin.length) 1.25f else 1f, Bouncy, label = "dot")
                Box(Modifier.size(16.dp).graphicsLayer { scaleX = sc; scaleY = sc }.clip(CircleShape).background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest))
            }
        }
        Spacer(Modifier.height(32.dp))
        PinPad(onDigit = { if (pin.length < 4) { error = false; pin += it } }, onBack = { pin = pin.dropLast(1) },
            extra = if (d.bio && Build.VERSION.SDK_INT >= 28) ({ tryBio() }) else null)
    }
}

@Composable
fun PinPad(onDigit: (String) -> Unit, onBack: () -> Unit, extra: (() -> Unit)?) {
    val view = haptic()
    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("bio", "0", "del"))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        rows.forEach { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                r.forEach { k ->
                    val m = Modifier.size(72.dp).clip(CircleShape)
                    when (k) {
                        "bio" -> if (extra != null) Box(m.clickable { extra() }, contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Fingerprint, null, Modifier.size(32.dp)) } else Spacer(m)
                        "del" -> Box(m.clickable { onBack() }, contentAlignment = Alignment.Center) { Icon(Icons.AutoMirrored.Rounded.Backspace, null) }
                        else -> Box(m.background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable { Haptics.key(view); onDigit(k) }, contentAlignment = Alignment.Center) {
                            Text(k, style = MaterialTheme.typography.headlineSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SetPinDialog(onDismiss: () -> Unit, onSet: (String) -> Unit) {
    val l = LocalL.current
    var first by remember { mutableStateOf<String?>(null) }
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    LaunchedEffect(pin) {
        if (pin.length == 4) {
            delay(150)
            if (first == null) { first = pin; pin = "" }
            else if (first == pin) onSet(pin)
            else { error = true; first = null; pin = "" }
        }
    }
    AlertDialog(onDismissRequest = onDismiss, confirmButton = {}, dismissButton = { TextButton(onDismiss) { Text(l.s("Отмена", "Скасувати")) } },
        title = { Text(if (first == null) l.s("Придумай PIN-код", "Придумай PIN-код") else l.s("Повтори PIN-код", "Повтори PIN-код")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                if (error) Text(l.s("Коды не совпали, попробуй ещё раз", "Коди не збіглися, спробуй ще раз"), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(12.dp)) {
                    repeat(4) { i -> Box(Modifier.size(14.dp).clip(CircleShape).background(if (i < pin.length) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)) }
                }
                PinPad({ if (pin.length < 4) pin += it }, { pin = pin.dropLast(1) }, null)
            }
        })
}

// ---------- Share card ----------

fun shareCard(ctx: Context, d: AppData, h: Habit) {
    val l = L(d.lang == "uk")
    val st = Stats(h)
    val dark = (ctx.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES
    val scheme = if (d.accent == 0 && dynamicAvailable)
        (if (dark) androidx.compose.material3.dynamicDarkColorScheme(ctx) else androidx.compose.material3.dynamicLightColorScheme(ctx))
    else schemeFrom(accentOf(d.accent), dark)
    val w = 1080; val hh = 1350
    val bmp = Bitmap.createBitmap(w, hh, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val bg = Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), hh.toFloat(), scheme.primaryContainer.toArgb(), scheme.tertiaryContainer.toArgb(), Shader.TileMode.CLAMP) }
    c.drawRect(0f, 0f, w.toFloat(), hh.toFloat(), bg)
    val card = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = scheme.surface.toArgb() }
    c.drawRoundRect(RectF(80f, 160f, w - 80f, hh - 160f), 72f, 72f, card)
    fun text(s: String, y: Float, size: Float, col: Int, tf: Typeface) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col; textSize = size; typeface = tf; textAlign = Paint.Align.CENTER }
        c.drawText(s, w / 2f, y, p)
    }
    val bold = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    val reg = Typeface.create("sans-serif", Typeface.NORMAL)
    val inHours = st.days == 0L
    val n = if (inHours) st.elapsed / HOUR else st.days
    text(h.title(l), 330f, 64f, scheme.onSurfaceVariant.toArgb(), reg)
    text(n.toString(), 640f, 300f, scheme.primary.toArgb(), bold)
    text("${if (inHours) l.hours(n) else l.days(n)} ${h.without(l)}", 740f, 60f, scheme.onSurface.toArgb(), reg)
    var y = 880f
    if (h.unitCost > 0) { text(l.s("сэкономлено ${fmtMoney(st.money, d.currency)}", "заощаджено ${fmtMoney(st.money, d.currency)}"), y, 54f, scheme.onSurface.toArgb(), bold); y += 80f }
    if (!h.t.unitsAreMinutes && st.units >= 1) text("${fmtNum(st.units)} ${l.unit(h.t, st.units.toLong())} ${l.s(h.t.avoidedRu, h.t.avoidedUk)}", y, 44f, scheme.onSurfaceVariant.toArgb(), reg)
    text("Свобода", hh - 240f, 44f, scheme.primary.toArgb(), bold)
    val f = File(ctx.cacheDir, "share").apply { mkdirs() }.let { File(it, "svoboda.png") }
    f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    ctx.startActivity(Intent.createChooser(i, l.s("Поделиться", "Поділитися")))
}

// ---------- Confetti / new achievements ----------

private class Bit(var x: Float, var y: Float, val vx: Float, val vy: Float, val rot: Float, val color: Int, val w: Float)

@Composable
fun AchievementWatcher(d: AppData) {
    val l = LocalL.current
    val ctx = LocalContext.current
    val now by rememberNow(30_000L)
    val minute = now / 30_000
    val done = remember(d, minute) {
        d.habits.flatMap { h -> val st = Stats(h, now); achievements(h).filter { it.done(h, st) }.map { "${h.id}:${it.key}" to (h to it) } }
    }
    LaunchedEffect(d.seenInit) {
        if (!d.seenInit) Store.update(ctx) { it.copy(seenInit = true, seenAch = done.map { p -> p.first }.toSet()) }
    }
    if (!d.seenInit) return
    val fresh = done.filter { it.first !in d.seenAch }
    if (fresh.isEmpty()) return
    val view = haptic()
    LaunchedEffect(fresh.size) { Haptics.confirm(view) }
    val colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.error).map { it.toArgb() }
    val bits = remember(fresh.size) { List(90) { Bit(Random.nextFloat(), -Random.nextFloat() * 0.6f, (Random.nextFloat() - 0.5f) * 0.15f, 0.25f + Random.nextFloat() * 0.35f, Random.nextFloat() * 360, colors.random(), 8f + Random.nextFloat() * 10) } }
    val t by rememberInfiniteTransition(label = "c").animateFloat(0f, 1f, infiniteRepeatable(tween(3500, easing = LinearEasing)), label = "t")
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            bits.forEach { b ->
                val y = ((b.y + b.vy * t * 3.5f) % 1.2f) * size.height
                val x = (b.x + b.vx * t * 3.5f) * size.width
                rotate(b.rot + t * 720, Offset(x, y)) { drawRect(androidx.compose.ui.graphics.Color(b.color), Offset(x, y), Size(b.w, b.w * 0.5f)) }
            }
        }
        AlertDialog(
            onDismissRequest = { Store.update(ctx) { it.copy(seenAch = it.seenAch + fresh.map { p -> p.first }) } },
            icon = { Text("🎉", style = MaterialTheme.typography.displaySmall) },
            title = { Text(if (fresh.size == 1) l.s("Новая награда!", "Нова нагорода!") else l.s("Новые награды!", "Нові нагороди!")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    fresh.take(5).forEach { (_, p) ->
                        val (h, a) = p
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                Icon(painterResource(a.icon), null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(l.s(a.titleRu, a.titleUk), style = MaterialTheme.typography.titleMedium)
                                Text("${h.title(l)} · ${l.s(a.descRu, a.descUk)}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (fresh.size > 5) Text(l.s("и ещё ${fresh.size - 5}", "і ще ${fresh.size - 5}"))
                }
            },
            confirmButton = { Button({ Store.update(ctx) { it.copy(seenAch = it.seenAch + fresh.map { p -> p.first }) } }) { Text(l.s("Ура!", "Ура!")) } },
        )
    }
}

// ---------- Quick settings tiles ----------

class CravingTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply { state = Tile.STATE_INACTIVE; label = if (Store.read(this@CravingTile).lang == "uk") "Тягне" else "Тянет"; updateTile() }
    }

    override fun onClick() {
        val d = Store.read(this)
        val h = d.main()
        val i = Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (h != null) i.putExtra("craving", h.id)
        if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 7, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
        else @Suppress("DEPRECATION") startActivityAndCollapse(i)
    }
}

class WinTile : TileService() {
    override fun onStartListening() {
        val d = Store.read(this)
        val h = d.main()
        qsTile?.apply {
            state = if (h != null) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
            label = if (d.lang == "uk") "+1 перемога" else "+1 победа"
            if (Build.VERSION.SDK_INT >= 29) subtitle = h?.let { (if (d.lang == "uk") "Перемог: " else "Побед: ") + it.cravingsBeaten }
            updateTile()
        }
    }

    override fun onClick() {
        Store.load(this)
        val h = Store.state.value.main() ?: return
        Store.updateHabit(this, h.id) { it.copy(cravingsBeaten = it.cravingsBeaten + 1, logs = it.logs + CravingLog()) }
        val uk = Store.state.value.lang == "uk"
        Toast.makeText(this, if (uk) "Ще одна перемога над тягою!" else "Ещё одна победа над тягой!", Toast.LENGTH_SHORT).show()
        onStartListening()
    }
}
