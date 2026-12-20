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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.absoluteUrl
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.AppShopNavItem
import com.maizll.leafcommunity.data.api.shop.ShopProduct
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.home.McmBannerCarousel
import com.maizll.leafcommunity.ui.home.openConfigUrl
import com.maizll.leafcommunity.ui.nav.BottomTab
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmNavigator
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.mcmCard

/** 排序项与 H5 商城排序栏一致：综合/最新/最热/销量/收藏/评分。 */
private val SHOP_SORTS = listOf(
    "" to "综合",
    "date" to "最新",
    "views" to "最热",
    "sales_volume" to "销量",
    "favorite_count" to "收藏",
    "score" to "评分",
)

/** 商城页左右边距（电商卡片的呼吸感比笔记瀑布流略大一点）。 */
private val SHOP_GUTTER = 10.dp

/**
 * 商城一级 tab —— 主流电商式布局（参考淘宝 / 京东 / 小红书商城）：
 *   搜索条 → 轮播 → 金刚区（白底圆角卡片、5 列网格）→ 标签式排序栏 → 商品瀑布流
 * 顶栏由 McmApp 提供（标题 + 购物车）。
 * 列表商品在双列下为瀑布流卡片，单列下为左图右文的横向卡片。
 * 所有 DIY 配置（shopNav / shopSlides / shopBannerOn / shopSorts / shopColumns /
 * shopCardFields / shopCardRatio）与原有行为保持完全一致。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShopScreen(
    modifier: Modifier = Modifier,
    vm: ShopViewModel = viewModel(),
) {
    val state by vm.state.collectAsState()
    val cfg by AppConfig.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    val gridState = rememberLazyStaggeredGridState()

    val onNav: (AppShopNavItem) -> Unit = { item ->
        when (item.action) {
            "filter_hot" -> vm.setSort("sales_volume")
            "filter_new" -> vm.setSort("date")
            "filter_all", "" -> vm.setSort("")
            "go_orders" -> openShopOrders(nav)
            "go_fav" -> nav.push("商品收藏") { ShopFavoritesScreen() }
            "link" -> openConfigUrl(context, item.url, toast::show)
        }
    }

    // 排序项：插件后台配置 + 与金刚区筛选去重（热卖=销量 / 新品=最新 / 全部=综合）
    val covered = cfg.shopNav.mapNotNull { item ->
        when (item.action) {
            "filter_hot" -> "sales_volume"
            "filter_new" -> "date"
            "filter_all", "" -> ""
            else -> null
        }
    }.toSet()
    val sorts = cfg.shopSorts.mapNotNull { key ->
        SHOP_SORTS.firstOrNull { it.first == key }
    }.filter { it.first !in covered }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        // 商城页模块顺序 DIY：按后台 shop_modules 顺序渲染 搜索条 / 轮播 / 金刚区 / 排序栏；
        // 后台取消勾选的模块不出现，空数据模块（无轮播 / 无金刚区 / 无排序项）自动不占位。
        cfg.shopModules.forEach { module ->
            when (module) {
                "search" -> ShopSearchEntry(onClick = { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } })
                "banner" -> if (cfg.shopBannerOn && cfg.shopSlides.isNotEmpty()) {
                    McmBannerCarousel(
                        slides = cfg.shopSlides,
                        modifier = Modifier.padding(horizontal = McmSpace.gutter, vertical = McmSpace.s1),
                    )
                }
                "nav" -> if (cfg.shopNav.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    ShopExchangeGrid(
                        items = cfg.shopNav,
                        sort = state.sort,
                        onNav = onNav,
                    )
                }
                "sort" -> if (sorts.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    ShopSortBar(
                        sorts = sorts,
                        sort = state.sort,
                        onSort = { vm.setSort(it) },
                    )
                }
            }
        }
        Spacer(Modifier.height(McmSpace.s2))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(McmColors.bg2),
        ) {
            PullToRefreshBox(
                isRefreshing = state.refreshing,
                onRefresh = { vm.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    state.items.isEmpty() && state.loading -> ShopGridSkeleton()
                    state.items.isEmpty() && state.error != null ->
                        StateView(StateUi.Error(state.error ?: "加载失败"), onRetry = { vm.loadFirstPage() })
                    state.items.isEmpty() && !state.loaded -> ShopGridSkeleton()
                    state.items.isEmpty() -> StateView(StateUi.Empty("商城暂无商品"))
                    else -> {
                        val nearEnd by remember {
                            derivedStateOf {
                                val info = gridState.layoutInfo
                                val total = info.totalItemsCount
                                val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                                total > 0 && last >= total - 4
                            }
                        }
                        LaunchedEffect(
                            nearEnd,
                            state.items.size,
                            state.hasMore,
                            state.loading,
                            state.refreshing,
                            state.loadingMore,
                        ) {
                            if (nearEnd && state.hasMore && !state.loading && !state.refreshing && !state.loadingMore) {
                                vm.loadMore()
                            }
                        }

                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(cfg.shopColumns),
                            state = gridState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = SHOP_GUTTER,
                                end = SHOP_GUTTER,
                                top = McmSpace.s2,
                                bottom = McmSpace.s6,
                            ),
                            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            verticalItemSpacing = McmSpace.s2,
                        ) {
                            items(state.items, key = { it.id }) { product ->
                                val onClick = {
                                    nav.push("商品详情") { ShopDetailScreen(productId = product.id) }
                                }
                                if (cfg.shopColumns == 1) {
                                    ShopProductRowCard(
                                        product = product,
                                        showSales = "sales" in cfg.shopCardFields,
                                        showCategory = "category" in cfg.shopCardFields,
                                        showBadge = "badge" in cfg.shopCardFields,
                                        onClick = onClick,
                                    )
                                } else {
                                    ShopProductCard(
                                        product = product,
                                        imageRatio = when (cfg.shopCardRatio) {
                                            "1x1" -> 1f
                                            "4x3" -> 4f / 3f
                                            "16x9" -> 16f / 9f
                                            else -> shopRatio(product.id)
                                        },
                                        showSales = "sales" in cfg.shopCardFields,
                                        showCategory = "category" in cfg.shopCardFields,
                                        showBadge = "badge" in cfg.shopCardFields,
                                        onClick = onClick,
                                    )
                                }
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ShopListFooter(
                                    state = state,
                                    onRetry = { vm.retry() },
                                    onLoadMore = { vm.loadMore() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 瀑布流商品图的宽高比：按商品 id 稳定取一档（1:1 / 5:6 / 6:7 / 4:5）。
 * 与首页 noteRatio 同一思路——刷新前后不跳版。
 */
private val SHOP_RATIOS = floatArrayOf(1f, 0.84f, 0.9f, 0.8f, 0.95f)

private fun shopRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return SHOP_RATIOS[Math.floorMod(idx, SHOP_RATIOS.size)]
}

/* ---------------- 顶部搜索入口 ---------------- */

@Composable
private fun ShopSearchEntry(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg)
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg2)
                .clickable(onClick = onClick)
                .padding(horizontal = McmSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = McmIcons.Search,
                contentDescription = "搜索商品",
                tint = McmColors.text4,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "搜索商品",
                fontSize = McmFont.f13,
                color = McmColors.text4,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "搜索",
                fontSize = McmFont.f12,
                fontWeight = FontWeight.Medium,
                color = McmColors.brand,
                maxLines = 1,
            )
        }
    }
}

/* ---------------- 金刚区（电商式 5 列网格卡片） ---------------- */

@Composable
private fun ShopExchangeGrid(
    items: List<AppShopNavItem>,
    sort: String,
    onNav: (AppShopNavItem) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SHOP_GUTTER)
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .padding(horizontal = 4.dp, vertical = McmSpace.s3),
    ) {
        items.chunked(5).forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) Spacer(Modifier.height(McmSpace.s3))
            Row(modifier = Modifier.fillMaxWidth()) {
                row.forEach { item ->
                    ShopNavEntry(
                        item = item,
                        selected = navSelected(item, sort),
                        onClick = { onNav(item) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(5 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

private fun navSelected(item: AppShopNavItem, sort: String): Boolean = when (item.action) {
    "filter_hot" -> sort == "sales_volume"
    "filter_new" -> sort == "date"
    "filter_all", "" -> sort == ""
    else -> false
}

/** 金刚区单项：上图标下文字；选中为品牌色实心圆 + 白图标。 */
@Composable
private fun ShopNavEntry(
    item: AppShopNavItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = if (selected) McmColors.brand else McmColors.text2
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(McmRadius.sm))
            .clickable(onClick = onClick)
            .padding(vertical = McmSpace.s1),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(if (selected) McmColors.brand else McmColors.bg2),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = shopNavIcon(item.icon),
                contentDescription = item.name,
                tint = if (selected) McmColors.bg else tint,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = item.name,
            fontSize = McmFont.f12,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 后台图标 key → 本地图标；未知 key 退回商城图标。 */
private fun shopNavIcon(key: String) =
    when (key.lowercase()) {
        "fire" -> McmIcons.StarFilled
        "star" -> McmIcons.Star
        "shop" -> McmIcons.Shop
        "inbox" -> McmIcons.Order
        "heart" -> McmIcons.Heart
        "grid" -> McmIcons.Shop
        "cart" -> McmIcons.Cart
        "gift" -> McmIcons.Gift
        "search" -> McmIcons.Search
        else -> McmIcons.Shop
    }

/* ---------------- 排序栏 ---------------- */

@Composable
private fun ShopSortBar(
    sorts: List<Pair<String, String>>,
    sort: String,
    onSort: (String) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SHOP_GUTTER)
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            sorts.forEach { (key, label) ->
                val active = sort == key
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .clickable { onSort(key) }
                        .padding(horizontal = McmSpace.s2 + 2.dp, vertical = McmSpace.s2),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = label,
                        fontSize = McmFont.f14,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) McmColors.brand else McmColors.text2,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(if (active) McmColors.brand else McmColors.bg),
                    )
                }
            }
        }
    }
}

/* ---------------- 首屏骨架 ---------------- */

@Composable
private fun ShopGridSkeleton() {
    val cfg by AppConfig.state.collectAsState()
    val alpha = shopSkeletonAlpha()
    val block = McmColors.bg3.copy(alpha = alpha)
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(cfg.shopColumns),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = SHOP_GUTTER,
            end = SHOP_GUTTER,
            top = McmSpace.s2,
            bottom = McmSpace.s6,
        ),
        horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
        verticalItemSpacing = McmSpace.s2,
        userScrollEnabled = false,
    ) {
        items(count = 6) { index ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (index % 2 == 0) 1f else 0.84f)
                        .background(block),
                )
                Column(Modifier.padding(McmSpace.s2)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(13.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(block),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(13.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(block),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(18.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(block),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(block),
                    )
                }
            }
        }
    }
}

/* ---------------- 商品卡片（双列瀑布流） ---------------- */

/**
 * 电商式商品卡（参考淘宝 / 京东）：白底圆角卡片，图上文字下，价格主导；
 * 标题两行、销量与分类小字、售罄/仅剩角标均受后台 DIY 开关控制。
 */
@Composable
private fun ShopProductCard(
    product: ShopProduct,
    imageRatio: Float,
    onClick: () -> Unit,
    showSales: Boolean = true,
    showCategory: Boolean = true,
    showBadge: Boolean = true,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .mcmCard(RoundedCornerShape(McmRadius.md))
            .clickable(onClick = onClick)
            .padding(bottom = McmSpace.s2),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(if (imageRatio > 0f) imageRatio else 1f)
                .background(McmColors.bg2),
        ) {
            McmImage(
                model = absoluteUrl(product.image).ifBlank { null },
                contentDescription = product.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(topStart = McmRadius.md, topEnd = McmRadius.md),
                background = McmColors.bg2,
            )
            ShopStockBadge(
                product = product,
                show = showBadge,
                modifier = Modifier.align(Alignment.TopStart).padding(McmSpace.s2),
            )
        }
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = product.title.ifBlank { "（无标题）" },
            fontSize = McmFont.f13,
            lineHeight = McmFont.f13 * 1.42f,
            fontWeight = FontWeight.Medium,
            color = McmColors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = McmSpace.s2),
        )
        Spacer(Modifier.height(McmSpace.s1))
        ShopPrice(
            price = product.price,
            unit = product.priceUnit,
            modifier = Modifier.padding(horizontal = McmSpace.s2),
            symbolSize = McmFont.f11,
            numberSize = McmFont.f18,
        )
        if (showSales || (showCategory && product.cat.isNotBlank())) {
            Spacer(Modifier.height(3.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showSales) {
                    Text(
                        text = shopSalesLine(product),
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (showCategory && product.cat.isNotBlank()) {
                    if (showSales) Spacer(Modifier.width(McmSpace.s1))
                    ShopCategoryTag(product.cat)
                }
            }
        }
    }
}

/* ---------------- 商品卡片（单列横向） ---------------- */

@Composable
private fun ShopProductRowCard(
    product: ShopProduct,
    onClick: () -> Unit,
    showSales: Boolean = true,
    showCategory: Boolean = true,
    showBadge: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .mcmCard(RoundedCornerShape(McmRadius.md))
            .clickable(onClick = onClick)
            .padding(McmSpace.s2),
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(McmRadius.sm))
                .background(McmColors.bg2),
        ) {
            McmImage(
                model = absoluteUrl(product.image).ifBlank { null },
                contentDescription = product.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(McmRadius.sm),
                background = McmColors.bg2,
            )
            ShopStockBadge(
                product = product,
                show = showBadge,
                modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
            )
        }
        Spacer(Modifier.width(McmSpace.s2))
        Column(
            modifier = Modifier
                .weight(1f)
                .height(112.dp),
        ) {
            Text(
                text = product.title.ifBlank { "（无标题）" },
                fontSize = McmFont.f14,
                lineHeight = McmFont.f14 * 1.4f,
                fontWeight = FontWeight.Medium,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (showCategory && product.cat.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                ShopCategoryTag(product.cat)
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                ShopPrice(
                    price = product.price,
                    unit = product.priceUnit,
                    symbolSize = McmFont.f11,
                    numberSize = McmFont.f18,
                )
                Spacer(Modifier.weight(1f))
                if (showSales) {
                    Text(
                        text = shopSalesLine(product),
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 售罄 / 仅剩角标（受 shopCardFields.badge 控制）。 */
@Composable
private fun ShopStockBadge(product: ShopProduct, show: Boolean, modifier: Modifier = Modifier) {
    val badge = when {
        product.stock == 0 -> "已售罄"
        product.stock in 1..5 -> "仅剩 ${product.stock} 件"
        else -> null
    }
    if (badge != null && show) {
        Text(
            text = badge,
            fontSize = McmFont.f10,
            fontWeight = FontWeight.Medium,
            color = McmColors.bg,
            maxLines = 1,
            modifier = modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(
                    if (product.stock == 0) McmColors.text.copy(alpha = 0.65f) else McmColors.brand,
                )
                .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/** 商品分类小标签（浅灰底）。 */
@Composable
private fun ShopCategoryTag(cat: String) {
    Text(
        text = cat,
        fontSize = McmFont.f10,
        color = McmColors.text3,
        maxLines = 1,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.xs))
            .background(McmColors.bg2)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

private fun shopSalesLine(product: ShopProduct): String {
    val sales = product.sales
    val sold = if (sales >= 10000) {
        val w = Math.round(sales / 1000.0) / 10.0
        "已售 ${formatShopPrice(w)}万"
    } else if (sales > 0) {
        "已售 $sales"
    } else {
        "新品上架"
    }
    return if (product.stock == 0) "$sold · 已售罄" else sold
}

/* ---------------- 列表底部 ---------------- */

@Composable
private fun ShopListFooter(
    state: ShopListUiState,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = McmSpace.s4),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore -> CircularProgressIndicator(
                color = McmColors.brand,
                strokeWidth = 2.dp,
                modifier = Modifier.size(22.dp),
            )
            state.error != null -> FooterAction("加载失败，点击重试", onRetry)
            state.hasMore -> FooterAction("点击加载更多", onLoadMore)
            else -> Text(
                text = "—— 没有更多了 ——",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun FooterAction(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        fontSize = McmFont.f13,
        color = McmColors.brand,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .border(1.dp, McmColors.brand.copy(alpha = 0.4f), RoundedCornerShape(McmRadius.full))
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
    )
}

/* ---------------- 商城二级页入口（overlay） ---------------- */

internal fun openShopCart(nav: McmNavigator) {
    nav.push("购物车") {
        ShopCartScreen(
            onCheckout = { items ->
                nav.push("确认订单") { ShopCartCheckoutScreen(items = items) }
            },
            onOpenItem = { item ->
                nav.push("商品详情") {
                    ShopDetailScreen(
                        productId = item.id,
                        presetQty = item.count,
                        presetOptionsKey = item.okey,
                    )
                }
            },
        )
    }
}

internal fun openShopOrders(nav: McmNavigator) {
    nav.push("我的订单") {
        ShopOrderScreen(
            onOpenDetail = { orderId ->
                nav.push("订单详情") { ShopOrderDetailScreen(orderId = orderId) }
            },
        )
    }
}
