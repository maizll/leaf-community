package com.maizll.leafcommunity.ui.shop

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopPayInfo
import com.maizll.leafcommunity.data.api.shop.ShopPayResult
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import java.net.URLEncoder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * App 原生支付页（不使用 WebView）：
 *  pay_info 拉取订单与主题可用支付方式 → 选择方式 → pay_initiate 发起（封装 zibpay_initiate_pay）
 *  → 已支付（余额等）直接返回；二维码（url_qrcode）用原生 Image 展示；跳转链接走系统浏览器/支付 App；
 *  → 显示二维码/跳转后每 2.5s 轮询订单状态，支付成功自动返回。
 */
@Composable
fun ShopNativePayScreen(
    orderId: Long,
    initialMethod: String = "",
    autoPay: Boolean = false,
) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<ShopPayInfo?>(null) }
    var method by remember { mutableStateOf(initialMethod) }
    var busy by remember { mutableStateOf(false) }
    var autoPayDone by remember { mutableStateOf(false) }
    var paySuccess by remember { mutableStateOf(false) }
    // 从下单页带入支付方式时不再把完整方式列表当作必选步骤；点「更换」才展开选择
    var changeMethod by remember { mutableStateOf(initialMethod.isBlank()) }
    var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var payResult by remember { mutableStateOf<ShopPayResult?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(orderId, reload) {
        loading = true
        error = null
        try {
            val p = ShopApi.getPayInfo(orderId)
            info = p
            if (method.isBlank()) method = p.method.ifBlank { p.methods.firstOrNull()?.key ?: "" }
            if (initialMethod.isNotBlank() && p.methods.none { it.key == initialMethod }) changeMethod = true
            if (!p.canPay) {
                toast.show("订单已支付或已关闭")
                nav.back()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载支付信息失败" } ?: "加载支付信息失败"
        } finally {
            loading = false
        }
    }

    // 已给出二维码/跳转链接后轮询订单状态，支付成功自动返回
    LaunchedEffect(payResult) {
        if (payResult == null) return@LaunchedEffect
        while (true) {
            delay(2500)
            val d = runCatching { ShopApi.getOrderDetail(orderId) }.getOrNull() ?: continue
            if (d.status != "0") {
                paySuccess = true
                return@LaunchedEffect
            }
        }
    }

    val pay: () -> Unit = pay@{
        if (busy) return@pay
        val key = method
        if (key.isBlank()) {
            toast.show("请选择支付方式")
            return@pay
        }
        busy = true
        scope.launch {
            try {
                val r = ShopApi.initiatePay(orderId, key)
                if (r.failed) {
                    toast.show(r.msg.ifBlank { "支付发起失败" })
                } else if (r.paid) {
                    paySuccess = true
                } else if (r.qrcode.isNotBlank()) {
                    qrBitmap = decodeQr(r.qrcode)
                    payResult = r
                    // 二维码仍保留作兜底；有原始收款链接时同时尝试拉起支付宝/微信 App 支付
                    if (r.appUrl.isNotBlank()) {
                        launchPaymentApp(context, r.appUrl, key) { toast.show(it) }
                    }
                } else if (r.formHtml.isNotBlank()) {
                    // 易支付等：表单需在 WebView 内自动提交，交接到内嵌支付页
                    nav.back()
                    nav.push("订单支付") {
                        ShopPayScreen(url = r.url, html = r.formHtml, orderId = orderId)
                    }
                } else if (r.url.isNotBlank()) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(r.url))) }
                        .onFailure { toast.show("无法打开支付链接") }
                    payResult = r
                    toast.show("已打开支付，完成后自动返回")
                } else {
                    toast.show("暂无可用的支付引导")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "支付发起失败" } ?: "支付发起失败")
            } finally {
                busy = false
            }
        }
    }

    // 下单页已经选过支付方式：进入支付页自动用该方式发起支付，不再让用户二次选择/再点一次
    LaunchedEffect(info, loading, method) {
        if (autoPay && !autoPayDone && !loading && !busy && info != null && method.isNotBlank()) {
            autoPayDone = true
            pay()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时支付页
        val payState = shopNativePayStateOf(
            loading = loading,
            info = info,
            error = error,
        )
        McmStateView(
            state = payState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { reload++ },
            loading = { ShopNativePaySkeleton() },
            empty = { EmptyState("订单不存在") },
            content = { d ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
                ) {
                    val shape = RoundedCornerShape(McmRadius.md)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(McmColors.bg)
                            .border(1.dp, McmColors.line, shape)
                            .padding(McmSpace.s3),
                    ) {
                        Text("订单提交成功", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
                        Spacer(Modifier.height(McmSpace.s2))
                        Row {
                            Text("订单号", fontSize = McmFont.f13, color = McmColors.text3)
                            Spacer(Modifier.weight(1f))
                            Text(d.orderNum, fontSize = McmFont.f13, color = McmColors.text2, maxLines = 1)
                        }
                        Spacer(Modifier.height(McmSpace.s2))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("应付金额", fontSize = McmFont.f13, color = McmColors.text3)
                            Spacer(Modifier.weight(1f))
                            Text("¥ ${d.price}", fontSize = McmFont.f18, fontWeight = FontWeight.Bold, color = McmColors.brand)
                        }
                        if (d.overTime.isNotBlank()) {
                            Spacer(Modifier.height(McmSpace.s2))
                            Text("请在 ${d.overTime} 内完成支付", fontSize = McmFont.f12, color = McmColors.text4)
                        }
                    }

                    Spacer(Modifier.height(McmSpace.s3))
                    if (!changeMethod && initialMethod.isNotBlank()) {
                        // 已选支付方式摘要（避免和下单页重复选择）
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(McmColors.bg)
                                .border(1.dp, McmColors.line, shape)
                                .padding(McmSpace.s3),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("支付方式", fontSize = McmFont.f12, color = McmColors.text3)
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = d.methods.firstOrNull { it.key == method }?.name ?: method,
                                    fontSize = McmFont.f15,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                )
                            }
                            TextButton(onClick = { changeMethod = true }, enabled = !busy) {
                                Text("更换支付方式", fontSize = McmFont.f13, color = McmColors.brand)
                            }
                        }
                    } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(McmColors.bg)
                            .border(1.dp, McmColors.line, shape)
                            .padding(McmSpace.s3),
                    ) {
                        Text("选择支付方式", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                        Spacer(Modifier.height(McmSpace.s2))
                        if (d.methods.isEmpty()) {
                            Text("站点未配置可用支付方式", fontSize = McmFont.f13, color = McmColors.text3)
                        } else {
                            d.methods.forEach { m ->
                                val on = method == m.key
                                val rs = RoundedCornerShape(McmRadius.sm)
                                McmPressable(
                                    onClick = {
                                        method = m.key
                                        payResult = null
                                        qrBitmap = null
                                    },
                                    enabled = !busy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    shape = rs,
                                    disabledAlpha = 1f,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(rs)
                                            .background(if (on) McmColors.brandSoft else McmColors.bg2)
                                            .border(1.dp, if (on) McmColors.brand else McmColors.bg2, rs)
                                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(RoundedCornerShape(McmRadius.full))
                                                .background(if (on) McmColors.brand else McmColors.bg3),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            if (on) {
                                                Box(
                                                    Modifier
                                                        .size(6.dp)
                                                        .clip(RoundedCornerShape(McmRadius.full))
                                                        .background(McmColors.bg),
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(McmSpace.s2))
                                        Text(m.name, fontSize = McmFont.f14, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, color = if (on) McmColors.brandTextOnSoft else McmColors.text)
                                    }
                                }
                            }
                        }
                    }
                    }

                    val qr = qrBitmap
                    val pr = payResult
                    if (qr != null) {
                        Spacer(Modifier.height(McmSpace.s3))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(McmColors.bg)
                                .border(1.dp, McmColors.line, shape)
                                .padding(McmSpace.s3),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = d.methods.firstOrNull { it.key == method }?.name?.let { "请使用「$it」扫码支付" } ?: "请扫码支付",
                                fontSize = McmFont.f14,
                                fontWeight = FontWeight.Medium,
                                color = McmColors.text,
                            )
                            Spacer(Modifier.height(McmSpace.s2))
                            Image(
                                bitmap = qr.asImageBitmap(),
                                contentDescription = "支付二维码",
                                modifier = Modifier.size(200.dp),
                                contentScale = ContentScale.Fit,
                            )
                            Spacer(Modifier.height(McmSpace.s2))
                            Text("支付完成后自动返回", fontSize = McmFont.f12, color = McmColors.text4)
                            if (pr?.appUrl?.isNotBlank() == true) {
                                Spacer(Modifier.height(McmSpace.s2))
                                Button(
                                    onClick = {
                                        launchPaymentApp(context, pr.appUrl, method) { toast.show(it) }
                                    },
                                    shape = RoundedCornerShape(McmRadius.full),
                                    colors = ButtonDefaults.buttonColors(containerColor = McmColors.brandFill, contentColor = McmColors.onBrand),
                                    contentPadding = PaddingValues(0.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                ) { Text(appPayLabel(method), fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    } else if (pr != null && pr.url.isNotBlank()) {
                        Spacer(Modifier.height(McmSpace.s3))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(McmColors.bg)
                                .border(1.dp, McmColors.line, shape)
                                .padding(McmSpace.s3),
                        ) {
                            Text("已打开支付页面", fontSize = McmFont.f14, fontWeight = FontWeight.Medium, color = McmColors.text)
                            Spacer(Modifier.height(McmSpace.s1))
                            Text("完成支付后这里会自动返回；未跳转可点下方按钮重试", fontSize = McmFont.f12, color = McmColors.text3)
                            Spacer(Modifier.height(McmSpace.s2))
                            Button(
                                onClick = {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(pr.url))) }
                                        .onFailure { toast.show("无法打开支付链接") }
                                },
                                shape = RoundedCornerShape(McmRadius.full),
                                colors = ButtonDefaults.buttonColors(containerColor = McmColors.brandSoft, contentColor = McmColors.brandTextOnSoft),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                            ) { Text("重新打开支付", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold) }
                        }
                    }

                    Spacer(Modifier.height(McmSpace.s4))
                    McmLoadingButton(
                        text = if (qrBitmap != null || (payResult?.url?.isNotBlank() == true)) {
                            "重新生成支付码"
                        } else {
                            "立即支付"
                        },
                        loading = busy,
                        loadingText = "正在发起支付…",
                        onClick = pay,
                        enabled = !busy && d.methods.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        containerColor = McmColors.brandFill,
                        contentColor = McmColors.onBrand,
                        shape = RoundedCornerShape(McmRadius.full),
                        textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                    )
                    Spacer(Modifier.height(McmSpace.s6))
                }
            },
        )
    }

    if (paySuccess) {
        AlertDialog(
            onDismissRequest = {
                paySuccess = false
                nav.back()
            },
            title = { Text("支付成功", fontSize = McmFont.f16, fontWeight = FontWeight.SemiBold) },
            text = { Text("订单已支付，可查看发货信息", fontSize = McmFont.f13, color = McmColors.text3) },
            confirmButton = {
                TextButton(onClick = {
                    paySuccess = false
                    nav.back()
                    nav.push("发货信息") { ShopDeliveryScreen(orderId = orderId) }
                }) { Text("查看发货信息", color = McmColors.brand, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = {
                    paySuccess = false
                    nav.back()
                }) { Text("完成", color = McmColors.text3) }
            },
        )
    }
}

/** 解码主题下发的二维码 base64（可能带 data:image/png;base64, 前缀）。 */
private fun decodeQr(b64: String): Bitmap? {
    val raw = b64.trim()
    if (raw.isEmpty()) return null
    return runCatching {
        val data = raw.substringAfter("base64,", raw)
        val bytes = Base64.decode(data, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }.getOrNull()
}


/** 用主题返回的原始收款链接拉起支付宝/微信 App；失败回退到浏览器打开 https 链接。 */
private fun launchPaymentApp(context: Context, link: String, method: String, onError: (String) -> Unit) {
    val url = link.trim()
    if (url.isBlank()) return
    fun open(uri: String): Boolean = try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        true
    } catch (e: Exception) {
        false
    }
    val lower = url.lowercase()
    val ok = when {
        lower.contains("qr.alipay.com") || (method == "alipay" && (lower.startsWith("http://") || lower.startsWith("https://"))) -> {
            val enc = runCatching { URLEncoder.encode(url, "UTF-8") }.getOrDefault(url)
            open("alipays://platformapi/startapp?saId=10000007&qrcode=$enc") || open(url)
        }
        else -> open(url)
    }
    if (!ok) onError("未能拉起支付 App，请扫码完成支付")
}

private fun appPayLabel(method: String): String = when (method) {
    "alipay" -> "打开支付宝 App 支付"
    "wechat" -> "打开微信 App 支付"
    else -> "打开支付 App"
}

/**
 * 原生支付页四态映射（供 [ShopNativePayScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 有支付信息 → Content；无信息且加载中 → Loading；无信息且出错 → Error；其余 → Empty。
 */
internal fun shopNativePayStateOf(
    loading: Boolean,
    info: ShopPayInfo?,
    error: String?,
): McmState<ShopPayInfo> = when {
    info != null -> McmState.Content(info)
    loading -> McmState.Loading
    error != null -> McmState.Error(error)
    else -> McmState.Empty
}

/** 原生支付页首屏骨架：订单提交成功卡 + 支付方式卡 + 主按钮，使用共享 [McmSkeleton]。 */
@Composable
private fun ShopNativePaySkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                .padding(McmSpace.s3),
        ) {
            McmSkeleton(
                Modifier.width(120.dp).height(18.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            Spacer(Modifier.height(McmSpace.s2))
            repeat(2) {
                McmSkeleton(
                    Modifier.fillMaxWidth().height(13.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                Spacer(Modifier.height(McmSpace.s1))
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                .padding(McmSpace.s3),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            McmSkeleton(
                Modifier.width(96.dp).height(14.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            repeat(3) {
                McmSkeleton(
                    Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(McmRadius.sm),
                )
            }
        }
        McmSkeleton(
            Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(McmRadius.full),
        )
    }
}
