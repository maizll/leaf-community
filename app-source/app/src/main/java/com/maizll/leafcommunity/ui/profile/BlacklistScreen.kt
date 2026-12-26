package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.common.McmPressable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.UserListItem
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 黑名单管理（get_blacklist / toggle_blacklist）：列出已拉黑用户，可逐个解除。
 * 拉黑入口在作者主页（作者主页「拉黑 / 解除拉黑」）。
 */
@Composable
fun BlacklistScreen(modifier: Modifier = Modifier) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<UserListItem>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var busyId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(reload) {
        loading = true
        error = null
        try {
            items = ProfileApi.getBlacklist()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reload++ })
            items.isEmpty() -> StateView(StateUi.Empty("黑名单是空的"))
            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                Text(
                    text = "被你拉黑的用户不会出现在你的消息与互动中；解除后恢复正常。",
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                )
                Spacer(Modifier.height(McmSpace.s3))
                SettingsGroupTitle("黑名单")
                val shape = RoundedCornerShape(McmRadius.md)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(McmColors.bg)
                        .border(0.5.dp, McmColors.line, shape),
                ) {
                    items.forEachIndexed { index, u ->
                        if (index > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 68.dp)
                                    .height(1.dp)
                                    .background(McmColors.line),
                            )
                        }
                        BlacklistRow(
                            u = u,
                            busy = busyId == u.id,
                            enabled = busyId == null,
                            onRemove = {
                                busyId = u.id
                                scope.launch {
                                    try {
                                        val blocked = ProfileApi.toggleBlacklist(u.id)
                                        if (!blocked) {
                                            items = items.filter { it.id != u.id }
                                            toast.show("已解除")
                                        } else {
                                            toast.show("已拉黑")
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
                                    } finally {
                                        busyId = null
                                    }
                                }
                            },
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }
}

/** 黑名单行（模板 A）：头像 40 + 标题 15sp/600 + trailing「解除」文字动作（brandText，≥48dp 热区）。 */
@Composable
private fun BlacklistRow(
    u: UserListItem,
    busy: Boolean,
    enabled: Boolean,
    onRemove: () -> Unit,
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
        Text(
            text = u.name.ifBlank { "用户" },
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        McmPressable(
            onClick = onRemove,
            enabled = enabled,
            shape = RoundedCornerShape(McmRadius.full),
            minTouchSize = 32.dp,
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (busy) "处理中…" else "解除",
                fontSize = McmFont.caption,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.brandText,
                maxLines = 1,
                modifier = Modifier.padding(horizontal = McmSpace.s3, vertical = 4.dp),
            )
        }
    }
}
