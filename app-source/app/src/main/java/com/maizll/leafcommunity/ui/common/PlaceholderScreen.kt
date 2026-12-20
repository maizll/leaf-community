package com.maizll.leafcommunity.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 「建设中」占位页。阶段 1 各页面任务落地后替换各自包里的 Screen 即可，无需改导航壳。
 */
@Composable
fun McmPlaceholderScreen(
    title: String,
    modifier: Modifier = Modifier,
    hint: String = "建设中",
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
            modifier = Modifier.padding(McmSpace.s6),
        ) {
            Text(
                text = title,
                fontSize = McmFont.f18,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
                textAlign = TextAlign.Center,
            )
            Text(
                text = hint,
                fontSize = McmFont.f13,
                color = McmColors.text3,
                textAlign = TextAlign.Center,
            )
        }
    }
}
