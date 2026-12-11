package com.quit.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.os.Looper
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class LaunchTest {
    private fun prep(): AppData {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val now = System.currentTimeMillis()
        val d = AppData(onboarded = true, name = "Саша", accent = 1, habits = listOf(
            Habit(id = "s", type = "smoking", quitAt = now - 3 * DAY, amount = 15.0, packSize = 20, packPrice = 110.0)))
        ctx.getSharedPreferences("data", 0).edit().putString("json", d.toJson().toString()).commit()
        return d
    }

    private fun launch(extra: Pair<String, String>?, name: String) {
        prep()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val i = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        extra?.let { i.putExtra(it.first, it.second) }
        ActivityScenario.launch<MainActivity>(i).use { sc ->
            repeat(30) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100)) }
            sc.onActivity { a ->
                val v = a.window.decorView
                val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(b))
                FileOutputStream(File(System.getProperty("user.dir"), "../shots/launch_$name.png")).use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
            // second intent while running (onNewIntent path)
            sc.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("craving", "s")) }
            repeat(10) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100)) }
        }
    }

    @Test fun plain() = launch(null, "plain")
    @Test fun fromWidget() = launch("habit" to "s", "widget")
    @Test fun fromCravingWidget() = launch("craving" to "s", "craving")
    @Test fun fromShortcutWin() = launch("win" to "s", "win")
    @Test fun fromShortcutTab() = launch("nav" to "tab:1", "tab")
    @Test fun emptyHabit() = launch("habit" to "", "empty")
}
