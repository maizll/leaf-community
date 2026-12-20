package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.home.openConfigUrl
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 关于页：展示插件下发的 org{name, company, contact, privacyUrl, copyright, icp}。
 * 配置异步到达后自动刷新（collectAsState），privacyUrl 可点击用浏览器打开。
 */
@Composable
fun AboutScreen(modifier: Modifier = Modifier) {
    val cfg by AppConfig.state.collectAsState()
    val org = cfg.org
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val version = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
        }.getOrDefault("")
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2)
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
    ) {
        Spacer(Modifier.height(McmSpace.s4))
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        ) {
            Text(
                text = cfg.theme.brandName,
                fontSize = McmFont.f20,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
                textAlign = TextAlign.Center,
            )
            if (version.isNotBlank()) {
                Spacer(Modifier.height(McmSpace.s1))
                Text(
                    text = "版本 $version",
                    fontSize = McmFont.f12,
                    color = McmColors.text3,
                )
            }
        }
        Spacer(Modifier.height(McmSpace.s5))

        ProfileSectionTitle("站点信息")
        Spacer(Modifier.height(McmSpace.s2))
        ProfileListCard {
            ProfileRow(title = "站点名称", value = org.name.ifBlank { "—" }, showArrow = false)
            ProfileDivider()
            ProfileRow(title = "运营主体", value = org.company.ifBlank { "—" }, showArrow = false)
            ProfileDivider()
            ProfileRow(title = "联系方式", value = org.contact.ifBlank { "—" }, showArrow = false)
            ProfileDivider()
            ProfileRow(
                title = "隐私政策",
                value = org.privacyUrl.ifBlank { "—" },
                showArrow = org.privacyUrl.isNotBlank(),
                enabled = org.privacyUrl.isNotBlank(),
                onClick = if (org.privacyUrl.isNotBlank()) {
                    { openConfigUrl(context, org.privacyUrl, toast::show) }
                } else {
                    null
                },
            )
            ProfileDivider()
            ProfileRow(
                title = "用户协议",
                value = org.agreementUrl.ifBlank { "—" },
                showArrow = org.agreementUrl.isNotBlank(),
                enabled = org.agreementUrl.isNotBlank(),
                onClick = if (org.agreementUrl.isNotBlank()) {
                    { openConfigUrl(context, org.agreementUrl, toast::show) }
                } else {
                    null
                },
            )
            ProfileDivider()
            ProfileRow(title = "版权信息", value = org.copyright.ifBlank { "—" }, showArrow = false)
            ProfileDivider()
            ProfileRow(title = "备案号", value = org.icp.ifBlank { "—" }, showArrow = false)
        }
        Spacer(Modifier.height(McmSpace.s6))
    }
}
