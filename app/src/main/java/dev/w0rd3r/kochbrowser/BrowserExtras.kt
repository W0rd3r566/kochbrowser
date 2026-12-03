package dev.w0rd3r.kochbrowser

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal fun siteIconKey(url: String): String {
    val host = runCatching { java.net.URI(url).host?.lowercase() }.getOrNull().orEmpty()
    val domains = mapOf("google.com" to "google", "github.com" to "github", "youtube.com" to "youtube",
        "telegram.org" to "telegram", "reddit.com" to "reddit", "duckduckgo.com" to "duckduckgo",
        "brave.com" to "brave", "wikipedia.org" to "wikipedia", "chatgpt.com" to "chatgpt")
    return domains.entries.firstOrNull { host == it.key || host.endsWith("." + it.key) }?.value ?: "unknown"
}

@Composable
fun ShortcutEditor(state: BrowserState, dismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val a = state.appearance
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Мои ярлыки") },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    OutlinedTextField(value = name, onValueChange = { name = it; invalid = false }, label = { Text("Название") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = url, onValueChange = { url = it; invalid = false }, label = { Text("Адрес сайта") }, singleLine = true, isError = invalid, modifier = Modifier.fillMaxWidth())
                    if (invalid) Text("Укажите уникальное название и корректный адрес.", color = MaterialTheme.colorScheme.error)
                    Button(onClick = { if (state.addShortcut(name, url)) { name = ""; url = ""; invalid = false } else invalid = true }, modifier = Modifier.fillMaxWidth()) { Text("Добавить") }
                }
                items(state.homeLinks, key = { it.url }) { link ->
                    Column(Modifier.fillMaxWidth().animateItem()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandImage(link.icon, null, Modifier.size(26.dp).clip(CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(link.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Switch(checked = link.label !in a.hidden, onCheckedChange = { visible ->
                                state.updateAppearance(a.copy(hidden = if (visible) a.hidden - link.label else a.hidden + link.label))
                            })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { state.moveShortcut(link.url, -1) }) { Text("Выше") }
                            TextButton(onClick = { state.moveShortcut(link.url, 1) }) { Text("Ниже") }
                            if (state.isCustomShortcut(link.url)) TextButton(onClick = { state.removeShortcut(link.url) }) { Text("Удалить") }
                        }
                    }
                    HorizontalDivider()
                }
            }
        },
        confirmButton = { TextButton(onClick = dismiss) { Text("Готово") } }
    )
}

@Composable
fun TabLibrary(state: BrowserState, open: () -> Unit) {
    var privateMode by remember { mutableStateOf(state.current.privateMode) }
    var query by remember { mutableStateOf("") }
    var grid by remember { mutableStateOf(true) }
    val shown = state.tabs.filter { it.privateMode == privateMode && (it.url.contains(query, true) || it.title.contains(query, true)) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !privateMode, onClick = { privateMode = false }, label = { Text("Обычные · " + state.tabs.count { !it.privateMode }) })
            FilterChip(selected = privateMode, onClick = { privateMode = true }, label = { Text("Приватные · " + state.tabs.count { it.privateMode }) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(query, { query = it }, modifier = Modifier.weight(1f), placeholder = { Text("Поиск по вкладкам") }, singleLine = true, shape = RoundedCornerShape(24.dp))
            TextButton(onClick = { grid = !grid }) { Text(if (grid) "Список" else "Сетка") }
        }
        if (shown.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Нет вкладок") }
        else LazyVerticalGrid(columns = GridCells.Fixed(if (grid) 2 else 1), modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { tab ->
                val tileColor by animateColorAsState(if (tab.id == state.selected) colors.secondaryContainer else colors.surfaceVariant, motionTween(220), label = "tab color")
                Card(modifier = Modifier.animateItem().animateEntry(1), colors = CardDefaults.cardColors(containerColor = tileColor)) {
                    Column(Modifier.animatedClickable { state.select(tab); open() }.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BrandImage(siteIconKey(tab.url), null, Modifier.size(28.dp))
                            Spacer(Modifier.weight(1f))
                            AnimatedIconButton(onClick = { state.close(tab) }) { KochIcon(R.drawable.ic_close, "Закрыть") }
                        }
                        Text(tab.title.ifBlank { if (tab.url.isBlank()) "Новая вкладка" else tab.url }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(tab.url.ifBlank { "Главная" }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(8.dp))
                        Text(if (tab.session == null && tab.url.isNotBlank()) "Выгружена" else if (tab.id == state.selected) "Текущая" else "Вкладка", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
        if (!privateMode && state.canUndoClose) OutlinedButton(onClick = { state.undoClose(); open() }, modifier = Modifier.fillMaxWidth()) { Text("Восстановить закрытую вкладку") }
        Button(onClick = { state.add(privateMode); open() }, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) { Text(if (privateMode) "+ Приватная вкладка" else "+ Новая вкладка") }
    }
}

@Composable
fun PageLibrary(state: BrowserState, bookmarks: Boolean, open: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val urls = (if (bookmarks) state.bookmarks else state.history).filter { it.contains(query, true) }
    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(query, { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("Поиск") }, shape = RoundedCornerShape(24.dp))
        if (urls.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { Text("Ничего не найдено") }
        else LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(urls, key = { it }) { url ->
                Card(modifier = Modifier.animateItem()) {
                    Row(Modifier.fillMaxWidth().animatedClickable { state.navigate(url); open() }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        BrandImage(siteIconKey(url), null, Modifier.size(30.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(url, Modifier.weight(1f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
fun HomeWallpaper(state: BrowserState) {
    if (!state.wallpaper || state.current.privateMode) return
    val image by produceState<Bitmap?>(initialValue = null, state.wallpaperVersion) {
        value = withContext(Dispatchers.IO) { runCatching { BitmapFactory.decodeFile(state.wallpaperFile.path) }.getOrNull() }
    }
    image?.let {
        Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = state.wallpaperDim)))
    }
}

@Composable
fun WallpaperSettings(state: BrowserState) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) {
                val temp = java.io.File(state.wallpaperFile.parentFile, "wallpaper.tmp")
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    require(bounds.outWidth > 0 && bounds.outHeight > 0)
                    var sample = 1
                    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1600) sample *= 2
                    val bitmap = context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                    } ?: error("No image")
                    temp.outputStream().use { require(bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it)) }
                    bitmap.recycle()
                    require(temp.renameTo(state.wallpaperFile))
                    true
                }.getOrElse { temp.delete(); false }
            }
            if (saved) state.updateWallpaper(true) else state.error = "Не удалось открыть изображение"
        }
    }
    Button(onClick = { picker.launch("image/*") }, modifier = Modifier.fillMaxWidth()) { Text("Выбрать фото") }
    if (state.wallpaper) {
        Text("Затемнение · " + (state.wallpaperDim * 100).toInt() + "%")
        Slider(value = state.wallpaperDim, onValueChange = state::updateWallpaperDim, valueRange = 0.2f..0.9f)
        OutlinedButton(onClick = { state.updateWallpaper(false); state.wallpaperFile.delete() }, modifier = Modifier.fillMaxWidth()) { Text("Удалить обои") }
    }
}
