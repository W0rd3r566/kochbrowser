package dev.w0rd3r.kochbrowser

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

data class Appearance(
    val accent: String = "Default", val background: String = "Ocean",
    val radius: Int = 28, val iconSize: Int = 56, val columns: Int = 4,
    val iconShape: String = "Circle", val labels: Boolean = true,
    val logo: Boolean = true, val shortcuts: Boolean = true, val shield: Boolean = true,
    val nav: Boolean = true, val homeTop: Boolean = true, val hidden: Set<String> = emptySet()
)

private val accents = listOf(
    "Default" to Color(0xFFD0BCFF), "#8BC8FF" to Color(0xFF8BC8FF), "#79D8B0" to Color(0xFF79D8B0),
    "#FFB3C5" to Color(0xFFFFB3C5), "#FFBF84" to Color(0xFFFFBF84), "#FFDF80" to Color(0xFFFFDF80)
)
private fun parseAccent(value: String): Color? = runCatching { Color(android.graphics.Color.parseColor(value)) }.getOrNull()
fun applyAccent(base: ColorScheme, value: String, dark: Boolean): ColorScheme {
    val c = parseAccent(value) ?: return base
    val primary = if (!dark && c.luminance() > 0.35f) androidx.compose.ui.graphics.lerp(c, Color.Black, 0.45f) else c
    val onPrimary = if (primary.luminance() > 0.35f) Color.Black else Color.White
    val container = androidx.compose.ui.graphics.lerp(base.surface, primary, if (dark) 0.30f else 0.18f)
    return base.copy(primary = primary, onPrimary = onPrimary, primaryContainer = container,
        onPrimaryContainer = if (container.luminance() > 0.35f) Color.Black else Color.White,
        secondaryContainer = container, onSecondaryContainer = if (container.luminance() > 0.35f) Color.Black else Color.White)
}
fun shortcutShape(value: String): Shape = when(value) {
    "Square" -> RoundedCornerShape(8.dp)
    "Squircle" -> RoundedCornerShape(30)
    "Cut" -> CutCornerShape(22)
    else -> CircleShape
}
fun homePalette(value: String, dark: Boolean, colors: ColorScheme): List<Color> {
    if (value == "Plain") return listOf(colors.background, colors.background)
    if (value == "System") return listOf(colors.background, colors.secondaryContainer)
    val end = when(value) {
        "AMOLED" -> Color.Black
        "Forest" -> if (dark) Color(0xFF163A34) else Color(0xFFD5F3DD)
        "Sunset" -> if (dark) Color(0xFF512C3D) else Color(0xFFFFDFD5)
        "Lavender" -> if (dark) Color(0xFF342747) else Color(0xFFEDE0FF)
        else -> if (dark) Color(0xFF273258) else Color(0xFFDDE7FF)
    }
    return if (value == "AMOLED") {
        if (dark) listOf(Color.Black, Color.Black) else listOf(colors.background, colors.background)
    } else listOf(colors.background, end)
}

@Composable
private fun ChoiceRow(options: List<Pair<String,String>>, current: String, onChange: (String)->Unit) {
    options.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (key,label) -> FilterChip(selected = key == current, onClick = { onChange(key) }, label = { Text(label) }, modifier = Modifier.weight(1f)) }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}
@Composable
private fun ToggleLine(title: String, value: Boolean, onChange: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Switch(checked = value, onCheckedChange = onChange)
    }
}
@Composable
private fun SettingGroup(title: String, content: @Composable ColumnScope.()->Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Card(shape = RoundedCornerShape(24.dp)) { Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }
    }
}
@Composable
fun AppearanceScreen(state: BrowserState, section: String = "appearance") {
    val a = state.appearance
    val colors = MaterialTheme.colorScheme
    val dark = state.theme == "Dark" || (state.theme == "System" && isSystemInDarkTheme())
    var custom by remember { mutableStateOf(false) }
    var hex by remember { mutableStateOf(if (a.accent.startsWith("#")) a.accent else "#D0BCFF") }
    val update = state::updateAppearance
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        item {
            Column(Modifier.fillMaxWidth().animateContentSize(motionSpring()).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(homePalette(a.background,dark,colors))).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (a.homeTop) PreviewAddress(a)
                if (a.logo) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Image(painterResource(R.drawable.koch_logo), null, Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))); Text("KochBrowser", style = MaterialTheme.typography.titleLarge) }
                if (a.shortcuts) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    state.homeLinks.filterNot { it.label in a.hidden }.take(a.columns).forEach { link ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size((a.iconSize * 0.75f).dp).clip(shortcutShape(a.iconShape)).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                                BrandImage(link.icon, link.label, Modifier.size((a.iconSize * 0.52f).dp).clip(shortcutShape(a.iconShape)))
                            }
                            if (a.labels) Text(link.label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                        }
                    }
                }
                if (a.shield) Text("Защита от трекеров", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                if (!a.homeTop) PreviewAddress(a)
            }
            Text("Предпросмотр главной · изменения сохраняются сразу", Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        if (section == "appearance") item { SettingGroup("Цветовая схема") {
            ChoiceRow(listOf("Dark" to "Тёмная", "Light" to "Светлая", "System" to "Material You"), state.theme, state::updateTheme)
            Text("Акцент")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                accents.forEach { (key,color) ->
                    Box(Modifier.size(38.dp).clip(CircleShape).background(color).clickable { update(a.copy(accent=key)) }.border(if (a.accent==key) 3.dp else 1.dp, if (a.accent==key) colors.onSurface else colors.outline, CircleShape).semantics { contentDescription = "Цвет $key" }, contentAlignment = Alignment.Center) { if (a.accent==key) Text("✓", color = Color.Black) }
                }
            }
            OutlinedButton(onClick = { hex = if (a.accent.startsWith("#")) a.accent else "#D0BCFF"; custom = true }, modifier = Modifier.fillMaxWidth()) { Text("Свой HEX-цвет") }
        } }
        if (section == "home_settings") item { SettingGroup("Фон главной страницы") {
            ChoiceRow(listOf("Ocean" to "Океан", "Lavender" to "Лаванда", "Forest" to "Лес", "Sunset" to "Закат", "AMOLED" to "AMOLED (тёмная)", "Plain" to "Однотонный", "System" to "Системный"), a.background) { update(a.copy(background=it)) }
        } }
        if (section == "home_settings") item { SettingGroup("Свои обои") { WallpaperSettings(state) } }
        if (section == "toolbar_settings") item { SettingGroup("Форма адресной строки") {
            Text("Скругление · ${a.radius} dp")
            Slider(value=a.radius.toFloat(), onValueChange={update(a.copy(radius=it.toInt()))}, valueRange=0f..32f, steps=7)
            Text("0 — прямые углы, 32 — максимально круглые.", style = MaterialTheme.typography.bodySmall)
        } }
        if (section == "home_settings") item { SettingGroup("Ярлыки сайтов") {
            Text("Размер ярлыков · ${a.iconSize} dp")
            Slider(value=a.iconSize.toFloat(), onValueChange={update(a.copy(iconSize=it.toInt()))}, valueRange=40f..72f, steps=7)
            Text("Форма ярлыков")
            ChoiceRow(listOf("Circle" to "Круг", "Squircle" to "Мягкий квадрат", "Square" to "Квадрат", "Cut" to "Срезанные углы"), a.iconShape) { update(a.copy(iconShape=it)) }
            Text("Количество столбцов")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (3..5).forEach { n -> FilterChip(selected=a.columns==n, onClick={update(a.copy(columns=n))}, label={Text("$n")}) } }
            ToggleLine("Подписи ярлыков", a.labels) { update(a.copy(labels=it)) }
        } }
        if (section == "toolbar_settings") item { SettingGroup("Расположение") {
            Text("На главной странице")
            ChoiceRow(listOf("top" to "Сверху", "bottom" to "Снизу"), if(a.homeTop) "top" else "bottom") { update(a.copy(homeTop=it=="top")) }
            Text("При просмотре сайтов")
            ChoiceRow(listOf("top" to "Сверху", "bottom" to "Снизу"), if(state.bottomBar) "bottom" else "top") { if ((it=="bottom") != state.bottomBar) state.toggleBar() }
            ToggleLine("Панель с кнопками навигации", a.nav) { update(a.copy(nav=it)) }
            Text("Назад, вперёд, главная, обновить и закладка.", style = MaterialTheme.typography.bodySmall)
        } }
        if (section == "home_settings") item { SettingGroup("Показывать на главной") {
            ToggleLine("Логотип браузера", a.logo) { update(a.copy(logo=it)) }
            ToggleLine("Быстрые ссылки", a.shortcuts) { update(a.copy(shortcuts=it)) }
            ToggleLine("Статус защиты", a.shield) { update(a.copy(shield=it)) }
        } }
        if (section == "home_settings") item { SettingGroup("Видимые сайты") {
            state.homeLinks.forEach { link ->
                Row(Modifier.fillMaxWidth(), verticalAlignment=Alignment.CenterVertically) {
                    BrandImage(link.icon,null,Modifier.size(30.dp).clip(CircleShape)); Spacer(Modifier.width(10.dp))
                    Text(link.label,Modifier.weight(1f))
                    Switch(checked=link.label !in a.hidden,onCheckedChange={ visible -> update(a.copy(hidden=if(visible) a.hidden-link.label else a.hidden+link.label)) })
                }
            }
        } }
        item { OutlinedButton(onClick={
            val defaults=Appearance()
            when(section) {
                "appearance" -> { update(a.copy(accent=defaults.accent)); state.updateTheme("System") }
                "home_settings" -> { update(a.copy(background=defaults.background,iconSize=defaults.iconSize,columns=defaults.columns,iconShape=defaults.iconShape,labels=defaults.labels,logo=defaults.logo,shortcuts=defaults.shortcuts,shield=defaults.shield,hidden=defaults.hidden)); state.updateWallpaper(false) }
                "toolbar_settings" -> { update(a.copy(radius=defaults.radius,nav=defaults.nav,homeTop=defaults.homeTop)); if(!state.bottomBar) state.toggleBar() }
            }
        }, modifier=Modifier.fillMaxWidth()) { Text("Сбросить настройки этого раздела") } }
    }
    if(custom) AlertDialog(onDismissRequest={custom=false}, title={Text("Свой акцент")}, text={OutlinedTextField(value=hex,onValueChange={hex=it.take(7)},label={Text("#RRGGBB")},singleLine=true,isError=!hex.matches(Regex("#[0-9a-fA-F]{6}")))}, confirmButton={TextButton(enabled=hex.matches(Regex("#[0-9a-fA-F]{6}")),onClick={update(a.copy(accent=hex));custom=false}){Text("Применить")}},dismissButton={TextButton(onClick={custom=false}){Text("Отмена")}})
}
@Composable
private fun PreviewAddress(a: Appearance) {
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(a.radius.dp),color=MaterialTheme.colorScheme.surfaceVariant) {
        Row(Modifier.padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) { KochIcon(R.drawable.ic_search,null); Text("Поиск или адрес",style=MaterialTheme.typography.bodyMedium) }
    }
}
