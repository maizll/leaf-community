<?php
/** 内置 SVG 图标集（避免引入图标库，零冲突） */
if (!defined('ABSPATH')) exit;

class MCP_Icons {
	public static function get($name) {
		$map = array(
			'home'  => '<path d="M3 10.5 12 3l9 7.5"/><path d="M5 9.5V21h14V9.5"/>',
			'grid'  => '<rect x="3" y="3" width="7" height="7" rx="1.5"/><rect x="14" y="3" width="7" height="7" rx="1.5"/><rect x="3" y="14" width="7" height="7" rx="1.5"/><rect x="14" y="14" width="7" height="7" rx="1.5"/>',
			'shop'  => '<path d="M4 7h16l-1.2 12.2a2 2 0 0 1-2 1.8H7.2a2 2 0 0 1-2-1.8L4 7z"/><path d="M8.5 10V6.5a3.5 3.5 0 0 1 7 0V10"/>',
			'msg'   => '<path d="M4 5h16v11H8l-4 4V5z"/>',
			'me'    => '<circle cx="12" cy="8" r="4"/><path d="M4 21c1.5-4 4.5-6 8-6s6.5 2 8 6"/>',
			'star'  => '<path d="m12 3 2.7 5.7 6.3.8-4.6 4.3 1.2 6.2L12 17l-5.6 3 1.2-6.2L3 9.5l6.3-.8L12 3z"/>',
			'link'  => '<path d="M10 14a4 4 0 0 0 6 .4l3-3a4 4 0 1 0-5.7-5.6l-1.5 1.5"/><path d="M14 10a4 4 0 0 0-6-.4l-3 3a4 4 0 1 0 5.7 5.6l1.5-1.5"/>',
			'file'  => '<path d="M6 3h8l4 4v14H6V3z"/><path d="M14 3v4h4"/>',
			'cat'   => '<path d="M4 4h7v7H4zM13 4h7v7h-7zM4 13h7v7H4zM13 13h7v7h-7z"/>',
			'vip'   => '<path d="M3 6l4 4 5-6 5 6 4-4v12H3V6z"/>',
			'plus'  => '<path d="M12 5v14M5 12h14"/>',
		);
		$p = isset($map[$name]) ? $map[$name] : $map['link'];
		return '<svg class="mcp-ic" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">' . $p . '</svg>';
	}

	/** 图标值支持：内置图标名 / 图片 URL / SVG 片段 */
	public static function render($val, $class = '') {
		if (empty($val)) return '';
		if (strpos($val, '<svg') === 0)  return $val;
		if (preg_match('#^https?://#', $val)) return '<img class="mcp-ic mcp-ic-img ' . esc_attr($class) . '" src="' . esc_url($val) . '" alt="" />';
		return self::get($val);
	}
}
