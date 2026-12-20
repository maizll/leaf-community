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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.api.profile.WalletInfo
import com.maizll.leafcommunity.data.api.profile.WalletRecord
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import java.util.Locale

private sealed interface WalletUi {
    data object Loading : WalletUi
    data class Error(val message: String) : WalletUi
    data class Loaded(val wallet: WalletInfo) : WalletUi
}

/**
 * 钱包页（overlay）。数据来自 mobile_community_get_wallet。
 * 视觉：白底圆角 12 余额卡 + 品牌红胶囊充值按钮 + 浅描边收支明细列表。
 * 对应 H5 openWalletPage：余额 + 积分 + 收支明细；
 * 站点未开通余额功能时显示说明（后端 enabled=0）；
 * 点击「充值」进入本包内的充值页 ChargeScreen（卡密 / 线下转账）。
 */
@Composable
fun WalletScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var ui by remember { mutableStateOf<WalletUi>(WalletUi.Loading) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        ui = WalletUi.Loading
        ui = try {
            WalletUi.Loaded(ProfileApi.getWallet())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            WalletUi.Error(e.message?.ifBlank { "加载失败" } ?: "加载失败")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when (val state = ui) {
            is WalletUi.Loading -> StateView(StateUi.Loading)
            is WalletUi.Error -> StateView(StateUi.Error(state.message), onRetry = { reloadKey++ })
            is WalletUi.Loaded -> WalletContent(
                wallet = state.wallet,
                onLogin = { nav.push("登录") { LoginScreen() } },
                onCharge = { nav.push("充值") { ChargeScreen() } },
            )
        }
    }
}

@Composable
private fun WalletContent(
    wallet: WalletInfo,
    onLogin: () -> Unit,
    onCharge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
    ) {
        when {
            !wallet.logged -> WalletHint(
                text = "登录后查看钱包",
                actionText = "去登录",
                onAction = onLogin,
            )

            !wallet.enabled -> {
                WalletHint(
                    text = "站点未开通余额功能",
                    subText = "需要在后台启用支付模块（子比支付）后才会显示",
                )
                if (wallet.points > 0) {
                    Spacer(Modifier.height(McmSpace.s4))
                    PointsCard(wallet.points)
                }
            }

            else -> {
                BalanceCard(wallet)
                Spacer(Modifier.height(McmSpace.s4))
                ProfilePrimaryButton(text = "充值", onClick = onCharge)
                Spacer(Modifier.height(McmSpace.s5))
                ProfileSectionTitle("收支明细")
                Spacer(Modifier.height(McmSpace.s2))
                if (wallet.records.isEmpty()) {
                    ProfileCard {
                        Text(
                            text = "还没有收支记录",
                            fontSize = McmFont.f13,
                            color = McmColors.text3,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = McmSpace.s4),
                        )
                    }
                } else {
                    ProfileListCard {
                        wallet.records.forEachIndexed { index, record ->
                            if (index > 0) ProfileDivider()
                            RecordRow(record)
                        }
                    }
                }
                if (wallet.pointsTasks.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s4))
                    ProfileSectionTitle("积分任务")
                    Spacer(Modifier.height(McmSpace.s2))
                    ProfileCard {
                        Column(Modifier.fillMaxWidth().padding(McmSpace.s4)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("今日免费积分", fontSize = McmFont.f13, color = McmColors.text2, modifier = Modifier.weight(1f))
                                Text("${wallet.todayFreePoints}" + if (wallet.freePointsMax > 0) " / ${wallet.freePointsMax}" else "", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.brand)
                            }
                            Spacer(Modifier.height(8.dp))
                            wallet.pointsTasks.forEach { t ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(t.title, fontSize = McmFont.f13, fontWeight = FontWeight.Medium, color = McmColors.text)
                                        if (t.desc.isNotBlank()) Text(t.desc, fontSize = McmFont.f11, color = McmColors.text4, maxLines = 2)
                                    }
                                    Text("+${t.points} 积分", fontSize = McmFont.f12, fontWeight = FontWeight.SemiBold, color = McmColors.brand)
                                }
                            }
                        }
                    }
                }
                if (wallet.pointRecords.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s5))
                    ProfileSectionTitle("积分明细")
                    Spacer(Modifier.height(McmSpace.s2))
                    ProfileListCard {
                        wallet.pointRecords.forEachIndexed { index, record ->
                            if (index > 0) ProfileDivider()
                            RecordRow(record)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(McmSpace.s6))
    }
}

@Composable
private fun BalanceCard(wallet: WalletInfo) {
    ProfileCard {
        Text("账户余额（元）", fontSize = McmFont.f12, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        Text(
            text = formatMoney(wallet.balance),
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
                text = "积分 ${wallet.points}",
                fontSize = McmFont.f12,
                fontWeight = FontWeight.Medium,
                color = McmColors.brand,
            )
        }
    }
}

@Composable
private fun PointsCard(points: Int) {
    ProfileCard {
        Text("积分", fontSize = McmFont.f12, color = McmColors.text3)
        Spacer(Modifier.height(McmSpace.s1))
        Text(
            text = points.toString(),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = McmColors.text,
        )
    }
}

@Composable
private fun WalletHint(
    text: String,
    subText: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    ProfileCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = McmSpace.s2),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .width(48.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.brandSoft),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    imageVector = ProfileIcons.Wallet,
                    contentDescription = null,
                    tint = McmColors.brand,
                    modifier = Modifier.width(24.dp).height(24.dp),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            Text(
                text = text,
                fontSize = McmFont.f15,
                fontWeight = FontWeight.Medium,
                color = McmColors.text,
                textAlign = TextAlign.Center,
            )
            if (!subText.isNullOrBlank()) {
                Spacer(Modifier.height(McmSpace.s2))
                Text(
                    text = subText,
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionText != null && onAction != null) {
                Spacer(Modifier.height(McmSpace.s4))
                androidx.compose.material3.Button(
                    onClick = onAction,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = McmColors.brand,
                        contentColor = McmColors.bg,
                    ),
                    shape = RoundedCornerShape(McmRadius.full),
                    modifier = Modifier.height(40.dp),
                ) {
                    Text(actionText, fontSize = McmFont.f14, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}

@Composable
private fun RecordRow(record: WalletRecord) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = record.type.ifBlank { "余额变动" },
                fontSize = McmFont.f14,
                fontWeight = FontWeight.Medium,
                color = McmColors.text,
            )
            if (record.desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(record.desc, fontSize = McmFont.f12, color = McmColors.text3)
            }
            if (record.time.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(record.time, fontSize = McmFont.f11, color = McmColors.text4)
            }
        }
        Spacer(Modifier.width(McmSpace.s3))
        val v = record.value
        val sign = if (v > 0) "+" else ""
        Text(
            text = sign + formatMoney(v),
            fontSize = McmFont.f15,
            fontWeight = FontWeight.SemiBold,
            color = when {
                v > 0 -> McmColors.accentGreen
                v < 0 -> McmColors.text
                else -> McmColors.text3
            },
        )
    }
}

/** 对齐 H5 money()：整数不带小数，有小数时去掉末尾 0（128.50 → 128.5）。 */
private fun formatMoney(value: Double): String {
    val text = String.format(Locale.US, "%.2f", value)
    val trimmed = text.trimEnd('0').trimEnd('.')
    return if (trimmed.isEmpty() || trimmed == "-") "0" else trimmed
}
