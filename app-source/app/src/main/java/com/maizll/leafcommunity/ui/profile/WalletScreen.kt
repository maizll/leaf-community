package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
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
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import java.util.Locale

internal sealed interface WalletUi {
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
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / content 时钱包内容
        McmStateView(
            state = walletStateOf(ui),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { WalletSkeleton() },
            content = { wallet ->
                WalletContent(
                    wallet = wallet,
                    onLogin = { nav.push("登录") { LoginScreen() } },
                    onCharge = { nav.push("充值") { ChargeScreen() } },
                )
            },
        )
    }
}

@Composable
internal fun WalletContent(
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
                WalletSectionTitle("收支明细")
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
                    WalletSectionTitle("积分任务")
                    Spacer(Modifier.height(McmSpace.s2))
                    ProfileListCard {
                        // 模板 A 行：今日免费积分（标题 + trailing 数值）
                        WalletListRow(
                            title = "今日免费积分",
                            subtitle = null,
                            trailing = "${wallet.todayFreePoints}" +
                                if (wallet.freePointsMax > 0) " / ${wallet.freePointsMax}" else "",
                            boldTrailing = true,
                        )
                        wallet.pointsTasks.forEach { t ->
                            ProfileDivider()
                            WalletListRow(
                                title = t.title,
                                subtitle = t.desc.takeIf { it.isNotBlank() },
                                trailing = "+${t.points} 积分",
                                boldTrailing = true,
                            )
                        }
                    }
                }
                if (wallet.pointRecords.isNotEmpty()) {
                    Spacer(Modifier.height(McmSpace.s5))
                    WalletSectionTitle("积分明细")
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
                color = McmColors.brandTextOnSoft,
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
                    tint = McmColors.brandTextOnSoft,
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
                        containerColor = McmColors.brandOnWhite,
                        contentColor = McmColors.onBrand,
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
            .heightIn(min = 52.dp)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = record.type.ifBlank { "余额变动" },
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (record.desc.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = record.desc,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (record.time.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = record.time,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    style = McmText.tnum,
                    maxLines = 1,
                )
            }
        }
        Spacer(Modifier.width(McmSpace.s3))
        val v = record.value
        val sign = if (v > 0) "+" else ""
        Text(
            text = sign + formatMoney(v),
            fontSize = McmFont.noteTitle,
            fontWeight = FontWeight.SemiBold,
            style = McmText.tnum,
            color = when {
                v > 0 -> McmColors.accentGreen
                v < 0 -> McmColors.text
                else -> McmColors.text3
            },
        )
    }
}

/** 模板 A 通用的「标题 + 副标题 + trailing 数值」行（积分任务用）。 */
@Composable
private fun WalletListRow(
    title: String,
    subtitle: String?,
    trailing: String,
    boldTrailing: Boolean = false,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = McmFont.noteTitle,
                lineHeight = McmFont.noteTitleLine,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = McmFont.caption,
                    color = McmColors.text3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(McmSpace.s3))
        Text(
            text = trailing,
            fontSize = McmFont.caption,
            fontWeight = if (boldTrailing) FontWeight.SemiBold else FontWeight.Normal,
            color = if (boldTrailing) McmColors.brandText else McmColors.text3,
            style = McmText.tnum,
            maxLines = 1,
        )
    }
}

/** 模板 A 分组标题：13sp/600 text3。 */
@Composable
private fun WalletSectionTitle(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f13,
        fontWeight = FontWeight.SemiBold,
        color = McmColors.text3,
        maxLines = 1,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/** 对齐 H5 money()：整数不带小数，有小数时去掉末尾 0（128.50 → 128.5）。 */
private fun formatMoney(value: Double): String {
    val text = String.format(Locale.US, "%.2f", value)
    val trimmed = text.trimEnd('0').trimEnd('.')
    return if (trimmed.isEmpty() || trimmed == "-") "0" else trimmed
}

/** 钱包页状态映射（供 [WalletScreen] 与单测共用）：Loading / Error / Loaded(wallet)。 */
internal fun walletStateOf(ui: WalletUi): McmState<WalletInfo> = when (ui) {
    is WalletUi.Loading -> McmState.Loading
    is WalletUi.Error -> McmState.Error(ui.message)
    is WalletUi.Loaded -> McmState.Content(ui.wallet)
}

/** 钱包页首屏骨架：余额卡 + 充值按钮 + 3 行明细卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun WalletSkeleton() {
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
        McmSkeleton(
            Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(McmRadius.full),
        )
        repeat(3) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(McmSpace.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
                ) {
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.6f).height(14.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                    McmSkeleton(
                        Modifier.fillMaxWidth(0.4f).height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
                McmSkeleton(
                    Modifier.width(56.dp).height(15.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
