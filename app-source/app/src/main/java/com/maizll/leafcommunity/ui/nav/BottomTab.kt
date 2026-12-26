package com.maizll.leafcommunity.ui.nav

import androidx.compose.ui.graphics.vector.ImageVector
import com.maizll.leafcommunity.ui.common.McmIcons

/**
 * 底部 5 个一级 tab（顺序：首页、论坛、商城、消息、我的）。
 *
 * [icon] 底栏消费的线性图标（B 减重规则④：选中态线性 + 品牌色 + 指示器，不做实心替换）。
 * [selectedIcon] 保留给点赞 / 收藏等激活态使用，底栏不再消费；字段与取值不变。
 */
enum class BottomTab(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
) {
    HOME("home", "首页", McmIcons.Home, McmIcons.HomeFilled),
    FORUM("forum", "论坛", McmIcons.Forum, McmIcons.ForumFilled),
    SHOP("shop", "商城", McmIcons.Shop, McmIcons.ShopFilled),
    MESSAGE("message", "消息", McmIcons.Message, McmIcons.MessageFilled),
    ME("me", "我的", McmIcons.Me, McmIcons.MeFilled),
}
