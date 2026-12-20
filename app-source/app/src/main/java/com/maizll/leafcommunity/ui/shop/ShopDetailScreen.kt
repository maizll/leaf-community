package com.maizll.leafcommunity.ui.shop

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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.shop.ShopDetail
import com.maizll.leafcommunity.data.api.shop.ShopDiscount
import com.maizll.leafcommunity.data.api.shop.ShopInfo
import com.maizll.leafcommunity.data.api.shop.ShopSpec
import com.maizll.leafcommunity.data.api.shop.parseShopOptionsKey
import com.maizll.leafcommunity.data.api.shop.shopPriceLabel
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.HtmlContent
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 详情页左右边距（与商城列表一致的电商版式）。 */
private val DETAIL_GUTTER = McmSpace.gutter

/**
 * 商品详情（商城二级页），主流电商式布局（参考淘宝 / 京东 / 小红书商城）：
 * 全宽大图轮播（页码胶囊 + 圆点）→ 白底价格与标题信息区 → 规格选择白卡 →
 * 购买须知（真实 shop.userRequired）→ 图文详情 → 底部固定操作栏（购物车入口 +
 * 加入购物车 + 立即购买）。灰底白卡分区。
 * 规格选择、数量、下单面板仍在 [ShopBuySheet]；未登录先弹 [ShopLoginDialog]。
 * 所有 shopDetailBlocks 开关（gallery/origin/sales/stock/specs/content/buybar）保持不变。
 */
@Composable
fun ShopDetailScreen(
    productId: Long,
    presetQty: Int = 1,
    presetOptionsKey: String = "",
) {
    val vm: ShopDetailViewModel = viewModel(key = "shop_detail_$productId") {
        ShopDetailViewModel(productId)
    }
    val state by vm.state.collectAsState()
    val session by Session.state.collectAsState()
    val toast = LocalMcmToast.current

    // overlay 里的 ViewModel 会随 Activity 保留，每次进入页面刷新一次详情（库存/销量）
    LaunchedEffect(Unit) { vm.load() }

    var showLogin by remember { mutableStateOf(false) }
    var pendingMode by remember { mutableStateOf<ShopBuyMode?>(null) }
    var sheetMode by remember { mutableStateOf<ShopBuyMode?>(null) }

    // 详情页的规格选择：{规格索引: 选项索引}。默认每组第一个，预选串（购物车带入）优先。
    var pickedOptions by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    val loadedDetail = state.detail
    LaunchedEffect(loadedDetail?.id, loadedDetail?.shop?.specs) {
        val specs = loadedDetail?.shop?.specs.orEmpty()
        if (specs.isEmpty()) {
            pickedOptions = emptyMap()
        } else {
            val preset = parseShopOptionsKey(presetOptionsKey)
            val defaults = LinkedHashMap<Int, Int>()
            specs.forEach { sp ->
                val picked = preset[sp.index]?.takeIf { oi -> sp.opts.any { it.index == oi } }
                    ?: sp.opts.firstOrNull()?.index
                if (picked != null) defaults[sp.index] = picked
            }
            pickedOptions = defaults
        }
    }

    val openSheet: (ShopBuyMode) -> Unit = { mode ->
        if (session.user == null) {
            pendingMode = mode
            showLogin = true
        } else {
            sheetMode = mode
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            state.detail == null && state.loading -> StateView(StateUi.Loading)
            state.detail == null && state.error != null ->
                StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.load() })
            state.detail == null -> StateView(StateUi.Empty("商品不存在或已下架"))
            else -> {
                val detail = state.detail!!
                val shop = detail.shop
                if (shop == null) {
                    StateView(StateUi.Empty("商品不存在或已下架"))
                } else {
                    ShopDetailContent(
                        detail = detail,
                        shop = shop,
                        discounts = state.discounts,
                        favorite = state.favorite,
                        onFavorite = {
                            if (session.user == null) {
                                showLogin = true
                            } else {
                                vm.toggleFavorite { ok, msg -> if (!ok) toast.show(msg ?: "操作失败") }
                            }
                        },
                        picked = pickedOptions,
                        onPick = { group, option ->
                            pickedOptions = pickedOptions + (group to option)
                        },
                        onAddCart = { openSheet(ShopBuyMode.CART) },
                        onBuy = { openSheet(ShopBuyMode.BUY) },
                    )
                }
            }
        }
    }

    if (showLogin) {
        ShopLoginDialog(
            onDismiss = {
                showLogin = false
                pendingMode = null
            },
            onLoggedIn = {
                showLogin = false
                val pending = pendingMode
                pendingMode = null
                if (pending != null) sheetMode = pending
            },
        )
    }

    val detail = state.detail
    val mode = sheetMode
    if (detail != null && detail.shop != null && mode != null) {
        ShopBuySheet(
            detail = detail,
            initialMode = mode,
            initialQty = presetQty.coerceAtLeast(1),
            initialOptions = pickedOptions,
            onDismiss = { sheetMode = null },
            onLoginRequired = {
                sheetMode = null
                pendingMode = mode
                showLogin = true
            },
            onOrdered = { vm.load() },
        )
    }
}

@Composable
private fun ShopDetailContent(
    detail: ShopDetail,
    shop: ShopInfo,
    discounts: List<ShopDiscount>,
    favorite: Boolean,
    onFavorite: () -> Unit,
    picked: Map<Int, Int>,
    onPick: (Int, Int) -> Unit,
    onAddCart: () -> Unit,
    onBuy: () -> Unit,
) {
    val soldOut = shop.stock == 0
    val cfg by AppConfig.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val showGallery = "gallery" in cfg.shopDetailBlocks
    val showOrigin = "origin" in cfg.shopDetailBlocks
    val showSales = "sales" in cfg.shopDetailBlocks
    val showStock = "stock" in cfg.shopDetailBlocks
    val showSpecs = "specs" in cfg.shopDetailBlocks
    val showContent = "content" in cfg.shopDetailBlocks
    val showBuyBar = "buybar" in cfg.shopDetailBlocks
    val images = remember(shop.gallery, detail.cover) {
        shop.gallery.ifEmpty { listOf(detail.cover).filter { it.isNotBlank() } }
    }

    Column(Modifier.fillMaxSize().background(McmColors.bg2)) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            // ── 顶部大图轮播 ──
            if (images.isNotEmpty() && showGallery) {
                item(key = "gallery") {
                    val pagerState = rememberPagerState(pageCount = { images.size })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .background(McmColors.bg),
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                        ) { page ->
                            McmImage(
                                model = images[page],
                                contentDescription = detail.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                                background = McmColors.bg2,
                            )
                        }
                        if (images.size > 1) {
                            // 底部圆点
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = McmSpace.s3),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                repeat(images.size.coerceAtMost(8)) { i ->
                                    val active = i == pagerState.currentPage || (images.size > 8 && i == 7)
                                    Box(
                                        modifier = Modifier
                                            .size(if (active) 6.dp else 4.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) McmColors.bg else McmColors.bg.copy(alpha = 0.55f),
                                            ),
                                    )
                                }
                            }
                            // 右下角页码胶囊
                            Text(
                                text = "${pagerState.currentPage + 1}/${images.size}",
                                fontSize = McmFont.f11,
                                fontWeight = FontWeight.Medium,
                                color = Color.White,
                                maxLines = 1,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = McmSpace.s3, bottom = McmSpace.s3)
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(Color(0x99000000))
                                    .padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }

            // ── 价格 + 标题 + 库存（白底信息区）──
            item(key = "price_title") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(McmColors.bg)
                        .padding(horizontal = DETAIL_GUTTER, vertical = McmSpace.s3),
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        ShopPrice(
                            price = shop.price,
                            unit = shop.unit,
                            symbolSize = McmFont.f14,
                            numberSize = 28.sp,
                        )
                        if (showOrigin && shop.originPrice > shop.price && shop.originPrice > 0) {
                            Spacer(Modifier.width(McmSpace.s2))
                            Text(
                                text = shopPriceLabel(shop.originPrice, shop.unit),
                                fontSize = McmFont.f12,
                                color = McmColors.text4,
                                textDecoration = TextDecoration.LineThrough,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        if (showSales) {
                            Text(
                                text = if (shop.sales > 0) "已售 ${shop.sales} 件" else "新品上架",
                                fontSize = McmFont.f12,
                                color = McmColors.text4,
                                maxLines = 1,
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = detail.title.ifBlank { "商品" },
                        fontSize = McmFont.f17,
                        lineHeight = McmFont.f17 * 1.42f,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.text,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (favorite) "★ 已收藏" else "☆ 收藏",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.Medium,
                        color = if (favorite) McmColors.brand else McmColors.text3,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(if (favorite) McmColors.brandSoft else McmColors.bg2)
                            .clickable(onClick = onFavorite)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                    if (showStock) {
                        Spacer(Modifier.height(McmSpace.s2))
                        if (soldOut) {
                            Text(
                                text = "已售罄",
                                fontSize = McmFont.f11,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.brand,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft)
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        } else {
                            Text(
                                text = if (shop.stock > 0) "库存 ${shop.stock} 件" else "库存充足",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.xs))
                                    .background(McmColors.bg2)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            // ── 商品优惠活动（主题 zib_shop_get_product_discount）──
            if (discounts.isNotEmpty()) {
                item(key = "discounts") {
                    Spacer(Modifier.height(McmSpace.s2))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(McmColors.bg)
                            .padding(horizontal = DETAIL_GUTTER, vertical = McmSpace.s3),
                    ) {
                        Text(
                            text = "优惠活动",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(6.dp))
                        discounts.forEach { d ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (d.name.isNotBlank()) {
                                    Text(
                                        text = d.name,
                                        fontSize = McmFont.f13,
                                        fontWeight = FontWeight.Medium,
                                        color = if (d.valid) McmColors.brand else McmColors.text3,
                                    )
                                }
                                if (d.badge.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = d.badge,
                                        fontSize = McmFont.f10,
                                        color = McmColors.brand,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(McmRadius.xs))
                                            .background(McmColors.brandSoft)
                                            .padding(horizontal = 5.dp, vertical = 1.dp),
                                    )
                                }
                                if (d.desc.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = d.desc,
                                        fontSize = McmFont.f12,
                                        color = McmColors.text3,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (!d.valid && d.reason.isNotBlank()) {
                                    Spacer(Modifier.width(6.dp))
                                    Text(d.reason, fontSize = McmFont.f11, color = McmColors.text4)
                                }
                            }
                        }
                    }
                }
            }

            // ── 规格选择（白卡）──
            if (showSpecs && shop.specs.isNotEmpty()) {
                item(key = "specs") {
                    Spacer(Modifier.height(McmSpace.s2))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(McmColors.bg)
                            .padding(horizontal = DETAIL_GUTTER, vertical = McmSpace.s3),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "规格",
                                fontSize = McmFont.f14,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                            )
                            val chosen = shop.specs.mapNotNull { sp ->
                                sp.opts.firstOrNull { it.index == picked[sp.index] }?.name
                            }.joinToString(" / ")
                            if (chosen.isNotBlank()) {
                                Spacer(Modifier.width(McmSpace.s2))
                                Text(
                                    text = "已选 $chosen",
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        Spacer(Modifier.height(McmSpace.s2))
                        shop.specs.forEach { sp ->
                            if (sp.opts.isNotEmpty()) {
                                ShopSpecGroup(
                                    spec = sp,
                                    pickedIndex = picked[sp.index],
                                    onPick = { idx -> onPick(sp.index, idx) },
                                )
                            }
                        }
                    }
                }
            }

            // ── 购买须知（真实 shop.userRequired）──
            val required = shop.userRequired.filter { it.name.isNotBlank() || it.desc.isNotBlank() }
            if (required.isNotEmpty()) {
                item(key = "required") {
                    Spacer(Modifier.height(McmSpace.s2))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(McmColors.bg)
                            .padding(horizontal = DETAIL_GUTTER, vertical = McmSpace.s3),
                    ) {
                        Text(
                            text = "购买须知",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(McmSpace.s2))
                        required.forEach { item ->
                            Row(modifier = Modifier.padding(vertical = 3.dp)) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(McmColors.text4),
                                )
                                Spacer(Modifier.width(6.dp))
                                Column {
                                    if (item.name.isNotBlank()) {
                                        Text(
                                            text = item.name,
                                            fontSize = McmFont.f13,
                                            color = McmColors.text2,
                                            fontWeight = FontWeight.Medium,
                                        )
                                    }
                                    if (item.desc.isNotBlank()) {
                                        Text(
                                            text = item.desc,
                                            fontSize = McmFont.f12,
                                            lineHeight = McmFont.f12 * 1.5f,
                                            color = McmColors.text3,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── 图文详情 ──
            if (showContent) item(key = "content") {
                Spacer(Modifier.height(McmSpace.s2))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(McmColors.bg)
                        .padding(horizontal = DETAIL_GUTTER, vertical = McmSpace.s3),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Box(Modifier.width(24.dp).height(0.5.dp).background(McmColors.line2))
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = "商品详情",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text2,
                        )
                        Spacer(Modifier.width(McmSpace.s2))
                        Box(Modifier.width(24.dp).height(0.5.dp).background(McmColors.line2))
                    }
                    Spacer(Modifier.height(McmSpace.s3))
                    if (detail.content.isNotBlank()) {
                        HtmlContent(html = detail.content)
                    } else {
                        Text("暂无商品详情", fontSize = McmFont.f13, color = McmColors.text3)
                    }
                }
            }
            item(key = "bottom_space") { Spacer(Modifier.height(McmSpace.s6)) }
        }

        // ── 底部固定购买栏 ──
        if (showBuyBar) {
            ShopDetailBottomBar(
                soldOut = soldOut,
                onAddCart = onAddCart,
                onBuy = onBuy,
                onCart = { openShopCart(nav) },
            )
        }
    }
}

/** 规格分组：规格名 + 横向可选规格块（选中浅品牌底 + 品牌描边）。 */
@Composable
private fun ShopSpecGroup(
    spec: ShopSpec,
    pickedIndex: Int?,
    onPick: (Int) -> Unit,
) {
    Column(modifier = Modifier.padding(bottom = McmSpace.s2)) {
        Text(
            text = spec.name,
            fontSize = McmFont.f12,
            color = McmColors.text3,
            maxLines = 1,
        )
        Spacer(Modifier.height(McmSpace.s1 + 2.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            spec.opts.forEach { opt ->
                val active = opt.index == pickedIndex
                val shape = RoundedCornerShape(McmRadius.sm)
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (active) McmColors.brandSoft else McmColors.bg2)
                        .border(1.dp, if (active) McmColors.brand else McmColors.bg2, shape)
                        .clickable { onPick(opt.index) }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = opt.name,
                        fontSize = McmFont.f13,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (active) McmColors.brand else McmColors.text2,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 底部固定购买栏（电商式）：白底 + 顶部细线 + 左侧「购物车」入口 +
 * 浅品牌底「加入购物车」与品牌色「立即购买」两个大按钮。
 */
@Composable
private fun ShopDetailBottomBar(
    soldOut: Boolean,
    onAddCart: () -> Unit,
    onBuy: () -> Unit,
    onCart: (() -> Unit)? = null,
) {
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
                .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            if (onCart != null) {
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .clickable(onClick = onCart)
                        .padding(horizontal = McmSpace.s1, vertical = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = McmIcons.Cart,
                        contentDescription = "购物车",
                        tint = McmColors.text2,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "购物车",
                        fontSize = McmFont.f10,
                        color = McmColors.text3,
                        maxLines = 1,
                    )
                }
            }
            Button(
                onClick = onAddCart,
                enabled = !soldOut,
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.brandSoft,
                    contentColor = McmColors.brand,
                    disabledContainerColor = McmColors.bg3,
                    disabledContentColor = McmColors.text4,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1f).height(44.dp),
            ) {
                Text(
                    text = if (soldOut) "已售罄" else "加入购物车",
                    fontSize = McmFont.f14,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
            Button(
                onClick = onBuy,
                enabled = !soldOut,
                shape = RoundedCornerShape(McmRadius.full),
                colors = ButtonDefaults.buttonColors(
                    containerColor = McmColors.brand,
                    contentColor = McmColors.bg,
                    disabledContainerColor = McmColors.bg3,
                    disabledContentColor = McmColors.text4,
                ),
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.weight(1.35f).height(44.dp),
            ) {
                Text(
                    text = if (soldOut) "已售罄" else "立即购买",
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}
