package com.maizll.leafcommunity.ui.shop

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.session.SessionCookieStore
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * App 内收银台（WebView 打开主题 order_pay_modal 页面）：
 * 下单成功后不再跳系统浏览器，直接把主题收银台（微信/支付宝/余额等支付方式）加载到 App 内，
 * 同步 App 的 WordPress 登录 Cookie；用户支付后点「我已完成支付」查订单状态，非待支付即成功返回。
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ShopPayScreen(url: String, orderId: Long = 0L, html: String = "") {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(McmColors.bg)) {
        Text(
            text = "请选择支付方式完成付款，支付后点下方「我已完成支付」",
            fontSize = McmFont.f12,
            color = McmColors.text3,
            modifier = Modifier
                .fillMaxWidth()
                .background(McmColors.bg2)
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
        )
        AndroidView(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    setBackgroundColor(android.graphics.Color.WHITE)
                    webViewClient = WebViewClient()
                    syncSiteCookies(this)
                    if (html.isNotBlank()) {
                        // 网关返回的自动提交表单（如易支付）：以站点为 base 加载，Cookie/相对地址都沿用站点
                        loadDataWithBaseURL(ApiClient.SITE_ROOT + "/", html, "text/html", "UTF-8", null)
                    } else {
                        loadUrl(url)
                    }
                }
            },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            Button(
                onClick = {
                    if (orderId <= 0L) {
                        nav.back()
                        return@Button
                    }
                    checking = true
                    scope.launch {
                        try {
                            val d = ShopApi.getOrderDetail(orderId)
                            // 子比订单状态：0 待支付；非 0 即已支付/发货/完成
                            if (d.status != "0") {
                                toast.show("支付成功")
                                nav.back()
                            } else {
                                toast.show("尚未检测到支付结果，请完成支付后再试")
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "查询订单失败" } ?: "查询订单失败")
                        } finally {
                            checking = false
                        }
                    }
                },
                enabled = !checking,
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.brand,
                    contentColor = McmColors.bg,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
            ) {
                Text(
                    text = if (checking) "查询支付结果…" else "我已完成支付",
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

/** 把 App 的 WordPress 登录 Cookie 注入 WebView，保证主题收银台识别当前用户与订单权限。 */
private fun syncSiteCookies(webView: WebView) {
    runCatching {
        val cm = CookieManager.getInstance()
        cm.setAcceptCookie(true)
        val root = Uri.parse(ApiClient.SITE_ROOT)
        val host = root.host ?: return@runCatching
        val origin = (root.scheme ?: "https") + "://" + host
        val cookies = SessionCookieStore.get(java.net.URI("$origin/"))
        cookies.forEach { c ->
            val path = c.path?.takeIf { it.isNotBlank() } ?: "/"
            cm.setCookie("$origin/", "${c.name}=${c.value}; path=$path")
        }
        cm.flush()
    }
}
