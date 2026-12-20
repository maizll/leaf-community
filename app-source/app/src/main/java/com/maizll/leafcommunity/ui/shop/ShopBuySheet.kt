package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopCartItem
import com.maizll.leafcommunity.data.api.shop.ShopDetail
import com.maizll.leafcommunity.data.api.shop.ShopInfo
import com.maizll.leafcommunity.data.api.shop.ShopSpec
import com.maizll.leafcommunity.data.api.shop.buildShopOptionsStr
import com.maizll.leafcommunity.data.api.shop.shopPriceLabel
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.launch

/** 下单面板模式：加入购物车 / 直接购买。 */
enum class ShopBuyMode { CART, BUY }

/**
 * 商品规格选择弹层（对齐大厂 SKU 选择）：
 * 只负责「选规格 + 选数量 + 加入购物车 / 立即购买」，
 * 立即购买进入全屏「确认订单」页（ShopCartCheckoutScreen）填写地址/支付方式并提交，
 * 不再在本弹层里重复展示订单预览、地址、支付方式。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopBuySheet(
    detail: ShopDetail,
    initialMode: ShopBuyMode,
    initialQty: Int = 1,
    initialOptions: Map<Int, Int> = emptyMap(),
    onDismiss: () -> Unit,
    onLoginRequired: () -> Unit,
    onOrdered: () -> Unit,
) {
    val shop = detail.shop ?: return
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val nav = LocalMcmNavigator.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val buyMode = initialMode
    val specs = shop.specs

    // 已选规格：{规格索引: 选项索引}；默认每组选第一个，再套用商品页/购物车预选。
    val picked = remember(detail.id) {
        mutableStateMapOf<Int, Int>().apply {
            specs.forEach { sp ->
                sp.opts.firstOrNull()?.let { put(sp.index, it.index) }
            }
            initialOptions.forEach { (gi, oi) ->
                if (specs.any { sp -> sp.index == gi && sp.opts.any { it.index == oi } }) {
                    put(gi, oi)
                }
            }
        }
    }

    var submitting by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val optionKey = buildShopOptionsStr(specs, picked)
    // 规格-库存联动：有 SKU 库存表（stockMap）时按当前选中规格组取真实库存，
    // 无库存表时退回商品总库存（-1 不限）。售罄组合禁止下单，数量上限=该规格库存。
    val selectedStock = specStock(shop, optionKey)
    val soldOut = selectedStock == 0
    val maxQty = when {
        selectedStock > 0 -> selectedStock
        selectedStock < 0 -> 99
        else -> 1
    }
    var qty by remember(detail.id) { mutableStateOf(initialQty.coerceIn(1, maxQty)) }
    androidx.compose.runtime.LaunchedEffect(selectedStock) {
        if (qty > maxQty) qty = maxQty
        if (qty < 1) qty = 1
    }

    val specText = specs.mapNotNull { sp ->
        val oi = picked[sp.index]
        sp.opts.firstOrNull { it.index == oi }?.name
    }.filter { it.isNotBlank() }.joinToString(" / ")

    fun validate(): String? {
        if (optionKey == null) return "请选择" + specs.joinToString(" / ") { it.name }
        if (soldOut) return "该规格已售罄，请选择其他规格"
        return null
    }

    fun addCart() {
        if (submitting) return
        errorText = validate()
        if (errorText != null) return
        if (Session.state.value.user == null) {
            onLoginRequired()
            return
        }
        submitting = true
        scope.launch {
            try {
                ShopApi.cartAdd(detail.id, optionKey ?: "0", qty)
                toast.show("已加入购物车")
                onDismiss()
            } catch (e: Exception) {
                errorText = shopErrorMessage(e)
            } finally {
                submitting = false
            }
        }
    }

    fun goCheckout() {
        if (submitting) return
        errorText = validate()
        if (errorText != null) return
        val item = ShopCartItem(
            id = detail.id,
            okey = optionKey ?: "0",
            title = detail.title,
            thumb = shop.gallery.firstOrNull() ?: detail.cover,
            price = shop.price,
            count = qty,
            subtotal = shop.price * qty,
        )
        onDismiss()
        nav.push("确认订单") {
            ShopCartCheckoutScreen(
                items = listOf(item),
                directBuy = true,
                directSpecText = specText,
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!submitting) onDismiss() },
        sheetState = sheetState,
        containerColor = McmColors.bg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(start = McmSpace.gutter, end = McmSpace.gutter, bottom = McmSpace.s6),
        ) {
            // 头部：商品图 + 价格 + 标题 + 库存
            Row(verticalAlignment = Alignment.Top) {
                McmImage(
                    model = shop.gallery.firstOrNull() ?: detail.cover,
                    contentDescription = detail.title,
                    modifier = Modifier.size(80.dp),
                    shape = RoundedCornerShape(McmRadius.sm),
                    background = McmColors.bg3,
                )
                Spacer(Modifier.width(McmSpace.s3))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = shopPriceLabel(shop.price, shop.unit),
                        fontSize = McmFont.f20,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.brand,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = detail.title.ifBlank { "商品" },
                        fontSize = McmFont.f13,
                        color = McmColors.text2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Text(
                        text = when {
                            soldOut -> "该规格已售罄"
                            selectedStock >= 0 -> "库存 $selectedStock 件"
                            else -> "库存充足"
                        },
                        fontSize = McmFont.f12,
                        color = if (soldOut) McmColors.brand else McmColors.text3,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(if (soldOut) McmColors.brandSoft else McmColors.bg2)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "关闭",
                    fontSize = McmFont.f13,
                    color = McmColors.text3,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .clickable(enabled = !submitting) { onDismiss() }
                        .padding(horizontal = McmSpace.s1, vertical = McmSpace.s1),
                )
            }

            // 规格
            specs.forEach { sp ->
                Spacer(Modifier.height(McmSpace.s4))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = sp.name,
                        fontSize = McmFont.f14,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                    )
                    if (specText.isNotBlank()) {
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = "已选 ${sp.opts.firstOrNull { it.index == picked[sp.index] }?.name.orEmpty()}",
                            fontSize = McmFont.f11,
                            color = McmColors.text4,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s2))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                ) {
                    sp.opts.forEach { opt ->
                        SelectChip(
                            label = opt.name,
                            selected = picked[sp.index] == opt.index,
                            enabled = !submitting && optionInStock(shop, specs, selectedStock, sp.index, opt.index),
                        ) {
                            picked[sp.index] = opt.index
                            errorText = null
                        }
                    }
                }
            }

            // 数量
            Spacer(Modifier.height(McmSpace.s4))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "购买数量",
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    modifier = Modifier.weight(1f),
                )
                QtyStepper(qty = qty, max = maxQty, enabled = !submitting && !soldOut) {
                    qty = it
                    errorText = null
                }
            }

            errorText?.let {
                Spacer(Modifier.height(McmSpace.s3))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ShopErrorText(it, Modifier.weight(1f))
                    if (it.contains("登录")) {
                        TextButton(onClick = { onLoginRequired() }) {
                            Text("去登录", fontSize = McmFont.f13, color = McmColors.brand)
                        }
                    }
                }
            }

            Spacer(Modifier.height(McmSpace.s4))
            Button(
                onClick = {
                    when (buyMode) {
                        ShopBuyMode.CART -> addCart()
                        ShopBuyMode.BUY -> goCheckout()
                    }
                },
                enabled = !submitting && !soldOut && optionKey != null,
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.brand,
                    contentColor = McmColors.bg,
                    disabledContainerColor = McmColors.bg3,
                    disabledContentColor = McmColors.text4,
                ),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (submitting) {
                    CircularProgressIndicator(color = McmColors.bg, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                } else {
                    Text(
                        text = when (buyMode) {
                            ShopBuyMode.CART -> "加入购物车"
                            ShopBuyMode.BUY -> "立即购买"
                        },
                        fontSize = McmFont.f15,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** 当前规格串对应的库存：优先 SKU 库存表（stockMap），没有 SKU 表时用商品总库存（-1=不限）。 */
private fun specStock(shop: ShopInfo, key: String?): Int {
    if (key == null) return 0
    return if (shop.stockMap.isNotEmpty()) (shop.stockMap[key] ?: 0) else shop.stock
}

/**
 * 规格-库存联动：该选项在「其它规格保持当前选择」的所有组合里是否至少有一个有库存。
 * 无 SKU 表时只按总库存判断（0 售罄）；没有任何组合可售时返回 false 以禁用该选项。
 */
private fun optionInStock(
    shop: ShopInfo,
    specs: List<ShopSpec>,
    selectedStock: Int,
    spIndex: Int,
    optIndex: Int,
): Boolean {
    if (shop.stock == 0) return false
    if (shop.stockMap.isEmpty()) return true
    fun walk(i: Int, chosen: MutableMap<Int, Int>): Boolean {
        if (i >= specs.size) {
            val key = buildShopOptionsStr(specs, chosen) ?: return false
            return (shop.stockMap[key] ?: 0) > 0
        }
        val sp = specs[i]
        val choices = if (sp.index == spIndex) listOf(optIndex) else sp.opts.map { it.index }
        for (c in choices) {
            chosen[sp.index] = c
            if (walk(i + 1, chosen)) return true
        }
        chosen.remove(sp.index)
        return false
    }
    return walk(0, LinkedHashMap())
}
