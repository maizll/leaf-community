package com.maizll.leafcommunity.ui.common.player

/**
 * 播放进度的记忆规则（短视频 / 短剧原有规则，抽成共享工具便于测试与复用）。
 *
 * - 位置 > [MIN_SAVE_POSITION_MS]（1000ms，刚开头不记）且距结尾 > [END_GUARD_MS]（1500ms）才保存；
 * - 否则清除已存进度（避免下次从片尾/开头附近续播）；
 * - [durationMs] <= 0（未知）时只按位置判断。
 */
object McmPlayerProgress {
    const val MIN_SAVE_POSITION_MS = 1000L
    const val END_GUARD_MS = 1500L

    fun shouldSave(positionMs: Long, durationMs: Long): Boolean {
        if (positionMs <= MIN_SAVE_POSITION_MS) return false
        val end = if (durationMs > 0L) durationMs else Long.MAX_VALUE
        return positionMs < end - END_GUARD_MS
    }
}
