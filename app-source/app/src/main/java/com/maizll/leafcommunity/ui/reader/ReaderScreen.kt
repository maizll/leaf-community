package com.maizll.leafcommunity.ui.reader

import org.json.JSONObject

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import com.maizll.leafcommunity.data.api.profile.PostPayInfo
import com.maizll.leafcommunity.data.api.profile.PostRewardInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.ui.search.SearchScreen
import com.maizll.leafcommunity.ui.shop.ShopNativePayScreen
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.maizll.leafcommunity.data.ReaderPrefs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.reader.ReaderAttachment
import com.maizll.leafcommunity.data.api.reader.ReaderComment
import com.maizll.leafcommunity.data.api.reader.ReaderApi
import com.maizll.leafcommunity.data.api.reader.ReaderPost
import com.maizll.leafcommunity.data.api.reader.ReaderVote
import com.maizll.leafcommunity.data.api.reader.ResourceInfo
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.author.AuthorScreen
import com.maizll.leafcommunity.ui.common.CategoryChip
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.HtmlContent
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLikeButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.data.api.resource.ResourceApi
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.publish.PublishScreen
import com.maizll.leafcommunity.ui.nav.McmTopBar
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 帖子阅读页（二级 overlay 页面）。
 *
 * 推荐入口（首页/论坛卡片点击等调用方只写这一行，无需改 McmApp）：
 *
 * ```kotlin
 * val nav = LocalMcmNavigator.current
 * nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
 * ```
 *
 * 顶栏说明：McmApp 的 overlay 外壳已经渲染 `McmTopBar(title = overlay.title, onBack = { nav.back() })`，
 * 所以 [Open] 默认不再画第二层顶栏（inlineTopBar = false），避免出现两条返回栏。
 * 如果宿主不是 nav overlay（例如独立预览/自建全屏容器），传 `inlineTopBar = true`，
 * 本页会自己渲染 `McmTopBar(title = 帖子标题, onBack = { nav.back() })`。
 *
 * 登录态：正文/评论游客可读；点赞、收藏、关注、评论需登录。`onRequireLogin` 为空时只弹轻提示「请先登录」；
 * 需要跳登录页的宿主可以传 `onRequireLogin = { nav.push("登录") { ... } }`。
 */
object ReaderScreen {

    private const val TITLE = "帖子详情"

    @Composable
    fun Open(
        postId: Long,
        modifier: Modifier = Modifier,
        inlineTopBar: Boolean = false,
        onRequireLogin: (() -> Unit)? = null,
    ) {
        val vm: ReaderViewModel = viewModel(key = "reader-$postId")
        val state by vm.state.collectAsState()
        val nav = LocalMcmNavigator.current
        val toast = LocalMcmToast.current
        val session by Session.state.collectAsState()
        val loggedIn = session.user != null
        val requireLogin: () -> Unit = onRequireLogin ?: { toast.show("请先登录") }

        LaunchedEffect(vm, postId) { vm.load(postId) }
        LaunchedEffect(vm) { vm.events.collect { msg -> toast.show(msg) } }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(McmColors.bg2),
        ) {
            if (inlineTopBar) {
                McmTopBar(
                    title = state.post?.title?.takeIf { it.isNotBlank() } ?: TITLE,
                    onBack = { nav.back() },
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                // 四态交给共享 McmStateView：loading→ReaderSkeleton / error 可重试 / empty / content
                val readerState = readerStateOf(
                    loading = state.loading,
                    hasPost = state.post != null,
                    error = state.error,
                )
                McmStateView(
                    state = readerState,
                    modifier = Modifier.fillMaxSize(),
                    onRetry = vm::retry,
                    loading = { ReaderSkeleton() },
                    empty = { EmptyState("帖子不存在或已删除") },
                    content = {
                        ReaderContent(
                            state = state,
                            vm = vm,
                            loggedIn = loggedIn,
                            requireLogin = requireLogin,
                        )
                    },
                )
            }
        }
    }
}

/**
 * 阅读页四态映射（供 [ReaderScreen.Open] 与单测共用）：
 * 无帖子且 loading → Loading；无帖子且 error → Error；无帖子 → Empty；有帖子 → Content。
 */
internal fun readerStateOf(
    loading: Boolean,
    hasPost: Boolean,
    error: String?,
): McmState<Unit> = when {
    !hasPost && loading -> McmState.Loading
    !hasPost && error != null -> McmState.Error(error)
    !hasPost -> McmState.Empty
    else -> McmState.Content(Unit)
}

@Composable
private fun ReaderContent(
    state: ReaderUiState,
    vm: ReaderViewModel,
    loggedIn: Boolean,
    requireLogin: () -> Unit,
) {
    val post = state.post ?: return
    val cfg by AppConfig.state.collectAsState()
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    // 长文目录：正文按 h1~h6 拆章节（标题 + 该标题起始的 HTML 片段）
    val tocSections = remember(post.content) { parseTocSections(post.content) }
    var tocOpen by remember(post.id) { mutableStateOf(false) }
    var tocSection by remember(post.id) { mutableStateOf<Pair<String, String>?>(null) }
    val readerBlocks = cfg.readerBlocks
    val showAuthor = "author" in readerBlocks
    val showComments = "comments" in readerBlocks
    val showLikeBar = "like" in cfg.readerActions
    val showFavBar = "fav" in cfg.readerActions
    val showCommentBar = "comment" in cfg.readerActions && !post.isLocked
    val showSayBar = "say" in cfg.readerActions && !post.isLocked
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    ReaderPrefs.init(context)
    val readerScale by ReaderPrefs.scale.collectAsState()
    val readerLineScale by ReaderPrefs.lineScale.collectAsState()
    val baseDensity = LocalDensity.current
    val uriHandler = LocalUriHandler.current
    val keyboard = LocalSoftwareKeyboardController.current
    val openLink: (String) -> Unit = remember(uriHandler) {
        { raw ->
            val url = resolveReaderUrl(raw)
            if (url.isNotBlank()) {
                runCatching { uriHandler.openUri(url) }
            }
        }
    }
    var pendingDelete by remember(post.id) { mutableStateOf<ReaderComment?>(null) }
    /** 底部评论输入条是否展开（展开时替换掉底部操作栏，小红书式）。 */
    var composerOpen by remember(post.id) { mutableStateOf(false) }
    /** 每次需要聚焦输入框就 +1；输入条/回复创建时都靠它触发 FocusRequester。 */
    var focusTick by remember(post.id) { mutableStateOf(0) }
    /** 非空时展示全屏看图，值为起始图片下标。 */
    var viewerIndex by remember(post.id) { mutableStateOf<Int?>(null) }
    var payInfo by remember(post.id) { mutableStateOf<PostPayInfo?>(null) }
    var paying by remember(post.id) { mutableStateOf(false) }
    var rewardInfo by remember(post.id) { mutableStateOf<PostRewardInfo?>(null) }

    val category = post.forum?.plateName?.takeIf { it.isNotBlank() } ?: state.categoryName
    val nameById = remember(state.comments) { state.comments.associate { it.id to it.user } }
    /** 已展开二级回复的顶层评论 id 集合（默认每条顶层评论只显示前 2 条回复）。 */
    var expandedThreads by remember(post.id) { mutableStateOf(setOf<Long>()) }
    val commentRows = remember(state.comments, expandedThreads) {
        buildCommentRows(state.comments, expandedThreads)
    }
    val shownCommentCount = when {
        state.commentsLoading && state.comments.isEmpty() -> post.comments
        else -> maxOf(state.commentsTotal, state.comments.size)
    }
    // 顶部轮播的图片列表：raw.images → 正文 <img> → cover，见 readerImages()
    val images = remember(post.id, post.content, post.cover) { readerImages(post) }
    val gate: (() -> Unit) -> Unit = { action -> if (loggedIn) action() else requireLogin() }

    // 系统返回：输入条展开时先收起输入条，再次返回才退出阅读页
    BackHandler(enabled = composerOpen && loggedIn) {
        composerOpen = false
        keyboard?.hide()
    }

    val scrollToComments: () -> Unit = {
        scope.launch { runCatching { listState.animateScrollToItem(1) } }
    }

    // 「说点什么…」：游客走登录拦截；登录用户滚到评论区并聚焦底部输入条
    val openComposer: () -> Unit = {
        if (!loggedIn) {
            requireLogin()
        } else {
            composerOpen = true
            focusTick++
            scrollToComments()
        }
    }

    // 点某条评论的「回复」：游客走登录拦截；登录用户记录父评论并拉起输入条
    val replyTo: (ReaderComment) -> Unit = { comment ->
        if (!loggedIn) {
            requireLogin()
        } else {
            vm.setReplyTarget(comment)
            composerOpen = true
            focusTick++
        }
    }

    // 隐藏内容卡片的按钮：
    // 评论可见 → 复用 openComposer（登录拦截 + 滚到评论区 + 聚焦输入条）
    // 登录可见 → 走现有登录拦截；已登录时静默刷新正文
    // 付费可见 → 打开购买页；支付返回后的刷新由下面的 Lifecycle ON_RESUME 负责
    val onHiddenAction: (HiddenAction) -> Unit = { action ->
        when (action) {
            HiddenAction.Comment -> openComposer()
            HiddenAction.Login -> if (loggedIn) vm.refreshContentForUnlock() else requireLogin()
            HiddenAction.Purchase -> {
                if (!loggedIn) {
                    requireLogin()
                } else {
                    scope.launch {
                        try {
                            payInfo = ProfileApi.postPayInfo(post.id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "获取付费信息失败" } ?: "获取付费信息失败")
                        }
                    }
                }
            }
        }
    }

    payInfo?.let { pi ->
        AlertDialog(
            onDismissRequest = { if (!paying) payInfo = null },
            title = { Text("购买内容") },
            text = {
                Column {
                    Text(
                        text = if (pi.priceUnit == "points") "${pi.price.toInt()} 积分" else "￥${"%.2f".format(pi.price)}",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.brand,
                    )
                    Spacer(Modifier.height(6.dp))
                    if (pi.methods.isEmpty()) {
                        Text("站点未配置可用支付方式", fontSize = 12.sp, color = McmColors.badgeV)
                    } else {
                        pi.methods.forEach { m ->
                            TextButton(enabled = !paying, onClick = {
                                if (paying) return@TextButton
                                paying = true
                                scope.launch {
                                    try {
                                        val res = ShopApi.submitPostOrder(pi.payType, post.id, m.key, pi.submitNonce)
                                        var oid = res.orderId
                                        if (oid <= 0L) oid = runCatching { ShopApi.latestPendingOrder() }.getOrDefault(0L)
                                        if (oid > 0L) {
                                            payInfo = null
                                            nav.push("订单支付") {
                                                ShopNativePayScreen(orderId = oid, initialMethod = m.key, autoPay = true)
                                            }
                                        } else if (!res.success) {
                                            toast.show(res.msg.ifBlank { "下单失败" })
                                        } else {
                                            vm.refreshContentForUnlock()
                                        }
                                    } catch (e: Exception) {
                                        toast.show(e.message?.ifBlank { "下单失败" } ?: "下单失败")
                                    } finally {
                                        paying = false
                                    }
                                }
                            }) { Text(m.name.ifBlank { m.key }, color = McmColors.brand) }
                        }
                    }
                }
            },
            confirmButton = { },
            dismissButton = { TextButton(onClick = { if (!paying) payInfo = null }) { Text("取消") } },
        )
    }

    val priceFallback = remember(post.id, post.raw) { readerPriceText(post) }
    val payLocked = remember(post.content) { hasLockedPayContent(post.content) }
    val lifecycleOwner = remember(context) { context.findLifecycleOwner() }
    // 付费隐藏：从支付页/浏览器返回（ON_RESUME）时静默重拉一次 get_post，支付成功后自动显示解锁内容
    DisposableEffect(lifecycleOwner, vm, post.id, loggedIn, payLocked) {
        val owner = lifecycleOwner
        if (owner == null || !loggedIn || !payLocked) {
            return@DisposableEffect onDispose { }
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.refreshContentForUnlock()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    CompositionLocalProvider(
        LocalDensity provides Density(baseDensity.density, baseDensity.fontScale * readerScale),
    ) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = McmSpace.s4),
        ) {
            item(key = "post") {
                PostSection(
                    post = post,
                    category = category,
                    images = images,
                    following = state.following,
                    followBusy = state.followBusy,
                    openLink = openLink,
                    onRetryContent = { vm.refreshContentForUnlock() },
                    onHiddenAction = onHiddenAction,
                    priceFallback = priceFallback,
                    onFollowClick = { gate { vm.toggleFollow() } },
                    onImageClick = { index -> viewerIndex = index },
                    showAuthor = showAuthor,
                    blocks = readerBlocks,
                    lineScale = readerLineScale,
                )
                if (post.canEssence || post.canTopping) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = McmSpace.gutter, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (post.canEssence) {
                            Text(
                                text = if (post.isEssence) "取消精华" else "设为精华",
                                fontSize = McmFont.f12,
                                color = McmColors.brandTextOnSoft,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft)
                                    .clickable {
                                        scope.launch {
                                            try {
                                                val msg = ReaderApi.moderatePost(post.id, "essence", post.isEssence)
                                                toast.show(msg)
                                                vm.refreshContentForUnlock()
                                            } catch (e: Exception) {
                                                toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        if (post.canTopping) {
                            Text(
                                text = if (post.isTopping) "取消置顶" else "置顶",
                                fontSize = McmFont.f12,
                                color = McmColors.brandTextOnSoft,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft)
                                    .clickable {
                                        scope.launch {
                                            try {
                                                val msg = ReaderApi.moderatePost(post.id, "topping", post.isTopping)
                                                toast.show(msg)
                                                vm.refreshContentForUnlock()
                                            } catch (e: Exception) {
                                                toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        if (post.canLock) {
                            Text(
                                text = if (post.isLocked) "开启评论" else "关闭评论",
                                fontSize = McmFont.f12,
                                color = McmColors.brandTextOnSoft,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft)
                                    .clickable {
                                        scope.launch {
                                            try {
                                                val msg = ReaderApi.moderatePost(post.id, "comments", post.isLocked)
                                                toast.show(msg)
                                                vm.refreshContentForUnlock()
                                            } catch (e: Exception) {
                                                toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
                                            }
                                        }
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // 自有特色：资源信息卡片（标题/版本/平台/下载方式）；非资源帖不显示
            post.resource?.let { res ->
                item(key = "resource") {
                    ReaderResourceSection(post = post, res = res)
                }
            }

            // 投票：get_post.vote（主题投票帖），App 内直接投并展示票数/百分比
            post.vote?.let { v ->
                item(key = "vote") {
                    ReaderVoteSection(
                        postId = post.id,
                        initial = v,
                        loggedIn = loggedIn,
                        requireLogin = requireLogin,
                    )
                }
            }

            // 相关推荐（详情页 DIY 区块）：数据源由后台「相关推荐数据源」决定（同分类/最新/最热），
            // 插件 get_post.related[] 下发卡片字段；受 readerBlocks 开关与顺序配置控制。
            if ("related" in readerBlocks) {
                item(key = "related") {
                    ReaderRelatedBlock(
                        raw = post.raw,
                        onOpen = { rid ->
                            if (rid > 0L) nav.push("帖子详情") { ReaderScreen.Open(postId = rid) }
                        },
                    )
                }
            }

            // 文章附件下载：get_post.attachments[]（主题附件 meta），受 mods.attachment 控制；点击用系统下载打开下载链接
            if (cfg.mods.attachment && post.attachments.isNotEmpty()) {
                item(key = "attachments") {
                    ReaderAttachments(attachments = post.attachments, onDownload = { att -> openLink(att.url) })
                }
            }

            // 内容评分（顶/踩）与举报入口：正文之后、评论区之前，由插件「功能模块开关」mods.score / mods.report 控制
            if (post.canEdit || cfg.mods.score || cfg.mods.report || cfg.mods.poster || post.url.isNotBlank() || (cfg.mods.toc && tocSections.isNotEmpty())) {
                item(key = "score_report") {
                    var showReport by remember(post.id) { mutableStateOf(false) }
                    LaunchedEffect(showReport) { if (showReport) vm.loadReportReasons() }
                    ReaderScoreReportRow(
                        score = post.score,
                        mine = post.scoreMine,
                        busy = state.scoreBusy,
                        showScore = cfg.mods.score,
                        showReport = cfg.mods.report,
                        showPoster = cfg.mods.poster,
                        showToc = cfg.mods.toc && tocSections.isNotEmpty(),
                        showEdit = post.canEdit,
                        showShare = post.url.isNotBlank(),
                        onShare = {
                            runCatching {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, post.title)
                                    putExtra(Intent.EXTRA_TEXT, post.title + "\n" + post.url)
                                }
                                context.startActivity(Intent.createChooser(send, "分享"))
                            }.onFailure { toast.show("无法打开分享") }
                        },
                        onScore = { dir -> if (!loggedIn) requireLogin() else vm.score(dir) },
                        onReport = { if (!loggedIn) requireLogin() else showReport = true },
                        onPoster = { nav.push("分享长图") { PosterScreen(postId = post.id) } },
                        onToc = { tocOpen = true },
                        onEdit = { nav.push("编辑内容") { PublishScreen(editId = post.id) } },
                    )
                    if (showReport) {
                        ReportDialog(
                            reasons = state.reportReasons,
                            busy = state.reportBusy,
                            onDismiss = { showReport = false },
                            onSubmit = { reason, desc ->
                                vm.submitReport(reason, desc) { showReport = false }
                            },
                        )
                    }
                    if (tocOpen) {
                        TocDialog(
                            sections = tocSections,
                            onDismiss = { tocOpen = false },
                            onPick = { sec ->
                                tocOpen = false
                                tocSection = sec
                            },
                        )
                    }
                    tocSection?.let { sec ->
                        SectionDialog(section = sec, onDismiss = { tocSection = null })
                    }
                }
            }

            if (showComments) {
            item(key = "comments-title") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = McmSpace.gutter,
                            end = McmSpace.gutter,
                            top = McmSpace.s5,
                            bottom = McmSpace.s2,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "共 $shownCommentCount 条评论",
                        fontSize = McmFont.f16,
                        fontWeight = FontWeight.Bold,
                        color = McmColors.text,
                        modifier = Modifier.weight(1f),
                    )
                    val hot = state.commentSort == "hot"
                    Text(
                        text = if (hot) "最热" else "最新",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable(role = Role.Button) {
                                vm.setCommentSort(if (hot) "new" else "hot")
                            }
                            .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }

            if (!loggedIn) {
                item(key = "comments-login") {
                    GuestCommentBar(onClick = requireLogin)
                }
            }

            when {
                state.commentsLoading && state.comments.isEmpty() -> item(key = "comments-loading") {
                    CommentHint(text = "评论加载中…", loading = true)
                }

                state.commentsError != null && state.comments.isEmpty() -> item(key = "comments-error") {
                    CommentError(message = state.commentsError, onRetry = vm::retryComments)
                }

                state.comments.isEmpty() -> item(key = "comments-empty") {
                    CommentHint(text = "还没有评论，抢个沙发", loading = false)
                }

                else -> {
                    if (state.commentsError != null) {
                        item(key = "comments-error-inline") {
                            CommentError(message = state.commentsError, onRetry = vm::retryComments)
                        }
                    }
                    items(
                        items = commentRows,
                        key = { item ->
                            when (item) {
                                is CommentRowItem.Item -> "c-${item.comment.id}"
                                is CommentRowItem.More -> "more-${item.rootId}"
                            }
                        },
                    ) { item ->
                        when (item) {
                            is CommentRowItem.Item -> CommentRow(
                                comment = item.comment,
                                parentName = nameById[item.comment.parent],
                                onReply = { replyTo(item.comment) },
                                onDelete = { pendingDelete = item.comment },
                                onLike = { gate { vm.toggleCommentLike(item.comment) } },
                                onAdopt = {
                                    gate {
                                        scope.launch {
                                            try {
                                                val msg = ReaderApi.adoptAnswer(item.comment.id)
                                                toast.show(msg)
                                                vm.retryComments()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (e: Exception) {
                                                toast.show(e.message?.takeIf { it.isNotBlank() } ?: "采纳失败")
                                            }
                                        }
                                    }
                                },
                            )
                            is CommentRowItem.More -> CommentMoreRow(
                                remaining = item.remaining,
                                expanded = item.rootId in expandedThreads,
                                onToggle = {
                                    expandedThreads = if (item.rootId in expandedThreads) {
                                        expandedThreads - item.rootId
                                    } else {
                                        expandedThreads + item.rootId
                                    }
                                },
                            )
                        }
                    }
                    if (state.commentsHasMore) {
                        item(key = "comments-more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (state.loadingMoreComments) "加载中…" else "加载更多评论",
                                    fontSize = McmFont.f13,
                                    color = McmColors.brand,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .clickable(enabled = !state.loadingMoreComments) { vm.loadMoreComments() }
                                        .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                )
                            }
                        }
                    }
                }
            }
            }
        }

        // ── 底部固定区：操作栏（说点什么… + 心/星/评论）与输入条二选一 ──
        if (composerOpen && loggedIn) {
            CommentComposer(
                state = state,
                focusSignal = focusTick,
                onDraftChange = vm::onDraftChange,
                onSend = vm::sendComment,
                onCancelReply = { vm.setReplyTarget(null) },
            )
        } else {
            ReaderBottomBar(
                liked = state.liked,
                likeCount = post.likes,
                faved = state.faved,
                favCount = post.fav,
                commentCount = shownCommentCount,
                likeEnabled = !state.likeBusy,
                favEnabled = !state.favBusy,
                onLike = { gate { vm.toggleLike() } },
                onFavorite = { gate { vm.toggleFavorite() } },
                onComment = scrollToComments,
                onSaySomething = openComposer,
                showLike = showLikeBar,
                showFav = showFavBar,
                showComment = showCommentBar,
                showSay = showSayBar,
                primaryLabel = if (payLocked || post.isLocked) "解锁" else null,
                onPrimary = if (payLocked || post.isLocked) ({ onHiddenAction(HiddenAction.Purchase) }) else null,
                showReward = cfg.postRewards,
                onReward = {
                    scope.launch {
                        try {
                            rewardInfo = ProfileApi.postRewards(post.id)
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "获取打赏信息失败" } ?: "获取打赏信息失败")
                        }
                    }
                },
            )
        }
    }

    rewardInfo?.let { r ->
        AlertDialog(
            onDismissRequest = { rewardInfo = null },
            title = { Text(r.text.ifBlank { "赞赏" }) },
            text = {
                if (!r.enabled) {
                    Text("作者暂未配置收款码", fontSize = McmFont.f13, color = McmColors.text3)
                } else {
                    Column {
                        if (r.author.isNotBlank()) Text("请作者喝杯咖啡 · ${r.author}", fontSize = McmFont.f12, color = McmColors.text3)
                        Spacer(Modifier.height(8.dp))
                        if (r.wechat.isNotBlank()) {
                            Text("微信", fontSize = McmFont.f12, color = McmColors.text2)
                            McmImage(model = r.wechat, contentDescription = "微信赞赏码", modifier = Modifier.fillMaxWidth().height(220.dp), background = McmColors.bg2)
                            Spacer(Modifier.height(8.dp))
                        }
                        if (r.alipay.isNotBlank()) {
                            Text("支付宝", fontSize = McmFont.f12, color = McmColors.text2)
                            McmImage(model = r.alipay, contentDescription = "支付宝赞赏码", modifier = Modifier.fillMaxWidth().height(220.dp), background = McmColors.bg2)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { rewardInfo = null }) { Text("关闭", color = McmColors.brand) } },
        )
    }

    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("删除评论", fontSize = McmFont.f16, fontWeight = FontWeight.Bold) },
            text = { Text("删除这条评论？", fontSize = McmFont.f14, color = McmColors.text2) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    vm.deleteComment(target.id)
                }) {
                    Text("删除", color = McmColors.brand, fontSize = McmFont.f14)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消", color = McmColors.text3, fontSize = McmFont.f14)
                }
            },
            containerColor = McmColors.bg,
        )
    }

    viewerIndex?.let { index ->
        ReaderImageViewer(
            images = images,
            initialIndex = index,
            onDismiss = { viewerIndex = null },
        )
    }
}

/** 帖子头部：沉浸式图片轮播 → 作者行（头像/昵称/关注）→ 标题 → 正文 → 时间/分类话题。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PostSection(
    post: ReaderPost,
    category: String,
    images: List<String>,
    following: Boolean,
    followBusy: Boolean,
    onRetryContent: () -> Unit,
    openLink: (String) -> Unit,
    onHiddenAction: (HiddenAction) -> Unit,
    priceFallback: String?,
    onFollowClick: () -> Unit,
    onImageClick: (Int) -> Unit,
    showAuthor: Boolean = true,
    blocks: List<String> = listOf("author", "meta", "tags", "comments"),
    lineScale: Float = 1f,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // 顶部：沉浸式图片轮播（全宽，高度随图片真实比例）
        if (images.isNotEmpty()) {
            ReaderGallery(images = images, onImageClick = onImageClick)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(top = McmSpace.s3),
        ) {
            // 作者行（小红书：图片下第一行就是作者 + 关注）—— 放在标题上方
            val nav = LocalMcmNavigator.current
            if (showAuthor) Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmPressable(
                    onClick = { nav.push("作者主页") { AuthorScreen.Open(uid = post.authorId.toInt()) } },
                    modifier = Modifier.weight(1f),
                    enabled = post.authorId > 0,
                    shape = RoundedCornerShape(McmRadius.sm),
                    disabledAlpha = 1f,
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                    McmAvatar(url = post.avatar, name = post.user, size = 36.dp)
                    Spacer(Modifier.width(McmSpace.s2))
                    Text(
                        text = post.user.ifBlank { "匿名用户" },
                        fontSize = McmFont.noteTitle,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (post.authorAuth) {
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "✓ 认证",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.brandTextOnSoft,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brandSoft)
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                    if (post.medalIcon.isNotBlank()) {
                        Spacer(Modifier.width(4.dp))
                        McmImage(
                            model = post.medalIcon,
                            contentDescription = "勋章 ${post.medalName}",
                            modifier = Modifier.size(16.dp),
                            shape = CircleShape,
                            background = McmColors.bg2,
                        )
                    }
                    }
                }
                if (post.authorId > 0) {
                    Spacer(Modifier.width(McmSpace.s2))
                    ReaderFollowButton(
                        following = following,
                        enabled = !followBusy,
                        onClick = onFollowClick,
                    )
                }
            }

            Spacer(Modifier.height(McmSpace.s3))

            // 主标题 20sp/700 两行省略（模板 B 详情型）
            Text(
                text = post.title.ifBlank { "（无标题）" },
                fontSize = McmFont.f20,
                lineHeight = McmFont.f20 * 1.45f,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // 文章内嵌连续剧/短剧：播放器 + 选集 + 下一集
            // 注意：文章没有视频时不显示任何播放器区域（video 为 null 时解析层已归一为空串）
            val hasVideo = post.videoUrl.isNotBlank() && !post.videoUrl.equals("null", ignoreCase = true)
            if (post.episodes.isNotEmpty() || hasVideo) {
                Spacer(Modifier.height(10.dp))
                ReaderEpisodePlayer(episodes = post.episodes, fallbackUrl = post.videoUrl)
                Spacer(Modifier.height(10.dp))
            }

            Spacer(Modifier.height(10.dp))

            // 正文（保留现有 PostContent 渲染）
            if (hasReadableContent(post.content)) {
                PostContent(
                    html = post.content,
                    modifier = Modifier.fillMaxWidth(),
                    onLinkClick = openLink,
                    onHiddenAction = onHiddenAction,
                    fallbackPrice = priceFallback,
                    lineScale = lineScale,
                    hideVideo = post.episodes.isNotEmpty(),
                )
                if (post.copyright.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "© 版权声明\n${post.copyright}",
                        fontSize = McmFont.f11,
                        lineHeight = 17.sp,
                        color = McmColors.text4,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(McmColors.bg2).padding(10.dp),
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = McmSpace.s5),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "正文为空，可能是付费或需登录后查看",
                        fontSize = McmFont.f14,
                        color = McmColors.text3,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    TextButton(onClick = onRetryContent) {
                        Text("重新加载正文", fontSize = McmFont.f13, color = McmColors.brand)
                    }
                }
            }

            // 时间 / 分类话题：按后台 readerBlocks 的 sortable 顺序渲染（meta / tags 可互换次序）
            val hashtags = readerHashtags(post)
            for (bk in blocks) {
                when (bk) {
                    "meta" -> {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = buildString {
                                if (post.time.isNotBlank()) {
                                    append(post.time)
                                    append("  ·  ")
                                }
                                append(post.views)
                                append(" 阅读")
                            },
                            fontSize = McmFont.f12,
                            color = McmColors.text4,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    "tags" -> if (category.isNotBlank() || hashtags.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = McmSpace.s2),
                            horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (category.isNotBlank()) CategoryChip(category)
                            hashtags.forEach { tag ->
                                McmPressable(
                                    onClick = { nav.push("搜索") { SearchScreen.Open(initialKeyword = tag) } },
                                    shape = RoundedCornerShape(McmRadius.xs),
                                ) {
                                    Text(
                                        text = "#$tag#",
                                        fontSize = McmFont.f13,
                                        fontWeight = FontWeight.Medium,
                                        color = McmColors.brand,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(McmSpace.s4))
            DividerLine()
        }
    }
}

/** 投票卡片：单选/多选/双选 PK；未投票可选，投票后展示票数/百分比；登录校验由调用方提供。 */
@Composable
private fun ReaderVoteSection(
    postId: Long,
    initial: ReaderVote,
    loggedIn: Boolean,
    requireLogin: () -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var vote by remember(postId, initial) { mutableStateOf(initial) }
    var picked by remember(postId) { mutableStateOf(setOf<Int>()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val voted = vote.mine
    val multi = vote.type == "multiple"
    val typeLabel = when (vote.type) {
        "multiple" -> "多选"
        "pk" -> "双选 PK"
        else -> "单选"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter)
            .padding(top = McmSpace.s4),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg2)
                .padding(McmSpace.s3),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = vote.title.ifBlank { "投票" },
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = typeLabel,
                    fontSize = McmFont.f11,
                    color = McmColors.brandTextOnSoft,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .background(McmColors.brandSoft)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
            vote.options.forEachIndexed { index, label ->
                val count = vote.counts.getOrElse(index) { 0 }
                val fraction = if (vote.all > 0) count.toFloat() / vote.all else 0f
                val selected = index in picked
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(McmColors.bg)
                        .clickable(enabled = !voted && !busy) {
                            if (!loggedIn) {
                                requireLogin()
                            } else {
                                picked = if (multi) {
                                    if (selected) picked - index else picked + index
                                } else {
                                    setOf(index)
                                }
                                error = null
                            }
                        },
                ) {
                    if (voted) {
                        Box(
                            Modifier
                                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                                .fillMaxHeight()
                                .background(McmColors.brandSoft),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = (if (!voted && selected) "✓ " else "") + label.ifBlank { "选项 ${index + 1}" },
                            fontSize = McmFont.f13,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) McmColors.brandTextOnSoft else McmColors.text,
                            modifier = Modifier.weight(1f),
                        )
                        if (voted) {
                            Text(
                                text = "$count 票 · ${(fraction * 100).toInt()}%",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                        } else if (selected) {
                            Text("已选", fontSize = McmFont.f11, color = McmColors.brandTextOnSoft)
                        }
                    }
                }
            }
            if (voted) {
                Text(
                    text = "已参与 · ${vote.users} 人投票",
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                )
            } else {
                error?.let {
                    Text(it, fontSize = McmFont.f12, color = McmColors.brand)
                }
                Button(
                    onClick = {
                        if (!loggedIn) {
                            requireLogin()
                            return@Button
                        }
                        busy = true
                        error = null
                        scope.launch {
                            try {
                                val upd = ReaderApi.submitVote(postId, picked.sorted())
                                vote = vote.copy(
                                    counts = vote.options.indices.map { i -> upd.counts.getOrElse(i) { 0 } },
                                    all = upd.all,
                                    users = upd.users,
                                    mine = true,
                                )
                                if (upd.mineIndices.isNotEmpty()) picked = upd.mineIndices.toSet()
                                toast.show(upd.msg.ifBlank { "投票成功" })
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                error = e.message?.takeIf { it.isNotBlank() } ?: "投票失败"
                            } finally {
                                busy = false
                            }
                        }
                    },
                    enabled = picked.isNotEmpty() && !busy,
                    shape = RoundedCornerShape(McmRadius.full),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brandOnWhite,
                        contentColor = McmColors.onBrand,
                        disabledContainerColor = McmColors.bg3,
                        disabledContentColor = McmColors.text4,
                    ),
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.fillMaxWidth().height(40.dp),
                ) { Text(if (busy) "提交中…" else "投票", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold) }
                Text(
                    text = if (multi) "可多选，提交后不可修改" else "单选，提交后不可修改",
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                )
            }
        }
    }
}

/** 资源信息卡片：版本/平台/大小/类型/更新日志 + 下载方式按钮（点击走资源下载接口计数并复制提取码）。 */
@Composable
private fun ReaderResourceSection(post: ReaderPost, res: ResourceInfo) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val shape = RoundedCornerShape(McmRadius.md)

    fun openLink(index: Int) {
        scope.launch {
            try {
                val dl = ResourceApi.download(post.id, index)
                if (dl.url.isBlank()) {
                    toast.show("下载链接不存在")
                    return@launch
                }
                if (dl.code.isNotBlank()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    runCatching {
                        cm?.setPrimaryClip(ClipData.newPlainText("提取码", dl.code))
                    }
                    toast.show("提取码已复制：${dl.code}")
                }
                runCatching { uriHandler.openUri(dl.url) }
                    .onFailure { toast.show("无法打开下载链接") }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.takeIf { it.isNotBlank() } ?: "获取下载链接失败")
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter)
            .padding(top = McmSpace.s4),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(McmColors.bg2)
                .padding(McmSpace.s3),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "资源信息",
                    fontSize = McmFont.f15,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    modifier = Modifier.weight(1f),
                )
                if (res.downloadCount > 0) {
                    Text(
                        text = "已下载 ${res.downloadCount} 次",
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                    )
                }
            }
            val chips = listOf(
                res.type.takeIf { it.isNotBlank() }?.let { "类型：$it" },
                res.version.takeIf { it.isNotBlank() }?.let { "版本：$it" },
                res.platform.takeIf { it.isNotBlank() }?.let { "平台：$it" },
                res.size.takeIf { it.isNotBlank() }?.let { "大小：$it" },
            ).filterNotNull()
            if (chips.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    chips.forEach { c ->
                        Text(
                            text = c,
                            fontSize = McmFont.f12,
                            color = McmColors.text2,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.xs))
                                .background(McmColors.bg)
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }
            if (res.changelog.isNotBlank()) {
                Text(
                    text = "更新日志\n${res.changelog}",
                    fontSize = McmFont.f12,
                    lineHeight = McmFont.f12 * 1.6f,
                    color = McmColors.text2,
                )
            }
            if (res.locked) {
                Text(
                    text = "该资源需购买后下载，请先解锁内容",
                    fontSize = McmFont.f12,
                    color = McmColors.brand,
                )
            } else if (res.links.isEmpty()) {
                Text(
                    text = "作者暂未填写下载方式",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                )
            } else {
                res.links.forEachIndexed { idx, link ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .background(McmColors.brandOnWhite)
                            .clickable { openLink(idx) }
                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = link.name.ifBlank { "下载" },
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.onBrand,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (link.code.isNotBlank()) "复制提取码并打开" else "立即下载",
                            fontSize = McmFont.f12,
                            color = McmColors.onBrand,
                        )
                    }
                }
            }
        }
    }
}

/** 相关推荐卡片（详情页区块）：读取 get_post.related[] 的 id/title/thumb/cover/user/views。 */
@Composable
private fun ReaderRelatedBlock(
    raw: JSONObject,
    onOpen: (Long) -> Unit,
) {
    val arr = raw.optJSONArray("related") ?: return
    if (arr.length() == 0) return
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter)
            .padding(top = McmSpace.s4),
    ) {
        Text(
            text = "相关推荐",
            fontSize = McmFont.f15,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optLong("id", 0L)
            val title = o.optString("title", "").ifBlank { "（无标题）" }
            val thumb = o.optString("thumb", "").ifBlank { o.optString("cover", "") }
            val user = o.optString("user", "")
            val views = o.optInt("views", 0)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = McmSpace.s2)
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .clickable(enabled = id > 0L) { onOpen(id) }
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (thumb.isNotBlank()) {
                    McmImage(
                        model = thumb,
                        contentDescription = title,
                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(McmRadius.sm)),
                        background = McmColors.bg3,
                    )
                    Spacer(Modifier.width(McmSpace.s3))
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = McmFont.f14,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.text,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = listOf(user, "$views 阅读").filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = McmFont.f12,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        DividerLine()
    }
}

/**
 * 关注按钮：未关注为品牌红实心胶囊，已关注为浅灰胶囊。
 * 关注接口在 ViewModel.toggleFollow()，这里只负责展示与点击。
 */
@Composable
private fun ReaderFollowButton(
    following: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(McmRadius.full),
        disabledAlpha = 1f,
    ) {
        Text(
            text = if (following) "已关注" else "关注",
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(if (following) McmColors.bg2 else McmColors.brandOnWhite)
                .padding(horizontal = 14.dp, vertical = 6.dp),
            fontSize = McmFont.f13,
            fontWeight = FontWeight.SemiBold,
            color = if (following) McmColors.text3 else McmColors.onBrand,
            maxLines = 1,
        )
    }
}

/** 分类以外的标签：论坛类型（问答/投票）、精华，以及后端若下发的 tags/topics。 */
private fun readerHashtags(post: ReaderPost): List<String> {
    val out = ArrayList<String>()
    post.forum?.let { forum ->
        when (forum.bbsType) {
            "question" -> out.add("问答")
            "vote" -> out.add("投票")
        }
        if (forum.essence) out.add("精华")
    }
    val raw = post.raw
    listOf("tags", "topics", "tag_list", "topic_list").forEach { key ->
        val arr = raw.optJSONArray(key) ?: return@forEach
        for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            val s = when (v) {
                is String -> v
                is org.json.JSONObject -> v.optString("name").ifBlank { v.optString("title") }
                else -> ""
            }
            if (s.isNotBlank()) out.add(s)
        }
    }
    raw.optString("topic").takeIf { it.isNotBlank() }?.let { out.add(it) }
    return out
        .map { it.trim().trim('#', '＃').trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

/**
 * 底部固定操作栏（小红书式）：
 *   [ 说点什么… ]   ♥ 赞   ★ 藏   💬 评论
 * 点赞/收藏仍走原来的 vm.toggleLike / toggleFavorite（登录校验、忙碌态、回滚都在 ViewModel 里），
 * 这里只是换了个位置和样式；激活态图标变实心 + 品牌红。
 */
@Composable
internal fun ReaderBottomBar(
    liked: Boolean,
    likeCount: Int,
    faved: Boolean,
    favCount: Int,
    commentCount: Int,
    likeEnabled: Boolean,
    favEnabled: Boolean,
    onLike: () -> Unit,
    onFavorite: () -> Unit,
    onComment: () -> Unit,
    onSaySomething: () -> Unit,
    showLike: Boolean = true,
    showFav: Boolean = true,
    showComment: Boolean = true,
    showSay: Boolean = true,
    showReward: Boolean = false,
    onReward: () -> Unit = {},
    /** 模板 B：右侧唯一主按钮（如付费锁定时的「解锁」）；非空时不显示「说点什么」输入条。 */
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
) {
    val cfg by AppConfig.state.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        DividerLine()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .padding(horizontal = McmSpace.s3, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 更细的浅灰胶囊：只留提示文字，不加前导图标（McmPressable 提供 48dp 热区与 ripple）
            if (primaryLabel == null) if (showSay) McmPressable(
                onClick = onSaySomething,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(McmRadius.full),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.bg2)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = cfg.commentPlaceholder.ifBlank { "说点什么…" },
                        fontSize = McmFont.f13,
                        color = McmColors.text4,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(McmSpace.s1))
            if (showLike) McmLikeButton(
                liked = liked,
                count = likeCount,
                onClick = onLike,
                enabled = likeEnabled,
                icon = ReaderIcons.Like,
                activeIcon = ReaderIcons.LikeFilled,
                tint = if (liked) McmColors.brand else McmColors.text2,
                countColor = if (liked) McmColors.brand else McmColors.text3,
                countTextSize = McmFont.f12,
                iconSize = 22.dp,
                iconCountGap = 3.dp,
                contentDescription = if (liked) "取消点赞" else "点赞",
                stateDescription = if (liked) "已点赞" else "未点赞",
                formatCount = { compactCount(it) },
            )
            if (showFav) McmLikeButton(
                liked = faved,
                count = favCount,
                onClick = onFavorite,
                enabled = favEnabled,
                icon = ReaderIcons.Star,
                activeIcon = ReaderIcons.StarFilled,
                tint = if (faved) McmColors.brand else McmColors.text2,
                countColor = if (faved) McmColors.brand else McmColors.text3,
                countTextSize = McmFont.f12,
                iconSize = 22.dp,
                iconCountGap = 3.dp,
                contentDescription = if (faved) "取消收藏" else "收藏",
                stateDescription = if (faved) "已收藏" else "未收藏",
                formatCount = { compactCount(it) },
            )
            if (showComment) ReaderBarAction(
                icon = ReaderIcons.Comment,
                activeIcon = null,
                count = commentCount,
                active = false,
                enabled = true,
                label = "查看评论",
                onClick = onComment,
            )
            if (showReward) ReaderBarAction(
                icon = McmIcons.Gift,
                activeIcon = null,
                count = 0,
                active = false,
                enabled = true,
                label = "赞赏",
                onClick = onReward,
            )
            if (primaryLabel != null && onPrimary != null) {
                Spacer(Modifier.width(McmSpace.s2))
                McmLoadingButton(
                    text = primaryLabel,
                    loading = false,
                    onClick = onPrimary,
                    modifier = Modifier.height(40.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun ReaderBarAction(
    icon: ImageVector,
    activeIcon: ImageVector?,
    count: Int,
    active: Boolean,
    enabled: Boolean,
    label: String,
    onClick: () -> Unit,
) {
    val iconScale by animateFloatAsState(
        targetValue = if (active) 1.12f else 1f,
        label = "readerBarIconScale",
    )
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.height(48.dp),
        shape = RoundedCornerShape(McmRadius.full),
        disabledAlpha = 1f,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = McmSpace.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (active && activeIcon != null) activeIcon else icon,
                contentDescription = label,
                tint = if (active) McmColors.brand else McmColors.text2,
                modifier = Modifier
                    .size(22.dp)
                    .scale(iconScale),
            )
            Spacer(Modifier.width(3.dp))
            Text(
                text = compactCount(count),
                fontSize = McmFont.f12,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                color = if (active) McmColors.brand else McmColors.text3,
                maxLines = 1,
            )
        }
    }
}

/** 底部固定评论输入条：品牌红发送按钮、禁用态灰；回复目标显示在输入框上方。 */
@Composable
private fun CommentComposer(
    state: ReaderUiState,
    focusSignal: Int,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onCancelReply: () -> Unit,
) {
    val cfg by AppConfig.state.collectAsState()
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var uploadingImg by remember { mutableStateOf(false) }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !uploadingImg) {
            uploadingImg = true
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException("读取图片失败")
                    if (bytes.size > 8 * 1024 * 1024) throw IllegalStateException("图片不能超过 8MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = if (mime.contains("png", true)) "png" else "jpg"
                    val up = ProfileApi.uploadImage(bytes, "comment_${System.currentTimeMillis()}.$ext", mime)
                    if (up.url.isNotBlank()) onDraftChange(state.draft + " <img src=\"${up.url}\" /> ")
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "上传失败" } ?: "上传失败")
                } finally {
                    uploadingImg = false
                }
            }
        }
    }
    val focusRequester = remember { FocusRequester() }
    // 打开输入条 / 点回复后 focusSignal 变化，此时输入框已进入组合树，可以安全抢焦点
    LaunchedEffect(focusSignal) {
        if (focusSignal > 0) {
            runCatching { focusRequester.requestFocus() }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        DividerLine()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.gutter)
                .padding(vertical = McmSpace.s2),
        ) {
            state.replyTo?.let { target ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = McmSpace.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "回复 @${target.user.ifBlank { "匿名用户" }}",
                        fontSize = McmFont.f12,
                        color = McmColors.brand,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "取消",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable(onClick = onCancelReply)
                            .padding(McmSpace.s1),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = McmSpace.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("😀", "😂", "😍", "🤔", "👍", "👎", "❤️", "🔥", "🎉", "🙏").forEach { e ->
                    Text(
                        text = e,
                        fontSize = 20.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable { onDraftChange(state.draft + e) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (cfg.commentImages) {
                    Text(
                        text = if (uploadingImg) "上传中…" else "图片",
                        fontSize = 12.sp,
                        color = McmColors.brand,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable(enabled = !uploadingImg) { imgPicker.launch("image/*") }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp, max = 112.dp)
                        .clip(RoundedCornerShape(McmRadius.xl))
                        .background(McmColors.bg2),
                ) {
                    BasicTextField(
                        value = state.draft,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        textStyle = TextStyle(
                            fontSize = McmFont.f14,
                            lineHeight = McmFont.f14 * 1.4f,
                            color = McmColors.text,
                        ),
                        cursorBrush = SolidColor(McmColors.brand),
                        maxLines = 4,
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 9.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (state.draft.isEmpty()) {
                                    Text(
                                        text = cfg.commentPlaceholder.ifBlank { "说点什么…" },
                                        fontSize = McmFont.f14,
                                        color = McmColors.text4,
                                    )
                                }
                                innerTextField()
                            }
                        },
                    )
                }
                Spacer(Modifier.width(McmSpace.s2))
                Button(
                    onClick = onSend,
                    enabled = state.draft.isNotBlank() && !state.sending,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(McmRadius.full),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = McmColors.brandOnWhite,
                        contentColor = McmColors.onBrand,
                        disabledContainerColor = McmColors.bg3,
                        disabledContentColor = McmColors.text4,
                    ),
                ) {
                    if (state.sending) {
                        CircularProgressIndicator(
                            color = McmColors.onBrand,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Text("发送", fontSize = McmFont.f14, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }
}

/** 游客评论区顶部的登录提示条，点击走宿主登录拦截。 */
@Composable
private fun GuestCommentBar(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s1)
            .clip(RoundedCornerShape(McmRadius.lg))
            .background(McmColors.bg2)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "登录后参与评论",
            fontSize = McmFont.f14,
            color = McmColors.text4,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "去登录",
            fontSize = McmFont.f13,
            color = McmColors.brand,
        )
    }
}

@Composable
internal fun CommentRow(
    comment: ReaderComment,
    parentName: String?,
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onLike: () -> Unit,
    onAdopt: () -> Unit,
) {
    val isReply = comment.parent != 0L
    var viewerImages by remember(comment.id) { mutableStateOf<List<String>?>(null) }
    var viewerIndex by remember(comment.id) { mutableStateOf(0) }
    val openImageViewer: (List<String>, Int) -> Unit = { images, index ->
        if (images.isNotEmpty()) {
            viewerImages = images
            viewerIndex = index
        }
    }
    // 0.6：评论卡 = 白底 + 12 圆角 + 1px line2 描边（页面 bg2 上浮起）
    val cardShape = RoundedCornerShape(McmRadius.md)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s1)
            .clip(cardShape)
            .background(McmColors.bg)
            .border(0.5.dp, McmColors.line, cardShape),
    ) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s3)
            .padding(
                start = if (isReply) 34.dp else 0.dp,
                top = if (isReply) 3.dp else McmSpace.s2,
                bottom = McmSpace.s2,
            ),
    ) {
        McmAvatar(
            url = comment.avatar,
            name = comment.user,
            size = if (isReply) 22.dp else 28.dp,
        )
        Spacer(Modifier.width(McmSpace.s2))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = comment.user.ifBlank { "匿名用户" },
                    fontSize = McmFont.f12,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (comment.medalIcon.isNotBlank()) {
                    Spacer(Modifier.width(4.dp))
                    McmImage(
                        model = comment.medalIcon,
                        contentDescription = "勋章 ${comment.medalName}",
                        modifier = Modifier.size(14.dp),
                        shape = CircleShape,
                        background = McmColors.bg2,
                    )
                }
                if (comment.topping) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "置顶",
                        fontSize = McmFont.f10,
                        lineHeight = McmFont.f10 * 1.3f,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.accentOrange,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.accentOrange.copy(alpha = 0.12f))
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (comment.isAuthor) {
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "作者",
                        fontSize = McmFont.f10,
                        lineHeight = McmFont.f10 * 1.3f,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.brandTextOnSoft,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
                if (comment.adopted) {
                    Spacer(Modifier.width(McmSpace.s2))
                    Text(
                        text = "✓ 已采纳",
                        fontSize = McmFont.f11,
                        color = McmColors.accentGreen,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.height(3.dp))

            if (isReply) {
                // 子回复：缩进 + 浅灰圆角气泡，回复对象在正文上方单独一行
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(McmColors.bg2)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (!parentName.isNullOrBlank()) {
                        Text(
                            text = "回复 @$parentName：",
                            fontSize = McmFont.f14,
                            lineHeight = McmFont.f14 * 1.5f,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.brand,
                        )
                    }
                    HtmlContent(
                        html = comment.content,
                        modifier = Modifier.fillMaxWidth(),
                        textColor = McmColors.text,
                        fontSize = McmFont.f14,
                        lineHeightMultiplier = 1.5f,
                        onImageClick = openImageViewer,
                    )
                }
            } else {
                HtmlContent(
                    html = comment.content,
                    modifier = Modifier.fillMaxWidth(),
                    textColor = McmColors.text,
                    fontSize = McmFont.f14,
                    lineHeightMultiplier = 1.5f,
                    onImageClick = openImageViewer,
                )
            }

            // 时间在左；点赞、回复、删除在右
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = McmSpace.s1),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (comment.time.isNotBlank()) {
                    Text(
                        text = comment.time,
                        fontSize = McmFont.f11,
                        color = McmColors.text4,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .clickable(role = Role.Button, onClick = onLike)
                        .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (comment.liked) ReaderIcons.LikeFilled else ReaderIcons.Like,
                        contentDescription = if (comment.liked) "取消评论点赞" else "评论点赞",
                        tint = if (comment.liked) McmColors.brand else McmColors.text4,
                        modifier = Modifier.size(14.dp),
                    )
                    if (comment.likes > 0) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = comment.likes.toString(),
                            fontSize = McmFont.f11,
                            color = if (comment.liked) McmColors.brand else McmColors.text4,
                            maxLines = 1,
                        )
                    }
                }
                Text(
                    text = "回复",
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .clickable(role = Role.Button, onClick = onReply)
                        .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                )
                if (comment.canAdopt && !comment.adopted) {
                    Text(
                        text = "采纳",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.Medium,
                        color = McmColors.brand,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable(role = Role.Button, onClick = onAdopt)
                            .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
                if (comment.mine) {
                    Text(
                        text = "删除",
                        fontSize = McmFont.f12,
                        color = McmColors.text4,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .clickable(role = Role.Button, onClick = onDelete)
                            .padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }
        }
    }
    viewerImages?.let { images ->
        ReaderImageViewer(
            images = images,
            initialIndex = viewerIndex,
            onDismiss = { viewerImages = null },
        )
    }
    }
}

@Composable
private fun CommentHint(text: String, loading: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s6),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = McmColors.brand,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(McmSpace.s2))
        }
        Text(text = text, fontSize = McmFont.f13, color = McmColors.text4)
    }
}

@Composable
private fun CommentError(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message.ifBlank { "评论加载失败" },
            fontSize = McmFont.f13,
            color = McmColors.text2,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(McmSpace.s1))
        TextButton(onClick = onRetry) {
            Text("重试", fontSize = McmFont.f13, color = McmColors.brand)
        }
    }
}

@Composable
private fun DividerLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(McmColors.line),
    )
}

/** 计数缩写：12345 → 1.2万，适合底部操作栏的窄位。 */
private fun compactCount(count: Int): String = when {
    count >= 100_000_000 -> "${oneDecimal(count / 100_000_000f)}亿"
    count >= 10_000 -> "${oneDecimal(count / 10_000f)}万"
    else -> count.toString()
}

private fun oneDecimal(value: Float): String {
    val rounded = (value * 10).toInt()
    return if (rounded % 10 == 0) (rounded / 10).toString() else "${rounded / 10}.${rounded % 10}"
}

/**
 * post.price / post.price_unit 的价格兜底文案（正文里抽不到 ￥x 时使用）。
 * get_post 下发的 price 为数字，price_unit 为 money | points；没开付费时 price=0，返回 null。
 */
private fun readerPriceText(post: ReaderPost): String? {
    val raw = post.raw
    val price = raw.optDouble("price", 0.0)
    if (price.isNaN() || price.isInfinite() || price <= 0.0) return null
    val num = if (price == price.toLong().toDouble()) price.toLong().toString() else price.toString()
    return if (raw.optString("price_unit", "money") == "points") "$num 积分" else "￥$num"
}

/** 从 Compose 的 Context 链上找 LifecycleOwner（宿主是 ComponentActivity）。 */
private tailrec fun Context.findLifecycleOwner(): LifecycleOwner? = when (this) {
    is LifecycleOwner -> this
    is ContextWrapper -> baseContext.findLifecycleOwner()
    else -> null
}

/** 评论区展示行：评论或「展开 N 条回复」。 */
private sealed interface CommentRowItem {
    data class Item(val comment: ReaderComment) : CommentRowItem
    data class More(val rootId: Long, val remaining: Int) : CommentRowItem
}

/**
 * 把平铺评论整理成「顶层评论 + 折叠回复」列表：
 * 每条顶层评论默认只显示前 2 条回复，其余折叠为「展开 N 条回复」；展开后显示全部并可收起。
 * 回复归属用父链溯源到顶层评论，保持服务端返回顺序。
 */
private fun buildCommentRows(
    comments: List<ReaderComment>,
    expanded: Set<Long>,
): List<CommentRowItem> {
    if (comments.isEmpty()) return emptyList()
    val byId = comments.associateBy { it.id }
    fun rootOf(c: ReaderComment): Long {
        var cur = c
        var guard = 0
        while (cur.parent != 0L && guard < 64) {
            val p = byId[cur.parent] ?: break
            cur = p
            guard++
        }
        return cur.id
    }
    val replies = LinkedHashMap<Long, MutableList<ReaderComment>>()
    for (c in comments) {
        if (c.parent == 0L) continue
        val root = rootOf(c)
        if (root != c.id) replies.getOrPut(root) { mutableListOf() }.add(c)
    }
    val out = ArrayList<CommentRowItem>(comments.size)
    for (c in comments) {
        if (c.parent != 0L) continue
        out.add(CommentRowItem.Item(c))
        val list = replies[c.id] ?: continue
        val open = c.id in expanded
        val shown = if (open) list else list.take(2)
        shown.forEach { out.add(CommentRowItem.Item(it)) }
        if (list.size > shown.size) out.add(CommentRowItem.More(c.id, list.size - shown.size))
        if (open && list.size > 2) out.add(CommentRowItem.More(c.id, 0))
    }
    return out
}

/** 「展开 N 条回复 / 收起回复」小按钮行。 */
@Composable
private fun CommentMoreRow(
    remaining: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter),
    ) {
        Spacer(Modifier.width(34.dp))
        Text(
            text = if (expanded) "收起回复" else "展开 $remaining 条回复",
            fontSize = McmFont.f12,
            color = McmColors.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.xs))
                .clickable(role = Role.Button, onClick = onToggle)
                .padding(horizontal = 4.dp, vertical = McmSpace.s1),
        )
    }
}

/** 内容评分（顶/踩）与举报入口行：位于正文之后、评论区之前。 */
@Composable
private fun ReaderScoreReportRow(
    score: Int,
    mine: Int,
    busy: Boolean,
    showScore: Boolean,
    showReport: Boolean,
    showPoster: Boolean = false,
    showToc: Boolean = false,
    showEdit: Boolean = false,
    showShare: Boolean = false,
    onShare: (() -> Unit)? = null,
    onScore: (String) -> Unit,
    onReport: () -> Unit,
    onPoster: (() -> Unit)? = null,
    onToc: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        if (showScore) {
            ScoreChip(
                label = "有用",
                count = score.takeIf { it != 0 },
                active = mine > 0,
                activeColor = McmColors.brandTextOnSoft,
                activeBg = McmColors.brandSoft,
                enabled = !busy,
            ) { onScore("up") }
            ScoreChip(
                label = "没用",
                count = null,
                active = mine < 0,
                activeColor = McmColors.accentBlue,
                activeBg = McmColors.accentBlue.copy(alpha = 0.10f),
                enabled = !busy,
            ) { onScore("down") }
        }
        Spacer(Modifier.weight(1f))
        if (showToc && onToc != null) {
            ReaderTextLink(text = "目录", color = McmColors.text4, onClick = onToc)
        }
        if (showPoster && onPoster != null) {
            ReaderTextLink(text = "长图", color = McmColors.text4, onClick = onPoster)
        }
        if (showShare && onShare != null) {
            ReaderTextLink(text = "分享", color = McmColors.text4, onClick = onShare)
        }
        if (showEdit && onEdit != null) {
            ReaderTextLink(text = "编辑", color = McmColors.brand, onClick = onEdit)
        }
        if (showReport) {
            ReaderTextLink(text = "举报", color = McmColors.text4, onClick = onReport)
        }
    }
}

@Composable
private fun ReaderTextLink(
    text: String,
    color: Color,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        shape = RoundedCornerShape(McmRadius.xs),
    ) {
        Text(
            text = text,
            fontSize = McmFont.f12,
            color = color,
            modifier = Modifier.padding(horizontal = McmSpace.s1, vertical = McmSpace.s1),
        )
    }
}

@Composable
private fun ScoreChip(
    label: String,
    count: Int?,
    active: Boolean,
    activeColor: Color,
    activeBg: Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.full)
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        disabledAlpha = 1f,
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(shape)
                .background(if (active) activeBg else McmColors.bg2)
                .border(1.dp, if (active) activeColor else McmColors.bg2, shape)
                .padding(horizontal = McmSpace.s3, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        Text(
            text = label,
            fontSize = McmFont.f13,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            color = if (active) activeColor else McmColors.text2,
            maxLines = 1,
        )
        if (count != null && count != 0) {
            Spacer(Modifier.width(4.dp))
            Text(
                text = count.toString(),
                fontSize = McmFont.f12,
                fontWeight = FontWeight.SemiBold,
                color = if (active) activeColor else McmColors.text3,
                maxLines = 1,
            )
        }
        }
    }
}

/** 举报弹窗：原因来自站点主题「举报预设原因」，可填写补充说明。 */
@Composable
private fun ReportDialog(
    reasons: List<String>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String) -> Unit,
) {
    var picked by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("举报内容", fontSize = McmFont.f16, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                val opts = reasons.ifEmpty { listOf("垃圾广告", "不实信息", "违法违规", "其他") }
                opts.forEach { r ->
                    val on = picked == r
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable(enabled = !busy) { picked = r }
                            .padding(vertical = McmSpace.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(if (on) McmColors.brand else McmColors.bg2),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (on) {
                                Box(
                                    Modifier
                                        .size(6.dp)
                                        .clip(RoundedCornerShape(McmRadius.full))
                                        .background(McmColors.bg),
                                )
                            }
                        }
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = r,
                            fontSize = McmFont.f14,
                            color = if (on) McmColors.text else McmColors.text2,
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s2))
                OutlinedTextField(
                    value = desc,
                    onValueChange = { if (it.length <= 200) desc = it },
                    placeholder = { Text("补充说明（选填）", fontSize = McmFont.f13, color = McmColors.text4) },
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = TextStyle(fontSize = McmFont.f13),
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && picked.isNotBlank(),
                onClick = { onSubmit(picked, desc.trim()) },
            ) {
                Text(
                    text = if (busy) "提交中…" else "提交举报",
                    color = if (picked.isBlank()) McmColors.text4 else McmColors.brand,
                    fontSize = McmFont.f14,
                )
            }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) {
                Text("取消", color = McmColors.text3, fontSize = McmFont.f14)
            }
        },
    )
}

/** 文章附件下载区：附件名 / 大小 / 「下载」按钮；点击交给系统浏览器/下载器打开主题下载链接。 */
@Composable
private fun ReaderAttachments(
    attachments: List<ReaderAttachment>,
    onDownload: (ReaderAttachment) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.brand),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "附件（${attachments.size}）",
                fontSize = McmFont.f14,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
        }
        Spacer(Modifier.height(McmSpace.s2))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg2)
                .padding(vertical = McmSpace.s1),
        ) {
            attachments.forEachIndexed { index, att ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = McmSpace.s3)
                            .height(0.5.dp)
                            .background(McmColors.line),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onDownload(att) }
                        .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2 + 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .background(McmColors.brandSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "附",
                            fontSize = McmFont.f13,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.brandTextOnSoft,
                        )
                    }
                    Spacer(Modifier.width(McmSpace.s3))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = att.name,
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (att.size.isNotBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = att.size,
                                fontSize = McmFont.f11,
                                color = McmColors.text4,
                                maxLines = 1,
                            )
                        }
                    }
                    Spacer(Modifier.width(McmSpace.s2))
                    Text(
                        text = "下载",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandTextOnSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = McmSpace.s3, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

/** 正文 HTML → 章节目录（h1~h6 标题 + 该标题起始的 HTML 片段）；无标题返回空。 */
private fun parseTocSections(html: String): List<Pair<String, String>> {
    if (html.isBlank()) return emptyList()
    val re = Regex("(?is)<h([1-6])[^>]*>(.*?)</h\\1>")
    val ms = re.findAll(html).toList()
    if (ms.isEmpty()) return emptyList()
    val out = ArrayList<Pair<String, String>>()
    for ((i, m) in ms.withIndex()) {
        val end = if (i + 1 < ms.size) ms[i + 1].range.first else html.length
        val title = m.groupValues[2].replace(Regex("(?is)<[^>]+>"), "").trim()
        if (title.isNotEmpty()) out.add(title to html.substring(m.range.first, end))
    }
    return out
}

/** 长文目录弹窗：章节序号 + 标题，点击进入该章节专注阅读。 */
@Composable
private fun TocDialog(
    sections: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPick: (Pair<String, String>) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("目录（${sections.size}）", fontSize = McmFont.f16, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                sections.forEachIndexed { index, sec ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.sm))
                            .clickable { onPick(sec) }
                            .padding(vertical = McmSpace.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brandSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                fontSize = McmFont.f10,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.brandTextOnSoft,
                            )
                        }
                        Spacer(Modifier.width(McmSpace.s2))
                        Text(
                            text = sec.first,
                            fontSize = McmFont.f14,
                            color = McmColors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = McmColors.text3, fontSize = McmFont.f14)
            }
        },
    )
}

/** 章节专注阅读弹窗：只渲染从该标题开始的正文片段。 */
@Composable
private fun SectionDialog(section: Pair<String, String>, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = section.first,
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                HtmlContent(html = section.second)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("关闭", color = McmColors.brand, fontSize = McmFont.f14)
            }
        },
    )
}
