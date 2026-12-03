package dev.w0rd3r.kochbrowser

import android.content.Context
import androidx.compose.runtime.*
import org.mozilla.geckoview.*
import org.json.JSONArray
import java.util.UUID

class BrowserTab(val privateMode: Boolean = false, initialUrl: String = "") {
    val id = UUID.randomUUID().toString()
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var progress by mutableIntStateOf(100)
    var canBack by mutableStateOf(false)
    var canForward by mutableStateOf(false)
    var session: GeckoSession? = null
    var lastUsed: Long = System.nanoTime()
}

class BrowserState(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("browser", Context.MODE_PRIVATE)
    private val runtime by lazy { GeckoRuntime.getDefault(app) }
    var motion by mutableStateOf(runCatching { MotionMode.valueOf(prefs.getString("motion_mode","Smooth") ?: "Smooth") }.getOrDefault(MotionMode.Smooth)); private set
    fun updateMotion(mode: MotionMode) { motion = mode; prefs.edit().putString("motion_mode", mode.name).apply() }
    val tabs = mutableStateListOf<BrowserTab>()
    private val customLinks = mutableStateListOf<Shortcut>()
    private val linkOrder = mutableStateListOf<String>()
    internal val homeLinks: List<Shortcut> get() {
        val all = shortcuts + customLinks
        return all.sortedBy { val index = linkOrder.indexOf(it.url); if (index < 0) Int.MAX_VALUE else index }
    }
    var warmLimit by mutableIntStateOf(prefs.getInt("warm_limit", 3).coerceIn(1, 16)); private set
    fun updateWarmLimit(limit: Int) { warmLimit = limit.coerceIn(1,16); prefs.edit().putInt("warm_limit",warmLimit).apply() }
    var wallpaper by mutableStateOf(prefs.getBoolean("wallpaper",false)); private set
    var wallpaperDim by mutableFloatStateOf(prefs.getFloat("wallpaper_dim",0.55f).coerceIn(0.2f,0.9f)); private set
    var wallpaperVersion by mutableIntStateOf(0); private set
    fun updateWallpaper(enabled:Boolean) { wallpaper = enabled; wallpaperVersion++; prefs.edit().putBoolean("wallpaper",enabled).apply() }
    fun updateWallpaperDim(dim:Float) { wallpaperDim = dim.coerceIn(0.2f,0.9f); prefs.edit().putFloat("wallpaper_dim",wallpaperDim).apply() }
    val wallpaperFile get() = java.io.File(app.filesDir,"home_wallpaper.jpg")
    private var lastClosedUrl: String? = null
    var canUndoClose by mutableStateOf(false); private set
    val bookmarks = mutableStateListOf<String>()
    val history = mutableStateListOf<String>()
    var selected by mutableStateOf(""); private set
    var search by mutableStateOf(prefs.getString("search", "Google") ?: "Google"); private set
    var bottomBar by mutableStateOf(prefs.getBoolean("bottom", true)); private set
    var theme by mutableStateOf(prefs.getString("theme", "Dark") ?: "Dark"); private set
    var tracking by mutableStateOf(prefs.getBoolean("tracking", true)); private set
    var error by mutableStateOf<String?>(null)
    var appearance by mutableStateOf(Appearance(
        accent = prefs.getString("ui_accent", "Default") ?: "Default",
        background = prefs.getString("ui_background", "Ocean") ?: "Ocean",
        radius = prefs.getInt("ui_radius", 28).coerceIn(0, 32),
        iconSize = prefs.getInt("ui_icon_size", 56).coerceIn(40, 72),
        columns = prefs.getInt("ui_columns", 4).coerceIn(3, 5),
        iconShape = prefs.getString("ui_icon_shape", "Circle") ?: "Circle",
        labels = prefs.getBoolean("ui_labels", true),
        logo = prefs.getBoolean("ui_logo", true),
        shortcuts = prefs.getBoolean("ui_shortcuts", true),
        shield = prefs.getBoolean("ui_shield", true),
        nav = prefs.getBoolean("ui_nav", true),
        homeTop = prefs.getBoolean("ui_home_top", true),
        hidden = prefs.getStringSet("ui_hidden", emptySet())?.toSet() ?: emptySet()
    )); private set
    fun updateAppearance(value: Appearance) {
        appearance = value
        prefs.edit().putString("ui_accent", value.accent).putString("ui_background", value.background)
            .putInt("ui_radius", value.radius).putInt("ui_icon_size", value.iconSize).putInt("ui_columns", value.columns)
            .putString("ui_icon_shape", value.iconShape).putBoolean("ui_labels", value.labels)
            .putBoolean("ui_logo", value.logo).putBoolean("ui_shortcuts", value.shortcuts)
            .putBoolean("ui_shield", value.shield).putBoolean("ui_nav", value.nav)
            .putBoolean("ui_home_top", value.homeTop).putStringSet("ui_hidden", value.hidden).apply()
    }
    val current get() = tabs.first { it.id == selected }
    init {
        bookmarks.addAll(read("bookmarks")); history.addAll(read("history"))
        linkOrder.addAll(read("link_order"))
        read("custom_links").forEach { encoded -> runCatching { val obj = org.json.JSONObject(encoded); val url = obj.getString("url"); val label = obj.getString("label"); if (Address.web(url)) customLinks.add(Shortcut(label,url,siteIconKey(url))) } }
        tabs.addAll(read("tabs").filter(Address::web).take(16).map { BrowserTab(initialUrl = it) })
        if (tabs.isEmpty()) tabs.add(BrowserTab())
        selected = tabs.first().id
    }
    private fun read(key: String): List<String> = runCatching {
        val a = JSONArray(prefs.getString(key, "[]")); List(a.length()) { a.getString(it) }
    }.getOrDefault(emptyList())
    private fun save(key: String, values: List<String>) { prefs.edit().putString(key, JSONArray(values).toString()).apply() }
    private fun persistTabs() = save("tabs", tabs.filterNot { it.privateMode }.map { it.url }.filter(Address::web))
    private fun saveLinks() {
        save("custom_links",customLinks.map { org.json.JSONObject().put("url",it.url).put("label",it.label).toString() })
        save("link_order",linkOrder)
    }
    fun addShortcut(label: String, input: String): Boolean {
        val url = runCatching {
            val v = input.trim()
            val u = java.net.URI(if (v.contains("://")) v else "https://$v")
            if (!Address.web(u.toString()) || u.host == null || !u.host.contains('.') || u.userInfo != null) null else u.toString()
        }.getOrNull() ?: return false
        val name = label.trim().take(35)
        if (name.isBlank() || homeLinks.any { it.url == url || it.label == name } || customLinks.size >= 24) return false
        customLinks.add(Shortcut(name,url,siteIconKey(url)))
        linkOrder.clear(); linkOrder.addAll((homeLinks.filterNot { it.url == url }.map { it.url }) + url)
        saveLinks(); return true
    }
    fun isCustomShortcut(url: String) = customLinks.any { it.url == url }
    fun removeShortcut(url: String) { customLinks.removeAll { it.url == url }; linkOrder.remove(url); saveLinks() }
    fun moveShortcut(url: String, direction: Int) {
        val order = homeLinks.map { it.url }.toMutableList()
        val index = order.indexOf(url)
        val target = index + direction
        if (index !in order.indices || target !in order.indices) return
        java.util.Collections.swap(order,index,target)
        linkOrder.clear(); linkOrder.addAll(order); saveLinks()
    }
    fun undoClose() {
        val url = lastClosedUrl ?: return
        if (tabs.size >= 16) { error = "Максимум 16 вкладок"; return }
        val tab = BrowserTab(initialUrl=url); tabs.add(tab); select(tab); persistTabs()
        lastClosedUrl=null; canUndoClose=false
    }
    fun enforceMemoryBudget() {
        val background = tabs.filter { it.id != selected && it.session != null }.sortedByDescending { it.lastUsed }
        background.drop((warmLimit-1).coerceAtLeast(0)).forEach { it.session?.close(); it.session=null; it.canBack=false; it.canForward=false }
    }
    fun updateSearch(value: String) { search = value; prefs.edit().putString("search", value).apply() }
    fun toggleBar() { bottomBar = !bottomBar; prefs.edit().putBoolean("bottom", bottomBar).apply() }
    fun updateTheme(value: String) { theme = value; prefs.edit().putString("theme", value).apply() }
    fun toggleTracking() {
        tracking = !tracking; prefs.edit().putBoolean("tracking", tracking).apply()
        tabs.forEach { it.session?.settings?.useTrackingProtection = tracking }
    }
    fun ensure(tab: BrowserTab): GeckoSession {
        tab.session?.let { return it }
        val s = GeckoSession(GeckoSessionSettings.Builder().usePrivateMode(tab.privateMode).useTrackingProtection(tracking).build())
        s.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLocationChange(session: GeckoSession, url: String?, perms: List<GeckoSession.PermissionDelegate.ContentPermission>, hasUserGesture: Boolean) {
                if (url != null && Address.web(url)) {
                    tab.url = url
                    if (!tab.privateMode) {
                        history.remove(url); history.add(0, url)
                        while (history.size > 200) history.removeAt(history.lastIndex)
                        save("history", history); persistTabs()
                    }
                }
            }
            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) { tab.canBack = canGoBack }
            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) { tab.canForward = canGoForward }
        }
        s.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onProgressChange(session: GeckoSession, progress: Int) { tab.progress = progress }
            override fun onPageStop(session: GeckoSession, success: Boolean) { tab.progress = 100 }
        }
        s.contentDelegate = object : GeckoSession.ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) { tab.title = title.orEmpty() }
        }
        tab.session = s
        s.open(runtime)
        if (tab.url.isNotEmpty()) s.loadUri(tab.url)
        s.setActive(tab.id == selected)
        return s
    }
    fun select(tab: BrowserTab) {
        if (tab.id == selected) return
        current.session?.setActive(false); selected = tab.id; tab.lastUsed = System.nanoTime(); tab.session?.setActive(true)
    }
    fun add(privateMode: Boolean = false) {
        if (tabs.size >= 16) { error = "Максимум 16 вкладок"; return }
        val tab = BrowserTab(privateMode); tabs.add(tab); select(tab)
    }
    fun close(tab: BrowserTab) {
        if (!tab.privateMode && Address.web(tab.url)) { lastClosedUrl = tab.url; canUndoClose = true }
        if (tab.id == selected) {
            if (tabs.size == 1) tabs.add(BrowserTab())
            select(tabs.first { it.id != tab.id })
        }
        tabs.remove(tab); tab.session?.close(); tab.session = null; persistTabs()
    }
    fun navigate(text: String) {
        val url = Address.resolve(text, search) ?: run { error = "Недопустимый адрес"; return }
        val tab = current
        if (tab.session == null) { tab.url = url; ensure(tab) } else { tab.url = url; tab.session?.loadUri(url) }
        persistTabs()
    }
    fun home() {
        val tab = current
        tab.session?.close(); tab.session = null; tab.url = ""; tab.title = ""; tab.canBack = false; tab.canForward = false; tab.progress = 100; persistTabs()
    }
    fun toggleBookmark() {
        val tab = current
        if (tab.privateMode || !Address.web(tab.url)) return
        if (!bookmarks.remove(tab.url)) bookmarks.add(0, tab.url)
        save("bookmarks", bookmarks)
    }
    fun clearHistory() { history.clear(); save("history", history) }
    fun deactivate() { tabs.forEach { it.session?.setActive(false) } }
    fun resume() { current.session?.setActive(true) }
    fun trim() { tabs.filter { it.id != selected }.forEach { it.session?.close(); it.session = null; it.canBack = false; it.canForward = false } }
    fun dispose() { tabs.forEach { it.session?.close(); it.session = null } }
}
