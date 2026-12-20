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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.PrivacyPrefs
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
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
 * 资料隐私（overlay）。对应 H5 openPrivacyModal：
 *  - 初始值来自 get_user 的 privacy 对象（子比 privacy user meta）
 *  - 保存走 mobile_community_set_privacy（写接口），参数 hide_list / hide_follow / hide_like / hide_favorite（1 隐藏 / 0 显示）
 * 保存成功后刷新 Session 资料，让 privacy 与后端保持一致。
 */
@Composable
fun PrivacyScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后设置资料隐私",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> PrivacyContent()
        }
    }
}

@Composable
private fun PrivacyContent() {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    val session by Session.state.collectAsState()
    val user = session.user

    var prefs by remember(user?.id) {
        mutableStateOf(ProfileApi.parsePrivacy(user?.raw?.optJSONObject("privacy")))
    }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun submit() {
        if (saving) return
        saving = true
        error = ""
        scope.launch {
            try {
                prefs = ProfileApi.setPrivacy(prefs)
                toast.show("隐私设置已保存")
                Session.refreshMe()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "保存失败" } ?: "保存失败"
            } finally {
                saving = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
    ) {
        Text(
            text = "与子比主题个人中心设置一致",
            fontSize = McmFont.f12,
            color = McmColors.text3,
        )
        Spacer(Modifier.height(McmSpace.s3))
        ProfileListCard {
            PrivacyRow(
                title = "隐藏我的作品列表",
                desc = "别人看不到你发布的帖子",
                icon = ProfileIcons.Note,
                checked = prefs.hideList,
                enabled = !saving,
                onChange = { prefs = prefs.copy(hideList = it) },
            )
            ProfileDivider()
            PrivacyRow(
                title = "隐藏我的关注列表",
                desc = "别人看不到你关注的人",
                icon = McmIcons.Me,
                checked = prefs.hideFollow,
                enabled = !saving,
                onChange = { prefs = prefs.copy(hideFollow = it) },
            )
            ProfileDivider()
            PrivacyRow(
                title = "隐藏我的点赞记录",
                desc = "别人看不到你赞过的内容",
                icon = McmIcons.Like,
                checked = prefs.hideLike,
                enabled = !saving,
                onChange = { prefs = prefs.copy(hideLike = it) },
            )
            ProfileDivider()
            PrivacyRow(
                title = "隐藏我的收藏列表",
                desc = "别人看不到你收藏的内容",
                icon = McmIcons.Star,
                checked = prefs.hideFavorite,
                enabled = !saving,
                onChange = { prefs = prefs.copy(hideFavorite = it) },
            )
        }
        ProfileInlineError(error)
        Spacer(Modifier.height(McmSpace.s4))
        ProfilePrimaryButton(
            text = if (saving) "保存中…" else "保存",
            onClick = { submit() },
            enabled = !saving,
        )
        Spacer(Modifier.height(McmSpace.s6))
    }
}

@Composable
private fun PrivacyRow(
    title: String,
    desc: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    ProfileRow(
        title = title,
        subtitle = desc,
        icon = icon,
        showArrow = false,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                enabled = enabled,
                colors = profileSwitchColors(),
            )
        },
    )
}
