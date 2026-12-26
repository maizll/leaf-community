package com.maizll.leafcommunity.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * 白色卡片表面统一入口：按后台「全局设计令牌 → 卡片风格」渲染。
 * flat：白底圆角无边框（默认）；border：细描边；shadow：轻投影。
 */
fun Modifier.mcmCard(shape: Shape): Modifier {
    var m: Modifier = this
    if (McmFx.cardStyle == "shadow") m = m.shadow(elevation = 3.dp, shape = shape, clip = false)
    m = m.clip(shape).background(McmColors.bg)
    if (McmFx.cardStyle == "border") m = m.border(0.5.dp, McmColors.line, shape)
    return m
}
