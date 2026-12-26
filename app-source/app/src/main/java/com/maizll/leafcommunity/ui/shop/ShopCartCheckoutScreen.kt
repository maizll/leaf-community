package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.OrderPreview
import com.maizll.leafcommunity.data.api.shop.ShopAddress
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopCartItem
import com.maizll.leafcommunity.data.api.shop.ShopOrderItem
import com.maizll.leafcommunity.data.api.shop.ShopCouponResult
import com.maizll.leafcommunity.data.api.shop.ShopOrderRequest
import com.maizll.leafcommunity.data.api.shop.ShopRequired
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.data.api.shop.shopOrderErrorText
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.profile.LoginScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val CART_PHONE_REGEX = Regex("^1[3-9]\\d{9}$")
private val CART_EMAIL_REGEX = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/**
 * 购物车多件结算（先选多件商品 → 合并预览 → 一次提交 products[pid][okey]）。
 * 预览走 mobile_community_order_preview 的 items 参数，金额/支付方式/地址邮箱要求由主题计算。
 */
@Composable
fun ShopCartCheckoutScreen(
    items: List<ShopCartItem>,
    directBuy: Boolean = false,
    directSpecText: String = "",
) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val session by Session.state.collectAsState()
    val scope = rememberCoroutineScope()

    var preview by remember { mutableStateOf<OrderPreview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    var selectedMethod by remember { mutableStateOf<String?>(null) }
    val reqValues = remember { mutableStateMapOf<String, String>() }
    var email by remember { mutableStateOf("") }
    var emailEdited by remember { mutableStateOf(false) }
    var addrName by remember { mutableStateOf("") }
    var addrPhone by remember { mutableStateOf("") }
    var addrAddress by remember { mutableStateOf("") }
    var addresses by remember { mutableStateOf<List<ShopAddress>>(emptyList()) }
    var showAddressPicker by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var couponCode by remember { mutableStateOf("") }
    var couponResult by remember { mutableStateOf<ShopCouponResult?>(null) }
    var couponChecking by remember { mutableStateOf(false) }
    var couponError by remember { mutableStateOf<String?>(null) }

    val previewKey = items.joinToString("|") { "${it.id}_${it.okey}_${it.count}" }

    LaunchedEffect(previewKey, retryTick, session.user?.id) {
        loading = true
        error = null
        if (session.user == null) {
            error = "请先登录"
            loading = false
            return@LaunchedEffect
        }
        try {
            val p = ShopApi.orderPreviewItems(
                items.map { ShopOrderItem(it.id, it.okey.ifBlank { "0" }, it.count) },
            )
            preview = p
            if (!emailEdited && email.isBlank() && p.userEmail.isNotBlank()) email = p.userEmail
            p.userRequired.forEach { req ->
                if (!reqValues.containsKey(req.name)) reqValues[req.name] = ""
            }
            if (p.payModo != "points") {
                val cur = selectedMethod
                if (cur == null || p.methods.none { it.key == cur }) {
                    selectedMethod = p.methods.firstOrNull { it.key == "balance" }?.key
                        ?: p.methods.firstOrNull()?.key
                }
            }
            if (addrName.isBlank() && addrPhone.isBlank() && addrAddress.isBlank()) {
                try {
                    val list = ShopApi.getAddresses()
                    addresses = list.items
                    val def = list.items.firstOrNull { it.isDefault } ?: list.items.firstOrNull()
                    if (def != null) {
                        addrName = def.name
                        addrPhone = def.phone
                        addrAddress = def.fullAddress
                    }
                } catch (_: Exception) {
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = shopOrderErrorText("", e.message?.takeIf { it.isNotBlank() } ?: "读取订单信息失败")
        } finally {
            loading = false
        }
    }

    fun applyCoupon() {
        val code = couponCode.trim()
        if (code.isBlank()) { couponError = "请输入优惠码"; return }
        val p = preview ?: return
        if (p.payModo == "points") { couponError = "积分支付不支持优惠码"; return }
        couponChecking = true
        couponError = null
        scope.launch {
            try {
                val r = ShopApi.checkCoupon(code, items.firstOrNull()?.id ?: 0L, p.payPrice)
                if (r.discount <= 0.0) {
                    couponResult = null
                    couponError = r.msg.ifBlank { "优惠码未产生优惠" }
                } else {
                    couponResult = r
                    couponError = null
                    toast.show("优惠码可用，已减 ￥${formatShopPrice(r.discount)}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                couponResult = null
                couponError = e.message?.ifBlank { "优惠码不可用" } ?: "优惠码不可用"
            } finally {
                couponChecking = false
            }
        }
    }

    fun submit() {
        if (submitting) return
        submitError = null
        val p = preview
        if (p == null) {
            submitError = error ?: "正在计算订单金额，请稍候"
            return
        }
        if (!p.canPay) {
            submitError = "站点未启用在线支付，请先联系商家"
            return
        }
        val required = p.userRequired.map { req ->
            req.name to (reqValues[req.name]?.trim().orEmpty())
        }
        val missing: List<ShopRequired> = p.userRequired.filter { req ->
            (reqValues[req.name]?.trim().orEmpty()).isBlank()
        }
        if (missing.isNotEmpty()) {
            submitError = "请填写" + missing.joinToString("、") { it.name }
            return
        }
        val name = addrName.trim()
        val phone = addrPhone.trim()
        val address = addrAddress.trim()
        if (p.needAddress) {
            if (name.isBlank()) { submitError = "请填写收货人姓名"; return }
            if (!CART_PHONE_REGEX.matches(phone)) { submitError = "请填写正确的手机号"; return }
            if (address.isBlank()) { submitError = "请填写收货地址"; return }
        }
        val mail = email.trim()
        if (p.needEmail) {
            if (mail.isBlank() && p.emailFill == "required") {
                submitError = "请填写邮箱，用于接收发货信息"
                return
            }
            if (mail.isNotBlank() && !CART_EMAIL_REGEX.matches(mail)) {
                submitError = "邮箱格式不正确"
                return
            }
        }
        val method = if (p.payModo == "points") "points" else selectedMethod.orEmpty()
        if (p.payModo != "points" && (method.isBlank() || p.methods.none { it.key == method })) {
            submitError = "请选择支付方式"
            return
        }
        val first = items.first()
        val request = ShopOrderRequest(
            productId = first.id,
            optionsKey = first.okey.ifBlank { "0" },
            count = first.count,
            items = items.map { ShopOrderItem(it.id, it.okey.ifBlank { "0" }, it.count) },
            required = required,
            address = if (p.needAddress) {
                com.maizll.leafcommunity.data.api.shop.ShopAddressInput(name, phone, address)
            } else null,
            email = if (p.needEmail) mail else "",
            payModo = p.payModo,
            payPrice = (p.payPrice - (couponResult?.discount ?: 0.0)).coerceAtLeast(0.0),
            payPoints = p.payPoints,
            paymentMethod = method,
            coupon = couponResult?.coupon.orEmpty(),
        )
        submitting = true
        scope.launch {
            try {
                val result = ShopApi.submitOrder(request)
                if (result.success) {
                    toast.show(if (result.orderNum.isNotBlank()) "订单已提交：${result.orderNum}" else "订单已提交")
                    if (result.orderId > 0L) {
                        val useMethod = if (p.payModo == "points") "" else method
                        nav.push("订单支付") {
                            ShopNativePayScreen(
                                orderId = result.orderId,
                                initialMethod = useMethod,
                                autoPay = useMethod.isNotBlank(),
                            )
                        }
                    } else {
                        toast.show("订单已创建，请在「我的订单」查看")
                        nav.back()
                    }
                } else {
                    submitError = shopOrderErrorText(result.code, result.msg)
                }
            } catch (e: Exception) {
                submitError = e.message?.takeIf { it.isNotBlank() } ?: "下单失败，请重试"
            } finally {
                submitting = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .imePadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(McmSpace.gutter),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
        ) {
            // 商品清单
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                Text("商品清单（${items.sumOf { it.count }} 件）", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                items.forEach { it ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        McmImage(
                            model = it.thumb,
                            contentDescription = it.title,
                            modifier = Modifier.width(48.dp).height(48.dp).clip(RoundedCornerShape(McmRadius.sm)),
                            background = McmColors.bg3,
                        )
                        Spacer(Modifier.width(McmSpace.s2))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = it.title.ifBlank { "商品" },
                                fontSize = McmFont.noteTitle,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                                maxLines = 2,
                            )
                            if (directBuy && directSpecText.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = directSpecText,
                                    fontSize = McmFont.caption,
                                    color = McmColors.text3,
                                    maxLines = 2,
                                )
                            }
                        }
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = "×${it.count}",
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            style = McmText.tnum,
                        )
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = "￥${formatShopPrice(it.subtotal)}",
                            fontSize = McmFont.noteTitle,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.brandText,
                            style = McmText.tnum,
                        )
                    }
                }
            }

            // 优惠码（主题 coupon_post_s 开关开启时后端才可用）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s3),
            ) {
                Text("优惠码", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                Spacer(Modifier.height(McmSpace.s2))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = couponCode,
                        onValueChange = { couponCode = it; couponResult = null; couponError = null },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !couponChecking && !submitting,
                        placeholder = { Text("请输入优惠码", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                        shape = RoundedCornerShape(McmRadius.md),
                    )
                    Spacer(Modifier.width(McmSpace.s2))
                    TextButton(onClick = { applyCoupon() }, enabled = !couponChecking && !submitting) {
                        Text(if (couponChecking) "校验中…" else "使用", fontSize = McmFont.f13, color = McmColors.brand)
                    }
                }
                if (couponResult != null) {
                    Text(
                        text = "已使用：${couponResult!!.coupon}" + (if (couponResult!!.discountText.isNotBlank()) "（${couponResult!!.discountText}）" else "") + "，减 ￥${formatShopPrice(couponResult!!.discount)}",
                        fontSize = McmFont.f12, color = McmColors.brand,
                    )
                }
                if (couponError != null) {
                    Text(couponError.orEmpty(), fontSize = McmFont.f12, color = McmColors.badgeV)
                }
            }

            when {
                session.user == null -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg)
                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                        .padding(McmSpace.s4),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("登录后结算", fontSize = McmFont.f14, color = McmColors.text3)
                    Spacer(Modifier.height(McmSpace.s2))
                    Button(
                        onClick = { nav.push("登录") { LoginScreen() } },
                        shape = RoundedCornerShape(McmRadius.full),
                        modifier = Modifier.height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brandFill,
                            contentColor = McmColors.onBrand,
                        ),
                    ) { Text("去登录", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold) }
                }

                else -> {
                    // 预览四态交给共享 McmStateView：loading→骨架 / error 可重试 / content→下单表单
                    val checkoutState = shopCheckoutStateOf(
                        loading = loading,
                        preview = preview,
                        error = error,
                    )
                    McmStateView(
                        state = checkoutState,
                        modifier = Modifier.fillMaxWidth(),
                        onRetry = { retryTick++ },
                        loading = { CheckoutPreviewSkeleton() },
                        content = { p ->
                            if (p.userRequired.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.md))
                                        .background(McmColors.bg)
                                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                        .padding(McmSpace.s3),
                                ) {
                                    Text("商品信息", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                    p.userRequired.forEach { req ->
                                        Spacer(Modifier.height(McmSpace.s2))
                                        OutlinedTextField(
                                            value = reqValues[req.name].orEmpty(),
                                            onValueChange = { reqValues[req.name] = it; submitError = null },
                                            label = { Text(if (req.desc.isNotBlank()) "${req.name}（${req.desc}）" else req.name, fontSize = McmFont.f12) },
                                            singleLine = true,
                                            enabled = !submitting,
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            if (p.needEmail) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.md))
                                        .background(McmColors.bg)
                                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                        .padding(McmSpace.s3),
                                ) {
                                    Text(
                                        if (p.emailFill == "required") "邮箱 *" else "邮箱",
                                        fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text,
                                    )
                                    Spacer(Modifier.height(McmSpace.s2))
                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = { email = it; emailEdited = true; submitError = null },
                                        placeholder = { Text("用于接收发货信息") },
                                        singleLine = true,
                                        enabled = !submitting,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            if (p.needAddress) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.md))
                                        .background(McmColors.bg)
                                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                        .padding(McmSpace.s3),
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            "收货信息",
                                            fontSize = McmFont.f14,
                                            fontWeight = FontWeight.SemiBold,
                                            color = McmColors.text,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TextButton(onClick = { showAddressPicker = true }, enabled = !submitting) {
                                            Text(
                                                text = if (addresses.isEmpty()) "地址簿 / 新建" else "地址簿",
                                                fontSize = McmFont.f13,
                                                color = McmColors.brand,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(McmSpace.s2))
                                    Text("收货人", fontSize = McmFont.caption, color = McmColors.text3)
                                    Spacer(Modifier.height(McmSpace.s1))
                                    OutlinedTextField(
                                        value = addrName, onValueChange = { addrName = it; submitError = null },
                                        placeholder = { Text("收货人姓名", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                                        singleLine = true, enabled = !submitting,
                                        shape = RoundedCornerShape(McmRadius.md),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(McmSpace.s3))
                                    Text("手机号", fontSize = McmFont.caption, color = McmColors.text3)
                                    Spacer(Modifier.height(McmSpace.s1))
                                    OutlinedTextField(
                                        value = addrPhone, onValueChange = { addrPhone = it; submitError = null },
                                        placeholder = { Text("手机号", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                                        singleLine = true, enabled = !submitting,
                                        shape = RoundedCornerShape(McmRadius.md),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(McmSpace.s3))
                                    Text("详细地址", fontSize = McmFont.caption, color = McmColors.text3)
                                    Spacer(Modifier.height(McmSpace.s1))
                                    OutlinedTextField(
                                        value = addrAddress, onValueChange = { addrAddress = it; submitError = null },
                                        placeholder = { Text("详细地址", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                                        enabled = !submitting,
                                        shape = RoundedCornerShape(McmRadius.md),
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }

                            if (p.payModo != "points" && p.methods.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.md))
                                        .background(McmColors.bg)
                                        .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                        .padding(McmSpace.s3),
                                ) {
                                    Text("支付方式", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                    p.methods.forEach { m ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .selectable(selected = selectedMethod == m.key, enabled = !submitting) {
                                                    selectedMethod = m.key
                                                    submitError = null
                                                }
                                                .padding(vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            RadioButton(
                                                selected = selectedMethod == m.key,
                                                onClick = { selectedMethod = m.key; submitError = null },
                                                enabled = !submitting,
                                                colors = RadioButtonDefaults.colors(selectedColor = McmColors.brand),
                                            )
                                            Text(m.name, fontSize = McmFont.f14, color = McmColors.text)
                                        }
                                    }
                                }
                            }

                            // 价格明细
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(McmRadius.md))
                                    .background(McmColors.bg)
                                    .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                    .padding(McmSpace.s3),
                                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
                            ) {
                                Text("价格明细", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                Spacer(Modifier.height(McmSpace.s1))
                                Row {
                                    Text("商品金额", fontSize = McmFont.f13, color = McmColors.text3, modifier = Modifier.weight(1f))
                                    Text("￥${formatShopPrice(p.totalPrice)}", fontSize = McmFont.f13, color = McmColors.text2)
                                }
                                if (p.discount > 0) {
                                    Row {
                                        Text("优惠", fontSize = McmFont.f13, color = McmColors.text3, modifier = Modifier.weight(1f))
                                        Text("-￥${formatShopPrice(p.discount)}", fontSize = McmFont.f13, color = McmColors.brand)
                                    }
                                }
                                if (couponResult != null) {
                                    Row {
                                        Text("优惠码", fontSize = McmFont.f13, color = McmColors.text3, modifier = Modifier.weight(1f))
                                        Text("-￥${formatShopPrice(couponResult!!.discount)}", fontSize = McmFont.f13, color = McmColors.brand)
                                    }
                                }
                                Row {
                                    Text("实付款", fontSize = McmFont.f13, color = McmColors.text3, modifier = Modifier.weight(1f))
                                    Text(
                                        text = if (p.payModo == "points") "${p.payPoints} 积分" else "￥${formatShopPrice((p.payPrice - (couponResult?.discount ?: 0.0)).coerceAtLeast(0.0))}",
                                        fontSize = McmFont.f16,
                                        fontWeight = FontWeight.Bold,
                                        color = McmColors.brand,
                                    )
                                }
                            }

                            submitError?.let { err ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.sm))
                                        .background(McmColors.brandSoft)
                                        .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                                ) {
                                    Text(err, fontSize = McmFont.f12, color = McmColors.brandTextOnSoft)
                                }
                            }
                        },
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(McmColors.bg)
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("实付", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.width(McmSpace.s1))
                Text(
                    text = preview?.let {
                        if (it.payModo == "points") "${it.payPoints} 积分" else "￥${formatShopPrice(it.payPrice)}"
                    } ?: "—",
                    fontSize = McmFont.noteTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandText,
                    style = McmText.tnum,
                    modifier = Modifier.weight(1f),
                )
                McmLoadingButton(
                    text = "提交订单",
                    loading = submitting,
                    loadingText = "提交中…",
                    onClick = { submit() },
                    enabled = !submitting && preview != null && session.user != null,
                    modifier = Modifier.height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
    if (showAddressPicker) {
        ShopAddressPickerDialog(
            initial = addresses,
            onDismiss = { showAddressPicker = false },
            onPick = { a ->
                addrName = a.name
                addrPhone = a.phone
                addrAddress = a.fullAddress
                submitError = null
                showAddressPicker = false
            },
        )
    }

}

/**
 * 结算预览四态映射（供 [ShopCartCheckoutScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中 → Loading；出错且无预览 → Error；有预览 → Content；其余 → Loading。
 * （未登录提示在调用前单独处理，不属于四态。）
 */
internal fun shopCheckoutStateOf(
    loading: Boolean,
    preview: OrderPreview?,
    error: String?,
): McmState<OrderPreview> = when {
    loading -> McmState.Loading
    error != null && preview == null -> McmState.Error(error)
    preview != null -> McmState.Content(preview)
    else -> McmState.Loading
}

/** 结算预览首屏骨架：商品信息/价格明细卡片占位，使用共享 [McmSkeleton]。 */
@Composable
private fun CheckoutPreviewSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .padding(McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        McmSkeleton(
            Modifier.width(96.dp).height(14.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth().height(14.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        McmSkeleton(
            Modifier.fillMaxWidth(0.7f).height(14.dp),
            shape = RoundedCornerShape(McmRadius.xs),
        )
        Spacer(Modifier.height(McmSpace.s2))
        McmSkeleton(
            Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(McmRadius.sm),
        )
    }
}
