<?php
/**
 * 移动端社区面板 - 文章内容规范化器
 * 作用：把 WordPress/子比 的正文 HTML 转成 App 前端可渲染的结构
 *  1. 图片代理地址还原为 CDN 直连（hlx_img_proxy 匿名访问 400，App 内必然裂图）
 *  2. wp-block-gallery 画廊 → App 网格类（columns-N）
 *  3. wp-block-image figure → App figure 类
 *  4. 子比视频播放器 new-dplayer/dplayer → <video> 或占位说明
 *  5. 清理空 p/div、连续 <br>、主题遗留内联尺寸
 */
if (!defined('ABSPATH')) exit;

class MCP_Content {

	/** 主入口：$html 为 the_content 过滤后的 HTML */
	public static function normalize($html) {
		$html = (string)$html;
		if ($html === '') return '';

		$html = self::unproxy_images($html);
		$html = self::convert_gallery($html);
		$html = self::convert_video($html);
		$html = self::convert_figure($html);
		$html = self::clean_empty($html);
		$html = self::clean_attrs($html);
		return $html;
	}

	/* -------------------------------------------------- 1. 图片代理 → CDN 直连 */
	public static function unproxy_images($html) {
		// src=".../admin-ajax.php?action=hlx_img_proxy&amp;url=<encoded>"
		return preg_replace_callback('#(<img\b[^>]*\bsrc=)(["\'])(.*?)\2#i', function ($m) {
			$pre = $m[1] . $m[2];
			$url = html_entity_decode($m[3], ENT_QUOTES, 'UTF-8');
			if (stripos($url, 'hlx_img_proxy') === false) return $m[0];
			$q = parse_url($url);
			if (!empty($q['query'])) {
				parse_str($q['query'], $arr);
				if (!empty($arr['url'])) return $pre . esc_url($arr['url']) . $m[2];
			}
			return $m[0];
		}, $html);
	}

	/* -------------------------------------------------- 2. 画廊 → App 网格 */
	public static function convert_gallery($html) {
		return preg_replace_callback('#<figure\b([^>]*)>(.*?)</figure>#is', function ($m) {
			$attrs = $m[1];
			$inner = $m[2];
			if (stripos($attrs, 'wp-block-gallery') === false) return $m[0];

			// 列数
			$cols = 1;
			if (preg_match('/columns-(\d+)/i', $attrs, $c)) $cols = max(1, min(4, (int)$c[1]));

			// 去掉主题布局类（App 无主题 CSS，避免 is-layout-* 冲突）
			$attrs = preg_replace('/\bis-layout-[a-z]+\b/i', '', $attrs);
			$attrs = preg_replace('/\bwp-block-gallery-is-layout-[a-z]+\b/i', '', $attrs);

			// 规范地重写 class
			$classes = array();
			if (preg_match('/\bclass=(["\'])([^"\']*)\1/i', $attrs, $cm)) {
				foreach (preg_split('/\s+/', trim($cm[2])) as $one) {
					$one = trim($one);
					if ($one === '' || stripos($one, 'wp-block-gallery') !== false) continue;
					$classes[] = $one;
				}
				$attrs = str_replace($cm[0], 'class="' . implode(' ', $classes) . '"', $attrs);
			}
			$classes[] = 'mcm-gallery';
			$classes[] = 'mcm-cols-' . $cols;

			// 重建标签（属性在前，class 在后，避免破坏结构）
			$attrs = preg_replace('/\s*\bclass=("|\')(.*?)\1/i', '', $attrs);
			return '<figure' . rtrim($attrs) . ' class="' . implode(' ', $classes) . '">' . $inner . '</figure>';
		}, $html);
	}

	/* -------------------------------------------------- 3. 视频播放器 → <video> */
	public static function convert_video($html) {
		// 子比/主题视频播放器：<div class="new-dplayer ..." data-video-url="...mp4">
		$html = preg_replace_callback('#<div\b([^>]*\bclass=["\'][^"\']*(?:new-dplayer|dplayer|wp-block-video)[^"\']*["\'][^>]*)>(.*?)</div>#is', function ($m) {
			$attrs = $m[1];
			$url = '';
			if (preg_match('/data-video-url=["\']([^"\']+)["\']/i', $attrs, $v)) $url = html_entity_decode($v[1], ENT_QUOTES, 'UTF-8');
			if ($url === '' && preg_match('/data-src=["\']([^"\']+)["\']/i', $attrs, $v2)) $url = html_entity_decode($v2[1], ENT_QUOTES, 'UTF-8');
			if ($url === '') {
				return '<div class="mcm-media-tip">该内容为视频/媒体，请在网页版查看</div>';
			}
			$ext = strtolower(pathinfo(parse_url($url, PHP_URL_PATH) ?: '', PATHINFO_EXTENSION));
			if (in_array($ext, array('mp4', 'webm', 'ogg', 'm4v'), true)) {
				return '<div class="mcm-video-wrap"><video class="mcm-video" controls preload="metadata" playsinline src="' . esc_url($url) . '"></video></div>';
			}
			return '<div class="mcm-media-tip">外部媒体：<a href="' . esc_url($url) . '" target="_blank" rel="noopener">点击查看</a></div>';
		}, $html);
		return $html;
	}

	/* -------------------------------------------------- 4. figure 类名 */
	public static function convert_figure($html) {
		return preg_replace_callback('#<figure\b([^>]*)>#i', function ($m) {
			$attrs = $m[1];
			if (stripos($attrs, 'wp-block-gallery') !== false) return $m[0]; // 画廊已处理
			$classes = array();
			if (preg_match('/\bclass=("|\')(.*?)\1/i', $attrs, $cm)) {
				foreach (preg_split('/\s+/', trim($cm[2])) as $one) {
					$one = trim($one);
					if ($one === '') continue;
					$one = preg_replace('/\bwp-block-image\b/i', 'mcm-figure', $one);
					$classes[] = $one;
				}
				$attrs = str_replace($cm[0], 'class="' . implode(' ', $classes) . '"', $attrs);
			} else {
				$classes[] = 'mcm-figure';
				$attrs = trim($attrs) . ' class="mcm-figure"';
			}
			return '<figure' . rtrim($attrs) . '>';
		}, $html);
	}

	/* -------------------------------------------------- 5. 空元素与多余换行 */
	public static function clean_empty($html) {
		// 去掉完全空的 p/div/span（保留带 &nbsp; 的，避免误删）
		$html = preg_replace('#<(p|div|span)\b[^>]*>(\s|&nbsp;)*</\1>#i', '', $html);
		// 连续 3 个以上 <br> 压成 1 个
		$html = preg_replace('#(?:<br\s*/?>\s*){3,}#i', '<br>', $html);
		// 纯 <br> 段落（常见于编辑器的空行）去掉
		$html = preg_replace('#<p\b[^>]*>(?:\s|&nbsp;)*<br\s*/?>(?:\s|&nbsp;)*</p>#i', '', $html);
		return $html;
	}

	/* -------------------------------------------------- 6. 属性清理 */
	public static function clean_attrs($html) {
		// 移除事件属性（安全）
		$html = preg_replace('/\son\w+\s*=\s*(?:"[^"]*"|\'[^\']*\'|[^\s>]+)/i', '', $html);
		// 移除主题布局/交互类（App 无主题 CSS，避免错位）
		$html = preg_replace('/\bclass="[^"]*\b(?:is-layout-flow|is-layout-flex|wp-block-gallery-is-layout-[a-z]+|alignwide|alignfull)\b[^"]*"/i', 'class=""', $html);
		// img 的 width/height 属性移除（CSS 控制比例，防拉伸）
		$html = preg_replace_callback('#<img\b[^>]*>#i', function ($m) {
			$t = preg_replace('/\s(width|height|style)=("[^"]*"|\'[^\']*\'|[^\s>]+)/i', '', $m[0]);
			return $t;
		}, $html);
		return $html;
	}
}
