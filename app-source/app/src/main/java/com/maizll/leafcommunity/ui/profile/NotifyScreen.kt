package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.NotifyItem
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 消息通知偏好（overlay）。对应 H5 openNotifyPage：
 *  - 读取：mobile_community_get_notify_prefs，data.items = [{key,name,desc,receive}]
 *  - 保存：mobile_community_set_notify_prefs，参数 receive_posts / receive_like / receive_system（1 接收 / 0 关闭）
 * 每次切换立即保存，保存失败回滚本地状态。
 */
@Composable
fun NotifyScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后设置通知",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> NotifyContent()
        }
    }
}

@Composable
private fun NotifyContent() {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<NotifyItem>?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            items = ProfileApi.getNotifyPrefs().items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun toggle(item: NotifyItem, checked: Boolean) {
        if (saving) return
        val before = items.orEmpty()
        val after = before.map { if (it.key == item.key) it.copy(receive = checked) else it }
        items = after
        saving = true
        scope.launch {
            try {
                val byKey = after.associateBy { it.key }
                ProfileApi.setNotifyPrefs(
                    receivePosts = byKey["posts"]?.receive ?: true,
                    receiveLike = byKey["like"]?.receive ?: true,
                    receiveSystem = byKey["system"]?.receive ?: true,
                )
                toast.show("已保存")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                items = before
                toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
            } finally {
                saving = false
            }
        }
    }

    when {
        loading && items == null -> StateView(StateUi.Loading)

        items == null -> StateView(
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
                Text(
                    text = "关闭后将不再收到该类通知，网页端设置同步生效。",
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                )
                Spacer(Modifier.height(McmSpace.s3))
                if (list.isEmpty()) {
                    ProfileCard {
                        Text("暂无通知设置", fontSize = McmFont.f13, color = McmColors.text3)
                    }
                } else {
                    ProfileListCard {
                        list.forEachIndexed { index, item ->
                            if (index > 0) ProfileDivider()
                            ProfileRow(
                                title = item.name,
                                subtitle = item.desc,
                                icon = ProfileIcons.Bell,
                                showArrow = false,
                                trailing = {
                                    Switch(
                                        checked = item.receive,
                                        onCheckedChange = { checked -> toggle(item, checked) },
                                        enabled = !saving,
                                        colors = profileSwitchColors(),
                                    )
                                },
                            )
                        }
                    }
                }
                if (!error.isNullOrBlank()) {
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = "刷新失败：${error.orEmpty()}",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }
}
