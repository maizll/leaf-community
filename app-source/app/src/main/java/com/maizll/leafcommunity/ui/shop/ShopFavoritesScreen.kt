package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopProduct
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmImage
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

/** 我的商品收藏（mobile_community_get_shop_favorites）。 */
@Composable
fun ShopFavoritesScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val session by Session.state.collectAsState()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<ShopProduct>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey, session.user?.id) {
        loading = true
        error = null
        try {
            items = if (session.user == null) emptyList() else ShopApi.getFavorites()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：未登录引导 / loading→骨架 / error 可重试 / empty / content 时收藏列表
    val favoritesState = shopFavoritesStateOf(
        loggedIn = session.user != null,
        sessionReady = session.ready,
        loading = loading,
        itemsEmpty = items.isEmpty(),
        error = error,
    )
    McmStateView(
        state = favoritesState,
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        onRetry = { reloadKey++ },
        loading = { ShopFavoritesSkeleton() },
        empty = {
            EmptyState(if (session.user == null) "登录后查看商品收藏" else "还没有收藏商品")
        },
        content = {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(McmSpace.gutter),
            ) {
                items(items, key = { it.id }) { p ->
                    McmPressable(
                        onClick = { nav.push("商品详情") { ShopDetailScreen(productId = p.id) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = McmSpace.s1),
                        shape = RoundedCornerShape(McmRadius.md),
                        scaleOnPress = true,
                        onClickLabel = "查看商品详情",
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                                .padding(McmSpace.s4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            McmImage(
                                model = p.image,
                                contentDescription = p.title,
                                modifier = Modifier.size(72.dp),
                                shape = RoundedCornerShape(10.dp),
                                background = McmColors.bg2,
                            )
                            Spacer(Modifier.width(McmSpace.s3))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.title.ifBlank { "商品" },
                                    fontSize = McmFont.noteTitle,
                                    lineHeight = McmFont.noteTitleLine,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = p.priceLabel,
                                    fontSize = McmFont.noteTitle,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.brandText,
                                    style = McmText.tnum,
                                )
                            }
                        }
                    }
                }
            }
        },
    )
}

/**
 * 商品收藏四态映射（供 [ShopFavoritesScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 未登录且会话未就绪 → Loading；未登录 → Empty；加载中且无商品 → Loading；出错且无商品 → Error；
 * 无商品 → Empty；其余 → Content。
 */
internal fun shopFavoritesStateOf(
    loggedIn: Boolean,
    sessionReady: Boolean,
    loading: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    !loggedIn && !sessionReady -> McmState.Loading
    !loggedIn -> McmState.Empty
    loading && itemsEmpty -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 收藏列表首屏骨架：3 行收藏商品占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ShopFavoritesSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.s3),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmSkeleton(Modifier.size(72.dp), shape = RoundedCornerShape(10.dp))
                Spacer(Modifier.width(McmSpace.s3))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
                ) {
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.8f).height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    McmSkeleton(
                        Modifier.width(64.dp).height(15.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
