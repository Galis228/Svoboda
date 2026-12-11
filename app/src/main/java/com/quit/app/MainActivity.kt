@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.quit.app

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.graphics.Color as AColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.outlined.*
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        splash.setOnExitAnimationListener { p ->
            // When launched from a widget, shortcut or notification, Android may show a splash without an icon:
            // accessing iconView then throws, so every step here is guarded.
            try {
                val icon: android.view.View? = runCatching { p.iconView }.getOrNull()
                icon?.animate()?.scaleX(1.6f)?.scaleY(1.6f)?.alpha(0f)?.setDuration(380)
                    ?.setInterpolator(android.view.animation.PathInterpolator(0.3f, 0f, 0.8f, 0.15f))?.start()
                p.view.animate().alpha(0f).setStartDelay(if (icon != null) 160 else 0).setDuration(250)
                    .withEndAction { runCatching { p.remove() } }.start()
            } catch (e: Throwable) {
                runCatching { p.remove() }
            }
        }
        super.onCreate(savedInstanceState)
        CrashLog.install(applicationContext)
        syncSystemLocale()
        appCtx = applicationContext
        val d0 = Store.load(this)
        if (d0.pinHash.isNotEmpty() && savedInstanceState == null) Lock.locked.value = true
        handleIntent(intent)
        Notify.channels(this)
        setContent {
            val d by Store.state.collectAsState()
            val dark = when (d.theme) { 1 -> false; 2, 3 -> true; else -> isSystemInDarkTheme() }
            val locked by Lock.locked.collectAsState()
            LaunchedEffect(dark) {
                val st = if (dark) SystemBarStyle.dark(AColor.TRANSPARENT) else SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT)
                enableEdgeToEdge(st, st)
            }
            CompositionLocalProvider(LocalL provides L(d.lang == "uk")) {
                AppTheme(d, dark) {
                    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                        if (!d.onboarded) Onboarding(d)
                        else if (locked && d.pinHash.isNotEmpty()) LockScreen(d)
                        else { Root(d); AchievementWatcher(d) }
                        CrashDialog()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: android.content.Intent?) {
        i?.getStringExtra("craving")?.let { Nav.pending.value = "craving:$it" }
        i?.getStringExtra("habit")?.let { Nav.pending.value = "habit:$it" }
        i?.getStringExtra("nav")?.let { Nav.pending.value = it }
        i?.getStringExtra("win")?.let { id -> winFor(this, id); i.removeExtra("win") }
    }

    /** Android 13+: take the per-app language chosen in system settings. */
    private fun syncSystemLocale() {
        if (android.os.Build.VERSION.SDK_INT < 33) return
        val lm = getSystemService(android.app.LocaleManager::class.java) ?: return
        val loc = lm.applicationLocales
        if (!loc.isEmpty) {
            val lang = loc[0].language
            val d = Store.read(this)
            if ((lang == "ru" || lang == "uk") && lang != d.lang) { Store.state.value = d; Store.update(this) { it.copy(lang = lang) } }
        }
    }

    override fun onStop() {
        super.onStop()
        Lock.backgroundAt = System.currentTimeMillis()
    }

    override fun onStart() {
        super.onStart()
        if (Store.state.value.pinHash.isNotEmpty() && Lock.backgroundAt > 0 && System.currentTimeMillis() - Lock.backgroundAt > 30_000) Lock.locked.value = true
    }

    override fun onResume() {
        super.onResume()
        Store.refreshOutside(applicationContext)
    }
}

@Composable
fun Root(d: AppData) {
    var screen by rememberSaveable { mutableStateOf("main") }
    var habitId by rememberSaveable { mutableStateOf<String?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }
    var pendingMsg by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pendingMsg) { pendingMsg?.let { snack.showSnackbar(it); pendingMsg = null } }

    fun go(s: String, id: String? = habitId) { screen = s; habitId = id }
    val back: () -> Unit = {
        screen = when (screen) { "craving", "edit" -> if (d.habit(habitId) != null) "habit" else "main"; "wstyle" -> "settings"; else -> "main" }
    }
    var backP by remember { mutableFloatStateOf(0f) }
    var backEdge by remember { mutableIntStateOf(0) }
    PredictiveBackHandler(screen != "main") { flow ->
        try {
            flow.collect { e -> backP = e.progress; backEdge = e.swipeEdge }
            backP = 0f
            back()
        } catch (e: kotlinx.coroutines.CancellationException) {
            androidx.compose.animation.core.animate(backP, 0f, animationSpec = Bouncy) { v, _ -> backP = v }
            throw e
        }
    }
    val pending by Nav.pending.collectAsState()
    LaunchedEffect(pending) {
        pending?.let { p ->
            val parts = p.split(":", limit = 2)
            val kind = parts[0]; val id = parts.getOrNull(1)
            when {
                kind == "tab" -> { screen = "main"; tab = id?.toIntOrNull() ?: 0 }
                kind == "add" -> go("add")
                id != null && d.habit(id) != null -> go(kind, id)
            }
            Nav.pending.value = null
        }
    }

    val h = d.habit(habitId)
    val density = androidx.compose.ui.platform.LocalDensity.current
    AnimatedContent(screen, modifier = Modifier.graphicsLayer {
        val p = backP
        val s = 1f - 0.1f * p
        scaleX = s; scaleY = s
        translationX = (if (backEdge == 0) 1f else -1f) * p * with(density) { 24.dp.toPx() }
        shape = androidx.compose.foundation.shape.RoundedCornerShape((32 * p).dp)
        clip = p > 0f
    }, transitionSpec = {
        val from = SCREEN_DEPTH[initialState] ?: 1; val to = SCREEN_DEPTH[targetState] ?: 1
        when {
            targetState == "craving" -> (slideInVertically(spring(0.85f, 380f)) { it / 3 } + fadeIn(tween(220))) togetherWith fadeOut(tween(150))
            initialState == "craving" -> fadeIn(tween(220, 80)) togetherWith (slideOutVertically(tween(250)) { it / 3 } + fadeOut(tween(200)))
            to > from -> (slideInHorizontally(spring(0.9f, 350f)) { it / 4 } + fadeIn(tween(220, 60))) togetherWith
                (slideOutHorizontally(tween(250)) { -it / 10 } + fadeOut(tween(120)))
            else -> (slideInHorizontally(spring(0.9f, 350f)) { -it / 10 } + fadeIn(tween(220, 60))) togetherWith
                (slideOutHorizontally(tween(250)) { it / 4 } + fadeOut(tween(120)))
        }
    }, label = "nav") { s ->
        when {
            s == "habit" && h != null -> HabitScreen(d, h, snack, onBack = back, onEdit = { go("edit") }, onCraving = { go("craving") })
            s == "edit" && h != null -> HabitEditScreen(d, h, onBack = back, onDeleted = { go("main", null) })
            s == "craving" && h != null -> CravingScreen(d, h, onClose = { beaten ->
                if (beaten) {
                    pendingMsg = if (d.lang == "uk") "Чудово! Ще одна перемога над тягою" else "Отлично! Ещё одна победа над тягой"
                }
                back()
            })
            s == "add" -> AddHabitScreen(d, onBack = back, onAdded = { go("habit", it) })
            s == "settings" -> SettingsScreen(d, onBack = back, onWidgetStyle = { go("wstyle") })
            s == "wstyle" -> WidgetStyleScreen(d, onBack = { go("settings") })
            s == "profile_edit" -> ProfileEditScreen(d, onBack = back)
            else -> MainTabs(d, tab, { tab = it }, snack,
                onHabit = { go("habit", it) }, onAdd = { go("add") },
                onSettings = { go("settings") }, onEditProfile = { go("profile_edit") })
        }
    }
}

lateinit var appCtx: android.content.Context

@Composable
fun MainTabs(
    d: AppData, tab: Int, setTab: (Int) -> Unit, snack: SnackbarHostState,
    onHabit: (String) -> Unit, onAdd: () -> Unit, onSettings: () -> Unit, onEditProfile: () -> Unit,
) {
    val l = LocalL.current
    val titles = listOf(l.s("Привычки", "Звички"), l.s("Кошелёк", "Гаманець"), l.s("Награды", "Нагороди"), l.s("Профиль", "Профіль"))
    var wishDialog by remember { mutableStateOf(false) }
    if (wishDialog) WishDialog(d, null) { wishDialog = false }
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val view = haptic()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeTopAppBar(
                title = {
                    AnimatedContent(if (tab == 0) l.s("Свобода", "Свобода") else titles[tab], transitionSpec = {
                        (fadeIn(tween(200, 60)) + slideInVertically { it / 3 }) togetherWith fadeOut(tween(90))
                    }, label = "title") { Text(it) }
                },
                actions = { IconButton(onSettings) { Icon(Icons.Rounded.Settings, l.s("Настройки", "Налаштування")) } },
                scrollBehavior = scroll,
            )
        },
        bottomBar = {
            NavigationBar {
                val on = listOf(Icons.Rounded.SelfImprovement, Icons.Rounded.AccountBalanceWallet, Icons.Rounded.EmojiEvents, Icons.Rounded.Person)
                val off = listOf(Icons.Outlined.SelfImprovement, Icons.Outlined.AccountBalanceWallet, Icons.Outlined.EmojiEvents, Icons.Outlined.Person)
                titles.forEachIndexed { i, t ->
                    NavigationBarItem(selected = tab == i, onClick = { if (tab != i) { Haptics.tick(view); setTab(i) } },
                        icon = { Icon(if (tab == i) on[i] else off[i], null) }, label = { Text(t) })
                }
            }
        },
        floatingActionButton = {
            val expanded = scroll.state.collapsedFraction < 0.5f
            AnimatedContent(tab, transitionSpec = { (scaleIn(spring(0.6f, 400f), 0.6f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.6f) + fadeOut()) }, label = "fab") { t ->
                when (t) {
                    0 -> ExtendedFloatingActionButton(onClick = onAdd, expanded = expanded, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(l.s("Добавить", "Додати")) })
                    1 -> ExtendedFloatingActionButton(onClick = { wishDialog = true }, expanded = expanded, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text(l.s("Цель", "Мета")) })
                    else -> Spacer(Modifier.size(1.dp))
                }
            }
        },
        snackbarHost = { SnackbarHost(snack) },
    ) { pad ->
        AnimatedContent(tab, Modifier.padding(pad), transitionSpec = {
            (fadeIn(tween(210, 90)) + scaleIn(tween(210, 90), 0.92f)) togetherWith fadeOut(tween(90))
        }, label = "tabs") { tab ->
            when (tab) {
                0 -> HomeTab(d, onHabit, onAdd) { setTab(1) }
                1 -> WalletTab(d)
                2 -> AwardsTab(d)
                else -> ProfileTab(d, onEditProfile)
            }
        }
    }
}

@Composable
fun HomeTab(d: AppData, onHabit: (String) -> Unit, onAdd: () -> Unit, onWallet: () -> Unit) {
    val l = LocalL.current
    val now by rememberNow(5_000L)
    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            val total = totalMoney(d, now)
            Card(shape = MaterialTheme.shapes.extraLarge, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (d.name.isNotBlank()) l.s("Привет, ${d.name}!", "Привіт, ${d.name}!") else l.s("Привет!", "Привіт!"),
                            style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(l.s("Всего сэкономлено", "Усього заощаджено"), style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f))
                        RollingText(fmtMoney(total, d.currency), MaterialTheme.typography.headlineMedium, FontWeight.SemiBold)
                    }
                    Avatar(d, 56.dp)
                }
            }
        }
        if (d.wishes.any { !it.bought }) item { Box(Modifier.appear(1)) { WalletPreview(d, now) { onWallet() } } }
        if (d.habits.isEmpty()) item {
            Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(l.s("Добавь привычку, от которой хочешь избавиться", "Додай звичку, від якої хочеш позбутися"), textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                FilledTonalButton(onAdd) { Text(l.s("Добавить привычку", "Додати звичку")) }
            }
        }
        itemsIndexed(d.habits, key = { _, it -> it.id }) { i, h -> Box(Modifier.animateItem().appear(i + 2)) { HabitCard(d, h, now) { onHabit(h.id) } } }
    }
}

@Composable
fun HabitCard(d: AppData, h: Habit, now: Long, onClick: () -> Unit) {
    val l = LocalL.current
    val st = Stats(h, now)
    val (src, press) = rememberPress()
    Card(onClick = onClick, shape = MaterialTheme.shapes.extraLarge, interactionSource = src, modifier = press,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HabitIcon(h.t, 48.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(h.title(l), style = MaterialTheme.typography.titleMedium)
                    Text(l.dur(st.elapsed), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                if (h.unitCost > 0) Column(horizontalAlignment = Alignment.End) {
                    Text(fmtMoney(st.money, d.currency), style = MaterialTheme.typography.titleSmall)
                    Text(l.s("сэкономлено", "заощаджено"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val next = nextMilestone(h, now)
            if (next != null) {
                Spacer(Modifier.height(14.dp))
                val prev = prevMilestoneMs(h, now)
                ProgressBar(((st.elapsed - prev).toFloat() / (next.ms - prev)))
                Spacer(Modifier.height(6.dp))
                Text(l.s("Далее: ${next.titleRu} — через ${l.dur(next.ms - st.elapsed)}", "Далі: ${next.titleUk} — через ${l.dur(next.ms - st.elapsed)}"),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun AchGrid(h: Habit, now: Long) {
    val l = LocalL.current
    val st = Stats(h, now)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), maxItemsInEachRow = 3) {
        achievements(h).forEachIndexed { i, a ->
            val got = a.done(h, st)
            Card(Modifier.weight(1f).appear(i), shape = MaterialTheme.shapes.large, colors = CardDefaults.cardColors(
                containerColor = if (got) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.fillMaxWidth().padding(10.dp).heightIn(min = 112.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(44.dp).clip(CircleShape).background(if (got) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(a.icon), null, Modifier.size(22.dp),
                            tint = if (got) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.outline)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(l.s(a.titleRu, a.titleUk), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2,
                        color = if (got) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(l.s(a.descRu, a.descUk), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, maxLines = 3,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun AwardsTab(d: AppData) {
    val l = LocalL.current
    val now by rememberNow(60_000L)
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (d.habits.isEmpty()) item { Text(l.s("Пока нет привычек", "Поки немає звичок")) }
        itemsIndexed(d.habits, key = { _, it -> it.id }) { idx, h ->
            val st = Stats(h, now)
            val list = achievements(h)
            val got = list.count { it.done(h, st) }
            Column(Modifier.appear(idx)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 8.dp)) {
                    HabitIcon(h.t, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(h.title(l), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("$got / ${list.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                AchGrid(h, now)
            }
        }
    }
}

@Composable
fun ProfileTab(d: AppData, onEdit: () -> Unit) {
    val l = LocalL.current
    val now by rememberNow(30_000L)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Avatar(d, 112.dp)
        Spacer(Modifier.height(12.dp))
        Text(d.name.ifBlank { l.s("Без имени", "Без імені") }, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(onEdit) {
            Icon(Icons.Rounded.Edit, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(l.s("Редактировать профиль", "Редагувати профіль"))
        }
        Spacer(Modifier.height(20.dp))
        val best = d.habits.maxOfOrNull { maxOf(it.bestStreakMs, now - it.quitAt) } ?: 0L
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(R.drawable.ic_savings, fmtMoney(totalMoney(d, now), d.currency), l.s("сэкономлено всего", "заощаджено всього"), Modifier.weight(1f))
            StatCard(R.drawable.ic_trophy, d.habits.sumOf { h -> achievements(h).count { it.done(h, Stats(h, now)) } }.toString(),
                l.s("наград получено", "нагород отримано"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(R.drawable.ic_schedule, l.dur(best), l.s("лучшая серия", "найкраща серія"), Modifier.weight(1f))
            StatCard(R.drawable.h_energy, d.habits.sumOf { it.cravingsBeaten }.toString(), l.s("побед над тягой", "перемог над тягою"), Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        d.habits.forEach { h ->
            ListItem(
                headlineContent = { Text(h.title(l)) },
                supportingContent = { Text(l.s("Без привычки с ${l.dateShort(h.quitAt)}", "Без звички з ${l.dateShort(h.quitAt)}")) },
                leadingContent = { HabitIcon(h.t, 40.dp) },
                trailingContent = { Text(l.s("попытка ${h.attempts}", "спроба ${h.attempts}"), style = MaterialTheme.typography.labelMedium) },
            )
        }
    }
}

private val EMOJIS = listOf("🌿", "🍀", "🌱", "🌻", "🌊", "🔥", "⭐", "🦁", "🐺", "🦊", "🐱", "🐶", "🐼", "🦉", "🚀", "⚡", "💪", "🧠", "❤️", "😎", "🎧", "🏃", "🚴", "⛰️")

@Composable
fun ProfileEditScreen(d: AppData, onBack: () -> Unit) {
    val l = LocalL.current
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var name by remember { mutableStateOf(d.name) }
    val picker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && saveAvatar(ctx, uri)) Store.update(ctx) { it.copy(avatarFile = true, avatarVersion = System.currentTimeMillis()) }
    }
    fun save() {
        Store.update(ctx) { it.copy(name = name.trim()) }
        onBack()
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text(l.s("Профиль", "Профіль")) },
            navigationIcon = { IconButton(onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) } },
            actions = { TextButton(::save) { Text(l.s("Сохранить", "Зберегти")) } })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(d, 112.dp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton({ picker.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(l.s("Фото", "Фото"))
                }
                if (d.avatarFile) OutlinedButton({ Store.update(ctx) { it.copy(avatarFile = false) } }) { Text(l.s("Убрать фото", "Прибрати фото")) }
            }
            Spacer(Modifier.height(12.dp))
            Text(l.s("Или выбери значок", "Або обери значок"), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                EMOJIS.forEach { e ->
                    val sel = !d.avatarFile && d.avatarEmoji == e
                    Box(Modifier.size(48.dp).clip(CircleShape)
                        .background(if (sel) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { Store.update(ctx) { it.copy(avatarEmoji = e, avatarFile = false) } }, contentAlignment = Alignment.Center) {
                        Text(e, style = MaterialTheme.typography.titleLarge)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(name, { name = it }, label = { Text(l.s("Имя", "Ім'я")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
    }
}
