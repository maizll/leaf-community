package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import com.maizll.leafcommunity.data.ShopCat
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.mcmAnimateItem
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import com.maizll.leafcommunity.data.AppConfigState
import com.maizll.leafcommunity.data.AppShopNavItem
import com.maizll.leafcommunity.data.api.shop.ShopProduct
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmPullRefresh
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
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
 * 商城排序项计算（供界面与单测共用）：
 * 1. 按插件后台下发的 [shopSorts] 顺序取 [SHOP_SORTS] 里的标签，未知 key 直接丢弃；
 * 2. 剔除被金刚区覆盖的 3 项（热卖=销量 / 新品=最新 / 全部=综合）。
 *
 * 【关键口径】只有金刚区**确实渲染**时才去重 —— 渲染条件 = nav 模块开启 且 shopNav 非空。
 * 后台把 nav 关掉时金刚区不渲染，被它覆盖的那几个排序就没别的入口了，
 * 此时排序栏必须保留这些项，否则「综合/最新/销量」在界面上完全不可达。
 */
internal fun shopSortsOf(
    shopSorts: List<String>,
    shopNav: List<AppShopNavItem>,
    navModuleOn: Boolean,
): List<Pair<String, String>> {
    val navRendered = navModuleOn && shopNav.isNotEmpty()
    val covered = if (navRendered) {
        shopNav.mapNotNull { item ->
            when (item.action) {
                "filter_hot" -> "sales_volume"
                "filter_new" -> "date"
                "filter_all", "" -> ""
                else -> null
            }
        }.toSet()
    } else {
        emptySet()
    }
    return shopSorts.mapNotNull { key ->
        SHOP_SORTS.firstOrNull { it.first == key }
    }.filter { it.first !in covered }
}

/**
 * 商城一级 tab —— 主流电商式布局（参考淘宝 / 京东 / 小红书商城）：
 *   搜索条 → 轮播 → 金刚区（白底圆角卡片、5 列网格）→ 标签式排序栏 → 商品瀑布流
 * 顶栏由 McmApp 提供（标题 + 购物车）。
 * 列表商品在双列下为瀑布流卡片，单列下为左图右文的横向卡片。
 * 所有 DIY 配置（shopNav / shopSlides / shopBannerOn / shopSorts / shopColumns /
 * shopCardFields / shopCardRatio）与原有行为保持完全一致。
 */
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
    var showFilter by remember { mutableStateOf(false) }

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

    ShopContent(
        state = state,
        cfg = cfg,
        onSort = vm::setSort,
        onNav = onNav,
        onSearch = { nav.push(SearchScreen.TITLE) { SearchScreen.Open() } },
        onCart = { openShopCart(nav) },
        onProduct = { product -> nav.push("商品详情") { ShopDetailScreen(productId = product.id) } },
        onFilter = { showFilter = true },
        onRefresh = vm::refresh,
        onRetry = { vm.loadFirstPage() },
        onLoadMore = vm::loadMore,
        modifier = modifier,
    )

    if (showFilter) {
        ShopFilterSheet(
            cats = cfg.shopCats,
            tax = state.tax,
            minPrice = state.minPrice,
            maxPrice = state.maxPrice,
            inStock = state.inStock,
            onTax = { t -> vm.setFilter(t, state.minPrice, state.maxPrice, state.inStock) },
            onPrice = { mn, mx -> vm.setFilter(state.tax, mn, mx, state.inStock) },
            onInStock = { on -> vm.setFilter(state.tax, state.minPrice, state.maxPrice, on) },
            onReset = { vm.setFilter("", "", "", false) },
            onDone = {
                showFilter = false
                val n = shopFilterCount(state.tax, state.minPrice, state.maxPrice, state.inStock)
                toast.show(if (n > 0) "已筛选（$n 项）" else "已清除筛选")
            },
            onDismiss = { showFilter = false },
        )
    }
}

/** 商城首页无状态内容（供 [ShopScreen] 与 JVM 截图测试共用）：
 * 模块顺序 / 金刚区 / 排序 / 筛选 / 商品网格全部由 [cfg]、[state] 驱动，回调由调用方注入。 */
@Composable
internal fun ShopContent(
    state: ShopListUiState,
    cfg: AppConfigState,
    onSort: (String) -> Unit,
    onNav: (AppShopNavItem) -> Unit,
    onSearch: () -> Unit,
    onCart: () -> Unit,
    onProduct: (ShopProduct) -> Unit,
    onFilter: () -> Unit,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gridState = rememberLazyStaggeredGridState()
    // 首屏阶梯入场的序号表（id → 下标），瀑布流 scope 没有 itemsIndexed，用稳定映射取下标
    val shopIndexById = remember(state.items) {
        state.items.mapIndexed { index, item -> item.id to index }.toMap()
    }
    // 已生效筛选数：分类 1 + 价格区间 1 + 只看有货 1
    val filterCount = shopFilterCount(state.tax, state.minPrice, state.maxPrice, state.inStock)
    // 排序项：插件后台配置 + 与金刚区筛选去重（热卖=销量 / 新品=最新 / 全部=综合）
    val sorts = shopSortsOf(cfg.shopSorts, cfg.shopNav, "nav" in cfg.shopModules)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        // 搜索模块被后台关闭时，购物车仍保留在首行右侧（保证原顶栏动作不丢）
        if ("search" !in cfg.shopModules) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(McmColors.bg2)
                    .padding(horizontal = McmSpace.s2, vertical = McmSpace.s2),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmPressable(
                    onClick = { onCart() },
                    modifier = Modifier.size(48.dp),
                    shape = CircleShape,
                    onClickLabel = "购物车",
                ) {
                    Icon(
                        imageVector = McmIcons.Cart,
                        contentDescription = "购物车",
                        tint = McmColors.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }
        // 商城页模块顺序 DIY：按后台 shop_modules 顺序渲染 搜索条 / 轮播 / 金刚区 / 排序栏；
        // 后台取消勾选的模块不出现，空数据模块（无轮播 / 无金刚区 / 无排序项）自动不占位。
        cfg.shopModules.forEach { module ->
            when (module) {
                "search" -> Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(McmColors.bg2)
                        .padding(start = McmSpace.gutter, end = McmSpace.s2, top = McmSpace.s2, bottom = McmSpace.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        ShopSearchEntry(onClick = onSearch)
                    }
                    // 原顶栏右侧购物车挪到商城首行右侧（与搜索条同行，48dp 热区）
                    McmPressable(
                        onClick = { onCart() },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        onClickLabel = "购物车",
                    ) {
                        Icon(
                            imageVector = McmIcons.Cart,
                            contentDescription = "购物车",
                            tint = McmColors.text,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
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
                "sort" -> {
                    // 设计稿 0.5：排序栏之前是「全部商品 + 筛选」行（无商城分类数据时不显示筛选胶囊）
                    Spacer(Modifier.height(McmSpace.s1))
                    ShopFilterBar(
                        showFilter = cfg.shopCats.isNotEmpty(),
                        filterCount = filterCount,
                        onFilter = onFilter,
                    )
                    if (sorts.isNotEmpty()) {
                        Spacer(Modifier.height(McmSpace.s1))
                        ShopSortBar(
                            sorts = sorts,
                            sort = state.sort,
                            onSort = onSort,
                        )
                    }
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
            // 下拉刷新改用共享 McmPullRefresh（M3 PullToRefreshBox + 下拉越阈值一次性触觉）。
            McmPullRefresh(
                isRefreshing = state.refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
                // 四态交给共享 McmStateView：loading→骨架 / empty / error 可重试 / content 时商品瀑布流
                val listState = shopListStateOf(
                    loading = state.loading,
                    loaded = state.loaded,
                    hasItems = state.items.isNotEmpty(),
                    error = state.error,
                )
                McmStateView(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = onRetry,
                    loading = { ShopGridSkeleton() },
                    empty = { EmptyState("商城暂无商品") },
                    content = {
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
                                onLoadMore()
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
                                val onClick = { onProduct(product) }
                                // 首屏阶梯入场 + 增删动画（第一阶段接线）
                                // 动画挂在卡片自身的 modifier 上，不额外插入布局节点 → 不影响卡片测量尺寸与占位
                                val motionModifier = mcmAnimateItem(shopIndexById[product.id] ?: 0)
                                if (cfg.shopColumns == 1) {
                                    ShopProductRowCard(
                                        product = product,
                                        showSales = "sales" in cfg.shopCardFields,
                                        showCategory = "category" in cfg.shopCardFields,
                                        showBadge = "badge" in cfg.shopCardFields,
                                        onClick = onClick,
                                        modifier = motionModifier,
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
                                        modifier = motionModifier,
                                    )
                                }
                            }
                            item(span = StaggeredGridItemSpan.FullLine) {
                                ShopListFooter(
                                    state = state,
                                    onRetry = onRetry,
                                    onLoadMore = onLoadMore,
                                )
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * 商城首页列表四态映射（供 [ShopScreen] 与单测共用），与旧 `when` 分支顺序一致：
 * 有商品 → Content；无商品且加载中 → Loading；无商品且出错 → Error；首次请求未完成 → Loading；否则 → Empty。
 */
internal fun shopListStateOf(
    loading: Boolean,
    loaded: Boolean,
    hasItems: Boolean,
    error: String?,
): McmState<Unit> = when {
    hasItems -> McmState.Content(Unit)
    loading -> McmState.Loading
    error != null -> McmState.Error(error)
    !loaded -> McmState.Loading
    else -> McmState.Empty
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
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        McmPressable(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(McmRadius.full),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.bg2)
                    .padding(horizontal = McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = McmIcons.Search,
                    contentDescription = "搜索商品",
                    tint = McmColors.text3,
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
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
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
    McmPressable(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(McmRadius.sm),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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

/**
 * 排序筛选条：改用共享 [McmAnimatedTabs]（内部 M3 PrimaryTabRow + Tab，16×2 品牌色短横随选中项平移）。
 * 排序项与 H5 一致最多 6 个（综合/最新/最热/销量/收藏/评分），全部由 shopModules=sort 控制渲染；
 * 等宽排布后 360dp 窄屏下 2 字标签仍可完整显示（不再需要横向滚动）。
 */
@Composable
internal fun ShopSortBar(
    sorts: List<Pair<String, String>>,
    sort: String,
    onSort: (String) -> Unit,
) {
    if (sorts.isEmpty()) return
    // 与旧排序栏一致：当前 sort 不在排序栏里（如由金刚区「热卖/新品」入口触发）时，不误把第一项高亮成选中。
    val selectedIndex = sorts.indexOfFirst { it.first == sort }
    val selected = sorts.getOrElse(selectedIndex) { sorts.first() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SHOP_GUTTER)
            .clip(RoundedCornerShape(McmRadius.md))
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md)),
    ) {
        McmAnimatedTabs(
            tabs = sorts,
            selected = selected,
            selectedIndex = selectedIndex,
            onSelect = { onSort(it.first) },
            label = { it.second },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            tabsModifier = Modifier.height(44.dp),
            tabModifier = { Modifier.height(44.dp) },
            indicatorColor = McmColors.brand,
            content = {},
        )
    }
}

/* ---------------- 首屏骨架 ---------------- */

@Composable
private fun ShopGridSkeleton() {
    val cfg by AppConfig.state.collectAsState()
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
                McmSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(if (index % 2 == 0) 1f else 0.84f),
                    shape = RoundedCornerShape(topStart = McmRadius.md, topEnd = McmRadius.md),
                )
                Column(Modifier.padding(McmSpace.s2)) {
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(13.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.6f)
                            .height(13.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    McmSkeleton(
                        modifier = Modifier
                            .width(64.dp)
                            .height(18.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    McmSkeleton(
                        modifier = Modifier
                            .width(48.dp)
                            .height(10.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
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
    modifier: Modifier = Modifier,
) {
    McmPressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.md),
        scaleOnPress = true,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .mcmCard(RoundedCornerShape(McmRadius.md))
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
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = McmSpace.s3),
            )
            Spacer(Modifier.height(McmSpace.s1))
            ShopPrice(
                price = product.price,
                unit = product.priceUnit,
                modifier = Modifier.padding(horizontal = McmSpace.s3),
                symbolSize = McmFont.f11,
                numberSize = McmFont.noteTitle,
            )
            if (showSales || (showCategory && product.cat.isNotBlank())) {
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = McmSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showSales) {
                        Text(
                            text = shopSalesLine(product),
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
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
}

/* ---------------- 商品卡片（单列横向） ---------------- */

@Composable
private fun ShopProductRowCard(
    product: ShopProduct,
    onClick: () -> Unit,
    showSales: Boolean = true,
    showCategory: Boolean = true,
    showBadge: Boolean = true,
    modifier: Modifier = Modifier,
) {
    McmPressable(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.md),
        scaleOnPress = true,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .mcmCard(RoundedCornerShape(McmRadius.md))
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
            color = McmColors.onBrand,
            maxLines = 1,
            modifier = modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(
                    if (product.stock == 0) McmColors.text.copy(alpha = 0.65f) else McmColors.brandOnWhite,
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
            .heightIn(min = 48.dp)
            .padding(vertical = McmSpace.s2),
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
    val shape = RoundedCornerShape(McmRadius.full)
    McmPressable(
        onClick = onClick,
        shape = shape,
        modifier = Modifier.border(1.dp, McmColors.brand.copy(alpha = 0.4f), shape),
    ) {
        Text(
            text = text,
            fontSize = McmFont.f13,
            color = McmColors.brand,
            modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
        )
    }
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


/* ---------------- 全部商品 + 筛选（设计稿 0.5） ---------------- */

/** 价格区间选项：label + min_price + max_price（元；空串=不限）。 */
internal val SHOP_PRICE_RANGES: List<Triple<String, String, String>> = listOf(
    Triple("不限", "", ""),
    Triple("¥0–50", "0", "50"),
    Triple("¥50–100", "50", "100"),
    Triple("¥100–200", "100", "200"),
    Triple("¥200 以上", "200", ""),
)

/** 「全部商品 + 筛选」行：左标题 15/700，右筛选胶囊 32（有筛选时「筛选 · N」选中态）。 */
@Composable
private fun ShopFilterBar(
    showFilter: Boolean,
    filterCount: Int,
    onFilter: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg2)
            .padding(horizontal = McmSpace.gutter),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "全部商品",
            fontSize = McmFont.noteTitle,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
        )
        Spacer(Modifier.weight(1f))
        if (showFilter) {
            McmPressable(
                onClick = onFilter,
                shape = RoundedCornerShape(McmRadius.full),
                minTouchSize = 44.dp,
                onClickLabel = "筛选商品",
            ) {
                val active = filterCount > 0
                Text(
                    text = if (active) "筛选 · $filterCount" else "筛选",
                    fontSize = McmFont.caption,
                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (active) McmColors.brandTextOnSoft else McmColors.text3,
                    maxLines = 1,
                    modifier = Modifier
                        .height(32.dp)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(if (active) McmColors.brandSoft else McmColors.bg2)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
        }
    }
}

/** 筛选 chip：视觉 32dp / 热区 44dp；选中 = brandSoft 底 + 品牌红描边 + brandText 字。 */
@Composable
private fun ShopFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(McmRadius.full)
    McmPressable(
        onClick = onClick,
        shape = shape,
        minTouchSize = 44.dp,
        scaleOnPress = true,
    ) {
        Text(
            text = label,
            fontSize = McmFont.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
            maxLines = 1,
            modifier = Modifier
                .height(32.dp)
                .clip(shape)
                .background(if (selected) McmColors.brandSoft else McmColors.bg2)
                .then(if (selected) Modifier.border(1.dp, McmColors.brand, shape) else Modifier)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/**
 * 商品筛选弹层（McmBottomSheet）：分类 chip（shopCats；无数据整段不渲染）/
 * 价格区间 chip（min_price、max_price）/「只看有货」开关（in_stock=1）。
 * 点选即生效（重新拉第 1 页）；底部「重置」+「完成（N）」。
 */
@Composable
private fun ShopFilterSheet(
    cats: List<ShopCat>,
    tax: String,
    minPrice: String,
    maxPrice: String,
    inStock: Boolean,
    onTax: (String) -> Unit,
    onPrice: (String, String) -> Unit,
    onInStock: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    onDismiss: () -> Unit,
) {
    val count = shopFilterCount(tax, minPrice, maxPrice, inStock)
    McmBottomSheet(onDismissRequest = onDismiss) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text("筛选", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
            Spacer(Modifier.height(McmSpace.s3))
            if (cats.isNotEmpty()) {
                Text("商品分类", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s2))
                val catOptions = listOf("全部" to "") + cats.map { it.name to it.tax.toString() }
                Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                    catOptions.chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                            row.forEach { (label, value) ->
                                ShopFilterChip(label = label, selected = tax == value) { onTax(value) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s3))
            }
            Text("价格区间", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s2))
            Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                SHOP_PRICE_RANGES.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                        row.forEach { (label, min, max) ->
                            ShopFilterChip(
                                label = label,
                                selected = minPrice == min && maxPrice == max,
                            ) { onPrice(min, max) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(McmSpace.s3))
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "只看有货",
                    fontSize = McmFont.noteTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = inStock,
                    onCheckedChange = onInStock,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = McmColors.onBrand,
                        checkedTrackColor = McmColors.brandOnWhite,
                        uncheckedThumbColor = McmColors.bg,
                        uncheckedTrackColor = McmColors.bg3,
                        uncheckedBorderColor = McmColors.line2,
                    ),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                TextButton(onClick = onReset, modifier = Modifier.height(48.dp)) {
                    Text("重置", fontSize = McmFont.f15, color = McmColors.text3)
                }
                McmLoadingButton(
                    text = if (count > 0) "完成（$count）" else "完成",
                    loading = false,
                    onClick = onDone,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}


/** 已生效筛选数（分类 1 + 价格区间 1 + 只看有货 1），供筛选胶囊「筛选 · N」与弹层「完成（N）」共用。 */
internal fun shopFilterCount(tax: String, minPrice: String, maxPrice: String, inStock: Boolean): Int =
    (if (tax.isNotBlank()) 1 else 0) +
        (if (minPrice.isNotBlank() || maxPrice.isNotBlank()) 1 else 0) +
        (if (inStock) 1 else 0)
