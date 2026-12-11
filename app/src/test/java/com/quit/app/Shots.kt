package com.quit.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h860dp-xhdpi")
class Shots {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val out = File(System.getProperty("user.dir"), "../shots").apply { mkdirs() }
    private val now = System.currentTimeMillis()

    private fun sample(lang: String = "ru", accent: Int = 1) = AppData(
        onboarded = true, name = "Саша", currency = "₴", wishes = listOf(WishItem(name = "Наушники", price = 3000.0, emoji = "🎧"), WishItem(name = "Велосипед", price = 15000.0, emoji = "🚲"), WishItem(name = "Кроссовки", price = 2500.0, emoji = "👟", boughtAt = now - 5 * DAY)), accent = accent, lang = lang,
        habits = listOf(
            Habit(id = "s", type = "smoking", quitAt = now - 12 * DAY - 5 * HOUR - 17 * MIN, amount = 15.0, packSize = 20, packPrice = 110.0,
                minutesPerUnit = 5, reason = "Хочу снова бегать по утрам и не задыхаться", cravingsBeaten = 7, attempts = 2, bestStreakMs = 9 * DAY,
                slips = listOf(now - 4 * DAY), letter = "Привет! Помни, как тяжело было подниматься по лестнице.", letterOpenAt = now + 20 * DAY,
                logs = (0 until 26).map { i -> CravingLog(at = now - (i * 11 * HOUR) - (i % 5) * HOUR, intensity = 5 - (i % 4).coerceAtMost(3) - (if (i < 8) 1 else 0),
                    triggers = listOf(listOf("coffee"), listOf("stress", "work"), listOf("meal"), listOf("coffee", "company"), listOf("boredom"))[i % 5], beaten = i % 7 != 3) }),
            Habit(id = "a", type = "alcohol", quitAt = now - 41 * DAY, amount = 6.0, perWeek = true, packPrice = 80.0),
            Habit(id = "n", type = "nails", quitAt = now - 3 * DAY - 2 * HOUR, amount = 15.0, minutesPerUnit = 1),
        ),
    )

    @Before fun setup() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        appCtx = ctx
    }

    private fun show(d: AppData, dark: Boolean = false, content: @Composable () -> Unit) {
        Store.state.value = d
        ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("data", 0).edit().putString("json", d.toJson().toString()).commit()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalL provides L(d.lang == "uk")) {
                AppTheme(d, dark) { Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) { content() } }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
    }

    private fun snap(name: String) {
        rule.mainClock.advanceTimeBy(1200)
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun home() { val d = sample(); show(d) { MainTabs(d, 0, {}, SnackbarHostState(), {}, {}, {}, {}) }; snap("01_home") }
    @Test fun homeDark() { val d = sample(accent = 3); show(d, dark = true) { MainTabs(d, 0, {}, SnackbarHostState(), {}, {}, {}, {}) }; snap("02_home_dark_blue") }
    @Test fun habit() { val d = sample(); show(d) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }; snap("03_habit") }
    @Test fun progress() {
        val d = sample(); show(d) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }
        rule.onNodeWithText("Прогресс").performClick(); snap("04_progress")
    }
    @Test fun awards() {
        val d = sample(); show(d) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }
        rule.onNodeWithText("Награды").performClick(); snap("05_awards")
    }
    @Test fun profile() { val d = sample(); show(d) { MainTabs(d, 3, {}, SnackbarHostState(), {}, {}, {}, {}) }; snap("06_profile") }
    @Test fun wallet() { val d = sample(); show(d) { MainTabs(d, 1, {}, SnackbarHostState(), {}, {}, {}, {}) }; snap("17_wallet") }
    @Test fun wstyle() { val d = sample(); show(d) { WidgetStyleScreen(d) {} }; snap("18_wstyle") }
    @Test @Config(qualifiers = "+night") fun wstyleDark() { val d = sample(accent = 3); show(d, dark = true) { WidgetStyleScreen(d) {} }; snap("19_wstyle_dark") }
    @Test fun journal() {
        val d = sample(); show(d) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }
        rule.onNodeWithText("Дневник").performClick(); snap("20_journal")
    }
    @Test fun articles() {
        val d = sample(); show(d) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }
        rule.onNodeWithText("Статьи").performClick(); snap("21_articles")
    }
    @Test fun reduce() {
        val base = sample()
        val h = Habit(id = "r", type = "smoking", quitAt = startOfDay(now) - 9 * DAY, amount = 20.0, packSize = 20, packPrice = 110.0, reduceWeeks = 4,
            uses = (0..9).flatMap { dd -> (0 until (17 - dd)).map { k -> startOfDay(now) - dd * DAY + 8 * HOUR + k * 40 * MIN } }.filter { it < now - HOUR })
        val d = base.copy(habits = listOf(h))
        show(d) { HabitScreen(d, h, SnackbarHostState(), {}, {}, {}) }; snap("22_reduce")
        rule.onNodeWithText("Дневник").performClick(); snap("23_reduce_journal")
    }
    @Test fun lock() { val d = sample().copy(pinHash = sha("1234"), bio = true); show(d) { LockScreen(d) }; snap("24_lock") }
    @Test fun amoled() { val d = sample().copy(theme = 3, accent = 4); show(d, dark = true) { HabitScreen(d, d.habits[0], SnackbarHostState(), {}, {}, {}) }; snap("25_amoled") }
    @Test fun settings() { val d = sample(); show(d) { SettingsScreen(d, {}, {}) }; snap("07_settings") }
    @Test fun craving() { val d = sample(); show(d) { CravingScreen(d, d.habits[0]) {} }; snap("08_craving") }
    @Test fun edit() { val d = sample(); show(d) { HabitEditScreen(d, d.habits[1], {}, {}) }; snap("09_edit_alcohol") }
    @Test fun onboarding() {
        val d = AppData(); show(d) { Onboarding(d) }; snap("10_onb_1")
        rule.onNodeWithText("Далее").performClick(); rule.onNodeWithText("Курение").performClick(); rule.onNodeWithText("Соцсети").performClick(); snap("11_onb_2")
    }
    @Test fun ukrainian() { val d = sample(lang = "uk", accent = 5); show(d) { MainTabs(d, 0, {}, SnackbarHostState(), {}, {}, {}, {}) }; snap("12_home_uk_pink") }

    private fun renderWidget(ctx: Context, w: androidx.glance.appwidget.GlanceAppWidget, size: DpSize): Bitmap = runBlocking {
        val rv = w.compose(ctx, size = size)
        val v = rv.apply(ctx, FrameLayout(ctx))
        val dm = ctx.resources.displayMetrics
        val wp = (size.width.value * dm.density).toInt(); val hp = (size.height.value * dm.density).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(wp, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hp, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, wp, hp)
        val bmp = Bitmap.createBitmap(wp, hp, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val path = android.graphics.Path().apply { addRoundRect(0f, 0f, wp.toFloat(), hp.toFloat(), 28 * dm.density, 28 * dm.density, android.graphics.Path.Direction.CW) }
        c.clipPath(path); v.draw(c)
        bmp
    }

    @Test @Config(qualifiers = "+night")
    fun widgetStyles() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = sample(accent = 3)
        ctx.getSharedPreferences("data", 0).edit().putString("json", d.toJson().toString()).commit()
        val dm = ctx.resources.displayMetrics
        fun px(v: Int) = (v * dm.density).toInt()
        val names = listOf("1_krupnyi", "2_tonkii", "3_progress", "4_mono")
        for (st in 0..3) {
            WStyle.override = st
            val sheet = Bitmap.createBitmap(px(400), px(500), Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet); c.drawColor(0xFF2A2463.toInt())
            val items = listOf(
                Triple(TinyWidget(), DpSize(80.dp, 80.dp), 12 to 12), Triple(SlimWidget(), DpSize(270.dp, 80.dp), 116 to 12),
                Triple(SmallWidget(), DpSize(176.dp, 176.dp), 12 to 104), Triple(TinyWidget(), DpSize(176.dp, 176.dp), 212 to 104), Triple(WideWidget(), DpSize(376.dp, 170.dp), 12 to 292),
            )
            for ((w, size, pos) in items) c.drawBitmap(renderWidget(ctx, w, size), px(pos.first).toFloat(), px(pos.second).toFloat(), null)
            FileOutputStream(File(out, "w_style_${names[st]}.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        WStyle.override = null
    }

    @Test fun widgets() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val d = sample()
        ctx.getSharedPreferences("data", 0).edit().putString("json", d.toJson().toString()).commit()
        listOf(Triple(SmallWidget(), DpSize(170.dp, 170.dp), "13_widget_small"), Triple(WideWidget(), DpSize(360.dp, 170.dp), "14_widget_wide"), Triple(TinyWidget(), DpSize(70.dp, 70.dp), "15_widget_1x1"), Triple(SlimWidget(), DpSize(170.dp, 70.dp), "16_widget_2x1")).forEach { (w, size, name) ->
            val rv = w.compose(ctx, size = size)
            val parent = FrameLayout(ctx)
            val v = rv.apply(ctx, parent)
            val dm = ctx.resources.displayMetrics
            val wp = (size.width.value * dm.density).toInt(); val hp = (size.height.value * dm.density).toInt()
            v.measure(View.MeasureSpec.makeMeasureSpec(wp, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(hp, View.MeasureSpec.EXACTLY))
            v.layout(0, 0, wp, hp)
            val bmp = Bitmap.createBitmap(wp + 40, hp + 40, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp); c.drawColor(0xFF5B6E8C.toInt()); c.translate(20f, 20f); v.draw(c)
            FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
