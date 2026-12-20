package com.maizll.leafcommunity.data.session

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.net.CookieStore
import java.net.HttpCookie
import java.net.URI

/**
 * 可落盘的 CookieStore。
 *
 * 背景：java.net.CookieManager 默认用内存 CookieStore，进程被杀后登录态就没了；
 * H5 是纯 cookie 会话（WordPress 的 wordpress_logged_in_*），所以原生把 cookie
 * 序列化进 SharedPreferences（文件名 mcm_session / key cookies_v1），启动时回填。
 *
 * 约定：
 *  - [init] 由 Session.init(context) -> ApiClient.init(context) 调用一次，加载历史 cookie。
 *  - CookieManager 会按 URI 调 [get] / [add] / [remove]，本类按 domain/path/secure/过期时间匹配。
 *  - 会话 cookie（Max-Age 缺失，expiresAt=0）也一并持久化；带 Expires 的按剩余秒数恢复。
 *  - 登出后调用 [clearAuthCookies]，避免服务端登出失败时本地仍显示已登录。
 */
object SessionCookieStore : CookieStore {

    private const val PREFS_NAME = "mcm_session"
    private const val KEY_COOKIES = "cookies_v1"

    private data class Entry(val cookie: HttpCookie, val expiresAtMs: Long)

    private val lock = Any()
    private val entries = ArrayList<Entry>()
    private var prefs: SharedPreferences? = null
    private var loaded = false

    fun init(context: Context) {
        synchronized(lock) {
            if (prefs == null) {
                prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            }
            if (!loaded) {
                loaded = true
                loadLocked()
            }
        }
    }

    override fun add(uri: URI?, cookie: HttpCookie?) {
        if (cookie == null) return
        synchronized(lock) {
            ensureLoadedLocked()
            val now = System.currentTimeMillis()

            // 没有 Domain 属性的 host-only cookie：用请求 host 固化，否则重启后无法匹配
            if (cookie.getDomain().isNullOrEmpty()) {
                val host = uri?.host
                if (!host.isNullOrEmpty()) cookie.setDomain(host)
            }
            if (cookie.getPath().isNullOrEmpty()) cookie.setPath(defaultPath(uri))

            removeIdentityLocked(cookie)

            val maxAge = cookie.getMaxAge()
            if (maxAge == 0L || cookie.hasExpired()) {
                persistLocked()
                return
            }
            val expiresAt = if (maxAge > 0) now + maxAge * 1000L else 0L
            entries.add(Entry(cookie, expiresAt))
            persistLocked()
        }
    }

    override fun get(uri: URI?): List<HttpCookie> {
        if (uri == null) return emptyList()
        synchronized(lock) {
            ensureLoadedLocked()
            val now = System.currentTimeMillis()
            var dirty = false
            val it = entries.iterator()
            while (it.hasNext()) {
                if (isExpired(it.next(), now)) {
                    it.remove()
                    dirty = true
                }
            }
            if (dirty) persistLocked()
            return entries.filter { matches(it.cookie, uri) }.map { it.cookie }.toList()
        }
    }

    override fun getURIs(): List<URI> {
        synchronized(lock) {
            ensureLoadedLocked()
            val out = ArrayList<URI>()
            val now = System.currentTimeMillis()
            entries.forEach { e ->
                if (isExpired(e, now)) return@forEach
                val host = e.cookie.getDomain()?.removePrefix(".") ?: return@forEach
                val path = e.cookie.getPath() ?: "/"
                try {
                    val u = URI("https", host, path, null)
                    if (!out.contains(u)) out.add(u)
                } catch (_: Exception) {
                }
            }
            return out
        }
    }

    override fun getCookies(): List<HttpCookie> {
        synchronized(lock) {
            ensureLoadedLocked()
            val now = System.currentTimeMillis()
            entries.removeAll { isExpired(it, now) }
            return entries.map { it.cookie }.toList()
        }
    }

    override fun remove(uri: URI?, cookie: HttpCookie?): Boolean {
        if (cookie == null) return false
        synchronized(lock) {
            ensureLoadedLocked()
            // 不改动传入的 cookie：CookieManager 过期回收时会传 uri=null，此时不能依赖 setDomain
            val cookieDomain = cookie.getDomain()?.lowercase()
            val host = uri?.host?.lowercase().orEmpty()
            // Delete 响应省略 Path 时按名称+域匹配，避免残留同名旧 cookie
            val path = cookie.getPath()
            val removed = entries.removeAll { e ->
                val storedDomain = e.cookie.getDomain()?.lowercase().orEmpty()
                val domainOk = when {
                    !cookieDomain.isNullOrEmpty() -> storedDomain == cookieDomain
                    host.isEmpty() -> true
                    else -> domainMatches(host, storedDomain)
                }
                e.cookie.name == cookie.name &&
                    domainOk &&
                    (path == null || (e.cookie.getPath() ?: "/") == path)
            }
            if (removed) persistLocked()
            return removed
        }
    }

    override fun removeAll(): Boolean {
        synchronized(lock) {
            val had = entries.isNotEmpty()
            entries.clear()
            persistLocked()
            return had
        }
    }

    /** 登出：只清 WordPress 会话相关 cookie；游客 cookie 留着无妨。 */
    fun clearAuthCookies() {
        synchronized(lock) {
            ensureLoadedLocked()
            val removed = entries.removeAll { e ->
                val n = e.cookie.name.lowercase()
                n.startsWith("wordpress_logged_in") ||
                    n.startsWith("wordpress_sec") ||
                    n.startsWith("wp-settings") ||
                    n == "phpsessid"
            }
            if (removed) persistLocked()
        }
    }

    private fun removeIdentityLocked(cookie: HttpCookie): Boolean {
        val d = cookie.getDomain()?.lowercase().orEmpty()
        val p = cookie.getPath() ?: "/"
        return entries.removeAll { e ->
            e.cookie.name == cookie.name &&
                e.cookie.getDomain()?.lowercase().orEmpty() == d &&
                (e.cookie.getPath() ?: "/") == p
        }
    }

    private fun matches(cookie: HttpCookie, uri: URI): Boolean {
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        if (host.isEmpty()) return false
        if (cookie.getSecure() && scheme != "https") return false

        val domain = cookie.getDomain()?.lowercase().orEmpty()
        if (!domainMatches(host, domain)) return false

        val requestPath = uri.path.orEmpty().ifEmpty { "/" }
        val cookiePath = cookie.getPath().orEmpty().ifEmpty { "/" }
        return pathMatches(requestPath, cookiePath)
    }

    private fun domainMatches(host: String, domain: String): Boolean = when {
        domain.isEmpty() -> false
        domain.startsWith(".") -> host == domain.removePrefix(".") || host.endsWith(domain)
        else -> host == domain || host.endsWith(".$domain")
    }

    private fun pathMatches(requestPath: String, cookiePath: String): Boolean {
        if (requestPath == cookiePath) return true
        if (!requestPath.startsWith(cookiePath)) return false
        if (cookiePath.endsWith("/")) return true
        return requestPath.length > cookiePath.length && requestPath[cookiePath.length] == '/'
    }

    private fun defaultPath(uri: URI?): String {
        val p = uri?.path.orEmpty()
        if (p.isEmpty() || !p.startsWith("/")) return "/"
        val idx = p.lastIndexOf('/')
        return when {
            idx <= 0 -> "/"
            else -> p.substring(0, idx)
        }
    }

    private fun isExpired(e: Entry, now: Long): Boolean {
        if (e.cookie.getMaxAge() == 0L || e.cookie.hasExpired()) return true
        return e.expiresAtMs > 0L && e.expiresAtMs <= now
    }

    private fun ensureLoadedLocked() {
        if (!loaded) {
            loaded = true
            loadLocked()
        }
    }

    private fun loadLocked() {
        val p = prefs ?: return
        val raw = try {
            p.getString(KEY_COOKIES, null)
        } catch (_: Exception) {
            null
        } ?: return
        val arr = try {
            JSONArray(raw)
        } catch (_: Exception) {
            return
        }
        val now = System.currentTimeMillis()
        entries.clear()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val name = o.optString("name", "")
            if (name.isEmpty()) continue
            val expiresAt = o.optLong("expiresAt", 0L)
            if (expiresAt > 0L && expiresAt <= now) continue
            try {
                val c = HttpCookie(name, o.optString("value", ""))
                val domain = o.optString("domain", "")
                if (domain.isNotEmpty()) c.setDomain(domain)
                c.setPath(o.optString("path", "/").ifEmpty { "/" })
                c.setSecure(o.optBoolean("secure", false))
                c.setHttpOnly(o.optBoolean("httpOnly", false))
                c.setVersion(o.optInt("version", 0))
                c.setMaxAge(if (expiresAt > 0L) ((expiresAt - now) / 1000L).coerceAtLeast(1L) else -1L)
                entries.add(Entry(c, expiresAt))
            } catch (_: Exception) {
            }
        }
    }

    private fun persistLocked() {
        val p = prefs ?: return
        val now = System.currentTimeMillis()
        val arr = JSONArray()
        entries.forEach { e ->
            if (isExpired(e, now)) return@forEach
            val o = JSONObject()
                .put("name", e.cookie.name)
                .put("value", e.cookie.value)
                .put("domain", e.cookie.getDomain().orEmpty())
                .put("path", e.cookie.getPath().orEmpty().ifEmpty { "/" })
                .put("secure", e.cookie.getSecure())
                .put("httpOnly", e.cookie.isHttpOnly)
                .put("version", e.cookie.getVersion())
                .put("expiresAt", e.expiresAtMs)
            arr.put(o)
        }
        try {
            p.edit().putString(KEY_COOKIES, arr.toString()).apply()
        } catch (_: Exception) {
        }
    }
}
