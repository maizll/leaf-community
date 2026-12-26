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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.CheckinInfo
import com.maizll.leafcommunity.data.api.profile.CheckinRecord
import com.maizll.leafcommunity.data.api.profile.CheckinReward
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmText
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 签到页（overlay）。数据来自 mobile_community_checkin_info，写操作走 mobile_community_checkin。
 * 视觉：小红书式白底 + 品牌红 Hero + 7 天连续奖励格 + 记录列表。
 */
@Composable
fun CheckinScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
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
                    text = "登录后每日签到，连续签到奖励更多",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> CheckinContent()
        }
    }
}

@Composable
private fun CheckinContent() {
    val toast = LocalMcmToast.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<CheckinInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var submitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reloadKey) {
        error = null
        try {
            info = ProfileApi.checkinInfo()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时签到内容
    val checkinState = checkinStateOf(loading = loading, info = info, error = error)
    McmStateView(
        state = checkinState,
        modifier = Modifier.fillMaxSize(),
        onRetry = {
            loading = true
            reloadKey++
        },
        loading = { CheckinSkeleton() },
        content = { d ->
            val onCheckin: () -> Unit = {
                if (!submitting) {
                    submitting = true
                    scope.launch {
                        try {
                            val r = ProfileApi.checkin()
                            toast.show(r.msg.ifBlank { "签到成功" })
                            reloadKey++
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "签到失败" } ?: "签到失败")
                        } finally {
                            submitting = false
                        }
                    }
                }
            }
            Column(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(McmSpace.gutter),
                    verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
                ) {
                    CheckinHero(d = d, submitting = submitting, onCheckin = onCheckin)

                    if (!d.enabled) {
                        ProfileSectionCard {
                            Text(
                                text = "站点未开启签到功能",
                                fontSize = McmFont.body,
                                color = McmColors.text2,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        CheckinRewardStrip(d)
                    }

                    CheckinRecords(d.records)

                    Text(
                        text = buildRuleText(d),
                        fontSize = McmFont.caption,
                        color = McmColors.text3,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s2),
                    )
                }

                // 模板 C：底部固定 48dp 唯一主按钮（立即签到 / 今日已签到）
                if (d.enabled) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(McmColors.bg),
                    ) {
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
                            contentAlignment = Alignment.Center,
                        ) {
                            CheckinActionButton(
                                info = d,
                                submitting = submitting,
                                onClick = onCheckin,
                            )
                        }
                    }
                }
            }
            },
        )
}

@Composable
private fun CheckinHero(d: CheckinInfo, submitting: Boolean, onCheckin: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(McmRadius.md))
            .background(Brush.horizontalGradient(listOf(McmColors.brandOnWhiteDeep, McmColors.brandOnWhite)))
            .padding(horizontal = McmSpace.s5, vertical = McmSpace.s5),
    ) {
        // 轻量装饰光斑：让品牌渐变卡片有层次，不抢文字
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(x = 34.dp, y = (-30).dp)
                .size(130.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(Color.White.copy(alpha = 0.10f)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = (-28).dp, y = 34.dp)
                .size(96.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(Color.White.copy(alpha = 0.08f)),
        )
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (d.checked) "今日已签到" else "已连续签到",
                        fontSize = McmFont.f13,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = "${d.continuous}",
                            fontSize = 50.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                        )
                        Spacer(Modifier.width(McmSpace.s1))
                        Text(
                            text = "天",
                            fontSize = McmFont.f15,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(Color.Black.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = McmIcons.Checkin,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Spacer(Modifier.height(McmSpace.s3))
            Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                HeroChip("累计签到 ${d.all} 天")
                HeroChip("周期第 ${cycleDay(d)}/${d.max} 天")
            }
            Spacer(Modifier.height(McmSpace.s2))
            Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                HeroChip("积分 ${d.points}")
                HeroChip("经验 ${d.integral}")
                if (d.level > 0) HeroChip("LV.${d.level}")
            }
            // 签到主按钮已移至底部固定操作条（模板 C：每屏 1 个主按钮）
        }
    }
}

@Composable
private fun HeroChip(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f11,
        color = Color.White,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.full))
            .background(Color.Black.copy(alpha = 0.20f))
            .padding(horizontal = McmSpace.s3, vertical = 4.dp),
    )
}

/** 当前处于周期第几天（1..max）。 */
private fun cycleDay(d: CheckinInfo): Int {
    val max = d.max.coerceAtLeast(1)
    val day = if (d.checked) d.continuous else d.continuous + 1
    if (day <= 0) return 1
    return ((day - 1) % max) + 1
}

@Composable
private fun CheckinRewardStrip(d: CheckinInfo) {
    val rewards = if (d.rewards.isNotEmpty()) d.rewards else defaultRewards(d.max)
    ProfileSectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "连续签到奖励",
                fontSize = McmFont.f14,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "第 ${cycleDay(d)} / ${d.max} 天",
                fontSize = McmFont.f12,
                color = McmColors.text4,
            )
        }
        Spacer(Modifier.height(McmSpace.s2))
        val progress = if (d.max > 0) (cycleDay(d).toFloat() / d.max).coerceIn(0f, 1f) else 0f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(McmRadius.full))
                .background(McmColors.bg2),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.brand),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            rewards.take(d.max).forEach { r ->
                val state = rewardState(d, r.day)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(McmRadius.sm))
                        .background(
                            when (state) {
                                2 -> McmColors.brandSoft
                                1 -> McmColors.bg2
                                else -> McmColors.bg
                            },
                        )
                        .border(
                            1.dp,
                            when (state) {
                                2 -> McmColors.brand
                                1 -> McmColors.line2
                                else -> McmColors.line
                            },
                            RoundedCornerShape(McmRadius.sm),
                        )
                        .padding(vertical = McmSpace.s2, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = "第${r.day}天",
                        fontSize = 10.sp,
                        color = if (state == 2) McmColors.brandTextOnSoft else McmColors.text4,
                    )
                    Spacer(Modifier.height(4.dp))
                    if (state == 1) {
                        Icon(
                            imageVector = McmIcons.Check,
                            contentDescription = "已领",
                            tint = McmColors.text3,
                            modifier = Modifier.size(14.dp),
                        )
                    } else {
                        Text(
                            text = rewardShort(r),
                            fontSize = 10.sp,
                            fontWeight = if (state == 2) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (state == 2) McmColors.brandTextOnSoft else McmColors.text3,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                        )
                    }
                }
            }
        }
    }
}

/** 奖励格状态：0 未到 / 1 已签 / 2 今日（待签或今日已签）。 */
private fun rewardState(d: CheckinInfo, day: Int): Int {
    val max = d.max.coerceAtLeast(1)
    val today = cycleDay(d)
    if (day == today) return 2
    // 周期内过去的天数：today 之前的算已签（若 checked 或跨过）
    val passed: Boolean = if (d.checked) {
        day < today || (today < day && d.continuous >= max)
    } else {
        day < today
    }
    return if (passed) 1 else 0
}

private fun rewardShort(r: CheckinReward): String {
    return when {
        r.points > 0 && r.integral > 0 -> "+${r.points}分\n+${r.integral}经"
        r.points > 0 -> "+${r.points}积分"
        r.integral > 0 -> "+${r.integral}经验"
        else -> "—"
    }
}

private fun defaultRewards(max: Int): List<CheckinReward> {
    return (1..max).map { CheckinReward(day = it, points = 0, integral = 0) }
}

@Composable
private fun CheckinActionButton(
    info: CheckinInfo,
    submitting: Boolean,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!info.checked) {
            val caption = buildString {
                if (info.nextPoints > 0) append("+${info.nextPoints} 积分")
                if (info.nextIntegral > 0) {
                    if (isNotEmpty()) append(" · ")
                    append("+${info.nextIntegral} 经验")
                }
                if (isNotEmpty()) append(" · ")
                append("今日签到可得")
            }
            Text(
                text = caption,
                fontSize = McmFont.f12,
                color = McmColors.text3,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(McmSpace.s2))
        }
        Button(
            onClick = onClick,
            enabled = !info.checked && !submitting,
            colors = ButtonDefaults.buttonColors(
                containerColor = McmColors.brandFill,
                contentColor = McmColors.onBrand,
                disabledContainerColor = McmColors.bg3,
                disabledContentColor = McmColors.text4,
            ),
            shape = RoundedCornerShape(McmRadius.full),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text(
                text = when {
                    info.checked -> "今日已签到" + todayRewardSuffix(info)
                    submitting -> "签到中…"
                    else -> "立即签到"
                },
                fontSize = McmFont.f15,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (info.checked) {
            Spacer(Modifier.height(McmSpace.s2))
            Text(
                text = "明天再来，连续签到奖励更多",
                fontSize = McmFont.f12,
                color = McmColors.text4,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun todayRewardSuffix(info: CheckinInfo): String {
    return buildString {
        if (info.todayPoints > 0) append("  +${info.todayPoints} 积分")
        if (info.todayIntegral > 0) append("  +${info.todayIntegral} 经验")
    }
}

@Composable
private fun CheckinRecords(records: List<CheckinRecord>) {
    ProfileSectionCard {
        Text(
            text = "签到记录",
            fontSize = McmFont.noteTitle,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        if (records.isEmpty()) {
            Text(
                text = "还没有签到记录",
                fontSize = McmFont.f13,
                color = McmColors.text4,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = McmSpace.s5),
                textAlign = TextAlign.Center,
            )
        } else {
            records.forEachIndexed { index, r ->
                if (index > 0) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(McmColors.line),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = McmSpace.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = r.date.ifBlank { r.time.take(10) },
                            fontSize = McmFont.noteTitle,
                            lineHeight = McmFont.noteTitleLine,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text,
                        )
                        if (r.time.isNotBlank()) {
                            Text(
                                text = r.time,
                                fontSize = McmFont.caption,
                                color = McmColors.text3,
                            )
                        }
                    }
                    val reward = buildString {
                        if (r.points > 0) append("积分 +${r.points}")
                        if (r.integral > 0) {
                            if (isNotEmpty()) append(" · ")
                            append("经验 +${r.integral}")
                        }
                        if (isEmpty()) append("已签到")
                    }
                    Text(
                        text = reward,
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandText,
                        style = McmText.tnum,
                    )
                }
            }
        }
    }
}

private fun buildRuleText(d: CheckinInfo): String {
    val first = d.rewards.firstOrNull()
    val last = d.rewards.lastOrNull()
    return buildString {
        append("规则：每日签到可得积分与经验奖励；连续签到第 2–${d.max} 天奖励逐步提升，")
        append("中断后连续天数重新计算。")
        if (first != null && last != null && (first.points != last.points || first.integral != last.integral)) {
            append("本周第 1 天 +${first.points} 积分 / +${first.integral} 经验，第 ${last.day} 天 +${last.points} 积分 / +${last.integral} 经验。")
        }
    }
}

/**
 * 签到页四态映射（供 [CheckinScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无信息 → Loading；无信息 → Error(error ?: "加载失败")；有信息 → Content(info)。
 */
internal fun checkinStateOf(
    loading: Boolean,
    info: CheckinInfo?,
    error: String?,
): McmState<CheckinInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(info)
}

/** 签到页首屏骨架：Hero 卡 + 奖励卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun CheckinSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        McmSkeleton(
            Modifier.fillMaxWidth().height(200.dp),
            shape = RoundedCornerShape(McmRadius.xl),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.md))
                .background(McmColors.bg)
                .padding(McmSpace.s4),
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
        ) {
            McmSkeleton(
                Modifier.width(120.dp).height(14.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            repeat(3) {
                McmSkeleton(
                    Modifier.fillMaxWidth().height(40.dp),
                    shape = RoundedCornerShape(McmRadius.sm),
                )
            }
        }
    }
}
