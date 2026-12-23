<?php
/**
 * MCP_Ajax_Content —— Content 域接口（列表 / 详情 / 发布 / 草稿 / 评论 / 互动 / 投票 / 举报 /
 * 资源下载 / 付费与打赏信息 / 关注作者）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第七批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Content;` 引入：
 * 跨域共享 helper（ok / err / debug_info / card_item / card_video / post_cover_url / featured_image_missing /
 * product_config_images / get_resource / is_following / wear_medal_payload / user_level_max / theme_pz /
 * mod_state / require_feat / card_flag / card_images / card_video_url / video_episodes 等）留在主类；
 * Content 专用 helper（fav_count / human_size / params / resource_from_request / resource_payload /
 * save_resource / vote_result / zibll_toggle）随本 trait。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Content {

	private static function params($keys) {
		$out = array();
		foreach ($keys as $k => $def) {
			$v = isset($_REQUEST[$k]) ? wp_unslash($_REQUEST[$k]) : $def;
			$out[$k] = $v;
		}
		return $out;
	}

	/* ================================================================ 1/2. 资源列表 */
	public static function get_list() {
		// 搜索开关：仅在带关键词时校验
		if (!empty($_REQUEST['s'])) self::require_feat('feat_search', '搜索');
		self::$t0 = microtime(true);
		$o = mcp_get_opt();
		$p = self::params(array(
			'page'     => 1, 'per_page' => $o['per_page'], 'type' => 'all',
			'tax'      => 0, 'min_price' => '', 'max_price' => '', 'in_stock' => 0,
			's' => '', 'sort' => '', 'topic' => 0,
		));
		$page    = max(1, absint($p['page']));
		$perPage = min(40, max(4, absint($p['per_page']) ?: $o['per_page']));
		$type    = in_array($p['type'], array('all', 'post', 'pay', 'shop', 'forum', 'video'), true) ? $p['type'] : 'all';
		$rawTax  = trim((string)$p['tax']);
		$tax     = absint($p['tax']);
		$kw      = sanitize_text_field(wp_unslash($p['s']));
		/* 排序：兼容子比论坛栏目的 orderby（views / modified / last_reply / comment） */
		/* 子比商城的排序 key（zib_shop_get_orderby_lists）也要认，同时兼容论坛栏目的 key */
		$sortMap = array(
			'latest' => 'date', 'comment' => 'comment', 'views' => 'views',
			'modified' => 'modified', 'last_reply' => 'last_reply',
			'date' => 'date', 'favorite_count' => 'favorite_count',
			'score' => 'score', 'sales_volume' => 'sales_volume',
		);
		$sort = isset($sortMap[$p['sort']]) ? $p['sort'] : '';
		/* 子比论坛栏目筛选：essence(精华) / vote(投票) / question(问答) */
		$bbsFilter = isset($_REQUEST['filter']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['filter']))) : array();
		$bbsType   = isset($_REQUEST['bbs_type']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['bbs_type']))) : array();
		$minP    = $p['min_price'] !== '' && is_numeric($p['min_price']) ? (float)$p['min_price'] : null;
		$maxP    = $p['max_price'] !== '' && is_numeric($p['max_price']) ? (float)$p['max_price'] : null;
		$inStock = !empty($p['in_stock']);
		$topic   = absint($p['topic']);
		$mine    = isset($_REQUEST['mine']) ? sanitize_key($_REQUEST['mine']) : '';

		// ---- 缓存 key（仅公共列表启用；个性化参数不读也不写缓存）----
		/* 缓存对所有用户生效：列表基础数据与登录态无关（只有 unlocked/fav 是个性化的）。
		   原先排除登录用户，导致登录后每次首屏都要跑完整 WP_Query，线上 2.4 秒。
		   mine=private/fav/liked 依赖当前用户（作者/收藏/点赞），tax=follow 依赖当前用户关注名单，
		   这两类请求必须走实时查询，不能命中/写入公共缓存（否则会串用户数据）。 */
		$cacheable = $o['cache_on'] && !$inStock && $minP === null && $maxP === null && $kw === ''
			&& $mine === '' && $rawTax !== 'follow';
		$ck = 'mcp_list_' . md5('v3|' . $type . '|' . $rawTax . '|' . $page . '|' . $perPage . '|' . $sort
			. '|' . implode(',', $bbsFilter) . '|' . implode(',', $bbsType) . '|' . $topic . '|' . $mine);
		if ($cacheable && ($hit = get_transient($ck)) !== false) {
			self::$cache_hit = true;
			$rows = isset($hit['data']) ? $hit['data'] : array();
			/* 命中缓存后补个性化字段（付费解锁 / 是否已收藏），保证登录用户结果正确 */
			if (is_user_logged_in() && $rows) {
				$uid = get_current_user_id();
				$favIds = array_map('intval', (array)mcp_umeta_get($uid, 'favorite-posts', true));
				foreach ($rows as &$row) {
					$rid = intval($row['id'] ?? 0);
					if (!$rid) continue;
					$row['isFav'] = in_array($rid, $favIds, true) ? 1 : 0;
					if (!empty($row['pay']) && function_exists('zibpay_is_paid')) {
						$row['unlocked'] = zibpay_is_paid($rid, $uid) ? 1 : 0;
					}
				}
				unset($row);
			}
			self::ok($rows, isset($hit['has_more']) ? $hit['has_more'] : false, isset($hit['total']) ? $hit['total'] : 0);
			return;
		}

		// ---- 查询构造（子比数据结构，全部 WP_Query 原生）----
		$args = array(
			'post_type' => 'post', 'post_status' => 'publish',
			'posts_per_page' => $perPage, 'paged' => $page,
			/* no_found_rows=true 省掉一次全表 COUNT（首页/列表不需要精确总数，只看有没有下一页）
			   —— 这是 get_list 从 2.4s 降下来的关键之一 */
			'ignore_sticky_posts' => true, 'no_found_rows' => true,
		);
		if ($kw !== '') $args['s'] = $kw; // App 原生搜索
		// 我的页：按子比真实 user meta 过滤（收藏 favorite-posts / 点赞 like-posts）
		// 私密文章：WordPress 原生 post_status=private，仅作者本人可见
		if ($mine === 'private') {
			$uid = get_current_user_id();
			if (!$uid) self::err('请先登录', 401);
			$args['post_status'] = array('publish', 'private', 'pending');
			$args['author'] = $uid;
			$args['posts_per_page'] = $perPage;
			$args['paged'] = $page;
			$args['orderby'] = 'date';
			$args['order'] = 'DESC';
			$q = new WP_Query($args);
			$rows = array();
			foreach ($q->posts as $p2) {
				$rows[] = self::card_item($p2, $type);
			}
			self::ok($rows, (count($q->posts) >= $perPage), (int)$q->found_posts);
		}
		if ($mine === 'fav' || $mine === 'liked') {
			$uid = get_current_user_id();
			if (!$uid) self::err('请先登录', 401);
			$key = ($mine === 'fav') ? 'favorite-posts' : 'like-posts';
			$ids = (array)mcp_umeta_get($uid, $key, true);
			$ids = array_values(array_filter(array_map('intval', $ids)));
			if (!$ids) self::ok(array(), false, 0);   // 空列表直接返回，避免 post__in 空数组退化为全量
			$args['post__in'] = $ids;
			$args['orderby'] = 'post__in';
			$args['ignore_sticky_posts'] = true;
			$args['post_status'] = 'any';
		}
		if ($sort === 'comment') $args['orderby'] = 'comment_count'; // App 板块「最热」
		if ($sort === 'views') { $args['meta_key'] = 'views'; $args['orderby'] = 'meta_value_num'; } // 按浏览量
		if ($sort === 'modified') $args['orderby'] = 'modified';       // 子比论坛：精华/问答按更新
		if ($sort === 'sales_volume') { $args['meta_key'] = 'sales_volume'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'favorite_count') { $args['meta_key'] = 'favorite_count'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'score') { $args['meta_key'] = 'score'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'views') { $args['meta_key'] = 'views'; $args['orderby'] = 'meta_value_num'; $args['order'] = 'DESC'; }
		elseif ($sort === 'date') { $args['orderby'] = 'date'; $args['order'] = 'DESC'; }
		if ($sort === 'last_reply') {                                   // 子比论坛：最新回复
			$args['orderby'] = 'comment_date';
			$args['order'] = 'DESC';
		}
		/* 子比论坛栏目筛选：essence(精华) / vote(投票) / question(问答类型) → 对应 post meta */
		$mq = array();
		foreach ($bbsFilter as $f) {
			if ($f === 'essence') $mq[] = array('key' => 'essence', 'value' => '1', 'compare' => '=');
			elseif ($f === 'vote') $mq[] = array('key' => 'bbs_type', 'value' => 'vote', 'compare' => 'LIKE');
		}
		foreach ($bbsType as $bt) {
			$mq[] = array('key' => 'bbs_type', 'value' => $bt, 'compare' => 'LIKE');
		}
		if ($mq) {
			$mq['relation'] = 'AND';
			$existing = isset($args['meta_query']) && is_array($args['meta_query']) ? $args['meta_query'] : array();
			$args['meta_query'] = $existing ? array_merge(array('relation' => 'AND'), $existing, $mq) : $mq;
		}
		/* 视频频道：post/forum_post 中正文含 <video> 或有视频 meta 的内容 */
		$videoOnly = ($type === 'video');
		$videoWhere = null;
		if ($videoOnly) {
			global $wpdb;
			$args['post_type'] = apply_filters('mcp_video_post_types', array('post', 'forum_post'));
			if ($tax && taxonomy_exists('category')) $args['category__in'] = array($tax);
			$videoWhere = function ($where) use ($wpdb) {
				return $where . $wpdb->prepare(
					" AND ({$wpdb->posts}.post_content LIKE %s OR {$wpdb->posts}.post_content LIKE %s OR {$wpdb->posts}.post_content LIKE %s OR EXISTS (SELECT 1 FROM {$wpdb->postmeta} vpm WHERE vpm.post_id = {$wpdb->posts}.ID AND vpm.meta_key IN ('video','_video','zib_video','featured_video','featured_video_episode') AND vpm.meta_value <> ''))",
					'%<video%', '%video-url=%', '%featured-video-episode%'
				);
			};
			add_filter('posts_where', $videoWhere);
		}
		switch ($type) {
			case 'pay':
				// 子比实证：付费内容在 posts_zibpay meta
				$args['meta_query'] = array(array('key' => 'posts_zibpay', 'compare' => 'EXISTS'));
				break;
			case 'shop':
				$args['post_type'] = 'shop_product';
				/* 商城分类筛选：tax=shop_cat term_id（H5/App 商城分类 Tab 传的 tax 要真正落进查询，仅 type=shop 生效） */
				if ($tax && taxonomy_exists('shop_cat')) {
					$args['tax_query'] = isset($args['tax_query']) && is_array($args['tax_query']) ? $args['tax_query'] : array();
					$args['tax_query'][] = array('taxonomy' => 'shop_cat', 'field' => 'term_id', 'terms' => $tax);
				}
				// 价格区间/库存筛选：子比价格在 product_config.start_price（meta 层无法比较序列化，价格筛选在 PHP 层做；库存字段 product_config.stock_all 同理）
				break;
			case 'forum':
				// 子比 V9.2：论坛帖子独立 post type forum_post；tax 参数为版块 ID（plate_id meta）
				$args['post_type'] = apply_filters('mcp_forum_post_type', 'forum_post');
				if ($tax) $args['meta_query'] = array(array('key' => 'plate_id', 'value' => $tax));
				break;
			case 'video':
				// post_type 已在上面设为 video 支持的类型
				break;
			case 'post':
			case 'all':
			default:
				/* 首页「推荐 / 全部」只出文章（post）：商品归商城（shop_product），论坛帖归论坛（forum_post），不混流 */
				$args['post_type'] = 'post';
				if ($tax && taxonomy_exists('category')) $args['category__in'] = array($tax); // 文章分类
		}
		// App「关注」流：tax=follow 时按已关注作者过滤。
		// 关注名单与子比同源（usermeta follow-user，见 follow_user()）；zibll 无 zib_get_user_follow_user_ids，故直接读 usermeta 兜底
		if ($rawTax === 'follow') {
			if (!is_user_logged_in()) { self::ok(array(), false, 0); return; }
			$uid = get_current_user_id();
			if (function_exists('zib_get_user_follow_user_ids')) {
				$followIds = (array) zib_get_user_follow_user_ids($uid);
			} else {
				$followIds = (array) mcp_umeta_get($uid, 'follow-user', true);
			}
			$followIds = apply_filters('mcp_follow_user_ids', $followIds, $uid);
			$followIds = array_values(array_unique(array_filter(array_map('intval', $followIds))));
			if (!$followIds) { self::ok(array(), false, 0); return; }
			$args['author__in'] = $followIds;
		} elseif (strpos($rawTax, 'user:') === 0) {
			// App「我的作品」：按作者 ID 真过滤（get_user 返回数字 id）
			$aid = absint(substr($rawTax, 5));
			if ($aid) $args['author__in'] = array($aid);
		}
		if ($topic && taxonomy_exists('topics')) {
			$args['tax_query'] = isset($args['tax_query']) && is_array($args['tax_query']) ? $args['tax_query'] : array();
			$args['tax_query'][] = array('taxonomy' => 'topics', 'field' => 'term_id', 'terms' => $topic);
		}
		$args = apply_filters('mcp_list_args', $args, $type, $page, $perPage, $tax);

		$q = new WP_Query($args);
		if ($videoWhere) remove_filter('posts_where', $videoWhere);
		if (function_exists('_prime_post_caches')) {
			_prime_post_caches(wp_list_pluck($q->posts, 'ID'), true, true); // 批量预热缩略图+meta，消除逐条查询
		}
		$items = array();
		foreach ($q->posts as $post) {
			$item = self::card_item($post, $type);
			if ($item === null) continue; // 接口层过滤（价格区间/库存不符合的商城商品丢弃）
			if ($videoOnly && empty($item['video'])) continue;
			$items[] = $item;
		}
		/* no_found_rows=true 时 found_posts/max_num_pages 恒为 0，
		   改用「本页是否取满」判断还有没有下一页（够用且省掉 COUNT） */
		$total    = count($items);
		$has_more = (count($q->posts) >= $perPage);
		wp_reset_postdata();

		// 协议约定：data 为平铺数组（App 端直接遍历；面板 JS 已同步改为遍历 data）
		if ($cacheable) set_transient($ck, array('data' => $items, 'has_more' => $has_more, 'total' => $total), 5 * MINUTE_IN_SECONDS);
		self::ok($items, $has_more, $total);
	}

	/** 资源元数据 → 接口输出（付费未解锁时隐藏下载链接） */
	private static function resource_payload($id, $locked = false) {
		$r = self::get_resource($id);
		if (!$r) return null;
		$out = $r;
		if ($locked) $out['links'] = array();
		$out['locked'] = $locked ? 1 : 0;
		$out['download_count'] = (int)get_post_meta((int)$id, 'mcp_resource_dl_count', true);
		return $out;
	}

	/** 从请求读取并清洗资源字段；未传返回 null（表示不改），传了空值表示清空 */
	private static function resource_from_request() {
		if (!isset($_REQUEST['resource']) || !is_array($_REQUEST['resource'])) return null;
		$in = wp_unslash($_REQUEST['resource']);
		$out = array(
			'version'   => sanitize_text_field($in['version'] ?? ''),
			'platform'  => sanitize_text_field($in['platform'] ?? ''),
			'size'      => sanitize_text_field($in['size'] ?? ''),
			'type'      => sanitize_text_field($in['type'] ?? ''),
			'changelog' => sanitize_textarea_field($in['changelog'] ?? ''),
			'links'     => array(),
		);
		$links = isset($in['links']) && is_array($in['links']) ? $in['links'] : array();
		foreach (array_slice($links, 0, 8) as $l) {
			if (!is_array($l)) continue;
			$url = trim((string)($l['url'] ?? ''));
			if ($url === '') continue;
			if (!preg_match('#^https?://#i', $url)) $url = 'https://' . ltrim($url, '/');
			$url = esc_url_raw($url);
			if ($url === '') continue;
			$out['links'][] = array(
				'name' => sanitize_text_field((string)($l['name'] ?? '下载')),
				'url'  => $url,
				'code' => sanitize_text_field((string)($l['code'] ?? '')),
			);
		}
		return $out;
	}

	private static function save_resource($pid, $res) {
		if ($res === null) return;
		if ($res['version'] === '' && $res['platform'] === '' && $res['size'] === ''
			&& $res['type'] === '' && $res['changelog'] === '' && empty($res['links'])) {
			delete_post_meta($pid, 'mcp_resource');
		} else {
			update_post_meta($pid, 'mcp_resource', $res);
		}
	}

	/* ================================================================ App：自有资源下载 */
	public static function resource_download() {
		if (!MCP_Security::rate_limit('resource_dl', 120, 3600)) self::err('下载太频繁，请稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$idx = isset($_REQUEST['index']) ? absint($_REQUEST['index']) : 0;
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);
		$res = self::get_resource($pid);
		if (!$res || !isset($res['links'][$idx])) self::err('下载链接不存在', 404);

		/* 付费资源：未解锁不给链接（与 get_post 同一套子比 zibpay 判定） */
		$zb = get_post_meta($pid, 'posts_zibpay', true);
		$zb = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		if ($payType && $payType !== 'no') {
			$paid = function_exists('zibpay_is_paid') ? zibpay_is_paid($pid, get_current_user_id()) : false;
			if (!$paid) self::err('请先购买后下载', 403);
		}

		$link = $res['links'][$idx];
		update_post_meta($pid, 'mcp_resource_dl_count', (int)get_post_meta($pid, 'mcp_resource_dl_count', true) + 1);

		/* 记录当前用户下载历史（最近 50 条） */
		if (is_user_logged_in()) {
			$uid = get_current_user_id();
			$hist = get_user_meta($uid, 'mcp_resource_downloads', true);
			$hist = is_array($hist) ? $hist : array();
			$newHist = array(array('id' => $pid, 'time' => current_time('mysql')));
			foreach ($hist as $h) {
				if (is_array($h) && (int)($h['id'] ?? 0) !== $pid) $newHist[] = $h;
			}
			update_user_meta($uid, 'mcp_resource_downloads', array_slice($newHist, 0, 50));
		}
		self::ok(array(
			'name' => (string)($link['name'] ?? '下载'),
			'url'  => (string)$link['url'],
			'code' => (string)($link['code'] ?? ''),
		));
	}

	public static function get_resource_downloads() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$hist = get_user_meta($uid, 'mcp_resource_downloads', true);
		$hist = is_array($hist) ? $hist : array();
		$items = array();
		foreach (array_slice($hist, 0, 50) as $h) {
			if (!is_array($h)) continue;
			$pid = (int)($h['id'] ?? 0);
			$p = $pid ? get_post($pid) : null;
			if (!$p || $p->post_status !== 'publish') continue;
			$res = self::get_resource($pid);
			$items[] = array(
				'id'       => $pid,
				'title'    => get_the_title($pid),
				'cover'    => self::post_cover_url($p, 'medium'),
				'version'  => $res ? (string)($res['version'] ?? '') : '',
				'platform' => $res ? (string)($res['platform'] ?? '') : '',
				'time'     => (string)($h['time'] ?? ''),
			);
		}
		self::ok(array('items' => $items));
	}

	/* ================================================================ App 内置阅读器：帖子详情 */
	public static function get_post() {
		self::$t0 = microtime(true);
		$pid  = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在或未公开', 404);

		setup_postdata($post);
		$content = apply_filters('the_content', $post->post_content);
		wp_reset_postdata();
		$content = MCP_Content::normalize($content);
		// 去脚本/样式，交给 App 端白名单化渲染
		$content = preg_replace('/<script\b[^>]*>.*?<\/script>/is', '', (string)$content);
		$content = preg_replace('/<style\b[^>]*>.*?<\/style>/is', '', (string)$content);
		$content = preg_replace('/\son\w+\s*=\s*(?:"[^"]*"|\'[^\']*\'|[^\s>]+)/i', '', $content); // 清除事件属性

		/* 付费内容：与 card_item 同一套判定（子比 posts_zibpay + zibpay_is_paid） */
		$zb        = get_post_meta($pid, 'posts_zibpay', true);
		$zb        = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType   = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		$hasPay    = ($payType && $payType !== 'no');
		$payMode   = is_array($zb) ? ($zb['pay_modo'] ?? '') : '';
		$payPrice  = 0;
		$priceUnit = 'money';
		if ($hasPay) {
			if ($payMode === 'points') { $payPrice = intval($zb['points_price'] ?? 0); $priceUnit = 'points'; }
			else { $payPrice = round((float)($zb['pay_price'] ?? 0), 2); }
		}
		$unlocked = 1;
		if ($hasPay) {
			$unlocked = (function_exists('zibpay_is_paid') && zibpay_is_paid($pid, get_current_user_id())) ? 1 : 0;
		}
		$isVip = 0;
		if ($hasPay && function_exists('zibpay_is_paid')) {
			$paid   = zibpay_is_paid($pid, get_current_user_id());
			$isVip  = (is_array($paid) && !empty($paid['paid_type']) && in_array($paid['paid_type'], array('vip1', 'vip2'), true)) ? 1 : 0;
		}
		if ($hasPay && !$unlocked) {
			// 未购买：正文整体替换为付费提示，绝不返回任何正文片段
			$priceText = $priceUnit === 'points' ? ($payPrice . ' 积分') : ('￥' . $payPrice);
			$content = '<div class="hidden-box"><div class="hidden-text">付费内容 · ' . esc_html($priceText) . '</div>'
				. '<p style="text-align:center;padding:12px 0">购买后即可查看全文</p></div>';
		}

		$cats = wp_get_post_categories($pid);
		$author_id = (int)$post->post_author;
		$author    = $author_id ? get_userdata($author_id) : null;
		$lv        = $author_id ? (int)mcp_umeta_get($author_id, 'level', true) : 1;
		$lv = max(1, min((int)$lv, self::user_level_max()));

		/* 商品（post_type=shop_product）：价格/原价/库存/销量/规格 */
		$isShop = ($post->post_type === 'shop_product');
		$shopInfo = null;
		if ($isShop) {
			$pcfg  = maybe_unserialize(get_post_meta($pid, 'product_config', true));
			$pcfg  = is_array($pcfg) ? $pcfg : array();
			$start = round((float)($pcfg['start_price'] ?? 0), 2);   // 原价
			$disp  = function_exists('zib_shop_get_product_display_price')
				? round((float)zib_shop_get_product_display_price($pid), 2) : $start; // 实付（含折扣）
			$isPoints = (($pcfg['pay_modo'] ?? '') === 'points');
			$sales = intval(get_post_meta($pid, 'sales_volume', true));
			$stock = isset($pcfg['stock_all']) ? intval($pcfg['stock_all']) : -1;
			/* 商品规格：子比存 product_options，结构是
			     [ ['name'=>'颜色', 'opts'=>[ ['name'=>'红'], ['name'=>'蓝'] ]], ... ]
			   下单时必须传「规格串」，格式 |规格索引_选项索引，多个用 | 连起来，
			   比如 |0_1|1_2；无规格商品传 '0'。
			   只读 stock_opts 是不够的 —— 那是「选项组合 → 库存」的映射，
			   不是规格定义，前端拿它渲染不出可选项，下单必然报参数错误。 */
			$specs = array();
			$pOpts = !empty($pcfg['product_options']) && is_array($pcfg['product_options'])
				? $pcfg['product_options'] : array();
			foreach ($pOpts as $oi => $opt) {
				if (!isset($opt['opts'][0])) continue;
				$vals = array();
				foreach ($opt['opts'] as $vi => $v) {
					$vals[] = array(
						'index' => (int)$vi,
						'name'  => (string)($v['name'] ?? ''),
						'img'   => (string)($v['img'] ?? ''),
					);
				}
				$specs[] = array(
					'index' => (int)$oi,
					'name'  => (string)($opt['name'] ?? ('规格' . ($oi + 1))),
					'opts'  => $vals,
				);
			}
			/* 每个选项组合的库存：键是 |0_1|1_2 形式，前端据此禁用售罄组合 */
			$stockMap = array();
			if (!empty($pcfg['stock_opts']) && is_array($pcfg['stock_opts'])) {
				foreach ($pcfg['stock_opts'] as $sk => $sv) {
					$stockMap[(string)$sk] = (int)$sv;
				}
			}
			/* 商品图集（小红书式大图轮播）：封面 + 相册 meta + 正文内图 */
			$gallery = array();
			/* 商品图集优先用子比 product_config.cover_images（主题商品页同源） */
			foreach (self::product_config_images($pid, 'large') as $ci) $gallery[] = $ci;
			$coverUrl = self::post_cover_url($post, 'large');
			if ($coverUrl) $gallery[] = $coverUrl;
			$galMeta = get_post_meta($pid, 'gallery', true);
			if (is_array($galMeta)) {
				foreach ($galMeta as $gid) {
					$u = wp_get_attachment_image_url((int)$gid, 'large');
					if ($u) $gallery[] = $u;
				}
			}
			if (preg_match_all('/<img[^>]+src=["\']([^"\']+)["\']/i', (string)$post->post_content, $mm2)) {
				/* 与九宫格同一个坑：裸读 post_content，URL 修复要自己补上 */
				foreach (array_slice($mm2[1], 0, 6) as $u) $gallery[] = MCP_Content::app_img_url(trim((string)$u));
			}
			$gallery = array_values(array_unique(array_filter($gallery)));

			$shopInfo = array(
				'gallery'      => $gallery,
				'price'        => $disp > 0 ? $disp : $start,   // 实付价
				'origin_price' => ($start > $disp && $start > 0) ? $start : 0, // 划线原价
				'unit'         => $isPoints ? 'points' : 'money',
				'sales'        => $sales,
				'stock'        => $stock,                        // -1 表示不限/未设置
				'specs'        => $specs,
				'stockMap'     => $stockMap,          // 规格串 → 库存
				/* 商品必填项（如「游戏ID」「服务器」）：下单时没填会被主题拒绝，
				   报「请填写XXX」。结构：[{name:'游戏ID', desc:''}] */
				'userRequired' => (function () use ($pcfg) {
					$out = array();
					if (!empty($pcfg['user_required']) && is_array($pcfg['user_required'])) {
						foreach ($pcfg['user_required'] as $ur) {
							if (!empty($ur['name'])) {
								$out[] = array(
									'name' => (string)$ur['name'],
									'desc' => (string)($ur['desc'] ?? ''),
								);
							}
						}
					}
					return $out;
				})(),
				'stockType'    => (string)($pcfg['stock_type'] ?? 'all'),
				'stockAll'     => isset($pcfg['stock_all']) ? (int)$pcfg['stock_all'] : -1,
			);
		}

		/* 论坛帖专属字段（post_type=forum_post）：版块、类型、精华、投票 */
		$isForum = ($post->post_type === 'forum_post');
		$fPlate  = $isForum ? intval(get_post_meta($pid, 'plate_id', true)) : 0;
		$fType   = $isForum ? (string)get_post_meta($pid, 'bbs_type', true) : '';
		$fEssence= $isForum ? (int)get_post_meta($pid, 'essence', true) : 0;

		/* 投票：选项在 vote_option，已投在 vote_data。
		   两者都存在才算真投票（主题用 count(options) >= 2 判断）。 */
		$votePayload = null;
		$voteOpt = function_exists('zib_get_post_meta')
			? zib_get_post_meta($pid, 'vote_option', true)
			: get_post_meta($pid, 'vote_option', true);
		if (is_array($voteOpt) && !empty($voteOpt['options']) && count((array)$voteOpt['options']) >= 2) {
			$res = self::vote_result($pid);
			$votePayload = array(
				'title'   => (string)($voteOpt['title'] ?? ''),
				'type'    => (string)($voteOpt['type'] ?? 'single'),
				'options' => array_values((array)$voteOpt['options']),
				'counts'  => $res['counts'],
				'all'     => $res['all'],
				'users'   => $res['users'],
				'mine'    => $res['mine'],
			);
		}
		$fPlateName = '';
		if ($fPlate) {
			$pl = get_post($fPlate);
			if ($pl) $fPlateName = $pl->post_title;
		}

		/* 附件：编辑器里用 <a data-download-file="附件ID"> 插入，
		   这里提取出来并附上主题要求的 nonce，App 端可直接下载 */
		$attachments = array();
		if (preg_match_all('/data-download-file=["\'](\d+)["\']/i', (string)$post->post_content, $am)) {
			foreach (array_unique($am[1]) as $aid) {
				$aid = (int)$aid;
				$ap  = get_post($aid);
				if (!$ap || $ap->post_type !== 'attachment') continue;
				$size = 0;
				$path = get_attached_file($aid);
				if ($path && file_exists($path)) $size = filesize($path);
				$attachments[] = array(
					'id'    => $aid,
					'name'  => $ap->post_title ? $ap->post_title : basename((string)$path),
					'size'  => self::human_size($size),
					'url'   => add_query_arg(
						array('action' => 'download_file', 'file' => $aid,
						      'nonce' => wp_create_nonce('download_file_' . $aid)),
						admin_url('admin-ajax.php')
					),
				);
			}
		}

		/* 相关推荐（详情页 DIY 区块的数据源：同分类 / 最新 / 最多浏览） */
		$related = array();
		$ropt = function_exists('mcp_get_opt') ? mcp_get_opt() : array();
		$rsrc = isset($ropt['reader_related_source']) ? $ropt['reader_related_source'] : 'same';
		$rargs = array(
			'post_type' => 'post', 'post_status' => 'publish', 'posts_per_page' => 5,
			'post__not_in' => array($pid), 'ignore_sticky_posts' => true, 'no_found_rows' => true,
		);
		if ($rsrc === 'views') {
			$rargs['meta_key'] = 'views'; $rargs['orderby'] = 'meta_value_num'; $rargs['order'] = 'DESC';
		} elseif ($rsrc === 'latest') {
			$rargs['orderby'] = 'date'; $rargs['order'] = 'DESC';
		} else {
			$rcats = wp_get_post_categories($pid);
			if ($rcats) $rargs['category__in'] = $rcats;
			else { $rargs['orderby'] = 'date'; $rargs['order'] = 'DESC'; }
		}
		$rq = new WP_Query($rargs);
		foreach ($rq->posts as $rp) {
			$ritem = self::card_item($rp, 'post');
			if ($ritem) $related[] = $ritem;
		}

		$resourcePayload = self::resource_payload($pid, ($hasPay && !$unlocked) ? true : false);
		self::ok(array(
			'id'       => $pid,
			'type'     => $isShop ? 'shop_product' : ($isForum ? 'forum_post' : 'post'),
			'attachments' => $attachments,
			'resource' => $resourcePayload,
			'related'  => $related,
			/* 内容评分（子比 score meta，可为负） */
			'score'    => (int)get_post_meta($pid, 'score', true),
			'score_mine' => (function () use ($pid) {
				$d = get_post_meta($pid, 'score_detail', true);
				$uid = get_current_user_id();
				return (is_array($d) && $uid && isset($d[$uid])) ? (int)$d[$uid] : 0;
			})(),
			'shop'     => $shopInfo,
			'forum'    => $isForum ? array(
				'plate_id'   => $fPlate,
				'plate_name' => $fPlateName,
				'bbs_type'   => $fType,      // question=问答 / vote=投票 / 空=普通
				'essence'    => $fEssence,
				'vote'       => $votePayload,
			) : null,
			'title'    => get_the_title($post),
			'url'      => get_permalink($post),
			'author_id'=> $author_id,
			'following'=> self::is_following($author_id),
			'user'     => $author ? $author->display_name : '',
			'avatar'   => $author ? mcp_avatar_url($author_id, 96) : '',
			'lv'       => $lv,
			'medal'    => self::wear_medal_payload($author_id),
			'author_auth' => (function_exists('zib_is_user_auth') && zib_is_user_auth($author_id)) ? 1 : 0,
			'time'     => get_the_time('Y-m-d H:i', $post),
			'views'    => intval(get_post_meta($pid, 'views', true)),
			'likes'    => intval(get_post_meta($pid, 'like', true)),
			'fav'      => self::fav_count($pid),
			'cover'    => self::post_cover_url($post, 'large'),
			'comments' => intval(get_comments_number($pid)),
			'content'  => $content,
			'can_edit' => (int)(current_user_can('edit_post', $pid) || (is_user_logged_in() && get_current_user_id() === $author_id)),
			'is_essence' => get_post_meta($pid, 'essence', true) ? 1 : 0,
			'is_topping' => (int)get_post_meta($pid, 'topping', true),
			'can_essence' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('posts_essence_set', $pid)) ? 1 : 0,
			'can_topping' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('posts_topping_set', $pid)) ? 1 : 0,
			'is_locked' => comments_open($post) ? 0 : 1,
			'can_lock' => (is_user_logged_in() && function_exists('zib_bbs_current_user_can') && zib_bbs_current_user_can('comment_close', $post)) ? 1 : 0,
			'cat_id'   => (int)($cats[0] ?? 0),
			'pay'      => $hasPay ? 1 : 0,
			'unlocked' => (int)$unlocked,
			'price'    => $payPrice,
			'price_unit' => $priceUnit,
			'pay_type' => (int)$payType,
			'pay_modo' => (string)$payMode,
			'vip'      => $isVip,
			'video'    => self::card_video($post),
			'copyright' => (function_exists('_pz') && _pz('post_copyright_s')) ? wp_strip_all_tags((string)_pz('post_copyright')) : '',
			'episodes'  => self::video_episodes($post),
		));
	}

	/* ================================================================ App 功能：编辑自己的帖子 */
	public static function update_post() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('update', 20, 300)) self::err('操作太频繁，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在', 404);
		$uid = get_current_user_id();
		if ((int)$post->post_author !== $uid && !current_user_can('edit_post', $pid)) self::err('无权编辑该帖子', 403);

		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$content = trim((string)wp_kses_post(wp_unslash($_REQUEST['content'] ?? '')));
		$video_url = isset($_REQUEST['video_url']) ? trim((string)wp_unslash($_REQUEST['video_url'])) : '';
		if ($video_url !== '' && !preg_match('#^https?://#i', $video_url)) self::err('视频链接格式不正确', 400);
		$cat = absint($_REQUEST['cat'] ?? 0);
		if ($title === '' || $content === '') self::err('标题和正文不能为空', 400);
		if ($video_url !== '' && stripos($content, '<video') === false) {
			$content .= "\n<p><video src=\"" . esc_url($video_url) . "\" controls preload=\"metadata\"></video></p>";
		}

		$upd = wp_update_post(array(
			'ID'           => $pid,
			'post_title'   => $title,
			'post_content' => $content,
		), true);
		if (is_wp_error($upd)) self::err($upd->get_error_message(), 400);
		/* 分类按类型落位：文章=category / 论坛帖=plate_id meta / 商品=shop_cat */
		if ($cat && $post->post_type === 'forum_post') {
			update_post_meta($pid, 'plate_id', $cat);
		} elseif ($cat && $post->post_type === 'shop_product') {
			if (taxonomy_exists('shop_cat')) wp_set_object_terms($pid, array($cat), 'shop_cat');
		} elseif ($cat) {
			wp_set_post_categories($pid, array($cat));
		}
		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach)) set_post_thumbnail($pid, $attach);
		self::save_resource($pid, self::resource_from_request());
		self::ok(array('id' => $pid, 'url' => get_permalink($pid), 'updated' => true));
	}

	/* ================================================================ App：读取待编辑内容的原始数据（HTML 保真） */
	public static function get_post_edit() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$uid = get_current_user_id();
		if ((int)$post->post_author !== $uid && !current_user_can('edit_post', $pid)) self::err('无权编辑该内容', 403);
		$pt = $post->post_type;
		$type = $pt === 'forum_post' ? 'forum' : ($pt === 'shop_product' ? 'shop' : 'post');
		$cat = 0;
		if ($type === 'post') {
			$cats = wp_get_post_categories($pid);
			$cat = (int)($cats[0] ?? 0);
		} elseif ($type === 'forum') {
			$cat = (int)get_post_meta($pid, 'plate_id', true);
		} else {
			$terms = taxonomy_exists('shop_cat') ? wp_get_object_terms($pid, 'shop_cat', array('fields' => 'ids')) : array();
			$cat = (int)($terms[0] ?? 0);
		}
		self::ok(array(
			'id'      => (int)$pid,
			'type'    => $type,
			'title'   => (string)$post->post_title,
			'content' => (string)$post->post_content,
			'cat'     => $cat,
			'cover'   => (int)get_post_thumbnail_id($pid),
			'status'  => (string)$post->post_status,
			'resource'=> self::resource_payload($pid, false),
		));
	}

	/* ================================================================ App 原生化：文章分类 */
	public static function get_cats() {
		self::$t0 = microtime(true);
		$cats = array();
		$terms = get_categories(array('hide_empty' => false, 'number' => 30));
		foreach ((array)$terms as $t) {
			$cats[] = array('id' => intval($t->term_id), 'name' => $t->name, 'count' => intval($t->count));
		}
		self::ok(apply_filters('mcp_cats', $cats));
	}

	/* ================================================================ 发布类型与分类（对齐子比原生能力） */
	public static function get_publish_meta() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$types = array();

		$cats = array();
		if (taxonomy_exists('category')) {
			foreach (get_terms(array('taxonomy' => 'category', 'hide_empty' => false, 'number' => 100)) as $t) {
				if (is_wp_error($t)) continue;
				$cats[] = array('id' => intval($t->term_id), 'name' => $t->name);
			}
		}
		$types[] = array(
			'key' => 'post', 'label' => '文章', 'post_type' => 'post',
			'can' => current_user_can('publish_posts') ? 'publish' : 'pending',
			'taxonomy' => 'category', 'terms' => $cats, 'need_price' => false,
		);

		if (post_type_exists('forum_post')) {
			$plates = array();
			foreach (get_posts(array('post_type' => 'plate', 'posts_per_page' => 200, 'post_status' => 'publish', 'orderby' => 'menu_order')) as $pl) {
				$plates[] = array('id' => intval($pl->ID), 'name' => $pl->post_title);
			}
			$types[] = array(
				'key' => 'forum', 'label' => '论坛帖', 'post_type' => 'forum_post',
				'can' => 'publish', 'taxonomy' => 'plate', 'terms' => $plates, 'need_price' => false,
			);
		}

		if (post_type_exists('shop_product')) {
			$sc = array();
			if (taxonomy_exists('shop_cat')) {
				foreach (get_terms(array('taxonomy' => 'shop_cat', 'hide_empty' => false, 'number' => 100)) as $t) {
					if (is_wp_error($t)) continue;
					$sc[] = array('id' => intval($t->term_id), 'name' => $t->name);
				}
			}
			$types[] = array(
				'key' => 'shop', 'label' => '商品', 'post_type' => 'shop_product',
				'can' => 'publish', 'taxonomy' => 'shop_cat', 'terms' => $sc, 'need_price' => true,
			);
		}

		/* 按「开放类型」开关过滤：未开放的模块不出现在发布页 */
		$oo = mcp_get_opt();
		$allowed = array();
		if (!empty($oo['pub_post']))  $allowed[] = 'post';
		if (!empty($oo['pub_forum'])) $allowed[] = 'forum';
		if (!empty($oo['pub_shop']))  $allowed[] = 'shop';
		/* 不再兜底放行「文章」：三个开关全关时 $allowed 为空，发布页不返回任何类型。
		   零配置保护由 mcp_defaults() 的 pub_post => 1 保证。 */
		$types = array_values(array_filter($types, function ($t) use ($allowed) {
			return in_array($t['key'], $allowed, true);
		}));

		/* 原生编辑器入口：古腾堡/经典编辑器都走这个地址，功能最全（媒体库、区块、SEO 等） */
		$editorUrls = array();
		$map = array('post' => 'post', 'forum' => 'forum_post', 'shop' => 'shop_product');
		foreach ($map as $k => $pt) {
			if (!post_type_exists($pt)) continue;
			$editorUrls[$k] = admin_url('post-new.php?post_type=' . $pt);
		}
		self::ok(apply_filters('mcp_publish_meta', array(
			'types' => $types,
			'editorUrls' => $editorUrls,   // 各类型的 WordPress 原生编辑器地址
			'gutenberg'  => function_exists('use_block_editor_for_post_type') && use_block_editor_for_post_type('post'),
			/* 论坛帖可选类型（子比 bbs_type） */
			'bbsTypes' => array(
				array('key' => '',         'label' => '普通帖'),
				array('key' => 'question', 'label' => '问答'),
				array('key' => 'vote',     'label' => '投票'),
			),
			/* 隐藏内容类型（子比 hidecontent 短代码的 type） */
			'hideTypes' => array(
				array('key' => 'reply',   'label' => '评论可见'),
				array('key' => 'logged',  'label' => '登录可见'),
				array('key' => 'payshow', 'label' => '付费可见'),
			),
			/* 话题与标签：论坛用 forum_topic / forum_tag 分类法 */
			'topics' => (function () {
				if (!taxonomy_exists('forum_topic')) return array();
				$ts = get_terms(array('taxonomy' => 'forum_topic', 'hide_empty' => false, 'number' => 80));
				if (is_wp_error($ts)) return array();
				$o = array();
				foreach ($ts as $t) $o[] = array('id' => intval($t->term_id), 'name' => $t->name);
				return $o;
			})(),
			'tags' => (function () {
				if (!taxonomy_exists('forum_tag')) return array();
				$ts = get_terms(array('taxonomy' => 'forum_tag', 'hide_empty' => false, 'number' => 80));
				if (is_wp_error($ts)) return array();
				$o = array();
				foreach ($ts as $t) $o[] = array('id' => intval($t->term_id), 'name' => $t->name);
				return $o;
			})(),
			/* 付费能力：跟随主题开关，前端据此决定是否显示积分/金额选项 */
			'pay' => array(
				'money'  => (bool)(function_exists('_pz') ? _pz('post_rewards_s', true) : true),
				'points' => (bool)(function_exists('_pz') ? _pz('pay_points_s', false) : false),
			),
			'user'  => array('id' => get_current_user_id(), 'name' => wp_get_current_user()->display_name),
			'limits' => array('title_max' => 80, 'rate' => '每小时 3 篇'),
		)));
	}

	/* ================================================================ 评论图片：与主题 zib_comment_filters 同口径
	   * 存储：主题把评论图片存成 [img=URL] 文本（web 端 zib_comment_filters 显示时转 <img> 并 wp_kses_post）；
	     App/H5 传的是 <img src="URL">，这里先按白名单过滤再把安全 URL 归一为 [img=URL]，
	     这样 WordPress 核心对评论内容的 KSES（普通用户白名单不含 img）不会把图片剥掉。
	   * 输出：get_comments 把 [img=URL] 转安全 <img>（wp_kses 白名单），不再 wp_strip_all_tags。
	   * 开关：沿用主题 comment_img（默认 true，允许插入图片）；comment_upload_img 只控制 web 端上传按钮，
	     插件上传入口由 App 的 commentImages 开关控制。 */
	private static function comment_img_kses_allowed() {
		return array(
			'img' => array('src' => true, 'alt' => true, 'class' => true, 'width' => true, 'height' => true),
		);
	}

	/** 评论图片 URL 白名单：http(s) 绝对地址或站内根路径；拒绝 javascript:/data:/协议相对路径等 */
	private static function comment_img_url_safe($url) {
		$url = trim((string) $url);
		if ($url === '' || preg_match('/[\x00-\x20"\'<>`\\\\\[\]]/', $url)) return false;
		if (preg_match('#^https?://#i', $url)) {
			$clean = function_exists('esc_url_raw') ? esc_url_raw($url, array('http', 'https')) : $url;
			if ($clean === '' || !preg_match('#^https?://#i', $clean)) return false;
			$parts = function_exists('wp_parse_url') ? wp_parse_url($clean) : parse_url($clean);
			return is_array($parts) && !empty($parts['host']);
		}
		return (bool) preg_match('#^/(?![/\\\\])[^\s]*$#', $url);
	}

	/** 评论内容输入：img 白名单过滤 + <img>/[img=] 归一为 [img=URL]（主题存储口径） */
	private static function comment_sanitize($raw, $allow_img) {
		$raw = (string) wp_kses((string) $raw, $allow_img ? self::comment_img_kses_allowed() : array());
		if (!$allow_img) {
			return trim((string) preg_replace('/\[img=(?:.*?)\]/i', '', $raw));
		}
		$raw = preg_replace_callback('/<img\b[^>]*>/i', function ($m) {
			if (!preg_match('/\bsrc\s*=\s*(?:"([^"]*)"|\'([^\']*)\'|([^\s>]+))/i', $m[0], $s)) return '';
			$url = html_entity_decode((string) ($s[1] !== '' ? $s[1] : ($s[2] !== '' ? $s[2] : $s[3])), ENT_QUOTES, 'UTF-8');
			return self::comment_img_url_safe($url) ? '[img=' . $url . ']' : '';
		}, $raw);
		return trim((string) preg_replace_callback('/\[img=(.*?)\]/i', function ($m) {
			$url = trim((string) $m[1]);
			return self::comment_img_url_safe($url) ? '[img=' . $url . ']' : '';
		}, (string) $raw));
	}

	/** 评论内容输出：保留 [img=URL] / 安全 <img>，其余标签剥离（替代 wp_strip_all_tags） */
	private static function comment_render_content($raw) {
		$raw = preg_replace_callback('/\[img=(.*?)\]/i', function ($m) {
			$url = trim((string) $m[1]);
			if (!self::comment_img_url_safe($url)) return '';
			$attr = function_exists('esc_attr') ? esc_attr($url) : htmlspecialchars($url, ENT_QUOTES, 'UTF-8');
			return '<img class="box-img" src="' . $attr . '" alt="评论图片" />';
		}, (string) $raw);
		$html = (string) wp_kses((string) $raw, self::comment_img_kses_allowed());
		return preg_replace_callback('/<img\b[^>]*>/i', function ($m) {
			if (!preg_match('/\bsrc\s*=\s*(?:"([^"]*)"|\'([^\']*)\'|([^\s>]+))/i', $m[0], $s)) return '';
			$url = html_entity_decode((string) ($s[1] !== '' ? $s[1] : ($s[2] !== '' ? $s[2] : $s[3])), ENT_QUOTES, 'UTF-8');
			return self::comment_img_url_safe($url) ? $m[0] : '';
		}, $html);
	}

	/* ================================================================ App 原生化：评论列表 / 发表评论 */
	public static function get_comments() {
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少帖子 ID', 400);
		$num = min(50, max(5, absint($_REQUEST['number'] ?? 30)));
		/* 分页：page 从 1 开始；total 仍取全帖评论数 */
		$page = max(1, absint($_REQUEST['page'] ?? 1));
		/* 问答帖才需要采纳相关字段 */
		$isQuestion = (get_post_meta($pid, 'bbs_type', true) === 'question');
		/* 排序：与主题 comments_template_query_args 对齐——corderby=comment_like 按点赞数（最热），默认最新 */
		$corderby = isset($_REQUEST['corderby']) ? sanitize_key($_REQUEST['corderby']) : '';
		$post_author = (int)get_post_field('post_author', $pid);
		/* 当前用户点过赞的评论（子比 user meta like-comment，与主题同源） */
		$liked_ids = is_user_logged_in()
			? array_map('intval', (array)mcp_umeta_get(get_current_user_id(), 'like-comment', true))
			: array();

		/* 置顶评论：与主题 zib_get_post_topping_comments 一致，comment meta topping ∈ 1/2/3；
		   置顶评论固定排在最前（仅第一页展示），普通分页里排除，避免重复 */
		$topping_rows = get_comments(array(
			'post_id'    => $pid,
			'status'     => 'approve',
			'number'     => 0,
			'meta_query' => array(array('key' => 'topping', 'value' => array('1', '2', '3'), 'compare' => 'IN')),
		));
		$topping_ids = array_map('intval', wp_list_pluck((array)$topping_rows, 'comment_ID'));

		$cargs = array('post_id' => $pid, 'status' => 'approve', 'number' => $num, 'offset' => ($page - 1) * $num);
		if ($topping_ids) $cargs['comment__not_in'] = $topping_ids;
		if ($corderby === 'comment_like') {
			$cargs['orderby']  = 'meta_value_num';
			$cargs['meta_key'] = 'comment_like';
		}
		$rows = get_comments($cargs);

		$mk = function ($c, $topping) use ($isQuestion, $liked_ids, $post_author, $pid) {
			/* 评论人可能没登录（游客评论）：先按 user_id，再按邮箱尝试对上 WP 用户 */
			$cuid = (int)$c->user_id;
			if (!$cuid) {
				$cu = get_user_by('email', $c->comment_author_email);
				if ($cu) $cuid = (int)$cu->ID;
			}
			return array(
				'id' => intval($c->comment_ID),
				'parent' => intval($c->comment_parent),
				/* mine：是否为当前用户所发，前端据此决定是否显示删除 */
				'mine' => is_user_logged_in() && ((int)$c->user_id === get_current_user_id()) ? 1 : 0,
				'user' => $c->comment_author,
				'avatar' => $cuid
					? mcp_avatar_url($cuid, 64)
					: get_avatar_url($c->comment_author_email, array('size' => 64)),
				'medal' => $cuid ? self::wear_medal_payload($cuid) : array(),
				/* 评论人是否为帖子作者（前端显示「作者」标识） */
				'isAuthor' => ($cuid && $cuid === $post_author) ? 1 : 0,
				/* 评论点赞：计数在 comment meta `comment_like`，是否已赞在 user meta `like-comment` */
				'likes' => (int)get_comment_meta($c->comment_ID, 'comment_like', true),
				'liked' => in_array((int)$c->comment_ID, $liked_ids, true) ? 1 : 0,
				/* 置顶评论标记 */
				'topping' => $topping ? 1 : 0,
				/* 保留评论图片（[img=URL] / 安全 <img>），其余标签剥离；见 comment_render_content() */
				'content' => self::comment_render_content($c->comment_content),
				'time' => mysql2date('Y-m-d H:i', $c->comment_date),
				/* 问答帖：已采纳标记 + 当前用户能否采纳这个回答 */
				'adopted' => (int)get_comment_meta($c->comment_ID, 'adopted', true),
				'canAdopt' => ($isQuestion && (int)$c->comment_parent === 0
					&& function_exists('zib_bbs_current_user_can')
					&& zib_bbs_current_user_can('question_answer_adopt', $pid)) ? 1 : 0,
			);
		};

		$items = array();
		if ($page === 1) {
			foreach ((array)$topping_rows as $tc) $items[] = $mk($tc, 1);
		}
		foreach ((array)$rows as $c) $items[] = $mk($c, 0);

		$total     = intval(get_comments_number($pid));
		$mainTotal = max(0, $total - count($topping_ids));   // 普通评论总数（不含置顶，用于 hasMore）
		self::ok(array(
			'items'   => $items,
			'total'   => $total,
			'page'    => $page,
			'hasMore' => ($page * $num < $mainTotal) ? 1 : 0,
		));
	}

	public static function add_comment() {
		self::require_feat('feat_comment', '评论');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('comment', 5, 60)) self::err('评论太频繁，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		/* 评论图片：主题 comment_img（默认允许）开启时放行 img，并按主题口径存成 [img=URL] */
		$allow_img = function_exists('_pz') && _pz('comment_img', true);
		$text = self::comment_sanitize($_REQUEST['content'] ?? '', $allow_img);
		if (!$pid || $text === '') self::err('评论内容不能为空', 400);
		$u = wp_get_current_user();
		$parent = absint($_REQUEST['parent'] ?? 0);
		$cid = wp_new_comment(array(
			'comment_post_ID' => $pid,
			'user_id' => $u->ID,
			'comment_author' => $u->display_name,
			'comment_author_email' => $u->user_email,
			'comment_content' => $text,
			'comment_parent' => $parent,
			'comment_type' => 'comment',
		), true);
		if (is_wp_error($cid)) self::err($cid->get_error_message(), 400);
		self::ok(array('posted' => true, 'comments' => intval(get_comments_number($pid))));
	}

	/**
	 * 评论点赞 / 取消（切换式，与子比 action.php 的 comment_like 同源）
	 * - 用户侧：user meta `like-comment`（评论 ID 数组，合并存储）
	 * - 计数：comment meta `comment_like`
	 * - 新增时触发 do_action('like-comment', $cid, $count, $uid)，积分/等级/消息挂钩与主题一致
	 */
	public static function like_comment() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能点赞', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('clike', 30, 60)) self::err('操作太快，稍后再试', 429);
		$cid = absint($_REQUEST['id'] ?? 0);
		$c = $cid ? get_comment($cid) : null;
		if (!$c || (int)$c->comment_approved !== 1) self::err('评论不存在', 404);
		$uid  = get_current_user_id();
		$list = array_values(array_filter(array_map('intval', (array)mcp_umeta_get($uid, 'like-comment', true))));
		$has  = in_array($cid, $list, true);
		$g    = (int)get_comment_meta($cid, 'comment_like', true);
		if ($has) {
			$list  = array_values(array_diff($list, array($cid)));
			$count = max(0, $g - 1);
		} else {
			$list[] = $cid;
			$count  = $g + 1;
		}
		mcp_umeta_set($uid, 'like-comment', array_values(array_unique($list)));
		update_comment_meta($cid, 'comment_like', $count);
		if (!$has) do_action('like-comment', $cid, $count, $uid);
		self::ok(array('liked' => $has ? 0 : 1, 'count' => $count));
	}

	/** 收藏数：与子比一致——普通文章 meta `favorite`，论坛帖 / 商品 `favorite_count`；其余键名仅作旧数据兜底 */
	private static function fav_count($pid) {
		foreach (array('favorite', 'favorite_count', 'zib_collect', 'favorites', 'collect') as $k) {
			$v = get_post_meta($pid, $k, true);
			if ($v !== '' && $v !== false) return intval(is_array($v) ? count($v) : $v);
		}
		return 0;
	}

	/* ================================================================ App 功能：点赞落库（切换式，与子比 like meta 同源） */
	public static function like_post() {
		self::require_feat('feat_like', '点赞');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能点赞', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('like', 30, 60)) self::err('操作太快，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post || $post->post_status !== 'publish') self::err('帖子不存在', 404);

		// 复用子比原生：user meta = like-posts，计数 meta = like，并触发 do_action('like-posts')
		$r = self::zibll_toggle('like-posts', 'like', $pid);
		self::ok(array('liked' => $r['active'], 'count' => $r['count']));
	}

	/**
	 * 分享海报数据：标题 / 封面 / 二维码（复用主题 zib_get_qrcode_base64，自带 phpqrcode）
	 * Canvas 绘制交前端做，后端只提供素材。
	 */
	public static function get_poster() {
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少内容', 400);
		$post = get_post($pid);
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);

		$url = get_permalink($post);
		$qr = '';
		if (function_exists('zib_get_qrcode_base64')) {
			$qr = zib_get_qrcode_base64($url);
		}

		$cover = self::post_cover_url($pid, 'large');
		if (!$cover) {
			/* 没封面就取正文第一张图，海报不至于空着 */
			if (preg_match('/<img[^>]+src=["\']([^"\']+)["\']/i', (string)$post->post_content, $m)) {
				$cover = $m[1];
			}
		}

		$siteName = get_bloginfo('name');
		self::ok(array(
			'title'   => get_the_title($post),
			'cover'   => $cover,
			'url'     => $url,
			'qrcode'  => $qr,
			'site'    => $siteName,
			'desc'    => wp_trim_words(wp_strip_all_tags($post->post_excerpt ?: $post->post_content), 40, '…'),
			'author'  => get_the_author_meta('display_name', $post->post_author),
		));
	}

	/**
	 * 采纳回答（问答帖专用）
	 *
	 * 复刻主题 zib_bbs_answer_adopt()：写两个 meta + 触发 answer_adopted 挂钩
	 * （通知回答者、加积分、改问答状态都挂在这个钩子上）。
	 *
	 * 权限用主题自己的 zib_bbs_current_user_can('question_answer_adopt', $post_id)：
	 * 谁有权采纳由主题的权限矩阵决定（提问者本人 / 版主 / 管理员），App 不自己判。
	 */
	public static function adopt_answer() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$comment_id = absint($_REQUEST['comment_id'] ?? 0);
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		if (!$comment_id) self::err('缺少回答', 400);

		$comment = get_comment($comment_id);
		if (!$comment) self::err('当前回答不存在', 404);

		$post_id = (int)$comment->comment_post_ID;

		/* 只有问答帖能采纳 */
		$bbs_type = get_post_meta($post_id, 'bbs_type', true);
		if ($bbs_type !== 'question') self::err('该内容不是问答', 400);

		/* 权限交给主题判定 */
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('question_answer_adopt', $post_id)) {
			self::err('您没有采纳回答的权限', 403);
		}

		if (wp_get_comment_status($comment) !== 'approved') {
			self::err('当前回答暂未通过审核', 400);
		}

		/* 已采纳过就直接返回，避免重复触发挂钩 */
		if (function_exists('zib_bbs_get_comment_adopted_badeg')) {
			$badge = zib_bbs_get_comment_adopted_badeg($comment_id);
			if ($badge) {
				self::ok(array('adopted' => 1, 'already' => 1, 'msg' => '该回答已采纳'));
			}
		}

		if (function_exists('zib_bbs_answer_adopt')) {
			/* 主题函数内部会 do_action('answer_adopted')，通知/积分/等级都在那里生效 */
			zib_bbs_answer_adopt($comment, $desc);
		} else {
			update_post_meta($post_id, 'question_status', 1);
			update_comment_meta($comment_id, 'adopted', 1);
			do_action('answer_adopted', $comment, $desc);
		}

		self::ok(array('adopted' => 1, 'already' => 0, 'comment_id' => $comment_id, 'msg' => '已采纳'));
	}

	/**
	 * 投票（单选 / 多选 / 双选 PK）
	 *
	 * 复刻主题 zib_bbs_ajax_submit_vote()：vote_data 结构是 {选项索引: [用户ID,...]}。
	 * 主题没有防重复投票：同一用户点两次就会在两个选项里都留下 ID。
	 * App 里补上「已投过就不再投」，与主题 zib_bbs_get_user_voted() 的语义一致
	 * （主题前端也是靠 is_allow = !$user_voted 挡住的）。
	 */
	public static function submit_vote() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$post_id = absint($_REQUEST['id'] ?? 0);
		if (!$post_id) self::err('缺少内容', 400);

		$voted = $_REQUEST['voted'] ?? array();
		$voted = is_array($voted) ? array_map('intval', $voted) : array();
		if (!$voted) self::err('请选择投票选项', 400);

		$opt = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_option', true)
			: get_post_meta($post_id, 'vote_option', true);
		if (!is_array($opt) || empty($opt['options']) || count($opt['options']) < 2) {
			self::err('该内容没有投票', 404);
		}
		$opt_count = count($opt['options']);
		$type = $opt['type'] ?? 'single';

		/* 选项索引必须落在合法范围；单选/双选只取第一个 */
		$voted = array_values(array_filter($voted, function ($i) use ($opt_count) {
			return $i >= 0 && $i < $opt_count;
		}));
		if (!$voted) self::err('投票选项无效', 400);
		if ($type !== 'multiple') $voted = array($voted[0]);

		$uid = get_current_user_id();

		$vote_ing = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_data', true)
			: get_post_meta($post_id, 'vote_data', true);
		$vote_ing = is_array($vote_ing) ? $vote_ing : array();

		/* 已经投过：返回当前结果，不重复写入 */
		foreach ($vote_ing as $ids) {
			if (in_array($uid, array_map('intval', (array)$ids), true)) {
				self::ok(array('voted' => 0, 'msg' => '你已经投过票了', 'data' => self::vote_result($post_id)));
			}
		}

		foreach ($voted as $idx) {
			$cur = isset($vote_ing[$idx]) ? (array)$vote_ing[$idx] : array();
			$cur[] = $uid;
			$vote_ing[$idx] = $cur;
		}

		if (function_exists('zib_update_post_meta')) {
			zib_update_post_meta($post_id, 'vote_data', $vote_ing);
		} else {
			update_post_meta($post_id, 'vote_data', $vote_ing);
		}

		self::ok(array('voted' => 1, 'mine' => $voted, 'data' => self::vote_result($post_id)));
	}

	/** 投票统计（对应主题 zib_bbs_get_vote_data） */
	public static function vote_result($post_id) {
		$vote_ing = function_exists('zib_get_post_meta')
			? zib_get_post_meta($post_id, 'vote_data', true)
			: get_post_meta($post_id, 'vote_data', true);
		$vote_ing = is_array($vote_ing) ? $vote_ing : array();

		$counts = array();
		$users  = array();
		$all    = 0;
		foreach ($vote_ing as $k => $v) {
			$n = count((array)$v);
			$counts[$k] = $n;
			$all += $n;
			$users = array_merge($users, (array)$v);
		}
		$uid = get_current_user_id();
		return array(
			'counts'  => $counts,
			'all'     => $all,
			'users'   => count(array_unique($users)),
			'mine'    => $uid && in_array($uid, array_map('intval', $users), true) ? 1 : 0,
		);
	}

	/**
	 * 帖子评分（顶/踩）
	 *
	 * 必须与主题 inc/functions/bbs/action/ajax-posts.php 的 zib_bbs_ajax_posts_score() 完全一致：
	 * 除了写 score_detail / score，还要
	 *   · 更新作者的用户总分 user meta 'score'
	 *   · 触发 bbs_user_score_extra / bbs_score_deduct（子比的积分、等级、成就都挂在这）
	 *   · 触发 bbs_score_extra / bbs_score_deduct（通知、动态等）
	 *   · 维护 user_posts_score_sum 缓存
	 * 少做任何一步，用户的积分和等级都不会动 —— 表面「点成功了」，实际账没记上。
	 *
	 * 不能直接调主题那个函数：它内部 wp_send_json_* 会 exit，把整个 App 请求切断。
	 */
	public static function score_post() {
		if (!self::mod_state(mcp_get_opt(), 'mod_score')) self::err('评分功能未开启', 403);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$id     = absint($_REQUEST['id'] ?? 0);
		$action = sanitize_key($_REQUEST['dir'] ?? '') === 'down' ? 'score_deduct' : 'score_extra';
		if (!$id) self::err('缺少内容', 400);

		$post = get_post($id);
		if (!$post || $post->post_status !== 'publish') self::err('内容不存在', 404);

		$user_id = get_current_user_id();

		/* 读明细：主题用 zib_get_post_meta，保持同一读取路径 */
		$score_detail = function_exists('zib_get_post_meta')
			? zib_get_post_meta($id, 'score_detail', true)
			: get_post_meta($id, 'score_detail', true);
		$score_detail = is_array($score_detail) ? $score_detail : array();

		$user_score = isset($score_detail[$user_id]) ? (int)$score_detail[$user_id] : 0;

		if ($action === 'score_extra') {
			$max = (int)apply_filters('bbs_user_score_extra_max', 5, $user_id);
			if (!$max) self::err('您暂无加分权限', 403);
			$new_user_score = $user_score + 1;
			if ($new_user_score > $max) {
				self::ok(array('limited' => 1, 'msg' => '已为该内容加满' . $max . '分', 'mine' => $user_score));
			}
		} else {
			$max = (int)apply_filters('bbs_user_score_deduct_max', 5, $user_id);
			if (!$max) self::err('您暂无减分权限', 403);
			$new_user_score = $user_score - 1;
			if ($new_user_score < -$max) {
				self::ok(array('limited' => 1, 'msg' => '已为该内容扣满' . $max . '分', 'mine' => $user_score));
			}
		}

		$score_detail[$user_id] = $new_user_score;
		$score_detail = array_filter($score_detail);

		if (function_exists('zib_update_post_meta')) {
			zib_update_post_meta($id, 'score_detail', $score_detail);
		} else {
			update_post_meta($id, 'score_detail', $score_detail);
		}

		$new_score = array_sum($score_detail);
		update_post_meta($id, 'score', $new_score);

		/* 作者总分 + 挂钩：积分/等级/通知都在这两步里生效 */
		$author_id = isset($post->post_author) ? (int)$post->post_author : 0;
		$author_score = 0;
		if ($author_id && function_exists('zib_bbs_get_user_posts_meta_sum')) {
			wp_cache_delete($author_id, 'user_posts_score_sum');
			$author_score = zib_bbs_get_user_posts_meta_sum($author_id, 'score');
			mcp_umeta_set($author_id, 'score', $author_score);
			do_action('bbs_user_' . $action, $author_id, $id, $author_score);
			wp_cache_set($author_id, 'user_posts_score_sum', $author_score);
		}
		do_action('bbs_' . $action, $id, $user_id, $new_user_score);

		self::ok(array(
			'limited' => 0,
			'mine'    => $new_user_score,
			'total'   => $new_score,
			'active'  => ($action === 'score_extra' && $new_user_score > 0)
				|| ($action === 'score_deduct' && $new_user_score < 0),
		));
	}

	/* ================================================================
	   举报（对齐主题 report_user：原因取自 ban_preset_reason，落库为给 admin 的站内消息）
	   ================================================================ */
	public static function report_reasons() {
		$list = array();
		$args = function_exists('_pz') ? _pz('ban_preset_reason') : array();
		foreach ((array)$args as $v) {
			if (is_array($v) && !empty($v['t'])) $list[] = (string)$v['t'];
			elseif (is_string($v) && $v !== '') $list[] = $v;
		}
		self::ok(array(
			'reasons' => $list,
			'enabled' => (function_exists('_pz') && !_pz('user_report_s', true)) ? 0 : 1,
			'logged'  => is_user_logged_in() ? 1 : 0,
		));
	}

	public static function submit_report() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!self::mod_state(mcp_get_opt(), 'mod_report')) self::err('本站未开启举报功能', 400);
		if (function_exists('_pz') && !_pz('user_report_s', true)) self::err('本站未开启举报功能', 400);

		$uid = absint($_REQUEST['user_id'] ?? 0);
		$pid = absint($_REQUEST['post_id'] ?? 0);
		if (!$uid && $pid) {
			$uid = (int)get_post_field('post_author', $pid);
		}
		if (!$uid) self::err('缺少被举报对象', 400);
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);
		if ($uid === get_current_user_id()) self::err('不能举报自己', 400);
		if (function_exists('zib_current_user_can') && !zib_current_user_can('user_report')) {
			self::err('暂无举报权限', 403);
		}

		$reason = sanitize_text_field(wp_unslash($_REQUEST['reason'] ?? ''));
		if ($reason === '' || $reason === 'other') {
			$reason = sanitize_text_field(wp_unslash($_REQUEST['reason_other'] ?? ''));
		}
		if ($reason === '') self::err('请选择或填写举报原因', 400);
		$desc = sanitize_textarea_field(wp_unslash($_REQUEST['desc'] ?? ''));
		$url  = esc_url_raw(wp_unslash($_REQUEST['url'] ?? ''));

		if (!class_exists('ZibMsg') || !method_exists('ZibMsg', 'add')) {
			self::err('本站未启用消息模块', 400);
		}

		$cur = wp_get_current_user();
		$now = current_time('Y-m-d H:i:s');
		$title = '收到新的不良信息举报-被举报用户：' . $user->display_name;
		$body  = '收到新的不良信息举报<br>';
		$body .= '被举报用户：' . $user->display_name . '<br>';
		$body .= '举报原因：' . $reason . '<br>';
		$body .= ($url ? '违规链接：' . esc_url($url) . '<br>' : '');
		$body .= ($desc ? '举报详情：' . $desc . '<br>' : '');
		$body .= '提交时间：' . $now . '<br>';

		$res = ZibMsg::add(array(
			'send_user'    => get_current_user_id(),
			'receive_user' => 'admin',
			'type'         => 'user_report',
			'title'        => $title,
			'content'      => $body,
			'meta'         => array(
				'report_user_id' => $uid,
				'report_post_id' => $pid,
				'desc'           => $desc,
				'reason'         => $reason,
				'url'            => $url,
				'time'           => $now,
			),
		));
		if (!$res) self::err('提交失败，请稍候再试', 500);
		self::ok(array('ok' => 1));
	}

	/** 专题列表（主题 topics 分类法）。 */
	public static function get_topics() {
		$out = array();
		if (taxonomy_exists('topics')) {
			$terms = get_terms(array('taxonomy' => 'topics', 'hide_empty' => false, 'number' => 60));
			if (!is_wp_error($terms)) {
				foreach ($terms as $t) {
					$out[] = array(
						'id' => (int)$t->term_id,
						'name' => (string)$t->name,
						'count' => (int)$t->count,
						'desc' => wp_strip_all_tags((string)$t->description),
						'taxonomy' => 'topics',
					);
				}
			}
		}
		self::ok($out);
	}

	/** 文章打赏（作者收款码/赞赏文案，主题 post_rewards_s） */
	public static function post_rewards() {
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$enabled = function_exists('_pz') && _pz('post_rewards_s');
		if (!$enabled) self::ok(array('enabled' => 0, 'wechat' => '', 'alipay' => '', 'text' => ''));
		$author = (int)$post->post_author;
		$urls = function_exists('zib_get_user_rewards_img_urls') ? (array)zib_get_user_rewards_img_urls($author) : array();
		$wechat = (string)($urls['weixin'] ?? '');
		$alipay = (string)($urls['alipay'] ?? '');
		self::ok(array(
			'enabled' => ($wechat || $alipay) ? 1 : 0,
			'wechat' => $wechat,
			'alipay' => $alipay,
			'text' => (string)_pz('post_rewards_text', '赞赏'),
			'author' => get_the_author_meta('display_name', $author),
		));
	}

	/** 文章/资源付费购买信息：支付类型、支付方式、submit_order nonce。 */
	public static function post_pay_info() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少内容', 400);
		$zb = get_post_meta($pid, 'posts_zibpay', true);
		$zb = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType = is_array($zb) ? (int)($zb['pay_type'] ?? 0) : 0;
		if (!$payType) self::err('当前内容无需购买', 400);
		$methods = array();
		if (function_exists('zibpay_get_payment_methods')) {
			foreach ((array)zibpay_get_payment_methods($payType) as $mk => $mv) {
				$methods[] = array('key' => (string)$mk, 'name' => (string)($mv['name'] ?? $mk));
			}
		}
		self::ok(array(
			'payType' => $payType,
			'payModo' => (string)($zb['pay_modo'] ?? ''),
			'price' => (float)($zb['pay_price'] ?? 0),
			'priceUnit' => (string)($zb['pay_modo'] ?? '') === 'points' ? 'points' : 'money',
			'methods' => $methods,
			'submitNonce' => wp_create_nonce('submit_order'),
		));
	}

	/* ================================================================
	   服务端草稿箱：与主题一致，草稿就是 post_status='draft' 的自己的帖子
	   ================================================================ */
	public static function get_drafts() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$rows = get_posts(array(
			'post_type'      => array('post', 'forum_post', 'shop_product'),
			'post_status'    => 'draft',
			'author'         => $uid,
			'posts_per_page' => 50,
			'orderby'        => 'modified',
			'order'          => 'DESC',
		));
		$items = array();
		foreach ($rows as $r) {
			$items[] = array(
				'id'      => (int)$r->ID,
				'title'   => $r->post_title !== '' ? $r->post_title : '（无标题草稿）',
				'excerpt' => wp_trim_words(wp_strip_all_tags($r->post_content), 30, '…'),
				/* 原始正文 HTML：App 草稿箱「继续编辑」用，回填发布页 */
				'content' => (string)$r->post_content,
				'type'    => $r->post_type === 'forum_post' ? 'forum' : ($r->post_type === 'shop_product' ? 'shop' : 'post'),
				'time'    => mysql2date('Y-m-d H:i', $r->post_modified),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	public static function save_draft() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid   = get_current_user_id();
		$pid   = absint($_REQUEST['id'] ?? 0);
		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$body  = wp_kses_post(wp_unslash($_REQUEST['content'] ?? ''));
		$type  = sanitize_key($_REQUEST['type'] ?? 'post');
		$ptype = $type === 'forum' ? 'forum_post' : ($type === 'shop' ? 'shop_product' : 'post');

		/* 有 id 时只允许改自己的草稿 */
		if ($pid) {
			$p = get_post($pid);
			if (!$p || (int)$p->post_author !== $uid) self::err('没有权限修改这篇草稿', 403);
			if ($p->post_status !== 'draft') self::err('这篇内容已经不是草稿了', 400);
			wp_update_post(array('ID' => $pid, 'post_title' => $title, 'post_content' => $body));
		} else {
			$pid = wp_insert_post(array(
				'post_title'   => $title,
				'post_content' => $body,
				'post_status'  => 'draft',
				'post_author'  => $uid,
				'post_type'    => $ptype,
			), true);
			if (is_wp_error($pid)) self::err($pid->get_error_message(), 400);
		}
		self::ok(array('id' => (int)$pid, 'time' => current_time('mysql')));
	}

	public static function del_draft() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('参数错误', 400);
		$p = get_post($pid);
		if (!$p || (int)$p->post_author !== $uid) self::err('没有权限删除这篇草稿', 403);
		if ($p->post_status !== 'draft') self::err('只能删除草稿', 400);
		wp_delete_post($pid, true);
		self::ok(array('id' => $pid));
	}

	/**
	 * 删除自己的评论（对齐主题 trash_comment：
	 * 权限判定用 zib_current_user_can('comment_delete')，进回收站而不是物理删除）
	 */
	public static function del_comment() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$cid = absint($_REQUEST['comment_id'] ?? 0);
		if (!$cid) self::err('参数错误', 400);
		$comment = get_comment($cid);
		if (!$comment) self::err('评论不存在', 404);

		$uid = get_current_user_id();
		$can = false;
		if (function_exists('zib_current_user_can')) {
			$can = zib_current_user_can('comment_delete', $comment);
		} else {
			/* 回退判定：作者本人或管理员 */
			$can = ((int)$comment->user_id === $uid) || current_user_can('moderate_comments');
		}
		if (!$can) self::err('没有权限删除这条评论', 403);
		if ($comment->comment_approved === 'trash') self::err('评论已删除', 400);

		if (!wp_trash_comment($cid)) self::err('删除失败', 500);
		self::ok(array('id' => $cid));
	}

	/* ================================================================
	   收货地址簿（直接复用主题的 shop_addresses user meta）
	   ================================================================ */
	private static function human_size($bytes) {
		$b = (float)$bytes;
		if ($b >= 1073741824) return round($b / 1073741824, 1) . ' GB';
		if ($b >= 1048576)    return round($b / 1048576, 1) . ' MB';
		if ($b >= 1024)       return round($b / 1024, 1) . ' KB';
		return $b > 0 ? (int)$b . ' B' : '';
	}

	/* ================================================================ 子比原生点赞/收藏切换（可直接复用其 meta 与钩子） */
	private static function zibll_toggle($userMeta, $countKey, $pid) {
		$uid  = get_current_user_id();
		$list = (array)mcp_umeta_get($uid, $userMeta, true);
		$list = array_values(array_filter(array_map('intval', $list)));
		$has  = in_array($pid, $list, true);
		$g    = intval(get_post_meta($pid, $countKey, true));

		if ($has) {
			$list  = array_values(array_diff($list, array($pid)));
			$count = max(0, $g - 1);
			mcp_umeta_set($uid, $userMeta, $list);
			update_post_meta($pid, $countKey, $count);
		} else {
			$list[] = $pid;
			$count  = $g + 1;
			mcp_umeta_set($uid, $userMeta, $list);
			update_post_meta($pid, $countKey, $count);
			// 关键：触发子比钩子 → 积分/等级/消息通知/第三方扩展全部生效
			do_action($userMeta, $pid, $count, $uid);
		}
		return array('active' => !$has, 'count' => $count);
	}

	/* ================================================================ 收藏（子比 favorite-posts） */
	public static function favorite_post() {
		self::require_feat('feat_fav', '收藏');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能收藏', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('fav', 30, 60)) self::err('操作太快，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		$r = self::zibll_toggle('favorite-posts', 'favorite', $pid);
		self::ok(array('faved' => $r['active'], 'count' => $r['count']));
	}

	public static function follow_user() {
		self::require_feat('feat_follow', '关注');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('登录后才能关注', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('follow', 30, 60)) self::err('操作太快，稍后再试', 429);
		$uid    = get_current_user_id();
		$target = absint($_REQUEST['id'] ?? 0);
		if (!$target || $target === $uid) self::err('不能关注自己', 400);
		if (!get_userdata($target)) self::err('用户不存在', 404);

		$mine   = (array)mcp_umeta_get($uid, 'follow-user', true);
		$theirs = (array)mcp_umeta_get($target, 'followed-user', true);
		$mine   = array_values(array_filter(array_map('intval', $mine)));
		$theirs = array_values(array_filter(array_map('intval', $theirs)));
		$has    = in_array($target, $mine, true);

		if ($has) {
			$mine   = array_values(array_diff($mine, array($target)));
			$theirs = array_values(array_diff($theirs, array($uid)));
			$active = false;
		} else {
			$mine[]   = $target;
			$theirs[] = $uid;
			$active   = true;
		}
		mcp_umeta_set($uid, 'follow-user', array_unique($mine));
		mcp_umeta_set($target, 'followed-user', array_unique($theirs));
		// 清掉主题的关注/粉丝计数缓存，下一次主题侧读取立即拿到新数字
		if (function_exists('wp_cache_delete')) {
			wp_cache_delete($uid, 'user_follow_count');
			wp_cache_delete($target, 'user_followed_count');
		}
		if ($active) {
			// 触发子比钩子 → 新粉丝消息、积分、等级
			do_action('follow-user', $uid, $target, count(array_unique($mine)), count(array_unique($theirs)));
		}
		self::ok(array('following' => $active, 'follow' => count(array_unique($mine)), 'fans' => count(array_unique($theirs))));
	}

	/* ================================================================ App 功能：图片上传（发布封面） */
	public static function upload_image() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('upload', 20, 300)) self::err('上传过于频繁', 429);
		if (empty($_FILES['file'])) self::err('未选择文件', 400);

		require_once ABSPATH . 'wp-admin/includes/file.php';
		require_once ABSPATH . 'wp-admin/includes/image.php';
		require_once ABSPATH . 'wp-admin/includes/media.php';

		$ft = wp_check_filetype_and_ext($_FILES['file']['tmp_name'], $_FILES['file']['name']);
		if (empty($ft['type']) || strpos($ft['type'], 'image/') !== 0) self::err('仅支持图片文件', 400);
		if ($_FILES['file']['size'] > 8 * 1024 * 1024) self::err('图片不能超过 8MB', 400);

		$up = wp_handle_upload($_FILES['file'], array('test_form' => false));
		if (!is_array($up) || isset($up['error'])) self::err('上传失败：' . (is_array($up) ? $up['error'] : '未知错误'), 400);

		$aid = wp_insert_attachment(array(
			'post_mime_type' => $up['type'],
			'post_title'     => sanitize_file_name(basename($up['file'])),
			'post_status'    => 'inherit',
		), $up['file']);
		if (is_wp_error($aid)) self::err('附件写入失败', 400);
		wp_update_attachment_metadata($aid, wp_generate_attachment_metadata($aid, $up['file']));
		self::ok(array('id' => intval($aid), 'url' => wp_get_attachment_url($aid)));
	}

	/* ================================================================ App 原生化：发布帖子 */
	public static function create_post() {
		self::require_feat('feat_publish', '发布');
		/* 发布类型白名单：后台开放哪些类型，就只能发哪些 */
		$reqType = isset($_REQUEST['type']) ? sanitize_key($_REQUEST['type']) : 'post';
		/* 开放类型：以三个独立开关为准（pub_post / pub_forum / pub_shop）。
		   旧版 publish_types 数组作为兜底，保证升级后老配置不失效。 */
		$o2 = mcp_get_opt();
		$allowKeys = array();
		if (isset($o2['pub_post']) || isset($o2['pub_forum']) || isset($o2['pub_shop'])) {
			if (!empty($o2['pub_post']))  $allowKeys[] = 'post';
			if (!empty($o2['pub_forum'])) $allowKeys[] = 'forum';
			if (!empty($o2['pub_shop']))  $allowKeys[] = 'shop';
		} else {
			$allowTypes = (array)mcp_get_opt('publish_types');
			foreach ($allowTypes as $k => $v) {
				if (is_string($k)) { if ($v) $allowKeys[] = $k; }
				elseif (is_string($v)) { $allowKeys[] = $v; }
			}
		}
		/* 不再兜底放行「文章」：三个开关全关（或旧版 publish_types 为空）时直接拒绝。
		   零配置保护由 mcp_defaults() 的 pub_post => 1 保证。 */
		if (!$allowKeys) self::err('站点未开放任何发布类型', 403);
		if (!in_array($reqType, $allowKeys, true)) {
			self::err('站点未开放该发布类型', 403);
		}
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('post', 3, 3600)) self::err('发布过于频繁，每小时最多 3 篇', 429);
		$title = sanitize_text_field(wp_unslash($_REQUEST['title'] ?? ''));
		$content = trim((string)wp_kses_post(wp_unslash($_REQUEST['content'] ?? '')));
		$cat = absint($_REQUEST['cat'] ?? 0);
		if ($title === '' || $content === '') self::err('标题和正文不能为空', 400);
		// 发布类型：post=文章 / forum=论坛帖(forum_post) / shop=商品(shop_product)
		$ptype = sanitize_key($_REQUEST['type'] ?? 'post');
		if (!in_array($ptype, array('post', 'forum', 'shop'), true)) $ptype = 'post';
		$postType = 'post';
		if ($ptype === 'forum') {
			if (!post_type_exists('forum_post')) self::err('本站未启用子比论坛模块', 400);
			$postType = 'forum_post';
		} elseif ($ptype === 'shop') {
			if (!post_type_exists('shop_product')) self::err('本站未启用子比商城模块', 400);
			$postType = 'shop_product';
		}
		// 文章按权限决定发布/待审；论坛帖与商品要求具备对应权限
		if ($ptype === 'post') {
			$status = current_user_can('publish_posts') ? 'publish' : 'pending';
		} else {
			$status = current_user_can('publish_posts') ? 'publish' : 'pending';
		}

		$ins = array(
			'post_title'   => $title,
			'post_content' => $content,
			'post_status'  => $status,
			'post_author'  => get_current_user_id(),
			'post_type'    => $postType,
		);
		/* 商品：对齐子比 product_config 的全部可用字段
		   （后台有 17 个键，这里覆盖 App 端能合理编辑的那部分） */
		if ($ptype === 'shop') {
			$price = isset($_REQUEST['price']) ? (float)$_REQUEST['price'] : 0;
			if ($price < 0) $price = 0;

			$cfg = array(
				'start_price' => $price,
				'pay_modo'    => (isset($_REQUEST['shop_pay_modo']) && sanitize_key($_REQUEST['shop_pay_modo']) === 'points') ? 'points' : 'money',
				'stock_type'  => (isset($_REQUEST['stock_type']) && sanitize_key($_REQUEST['stock_type']) === 'opts') ? 'opts' : 'all',
				'stock_all'   => isset($_REQUEST['stock_all']) ? max(0, intval($_REQUEST['stock_all'])) : 999,
				'shipping_type' => sanitize_key($_REQUEST['shipping_type'] ?? 'virtual'),
			);
			if (!in_array($cfg['shipping_type'], array('express', 'virtual', 'self'), true)) {
				$cfg['shipping_type'] = 'virtual';
			}
			/* 配送说明 */
			if (!empty($_REQUEST['shipping_desc'])) {
				$cfg['shipping_delivery_desc'] = sanitize_textarea_field(wp_unslash($_REQUEST['shipping_desc']));
			}
			/* 主图与描述 */
			if (!empty($_REQUEST['shop_desc'])) {
				$cfg['desc'] = sanitize_textarea_field(wp_unslash($_REQUEST['shop_desc']));
			}
			/* 自动发货 + 固定内容（卡密/网盘链接等） */
			if (!empty($_REQUEST['auto_delivery'])) {
				$cfg['auto_delivery'] = 1;
				if (!empty($_REQUEST['fixed_content'])) {
					$cfg['fixed_content'] = wp_kses_post(wp_unslash($_REQUEST['fixed_content']));
				}
			}
			/* 商品规格：与子比后台完全一致的存储结构
			   product_options = [ {name:'颜色', opts:[{name:'红', price_change:0, image:''}]}, ... ]
			   stock_opts      = [ '|0_0|1_0' => 库存 ]   ← 组合键由 规格索引_选项索引 拼成
			   这里既支持「每个选项各自的库存」，也支持 App 传来的整卡 SKU 表（更精确）。 */
			if (isset($_REQUEST['product_options']) && is_array($_REQUEST['product_options'])) {
				$opts = array();
				foreach ($_REQUEST['product_options'] as $gi => $grp) {
					if (!is_array($grp)) continue;
					$gname = sanitize_text_field(wp_unslash($grp['name'] ?? ''));
					if ($gname === '') continue;
					$items = array();
					$ii = 0;
					foreach ((array)($grp['opts'] ?? array()) as $it) {
						$iname = is_array($it)
							? sanitize_text_field(wp_unslash($it['name'] ?? ''))
							: sanitize_text_field(wp_unslash($it));
						if ($iname === '') continue;
						$items[] = array(
							'name'         => $iname,
							'price_change' => is_array($it) ? floatval($it['price_change'] ?? 0) : 0,
							'image'        => is_array($it) ? esc_url_raw($it['image'] ?? '') : '',
						);
						$ii++;
					}
					if ($items) $opts[] = array('name' => $gname, 'opts' => $items);
				}
				if ($opts) {
					$cfg['product_options'] = $opts;
					$cfg['stock_type'] = 'opts';

					/* App 传来的 SKU 行：[{ key:'|0_0|1_0', stock:N }, ...] */
					$stockOpts = array();
					$totalStock = 0;
					if (isset($_REQUEST['skus']) && is_array($_REQUEST['skus'])) {
						foreach ($_REQUEST['skus'] as $row) {
							if (!is_array($row)) continue;
							$k = (string)($row['key'] ?? '');
							/* 组合键只允许 |数字_数字 的形式，防脏数据 */
							if (!preg_match('/^(\|\d+_\d+)+$/', $k)) continue;
							$st = max(0, intval($row['stock'] ?? 0));
							$stockOpts[$k] = $st;
							$totalStock += $st;
						}
					}
					if ($stockOpts) {
						$cfg['stock_opts'] = $stockOpts;
						$cfg['stock_all'] = $totalStock;
					}
				}
			}
			$ins['meta_input'] = array('product_config' => $cfg);
		}
		$pid = wp_insert_post($ins, true);
		if (is_wp_error($pid)) self::err($pid->get_error_message(), 400);
		if ($video_url !== '') update_post_meta($pid, 'video', esc_url_raw($video_url));

		/* 自有特色：资源模板字段（mcp_resource） */
		self::save_resource($pid, self::resource_from_request());

		// 分类/版块归属
		if ($cat) {
			if ($ptype === 'post') {
				wp_set_post_categories($pid, array($cat));
			} elseif ($ptype === 'shop' && taxonomy_exists('shop_cat')) {
				wp_set_object_terms($pid, array($cat), 'shop_cat');
			}
		}
		// 论坛帖：子比用 meta plate_id 记录所属版块
		if ($ptype === 'forum' && $cat) {
			update_post_meta($pid, 'plate_id', $cat);
		}

		/* ---- 对齐子比编辑器的可选字段 ---- */
		// 摘要（子比 desc）
		$desc = isset($_REQUEST['desc']) ? sanitize_textarea_field(wp_unslash($_REQUEST['desc'])) : '';
		if ($desc !== '') update_post_meta($pid, 'desc', $desc);

		// 论坛帖类型（子比 bbs_type：空/普通 · question · vote）
		if ($ptype === 'forum') {
			$bbsType = isset($_REQUEST['bbs_type']) ? sanitize_key($_REQUEST['bbs_type']) : '';
			if (in_array($bbsType, array('question', 'vote'), true)) {
				update_post_meta($pid, 'bbs_type', $bbsType);
			}
		}

		// 隐藏内容（子比 hidecontent 短代码）：追加到正文末尾
		$hideType = isset($_REQUEST['hide_type']) ? sanitize_key($_REQUEST['hide_type']) : '';
		$hideBody = isset($_REQUEST['hide_content']) ? trim((string)wp_unslash($_REQUEST['hide_content'])) : '';
		if ($hideType && $hideBody !== '' && in_array($hideType, array('reply', 'logged', 'payshow'), true)) {
			$sc = "

[hidecontent type=\"" . $hideType . "\"]" . wp_kses_post($hideBody) . "[/hidecontent]";
			wp_update_post(array('ID' => $pid, 'post_content' => $content . $sc));
		}

		/* ---- 话题 / 标签（论坛分类法）与文章标签 ---- */
		if ($ptype === 'forum') {
			$topicIds = isset($_REQUEST['topics']) ? (array)$_REQUEST['topics'] : array();
			$topicIds = array_filter(array_map('absint', $topicIds));
			if ($topicIds && taxonomy_exists('forum_topic')) {
				wp_set_object_terms($pid, $topicIds, 'forum_topic');
			}
			$tagIds = isset($_REQUEST['tags']) ? (array)$_REQUEST['tags'] : array();
			$tagIds = array_filter(array_map('absint', $tagIds));
			if ($tagIds && taxonomy_exists('forum_tag')) {
				wp_set_object_terms($pid, $tagIds, 'forum_tag');
			}
		} else {
			/* 文章标签：支持已有 tag id 或新标签文本 */
			$tagIds = isset($_REQUEST['tags']) ? (array)$_REQUEST['tags'] : array();
			$tagIds = array_filter(array_map('absint', $tagIds));
			if ($tagIds) wp_set_post_tags($pid, $tagIds, false);
		}

		/* ---- 付费：金额 / 积分 / 免费部分 ---- */
		$payAmount  = isset($_REQUEST['pay_amount']) ? (float)$_REQUEST['pay_amount'] : 0;
		$pointsPrice = isset($_REQUEST['points_price']) ? (int)$_REQUEST['points_price'] : 0;
		$payFree    = isset($_REQUEST['pay_free']) ? trim((string)wp_unslash($_REQUEST['pay_free'])) : '';
		if (($payAmount > 0 || $pointsPrice > 0) && $ptype !== 'shop') {
			$payMode = isset($_REQUEST['pay_mode']) ? sanitize_key($_REQUEST['pay_mode']) : 'money';
			$zb = array('pay_type' => '1', 'pay_modo' => ($payMode === 'points' ? 'points' : 'money'));
			if ($payMode === 'points') {
				$zb['points_price'] = max(0, $pointsPrice);
			} else {
				$zb['pay_price'] = round($payAmount, 2);
			}
			/* 免费可见部分：子比用 pay_free 存前段内容 */
			if ($payFree !== '') $zb['pay_free'] = wp_kses_post($payFree);
			update_post_meta($pid, 'posts_zibpay', $zb);
		}

		/* ---- 投票（bbs_type=vote）：选项存 bbs_vote meta ---- */
		if ($ptype === 'forum' && isset($_REQUEST['bbs_type']) && sanitize_key($_REQUEST['bbs_type']) === 'vote') {
			$opts = isset($_REQUEST['vote_options']) ? (array)$_REQUEST['vote_options'] : array();
			$clean = array();
			foreach ($opts as $op) {
				$op = sanitize_text_field(wp_unslash($op));
				if ($op !== '') $clean[] = $op;
			}
			$clean = array_slice($clean, 0, 20);
			if (count($clean) >= 2) {
				update_post_meta($pid, 'bbs_vote', array(
					'options' => $clean,
					'multiple' => !empty($_REQUEST['vote_multiple']) ? 1 : 0,
				));
			}
		}

		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach) && get_post_meta($attach, '_wp_attachment_metadata', true)) {
			set_post_thumbnail($pid, $attach); // App 上传的封面图
		}
		self::ok(array('id' => intval($pid), 'status' => $status, 'url' => get_permalink($pid)));
	}

}
