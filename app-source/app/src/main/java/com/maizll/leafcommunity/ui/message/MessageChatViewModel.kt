package com.maizll.leafcommunity.ui.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.api.message.ChatMessage
import com.maizll.leafcommunity.data.api.message.MessageApi
import com.maizll.leafcommunity.data.api.message.msgErrorText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MessageChatUiState(
    val loading: Boolean = false,
    val error: String? = null,
    /** 历史记录至少成功加载过一次（页面据此标对方消息已读，失败不标）。 */
    val loaded: Boolean = false,
    val items: List<ChatMessage> = emptyList(),
    val sending: Boolean = false,
    val sendError: String? = null,
    /** 发送成功计数：页面观察到变化后清空输入框。 */
    val sendSuccessTick: Int = 0,
)

/** 私聊会话（get_msg_history&peer=ID + send_msg&to=ID,content=文本）。 */
class MessageChatViewModel : ViewModel() {

    private val _state = MutableStateFlow(MessageChatUiState())
    val state: StateFlow<MessageChatUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun load(peer: Long) {
        loadJob?.cancel()
        // 每次进入都重新等待本次加载成功后再标已读，避免命中旧 loaded 状态提前标已读
        _state.value = _state.value.copy(loading = true, error = null, loaded = false)
        loadJob = viewModelScope.launch {
            try {
                val history = MessageApi.getHistory(peer)
                _state.value = _state.value.copy(
                    loading = false,
                    error = null,
                    loaded = true,
                    items = history.items,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = msgErrorText(e),
                )
            }
        }
    }

    /** 发送私信（写接口）：成功后就地追加一条「我」的气泡；失败保留输入并回传错误。 */
    fun send(peer: Long, content: String) {
        val text = content.trim()
        if (text.isEmpty() || _state.value.sending) return
        _state.value = _state.value.copy(sending = true, sendError = null)
        viewModelScope.launch {
            try {
                MessageApi.send(to = peer, content = text)
                val s = _state.value
                val sent = ChatMessage(
                    id = 0L,
                    me = true,
                    peer = peer,
                    content = text,
                    time = "刚刚",
                    read = false,
                )
                _state.value = s.copy(
                    sending = false,
                    sendError = null,
                    items = s.items + sent,
                    sendSuccessTick = s.sendSuccessTick + 1,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    sending = false,
                    sendError = msgErrorText(e),
                )
            }
        }
    }

    fun consumeSendError() {
        if (_state.value.sendError != null) {
            _state.value = _state.value.copy(sendError = null)
        }
    }
}
