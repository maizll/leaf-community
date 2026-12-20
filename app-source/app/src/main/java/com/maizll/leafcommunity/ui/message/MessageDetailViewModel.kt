package com.maizll.leafcommunity.ui.message

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.maizll.leafcommunity.data.api.message.MessageApi
import com.maizll.leafcommunity.data.api.message.MsgDetail
import com.maizll.leafcommunity.data.api.message.msgErrorText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MessageDetailUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val detail: MsgDetail? = null,
)

/** 消息详情（get_msg_detail&id=ID）：整页加载/错误/内容三态。 */
class MessageDetailViewModel : ViewModel() {

    private val _state = MutableStateFlow(MessageDetailUiState())
    val state: StateFlow<MessageDetailUiState> = _state.asStateFlow()

    private var job: Job? = null

    fun load(id: Long) {
        job?.cancel()
        _state.value = MessageDetailUiState(loading = true)
        job = viewModelScope.launch {
            try {
                val detail = MessageApi.getDetail(id)
                _state.value = MessageDetailUiState(detail = detail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = MessageDetailUiState(error = msgErrorText(e))
            }
        }
    }
}
