package dev.w0rd3r.kochbrowser

import android.content.Intent
import android.os.Bundle
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import org.mozilla.geckoview.GeckoView

class MainActivity : ComponentActivity() {
    private lateinit var browser: BrowserState
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        browser = BrowserState(this)
        openIntent(intent)
        setContent { KochApp(browser) }
    }
    private fun openIntent(intent: Intent?) {
        intent?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString?.takeIf(Address::web)?.let { browser.navigate(it) }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); openIntent(intent) }
    override fun onStart() { super.onStart(); browser.resume() }
    override fun onStop() { browser.deactivate(); super.onStop() }
    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= 10 && level != 20) browser.trim() }
    override fun onDestroy() { browser.dispose(); super.onDestroy() }
}

@Composable
fun KochApp(state: BrowserState) {
    val ctx = LocalContext.current
    val dark = state.theme == "Dark" || (state.theme == "System" && isSystemInDarkTheme())
    val baseColors = when {
        state.theme == "System" && android.os.Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF32234D), background = Color(0xFF111827), surface = Color(0xFF1C2334), surfaceVariant = Color(0xFF2C3446), secondaryContainer = Color(0xFF3B4260))
        else -> lightColorScheme(primary = Color(0xFF7545A3), surface = Color(0xFFFFF8FF), background = Color(0xFFFFF8FF), secondaryContainer = Color(0xFFEAD8FF))
    }
    val colors = applyAccent(baseColors, state.appearance.accent, dark)
    CompositionLocalProvider(LocalMotionMode provides state.motion) {
    MaterialTheme(colorScheme = colors) {
        var screen by remember { mutableStateOf("browser") }
        var menu by remember { mutableStateOf(false) }
        val tab = state.current
        LaunchedEffect(tab.id, state.warmLimit, screen) { if (screen == "browser") { kotlinx.coroutines.delay(250); state.enforceMemoryBudget() } }
        val snack = remember { SnackbarHostState() }
        LaunchedEffect(state.error) { state.error?.let { snack.showSnackbar(it); state.error = null } }
        BackHandler(screen != "browser" || tab.canBack || tab.url.isNotEmpty()) {
            when { screen == "appearance" -> screen = "settings"; screen != "browser" -> screen = "browser"; tab.canBack -> tab.session?.goBack(); else -> state.home() }
        }
        Scaffold(containerColor = colors.background, snackbarHost = { SnackbarHost(snack) }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).imePadding()) {
                if (screen == "browser") {
                    val go: (String) -> Unit = { state.navigate(it) }
                    val home = tab.url.isEmpty()
                    val toolbar: @Composable () -> Unit = {
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AddressBar(tab, state.search, go, Modifier.weight(1f), state.appearance.radius)
                            AnimatedIconButton(onClick = { screen = "tabs" }) { TabCountIcon(state.tabs.size) }
                            Box {
                                AnimatedIconButton(onClick = { menu = true }) { KochIcon(R.drawable.ic_more, "Меню") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    fun action(next: String) { screen = next; menu = false }
                                    DropdownMenuItem(text = { Text("Главная") }, leadingIcon = { KochIcon(R.drawable.ic_home, null) }, onClick = { state.home(); menu = false })
                                    DropdownMenuItem(text = { Text("Новая вкладка") }, leadingIcon = { KochIcon(R.drawable.ic_add, null) }, onClick = { state.add(); menu = false })
                                    DropdownMenuItem(text = { Text("Приватная вкладка") }, leadingIcon = { KochIcon(R.drawable.ic_private, null) }, onClick = { state.add(true); menu = false })
                                    DropdownMenuItem(text = { Text(if (tab.url in state.bookmarks) "Удалить закладку" else "Добавить закладку") }, leadingIcon = { KochIcon(R.drawable.ic_bookmark, null) }, enabled = !tab.privateMode && tab.url.isNotEmpty(), onClick = { state.toggleBookmark(); menu = false })
                                    DropdownMenuItem(text = { Text("Закладки") }, leadingIcon = { KochIcon(R.drawable.ic_bookmark, null) }, onClick = { action("bookmarks") })
                                    DropdownMenuItem(text = { Text("История") }, leadingIcon = { KochIcon(R.drawable.ic_history, null) }, onClick = { action("history") })
                                    DropdownMenuItem(text = { Text("Поделиться страницей") }, enabled = tab.url.isNotEmpty(), onClick = {
                                        menu = false
                                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,tab.url)
                                        ctx.startActivity(Intent.createChooser(share,"Поделиться"))
                                    })
                                    DropdownMenuItem(text = { Text("Открыть закрытую вкладку") }, enabled = state.canUndoClose && !tab.privateMode, onClick = { state.undoClose(); menu = false })
                                    DropdownMenuItem(text = { Text("Настройки") }, leadingIcon = { KochIcon(R.drawable.ic_settings, null) }, onClick = { action("settings") })
                                }
                            }
                        }
                    }
                    val toolbarTop = if (home) state.appearance.homeTop else !state.bottomBar
                    if (toolbarTop) toolbar()
                    AnimatedVisibility(visible = !home && tab.progress < 100, enter = fadeIn(motionTween(120)) + expandVertically(motionTween(180)), exit = fadeOut(motionTween(150)) + shrinkVertically(motionTween(180))) {
                        val progress by animateFloatAsState(tab.progress.coerceIn(0,100) / 100f, animationSpec = motionTween(190), label = "page progress")
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (home) key(tab.id) { Box(Modifier.fillMaxSize().animateEntry()) { HomePage(state, go) } } else GeckoPage(state, tab)
                    }
                    if (!toolbarTop) toolbar()
                    if (!home && state.appearance.nav) {
                        Surface(tonalElevation = 1.dp) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                                AnimatedIconButton(onClick = { if(tab.canBack) tab.session?.goBack() else state.home() }) { KochIcon(R.drawable.ic_back, "Назад") }
                                AnimatedIconButton(onClick = { tab.session?.goForward() }, enabled = tab.canForward) { KochIcon(R.drawable.ic_forward, "Вперёд") }
                                AnimatedIconButton(onClick = { state.home() }) { KochIcon(R.drawable.ic_home, "Главная") }
                                AnimatedIconButton(onClick = { tab.session?.reload() }) { KochIcon(R.drawable.ic_refresh, "Обновить") }
                                AnimatedIconButton(onClick = state::toggleBookmark, enabled = !tab.privateMode) { KochIcon(R.drawable.ic_bookmark, "Закладка") }
                            }
                        }
                    }
                } else {
                    key(screen) {
                    Column(Modifier.fillMaxSize().animateEntry()) {
                    val title = when(screen) { "tabs" -> "Вкладки"; "bookmarks" -> "Закладки"; "history" -> "История"; "appearance" -> "Оформление"; else -> "Настройки" }
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedIconButton(onClick = { screen = if (screen == "appearance") "settings" else "browser" }) { KochIcon(R.drawable.ic_back, "Назад") }
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        if (screen == "history") TextButton(onClick = state::clearHistory) { Text("Очистить") }
                    }
                    when(screen) {
                        "tabs" -> TabLibrary(state) { screen = "browser" }
                        "bookmarks", "history" -> PageLibrary(state, screen == "bookmarks") { screen = "browser" }
                        "appearance" -> AppearanceScreen(state)
                        else -> Settings(state) { screen = "appearance" }
                    }
                    }
                    }
                }
            }
        }
    }
    }
}

@Composable
fun AddressBar(tab: BrowserTab, search: String, navigate: (String) -> Unit, modifier: Modifier = Modifier, radius: Int = 28) {
    var text by remember(tab.id) { mutableStateOf(tab.url) }
    LaunchedEffect(tab.url) { text = tab.url }
    val focus = LocalFocusManager.current
    val submit = { navigate(text); focus.clearFocus() }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (focused) 1f else 0.985f, animationSpec = motionSpring(), label = "address focus")
    val radiusValue by animateDpAsState(radius.dp, animationSpec = motionSpring(), label = "address radius")
    val fieldColor by animateColorAsState(if(focused) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant, animationSpec = motionTween(220), label = "address color")
    TextField(
        value = text, onValueChange = { text = it }, modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(radiusValue), singleLine = true, interactionSource = interaction,
        placeholder = { Text("Введите запрос или адрес", maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium) },
        textStyle = MaterialTheme.typography.bodyMedium,
        leadingIcon = {
            if (tab.privateMode) KochIcon(R.drawable.ic_private, "Приватная вкладка")
            else if (tab.url.isNotEmpty()) KochIcon(R.drawable.ic_search, "Поиск")
            else SearchBrand(search)
        },
        trailingIcon = if (text.isNotBlank()) { { AnimatedIconButton(onClick = { text = "" }) { KochIcon(R.drawable.ic_close, "Очистить адрес") } } } else null,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = fieldColor,
            unfocusedContainerColor = fieldColor,
            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { submit() })
    )
}

@Composable
fun GeckoPage(state: BrowserState, tab: BrowserTab) {
    AndroidView(factory = { GeckoView(it) }, modifier = Modifier.fillMaxSize(), onReset = null, onRelease = { it.releaseSession() }, update = { view ->
        val session = state.ensure(tab)
        if (view.session !== session) { view.releaseSession(); view.setSession(session) }
    })
}

@Composable
fun Settings(state: BrowserState, openAppearance: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Внешний вид", style = MaterialTheme.typography.titleLarge) }
        item { Card(onClick = openAppearance, modifier = Modifier.animateEntry(1)) { ListItem(headlineContent = { Text("Оформление") }, supportingContent = { Text("Цвета, фон, формы, ярлыки и панели") }, leadingContent = { KochIcon(R.drawable.ic_settings, null) }, trailingContent = { KochIcon(R.drawable.ic_forward, null) }) } }
        item { Card { Column(Modifier.padding(16.dp)) {
            Text("Тема")
            listOf("Dark" to "Тёмная", "Light" to "Светлая", "System" to "Системная / Material You").forEach { (value,label) ->
                Row(Modifier.fillMaxWidth().clickable { state.updateTheme(value) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = state.theme == value, onClick = { state.updateTheme(value) }); Text(label) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Адресная строка снизу", Modifier.weight(1f)); Switch(checked = state.bottomBar, onCheckedChange = { state.toggleBar() }) }
        } } }
        item { Card(shape = RoundedCornerShape(24.dp)) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Анимации", style = MaterialTheme.typography.titleLarge)
            Text("Интенсивность анимаций · " + state.motion.label, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MotionMode.entries.forEach { mode -> FilterChip(selected = state.motion == mode, onClick = { state.updateMotion(mode) }, label = { Text(mode.label) }, modifier = Modifier.weight(1f)) }
            }
            Text("Системная настройка отключения анимаций также учитывается.", style = MaterialTheme.typography.bodySmall)
            MotionDemo()
        } } }
        item { Text("Поиск", style = MaterialTheme.typography.titleLarge) }
        item { Card { Column(Modifier.padding(16.dp)) { listOf("Google", "DuckDuckGo", "Brave").forEach { value -> Row(Modifier.fillMaxWidth().clickable { state.updateSearch(value) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = state.search == value, onClick = { state.updateSearch(value) }); Text(value) } } } } }
        item { Text("Приватность", style = MaterialTheme.typography.titleLarge) }
        item { Card { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Text("Защита от трекеров", Modifier.weight(1f)); Switch(checked = state.tracking, onCheckedChange = { state.toggleTracking() }) } } }
        item { Card { Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("Производительность",style=MaterialTheme.typography.titleMedium)
            Text("Активных сессий в памяти: ${state.warmLimit}")
            Slider(value=state.warmLimit.toFloat(),onValueChange={state.updateWarmLimit(it.toInt())},valueRange=1f..16f,steps=14)
            Text("При выгрузке вкладка сохраняет URL, но может потерять состояние страницы.",style=MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick=state::trim,modifier=Modifier.fillMaxWidth()){Text("Выгрузить фоновые вкладки")}
        } } }
        item { Card { Column(Modifier.padding(16.dp)) { Text("KochBrowser 0.5.1"); Text("GeckoView · ARM64 · Kotlin", style = MaterialTheme.typography.bodySmall); Text("Экспериментальная сборка", style = MaterialTheme.typography.bodySmall) } } }
    }
}
