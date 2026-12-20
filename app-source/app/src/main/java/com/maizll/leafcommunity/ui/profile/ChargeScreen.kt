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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.ChargeApply
import com.maizll.leafcommunity.data.api.profile.ChargeInfo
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
            session.user == null && !session.ready -> StateView(StateUi.Loading)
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

    Box(Modifier.fillMaxSize()) {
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
                                color = McmColors.brand,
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
                        ProfileCard {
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
                            ProfilePrimaryButton(
                                text = if (cardBusy) "提交中…" else "立即充值",
                                onClick = { submitCard() },
                                enabled = !cardBusy,
                            )
                        }
                    }

                    if (d.hasOffline) {
                        Spacer(Modifier.height(McmSpace.s3))
                        ProfileCard {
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
                            ProfilePrimaryButton(
                                text = if (offlineBusy) "提交中…" else "提交申请",
                                onClick = { submitOffline() },
                                enabled = !offlineBusy,
                            )
                        }
                    }

                    if (!d.hasCard && !d.hasOffline) {
                        Spacer(Modifier.height(McmSpace.s3))
                        ProfileCard {
                            Text(
                                "站点暂未开放充值，请联系管理员",
                                fontSize = McmFont.f14,
                                color = McmColors.text2,
                            )
                        }
                    }

                    if (d.applies.isNotEmpty()) {
                        Spacer(Modifier.height(McmSpace.s5))
                        ProfileSectionTitle("申请记录")
                        Spacer(Modifier.height(McmSpace.s2))
                        ProfileListCard {
                            d.applies.forEachIndexed { index, apply ->
                                if (index > 0) ProfileDivider()
                                ChargeApplyRow(apply)
                            }
                        }
                    }

                    Spacer(Modifier.height(McmSpace.s6))
                }
            }
        }
    }
}

@Composable
private fun ChargeApplyRow(apply: ChargeApply) {
    val done = apply.status == 1
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = "¥${apply.amount}",
                fontSize = McmFont.f15,
                fontWeight = FontWeight.Medium,
                color = McmColors.text,
            )
            if (apply.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(apply.note, fontSize = McmFont.f12, color = McmColors.text3)
            }
            if (apply.createTime.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(apply.createTime, fontSize = McmFont.f11, color = McmColors.text4)
            }
        }
        Text(
            text = if (done) "已到账" else "待确认",
            fontSize = McmFont.f13,
            fontWeight = FontWeight.Medium,
            color = if (done) McmColors.accentGreen else McmColors.accentOrange,
        )
    }
}

/** 对齐 H5 money()：整数不带小数，有小数时去掉末尾 0（128.50 → 128.5）。 */
private fun formatChargeMoney(value: Double): String {
    val text = String.format(Locale.US, "%.2f", value)
    val trimmed = text.trimEnd('0').trimEnd('.')
    return if (trimmed.isEmpty() || trimmed == "-") "0" else trimmed
}
