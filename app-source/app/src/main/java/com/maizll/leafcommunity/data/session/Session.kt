package com.maizll.leafcommunity.data.session

import android.content.Context
import com.maizll.leafcommunity.data.ApiClient
import com.maizll.leafcommunity.data.ApiException
import com.maizll.leafcommunity.data.User
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** 会话状态快照。ready = cookie 已恢复且至少尝试过一次拉取资料。 */
data class SessionState(
    val ready: Boolean = false,
    val user: User? = null,
    val refreshing: Boolean = false,
    val error: String? = null,
)

/**
 * 全局会话单例。
 *
 * 接口约定（全部对齐后端 class-mcp-ajax.php）：
 *  - 资料：action = mobile_community_get_user（无 uid = 当前登录用户；带 uid = 他人公开主页）
 *  - 登录：action = mobile_community_app_login，参数 log / pwd / remember(0|1)
 *          成功后服务端 Set-Cookie，CookieManager 自动收下并落盘
 *  - 登出：action = mobile_community_app_logout（写接口，带 _mcp_nonce）
 *
 * 使用：
 *  - Activity/Application 启动时调 Session.init(context)（幂等），再 suspend refreshMe()
 *  - 页面订阅 [state] 拿 isLoggedIn / user；写入后 state 会同步更新
 *  - 登录后 nonce 作废，由 NonceStore 下次写操作自动重取
 */
object Session {

    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    val isLoggedIn: Boolean get() = _state.value.user != null

    /** 当前登录用户的数字 ID；未登录为 0。 */
    val userId: Long get() = _state.value.user?.id ?: 0L

    @Volatile
    private var initialized = false

    /**
     * 启动初始化：加载持久化 cookie，并初始化 ApiClient 的 CookieManager。
     * 幂等；不会发网络请求（拉资料由调用方 refreshMe() 触发）。
     */
    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            ApiClient.init(context.applicationContext)
            initialized = true
        }
    }

    private suspend fun fetchCurrentUser(): User? {
        val env = ApiClient.post("mobile_community_get_user", emptyMap())
        return User.fromJson(env.data.firstOrNull())
    }

    /** 当前用户资料（网络调用，成功返回 null 表示游客；失败抛 ApiException）。 */
    suspend fun getMe(): User? {
        val u = fetchCurrentUser()
        _state.value = SessionState(ready = true, user = u)
        return u
    }

    /**
     * 启动/下拉刷新用：内部吞掉网络异常并写入 state.error，不抛异常。
     * 刷新失败时不会用错误覆盖已有 user（保持上次登录态展示）。
     */
    suspend fun refreshMe() {
        _state.value = _state.value.copy(refreshing = true, error = null)
        try {
            val u = fetchCurrentUser()
            _state.value = SessionState(ready = true, user = u)
        } catch (e: CancellationException) {
            _state.value = _state.value.copy(refreshing = false)
            throw e
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                ready = true,
                refreshing = false,
                error = e.message ?: "网络异常",
            )
        }
    }

    /** 他人公开主页资料：action = mobile_community_get_user，参数 uid（数字 ID）。失败抛异常。 */
    suspend fun getUser(uid: Long): User? {
        val env = ApiClient.post(
            "mobile_community_get_user",
            mapOf("uid" to uid.toString()),
        )
        return User.fromJson(env.data.firstOrNull())
    }

    /**
     * 登录：成功即更新 state 并作废旧 nonce；失败抛 ApiException（message 为后端中文提示）。
     * @param remember 默认 true（后端 remember 缺省也为 true，App 场景尽量保持登录）
     */
    suspend fun login(
        log: String,
        pwd: String,
        remember: Boolean = true,
        captchaToken: String = "",
        captchaAnswer: String = "",
        captchaOffset: Int = 0,
    ): User {
        val params = linkedMapOf(
            "log" to log,
            "pwd" to pwd,
            "remember" to if (remember) "1" else "0",
        )
        if (captchaToken.isNotBlank()) {
            params["captcha_token"] = captchaToken
            params["captcha_answer"] = captchaAnswer
            params["captcha_offset"] = captchaOffset.toString()
        }
        val env = ApiClient.post("mobile_community_app_login", params)
        val obj = env.data.firstOrNull() ?: throw ApiException("登录响应为空")
        val user = User.fromJson(obj) ?: throw ApiException("登录响应缺少用户资料")
        NonceStore.invalidate()
        _state.value = SessionState(ready = true, user = user)
        return user
    }

    /**
     * 切换站点后调用：作废 nonce、清当前站点的认证 cookie 与本地用户态。
     * 由设置页在保存新站点地址后调用；不会向旧站点发网络请求。
     */
    fun onSiteChanged() {
        NonceStore.invalidate()
        SessionCookieStore.clearAuthCookies()
        _state.value = SessionState(ready = false, user = null)
    }

    /**
     * 登出：调后端 app_logout；无论接口成功与否都清本地登录态 + 清认证 cookie + 作废 nonce。
     * （与 H5 doLogout 的「本地一律重置」一致）
     */
    suspend fun logout() {
        try {
            if (_state.value.user != null) {
                ApiClient.postWrite("mobile_community_app_logout", emptyMap())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // 本地一律重置，避免“退了还显示已登录”
        } finally {
            NonceStore.invalidate()
            SessionCookieStore.clearAuthCookies()
            _state.value = SessionState(ready = true, user = null)
        }
    }
}
