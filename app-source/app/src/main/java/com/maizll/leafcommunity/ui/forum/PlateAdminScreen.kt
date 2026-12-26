package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.MyPlate
import com.maizll.leafcommunity.data.api.forum.PlateAdminData
import com.maizll.leafcommunity.data.api.forum.plateAdminData
import com.maizll.leafcommunity.data.api.forum.savePlate
import com.maizll.leafcommunity.ui.common.EmptyState
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.McmBottomSheet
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
import kotlinx.coroutines.launch

/** 版块管理：我创建/管理的版块，可编辑标题、简介、分类与类型。 */
@Composable
fun PlateAdminScreen(modifier: Modifier = Modifier) {
    val toast = LocalMcmToast.current
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var data by remember { mutableStateOf<PlateAdminData?>(null) }
    var reloadKey by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<MyPlate?>(null) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var catId by remember { mutableStateOf(0L) }
    var type by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            data = plateAdminData()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = e.message?.ifBlank { "加载失败" } ?: "加载失败"
        } finally {
            loading = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(McmColors.bg2)) {
        // 四态交给共享 McmStateView：loading→骨架 / error 可重试 / empty / content 时版块管理
        val adminState = plateAdminStateOf(
            loading = loading,
            data = data,
            error = error,
        )
        McmStateView(
            state = adminState,
            modifier = Modifier.fillMaxSize(),
            onRetry = { reloadKey++ },
            loading = { PlateAdminSkeleton() },
            empty = { EmptyState("登录后管理版块") },
            content = { d ->
                val cardShape = RoundedCornerShape(McmRadius.md)
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
                ) {
                    Text(
                        text = "我管理的版块",
                        fontSize = McmFont.f13,
                        fontWeight = FontWeight.SemiBold,
                        color = McmColors.text3,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    if (d.mine.isEmpty()) {
                        Text("暂无我创建或管理的版块", fontSize = McmFont.caption, color = McmColors.text3)
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(cardShape)
                                .background(McmColors.bg)
                                .border(0.5.dp, McmColors.line, cardShape),
                        ) {
                            d.mine.forEachIndexed { index, p ->
                                if (index > 0) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = McmSpace.s4)
                                            .height(1.dp)
                                            .background(McmColors.line),
                                    )
                                }
                                McmPressable(
                                    onClick = {
                                        editing = p
                                        title = p.title
                                        desc = p.desc
                                        catId = d.cats.firstOrNull()?.id ?: 0L
                                        type = ""
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RectangleShape,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 60.dp)
                                            .padding(horizontal = McmSpace.s4, vertical = McmSpace.s2),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                text = p.title.ifBlank { "版块" },
                                                fontSize = McmFont.noteTitle,
                                                lineHeight = McmFont.noteTitleLine,
                                                fontWeight = FontWeight.SemiBold,
                                                color = McmColors.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            if (p.desc.isNotBlank()) {
                                                Spacer(Modifier.height(2.dp))
                                                Text(
                                                    text = p.desc,
                                                    fontSize = McmFont.caption,
                                                    color = McmColors.text3,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                        Spacer(Modifier.width(McmSpace.s2))
                                        Text("编辑 ›", fontSize = McmFont.caption, color = McmColors.text3)
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(McmSpace.s6))
                }
            },
        )
    }

    editing?.let { plate ->
        McmBottomSheet(
            onDismissRequest = { if (!saving) editing = null },
        ) { _ ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .imePadding()
                    .padding(horizontal = McmSpace.gutter)
                    .padding(bottom = McmSpace.s4),
            ) {
                Text("编辑版块", fontSize = McmFont.f16, fontWeight = FontWeight.Bold, color = McmColors.text)
                Spacer(Modifier.height(McmSpace.s3))
                Text("标题（2-10字）", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(10) },
                    enabled = !saving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("简介（6-60字）", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it.take(60) },
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    shape = RoundedCornerShape(McmRadius.md),
                    textStyle = TextStyle(fontSize = McmFont.f15, color = McmColors.text),
                )
                Spacer(Modifier.height(McmSpace.s3))
                Text("版块分类", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                Column(verticalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                    (data?.cats ?: emptyList()).chunked(3).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                            row.forEach { c ->
                                PlateOptionChip(
                                    label = c.name,
                                    selected = catId == c.id,
                                    enabled = !saving,
                                    onClick = { catId = c.id },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s3))
                Text("类型", fontSize = McmFont.caption, color = McmColors.text3)
                Spacer(Modifier.height(McmSpace.s1))
                Row(horizontalArrangement = Arrangement.spacedBy(McmSpace.s2)) {
                    listOf("" to "标准", "image" to "图片", "video" to "视频").forEach { (k, v) ->
                        PlateOptionChip(
                            label = v,
                            selected = type == k,
                            enabled = !saving,
                            onClick = { type = k },
                        )
                    }
                }
                Spacer(Modifier.height(McmSpace.s4))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(McmSpace.s2),
                ) {
                    TextButton(onClick = { if (!saving) editing = null }, modifier = Modifier.height(48.dp)) {
                        Text("取消", fontSize = McmFont.f15, color = McmColors.text3)
                    }
                    McmLoadingButton(
                        text = "保存",
                        loading = saving,
                        loadingText = "保存中…",
                        onClick = {
                            if (!saving && catId > 0L && title.isNotBlank() && desc.isNotBlank()) {
                                saving = true
                                scope.launch {
                                    try {
                                        savePlate(plate.id, catId, title, desc, type)
                                        toast.show("版块已更新")
                                        editing = null
                                        reloadKey++
                                    } catch (e: Exception) {
                                        toast.show(e.message?.ifBlank { "保存失败" } ?: "保存失败")
                                    } finally {
                                        saving = false
                                    }
                                }
                            }
                        },
                        enabled = !saving && catId > 0L && title.isNotBlank() && desc.isNotBlank(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(McmRadius.full),
                        textStyle = TextStyle(fontSize = McmFont.f15, fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}


/** 版块管理里的选择 chip：视觉约 32dp，热区 32dp（模板 D chip 例外）。 */
@Composable
private fun PlateOptionChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    McmPressable(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 32.dp),
        shape = RoundedCornerShape(McmRadius.full),
        minTouchSize = 32.dp,
        scaleOnPress = true,
    ) {
        Text(
            text = label,
            fontSize = McmFont.caption,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) McmColors.brandTextOnSoft else McmColors.text2,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(McmRadius.full))
                .background(if (selected) McmColors.brandSoft else McmColors.bg3)
                .then(if (selected) Modifier.border(1.dp, McmColors.brand, RoundedCornerShape(McmRadius.full)) else Modifier)
                .padding(horizontal = McmSpace.s3, vertical = 6.dp),
        )
    }
}

/**
 * 版块管理四态映射（供 [PlateAdminScreen] 与单测共用），顺序与旧 `when` 分支一致：
 * 无数据且加载中 → Loading；无数据 → Error；有数据但未登录 → Empty；其余 → Content。
 */
internal fun plateAdminStateOf(
    loading: Boolean,
    data: PlateAdminData?,
    error: String?,
): McmState<PlateAdminData> = when {
    data == null && loading -> McmState.Loading
    data == null -> McmState.Error(error ?: "加载失败")
    !data.logged -> McmState.Empty
    else -> McmState.Content(data)
}

/** 版块管理首屏骨架：3 张版块卡占位，使用共享 [McmSkeleton]。 */
@Composable
private fun PlateAdminSkeleton() {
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
                    .border(0.5.dp, McmColors.line, RoundedCornerShape(McmRadius.md))
                    .padding(McmSpace.s4),
                verticalArrangement = Arrangement.spacedBy(McmSpace.s1),
            ) {
                McmSkeleton(
                    Modifier.width(110.dp).height(14.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
                McmSkeleton(
                    Modifier.fillMaxWidth(0.75f).height(12.dp),
                    shape = RoundedCornerShape(McmRadius.xs),
                )
            }
        }
    }
}
