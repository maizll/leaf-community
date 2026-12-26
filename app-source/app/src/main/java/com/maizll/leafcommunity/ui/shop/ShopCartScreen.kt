package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.graphics.RectangleShape
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopCart
import com.maizll.leafcommunity.data.api.shop.ShopCartItem
import com.maizll.leafcommunity.data.api.shop.shopOptionsDisplay
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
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
    var longPressItem by remember { mutableStateOf<ShopCartItem?>(null) }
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
        if (cart != null && !cart.logged) {
            CartLoginPrompt(onLogin = { showLogin = true })
        } else {
            // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时购物车列表
            val cartState = shopCartStateOf(
                hasCart = cart != null,
                loading = state.loading,
                loaded = state.loaded,
                itemsEmpty = items.isEmpty(),
                error = state.error,
            )
            McmStateView(
                state = cartState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { vm.load() },
                loading = { ShopCartSkeleton() },
                empty = { EmptyState(if (cart == null) "购物车为空" else "购物车还是空的") },
                content = {
                    if (cart != null) {
                        ShopCartList(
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
                            onLongPress = { item -> longPressItem = item },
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

    // 长按行 480ms → 底部删除确认 sheet（复用现有 cart_del 删除逻辑）
    longPressItem?.let { item ->
        ShopCartDeleteSheet(
            title = item.title,
            onConfirm = {
                longPressItem = null
                removeItem(item)
            },
            onDismiss = { longPressItem = null },
        )
    }
}

/**
 * 购物车四态映射（供 [ShopCartScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 无购物车且加载中/尚未完成首次加载 → Loading；无购物车且出错 → Error；无购物车 → Empty；
 * 有购物车但无商品且出错 → Error；有购物车但无商品 → Empty；其余 → Content。
 * （未登录提示 `!cart.logged` 在调用前单独处理，不属于四态。）
 */
internal fun shopCartStateOf(
    hasCart: Boolean,
    loading: Boolean,
    loaded: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    !hasCart && (loading || !loaded) -> McmState.Loading
    !hasCart && error != null -> McmState.Error(error)
    !hasCart -> McmState.Empty
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 购物车首屏骨架：3 行商品卡（勾选框 + 封面 + 标题/价格线）+ 底部结算栏占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ShopCartSkeleton() {
    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(McmSpace.gutter),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
        ) {
            repeat(3) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg)
                        .padding(McmSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    McmSkeleton(Modifier.size(20.dp), shape = CircleShape)
                    Spacer(Modifier.width(McmSpace.s2))
                    McmSkeleton(Modifier.size(72.dp), shape = RoundedCornerShape(McmRadius.sm))
                    Spacer(Modifier.width(McmSpace.s3))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
                    ) {
                        McmSkeleton(
                            Modifier.fillMaxWidth().height(14.dp),
                            shape = RoundedCornerShape(McmRadius.xs),
                        )
                        McmSkeleton(
                            Modifier.fillMaxWidth(0.6f).height(14.dp),
                            shape = RoundedCornerShape(McmRadius.xs),
                        )
                        McmSkeleton(
                            Modifier.width(64.dp).height(16.dp),
                            shape = RoundedCornerShape(McmRadius.xs),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(McmColors.bg)
                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            McmSkeleton(Modifier.size(24.dp), shape = RoundedCornerShape(McmRadius.xs))
            Spacer(Modifier.width(McmSpace.s2))
            McmSkeleton(Modifier.width(80.dp).height(20.dp), shape = RoundedCornerShape(McmRadius.xs))
            Spacer(Modifier.weight(1f))
            McmSkeleton(Modifier.width(96.dp).height(42.dp), shape = RoundedCornerShape(McmRadius.full))
        }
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
                containerColor = McmColors.brandOnWhite,
                contentColor = McmColors.onBrand,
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
    onLongPress: (ShopCartItem) -> Unit,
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
                McmPressable(
                    onClick = onRetry,
                    shape = RoundedCornerShape(McmRadius.full),
                    disabledAlpha = 1f,
                ) {
                    Text(
                        text = "重试",
                        fontSize = McmFont.f13,
                        color = McmColors.brandTextOnSoft,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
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
                    onLongPress = { onLongPress(item) },
                    onClick = { onClickItem(item) },
                )
            }
            item {
                Text(
                    text = "勾选多件商品可一起结算；点商品可重新选择规格",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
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
                    symbolSize = McmFont.f11,
                    numberSize = McmFont.noteTitle,
                )
                McmLoadingButton(
                    text = "结算（$chosenCount）",
                    loading = false,
                    onClick = onCheckout,
                    enabled = !working && chosenCount > 0,
                    modifier = Modifier.height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ShopCartItemRow(
    item: ShopCartItem,
    enabled: Boolean,
    checked: Boolean,
    onCheckedChange: () -> Unit,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    onDelete: () -> Unit,
    onLongPress: () -> Unit,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.md)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .combinedClickable(
                enabled = enabled,
                onClick = onClick,
                onLongClick = onLongPress,
                onClickLabel = "查看商品规格",
                onLongClickLabel = "删除商品",
            )
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(McmSpace.s4),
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
                    fontSize = McmFont.noteTitle,
                    lineHeight = McmFont.noteTitleLine,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val options = shopOptionsDisplay(item.okey)
                if (options.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text("规格：$options", fontSize = McmFont.caption, color = McmColors.text3, maxLines = 1)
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
            McmPressable(
                onClick = onDelete,
                enabled = enabled,
                shape = RoundedCornerShape(McmRadius.sm),
                disabledAlpha = 1f,
            ) {
                Text(
                    text = "删除",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandText,
                    modifier = Modifier.padding(McmSpace.s2),
                )
            }
        }
    }
}


/** 购物车长按删除确认弹层（McmBottomSheet）：删除这件商品 / 取消。 */
@Composable
private fun ShopCartDeleteSheet(
    title: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    McmBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text(
                text = "删除商品",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            if (title.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = title,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(McmSpace.s2))
            McmPressable(
                onClick = onConfirm,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "删除这件商品",
                        fontSize = McmFont.f15,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandText,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
            McmPressable(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RectangleShape,
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("取消", fontSize = McmFont.f15, color = McmColors.text3)
                }
            }
        }
    }
}
