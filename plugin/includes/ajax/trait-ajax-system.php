<?php
/**
 * MCP_Ajax_System —— System 域接口（站点配置 / nonce / 热搜 / 开屏广告 / 图片代理）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第一批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_System;` 引入：
 * trait 里的 self:: / __CLASS__ 解析到 MCP_Ajax，静态属性与共享辅助方法仍留在主类。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_System {

	public static function get_circles() {
		self::$t0 = microtime(true);
		$o = mcp_get_opt();

		/* 配置缓存：对所有用户生效（板块/标签/公告/频道都是站点级配置，与登录态无关）。
		   原先只缓存游客，导致登录用户每次都要重查全部分类+版块+商城分类，
		   实测线上要 5 秒 —— 移动端等不到就报「网络异常」。
		   个性化字段（isLogin / cartNonce / postUrl）在命中缓存后单独补上。 */
		/* v3：品牌色改由 app_brand_color 下发、shopModules 缺键补齐、messageTabs 动态生成——升 key 让升级后立即取新 payload，不命中旧 v2 缓存 */
		$ck = 'mcp_circles_cfg_v3';
		if (!empty($o['cache_on'])) {
			$hit = get_transient($ck);
			/* 旧缓存可能仍是收口前的结构（带 gap/lazy/profileTpl、mods 含 7 个键）：
			   缓存键升到 v2，升级后不再命中旧结构。结构校验只检查当前确实下发的字段。 */
			if (is_array($hit) && isset($hit['theme'], $hit['theme']['fontScale'], $hit['mods'], $hit['org'], $hit['account'], $hit['per_page'], $hit['channels'], $hit['homeTabsOn'], $hit['shopSorts'], $hit['profileEntries'], $hit['profileEntryOrder'], $hit['profileEntryLabels'], $hit['readerBlocks'], $hit['publishDefaultType'], $hit['publishDefaultCat'], $hit['homeColumns'], $hit['homeStyle'], $hit['coverRatio'], $hit['bottomBadgeOn'], $hit['shopCardFields'], $hit['shopModules'], $hit['shopModulesRaw'], $hit['shopDetailBlocks'], $hit['shopColumns'], $hit['shopCardRatio'], $hit['publishFields'], $hit['messageTabs'], $hit['searchFilters'], $hit['searchFilterOrder'], $hit['searchDefaultFilter'], $hit['bannerAutoplay'], $hit['bannerDots'], $hit['bannerRatio'], $hit['forumBlocks'], $hit['forumStyle'], $hit['noteCardFields'], $hit['readerActions'], $hit['postRewards'], $hit['commentImages'], $hit['profileTabs'], $hit['profileTabOrder'], $hit['profileDefaultTab'], $hit['commentDefaultSort'], $hit['authorBlocks'], $hit['searchHistory'], $hit['searchHot'], $hit['emptyTextHome'], $hit['medalsEnabled'], $hit['emptyTextMsg'], $hit['textSearchPlaceholder'], $hit['textCommentPlaceholder'], $hit['profileHeaderBlocks'], $hit['lostPassUrl'], $hit['oauth'], $hit['bottomTabs'], $hit['bottomTabText'], $hit['homeForumEntry'], $hit['homeModules'])) {
				self::$cache_hit = true;
				// 覆盖实时字段，保证登录态与 nonce 正确
				$hit['isLogin']   = is_user_logged_in();
				$hit['cartNonce'] = is_user_logged_in() ? wp_create_nonce('cart_add') : '';
				$hit['postUrl']   = (is_user_logged_in() && self::can_contribute()) ? $hit['postUrl'] : '';
				self::ok($hit);
				return;
			}
			if (is_array($hit)) delete_transient($ck);
			$GLOBALS['__mcp_circles_need_cache'] = true;
		} else {
			$GLOBALS['__mcp_circles_need_cache'] = false;
		}

		/* 板块：自动从子比真实分类/论坛版块生成（无需手工配置，装上即有内容）
		   后台 boards 配置用于「改名 / 换图标 / 排序 / 隐藏 / 外链」，按 src+tid 覆盖同名项。 */
		$boards = array();
		$overrides = array();
		foreach ((array)$o['boards'] as $b) {
			if (empty($b['on'])) continue;
			$key = $b['src'] . '_' . intval($b['tid'] ?? 0);
			$overrides[$key] = $b;
		}

		// ① 文章分类 → 板块（tax = 分类 term_id）
		if (taxonomy_exists('category')) {
			$terms = get_terms(array('taxonomy' => 'category', 'hide_empty' => false, 'number' => 30));
			if (!is_wp_error($terms)) {
				foreach ($terms as $t) {
					$key = 'cat_' . intval($t->term_id);
					$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
					$url = get_term_link($t);
					if (is_wp_error($url) || !$url) continue;
					$boards[] = array(
						'id'    => 'cat_' . intval($t->term_id),
						'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $t->name,
						'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'grid',
						'url'   => $url,
						'src'   => 'cat',
						'tax'   => intval($t->term_id),
						'cat_id'=> intval($t->term_id),
						'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
						'count' => intval($t->count),
					);
					unset($overrides[$key]);
				}
			}
		}

		/* ①-B 从 forum_post 的 plate_id 反查版块（更可靠）。
		   【为什么需要】原来只查 post_type=plate 的帖子，
		   一旦该类型未注册 / permalink 为空 / get_posts 拿不到，
		   论坛版块就一个都不生成 —— App 论坛页的「版块」栏目就是空的。
		   这里直接从现有论坛帖的 plate_id 聚合，只要帖子里用过这个版块就能列出来。 */
		global $wpdb;
		$plateAgg = $wpdb->get_results(
			"SELECT pm.meta_value AS plate_id, COUNT(*) AS cnt
			   FROM {$wpdb->postmeta} pm
			   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
			  WHERE pm.meta_key = 'plate_id' AND p.post_type = 'forum_post' AND p.post_status = 'publish'
			  GROUP BY pm.meta_value
			  ORDER BY cnt DESC
			  LIMIT 60"
		);
		if ($plateAgg) {
			foreach ($plateAgg as $row) {
				$pid = intval($row->plate_id);
				if (!$pid) continue;
				$key = 'forum_' . $pid;
				$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
				$title = get_the_title($pid);
				if (!$title) $title = '版块 ' . $pid;
				$boards[] = array(
					'id'    => $key,
					'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $title,
					'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'chat',
					'url'   => get_permalink($pid) ?: '',
					'src'   => 'forum',
					'tax'   => $pid,
					'cat_id'=> 0,
					'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
					'count' => intval($row->cnt),
				);
				unset($overrides[$key]);
			}
		}

		// ② 子比论坛版块 → 板块（post_type=plate，tax = plate_id meta）
		if (post_type_exists('plate')) {
			$plates = get_posts(array('post_type' => 'plate', 'posts_per_page' => 20, 'post_status' => 'publish', 'orderby' => 'menu_order'));
			foreach ($plates as $pl) {
				$key = 'forum_' . intval($pl->ID);
				$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
				$url = get_permalink($pl) ?: '';
				if (!$url) continue;
				$boards[] = array(
					'id'    => 'forum_' . intval($pl->ID),
					'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $pl->post_title,
					'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'chat',
					'url'   => $url,
					'src'   => 'forum',
					'tax'   => intval($pl->ID),
					'cat_id'=> 0,
					'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
					/* 原来写死 0 → 排序永远垫底 → 被总数上限截断，App 里看不到任何论坛版块。
					   现在取该版块下 forum_post 的真实数量。 */
					'count' => (int)($pl->count ?? 0),
				);
				unset($overrides[$key]);
			}
		}

		// ③ 商城分类 → 板块（tax = shop_cat term_id）
		if (taxonomy_exists('shop_cat')) {
			$sterms = get_terms(array('taxonomy' => 'shop_cat', 'hide_empty' => false, 'number' => 20));
			if (!is_wp_error($sterms)) {
				foreach ($sterms as $t) {
					$key = 'shop_' . intval($t->term_id);
					$ov  = isset($overrides[$key]) ? $overrides[$key] : null;
					$url = get_term_link($t);
					if (is_wp_error($url) || !$url) continue;
					$boards[] = array(
						'id'    => 'shop_' . intval($t->term_id),
						'name'  => $ov && !empty($ov['name']) ? $ov['name'] : $t->name,
						'icon'  => $ov && !empty($ov['icon']) ? $ov['icon'] : 'shop',
						'url'   => $url,
						'src'   => 'shop',
						'tax'   => intval($t->term_id),
						'cat_id'=> 0,
						'sort'  => $ov ? intval($ov['sort'] ?? 0) : 0,
						'count' => intval($t->count),
					);
					unset($overrides[$key]);
				}
			}
		}

		// ④ 后台额外配置的页面/外链板块
		foreach ($overrides as $key => $b) {
			$url = '';
			if ($b['src'] === 'page' && !empty($b['tid']))      $url = get_permalink($b['tid']) ?: '';
			elseif ($b['src'] === 'forum' && !empty($b['tid'])) $url = get_permalink($b['tid']) ?: '';
			elseif ($b['src'] === 'url')                        $url = $b['url'];
			elseif (in_array($b['src'], array('cat', 'shop'), true) && !empty($b['tid'])) {
				$t = get_term($b['tid']);
				if (!is_wp_error($t) && $t) $url = get_term_link($t);
			}
			if (!$url) continue;
			$boards[] = array(
				'id'    => $key,
				'name'  => $b['name'],
				'icon'  => $b['icon'],
				'url'   => $url,
				'src'   => $b['src'],
				'tax'   => intval($b['tid'] ?? 0),
				'cat_id'=> ($b['src'] === 'cat' && !empty($b['tid'])) ? intval($b['tid']) : 0,
				'sort'  => intval($b['sort'] ?? 0),
				'count' => 0,
			);
		}

		// 排序：后台指定的排前面，其余按文章数降序
		usort($boards, function ($a, $b) {
			if ($a['sort'] !== $b['sort']) return $a['sort'] - $b['sort'];
			return $b['count'] - $a['count'];
		});
		/* 【重要】按类型分别限额，不能一刀切总数。
		   旧实现：合并后取前 24 个 —— 文章分类通常几十个且都有内容，
		   直接把名额占满，论坛版块（count 常为 0）永远挤不进来，
		   App 里就表现为「后台设了一堆版块，App 一个都没有」。 */
		$bySrc = array('forum' => array(), 'cat' => array(), 'shop' => array());
		foreach ($boards as $b) {
			$src = isset($b['src']) ? $b['src'] : 'cat';
			if (!isset($bySrc[$src])) $bySrc[$src] = array();
			/* 同类内部：有内容的排前面 */
			if (intval($b['count'] ?? 0) > 0) {
				array_unshift($bySrc[$src], $b);
			} else {
				$bySrc[$src][] = $b;
			}
		}
		/* 去重：同一个版块可能同时被「plate_id 聚合」和「post_type=plate」两次加入 */
		$seenId = array();
		$dedup = array();
		foreach ($boards as $b) {
			$bid = isset($b['id']) ? (string)$b['id'] : '';
			if ($bid !== '' && isset($seenId[$bid])) continue;
			if ($bid !== '') $seenId[$bid] = 1;
			$dedup[] = $b;
		}
		$boards = $dedup;

		$boards2 = array();
		foreach (array('forum', 'cat', 'shop') as $src) {
			if (empty($bySrc[$src])) continue;
			/* 每类最多 30 个，够用又不会把页面撑爆 */
			$boards2 = array_merge($boards2, array_slice($bySrc[$src], 0, 30));
		}
		$boards = $boards2;

		// 公告（后台开关 + 内容）
		$notice = null;
		if (!empty($o['notice_on']) && !empty($o['notice_content'])) {
			$notice = array('text' => wp_strip_all_tags($o['notice_content']), 'url' => $o['notice_url'] ?: '');
		}

		// 首页顶部标签：优先「首页频道（DIY）」repeater；留空则走旧的 5 开关（向后兼容）
		$homeTabs = array();
		$diyTabs  = isset($o['home_channels']) && is_array($o['home_channels']) ? $o['home_channels'] : array();
		if ($diyTabs) {
			$rows = array();
			foreach ($diyTabs as $row) {
				if (!is_array($row) || empty($row['on'])) continue;
				$row['sort'] = intval($row['sort'] ?? 0);
				$rows[] = $row;
			}
			usort($rows, function ($a, $b) { return $a['sort'] - $b['sort']; });
			$i = 0;
			foreach ($rows as $row) {
				$name = trim((string)($row['name'] ?? ''));
				if ($name === '') continue;
				$type = (string)($row['type'] ?? 'post');
				$tax  = '';
				if ($type === 'cat') {
					$type = 'post';
					$tax  = preg_replace('/[^0-9]/', '', (string)($row['cat_id'] ?? ''));
					if ($tax === '') continue;
				} elseif ($type === 'follow') {
					$tax  = 'follow';
					$type = 'post';
				}
				$i++;
				$homeTabs[] = array(
					'id'   => 'c_' . $i,
					'name' => $name,
					'type' => $type,
					'tax'  => $tax,
				);
			}
		}
		if (!$homeTabs) {
			foreach (array('all' => '全部', 'post' => '文章', 'pay' => '付费', 'shop' => '商城', 'forum' => '论坛') as $k => $l) {
				if (!empty($o['home_page_tabs'][$k])) {
					$homeTabs[] = array('id' => $k, 'name' => $l, 'type' => $k, 'tax' => '');
				}
			}
		}

		// 底部 Tab + 自定义 Tab（含排序）
		$tabs = array();
		$defTabs = (array)$o['tabs'];
		usort($defTabs, function ($a, $b) { return intval($a['sort'] ?? 0) - intval($b['sort'] ?? 0); });
		foreach ($defTabs as $t) if ($t['on']) $tabs[] = array('id' => $t['id'], 'name' => $t['name'], 'icon' => $t['icon']);
		$cTabs = (array)$o['custom_tabs'];
		usort($cTabs, function ($a, $b) { return intval($a['sort'] ?? 0) - intval($b['sort'] ?? 0); });
		foreach ($cTabs as $t) {
			if (empty($t['on'])) continue;
			$url = $t['url'] ?: (!empty($t['page_id']) ? (get_permalink($t['page_id']) ?: '') : '');
			if (!$url) continue;
			$tabs[] = array('id' => 'c' . substr(md5($url), 0, 8), 'name' => $t['name'], 'icon' => $t['icon'], 'url' => $url);
		}
		$tabs = array_slice($tabs, 0, intval($o['max_tabs']));

		// 发布权限（子比原生判断：有权限才返回 URL，无权限 postUrl 为空 → 前端隐藏加号）
		$postUrl = '';
		if (is_user_logged_in()) {
			$postUrl = $o['post_contribute'] ?: (function_exists('zib_get_new_post_url') ? zib_get_new_post_url() : '');
			if (!self::can_contribute()) $postUrl = ''; // 无投稿权限 → 前端隐藏加号
		}

		// ---- App 协议扩展：轮播 + 圈子网格（面板继续读 boards/tabs/notice 等原键，互不影响）----
		/* 三类板块互不混淆：主页=文章分类(cat)、论坛=版块(forum)、商城=商品分类(shop)。
		   id 用稳定值（cat_<term_id> / forum_<ID> / shop_<term_id>），不再用会错位的序号。 */
		$palette = array('#4aa3f0', '#9b6ef3', '#ff8a3d', '#3ecf6f', '#ff5722', '#fb2c53');
		$circles = array();
		$groups  = array('post' => array(), 'forum' => array(), 'shop' => array());
		$bi = 0;
		foreach ($boards as $b) {
			$kind = 'post';
			if (($b['src'] ?? '') === 'forum') $kind = 'forum';
			elseif (($b['src'] ?? '') === 'shop') $kind = 'shop';
			$stableId = isset($b['id']) ? $b['id'] : ('cat_' . intval($b['cat_id'] ?? 0));
			$one = array(
				'id'     => $stableId,
				'name'   => $b['name'],
				'desc'   => '',
				'icon'   => $b['icon'],
				'color'  => isset($b['color']) ? $b['color'] : $palette[$bi % count($palette)],
				'url'    => $b['url'],
				'src'    => $b['src'] ?? 'cat',
				'tax'    => intval($b['tax'] ?? $b['cat_id'] ?? 0),
				'cat_id' => isset($b['cat_id']) ? intval($b['cat_id']) : 0,
				'kind'   => $kind,
				/* 版块统计：热度 / 话题数 / 参与头像 / 子分类。
				   每项都是一次 WP_Query，板块多了（现在最多 90 个）会明显拖慢接口，
				   所以只给前 15 个板块算，其余给空值（前端本来就会优雅降级）。 */
				'heat'    => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'heat') : 0,
				'topics'  => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'topics') : 0,
				'avatars' => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'avatars') : array(),
				'subs'    => $bi < 15 ? self::board_stat($kind, intval($b['tax'] ?? $b['cat_id'] ?? 0), $b['src'] ?? 'cat', 'subs') : array(),
			);
			$circles[] = $one;
			$groups[$kind][] = $one;
			$bi++;
		}
		/* 首页轮播：只在后台配了图才下发。
		   【旧实现的问题】无论有没有配图都塞一条 img='' 的公告进去，
		   前端遇到空 img 就渲染一个渐变色块 —— 用户看到的是「轮播图加载不出来」。
		   现在：没配图 → banner 为空 → 前端不渲染轮播区。 */
		$banner = array();
		if (!empty($o['home_banner_on']) && !empty($o['home_slides']) && is_array($o['home_slides'])) {
			foreach ($o['home_slides'] as $sl) {
				if (!is_array($sl)) continue;
				$img = isset($sl['img']) ? $sl['img'] : '';
				if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
				if (!$img) continue;   /* 没图的行不下发 */
				$banner[] = array(
					'img'  => self::bust_img((string)$img, $sl),
					'text' => (string)($sl['text'] ?? ''),
					'url'  => (string)($sl['url'] ?? ''),
				);
			}
		}

		/* 设置配置与 H5 首屏（window.MCM_BOOT_CFG）同源，原生 App 直接读接口即可拿到。 */
		$cfg = self::boot_config($o);
		$payload = array(
			'tabs'        => $tabs,
			'boards'      => $boards,
			'notice'      => $notice,
			'banner'      => $banner,
			'circles'     => $circles,          // 合并列表（向后兼容）
			'channels'    => $cfg['channels'],  // DIY 频道：前端据此渲染底部 Tab 与页面
			'shopSlides'  => $cfg['shopSlides'],
			'shopNav'     => $cfg['shopNav'],
			'shopBannerOn'=> (bool)($o['shop_banner_on'] ?? 1),
			'circleGroups'=> $groups,           // 分组：post / forum / shop 互不混淆
			'homeTabs'    => $homeTabs,
			'homeTabsOn'  => $cfg['homeTabsOn'],
			'homeColumns' => ((int)($o['home_columns'] ?? 2) === 1) ? 1 : 2,
			'homeStyle' => in_array(($o['home_style'] ?? 'waterfall'), array('waterfall', 'moment'), true) ? $o['home_style'] : 'waterfall',
			'coverRatio'  => in_array(($o['cover_ratio'] ?? 'auto'), array('auto','1x1','4x3','16x9'), true) ? $o['cover_ratio'] : 'auto',
			'bottomBadgeOn' => (!isset($o['bottom_badge_on'])) ? true : !empty($o['bottom_badge_on']),
			'homeForumEntry' => (!isset($o['home_forum_entry']) || !empty($o['home_forum_entry'])),   // 首页顶部「论坛」入口开关（底栏启用论坛 Tab 时前端自动隐藏）
			/* 商城排序栏 DIY：只下发开启的排序 key（综合对应空串） */
			'shopSorts'   => (function () use ($o) {
				$map = array('all' => '', 'date' => 'date', 'views' => 'views', 'sales_volume' => 'sales_volume', 'favorite_count' => 'favorite_count', 'score' => 'score');
				$out = array();
				$cfg = isset($o['shop_sorts']) && is_array($o['shop_sorts']) ? $o['shop_sorts'] : array();
				foreach ($map as $k => $v) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $v;
				}
				return $out;
			})(),
			/* 「我的」页入口 DIY：只下发开启的入口 key */
			'profileEntries' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_entries']) && is_array($o['profile_entries']) ? $o['profile_entries'] : array();
				foreach (array('wallet','orders','cart','address','drafts','rewards','checkin','settings') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['profile_entry_order'] ?? null, array('wallet','orders','cart','address','drafts','rewards','checkin','settings'), array('wallet','orders','cart','address','drafts','rewards','checkin','settings')) : array('wallet','orders','cart','address','drafts','rewards','checkin','settings');
				$out = array_values(array_intersect($mcp, $out));
				return $out;
			})(),
			/* 「我的」页入口 DIY：顺序 / 每行个数 / 是否显示文字 */
			'profileEntryOrder' => (function () use ($o) {
				$allow = array('wallet','orders','cart','address','drafts','rewards','checkin','settings');
				$order = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['profile_entry_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out;
			})(),
			'profileEntryLabels' => !isset($o['profile_entry_labels']) || !empty($o['profile_entry_labels']),
			/* 发布页默认类型 DIY */
			'publishDefaultType' => (string)($o['publish_default_type'] ?? ''),
			'publishDefaultCat'  => (string)($o['publish_default_cat'] ?? ''),
			/* 帖子详情页区块顺序 DIY（sortable 保存顺序；旧版 fieldset 键值对兼容） */
			'readerBlocks' => (function () use ($o) {
				$allow = array('author','meta','tags','related','comments');
				$def   = array('author','meta','tags','comments');
				$cfg   = isset($o['reader_blocks']) && is_array($o['reader_blocks']) ? $o['reader_blocks'] : array();
				if (!$cfg) return $def;
				$out = array();
				foreach ($cfg as $k => $v) {
					if (is_int($k)) { if (is_string($v) && in_array($v, $allow, true)) $out[] = $v; }
					elseif (!empty($v) && in_array($k, $allow, true)) $out[] = $k;
				}
				return array_values(array_unique($out));
			})(),
			'readerRelatedSource' => in_array(($o['reader_related_source'] ?? 'same'), array('same','latest','views'), true) ? ($o['reader_related_source'] ?? 'same') : 'same',
			/* 商城页模块顺序 DIY：搜索条 / 轮播图 / 金刚区 / 排序栏 */
			'shopModules' => (function () use ($o) {
				$allow = array('search', 'banner', 'nav', 'sort');
				/* 旧站点保存的 shop_modules 可能只有 search/banner（当时还没有 nav/sort 字段）：
				   缺键补默认开启（不覆盖显式 0），避免真机商城丢掉金刚区与排序/筛选行 */
				$order = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['shop_modules'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			/* 商城模块开关的「原始值」：保留后台实际保存的键值（只含 search/banner/nav/sort 且只含真实存在的键）。
			   shopModules 是补齐后的「启用列表」，丢掉了「键缺失」与「显式关闭」的区别；
			   H5 网页版商城页要按与原生 App 同一套 key 判断，就靠这个字段：
			   键缺失 = 从未表态 = 默认开启；值为 0/'0'/false = 显式关闭 = 不渲染。 */
			'shopModulesRaw' => function_exists('mcp_shop_modules_raw') ? mcp_shop_modules_raw($o['shop_modules'] ?? null) : array(),
			/* 商品卡片字段 DIY */
			'shopCardFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['shop_card_fields']) && is_array($o['shop_card_fields']) ? $o['shop_card_fields'] : array();
				foreach (array('sales','category','badge') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 商城列表列数 DIY */
			'shopColumns' => ((int)($o['shop_columns'] ?? 2) === 1) ? 1 : 2,
			'shopCardRatio' => in_array(($o['shop_card_ratio'] ?? 'auto'), array('auto','1x1','4x3','16x9'), true) ? $o['shop_card_ratio'] : 'auto',
			/* 商品详情页区块 DIY */
			'shopDetailBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['shop_detail_blocks']) && is_array($o['shop_detail_blocks']) ? $o['shop_detail_blocks'] : array();
				foreach (array('gallery','origin','sales','stock','specs','content','buybar') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 发布页字段 DIY */
			'publishFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['publish_fields']) && is_array($o['publish_fields']) ? $o['publish_fields'] : array();
				foreach (array('topics','tags','bbs','vote','desc','hide','pay','shop') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 消息页分类入口 DIY：按后台「message_tabs」8 个新分类开关动态生成。
			   App 端目前只识别旧 5 个 key（news/posts/like/private/system），所以这里按旧分类口径
			   把 8 个开关分组映射回旧 key，保持 App 兼容；待 App 支持 8 类后再改为直接下发新 key。 */
			'messageTabs' => (function () use ($o) {
				$cfg = isset($o['message_tabs']) && is_array($o['message_tabs']) ? $o['message_tabs'] : array();
				$on = function ($k) use ($cfg) { return !array_key_exists($k, $cfg) || !empty($cfg[$k]); };
				$out = array('news');
				if ($on('comment') || $on('favorite')) $out[] = 'posts';
				if ($on('praise') || $on('follow')) $out[] = 'like';
				if ($on('private')) $out[] = 'private';
				if ($on('order') || $on('finance') || $on('notice')) $out[] = 'system';
				return $out;
			})(),
			/* 搜索页筛选 DIY */
			'searchFilters' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['search_filters']) && is_array($o['search_filters']) ? $o['search_filters'] : array();
				foreach (array('all','article','video','goods') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['search_filter_order'] ?? null, array('all','article','video','goods'), array('all','article','video','goods')) : array('all','article','video','goods');
				$out = array_values(array_intersect($mcp, $out));
				// 旧站点未保存 video 筛选：默认补上（不隐藏）
				if ((!array_key_exists('video', $cfg) || !empty($cfg['video'])) && !in_array('video', $out, true)) $out[] = 'video';
				return $out;
			})(),
			'searchDefaultFilter' => in_array(($o['search_default_filter'] ?? 'all'), array('all','article','video','goods'), true) ? $o['search_default_filter'] : 'all',
			/* 搜索筛选顺序 DIY */
			'searchFilterOrder' => (function () use ($o) {
				$allow = array('all', 'article', 'video', 'goods');
				$order = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['search_filter_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			/* 轮播行为 DIY */
			'bannerAutoplay' => (!isset($o['banner_options']) || !is_array($o['banner_options']) || !array_key_exists('autoplay', $o['banner_options'])) ? true : !empty($o['banner_options']['autoplay']),
			'bannerDots'     => (!isset($o['banner_options']) || !is_array($o['banner_options']) || !array_key_exists('dots', $o['banner_options'])) ? true : !empty($o['banner_options']['dots']),
			'bannerRatio'    => in_array((string)($o['banner_options']['ratio'] ?? '2.2'), array('2.2','16:9','4:3','3:1'), true) ? (string)$o['banner_options']['ratio'] : '2.2',
			'forumStyle' => in_array(($o['forum_style'] ?? 'card'), array('card', 'moment', 'feed'), true) ? $o['forum_style'] : 'card',
			/* 论坛页区块 DIY */
			'forumBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['forum_blocks']) && is_array($o['forum_blocks']) ? $o['forum_blocks'] : array();
				foreach (array('tabs','plates','posts') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 笔记卡片字段 DIY */
			'noteCardFields' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['note_card_fields']) && is_array($o['note_card_fields']) ? $o['note_card_fields'] : array();
				foreach (array('author','lv','likes','badges') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 帖子详情底部操作栏 DIY */
			'postRewards' => (function_exists('_pz') && _pz('post_rewards_s')) ? 1 : 0,
			'commentImages' => (function_exists('_pz') && _pz('comment_img') && _pz('comment_upload_img')) ? 1 : 0,
			'readerActions' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['reader_actions']) && is_array($o['reader_actions']) ? $o['reader_actions'] : array();
				foreach (array('like','fav','comment','say') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			/* 「我的」页内容 Tab DIY */
			'profileTabs' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_tabs']) && is_array($o['profile_tabs']) ? $o['profile_tabs'] : array();
				foreach (array('works','private','fav','liked') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				$mcp = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['profile_tab_order'] ?? null, array('works','private','fav','liked'), array('works','private','fav','liked')) : array('works','private','fav','liked');
				$out = array_values(array_intersect($mcp, $out));
				return $out;
			})(),
			'profileDefaultTab' => in_array(($o['profile_default_tab'] ?? 'works'), array('works','private','fav','liked'), true) ? $o['profile_default_tab'] : 'works',
			/* 个人主页内容 Tab 顺序 DIY */
			'profileTabOrder' => (function () use ($o) {
				$allow = array('works', 'private', 'fav', 'liked');
				$order = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['profile_tab_order'] ?? null, $allow, $allow) : $allow;
				$out = array();
				foreach ($order as $k) { if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k; }
				return $out ? $out : $allow;
			})(),
			'commentDefaultSort' => (($o['comment_default_sort'] ?? 'new') === 'hot') ? 'hot' : 'new',
			/* 作者主页区块顺序 DIY（sortable 保存顺序；旧版 fieldset 键值对兼容） */
			'authorBlocks' => (function () use ($o) {
				$allow = array('banner','bio','stats','follow','works');
				if (function_exists('mcp_sortable_enabled_fill')) {
					return array_values(array_unique(mcp_sortable_enabled_fill($o['author_blocks'] ?? null, $allow, $allow)));
				}
				$cfg   = isset($o['author_blocks']) && is_array($o['author_blocks']) ? $o['author_blocks'] : array();
				if (!$cfg) return $allow;
				$out = array();
				foreach ($cfg as $k => $v) {
					if (is_int($k)) { if (is_string($v) && in_array($v, $allow, true)) $out[] = $v; }
					elseif (!empty($v) && in_array($k, $allow, true)) $out[] = $k;
				}
				return array_values(array_unique($out));
			})(),
			'authorWorksSource' => in_array(($o['author_works_type'] ?? 'all'), array('all','post','forum','shop'), true) ? ($o['author_works_type'] ?? 'all') : 'all',
			'authorWorksSort'   => in_array(($o['author_works_sort'] ?? 'latest'), array('latest','views','comment'), true) ? ($o['author_works_sort'] ?? 'latest') : 'latest',
			/* 搜索页落地内容 DIY */
			'searchHistory' => (!isset($o['search_sections']) || !is_array($o['search_sections']) || !array_key_exists('history', $o['search_sections'])) ? true : !empty($o['search_sections']['history']),
			'searchHot'     => (!isset($o['search_sections']) || !is_array($o['search_sections']) || !array_key_exists('hot', $o['search_sections'])) ? true : !empty($o['search_sections']['hot']),
			/* 主题是否启用勋章（关闭时 App 隐藏「我的勋章」入口，与主题一致） */
			'medalsEnabled' => (bool)self::theme_pz('user_medal_s', false),
			/* 空态文案 DIY */
			'emptyTextHome' => (string)($o['empty_text_home'] ?? ''),
			'emptyTextMsg'  => (string)($o['empty_text_msg'] ?? ''),
			'textSearchPlaceholder'  => (string)($o['text_search_placeholder'] ?? ''),
			'textCommentPlaceholder' => (string)($o['text_comment_placeholder'] ?? ''),
			/* 「我的」页头部区块 DIY */
			'profileHeaderBlocks' => (function () use ($o) {
				$out = array();
				$cfg = isset($o['profile_header_blocks']) && is_array($o['profile_header_blocks']) ? $o['profile_header_blocks'] : array();
				foreach (array('bio','stats','buttons') as $k) {
					if (!array_key_exists($k, $cfg) || !empty($cfg[$k])) $out[] = $k;
				}
				return $out;
			})(),
			'pullRefresh' => $cfg['pullRefresh'],
			/* ---- 以下为下发给原生 App 的插件设置（公开配置，无 nonce / 管理员数据）---- */
			'per_page'    => $cfg['per_page'],
			'theme'       => $cfg['theme'],
			/* 原生只读 mods.drafts（「我的」页草稿入口）；其余 mod 已随 H5 旧功能收口 */
			'mods'        => array(
				'drafts'     => self::mod_state($o, 'mod_drafts'),
				'attachment' => self::mod_state($o, 'mod_attachment'),
				'score'      => self::mod_state($o, 'mod_score'),
				'report'     => self::mod_state($o, 'mod_report'),
				'toc'        => self::mod_state($o, 'mod_toc'),
				'blacklist'  => self::mod_state($o, 'mod_blacklist'),
				'poster'     => self::mod_state($o, 'mod_poster'),
			),
			'org'         => $cfg['org'],
			'postUrl'     => $postUrl,
			'cartNonce'   => is_user_logged_in() ? wp_create_nonce('cart_add') : '', // 子比原生 cart_add nonce
			'msgUrl'      => function_exists('zibmsg_get_conter_url') ? zibmsg_get_conter_url('') : ($o['msg_page_id'] ? (get_permalink($o['msg_page_id']) ?: '') : ''),
			'isLogin'     => is_user_logged_in(),
			'loginUrl'    => wp_login_url(mcp_current_url()),
			'regUrl'      => wp_registration_url(),
			'lostPassUrl' => wp_lostpassword_url(),
			/* 主题已启用的第三方登录（App 目前不支持 OAuth 登录：仅用于控制登录页是否显示对应入口） */
			'oauth'       => array(
				'weixin' => (bool)self::theme_pz('oauth_weixin_s', false),
				'qq'     => (bool)self::theme_pz('oauth_qq_s', false),
				'weibo'  => (bool)self::theme_pz('oauth_weibo_s', false),
			),
			'account'     => self::account_capabilities(),
			'homeModules' => self::home_modules_payload($o),
			/* 底部导航 DIY：顺序 / 显示 / 自定义名称 */
			'bottomTabs'  => self::bottom_tabs_payload($o),
			'bottomTabText' => !isset($o['bottom_tab_text']) || !empty($o['bottom_tab_text']),
		);
		if (!empty($GLOBALS['__mcp_circles_need_cache'])) {
			set_transient($ck, $payload, 10 * MINUTE_IN_SECONDS);
			unset($GLOBALS['__mcp_circles_need_cache']);
		}
		self::ok($payload);
	}

	/* ================================================================ 写操作 nonce（静态入口自取） */
	public static function get_nonce() {
		$data = array(
			'nonce'     => wp_create_nonce('mcp_write'),
			'restNonce' => wp_create_nonce('wp_rest'),
		);
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}

	/**
	 * 热门搜索词：直接用主题维护的 search_keywords（站点每次搜索会自动累加），
	 * 不自己统计一套。
	 */
	public static function hot_search() {
		$words = array();
		if (function_exists('zib_get_search_keywords')) {
			foreach ((array)zib_get_search_keywords() as $k => $v) {
				$text = is_array($v) ? (string)($v['text'] ?? ($v['s'] ?? '')) : (string)$v;
				if ($text !== '') $words[] = $text;
				if (count($words) >= 12) break;
			}
		}
		self::ok(array('words' => $words));
	}

	/** App 开屏广告：游客可访问（启动页在登录前就要展示） */
	public static function splash_ad() {
		$o = mcp_get_opt();
		$on = !empty($o['splash_ad_on']);
		$img = isset($o['splash_ad_img']) ? $o['splash_ad_img'] : '';
		if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
		$secs = isset($o['splash_ad_secs']) ? intval($o['splash_ad_secs']) : 3;
		if ($secs < 0) $secs = 0;
		if ($secs > 15) $secs = 15;   /* 上限 15 秒，避免广告太霸道 */
		$data = array(
			'on'   => $on ? 1 : 0,
			'img'  => $on ? (string)$img : '',
			'url'  => $on ? (string)($o['splash_ad_url'] ?? '') : '',
			'text' => $on ? (string)($o['splash_ad_text'] ?? '') : '',
			'secs' => $on ? $secs : 0,     /* 展示秒数：0 = 不自动跳，只能手动跳过 */
		);
		/* 游客接口：走统一缓存头，避免每次冷启动都打一次 */
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}

	/**
	 * mobile_community_img（登录 + 游客）：同源图片代理
	 *
	 * 【为什么必须有这个接口】
	 *  1. 站点自带的 hlx_img_proxy 只注册了 wp_ajax_（没有 nopriv），匿名请求 WP 直接 400；
	 *  2. 葫芦侠 CDN 按 Referer 防盗链：带 Referer 一律 403（实测 no-referer=200 / referer=403）。
	 *     WebView 里的 <img> 必然带 Referer，所以「还原成 CDN 直连」也一定裂图。
	 *  服务端取图时【不发 Referer】，取到后同源输出 —— 两个问题一起解决。
	 *
	 * 入参 u：目标图片地址（rawurlencode 后传入）
	 * 失败一律返回 1×1 透明 PNG（前端不能出现红叉），失败结果不落缓存。
	 */
	public static function img() {
		$u = isset($_GET['u']) ? wp_unslash($_GET['u']) : '';
		$u = is_string($u) ? trim($u) : '';
		/* 兼容二次编码（前端若自己又 encode 了一次） */
		if (stripos($u, 'http') !== 0 && stripos($u, 'http%3A') === 0) $u = rawurldecode($u);

		/* SSRF 防线：不合法直接返回占位图，绝不发起请求 */
		$bad = MCP_Content::img_url_reject($u);
		if ($bad !== '') self::img_placeholder($bad, $u);

		$cache = self::img_cache_find($u);
		if ($cache !== '' && (time() - (int)filemtime($cache)) < self::IMG_TTL) {
			self::img_send_file($cache, 'HIT');
		}

		$r = self::img_fetch($u);
		if (!empty($r['ok'])) {
			$save = self::img_cache_path($u, $r['mime']);
			if ($save !== '') {
				$dir = dirname($save);
				if (!is_dir($dir) && function_exists('wp_mkdir_p')) @wp_mkdir_p($dir);
				@file_put_contents($save, $r['body']);
			}
			self::img_send_body($r['body'], $r['mime'], 'MISS');
		}

		/* 取新失败：旧缓存还在就先用（上游策略变化时不至于整片裂图） */
		if ($cache !== '' && is_file($cache)) self::img_send_file($cache, 'STALE');
		self::img_placeholder($r['why'], $u);
	}

	/**
	 * 版块统计：热度（浏览量合计）/ 话题数 / 参与用户头像 / 子分类。
	 * 查不到就返回 0 或空数组 —— 前端会优雅降级，不显示该行。
	 *
	 * @param string $kind post|forum|shop
	 * @param int    $tax  分类/版块 ID
	 * @param string $src  cat|forum|shop|plate
	 * @param string $what heat|topics|avatars|subs
	 */
	private static function board_stat($kind, $tax, $src, $what) {
		if (!$tax) return ($what === 'heat' || $what === 'topics') ? 0 : array();

		$args = array(
			'post_type' => ($kind === 'forum') ? 'forum_post' : (($kind === 'shop') ? 'shop_product' : 'post'),
			'post_status' => 'publish',
			'posts_per_page' => ($what === 'avatars') ? 6 : 30,
			'fields' => 'ids',
			'no_found_rows' => true,
			'ignore_sticky_posts' => true,
		);
		if ($kind === 'forum') {
			$args['meta_query'] = array(array('key' => 'plate_id', 'value' => $tax));
		} elseif ($kind === 'shop' && taxonomy_exists('shop_cat')) {
			$args['tax_query'] = array(array('taxonomy' => 'shop_cat', 'field' => 'term_id', 'terms' => $tax));
		} else {
			$args['cat'] = $tax;
		}

		$q = new WP_Query($args);
		$ids = (array)$q->posts;
		wp_reset_postdata();

		if ($what === 'heat') {
			$sum = 0;
			foreach ($ids as $pid) $sum += intval(get_post_meta($pid, 'views', true));
			return $sum;
		}
		if ($what === 'topics') {
			if (!taxonomy_exists('forum_topic')) return 0;
			$set = array();
			foreach ($ids as $pid) {
				$ts = get_the_terms($pid, 'forum_topic');
				if (is_array($ts)) foreach ($ts as $t) $set[$t->term_id] = 1;
			}
			return count($set);
		}
		if ($what === 'avatars') {
			$out = array(); $seen = array();
			foreach ($ids as $pid) {
				$aid = (int)get_post_field('post_author', $pid);
				if (!$aid || isset($seen[$aid])) continue;
				$seen[$aid] = 1;
				$u = mcp_avatar_url($aid, 64);
				if ($u) $out[] = $u;
				if (count($out) >= 4) break;
			}
			return $out;
		}
		if ($what === 'subs') {
			/* 子分类：论坛版块取 plate 的子级；其余类型暂不提供 */
			if ($kind !== 'forum' || !post_type_exists('plate')) return array();
			$children = get_posts(array(
				'post_type' => 'plate', 'post_parent' => $tax, 'posts_per_page' => 20,
				'post_status' => 'publish', 'orderby' => 'menu_order', 'order' => 'ASC',
			));
			$out = array();
			foreach ((array)$children as $c) {
				$out[] = array('id' => $c->ID, 'name' => $c->post_title, 'tax' => $c->ID);
			}
			return $out;
		}
		return 0;
	}

	/**
	 * 首屏/设置配置：H5（window.MCM_BOOT_CFG）与原生 get_circles 接口共用同一份实现。
	 * 只包含公开配置 —— 不含 nonce、不含管理员数据（get_circles 是 nopriv 接口）。
	 */
	public static function boot_config($o = null) {
		if (!is_array($o)) $o = mcp_get_opt();
		/* App 品牌色：默认用插件「App 品牌色」选项（默认 #FF2442，设计稿品牌红）；
		   「跟随子比主题主色」开启且主题色有效时才取 theme_skin_custom；不再默认回落子比粉色 #f04494 */
		$brandOpt = ltrim((string)($o['app_brand_color'] ?? ''), '#');
		$themeBrand = preg_match('/^[0-9a-fA-F]{6}$/', $brandOpt) ? '#' . strtoupper($brandOpt) : '#FF2442';
		if (!empty($o['app_follow_theme_brand']) && function_exists('_pz')) {
			$c = ltrim((string)_pz('theme_skin_custom'), '#');
			if (preg_match('/^[0-9a-fA-F]{6}$/', $c)) $themeBrand = '#' . strtoupper($c);
		}
		$themeRadius = function_exists('_pz') ? (int)_pz('theme_main_radius', 8) : 8;
		$appTokens   = function_exists('mcp_app_tokens') ? mcp_app_tokens($o) : array('fontScale' => 100, 'density' => 'normal', 'cardStyle' => 'border');
		return array(
			'channels' => self::channels_payload($o),
			'per_page' => intval($o['per_page'] ?? 10),
			'homeTabsOn'  => (bool)($o['home_tabs'] ?? 1),
			'pullRefresh' => (bool)($o['pull_refresh'] ?? 1),
			'shopNav'  => self::shop_nav_payload($o),
			'shopSlides' => ($o['shop_banner_on'] ?? 1) ? self::shop_slides_payload($o) : array(),
			/* 外观 / DIY：
			   配色、圆角、明暗全部取自子比主题（网站与 App 必须同一套视觉），
			   插件只补充子比没有的品牌名。density/layout/coverRatio 是 H5 CSS 维度，
			   已随 H5 旧后台字段一起收口，不再下发。 */
			'theme' => array(
				'brandName' => (string)($o['brand_name'] ?? '') ?: get_bloginfo('name'),
				'brand'     => $themeBrand,
				'radius'    => $themeRadius,
				/* 全局设计令牌 DIY（预设 / 单项设置 / JSON 导入统一由 mcp_app_tokens() 解析） */
				'fontScale' => $appTokens['fontScale'],
				'density'   => $appTokens['density'],
				'cardStyle' => $appTokens['cardStyle'],
			),
			/* 客户基础信息：关于页、版权、联系方式等，全部来自后台配置 */
			'org' => array(
				'name'       => (string)($o['org_name'] ?? '') ?: get_bloginfo('name'),
				'company'    => (string)($o['org_company'] ?? ''),
				'contact'    => (string)($o['org_contact'] ?? ''),
				'privacyUrl' => (string)($o['org_privacy_url'] ?? ''),
				'agreementUrl' => (string)($o['org_agreement_url'] ?? ''),
				'copyright'  => (string)($o['org_copyright'] ?? '') ?: ('© ' . date('Y') . ' ' . get_bloginfo('name')),
				'icp'        => (string)($o['org_icp'] ?? ''),
			),
			'isLogin'  => is_user_logged_in(),
			'account'  => self::account_capabilities(),
		);
	}

	/** DIY 频道：规范化 + 排序 + 补 key（未配置时给一套默认） */
	public static function channels_payload($o) {
		$defaults = array(
			array('on' => 1, 'name' => '首页', 'icon' => 'home', 'type' => 'feed',  'tax' => 0, 'sort' => 1),
			array('on' => 1, 'name' => '论坛', 'icon' => 'chat', 'type' => 'forum', 'tax' => 0, 'sort' => 2),
			array('on' => 1, 'name' => '商城', 'icon' => 'shop', 'type' => 'shop',  'tax' => 0, 'sort' => 3),
			array('on' => 1, 'name' => '我的', 'icon' => 'user', 'type' => 'me',    'tax' => 0, 'sort' => 4),
		);
		$rows = isset($o['channels']) && is_array($o['channels']) ? $o['channels'] : array();

		/* 清洗：CSF repeater 首次保存会把字段默认值写成多行「新频道」，
		   这类脏数据会让底部导航变成一排「新频道」。全部剔除。 */
		$JUNK = array('新频道', '频道', '', 'New', 'new');
		$clean = array();
		foreach ($rows as $r) {
			if (!is_array($r)) continue;
			if (isset($r['on']) && !$r['on']) continue;              // 关闭的跳过
			$name = isset($r['name']) ? trim((string)$r['name']) : '';
			if (in_array($name, $JUNK, true)) continue;              // 垃圾名剔除
			$type = isset($r['type']) ? (string)$r['type'] : '';
			if (!in_array($type, array('feed', 'forum', 'shop', 'cat', 'msg', 'me'), true)) continue;
			$clean[] = array(
				'name' => $name,
				'icon' => isset($r['icon']) && $r['icon'] !== '' ? (string)$r['icon'] : 'grid',
				'type' => $type,
				'tax'  => intval($r['tax'] ?? 0),
				'sort' => intval($r['sort'] ?? 0),
			);
		}

		/* 只有「一个有效频道都没有」才回退默认。
		   原先写的是 count($clean) < 2 —— 用户删到只剩 1 个频道时会被强制回退成 4 个，
		   在后台看起来就是「删不掉」。现在允许 1 个频道生效。 */
		if (count($clean) === 0) $clean = $defaults;

		/* key 一律按类型重新生成（忽略库里可能存坏的 ch1/ch2），
		   这样底部导航的 data-page 始终是 home/forum/shop/msg/me 这类语义值，
		   原有交互、深链、书签都不会失效。 */
		$base = array('feed' => 'home', 'forum' => 'forum', 'shop' => 'shop', 'msg' => 'msg', 'me' => 'me');
		$out = array(); $seen = array();
		foreach ($clean as $i => $r) {
			$baseKey = $r['type'] === 'cat' ? ('cat' . intval($r['tax'])) : (isset($base[$r['type']]) ? $base[$r['type']] : ('ch' . ($i + 1)));
			$key = $baseKey; $n = 1;
			while (isset($seen[$key])) { $n++; $key = $baseKey . $n; }
			$seen[$key] = 1;
			$out[] = array(
				'key'  => $key,
				'name' => $r['name'],
				'icon' => $r['icon'],
				'type' => $r['type'],
				'tax'  => $r['tax'],
				'sort' => $r['sort'],
			);
		}
		usort($out, function ($a, $b) { return $a['sort'] - $b['sort']; });

		/* 不再强制补「我的」入口。
		   【重要】旧实现在这里自动把「我的」加回来（sort=99），用户明明在后台删掉了，
		   App 里却还在 —— 这就是「删除不掉」的直接原因。
		   个人中心改由顶栏固定头像入口进入（见前端 mcmMeBtn），所以删掉底栏「我的」也不影响可用性。 */
		return $out;
	}

	/** 商城金刚区：后台配置优先，未配置给默认五项（每项带真实动作） */
	public static function shop_nav_payload($o) {
		$rows = isset($o['shop_nav']) && is_array($o['shop_nav']) ? $o['shop_nav'] : array();
		$list = array();
		foreach ($rows as $r) {
			if (!is_array($r)) continue;
			$name = trim((string)($r['name'] ?? ''));
			if ($name === '' || $name === '新入口') continue;
			$list[] = array(
				'icon'   => $r['icon'] ?? 'grid',
				'name'   => $name,
				'action' => $r['action'] ?? 'filter_all',
				'url'    => $r['url'] ?? '',
				'sort'   => intval($r['sort'] ?? 0),
			);
		}
		if (!$list) {
			$list = array(
				array('icon' => 'fire',  'name' => '热卖榜',   'action' => 'filter_hot', 'url' => '', 'sort' => 1),
				array('icon' => 'star',  'name' => '新品',     'action' => 'filter_new', 'url' => '', 'sort' => 2),
				array('icon' => 'shop',  'name' => '全部商品', 'action' => 'filter_all', 'url' => '', 'sort' => 3),
				array('icon' => 'inbox', 'name' => '我的订单', 'action' => 'go_orders',  'url' => '', 'sort' => 4),
				array('icon' => 'heart', 'name' => '我的收藏', 'action' => 'go_fav',     'url' => '', 'sort' => 5),
			);
		}
		usort($list, function ($a, $b) { return $a['sort'] - $b['sort']; });
		return $list;
	}

	public static function shop_slides_payload($o) {
		$out = array();
		// ① 插件独立配置优先
		if (!empty($o['shop_slides']) && is_array($o['shop_slides'])) {
			foreach ($o['shop_slides'] as $r) {
				$img = isset($r['img']) ? $r['img'] : '';
				if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
				if (!$img) continue;
				$out[] = array('img' => self::bust_img($img, $r), 'text' => $r['title'] ?? '', 'url' => $r['url'] ?? '');
			}
		}
		// ② 兜底：读子比幻灯片小工具（主题已有内容时自动跟随）
		if (!$out) {
			$widgets = get_option('widget_ui_slider', array());
			foreach ((array)$widgets as $inst) {
				if (!is_array($inst) || empty($inst['img_ids']) || !is_array($inst['img_ids'])) continue;
				foreach ($inst['img_ids'] as $sl) {
					if (!is_array($sl) || empty($sl['link'])) continue;
					$out[] = array(
						'img'  => self::bust_img($sl['link'], $sl),
						'text' => isset($sl['title']) ? $sl['title'] : '',
						'url'  => isset($sl['url']) ? $sl['url'] : '',
					);
				}
				if ($out) break;   // 用第一个有内容的幻灯片实例
			}
		}
		return $out;
	}

	/** 底部导航 DIY：顺序 + 显示 + 自定义名称（后台 sortable / fieldset 配置） */
	private static function bottom_tabs_payload(array $o) {
		$def   = array('home' => '首页', 'shop' => '商城', 'message' => '消息', 'me' => '我的', 'forum' => '论坛');
		$order = function_exists('mcp_sortable_enabled') ? mcp_sortable_enabled($o['bottom_tabs'] ?? null, array_keys($def), array('home', 'shop', 'message', 'me')) : array('home', 'shop', 'message', 'me');
		$labels = isset($o['bottom_tab_labels']) && is_array($o['bottom_tab_labels']) ? $o['bottom_tab_labels'] : array();
		$out   = array();
		foreach ($order as $k) {
			$k = (string)$k;
			if (!isset($def[$k])) continue;
			$label = isset($labels[$k]) && is_string($labels[$k]) ? trim($labels[$k]) : '';
			$out[] = array('key' => $k, 'label' => $label !== '' ? $label : $def[$k]);
		}
		if (count($out) < 2) {
			$out = array();
			foreach (array('home', 'shop', 'message', 'me') as $k) $out[] = array('key' => $k, 'label' => $def[$k]);
		}
		return $out;
	}

	/** 子比原生投稿权限判断：函数存在用原生，否则按 WP edit_posts 兜底 */
	private static function can_contribute() {
		if (function_exists('zib_bbs_current_user_can')) {
			return zib_bbs_current_user_can('posts_create'); // 子比原生 BBS 权限体系
		}
		return current_user_can('edit_posts');
	}

	/** 首页模块顺序 DIY：公告条 / 频道条 / 轮播图，按后台 sortable 顺序返回（未配置用默认顺序） */
	private static function home_modules_payload(array $o) {
		$allow = array('notice', 'channels', 'banner');
		$order = function_exists('mcp_sortable_enabled_fill') ? mcp_sortable_enabled_fill($o['home_modules'] ?? null, $allow, array('notice', 'channels', 'banner')) : $allow;
		$out = array();
		foreach ($order as $k) {
			if (in_array($k, $allow, true) && !in_array($k, $out, true)) $out[] = $k;
		}
		return $out ? $out : array('notice', 'channels', 'banner');
	}

	/**
	 * 给图片地址加版本参数，绕过浏览器/WebView 的长缓存。
	 *
	 * 【背景】WordPress uploads 目录的图片带 `Cache-Control: max-age=14400`（4 小时），
	 * 后台换掉轮播图后 App 仍显示旧图直到缓存过期 —— 表现为「后台换了不生效」。
	 * 这里按「图片地址 + 配置内容」算短哈希拼到 URL：
	 *   配置或图片变了 → 哈希变 → URL 变 → 缓存失效，立即拉新图
	 *   没变 → URL 不变 → 继续吃缓存，不浪费流量
	 */
	public static function bust_img($url, $ctx = null) {
		$url = (string)$url;
		if ($url === '' || strpos($url, 'data:') === 0) return $url;
		/* 只给本站 uploads 的图片加，避免破坏外链图床的签名 URL */
		if (strpos($url, 'uploads') === false) return $url;
		$seed = $url . '|' . (is_array($ctx) ? wp_json_encode($ctx) : (string)$ctx);
		return add_query_arg('mcpv', substr(md5($seed), 0, 8), $url);
	}

	/** 缓存根目录：wp-content/uploads/mcp-img/ */
	private static function img_cache_dir() {
		$up = function_exists('wp_upload_dir') ? wp_upload_dir() : array();
		$base = !empty($up['basedir']) ? (string)$up['basedir'] : '';
		if ($base === '') return '';
		return rtrim($base, '/') . '/mcp-img';
	}

	/** 找已存在的缓存文件（扩展名未知，逐个试） */
	private static function img_cache_find($u) {
		$dir = self::img_cache_dir();
		if ($dir === '') return '';
		$key = $dir . '/' . md5((string)$u);
		foreach (self::$img_exts as $ext) {
			if (is_file($key . '.' . $ext)) return $key . '.' . $ext;
		}
		return '';
	}

	/** 本次要写入的缓存路径 */
	private static function img_cache_path($u, $mime) {
		$dir = self::img_cache_dir();
		if ($dir === '') return '';
		$ext = isset(self::$img_exts[$mime]) ? self::$img_exts[$mime] : 'jpg';
		return $dir . '/' . md5((string)$u) . '.' . $ext;
	}

	/**
	 * 服务端取图。【关键：请求头里不放 Referer】
	 * @return array ok/body/mime/why
	 */
	public static function img_fetch($u) {
		$args = array(
			'timeout'     => 20,
			'redirection' => 3,
			'sslverify'   => false,
			/* 故意不设 Referer：葫芦侠 CDN 看到 Referer 就 403，这是本接口存在的全部理由 */
			'headers'     => array('Accept' => 'image/*,*/*;q=0.8'),
			'user-agent'  => 'Mozilla/5.0 (compatible; MCPanel/' . (defined('MCP_VER') ? MCP_VER : '0') . ')',
		);
		self::$img_last_args = $args;

		if (!function_exists('wp_remote_get')) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'no-http-api');
		}
		$resp = wp_remote_get($u, $args);
		if (function_exists('is_wp_error') && is_wp_error($resp)) {
			$msg = method_exists($resp, 'get_error_message') ? $resp->get_error_message() : 'wp-error';
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'wp-error: ' . $msg);
		}

		$code = (int)wp_remote_retrieve_response_code($resp);
		/* 先看声明体积，超限连 body 都不用处理 */
		$len = (int)wp_remote_retrieve_header($resp, 'content-length');
		$mime = self::img_mime_normalize((string)wp_remote_retrieve_header($resp, 'content-type'));
		$body = (string)wp_remote_retrieve_body($resp);

		if ($code !== 200) {
			/* 400/403 这类失败响应绝不落缓存（防盗链策略变化后还能自动重试） */
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'http-' . $code);
		}
		if ($len > self::IMG_MAX_BYTES || strlen($body) > self::IMG_MAX_BYTES) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'too-large');
		}
		if (!in_array($mime, self::$img_types, true)) {
			return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'content-type: ' . $mime);
		}
		if ($body === '') return array('ok' => false, 'body' => '', 'mime' => '', 'why' => 'empty-body');
		return array('ok' => true, 'body' => $body, 'mime' => $mime, 'why' => '');
	}

	/** content-type 归一：'image/jpeg; charset=x' → 'image/jpeg' */
	public static function img_mime_normalize($type) {
		$type = strtolower(trim((string)$type));
		if ($type === '') return '';
		$type = trim(explode(';', $type)[0]);
		return $type === 'image/jpg' ? 'image/jpeg' : $type;
	}

	/** 失败兜底：记日志 + 输出占位 PNG（不缓存） */
	private static function img_placeholder($why, $u) {
		@error_log('[mcp-img] ' . $why . ' ' . (string)$u);
		$png = self::img_placeholder_png();
		if (!headers_sent()) {
			header('Content-Type: image/png');
			header('Content-Length: ' . strlen($png));
			/* 失败结果不缓存：别把「暂时取不到」钉成长期状态 */
			header('Cache-Control: no-store, max-age=0');
			header('X-MCP-Img: FAIL');
			header('X-Content-Type-Options: nosniff');
		}
		echo $png;
		exit;
	}

	/** 1×1 透明 PNG（取图失败时返回，前端不会出现红叉） */
	public static function img_placeholder_png() {
		return base64_decode('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNkYPhfDwAChwGA60e6kgAAAABJRU5ErkJggg==');
	}

	/** 输出 body */
	private static function img_send_body($body, $mime, $hint) {
		if (!headers_sent()) {
			header('Content-Type: ' . $mime);
			header('Content-Length: ' . strlen($body));
			header('Cache-Control: public, max-age=2592000');
			header('X-MCP-Img: ' . $hint);
			header('X-Content-Type-Options: nosniff');
		}
		echo $body;
		exit;
	}

	/** 输出缓存文件 */
	private static function img_send_file($file, $hint) {
		if (!headers_sent()) {
			$ext  = strtolower((string)pathinfo($file, PATHINFO_EXTENSION));
			$map  = array_flip(self::$img_exts);
			$mime = isset($map[$ext]) ? $map[$ext] : 'image/jpeg';
			header('Content-Type: ' . $mime);
			header('Content-Length: ' . (string)filesize($file));
			header('Cache-Control: public, max-age=2592000');
			header('X-MCP-Img: ' . $hint);
			header('X-Content-Type-Options: nosniff');
		}
		readfile($file);
		exit;
	}

}
