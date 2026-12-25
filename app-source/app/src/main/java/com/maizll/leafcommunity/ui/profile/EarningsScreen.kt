package com.maizll.leafcommunity.ui.profile

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import com.maizll.leafcommunity.ui.theme.McmText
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.maizll.leafcommunity.data.api.profile.EarningOrder
import com.maizll.leafcommunity.data.api.profile.EarningsInfo
import com.maizll.leafcommunity.data.api.profile.WithdrawInfo
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import kotlinx.coroutines.launch
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/** 创作分成 / 推广中心只读汇总（mobile_community_get_earnings）。 */
@Composable
fun EarningsScreen(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val toast = com.maizll.leafcommunity.ui.common.LocalMcmToast.current

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<EarningsInfo?>(null) }
    var withdraw by remember { mutableStateOf<WithdrawInfo?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    val session by Session.state.collectAsState()

    LaunchedEffect(reloadKey, session.user?.id) {
        loading = true
        error = null
        try {
            info = ProfileApi.getEarnings()
            withdraw = runCatching { ProfileApi.getWithdraw() }.getOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时收益与提现内容
        McmStateView(
            state = earningsStateOf(loading = loading, info = info, error = error),
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { EarningsSkeleton() },
            empty = { EmptyState("站点未开启创作分成或推广中心") },
        ) { e ->
            Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(McmSpace.gutter),
                    ) {
                        if (e.income.enabled) {
                            MetricCard(
                                title = "创作分成",
                                primaryLabel = "累计收入",
                                primaryValue = "￥${"%.2f".format(e.income.allSum)}",
                                rows = listOf(
                                    "今日收入" to "￥${"%.2f".format(e.income.todaySum)}",
                                    "今日订单" to "${e.income.todayCount} 笔",
                                    "分成订单" to "${e.income.allCount} 笔",
                                    "参与分成内容" to "${e.income.posts} 篇",
                                    "分成比例" to "${e.income.ratio}%",
                                ),
                            )
                            if (e.incomeOrders.isNotEmpty()) {
                                Spacer(Modifier.height(McmSpace.s3))
                                OrderListCard(title = "分成明细", orders = e.incomeOrders, emptyText = "暂无分成订单")
                            }
                            Spacer(Modifier.height(McmSpace.s3))
                        }
                        if (e.rebate.enabled) {
                            MetricCard(
                                title = "推广中心",
                                primaryLabel = "累计佣金",
                                primaryValue = "￥${"%.2f".format(e.rebate.allSum)}",
                                rows = listOf(
                                    "可提现佣金" to "￥${"%.2f".format(e.rebate.effectiveSum)}",
                                    "可提现订单" to "${e.rebate.effectiveCount} 笔",
                                    "累计订单" to "${e.rebate.allCount} 笔",
                                    "佣金比例" to "${e.rebate.ratio}%",
                                    "提现状态" to if (e.rebate.withdrawPending) "提现处理中" else "暂无处理中提现",
                                ),
                            )
                            if (e.rebateLink.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Column(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(McmRadius.md)).background(McmColors.bg2).padding(12.dp),
                                ) {
                                    Text("我的推广链接", fontSize = McmFont.f12, color = McmColors.text3)
                                    Spacer(Modifier.height(4.dp))
                                    Text(e.rebateLink, fontSize = McmFont.f11, color = McmColors.text2, maxLines = 2)
                                    Spacer(Modifier.height(6.dp))
                                    McmPressable(
                                        onClick = {
                                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            runCatching { cm?.setPrimaryClip(ClipData.newPlainText("推广链接", e.rebateLink)) }
                                                .onSuccess { toast.show("推广链接已复制") }
                                                .onFailure { toast.show("复制失败") }
                                        },
                                        shape = RoundedCornerShape(McmRadius.full),
                                    ) {
                                        Text(
                                            text = "复制链接",
                                            fontSize = McmFont.f12,
                                            color = McmColors.brandTextOnSoft,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(McmRadius.full))
                                                .background(McmColors.brandSoft)
                                                .padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                            if (e.rebateOrders.isNotEmpty()) {
                                Spacer(Modifier.height(McmSpace.s3))
                                OrderListCard(title = "佣金明细", orders = e.rebateOrders, emptyText = "暂无佣金订单")
                            }
                        }
                        withdraw?.let { w ->
                            if (w.enabled) {
                                Spacer(Modifier.height(McmSpace.s3))
                                WithdrawCard(w, onDone = { reloadKey++ })
                            }
                        }
                        if (error != null) {
                            Spacer(Modifier.height(McmSpace.s2))
                            Text("刷新失败：${error.orEmpty()}", fontSize = McmFont.f11, color = McmColors.text4)
                        }
                    Spacer(Modifier.height(McmSpace.s6))
                }
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    primaryLabel: String,
    primaryValue: String,
    rows: List<Pair<String, String>>,
) {
    ProfileSectionCard {
        Text(
            text = title,
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s3))
        Text(primaryLabel, fontSize = McmFont.f12, color = McmColors.text3)
        Spacer(Modifier.height(2.dp))
        Text(primaryValue, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = McmColors.brand)
        Spacer(Modifier.height(McmSpace.s3))
        rows.forEach { (k, v) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            ) {
                Text(k, fontSize = McmFont.caption, color = McmColors.text3, modifier = Modifier.weight(1f))
                Text(v, fontSize = McmFont.caption, color = McmColors.text2, style = McmText.tnum)
            }
        }
    }
}


@Composable
private fun OrderListCard(title: String, orders: List<EarningOrder>, emptyText: String) {
    // 模板 A：分组标题 13/600 + 白卡行（标题 15/600 + 副标题 12 text3 + trailing 金额）
    SettingsGroup(
        title = title,
        rows = if (orders.isEmpty()) {
            listOf(ProfileRowSpec(title = emptyText, showArrow = false))
        } else {
            orders.map { o ->
                ProfileRowSpec(
                    title = o.title.ifBlank { "订单" },
                    subtitle = listOf(o.time, o.orderNum, o.statusText.ifBlank { o.status.toString() })
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    value = "￥${"%.2f".format(o.amount)}",
                    showArrow = false,
                )
            }
        },
    )
}

@Composable
private fun WithdrawCard(w: WithdrawInfo, onDone: () -> Unit = {}) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var showApply by remember { mutableStateOf(false) }
    var amount by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var applying by remember { mutableStateOf(false) }
    var showCollection by remember { mutableStateOf(false) }
    var wechatId by remember { mutableStateOf(0L) }
    var alipayId by remember { mutableStateOf(0L) }
    var alipayAccount by remember { mutableStateOf(w.collectionAccount) }
    var uploadingPick by remember { mutableStateOf("") }
    var savingCollection by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && uploadingPick.isNotBlank()) {
            val kind = uploadingPick
            uploadingPick = ""
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException("读取图片失败")
                    if (bytes.size > 8 * 1024 * 1024) throw IllegalStateException("图片不能超过 8MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = if (mime.contains("png", true)) "png" else "jpg"
                    val up = ProfileApi.uploadImage(bytes, "collection_${System.currentTimeMillis()}.$ext", mime)
                    if (up.id > 0) {
                        if (kind == "wechat") wechatId = up.id else alipayId = up.id
                        toast.show("${if (kind == "wechat") "微信" else "支付宝"}收款码已上传")
                    }
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "上传失败" } ?: "上传失败")
                }
            }
        }
    }
    ProfileSectionCard {
        Text(
            text = "提现",
            fontSize = McmFont.noteTitle,
            lineHeight = McmFont.noteTitleLine,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Text("可提现金额", fontSize = McmFont.f12, color = McmColors.text3)
        Spacer(Modifier.height(2.dp))
        Text("￥${"%.2f".format(w.available)}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = McmColors.brand)
        Spacer(Modifier.height(McmSpace.s2))
        Text(
            text = if (w.pendingPrice > 0) "提现处理中：￥${"%.2f".format(w.pendingPrice)}" else if (!w.collectionOk) "请先完成收款设置" else if (w.lowest > 0) "最低提现 ￥${"%.2f".format(w.lowest)}" else "可申请提现",
            fontSize = McmFont.f12,
            color = if (w.pendingPrice > 0 || !w.collectionOk) McmColors.text3 else McmColors.text2,
        )
        Spacer(Modifier.height(McmSpace.s2))
        Row(modifier = Modifier.fillMaxWidth()) {
            Text("推广佣金 ￥${"%.2f".format(w.rebateSum)}", fontSize = McmFont.f11, color = McmColors.text4, modifier = Modifier.weight(1f))
            Text("创作分成 ￥${"%.2f".format(w.incomeSum)}", fontSize = McmFont.f11, color = McmColors.text4)
        }
        if (w.balanceSum > 0) {
            Spacer(Modifier.height(2.dp))
            Text("余额 ￥${"%.2f".format(w.balanceSum)}", fontSize = McmFont.f11, color = McmColors.text4)
        }
        if (w.feePercent > 0) {
            Spacer(Modifier.height(2.dp))
            Text("手续费 ${w.feePercent}%", fontSize = McmFont.f11, color = McmColors.text4)
        }
        if (w.textDetails.isNotBlank()) {
            Spacer(Modifier.height(McmSpace.s2))
            Text(w.textDetails, fontSize = McmFont.f11, color = McmColors.text4)
        }
        Spacer(Modifier.height(McmSpace.s3))
        val canApply = w.collectionOk && w.pendingPrice <= 0 && w.available > 0
        McmPressable(
            onClick = {
                amount = "%.2f".format(w.available)
                message = ""
                showApply = true
            },
            enabled = canApply,
            shape = RoundedCornerShape(McmRadius.full),
            disabledAlpha = 1f,
        ) {
            Text(
                text = when {
                    !w.collectionOk -> "请先完成收款设置"
                    w.pendingPrice > 0 -> "提现处理中"
                    w.available <= 0 -> "暂无可提现金额"
                    else -> "申请提现"
                },
                fontSize = McmFont.f13,
                fontWeight = FontWeight.Medium,
                color = if (canApply) McmColors.brandTextOnSoft else McmColors.text4,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(if (canApply) McmColors.brandSoft else McmColors.bg2)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        McmPressable(
            onClick = { showCollection = true },
            shape = RoundedCornerShape(McmRadius.full),
        ) {
            Text(
                text = if (w.collectionOk) "修改收款设置" else "设置收款码",
                fontSize = McmFont.f12,
                color = McmColors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(McmColors.bg2)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }
        if (w.records.isNotEmpty()) {
            Spacer(Modifier.height(McmSpace.s3))
            Text("提现记录", fontSize = McmFont.f13, fontWeight = FontWeight.SemiBold, color = McmColors.text2)
            Spacer(Modifier.height(4.dp))
            w.records.forEach { r ->
                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = r.title.ifBlank { "提现申请" },
                            fontSize = McmFont.f12,
                            color = McmColors.text,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "￥${"%.2f".format(r.amount)}",
                            fontSize = McmFont.f12,
                            fontWeight = FontWeight.Medium,
                            color = McmColors.brand,
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = r.time + if (r.fee > 0) " · 手续费 ￥${"%.2f".format(r.fee)}" else "",
                            fontSize = McmFont.f11,
                            color = McmColors.text4,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        Text(r.statusText, fontSize = McmFont.f11, color = if (r.status == 2) McmColors.badgeV else McmColors.text3)
                    }
                    if (r.message.isNotBlank()) {
                        Text(r.message, fontSize = McmFont.f11, color = McmColors.text4, maxLines = 2)
                    }
                }
            }
        }
    }

    if (showApply) {
        AlertDialog(
            onDismissRequest = { if (!applying) showApply = false },
            title = { Text("申请提现") },
            text = {
                Column {
                    Text("可提现 ￥${"%.2f".format(w.available)}", fontSize = McmFont.f12, color = McmColors.text3)
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedTextField(
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10) },
                        enabled = !applying,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("提现金额", fontSize = McmFont.f12) },
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(200) },
                        enabled = !applying,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text("留言（选填）", fontSize = McmFont.f12) },
                    )
                }
            },
            confirmButton = {
                TextButton(enabled = !applying, onClick = {
                    val a = amount.toDoubleOrNull() ?: 0.0
                    if (a <= 0 || a > w.available + 0.001) {
                        toast.show("请输入不超过可提现金额的金额")
                        return@TextButton
                    }
                    if (w.lowest > 0 && a < w.lowest) {
                        toast.show("最低提现 ￥${"%.2f".format(w.lowest)}")
                        return@TextButton
                    }
                    if (w.applyNonce.isBlank()) {
                        toast.show("提现凭证失效，请刷新后重试")
                        return@TextButton
                    }
                    applying = true
                    scope.launch {
                        try {
                            val (ok, msg) = ShopApi.applyWithdraw(
                                userId = w.userId,
                                nonce = w.applyNonce,
                                rebateIds = w.rebateIds,
                                incomeIds = w.incomeIds,
                                effectiveSum = w.effectiveSum,
                                amount = a,
                                message = message,
                            )
                            toast.show(msg.ifBlank { if (ok) "申请已提交" else "提现申请失败" })
                            if (ok) {
                                showApply = false
                                onDone()
                            }
                        } catch (e: Exception) {
                            toast.show(e.message?.ifBlank { "提现申请失败" } ?: "提现申请失败")
                        } finally {
                            applying = false
                        }
                    }
                }) { Text(if (applying) "提交中…" else "提交申请", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!applying) showApply = false }) { Text("取消") } },
        )
    }

    if (showCollection) {
        AlertDialog(
            onDismissRequest = { if (!savingCollection) showCollection = false },
            title = { Text("收款设置") },
            text = {
                Column {
                    Text("请上传微信/支付宝收款码（至少一个）；也可填写支付宝账号", fontSize = McmFont.f12, color = McmColors.text3)
                    Spacer(Modifier.height(McmSpace.s2))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !savingCollection, onClick = { uploadingPick = "wechat"; picker.launch("image/*") }) {
                            Text(if (wechatId > 0) "微信收款码已选" else "选择微信收款码", color = McmColors.brand)
                        }
                        TextButton(enabled = !savingCollection, onClick = { uploadingPick = "alipay"; picker.launch("image/*") }) {
                            Text(if (alipayId > 0) "支付宝收款码已选" else "选择支付宝收款码", color = McmColors.brand)
                        }
                    }
                    OutlinedTextField(
                        value = alipayAccount,
                        onValueChange = { alipayAccount = it.take(80) },
                        enabled = !savingCollection,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("支付宝账号（可选）", fontSize = McmFont.f12) },
                    )
                    if (w.collectionOk) {
                        Spacer(Modifier.height(4.dp))
                        Text("当前已设置收款方式；重新上传将覆盖对应收款码", fontSize = McmFont.f11, color = McmColors.text4)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !savingCollection && (wechatId > 0L || alipayId > 0L || alipayAccount.isNotBlank()),
                    onClick = {
                        if (savingCollection) return@TextButton
                        savingCollection = true
                        scope.launch {
                            try {
                                ProfileApi.saveWithdrawCollection(wechatId, alipayId, alipayAccount)
                                toast.show("收款设置已保存")
                                showCollection = false
                                onDone()
                            } catch (e: Exception) {
                                toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
                            } finally {
                                savingCollection = false
                            }
                        }
                    },
                ) { Text(if (savingCollection) "保存中…" else "保存", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!savingCollection) showCollection = false }) { Text("取消") } },
        )
    }
}

/**
 * 创作分成/推广中心四态映射（供 [EarningsScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 加载中且无数据 → Loading；无数据 → Error(error ?: "加载失败")；两项均未开启 → Empty；否则 → Content(info)。
 */
internal fun earningsStateOf(
    loading: Boolean,
    info: EarningsInfo?,
    error: String?,
): McmState<EarningsInfo> = when {
    loading && info == null -> McmState.Loading
    info == null -> McmState.Error(error ?: "加载失败")
    !info.income.enabled && !info.rebate.enabled -> McmState.Empty
    else -> McmState.Content(info)
}

/** 收益页首屏骨架：2 张汇总卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun EarningsSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
    ) {
        repeat(2) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            ) {
                McmSkeleton(Modifier.width(96.dp).height(15.dp), shape = RoundedCornerShape(McmRadius.xs))
                McmSkeleton(Modifier.width(64.dp).height(12.dp), shape = RoundedCornerShape(McmRadius.xs))
                McmSkeleton(Modifier.width(140.dp).height(24.dp), shape = RoundedCornerShape(McmRadius.xs))
                repeat(3) {
                    McmSkeleton(
                        Modifier.fillMaxWidth().height(12.dp),
                        shape = RoundedCornerShape(McmRadius.xs),
                    )
                }
            }
        }
    }
}
