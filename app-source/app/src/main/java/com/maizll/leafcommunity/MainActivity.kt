package com.maizll.leafcommunity

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import com.maizll.leafcommunity.data.AppConfig
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.nav.McmApp
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmTheme
import com.maizll.leafcommunity.update.UpdateManager
import com.maizll.leafcommunity.update.UpdatePromptHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 启动即恢复落盘 cookie（SharedPreferences -> CookieManager），再静默拉一次当前用户资料
        Session.init(applicationContext)
        lifecycleScope.launch { Session.refreshMe() }
        // 插件后台配置（品牌色、功能模块开关等）：先同步恢复上次快照，再异步刷新
        AppConfig.init(applicationContext)
        lifecycleScope.launch { AppConfig.load() }
        // 原生在线更新：注册下载完成广播，并在首屏稳定后延迟约 3 秒静默检查一次
        UpdateManager.init(applicationContext)
        lifecycleScope.launch {
            delay(3_000L)
            if (!isFinishing && !isDestroyed) UpdateManager.check(auto = true)
        }

        setContent {
            McmTheme {
                // McmTheme 的 ColorScheme 是顶层常量，品牌色变化不会自动进入 MaterialTheme；
                // 这里按最新品牌色重建一个 MaterialTheme 作用域，让 Material 组件也跟随后台配色。
                BrandAwareTheme {
                    Surface(modifier = Modifier.fillMaxSize(), color = McmColors.bg) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            McmApp()
                            UpdatePromptHost()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // 下载完成广播丢失、或授权后返回 App 时，继续把已验证的 APK 交给安装器
        UpdateManager.resumePending(this)
    }
}

/**
 * 在 McmTheme 内按当前 McmColors（Compose 状态）刷新 MaterialTheme 中与品牌色相关的色槽。
 * 其余色槽 / 字体沿用外层 McmTheme，中性色保持固定。
 */
@Composable
private fun BrandAwareTheme(content: @Composable () -> Unit) {
    val base = MaterialTheme.colorScheme
    MaterialTheme(
        colorScheme = base.copy(
            primary = McmColors.brand,
            primaryContainer = McmColors.brandSoft,
            onPrimaryContainer = McmColors.brandTextOnSoft,
            surfaceTint = McmColors.brand,
            inversePrimary = McmColors.brandVivid,
            errorContainer = McmColors.brandSoft,
            onErrorContainer = McmColors.brandTextOnSoft,
        ),
        typography = MaterialTheme.typography,
        content = content,
    )
}
