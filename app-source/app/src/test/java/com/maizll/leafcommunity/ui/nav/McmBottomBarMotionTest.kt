package com.maizll.leafcommunity.ui.nav

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.maizll.leafcommunity.ui.theme.McmTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 底栏 Tab 切换接线测试（Robolectric，JVM 端）。
 *
 * 第一阶段接线做了两件事：
 * 1. 恢复 M3 选中指示器（`indicatorColor` 此前是 `Color.Transparent`，
 *    把自带的滑动胶囊主动关掉了 —— 切 Tab 时没有任何位置反馈）；
 * 2. 接上 `McmHapticEvent.TabSwitch` 触觉（该事件早已定义但此前 0 处调用）。
 *
 * 覆盖：指示器不再被关掉、Tab 切换触觉已接上。
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class McmBottomBarMotionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun bottomBar_indicatorIsNotTransparent() {
        val src = sourceOf("ui/nav/McmBottomBar.kt")
        assertFalse(
            "底栏指示器不应再被设为 Color.Transparent（切 Tab 就没有位置反馈了）",
            Regex("indicatorColor\\s*=\\s*Color\\.Transparent").containsMatchIn(src),
        )
        assertTrue(
            "底栏指示器应使用品牌浅底档 McmColors.brandSoft",
            Regex("indicatorColor\\s*=\\s*McmColors\\.brandSoft").containsMatchIn(src),
        )
    }

    @Test
    fun bottomBar_tabSwitchHapticIsWired() {
        val src = sourceOf("ui/nav/McmBottomBar.kt")
        assertTrue(
            "底栏应触发 McmHapticEvent.TabSwitch 触觉",
            src.contains("McmHapticEvent.TabSwitch"),
        )
        assertTrue(
            "底栏应通过 switchTab 走 onSelect",
            src.contains("onClick = { switchTab(tab) }"),
        )
    }

    @Test
    fun overlayTransition_isAnimated() {
        val src = sourceOf("ui/nav/McmApp.kt")
        assertTrue(
            "overlay 页面应包在 AnimatedContent 里做转场",
            src.contains("AnimatedContent("),
        )
        assertTrue(
            "overlay 转场应使用 McmMotion.Page 时长",
            Regex("durationMillis\\s*=\\s*McmMotion\\.Page").containsMatchIn(src),
        )
        assertTrue(
            "overlay 进入应有滑入转场",
            src.contains("slideInVertically("),
        )
    }

    @Test
    fun overlayContentKeyUsesMonotonicIdNotTitle() {
        val src = sourceOf("ui/nav/McmApp.kt")
        assertTrue(
            "contentKey 不应再用 title（登录×23、帖子详情×12 会撞键致转场错乱）",
            !Regex("contentKey\\s*=\\s*\\{\\s*it\\.title\\s*\\}").containsMatchIn(src),
        )
        assertTrue(
            "contentKey 不应依赖 lambda 实例（无捕获 lambda 会被编译器单例化，连续 push 同页不转场）",
            !Regex("contentKey\\s*=\\s*\\{\\s*it\\.content\\s*\\}").containsMatchIn(src),
        )
        assertTrue(
            "contentKey 应使用 push 分配的单调自增 id",
            src.contains("contentKey = { it.id }"),
        )
        // 行为验证：双击连点场景 —— 连续 push 同一无参页面两次，两次 id 必须不同
        val nav = McmNavigator()
        nav.push(title = "登录") {}
        nav.push(title = "登录") {}
        val secondId = nav.overlay?.id
        assertTrue("栈应为两层", nav.back())
        val firstId = nav.overlay?.id
        assertTrue(
            "连续 push 同一形态页面两次必须得到不同 contentKey（id=$firstId vs $secondId）",
            firstId != null && secondId != null && firstId != secondId,
        )
    }

    private fun srcRoot(): File {
        val pkg = "com/maizll/leafcommunity"
        val candidates = listOf(
            File("src/main/java/$pkg"),
            File("app/src/main/java/$pkg"),
            File("../app/src/main/java/$pkg"),
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("找不到源码目录，实际工作目录 = ${File(".").absolutePath}")
    }

    private fun sourceOf(relPath: String): String {
        val f = File(srcRoot(), relPath)
        assertTrue("源码文件不存在：${f.absolutePath}", f.isFile)
        return f.readText()
    }
}
