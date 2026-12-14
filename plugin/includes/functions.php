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

/**
 * 头像地址修复：补回主题剥掉的协议
 *
 * 子比 zib_get_user_avatar_url() 里有一句
 *   preg_replace('/^(https:|http:)/', '', $custom_avatar)
 * 于是自定义头像变成协议相对地址 `//host/x.jpg`。App 的 WebView 从 file:// 壳
 * 加载时，会把 `//host/x.jpg` 解析成 `file://host/x.jpg` 而加载失败（头像空白）。
 * 这里复用正文图片同一套修复（MCP_Content::fix_img_url），保证两边规则一致。
 *
 * @param mixed $url
 * @return string
 */
function mcp_avatar_fix($url) {
    $url = is_string($url) ? trim($url) : '';
    if ($url === '') return '';
    if (class_exists('MCP_Content') && method_exists('MCP_Content', 'fix_img_url')) {
        return MCP_Content::fix_img_url($url);
    }
    /* 内容类未加载时（极早调用）退回最小补全，行为不退化 */
    return strpos($url, '//') === 0 ? 'https:' . $url : $url;
}

/**
 * 统一的头像地址获取
 *
 * 【为什么不能直接用 get_avatar_url()】
 * 子比主题把自定义头像存在 user meta `custom_avatar` 里，并挂了一个
 * `pre_get_avatar` filter 来替换头像 —— 但那个 filter 只作用于 get_avatar()
 * 返回的 HTML 字符串，`get_avatar_url()` 完全绕过它。
 *
 * 结果：网站上是用户自己上传的头像，App 里却是 Gravatar 默认图（或者空白）。
 * 这里统一优先取主题的自定义头像，没有才回落到 WP 默认。
 *
 * @param int    $user_id 用户 ID
 * @param int    $size    尺寸（仅影响回落时的 Gravatar 参数）
 * @return string
 */
function mcp_avatar_url($user_id, $size = 96) {
    $user_id = (int)$user_id;
    if ($user_id <= 0) return '';

    /* ① 主题的自定义头像（后台「个人资料」上传的那个） */
    if (function_exists('zib_get_user_avatar_url')) {
        $u = mcp_avatar_fix(zib_get_user_avatar_url($user_id));
        if ($u !== '') return $u;
    }
    if (function_exists('zib_get_user_meta')) {
        $u = zib_get_user_meta($user_id, 'custom_avatar', true);
        $u = $u ? mcp_avatar_fix(str_replace('tb.himg.baidu.com', 'himg.bdimg.com', $u)) : '';
        if ($u !== '') return $u;
    }

    /* ② 子比可能用头像框插件/字段别名 */
    $alt = get_user_meta($user_id, 'custom_avatar', true);
    if (is_string($alt) && $alt !== '') return mcp_avatar_fix($alt);

    /* ③ 回落到 WordPress 默认（Gravatar / 站点头像设置）；
       取不到时前端会用「字母头像」兜底，这里保持原样返回，不要拿空串盖掉它 */
    return get_avatar_url($user_id, array('size' => $size));
}

/**
 * 头像框（VIP / 等级徽章等）—— 主题有就带上，没有返回空。
 * App 端把它当装饰层叠在头像上。
 */
function mcp_avatar_badge($user_id) {
    $user_id = (int)$user_id;
    if ($user_id <= 0) return '';
    if (function_exists('zib_get_avatar_badge')) {
        $h = zib_get_avatar_badge($user_id, 0);
        if (is_string($h) && $h !== '') {
            /* 只要图片地址，不要整段 HTML（App 端自己渲染） */
            if (preg_match('/<img[^>]+src=["\']([^"\']+)["\']/i', $h, $m)) return $m[1];
        }
    }
    return '';
}
