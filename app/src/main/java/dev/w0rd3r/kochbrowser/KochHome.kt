package dev.w0rd3r.kochbrowser

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun KochIcon(id: Int, description: String?, modifier: Modifier = Modifier) {
    Icon(painterResource(id), contentDescription = description, modifier = modifier.size(24.dp))
}

@Composable
fun TabCountIcon(count: Int) {
    Box(Modifier.size(25.dp).border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)).semantics { contentDescription = "Вкладки: $count" }, contentAlignment = Alignment.Center) {
        val inSlide = motionTween<androidx.compose.ui.unit.IntOffset>(180)
        val outSlide = motionTween<androidx.compose.ui.unit.IntOffset>(160)
        val inFade = motionTween<Float>(140)
        val outFade = motionTween<Float>(100)
        AnimatedContent(targetState = count, transitionSpec = {
            (slideInVertically(inSlide) { it / 2 } + fadeIn(inFade)) togetherWith (slideOutVertically(outSlide) { -it / 2 } + fadeOut(outFade))
        }, label = "tab count") { value ->
            Text(value.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SearchBrand(search: String) {
    val id = when (search) { "DuckDuckGo" -> "duckduckgo"; "Brave" -> "brave"; else -> "google" }
    Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
        Crossfade(targetState = id, animationSpec = motionTween(180), label = "search brand") { brand ->
            BrandImage(brand, search, Modifier.size(26.dp).clip(CircleShape))
        }
    }
}

internal data class Shortcut(val label: String, val url: String, val icon: String)
internal val shortcuts = listOf(
    Shortcut("Google", "https://google.com", "google"),
    Shortcut("Wikipedia", "https://ru.wikipedia.org", "wikipedia"),
    Shortcut("ChatGPT", "https://chatgpt.com", "chatgpt"),
    Shortcut("GitHub", "https://github.com", "github"),
    Shortcut("YouTube", "https://youtube.com", "youtube"),
    Shortcut("Telegram", "https://web.telegram.org", "telegram"),
    Shortcut("Reddit", "https://reddit.com", "reddit"),
    Shortcut("DuckDuckGo", "https://duckduckgo.com", "duckduckgo"),
    Shortcut("Brave Search", "https://search.brave.com", "brave")
)

@Composable
fun HomePage(state: BrowserState, navigate: (String) -> Unit) {
    val privateMode = state.current.privateMode
    var expanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val isDark = state.theme == "Dark" || (state.theme == "System" && androidx.compose.foundation.isSystemInDarkTheme())
    val config = state.appearance
    val gradientColors = homePalette(config.background, isDark, colors)
    val available = state.homeLinks.filterNot { it.label in config.hidden }
    val entries = if (expanded) available else available.take(config.columns * 2)
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(gradientColors))) {
    HomeWallpaper(state)
    LazyColumn(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                if (!privateMode) AnimatedIconButton(onClick = { editing = true }) { KochIcon(R.drawable.ic_settings, "Настроить ярлыки") }
                AnimatedIconButton(onClick = { state.add(!privateMode) }) { KochIcon(if (privateMode) R.drawable.ic_add else R.drawable.ic_private, if (privateMode) "Обычная вкладка" else "Приватная вкладка") }
            }
        }
        if (privateMode || config.logo) item {
            Row(Modifier.animateEntry(1).padding(top = 12.dp, bottom = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (privateMode) KochIcon(R.drawable.ic_private, null, Modifier)
                else Image(painterResource(R.drawable.koch_logo), contentDescription = "Логотип KochBrowser", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(17.dp)))
                Text(if (privateMode) "Приватный режим" else "KochBrowser", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (privateMode) {
            item { Text("История этой вкладки не сохраняется.", color = colors.onSurfaceVariant, textAlign = TextAlign.Center) }
        } else if (config.shortcuts) {
            entries.chunked(config.columns).forEachIndexed { rowIndex, group ->
                item(key = "row-" + group.joinToString("|") { it.url }) {
                    Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        group.forEachIndexed { index, link ->
                            key(link.url) {
                            Column(Modifier.weight(1f).animateEntry(2 + rowIndex * config.columns + index).clip(RoundedCornerShape(16.dp)).animatedClickable { navigate(link.url) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    val tileSize = minOf(config.iconSize.dp, maxWidth)
                                    val shape = shortcutShape(config.iconShape)
                                    Box(Modifier.size(tileSize).clip(shape).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                                        BrandImage(link.icon, if (config.labels) null else link.label, Modifier.size(tileSize * 0.72f).clip(shape))
                                    }
                                }
                                if (config.labels) {
                                    Spacer(Modifier.height(9.dp))
                                    Text(link.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                                }
                            }
                            }
                        }
                        repeat(config.columns - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item {
                OutlinedButton(onClick = { editing = true }) { KochIcon(R.drawable.ic_add, null); Spacer(Modifier.width(6.dp)); Text("Мои ярлыки") }
            }
            if (available.size > config.columns * 2) item {
                TextButton(onClick = { expanded = !expanded }) {
                    val rotation by animateFloatAsState(if (expanded) 180f else 0f, motionSpring(), label = "expand arrow")
                    KochIcon(R.drawable.ic_expand, null, Modifier.graphicsLayer { rotationZ = rotation })
                    Spacer(Modifier.width(6.dp))
                    Text(if (expanded) "Свернуть" else "Показать все")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        if (config.shield) item {
            Surface(shape = CircleShape, color = colors.surfaceVariant, modifier = Modifier.animateEntry(5).padding(vertical = 8.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                    Text(if (state.tracking) "Защита от трекеров включена" else "Защита от трекеров отключена", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    }
    if (editing && !privateMode) ShortcutEditor(state) { editing = false }
}
