package com.maizll.leafcommunity.ui.shop

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.data.api.shop.ShopOrderDetail
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/**
 * 发货信息页：自动发货内容（卡密/网盘链接等）、发货时间、快递单号与物流轨迹。
 * 数据来自 mobile_community_get_order_detail 的 shipping / express / consignee。
 */
@Composable
fun ShopDeliveryScreen(orderId: Long) {
    val nav = LocalMcmNavigator.current
    val toast = LocalMcmToast.current
    val context = LocalContext.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<ShopOrderDetail?>(null) }
    var reload by remember { mutableIntStateOf(0) }

    LaunchedEffect(orderId, reload) {
        loading = true
        error = null
        try {
            detail = ShopApi.getOrderDetail(orderId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.takeIf { it.isNotBlank() } ?: "加载发货信息失败"
        } finally {
            loading = false
        }
    }

    fun copy(label: String, text: String) {
        runCatching {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText(label, text))
            toast.show("已复制${label}")
        }.onFailure { toast.show("复制失败") }
    }

    Box(Modifier.fillMaxSize().background(McmColors.bg2)) {
        when {
            loading && detail == null -> StateView(StateUi.Loading)
            detail == null && error != null -> StateView(
                StateUi.Error(error ?: "加载发货信息失败"),
                onRetry = { reload++ },
            )
            detail == null -> StateView(StateUi.Empty("订单不存在"))
            else -> {
                val d = detail!!
                val s = d.shipping
                val paid = d.status != "0"
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s3),
                    verticalArrangement = Arrangement.spacedBy(McmSpace.s3),
                ) {
                    // 顶部状态卡
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.md))
                            .background(McmColors.bg)
                            .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                            .padding(McmSpace.s3),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(McmRadius.full))
                                    .background(McmColors.brandSoft),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (!paid) "付" else if ((s?.status ?: 0) > 0) "发" else "等",
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.Bold,
                                    color = McmColors.brand,
                                )
                            }
                            Spacer(Modifier.width(McmSpace.s2))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = when {
                                        !paid -> "等待支付"
                                        (s?.status ?: 0) > 0 -> "商家已发货"
                                        s?.isAuto == true -> "自动发货处理中"
                                        else -> "等待商家发货"
                                    },
                                    fontSize = McmFont.f16,
                                    fontWeight = FontWeight.Bold,
                                    color = McmColors.text,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = when {
                                        !paid -> "支付成功后显示发货信息"
                                        (s?.deliveryTypeName ?: "").isNotBlank() -> "发货方式：${s?.deliveryTypeName}"
                                        else -> "订单已支付"
                                    },
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                )
                            }
                            TextButton(onClick = { reload++ }, enabled = !loading) {
                                Text(if (loading) "刷新中…" else "刷新", fontSize = McmFont.f12, color = McmColors.brand)
                            }
                        }
                    }

                    // 商品卡
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(McmRadius.md))
                            .background(McmColors.bg)
                            .padding(McmSpace.s3),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            McmImage(
                                model = d.productThumb,
                                contentDescription = d.productTitle,
                                modifier = Modifier.size(56.dp),
                                shape = RoundedCornerShape(McmRadius.sm),
                                background = McmColors.bg3,
                            )
                            Spacer(Modifier.width(McmSpace.s3))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = d.productTitle.ifBlank { "商品" },
                                    fontSize = McmFont.f14,
                                    fontWeight = FontWeight.SemiBold,
                                    color = McmColors.text,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "x${d.productCount}" + if (d.price.isNotBlank()) "  ￥${d.price}" else "",
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                )
                            }
                        }
                    }

                    if (!paid) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .padding(McmSpace.s4),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("订单待支付", fontSize = McmFont.f14, color = McmColors.text2)
                            Spacer(Modifier.height(McmSpace.s2))
                            Button(
                                onClick = { nav.push("订单支付") { ShopNativePayScreen(orderId = orderId) } },
                                shape = RoundedCornerShape(McmRadius.full),
                                colors = ButtonDefaults.buttonColors(containerColor = McmColors.brand, contentColor = McmColors.bg),
                            ) { Text("去支付", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold) }
                        }
                    } else {
                        // 发货信息
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(McmRadius.md))
                                .background(McmColors.bg)
                                .padding(McmSpace.s3),
                            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                        ) {
                            Text("发货信息", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                            if (s == null) {
                                Text("暂无发货信息", fontSize = McmFont.f13, color = McmColors.text3)
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                                    if (s.deliveryTypeName.isNotBlank()) {
                                        Tag(text = s.deliveryTypeName)
                                    }
                                    if (s.statusText.isNotBlank()) {
                                        Tag(text = s.statusText)
                                    }
                                }
                                if (s.deliveryTime.isNotBlank()) InfoRow("发货时间", s.deliveryTime)
                                if (s.deliveryRemark.isNotBlank()) InfoRow("发货备注", s.deliveryRemark)
                                if (s.receiveTime.isNotBlank()) InfoRow("收货时间", s.receiveTime)
                                if (s.receiveRemark.isNotBlank()) InfoRow("收货备注", s.receiveRemark)
                                if (d.consigneeEmail.isNotBlank()) InfoRow("接收邮箱", d.consigneeEmail)

                                if (s.isAuto || s.deliveryContent.isNotBlank()) {
                                    if (s.deliveryContent.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(McmRadius.sm))
                                                .background(McmColors.brandSoft)
                                                .padding(McmSpace.s3),
                                        ) {
                                            SelectionContainer {
                                                Text(
                                                    text = s.deliveryContent,
                                                    fontSize = McmFont.f14,
                                                    lineHeight = McmFont.f14 * 1.65f,
                                                    fontFamily = FontFamily.Monospace,
                                                    color = McmColors.text,
                                                )
                                            }
                                        }
                                        Button(
                                            onClick = { copy("发货内容", s.deliveryContent) },
                                            shape = RoundedCornerShape(McmRadius.full),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = McmColors.brand,
                                                contentColor = McmColors.bg,
                                            ),
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier.fillMaxWidth().height(42.dp),
                                        ) { Text("复制发货内容", fontSize = McmFont.f14, fontWeight = FontWeight.SemiBold) }
                                    } else if (s.isAuto && s.status == 0) {
                                        Text(
                                            "自动发货处理中，可点击右上角刷新；如长时间未到账请联系商家",
                                            fontSize = McmFont.f12,
                                            color = McmColors.text3,
                                        )
                                    }
                                }

                                // 快递
                                if (d.expressCompany.isNotBlank() || d.expressNumber.isNotBlank()) {
                                    val head = listOf(d.expressCompany, d.expressNumber).filter { it.isNotBlank() }.joinToString("  ")
                                    InfoRow("快递单号", head)
                                    if (d.expressNumber.isNotBlank()) {
                                        OutlinedButton(
                                            onClick = { copy("快递单号", d.expressNumber) },
                                            shape = RoundedCornerShape(McmRadius.full),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, McmColors.line2),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = McmColors.brand),
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                        ) { Text("复制快递单号", fontSize = McmFont.f13) }
                                    }
                                }
                                if (d.consigneeName.isNotBlank() || d.consigneeAddress.isNotBlank()) {
                                    InfoRow(
                                        "收货信息",
                                        listOf(d.consigneeName, d.consigneePhone, d.consigneeAddress)
                                            .filter { it.isNotBlank() }.joinToString("  "),
                                    )
                                }
                                if (s.status == 0 && !s.isAuto) {
                                    Text("商家尚未发货，发货后可在这里查看物流信息", fontSize = McmFont.f12, color = McmColors.text3)
                                }
                            }
                        }

                        // 物流轨迹
                        if (d.traces.isNotEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(McmRadius.md))
                                    .background(McmColors.bg)
                                    .padding(McmSpace.s3),
                                verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                            ) {
                                Text("物流轨迹", fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold, color = McmColors.text)
                                d.traces.forEachIndexed { idx, t ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(6.dp)
                                                .clip(RoundedCornerShape(McmRadius.full))
                                                .background(if (idx == 0) McmColors.brand else McmColors.text4),
                                        )
                                        Spacer(Modifier.width(McmSpace.s2))
                                        Column(Modifier.weight(1f)) {
                                            if (t.time.isNotBlank()) {
                                                Text(t.time, fontSize = McmFont.f12, color = McmColors.text3)
                                            }
                                            if (t.text.isNotBlank()) {
                                                Text(
                                                    t.text,
                                                    fontSize = McmFont.f13,
                                                    color = if (idx == 0) McmColors.text else McmColors.text2,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s4))
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(
        text = text,
        fontSize = McmFont.f11,
        color = McmColors.brand,
        modifier = Modifier
            .clip(RoundedCornerShape(McmRadius.xs))
            .background(McmColors.brandSoft)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(label, fontSize = McmFont.f13, color = McmColors.text3, modifier = Modifier.width(76.dp))
        Text(value, fontSize = McmFont.f13, color = McmColors.text2, modifier = Modifier.weight(1f))
    }
}
