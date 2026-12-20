package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.BorderStroke
import android.content.Intent
import android.net.Uri
import com.maizll.leafcommunity.data.api.shop.ShopContacts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.shop.AfterSaleRecord
import com.maizll.leafcommunity.data.api.shop.ShopOrder
import com.maizll.leafcommunity.data.api.shop.ShopOrderDetail
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import androidx.compose.runtime.rememberCoroutineScope
import com.maizll.leafcommunity.data.api.shop.ShopAddress
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import kotlinx.coroutines.launch
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 我的订单（mobile_community_get_orders）。
 * H5 商城「我的订单」入口的等价实现：列表（状态筛选 + 客户端分页）→ 订单详情。
 * 后端 get_orders 固定返回最近 40 条且忽略 page/status 参数，因此筛选与翻页在客户端做。
 */
@Composable
fun ShopOrderScreen(onOpenDetail: (Long) -> Unit) {
    val nav = LocalMcmNavigator.current
    val vm: ShopOrdersViewModel = viewModel()
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.load() }

    var commentOrder by remember { mutableStateOf<ShopOrder?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        ShopOrderFilterBar(selected = state.filter, onSelect = { vm.setFilter(it) })
        Box(Modifier.fillMaxWidth().weight(1f)) {
            val visible = state.visible()
            when {
                state.items.isEmpty() && state.loading -> StateView(StateUi.Loading)
                state.items.isEmpty() && state.error != null ->
                    StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.load() })
                state.items.isEmpty() && !state.loaded -> StateView(StateUi.Loading)
                state.items.isEmpty() -> StateView(StateUi.Empty("还没有订单"))
                visible.isEmpty() -> StateView(StateUi.Empty("没有该状态的订单"))
                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(McmSpace.gutter),
                    verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
                ) {
                    items(visible, key = { it.id }) { order ->
                        ShopOrderCard(
                            order = order,
                            onClick = { onOpenDetail(order.id) },
                            onComment = { commentOrder = order },
                            onPay = { nav.push("订单支付") { ShopNativePayScreen(orderId = order.id) } },
                        )
                    }
                    item(key = "orders_footer") {
                        OrderListFooter(
                            visibleCount = visible.size,
                            filteredCount = state.filteredAll().size,
                            hasMore = state.hasMorePages(),
                            onLoadMore = { vm.loadMore() },
                        )
                    }
                }
            }
        }
    }

    commentOrder?.let { order ->
        ShopOrderCommentDialog(
            orderId = order.id,
            title = order.title,
            onDismiss = { commentOrder = null },
            onDone = { vm.load() },
        )
    }
}

@Composable
private fun ShopOrderFilterBar(selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
        horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        SHOP_ORDER_FILTERS.forEach { f ->
            SelectChip(label = f.label, selected = selected == f.key) { onSelect(f.key) }
        }
    }
}

@Composable
private fun OrderListFooter(
    visibleCount: Int,
    filteredCount: Int,
    hasMore: Boolean,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = McmSpace.s3),
        contentAlignment = Alignment.Center,
    ) {
        if (hasMore) {
            Text(
                text = "加载更多（已显示 $visibleCount / $filteredCount）",
                fontSize = McmFont.f13,
                color = McmColors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .clickable(onClick = onLoadMore)
                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
            )
        } else if (filteredCount > ShopOrdersUiState.PAGE_SIZE) {
            Text(
                text = "已显示全部 $filteredCount 条",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun ShopOrderCard(order: ShopOrder, onClick: () -> Unit, onComment: () -> Unit, onPay: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .clickable(onClick = onClick)
            .padding(McmSpace.s3),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "订单 ${order.orderNum.ifBlank { order.id.toString() }}",
                fontSize = McmFont.f12,
                color = McmColors.text3,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(McmSpace.s2))
            Text(
                text = order.statusText.ifBlank { order.status },
                fontSize = McmFont.f12,
                color = McmColors.brand,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(McmSpace.s2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            McmImage(
                model = order.thumb,
                contentDescription = order.title,
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(McmRadius.sm),
                background = McmColors.bg3,
            )
            Spacer(Modifier.width(McmSpace.s2))
            Column(Modifier.weight(1f)) {
                Text(
                    text = order.title.ifBlank { "商品" },
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = listOf(order.time, "x${order.count}")
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                )
            }
            if (order.price.isNotBlank()) {
                Spacer(Modifier.width(McmSpace.s2))
                Text(
                    text = "￥${order.price}",
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
            }
        }
        Spacer(Modifier.height(McmSpace.s2))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (order.canPay) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brand)
                        .clickable(onClick = onPay)
                        .padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
                ) {
                    Text(
                        text = "去支付",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.bg,
                    )
                }
                Spacer(Modifier.width(McmSpace.s2))
            }
            if (order.canComment) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brandSoft)
                        .clickable(onClick = onComment)
                        .padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
                ) {
                    Text(
                        text = "评价",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brand,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "查看详情 ›",
                fontSize = McmFont.f12,
                color = McmColors.brand,
            )
        }
    }
}

/** 订单详情（mobile_community_get_order_detail）：商品 / 收货信息 / 物流轨迹 / 评价 / 售后。 */
@Composable
fun ShopOrderDetailScreen(orderId: Long) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var confirming by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    var showCancel by remember { mutableStateOf(false) }
    var showAddress by remember { mutableStateOf(false) }
    var addresses by remember { mutableStateOf<List<ShopAddress>>(emptyList()) }
    var selectedAddress by remember { mutableStateOf<ShopAddress?>(null) }
    var loadingAddresses by remember { mutableStateOf(false) }
    var savingAddress by remember { mutableStateOf(false) }
    var cancelReason by remember { mutableStateOf(CANCEL_REASONS.first()) }
    var cancelling by remember { mutableStateOf(false) }
    val vm: ShopOrderDetailViewModel = viewModel(key = "shop_order_detail_$orderId") {
        ShopOrderDetailViewModel(orderId)
    }
    val state by vm.state.collectAsState()
    LaunchedEffect(Unit) {
        vm.load()
        vm.loadAfterSaleRecords()
    }

    var showComment by remember { mutableStateOf(false) }
    var showAfterSale by remember { mutableStateOf(false) }
    var showContacts by remember { mutableStateOf(false) }
    var contacts by remember { mutableStateOf<ShopContacts?>(null) }
    var contactsLoading by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            state.detail == null && state.loading -> StateView(StateUi.Loading)
            state.detail == null && state.error != null ->
                StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.refreshAll() })
            state.detail == null -> StateView(StateUi.Empty("订单不存在"))
            else -> ShopOrderDetailContent(
                detail = state.detail!!,
                records = state.records,
                confirming = confirming,
                onConfirmReceive = {
                    val d = state.detail ?: return@ShopOrderDetailContent
                    if (confirming || d.receiveNonce.isBlank()) return@ShopOrderDetailContent
                    confirming = true
                    scope.launch {
                        try {
                            val (ok, msg) = ShopApi.confirmReceive(d.id, d.receiveNonce)
                            toast.show(msg.ifBlank { if (ok) "确认收货成功" else "确认收货失败" })
                            if (ok) vm.refreshAll()
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "确认收货失败" } ?: "确认收货失败")
                        } finally {
                            confirming = false
                        }
                    }
                },
                closing = cancelling,
                onCancelOrder = { showCancel = true },
                onModifyAddress = {
                    showAddress = true
                    selectedAddress = null
                    if (addresses.isEmpty()) {
                        loadingAddresses = true
                        scope.launch {
                            try {
                                addresses = ShopApi.getAddresses().items
                            } catch (e: Exception) {
                                toast.show(e.message?.ifBlank { "地址加载失败" } ?: "地址加载失败")
                            } finally {
                                loadingAddresses = false
                            }
                        }
                    }
                },
                onComment = { showComment = true },
                onAfterSale = { showAfterSale = true },
                onContact = {
                    showContacts = true
                    if (contacts == null && !contactsLoading) {
                        contactsLoading = true
                        scope.launch {
                            try { contacts = ShopApi.getShopContacts() } catch (e: Exception) { toast.show(e.message?.ifBlank { "客服信息加载失败" } ?: "客服信息加载失败") } finally { contactsLoading = false }
                        }
                    }
                },
            )
        }
    }

    val detail = state.detail
    if (showComment && detail != null) {
        ShopOrderCommentDialog(
            orderId = detail.id,
            title = detail.productTitle,
            onDismiss = { showComment = false },
            onDone = { vm.refreshAll() },
        )
    }
    if (showAfterSale && detail != null) {
        ShopAfterSaleDialog(
            orderId = detail.id,
            onDismiss = { showAfterSale = false },
            onDone = { vm.refreshAll() },
        )
    }
    if (showContacts) {
        AlertDialog(
            onDismissRequest = { showContacts = false },
            title = { Text("联系客服") },
            text = {
                Column {
                    val cs = contacts
                    if (contactsLoading && cs == null) {
                        Text("加载中…", fontSize = McmFont.f12, color = McmColors.text3)
                    } else if (cs == null || !cs.enabled) {
                        Text("商家暂未配置客服联系方式", fontSize = McmFont.f12, color = McmColors.text3)
                    } else {
                        cs.items.forEach { c ->
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(c.name, fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                if (c.desc.isNotBlank()) Text(c.desc, fontSize = McmFont.f11, color = McmColors.text3)
                                if (c.img.isNotBlank()) McmImage(model = c.img, contentDescription = c.name, modifier = Modifier.fillMaxWidth().height(160.dp).padding(top = 6.dp), background = McmColors.bg2)
                                if (c.link.isNotBlank()) TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(c.link))) } }) { Text("打开", color = McmColors.brand) }
                            }
                        }
                        if (cs.msgS) Text("也可通过商家主页私信联系", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showContacts = false }) { Text("关闭", color = McmColors.brand) } },
        )
    }
    if (showCancel && detail != null) {
        AlertDialog(
            onDismissRequest = { if (!cancelling) showCancel = false },
            title = { Text("取消订单") },
            text = {
                Column {
                    Text("请选择取消原因", fontSize = McmFont.f12, color = McmColors.text3)
                    Spacer(Modifier.height(6.dp))
                    CANCEL_REASONS.forEach { r ->
                        TextButton(enabled = !cancelling, onClick = { cancelReason = r }) {
                            Text(
                                text = (if (cancelReason == r) "● " else "○ ") + r,
                                color = if (cancelReason == r) McmColors.brand else McmColors.text2,
                                fontSize = McmFont.f13,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !cancelling && detail.closeNonce.isNotBlank(), onClick = {
                    if (cancelling) return@TextButton
                    cancelling = true
                    scope.launch {
                        try {
                            val (ok, msg) = ShopApi.closeOrder(detail.id, detail.closeNonce, cancelReason)
                            toast.show(msg.ifBlank { if (ok) "订单已取消" else "取消失败" })
                            if (ok) {
                                showCancel = false
                                vm.refreshAll()
                            }
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "取消失败" } ?: "取消失败")
                        } finally {
                            cancelling = false
                        }
                    }
                }) { Text(if (cancelling) "取消中…" else "确认取消", color = McmColors.badgeV) }
            },
            dismissButton = { TextButton(onClick = { if (!cancelling) showCancel = false }) { Text("再想想") } },
        )
    }

    if (showAddress && detail != null) {
        AlertDialog(
            onDismissRequest = { if (!savingAddress) showAddress = false },
            title = { Text("修改收货地址") },
            text = {
                Column {
                    if (loadingAddresses) {
                        Text("地址加载中…", fontSize = McmFont.f12, color = McmColors.text3)
                    } else if (addresses.isEmpty()) {
                        Text("还没有收货地址，请先在地址管理中添加", fontSize = McmFont.f12, color = McmColors.text3)
                    } else {
                        addresses.forEach { a ->
                            TextButton(enabled = !savingAddress, onClick = { selectedAddress = a }) {
                                Text(
                                    text = (if (selectedAddress?.id == a.id) "● " else "○ ") + a.name + " " + a.phone + "\n" + a.fullAddress,
                                    color = if (selectedAddress?.id == a.id) McmColors.brand else McmColors.text2,
                                    fontSize = McmFont.f12,
                                )
                            }
                        }
                    }
                    Text("提交后需商家确认，确认前订单按原地址处理", fontSize = McmFont.f11, color = McmColors.text4)
                }
            },
            confirmButton = {
                TextButton(enabled = !savingAddress && selectedAddress != null && detail.modifyAddressNonce.isNotBlank(), onClick = {
                    val a = selectedAddress ?: return@TextButton
                    if (savingAddress) return@TextButton
                    val json = org.json.JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("phone", a.phone)
                        put("province", a.province)
                        put("city", a.city)
                        put("county", a.county)
                        put("address", a.address)
                    }.toString()
                    savingAddress = true
                    scope.launch {
                        try {
                            val (ok, msg) = ShopApi.modifyOrderAddress(detail.id, detail.modifyAddressNonce, json)
                            toast.show(msg.ifBlank { if (ok) "修改申请已提交" else "提交失败" })
                            if (ok) {
                                showAddress = false
                                vm.refreshAll()
                            }
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "提交失败" } ?: "提交失败")
                        } finally {
                            savingAddress = false
                        }
                    }
                }) { Text(if (savingAddress) "提交中…" else "提交申请", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!savingAddress) showAddress = false }) { Text("取消") } },
        )
    }
}

private val CANCEL_REASONS = listOf("暂时不需要了", "价格不合适", "信息填写错误", "支付遇到问题", "商家原因", "其他原因")

@Composable
private fun ShopOrderDetailContent(
    detail: ShopOrderDetail,
    records: List<AfterSaleRecord>,
    confirming: Boolean,
    closing: Boolean,
    onConfirmReceive: () -> Unit,
    onCancelOrder: () -> Unit,
    onModifyAddress: () -> Unit,
    onContact: () -> Unit,
    onComment: () -> Unit,
    onAfterSale: () -> Unit,
) {
    val nav = LocalMcmNavigator.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = McmSpace.s6),
    ) {
        // 待支付订单：直接拉起主题收银台（App 内 WebView，微信/支付宝扫码或跳转支付）
        if (detail.canPay && detail.payUrl.isNotBlank()) {
            item(key = "order_pay_entry") {
                val nav = LocalMcmNavigator.current
                val shape = RoundedCornerShape(McmRadius.md)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = McmSpace.gutter, end = McmSpace.gutter, top = McmSpace.s3)
                        .clip(shape)
                        .background(McmColors.bg)
                        .border(1.dp, McmColors.line, shape)
                        .padding(McmSpace.s3),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "订单待支付",
                            fontSize = McmFont.f15,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "¥ ${detail.price}",
                            fontSize = McmFont.f15,
                            fontWeight = FontWeight.Bold,
                            color = McmColors.brand,
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s2))
                    Button(
                        onClick = {
                            nav.push("订单支付") { ShopNativePayScreen(orderId = detail.id) }
                        },
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brand,
                            contentColor = McmColors.bg,
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        Text("去支付", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            val headShape = RoundedCornerShape(McmRadius.md)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = McmSpace.gutter, end = McmSpace.gutter, top = McmSpace.s3)
                    .clip(headShape)
                    .background(McmColors.bg)
                    .border(1.dp, McmColors.line, headShape)
                    .padding(McmSpace.s3),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = detail.statusText.ifBlank { detail.status },
                        fontSize = McmFont.f18,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.brand,
                        modifier = Modifier.weight(1f),
                    )
                    if (detail.price.isNotBlank()) {
                        Text(
                            text = "￥${detail.price}",
                            fontSize = McmFont.f18,
                            fontWeight = FontWeight.Bold,
                            color = McmColors.text,
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s2))
                DetailKeyValue("订单号", detail.orderNum.ifBlank { detail.id.toString() })
                if (detail.time.isNotBlank()) DetailKeyValue("下单时间", detail.time)
                if (detail.payTime.isNotBlank()) DetailKeyValue("支付时间", detail.payTime)
                if (detail.payType.isNotBlank()) DetailKeyValue("支付方式", detail.payType)
            }
        }
        item {
            SectionCard(title = "商品") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    McmImage(
                        model = detail.productThumb,
                        contentDescription = detail.productTitle,
                        modifier = Modifier.size(64.dp),
                        shape = RoundedCornerShape(McmRadius.sm),
                        background = McmColors.bg3,
                    )
                    Spacer(Modifier.width(McmSpace.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = detail.productTitle.ifBlank { "商品" },
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "x${detail.productCount}",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                        )
                    }
                }
            }
        }
        if (detail.consigneeName.isNotBlank() || detail.consigneePhone.isNotBlank() || detail.consigneeAddress.isNotBlank()) {
            item {
                SectionCard(title = "收货信息") {
                    if (detail.consigneeName.isNotBlank() || detail.consigneePhone.isNotBlank()) {
                        Text(
                            text = listOf(detail.consigneeName, detail.consigneePhone)
                                .filter { it.isNotBlank() }
                                .joinToString("  "),
                            fontSize = McmFont.f14,
                            color = McmColors.text,
                        )
                    }
                    if (detail.consigneeAddress.isNotBlank()) {
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(detail.consigneeAddress, fontSize = McmFont.f13, color = McmColors.text2)
                    }
                }
            }
        }
        if (detail.status != "0") {
            item {
                SectionCard(title = "发货信息") {
                    val s = detail.shipping
                    val head = when {
                        s == null -> "暂无发货信息"
                        s.isAuto -> listOf(s.deliveryTypeName.ifBlank { "自动发货" }, s.statusText).filter { it.isNotBlank() }.joinToString(" · ")
                        s.status > 0 -> s.statusText.ifBlank { "已发货" }
                        else -> s.statusText.ifBlank { "等待商家发货" }
                    }
                    Text(head, fontSize = McmFont.f14, color = McmColors.text)
                    if (s?.deliveryContent?.isNotBlank() == true) {
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = s.deliveryContent,
                            fontSize = McmFont.f13,
                            lineHeight = McmFont.f13 * 1.55f,
                            color = McmColors.text2,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    } else if (s != null && s.deliveryTime.isNotBlank()) {
                        Spacer(Modifier.height(McmSpace.s1))
                        Text("发货时间：${s.deliveryTime}", fontSize = McmFont.f12, color = McmColors.text3)
                    }
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedButton(
                        onClick = { nav.push("发货信息") { ShopDeliveryScreen(orderId = detail.id) } },
                        shape = RoundedCornerShape(McmRadius.full),
                        border = BorderStroke(1.dp, McmColors.line2),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.brand),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                    ) { Text("查看发货信息", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        if (detail.expressCompany.isNotBlank() || detail.expressNumber.isNotBlank() || detail.traces.isNotEmpty()) {
            item {
                SectionCard(title = "物流信息") {
                    val head = listOf(detail.expressCompany, detail.expressNumber)
                        .filter { it.isNotBlank() }
                        .joinToString("  ")
                    if (head.isNotBlank()) {
                        Text(head, fontSize = McmFont.f14, color = McmColors.text)
                    }
                    detail.traces.forEach { trace ->
                        Spacer(Modifier.height(McmSpace.s2))
                        Column(Modifier.fillMaxWidth()) {
                            if (trace.time.isNotBlank()) {
                                Text(trace.time, fontSize = McmFont.f12, color = McmColors.text3)
                            }
                            if (trace.text.isNotBlank()) {
                                Text(trace.text, fontSize = McmFont.f13, color = McmColors.text2)
                            }
                        }
                    }
                }
            }
        }
        if (records.isNotEmpty()) {
            item {
                SectionCard(title = "售后记录") {
                    records.forEachIndexed { idx, r ->
                        if (idx > 0) {
                            Spacer(Modifier.height(McmSpace.s2))
                            Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
                            Spacer(Modifier.height(McmSpace.s2))
                        }
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = r.typeText.ifBlank { "售后" },
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = r.statusText.ifBlank { afterSaleStatusFallback(r.status) },
                                    fontSize = McmFont.f12,
                                    color = McmColors.brand,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            if (r.price > 0) DetailKeyValue("金额", "￥${formatShopPrice(r.price)}")
                            if (r.reason.isNotBlank()) DetailKeyValue("原因", r.reason)
                            if (r.remark.isNotBlank()) DetailKeyValue("说明", r.remark)
                            if (r.authorRemark.isNotBlank()) DetailKeyValue("商家回复", r.authorRemark)
                            DetailKeyValue(
                                "时间",
                                "申请 ${r.applyTime.ifBlank { "—" }}" +
                                    if (r.endTime.isNotBlank()) " · 完成 ${r.endTime}" else "",
                            )
                        }
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (true) {
                    OutlinedButton(
                        onClick = onContact,
                        shape = RoundedCornerShape(McmRadius.full),
                        border = BorderStroke(1.dp, McmColors.line2),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.text2),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Text("客服", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (detail.canModifyAddress) {
                    OutlinedButton(
                        onClick = onModifyAddress,
                        shape = RoundedCornerShape(McmRadius.full),
                        border = BorderStroke(1.dp, McmColors.line2),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.brand),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Text("修改地址", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (detail.canClose) {
                    OutlinedButton(
                        onClick = onCancelOrder,
                        enabled = !closing,
                        shape = RoundedCornerShape(McmRadius.full),
                        border = BorderStroke(1.dp, McmColors.line2),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.badgeV),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Text(if (closing) "取消中…" else "取消订单", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (detail.canConfirmReceive) {
                    Button(
                        onClick = onConfirmReceive,
                        enabled = !confirming,
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brand,
                            contentColor = McmColors.bg,
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Text(if (confirming) "确认中…" else "确认收货", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (detail.canComment) {
                    Button(
                        onClick = onComment,
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brand,
                            contentColor = McmColors.bg,
                        ),
                        contentPadding = PaddingValues(0.dp),
                        modifier = Modifier.weight(1f).height(42.dp),
                    ) {
                        Text("评价这单", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(
                    onClick = onAfterSale,
                    shape = RoundedCornerShape(McmRadius.full),
                    border = BorderStroke(1.dp, McmColors.line2),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.brand),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.weight(1f).height(42.dp),
                ) {
                    Text("申请售后", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun afterSaleStatusFallback(status: Int): String = when (status) {
    1 -> "待处理"
    2 -> "处理中"
    3 -> "处理完成"
    4 -> "已取消"
    5 -> "已驳回"
    else -> ""
}

@Composable
private fun DetailKeyValue(key: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(
            text = key,
            fontSize = McmFont.f13,
            color = McmColors.text3,
            modifier = Modifier.width(72.dp),
        )
        Text(
            text = value,
            fontSize = McmFont.f13,
            color = McmColors.text2,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = McmSpace.gutter, end = McmSpace.gutter, top = McmSpace.s2)
            .clip(shape)
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, shape)
            .padding(McmSpace.s3),
    ) {
        Text(
            text = title,
            fontSize = McmFont.f15,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        content()
    }
}
