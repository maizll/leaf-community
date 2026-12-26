package com.maizll.leafcommunity.ui.message

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.ErrorState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAnimatedTabs
import com.maizll.leafcommunity.ui.common.LoadingState
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmPullRefresh
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmSnackbarHost
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.common.McmSwipeRow
import com.maizll.leafcommunity.ui.common.rememberMcmSnackbarState
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.nav.McmTabReselect
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmWeight
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import com.maizll.leafcommunity.ui.theme.McmText
import kotlinx.coroutines.launch

/** 消息分类 tab：key 对应后端 cat=posts|like|system|private，label 对齐 H5 msgNavDef。 */
internal data class MessageTab(val key: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

internal val MESSAGE_TABS = listOf(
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
            .background(McmColors.bg2),
    ) {
        val user = session.user
        val needLogin = user == null || (state.centerLoaded && !state.isLogin)
        when {
            user == null && !session.ready -> LoadingState()
            needLogin -> MessageLoginGuide(onLogin = { nav.push("登录") { MessageLoginScreen() } })
            else -> {
                // 点击「消息分类」白卡任一行：原地切换下方列表（不再压栈分类页）
                fun openCategory(key: String) {
                    userPicked = true
                    vm.selectCat(key)
                }
                var onlyUnread by remember { mutableStateOf(false) }
                MessageContent(
                    state = state,
                    tabs = tabs,
                    reselectTick = McmTabReselect.tick,
                    onSelectCat = { key -> openCategory(key) },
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
                        // 聊天页为沉浸例外页：保持全宽（不套 840 正文容器），顶栏仍由壳层给 48dp
                        nav.push(chat.name.ifBlank { "私聊" }, fullBleed = true) {
                            MessageChatScreen(peer = chat, onRead = { vm.markPeerRead(chat.id) })
                        }
                    },
                    onMarkRead = { item -> vm.markItemRead(item.id) },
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
            .background(McmColors.bg2)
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
                tint = McmColors.text2,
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
            modifier = Modifier.height(48.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
            ),
            shape = RoundedCornerShape(McmRadius.full),
            contentPadding = PaddingValues(horizontal = McmSpace.s7, vertical = McmSpace.s2),
        ) {
            Text("去登录", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun MessageContent(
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
    /** 列表左滑标为已读（首页内联列表与分类页共用）。 */
    onMarkRead: (MsgItem) -> Unit = {},
) {
    // 未读直达：汇总条点击 → 第一个有未读的分类；没有未读时回落到当前分类
    val firstUnread = tabs.firstOrNull { (state.unread[it.key] ?: 0) > 0 }?.key ?: state.selectedCat
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(McmColors.bg2),
        ) {
            // 消息中心四态：中心加载失败（可重试）/ 首屏骨架（会话与列表均为空时）/ 内容
            val centerUiState: McmState<Unit> = when {
                state.centerError != null -> McmState.Error(state.centerError)
                state.centerLoading && state.chats.isEmpty() && state.items.isEmpty() -> McmState.Loading
                else -> McmState.Content(Unit)
            }
            McmStateView(
                state = centerUiState,
                modifier = Modifier.fillMaxSize(),
                onRetry = onRetryCenter,
                loading = { MessageSkeleton() },
                content = {
                    McmPullRefresh(
                        isRefreshing = state.refreshing,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        MessageHubList(
                            state = state,
                            tabs = tabs,
                            firstUnread = firstUnread,
                            onReadAll = onReadAll,
                            onlyUnread = onlyUnread,
                            onToggleOnlyUnread = onToggleOnlyUnread,
                            onSelectCat = onSelectCat,
                            onOpenChat = onOpenChat,
                            onOpenItem = onOpenItem,
                            onMarkRead = onMarkRead,
                            onRetryList = onRetryList,
                            onLoadMore = onLoadMore,
                            reselectTick = reselectTick,
                        )
                    }
                },
            )
        }
    }
}

/**
 * 消息页首页（S2+S3 混合定稿 + 内联列表）：
 *   未读汇总条（0 未读隐藏）→ 消息分类白卡（5 行 × 52dp，原地切换）→ 最近会话白卡（非私信分类时）
 *   → 分类名小标题（news 右侧带「只看未读」）→ 当前分类消息列表（四态 / 左滑标已读 / 触底加载 / 页脚）。
 * 分类白卡点击只切换下方列表，不再压栈分类页；私信分类下不再重复渲染「最近会话」白卡。
 */
@Composable
private fun MessageHubList(
    state: MessageUiState,
    tabs: List<MessageTab>,
    firstUnread: String,
    onReadAll: () -> Unit,
    onlyUnread: Boolean,
    onToggleOnlyUnread: () -> Unit,
    onSelectCat: (String) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onMarkRead: (MsgItem) -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    reselectTick: Int,
) {
    val cfg by AppConfig.state.collectAsState()
    val cat = state.selectedCat
    // 「只看未读」只在 news 分类生效，其它分类不受影响
    val displayItems = if (onlyUnread && cat == "news") state.items.filter { !it.read } else state.items
    val showPrivateChats = cat == "private" && state.chats.isNotEmpty()
    val hasContent = showPrivateChats || displayItems.isNotEmpty()
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 3
        }
    }
    LaunchedEffect(nearEnd, state.items.size, state.hasMore, state.loadingMore, state.listLoading, state.refreshing) {
        if (nearEnd && state.hasMore && !state.loadingMore && !state.listLoading && !state.refreshing) {
            onLoadMore()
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
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        contentPadding = PaddingValues(top = McmSpace.s2, bottom = McmSpace.s6),
    ) {
        // 原顶栏右侧「全部已读」挪到消息页首行右侧（无大标题行；0 未读时禁用态保留）
        item(key = "msg_read_all_row") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.s4),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onReadAll,
                    enabled = state.totalUnread > 0,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = McmColors.brandText,
                        disabledContentColor = McmColors.text4,
                    ),
                    contentPadding = PaddingValues(horizontal = McmSpace.s2, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(
                        text = "全部已读",
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        // 未读汇总条：0 未读整条隐藏
        if (state.totalUnread > 0) {
            item(key = "msg_unread_summary") {
                MessageUnreadSummary(
                    totalUnread = state.totalUnread,
                    privateCount = state.unread["private"] ?: 0,
                    onClick = { onSelectCat(firstUnread) },
                    modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
                )
            }
        }
        // 消息分类白卡：5 行 × 52dp，点击原地切换下方列表
        item(key = "msg_cat_card") {
            MessageCategoryCard(
                tabs = tabs,
                unread = state.unread,
                selected = cat,
                onSelect = onSelectCat,
                modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
            )
        }
        // 最近会话白卡：非私信分类且有会话时显示（私信分类下列表本身就是会话，不重复渲染）
        if (cat != "private" && state.chats.isNotEmpty()) {
            item(key = "msg_chat_title") {
                MessageSectionTitle(
                    text = "最近会话",
                    modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
                )
            }
            item(key = "msg_chat_card") {
                MessageCard(modifier = Modifier.padding(horizontal = McmSpace.s4)) {
                    state.chats.forEachIndexed { index, chat ->
                        if (index > 0) MessageCardDivider()
                        ChatRow(chat = chat, showDivider = false, onClick = { onOpenChat(chat) })
                    }
                }
            }
        }
        // 列表区小标题：分类名 +（仅 news）只看未读
        item(key = "msg_list_header") {
            SectionHeader(
                title = tabs.firstOrNull { it.key == cat }?.label ?: "消息",
                actionLabel = if (cat == "news") (if (onlyUnread) "查看全部" else "只看未读") else null,
                onAction = if (cat == "news") onToggleOnlyUnread else null,
            )
        }
        // 内联列表四态：骨架 / 错误（可重试）/ 空 / 内容
        when {
            state.listLoading && !hasContent -> item(key = "hub_list_loading") {
                MessageSkeleton()
            }
            state.listError != null && !hasContent -> item(key = "hub_list_error") {
                ErrorState(message = state.listError.orEmpty(), onRetry = onRetryList)
            }
            !hasContent -> item(key = "hub_list_empty") {
                EmptyState(
                    if (cat == "private") {
                        cfg.emptyTextMsg.ifBlank { "暂无私聊消息" }
                    } else {
                        "暂无相关消息"
                    },
                )
            }
            else -> {
                if (showPrivateChats) {
                    itemsIndexed(
                        items = state.chats,
                        key = { _, chat -> "chat-${chat.id}" },
                    ) { index, chat ->
                        ChatRow(
                            chat = chat,
                            showDivider = index < state.chats.lastIndex,
                            onClick = { onOpenChat(chat) },
                        )
                    }
                }
                if (displayItems.isNotEmpty()) {
                    itemsIndexed(
                        items = displayItems,
                        key = { _, item -> "msg-${item.id}" },
                    ) { index, item ->
                        // 0.6：消息行放白卡（12 圆角 + line2 描边）；左滑「标为已读」只对未读行启用
                        MessageCard(
                            modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
                        ) {
                            McmSwipeRow(
                                onAction = { onMarkRead(item) },
                                enabled = !item.read,
                                label = "标为已读",
                                icon = McmIcons.Check,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                MessageRow(
                                    item = item,
                                    cat = cat,
                                    showDivider = false,
                                    onClick = { onOpenItem(item) },
                                )
                            }
                        }
                    }
                }
                item(key = "list-footer") {
                    ListFooter(state = state, onRetry = onRetryList)
                }
            }
        }
    }
}

/**
 * 分类消息列表（从「消息分类」白卡点击进入）：复用既有列表体
 * （四态 / 下拉刷新 / 只看未读 / 左滑标已读 / 触底加载），顶栏由壳层给出分类名。
 */
@Composable
internal fun MessageCategoryScreen(
    cat: String,
    vm: MessageViewModel = viewModel(),
) {
    val state by vm.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val snackbar = rememberMcmSnackbarState()
    val scope = rememberCoroutineScope()
    // 「只看未读」开关只在「未读消息」分类显示，也只在该分类生效；其它分类不受影响。
    var onlyUnread by remember { mutableStateOf(false) }
    // 进入时对齐分类（hub 已调过 selectCat，这里兜底重进 / 进程重建）
    LaunchedEffect(cat) {
        if (state.selectedCat != cat) vm.selectCat(cat)
    }
    val displayState = if (onlyUnread && state.selectedCat == "news") {
        state.copy(items = state.items.filter { !it.read })
    } else state
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(McmColors.bg2),
        ) {
            MessagePullToRefresh(
                state = displayState,
                reselectTick = McmTabReselect.tick,
                onlyUnread = onlyUnread,
                onToggleOnlyUnread = { onlyUnread = !onlyUnread },
                onRefresh = { vm.refresh() },
                onRetryList = { vm.retryList() },
                onLoadMore = { vm.loadMore() },
                onOpenItem = { item ->
                    nav.push("消息详情") {
                        MessageDetailScreen(id = item.id, onRead = { vm.markItemRead(item.id) })
                    }
                },
                onOpenChat = { chat ->
                    // 先把聊天页压栈；只有聊天记录真正加载成功后，聊天页才回调标已读。
                    nav.push(chat.name.ifBlank { "私聊" }, fullBleed = true) {
                        MessageChatScreen(peer = chat, onRead = { vm.markPeerRead(chat.id) })
                    }
                },
                onMarkRead = { item ->
                    vm.markItemRead(item.id)
                    // 确认提示（无「撤销」动作：后端没有标未读 / 恢复接口，不做假按钮）
                    snackbar.dismiss()
                    scope.launch { snackbar.show("已标为已读") }
                },
            )
        }
        McmSnackbarHost(
            state = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = McmSpace.s4),
        )
    }
}

/** 消息页顶栏右侧「全部已读」：走现有 MessageViewModel.markCatRead("news")。 */
@Composable
internal fun MessageTopActions(vm: MessageViewModel = viewModel()) {
    val state by vm.state.collectAsState()
    TextButton(
        onClick = { vm.markCatRead("news") },
        enabled = state.totalUnread > 0,
        colors = ButtonDefaults.textButtonColors(
            contentColor = McmColors.brandText,
            disabledContentColor = McmColors.text4,
        ),
        contentPadding = PaddingValues(horizontal = McmSpace.s2, vertical = 0.dp),
    ) {
        Text(
            text = "全部已读",
            fontSize = McmFont.caption,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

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
    onMarkRead: (MsgItem) -> Unit,
) {
    // 共享下拉刷新（内部 M3 PullToRefreshBox）：指示器与交互不变，下拉越过 64dp 多一次轻触觉
    McmPullRefresh(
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
            onMarkRead = onMarkRead,
        )
    }
}

@Composable
internal fun MessageListBody(
    state: MessageUiState,
    reselectTick: Int,
    onlyUnread: Boolean,
    onToggleOnlyUnread: () -> Unit,
    onRetryList: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenItem: (MsgItem) -> Unit,
    onOpenChat: (MsgChat) -> Unit,
    onMarkRead: (MsgItem) -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    val cat = state.selectedCat
    val showChats = cat == "private" && state.chats.isNotEmpty()
    val hasContent = showChats || state.items.isNotEmpty()
    // 列表四态：首屏骨架 / 整页错误（可重试）/ 空态 / 内容；数据变化不重播过渡
    val listUiState: McmState<Unit> = when {
        state.listLoading && !hasContent -> McmState.Loading
        state.listError != null && !hasContent -> McmState.Error(state.listError)
        !hasContent -> McmState.Empty
        else -> McmState.Content(Unit)
    }
    McmStateView(
        state = listUiState,
        modifier = Modifier.fillMaxSize(),
        onRetry = onRetryList,
        loading = { MessageSkeleton() },
        empty = {
            EmptyState(if (cat == "private") cfg.emptyTextMsg.ifBlank { "暂无私聊消息" } else "暂无相关消息")
        },
        content = {
            MessageLazyList(
                state = state,
                reselectTick = reselectTick,
                onlyUnread = onlyUnread,
                onToggleOnlyUnread = onToggleOnlyUnread,
                onRetryList = onRetryList,
                onLoadMore = onLoadMore,
                onOpenItem = onOpenItem,
                onOpenChat = onOpenChat,
                onMarkRead = onMarkRead,
            )
        },
    )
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
    onMarkRead: (MsgItem) -> Unit,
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
            .background(McmColors.bg2),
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
                // 0.6：消息行放白卡（12 圆角 + line2 描边）；左滑「标为已读」只对未读行启用
                MessageCard(
                    modifier = Modifier.padding(horizontal = McmSpace.s4, vertical = McmSpace.s1),
                ) {
                    McmSwipeRow(
                        onAction = { onMarkRead(item) },
                        enabled = !item.read,
                        label = "标为已读",
                        icon = McmIcons.Check,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        MessageRow(
                            item = item,
                            cat = cat,
                            showDivider = false,
                            onClick = { onOpenItem(item) },
                        )
                    }
                }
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
            tint = McmColors.text2,
            modifier = Modifier.size(20.dp),
        )
    }
}

/** 分类图标：评论/点赞/关注/收藏/订单/资产/系统/私信，兼容旧分类键。 */
internal fun messageCatIcon(cat: String) = when (cat) {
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
                            fontSize = McmFont.captionLight,
                            fontWeight = McmWeight.light, // B 规则①：时间戳降为轻字档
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
    horizontalPadding: Dp = McmSpace.s4,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = McmSpace.s3),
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
            .border(0.5.dp, McmColors.line, shape)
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
            .background(McmColors.bg2)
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

/**
 * 首屏同构骨架：5 行（40dp 圆 + 标题线 + 摘要线）。
 * 改用共享 [McmSkeleton]（bg3 底 + bg2 扫光，一圈 1200ms；系统「移除动画」时静态显示），
 * 与首页骨架同源，不再自己写 600ms 透明度呼吸。
 */
@Composable
private fun MessageSkeleton(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .semantics { contentDescription = "正在加载内容" }
            .padding(top = McmSpace.s2),
    ) {
        repeat(5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
                verticalAlignment = Alignment.Top,
            ) {
                McmSkeleton(
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                )
                Spacer(Modifier.width(McmSpace.s3))
                Column(modifier = Modifier.weight(1f)) {
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.62f)
                            .height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    McmSkeleton(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}

/**
 * S2+S3 混合定稿的消息页模块：
 *   未读汇总条（S3，0 未读隐藏）→ 消息分类白卡（S2，5 行 × 52dp）→ 最近会话白卡。
 * 计数全部来自现有 `MessageUiState.unread` / `totalUnread`，不新增接口。
 */

/** 分类行内说明文案：后端无此字段，前端内置固定 5 条。 */
internal fun messageCatDesc(key: String): String = when (key) {
    "news" -> "所有未读的分类提醒"
    "posts" -> "有人回复了你的文章"
    "like" -> "新收到的赞和喜欢"
    "private" -> "朋友给你发的私信"
    "system" -> "审核结果、活动提醒"
    else -> ""
}

/** 分类软底图标：彩色图标 + 同色 12% 软底（夜间自适应）。 */
private fun messageCatColor(key: String): Color = when (key) {
    "news" -> McmColors.accentBlue
    "posts" -> McmColors.positive
    "like" -> McmColors.brand
    "private" -> McmColors.accentPurple
    "system" -> McmColors.accentOrange
    else -> McmColors.text3
}

/** 未读汇总条：白卡 40dp「共 N 条未读 · M 条来自私信」+ 右侧 ›；0 未读时调用方不渲染。 */
@Composable
internal fun MessageUnreadSummary(
    totalUnread: Int,
    privateCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (totalUnread <= 0) return
    McmPressable(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(40.dp),
        shape = RoundedCornerShape(McmRadius.md),
        onClickLabel = "查看未读消息",
        contentAlignment = Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().height(40.dp),
            shape = RoundedCornerShape(McmRadius.md),
            color = McmColors.bg,
            contentColor = McmColors.text,
            border = BorderStroke(1.dp, McmColors.line2),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "共 ",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
                Text(
                    text = totalUnread.toString(),
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandText,
                    style = McmText.tnum,
                    maxLines = 1,
                )
                Text(
                    text = " 条未读",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                )
                if (privateCount > 0) {
                    Text(
                        text = " · $privateCount 条来自私信",
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        style = McmText.tnum,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Icon(
                    imageVector = McmIcons.ChevronRight,
                    contentDescription = null,
                    tint = McmColors.text3,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** 消息分类白卡（S2）：5 行 × 52dp，彩色软底图标 34 + 标题 14sp/600 + 说明 11sp + 计数胶囊 + ›。 */
@Composable
internal fun MessageCategoryCard(
    tabs: List<MessageTab>,
    unread: Map<String, Int>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    selected: String? = null,
) {
    if (tabs.isEmpty()) return
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "消息分类",
            fontSize = McmFont.caption,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text3,
            maxLines = 1,
            modifier = Modifier.padding(start = 2.dp, bottom = McmSpace.s2),
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(McmRadius.md),
            color = McmColors.bg,
            contentColor = McmColors.text,
            border = BorderStroke(1.dp, McmColors.line2),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                tabs.forEachIndexed { index, tab ->
                    if (index > 0) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 62.dp, end = McmSpace.s3)
                                .height(1.dp)
                                .background(McmColors.line),
                        )
                    }
                    val count = (unread[tab.key] ?: 0).coerceAtLeast(0)
                    val isSelected = selected == tab.key
                    McmPressable(
                        onClick = { onSelect(tab.key) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(McmRadius.sm),
                        onClickLabel = "切换到${tab.label}",
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .then(
                                    if (isSelected) {
                                        Modifier
                                            .clip(RoundedCornerShape(McmRadius.sm))
                                            .background(McmColors.bg2)
                                    } else {
                                        Modifier
                                    },
                                )
                                .padding(horizontal = McmSpace.s3),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val tint = messageCatColor(tab.key)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(tint.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = messageCatIcon(tab.key),
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(Modifier.width(McmSpace.s3))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.label,
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isSelected) McmColors.brandText else McmColors.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = messageCatDesc(tab.key),
                                    fontSize = McmFont.micro,
                                    color = McmColors.text3,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            // 计数胶囊：0 不显示
                            if (count > 0) {
                                Box(
                                    modifier = Modifier
                                        .height(18.dp)
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .background(McmColors.brandFill)
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = count.toString(),
                                        fontSize = McmFont.micro,
                                        fontWeight = FontWeight.SemiBold,
                                        color = McmColors.onBrand,
                                        style = McmText.tnum,
                                        maxLines = 1,
                                    )
                                }
                            }
                            Spacer(Modifier.width(McmSpace.s2))
                            Icon(
                                imageVector = McmIcons.ChevronRight,
                                contentDescription = null,
                                tint = McmColors.text3,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 区块小标题（13sp/600 text3），例如「最近会话」。 */
@Composable
internal fun MessageSectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = McmFont.caption,
        fontWeight = FontWeight.SemiBold,
        color = McmColors.text3,
        maxLines = 1,
        modifier = modifier.padding(start = 2.dp, bottom = McmSpace.s2),
    )
}

/** 白卡容器（S2 模块卡）：surface + 圆角 12 + 1dp 描边，内部行由调用方给出。 */
@Composable
internal fun MessageCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.md),
        color = McmColors.bg,
        contentColor = McmColors.text,
        border = BorderStroke(1.dp, McmColors.line2),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) { content() }
    }
}

/** 白卡内行间 1dp 细线（左侧 inset 与文字对齐）。 */
@Composable
internal fun MessageCardDivider(insetStart: androidx.compose.ui.unit.Dp = 68.dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = insetStart, end = McmSpace.s3)
            .height(1.dp)
            .background(McmColors.line),
    )
}

/** 少见的占位：仅用于需要横向排布的辅助场景（保留垂直间距约定）。 */
@Composable
internal fun MessageCardSpacer() {
    Spacer(Modifier.height(McmSpace.s3))
}

/** 行内文字动作色（供会话卡复用）。 */
internal val MessageActionColor: Color get() = McmColors.brandText
