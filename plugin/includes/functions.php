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

/**
 * 子比主题用户 meta 读写（兼容「合并存储」）
 *
 * 子比（zibll/inc/dependent.php）把 medal_details / favorite-posts / like-posts / follow-user /
 * followed-user / message_shield / privacy / custom_avatar / shop_addresses / rewards_* 等
 * 一批 user meta 合并存进 `zib_other_data` 这一个 meta 里，读写都走 zib_get_user_meta() /
 * zib_update_user_meta()。直接 get_user_meta() 对这些 key 永远读不到 / 写不进去。
 * 插件统一走这里的 mcp_umeta_*：有主题函数就用主题函数（与主题完全一致），没有就退回 WP 原生。
 */
if (!function_exists('mcp_umeta_get')) {
	function mcp_umeta_get($uid, $key, $single = true) {
		if (function_exists('zib_get_user_meta')) {
			return zib_get_user_meta($uid, $key, $single);
		}
		return get_user_meta($uid, $key, $single);
	}
}

if (!function_exists('mcp_umeta_set')) {
	function mcp_umeta_set($uid, $key, $value) {
		if (function_exists('zib_update_user_meta')) {
			return zib_update_user_meta($uid, $key, $value);
		}
		return update_user_meta($uid, $key, $value);
	}
}

if (!function_exists('mcp_umeta_delete')) {
	function mcp_umeta_delete($uid, $key) {
		if (function_exists('zib_update_user_meta') && function_exists('zib_get_option_meta_keys')) {
			$keys = zib_get_option_meta_keys('user_meta');
			if (is_array($keys) && in_array($key, $keys, true)) {
				/* 合并 meta 里的 key 不能 delete_user_meta，置空即等于删除 */
				return zib_update_user_meta($uid, $key, '');
			}
		}
		return delete_user_meta($uid, $key);
	}
}

/**
 * App 外观预设（与后台「全局设计令牌 DIY」联动，后台选预设即整体套用一组设计令牌）。
 * 只包含 App 已实现的令牌：字号缩放 / 布局密度 / 卡片风格。
 */
function mcp_app_presets() {
	return array(
		'default'  => array('label' => '默认（小红书）', 'fontScale' => 100, 'density' => 'normal', 'cardStyle' => 'border'),
		'compact'  => array('label' => '紧凑高效',       'fontScale' => 90,  'density' => 'compact', 'cardStyle' => 'border'),
		'large'    => array('label' => '大字号舒适',     'fontScale' => 110, 'density' => 'loose',   'cardStyle' => 'shadow'),
		'bordered' => array('label' => '描边卡片',       'fontScale' => 100, 'density' => 'normal',  'cardStyle' => 'border'),
	);
}

/**
 * 解析当前生效的 App 设计令牌：
 *  1) app_preset != custom 时用预设；
 *  2) 否则用后台三项单独设置；
 *  3) app_token_json（JSON 导入）以白名单键覆盖（用于导入导出/分享模板）。
 */
function mcp_app_tokens($o = null) {
	if (!is_array($o)) $o = function_exists('mcp_get_opt') ? mcp_get_opt() : array();
	$presets = mcp_app_presets();
	$preset  = isset($o['app_preset']) ? (string)$o['app_preset'] : 'custom';
	if ($preset !== 'custom' && isset($presets[$preset])) {
		$token = $presets[$preset];
	} else {
		$fs = (int)($o['app_font_scale'] ?? 100);
		$dn = (string)($o['app_density'] ?? 'normal');
		$cs = (string)($o['app_card_style'] ?? 'border');
		$token = array(
			'fontScale' => in_array($fs, array(90, 100, 110, 120), true) ? $fs : 100,
			'density'   => in_array($dn, array('compact', 'normal', 'loose'), true) ? $dn : 'normal',
			'cardStyle' => in_array($cs, array('flat', 'border', 'shadow'), true) ? $cs : 'border',
		);
	}
	if (!empty($o['app_token_json']) && is_string($o['app_token_json'])) {
		$json = json_decode($o['app_token_json'], true);
		if (is_array($json)) {
			if (isset($json['fontScale']) && in_array((int)$json['fontScale'], array(90, 100, 110, 120), true)) $token['fontScale'] = (int)$json['fontScale'];
			if (isset($json['density']) && in_array($json['density'], array('compact', 'normal', 'loose'), true)) $token['density'] = $json['density'];
			if (isset($json['cardStyle']) && in_array($json['cardStyle'], array('flat', 'border', 'shadow'), true)) $token['cardStyle'] = $json['cardStyle'];
		}
	}
	return array(
		'fontScale' => (int)$token['fontScale'],
		'density'   => (string)$token['density'],
		'cardStyle' => (string)$token['cardStyle'],
	);
}

/**
 * CSF sortable 字段解析：该字段保存为「有序的 键=>开关(0/1)」关联数组（字段里的 switcher 子字段）。
 * 返回按保存顺序排列、且开关为开的 key 列表；空/非法时回退 $fallback（再退回 $allow）。
 * 兼容旧格式（纯 key 列表）。
 */
function mcp_sortable_enabled($value, $allow, $fallback = null) {
	$out = array();
	if (is_array($value) && $value) {
		foreach ($value as $k => $v) {
			if (is_int($k)) {
				// 兼容旧格式：数组项是 key 字符串
				if (is_string($v) && in_array($v, $allow, true) && !in_array($v, $out, true)) $out[] = $v;
			} elseif (!empty($v) && in_array($k, $allow, true) && !in_array($k, $out, true)) {
				$out[] = $k;
			}
		}
	}
	if (!$out) return is_array($fallback) ? $fallback : $allow;
	return $out;
}

/**
 * sortable 配置的「缺键按默认开启」版本（用于字段后来新增过子项、旧站点保存值里没有该键的场景）。
 *
 * 与 mcp_sortable_enabled 的区别：后者只认已保存的 key，缺键等同关闭；本函数把
 * 「$allow 中存在、但保存值里完全没出现的 key」视为默认开启并追加到末尾；
 * 显式保存为 0（!empty($v) 为假）的 key 仍视为关闭、不会被补回。
 * 注意：仅用于「缺键默认开启」语义正确的字段（如 shop_modules / home_modules / 作者页区块 / 顺序表）；
 * bottom_tabs（forum 默认关）等必须继续用 mcp_sortable_enabled。
 */
function mcp_sortable_enabled_fill($value, $allow, $fallback = null) {
	$out = array();
	$seen = array();
	if (is_array($value) && $value) {
		foreach ($value as $k => $v) {
			if (is_int($k)) {
				// 兼容旧格式：数组项是 key 字符串（视为开启）
				if (is_string($v) && in_array($v, $allow, true) && !in_array($v, $out, true)) { $out[] = $v; $seen[$v] = 1; }
			} else {
				$seen[$k] = 1; // 保存值里出现过该键：视为管理员明确表态
				if (!empty($v) && in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k;
			}
		}
	}
	foreach ($allow as $k) {
		if (!isset($seen[$k]) && !in_array($k, $out, true)) $out[] = $k;
	}
	if (!$out) return is_array($fallback) ? $fallback : $allow;
	return $out;
}

/** 更新源仓库（owner/repo）：后台可配（update_repo），默认作者仓库。 */
function mcp_update_repo() {
	$o = function_exists('mcp_get_opt') ? mcp_get_opt() : array();
	$v = isset($o['update_repo']) ? trim((string)$o['update_repo']) : '';
	return preg_match('#^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$#', $v) ? $v : 'maizll/leaf-community';
}
