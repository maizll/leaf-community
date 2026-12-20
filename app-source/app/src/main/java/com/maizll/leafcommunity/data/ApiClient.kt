package com.maizll.leafcommunity.data

import com.maizll.leafcommunity.BuildConfig
import android.content.Context
import com.maizll.leafcommunity.data.session.NonceStore
import com.maizll.leafcommunity.data.session.SessionCookieStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.CookieHandler
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.net.URI

class ApiException(message: String, val code: Int = -1, val data: JSONObject? = null) : Exception(message)

/**
 * WordPress admin-ajax 客户端。
 *
 * - 固定 POST form-urlencoded 到 https://www.maizll.com/wp-admin/admin-ajax.php
 * - cookie 走 java.net.CookieManager（HttpURLConnection 默认会用它自动收发 Set-Cookie），
 *   底层 CookieStore 用 SessionCookieStore 落盘到 SharedPreferences
 * - 解析 {code,msg,data,has_more,total}
 * - 读接口用 [post]；写接口用 [postWrite]（自动带 _mcp_nonce，失败重取重试一次）
 */
object ApiClient {

    private const val PREFS_NAME = "mcm_session"
    private const val KEY_SITE_ENDPOINT = "site_endpoint"

    @Volatile
    private var appContext: Context? = null

    /** 运行时用户配置的接口地址（null 表示使用构建默认值 BuildConfig.DEFAULT_SITE_URL）。 */
    @Volatile
    private var customEndpoint: String? = null

    /**
     * 当前接口地址：优先用户在「设置 → 站点地址」里配置的值，否则用构建时注入的默认站点
     * （gradle 属性 mcmSiteUrl，默认 https://www.maizll.com）。
     */
    val ENDPOINT: String get() = customEndpoint ?: defaultEndpoint()

    /** 站点根地址：由 ENDPOINT 推导，不另写一份地址字面量。 */
    val SITE_ROOT: String get() = ENDPOINT.removeSuffix("/wp-admin/admin-ajax.php")

    /** 界面展示用：当前站点根地址（不带 /wp-admin/admin-ajax.php）。 */
    val currentSiteRoot: String get() = SITE_ROOT

    private fun defaultEndpoint(): String = normalizeEndpoint(BuildConfig.DEFAULT_SITE_URL)

    /** 把用户输入的站点地址归一成 admin-ajax.php 完整地址；无法识别时返回空串。 */
    fun normalizeEndpoint(input: String): String {
        var u = input.trim()
        if (u.isEmpty()) return ""
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
        u = u.trimEnd('/')
        if (u.endsWith("/wp-admin/admin-ajax.php")) return u
        // 用户可能粘贴了 /wp-admin 或 /wp-admin/admin.php 等地址，统一剥掉后台路径
        val adminIdx = u.indexOf("/wp-admin")
        if (adminIdx > 0) u = u.substring(0, adminIdx)
        return "$u/wp-admin/admin-ajax.php"
    }

    /** 保存并启用自定义站点地址（持久化到 SharedPreferences，重启后仍生效）。 */
    fun setSiteEndpoint(input: String): Boolean {
        val ep = normalizeEndpoint(input)
        if (ep.isEmpty() || !ep.startsWith("http")) return false
        customEndpoint = ep
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY_SITE_ENDPOINT, ep)?.apply()
        NonceStore.invalidate()
        return true
    }

    /** 清除自定义站点地址，恢复构建默认站点（例如换错站了可在设置里点「恢复默认」）。 */
    fun resetSiteEndpoint() {
        customEndpoint = null
        appContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()?.remove(KEY_SITE_ENDPOINT)?.apply()
        NonceStore.invalidate()
    }

    /** 构建默认站点根地址（设置页「恢复默认」提示用）。 */
    val defaultSiteRoot: String get() = defaultEndpoint().removeSuffix("/wp-admin/admin-ajax.php")

    private const val TIMEOUT_MS = 20_000
    private const val UA = "MCM-Native/0.1.0 (Android)"

    private val cookieStore: CookieManager by lazy {
        CookieManager(SessionCookieStore, CookiePolicy.ACCEPT_ALL).also { CookieHandler.setDefault(it) }
    }

    /** 导出当前会话 Cookie 头（`a=b; c=d`），用于打开 WebView 的 OAuth 绑定时同步登录态。 */
    fun cookieHeader(): String {
        return runCatching {
            val map = cookieStore.get(URI(SITE_ROOT), emptyMap()) ?: emptyMap()
            map.entries.joinToString("; ") { (k, v) -> "$k=$v" }
        }.getOrDefault("")
    }

    /**
     * 把系统 WebView 的 Cookie 头（`a=b; c=d`）导入 App 的会话 CookieStore。
     * 第三方 OAuth 登录在 WebView 内完成，登录态由主题回调写入 Set-Cookie；
     * 这里按站点域名逐条转成 Set-Cookie 交给 CookieManager 解析并落盘（SessionCookieStore.add 自带 apply）。
     */
    fun importWebViewCookies(cookieHeader: String) {
        if (cookieHeader.isBlank()) return
        val uri = URI(SITE_ROOT)
        val host = uri.host ?: return
        cookieHeader.split(';').forEach { part ->
            val kv = part.trim()
            if (!kv.contains('=')) return@forEach
            val name = kv.substringBefore('=').trim()
            if (name.isEmpty()) return@forEach
            val value = kv.substringAfter('=')
            val line = "$name=$value; Path=/; Domain=$host"
            runCatching {
                cookieStore.put(uri, mapOf("Set-Cookie" to listOf(line)))
            }
        }
    }

    /** 启动时调用：恢复落盘 cookie 与站点配置，并确保默认 CookieHandler 已装上。幂等。 */
    fun init(context: Context) {
        appContext = context.applicationContext
        customEndpoint = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SITE_ENDPOINT, null)
            ?.takeIf { it.startsWith("http") }
        SessionCookieStore.init(context)
        cookieStore
    }

    /**
     * 写接口：先确保 nonce 就绪，带上 _mcp_nonce 提交；
     * 遇到 403/nonce 失效（H5 的 isNonceFailure 同规则）作废重取后重试一次。
     */
    suspend fun postWrite(action: String, params: Map<String, String> = emptyMap()): ApiEnvelope {
        val nonce = NonceStore.ensure()
        return try {
            post(action, params + ("_mcp_nonce" to nonce))
        } catch (e: ApiException) {
            if (!isNonceFailure(e)) throw e
            NonceStore.invalidate()
            val fresh = NonceStore.ensure()
            post(action, params + ("_mcp_nonce" to fresh))
        }
    }

    private val nonceFailRegex = Regex("过期|校验失败|刷新页面|csrf|nonce", RegexOption.IGNORE_CASE)

    private fun isNonceFailure(e: ApiException): Boolean =
        e.code == 403 || nonceFailRegex.containsMatchIn(e.message.orEmpty())

    suspend fun post(action: String, params: Map<String, String> = emptyMap()): ApiEnvelope =
        withContext(Dispatchers.IO) {
            // 触发 cookie 容器初始化
            cookieStore.setCookiePolicy(CookiePolicy.ACCEPT_ALL)

            val form = buildString {
                append("action=").append(enc(action))
                params.forEach { (k, v) ->
                    append('&').append(enc(k)).append('=').append(enc(v))
                }
            }

            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                doOutput = true
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                setRequestProperty("Accept", "application/json, text/plain, */*")
                setRequestProperty("X-Requested-With", "XMLHttpRequest")
                setRequestProperty("User-Agent", UA)
            }

            try {
                conn.outputStream.use { it.write(form.toByteArray(Charsets.UTF_8)) }

                val status = conn.responseCode
                val stream: InputStream = if (status in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
                val raw = stream?.use { readAll(it) } ?: ""
                if (status !in 200..299) {
                    // WordPress admin-ajax 对「action 未注册」返回 HTTP 400 + 文本 0：
                    // 这不是账号/密码错误，而是站点插件没启用或插件文件没加载
                    if (status == 400 && raw.trim() == "0") {
                        throw ApiException("站点接口未加载：请到 WP 后台 → 插件启用「移动端社区面板」后重试", 400)
                    }
                    throw ApiException("HTTP $status：${raw.take(200)}", status)
                }
                parse(raw)
            } catch (e: ApiException) {
                throw e
            } catch (e: Exception) {
                throw ApiException(e.message ?: e.javaClass.simpleName)
            } finally {
                conn.disconnect()
            }
        }

    private fun parse(raw: String): ApiEnvelope {
        val text = raw.trim()
        if (text.isEmpty()) throw ApiException("空响应")
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            throw ApiException("响应不是 JSON：${text.take(200)}")
        }
        val code = root.optInt("code", -1)
        val msg = root.optString("msg", "")
        val dataArr = root.opt("data")
        val list: List<JSONObject> = when (dataArr) {
            is JSONArray -> (0 until dataArr.length()).mapNotNull { dataArr.optJSONObject(it) }
            is JSONObject -> listOf(dataArr)
            else -> emptyList()
        }
        val hasMore = when (val hm = root.opt("has_more")) {
            is Boolean -> hm
            is Number -> hm.toInt() != 0
            is String -> hm == "1" || hm.equals("true", ignoreCase = true)
            else -> false
        }
        if (code != 200) {
            throw ApiException(
                msg.ifBlank { "接口返回 code=$code" },
                code,
                root.optJSONObject("data"),
            )
        }
        return ApiEnvelope(
            code = code,
            msg = msg,
            data = list,
            hasMore = hasMore,
            total = root.optInt("total", 0),
        )
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun readAll(input: InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val n = input.read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toString("UTF-8")
    }
}
