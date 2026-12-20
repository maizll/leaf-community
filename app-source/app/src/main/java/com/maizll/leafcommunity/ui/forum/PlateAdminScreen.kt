package com.maizll.leafcommunity.ui.forum

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.MyPlate
import com.maizll.leafcommunity.data.api.forum.PlateAdminData
import com.maizll.leafcommunity.data.api.forum.plateAdminData
import com.maizll.leafcommunity.data.api.forum.savePlate
import com.maizll.leafcommunity.ui.common.LocalMcmToast
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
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
        when {
            loading && data == null -> StateView(StateUi.Loading)
            data == null -> StateView(StateUi.Error(error ?: "加载失败"), onRetry = { reloadKey++ })
            !data!!.logged -> StateView(StateUi.Empty("登录后管理版块"))
            else -> Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(McmSpace.gutter),
            ) {
                Text(
                    text = "我管理的版块",
                    fontSize = McmFont.f13,
                    fontWeight = FontWeight.SemiBold,
                    color = McmColors.text2,
                )
                Spacer(Modifier.height(6.dp))
                if (data!!.mine.isEmpty()) {
                    Text("暂无我创建或管理的版块", fontSize = McmFont.f12, color = McmColors.text4)
                } else {
                    data!!.mine.forEach { p ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp)).background(McmColors.bg)
                                .clickable {
                                    editing = p
                                    title = p.title
                                    desc = p.desc
                                    catId = data!!.cats.firstOrNull()?.id ?: 0L
                                    type = ""
                                }
                                .padding(McmSpace.s4),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(p.title.ifBlank { "版块" }, fontSize = McmFont.f14, color = McmColors.text)
                                if (p.desc.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(p.desc, fontSize = McmFont.f11, color = McmColors.text3, maxLines = 2)
                                }
                            }
                            Text("编辑 ›", fontSize = McmFont.f12, color = McmColors.text3)
                        }
                    }
                }
                Spacer(Modifier.height(McmSpace.s6))
            }
        }
    }

    editing?.let { plate ->
        AlertDialog(
            onDismissRequest = { if (!saving) editing = null },
            title = { Text("编辑版块") },
            text = {
                Column {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(10) },
                        enabled = !saving,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("标题（2-10字）", fontSize = McmFont.f12) },
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it.take(60) },
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text("简介（6-60字）", fontSize = McmFont.f12) },
                    )
                    Spacer(Modifier.height(McmSpace.s2))
                    Text("版块分类", fontSize = McmFont.f12, color = McmColors.text3)
                    data?.cats?.forEach { c ->
                        TextButton(enabled = !saving, onClick = { catId = c.id }) {
                            Text((if (catId == c.id) "● " else "○ ") + c.name, color = if (catId == c.id) McmColors.brand else McmColors.text2)
                        }
                    }
                    Text("类型", fontSize = McmFont.f12, color = McmColors.text3)
                    Row {
                        listOf("" to "标准", "image" to "图片", "video" to "视频").forEach { (k, v) ->
                            TextButton(enabled = !saving, onClick = { type = k }) {
                                Text((if (type == k) "● " else "○ ") + v, color = if (type == k) McmColors.brand else McmColors.text2)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !saving && catId > 0L && title.isNotBlank() && desc.isNotBlank(), onClick = {
                    if (saving) return@TextButton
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
                }) { Text(if (saving) "保存中…" else "保存", color = McmColors.brand) }
            },
            dismissButton = { TextButton(onClick = { if (!saving) editing = null }) { Text("取消") } },
        )
    }
}
