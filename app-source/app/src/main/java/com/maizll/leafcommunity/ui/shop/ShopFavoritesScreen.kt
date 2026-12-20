package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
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

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        when {
            session.user == null && !session.ready -> StateView(StateUi.Loading)
            session.user == null -> StateView(StateUi.Empty("登录后查看商品收藏"))
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reloadKey++ })
            items.isEmpty() -> StateView(StateUi.Empty("还没有收藏商品"))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = McmSpace.s3, end = McmSpace.s3, top = McmSpace.s3, bottom = McmSpace.s6,
                ),
            ) {
                items(items, key = { it.id }) { p ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(McmColors.bg)
                            .clickable { nav.push("商品详情") { ShopDetailScreen(productId = p.id) } }
                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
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
                                fontSize = McmFont.f14,
                                fontWeight = FontWeight.Medium,
                                color = McmColors.text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = p.priceLabel,
                                fontSize = McmFont.f15,
                                fontWeight = FontWeight.Bold,
                                color = McmColors.brand,
                            )
                        }
                    }
                }
            }
        }
    }
}
