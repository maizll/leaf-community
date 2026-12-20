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
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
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
            session.user == null && !session.ready -> StateView(StateUi.Loading)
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

    when {
        loading && info == null -> StateView(StateUi.Loading)

        info == null -> StateView(
            StateUi.Error(error ?: "加载失败"),
            onRetry = {
                loading = true
                reloadKey++
            },
        )

        else -> {
            val d = info!!
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                ProfileCard {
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
                                    tint = McmColors.brand,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = "LV.${d.level}",
                                    fontSize = McmFont.f11,
                                    fontWeight = FontWeight.Bold,
                                    color = McmColors.brand,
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
                                color = McmColors.brand,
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
                    ProfileCard {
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
                    Spacer(Modifier.height(McmSpace.s5))
                    ProfileSectionTitle("如何获得经验")
                    Spacer(Modifier.height(McmSpace.s2))
                    ProfileListCard {
                        d.tips.forEachIndexed { index, tip ->
                            if (index > 0) ProfileDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = McmSpace.s4, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = tip.name,
                                    fontSize = McmFont.f14,
                                    color = McmColors.text,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "+${tip.value}",
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.brand,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(McmSpace.s5))
                ProfileSectionTitle("经验明细")
                Spacer(Modifier.height(McmSpace.s2))
                if (d.detail.isEmpty()) {
                    ProfileCard {
                        Text("还没有经验记录", fontSize = McmFont.f13, color = McmColors.text3)
                    }
                } else {
                    ProfileListCard {
                        d.detail.forEachIndexed { index, log ->
                            if (index > 0) ProfileDivider()
                            LevelLogRow(log)
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }
}

@Composable
private fun LevelLogRow(log: LevelLog) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(log.name, fontSize = McmFont.f14, color = McmColors.text)
            if (log.time.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(log.time, fontSize = McmFont.f11, color = McmColors.text4)
            }
        }
        Text(
            text = (if (log.value > 0) "+" else "") + log.value,
            fontSize = McmFont.f14,
            fontWeight = FontWeight.SemiBold,
            color = when {
                log.value > 0 -> McmColors.accentGreen
                log.value < 0 -> McmColors.brand
                else -> McmColors.text3
            },
        )
    }
}
