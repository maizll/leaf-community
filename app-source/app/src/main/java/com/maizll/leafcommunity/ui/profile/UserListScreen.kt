package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.UserListItem
import com.maizll.leafcommunity.ui.author.AuthorScreen
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmAvatar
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

/**
 * 关注 / 粉丝列表（overlay）。对应子比用户页的关注、粉丝列表：
 * 读接口 mobile_community_get_user_list（type=follow / followed，uid=数字 ID），
 * 点击用户进入作者主页。
 */
@Composable
fun UserListScreen(type: String, uid: Long, modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<UserListItem>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(type, uid, reloadKey) {
        loading = true
        error = null
        try {
            items = ProfileApi.getUserList(type, uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时用户列表
        McmStateView(
            state = userListStateOf(loading = loading, items = items, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { UserListSkeleton() },
            empty = { EmptyState(if (type == "followed") "还没有粉丝" else "还没有关注用户") },
        ) { list ->
            // 懒加载列表：LazyColumn 自身即白卡（圆角 12 + 1dp line2 描边），行间 1px line 左缩进 68
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(McmSpace.gutter),
            ) {
                val shape = RoundedCornerShape(McmRadius.md)
                LazyColumn(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .clip(shape)
                        .background(McmColors.bg)
                        .border(0.5.dp, McmColors.line, shape),
                ) {
                    itemsIndexed(list, key = { _, u -> u.id }) { index, u ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 68.dp)
                                    .height(1.dp)
                                    .background(McmColors.line),
                            )
                        }
                        McmPressable(
                            onClick = { nav.push("作者主页") { AuthorScreen.Open(uid = u.id.toInt()) } },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RectangleShape,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                McmAvatar(url = u.avatar, name = u.name, size = 40.dp)
                                Spacer(Modifier.width(McmSpace.s3))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = u.name.ifBlank { "用户" },
                                        fontSize = McmFont.noteTitle,
                                        lineHeight = McmFont.noteTitleLine,
                                        fontWeight = FontWeight.SemiBold,
                                        color = McmColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (u.desc.isNotBlank()) {
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = u.desc,
                                            fontSize = McmFont.caption,
                                            color = McmColors.text3,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 关注/粉丝列表四态映射（供 [UserListScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无数据 → Loading；无数据且有错误 → Error(error ?: "加载失败")；空列表 → Empty；否则 → Content(list)。
 */
internal fun userListStateOf(
    loading: Boolean,
    items: List<UserListItem>,
    error: String?,
): McmState<List<UserListItem>> = when {
    loading && items.isEmpty() -> McmState.Loading
    error != null && items.isEmpty() -> McmState.Error(error.ifBlank { "加载失败" })
    items.isEmpty() -> McmState.Empty
    else -> McmState.Content(items)
}

/** 关注/粉丝列表首屏骨架：6 行头像 + 昵称占位，使用共享 [McmSkeleton]。 */
@Composable
private fun UserListSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .padding(vertical = McmSpace.s2),
    ) {
        repeat(6) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2 + 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmSkeleton(
                    Modifier.size(44.dp),
                    shape = RoundedCornerShape(McmRadius.full),
                )
                Spacer(Modifier.width(McmSpace.s3))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    McmSkeleton(
                        Modifier.width(120.dp).height(15.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.6f).height(11.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
