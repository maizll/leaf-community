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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import com.maizll.leafcommunity.ui.common.McmIcons
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.LevelInfo
import com.maizll.leafcommunity.data.api.profile.LevelLog
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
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

/**
 * 我的等级（overlay）。对应 H5 openLevelPage / mobile_community_get_level：
 * 当前等级、经验进度、今日成长、获取经验建议、经验明细。
 */
@Composable
fun LevelScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后查看等级与经验",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> LevelContent()
        }
    }
}

@Composable
private fun LevelContent() {
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<LevelInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            info = ProfileApi.getLevel()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时等级内容
    val levelState = levelStateOf(loading = loading, info = info, error = error)
    McmStateView(
        state = levelState,
        modifier = Modifier.fillMaxSize(),
        onRetry = {
            loading = true
            reloadKey++
        },
        loading = { LevelSkeleton() },
        content = { d ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                ProfileSectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brandSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = McmIcons.Crown,
                                    contentDescription = null,
                                    tint = McmColors.brandTextOnSoft,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "LV.${d.level}",
                                    fontSize = McmFont.f11,
                                    fontWeight = FontWeight.Bold,
                                    color = McmColors.brandTextOnSoft,
                                )
                            }
                        }
                        Spacer(Modifier.width(McmSpace.s3))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = d.levelName,
                                fontSize = McmFont.f17,
                                fontWeight = FontWeight.Bold,
                                color = McmColors.text,
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = if (d.isMax) "已达到最高等级" else "距 LV.${d.level + 1} 还差 ${maxOf(0, d.nextIntegral - d.integral)} EXP",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                        }
                        if (!d.isMax) {
                            Text(
                                text = "${d.percent.coerceIn(0, 100)}%",
                                fontSize = McmFont.f20,
                                fontWeight = FontWeight.Bold,
                                color = McmColors.brandText,
                            )
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s3))
                    val fraction = (d.percent.coerceIn(0, 100)) / 100f
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.bg3),
                    ) {
                        if (fraction > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .height(6.dp)
                                    .background(McmColors.brand),
                            )
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s2))
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            text = "${d.integral} EXP",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (d.isMax) "已满级" else "${d.nextIntegral} EXP",
                            fontSize = McmFont.f12,
                            color = McmColors.text3,
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s2))
                    Text(
                        text = if (d.isMax) {
                            "已达到最高等级"
                        } else {
                            "距 LV.${d.level + 1} 还差 ${maxOf(0, d.nextIntegral - d.integral)} EXP"
                        },
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                }

                if (d.todayIntegral > 0) {
                    Spacer(Modifier.height(McmSpace.s3))
                    ProfileSectionCard {
                        Text(
                            text = "今日累计 +${d.todayIntegral}",
                            fontSize = McmFont.f14,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.text,
                        )
                        if (d.dayMax > 0) {
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(
                                text = "单日超过 ${d.dayMax} 后不再累计",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                        }
                    }
                }

                if (d.tips.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s4))
                    SettingsGroup(
                        title = "如何获得经验",
                        rows = d.tips.map { tip ->
                            ProfileRowSpec(
                                title = tip.name,
                                value = "+${tip.value}",
                                showArrow = false,
                            )
                        },
                    )
                }

                Spacer(Modifier.height(McmSpace.s4))
                if (d.detail.isEmpty()) {
                    SettingsGroupTitle("经验明细")
                    ProfileSectionCard {
                        Text("还没有经验记录", fontSize = McmFont.caption, color = McmColors.text3)
                    }
                } else {
                    SettingsGroup(
                        title = "经验明细",
                        rows = d.detail.map { log ->
                            ProfileRowSpec(
                                title = log.name,
                                subtitle = log.time,
                                value = (if (log.value > 0) "+" else "") + log.value,
                                showArrow = false,
                            )
                        },
                    )
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
            },
        )
}


/**
 * 等级页四态映射（供 [LevelScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无信息 → Loading；无信息 → Error(error ?: "加载失败")；有信息 → Content(info)。
 */
internal fun levelStateOf(
    loading: Boolean,
    info: LevelInfo?,
    error: String?,
): McmState<LevelInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(info)
}

/** 等级页首屏骨架：等级卡 + 经验明细占位，使用共享 [McmSkeleton]。 */
@Composable
private fun LevelSkeleton() {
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                McmSkeleton(Modifier.size(64.dp), shape = RoundedCornerShape(McmRadius.full))
                Spacer(Modifier.width(McmSpace.s3))
                Column(modifier = Modifier.weight(1f)) {
                    McmSkeleton(
                        Modifier.width(96.dp).height(17.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.7f).height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
            Spacer(Modifier.height(McmSpace.s2))
            McmSkeleton(
                Modifier.fillMaxWidth().height(6.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
        }
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(horizontal = McmSpace.s4, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmSkeleton(
                    Modifier.fillMaxWidth(0.5f).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                Spacer(Modifier.weight(1f))
                McmSkeleton(
                    Modifier.width(40.dp).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
