package com.maizll.leafcommunity.ui.message

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.rememberCoroutineScope
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.message.ChatMessage
import com.maizll.leafcommunity.data.api.message.MsgChat
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmAvatar
import com.maizll.leafcommunity.ui.common.McmIcons
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace

/**
 * 私聊会话页（本包内 overlay 页面）：消息气泡列表 + 底部输入框发送。
 * - 历史：get_msg_history&peer=peer.id，失败显示错误态可重试，空显示引导文案
 * - 发送：send_msg（postWrite）to=peer.id&content=文本；成功后追加本地气泡并清空输入
 *
 * 视觉：白底聊天区，时间居中 11sp 浅灰；自己品牌红底白字气泡、对方浅灰底黑字气泡，
 * 16dp 圆角 + 小尖角（气泡内侧下角 4dp）；输入栏浅灰胶囊 + 品牌红发送。
 */
@Composable
fun MessageChatScreen(peer: MsgChat, onRead: () -> Unit = {}) {
    val vm: MessageChatViewModel = viewModel(key = "message-chat-${peer.id}")
    val state by vm.state.collectAsState()
    val session by Session.state.collectAsState()
    val toast = LocalMcmToast.current
    val listState = rememberLazyListState()
    var draft by remember { mutableStateOf("") }

    LaunchedEffect(peer.id) { vm.load(peer.id) }
    // 与消息详情一致：只有聊天记录真正加载成功后才把对方私信标为已读，加载失败不标。
    var notifiedRead by remember(peer.id) { mutableStateOf(false) }
    LaunchedEffect(state.loaded, state.error) {
        if (!notifiedRead && state.loaded && state.error == null) {
            notifiedRead = true
            onRead()
        }
    }
    LaunchedEffect(state.sendSuccessTick) {
        if (state.sendSuccessTick > 0) draft = ""
    }
    LaunchedEffect(state.sendError) {
        val err = state.sendError
        if (err != null) {
            toast.show(err)
            vm.consumeSendError()
        }
    }
    LaunchedEffect(state.items.size) {
        if (state.items.isNotEmpty()) {
            listState.animateScrollToItem(state.items.lastIndex)
        }
    }

    val me = session.user
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg)
            .imePadding(),
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            when {
                state.loading && state.items.isEmpty() -> StateView(StateUi.Loading)
                state.error != null && state.items.isEmpty() -> StateView(
                    state = StateUi.Error(state.error ?: "聊天记录加载失败"),
                    onRetry = { vm.load(peer.id) },
                )
                state.items.isEmpty() -> ChatEmptyState(peer)
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = McmSpace.s3,
                        end = McmSpace.s3,
                        top = McmSpace.s2,
                        bottom = McmSpace.s3,
                    ),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    itemsIndexed(state.items) { index, msg ->
                        BubbleRow(
                            msg = msg,
                            peer = peer,
                            meName = me?.name ?: "我",
                            meAvatar = me?.avatar,
                            showTime = index == 0 || state.items[index - 1].time != msg.time,
                        )
                    }
                }
            }
        }
        ChatInputBar(
            draft = draft,
            onDraftChange = { draft = it },
            sending = state.sending,
            onSend = { vm.send(peer.id, draft) },
        )
    }
}

@Composable
private fun ChatEmptyState(peer: MsgChat) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = McmSpace.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(McmColors.brandSoft),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = McmIcons.Message,
                contentDescription = null,
                tint = McmColors.brand,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(McmSpace.s3))
        Text(
            text = "和 ${peer.name.ifBlank { "TA" }} 打个招呼吧",
            fontSize = McmFont.f15,
            fontWeight = FontWeight.SemiBold,
            color = McmColors.text,
            maxLines = 1,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "还没有聊天记录，发条消息开始聊天",
            fontSize = McmFont.f12,
            color = McmColors.text4,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BubbleRow(
    msg: ChatMessage,
    peer: MsgChat,
    meName: String,
    meAvatar: String?,
    showTime: Boolean,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        if (showTime) {
            if (msg.time.isNotBlank()) {
                Text(
                    text = msg.time,
                    fontSize = 11.sp,
                    color = McmColors.text4,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = McmSpace.s2, bottom = McmSpace.s3),
                )
            } else {
                Spacer(Modifier.height(McmSpace.s2))
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (msg.me) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Top,
        ) {
            if (!msg.me) {
                McmAvatar(url = peer.avatar, name = peer.name, size = 34.dp)
                Spacer(Modifier.width(McmSpace.s2))
            }
            Column(
                modifier = Modifier.weight(1f, fill = false),
                horizontalAlignment = if (msg.me) Alignment.End else Alignment.Start,
            ) {
                val shape = if (msg.me) {
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomEnd = 4.dp,
                        bottomStart = 16.dp,
                    )
                } else {
                    RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomEnd = 16.dp,
                        bottomStart = 4.dp,
                    )
                }
                Text(
                    text = msg.content,
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                    color = if (msg.me) McmColors.bg else McmColors.text,
                    modifier = Modifier
                        .widthIn(max = 276.dp)
                        .clip(shape)
                        .background(if (msg.me) McmColors.brand else McmColors.bg2)
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                )
                if (msg.me) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (msg.read) "已读" else "已送达",
                        fontSize = 10.sp,
                        color = McmColors.text4,
                        maxLines = 1,
                    )
                }
            }
            if (msg.me) {
                Spacer(Modifier.width(McmSpace.s2))
                McmAvatar(url = meAvatar, name = meName, size = 34.dp)
            }
        }
        Spacer(Modifier.height(McmSpace.s2))
    }
}

@Composable
private fun ChatInputBar(
    draft: String,
    onDraftChange: (String) -> Unit,
    sending: Boolean,
    onSend: () -> Unit,
) {
    val context = LocalContext.current
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var uploading by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null && !uploading) {
            uploading = true
            scope.launch {
                try {
                    val bytes = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    } ?: throw IllegalStateException("读取图片失败")
                    if (bytes.size > 8 * 1024 * 1024) throw IllegalStateException("图片不能超过 8MB")
                    val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                    val ext = if (mime.contains("png", true)) "png" else "jpg"
                    val up = ProfileApi.uploadImage(bytes, "chat_${System.currentTimeMillis()}.$ext", mime)
                    if (up.url.isNotBlank()) onDraftChange(draft + " <img src=\"${up.url}\" /> ")
                } catch (e: Exception) {
                    toast.show(e.message?.ifBlank { "上传失败" } ?: "上传失败")
                } finally {
                    uploading = false
                }
            }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(McmColors.bg),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s3)
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf("😀", "😂", "👍", "❤️", "🔥", "🎉").forEach { e ->
                Text(
                    text = e,
                    fontSize = 19.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.xs))
                        .clickable { onDraftChange(draft + e) }
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (uploading) "上传中…" else "图片",
                fontSize = 12.sp,
                color = McmColors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.xs))
                    .clickable(enabled = !uploading) { picker.launch("image/*") }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(McmColors.line),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = McmSpace.s3, vertical = McmSpace.s2),
            verticalAlignment = Alignment.Bottom,
        ) {
            BasicTextField(
                value = draft,
                onValueChange = onDraftChange,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp, max = 110.dp)
                    .clip(RoundedCornerShape(19.dp))
                    .background(McmColors.bg2),
                textStyle = TextStyle(
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    color = McmColors.text,
                ),
                maxLines = 4,
                cursorBrush = SolidColor(McmColors.brand),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        if (draft.isEmpty()) {
                            Text(
                                text = "发消息…",
                                fontSize = 15.sp,
                                color = McmColors.text4,
                                maxLines = 1,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            Spacer(Modifier.width(McmSpace.s2))
            val active = draft.isNotBlank() && !sending
            Box(
                modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(McmRadius.full))
                    .background(if (active) McmColors.brand else McmColors.bg3)
                    .clickable(enabled = active, onClick = onSend)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (sending) "发送中" else "发送",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) McmColors.bg else McmColors.text4,
                    maxLines = 1,
                )
            }
        }
    }
}
