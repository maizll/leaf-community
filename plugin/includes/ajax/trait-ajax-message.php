<?php
/**
 * MCP_Ajax_Message —— Message 域接口（消息中心 / 消息详情 / 私信会话 / 未读标记 / 发送私信）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第二批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Message;` 引入：
 * trait 里的 self:: / __CLASS__ 解析到 MCP_Ajax，共享 helper（ok / err / require_feat / user_level_max / theme_pz）仍留在主类。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Message {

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
		if ($msgCat !== '' && self::msg_cat_exists($msgCat)) {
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

		/* receive_user 存的是纯用户 ID（Zib_Private::add 传整数），不能只 LIKE '"uid"' 匹配 */
		$rows = $wpdb->get_results($wpdb->prepare(
			"SELECT id, send_user, receive_user, content, create_time
			 FROM {$table}
			 WHERE type = 'private' AND (send_user = %d OR receive_user = %d OR receive_user LIKE %s)
			 ORDER BY create_time DESC, id DESC
			 LIMIT 200",
			$uid,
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

			$lv = (int)mcp_umeta_get($other, 'level', true);
			$lv = max(1, min((int)$lv, self::user_level_max()));

			$ts = $r->create_time ? strtotime($r->create_time) : 0;
			$time = $ts ? (date('Ymd') === date('Ymd', $ts) ? date('H:i', $ts) : mysql2date('m/d H:i', $r->create_time)) : '';

			$chats[] = array(
				'id'      => $other,
				'name'    => $u->display_name,
				'avatar'  => mcp_avatar_url($other, 96),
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
	/**
	 * 单条消息完整内容。
	 *
	 * 【为什么需要】列表里 content 被 wp_trim_words 截成 50 词预览，
	 * 点开没有详情可看，只能跳网页版 —— 而网页版在 WebView 里
	 * 又被底栏挡住、滚不到底，等于看不了完整消息。
	 * 这里返回全文（保留换行），前端自己排版。
	 */
	public static function get_msg_detail() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();
		$id  = isset($_REQUEST['id']) ? intval($_REQUEST['id']) : 0;
		if (!$id) self::err('参数错误', 400);

		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) {
			self::err('消息表不存在', 404);
		}

		$r = $wpdb->get_row($wpdb->prepare(
			"SELECT id, type, title, content, create_time, send_user, receive_user FROM {$table} WHERE id = %d",
			$id
		));
		if (!$r) self::err('消息不存在', 404);

		/* 归属校验：只允许看自己收到/发出的 */
		$recv = (string)$r->receive_user;
		$mine = ((int)$r->send_user === $uid) || (strpos($recv, '"' . $uid . '"') !== false) || $recv === (string)$uid;
		if (!$mine) self::err('无权查看该消息', 403);

		/* 打开即已读（与主题 user_msg_content 一致）：把当前用户写进 readed_user */
		if (class_exists('ZibMsg') && method_exists('ZibMsg', 'add_readed_user')) {
			try { ZibMsg::add_readed_user(intval($r->id), $uid); } catch (\Throwable $e) { /* 已读失败不影响查看 */ }
		}

		/* 内容转纯文本但保留换行；原文可能是 HTML */
		$raw = (string)$r->content;
		$txt = preg_replace('/<\s*br\s*\/?>/i', "
", $raw);
		$txt = preg_replace('/<\/(p|div|li|h[1-6])>/i', "
", $txt);
		$txt = wp_strip_all_tags($txt);
		$txt = html_entity_decode($txt, ENT_QUOTES, 'UTF-8');
		$txt = preg_replace("/
{3,}/", "

", trim($txt));

		$link = self::msg_link($r);
		self::ok(array(
			'id'      => intval($r->id),
			'type'    => (string)$r->type,
			'title'   => wp_strip_all_tags((string)$r->title),
			'content' => $txt,
			'time'    => $r->create_time ? mysql2date('Y-m-d H:i', $r->create_time) : '',
			'link'    => $link,
			'post_id' => $link ? (int)url_to_postid($link) : 0,
		));
	}

	/** 消息分类 → 主题 zib_message.type 列表（新增细分分类不改库结构；旧 posts/like/system 保留兼容） */
	private static function msg_cat_types($cat) {
		$map = array(
			'news'     => array(),
			'comment'  => array('comment', 'posts'),
			'praise'   => array('like'),
			'follow'   => array('followed'),
			'favorite' => array('favorite'),
			'order'    => array('pay', 'refund', 'refund_return', 'replacement', 'warranty', 'insured_price', 'order_modify_address', 'order_modify_address_reply'),
			'finance'  => array('balance', 'points', 'withdraw', 'withdraw_reply', 'vip', 'promotion', 'medal'),
			'notice'   => array('system', 'ban_appeal', 'user_report', 'user_report_reply', 'user_ban', 'auth_apply', 'auth_apply_reply', 'moderator_apply', 'moderator_apply_reply', 'hot'),
			'private'  => array('private'),
			/* 旧分类（旧版 App / 后台旧配置继续可用） */
			'posts'    => array('posts', 'comment', 'favorite'),
			'like'     => array('like', 'followed', 'hot'),
			'system'   => array('order_modify_address', 'order_modify_address_reply', 'balance', 'points', 'ban_appeal', 'user_report', 'user_report_reply', 'user_ban', 'medal', 'system', 'promotion', 'vip', 'withdraw_reply', 'withdraw', 'moderator_apply', 'moderator_apply_reply', 'auth_apply', 'auth_apply_reply', 'pay', 'refund', 'refund_return', 'replacement', 'warranty', 'insured_price', 'hot'),
		);
		return isset($map[$cat]) ? $map[$cat] : null;
	}

	private static function msg_cat_exists($cat) {
		return self::msg_cat_types($cat) !== null;
	}

	private static function msg_rows($uid, $cat) {
		global $wpdb;
		$table = $wpdb->prefix . 'zib_message';
		if ($wpdb->get_var($wpdb->prepare('SHOW TABLES LIKE %s', $table)) !== $table) return array();
		/* 「未读消息」不是独立 type，而是所有类型的未读汇总
		   （主题 zibmsg_get_user_msg_count($uid, '') 就是这么算的） */
		if ($cat === 'news' || $cat === 'all') {
			/* 未读汇总：主题表的已读字段是 readed_user（不是 no_readed_user）；
			   优先复用主题 ZibMsg::get 的 where/readed_user 处理，避免字段不存在导致空列表 */
			if (class_exists('ZibMsg') && function_exists('zibmsg_get_receive_user_args')) {
				$rows = ZibMsg::get(array(
					'receive_user'   => zibmsg_get_receive_user_args($uid),
					'status'         => 0,
					'no_readed_user' => $uid,
				), 'id', 0, 30, 'DESC');
			} else {
				$rows = $wpdb->get_results($wpdb->prepare(
					"SELECT id, type, title, content, create_time, send_user, receive_user, readed_user FROM {$table}
					  WHERE (send_user = %d OR receive_user = %d OR receive_user LIKE %s)
					    AND status = 0
					    AND (readed_user IS NULL OR readed_user NOT LIKE %s)
					  ORDER BY create_time DESC, id DESC LIMIT 30",
					$uid, $uid, '%"' . $uid . '"%', '%[' . $uid . ']%'
				));
			}
		} else {
			$types = self::msg_cat_types($cat);
			if (!$types) return array();
			$ph = implode(',', array_fill(0, count($types), '%s'));
			/* 表里没有 no_readed_user 列（已读字段是 readed_user）；receive_user 为纯 ID / all / vip 等
			   （与 zibmsg_get_receive_user_args 一致），只 LIKE '"uid"' 会漏掉全部收到的消息 */
			$receivers = function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : array($uid, 'all');
			$receivers = array_values(array_unique(array_map('strval', (array)$receivers)));
			$rph = implode(',', array_fill(0, count($receivers), '%s'));
			$params = array_merge($types, $receivers, array($uid, '%"' . $uid . '"%'));
			$rows = $wpdb->get_results($wpdb->prepare(
				"SELECT id, type, title, content, create_time, send_user, receive_user, readed_user FROM {$table}
				  WHERE type IN ({$ph}) AND (receive_user IN ({$rph}) OR send_user = %d OR receive_user LIKE %s)
				  ORDER BY create_time DESC, id DESC LIMIT 30",
				...$params
			));
		}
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
				'read'    => ((int)$r->send_user === (int)$uid || strpos((string)($r->readed_user ?? ''), '[' . $uid . ']') !== false) ? 1 : 0,
			);
		}
		return apply_filters('mcp_msg_rows', $items, $uid, $cat);
	}

	/** 未读消息数（子比 zibmsg_get_user_msg_count） */
	private static function msg_unread($uid, $cat) {
		if ($cat === 'news' || $cat === 'all') {
			return function_exists('zibmsg_get_user_msg_count') ? intval(zibmsg_get_user_msg_count($uid, '')) : 0;
		}
		$legacy = array('posts', 'like', 'system', 'private');
		if (!in_array($cat, $legacy, true)) {
			$types = self::msg_cat_types($cat);
			if (!$types) return 0;
			/* 新分类按主题同一套 ZibMsg::get_count（receive_user 可能是 uid/all/vip/admin，
			   不能只匹配序列化 LIKE；否则分类角标全为 0，用户找不到未读消息） */
			if (class_exists('ZibMsg') && function_exists('zibmsg_get_receive_user_args')) {
				$receivers = zibmsg_get_receive_user_args($uid);
				$total = 0;
				foreach ($types as $t) {
					$total += (int)ZibMsg::get_count(array(
						'receive_user'   => $receivers,
						'status'         => 0,
						'no_readed_user' => $uid,
						'type'           => $t,
					));
				}
				return $total;
			}
			global $wpdb;
			$table = $wpdb->prefix . 'zib_message';
			$ph = implode(',', array_fill(0, count($types), '%s'));
			$params = array_merge($types, array($uid, '%[' . $uid . ']%'));
			return intval($wpdb->get_var($wpdb->prepare(
				"SELECT COUNT(*) FROM {$table}
				  WHERE type IN ({$ph}) AND (receive_user = %d OR receive_user = 'all')
				    AND status = 0 AND (readed_user IS NULL OR readed_user NOT LIKE %s)",
				...$params
			)));
		}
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

	/* ================================================================ App 消息：发送私信（接子比 ZibMsg） */
	public static function send_msg() {
		self::require_feat('feat_dm', '私信');
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('msg', 30, 60)) self::err('发送太频繁，请稍后再试', 429);
		$to   = absint($_REQUEST['to'] ?? 0);
		$text = trim((string)wp_kses($_REQUEST['content'] ?? '', array(
			'img' => array('src' => true, 'alt' => true, 'class' => true),
			'br' => array(),
		)));
		if (!$to || $text === '') self::err('消息内容不能为空', 400);
		if ($to === get_current_user_id()) self::err('不能给自己发私信', 400);
		if (!get_userdata($to)) self::err('接收用户不存在', 404);

		/* 用主题的 Zib_Private::add 而不是底层 ZibMsg::add：
		   · 它会生成主题要求的标题「收到来自用户[X]的私信」，否则网站端私信列表
		     显示成无标题，和 App 发出的消息长得不一样
		   · 它会读 message_s / private_s 两个开关，管理员关闭私信时两条通道一致
		   · 它走 ZibMsg::add，落库位置相同（wp_zib_message, type=private） */
		if (class_exists('Zib_Private')) {
			$ok = Zib_Private::add(array(
				'send_user'    => get_current_user_id(),
				'receive_user' => $to,
				'content'      => $text,
			));
			if (!$ok) self::err('消息发送失败，可能管理员已关闭私信', 400);
		} elseif (class_exists('ZibMsg')) {
			$ok = ZibMsg::add(array(
				'send_user'    => get_current_user_id(),
				'receive_user' => $to,
				'type'         => 'private',
				'title'        => '收到来自用户[' . get_userdata(get_current_user_id())->display_name . ']的私信',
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
			"SELECT id, send_user, receive_user, content, create_time, readed_user FROM {$table}
			  WHERE type = 'private' AND (send_user = %d OR receive_user = %d OR receive_user LIKE %s)
			  ORDER BY create_time ASC, id ASC LIMIT 200",
			$uid, $uid, '%"' . $uid . '"%'
		));
		$items = array();
		foreach ((array)$rows as $r) {
			$sender = intval($r->send_user);
			$is_me = ($sender === $uid);
			$peer_id = $is_me ? $peer : $sender;
			// 只保留双方之间的会话：我发出的消息还要确认收件人是对方，不能把发给别人的也混进来
			if ($is_me) {
				if (self::extract_receive_uid($r->receive_user, $uid) !== $peer) continue;
			} elseif ($peer_id !== $peer) {
				continue;
			}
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
		/* 打开会话即已读：只标「对方发给我的」私信（与主题 get_msg_lists 一致） */
		if (class_exists('ZibMsg') && method_exists('ZibMsg', 'user_all_readed')) {
			try {
				ZibMsg::user_all_readed(array(
					'send_user'      => $peer,
					'receive_user'   => $uid,
					'status'         => 0,
					'no_readed_user' => $uid,
					'type'           => 'private',
				), $uid);
			} catch (\Throwable $e) { /* 已读失败不影响查看 */ }
		}
		self::ok(array('items' => $items, 'peer' => $peer));
	}

	/**
	 * 标记消息已读（App 调用）：单条 id / 整个分类 cat / 某个私聊对象 peer。
	 * 返回最新未读数（绕开主题 zibmsg_get_user_msg_count 的请求内静态缓存，直接查 ZibMsg::get_count）。
	 */
	public static function msg_read() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('msg_read', 90, 60)) self::err('操作太快，稍后再试', 429);
		$uid  = get_current_user_id();
		$id   = isset($_REQUEST['id']) ? absint($_REQUEST['id']) : 0;
		$cat  = isset($_REQUEST['cat']) ? sanitize_key($_REQUEST['cat']) : '';
		$peer = isset($_REQUEST['peer']) ? absint($_REQUEST['peer']) : 0;

		if (!class_exists('ZibMsg')) self::err('站点未启用消息模块', 400);
		$done = false;

		if ($id > 0) {
			global $wpdb;
			$table = $wpdb->prefix . 'zib_message';
			$row = $wpdb->get_row($wpdb->prepare("SELECT id, send_user, receive_user FROM {$table} WHERE id = %d", $id));
			if (!$row) self::err('消息不存在', 404);
			$recv = (string)$row->receive_user;
			$mine = ((int)$row->send_user === $uid) || (strpos($recv, '"' . $uid . '"') !== false) || $recv === (string)$uid;
			if (!$mine) self::err('无权操作该消息', 403);
			if (method_exists('ZibMsg', 'add_readed_user')) ZibMsg::add_readed_user(intval($row->id), $uid);
			$done = true;
		} elseif ($peer > 0) {
			ZibMsg::user_all_readed(array(
				'send_user'      => $peer,
				'receive_user'   => $uid,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => 'private',
			), $uid);
			$done = true;
		} elseif ($cat === 'news' || $cat === 'all') {
			$recvArgs = function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid;
			ZibMsg::user_all_readed(array(
				'receive_user'   => $recvArgs,
				'status'         => 0,
				'no_readed_user' => $uid,
			), $uid);
			$done = true;
		} elseif ($cat !== '' && self::msg_cat_exists($cat)) {
			$types = self::msg_cat_types($cat);
			$types = is_array($types) ? $types : array($types);
			$recvArgs = function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid;
			$where = array(
				'receive_user'   => $recvArgs,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => $types,
			);
			ZibMsg::user_all_readed($where, $uid);
			$done = true;
		}
		if (!$done) self::err('参数错误', 400);

		/* 最新未读数（直接查表，别用主题带静态缓存的 zibmsg_get_user_msg_count） */
		$cats = array();
		$total = 0;
		$map = function_exists('zib_get_msg_cat') ? (array)zib_get_msg_cat() : array();
		foreach ($map as $k => $types) {
			$n = intval(ZibMsg::get_count(array(
				'receive_user'   => function_exists('zibmsg_get_receive_user_args') ? zibmsg_get_receive_user_args($uid) : $uid,
				'status'         => 0,
				'no_readed_user' => $uid,
				'type'           => $types,
			)));
			$cats[$k] = $n;
			$total += $n;
		}
		$cats['news'] = $total;
		self::ok(array('read' => true, 'unread' => $total, 'cats' => $cats));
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

}
