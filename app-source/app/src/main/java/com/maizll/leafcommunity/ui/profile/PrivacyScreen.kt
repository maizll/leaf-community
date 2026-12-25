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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.PrivacyPrefs
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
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
            session.user == null && !session.ready -> Box(Modifier.fillMaxSize()) { McmStateLoading() }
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
            fontSize = McmFont.caption,
            color = McmColors.text3,
        )
        Spacer(Modifier.height(McmSpace.s3))
        // 模板 A：白卡圆角 12 + 56dp 开关行（副标题 12sp text3），整行可点切换
        SettingsGroup(
            title = "资料隐私",
            rows = listOf(
                ProfileRowSpec(
                    title = "隐藏我的作品列表",
                    subtitle = "别人看不到你发布的帖子",
                    icon = ProfileIcons.Note,
                    switch = prefs.hideList,
                    enabled = !saving,
                    onClick = { prefs = prefs.copy(hideList = !prefs.hideList) },
                ),
                ProfileRowSpec(
                    title = "隐藏我的关注列表",
                    subtitle = "别人看不到你关注的人",
                    icon = McmIcons.Me,
                    switch = prefs.hideFollow,
                    enabled = !saving,
                    onClick = { prefs = prefs.copy(hideFollow = !prefs.hideFollow) },
                ),
                ProfileRowSpec(
                    title = "隐藏我的点赞记录",
                    subtitle = "别人看不到你赞过的内容",
                    icon = McmIcons.Like,
                    switch = prefs.hideLike,
                    enabled = !saving,
                    onClick = { prefs = prefs.copy(hideLike = !prefs.hideLike) },
                ),
                ProfileRowSpec(
                    title = "隐藏我的收藏列表",
                    subtitle = "别人看不到你收藏的内容",
                    icon = McmIcons.Star,
                    switch = prefs.hideFavorite,
                    enabled = !saving,
                    onClick = { prefs = prefs.copy(hideFavorite = !prefs.hideFavorite) },
                ),
            ),
        )
        ProfileInlineError(error)
        Spacer(Modifier.height(McmSpace.s4))
        McmLoadingButton(
            text = "保存",
            loading = saving,
            loadingText = "保存中…",
            onClick = { submit() },
            enabled = !saving,
            containerColor = McmColors.brandAction,
            contentColor = McmColors.onBrand,
            shape = RoundedCornerShape(McmProfile.buttonRadius),
            textStyle = TextStyle(fontSize = McmFont.body, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .fillMaxWidth()
                .height(McmProfile.buttonHeight),
        )
        Spacer(Modifier.height(McmSpace.s6))
    }
}
