package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.PointsProduct
import com.maizll.leafcommunity.data.api.profile.VipInfo
import com.maizll.leafcommunity.data.api.profile.VipProduct
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.shop.ShopNativePayScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private data class VipPick(val productId: String, val price: Double, val action: String)

/** 我的会员：大厂式套餐选择 + 底部固定主按钮 + 原生支付。 */
@Composable
fun VipScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<VipInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var pick by remember { mutableStateOf<VipPick?>(null) }
    var paying by remember { mutableStateOf(false) }
    var showMethods by remember { mutableStateOf(false) }
    var methodPick by remember { mutableStateOf("") }
    var pointsPick by remember { mutableStateOf<PointsProduct?>(null) }
    var pointsBusy by remember { mutableStateOf(false) }
    val session by Session.state.collectAsState()

    LaunchedEffect(reloadKey, session.user?.id) {
        loading = true
        error = null
        try {
            info = ProfileApi.getVip()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reloadKey++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    fun pay(method: String) {
        val p = pick ?: return
        if (paying) return
        paying = true
        scope.launch {
            try {
                // 主题 submit_order 先落库再同步发起支付，响应可能被网关拖住。
                // 下单与“查待支付订单”并行：订单一落库就立刻进收银台，不等 submit_order 响应。
                val before = runCatching { ShopApi.latestPendingOrder() }.getOrDefault(0L)
                var submitDone = false
                var submitOk = false
                var submitOrderId = 0L
                var submitMsg = ""
                var submitPaymentId = 0L
                scope.launch {
                    val r = runCatching { ShopApi.submitVipOrder(p.productId, method, info?.submitNonce.orEmpty()) }.getOrNull()
                    if (r != null) {
                        submitOk = r.success
                        submitOrderId = r.orderId
                        submitMsg = r.msg
                        submitPaymentId = r.paymentId
                    }
                    submitDone = true
                }
                var oid = 0L
                for (i in 0 until 40) {
                    delay(500)
                    if (submitOrderId > 0L) { oid = submitOrderId; break }
                    val n = runCatching { ShopApi.latestPendingOrder(submitPaymentId) }.getOrDefault(0L)
                    if (n > 0L && n != before) { oid = n; break }
                    if (submitPaymentId > 0L) {
                        val byPay = runCatching { ShopApi.latestPendingOrder(submitPaymentId) }.getOrDefault(0L)
                        if (byPay > 0L) { oid = byPay; break }
                    }
                    if (submitDone && !submitOk) break
                }
                if (oid <= 0L && submitOrderId > 0L) oid = submitOrderId
                if (oid > 0L) {
                    showMethods = false
                    nav.push("订单支付") {
                        ShopNativePayScreen(orderId = oid, initialMethod = method, autoPay = true)
                    }
                } else if (submitDone && !submitOk) {
                    toast.show(submitMsg.ifBlank { "下单失败" })
                } else {
                    // 余额支付可能已直接完成但没有待支付订单：回查会员状态
                    val fresh = runCatching { ProfileApi.getVip() }.getOrNull()
                    val old = info
                    if (fresh != null && old != null && (fresh.level > old.level || fresh.expDate != old.expDate)) {
                        toast.show("支付成功")
                        showMethods = false
                        reloadKey++
                    } else {
                        toast.show("下单响应较慢，请稍后在订单列表查看")
                    }
                }
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "下单失败" } ?: "下单失败")
            } finally {
                paying = false
            }
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        when {
            loading && info == null -> StateView(StateUi.Loading)
            info == null -> StateView(StateUi.Error(error ?: "加载失败"), onRetry = { reloadKey++ })
            info != null && !info!!.enabled -> StateView(StateUi.Empty("站点未开启会员功能"))
            else -> {
                val v = info!!
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
                ) {
                    // 当前会员卡
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.linearGradient(listOf(McmColors.brand, McmColors.brandVivid, Color(0xFFFF9A8A))))
                            .padding(McmSpace.s4),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("当前会员", fontSize = McmFont.f12, color = Color.White.copy(alpha = 0.85f))
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (v.level > 0) v.levelName.ifBlank { "VIP${v.level}" } else "未开通会员",
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                            Box(
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(24.dp)).background(Color.White.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(ProfileIcons.Crown, null, tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = if (v.level > 0) {
                                if (v.permanent) "永久有效" else "有效期至 ${v.expDate.ifBlank { "-" }}"
                            } else "开通会员，畅享全部专属权益",
                            fontSize = McmFont.f12,
                            color = Color.White.copy(alpha = 0.9f),
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s4))

                    if (v.level == 0 && v.pointsExchange && v.pointsProducts.isNotEmpty()) {
                        VipLevelHeader("积分兑换会员", "当前积分 ${v.userPoints}")
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            v.pointsProducts.forEach { pp ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(McmColors.bg).padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(pp.name.ifBlank { "会员" }, fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                        Text("${pp.time}${if (pp.unit == "month") " 个月" else if (pp.unit == "day") " 天" else ""}", fontSize = McmFont.f11, color = McmColors.text4)
                                    }
                                    Text("${pp.points} 积分", fontSize = McmFont.f13, fontWeight = FontWeight.Bold, color = McmColors.brand)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "兑换",
                                        fontSize = McmFont.f12,
                                        color = Color.White,
                                        modifier = Modifier.clip(RoundedCornerShape(McmRadius.full)).background(McmColors.brand).clickable(enabled = !pointsBusy) { pointsPick = pp }.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(McmSpace.s4))
                    }

                    if (v.level == 0) {
                        v.levels.forEach { level ->
                            VipLevelHeader(level.name.ifBlank { "VIP${level.level}" }, level.equity)
                            Spacer(Modifier.height(8.dp))
                            VipPlanGrid(
                                products = level.products,
                                selectedId = pick?.productId,
                                idFor = { p -> "payvip_${level.level}_${p.key}" },
                            ) { p ->
                                pick = VipPick("payvip_${level.level}_${p.key}", p.price, "开通")
                            }
                            Spacer(Modifier.height(McmSpace.s4))
                        }
                    } else {
                        if (v.renewProducts.isNotEmpty()) {
                            VipLevelHeader("续费套餐", "保持当前会员权益")
                            Spacer(Modifier.height(8.dp))
                            VipPlanGrid(
                                products = v.renewProducts,
                                selectedId = pick?.productId,
                                idFor = { p -> "renewvip_${v.level}_${p.key}" },
                            ) { p ->
                                pick = VipPick("renewvip_${v.level}_${p.key}", p.price, "续费")
                            }
                            Spacer(Modifier.height(McmSpace.s4))
                        }
                        if (v.upgradeProducts.isNotEmpty()) {
                            VipLevelHeader("升级套餐", "升级后立即生效")
                            Spacer(Modifier.height(8.dp))
                            VipPlanGrid(
                                products = v.upgradeProducts,
                                selectedId = pick?.productId,
                                idFor = { p -> "upgradevip_2_${p.key}" },
                            ) { p ->
                                pick = VipPick("upgradevip_2_${p.key}", p.price, "升级")
                            }
                            Spacer(Modifier.height(McmSpace.s4))
                        }
                        if (v.renewProducts.isEmpty() && v.upgradeProducts.isEmpty()) {
                            VipLevelHeader("会员权益", "")
                            Spacer(Modifier.height(8.dp))
                        }
                    }

                    VipLevelHeader("会员权益", "")
                    Spacer(Modifier.height(8.dp))
                    v.levels.forEach { level ->
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(14.dp)).background(McmColors.bg).padding(McmSpace.s3),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = level.name.ifBlank { "VIP${level.level}" },
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    modifier = Modifier.weight(1f),
                                )
                                if (level.current) {
                                    Text(
                                        text = "当前等级",
                                        fontSize = McmFont.f11,
                                        color = McmColors.brand,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(McmRadius.full))
                                            .background(McmColors.brandSoft)
                                            .padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            if (level.equity.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(level.equity, fontSize = McmFont.f12, color = McmColors.text3, lineHeight = 19.sp)
                            }
                        }
                    }
                    if (error != null) {
                        Text("刷新失败：${error.orEmpty()}", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                    Spacer(Modifier.height(84.dp))
                }

                // 底部固定购买栏
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                        .background(McmColors.bg).padding(horizontal = McmSpace.gutter, vertical = 12.dp),
                ) {
                    val p = pick
                    Button(
                        onClick = { if (p != null) showMethods = true },
                        enabled = p != null && !paying,
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brand,
                            contentColor = Color.White,
                            disabledContainerColor = McmColors.bg3,
                            disabledContentColor = McmColors.text4,
                        ),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text(
                            text = if (p != null) "立即${p.action}  ¥${"%.2f".format(p.price)}" else "请选择会员套餐",
                            fontSize = McmFont.f15,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    if (showMethods && pick != null) {
        val v = info
        val methods = v?.methods.orEmpty()
        if (methodPick.isBlank()) methodPick = methods.firstOrNull()?.key.orEmpty()
        Dialog(
            onDismissRequest = { if (!paying) showMethods = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(McmColors.bg)
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(McmColors.brandSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(ProfileIcons.Crown, null, tint = McmColors.brand, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("确认支付", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
                        Text("会员${pick!!.action} · 安全支付", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                    Text(
                        text = "¥${"%.2f".format(pick!!.price)}",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.brand,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
                Spacer(Modifier.height(10.dp))
                Text("选择支付方式", fontSize = McmFont.f12, fontWeight = FontWeight.SemiBold, color = McmColors.text3)
                Spacer(Modifier.height(4.dp))
                if (methods.isEmpty()) {
                    Text("站点未配置可用支付方式", fontSize = McmFont.f12, color = McmColors.badgeV, modifier = Modifier.padding(vertical = 8.dp))
                } else {
                    methods.forEach { m ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (methodPick == m.key) McmColors.brandSoft else McmColors.bg)
                                .clickable(enabled = !paying) { methodPick = m.key }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(22.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .border(1.5.dp, if (methodPick == m.key) McmColors.brand else McmColors.line2, RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (methodPick == m.key) {
                                    Box(Modifier.size(12.dp).clip(RoundedCornerShape(6.dp)).background(McmColors.brand))
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(m.name.ifBlank { m.key }, fontSize = McmFont.f14, color = McmColors.text, modifier = Modifier.weight(1f))
                            if (methodPick == m.key) Text("已选", fontSize = McmFont.f11, color = McmColors.brand)
                        }
                        Spacer(Modifier.height(6.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { if (methodPick.isNotBlank()) pay(methodPick) },
                    enabled = !paying && methodPick.isNotBlank() && methods.isNotEmpty(),
                    shape = RoundedCornerShape(McmRadius.full),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brand,
                        contentColor = Color.White,
                        disabledContainerColor = McmColors.bg3,
                        disabledContentColor = McmColors.text4,
                    ),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (paying) "正在创建订单…" else "确认支付 ¥${"%.2f".format(pick!!.price)}", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = { if (!paying) showMethods = false }, modifier = Modifier.fillMaxWidth()) {
                    Text("取消", color = McmColors.text3, fontSize = McmFont.f13)
                }
            }
        }
    }

    pointsPick?.let { pp ->
        AlertDialog(
            onDismissRequest = { if (!pointsBusy) pointsPick = null },
            title = { Text("积分兑换会员") },
            text = { Text("使用 ${pp.points} 积分兑换 ${pp.name}？当前积分 ${info?.userPoints ?: 0}", fontSize = McmFont.f13, color = McmColors.text2) },
            confirmButton = {
                TextButton(enabled = !pointsBusy, onClick = {
                    if (pointsBusy) return@TextButton
                    pointsBusy = true
                    scope.launch {
                        try {
                            val (ok, msg) = ShopApi.exchangeVipPoints(pp.id, info?.pointsNonce.orEmpty())
                            toast.show(msg.ifBlank { if (ok) "兑换成功" else "兑换失败" })
                            if (ok) {
                                pointsPick = null
                                reloadKey++
                            }
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "兑换失败" } ?: "兑换失败")
                        } finally {
                            pointsBusy = false
                        }
                    }
                }) { Text(if (pointsBusy) "兑换中…" else "确认兑换", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!pointsBusy) pointsPick = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun VipLevelHeader(title: String, desc: String) {
    Column {
        Text(title, fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold, color = McmColors.text)
        if (desc.isNotBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(desc, fontSize = McmFont.f11, color = McmColors.text4)
        }
    }
}

@Composable
private fun VipPlanGrid(
    products: List<VipProduct>,
    selectedId: String?,
    idFor: (VipProduct) -> String,
    onPick: (VipProduct) -> Unit,
) {
    // 1 列时卡片横排，多列时三列；使用自动换行
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        products.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                row.forEach { p ->
                    val selected = idFor(p) == selectedId
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(McmColors.bg)
                            .border(1.dp, if (selected) McmColors.brand else McmColors.line, RoundedCornerShape(14.dp))
                            .clickable { onPick(p) }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(p.timeTag.ifBlank { "会员" }, fontSize = McmFont.f12, color = McmColors.text3, maxLines = 1)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "¥${"%.2f".format(p.price)}",
                            fontSize = McmFont.f17,
                            fontWeight = FontWeight.Bold,
                            color = McmColors.brand,
                            maxLines = 1,
                        )
                        if (p.tag.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = p.tag.take(12),
                                fontSize = 10.sp,
                                color = McmColors.brand,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
