package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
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
            session.user == null && !session.ready -> StateView(StateUi.Loading)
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

    when {
        loading && items == null -> StateView(StateUi.Loading)

        items == null && error != null -> StateView(
            StateUi.Error(error ?: "加载失败"),
            onRetry = {
                loading = true
                reloadKey++
            },
        )

        else -> {
            val list = items.orEmpty()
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
    ProfileCard(modifier = Modifier.clickable(onClick = onOpen)) {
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
            fontSize = McmFont.f13,
            color = McmColors.text3,
            maxLines = 3,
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
                    fontSize = McmFont.f11,
                    fontWeight = FontWeight.Medium,
                    color = McmColors.brand,
                )
            }
            Spacer(Modifier.weight(1f))
            if (draft.time.isNotBlank()) {
                Text(draft.time, fontSize = McmFont.f11, color = McmColors.text4)
            }
            Text(
                text = "删除",
                fontSize = McmFont.f13,
                color = McmColors.text3,
                modifier = Modifier
                    .clickable(onClick = onDelete)
                    .padding(start = McmSpace.s3, top = McmSpace.s1, bottom = McmSpace.s1),
            )
        }
    }
}

private fun draftTypeLabel(type: String): String = when (type) {
    "forum" -> "帖子"
    "shop" -> "商品"
    else -> "文章"
}
