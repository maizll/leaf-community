package com.maizll.leafcommunity.ui.profile

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 第三方 OAuth 登录（微信 / QQ / 微博）。
 *
 * 流程：
 * 1) 调插件 mobile_community_oauth_url（封装主题 zib_get_oauth_login_url），拿到授权入口地址；
 * 2) 在 App 内 WebView 打开主题的 /oauth/{type} 登录页，用户完成第三方授权；
 * 3) 主题回调写 wp_set_auth_cookie 后跳回本站，WebView CookieManager 里出现 wordpress_logged_in*；
 * 4) 把 WebView Cookie 导入 App 的 java.net CookieManager（SessionCookieStore 落盘），
 *    Session.refreshMe() 刷新登录态，然后关闭 OAuth 页与登录页。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OAuthLoginScreen(
    provider: String,
    label: String,
    bind: Boolean = false,
) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var finished by remember { mutableStateOf(false) }

    LaunchedEffect(provider, reloadTick) {
        loading = true
        error = null
        try {
            val rurl = if (bind) {
                ApiClient.SITE_ROOT + "/?mcp_oauth_bind=" + provider
            } else {
                ApiClient.SITE_ROOT + "/"
            }
            val params = linkedMapOf("type" to provider, "rurl" to rurl)
            if (bind) params["bind"] = provider
            val env = ApiClient.post("mobile_community_oauth_url", params)
            val u = env.data.firstOrNull()?.optString("url").orEmpty().trim()
            if (u.isBlank() || !u.startsWith("http")) {
                error = "站点未返回可用的${label}授权地址"
            } else {
                url = u
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "${label}登录地址获取失败"
        } finally {
            loading = false
        }
    }

    fun finishLogin() {
        if (finished) return
        finished = true
        val cookies = runCatching { CookieManager.getInstance().getCookie(ApiClient.SITE_ROOT) }.getOrNull().orEmpty()
        ApiClient.importWebViewCookies(cookies)
        scope.launch {
            try {
                Session.refreshMe()
            } catch (_: Exception) {
            }
            toast.show("登录成功")
            nav.back()
            nav.back()
        }
    }

    fun finishBind() {
        if (finished) return
        finished = true
        scope.launch {
            runCatching { Session.refreshMe() }
            toast.show("绑定成功")
            nav.back()
        }
    }

    fun syncNativeCookies() {
        val header = ApiClient.cookieHeader()
        if (header.isBlank()) return
        header.split(';').forEach { part ->
            val kv = part.trim()
            if (kv.contains('=')) {
                runCatching { CookieManager.getInstance().setCookie(ApiClient.SITE_ROOT, "$kv; Path=/") }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时 OAuth WebView
        McmStateView(
            state = oauthStateOf(loading = loading, error = error, url = url),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadTick++ },
            loading = { OAuthSkeleton() },
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val wv = WebView(ctx)
                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.loadWithOverviewMode = true
                    wv.settings.useWideViewPort = true
                    CookieManager.getInstance().apply {
                        setAcceptCookie(true)
                        setAcceptThirdPartyCookies(wv, true)
                    }
                    wv.webViewClient = object : WebViewClient() {
                            private fun checkLogin(view: WebView) {
                                if (finished) return
                                val ck = runCatching {
                                    CookieManager.getInstance().getCookie(ApiClient.SITE_ROOT)
                                }.getOrNull().orEmpty()
                                val logged = ck.split(';').any {
                                    it.trim().startsWith("wordpress_logged_in")
                                }
                                if (logged) {
                                    finishLogin()
                                }
                            }

                            private fun checkBind(view: WebView) {
                                if (finished) return
                                val current = view.url.orEmpty()
                                if (current.contains("mcp_oauth_bind=")) finishBind()
                            }

                            override fun onPageStarted(view: WebView?, u: String?, favicon: Bitmap?) {
                                super.onPageStarted(view, u, favicon)
                                if (view != null) {
                                    if (bind) checkBind(view) else checkLogin(view)
                                }
                            }

                            override fun onPageFinished(view: WebView?, u: String?) {
                                super.onPageFinished(view, u)
                                if (view != null) {
                                    if (bind) checkBind(view) else checkLogin(view)
                                }
                            }

                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?,
                            ): Boolean {
                                val u = request?.url?.toString().orEmpty()
                                if (u.startsWith("http://") || u.startsWith("https://")) return false
                                // weixin:// / mqq:// 等第三方 App scheme：交给系统处理，失败则忽略（WebView 内仍可继续）
                                if (u.isNotBlank()) {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                                    }
                                }
                                return true
                            }
                        }
                    syncNativeCookies()
                    url?.let { wv.loadUrl(it) }
                    wv
                },
                update = { web ->
                    if (url != null && web.url.isNullOrBlank()) {
                        syncNativeCookies()
                        web.loadUrl(url!!)
                    }
                },
            )
        }
    }
}

/**
 * 第三方 OAuth 页四态映射（供 [OAuthLoginScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中 → Loading；有错误且无授权地址 → Error(error ?: "授权页打开失败")；否则 → Content(url)。
 */
internal fun oauthStateOf(
    loading: Boolean,
    error: String?,
    url: String?,
): McmState<String> = when {
    loading -> McmState.Loading
    error != null && url == null -> McmState.Error(error.ifBlank { "授权页打开失败" })
    else -> McmState.Content(url.orEmpty())
}

/** OAuth 授权页首屏骨架：顶栏 + 内容块 + 大块 WebView 区域占位，使用共享 [McmSkeleton]。 */
@Composable
private fun OAuthSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(McmRadius.md),
        )
        repeat(3) {
            McmSkeleton(
                Modifier.fillMaxWidth().height(64.dp),
                shape = RoundedCornerShape(McmRadius.md),
            )
        }
        McmSkeleton(
            Modifier.fillMaxWidth().height(180.dp),
            shape = RoundedCornerShape(McmRadius.md),
        )
    }
}
