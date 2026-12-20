package com.maizll.leafcommunity.ui.message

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
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.message.MsgChat
import com.maizll.leafcommunity.data.api.message.MsgItem
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/** 消息分类 tab：key 对应后端 cat=posts|like|system|private，label 对齐 H5 msgNavDef。 */
private data class MessageTab(val key: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val MESSAGE_TABS = listOf(
    MessageTab("news", "未读消息", McmIcons.Message),
    MessageTab("posts", "文章评论", McmIcons.Comment),
    MessageTab("like", "点赞喜欢", McmIcons.Like),
    MessageTab("private", "私信消息", McmIcons.Message),
    MessageTab("system", "系统通知", McmIcons.Bell),
)

/**
 * 消息一级 tab（替换占位）。
 *
 * 登录态单一来源：`Session.state`；后端 get_msg 同时返回 isLogin 用作兜底校验。
 * - 未登录 / 登录态失效：登录引导（可 push 本包内的登录页）
 * - 已登录：小红书式顶部 tab（选中粗体 + 品牌红短横线 + 未读红点）
 *   + 白底平铺会话/消息列表（头像 40dp、昵称 15sp、灰色摘要、右侧时间、浅分割线）
 *   + 下拉刷新 + 分页 + 三态
 * - 点击消息 → 本包内消息详情页；点击私聊会话 → 本包内聊天页
 * 顶栏/底栏由 McmApp 提供，本页不套 Scaffold。
 */
@Composable
fun MessageScreen(modifier: Modifier = Modifier) {
    val vm: MessageViewModel = viewModel()
    val state by vm.state.collectAsState()
    val session by Session.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current

    val cfg by AppConfig.state.collectAsState()
    // 消息页分类入口顺序 DIY：按后台顺序排列（未出现在顺序表里的维持原相对顺序），显示由 messageTabs 控制
    val rank = cfg.messageTabOrder.withIndex().associate { it.value to it.index }
    val tabs = MESSAGE_TABS.sortedBy { rank[it.key] ?: Int.MAX_VALUE }
        .filter { it.key in cfg.messageTabs }
        .ifEmpty { MESSAGE_TABS }
    var userPicked by remember { mutableStateOf(false) }
    var onlyUnread by remember { mutableStateOf(false) }
    // 当前分类被后台关掉时，切到第一个启用的分类
    LaunchedEffect(tabs, state.selectedCat) {
        if (tabs.none { it.key == state.selectedCat }) vm.selectCat(tabs.first().key)
    }

    // 登录用户变化 / 从二级页返回时同步消息中心与列表
    LaunchedEffect(session.user?.id) {
        vm.onScreenShown(session.user?.id ?: 0L)
        userPicked = false
    }
    // 有未读但当前分类没有未读时，自动定位到第一个有未读的分类（小红书式未读直达）
    LaunchedEffect(state.centerLoaded, state.unread, state.selectedCat) {
        if (!userPicked && state.centerLoaded && state.unread.isNotEmpty()) {
            val total = state.unread.values.sum()
            val cur = state.unread[state.selectedCat] ?: 0
            if (total > 0 && cur == 0) {
                val first = tabs.firstOrNull { (state.unread[it.key] ?: 0) > 0 }
                if (first != null) {
                    userPicked = true
                    vm.selectCat(first.key)
                }
            }
        }
    }
    // 下拉刷新失败但已有旧内容：toast 提示
    LaunchedEffect(state.refreshError) {
        val err = state.refreshError
        if (err != null) {
            toast.show(err)
            vm.consumeRefreshError()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        val user = session.user
        val needLogin = user == null || (state.centerLoaded && !state.isLogin)
        when {
            user == null && !session.ready -> StateView(StateUi.Loading)
            needLogin -> MessageLoginGuide(onLogin = { nav.push("登录") { MessageLoginScreen() } })
            else -> {
                val displayState = if (onlyUnread && state.selectedCat != "private") {
                    state.copy(items = state.items.filter { !it.read })
                } else state
                MessageContent(
                    state = displayState,
                    tabs = tabs,
                    onSelectCat = { userPicked = true; vm.selectCat(it) },
                    onReadAll = { vm.markCatRead("news") },
                    onlyUnread = onlyUnread,
                    onToggleOnlyUnread = { onlyUnread = !onlyUnread },
                onRefresh = { vm.refresh() },
                onRetryCenter = { vm.retryCenter() },
                onRetryList = { vm.retryList() },
                onLoadMore = { vm.loadMore() },
                onOpenItem = { item ->
                    nav.push("消息详情") {
                        MessageDetailScreen(id = item.id, onRead = { vm.markItemRead(item.id) })
                    }
                },
                    onOpenChat = { chat ->
                        vm.markPeerRead(chat.id)
                        nav.push(chat.name.ifBlank { "私聊" }) { MessageChatScreen(peer = chat) }
                    },
                )
            }
        }
    }
}

@Composable
private fun MessageLoginGuide(onLogin: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg)
            .padding(McmSpace.gutter),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(McmColors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Message,
                contentDescription = null,
                tint = McmColors.brand,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s4))
        Text(
            text = "登录后查看消息与私聊",
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = "消息提醒、评论互动和私信都会出现在这里",
            fontSize = McmFont.f13,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s5))
        Button(
            onClick = onLogin,
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brand,
                contentColor = McmColors.bg,
            ),
            shape = RoundedCornerShape(McmRadius.full),
            contentPadding = PaddingValues(horizontal = McmSpace.s6, vertical = McmSpace.s2),
        ) {
            Text("立即登录", fontSize = McmFont.f14, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun MessageContent(
    state: MessageUiState,
    tabs: List<MessageTab>,
    onSelectCat: (String) -> Unit,
    onReadAll: () -> Unit,
    onlyUnread: Boolean = false,
    onToggleOnlyUnread: () -> Unit = {},
    onRefresh: () -> Unit,
    onRetryCenter: () -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        MessageTabs(
            tabs = tabs,
            selected = state.selectedCat,
            unread = state.unread,
            onSelect = onSelectCat,
            onReadAll = onReadAll,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                state.centerError != null -> StateView(
                    state = StateUi.Error(state.centerError),
                    onRetry = onRetryCenter,
                )
                state.centerLoading && state.chats.isEmpty() && state.items.isEmpty() ->
                    StateView(StateUi.Loading)
                else -> MessagePullToRefresh(
                    state = state,
                    onlyUnread = onlyUnread,
                    onToggleOnlyUnread = onToggleOnlyUnread,
                    onRefresh = onRefresh,
                    onRetryList = onRetryList,
                    onLoadMore = onLoadMore,
                    onOpenItem = onOpenItem,
                    onOpenChat = onOpenChat,
                )
            }
        }
    }
}

/** 消息分类入口：白色圆角卡内的 4×2 网格；选中项浅品牌底，未读角标挂在图标右上角。 */
@Composable
private fun MessageTabs(
    tabs: List<MessageTab>,
    selected: String,
    unread: Map<String, Int>,
    onSelect: (String) -> Unit,
    onReadAll: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(McmColors.bg)
            .padding(horizontal = 6.dp, vertical = 8.dp),
    ) {
        tabs.chunked(5).forEachIndexed { rowIndex, rowTabs ->
            if (rowIndex > 0) Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                rowTabs.forEach { tab ->
                    val active = tab.key == selected
                    val count = (unread[tab.key] ?: 0).coerceAtLeast(0)
                    val (tint, soft) = messageCatPalette(tab.key)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) McmColors.brandSoft else Color.Transparent)
                            .clickable { onSelect(tab.key) }
                            .padding(vertical = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(if (active) McmColors.bg else soft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = messageCatIcon(tab.key),
                                    contentDescription = tab.label,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 2.dp, y = (-2).dp)
                                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .background(McmColors.badgeV)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (count > 99) "99+" else count.toString(),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.label,
                            fontSize = McmFont.f11,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) McmColors.brand else McmColors.text3,
                            maxLines = 1,
                        )
                    }
                }
                repeat(5 - rowTabs.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(McmColors.line))
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val cur = tabs.firstOrNull { it.key == selected }
            val totalUnread = (unread["news"] ?: tabs.sumOf { (unread[it.key] ?: 0).coerceAtLeast(0) }).coerceAtLeast(0)
            Text(
                text = if (totalUnread > 0) "共 $totalUnread 条未读 · 点分类查看" else (cur?.label ?: "当前分类") + " · 已全部阅读",
                fontSize = 11.sp,
                color = if (totalUnread > 0) McmColors.brand else McmColors.text4,
                fontWeight = if (totalUnread > 0) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "全部标为已读",
                fontSize = 11.sp,
                color = if (totalUnread > 0) McmColors.brand else McmColors.text4,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(if (totalUnread > 0) McmColors.brandSoft else McmColors.bg2)
                    .clickable(enabled = totalUnread > 0, onClick = onReadAll)
                    .padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessagePullToRefresh(
    state: MessageUiState,
    onlyUnread: Boolean,
    onToggleOnlyUnread: () -> Unit,
    onRefresh: () -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
) {
    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        MessageListBody(
            state = state,
            onlyUnread = onlyUnread,
            onToggleOnlyUnread = onToggleOnlyUnread,
            onRetryList = onRetryList,
            onLoadMore = onLoadMore,
            onOpenItem = onOpenItem,
            onOpenChat = onOpenChat,
        )
    }
}

@Composable
private fun MessageListBody(
    state: MessageUiState,
    onlyUnread: Boolean,
    onToggleOnlyUnread: () -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    val cat = state.selectedCat
    val showChats = cat == "private" && state.chats.isNotEmpty()
    val hasContent = showChats || state.items.isNotEmpty()
    when {
        state.listLoading && !hasContent -> StateView(StateUi.Loading)
        state.listError != null && !hasContent -> StateView(
            state = StateUi.Error(state.listError),
            onRetry = onRetryList,
        )
        !hasContent -> StateView(
            state = StateUi.Empty(if (cat == "private") cfg.emptyTextMsg.ifBlank { "暂无私聊消息" } else "暂无相关消息"),
        )
        else -> MessageLazyList(
            state = state,
            onlyUnread = onlyUnread,
            onToggleOnlyUnread = onToggleOnlyUnread,
            onRetryList = onRetryList,
            onLoadMore = onLoadMore,
            onOpenItem = onOpenItem,
            onOpenChat = onOpenChat,
        )
    }
}

@Composable
private fun MessageLazyList(
    state: MessageUiState,
    onlyUnread: Boolean,
    onToggleOnlyUnread: () -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
) {
    val cat = state.selectedCat
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(cat) {
        if (listState.firstVisibleItemIndex > 0) listState.scrollToItem(0)
    }
    LaunchedEffect(nearEnd, state.items.size, state.hasMore, state.loadingMore, state.listLoading, state.refreshing) {
        if (nearEnd && state.hasMore && !state.loadingMore && !state.listLoading && !state.refreshing) {
            onLoadMore()
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        contentPadding = PaddingValues(top = 4.dp, bottom = McmSpace.s6),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (cat == "private") {
            item(key = "chat-header") {
                SectionHeader(title = "私聊会话", count = state.chats.size, unread = state.unread["private"] ?: 0)
            }
            if (state.chats.isEmpty()) {
                item(key = "chat-empty") {
                    SectionHint("暂无私聊会话")
                }
            } else {
                items(items = state.chats, key = { "chat-${it.id}" }) { chat ->
                    ChatRow(chat = chat, onClick = { onOpenChat(chat) })
                }
            }
            item(key = "msg-header") {
                SectionHeader(
                    title = "私信消息",
                    count = state.items.size,
                    unread = 0,
                )
            }
            if (state.items.isEmpty()) {
                item(key = "private-empty") {
                    SectionHint("暂无私信消息")
                }
            }
        } else {
            item(key = "msg-header") {
                SectionHeader(
                    title = MESSAGE_TABS.firstOrNull { it.key == cat }?.label ?: "消息",
                    count = state.items.size,
                    unread = state.unread[cat] ?: 0,
                    actionLabel = if (cat == "news") (if (onlyUnread) "查看全部" else "只看未读") else null,
                    onAction = if (cat == "news") onToggleOnlyUnread else null,
                )
            }
        }
        if (state.items.isNotEmpty()) {
            items(items = state.items, key = { "msg-${it.id}" }) { item ->
                MessageRow(item = item, cat = cat, onClick = { onOpenItem(item) })
            }
        }
        item(key = "list-footer") {
            ListFooter(state = state, onRetry = onRetryList)
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    unread: Int = 0,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4)
            .padding(top = McmSpace.s3, bottom = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text3,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                fontSize = 11.sp,
                color = if (actionLabel == "查看全部") McmColors.brand else McmColors.text3,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.bg)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        } else when {
            unread > 0 -> Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(McmColors.brand),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "$unread 条未读",
                    fontSize = 11.sp,
                    color = McmColors.brand,
                )
            }
            count > 0 -> Text(
                text = "$count 条",
                fontSize = 11.sp,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun SectionHint(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f13,
        color = McmColors.text4,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
    )
}

@Composable
private fun MessageDivider(insetStart: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = insetStart)
            .height(1.dp)
            .background(McmColors.line),
    )
}

/** 分类头像：消息行没有用户头像，用 40dp 品牌淡色圆形 + 线性图标，与私聊头像同尺寸。 */
@Composable
private fun MessageCategoryAvatar(cat: String) {
    val (tint, soft) = messageCatPalette(cat)
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(soft),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = messageCatIcon(cat),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 分类图标：评论/点赞/关注/收藏/订单/资产/系统/私信，兼容旧分类键。 */
private fun messageCatIcon(cat: String) = when (cat) {
    "news" -> McmIcons.Mail
    "comment", "posts" -> McmIcons.Comment
    "praise", "like" -> McmIcons.Like
    "follow" -> McmIcons.At
    "favorite" -> McmIcons.Star
    "order" -> McmIcons.Order
    "finance" -> McmIcons.Wallet
    "notice", "system" -> McmIcons.Bell
    else -> McmIcons.Message
}

/** 分类配色：与顶部入口图标保持一致。 */
private fun messageCatPalette(cat: String): Pair<Color, Color> = when (cat) {
    "news" -> McmColors.accentBlue to Color(0xFFE9F1FF)
    "comment", "posts" -> McmColors.brand to McmColors.brandSoft
    "praise", "like" -> McmColors.accentOrange to Color(0xFFFFF1E0)
    "follow" -> McmColors.accentBlue to Color(0xFFE9F1FF)
    "favorite" -> Color(0xFFE6A23C) to Color(0xFFFFF6E5)
    "order" -> Color(0xFF16A34A) to Color(0xFFE9F8EF)
    "finance" -> Color(0xFFDC2626) to Color(0xFFFEEBEB)
    "notice", "system" -> Color(0xFF8B5CF6) to Color(0xFFF1EBFF)
    "private" -> Color(0xFF2BA471) to Color(0xFFE9F8EF)
    else -> McmColors.brand to McmColors.brandSoft
}

/** 消息列表行：40dp 分类头像 + 标题（15sp）+ 灰色摘要 + 右上角时间；浅分割线。 */
@Composable
private fun MessageRow(item: MsgItem, cat: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (item.read) McmColors.bg else McmColors.brandSoft)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
            verticalAlignment = Alignment.Top,
        ) {
            MessageCategoryAvatar(cat)
            Spacer(Modifier.width(McmSpace.s3))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.read) {
                        Text(
                            text = "NEW",
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            modifier = Modifier
                                .padding(end = 5.dp)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.badgeV)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    Text(
                        text = item.title.ifBlank { "新消息" },
                        fontSize = 15.sp,
                        fontWeight = if (item.read) FontWeight.Medium else FontWeight.Bold,
                        color = McmColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.time.isNotBlank()) {
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = item.time,
                            fontSize = 11.sp,
                            color = McmColors.text4,
                            maxLines = 1,
                        )
                    }
                }
                if (item.preview.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = item.preview,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        color = McmColors.text3,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** 私聊会话行：40dp 头像（在线绿点）+ 15sp 昵称 + LV 胶囊 + 灰色摘要 + 右侧时间；浅分割线。 */
@Composable
private fun ChatRow(chat: MsgChat, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(McmColors.bg)
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                McmAvatar(url = chat.avatar, name = chat.name, size = 40.dp)
                if (chat.online) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(McmColors.accentGreen),
                    )
                }
            }
            Spacer(Modifier.width(McmSpace.s3))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = chat.name.ifBlank { "用户${chat.id}" },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (chat.lv > 0) {
                            Spacer(Modifier.width(6.dp))
                            MessageLvTag(chat.lv)
                        }
                    }
                    if (chat.time.isNotBlank()) {
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = chat.time,
                            fontSize = 11.sp,
                            color = McmColors.text4,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = chat.preview.ifBlank { "暂无消息" },
                    fontSize = 13.sp,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** 等级胶囊：橙描边，与「我的」/作者页的 LV 胶囊一致。 */
@Composable
internal fun MessageLvTag(lv: Int) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .border(1.dp, McmColors.accentOrange, shape)
            .clip(shape)
            .padding(horizontal = 5.dp, vertical = 1.dp),
    ) {
        Text(
            text = "LV.$lv",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.accentOrange,
            maxLines = 1,
        )
    }
}

@Composable
private fun ListFooter(state: MessageUiState, onRetry: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg)
            .padding(vertical = McmSpace.s4),
        contentAlignment = Alignment.Center,
    ) {
        when {
            state.loadingMore || state.listLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = McmColors.brand,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("加载中…", fontSize = McmFont.f12, color = McmColors.text4)
            }
            state.listError != null -> FooterAction("加载失败，点击重试", McmColors.brand, onRetry)
            state.hasMore -> FooterAction("点击加载更多", McmColors.text3, onRetry)
            else -> Text(
                text = "没有更多了",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun FooterAction(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        fontSize = McmFont.f12,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
    )
}
