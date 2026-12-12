<?php
/**
 * 移动端社区面板 - AJAX 接口层
 * 固定返回 JSON：{"code":200,"msg":"success","data":[],"has_more":true,"total":0}
 * 权限、付费、VIP 判断全部调用子比原生函数，在接口层过滤标记。
 *
 * 接口清单：
 *  - mobile_community_get_list  (登录/游客) 资源列表：page, per_page, type, tax, min_price, max_price, in_stock
 *  - mobile_community_get_circles (登录/游客) 圈子板块配置 + 公告 + 首页标签
 *  - mobile_community_get_me    (登录/游客) 个人中心数据
 *  - mobile_community_get_msg   (登录/游客) 消息分类入口
 *  购物车加购直接调用子比原生 cart_add action（本插件不实现加购逻辑）。
 */
if (!defined('ABSPATH')) exit;

class MCP_Ajax {

	public static function init() {
		// 1/2. 资源列表：登录 + 游客
		add_action('wp_ajax_mobile_community_get_list', array(__CLASS__, 'get_list'));
		add_action('wp_ajax_nopriv_mobile_community_get_list', array(__CLASS__, 'get_list'));
		// 3. 圈子板块配置
		add_action('wp_ajax_mobile_community_get_circles', array(__CLASS__, 'get_circles'));
		add_action('wp_ajax_nopriv_mobile_community_get_circles', array(__CLASS__, 'get_circles'));
		// 辅助接口
		add_action('wp_ajax_mobile_community_get_me', array(__CLASS__, 'get_me'));
		add_action('wp_ajax_nopriv_mobile_community_get_me', array(__CLASS__, 'get_me'));
		add_action('wp_ajax_mobile_community_get_msg', array(__CLASS__, 'get_msg'));
		add_action('wp_ajax_nopriv_mobile_community_get_msg', array(__CLASS__, 'get_msg'));
		// 落叶社区 App 协议：用户资料（游客返回 logged=false，不报错）
		add_action('wp_ajax_mobile_community_get_user', array(__CLASS__, 'get_user'));
		add_action('wp_ajax_nopriv_mobile_community_get_user', array(__CLASS__, 'get_user'));
		// App 内置阅读器：帖子详情（正文/作者/互动数）
		add_action('wp_ajax_mobile_community_get_post', array(__CLASS__, 'get_post'));
		add_action('wp_ajax_nopriv_mobile_community_get_post', array(__CLASS__, 'get_post'));
		// 原生化补全：搜索/分类/评论/发帖/消息分类列表
		add_action('wp_ajax_mobile_community_get_cats', array(__CLASS__, 'get_cats'));
		add_action('wp_ajax_nopriv_mobile_community_get_cats', array(__CLASS__, 'get_cats'));
		add_action('wp_ajax_mobile_community_get_comments', array(__CLASS__, 'get_comments'));
		add_action('wp_ajax_nopriv_mobile_community_get_comments', array(__CLASS__, 'get_comments'));
		add_action('wp_ajax_mobile_community_add_comment', array(__CLASS__, 'add_comment'));
		add_action('wp_ajax_mobile_community_get_publish_meta', array(__CLASS__, 'get_publish_meta'));
		add_action('wp_ajax_mobile_community_get_orders', array(__CLASS__, 'get_orders'));
		add_action('wp_ajax_mobile_community_create_post', array(__CLASS__, 'create_post'));
		// 功能加强：点赞落库 / 图片上传 / 评论回复（get_comments 已含 parent）
		add_action('wp_ajax_mobile_community_like_post', array(__CLASS__, 'like_post'));
		add_action('wp_ajax_mobile_community_favorite_post', array(__CLASS__, 'favorite_post'));
		add_action('wp_ajax_mobile_community_follow_user', array(__CLASS__, 'follow_user'));
		// 子比原生能力补全：隐私 / 头像 / 签到 / 用户关系列表
		add_action('wp_ajax_mobile_community_set_privacy', array(__CLASS__, 'set_privacy'));
		add_action('wp_ajax_mobile_community_set_avatar', array(__CLASS__, 'set_avatar'));
		add_action('wp_ajax_mobile_community_checkin', array(__CLASS__, 'user_checkin'));
		add_action('wp_ajax_mobile_community_get_user_list', array(__CLASS__, 'get_user_list'));
		add_action('wp_ajax_mobile_community_get_forum_tabs', array(__CLASS__, 'get_forum_tabs'));
		add_action('wp_ajax_nopriv_mobile_community_get_forum_tabs', array(__CLASS__, 'get_forum_tabs'));
		add_action('wp_ajax_nopriv_mobile_community_like_post', array(__CLASS__, 'like_post'));
		add_action('wp_ajax_mobile_community_upload_image', array(__CLASS__, 'upload_image'));
		add_action('wp_ajax_mobile_community_update_post', array(__CLASS__, 'update_post'));
		add_action('wp_ajax_mobile_community_set_cover', array(__CLASS__, 'set_cover'));
		// 消息体系：真实发送私信 + 私信历史 + 未读数
		add_action('wp_ajax_mobile_community_send_msg', array(__CLASS__, 'send_msg'));
		add_action('wp_ajax_mobile_community_get_msg_history', array(__CLASS__, 'msg_history'));
		// App 内登录/登出：SPA 弹窗表单直连 wp_signon，不跳转 wp-login.php，不离开 App
		add_action('wp_ajax_nopriv_mobile_community_app_login', array(__CLASS__, 'app_login'));
		add_action('wp_ajax_mobile_community_app_login', array(__CLASS__, 'app_login'));
		add_action('wp_ajax_mobile_community_app_logout', array(__CLASS__, 'app_logout'));
		// 写操作 CSRF 令牌：静态 /app/ 入口无 PHP 注入，由前端启动时自取（nonce 非机密，标准 WP 做法）
		add_action('wp_ajax_mobile_community_get_nonce', array(__CLASS__, 'get_nonce'));
		add_action('wp_ajax_nopriv_mobile_community_get_nonce', array(__CLASS__, 'get_nonce'));
	}

	/* ---------------------------------------------------------------- 输出 */
	private static function ok($data = array(), $has_more = false, $total = 0) {
		$resp = array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => (bool)$has_more, 'total' => (int)$total);
		if (mcp_get_opt('debug')) $resp['debug'] = self::debug_info();
		MCP_Security::browser_cache_headers();
		wp_send_json($resp);
	}
	private static function err($msg, $code = 400) {
		$resp = array('code' => (int)$code, 'msg' => $msg, 'data' => array(), 'has_more' => false, 'total' => 0);
		if (mcp_get_opt('debug')) $resp['debug'] = self::debug_info();
		wp_send_json($resp);
	}
	private static $t0 = 0;
	private static function debug_info() {
		global $wpdb;
		return array(
			'time_ms'   => self::$t0 ? round((microtime(true) - self::$t0) * 1000, 1) : 0,
			'queries'   => isset($wpdb->num_queries) ? (int)$wpdb->num_queries : 0,
			'user_id'   => get_current_user_id(),
			'is_zibll'  => function_exists('_pz'),
			'cache_hit' => self::$cache_hit,
			'memory'    => round(memory_get_usage() / 1024),
		);
	}
	private static $cache_hit = false;

	/** 缓存命中标记（供 MCP_Security 输出 X-MCP-Cache 头） */
	public static function cache_hit() { return self::$cache_hit; }

	/** 写接口 nonce：App 在线模式由 app_shell 注入 window.MCM_NONCE 并随请求携带 */
	private static function verify_write_nonce() {
		if (!isset($_REQUEST['_mcp_nonce']) || !wp_verify_nonce($_REQUEST['_mcp_nonce'], 'mcp_write')) {
			self::err('安全校验失败，请刷新页面后重试', 403);
		}
	}

	/** 简易限流：同一 用户+IP 在 $window 秒内最多 $max 次（transient 实现，无需额外表） */
	private static function rate_limit($scope, $max, $window) {
		$uid = get_current_user_id();
		$ip  = isset($_SERVER['REMOTE_ADDR']) ? preg_replace('/[^0-9a-fA-F:.]/', '', (string)$_SERVER['REMOTE_ADDR']) : '0';
		$key = 'mcp_rl_' . md5($scope . '|' . $uid . '|' . $ip);
		$n   = intval(get_transient($key));
		if ($n >= $max) return false;
		set_transient($key, $n + 1, $window);
		return true;
	}

	/** 游客读接口：下发浏览器缓存头（登录用户不缓存） */
	/* 已迁至 MCP_Security::browser_cache_headers（保留兼容包装） */
	public static function browser_cache_headers() {
		if (headers_sent()) return;
		if (!is_user_logged_in()) header('Cache-Control: public, max-age=60');
		header('X-MCP-Cache: ' . (self::$cache_hit ? 'HIT' : 'MISS'));
	}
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
			's' => '', 'sort' => '',
		));
		$page    = max(1, absint($p['page']));
		$perPage = min(40, max(4, absint($p['per_page']) ?: $o['per_page']));
		$type    = in_array($p['type'], array('all', 'post', 'pay', 'shop', 'forum'), true) ? $p['type'] : 'all';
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
		/* 商城「热卖榜」按销量排（sales_volume meta） */
		$isSalesSort = (isset($p['sort']) && $p['sort'] === 'sales');
		/* 子比论坛栏目筛选：essence(精华) / vote(投票) / question(问答) */
		$bbsFilter = isset($_REQUEST['filter']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['filter']))) : array();
		$bbsType   = isset($_REQUEST['bbs_type']) ? array_filter(array_map('sanitize_key', explode(',', (string)$_REQUEST['bbs_type']))) : array();
		$minP    = $p['min_price'] !== '' && is_numeric($p['min_price']) ? (float)$p['min_price'] : null;
		$maxP    = $p['max_price'] !== '' && is_numeric($p['max_price']) ? (float)$p['max_price'] : null;
		$inStock = !empty($p['in_stock']);

		// ---- 缓存 key（仅游客/未个性化参数时启用，登录用户实时查）----
		/* 缓存对所有用户生效：列表基础数据与登录态无关（只有 unlocked/fav 是个性化的）。
		   原先排除登录用户，导致登录后每次首屏都要跑完整 WP_Query，线上 2.4 秒。 */
		$cacheable = $o['cache_on'] && !$inStock && $minP === null && $maxP === null && $kw === '';
		$ck = 'mcp_list_' . md5($type . '|' . $rawTax . '|' . $page . '|' . $perPage . '|' . $sort
			. '|' . implode(',', $bbsFilter) . '|' . implode(',', $bbsType));
		if ($cacheable && ($hit = get_transient($ck)) !== false) {
			self::$cache_hit = true;
			$rows = isset($hit['data']) ? $hit['data'] : array();
			/* 命中缓存后补个性化字段（付费解锁 / 是否已收藏），保证登录用户结果正确 */
			if (is_user_logged_in() && $rows) {
				$uid = get_current_user_id();
				$favIds = array_map('intval', (array)get_user_meta($uid, 'favorite-posts', true));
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
		$mine = isset($_REQUEST['mine']) ? sanitize_key($_REQUEST['mine']) : '';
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
			$ids = (array)get_user_meta($uid, $key, true);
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
		switch ($type) {
			case 'pay':
				// 子比实证：付费内容在 posts_zibpay meta
				$args['meta_query'] = array(array('key' => 'posts_zibpay', 'compare' => 'EXISTS'));
				break;
			case 'shop':
				$args['post_type'] = 'shop_product';
				// 价格区间/库存筛选：子比价格在 product_config.start_price（meta 层无法比较序列化，价格筛选在 PHP 层做；库存字段 product_config.stock_all 同理）
				break;
			case 'forum':
				// 子比 V9.2：论坛帖子独立 post type forum_post；tax 参数为版块 ID（plate_id meta）
				$args['post_type'] = apply_filters('mcp_forum_post_type', 'forum_post');
				if ($tax) $args['meta_query'] = array(array('key' => 'plate_id', 'value' => $tax));
				break;
			case 'post':
			case 'all':
			default:
				if ($type === 'all') $args['post_type'] = array('post', 'shop_product');
				if ($tax && taxonomy_exists('category')) $args['category__in'] = array($tax); // 文章分类
		}
		// App「关注」流：tax=follow 时按已关注作者过滤；子比关注函数存在则用之，否则诚实返回空（避免与推荐雷同）
		if ($rawTax === 'follow') {
			if (!is_user_logged_in()) { self::ok(array(), false, 0); return; }
			$followIds = array();
			if (function_exists('zib_get_user_follow_user_ids')) {
				$followIds = (array) zib_get_user_follow_user_ids(get_current_user_id());
			}
			$followIds = apply_filters('mcp_follow_user_ids', $followIds, get_current_user_id());
			$followIds = array_values(array_filter(array_map('intval', $followIds)));
			if (!$followIds) { self::ok(array(), false, 0); return; }
			$args['author__in'] = $followIds;
		} elseif (strpos($rawTax, 'user:') === 0) {
			// App「我的作品」：按作者 ID 真过滤（get_user 返回数字 id）
			$aid = absint(substr($rawTax, 5));
			if ($aid) $args['author__in'] = array($aid);
		}
		$args = apply_filters('mcp_list_args', $args, $type, $page, $perPage, $tax);

		$q = new WP_Query($args);
		if (function_exists('_prime_post_caches')) {
			_prime_post_caches(wp_list_pluck($q->posts, 'ID'), true, true); // 批量预热缩略图+meta，消除逐条查询
		}
		$items = array();
		foreach ($q->posts as $post) {
			$item = self::card_item($post, $type);
			if ($item === null) continue; // 接口层过滤（价格区间/库存不符合的商城商品丢弃）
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

	/**
	 * 单条卡片数据（子比字段实证）。
	 * 接口层过滤：
	 *  - 商城价格区间 / 库存筛选：不符合返回 null 丢弃
	 *  - 付费/VIP：调用子比原生 zibpay_is_paid() 标记 unlocked；卡片仍可见（详情页权限完全交给子比）
	 */
	private static function card_item($post, $type) {
		$id   = $post->ID;
		$type = $post->post_type === 'shop_product' ? 'shop' : 'post';
		$o    = mcp_get_opt();

		// ---- 付费字段（posts_zibpay：pay_type / pay_price / points_price / pay_modo / pay_limit）----
		$zb   = get_post_meta($id, 'posts_zibpay', true);
		$zb   = is_string($zb) ? maybe_unserialize($zb) : $zb;
		$payType  = is_array($zb) ? ($zb['pay_type'] ?? 'no') : 'no';
		$isPay    = ($payType && $payType !== 'no');
		$payLimit = is_array($zb) ? intval($zb['pay_limit'] ?? 0) : 0;
		$price = null; $priceUnit = 'money';
		if ($isPay) {
			if (($zb['pay_modo'] ?? '') === 'points') { $price = intval($zb['points_price'] ?? 0); $priceUnit = 'points'; }
			else { $f = round((float)($zb['pay_price'] ?? 0), 2); $price = $f > 0 ? $f : null; }
		}

		// ---- 子比原生付费权益判断（接口层核心）----
		$unlocked = null;
		if ($isPay && function_exists('zibpay_is_paid')) {
			$unlocked = zibpay_is_paid($id, get_current_user_id()) ? 1 : 0; // 子比原生：当前用户是否已具备付费权益
		}

		// ---- 商城字段 ----
		$sales = 0; $stock = ''; $stockNum = null;
		if ($type === 'shop') {
			if (function_exists('zib_shop_get_product_display_price')) {
				$f = round((float)zib_shop_get_product_display_price($id), 2);
				$price = $f > 0 ? $f : $price;
			} else {
				$pc = maybe_unserialize(get_post_meta($id, 'product_config', true));
				if (is_array($pc) && !empty($pc['start_price'])) $price = round((float)$pc['start_price'], 2);
			}
			$sales = intval(get_post_meta($id, 'sales_volume', true));
			$pc2   = maybe_unserialize(get_post_meta($id, 'product_config', true));
			if (is_array($pc2)) {
				$stock = isset($pc2['stock_all']) ? $pc2['stock_all'] : (isset($pc2['stock_opts']) ? $pc2['stock_opts'] : '');
				if (is_numeric($stock)) $stockNum = (float)$stock;
			}
		} else {
			$sales = intval(get_post_meta($id, $o['sale_meta_key'], true));
		}

		// ---- PHP 层筛选：价格区间 / 库存（仅商城）----
		$minP = isset($_REQUEST['min_price']) && $_REQUEST['min_price'] !== '' && is_numeric($_REQUEST['min_price']) ? (float)$_REQUEST['min_price'] : null;
		$maxP = isset($_REQUEST['max_price']) && $_REQUEST['max_price'] !== '' && is_numeric($_REQUEST['max_price']) ? (float)$_REQUEST['max_price'] : null;
		$inStock = !empty($_REQUEST['in_stock']);
		if ($type === 'shop') {
			if ($minP !== null && ($price === null || $price < $minP)) return null;
			if ($maxP !== null && ($price === null || $price > $maxP)) return null;
			if ($inStock && ($stockNum === null || $stockNum <= 0)) return null;
		}

		// ---- 分类 / 浏览量（子比 views meta）----
		$cat = ''; $catId = 0;
		$terms = get_the_terms($id, $type === 'shop' ? 'shop_cat' : 'category');
		if ($terms && !is_wp_error($terms)) { $cat = $terms[0]->name; $catId = $terms[0]->term_id; }

		$thumb = get_the_post_thumbnail_url($id, 'medium');

		// ---- App 协议扩展字段：瀑布流卡片（作者 / 等级 / 点赞 / 摘要 / 大图）----
		$author_id = (int)$post->post_author;
		$author    = $author_id ? get_userdata($author_id) : null;
		$lv        = $author_id ? (int)get_user_meta($author_id, 'level', true) : 1;
		if ($lv < 1 || $lv > 6) $lv = 1;

		return array(
			'id'        => $id,
			'type'      => $type,
			'title'     => get_the_title($post),
			'url'       => get_permalink($post),
			'thumb'     => $thumb ?: '',
			'cat'       => $cat,
			'cat_id'    => $catId,
			'views'     => intval(get_post_meta($id, 'views', true)), // 子比浏览量 meta
			'pay'       => ($type === 'shop' && $price !== null) ? 1 : ($isPay ? 1 : 0),
			'price'     => $price,
			'priceUnit' => $priceUnit, // money | points
			'vip'       => $payLimit > 0 ? 1 : 0, // 会员专属（pay_limit，与子比列表页判定一致）
			'unlocked'  => $unlocked, // 子比原生 zibpay_is_paid 结果：1 已购/免费可见，0 未购买，null 无付费
			'sales'     => $sales,
			'stock'     => is_numeric($stock) ? intval($stock) : -1, // -1 表示非数字库存（规格类商品）
			'time'      => get_the_time('Y-m-d', $post),
			// ---- App 协议字段 ----
			'desc'         => wp_trim_words(wp_strip_all_tags(get_the_excerpt($post)), 40, '…'),
			/* 论坛帖：所属版块（子比 plate_id → 版块 post），列表要显示版块按钮 */
			'plate_id'     => ($post->post_type === 'forum_post' && ($_pl = intval(get_post_meta($id, 'plate_id', true))))
				? $_pl : 0,
			'plate_name'   => ($post->post_type === 'forum_post' && ($_pl2 = intval(get_post_meta($id, 'plate_id', true))) && ($_po = get_post($_pl2)))
				? $_po->post_title : '',
			/* 论坛帖：话题（子比 topic 术语）与图片组张数，供列表富卡片使用 */
			'topic'        => ($post->post_type === 'forum_post' && taxonomy_exists('forum_topic'))
				? (function ($p2, $i2) { $t = get_the_terms($i2, 'forum_topic'); return (is_array($t) && $t) ? $t[0]->name : ''; })($post, $id) : '',
			'imgCount'     => ($post->post_type === 'forum_post')
				? count((array)preg_match_all('/<img[^>]+src=/i', (string)$post->post_content)) : 0,
			'cover'        => get_the_post_thumbnail_url($id, 'large') ?: ($thumb ?: ''),
			'avatar'       => $author ? get_avatar_url($author_id, array('size' => 48)) : '',
			'user'         => $author ? $author->display_name : '',
			'lv_num'       => $lv,
			'likes'        => intval(get_post_meta($id, 'like', true)), // 子比点赞 meta：like
		);
	}

	/* ================================================================ 3. 圈子板块配置 */
	public static function get_circles() {
		self::$t0 = microtime(true);
		$o = mcp_get_opt();

		/* 配置缓存：对所有用户生效（板块/标签/公告/频道都是站点级配置，与登录态无关）。
		   原先只缓存游客，导致登录用户每次都要重查全部分类+版块+商城分类，
		   实测线上要 5 秒 —— 移动端等不到就报「网络异常」。
		   个性化字段（isLogin / cartNonce / postUrl）在命中缓存后单独补上。 */
		$ck = 'mcp_circles_cfg';
		if (!empty($o['cache_on'])) {
			$hit = get_transient($ck);
			if (is_array($hit)) {
				self::$cache_hit = true;
				// 覆盖实时字段，保证登录态与 nonce 正确
				$hit['isLogin']   = is_user_logged_in();
				$hit['cartNonce'] = is_user_logged_in() ? wp_create_nonce('cart_add') : '';
				$hit['postUrl']   = (is_user_logged_in() && self::can_contribute()) ? $hit['postUrl'] : '';
				self::ok($hit);
				return;
			}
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
					'count' => 0,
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
		/* 有内容的分类排前面并限制数量：站点分类可能上百个，全部平铺会把页面撑爆 */
		$withCount = array(); $noCount = array();
		foreach ($boards as $b) {
			if (intval($b['count'] ?? 0) > 0) $withCount[] = $b; else $noCount[] = $b;
		}
		$boards = array_slice(array_merge($withCount, $noCount), 0, 24);

		// 公告（后台开关 + 内容）
		$notice = null;
		if (!empty($o['notice_on']) && !empty($o['notice_content'])) {
			$notice = array('text' => wp_strip_all_tags($o['notice_content']), 'url' => $o['notice_url'] ?: '');
		}

		// 首页顶部标签
		$homeTabs = array();
		foreach (array('all' => '全部', 'post' => '文章', 'pay' => '付费', 'shop' => '商城', 'forum' => '论坛') as $k => $l) {
			if (!empty($o['home_page_tabs'][$k])) $homeTabs[] = array('id' => $k, 'name' => $l);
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
			);
			$circles[] = $one;
			$groups[$kind][] = $one;
			$bi++;
		}
		$banner = array();
		if ($notice) $banner[] = array('img' => '', 'text' => $notice['text'], 'url' => $notice['url']);

		$payload = array(
			'tabs'        => $tabs,
			'boards'      => $boards,
			'notice'      => $notice,
			'banner'      => $banner,
			'circles'     => $circles,          // 合并列表（向后兼容）
			'channels'    => self::channels_payload($o),  // DIY 频道：前端据此渲染底部 Tab 与页面
			'shopSlides'  => ($o['shop_banner_on'] ?? 1) ? self::shop_slides_payload($o) : array(),
			'shopNav'     => self::shop_nav_payload($o),
			'shopBannerOn'=> (bool)($o['shop_banner_on'] ?? 1),
			'circleGroups'=> $groups,           // 分组：post / forum / shop 互不混淆
			'homeTabs'    => $homeTabs,
			'homeTabsOn'  => (bool)$o['home_tabs'],
			'gap'         => intval($o['gap']),
			'lazy'        => (bool)$o['lazy'],
			'pullRefresh' => (bool)$o['pull_refresh'],
			'placeholder' => $o['placeholder'] ?: '',
			'postUrl'     => $postUrl,
			'cartNonce'   => is_user_logged_in() ? wp_create_nonce('cart_add') : '', // 子比原生 cart_add nonce
			'msgUrl'      => function_exists('zibmsg_get_conter_url') ? zibmsg_get_conter_url('') : ($o['msg_page_id'] ? (get_permalink($o['msg_page_id']) ?: '') : ''),
			'isLogin'     => is_user_logged_in(),
			'loginUrl'    => wp_login_url(mcp_current_url()),
			'regUrl'      => wp_registration_url(),
		);
		if (!empty($GLOBALS['__mcp_circles_need_cache'])) {
			set_transient('mcp_circles_cfg', $payload, 10 * MINUTE_IN_SECONDS);
			unset($GLOBALS['__mcp_circles_need_cache']);
		}
		self::ok($payload);
	}

	/** 保存面板设置时清掉配置缓存（后台改动即时生效） */
	public static function flush_circles_cache() {
		delete_transient('mcp_circles_cfg');
	}

	/** 子比原生投稿权限判断：函数存在用原生，否则按 WP edit_posts 兜底 */
	private static function can_contribute() {
		if (function_exists('zib_bbs_current_user_can')) {
			return zib_bbs_current_user_can('posts_create'); // 子比原生 BBS 权限体系
		}
		return current_user_can('edit_posts');
	}

	/* ================================================================ 个人中心 */
	public static function get_me() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$u = wp_get_current_user();
		$uid = $u->ID;
		$posts_c = wp_count_posts('post');
		$comments = wp_count_comments();

		// 子比原生统计（存在才调用）：余额 / 积分 / VIP 等级
		$balance = function_exists('zibpay_get_user_balance') ? zibpay_get_user_balance($uid) : null;
		$points  = function_exists('zibpay_get_user_points') ? zibpay_get_user_points($uid) : null;
		$vipName = function_exists('zib_get_user_vip_level') ? zib_get_user_vip_level($uid) : '';

		$stats = array(
			array('name' => '发布', 'n' => intval($posts_c->publish)),
			array('name' => '评论', 'n' => intval($comments->approved)),
		);
		if ($balance !== null) $stats[] = array('name' => '余额', 'n' => $balance);
		if ($points !== null)  $stats[] = array('name' => '积分', 'n' => $points);
		$stats = apply_filters('mcp_me_stats', $stats, $uid); // 收藏/粉丝/订单/下载次数可由扩展 filter 补充

		// 标签切换入口：全部跳子比原生
		$switches = array();
		if (function_exists('zib_get_user_home_url')) {
			$switches[] = array('name' => '我的作品', 'url' => zib_get_user_home_url($uid, array('tab' => 'post')));
			$switches[] = array('name' => '我的收藏', 'url' => zib_get_user_home_url($uid, array('tab' => 'favorite')));
		}
		if (function_exists('zib_get_user_center_url')) {
			$switches[] = array('name' => '我的订单', 'url' => zib_get_user_center_url('order'));
			$switches[] = array('name' => 'VIP 会员', 'url' => zib_get_user_center_url('vip'));
			$switches[] = array('name' => '我的余额', 'url' => zib_get_user_center_url('balance'));
		}
		$switches = apply_filters('mcp_me_switches', $switches, $uid);

		self::ok(array(
			'name'     => $u->display_name,
			'avatar'   => get_avatar_url($uid, array('size' => 96)),
			'vipName'  => $vipName,
			'stats'    => $stats,
			'switches' => $switches,
			'centerUrl'=> function_exists('zib_get_user_center_url') ? zib_get_user_center_url() : '',
			'logoutUrl'=> wp_logout_url(home_url('/')),
		));
	}

	/* ================================================================ 消息 */
	public static function get_msg() {
		self::$t0 = microtime(true);
		$uid = get_current_user_id();

		// 游客：返回空列表 + isLogin=false（App 端展示空状态/登录引导），不再报 401
		if (!$uid) {
			self::ok(array('cats' => array(), 'chats' => array(), 'isLogin' => false, 'total' => 0));
		}
		$cats = array();

		// 子比原生消息体系（V9.2）：虚拟页路由 + 分类未读数
		if (function_exists('zibmsg_get_conter_url')) {
			$counts = function_exists('zibmsg_get_user_new_msg_counts') ? (array)zibmsg_get_user_new_msg_counts($uid) : array();
			foreach (array('posts' => '内容互动', 'like' => '赞和关注', 'system' => '系统/订单', 'private' => '私信') as $k => $n) {
				$cats[] = array('name' => $n, 'count' => intval($counts[$k] ?? 0), 'url' => zibmsg_get_conter_url($k));
			}
		} else {
			$pageUrl = mcp_get_opt('msg_page_id') ? get_permalink(mcp_get_opt('msg_page_id')) : '';
			if ($pageUrl) $cats[] = array('name' => '站内消息', 'count' => 0, 'url' => $pageUrl);
		}
		$cats[] = array('name' => '评论互动', 'count' => 0, 'url' => admin_url('edit-comments.php'));
		$cats = apply_filters('mcp_msg_cats', $cats, $uid);

		// App 原生消息分类列表：cat=posts|like|system|private → 子比 zib_message 对应类型
		$msgCat = trim((string)($_REQUEST['cat'] ?? ''));
		if ($msgCat !== '' && in_array($msgCat, array('posts', 'like', 'system', 'private'), true)) {
			self::ok(array(
				'cat'       => $msgCat,
				'items'     => self::msg_rows($uid, $msgCat),
				'unread'    => self::msg_unread($uid, $msgCat),
				'isLogin'   => true,
				'total'     => 0,
			));
		}

		// App 协议：私聊会话列表（读子比 zib_message 表 type=private）
		$chats = self::private_chats($uid);

		self::ok(array('cats' => $cats, 'chats' => $chats, 'isLogin' => true, 'total' => intval($cats[0]['count'] ?? 0)));
	}

	/**
	 * 私聊会话列表（App 协议）。
	 * 数据源：子比站内消息表 wp_zib_message（type=private）。
	 * 按「对方用户」去重，取最近一条作预览；主题消息模块未启用时返回空数组。
	 */
	private static function private_chats($uid) {
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		// 注意：表名里的下划线在 LIKE 中是通配符，必须转义，否则会误匹配同名表
		$like = str_replace('_', '\\_', $table);
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $like)) !== $table) return array();

		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, send_user, receive_user, content, create_time
			 FROM {$table}
			 WHERE type = 'private' AND (send_user = %d OR receive_user LIKE %s)
			 ORDER BY create_time DESC, id DESC
			 LIMIT 200",
			$uid,
			'%"' . $uid . '"%'
		));

		$seen = array();
		$chats = array();
		foreach ((array)$rows as $r) {
			$send  = intval($r->send_user);
			$other = ($send === intval($uid)) ? self::extract_receive_uid($r->receive_user, $uid) : $send;
			if (!$other || $other === intval($uid) || isset($seen[$other])) continue;
			$seen[$other] = true;

			$u = get_userdata($other);
			if (!$u) continue;

			$lv = (int)get_user_meta($other, 'level', true);
			if ($lv < 1 || $lv > 6) $lv = 1;

			$ts = $r->create_time ? strtotime($r->create_time) : 0;
			$time = $ts ? (date('Ymd') === date('Ymd', $ts) ? date('H:i', $ts) : mysql2date('m/d H:i', $r->create_time)) : '';

			$chats[] = array(
				'id'      => $other,
				'name'    => $u->display_name,
				'avatar'  => get_avatar_url($other, array('size' => 96)),
				'lv'      => $lv,
				'online'  => false, // 子比无可靠在线状态，预留字段
				'preview' => wp_strip_all_tags(wp_trim_words($r->content, 30, '…')),
				'time'    => $time,
				'url'     => function_exists('zibmsg_get_conter_url') ? zibmsg_get_conter_url('private') : '',
			);
			if (count($chats) >= 20) break;
		}
		return apply_filters('mcp_msg_chats', $chats, $uid);
	}

	/** 消息分类行（App 原生列表数据源） */
	private static function msg_rows($uid, $cat) {
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) return array();
		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, title, content, create_time FROM {$table}
			  WHERE type = %s AND (send_user = %d OR receive_user LIKE %s)
			  ORDER BY create_time DESC, id DESC LIMIT 30",
			$cat, $uid, '%"' . $uid . '"%'
		));
		$items = array();
		foreach ((array)$rows as $r) {
			$title = wp_strip_all_tags($r->title);
			$content = wp_strip_all_tags($r->content);
			$link   = self::msg_link($r);
			$postId = $link ? (int)url_to_postid($link) : 0;
			$items[] = array(
				'id'      => intval($r->id),
				'title'   => $title ? wp_trim_words($title, 30, '…') : '新消息',
				'preview' => wp_trim_words($content, 50, '…'),
				'time'    => $r->create_time ? mysql2date('m/d H:i', $r->create_time) : '',
				'link'    => $link,
				'post_id' => $postId,   // >0 时前端直接打开 App 内阅读器，不跳网页
			);
		}
		return apply_filters('mcp_msg_rows', $items, $uid, $cat);
	}

	/** 未读消息数（子比 zibmsg_get_user_msg_count） */
	private static function msg_unread($uid, $cat) {
		if (function_exists('zibmsg_get_user_msg_count')) {
			return intval(zibmsg_get_user_msg_count($uid, $cat));
		}
		return 0;
	}

	/** 消息跳转链接：从内容里的 URL 提取首个链接 */
	private static function msg_link($row) {
		if (!empty($row->content) && preg_match('#https?://[^\s"\'<>]+#', wp_strip_all_tags($row->content, true), $m)) {
			return esc_url_raw(trim($m[0]));
		}
		return '';
	}

	/* ================================================================ 写操作 nonce（静态入口自取） */
	public static function get_nonce() {
		$data = array('nonce' => wp_create_nonce('mcp_write'));
		if (class_exists('MCP_Security')) MCP_Security::browser_cache_headers();
		wp_send_json(array('code' => 200, 'msg' => 'success', 'data' => $data, 'has_more' => false, 'total' => 0));
	}

	/* ================================================================ App 消息：发送私信（接子比 ZibMsg） */
	public static function send_msg() {
		self::require_feat('feat_dm', '私信');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('msg', 30, 60)) self::err('发送太频繁，请稍后再试', 429);
		$to   = absint($_REQUEST['to'] ?? 0);
		$text = trim((string)wp_kses($_REQUEST['content'] ?? '', array()));
		if (!$to || $text === '') self::err('消息内容不能为空', 400);
		if ($to === get_current_user_id()) self::err('不能给自己发私信', 400);
		if (!get_userdata($to)) self::err('接收用户不存在', 404);

		// 子比原生消息类（写入 wp_zib_message，type=private）
		if (class_exists('ZibMsg')) {
			$ok = ZibMsg::add(array(
				'send_user'    => get_current_user_id(),
				'receive_user' => $to,
				'type'         => 'private',
				'title'        => '',
				'content'      => $text,
			));
			if (is_wp_error($ok)) self::err($ok->get_error_message(), 400);
		} else {
			self::err('站点未启用子比私信模块', 500);
		}
		self::ok(array('sent' => true, 'time' => current_time('mysql')));
	}

	/* ================================================================ App 消息：与某人的私信历史 */
	public static function msg_history() {
		self::$t0 = microtime(true);
		$uid = get_current_user_id();
		if (!$uid) self::err('请先登录', 401);
		$peer = absint($_REQUEST['peer'] ?? 0);
		if (!$peer) self::err('缺少会话对象', 400);
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) {
			self::ok(array('items' => array()));
		}
		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, send_user, content, create_time, readed_user FROM {$table}
			  WHERE type = 'private' AND (send_user = %d OR receive_user LIKE %s)
			  ORDER BY create_time ASC, id ASC LIMIT 200",
			$uid, '%"' . $uid . '"%'
		));
		$items = array();
		foreach ((array)$rows as $r) {
			$sender = intval($r->send_user);
			$is_me = ($sender === $uid);
			$peer_id = $is_me ? $peer : $sender;
			// 只保留双方之间的会话
			if (!$is_me && $peer_id !== $peer) continue;
			$readed = (string)$r->readed_user;
			$items[] = array(
				'id'      => intval($r->id),
				'me'      => $is_me,
				'peer'    => $peer_id,
				'content' => wp_strip_all_tags($r->content),
				'time'    => $r->create_time ? mysql2date('Y-m-d H:i', $r->create_time) : '',
				'read'    => $is_me ? (strpos($readed, '"' . $peer . '"') !== false) : true,
			);
		}
		self::ok(array('items' => $items, 'peer' => $peer));
	}

	/** receive_user 为序列化数组/纯 ID，提取第一个非本人用户 ID */
	private static function extract_receive_uid($raw, $self_uid) {
		if (is_numeric($raw)) return intval($raw);
		$arr = maybe_unserialize($raw);
		if (is_array($arr)) {
			foreach ($arr as $v) {
				$v = intval($v);
				if ($v && $v !== intval($self_uid)) return $v;
			}
			return 0;
		}
		if (preg_match_all('/(\d+)/', (string)$raw, $m)) {
			foreach ($m[1] as $v) { $v = intval($v); if ($v && $v !== intval($self_uid)) return $v; }
		}
		return 0;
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
		$lv        = $author_id ? (int)get_user_meta($author_id, 'level', true) : 1;
		if ($lv < 1 || $lv > 6) $lv = 1;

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
			$specs = array();
			if (!empty($pcfg['stock_opts']) && is_array($pcfg['stock_opts'])) {
				foreach ($pcfg['stock_opts'] as $sk => $sv) {
					$specs[] = array('name' => (string)$sk, 'stock' => intval($sv));
				}
			}
			/* 商品图集（小红书式大图轮播）：封面 + 相册 meta + 正文内图 */
			$gallery = array();
			$coverUrl = get_the_post_thumbnail_url($pid, 'large');
			if ($coverUrl) $gallery[] = $coverUrl;
			$galMeta = get_post_meta($pid, 'gallery', true);
			if (is_array($galMeta)) {
				foreach ($galMeta as $gid) {
					$u = wp_get_attachment_image_url((int)$gid, 'large');
					if ($u) $gallery[] = $u;
				}
			}
			if (preg_match_all('/<img[^>]+src=["\']([^"\']+)["\']/i', (string)$post->post_content, $mm2)) {
				foreach (array_slice($mm2[1], 0, 6) as $u) $gallery[] = $u;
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
			);
		}

		/* 论坛帖专属字段（post_type=forum_post）：版块、类型、精华、投票 */
		$isForum = ($post->post_type === 'forum_post');
		$fPlate  = $isForum ? intval(get_post_meta($pid, 'plate_id', true)) : 0;
		$fType   = $isForum ? (string)get_post_meta($pid, 'bbs_type', true) : '';
		$fEssence= $isForum ? (int)get_post_meta($pid, 'essence', true) : 0;
		$fVote   = $isForum ? get_post_meta($pid, 'vote', true) : null;
		$fPlateName = '';
		if ($fPlate) {
			$pl = get_post($fPlate);
			if ($pl) $fPlateName = $pl->post_title;
		}

		self::ok(array(
			'id'       => $pid,
			'type'     => $isShop ? 'shop_product' : ($isForum ? 'forum_post' : 'post'),
			'shop'     => $shopInfo,
			'forum'    => $isForum ? array(
				'plate_id'   => $fPlate,
				'plate_name' => $fPlateName,
				'bbs_type'   => $fType,      // question=问答 / vote=投票 / 空=普通
				'essence'    => $fEssence,
				'vote'       => is_array($fVote) ? $fVote : null,
			) : null,
			'title'    => get_the_title($post),
			'url'      => get_permalink($post),
			'author_id'=> $author_id,
			'user'     => $author ? $author->display_name : '',
			'avatar'   => $author ? get_avatar_url($author_id, array('size' => 96)) : '',
			'lv'       => $lv,
			'time'     => get_the_time('Y-m-d H:i', $post),
			'views'    => intval(get_post_meta($pid, 'views', true)),
			'likes'    => intval(get_post_meta($pid, 'like', true)),
			'fav'      => self::fav_count($pid),
			'cover'    => get_the_post_thumbnail_url($pid, 'large') ?: '',
			'comments' => intval(get_comments_number($pid)),
			'content'  => $content,
			'can_edit' => (int)(current_user_can('edit_post', $pid) || (is_user_logged_in() && get_current_user_id() === $author_id)),
			'cat_id'   => (int)($cats[0] ?? 0),
			'pay'      => $hasPay ? 1 : 0,
			'unlocked' => (int)$unlocked,
			'price'    => $payPrice,
			'price_unit' => $priceUnit,
			'vip'      => $isVip,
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
		$cat = absint($_REQUEST['cat'] ?? 0);
		if ($title === '' || $content === '') self::err('标题和正文不能为空', 400);

		$upd = wp_update_post(array(
			'ID'           => $pid,
			'post_title'   => $title,
			'post_content' => $content,
		), true);
		if (is_wp_error($upd)) self::err($upd->get_error_message(), 400);
		if ($cat) wp_set_post_categories($pid, array($cat));
		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach)) set_post_thumbnail($pid, $attach);
		self::ok(array('id' => $pid, 'url' => get_permalink($pid), 'updated' => true));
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
		if (!$allowed) $allowed = array('post');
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
			'user'  => array('id' => get_current_user_id(), 'name' => wp_get_current_user()->display_name),
			'limits' => array('title_max' => 80, 'rate' => '每小时 3 篇'),
		)));
	}

	/* ================================================================ App 原生化：评论列表 / 发表评论 */
	public static function get_comments() {
		self::$t0 = microtime(true);
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少帖子 ID', 400);
		$num = min(50, max(5, absint($_REQUEST['number'] ?? 30)));
		$rows = get_comments(array('post_id' => $pid, 'status' => 'approve', 'number' => $num));
		$items = array();
		foreach ((array)$rows as $c) {
			$items[] = array(
				'id' => intval($c->comment_ID),
				'parent' => intval($c->comment_parent),
				'user' => $c->comment_author,
				'avatar' => get_avatar_url($c->comment_author_email, array('size' => 64)),
				'content' => wp_strip_all_tags($c->comment_content),
				'time' => mysql2date('Y-m-d H:i', $c->comment_date),
			);
		}
		self::ok(array('items' => $items, 'total' => intval(get_comments_number($pid))));
	}

	public static function add_comment() {
		self::require_feat('feat_comment', '评论');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('comment', 5, 60)) self::err('评论太频繁，稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$text = trim((string)wp_kses($_REQUEST['content'] ?? '', array()));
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

	/** 收藏数：子比收藏 meta（zib_collect / favorite），兼容多键名 */
	private static function fav_count($pid) {
		foreach (array('zib_collect', 'favorite', 'favorites', 'collect') as $k) {
			$v = get_post_meta($pid, $k, true);
			if ($v !== '' && $v !== false) return intval(is_array($v) ? count($v) : $v);
		}
		return 0;
	}

	/* ================================================================ App 功能：设置个人页背景图（用户自由设置） */
	public static function set_cover() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		$url = trim((string)($_REQUEST['url'] ?? ''));
		if ($url === '') {
			delete_user_meta(get_current_user_id(), 'mcp_cover');
			self::ok(array('cover' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('背景图地址无效', 400);
		update_user_meta(get_current_user_id(), 'mcp_cover', $url);
		self::ok(array('cover' => $url));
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
	 * 论坛首页栏目：直接读子比主题的 bbs_home_tab 配置，
	 * 与网站 /论坛 页面的 Tab 完全一致（含跟随/综合/版块/热门/精华/问答/投票/最新回复）。
	 */
	public static function get_forum_tabs() {
		self::$t0 = microtime(true);
		$tabs = array();
		if (function_exists('_pz')) {
			$cfg = _pz('bbs_home_tab', array());
			if (!is_array($cfg)) $cfg = array();
			// ① 固定栏目：follow / synthesis / plate
			foreach (array('follow' => '关注', 'synthesis' => '综合', 'plate' => '版块') as $k => $defaultTitle) {
				if (!empty($cfg[$k])) {
					$tabs[] = array(
						'key'   => $k,
						'title' => !empty($cfg[$k]['title']) ? $cfg[$k]['title'] : $defaultTitle,
						'type'  => $k,
					);
				}
			}
			// ② 可排序子栏目：tabs[]（热门/精华/问答/投票/最新回复…）
			if (!empty($cfg['tabs']) && is_array($cfg['tabs'])) {
				foreach ($cfg['tabs'] as $i => $t) {
					if (!is_array($t)) continue;
					$tabs[] = array(
						'key'      => 'tab' . ($i + 1),
						'title'    => isset($t['title']) ? (string)$t['title'] : ('栏目' . ($i + 1)),
						'type'     => 'posts',
						'style'    => isset($t['style']) ? (string)$t['style'] : 'detail',
						'orderby'  => isset($t['orderby']) ? (string)$t['orderby'] : 'modified',
						'filter'   => isset($t['filter']) && is_array($t['filter']) ? array_values($t['filter']) : array(),
						'bbs_type' => isset($t['bbs_type']) && is_array($t['bbs_type']) ? array_values($t['bbs_type']) : array(),
					);
				}
			}
		}
		// 主题未启用论坛时给最小可用集合，避免前端空
		if (!$tabs) {
			$tabs = array(
				array('key' => 'synthesis', 'title' => '综合', 'type' => 'synthesis'),
				array('key' => 'posts', 'title' => '最新', 'type' => 'posts', 'orderby' => 'modified', 'filter' => array(), 'bbs_type' => array()),
			);
		}
		$active = function_exists('_pz') ? intval(_pz('bbs_home_tab_active_index', 1)) : 1;
		self::ok(array('tabs' => $tabs, 'activeIndex' => $active, 'enabled' => (bool)(function_exists('_pz') ? _pz('bbs_s', true) : false)));
	}

	/**
	 * 商城轮播：插件后台配了就用插件的；没配则读子比主题「幻灯片」小工具（跟随主题）。
	 */
	public static function shop_slides_payload($o) {
		$out = array();
		// ① 插件独立配置优先
		if (!empty($o['shop_slides']) && is_array($o['shop_slides'])) {
			foreach ($o['shop_slides'] as $r) {
				$img = isset($r['img']) ? $r['img'] : '';
				if (is_array($img)) $img = isset($img['url']) ? $img['url'] : '';
				if (!$img) continue;
				$out[] = array('img' => $img, 'text' => $r['title'] ?? '', 'url' => $r['url'] ?? '');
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
						'img'  => $sl['link'],
						'text' => isset($sl['title']) ? $sl['title'] : '',
						'url'  => isset($sl['url']) ? $sl['url'] : '',
					);
				}
				if ($out) break;   // 用第一个有内容的幻灯片实例
			}
		}
		return $out;
	}

	/** 我的订单：读子比 zib_order 表（App 内展示，不跳网页） */
	public static function get_orders() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		global $wpdb;
		$uid = get_current_user_id();
		$table = $wpdb->prefix . 'zib_order';
		$rows = array();
		// 表不存在时优雅返回空列表（站点未启用商城）
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) === $table) {
			$list = $wpdb->get_results($wpdb->prepare(
				"SELECT * FROM `{$table}` WHERE user_id = %d ORDER BY id DESC LIMIT 40", $uid
			), ARRAY_A);
			$statusMap = array(
				'wait_pay' => '待付款', 'payed' => '已付款', 'wait_send' => '待发货',
				'sended' => '已发货', 'finished' => '已完成', 'closed' => '已关闭', 'refund' => '已退款',
			);
			foreach ((array)$list as $r) {
				$pid = intval($r['post_id'] ?? 0);
				$st  = isset($r['status']) ? (string)$r['status'] : '';
				$rows[] = array(
					'id'          => intval($r['id'] ?? 0),
					'order_num'   => (string)($r['order_num'] ?? ($r['id'] ?? '')),
					'post_id'     => $pid,
					'title'       => $pid ? get_the_title($pid) : '',
					'thumb'       => $pid ? (get_the_post_thumbnail_url($pid, 'medium') ?: '') : '',
					'count'       => intval($r['count'] ?? 1),
					'price'       => (string)($r['price'] ?? ''),
					'status'      => $st,
					'status_text' => isset($statusMap[$st]) ? $statusMap[$st] : $st,
					'time'        => !empty($r['create_time']) ? date('Y-m-d H:i', strtotime($r['create_time'])) : '',
				);
			}
		}
		self::ok(array('items' => $rows, 'total' => count($rows)));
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

		/* 有效频道太少（未配置 / 全被剔除）→ 用默认五频道，保证 App 永远可用 */
		if (count($clean) < 2) $clean = $defaults;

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

		/* 兜底：必须有「我的」入口，否则用户进不去个人中心 */
		$hasMe = false;
		foreach ($out as $c) if ($c['type'] === 'me') $hasMe = true;
		if (!$hasMe) $out[] = array('key' => 'me', 'name' => '我的', 'icon' => 'user', 'type' => 'me', 'tax' => 0, 'sort' => 99);

		return $out;
	}

	/**
	 * 功能开关守卫：后台关闭某项时，接口直接拒绝（不是只在前端藏按钮）。
	 * $feat 与 mcp_defaults() 的 feat_* 键一一对应。
	 */
	private static function require_feat($feat, $label) {
		$o = mcp_get_opt();
		if (empty($o[$feat])) self::err('站点已关闭' . $label, 403);
	}

	/* ================================================================ 子比原生：资料隐私（privacy user meta） */
	public static function set_privacy() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('privacy', 20, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		// 子比 privacy meta 结构：array('hide_list'=>1,'hide_follow'=>1,...)
		$old = (array)get_user_meta($uid, 'privacy', true);
		$new = is_array($old) ? $old : array();
		// 允许的字段白名单
		$allow = array('hide_list', 'hide_follow', 'hide_like', 'hide_favorite', 'hide_message', 'hide_privacy');
		foreach ($allow as $k) {
			if (isset($_REQUEST[$k])) $new[$k] = intval($_REQUEST[$k]) ? 1 : 0;
		}
		update_user_meta($uid, 'privacy', $new);
		self::ok(array('privacy' => $new));
	}

	/* ================================================================ 子比原生：自定义头像（custom_avatar meta） */
	public static function set_avatar() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('avatar', 10, 60)) self::err('操作太快，稍后再试', 429);
		$url = trim((string)($_REQUEST['url'] ?? ''));
		$uid = get_current_user_id();
		if ($url === '') {
			delete_user_meta($uid, 'custom_avatar');
			delete_user_meta($uid, 'custom_avatar_id');
			self::ok(array('avatar' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('头像地址无效', 400);
		// 必须是本站上传的附件，避免外链盗链
		$att = attachment_url_to_postid($url);
		if (!$att || !get_post($att)) self::err('请先在站内上传图片', 400);
		update_user_meta($uid, 'custom_avatar', $url);
		update_user_meta($uid, 'custom_avatar_id', $att);
		self::ok(array('avatar' => $url));
	}

	/* ================================================================ 子比原生：签到（直接调 zib_user_checkin，积分与钩子全部生效） */
	public static function user_checkin() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('checkin', 5, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		if (!function_exists('zib_user_checkin')) self::err('站点未启用子比签到功能', 400);
		if (function_exists('zib_user_is_checkined') && zib_user_is_checkined($uid)) {
			self::ok(array('checked' => true, 'msg' => '今日已签到', 'detail' => self::checkin_detail($uid)));
		}
		zib_user_checkin($uid);   // 子比原生签到：写 checkin_detail、连续天数、积分、触发 user_checkined
		self::ok(array('checked' => true, 'msg' => '签到成功', 'detail' => self::checkin_detail($uid)));
	}

	private static function checkin_detail($uid) {
		$d = (array)get_user_meta($uid, 'checkin_detail', true);
		if (!$d) return array('all' => 0, 'continuous' => 0);
		$max = function_exists('zib_get_user_checkin_reward_continuous_max_day') ? zib_get_user_checkin_reward_continuous_max_day() : 7;
		return array(
			'all'       => (int)get_user_meta($uid, 'checkin_all_day', true),
			'continuous' => count((array)get_user_meta($uid, 'checkin_reward_days', true)),
			'max'       => (int)$max,
		);
	}

	/* ================================================================ 子比原生：获赞 / 关注 / 粉丝 列表 */
	public static function get_user_list() {
		self::$t0 = microtime(true);
		$type = sanitize_key($_REQUEST['type'] ?? 'follow');
		$uid  = absint($_REQUEST['uid'] ?? 0);
		if (!$uid) $uid = get_current_user_id();
		if (!$uid) self::err('请先登录', 401);
		$me  = get_current_user_id();
		$own = ($uid === $me);

		$ids = array(); $metaKey = '';
		switch ($type) {
			case 'follow':   $metaKey = 'follow-user';   break;
			case 'followed': $metaKey = 'followed-user'; break;
			case 'liked':    $metaKey = 'like-posts';    break;
			case 'fav':      $metaKey = 'favorite-posts'; break;
			default: self::err('类型无效', 400);
		}
		$ids = array_values(array_filter(array_map('intval', (array)get_user_meta($uid, $metaKey, true))));

		// 获赞/收藏是帖子列表
		if ($type === 'liked' || $type === 'fav') {
			$posts = $ids ? get_posts(array('post__in' => $ids, 'post_type' => 'post', 'posts_per_page' => 30, 'post_status' => 'publish')) : array();
			$items = array();
			foreach ($posts as $p) {
				$items[] = array(
					'id'    => $p->ID,
					'title' => $p->post_title,
					'desc'  => wp_trim_words(wp_strip_all_tags($p->post_content), 40, '…'),
					'cover' => get_the_post_thumbnail_url($p->ID, 'thumbnail') ?: '',
					'time'  => mysql2date('m/d H:i', $p->post_date),
					'likes' => intval(get_post_meta($p->ID, 'like', true)),
				);
			}
			self::ok(array('type' => $type, 'items' => $items, 'isPost' => true));
		}

		// 关注/粉丝是用户列表
		$users = $ids ? get_users(array('include' => $ids, 'number' => 50, 'orderby' => 'display_name')) : array();
		$items = array();
		foreach ($users as $u) {
			$items[] = array(
				'id'     => (int)$u->ID,
				'name'   => $u->display_name,
				'avatar' => get_avatar_url($u->ID, 96),
				'lv'     => (int)get_user_meta($u->ID, 'level', true),
				'desc'   => (string)get_user_meta($u->ID, 'description', true),
			);
		}
		self::ok(array('type' => $type, 'items' => $items, 'isPost' => false));
	}

	/* ================================================================ 子比原生点赞/收藏切换（可直接复用其 meta 与钩子） */
	private static function zibll_toggle($userMeta, $countKey, $pid) {
		$uid  = get_current_user_id();
		$list = (array)get_user_meta($uid, $userMeta, true);
		$list = array_values(array_filter(array_map('intval', $list)));
		$has  = in_array($pid, $list, true);
		$g    = intval(get_post_meta($pid, $countKey, true));

		if ($has) {
			$list  = array_values(array_diff($list, array($pid)));
			$count = max(0, $g - 1);
			update_user_meta($uid, $userMeta, $list);
			update_post_meta($pid, $countKey, $count);
		} else {
			$list[] = $pid;
			$count  = $g + 1;
			update_user_meta($uid, $userMeta, $list);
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

	/* ================================================================ 关注用户（子比 follow-user / followed-user） */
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

		$mine   = (array)get_user_meta($uid, 'follow-user', true);
		$theirs = (array)get_user_meta($target, 'followed-user', true);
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
		update_user_meta($uid, 'follow-user', array_unique($mine));
		update_user_meta($target, 'followed-user', array_unique($theirs));
		// 计数缓存与子比保持一致
		if (function_exists('zib_get_user_follow_count')) {
			update_user_meta($uid, 'follow-user-count', zib_get_user_follow_count($uid, 'follow'));
			update_user_meta($target, 'followed-user-count', zib_get_user_follow_count($target, 'followed'));
		} else {
			update_user_meta($uid, 'follow-user-count', count(array_unique($mine)));
			update_user_meta($target, 'followed-user-count', count(array_unique($theirs)));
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
		if (!$allowKeys) $allowKeys = array('post');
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
		// 商品：子比价格存 product_config；最少给一个起始价，避免商品页空白
		if ($ptype === 'shop') {
			$price = isset($_REQUEST['price']) ? (float)$_REQUEST['price'] : 0;
			if ($price < 0) $price = 0;
			$ins['meta_input'] = array(
				'product_config' => array('start_price' => $price, 'stock_all' => 999),
			);
		}
		$pid = wp_insert_post($ins, true);
		if (is_wp_error($pid)) self::err($pid->get_error_message(), 400);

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

		// 付费阅读（子比 posts_zibpay）
		$payAmount = isset($_REQUEST['pay_amount']) ? (float)$_REQUEST['pay_amount'] : 0;
		if ($payAmount > 0 && $ptype !== 'shop') {
			$payMode = isset($_REQUEST['pay_mode']) ? sanitize_key($_REQUEST['pay_mode']) : 'money';
			$zb = array('pay_type' => '1', 'pay_modo' => ($payMode === 'points' ? 'points' : 'money'));
			if ($payMode === 'points') $zb['points_price'] = intval($payAmount);
			else $zb['pay_price'] = round($payAmount, 2);
			update_post_meta($pid, 'posts_zibpay', $zb);
		}
		$attach = absint($_REQUEST['attach_id'] ?? 0);
		if ($attach && get_post($attach) && get_post_meta($attach, '_wp_attachment_metadata', true)) {
			set_post_thumbnail($pid, $attach); // App 上传的封面图
		}
		self::ok(array('id' => intval($pid), 'status' => $status, 'url' => get_permalink($pid)));
	}

	/* ================================================================ App 协议：用户资料（落叶社区 App「我的」页） */
	public static function get_user() {
		self::$t0 = microtime(true);
		global $wpdb;

		// uid 参数：查看他人公开主页（不带则返回当前登录用户）
		$target = absint($_REQUEST['uid'] ?? 0);
		$self   = get_current_user_id();

		if (!$target && !$self) {
			self::ok(array('logged' => false, 'name' => '', 'avatar' => '', 'lv' => 0, 'uid' => '',
				'likes' => 0, 'follow' => 0, 'fans' => 0, 'bg' => '', 'works' => 0, 'isSelf' => false));
		}
		if (!$target) $target = $self;
		$tu = get_userdata($target);
		if (!$tu) self::err('用户不存在', 404);
		$isSelf = ($target === (int)$self && $self);

		$likesK = 'mcp_user_likes_' . $target;
		$likes = get_transient($likesK);
		if ($likes === false) {
			$likes = (int)$wpdb->get_var($wpdb->prepare(
				"SELECT SUM(CAST(pm.meta_value AS UNSIGNED))
				   FROM {$wpdb->postmeta} pm
				   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
				  WHERE pm.meta_key = 'like' AND p.post_author = %d AND p.post_status = 'publish'",
				$target
			));
			set_transient($likesK, $likes, HOUR_IN_SECONDS);
		}
		$lv = (int)get_user_meta($target, 'level', true);
		if ($lv < 1 || $lv > 6) $lv = 1;
		$follow = (int)get_user_meta($target, 'follow_count', true);
		$fans   = (int)get_user_meta($target, 'fans_count', true);
		$bg     = get_user_meta($target, 'mcp_cover', true);      // App 内用户自定义背景（set_cover 写入）
		if (!$bg) $bg = get_user_meta($target, 'cover', true);    // 兼容站点已有封面 meta
		$works  = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$target
		));

		self::ok(apply_filters('mcp_user_data', array(
			'logged' => true,
			'isSelf' => $isSelf,
			'id'     => intval($target),
			'name'   => $tu->display_name,
			'avatar' => get_avatar_url($target, array('size' => 120)),
			'lv'     => $lv,
			'uid'    => $tu->user_login,
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
		), $target));
	}

	/** 登录用户资料组装（get_user 与 app_login 共用） */
	private static function user_payload($uid) {
		$u = wp_get_current_user();
		if (!$u || !$u->ID) $u = get_userdata($uid);
		global $wpdb;

		// 获赞：本人已发布文章的 like meta 求和（子比点赞 meta 键：like）——1 小时瞬态缓存
		$likes = get_transient('mcp_user_likes_' . $uid);
		if ($likes === false) {
			$likes = (int)$wpdb->get_var($wpdb->prepare(
				"SELECT SUM(CAST(pm.meta_value AS UNSIGNED))
				   FROM {$wpdb->postmeta} pm
				   INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
				  WHERE pm.meta_key = 'like' AND p.post_author = %d AND p.post_status = 'publish'",
				$uid
			));
			set_transient('mcp_user_likes_' . $uid, $likes, HOUR_IN_SECONDS);
		}

		$lv = (int)get_user_meta($uid, 'level', true);
		if ($lv < 1 || $lv > 6) $lv = 1;

		// 关注/粉丝：子比无标准 meta，预留 filter 扩展（mcp_user_stats）
		$follow = (int)get_user_meta($uid, 'follow_count', true);
		$fans   = (int)get_user_meta($uid, 'fans_count', true);
		$bg     = get_user_meta($uid, 'mcp_cover', true);   // App 内用户自定义背景
		if (!$bg) $bg = get_user_meta($uid, 'cover', true);    // 兼容站点已有封面 meta
		if (!$bg) $bg = mcp_get_opt('default_cover');          // 后台全局默认背景 // 子比个人封面，无则空（App 用渐变兜底）

		$works = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$uid
		));

		return apply_filters('mcp_user_data', array(
			'logged' => true,
			'id'     => intval($uid),
			'name'   => $u ? $u->display_name : '',
			'avatar' => get_avatar_url($uid, array('size' => 120)),
			'lv'     => $lv,
			'uid'    => $u ? $u->user_login : '',
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
		), $uid);
	}

	/* ================================================================ App 内登录（SPA 弹窗直连，无页面跳转） */
	public static function app_login() {
		self::$t0 = microtime(true);

		// 已登录直接返回资料（幂等）
		if (is_user_logged_in()) {
			self::ok(self::user_payload(get_current_user_id()));
		}

		if (!MCP_Security::rate_limit('login', 10, 600)) self::err('尝试过于频繁，请 10 分钟后再试', 429);
		$log = isset($_REQUEST['log']) ? wp_unslash($_REQUEST['log']) : '';
		$pwd = isset($_REQUEST['pwd']) ? (string)$_REQUEST['pwd'] : '';
		if ($log === '' || $pwd === '') self::err('请输入账号和密码', 400);

		// 记住我：前端可传 0/1，默认记住（App 场景下不记住等于每次都重登）
		$remember = isset($_REQUEST['remember']) ? (bool)intval($_REQUEST['remember']) : true;
		// 第二个参数传 null = 由 WordPress 自动判定 secure cookie。
		// 传 true 会在反向代理/混合协议环境下强制 secure scheme，导致 Cookie 落不下、每次都要重登。
		$u = wp_signon(array(
			'user_login'    => $log,
			'user_password' => $pwd,
			'remember'      => $remember,
		), null);

		if (is_wp_error($u)) {
			$code = $u->get_error_code();
			$map = array(
				'invalid_username' => '用户名不存在',
				'invalid_email'    => '邮箱未注册',
				'incorrect_password' => '密码不正确',
				'empty_username'   => '请输入用户名',
				'empty_password'   => '请输入密码',
			);
			$msg = isset($map[$code]) ? $map[$code] : $u->get_error_message();
			self::err($msg, 401);
		}
		// 确保认证 Cookie 对站点根路径有效（App 从 /app/ 加载，路径不匹配就会退化为未登录）
		if (!headers_sent() && defined('COOKIEPATH') && COOKIEPATH !== '/') {
			foreach ($_COOKIE as $ck => $cv) {
				if (strpos($ck, 'wordpress_logged_in') === 0) {
					$_COOKIE[$ck] = $cv;
				}
			}
		}
		self::ok(self::user_payload($u->ID));
	}

	/* ================================================================ App 内登出 */
	public static function app_logout() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('尚未登录', 400);
		wp_logout();
		self::ok(array('logged' => false));
	}
}
