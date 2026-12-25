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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.ChargeApply
import com.maizll.leafcommunity.data.api.profile.ChargeInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateLoading
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmProfile
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * 充值页（overlay）。对应 H5 openChargePage / mobile_community_charge_info：
 * 当前余额 + 积分；按后端 options 展示「卡密充值」「线下转账」；
 * 下方展示线下转账申请记录（mcp_charge_apply）。
 *
 * 写接口：
 *  - 卡密：mobile_community_charge_card，参数 code
 *  - 线下：mobile_community_charge_offline，参数 amount / note
 */
@Composable
fun ChargeScreen(modifier: Modifier = Modifier) {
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
                    text = "登录后查看余额并充值",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> ChargeContent()
        }
    }
}

@Composable
private fun ChargeContent() {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<ChargeInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var cardCode by remember { mutableStateOf("") }
    var cardBusy by remember { mutableStateOf(false) }
    var cardError by remember { mutableStateOf("") }

    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var offlineBusy by remember { mutableStateOf(false) }
    var offlineError by remember { mutableStateOf("") }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            info = ProfileApi.getChargeInfo()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    fun submitCard() {
        if (cardBusy) return
        val code = cardCode.trim()
        if (code.isEmpty()) {
            cardError = "请输入卡密"
            return
        }
        cardBusy = true
        cardError = ""
        scope.launch {
            try {
                val r = ProfileApi.chargeCard(code)
                val gain = if (r.type == "points") "+${r.amount} 积分" else "+¥${r.amount}"
                toast.show("充值成功 $gain")
                cardCode = ""
                reloadKey++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                cardError = e.message?.ifBlank { "充值失败" } ?: "充值失败"
            } finally {
                cardBusy = false
            }
        }
    }

    fun submitOffline() {
        if (offlineBusy) return
        val amt = amount.trim()
        val parsed = amt.toDoubleOrNull()
        if (amt.isEmpty() || parsed == null || parsed <= 0.0) {
            offlineError = "请填写正确的转账金额"
            return
        }
        offlineBusy = true
        offlineError = ""
        scope.launch {
            try {
                ProfileApi.chargeOffline(amt, note.trim())
                toast.show("已提交，等待商家确认")
                amount = ""
                note = ""
                reloadKey++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                offlineError = e.message?.ifBlank { "提交失败" } ?: "提交失败"
            } finally {
                offlineBusy = false
            }
        }
    }

    // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时充值内容
    val chargeState = chargeStateOf(loading = loading, info = info, error = error)
    Box(Modifier.fillMaxSize()) {
        McmStateView(
            state = chargeState,
            modifier = Modifier.fillMaxSize(),
            onRetry = {
                loading = true
                reloadKey++
            },
            loading = { ChargeSkeleton() },
            content = { d ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(McmSpace.gutter),
                ) {
                    ProfileSectionCard {
                        Text("当前余额（元）", fontSize = McmFont.f12, color = McmColors.text3)
                        Spacer(Modifier.height(McmSpace.s1))
                        Text(
                            text = "¥${formatChargeMoney(d.balance)}",
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            color = McmColors.text,
                        )
                        Spacer(Modifier.height(McmSpace.s2))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(McmRadius.full))
                                .background(McmColors.brandSoft)
                                .padding(horizontal = McmSpace.s3, vertical = 5.dp),
                        ) {
                            Text(
                                text = "积分 ${d.points}",
                                fontSize = McmFont.f12,
                                fontWeight = FontWeight.Medium,
                                color = McmColors.brandTextOnSoft,
                            )
                        }
                        if (error != null) {
                            Spacer(Modifier.height(McmSpace.s2))
                            Text(
                                text = "刷新失败：${error.orEmpty()}",
                                fontSize = McmFont.f12,
                                color = McmColors.brand,
                            )
                        }
                    }

                    if (d.hasCard) {
                        Spacer(Modifier.height(McmSpace.s3))
                        ProfileSectionCard {
                            Text(
                                "卡密充值",
                                fontSize = McmFont.f16,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                            )
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(
                                "输入卡密，确认后立即到账",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                            Spacer(Modifier.height(McmSpace.s3))
                            OutlinedTextField(
                                value = cardCode,
                                onValueChange = {
                                    cardCode = it
                                    if (cardError.isNotEmpty()) cardError = ""
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !cardBusy,
                                singleLine = true,
                                placeholder = {
                                    Text("请输入卡密", fontSize = McmFont.f14, color = McmColors.text4)
                                },
                                shape = RoundedCornerShape(McmRadius.md),
                                colors = profileInputColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                            )
                            ProfileInlineError(cardError)
                            Spacer(Modifier.height(McmSpace.s3))
                            McmLoadingButton(
                                text = "立即充值",
                                loading = cardBusy,
                                loadingText = "提交中…",
                                onClick = { submitCard() },
                                enabled = !cardBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(McmProfile.buttonHeight),
                                containerColor = McmColors.brandAction,
                                contentColor = McmColors.onBrand,
                                shape = RoundedCornerShape(McmProfile.buttonRadius),
                                textStyle = TextStyle(fontSize = McmFont.body, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }

                    if (d.hasOffline) {
                        Spacer(Modifier.height(McmSpace.s3))
                        ProfileSectionCard {
                            Text(
                                "线下转账",
                                fontSize = McmFont.f16,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                            )
                            Spacer(Modifier.height(McmSpace.s1))
                            Text(
                                "转账后提交申请，商家确认后到账",
                                fontSize = McmFont.f12,
                                color = McmColors.text3,
                            )
                            if (d.payee.isNotBlank()) {
                                Spacer(Modifier.height(McmSpace.s3))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(McmRadius.md))
                                        .background(McmColors.bg2)
                                        .padding(McmSpace.s3),
                                ) {
                                    Text(
                                        text = "收款信息：${d.payee}",
                                        fontSize = McmFont.f13,
                                        color = McmColors.text2,
                                    )
                                }
                            }
                            Spacer(Modifier.height(McmSpace.s3))
                            OutlinedTextField(
                                value = amount,
                                onValueChange = {
                                    amount = it
                                    if (offlineError.isNotEmpty()) offlineError = ""
                                },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !offlineBusy,
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        "转账金额（元）",
                                        fontSize = McmFont.f14,
                                        color = McmColors.text4,
                                    )
                                },
                                shape = RoundedCornerShape(McmRadius.md),
                                colors = profileInputColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            )
                            Spacer(Modifier.height(McmSpace.s3))
                            OutlinedTextField(
                                value = note,
                                onValueChange = { note = it },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !offlineBusy,
                                placeholder = {
                                    Text(
                                        "备注：转账时间 / 流水号 / 昵称",
                                        fontSize = McmFont.f14,
                                        color = McmColors.text4,
                                    )
                                },
                                shape = RoundedCornerShape(McmRadius.md),
                                colors = profileInputColors(),
                                minLines = 2,
                                maxLines = 4,
                            )
                            ProfileInlineError(offlineError)
                            Spacer(Modifier.height(McmSpace.s3))
                            McmLoadingButton(
                                text = "提交申请",
                                loading = offlineBusy,
                                loadingText = "提交中…",
                                onClick = { submitOffline() },
                                enabled = !offlineBusy,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(McmProfile.buttonHeight),
                                containerColor = McmColors.brandAction,
                                contentColor = McmColors.onBrand,
                                shape = RoundedCornerShape(McmProfile.buttonRadius),
                                textStyle = TextStyle(fontSize = McmFont.body, fontWeight = FontWeight.SemiBold),
                            )
                        }
                    }

                    if (!d.hasCard && !d.hasOffline) {
                        Spacer(Modifier.height(McmSpace.s3))
                        ProfileSectionCard {
                            Text(
                                "站点暂未开放充值，请联系管理员",
                                fontSize = McmFont.f14,
                                color = McmColors.text2,
                            )
                        }
                    }

                    if (d.applies.isNotEmpty()) {
                        Spacer(Modifier.height(McmSpace.s4))
                        SettingsGroup(
                            title = "申请记录",
                            rows = d.applies.map { apply ->
                                val done = apply.status == 1
                                ProfileRowSpec(
                                    title = "¥${apply.amount}",
                                    subtitle = listOf(apply.note, apply.createTime)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    value = if (done) "已到账" else "待确认",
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
}


/** 对齐 H5 money()：整数不带小数，有小数时去掉末尾 0（128.50 → 128.5）。 */
private fun formatChargeMoney(value: Double): String {
    val text = String.format(Locale.US, "%.2f", value)
    val trimmed = text.trimEnd('0').trimEnd('.')
    return if (trimmed.isEmpty() || trimmed == "-") "0" else trimmed
}

/**
 * 充值页四态映射（供 [ChargeScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无信息 → Loading；无信息 → Error(error ?: "加载失败")；有信息 → Content(info)。
 */
internal fun chargeStateOf(
    loading: Boolean,
    info: ChargeInfo?,
    error: String?,
): McmState<ChargeInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    else -> McmState.Content(info)
}

/** 充值页首屏骨架：余额卡 + 两块充值卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ChargeSkeleton() {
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
                Modifier.width(96.dp).height(12.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            McmSkeleton(
                Modifier.width(140.dp).height(30.dp),
                shape = RoundedCornerShape(McmRadius.xs),
            )
            McmSkeleton(
                Modifier.width(72.dp).height(24.dp),
                shape = RoundedCornerShape(McmRadius.full),
            )
        }
        repeat(2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                McmSkeleton(
                    Modifier.width(96.dp).height(16.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(McmRadius.md),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth().height(McmProfile.buttonHeight),
                    shape = RoundedCornerShape(McmProfile.buttonRadius),
                )
            }
        }
    }
}
