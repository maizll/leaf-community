package com.maizll.leafcommunity.ui.author

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.api.search.AuthorProfile
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmNoteCard
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.profile.UserListScreen
import com.maizll.leafcommunity.ui.nav.McmTopBar
import com.maizll.leafcommunity.ui.reader.ReaderScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSize
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 作者主页（二级 overlay 页面）。
 *
 * 推荐入口（不改 McmApp / 路由表，任何位于 McmApp 子树内的页面都可直接压栈）：
 *
 * ```kotlin
 * val nav = LocalMcmNavigator.current
 * nav.push("作者主页") { AuthorScreen.Open(uid = authorId) }
 * ```
 *
 * [uid] 是 WordPress 数字用户 ID（get_user 的 `id`，不是字符串落叶号 `uid`）。
 * 顶栏由 McmApp 的 overlay 外壳统一提供，默认 [inlineTopBar] = false；
 * 独立预览/自建全屏容器传 `inlineTopBar = true` 时本页自己画 McmTopBar。
 *
 * 视觉对齐小红书个人主页（参考 ui/profile/ProfileXhs.kt，但不改动其代码）：
 * banner 128dp（无背景图时用品牌淡色渐变）→ 头像 68dp 带白边并上压 34dp
 * → 昵称 19sp Bold + LV 橙描边胶囊 → 落叶号 + 复制 → 简介 → 数据行 → 品牌红关注按钮
 * → 作品 tab（选中粗体 + 品牌红短横线）→ 双列瀑布流笔记网格。
 * 数据与分页语义不变：get_user + get_list(type=post, tax=user:<id>)，点卡片进阅读页。
 * 关注按钮调用既有 follow_user 写接口；未登录时由接口错误以 toast 提示。
 */
object AuthorScreen {

    const val TITLE = "作者主页"

    @Composable
    fun Open(
        uid: Int,
        modifier: Modifier = Modifier,
        inlineTopBar: Boolean = false,
    ) {
        val vm: AuthorViewModel = viewModel(key = "author-$uid")
        val state by vm.state.collectAsState()
        val nav = LocalMcmNavigator.current

        LaunchedEffect(vm, uid) {
            vm.load(uid.toLong())
        }

        Column(
            modifier = modifier
                .fillMaxSize()
                .background(McmColors.bg),
        ) {
            if (inlineTopBar) {
                McmTopBar(
                    title = state.profile?.name?.takeIf { it.isNotBlank() } ?: TITLE,
                    onBack = { nav.back() },
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val profile = state.profile
                when {
                    profile != null -> AuthorContent(
                        profile = profile,
                        state = state,
                        vm = vm,
                    )

                    state.profileError != null -> StateView(
                        state = StateUi.Error(state.profileError.orEmpty()),
                        onRetry = vm::retryProfile,
                    )

                    else -> StateView(StateUi.Loading)
                }
            }
        }
    }
}

private object AuthorDims {
    val gridPad = McmSize.noteGutter
    val inner = McmSpace.s2             // gridPad + inner = 16dp 页边距
    val bannerHeight = 128.dp
    val avatar = 68.dp
    val avatarWithBg = 74.dp
    val avatarRing = 3.dp
    val avatarPullUp = 34.dp
    val nameTop = 13.dp
    val uidTop = 5.dp
    val bioTop = 9.dp
    val statsTop = 13.dp
    val statsGap = 24.dp
    val btnTop = 15.dp
    val btnHeight = 35.dp
    val btnRadius = 17.5.dp
    val tabUnderlineW = 18.dp
    val tabUnderlineH = 2.dp
}

@Composable
private fun AuthorContent(
    profile: AuthorProfile,
    state: AuthorUiState,
    vm: AuthorViewModel,
) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyStaggeredGridState()
    val cfg by AppConfig.state.collectAsState()
    val blocks = cfg.authorBlocks
    val showBanner = "banner" in blocks

    var following by remember(profile.id, profile.following) { mutableStateOf(profile.following) }
    var followBusy by remember(profile.id) { mutableStateOf(false) }

    val nearEnd by remember(gridState) {
        derivedStateOf {
            val info = gridState.layoutInfo
            val total = info.totalItemsCount
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            total > 0 && last >= total - 4
        }
    }

    LaunchedEffect(
        nearEnd,
        state.works.size,
        state.hasMore,
        state.loadingWorks,
        state.loadingMore,
        state.worksError,
    ) {
        if (nearEnd && state.hasMore && !state.loadingWorks && !state.loadingMore && state.worksError == null) {
            vm.loadMore()
        }
    }

    val onFollow: () -> Unit = {
        if (!followBusy) {
            followBusy = true
            scope.launch {
                try {
                    val data = ApiClient.postWrite(
                        "mobile_community_follow_user",
                        mapOf("id" to profile.id.toString()),
                    ).data.firstOrNull()
                    val nowFollowing = data?.optBoolean("following", false) ?: false
                    following = nowFollowing
                    toast.show(if (nowFollowing) "关注成功" else "已取消关注")
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast.show(e.message?.takeIf { it.isNotBlank() } ?: "操作失败")
                } finally {
                    followBusy = false
                }
            }
        }
    }

    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg),
        contentPadding = PaddingValues(
            start = AuthorDims.gridPad,
            end = AuthorDims.gridPad,
            top = 0.dp,
            bottom = McmSpace.s6,
        ),
        horizontalArrangement = Arrangement.spacedBy(AuthorDims.gridPad),
        verticalItemSpacing = McmSpace.s4,
    ) {
        item(
            key = "author-header",
            span = StaggeredGridItemSpan.FullLine,
        ) {
            AuthorHeader(
                profile = profile,
                showBanner = showBanner,
            )
        }

        /* 作者页区块顺序与显示：后台 sortable 的 authorBlocks 顺序（banner 固定作页头，
           其余 bio/stats/follow/works 严格按后台配置顺序渲染）。 */
        for (blockKey in blocks) {
            when (blockKey) {
                "bio" -> if (profile.bio.isNotBlank()) item(
                    key = "author-block-bio",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Box(Modifier.fillMaxWidth().padding(top = AuthorDims.bioTop)) {
                        AuthorBioBlock(profile)
                    }
                }

                "stats" -> item(
                    key = "author-block-stats",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Box(Modifier.fillMaxWidth().padding(top = AuthorDims.statsTop)) {
                        AuthorStatsBlock(profile)
                    }
                }

                "follow" -> item(
                    key = "author-block-follow",
                    span = StaggeredGridItemSpan.FullLine,
                ) {
                    Box(Modifier.fillMaxWidth().padding(top = AuthorDims.btnTop)) {
                        AuthorFollowBlock(
                            profile = profile,
                            following = following,
                            followBusy = followBusy,
                            onFollow = onFollow,
                            showBlacklist = cfg.mods.blacklist,
                        )
                    }
                }

                "works" -> {
                    item(
                        key = "author-tabs",
                        span = StaggeredGridItemSpan.FullLine,
                    ) {
                        AuthorTabs(count = if (profile.works > 0) profile.works else state.works.size)
                    }
                    when {
                        state.loadingWorks && state.works.isEmpty() -> item(
                            key = "author-works-loading",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            AuthorLoadingRow("加载中…")
                        }

                        state.worksError != null && state.works.isEmpty() -> item(
                            key = "author-works-error",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            AuthorErrorBlock(
                                message = state.worksError.orEmpty().ifBlank { "加载失败" },
                                onRetry = vm::retryWorks,
                            )
                        }

                        state.works.isEmpty() -> item(
                            key = "author-works-empty",
                            span = StaggeredGridItemSpan.FullLine,
                        ) {
                            AuthorEmptyBlock()
                        }

                        else -> {
                            items(state.works, key = { it.id }) { item ->
                                McmNoteCard(
                                    item = item,
                                    imageRatio = authorNoteRatio(item.id),
                                    onClick = {
                                        nav.push("帖子详情") { ReaderScreen.Open(postId = item.id) }
                                    },
                                )
                            }
                            item(
                                key = "author-works-footer",
                                span = StaggeredGridItemSpan.FullLine,
                            ) {
                                AuthorFooter(
                                    state = state,
                                    onRetry = vm::retryWorks,
                                    onLoadMore = vm::loadMore,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 小红书式头部 ─────────────────────────────

@Composable
private fun AuthorHeader(
    profile: AuthorProfile,
    showBanner: Boolean = true,
) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val hasBg = profile.bg.isNotBlank()
    val displayName = profile.name.ifBlank { "未命名用户" }

    fun copyLogin() {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val ok = cm != null && runCatching {
            cm.setPrimaryClip(ClipData.newPlainText("落叶号", profile.login))
        }.isSuccess
        toast.show(if (ok) "已复制落叶号" else "复制失败")
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        if (showBanner) if (hasBg) {
            McmImage(
                model = profile.bg,
                contentDescription = "主页背景",
                modifier = Modifier
                    .bleedHorizontal(AuthorDims.gridPad)
                    .fillMaxWidth()
                    .height(AuthorDims.bannerHeight),
                contentScale = ContentScale.Crop,
                background = McmColors.bg3,
            )
        } else {
            Box(
                modifier = Modifier
                    .bleedHorizontal(AuthorDims.gridPad)
                    .fillMaxWidth()
                    .height(AuthorDims.bannerHeight)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(McmColors.brandSoft, McmColors.bg),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (showBanner) Modifier.pullUp(AuthorDims.avatarPullUp) else Modifier)
                .padding(horizontal = AuthorDims.inner),
        ) {
            Spacer(Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .size(AuthorDims.avatarWithBg)
                    .clip(CircleShape)
                    .background(McmColors.bg)
                    .padding(AuthorDims.avatarRing),
            ) {
                McmAvatar(
                    url = profile.avatar,
                    name = displayName,
                    size = AuthorDims.avatar,
                )
            }

            Spacer(Modifier.height(AuthorDims.nameTop))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = displayName,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (profile.medalIcon.isNotBlank()) {
                    Spacer(Modifier.width(5.dp))
                    McmImage(
                        model = profile.medalIcon,
                        contentDescription = "勋章 ${profile.medalName}",
                        modifier = Modifier.size(18.dp),
                        shape = CircleShape,
                        background = McmColors.bg2,
                    )
                }
                Spacer(Modifier.width(6.dp))
                AuthorLevelCapsule(profile.lv)
            }

            Spacer(Modifier.height(AuthorDims.uidTop))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (profile.login.isBlank()) "落叶号：-" else "落叶号：${profile.login}",
                    fontSize = 11.5.sp,
                    color = McmColors.text4,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (profile.login.isNotBlank()) {
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "复制",
                        fontSize = 10.sp,
                        color = McmColors.text4,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.xs))
                            .background(McmColors.bg2)
                            .clickable(onClick = { copyLogin() })
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun AuthorBioBlock(profile: AuthorProfile) {
    if (profile.bio.isBlank()) return
    Text(
        text = profile.bio,
        fontSize = 12.5.sp,
        lineHeight = 20.sp,
        color = McmColors.text2,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AuthorDims.inner),
    )
}

@Composable
private fun AuthorStatsBlock(profile: AuthorProfile) {
    Box(Modifier.fillMaxWidth().padding(horizontal = AuthorDims.inner)) {
        AuthorStatsRow(
            follow = profile.follow,
            fans = profile.fans,
            likes = profile.likes,
            uid = profile.id,
        )
    }
}

@Composable
private fun AuthorFollowBlock(
    profile: AuthorProfile,
    following: Boolean,
    followBusy: Boolean,
    onFollow: () -> Unit,
    showBlacklist: Boolean = false,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var blockBusy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(horizontal = AuthorDims.inner)) {
        if (profile.isSelf) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(AuthorDims.btnHeight)
                    .clip(RoundedCornerShape(AuthorDims.btnRadius))
                    .background(McmColors.bg2),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "这是我的主页",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.text3,
                    maxLines = 1,
                )
            }
        } else {
            FollowPillButton(
                following = following,
                busy = followBusy,
                onClick = onFollow,
            )
            if (showBlacklist) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "拉黑 / 解除拉黑",
                    fontSize = McmFont.f12,
                    color = McmColors.text4,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .clickable(enabled = !blockBusy) {
                            blockBusy = true
                            scope.launch {
                                try {
                                    val blocked = ProfileApi.toggleBlacklist(profile.id)
                                    toast.show(if (blocked) "已拉黑该用户" else "已解除拉黑")
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
                                } finally {
                                    blockBusy = false
                                }
                            }
                        }
                        .padding(vertical = 4.dp, horizontal = 6.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun AuthorLevelCapsule(lv: Int) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .border(1.dp, McmColors.accentOrange, shape)
            .clip(shape)
            .padding(horizontal = 6.dp, vertical = 1.dp),
    ) {
        Text(
            text = "LV.${lv.coerceAtLeast(1)}",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.accentOrange,
            maxLines = 1,
        )
    }
}

@Composable
private fun AuthorStatsRow(
    follow: Int,
    fans: Int,
    likes: Int,
    uid: Long = 0L,
) {
    val nav = LocalMcmNavigator.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AuthorDims.statsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuthorStatItem(
            label = "关注",
            value = follow,
            onClick = { if (uid > 0L) nav.push("关注") { UserListScreen("follow", uid) } },
        )
        AuthorStatItem(
            label = "粉丝",
            value = fans,
            onClick = { if (uid > 0L) nav.push("粉丝") { UserListScreen("followed", uid) } },
        )
        AuthorStatItem(label = "获赞", value = likes)
    }
}

@Composable
private fun AuthorStatItem(label: String, value: Int, onClick: (() -> Unit)? = null) {
    Row(
        modifier = if (onClick != null) {
            Modifier.clip(RoundedCornerShape(McmRadius.xs)).clickable(onClick = onClick)
        } else {
            Modifier
        },
    ) {
        Text(
            text = compactCount(value),
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            fontSize = 11.5.sp,
            color = McmColors.text4,
            maxLines = 1,
            modifier = Modifier.alignByBaseline(),
        )
    }
}

@Composable
private fun FollowPillButton(
    following: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(AuthorDims.btnRadius)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(AuthorDims.btnHeight)
            .clip(shape)
            .background(if (following) McmColors.bg2 else McmColors.brand)
            .clickable(enabled = !busy, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when {
                busy -> "请稍候…"
                following -> "已关注"
                else -> "关注"
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (following) McmColors.text2 else McmColors.bg,
            maxLines = 1,
        )
    }
}

// ───────────────────────────── 作品 tab ─────────────────────────────

@Composable
private fun AuthorTabs(count: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AuthorDims.inner),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                    .padding(horizontal = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "作品与动态",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = McmColors.text,
                    maxLines = 1,
                )
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(AuthorDims.tabUnderlineW)
                        .height(AuthorDims.tabUnderlineH)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brand),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "共 $count 篇",
                fontSize = 11.5.sp,
                color = McmColors.text4,
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AuthorDims.inner)
                .height(1.dp)
                .background(McmColors.line),
        )
    }
}

// ───────────────────────────── 状态 / 页脚 ─────────────────────────────

@Composable
private fun AuthorLoadingRow(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            color = McmColors.brand,
            strokeWidth = 2.dp,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(McmSpace.s2))
        Text(text, fontSize = McmFont.f12, color = McmColors.text4)
    }
}

@Composable
private fun AuthorErrorBlock(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AuthorDims.inner, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = message,
            fontSize = McmFont.f13,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = "点击重试",
            fontSize = McmFont.f13,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.brand,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .clickable(onClick = onRetry)
                .padding(horizontal = McmSpace.s4, vertical = 6.dp),
        )
    }
}

@Composable
private fun AuthorEmptyBlock() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AuthorDims.inner, vertical = 42.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "TA 还没有发布作品",
            fontSize = McmFont.f13,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "稍后再来看看",
            fontSize = McmFont.f12,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AuthorFooter(
    state: AuthorUiState,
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
            state.loadingMore -> Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                    color = McmColors.brand,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("加载中…", fontSize = McmFont.f12, color = McmColors.text4)
            }

            state.worksError != null -> AuthorFooterAction(
                text = "加载失败，点击重试",
                color = McmColors.brand,
                onClick = onRetry,
            )

            state.hasMore -> AuthorFooterAction(
                text = "点击加载更多",
                color = McmColors.text3,
                onClick = onLoadMore,
            )

            else -> Text(
                text = "没有更多了",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
    }
}

@Composable
private fun AuthorFooterAction(
    text: String,
    color: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Text(
        text = text,
        fontSize = McmFont.f12,
        color = color,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .clickable(onClick = onClick)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
    )
}

/** ≥1 万显示「万」，与首页笔记卡片、小红书一致。 */
private fun compactCount(n: Int): String {
    if (n < 10000) return n.coerceAtLeast(0).toString()
    val v = n / 1000.0
    val s = String.format(Locale.US, "%.1f", v)
    return (if (s.endsWith(".0")) s.dropLast(2) else s) + "万"
}

/** 与首页 / 我的同一套比例派生：按 id 稳定取档，刷新不跳版。 */
private val AUTHOR_NOTE_RATIOS = floatArrayOf(0.75f, 0.8f, 0.667f, 1f, 0.85f)

private fun authorNoteRatio(id: Long): Float {
    val idx = ((id * 2654435761L) ushr 7).toInt()
    return AUTHOR_NOTE_RATIOS[Math.floorMod(idx, AUTHOR_NOTE_RATIOS.size)]
}

// ───────────────────────────── 布局小工具 ─────────────────────────────

/** 让子项在水平方向向左右各「出血」amount，用于让 banner 突破网格内边距铺满整宽。 */
private fun Modifier.bleedHorizontal(amount: Dp): Modifier = layout { measurable, constraints ->
    val px = amount.roundToPx()
    val expanded = if (constraints.hasBoundedWidth) constraints.maxWidth + px * 2 else constraints.maxWidth
    val placeable = measurable.measure(
        constraints.copy(
            minWidth = if (constraints.hasBoundedWidth) expanded else constraints.minWidth,
            maxWidth = if (constraints.hasBoundedWidth) expanded else constraints.maxWidth,
        ),
    )
    layout(constraints.maxWidth, placeable.height) {
        placeable.place(-px, 0)
    }
}

/**
 * 负外边距等价：把自身向上抬 amount，并从布局高度里扣掉 amount，
 * 用于「有背景图时头像行上压 34dp」而不在下方留空洞。
 */
private fun Modifier.pullUp(amount: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val px = amount.roundToPx()
    val lifted = placeable.height > px
    layout(placeable.width, (placeable.height - px).coerceAtLeast(0)) {
        placeable.place(0, if (lifted) -px else 0)
    }
}
