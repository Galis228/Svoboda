package com.quit.app

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

object CrashLog {
    fun file(ctx: Context) = File(ctx.filesDir, "last_crash.txt")
    private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                file(ctx).writeText("Svoboda ${runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()}, " +
                    "Android ${android.os.Build.VERSION.RELEASE} (${android.os.Build.MODEL})\n\n" + e.stackTraceToString().take(6000))
            }
            prev?.uncaughtException(t, e)
        }
    }
}

@Composable
fun CrashDialog() {
    val ctx = LocalContext.current
    val l = LocalL.current
    var text by remember { mutableStateOf(runCatching { CrashLog.file(ctx).takeIf { it.exists() }?.readText() }.getOrNull()) }
    val t = text ?: return
    fun close() { CrashLog.file(ctx).delete(); text = null }
    AlertDialog(onDismissRequest = ::close,
        title = { Text(l.s("Приложение закрылось с ошибкой", "Застосунок закрився з помилкою")) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(l.s("Перешли этот отчёт разработчику, чтобы ошибку исправили.", "Перешли цей звіт розробнику, щоб помилку виправили."))
                Text(t, fontFamily = FontFamily.Monospace, fontSize = 10.sp, modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()))
            }
        },
        confirmButton = {
            TextButton({
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), null))
                close()
            }) { Text(l.s("Поделиться", "Поділитися")) }
        },
        dismissButton = { TextButton(::close) { Text(l.s("Закрыть", "Закрити")) } })
}
