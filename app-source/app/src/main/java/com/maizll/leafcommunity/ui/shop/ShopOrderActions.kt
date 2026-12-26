package com.maizll.leafcommunity.ui.shop

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.LocalContext
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.ui.common.McmBottomSheet
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.maizll.leafcommunity.data.api.shop.AfterSaleInfo
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.afterSaleNeedsPrice
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.theme.rememberMcmSubmitFeedback
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/*
 * 订单评价 / 售后弹窗（真实接口）：
 *   评价 mobile_community_submit_order_comment（postWrite）
 *   售后 mobile_community_get_after_sale（读） / mobile_community_apply_after_sale（postWrite）
 */

/** 订单评价：三维评分（商品/服务/物流，1-5 星）+ 文字，字段对齐 H5 openOrderComment。 */
@Composable
internal fun ShopOrderCommentDialog(
    orderId: Long,
    title: String,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var scoreProduct by remember { mutableStateOf(5) }
    var scoreService by remember { mutableStateOf(5) }
    var scoreShipping by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var imgIds by remember { mutableStateOf(listOf<Long>()) }
    var imgUrls by remember { mutableStateOf(listOf<String>()) }
    var uploading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !uploading && imgIds.size < 3) {
            uploading = true
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException("读取图片失败")
                    if (bytes.size > 8 * 1024 * 1024) throw IllegalStateException("图片不能超过 8MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = when {
                        mime.contains("png", true) -> "png"
                        mime.contains("webp", true) -> "webp"
                        else -> "jpg"
                    }
                    val up = ProfileApi.uploadImage(bytes, "review_${System.currentTimeMillis()}.$ext", mime)
                    if (up.id > 0) imgIds = imgIds + up.id
                    if (up.url.isNotBlank()) imgUrls = imgUrls + up.url
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "上传失败" } ?: "上传失败")
                } finally {
                    uploading = false
                }
            }
        }
    }

    fun submit() {
        if (submitting) return
        if (scoreProduct < 1 || scoreService < 1) {
            error = "请给商品和服务打分"
            return
        }
        error = null
        submitting = true
        scope.launch {
            try {
                ShopApi.submitOrderComment(
                    orderId = orderId,
                    comment = comment.trim(),
                    scoreProduct = scoreProduct,
                    scoreService = scoreService,
                    scoreShipping = scoreShipping,
                    imgIds = imgIds,
                )
                toast.show("评价成功")
                submitting = false
                onDone()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                submitting = false
                error = shopErrorMessage(e)
            }
        }
    }

    Dialog(onDismissRequest = { if (!submitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.lg))
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.lg))
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(McmSpace.s4),
        ) {
            Text(
                text = "评价订单",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
            if (title.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(text = title, fontSize = McmFont.f12, color = McmColors.text3)
            }
            Spacer(Modifier.height(McmSpace.s2))
            ShopStarRow("商品", scoreProduct, enabled = !submitting) { scoreProduct = it }
            ShopStarRow("服务", scoreService, enabled = !submitting) { scoreService = it }
            ShopStarRow("物流", scoreShipping, enabled = !submitting) { scoreShipping = it }
            Spacer(Modifier.height(McmSpace.s2))
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it; error = null },
                placeholder = { Text("说说这次的体验（选填）") },
                maxLines = 3,
                enabled = !submitting,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s2))
            Row(verticalAlignment = Alignment.CenterVertically) {
                imgUrls.forEach { url ->
                    McmImage(
                        model = url,
                        contentDescription = "评价图片",
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        background = McmColors.bg2,
                    )
                }
                if (imgIds.size < 3) {
                    TextButton(enabled = !submitting && !uploading, onClick = { picker.launch("image/*") }) {
                        Text(if (uploading) "上传中…" else "+ 添加图片", fontSize = McmFont.f12, color = McmColors.brand)
                    }
                }
            }
            error?.let {
                Spacer(Modifier.height(McmSpace.s2))
                ShopErrorText(it)
            }
            Spacer(Modifier.height(McmSpace.s3))
            Row {
                TextButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("取消", fontSize = McmFont.f14, color = McmColors.text3)
                }
                McmLoadingButton(
                    text = "提交评价",
                    loading = submitting,
                    loadingText = "提交中…",
                    onClick = { submit() },
                    enabled = !submitting,
                    modifier = Modifier.weight(1f).height(48.dp),
                    containerColor = McmColors.brandOnWhite,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.f14),
                )
            }
        }
    }
}

@Composable
private fun ShopStarRow(
    label: String,
    score: Int,
    enabled: Boolean,
    onScore: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = McmSpace.s1),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = McmFont.f13,
            color = McmColors.text2,
            modifier = Modifier.width(48.dp),
        )
        Spacer(Modifier.width(McmSpace.s1))
        for (i in 1..5) {
            McmPressable(
                onClick = { onScore(i) },
                enabled = enabled,
                shape = RoundedCornerShape(McmRadius.full),
                disabledAlpha = 1f,
            ) {
                Text(
                    text = if (i <= score) "★" else "☆",
                    fontSize = McmFont.f22,
                    color = if (i <= score) McmColors.brand else McmColors.text4,
                    modifier = Modifier.padding(horizontal = McmSpace.s1, vertical = 2.dp),
                )
            }
        }
    }
}

/**
 * 售后申请弹窗：
 *  1) get_after_sale 取当前状态、可申请类型（can_apply 白名单）、每种类型的原因、退款上限；
 *  2) 选类型 → 选原因 → 退款类填金额 → 填说明；
 *  3) apply_after_sale 提交，成功后回调刷新订单详情。
 */
@Composable
internal fun ShopAfterSaleDialog(
    orderId: Long,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    // 第一阶段接线：提交结果的触觉反馈（成功 Confirm / 失败 Reject）
    val submitFeedback = rememberMcmSubmitFeedback()
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<AfterSaleInfo?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var selectedKey by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var remark by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(orderId, attempt) {
        loading = true
        loadError = null
        error = null
        try {
            val i = ShopApi.getAfterSale(orderId)
            info = i
            val first = i.types.firstOrNull()
            selectedKey = first?.key.orEmpty()
            reason = first?.reasons?.firstOrNull().orEmpty()
            priceText = if (first != null && afterSaleNeedsPrice(first.key)) formatShopPrice(i.maxPrice) else ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            info = null
            loadError = shopErrorMessage(e)
        } finally {
            loading = false
        }
    }

    val current = info?.types?.firstOrNull { it.key == selectedKey }
    val needPrice = current != null && afterSaleNeedsPrice(current.key)

    fun submit() {
        val i = info
        val t = current
        if (submitting || i == null || t == null) return
        if (!i.canApply) {
            error = "当前订单状态暂不可申请售后"
            return
        }
        val priceValue: Double? = if (afterSaleNeedsPrice(t.key)) {
            val p = priceText.trim().toDoubleOrNull()
            when {
                p == null || p <= 0 -> {
                    error = "请输入退款金额"
                    return
                }
                i.maxPrice > 0 && p > i.maxPrice -> {
                    error = "退款金额不超过实付金额 ${formatShopPrice(i.maxPrice)}"
                    return
                }
                else -> p
            }
        } else {
            null
        }
        error = null
        submitting = true
        scope.launch {
            try {
                ShopApi.applyAfterSale(
                    orderId = orderId,
                    type = t.key,
                    reason = reason.trim(),
                    remark = remark.trim(),
                    price = priceValue,
                )
                toast.show("已提交，等待商家处理")
                submitFeedback(true)
                submitting = false
                onDone()
                onDismiss()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                submitting = false
                submitFeedback(false)
                error = shopErrorMessage(e)
            }
        }
    }

    McmBottomSheet(onDismissRequest = { if (!submitting) onDismiss() }) { hide ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = McmSpace.gutter)
                .padding(bottom = McmSpace.s4),
        ) {
            Text(
                text = "申请售后",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            Spacer(Modifier.height(McmSpace.s2))
            when {
                loading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        color = McmColors.brand,
                        strokeWidth = 2.dp,
                        modifier = Modifier.width(18.dp).height(18.dp),
                    )
                    Spacer(Modifier.width(McmSpace.s2))
                    Text("正在读取售后信息…", fontSize = McmFont.f13, color = McmColors.text3)
                }
                loadError != null -> Column {
                    ShopErrorText(loadError.orEmpty())
                    Spacer(Modifier.height(McmSpace.s2))
                    Row {
                        TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                            Text("关闭", fontSize = McmFont.f13, color = McmColors.text3)
                        }
                        TextButton(onClick = { attempt += 1 }, modifier = Modifier.weight(1f)) {
                            Text("重试", fontSize = McmFont.f13, color = McmColors.brand)
                        }
                    }
                }
                info != null && !info!!.canApply -> Column {
                    Text(
                        text = "当前状态：" + info!!.statusText.ifBlank { "处理中" } + "，暂不可重复申请",
                        fontSize = McmFont.f13,
                        color = McmColors.text2,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brandFill,
                            contentColor = McmColors.onBrand,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("知道了", fontSize = McmFont.f14)
                    }
                }
                info != null && info!!.types.isEmpty() -> Column {
                    Text(
                        text = "这件商品当前不支持申请售后",
                        fontSize = McmFont.f13,
                        color = McmColors.text2,
                    )
                    Spacer(Modifier.height(McmSpace.s3))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(McmRadius.full),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = McmColors.brandFill,
                            contentColor = McmColors.onBrand,
                        ),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text("知道了", fontSize = McmFont.f14)
                    }
                }
                info != null && current != null -> Column {
                    Text(
                        text = "选择售后类型",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    ) {
                        info!!.types.forEachIndexed { index, t ->
                            if (index > 0) Spacer(Modifier.width(McmSpace.s2))
                            SelectChip(
                                label = t.name,
                                selected = selectedKey == t.key,
                                enabled = !submitting,
                            ) {
                                selectedKey = t.key
                                reason = t.reasons.firstOrNull().orEmpty()
                                if (afterSaleNeedsPrice(t.key) && priceText.isBlank()) {
                                    priceText = formatShopPrice(info?.maxPrice ?: 0.0)
                                }
                                error = null
                            }
                        }
                    }
                    if (current.reasons.isNotEmpty()) {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = "原因",
                            fontSize = McmFont.caption,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text3,
                        )
                        Spacer(Modifier.height(McmSpace.s1))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        ) {
                            current.reasons.forEachIndexed { index, r ->
                                if (index > 0) Spacer(Modifier.width(McmSpace.s2))
                                SelectChip(
                                    label = r,
                                    selected = reason == r,
                                    enabled = !submitting,
                                ) {
                                    reason = r
                                    error = null
                                }
                            }
                        }
                    }
                    if (needPrice) {
                        Spacer(Modifier.height(McmSpace.s3))
                        Text(
                            text = "退款金额（最多 ￥${formatShopPrice(info?.maxPrice ?: 0.0)}）",
                            fontSize = McmFont.caption,
                            fontWeight = FontWeight.SemiBold,
                            color = McmColors.text3,
                        )
                        Spacer(Modifier.height(McmSpace.s1))
                        OutlinedTextField(
                            value = priceText,
                            onValueChange = { priceText = it; error = null },
                            placeholder = { Text("0.00", fontSize = McmFont.noteTitle) },
                            singleLine = true,
                            enabled = !submitting,
                            textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                            shape = RoundedCornerShape(McmRadius.md),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(McmSpace.s3))
                    Text(
                        text = "说明（选填）",
                        fontSize = McmFont.f12,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s1))
                    OutlinedTextField(
                        value = remark,
                        onValueChange = { remark = it; error = null },
                        placeholder = { Text("补充说明一下情况", fontSize = McmFont.noteTitle) },
                        maxLines = 3,
                        enabled = !submitting,
                        textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                        shape = RoundedCornerShape(McmRadius.md),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    error?.let {
                        Spacer(Modifier.height(McmSpace.s2))
                        ShopErrorText(it)
                    }
                    Spacer(Modifier.height(McmSpace.s3))
                    Row {
                        TextButton(
                            onClick = onDismiss,
                            enabled = !submitting,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("取消", fontSize = McmFont.f14, color = McmColors.text3)
                        }
                        McmLoadingButton(
                            text = "提交申请",
                            loading = submitting,
                            loadingText = "提交中…",
                            onClick = { submit() },
                            enabled = !submitting,
                            modifier = Modifier.weight(1f).height(48.dp),
                            containerColor = McmColors.brandFill,
                            contentColor = McmColors.onBrand,
                            shape = RoundedCornerShape(McmRadius.full),
                            textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                        )
                    }
                }
            }
        }
    }
}
