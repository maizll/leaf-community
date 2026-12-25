package com.maizll.leafcommunity.ui.profile

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.McmPlaceholderScreen
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.shop.ShopCartCheckoutScreen
import com.maizll.leafcommunity.ui.shop.ShopCartScreen
import com.maizll.leafcommunity.ui.shop.ShopDetailScreen
import com.maizll.leafcommunity.ui.shop.ShopOrderDetailScreen
import com.maizll.leafcommunity.ui.shop.ShopOrderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 「我的」一级 tab —— 小红书式个人主页（xhs 模板）。
 *
 * 顶栏由 McmApp 提供；本文件只负责内容区与各入口的路由映射，视觉全部在 ProfileXhs.kt：
 * 整页 LazyVerticalStaggeredGrid(2)，banner / 头像 / 昵称 / 数据 / 按钮在头部整行 item 里随列表滚走，
 * 下方是 10 个功能入口（5 列×2 行）、作品/私密/收藏/赞过 Tab 与双列笔记瀑布流（复用 McmNoteCard）。
 *
 * 登录态 / 资料统一读 Session.state；登录页、钱包、设置均在本包内，经 overlay 压栈。
 * 原有的 10 个功能入口（会员/收益/钱包/订单/购物车/地址/草稿/打赏/签到/设置）与笔记「加载更多」逻辑保持不变。
 */
@Composable
fun ProfileScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val context = LocalContext.current
    val session by Session.state.collectAsState()
    val user = session.user
    val scope = rememberCoroutineScope()

    // 进入页面时补一次资料刷新（已登录则更新统计，游客则拿 logged=false 状态）
    LaunchedEffect(Unit) {
        if (!Session.state.value.refreshing) {
            Session.refreshMe()
        }
    }

    fun openLogin() {
        nav.push("登录") { LoginScreen() }
    }


    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            user == null && !session.ready -> StateView(StateUi.Loading)

            else -> ProfileXhsScreen(
                user = user,
                errorText = session.error,
                refreshing = session.refreshing,
                onRefresh = { scope.launch { Session.refreshMe() } },
                onRetryRefresh = { scope.launch { Session.refreshMe() } },
                onLogin = { openLogin() },
                onShare = {
                    val u = Session.state.value.user
                    if (u == null) {
                        openLogin()
                    } else {
                        val link = ApiClient.SITE_ROOT + "/?author=" + u.id
                        val text = "「${u.name}」的主页 - $link"
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        val chooser = Intent.createChooser(send, "分享主页").apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(chooser)
                    }
                },
                onOpenPost = { postId ->
                    nav.push("帖子详情") {
                        ReaderScreen.Open(
                            postId = postId,
                            onRequireLogin = { nav.push("登录") { LoginScreen() } },
                        )
                    }
                },
                onEntry = { key ->
                    when (key) {
                        "vip" -> nav.push("我的会员") { VipScreen() }
                        "earnings" -> nav.push("创作与推广") { EarningsScreen() }
                        "wallet" -> nav.push("钱包") { WalletScreen() }
                        "orders" -> nav.push("我的订单") {
                            ShopOrderScreen(
                                onOpenDetail = { orderId ->
                                    nav.push("订单详情") { ShopOrderDetailScreen(orderId) }
                                },
                            )
                        }
                        "cart" -> nav.push("购物车") {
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
                        "address" -> nav.push("收货地址") { AddressScreen() }
                        "drafts" -> nav.push("草稿箱") { DraftsScreen() }
                        "rewards" -> nav.push("打赏收款") { RewardsScreen() }
                        "settings" -> nav.push("设置") { SettingsScreen() }
                        "edit" -> nav.push("编辑资料") { EditProfileScreen() }
                        "checkin" -> nav.push("签到") { CheckinScreen() }
                        else -> {
                            val title = PROFILE_ENTRIES.firstOrNull { it.key == key }?.label ?: key
                            nav.push(title) {
                                McmPlaceholderScreen(
                                    title = title,
                                    hint = "${title}入口已保留，原生页暂未接入",
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
