<?php
/**
 * 移动端社区面板 - 文章内容规范化器
 * 作用：把 WordPress/子比 的正文 HTML 转成 App 前端可渲染的结构
 *  1. 图片地址统一修复：实体解码 → 站点代理（hlx_img_proxy）还原 → 协议补全，
 *     再把外链图换成插件自己的同源代理（CDN 按 Referer 防盗链，WebView 必带 Referer → 403；
 *     站点自带的 hlx_img_proxy 只注册了 wp_ajax_ 没注册 nopriv，匿名请求直接 400）。
 *     列表九宫格 / 商城相册 / 头像 / 详情正文全部走同一套（见 fix_img_url / app_img_url）。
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

		/* 图片先统一出口：src / data-src / srcset 三个属性都过 app_img_url()。
		   必须排在 unproxy_images() 前面 —— 否则代理地址先被还原成 CDN 直连，
		   就再也判断不出「这张图原本要代理」了。 */
		$html = self::app_images($html);
		$html = self::unproxy_images($html);
		$html = self::convert_gallery($html);
		$html = self::convert_video($html);
		$html = self::convert_misc_blocks($html);
		$html = self::convert_figure($html);
		$html = self::clean_empty($html);
		$html = self::clean_attrs($html);
		/* 子比/WordPress 的 esc_url() 会把图片地址里的 & 写成 &#038;（或 &#38;）。
		   App 端 HTML 解析器若没做实体解码，会把 # 之后的代理参数当锚点丢掉，导致图片代理取不到 u 参数。
		   这里统一还原成原样 &（HTML5 属性中合法），浏览器、WebView、旧版 App 都能直接使用。 */
		$html = str_replace(array('&#038;', '&#38;'), '&', $html);
		return $html;
	}

	/* -------------------------------------------------- 1. 图片地址修复（全站共用一份） */

	/**
	 * 从站点自带图片代理（hlx_img_proxy）地址里取出真实上游地址。
	 *
	 * 这是「取上游」唯一实现：unproxy_images() 与 fix_img_url() 共用，
	 * 不再有第二套解析逻辑（两套实现是之前列表页/详情页行为不一致的根源）。
	 *
	 * @return string|null 不是代理地址、或解析不出 url 参数时返回 null（调用方保留原样）
	 */
	public static function proxy_target($url) {
		$url = html_entity_decode((string)$url, ENT_QUOTES, 'UTF-8');
		if (stripos($url, 'hlx_img_proxy') === false) return null;
		$q = parse_url($url);
		if (empty($q['query'])) return null;
		parse_str($q['query'], $arr);
		if (empty($arr['url'])) return null;
		return (string)$arr['url'];
	}

	/**
	 * 单个图片地址修复（列表九宫格 / 商城相册 / 头像 / 正文共用）。
	 *
	 *  ① HTML 实体解码：正文里存的是 `&#038;` / `&amp;` 形态，不解码 parse_str 取不到 url 参数
	 *  ② 站点代理地址 → 取出上游真实地址（hlx_img_proxy 匿名访问 400）
	 *  ③ 协议相对 `//host/x.jpg` → `https://host/x.jpg`
	 *     （子比 zib_get_user_avatar_url 用 preg_replace('/^(https:|http:)/','') 把协议剥了，
	 *       WebView 的 file:// 壳阶段会把它解析成 file://host/x.jpg 而失败）
	 *  ④ 只有 host/path 的残缺串 → 补 https://
	 *  ⑤ 已带协议的（http/https/data/blob/…）原样返回，绝不二次改写
	 *
	 * @param string $url 原始地址（可能带 HTML 实体、可能是代理地址、可能缺协议）
	 * @return string 可直接交给 <img src> 的绝对地址
	 */
	public static function fix_img_url($url) {
		$url = trim((string)$url);
		if ($url === '') return '';

		/* ① 实体解码（&#038; → &） */
		$url = trim(html_entity_decode($url, ENT_QUOTES, 'UTF-8'));
		/* ② 代理地址 → 上游真实地址 */
		$direct = self::proxy_target($url);
		if ($direct !== null) $url = trim(html_entity_decode($direct, ENT_QUOTES, 'UTF-8'));
		if ($url === '') return '';

		/* ⑤ 已带协议：原样返回（data: 内联图也走这里，不能被补成 https://data:...） */
		if (preg_match('#^[a-z][a-z0-9+.\-]*:#i', $url)) return $url;

		/* ③ 协议相对地址 */
		if (strpos($url, '//') === 0) return 'https:' . $url;

		/* 站点根相对路径：补站点域名，不能拼成 https:///wp-content/... */
		if ($url[0] === '/') {
			$home = function_exists('home_url') ? (string)home_url() : '';
			return $home === '' ? $url : rtrim($home, '/') . $url;
		}

		/* ④ 缺协议的 host/path */
		return 'https://' . ltrim($url, '/');
	}

	/**
	 * 生成插件自己的同源图片代理地址。
	 * 前端直接当 <img src> 用：同源、不触发混合内容、不触发跨域。
	 */
	public static function img_proxy_url($direct_url) {
		$direct_url = (string)$direct_url;
		if ($direct_url === '') return '';
		$base = function_exists('admin_url') ? (string)admin_url('admin-ajax.php') : '/wp-admin/admin-ajax.php';
		return $base . '?action=mobile_community_img&u=' . rawurlencode($direct_url);
	}

	/**
	 * 这张图要不要走插件代理。
	 *
	 * 只有两类必须代理：
	 *  · 原本就是站点自带的 hlx_img_proxy 地址（那只注册了登录态 action，匿名 400）
	 *  · 葫芦侠图床（按 Referer 防盗链，带 Referer 必 403）
	 * 站内自有 uploads 直连图不包装：省一次跳转、省服务器流量。
	 */
	public static function img_needs_proxy($raw, $direct) {
		$decoded = html_entity_decode((string)$raw, ENT_QUOTES, 'UTF-8');
		if (stripos($decoded, 'hlx_img_proxy') !== false) return true;
		$host = strtolower((string)parse_url((string)$direct, PHP_URL_HOST));
		if ($host === '') return false;
		return ($host === 'huluxia.com' || substr($host, -12) === '.huluxia.com');
	}

	/**
	 * API 输出用的图片地址：先修复，再按需换成插件同源代理。
	 * 列表九宫格 / 商城相册 / 详情正文都从这里出。
	 */
	public static function app_img_url($url) {
		$raw    = (string)$url;
		$direct = self::fix_img_url($raw);
		if ($direct === '') return '';
		/* 已经是插件代理地址：不重复包装（幂等） */
		if (strpos($direct, 'action=mobile_community_img') !== false) return $direct;
		if (!self::img_needs_proxy($raw, $direct)) return $direct;
		return self::img_proxy_url($direct);
	}

	/**
	 * srcset：逗号分隔的「URL 尺寸」列表，逐个 URL 修。
	 * @return string 没有需要修的就原样返回（不改变原有格式）
	 */
	public static function fix_srcset($srcset) {
		$srcset = (string)$srcset;
		if ($srcset === '') return '';
		/* data: 的 base64 里可能带逗号，按逗号拆会拆坏，整串放行 */
		if (stripos($srcset, 'data:') !== false) return $srcset;

		$changed = false;
		$out     = array();
		foreach (explode(',', $srcset) as $one) {
			$one = trim($one);
			if ($one === '') continue;
			$bits = preg_split('/\s+/', $one);
			$orig = (string)array_shift($bits);
			$url  = self::app_img_url($orig);
			if ($url !== $orig) $changed = true;
			$out[] = $url . (!empty($bits) ? ' ' . implode(' ', $bits) : '');
		}
		return $changed ? implode(', ', $out) : $srcset;
	}

	/** 正文图片统一出口：src / data-src / srcset 三个属性逐个修（HTML 上下文，值走 esc_url） */
	public static function app_images($html) {
		return preg_replace_callback('#<img\b[^>]*>#i', function ($m) {
			return self::fix_img_tag($m[0]);
		}, (string)$html);
	}

	/** 修单个 <img> 标签的图片地址属性；标签本身结构不动 */
	public static function fix_img_tag($tag) {
		$tag = (string)$tag;

		/* src：`(?<![-\w])` 排除 data-src 之类带连字符的同类属性
		   注意：值没变就原样返回，绝不能无脑过 esc_url —— esc_url() 会把
		   不在协议白名单里的 data: 内联图抹成空串（正文里的 base64 图会消失）。 */
		$tag = preg_replace_callback('#((?<![-\w])src=)(["\'])(.*?)\2#i', function ($m) {
			$new = self::app_img_url($m[3]);
			if ($new === '' || $new === $m[3]) return $m[0];
			return $m[1] . $m[2] . esc_url($new) . $m[2];
		}, $tag);

		/* data-src：主题开懒加载时图片真实地址在这里，只看 src 会整页失效 */
		$tag = preg_replace_callback('#(data-src=)(["\'])(.*?)\2#i', function ($m) {
			$new = self::app_img_url($m[3]);
			if ($new === '' || $new === $m[3]) return $m[0];
			return $m[1] . $m[2] . esc_url($new) . $m[2];
		}, $tag);

		/* srcset：多候选，逐个修 + 逐个转义 */
		$tag = preg_replace_callback('#((?<![-\w])srcset=)(["\'])(.*?)\2#i', function ($m) {
			$fixed = self::fix_srcset($m[3]);
			if ($fixed === $m[3]) return $m[0];
			$cands = array();
			foreach (explode(',', $fixed) as $one) {
				$one = trim($one);
				if ($one === '') continue;
				$bits = preg_split('/\s+/', $one);
				$url  = esc_url((string)array_shift($bits));
				$cands[] = $url . (!empty($bits) ? ' ' . implode(' ', $bits) : '');
			}
			return $m[1] . $m[2] . implode(', ', $cands) . $m[2];
		}, $tag);

		return $tag;
	}

	/**
	 * 兼容入口（详情页历史上直接调它）：把 <img src> 里的站点代理地址还原成直连。
	 * 现在 normalize() 会先跑 app_images()，这里的 src 逻辑保持历史语义不变，
	 * 只作为兜底（也兼容外部直接调用 unproxy_images() 的地方）。
	 */
	public static function unproxy_images($html) {
		// src=".../admin-ajax.php?action=hlx_img_proxy&amp;url=<encoded>"
		return preg_replace_callback('#(<img\b[^>]*\bsrc=)(["\'])(.*?)\2#i', function ($m) {
			$pre    = $m[1] . $m[2];
			$direct = self::proxy_target($m[3]);
			if ($direct === null) return $m[0];
			return $pre . esc_url($direct) . $m[2];
		}, $html);
	}

	/* -------------------------------------------------- 图片代理的 SSRF 防线 */

	/**
	 * 校验代理目标是否允许抓取（SSRF 防线）。
	 *
	 * @param string $url 目标地址
	 * @return string 空串=放行；否则返回拒绝原因（写日志用）
	 */
	public static function img_url_reject($url) {
		$url = trim((string)$url);
		if ($url === '') return 'empty';
		$p = parse_url($url);
		if (!is_array($p) || empty($p['scheme']) || empty($p['host'])) return 'no-host';
		$scheme = strtolower($p['scheme']);
		if ($scheme !== 'http' && $scheme !== 'https') return 'scheme:' . $scheme;

		$host = strtolower(rtrim($p['host'], '.'));
		if (isset($host[0]) && $host[0] === '[') $host = trim($host, '[]'); // [::1]
		if ($host === '') return 'no-host';

		/* 主机名形态：localhost / *.local / 无点裸主机名（内网机器名） */
		if ($host === 'localhost' || substr($host, -6) === '.local' || strpos($host, '.') === false) {
			return 'host:' . $host;
		}

		/* IPv4 字面量：内网 + 保留 + 组播，全部拒 */
		if (filter_var($host, FILTER_VALIDATE_IP, FILTER_FLAG_IPV4)) {
			$long = ip2long($host);
			if ($long === false) return 'bad-ip';
			$blocks = array(
				array('0.0.0.0', 8),     array('10.0.0.0', 8),    array('100.64.0.0', 10),
				array('127.0.0.0', 8),   array('169.254.0.0', 16), array('172.16.0.0', 12),
				array('192.0.0.0', 24),  array('192.168.0.0', 16), array('198.18.0.0', 15),
				array('224.0.0.0', 4),   array('240.0.0.0', 4),
			);
			foreach ($blocks as $b) {
				$mask = -1 << (32 - $b[1]);
				if (($long & $mask) === (ip2long($b[0]) & $mask)) return 'private-ip:' . $host;
			}
			return '';
		}

		/* IPv6 字面量：::1 / fc00::/7 / fe80::/10 */
		if (filter_var($host, FILTER_VALIDATE_IP, FILTER_FLAG_IPV6)) {
			$bin = inet_pton($host);
			if ($bin === false) return 'bad-ip';
			if ($bin === inet_pton('::1')) return 'private-ip:' . $host;
			$b1 = ord($bin[0]);
			$b2 = ord($bin[1]);
			if (($b1 & 0xfe) === 0xfc) return 'private-ip:' . $host;      // fc00::/7
			if ($b1 === 0xfe && ($b2 & 0xc0) === 0x80) return 'private-ip:' . $host; // fe80::/10
			return '';
		}

		/* 普通域名：放行（不做 DNS 解析，避免每次取图都多一次查询） */
		return '';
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
			$inner = $m[2];
			// Gutenberg 视频块本身已包含 <video>，原样保留
			if (stripos($attrs, 'wp-block-video') !== false && stripos($inner, '<video') !== false) return $m[0];
			$url = '';
			// 子比 DPlayer：video-url="..."（优先）
			if (preg_match('/\bvideo-url=["\']([^"\']+)["\']/i', $attrs, $v0)) $url = html_entity_decode($v0[1], ENT_QUOTES, 'UTF-8');
			if ($url === '' && preg_match('/data-video-url=["\']([^"\']+)["\']/i', $attrs, $v)) $url = html_entity_decode($v[1], ENT_QUOTES, 'UTF-8');
			if ($url === '' && preg_match('/data-src=["\']([^"\']+)["\']/i', $attrs, $v2)) $url = html_entity_decode($v2[1], ENT_QUOTES, 'UTF-8');
			if ($url === '') {
				// 传统媒体块无法提取地址时不再输出「请去网页版」提示；整块隐藏，避免破坏阅读
				return '';
			}
			return '<div class="mcm-video-wrap"><video class="mcm-video" controls preload="metadata" playsinline src="' . esc_url($url) . '"></video></div>';
		}, $html);
		return $html;
	}

	/* -------------------------------------------------- 3b. Gutenberg 其他常见块 */
	public static function convert_misc_blocks($html) {
		/* 表格：把 Gutenberg table 转成可读的行文本，避免 App TextView 把表格挤成一团 */
		$html = preg_replace_callback('#<figure\b[^>]*\bwp-block-table\b[^>]*>(.*?)</figure>#is', function ($m) {
			return self::table_to_text($m[1]);
		}, $html);
		$html = preg_replace_callback('#<table\b[^>]*>(.*?)</table>#is', function ($m) {
			return self::table_to_text($m[1]);
		}, $html);
		/* 嵌入内容（YouTube/Bilibili/iframe）：转成可点击链接，不输出 iframe */
		$html = preg_replace_callback('#<figure\b[^>]*\bwp-block-embed\b[^>]*>(.*?)</figure>#is', function ($m) {
			$inner = $m[1];
			if (preg_match('#(?:src|data-src)=["\']([^"\']+)["\']#i', $inner, $u)) {
				$url = html_entity_decode($u[1], ENT_QUOTES, 'UTF-8');
				return '<p><a href="' . esc_url($url) . '" target="_blank" rel="noopener">▶ 查看嵌入内容</a></p>';
			}
			return '';
		}, $html);
		$html = preg_replace_callback('#<iframe\b([^>]*)>(.*?)</iframe>#is', function ($m) {
			if (preg_match('#src=["\']([^"\']+)["\']#i', $m[1], $u)) {
				$url = html_entity_decode($u[1], ENT_QUOTES, 'UTF-8');
				return '<p><a href="' . esc_url($url) . '" target="_blank" rel="noopener">▶ 查看嵌入内容</a></p>';
			}
			return '';
		}, $html);
		/* 音频：保留为可点击音频链接 */
		$html = preg_replace_callback('#<figure\b[^>]*\bwp-block-audio\b[^>]*>(.*?)</figure>#is', function ($m) {
			if (preg_match('#<audio\b[^>]*>.*?<source[^>]*src=["\']([^"\']+)["\']#is', $m[1], $u) || preg_match('#<audio\b[^>]*src=["\']([^"\']+)["\']#is', $m[1], $u)) {
				$url = html_entity_decode($u[1], ENT_QUOTES, 'UTF-8');
				return '<p><a href="' . esc_url($url) . '" target="_blank" rel="noopener">🎵 播放音频</a></p>';
			}
			return $m[0];
		}, $html);
		/* 空 spacer / group 容器标签清掉，内部文本保留 */
		$html = preg_replace('#<div\b[^>]*\bwp-block-spacer\b[^>]*>.*?</div>#is', '', $html);
		return $html;
	}

	private static function table_to_text($inner) {
		$inner = preg_replace('#<thead\b[^>]*>(.*?)</thead>#is', '$1', $inner);
		$inner = preg_replace('#<tbody\b[^>]*>(.*?)</tbody>#is', '$1', $inner);
		if (!preg_match_all('#<tr\b[^>]*>(.*?)</tr>#is', $inner, $rows)) return '';
		$out = '';
		foreach ($rows[1] as $row) {
			$cells = array();
			if (preg_match_all('#<t[dh]\b[^>]*>(.*?)</t[dh]>#is', $row, $cs)) {
				foreach ($cs[1] as $c) {
					$cells[] = trim(html_entity_decode(function_exists('wp_strip_all_tags') ? wp_strip_all_tags($c) : strip_tags($c), ENT_QUOTES, 'UTF-8'));
				}
			}
			if ($cells) $out .= '<p>' . (function_exists('esc_html') ? esc_html(implode(' ｜ ', $cells)) : htmlspecialchars(implode(' ｜ ', $cells), ENT_QUOTES, 'UTF-8')) . '</p>';
		}
		return $out;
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
