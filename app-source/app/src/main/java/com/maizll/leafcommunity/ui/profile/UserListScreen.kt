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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.UserListItem
import com.maizll.leafcommunity.ui.author.AuthorScreen
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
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

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg)) {
        when {
            loading && items.isEmpty() -> StateView(StateUi.Loading)
            error != null && items.isEmpty() -> StateView(
                StateUi.Error(error.orEmpty()),
                onRetry = { reloadKey++ },
            )
            items.isEmpty() -> StateView(StateUi.Empty(if (type == "followed") "还没有粉丝" else "还没有关注用户"))
            else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(items, key = { it.id }) { u ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = androidx.compose.ui.semantics.Role.Button) {
                                nav.push("作者主页") { AuthorScreen.Open(uid = u.id.toInt()) }
                            }
                            .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2 + 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        McmAvatar(url = u.avatar, name = u.name, size = 44.dp)
                        Spacer(Modifier.width(McmSpace.s3))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = u.name.ifBlank { "用户" },
                                fontSize = McmFont.f15,
                                fontWeight = FontWeight.Medium,
                                color = McmColors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (u.desc.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = u.desc,
                                    fontSize = McmFont.f12,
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
