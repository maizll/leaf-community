<?php
/**
 * 移动端社区面板 - 公共函数（mcp_* 唯一前缀）
 * 从入口文件迁移归位：保持全局函数不变，调用方零改动
 */
if (!defined('ABSPATH')) exit;

/* 主题检测（兼容父/子主题） */
function mcp_is_zibll_theme() {
	return get_template() === 'zibll' || get_stylesheet() === 'zibll';
}

/* 前端自动发布：把 assets/app 发布到站点根 /app/（App 静态入口） */

/* 前端发布机制已移除：整站即为 H5，App 直接走插件动态入口 ?mcp_app=1，
   不再把前端文件复制到站点根目录 /app/（该机制是历次「界面不更新」的根源）。 */

