package dev.w0rd3r.kochbrowser

import java.net.URI
import java.net.URLEncoder

object Address {
    fun resolve(input: String, search: String): String? {
        val text = input.trim()
        if (text.isEmpty()) return null
        if (text.startsWith("http://", true) || text.startsWith("https://", true)) {
            return runCatching { URI(text) }.getOrNull()?.takeIf { it.host != null }?.toString()
        }
        if (text.contains(Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://"))) return null
        if (text.contains(Regex("^(javascript|data|file|content|intent|about):", RegexOption.IGNORE_CASE))) return null
        if (!text.any(Char::isWhitespace) && (text.contains('.') || text.startsWith("localhost"))) {
            val uri = runCatching { URI("https://$text") }.getOrNull()
            if (uri?.host != null) return uri.toString()
        }
        val encoded = URLEncoder.encode(text, "UTF-8")
        return when(search) {
            "DuckDuckGo" -> "https://duckduckgo.com/?q=$encoded"
            "Brave" -> "https://search.brave.com/search?q=$encoded"
            else -> "https://www.google.com/search?q=$encoded"
        }
    }
    fun web(url: String): Boolean = url.startsWith("https://", true) || url.startsWith("http://", true)
}
