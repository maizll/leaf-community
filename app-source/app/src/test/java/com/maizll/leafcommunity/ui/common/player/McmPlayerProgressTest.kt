package com.maizll.leafcommunity.ui.common.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 播放进度记忆规则测试（短视频迁移时抽出的共享规则，纯 JVM 测试）。
 *
 * 原规则：位置 > 1000ms 且距结尾 > 1500ms 才保存，否则清除；duration 未知（<=0）时只按位置判断。
 */
class McmPlayerProgressTest {

    @Test
    fun shouldSave_matchesOriginalShortVideoThresholds() {
        // 刚开头（<=1000ms）不保存
        assertFalse(McmPlayerProgress.shouldSave(0L, 60000L))
        assertFalse(McmPlayerProgress.shouldSave(1000L, 60000L))

        // 中间位置保存
        assertTrue(McmPlayerProgress.shouldSave(1001L, 60000L))
        assertTrue(McmPlayerProgress.shouldSave(30000L, 60000L))

        // 距结尾 <=1500ms 不保存（避免从片尾续播）
        assertFalse(McmPlayerProgress.shouldSave(58500L, 60000L))
        assertFalse(McmPlayerProgress.shouldSave(60000L, 60000L))

        // 距结尾刚好 >1500ms 保存
        assertTrue(McmPlayerProgress.shouldSave(58499L, 60000L))

        // duration 未知（<=0）：只看位置
        assertFalse(McmPlayerProgress.shouldSave(500L, 0L))
        assertTrue(McmPlayerProgress.shouldSave(5000L, 0L))
        assertTrue(McmPlayerProgress.shouldSave(5000L, -1L))
    }
}
