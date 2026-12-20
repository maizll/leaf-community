package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
            .background(McmColors.bg),
    ) {
        when {
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reload++ })
            items.isEmpty() -> StateView(StateUi.Empty("黑名单是空的"))
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                item(key = "hint") {
                    Text(
                        text = "被你拉黑的用户不会出现在你的消息与互动中；解除后恢复正常。",
                        fontSize = McmFont.f12,
                        color = McmColors.text4,
                        modifier = Modifier.padding(
                            start = McmSpace.gutter,
                            end = McmSpace.gutter,
                            top = McmSpace.s3,
                            bottom = McmSpace.s2,
                        ),
                    )
                }
                items(items, key = { it.id }) { u ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        McmAvatar(url = u.avatar, name = u.name, size = 42.dp)
                        Spacer(Modifier.width(McmSpace.s3))
                        Text(
                            text = u.name.ifBlank { "用户" },
                            fontSize = McmFont.f15,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (busyId == u.id) "处理中…" else "解除",
                            fontSize = McmFont.f13,
                            color = McmColors.brand,
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brandSoft)
                                .clickable(enabled = busyId == null) {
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
                                }
                                .padding(horizontal = McmSpace.s3, vertical = 5.dp),
                        )
                    }
                }
                item(key = "bottom") { Spacer(Modifier.padding(bottom = McmSpace.s6)) }
            }
        }
    }
}
