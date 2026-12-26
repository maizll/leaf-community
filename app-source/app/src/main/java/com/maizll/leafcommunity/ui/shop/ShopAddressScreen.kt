package com.maizll.leafcommunity.ui.shop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.maizll.leafcommunity.data.api.shop.ShopAddress
import com.maizll.leafcommunity.data.api.shop.ShopAddressDraft
import com.maizll.leafcommunity.data.api.shop.ShopApi
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmLoadingButton
import com.maizll.leafcommunity.ui.common.McmPressable
import com.maizll.leafcommunity.ui.common.McmSkeleton
import com.maizll.leafcommunity.ui.common.McmState
import com.maizll.leafcommunity.ui.common.McmStateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/*
 * 收货地址簿（mobile_community_get_addresses / save_address / del_address）。
 * 增删改走 ApiClient.postWrite（_mcp_nonce，与商城下单的 _wpnonce 无关）。
 */

private val SHOP_ADDRESS_PHONE_REGEX = Regex("^1[3-9]\\d{9}$")

data class ShopAddressUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    val items: List<ShopAddress> = emptyList(),
    val error: String? = null,
    val saving: Boolean = false,
    val formError: String? = null,
    val deletingId: String? = null,
)

class ShopAddressViewModel : ViewModel() {

    private val _state = MutableStateFlow(ShopAddressUiState())
    val state: StateFlow<ShopAddressUiState> = _state.asStateFlow()

    fun load() {
        _state.value = _state.value.copy(
            loading = _state.value.items.isEmpty(),
            error = null,
        )
        viewModelScope.launch {
            try {
                val res = ShopApi.getAddresses()
                _state.value = _state.value.copy(
                    loading = false,
                    loaded = true,
                    items = res.items,
                    error = null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    loading = false,
                    loaded = true,
                    error = shopErrorMessage(e),
                )
            }
        }
    }

    fun clearFormError() {
        _state.value = _state.value.copy(formError = null)
    }

    fun save(draft: ShopAddressDraft, onSuccess: () -> Unit) {
        if (_state.value.saving) return
        _state.value = _state.value.copy(saving = true, formError = null)
        viewModelScope.launch {
            try {
                ShopApi.saveAddress(draft)
                val res = ShopApi.getAddresses()
                _state.value = _state.value.copy(
                    loading = false,
                    loaded = true,
                    items = res.items,
                    error = null,
                    saving = false,
                    formError = null,
                )
                onSuccess()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(saving = false, formError = shopErrorMessage(e))
            }
        }
    }

    fun delete(id: String, onResult: (String?) -> Unit) {
        if (_state.value.deletingId != null) return
        _state.value = _state.value.copy(deletingId = id)
        viewModelScope.launch {
            try {
                ShopApi.deleteAddress(id)
                val res = ShopApi.getAddresses()
                _state.value = _state.value.copy(items = res.items, deletingId = null)
                onResult(null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(deletingId = null)
                onResult(shopErrorMessage(e))
            }
        }
    }
}

/** 地址簿页（商城包内二级页）：列表 + 新建 / 编辑 / 删除 + 默认标记。 */
@Composable
fun ShopAddressScreen() {
    val vm: ShopAddressViewModel = viewModel()
    val state by vm.state.collectAsState()
    val toast = LocalMcmToast.current
    LaunchedEffect(Unit) { vm.load() }

    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShopAddress?>(null) }
    var pendingDelete by remember { mutableStateOf<ShopAddress?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时地址列表
            val listState = shopAddressListStateOf(
                loading = state.loading,
                loaded = state.loaded,
                itemsEmpty = state.items.isEmpty(),
                error = state.error,
            )
            McmStateView(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                onRetry = { vm.load() },
                loading = { ShopAddressSkeleton() },
                empty = { EmptyState("还没有收货地址，先新建一个吧") },
                content = {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(McmSpace.gutter),
                        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
                    ) {
                        items(state.items, key = { it.id }) { a ->
                            ShopAddressItem(
                                address = a,
                                onClick = null,
                                onEdit = {
                                    editing = a
                                    vm.clearFormError()
                                    showForm = true
                                },
                                onDelete = { pendingDelete = a },
                                deleting = state.deletingId == a.id,
                            )
                        }
                    }
                },
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(McmColors.bg)
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(0.5.dp).background(McmColors.line))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = McmSpace.gutter, vertical = McmSpace.s2),
            ) {
                McmLoadingButton(
                    text = "＋ 新建收货地址",
                    loading = false,
                    onClick = {
                        editing = null
                        vm.clearFormError()
                        showForm = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }

    if (showForm) {
        ShopAddressEditDialog(
            initial = editing,
            saving = state.saving,
            error = state.formError,
            onDismiss = {
                if (!state.saving) {
                    showForm = false
                    editing = null
                    vm.clearFormError()
                }
            },
            onSave = { draft ->
                vm.save(draft) {
                    toast.show("已保存")
                    showForm = false
                    editing = null
                }
            },
        )
    }

    pendingDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { if (state.deletingId == null) pendingDelete = null },
            title = { Text("删除地址") },
            text = { Text("确定删除「${a.name}」的收货地址吗？") },
            confirmButton = {
                TextButton(
                    enabled = state.deletingId == null,
                    onClick = {
                        vm.delete(a.id) { err ->
                            if (err == null) {
                                toast.show("已删除")
                                pendingDelete = null
                            } else {
                                toast.show(err)
                            }
                        }
                    },
                ) {
                    Text("删除", color = McmColors.badgeV)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            },
        )
    }
}

/**
 * 地址簿列表四态映射（供 [ShopAddressScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 无地址且加载中 → Loading；无地址且出错 → Error；无地址且尚未完成首拉 → Loading；
 * 无地址 → Empty；其余 → Content。
 */
internal fun shopAddressListStateOf(
    loading: Boolean,
    loaded: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    itemsEmpty && loading -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty && !loaded -> McmState.Loading
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 地址选择弹窗四态映射（供 [ShopAddressPickerDialog] 与单测共用）：加载中 / 出错 / 空 / 列表。 */
internal fun shopAddressPickerStateOf(
    loading: Boolean,
    itemsEmpty: Boolean,
    error: String?,
): McmState<Unit> = when {
    loading && itemsEmpty -> McmState.Loading
    itemsEmpty && error != null -> McmState.Error(error)
    itemsEmpty -> McmState.Empty
    else -> McmState.Content(Unit)
}

/** 地址列表首屏骨架：3 张地址卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ShopAddressSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(McmSpace.gutter),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s3),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
            ) {
                McmSkeleton(
                    Modifier.width(120.dp).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.85f).height(13.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.width(72.dp).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}

/** 地址选择弹窗首屏骨架：3 行地址占位，使用共享 [McmSkeleton]。 */
@Composable
private fun ShopAddressPickerSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(McmSpace.s2),
    ) {
        repeat(3) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg2)
                    .padding(McmSpace.s3),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
            ) {
                McmSkeleton(
                    Modifier.width(110.dp).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.8f).height(13.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}

/**
 * 下单面板里的地址选择弹窗：可选中回填、新建、编辑、删除。
 * 打开即重新拉取地址簿；新建完成后自动回填新地址。
 */
@Composable
internal fun ShopAddressPickerDialog(
    initial: List<ShopAddress>,
    onDismiss: () -> Unit,
    onPick: (ShopAddress) -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf(initial) }
    var loading by remember { mutableStateOf(initial.isEmpty()) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ShopAddress?>(null) }
    var saving by remember { mutableStateOf(false) }
    var formError by remember { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ShopAddress?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        loadError = null
        if (items.isEmpty()) loading = true
        scope.launch {
            try {
                items = ShopApi.getAddresses().items
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                loadError = shopErrorMessage(e)
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(Unit) { refresh() }

    Dialog(onDismissRequest = { if (!saving && deletingId == null) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.lg))
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.lg))
                .padding(McmSpace.s4),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "选择收货地址",
                    fontSize = McmFont.f16,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                    modifier = Modifier.weight(1f),
                )
                McmPressable(
                    onClick = {
                        editing = null
                        formError = null
                        showForm = true
                    },
                    enabled = !saving,
                    shape = RoundedCornerShape(McmRadius.full),
                    disabledAlpha = 1f,
                ) {
                    Text(
                        text = "＋ 新建",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brand,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }
            Spacer(Modifier.height(McmSpace.s2))
            val pickerState = shopAddressPickerStateOf(
                loading = loading,
                itemsEmpty = items.isEmpty(),
                error = loadError,
            )
            McmStateView(
                state = pickerState,
                modifier = Modifier.fillMaxWidth(),
                loading = { ShopAddressPickerSkeleton() },
                empty = {
                    Text(
                        text = "还没有收货地址，点右上角「新建」添加",
                        fontSize = McmFont.f13,
                        color = McmColors.text3,
                    )
                },
                error = { message ->
                    Column {
                        ShopErrorText(message.orEmpty())
                        TextButton(onClick = { refresh() }) {
                            Text("重试", fontSize = McmFont.f13, color = McmColors.brand)
                        }
                    }
                },
                content = {
                    LazyColumn(Modifier.heightIn(max = 320.dp)) {
                        items(items, key = { it.id }) { a ->
                            ShopAddressItem(
                                address = a,
                                onClick = { if (!saving) onPick(a) },
                                onEdit = {
                                    editing = a
                                    formError = null
                                    showForm = true
                                },
                                onDelete = { pendingDelete = a },
                                deleting = deletingId == a.id,
                            )
                        }
                    }
                },
            )
            Spacer(Modifier.height(McmSpace.s1))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onDismiss, enabled = !saving) {
                    Text("关闭", fontSize = McmFont.f13, color = McmColors.text3)
                }
            }
        }
    }

    if (showForm) {
        ShopAddressEditDialog(
            initial = editing,
            saving = saving,
            error = formError,
            onDismiss = {
                if (!saving) {
                    showForm = false
                    editing = null
                    formError = null
                }
            },
            onSave = { draft ->
                val wasEditing = editing != null
                saving = true
                formError = null
                scope.launch {
                    try {
                        val savedId = ShopApi.saveAddress(draft)
                        val fresh = ShopApi.getAddresses().items
                        items = fresh
                        saving = false
                        showForm = false
                        editing = null
                        toast.show("已保存")
                        if (!wasEditing) {
                            val created = fresh.firstOrNull { it.id == savedId && savedId.isNotBlank() }
                                ?: fresh.firstOrNull {
                                    it.name == draft.name && it.phone == draft.phone && it.address == draft.address
                                }
                            if (created != null) onPick(created)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        saving = false
                        formError = shopErrorMessage(e)
                    }
                }
            },
        )
    }

    pendingDelete?.let { a ->
        AlertDialog(
            onDismissRequest = { if (deletingId == null) pendingDelete = null },
            title = { Text("删除地址") },
            text = { Text("确定删除「${a.name}」的收货地址吗？") },
            confirmButton = {
                TextButton(
                    enabled = deletingId == null,
                    onClick = {
                        deletingId = a.id
                        scope.launch {
                            try {
                                ShopApi.deleteAddress(a.id)
                                items = ShopApi.getAddresses().items
                                pendingDelete = null
                                toast.show("已删除")
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                toast.show(shopErrorMessage(e))
                            } finally {
                                deletingId = null
                            }
                        }
                    },
                ) {
                    Text("删除", color = McmColors.badgeV)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消")
                }
            },
        )
    }
}

/** 地址卡片：可选的点击选中 + 编辑 / 删除操作。 */
@Composable
private fun ShopAddressItem(
    address: ShopAddress,
    onClick: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    deleting: Boolean,
) {
    McmPressable(
        onClick = { onClick?.invoke() },
        enabled = onClick != null && !deleting,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(McmRadius.md),
        scaleOnPress = true,
        disabledAlpha = 1f,
    ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(McmRadius.md))
                    .background(McmColors.bg)
                    .border(1.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s3),
            ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = address.name,
                    fontSize = McmFont.noteTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text,
                )
                Spacer(Modifier.width(McmSpace.s2))
                Text(address.phone, fontSize = McmFont.caption, color = McmColors.text3)
                if (address.isDefault) {
                    Spacer(Modifier.width(McmSpace.s2))
                    Text(
                        text = "默认",
                        fontSize = McmFont.f11,
                        color = McmColors.brandTextOnSoft,
                        modifier = Modifier
                            .clip(RoundedCornerShape(McmRadius.full))
                            .background(McmColors.brandSoft)
                            .padding(horizontal = McmSpace.s2, vertical = 2.dp),
                    )
                }
            }
            if (address.fullAddress.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(address.fullAddress, fontSize = McmFont.caption, color = McmColors.text3)
            }
            Spacer(Modifier.height(McmSpace.s1))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                McmPressable(
                    onClick = onEdit,
                    enabled = !deleting,
                    shape = RoundedCornerShape(McmRadius.full),
                    disabledAlpha = 1f,
                ) {
                    Text(
                        text = "编辑",
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brandText,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
                Spacer(Modifier.width(McmSpace.s1))
                McmPressable(
                    onClick = onDelete,
                    enabled = !deleting,
                    shape = RoundedCornerShape(McmRadius.full),
                    disabledAlpha = 1f,
                ) {
                    Text(
                        text = if (deleting) "删除中…" else "删除",
                        fontSize = McmFont.caption,
                        fontWeight = FontWeight.SemiBold,
                        color = if (deleting) McmColors.text4 else McmColors.brandText,
                        modifier = Modifier.padding(horizontal = McmSpace.s2, vertical = McmSpace.s1),
                    )
                }
            }
        }
    }
}

/** 地址新增/编辑表单（字段与 H5 addrForm 一致）。 */
@Composable
internal fun ShopAddressEditDialog(
    initial: ShopAddress?,
    saving: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (ShopAddressDraft) -> Unit,
) {
    val key = initial?.id
    var name by remember(key) { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember(key) { mutableStateOf(initial?.phone.orEmpty()) }
    var province by remember(key) { mutableStateOf(initial?.province.orEmpty()) }
    var city by remember(key) { mutableStateOf(initial?.city.orEmpty()) }
    var address by remember(key) { mutableStateOf(initial?.address.orEmpty()) }
    var isDefault by remember(key) { mutableStateOf(initial?.isDefault ?: false) }
    var localError by remember(key) { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(McmRadius.lg))
                .background(McmColors.bg)
                .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.lg))
                .verticalScroll(rememberScrollState())
                .padding(McmSpace.s4),
        ) {
            Text(
                text = if (initial == null) "新建地址" else "编辑地址",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.Bold,
                color = McmColors.text,
            )
            Spacer(Modifier.height(McmSpace.s3))
            // 模板 C：标签 12 text3 在上、输入 15sp、圆角 12、行高 ≥48
            Text("收货人", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it; localError = null },
                placeholder = { Text("收货人姓名", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                singleLine = true,
                enabled = !saving,
                shape = RoundedCornerShape(McmRadius.md),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("手机号", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; localError = null },
                placeholder = { Text("手机号", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                singleLine = true,
                enabled = !saving,
                shape = RoundedCornerShape(McmRadius.md),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Text("所在地区", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                OutlinedTextField(
                    value = province,
                    onValueChange = { province = it },
                    placeholder = { Text("省 / 直辖市", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(McmRadius.md),
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    placeholder = { Text("市 / 区", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                    singleLine = true,
                    enabled = !saving,
                    shape = RoundedCornerShape(McmRadius.md),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            Text("详细地址", fontSize = McmFont.caption, color = McmColors.text3)
            Spacer(Modifier.height(McmSpace.s1))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it; localError = null },
                placeholder = { Text("街道、门牌号", fontSize = McmFont.noteTitle, color = McmColors.text4) },
                textStyle = TextStyle(fontSize = McmFont.noteTitle, color = McmColors.text),
                maxLines = 3,
                enabled = !saving,
                shape = RoundedCornerShape(McmRadius.md),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(McmSpace.s1))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = isDefault,
                    onCheckedChange = { isDefault = it },
                    enabled = !saving,
                )
                Text("设为默认地址", fontSize = McmFont.caption, color = McmColors.text2)
            }
            (localError ?: error)?.let {
                Spacer(Modifier.height(McmSpace.s1))
                ShopErrorText(it)
            }
            Spacer(Modifier.height(McmSpace.s3))
            Spacer(Modifier.height(McmSpace.s3))
            Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s3)) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Text("取消", fontSize = McmFont.noteTitle, color = McmColors.text3)
                }
                McmLoadingButton(
                    text = "保存",
                    loading = saving,
                    loadingText = "保存中…",
                    onClick = {
                        val n = name.trim()
                        val ph = phone.trim()
                        val ad = address.trim()
                        val bad = when {
                            n.isEmpty() || ph.isEmpty() || ad.isEmpty() -> "姓名、手机号、详细地址必填"
                            !SHOP_ADDRESS_PHONE_REGEX.matches(ph) -> "手机号格式不正确"
                            else -> null
                        }
                        if (bad != null) {
                            localError = bad
                        } else {
                            localError = null
                            onSave(
                                ShopAddressDraft(
                                    id = initial?.id.orEmpty(),
                                    name = n,
                                    phone = ph,
                                    province = province.trim(),
                                    city = city.trim(),
                                    address = ad,
                                    isDefault = isDefault,
                                ),
                            )
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier.weight(1f).height(48.dp),
                    containerColor = McmColors.brandFill,
                    contentColor = McmColors.onBrand,
                    shape = RoundedCornerShape(McmRadius.full),
                    textStyle = TextStyle(fontSize = McmFont.noteTitle, fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}
