package dev.w0rd3r.kochbrowser

import android.content.Intent
import android.os.Bundle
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
    val colors = when {
        state.theme == "System" && android.os.Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        dark -> darkColorScheme(primary = Color(0xFFC9A4F5), onPrimary = Color(0xFF35165B), background = Color(0xFF131016), surface = Color(0xFF19151E), surfaceVariant = Color(0xFF31283A), secondaryContainer = Color(0xFF46365B))
        else -> lightColorScheme(primary = Color(0xFF7545A3), surface = Color(0xFFFFF8FF), background = Color(0xFFFFF8FF), secondaryContainer = Color(0xFFEAD8FF))
    }
    MaterialTheme(colorScheme = colors) {
        var screen by remember { mutableStateOf("browser") }
        var menu by remember { mutableStateOf(false) }
        val tab = state.current
        val snack = remember { SnackbarHostState() }
        LaunchedEffect(state.error) { state.error?.let { snack.showSnackbar(it); state.error = null } }
        BackHandler(screen != "browser" || tab.canBack || tab.url.isNotEmpty()) {
            when { screen != "browser" -> screen = "browser"; tab.canBack -> tab.session?.goBack(); else -> state.home() }
        }
        Scaffold(containerColor = colors.background, snackbarHost = { SnackbarHost(snack) }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets).imePadding()) {
                if (screen == "browser") {
                    val go: (String) -> Unit = { state.navigate(it) }
                    if (!state.bottomBar) AddressBar(tab, go)
                    if (tab.progress < 100) LinearProgressIndicator(progress = { tab.progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (tab.url.isEmpty()) HomePage(tab.privateMode, go) else GeckoPage(state, tab)
                    }
                    if (state.bottomBar) AddressBar(tab, go)
                    Surface(tonalElevation = 3.dp, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { if(tab.canBack) tab.session?.goBack() else state.home() }, enabled = tab.url.isNotEmpty()) { Text("←") }
                            TextButton(onClick = { tab.session?.goForward() }, enabled = tab.canForward) { Text("→") }
                            TextButton(onClick = { tab.session?.reload() }, enabled = tab.url.isNotEmpty()) { Text("↻") }
                            FilledTonalButton(onClick = { screen = "tabs" }, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("▢ ${state.tabs.size}") }
                            Box {
                                TextButton(onClick = { menu = true }) { Text("⋮") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    fun action(next: String) { screen = next; menu = false }
                                    DropdownMenuItem(text = { Text("Главная") }, onClick = { state.home(); menu = false })
                                    DropdownMenuItem(text = { Text("Новая вкладка") }, onClick = { state.add(); menu = false })
                                    DropdownMenuItem(text = { Text("Приватная вкладка") }, onClick = { state.add(true); menu = false })
                                    DropdownMenuItem(text = { Text(if (tab.url in state.bookmarks) "Удалить закладку" else "Добавить закладку") }, enabled = !tab.privateMode && tab.url.isNotEmpty(), onClick = { state.toggleBookmark(); menu = false })
                                    DropdownMenuItem(text = { Text("Закладки") }, onClick = { action("bookmarks") })
                                    DropdownMenuItem(text = { Text("История") }, onClick = { action("history") })
                                    DropdownMenuItem(text = { Text("Настройки") }, onClick = { action("settings") })
                                }
                            }
                        }
                    }
                } else {
                    val title = when(screen) { "tabs" -> "Вкладки"; "bookmarks" -> "Закладки"; "history" -> "История"; else -> "Настройки" }
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { screen = "browser" }) { Text("←") }
                        Text(title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        if (screen == "history") TextButton(onClick = state::clearHistory) { Text("Очистить") }
                    }
                    when(screen) {
                        "tabs" -> {
                            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(state.tabs, key = { it.id }) { item ->
                                    Card(onClick = { state.select(item); screen = "browser" }, colors = CardDefaults.cardColors(containerColor = if (item.id == tab.id) colors.secondaryContainer else colors.surfaceVariant)) {
                                        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text(if (item.privateMode) "Приватная · ${item.title.ifBlank { "Вкладка" }}" else item.title.ifBlank { "Новая вкладка" }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(item.url.ifBlank { "Главная страница" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                            }
                                            TextButton(onClick = { state.close(item) }) { Text("×") }
                                        }
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { state.add(); screen = "browser" }, modifier = Modifier.weight(1f)) { Text("+ Вкладка") }
                                FilledTonalButton(onClick = { state.add(true); screen = "browser" }, modifier = Modifier.weight(1f)) { Text("+ Приватная") }
                            }
                        }
                        "bookmarks", "history" -> {
                            val entries = if (screen == "bookmarks") state.bookmarks else state.history
                            if (entries.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("Пока ничего нет") }
                            else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(entries, key = { it }) { url -> Card(onClick = { state.navigate(url); screen = "browser" }) { Text(url, Modifier.fillMaxWidth().padding(18.dp), maxLines = 3, overflow = TextOverflow.Ellipsis) } }
                            }
                        }
                        else -> Settings(state)
                    }
                }
            }
        }
    }
}

@Composable
fun AddressBar(tab: BrowserTab, navigate: (String) -> Unit) {
    var text by remember(tab.id) { mutableStateOf(tab.url) }
    LaunchedEffect(tab.url) { text = tab.url }
    val focus = LocalFocusManager.current
    val submit = { navigate(text); focus.clearFocus() }
    OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), shape = RoundedCornerShape(28.dp), singleLine = true,
        placeholder = { Text("Поиск или адрес") }, leadingIcon = { Text(if (tab.privateMode) "◉" else "⌕") }, trailingIcon = { TextButton(onClick = submit) { Text("→") } },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { submit() }))
}

@Composable
fun GeckoPage(state: BrowserState, tab: BrowserTab) {
    AndroidView(factory = { GeckoView(it) }, modifier = Modifier.fillMaxSize(), onReset = null, onRelease = { it.releaseSession() }, update = { view ->
        val session = state.ensure(tab)
        if (view.session !== session) { view.releaseSession(); view.setSession(session) }
    })
}

@Composable
fun HomePage(privateMode: Boolean, navigate: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, contentPadding = PaddingValues(24.dp)) {
        item { Spacer(Modifier.height(46.dp)); Image(painterResource(R.drawable.koch_logo), contentDescription = "Логотип KochBrowser", modifier = Modifier.size(112.dp).clip(RoundedCornerShape(32.dp))) }
        item { Spacer(Modifier.height(18.dp)); Text(if (privateMode) "Приватный режим" else "KochBrowser", style = MaterialTheme.typography.headlineMedium); Spacer(Modifier.height(8.dp)); Text(if (privateMode) "История этой вкладки не сохраняется" else "Коч, братан!", color = MaterialTheme.colorScheme.primary); Spacer(Modifier.height(28.dp)) }
        if (!privateMode) {
            item {
                val links = listOf("YouTube" to "https://youtube.com", "GitHub" to "https://github.com", "Wikipedia" to "https://ru.wikipedia.org", "DuckDuckGo" to "https://duckduckgo.com")
                links.chunked(2).forEach { group -> Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    group.forEach { (name,url) -> FilledTonalButton(onClick = { navigate(url) }, modifier = Modifier.weight(1f).height(58.dp), shape = RoundedCornerShape(20.dp)) { Text(name) } }
                } }
            }
        }
    }
}

@Composable
fun Settings(state: BrowserState) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("Внешний вид", style = MaterialTheme.typography.titleLarge) }
        item { Card { Column(Modifier.padding(16.dp)) {
            Text("Тема")
            listOf("Dark" to "Тёмная", "Light" to "Светлая", "System" to "Системная / Material You").forEach { (value,label) ->
                Row(Modifier.fillMaxWidth().clickable { state.updateTheme(value) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = state.theme == value, onClick = { state.updateTheme(value) }); Text(label) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { Text("Адресная строка снизу", Modifier.weight(1f)); Switch(checked = state.bottomBar, onCheckedChange = { state.toggleBar() }) }
        } } }
        item { Text("Поиск", style = MaterialTheme.typography.titleLarge) }
        item { Card { Column(Modifier.padding(16.dp)) { listOf("Google", "DuckDuckGo", "Brave").forEach { value -> Row(Modifier.fillMaxWidth().clickable { state.updateSearch(value) }, verticalAlignment = Alignment.CenterVertically) { RadioButton(selected = state.search == value, onClick = { state.updateSearch(value) }); Text(value) } } } } }
        item { Text("Приватность", style = MaterialTheme.typography.titleLarge) }
        item { Card { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Text("Защита от трекеров", Modifier.weight(1f)); Switch(checked = state.tracking, onCheckedChange = { state.toggleTracking() }) } } }
        item { OutlinedButton(onClick = state::trim, modifier = Modifier.fillMaxWidth()) { Text("Выгрузить фоновые вкладки") } }
        item { Card { Column(Modifier.padding(16.dp)) { Text("KochBrowser 0.1.0"); Text("GeckoView · ARM64 · Kotlin", style = MaterialTheme.typography.bodySmall); Text("Экспериментальная сборка", style = MaterialTheme.typography.bodySmall) } } }
    }
}
