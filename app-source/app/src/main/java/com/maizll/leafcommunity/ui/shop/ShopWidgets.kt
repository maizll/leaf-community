package com.maizll.leafcommunity.ui.shop

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.shop.formatShopPrice
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius

/** 商城包内共用的小控件（芯片 / 价格 / 数量步进器 / 错误文案 / 骨架动画）。 */

/** 单选项芯片：选中品牌红实底 + 白字，未选中浅灰底灰字（排序、规格、支付方式共用）。 */
@Composable
internal fun SelectChip(
    label: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(McmRadius.full)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(
                when {
                    !enabled -> McmColors.bg3
                    selected -> McmColors.brand
                    else -> McmColors.bg2
                },
            )
            .border(1.dp, if (selected && enabled) McmColors.brand else McmColors.bg2, shape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = McmFont.f13,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                !enabled -> McmColors.text4
                selected -> McmColors.bg
                else -> McmColors.text3
            },
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/**
 * 商城价格：品牌红加粗，货币符号小号、数字大号（如 ¥ 99）。
 * 积分商品前缀「积分」，免费商品显示「免费」。
 *
 * @param symbolSize 货币符号/「积分」前缀字号
 * @param numberSize 数字字号
 */
@Composable
internal fun ShopPrice(
    price: Double?,
    unit: String = "money",
    modifier: Modifier = Modifier,
    symbolSize: TextUnit = McmFont.f12,
    numberSize: TextUnit = McmFont.f18,
) {
    if (price == null || price <= 0.0) {
        Text(
            text = "免费",
            fontSize = numberSize,
            fontWeight = FontWeight.Bold,
            color = McmColors.brand,
            maxLines = 1,
            modifier = modifier,
        )
        return
    }
    val points = unit == "points"
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Text(
            text = if (points) "积分" else "¥",
            fontSize = symbolSize,
            lineHeight = symbolSize * 1.2f,
            fontWeight = FontWeight.Bold,
            color = McmColors.brand,
            maxLines = 1,
            modifier = Modifier.padding(bottom = 2.dp),
        )
        Spacer(Modifier.width(1.dp))
        Text(
            text = formatShopPrice(price),
            fontSize = numberSize,
            lineHeight = numberSize * 1.1f,
            fontWeight = FontWeight.Bold,
            color = McmColors.brand,
            maxLines = 1,
        )
    }
}

/** 骨架屏呼吸透明度（商城包内公用）。 */
@Composable
internal fun shopSkeletonAlpha(): Float {
    val transition = rememberInfiniteTransition(label = "shop_skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 720),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "shop_skeleton_alpha",
    )
    return alpha
}

/** 数量步进器：－ qty ＋，最小 1、最大 max。 */
@Composable
internal fun QtyStepper(
    qty: Int,
    max: Int = 99,
    enabled: Boolean = true,
    onChange: (Int) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("－", enabled && qty > 1) { onChange((qty - 1).coerceAtLeast(1)) }
        Text(
            text = qty.toString(),
            fontSize = McmFont.f15,
            color = McmColors.text,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 36.dp),
        )
        StepButton("＋", enabled && qty < max) { onChange((qty + 1).coerceAtMost(max)) }
    }
}

@Composable
private fun StepButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(McmRadius.sm)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(if (enabled) McmColors.bg2 else McmColors.bg3)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontSize = McmFont.f16,
            color = if (enabled) McmColors.text2 else McmColors.text4,
        )
    }
}

@Composable
internal fun ShopErrorText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        fontSize = McmFont.f13,
        color = McmColors.badgeV,
        modifier = modifier,
    )
}
