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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.maizll.leafcommunity.data.api.forum.ForumApi
import com.maizll.leafcommunity.data.api.forum.ForumPlate
import com.maizll.leafcommunity.ui.common.McmImage
import com.maizll.leafcommunity.ui.common.StateUi
import com.maizll.leafcommunity.ui.common.StateView
import com.maizll.leafcommunity.ui.nav.LocalMcmNavigator
import com.maizll.leafcommunity.ui.theme.McmColors
import com.maizll.leafcommunity.ui.theme.McmFont
import com.maizll.leafcommunity.ui.theme.McmRadius
import com.maizll.leafcommunity.ui.theme.McmSpace
import kotlinx.coroutines.CancellationException

/** 我关注的论坛版块（mobile_community_get_follow_plates）。 */
@Composable
fun FollowPlatesScreen(modifier: Modifier = Modifier) {
    val nav = LocalMcmNavigator.current
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var plates by remember { mutableStateOf<List<ForumPlate>>(emptyList()) }
    var reloadKey by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadKey) {
        loading = true
        error = null
        try {
            plates = ForumApi.getFollowPlates()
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
            loading && plates.isEmpty() -> StateView(StateUi.Loading)
            error != null && plates.isEmpty() -> StateView(StateUi.Error(error.orEmpty()), onRetry = { reloadKey++ })
            plates.isEmpty() -> StateView(StateUi.Empty("还没有关注版块"))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    start = McmSpace.s3, end = McmSpace.s3, top = McmSpace.s3, bottom = McmSpace.s5,
                ),
            ) {
                items(plates, key = { it.id }) { plate ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(McmColors.bg)
                            .clickable {
                                nav.push("版块") { ForumBoardScreen(plate = plate) }
                            }
                            .padding(horizontal = McmSpace.s3, vertical = McmSpace.s3),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (plate.imageUrl.isNotBlank()) {
                            McmImage(
                                model = plate.imageUrl,
                                contentDescription = plate.name,
                                modifier = Modifier.size(44.dp),
                                shape = RoundedCornerShape(12.dp),
                                background = McmColors.bg2,
                            )
                        }
                        Spacer(Modifier.width(McmSpace.s3))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = plate.name.ifBlank { "版块" },
                                fontSize = McmFont.f15,
                                fontWeight = FontWeight.SemiBold,
                                color = McmColors.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (plate.desc.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = plate.desc,
                                    fontSize = McmFont.f12,
                                    color = McmColors.text3,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (plate.count > 0) {
                            Spacer(Modifier.width(McmSpace.s2))
                            Text("${plate.count} 帖", fontSize = McmFont.f11, color = McmColors.text4)
                        }
                    }
                }
            }
        }
    }
}
