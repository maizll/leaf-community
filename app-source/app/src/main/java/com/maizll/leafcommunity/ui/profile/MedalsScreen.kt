package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.MedalItem
import com.maizll.leafcommunity.data.api.profile.MedalsInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 我的勋章（overlay）。对应 H5 openMedalsPage：
 *  - 读取：mobile_community_get_medals（enabled / total / owned / wearing / groups）
 *  - 佩戴/取下：mobile_community_wear_medal（写接口，参数 name；空串=取下）
 * 站点未启用勋章时后端返回 enabled=0，本页显示说明文案。
 */
@Composable
fun MedalsScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后查看勋章",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> MedalsContent()
        }
    }
}

@Composable
private fun MedalsContent() {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<MedalsInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            info = ProfileApi.getMedals()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun wear(name: String) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                ProfileApi.wearMedal(name)
                toast.show(if (name.isBlank()) "已取下勋章" else "已佩戴徽章【$name】")
                reloadKey++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast.show(e.message?.ifBlank { "操作失败" } ?: "操作失败")
            } finally {
                busy = false
            }
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时勋章内容
    val medalsState = medalsStateOf(loading = loading, info = info, error = error)
    McmStateView(
        state = medalsState,
        modifier = Modifier.fillMaxSize(),
        onRetry = {
            loading = true
            reloadKey++
        },
        loading = { MedalsSkeleton() },
        content = { d ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                if (!d.enabled) {
                    ProfileSectionCard {
                        Text(
                            text = "站点未启用勋章功能",
                            fontSize = McmFont.f14,
                            color = McmColors.text2,
                        )
                    }
                } else {
                    ProfileSectionCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = d.owned.toString(),
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = McmColors.text,
                            )
                            Text(
                                text = " / ${d.total}",
                                fontSize = McmFont.f14,
                                color = McmColors.text3,
                            )
                            Spacer(Modifier.weight(1f))
                            if (d.wearing.isNotBlank()) {
                                McmPressable(
                                    onClick = { wear("") },
                                    enabled = !busy,
                                    shape = RoundedCornerShape(McmRadius.full),
                                    disabledAlpha = 1f,
                                ) {
                                    Text(
                                        text = "取下勋章",
                                        fontSize = McmFont.f13,
                                        color = McmColors.brand,
                                        modifier = Modifier.padding(McmSpace.s1),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = "已获得的勋章" + if (d.wearing.isNotBlank()) "　当前佩戴：${d.wearing}" else "",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                        )
                    }

                    if (d.groups.isEmpty()) {
                        Spacer(Modifier.height(McmSpace.s4))
                        ProfileSectionCard {
                            Text("还没有配置勋章", fontSize = McmFont.f13, color = McmColors.text3)
                        }
                    } else {
                        d.groups.forEach { group ->
                            Spacer(Modifier.height(McmSpace.s4))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = group.cat,
                                    fontSize = McmFont.f13,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text3,
                                    modifier = Modifier.padding(start = 4.dp).weight(1f),
                                )
                                Text(
                                    text = "${group.items.count { it.owned }}/${group.items.size}",
                                    fontSize = McmFont.caption,
                                    color = McmColors.text3,
                                )
                            }
                            Spacer(Modifier.height(McmSpace.s2))
                            group.items.chunked(3).forEachIndexed { rowIndex, row ->
                                if (rowIndex > 0) Spacer(Modifier.height(McmSpace.s2))
                                Row(Modifier.fillMaxWidth()) {
                                    row.forEach { item ->
                                        MedalCell(
                                            item = item,
                                            busy = busy,
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (item.owned) {
                                                    wear(if (item.wearing) "" else item.name)
                                                }
                                            },
                                        )
                                    }
                                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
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
            },
        )
}

@Composable
private fun MedalCell(
    item: MedalItem,
    busy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    McmPressable(
        onClick = onClick,
        enabled = item.owned && !busy,
        modifier = modifier,
        shape = RoundedCornerShape(McmRadius.md),
        scaleOnPress = true,
        disabledAlpha = 1f,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(if (item.owned) McmColors.bg else McmColors.bg2)
                .then(
                    if (item.owned) {
                        Modifier.border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    } else {
                        Modifier
                    },
                )
                .padding(horizontal = McmSpace.s2, vertical = McmSpace.s3),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(if (item.owned) McmColors.brandSoft else McmColors.bg3),
                contentAlignment = Alignment.Center,
            ) {
                if (item.icon.isNotBlank()) {
                    McmImage(
                        model = item.icon,
                        contentDescription = item.name,
                        modifier = Modifier.size(48.dp),
                        shape = RoundedCornerShape(McmRadius.full),
                    )
                } else {
                    Text(
                        text = item.name.take(1).ifBlank { "?" },
                        fontSize = McmFont.f18,
                        fontWeight = FontWeight.SemiBold,
                        color = if (item.owned) McmColors.brandTextOnSoft else McmColors.text4,
                    )
                }
            }
            Spacer(Modifier.height(McmSpace.s1))
            Text(
                text = item.name,
                fontSize = McmFont.f12,
                fontWeight = FontWeight.Medium,
                color = if (item.owned) McmColors.text else McmColors.text4,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            if (item.desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = item.desc,
                    fontSize = McmFont.f11,
                    color = McmColors.text4,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
            if (item.wearing) {
                Spacer(Modifier.height(McmSpace.s1))
                Text("已佩戴", fontSize = McmFont.f11, color = McmColors.brand, fontWeight = FontWeight.SemiBold)
            } else if (item.owned) {
                Spacer(Modifier.height(McmSpace.s1))
                Text("佩戴", fontSize = McmFont.f11, color = McmColors.text3)
            }
        }
    }
}

/**
 * 勋章页四态映射（供 [MedalsScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无信息 → Loading；无信息 → Error(error ?: "加载失败")；有信息 → Content(info)。
 */
internal fun medalsStateOf(
    loading: Boolean,
    info: MedalsInfo?,
    error: String?,
): McmState<MedalsInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(info)
}

/** 勋章页首屏骨架：已获勋章卡 + 3 枚勋章格占位，使用共享 [McmSkeleton]。 */
@Composable
private fun MedalsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .padding(McmSpace.s4),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            McmSkeleton(
                Modifier.width(120.dp).height(28.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            McmSkeleton(
                Modifier.width(160.dp).height(12.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
            repeat(3) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(McmRadius.md))
                        .background(McmColors.bg)
                        .padding(horizontal = McmSpace.s2, vertical = McmSpace.s3),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    McmSkeleton(Modifier.size(48.dp), shape = RoundedCornerShape(McmRadius.full))
                    Spacer(Modifier.height(McmSpace.s1))
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.8f).height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(2.dp))
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.6f).height(11.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
