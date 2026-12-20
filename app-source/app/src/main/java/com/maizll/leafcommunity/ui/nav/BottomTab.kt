package com.maizll.leafcommunity.ui.nav

import androidx.compose.ui.graphics.vector.ImageVector
import com.maizll.leafcommunity.ui.common.McmIcons

/**
 * 底部 5 个一级 tab（顺序：首页、论坛、商城、消息、我的）。
 *
 * [icon] 未选中态的线性图标；[selectedIcon] 选中态的实心图标（小红书式切换）。
 * 原有的 key / label / icon 字段与取值保持不变。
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
