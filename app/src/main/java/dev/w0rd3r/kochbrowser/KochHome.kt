package dev.w0rd3r.kochbrowser

import androidx.compose.animation.AnimatedVisibility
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
        Text(count.toString(), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SearchBrand(search: String) {
    val id = when (search) { "DuckDuckGo" -> R.drawable.brand_duck; "Brave" -> R.drawable.brand_brave; else -> R.drawable.brand_google }
    Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
        Image(painterResource(id), contentDescription = search, modifier = Modifier.size(24.dp))
    }
}

private data class Shortcut(val label: String, val url: String, val icon: Int)
private val shortcuts = listOf(
    Shortcut("Google", "https://google.com", R.drawable.brand_google),
    Shortcut("Wikipedia", "https://ru.wikipedia.org", R.drawable.brand_wikipedia),
    Shortcut("ChatGPT", "https://chatgpt.com", R.drawable.brand_chat),
    Shortcut("GitHub", "https://github.com", R.drawable.brand_github),
    Shortcut("YouTube", "https://youtube.com", R.drawable.brand_youtube),
    Shortcut("Telegram", "https://web.telegram.org", R.drawable.brand_telegram),
    Shortcut("Reddit", "https://reddit.com", R.drawable.brand_reddit),
    Shortcut("DuckDuckGo", "https://duckduckgo.com", R.drawable.brand_duck),
    Shortcut("Brave Search", "https://search.brave.com", R.drawable.brand_brave)
)

@Composable
fun HomePage(state: BrowserState, navigate: (String) -> Unit) {
    val privateMode = state.current.privateMode
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val isDark = state.theme == "Dark" || (state.theme == "System" && androidx.compose.foundation.isSystemInDarkTheme())
    val gradient = if (isDark && state.theme == "Dark") listOf(Color(0xFF111827), Color(0xFF202946), Color(0xFF2D3353)) else listOf(colors.background, colors.surface)
    val entries = if (expanded) shortcuts else shortcuts.take(8)
    LazyColumn(
        Modifier.fillMaxSize().background(Brush.verticalGradient(gradient)),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = { state.add(!privateMode) }) { KochIcon(if (privateMode) R.drawable.ic_add else R.drawable.ic_private, if (privateMode) "Обычная вкладка" else "Приватная вкладка") }
            }
        }
        item {
            Row(Modifier.padding(top = 12.dp, bottom = 36.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (privateMode) KochIcon(R.drawable.ic_private, null, Modifier)
                else Image(painterResource(R.drawable.koch_logo), contentDescription = "Логотип KochBrowser", modifier = Modifier.size(56.dp).clip(RoundedCornerShape(17.dp)))
                Text(if (privateMode) "Приватный режим" else "KochBrowser", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (privateMode) {
            item { Text("История этой вкладки не сохраняется.", color = colors.onSurfaceVariant, textAlign = TextAlign.Center) }
        } else {
            entries.chunked(4).forEach { group ->
                item {
                    Row(Modifier.fillMaxWidth().padding(bottom = 20.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        group.forEach { link ->
                            Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable { navigate(link.url) }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(Modifier.size(58.dp).clip(CircleShape).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                                    Image(painterResource(link.icon), contentDescription = null, modifier = Modifier.size(34.dp))
                                }
                                Spacer(Modifier.height(9.dp))
                                Text(link.label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                            }
                        }
                        repeat(4 - group.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            item {
                TextButton(onClick = { expanded = !expanded }) {
                    KochIcon(R.drawable.ic_expand, null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (expanded) "Свернуть" else "Показать все")
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            Surface(shape = CircleShape, color = colors.surfaceVariant, modifier = Modifier.padding(vertical = 8.dp)) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(painterResource(R.drawable.ic_shield), contentDescription = null, tint = colors.primary, modifier = Modifier.size(22.dp))
                    Text(if (state.tracking) "Защита от трекеров включена" else "Защита от трекеров отключена", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
