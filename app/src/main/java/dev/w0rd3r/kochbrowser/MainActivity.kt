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
            when { isSettingsPage(screen) -> screen = "settings"; screen != "browser" -> screen = "browser"; tab.canBack -> tab.session?.goBack(); else -> state.home() }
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
                    if (!home) Box(Modifier.fillMaxWidth().height(2.dp)) {
                        val progress by animateFloatAsState(tab.progress.coerceIn(0,100) / 100f, animationSpec = motionTween(160), label = "page progress")
                        val alpha by animateFloatAsState(if (tab.progress < 100) 1f else 0f, animationSpec = motionTween(120), label = "progress visibility")
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha }, trackColor = Color.Transparent)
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
                    val title = when(screen) { "tabs" -> "Вкладки"; "bookmarks" -> "Закладки"; "history" -> "История"; else -> settingsTitle(screen) }
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        AnimatedIconButton(onClick = { screen = if (isSettingsPage(screen)) "settings" else "browser" }) { KochIcon(R.drawable.ic_back, "Назад") }
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        if (screen == "history") TextButton(onClick = state::clearHistory) { Text("Очистить") }
                    }
                    when(screen) {
                        "tabs" -> TabLibrary(state) { screen = "browser" }
                        "bookmarks", "history" -> PageLibrary(state, screen == "bookmarks") { screen = "browser" }
                        "appearance", "home_settings", "toolbar_settings" -> AppearanceScreen(state, screen)
                        "settings" -> SettingsHub(state) { screen = it }
                        else -> SettingsDetail(state, screen)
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
    val radiusValue by animateDpAsState(radius.dp, animationSpec = motionSpring(), label = "address radius")
    val fieldColor by animateColorAsState(if(focused) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant, animationSpec = motionTween(220), label = "address color")
    TextField(
        value = text, onValueChange = { text = it }, modifier = modifier,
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

