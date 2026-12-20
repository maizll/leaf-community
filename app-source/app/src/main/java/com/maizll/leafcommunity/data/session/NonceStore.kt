package com.maizll.leafcommunity.data.session

import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 写操作 CSRF 令牌 `_mcp_nonce` 的取用与缓存。
 *
 * ── 来源核对（2026-12 读源码结论）──────────────────────────────
 * 1) H5 的 window.MCM_NONCE 是 app_shell 动态入口 ?mcp_app=1 时由 PHP 注入的；
 *    纯静态入口 /app/index.html 没有注入（mcm.js 注释 163-170 行）。
 * 2) H5 兜底：ensureNonce()（mcm.js 198-240 行）POST
 *        action=mobile_community_get_nonce
 *    从 resp.data.nonce 取值，写入 window.MCM_NONCE，有效期按 6 小时算（NONCE_TTL）。
 * 3) 后端：class-mcp-ajax.php 146-148 行把 mobile_community_get_nonce 同时注册给
 *    wp_ajax_ 与 wp_ajax_nopriv_（游客也能拿）；get_nonce()（1353 行）返回
 *    array('nonce' => wp_create_nonce('mcp_write'))，即 data.nonce。
 * 4) 写接口校验：MCP_Security::verify_write_nonce()（186-190 行）校验
 *    $_REQUEST['_mcp_nonce'] 的 action 为 'mcp_write'。
 * 5) nonce 与当前用户 ID + 会话 token 绑定：登录/登出后旧 nonce 立刻失效，
 *    必须 invalidate() 后重取（mcm.js refreshNonce 注释同此）。
 *
 * 原生不依赖 WebView 注入，启动后首次写操作时自取，缓存 6 小时。
 * 取不到时不缓存空值；ApiClient.postWrite 遇到 403/nonce 失败会作废并重试一次。
 */
object NonceStore {

    /** 与 H5 的 NONCE_TTL 一致：6 小时（WP nonce 本身 12–24 小时过期，留一半余量）。 */
    private const val TTL_MS = 6L * 60L * 60L * 1000L

    /** 公开读接口（nopriv），不需要登录；返回 data.nonce。 */
    private const val ACTION_GET_NONCE = "mobile_community_get_nonce"

    private val mutex = Mutex()

    @Volatile
    private var cached: String? = null

    @Volatile
    private var fetchedAtMs: Long = 0L

    /**
     * 确保拿到可用的 nonce。
     * @param force true 时忽略缓存强制重取（invalidate 后通常不需要传 force）
     * @throws ApiException 接口失败 / 返回空 nonce
     */
    suspend fun ensure(force: Boolean = false): String = mutex.withLock {
        val now = System.currentTimeMillis()
        val cur = cached
        if (!force && !cur.isNullOrBlank() && now - fetchedAtMs < TTL_MS) {
            return cur
        }
        val env = ApiClient.post(ACTION_GET_NONCE)
        val obj = env.data.firstOrNull() ?: throw ApiException("nonce 响应为空")
        val nonce = obj.optString("nonce", "")
        if (nonce.isBlank()) throw ApiException("nonce 为空")
        cached = nonce
        fetchedAtMs = now
        nonce
    }

    /** 作废缓存（登录、登出、403/nonce 校验失败时调用）。 */
    fun invalidate() {
        cached = null
        fetchedAtMs = 0L
    }
}
