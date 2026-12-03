package dev.w0rd3r.kochbrowser
import org.junit.Test
import org.junit.Assert.*
class AddressTest {
    @Test fun domain() { assertEquals("https://example.org", Address.resolve("example.org", "Google")) }
    @Test fun query() { assertEquals("https://duckduckgo.com/?q=hello+world", Address.resolve("hello world", "DuckDuckGo")) }
    @Test fun reject() { assertNull(Address.resolve("javascript:alert(1)", "Google")); assertNull(Address.resolve("file:///a", "Google")); assertNull(Address.resolve("", "Google")) }
}
