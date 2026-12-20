package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopCart
import com.maizll.leafcommunity.data.api.shop.ShopCartItem
import com.maizll.leafcommunity.data.api.shop.shopOptionsDisplay
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.launch

/**
 * 购物车（mobile_community_get_cart / cart_update / cart_del）。
 * 复用 H5 语义：数量 +/- 调 cart_update；删除调 cart_del；底部「结算」暂按单件结算，
 * 多件时提示并选中第一件，进入对应商品详情（带数量与规格串预选）再下单。
 */
@Composable
fun ShopCartScreen(
    onCheckout: (List<ShopCartItem>) -> Unit,
    onOpenItem: (ShopCartItem) -> Unit,
) {
    val vm: ShopCartViewModel = viewModel()
    val state by vm.state.collectAsState()
    // 每次进入购物车都重新拉取（下单/加购后回来能看到最新数据）
    LaunchedEffect(Unit) { vm.load() }
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var working by remember { mutableStateOf(false) }
    var showLogin by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectionInit by remember { mutableStateOf(false) }

    val cart = state.cart
    val items = cart?.items.orEmpty()
    val chosen = items.filter { it.key in selected }
    val chosenTotal = chosen.sumOf { it.subtotal }
    val chosenCount = chosen.sumOf { it.count }

    // 进入/刷新时：首次默认全选；之后保留用户勾选并剔除已不存在的项
    LaunchedEffect(cart?.items) {
        val keys = items.map { it.key }.toSet()
        selected = if (!selectionInit) keys else selected.intersect(keys)
        selectionInit = true
    }

    fun changeCount(item: ShopCartItem, next: Int) {
        if (working) return
        if (next < 1) {
            toast.show("数量不能小于 1")
            return
        }
        working = true
        scope.launch {
            try {
                ShopApi.cartUpdate(item.id, item.okey, next)
                vm.load()
            } catch (e: Exception) {
                toast.show(shopErrorMessage(e))
            } finally {
                working = false
            }
        }
    }

    fun removeItem(item: ShopCartItem) {
        if (working) return
        working = true
        scope.launch {
            try {
                ShopApi.cartDelete(item.id, item.okey)
                toast.show("已移出购物车")
                vm.load()
            } catch (e: Exception) {
                toast.show(shopErrorMessage(e))
            } finally {
                working = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            cart == null && (state.loading || !state.loaded) -> StateView(StateUi.Loading)
            cart == null && state.error != null ->
                StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.load() })
            cart == null -> StateView(StateUi.Empty("购物车为空"))
            !cart.logged -> CartLoginPrompt(onLogin = { showLogin = true })
            cart.items.isEmpty() && state.error != null ->
                StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.load() })
            cart.items.isEmpty() -> StateView(StateUi.Empty("购物车还是空的"))
            else -> ShopCartList(
                cart = cart,
                error = state.error,
                working = working,
                selected = selected,
                chosenTotal = chosenTotal,
                chosenCount = chosenCount,
                allSelected = items.isNotEmpty() && chosen.size == items.size,
                onRetry = { vm.load() },
                onMinus = { item -> changeCount(item, item.count - 1) },
                onPlus = { item -> changeCount(item, item.count + 1) },
                onDelete = { item -> removeItem(item) },
                onToggle = { item ->
                    selected = if (item.key in selected) selected - item.key else selected + item.key
                },
                onToggleAll = {
                    selected = if (chosen.size == items.size) emptySet() else items.map { it.key }.toSet()
                },
                onClickItem = { item ->
                    // 点商品主体：带着数量/规格进入商品详情重新选规格（保持原行为）
                    onOpenItem(item)
                },
                onCheckout = {
                    if (chosen.isNotEmpty()) onCheckout(chosen)
                    else toast.show("请先勾选要结算的商品")
                },
            )
        }
    }

    if (showLogin) {
        ShopLoginDialog(
            onDismiss = { showLogin = false },
            onLoggedIn = {
                showLogin = false
                vm.load()
            },
        )
    }
}

@Composable
private fun CartLoginPrompt(onLogin: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("登录后查看购物车", fontSize = McmFont.f14, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s4))
        Button(
            onClick = onLogin,
            shape = RoundedCornerShape(McmRadius.full),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brand,
                contentColor = McmColors.bg,
            ),
            contentPadding = PaddingValues(horizontal = McmSpace.s5, vertical = McmSpace.s1),
        ) {
            Text("去登录", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ShopCartList(
    cart: ShopCart,
    error: String?,
    working: Boolean,
    selected: Set<String>,
    chosenTotal: Double,
    chosenCount: Int,
    allSelected: Boolean,
    onRetry: () -> Unit,
    onMinus: (ShopCartItem) -> Unit,
    onPlus: (ShopCartItem) -> Unit,
    onDelete: (ShopCartItem) -> Unit,
    onToggle: (ShopCartItem) -> Unit,
    onToggleAll: () -> Unit,
    onClickItem: (ShopCartItem) -> Unit,
    onCheckout: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        if (error != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(McmColors.brandSoft)
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShopErrorText(error, Modifier.weight(1f))
                Text(
                    text = "重试",
                    fontSize = McmFont.f13,
                    color = McmColors.brand,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                )
            }
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(McmSpace.gutter),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
        ) {
            items(cart.items, key = { it.key }) { item ->
                ShopCartItemRow(
                    item = item,
                    enabled = !working,
                    checked = item.key in selected,
                    onCheckedChange = { onToggle(item) },
                    onMinus = { onMinus(item) },
                    onPlus = { onPlus(item) },
                    onDelete = { onDelete(item) },
                    onClick = { onClickItem(item) },
                )
            }
            item {
                Text(
                    text = "勾选多件商品可一起结算；点商品可重新选择规格",
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                    modifier = Modifier.padding(top = McmSpace.s1),
                )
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
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(
                    checked = allSelected,
                    onCheckedChange = { onToggleAll() },
                    enabled = !working && cart.items.isNotEmpty(),
                    colors = CheckboxDefaults.colors(
                        checkedColor = McmColors.brand,
                        uncheckedColor = McmColors.text4,
                        checkmarkColor = McmColors.bg,
                    ),
                )
                Text("合计", fontSize = McmFont.f12, color = McmColors.text3)
                Spacer(Modifier.width(McmSpace.s1))
                ShopPrice(
                    price = chosenTotal,
                    modifier = Modifier.weight(1f),
                    symbolSize = McmFont.f12,
                    numberSize = McmFont.f20,
                )
                Button(
                    onClick = onCheckout,
                    enabled = !working && chosenCount > 0,
                    shape = RoundedCornerShape(McmRadius.full),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brand,
                        contentColor = McmColors.bg,
                        disabledContainerColor = McmColors.bg3,
                        disabledContentColor = McmColors.text4,
                    ),
                    contentPadding = PaddingValues(horizontal = McmSpace.s5),
                    modifier = Modifier.height(42.dp),
                ) {
                    Text("结算（$chosenCount）", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ShopCartItemRow(
    item: ShopCartItem,
    enabled: Boolean,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            enabled = enabled,
            colors = CheckboxDefaults.colors(
                checkedColor = McmColors.brand,
                uncheckedColor = McmColors.text4,
                checkmarkColor = McmColors.bg,
            ),
        )
        McmImage(
            model = item.thumb,
            contentDescription = item.title,
            modifier = Modifier.size(72.dp),
            shape = RoundedCornerShape(McmRadius.sm),
            background = McmColors.bg3,
        )
        Spacer(Modifier.width(McmSpace.s3))
        Column(Modifier.weight(1f)) {
            Text(
                text = item.title.ifBlank { "商品" },
                fontSize = McmFont.f14,
                lineHeight = McmFont.f14 * 1.4f,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val options = shopOptionsDisplay(item.okey)
            if (options.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text("规格：$options", fontSize = McmFont.f12, color = McmColors.text3, maxLines = 1)
            }
            Spacer(Modifier.height(McmSpace.s1))
            Row(verticalAlignment = Alignment.CenterVertically) {
                ShopPrice(
                    price = item.price,
                    modifier = Modifier.weight(1f),
                    symbolSize = McmFont.f11,
                    numberSize = McmFont.f15,
                )
                QtyStepper(qty = item.count, max = 99, enabled = enabled) { next ->
                    if (next != item.count) {
                        if (next > item.count) onPlus() else onMinus()
                    }
                }
            }
        }
        Spacer(Modifier.width(McmSpace.s1))
        Text(
            text = "删除",
            fontSize = McmFont.f12,
            color = McmColors.text4,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.sm))
                .clickable(enabled = enabled, onClick = onDelete)
                .padding(McmSpace.s1),
        )
    }
}
