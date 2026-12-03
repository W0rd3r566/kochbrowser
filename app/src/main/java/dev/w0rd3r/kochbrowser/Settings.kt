package dev.w0rd3r.kochbrowser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private val titles = mapOf(
    "appearance" to "Тема и цвета", "home_settings" to "Главная страница", "toolbar_settings" to "Адресная строка",
    "animation_settings" to "Анимации", "search_settings" to "Поисковая система", "privacy_settings" to "Приватность",
    "performance_settings" to "Производительность", "about" to "О браузере"
)
fun isSettingsPage(screen: String) = screen in titles
fun settingsTitle(screen: String) = titles[screen] ?: "Настройки"

@Composable
private fun CategoryRow(id: String, subtitle: String, icon: Int, open: (String) -> Unit) {
    ListItem(
        headlineContent = { Text(settingsTitle(id)) },
        supportingContent = { Text(subtitle) },
        leadingContent = { Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
            Box(Modifier.size(44.dp), contentAlignment=Alignment.Center) { KochIcon(icon,null) }
        } },
        trailingContent = { KochIcon(R.drawable.ic_forward,null) },
        modifier = Modifier.clip(RoundedCornerShape(18.dp)).clickable { open(id) }
    )
}

@Composable
fun SettingsHub(state: BrowserState, open: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal=16.dp,vertical=8.dp), verticalArrangement=Arrangement.spacedBy(8.dp)) {
        item { Text("Интерфейс", color=MaterialTheme.colorScheme.primary, style=MaterialTheme.typography.titleSmall, modifier=Modifier.padding(12.dp)) }
        item { CategoryRow("appearance","Светлая, тёмная, системная тема и акцент",R.drawable.ic_settings,open) }
        item { CategoryRow("home_settings","Обои, сетка сайтов, логотип и ярлыки",R.drawable.ic_home,open) }
        item { CategoryRow("toolbar_settings","Расположение, форма и кнопки",R.drawable.ic_globe,open) }
        item { CategoryRow("animation_settings",state.motion.label,R.drawable.ic_refresh,open) }
        item { Text("Браузер", color=MaterialTheme.colorScheme.primary, style=MaterialTheme.typography.titleSmall, modifier=Modifier.padding(12.dp)) }
        item { CategoryRow("search_settings",state.search,R.drawable.ic_search,open) }
        item { CategoryRow("privacy_settings",if(state.tracking) "Защита от трекеров включена" else "Защита от трекеров отключена",R.drawable.ic_shield,open) }
        item { CategoryRow("performance_settings","Сколько вкладок хранить в памяти",R.drawable.ic_history,open) }
        item { CategoryRow("about","KochBrowser 0.6.0 · GeckoView",R.drawable.ic_globe,open) }
    }
}

@Composable
private fun Choice(title:String, description:String, selected:Boolean, onClick:()->Unit) {
    ListItem(headlineContent={Text(title)}, supportingContent={Text(description)},
        leadingContent={RadioButton(selected=selected,onClick=null)},
        modifier=Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClick=onClick))
}

@Composable
fun SettingsDetail(state: BrowserState, screen: String) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        when(screen) {
            "animation_settings" -> {
                item { Text("Скорость переходов в интерфейсе. Не влияет на скорость загрузки сайтов.", style=MaterialTheme.typography.bodyMedium) }
                item { Choice("Стандартные","Короткие переходы без пружинящих скачков.", state.motion==MotionMode.Smooth) { state.updateMotion(MotionMode.Smooth) } }
                item { Choice("Замедленные","Такие же переходы, но немного длиннее.",state.motion==MotionMode.Expressive){state.updateMotion(MotionMode.Expressive)} }
                item { Choice("Минимальные","Отключает собственные переходы и масштабирование. Системные эффекты могут остаться.",state.motion==MotionMode.Off){state.updateMotion(MotionMode.Off)} }
                item { MotionDemo() }
            }
            "search_settings" -> {
                item { Text("Куда отправлять запросы из адресной строки.",style=MaterialTheme.typography.bodyMedium) }
                items(3) { index ->
                    val value=listOf("Google","DuckDuckGo","Brave")[index]
                    ListItem(headlineContent={Text(value)}, leadingContent={SearchBrand(value)}, trailingContent={RadioButton(selected=state.search==value,onClick=null)}, modifier=Modifier.clip(RoundedCornerShape(18.dp)).clickable { state.updateSearch(value) })
                }
            }
            "privacy_settings" -> {
                item { ListItem(headlineContent={Text("Защита от трекеров")},supportingContent={Text("Использует встроенную защиту GeckoView. Не является полноценным блокировщиком рекламы.")},trailingContent={Switch(checked=state.tracking,onCheckedChange={state.toggleTracking()})}) }
                item { Text("Приватные вкладки не добавляют страницы в историю браузера. Приватный режим не делает подключение анонимным.",style=MaterialTheme.typography.bodyMedium) }
                item { var confirm by remember { mutableStateOf(false) }; OutlinedButton(onClick={confirm=true},modifier=Modifier.fillMaxWidth()){Text("Очистить историю посещений")}; if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Очистить историю?")},text={Text("Закладки и открытые вкладки сохранятся.")},confirmButton={TextButton(onClick={state.clearHistory();confirm=false}){Text("Очистить")}},dismissButton={TextButton(onClick={confirm=false}){Text("Отмена")}}) }
            }
            "performance_settings" -> {
                item { Text("Вкладки в оперативной памяти",style=MaterialTheme.typography.titleLarge) }
                item { Text("Чем меньше лимит, тем меньше фоновых страниц хранится в памяти. При возврате к выгруженной вкладке сайт загрузится заново.",style=MaterialTheme.typography.bodyMedium) }
                item { Choice("Экономия памяти","1 активная вкладка",state.warmLimit==1){state.updateWarmLimit(1)} }
                item { Choice("Баланс","3 активные вкладки",state.warmLimit==3){state.updateWarmLimit(3)} }
                item { Choice("Многозадачность","8 активных вкладок",state.warmLimit==8){state.updateWarmLimit(8)} }
                item { Text("Точный лимит: ${state.warmLimit}"); Slider(value=state.warmLimit.toFloat(),onValueChange={state.updateWarmLimit(it.toInt())},valueRange=1f..16f,steps=14) }
                item { OutlinedButton(onClick=state::trim,modifier=Modifier.fillMaxWidth()){Text("Выгрузить фоновые вкладки сейчас")} }
            }
            else -> {
                item { Text("KochBrowser 0.6.0",style=MaterialTheme.typography.headlineSmall) }
                item { Text("Движок Mozilla GeckoView. Нативный интерфейс Jetpack Compose. Android ARM64.") }
                item { Text("Экспериментальная версия. Проверка на устройстве необходима.",style=MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}
