package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.DraftItem
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.publish.PublishScreen
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 草稿箱（overlay）。对应 H5 openDraftsPage：
 * 列表 mobile_community_get_drafts（post_status=draft 的自己的帖子），
 * 删除 mobile_community_del_draft（写接口，参数 id）。
 *
 * 「继续编辑」依赖发布页（ui/publish 由其它任务接入），本页只提供列表与删除。
 */
@Composable
fun DraftsScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val session by Session.state.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            session.user == null && !session.ready -> Box(Modifier.fillMaxSize()) { McmStateLoading() }
            session.user == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(McmSpace.gutter),
            ) {
                ProfileLoginHint(
                    text = "登录后查看草稿箱",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> DraftsContent()
        }
    }
}

@Composable
private fun DraftsContent() {
    val toast = LocalMcmToast.current
    val nav = LocalMcmNavigator.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<DraftItem>?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var deleting by remember { mutableStateOf<DraftItem?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            items = ProfileApi.getDrafts().items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时草稿列表与删除确认
    McmStateView(
        state = draftsStateOf(loading = loading, items = items, error = error),
        modifier = Modifier.fillMaxSize(),
        onRetry = {
            loading = true
            reloadKey++
        },
        loading = { DraftsSkeleton() },
    ) { list ->
        Box(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                if (!error.isNullOrBlank()) {
                    Text(
                        text = "刷新失败：${error.orEmpty()}",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                }
                if (list.isEmpty()) {
                    ProfileCard {
                        Text(
                            text = "还没有草稿",
                            fontSize = McmFont.f14,
                            color = McmColors.text3,
                        )
                    }
                } else {
                    list.forEachIndexed { index, draft ->
                        if (index > 0) Spacer(Modifier.height(McmSpace.s3))
                        DraftRow(
                            draft = draft,
                            onDelete = { deleting = draft },
                            onOpen = {
                                nav.push("编辑草稿") {
                                    PublishScreen(
                                        draftId = draft.id,
                                        draftTitle = if (draft.title == "（无标题草稿）") "" else draft.title,
                                        draftContent = draft.content,
                                        draftType = draft.type,
                                    )
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }

            val target = deleting
            if (target != null) {
                AlertDialog(
                    onDismissRequest = { if (!deleteBusy) deleting = null },
                    title = { Text("删除草稿", fontSize = McmFont.f16) },
                    text = {
                        Text(
                            "删除这篇草稿？删了就找不回来了",
                            fontSize = McmFont.f14,
                            color = McmColors.text2,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !deleteBusy,
                            onClick = {
                                if (!deleteBusy) {
                                    deleteBusy = true
                                    scope.launch {
                                        try {
                                            ProfileApi.delDraft(target.id)
                                            toast.show("已删除")
                                            deleting = null
                                            reloadKey++
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            toast.show(e.message?.ifBlank { "删除失败" } ?: "删除失败")
                                        } finally {
                                            deleteBusy = false
                                        }
                                    }
                                }
                            },
                        ) {
                            Text("删除", color = McmColors.brand)
                        }
                    },
                    dismissButton = {
                        TextButton(enabled = !deleteBusy, onClick = { deleting = null }) {
                            Text("取消", color = McmColors.text3)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DraftRow(draft: DraftItem, onDelete: () -> Unit, onOpen: () -> Unit = {}) {
    McmPressable(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.md),
        scaleOnPress = true,
    ) {
        ProfileCard {
        Text(
            text = draft.title.ifBlank { "（无标题草稿）" },
            fontSize = McmFont.f15,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(McmSpace.s1))
        Text(
            text = draft.excerpt.ifBlank { "还没有内容" },
            fontSize = McmFont.caption,
            color = McmColors.text3,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.brandSoft)
                    .padding(horizontal = McmSpace.s2, vertical = 3.dp),
            ) {
                Text(
                    text = draftTypeLabel(draft.type),
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandTextOnSoft,
                )
            }
            Spacer(Modifier.weight(1f))
            if (draft.time.isNotBlank()) {
                Text(draft.time, fontSize = McmFont.caption, color = McmColors.text3)
            }
            McmPressable(
                onClick = onDelete,
                shape = RoundedCornerShape(McmRadius.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "删除",
                    fontSize = McmFont.caption,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.brandText,
                    modifier = Modifier.padding(start = McmSpace.s3, top = McmSpace.s1, bottom = McmSpace.s1),
                )
            }
        }
    }
    }
}

private fun draftTypeLabel(type: String): String = when (type) {
    "forum" -> "帖子"
    "shop" -> "商品"
    else -> "文章"
}

/**
 * 草稿箱四态映射（供 [DraftsContent] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无数据 → Loading；无数据且有错误 → Error(error ?: "加载失败")；否则 → Content(list)。
 */
internal fun draftsStateOf(
    loading: Boolean,
    items: List<DraftItem>?,
    error: String?,
): McmState<List<DraftItem>> = when {
    loading && items == null -> McmState.Loading
    items == null && error != null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(items.orEmpty())
}

/** 草稿箱首屏骨架：3 张草稿卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun DraftsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                McmSkeleton(
                    Modifier.fillMaxWidth(0.7f).height(15.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth().height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.5f).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.width(48.dp).height(20.dp),
                    shape = RoundedCornerShape(McmRadius.full),
                )
            }
        }
    }
}
