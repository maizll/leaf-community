package com.maizll.leafcommunity.ui.common.player

import android.content.Context
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/**
 * 共享播放器控制器（[McmPlayerController]）的状态机测试（JVM 端，用假后端，不创建 ExoPlayer）。
 *
 * 覆盖：
 * - attach / play / pause / seek / syncProgress / release 的调用透传与状态清理；
 * - 错误状态 → retry 清错、重新 prepare 并按 playWhenReady 恢复；
 * - 全屏进度回传接口（enterFullscreen 记起点 / exitFullscreen 回传最新进度）与结束回调。
 */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class McmPlayerControllerTest {

    private class FakeBackend : McmPlayerBackend {
        override val platformPlayer: Player? = null
        override var currentPositionMs: Long = 0L
        override var durationMs: Long = 0L
        override var isPlaying: Boolean = false
        override var listener: McmPlayerBackendListener? = null

        val calls = mutableListOf<String>()
        var lastUrl: String? = null
        var lastStart: Long = 0L
        var lastPlayWhenReady: Boolean? = null
        var retried = 0
        var released = 0

        override fun prepare(url: String, startPositionMs: Long) {
            calls += "prepare"
            lastUrl = url
            lastStart = startPositionMs
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            calls += "playWhenReady:$playWhenReady"
            lastPlayWhenReady = playWhenReady
        }

        override fun seekTo(positionMs: Long) {
            calls += "seek:$positionMs"
            currentPositionMs = positionMs
        }

        override fun setVolume(volume: Float) {
            calls += "volume:$volume"
        }

        override fun setSpeed(speed: Float) {
            calls += "speed:$speed"
        }

        override fun retry() {
            calls += "retry"
            retried++
        }

        override fun release() {
            calls += "release"
            released++
        }
    }

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun controller_attach_playPause_seek_syncProgress_andReleaseCleanup() {
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }

        controller.attach(context, "https://example.com/ep1.mp4", playWhenReady = true, startPositionMs = 5000L)
        assertEquals("https://example.com/ep1.mp4", fake.lastUrl)
        assertEquals(5000L, fake.lastStart)
        assertEquals(true, fake.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)
        assertTrue("attach 后等待就绪应为缓冲态", controller.state.isBuffering)
        assertEquals(5000L, controller.state.positionMs)

        // 后端回调：缓冲结束、开始播放
        fake.listener!!.onBufferingChanged(false)
        fake.listener!!.onPlayingChanged(true)
        assertFalse(controller.state.isBuffering)
        assertTrue(controller.state.isPlaying)

        // 进度同步
        fake.currentPositionMs = 12345L
        fake.durationMs = 60000L
        controller.syncProgress()
        assertEquals(12345L, controller.state.positionMs)
        assertEquals(60000L, controller.state.durationMs)

        // 暂停 / 播放意图透传
        controller.pause()
        assertEquals(false, fake.lastPlayWhenReady)
        assertFalse(controller.state.playWhenReady)
        controller.play()
        assertEquals(true, fake.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)

        // seek 立即更新状态并透传后端
        controller.seekTo(30000L)
        assertEquals(30000L, fake.currentPositionMs)
        assertEquals(30000L, controller.state.positionMs)

        // 释放：后端 release 一次、解绑监听、状态清空
        controller.release()
        assertEquals(1, fake.released)
        assertNull("release 后不应再有后端监听", fake.listener)
        assertNull("release 后 platformPlayer 应为空", controller.platformPlayer)
        assertFalse(controller.state.isPlaying)
        assertFalse(controller.state.isBuffering)
        assertFalse(controller.state.playWhenReady)
        assertEquals(0L, controller.state.positionMs)
        assertEquals(0L, controller.state.durationMs)
        assertNull(controller.state.error)

        // 幂等：再次 release 不重复释放后端
        controller.release()
        assertEquals(1, fake.released)
    }

    @Test
    fun controller_error_thenRetry_clearsErrorAndResumesPlayWhenReady() {
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/ep1.mp4", playWhenReady = true)
        fake.listener!!.onBufferingChanged(false)
        fake.listener!!.onPlayingChanged(true)

        // 播放失败 → 记录错误并停止播放/缓冲
        fake.listener!!.onError("播放失败（ERROR_CODE_IO_NETWORK_CONNECTION_FAILED）")
        assertEquals("播放失败（ERROR_CODE_IO_NETWORK_CONNECTION_FAILED）", controller.state.error)
        assertFalse(controller.state.isPlaying)
        assertFalse(controller.state.isBuffering)

        // 重试：清错 → 进入缓冲 → 后端重新 prepare 并按 playWhenReady 恢复播放
        controller.retry()
        assertNull(controller.state.error)
        assertTrue(controller.state.isBuffering)
        assertEquals(1, fake.retried)
        assertEquals(true, fake.lastPlayWhenReady)
        assertTrue(fake.calls.contains("retry"))

        // 暂停状态下重试：仍按当前 playWhenReady=false 恢复，不抢跑播放
        controller.pause()
        fake.listener!!.onError("播放失败（ERROR_CODE_IO_NETWORK_CONNECTION_FAILED）")
        controller.retry()
        assertEquals(2, fake.retried)
        assertEquals(false, fake.lastPlayWhenReady)
        assertNull(controller.state.error)

        // 无错误时 retry 不触发后端
        controller.retry()
        assertEquals(2, fake.retried)
    }

    @Test
    fun controller_fullscreenProgressHandoff_andEndedCallback() {
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/ep1.mp4", playWhenReady = true)
        fake.durationMs = 100000L
        fake.currentPositionMs = 42000L
        fake.listener!!.onBufferingChanged(false)
        fake.listener!!.onPlayingChanged(true)

        // 进入全屏：同步当前进度并返回作为全屏起点
        val start = controller.enterFullscreen()
        assertEquals(42000L, start)
        assertTrue(controller.state.isFullscreen)
        assertEquals(42000L, controller.state.fullscreenStartMs)

        // 全屏期间继续播放，退出全屏回传最新进度
        fake.currentPositionMs = 55000L
        val back = controller.exitFullscreen()
        assertEquals(55000L, back)
        assertFalse(controller.state.isFullscreen)
        assertEquals(55000L, controller.state.positionMs)

        // 播放结束：通知 onEnded 并置结束态
        var ended = 0
        controller.onEnded = { ended++ }
        fake.listener!!.onEnded()
        assertEquals(1, ended)
        assertTrue(controller.state.isEnded)
        assertFalse(controller.state.isPlaying)
    }

    @Test
    fun controller_fullscreenReusesSingleBackend_andReturnsContinuousProgress() {
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/drama1.mp4", playWhenReady = true)
        fake.listener!!.onBufferingChanged(false)
        fake.listener!!.onPlayingChanged(true)
        fake.durationMs = 100000L
        fake.currentPositionMs = 42000L

        // 进入全屏：同一控制器/同一后端，记录起点，不重建播放器
        assertEquals(42000L, controller.enterFullscreen())
        assertTrue(controller.state.isFullscreen)
        controller.setPlayWhenReady(true)
        assertEquals(1, fake.calls.count { it == "prepare" })
        assertEquals(0, fake.released)

        // 全屏期间继续播放（同一后端进度推进），退出直接回传最新进度
        fake.currentPositionMs = 55000L
        assertEquals(55000L, controller.exitFullscreen())
        assertFalse(controller.state.isFullscreen)
        assertEquals(55000L, controller.state.positionMs)
        assertEquals(1, fake.calls.count { it == "prepare" })
        assertEquals(0, fake.released)
    }

    @Test
    fun controller_pageSwitch_playWhenReady_andVolumeSpeedPassthrough() {
        val fake = FakeBackend()
        val controller = McmPlayerController { fake }
        controller.attach(context, "https://example.com/v1.mp4", playWhenReady = true)

        // 翻到非活跃页：setPlayWhenReady(active && !paused) = false
        controller.setPlayWhenReady(false)
        assertEquals(false, fake.lastPlayWhenReady)
        assertFalse(controller.state.playWhenReady)

        // 回到活跃页且未暂停：恢复播放
        controller.setPlayWhenReady(true)
        assertEquals(true, fake.lastPlayWhenReady)
        assertTrue(controller.state.playWhenReady)

        // 静音切换（ShortVideo 声音开关）与倍速选择（0.5x~2x）透传
        controller.setVolume(0f)
        assertTrue(fake.calls.contains("volume:0.0"))
        controller.setVolume(1f)
        assertTrue(fake.calls.contains("volume:1.0"))
        controller.setSpeed(2f)
        assertTrue(fake.calls.contains("speed:2.0"))

        // 越界值收敛：音量 0..1、倍速 0.25..4
        controller.setVolume(3f)
        assertTrue(fake.calls.contains("volume:1.0"))
        controller.setVolume(-1f)
        assertTrue(fake.calls.contains("volume:0.0"))
        controller.setSpeed(10f)
        assertTrue(fake.calls.contains("speed:4.0"))
        controller.setSpeed(0.1f)
        assertTrue(fake.calls.contains("speed:0.25"))
    }
}
