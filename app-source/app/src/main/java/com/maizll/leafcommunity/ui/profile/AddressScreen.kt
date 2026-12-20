package com.maizll.leafcommunity.ui.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.profile.AddressItem
import com.maizll.leafcommunity.data.api.profile.ProfileApi
import com.maizll.leafcommunity.data.session.Session
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 收货地址簿（overlay）。对应 H5 openAddressPage / mobile_community_get_addresses：
 * 列表 + 新建/编辑（mobile_community_save_address）+ 删除（mobile_community_del_address）。
 */
@Composable
fun AddressScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    val session by Session.state.collectAsState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(McmColors.bg2),
    ) {
        when {
            session.user == null && !session.ready -> StateView(StateUi.Loading)
            session.user == null -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(McmSpace.gutter),
            ) {
                ProfileLoginHint(
                    text = "登录后管理收货地址",
                    onLogin = { nav.push("登录") { LoginScreen() } },
                )
            }
            else -> AddressContent()
        }
    }
}

@Composable
private fun AddressContent() {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var items by remember { mutableStateOf<List<AddressItem>?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }

    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AddressItem?>(null) }
    var deleting by remember { mutableStateOf<AddressItem?>(null) }
    var deleteBusy by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        error = null
        try {
            val book = ProfileApi.getAddresses()
            items = book.items
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    val formItem = editing
    when {
        loading && items == null -> StateView(StateUi.Loading)

        items == null && error != null -> StateView(
            StateUi.Error(error ?: "加载失败"),
            onRetry = {
                loading = true
                reloadKey++
            },
        )

        creating || formItem != null -> AddressForm(
            initial = formItem,
            onCancel = {
                creating = false
                editing = null
            },
            onSaved = {
                creating = false
                editing = null
                reloadKey++
            },
        )

        else -> {
            val list = items.orEmpty()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(McmSpace.gutter),
            ) {
                if (!error.isNullOrBlank()) {
                    Text(
                        text = "刷新失败：${error.orEmpty()}",
                        fontSize = McmFont.f12,
                        color = McmColors.text3,
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                }
                if (list.isEmpty()) {
                    ProfileCard {
                        Text(
                            text = "还没有收货地址，先添加一个吧",
                            fontSize = McmFont.f14,
                            color = McmColors.text3,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(vertical = McmSpace.s4),
                        )
                    }
                } else {
                    list.forEachIndexed { index, item ->
                        if (index > 0) Spacer(Modifier.height(McmSpace.s3))
                        AddressRow(
                            item = item,
                            onEdit = { editing = item },
                            onDelete = { deleting = item },
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s4))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brandSoft)
                        .clickable { creating = true }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "＋ 新建收货地址",
                        fontSize = McmFont.f15,
                        color = McmColors.brand,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(McmSpace.s6))
            }

            val target = deleting
            if (target != null) {
                AlertDialog(
                    onDismissRequest = { if (!deleteBusy) deleting = null },
                    title = { Text("删除地址", fontSize = McmFont.f16) },
                    text = {
                        Text(
                            "确定删除「${target.name}」的收货地址？",
                            fontSize = McmFont.f14,
                            color = McmColors.text2,
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = !deleteBusy,
                            onClick = {
                                if (!deleteBusy) {
                                    deleteBusy = true
                                    scope.launch {
                                        try {
                                            ProfileApi.delAddress(target.id)
                                            toast.show("已删除")
                                            deleting = null
                                            reloadKey++
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            toast.show(e.message?.ifBlank { "删除失败" } ?: "删除失败")
                                        } finally {
                                            deleteBusy = false
                                        }
                                    }
                                }
                            },
                        ) {
                            Text("删除", color = McmColors.brand)
                        }
                    },
                    dismissButton = {
                        TextButton(enabled = !deleteBusy, onClick = { deleting = null }) {
                            Text("取消", color = McmColors.text3)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun AddressRow(
    item: AddressItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    ProfileCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = item.name,
                fontSize = McmFont.f15,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
            Spacer(Modifier.width(McmSpace.s2))
            Text(item.phone, fontSize = McmFont.f13, color = McmColors.text3)
            if (item.isDefault) {
                Spacer(Modifier.width(McmSpace.s2))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(McmRadius.full))
                        .background(McmColors.brandSoft)
                        .padding(horizontal = McmSpace.s2, vertical = 2.dp),
                ) {
                    Text(
                        "默认",
                        fontSize = McmFont.f11,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.brand,
                    )
                }
            }
        }
        Spacer(Modifier.height(McmSpace.s1))
        Text(item.fullAddress, fontSize = McmFont.f13, color = McmColors.text2)
        Spacer(Modifier.height(McmSpace.s3))
        Spacer(Modifier.height(McmSpace.s2))
        ProfileDivider(insetStart = 0.dp)
        Row(Modifier.fillMaxWidth().padding(top = McmSpace.s2)) {
            Spacer(Modifier.weight(1f))
            Text(
                "编辑",
                fontSize = McmFont.f13,
                fontWeight = FontWeight.Medium,
                color = McmColors.brand,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
            )
            Text(
                "删除",
                fontSize = McmFont.f13,
                color = McmColors.text3,
                modifier = Modifier
                    .clip(RoundedCornerShape(McmRadius.sm))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = McmSpace.s3, vertical = McmSpace.s1),
            )
        }
    }
}

@Composable
private fun AddressForm(
    initial: AddressItem?,
    onCancel: () -> Unit,
    onSaved: () -> Unit,
) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()

    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var phone by remember(initial?.id) { mutableStateOf(initial?.phone.orEmpty()) }
    var province by remember(initial?.id) { mutableStateOf(initial?.province.orEmpty()) }
    var city by remember(initial?.id) { mutableStateOf(initial?.city.orEmpty()) }
    var address by remember(initial?.id) { mutableStateOf(initial?.address.orEmpty()) }
    var isDefault by remember(initial?.id) { mutableStateOf(initial?.isDefault == true) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    fun submit() {
        if (busy) return
        val n = name.trim()
        val p = phone.trim()
        val a = address.trim()
        if (n.isEmpty() || p.isEmpty() || a.isEmpty()) {
            error = "姓名、手机号、详细地址必填"
            return
        }
        if (!Regex("^1[3-9]\\d{9}$").matches(p)) {
            error = "手机号格式不正确"
            return
        }
        busy = true
        error = ""
        scope.launch {
            try {
                ProfileApi.saveAddress(
                    id = initial?.id.orEmpty(),
                    name = n,
                    phone = p,
                    province = province.trim(),
                    city = city.trim(),
                    address = a,
                    isDefault = isDefault,
                )
                toast.show("已保存")
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message?.ifBlank { "保存失败" } ?: "保存失败"
            } finally {
                busy = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(McmSpace.gutter),
    ) {
        ProfileCard {
            Text(
                text = if (initial == null) "新建地址" else "编辑地址",
                fontSize = McmFont.f16,
                fontWeight = FontWeight.SemiBold,
                color = McmColors.text,
            )
            Spacer(Modifier.height(McmSpace.s3))
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (error.isNotEmpty()) error = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = true,
                placeholder = { Text("收货人姓名", fontSize = McmFont.f14, color = McmColors.text4) },
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
            )
            Spacer(Modifier.height(McmSpace.s3))
            OutlinedTextField(
                value = phone,
                onValueChange = {
                    phone = it
                    if (error.isNotEmpty()) error = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                singleLine = true,
                placeholder = { Text("手机号", fontSize = McmFont.f14, color = McmColors.text4) },
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
            Spacer(Modifier.height(McmSpace.s3))
            Row(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = province,
                    onValueChange = { province = it },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    singleLine = true,
                    placeholder = { Text("省 / 直辖市", fontSize = McmFont.f14, color = McmColors.text4) },
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                )
                Spacer(Modifier.width(McmSpace.s3))
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it },
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    singleLine = true,
                    placeholder = { Text("市 / 区", fontSize = McmFont.f14, color = McmColors.text4) },
                    shape = RoundedCornerShape(McmRadius.md),
                    colors = profileInputColors(),
                )
            }
            Spacer(Modifier.height(McmSpace.s3))
            OutlinedTextField(
                value = address,
                onValueChange = {
                    address = it
                    if (error.isNotEmpty()) error = ""
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy,
                placeholder = {
                    Text("详细地址（街道、门牌号）", fontSize = McmFont.f14, color = McmColors.text4)
                },
                shape = RoundedCornerShape(McmRadius.md),
                colors = profileInputColors(),
                minLines = 2,
                maxLines = 4,
            )
            Spacer(Modifier.height(McmSpace.s2))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !busy) { isDefault = !isDefault },
            ) {
                Checkbox(
                    checked = isDefault,
                    onCheckedChange = { isDefault = it },
                    enabled = !busy,
                    colors = CheckboxDefaults.colors(
                        checkedColor = McmColors.brand,
                        uncheckedColor = McmColors.text4,
                        checkmarkColor = McmColors.bg,
                    ),
                )
                Text("设为默认地址", fontSize = McmFont.f13, color = McmColors.text2)
            }
            ProfileInlineError(error)
            Spacer(Modifier.height(McmSpace.s3))
            ProfilePrimaryButton(
                text = if (busy) "保存中…" else "保存",
                onClick = { submit() },
                enabled = !busy,
            )
            Spacer(Modifier.height(McmSpace.s2))
            ProfileSecondaryButton(
                text = "取消",
                onClick = onCancel,
                enabled = !busy,
            )
        }
        Spacer(Modifier.height(McmSpace.s6))
    }
}
