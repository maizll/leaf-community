package com.maizll.leafcommunity.ui.message

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.maizll.leafcommunity.ui.nav.McmTabReselect
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText

/** 消息分类 tab：key 对应后端 cat=posts|like|system|private，label 对齐 H5 msgNavDef。 */
private data class MessageTab(val key: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val MESSAGE_TABS = listOf(
    MessageTab("news", "未读消息", McmIcons.Mail),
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
    val tabs = MESSAGE_TABS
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
                // 「只看未读」开关只在「未读消息」分类显示，也只在该分类生效；其它分类不受影响。
                val displayState = if (onlyUnread && state.selectedCat == "news") {
                    state.copy(items = state.items.filter { !it.read })
                } else state
                MessageContent(
                    state = displayState,
                    tabs = tabs,
                    reselectTick = McmTabReselect.tick,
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
                        // 先把聊天页压栈；只有聊天记录真正加载成功后，聊天页才回调标已读。
                        nav.push(chat.name.ifBlank { "私聊" }) {
                            MessageChatScreen(peer = chat, onRead = { vm.markPeerRead(chat.id) })
                        }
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
            .padding(McmSpace.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(McmColors.bg3),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Message,
                contentDescription = null,
                tint = McmColors.text3,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s4))
        Text(
            text = "登录后查看消息与私聊",
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = "消息提醒、评论互动和私信都会出现在这里",
            fontSize = McmFont.caption,
            lineHeight = McmFont.captionLine,
            color = McmColors.text3,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s5))
        Button(
            onClick = onLogin,
            modifier = Modifier.height(44.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
            ),
            shape = RoundedCornerShape(McmRadius.md),
            contentPadding = PaddingValues(horizontal = McmSpace.s6, vertical = McmSpace.s2),
        ) {
            Text("立即登录", fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun MessageContent(
    state: MessageUiState,
    tabs: List<MessageTab>,
    reselectTick: Int,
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
            .background(McmColors.bg),
    ) {
        MessageTabs(
            tabs = tabs,
            selected = state.selectedCat,
            unread = state.unread,
            totalUnread = state.totalUnread.coerceAtLeast(0),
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
                    MessageSkeleton()
                else -> MessagePullToRefresh(
                    state = state,
                    reselectTick = reselectTick,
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

/**
 * 消息分类入口：改为 Material 3 [PrimaryTabRow] + [Tab]。
 *
 * 视觉保留：5 等分、图标 20dp、选中 text 色 + 16×2 短横（[TabRowDefaults.PrimaryIndicator]，
 * 自带跨 tab 平移动效）、未读 6dp 品牌圆点（[BadgedBox] + [Badge]）。选中语义 / 点选回调不变。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageTabs(
    tabs: List<MessageTab>,
    selected: String,
    unread: Map<String, Int>,
    totalUnread: Int,
    onSelect: (String) -> Unit,
    onReadAll: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        val selectedIndex = tabs.indexOfFirst { it.key == selected }.coerceAtLeast(0)
        PrimaryTabRow(
            selectedTabIndex = selectedIndex,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s2),
            containerColor = McmColors.bg,
            contentColor = McmColors.text,
            divider = {},
            indicator = {
                TabRowDefaults.PrimaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(selectedIndex, matchContentSize = false),
                    width = 16.dp,
                    height = 2.dp,
                    color = McmColors.text,
                    shape = RoundedCornerShape(McmRadius.full),
                )
            },
        ) {
            tabs.forEach { tab ->
                val active = tab.key == selected
                val count = (unread[tab.key] ?: 0).coerceAtLeast(0)
                Tab(
                    selected = active,
                    onClick = { onSelect(tab.key) },
                    modifier = Modifier.height(60.dp),
                    selectedContentColor = McmColors.text,
                    unselectedContentColor = McmColors.text3,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                            .padding(top = McmSpace.s2),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        BadgedBox(
                            badge = {
                                if (count > 0) {
                                    // 未读只留 6dp 品牌圆点，不显示数字
                                    Badge(
                                        containerColor = McmColors.brand,
                                        modifier = Modifier.semantics { contentDescription = "有未读" },
                                    )
                                }
                            },
                        ) {
                            Icon(
                                imageVector = messageCatIcon(tab.key),
                                // 图标与下方可见文字重复：读屏只保留一处名称
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = tab.label,
                            fontSize = McmFont.caption,
                            lineHeight = McmFont.captionLine,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s4)
                .heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (totalUnread > 0) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = totalUnread.toString(),
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text3,
                        style = McmText.tnum,
                        maxLines = 1,
                    )
                    Text(
                        text = " 条未读",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = "已全部阅读",
                    fontSize = McmFont.caption,
                    color = McmColors.text4,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
            }
            TextButton(
                onClick = onReadAll,
                enabled = totalUnread > 0,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = McmColors.brandText,
                    disabledContentColor = McmColors.text4,
                ),
                contentPadding = PaddingValues(horizontal = McmSpace.s2, vertical = 0.dp),
            ) {
                Text(
                    text = "全部标为已读",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessagePullToRefresh(
    state: MessageUiState,
    reselectTick: Int,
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
            reselectTick = reselectTick,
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
    reselectTick: Int,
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
        state.listLoading && !hasContent -> MessageSkeleton()
        state.listError != null && !hasContent -> StateView(
            state = StateUi.Error(state.listError),
            onRetry = onRetryList,
        )
        !hasContent -> StateView(
            state = StateUi.Empty(if (cat == "private") cfg.emptyTextMsg.ifBlank { "暂无私聊消息" } else "暂无相关消息"),
        )
        else -> MessageLazyList(
            state = state,
            reselectTick = reselectTick,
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
    reselectTick: Int,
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
    LaunchedEffect(reselectTick) {
        if (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0) {
            listState.animateScrollToItem(0)
        }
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
            .background(McmColors.bg),
        contentPadding = PaddingValues(top = 2.dp, bottom = McmSpace.s6),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (cat == "private") {
            item(key = "chat-header") {
                SectionHeader(title = "私聊会话")
            }
            if (state.chats.isEmpty()) {
                item(key = "chat-empty") {
                    SectionHint("暂无私聊会话")
                }
            } else {
                itemsIndexed(items = state.chats, key = { _, chat -> "chat-${chat.id}" }) { index, chat ->
                    ChatRow(
                        chat = chat,
                        showDivider = index < state.chats.lastIndex,
                        onClick = { onOpenChat(chat) },
                    )
                }
            }
            item(key = "msg-header") {
                SectionHeader(title = "私信消息")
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
                    actionLabel = if (cat == "news") (if (onlyUnread) "查看全部" else "只看未读") else null,
                    onAction = if (cat == "news") onToggleOnlyUnread else null,
                )
            }
        }
        if (state.items.isNotEmpty()) {
            itemsIndexed(items = state.items, key = { _, item -> "msg-${item.id}" }) { index, item ->
                MessageRow(
                    item = item,
                    cat = cat,
                    showDivider = index < state.items.lastIndex,
                    onClick = { onOpenItem(item) },
                )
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
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4)
            .padding(top = McmSpace.s3, bottom = McmSpace.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = McmFont.caption,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text3,
            letterSpacing = 0.6.sp,
            maxLines = 1,
        )
        // 尾随 1dp line 细线：分类名与内容之间建立秩序，不再重复未读条数
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(start = McmSpace.s2, end = if (actionLabel != null) McmSpace.s2 else 0.dp)
                .height(1.dp)
                .background(McmColors.line),
        )
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .clickable(onClick = onAction),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    text = actionLabel,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun SectionHint(text: String) {
    Text(
        text = text,
        fontSize = McmFont.caption,
        color = McmColors.text3,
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
            .padding(start = insetStart, end = 16.dp)
            .height(1.dp)
            .background(McmColors.line),
    )
}

/** 分类头像：40dp bg2 圆 + 20dp text3 线性图标（不随分类变色）。 */
@Composable
private fun MessageCategoryAvatar(cat: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(McmColors.bg3),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = messageCatIcon(cat),
            contentDescription = null,
            tint = McmColors.text3,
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

/** 消息列表行：40dp 分类头像 + 标题（15sp/600 未读、500 已读）+ 摘要（13/19，2 行）+ 右上时间。 */
@Composable
private fun MessageRow(
    item: MsgItem,
    cat: String,
    showDivider: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
            verticalAlignment = Alignment.Top,
        ) {
            MessageCategoryAvatar(cat)
            Spacer(Modifier.width(McmSpace.s3))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!item.read) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(McmColors.brand),
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = item.title.ifBlank { "新消息" },
                        fontSize = McmFont.noteTitle,
                        lineHeight = McmFont.noteTitleLine,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (item.time.isNotBlank()) {
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = item.time,
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            style = McmText.tnum,
                            maxLines = 1,
                        )
                    }
                }
                if (item.preview.isNotBlank()) {
                    Spacer(Modifier.height(McmSpace.s1))
                    Text(
                        text = item.preview,
                        fontSize = McmFont.body,
                        lineHeight = McmFont.bodyLine22,
                        color = McmColors.text3,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        if (showDivider) MessageDivider(insetStart = 68.dp)
    }
}

/** 私聊会话行：40dp 头像（在线绿点 10dp + 2dp 白边）+ 15sp/600 昵称 + 中性 LV 胶囊 + 摘要 + 时间。 */
@Composable
private fun ChatRow(
    chat: MsgChat,
    showDivider: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                McmAvatar(url = chat.avatar, name = chat.name, size = 40.dp)
                if (chat.online) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(McmColors.positive)
                            .border(2.dp, McmColors.bg2, CircleShape),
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
                            fontSize = McmFont.noteTitle,
                            lineHeight = McmFont.noteTitleLine,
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
                            fontSize = McmFont.caption,
                            color = McmColors.text3,
                            style = McmText.tnum,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = chat.preview.ifBlank { "暂无消息" },
                    fontSize = McmFont.body,
                    lineHeight = McmFont.bodyLine22,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (showDivider) MessageDivider(insetStart = 68.dp)
    }
}

/** 等级胶囊：中性描边 + text3，与「我的」LV 胶囊一致。 */
@Composable
internal fun MessageLvTag(lv: Int) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .height(20.dp)
            .border(1.dp, McmColors.line2, shape)
            .clip(shape)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "LV.$lv",
            fontSize = McmFont.caption,
            fontWeight = FontWeight.Normal,
            color = McmColors.text3,
            style = McmText.tnum,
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
                    color = McmColors.text4,
                    strokeWidth = 1.5.dp,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("加载中…", fontSize = McmFont.f12, color = McmColors.text4)
            }
            state.listError != null -> FooterAction("加载失败，点击重试", McmColors.brandText, onRetry)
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
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = McmSpace.s4, vertical = 0.dp),
    ) {
        Text(
            text = text,
            fontSize = McmFont.caption,
            color = color,
            maxLines = 1,
        )
    }
}

/** 首屏同构骨架：5 行（40dp 圆 + 标题线 + 摘要线），块色 sunken + 1.2s 线性高光。 */
@Composable
private fun MessageSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "messageSkeleton")
    val alpha by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "alpha",
        )
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg)
            .padding(top = McmSpace.s2),
    ) {
        repeat(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(McmColors.bg3.copy(alpha = alpha)),
                )
                Spacer(Modifier.width(McmSpace.s3))
                Column(modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.bg3.copy(alpha = alpha)),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(12.dp)
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.bg3.copy(alpha = alpha)),
                    )
                }
            }
        }
    }
}
