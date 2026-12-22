<?php
/**
 * MCP_Ajax_User —— User 域接口（个人资料 / 主页 / 黑名单 / 通知偏好 / 隐私 / 注销 / 禁封申诉 /
 * 认证 / 等级 / 勋章 / 签到 / 用户列表）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第六批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_User;` 引入：
 * 跨域共享 helper（ok / err / account_capabilities / ban_status_payload / theme_pz / user_level_max /
 * user_follow_stats / wear_medal_payload / is_following / post_cover_url 等）留在主类；
 * User 专用 helper（checkin_* 7 个）随本 trait。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_User {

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
			'avatar'   => mcp_avatar_url($uid, 96),
			'vipName'  => $vipName,
			'stats'    => $stats,
			'switches' => $switches,
			'centerUrl'=> function_exists('zib_get_user_center_url') ? zib_get_user_center_url() : '',
			'logoutUrl'=> wp_logout_url(home_url('/')),
		));
	}

	/* ================================================================ App 功能：设置个人页背景图（用户自由设置） */
	public static function set_cover() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		$url = trim((string)($_REQUEST['url'] ?? ''));
		if ($url === '') {
			mcp_umeta_delete(get_current_user_id(), 'mcp_cover');
			self::ok(array('cover' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('背景图地址无效', 400);
		mcp_umeta_set(get_current_user_id(), 'mcp_cover', $url);
		self::ok(array('cover' => $url));
	}

	/**
	 * 我的等级（照子比主题的实现取数）。
	 *
	 * 主题用的字段：
	 *   level                   当前等级（1..user_level_max）
	 *   level_integral          当前经验
	 *   level_integral_detail   经验明细数组
	 * 门槛与名称来自主题选项：
	 *   user_level_opt[name_N]               等级名称
	 *   user_level_opt[upgrade_integral_N]   升到 N 级所需经验
	 */
	public static function get_level() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();

		$max     = (int)self::theme_pz('user_level_max', 10);
		$level   = (int)mcp_umeta_get($uid, 'level', true);
		if ($level < 1) $level = 1;
		if ($level > $max) $level = $max;

		$integral = (int)mcp_umeta_get($uid, 'level_integral', true);
		$isMax    = ($level >= $max);

		/* 下一级所需经验；已满级给 0 */
		$nextIntegral = $isMax ? 0 : (int)self::theme_pz('user_level_opt', 0, 'upgrade_integral_' . ($level + 1));
		/* 当前级起点（用于算进度条） */
		$curStart = $level <= 1 ? 0 : (int)self::theme_pz('user_level_opt', 0, 'upgrade_integral_' . $level);
		$span  = max(1, $nextIntegral - $curStart);
		$inner = max(0, $integral - $curStart);
		$percent = $isMax ? 100 : min(100, (int)round($inner * 100 / $span));

		$levelName = (string)self::theme_pz('user_level_opt', 'LV' . $level, 'name_' . $level);
		if ($levelName === '') $levelName = 'LV' . $level;

		/* 经验明细分页 */
		$detail = (array)mcp_umeta_get($uid, 'level_integral_detail', true);
		$ways   = function_exists('zib_get_user_integral_add_options')
			? (array)zib_get_user_integral_add_options() : array();
		$out = array();
		$i = 0;
		foreach ($detail as $row) {
			if (!is_array($row) || !isset($row['value'])) continue;
			$k = isset($row['key']) ? $row['key'] : '';
			$nm = isset($ways[$k][0]) ? $ways[$k][0] : $k;
			if ($k === 'checkin') $nm = '签到奖励';
			if ($k === 'invit_code') $nm = '邀请码注册奖励';
			$out[] = array(
				'name'     => $nm,
				'value'    => intval($row['value']),
				'integral' => intval($row['integral'] ?? 0),
				'time'     => (string)($row['time'] ?? ''),
			);
			if (++$i >= 30) break;
		}

		/* 「今日成长」建议项：取主题里最常用的几个行为 */
		$tips = array();
		foreach (array('sign_in', 'bbs_posts_new', 'comment_new', 'followed') as $k) {
			if (!isset($ways[$k])) continue;
			$tips[] = array('key' => $k, 'name' => $ways[$k][0], 'value' => intval($ways[$k][1]));
		}

		self::ok(array(
			'logged'        => 1,
			'level'         => $level,
			'levelName'     => $levelName,
			'maxLevel'      => $max,
			'integral'      => $integral,
			'curStart'      => $curStart,
			'nextIntegral'  => $nextIntegral,
			'percent'       => $percent,
			'isMax'         => $isMax ? 1 : 0,
			'todayIntegral' => function_exists('zib_get_user_today_integral') ? (int)zib_get_user_today_integral($uid) : 0,
			'dayMax'        => (int)self::theme_pz('user_integral_opt', 100, 'day_max'),
			'tips'          => $tips,
			'detail'        => $out,
		));
	}

	/**
	 * 我的勋章（照主题 user_medal.php 的结构）。
	 *
	 * 全部勋章定义：zib_get_medal_args('cat') → {分类: {勋章名: {...}}}
	 * 已获得：user meta medal_details → {勋章名: {...}}
	 */
	public static function get_medals() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();

		/* 主题没开勋章功能就直接返回空，前端显示说明文案 */
		$enabled = (bool)self::theme_pz('user_medal_s', false);
		if (!$enabled || !function_exists('zib_get_medal_args')) {
			self::ok(array('logged' => 1, 'enabled' => 0, 'total' => 0, 'owned' => 0, 'groups' => array()));
		}

		$defs = (array)zib_get_medal_args('cat');
		$mine = (array)mcp_umeta_get($uid, 'medal_details', true);
		/* 当前佩戴的勋章名（主题存 user meta wear_medal）。只在昵称旁展示一个。 */
		$wearing = (string)mcp_umeta_get($uid, 'wear_medal', true);

		$groups = array();
		$total = 0;
		$owned = 0;
		foreach ($defs as $catName => $items) {
			$arr = array();
			foreach ((array)$items as $name => $it) {
				$icon = $it['icon'] ?? '';
				/* 主题存的是图片 ID、URL，或 CSF 上传字段的数组（{url,id}）；统一转成 URL 字符串 */
				if (is_array($icon)) {
					$icon = $icon['url'] ?? ($icon['src'] ?? '');
				}
				if (is_object($icon)) {
					$icon = json_decode(wp_json_encode($icon), true);
					$icon = is_array($icon) ? ($icon['url'] ?? '') : '';
				}
				$icon = is_scalar($icon) ? (string)$icon : '';
				if ($icon !== '' && is_numeric($icon)) {
					$icon = wp_get_attachment_image_url((int)$icon, 'medium') ?: '';
				}
				$has = isset($mine[$name]);
				$total++;
				if ($has) $owned++;
				$arr[] = array(
					'name'  => (string)$name,
					'desc'  => (string)($it['desc'] ?? ''),
					'icon'  => $icon,
					'owned' => $has ? 1 : 0,
					'wearing' => ($has && $wearing === (string)$name) ? 1 : 0,
					'time'  => $has ? (string)($mine[$name]['time'] ?? ($mine[$name]['date'] ?? '')) : '',
				);
			}
			if ($arr) $groups[] = array('cat' => (string)$catName, 'items' => $arr);
		}

		self::ok(array(
			'logged'  => 1,
			'enabled' => 1,
			'total'   => $total,
			'owned'   => $owned,
			'wearing' => $wearing,
			'groups'  => $groups,
		));
	}

	/**
	 * 佩戴 / 取下勋章
	 *
	 * 主题 zib_ajax_user_medal_wear() 只做一件事：mcp_umeta_set(wear_medal, $name)。
	 * 传空名 = 取下（主题没做取下入口，但 wear_medal 存空串就是没戴，语义自然）。
	 * 必须校验「用户确实拥有这枚勋章」，否则可以戴任意勋章。
	 */
	public static function wear_medal() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$uid = get_current_user_id();
		$name = isset($_REQUEST['name']) ? trim(wp_strip_all_tags((string)$_REQUEST['name'])) : '';

		/* 空名 = 取下 */
		if ($name === '') {
			mcp_umeta_set($uid, 'wear_medal', '');
			self::ok(array('wearing' => '', 'msg' => '已取下勋章'));
		}

		$mine = (array)mcp_umeta_get($uid, 'medal_details', true);
		if (!isset($mine[$name])) self::err('暂未获得这枚勋章', 403);

		mcp_umeta_set($uid, 'wear_medal', $name);
		do_action('user_wear_medal', $uid, $name);   /* 主题可能有挂钩，跟着触发 */
		self::ok(array('wearing' => $name, 'msg' => '已佩戴徽章【' . $name . '】'));
	}

	/**
	 * 消息通知偏好。
	 * 主题字段 message_shield 存的是【屏蔽】列表，不在列表里 = 接收。
	 * 这里对前端统一成「接收开关」，避免语义反了。
	 */
	public static function get_notify_prefs() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid = get_current_user_id();
		$shield = (array)mcp_umeta_get($uid, 'message_shield', true);

		$defs = array(
			'posts'  => array('文章评论', '接收文章、评论、收藏等相关消息'),
			'like'   => array('点赞喜欢', '接收点赞、关注等相关消息'),
			'system' => array('系统消息', '接收订单、活动等系统消息'),
		);
		$items = array();
		foreach ($defs as $k => $v) {
			$items[] = array(
				'key'     => $k,
				'name'    => $v[0],
				'desc'    => $v[1],
				/* receive=1 表示接收；shield 里没有它 */
				'receive' => in_array($k, $shield, true) ? 0 : 1,
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	/** 保存消息通知偏好：接收=1 → 从屏蔽列表移除；接收=0 → 加入屏蔽列表 */
	public static function set_notify_prefs() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$uid = get_current_user_id();

		$valid = array('posts', 'like', 'system');
		$shield = array();
		foreach ($valid as $k) {
			$receive = isset($_POST['receive_' . $k]) ? intval($_POST['receive_' . $k]) : 1;
			if (!$receive) $shield[] = $k;   /* 不要接收 → 加进屏蔽列表 */
		}
		mcp_umeta_set($uid, 'message_shield', $shield);
		self::ok(array('shield' => $shield));
	}

	/**
	 * 账号禁封申诉
	 *
	 * 与身份认证同一套套路：把申诉写成一条 type=ban_appeal 的消息发给 admin，
	 * meta.data 存用户填的申诉内容。管理员在后台点「立即处理」审核。
	 *
	 * 关键点：
	 *   · 申诉理由的字段名由表单决定（主题里是 data[name]/data[contact]/data[msg]），
	 *     这里原样透传，不写死字段 —— 否则站长自定义表单后 App 提交会缺字段
	 *   · 用主题的 zib_get_user_ban_appeal_ing() 防重复提交
	 *   · 允许未登录提交：禁封(禁止登录)状态下用户根本登不上，正是最需要申诉的时候
	 */
	public static function ban_appeal() {
		/* P0 契约：申诉必须带写 nonce（游客可先取 get_nonce）；限流在 nonce 之后 */
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('ban_appeal', 3, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$user_id = absint($_REQUEST['user_id'] ?? 0);
		if (!$user_id) $user_id = get_current_user_id();
		if (!$user_id) self::err('缺少用户信息', 400);

		$user = get_userdata($user_id);
		if (!$user || empty($user->display_name)) self::err('用户不存在', 404);

		if (function_exists('zib_get_user_ban_appeal_ing') && zib_get_user_ban_appeal_ing($user_id)) {
			self::err('您的申诉正在处理中，请耐心等待', 400);
		}

		/* 申诉内容：接受任意字段，全部原样进 meta */
		$data = array();
		$dataHtml = '';
		$raw = $_REQUEST['data'] ?? array();
		if (!is_array($raw) || !$raw) self::err('请填写申诉内容', 400);
		foreach ($raw as $k => $v) {
			$k = sanitize_text_field((string)$k);
			$v = trim(wp_strip_all_tags((string)$v));
			if ($v === '') self::err('请填写' . $k, 400);
			$data[$k] = $v;
			$dataHtml .= esc_html($k) . '：' . esc_html($v) . '<br>';
		}

		if (!class_exists('ZibMsg')) self::err('站点未启用子比消息模块', 500);

		$ban = function_exists('zib_get_user_ban_info') ? zib_get_user_ban_info($user_id) : array();
		$inType = (int)($ban['type'] ?? 0);
		$processUrl = function_exists('zib_get_user_ban_appeal_process_url')
			? zib_get_user_ban_appeal_process_url($user_id) : admin_url('admin.php');

		$con  = '用户：' . $user->display_name . '，正在进行账号禁封申诉<br>';
		$con .= '<div style="border-radius:8px;margin:10px 0;color:#959595;font-size:13px">';
		$con .= '禁封状态：' . ($inType === 2 ? '禁封中(禁止登录)' : '小黑屋禁封中') . '<br>';
		if (!empty($ban['time'])) $con .= '开始时间：' . $ban['time'] . '<br>';
		$con .= '结束时间：' . (!empty($ban['banned_time']) ? $ban['banned_time'] : '永久') . '<br>';
		if (!empty($ban['reason'])) $con .= '禁封原因：' . $ban['reason'] . '<br>';
		if (!empty($ban['desc']))   $con .= '说明：' . $ban['desc'] . '<br>';
		$con .= '</div>' . $dataHtml;
		$con .= '提交时间：' . current_time('Y-m-d H:i:s') . '<br><br>';
		$con .= '您可以点击下方按钮快速处理此申请<br>';
		$con .= '<a target="_blank" class="but jb-blue padding-lg" href="' . esc_url($processUrl) . '">立即处理</a>';

		$title = '有新的账号禁封申诉待处理-用户：' . $user->display_name;
		$ok = ZibMsg::add(array(
			'send_user'    => $user_id,
			'receive_user' => 'admin',
			'type'         => 'ban_appeal',
			'title'        => $title,
			'content'      => $con,
			'meta'         => array('data' => $data, 'time' => current_time('Y-m-d H:i:s')),
		));
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		if (function_exists('_pz') && _pz('email_ban_appeal_to_admin', true) && function_exists('zib_mail_to_admin')) {
			zib_mail_to_admin($title, $con);
		}

		self::ok(array('submitted' => 1, 'msg' => '申诉已提交，请耐心等待'));
	}

	/** 当前用户的禁封状态（用于决定是否显示申诉入口） */
	public static function ban_status() {
		$uid = absint($_REQUEST['user_id'] ?? 0) ?: get_current_user_id();
		self::ok(self::ban_status_payload($uid));
	}

	/**
	 * 实名 / 身份认证
	 *
	 * 主题的流程：把申请写成一条 type=auth_apply 的站内消息发给 admin，
	 * meta 里带 name/desc/msg/img，后台点消息里的「立即处理」去审核。
	 * 所以「提交认证」本质就是发这条消息 —— 不需要另建表。
	 *
	 * 状态查询用主题的 zib_is_user_auth() / zib_get_user_auth_apply_ing()：
	 * 前者表示已认证通过，后者表示有待审申请。
	 */
	public static function auth_apply() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('auth_apply', 5, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$uid = get_current_user_id();

		if (function_exists('zib_is_user_auth') && zib_is_user_auth($uid)) {
			self::err('您已是认证用户', 400);
		}
		if (function_exists('zib_get_user_auth_apply_ing') && zib_get_user_auth_apply_ing($uid)) {
			self::err('您的申请已提交，请耐心等待审核', 400);
		}

		$name = isset($_REQUEST['name']) ? trim(wp_strip_all_tags((string)$_REQUEST['name'])) : '';
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		$msg  = isset($_REQUEST['msg']) ? trim(wp_strip_all_tags((string)$_REQUEST['msg'])) : '';

		if ($name === '') self::err('请输入认证的身份名称', 400);
		$len = function_exists('zib_new_strlen') ? zib_new_strlen($name) : (function_exists('mb_strlen') ? mb_strlen($name) : strlen($name));
		if ($len < 4) self::err('身份名称过短，不能低于 4 个字符', 400);
		if ($len > 16) self::err('身份名称过长，不能超过 16 个字符', 400);

		/* 证明材料：App 端先上传拿到图片 URL，再随申请一起提交 */
		$img = array();
		$raw = $_REQUEST['img'] ?? array();
		if (is_array($raw)) {
			foreach ($raw as $u) {
				$u = esc_url_raw((string)$u);
				if ($u) $img[] = $u;
			}
		}

		if (!class_exists('ZibMsg')) self::err('站点未启用子比消息模块', 500);

		$display = get_userdata($uid)->display_name;
		$processUrl = function_exists('zib_get_user_auth_apply_process_url')
			? zib_get_user_auth_apply_process_url($uid) : admin_url('admin.php');

		$con  = '用户：' . $display . '，正在申请身份认证<br>';
		$con .= '身份名称：' . $name . '<br>';
		if ($desc) $con .= '身份简介：' . $desc . '<br>';
		if ($msg)  $con .= '申请说明：' . $msg . '<br>';
		$con .= '申请时间：' . current_time('Y-m-d H:i:s') . '<br><br>';
		$con .= '您可以点击下方按钮快速处理此申请<br>';
		$con .= '<a target="_blank" class="but jb-blue padding-lg" href="' . esc_url($processUrl) . '">立即处理</a><br>';

		$ok = ZibMsg::add(array(
			'send_user'    => $uid,
			'receive_user' => 'admin',
			'type'         => 'auth_apply',
			'title'        => '有新的身份认证申请待处理-用户：' . $display,
			'content'      => $con,
			'meta'         => array(
				'name' => $name,
				'desc' => $desc,
				'msg'  => $msg,
				'img'  => $img,
				'time' => current_time('Y-m-d H:i:s'),
			),
		));
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		self::ok(array('submitted' => 1, 'msg' => '申请已提交，请等待审核'));
	}

	/** 认证状态 */
	public static function auth_status() {
		$uid = get_current_user_id();
		if (!$uid) self::ok(array('logged' => 0, 'authed' => 0, 'pending' => 0));
		$authed  = function_exists('zib_is_user_auth') ? (zib_is_user_auth($uid) ? 1 : 0) : 0;
		$pending = function_exists('zib_get_user_auth_apply_ing') ? (zib_get_user_auth_apply_ing($uid) ? 1 : 0) : 0;
		$info = mcp_umeta_get($uid, 'auth_info', true);
		self::ok(array(
			'logged'   => 1,
			'authed'   => $authed,
			'pending'  => $pending,
			'name'     => is_array($info) ? (string)($info['name'] ?? '') : (string)$info,
			'desc'     => is_array($info) ? (string)($info['desc'] ?? '') : '',
		));
	}

	/* ================================================================
	   黑名单（主题 user meta private_blacklist：被屏蔽的用户 ID 数组）
	   ================================================================ */
	public static function get_blacklist() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$ids = (array)mcp_umeta_get($uid, 'private_blacklist', true);
		$ids = array_filter(array_map('absint', $ids));
		$items = array();
		foreach ($ids as $id) {
			$u = get_userdata($id);
			if (!$u) continue;
			$items[] = array(
				'id'     => $id,
				'name'   => $u->display_name,
				'avatar' => mcp_avatar_url($id, 96),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	public static function toggle_blacklist() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$target = absint($_REQUEST['user_id'] ?? 0);
		if (!$target) self::err('缺少用户', 400);
		$uid = get_current_user_id();
		if ($target === $uid) self::err('不能屏蔽自己', 400);
		if (!get_userdata($target)) self::err('用户不存在', 404);

		$list = (array)mcp_umeta_get($uid, 'private_blacklist', true);
		$list = array_filter(array_map('absint', $list));
		$exists = in_array($target, $list, true);
		if ($exists) {
			$list = array_values(array_diff($list, array($target)));
		} else {
			$list[] = $target;
		}
		mcp_umeta_set($uid, 'private_blacklist', array_values($list));
		self::ok(array('blocked' => $exists ? 0 : 1, 'total' => count($list)));
	}

	/**
	 * 用户资料卡：对齐主题 user_details_data_modal 的字段集，
	 * 但受用户自己的隐私设置（privacy meta）约束，隐私项不返回。
	 */
	public static function get_user_profile() {
		$uid = absint($_REQUEST['id'] ?? 0);
		if (!$uid) {
			/* 没传 id 时按登录名解析，方便从昵称点进来 */
			$n = sanitize_text_field(wp_unslash($_REQUEST['name'] ?? ''));
			if ($n !== '') {
				$u = get_user_by('login', $n) ?: get_user_by('slug', $n);
				if ($u) $uid = (int)$u->ID;
			}
		}
		if (!$uid) self::err('用户不存在', 404);
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);

		$isSelf = ($uid === get_current_user_id());
		/* 隐私设置：没登录视为游客，只能看公开项 */
		$privacy = mcp_umeta_get($uid, 'privacy', true);
		$privacy = is_array($privacy) ? $privacy : array();
		$isPublic = function ($key) use ($privacy) {
			return empty($privacy[$key]) || $privacy[$key] === 'public';
		};

		$rows = array();
		$desc = function_exists('get_user_desc') ? get_user_desc($uid, false) : (string)mcp_umeta_get($uid, 'desc', true);
		if ($desc !== '') $rows[] = array('label' => '签名', 'value' => $desc);

		$reg = $user->user_registered;
		if ($reg) {
			$rows[] = array('label' => '注册时间', 'value' => mysql2date('Y-m-d', $reg));
		}
		$last = mcp_umeta_get($uid, 'last_login', true);
		if ($last) $rows[] = array('label' => '最后登录', 'value' => is_numeric($last) ? date_i18n('Y-m-d H:i', $last) : (string)$last);

		$gender = mcp_umeta_get($uid, 'gender', true);
		if ($gender) $rows[] = array('label' => '性别', 'value' => (string)$gender);

		$addr = mcp_umeta_get($uid, 'address', true);
		if ($addr && ($isSelf || $isPublic('address'))) $rows[] = array('label' => '地址', 'value' => (string)$addr);

		/* 社交账号 */
		$social = array(
			'qq'     => 'QQ',
			'weixin' => '微信',
			'weibo'  => '微博',
			'github' => 'Github',
		);
		foreach ($social as $k => $label) {
			$v = mcp_umeta_get($uid, $k, true);
			if ($v && ($isSelf || $isPublic($k))) $rows[] = array('label' => $label, 'value' => (string)$v);
		}

		/* 统计与身份 */
		$lv = 0;
		if (function_exists('zib_get_user_level')) {
			$l = zib_get_user_level($uid);
			if (is_array($l)) $lv = (int)($l['level'] ?? 0);
			elseif (is_numeric($l)) $lv = (int)$l;
		}

		self::ok(array(
			'id'     => $uid,
			'name'   => $user->display_name,
			'avatar' => mcp_avatar_url($uid, 120),
			'avatarBadge' => mcp_avatar_badge($uid),
			'lv'     => $lv,
			'isSelf' => $isSelf ? 1 : 0,
			'following' => self::is_following($uid),
			'medal'  => self::wear_medal_payload($uid),
			'rows'   => $rows,
		));
	}

	/* ================================================================ 子比原生：资料隐私（privacy user meta） */
	public static function set_privacy() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('privacy', 20, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		// 子比 privacy meta 结构：array('hide_list'=>1,'hide_follow'=>1,...)
		$old = (array)mcp_umeta_get($uid, 'privacy', true);
		$new = is_array($old) ? $old : array();
		// 允许的字段白名单
		$allow = array('hide_list', 'hide_follow', 'hide_like', 'hide_favorite', 'hide_message', 'hide_privacy');
		foreach ($allow as $k) {
			if (isset($_REQUEST[$k])) $new[$k] = intval($_REQUEST[$k]) ? 1 : 0;
		}
		mcp_umeta_set($uid, 'privacy', $new);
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
			mcp_umeta_delete($uid, 'custom_avatar');
			mcp_umeta_delete($uid, 'custom_avatar_id');
			self::ok(array('avatar' => ''));
		}
		$url = esc_url_raw($url);
		if (!wp_http_validate_url($url)) self::err('头像地址无效', 400);
		// 必须是本站上传的附件，避免外链盗链
		$att = attachment_url_to_postid($url);
		if (!$att || !get_post($att)) self::err('请先在站内上传图片', 400);
		mcp_umeta_set($uid, 'custom_avatar', $url);
		mcp_umeta_set($uid, 'custom_avatar_id', $att);
		self::ok(array('avatar' => $url));
	}

	/* ================================================================ 编辑资料（昵称 / 签名 / 头像） */
	public static function update_profile() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('update_profile', 10, 60)) self::err('操作太快，稍后再试', 429);
		$uid = get_current_user_id();
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);

		$update = array('ID' => $uid);
		$changed = false;

		/* 昵称 → display_name：去空白，长度 2–30（插件无重名限制，直接沿用 WP 显示名） */
		if (array_key_exists('name', $_REQUEST)) {
			$name = trim(sanitize_text_field(wp_unslash((string)$_REQUEST['name'])));
			$len = mb_strlen($name, 'UTF-8');
			if ($len < 2 || $len > 30) self::err('昵称需为 2-30 个字符', 400);
			$update['display_name'] = $name;
			$changed = true;
		}

		/* 签名：子比主题使用 WP 自带 user description（user meta 'description'，
		   见 zibll/inc/functions/user/page.php 与 get_user_desc()），写入同一处 */
		$bioRaw = null;
		if (array_key_exists('desc', $_REQUEST)) {
			$bioRaw = $_REQUEST['desc'];
		} elseif (array_key_exists('bio', $_REQUEST)) {
			$bioRaw = $_REQUEST['bio'];
		}
		if ($bioRaw !== null) {
			$bio = trim(sanitize_textarea_field(wp_unslash((string)$bioRaw)));
			if (mb_strlen($bio, 'UTF-8') > 200) $bio = mb_substr($bio, 0, 200, 'UTF-8');
			$update['description'] = $bio;
			$changed = true;
		}

		$avatar = null;
		/* 头像：必须是本站上传的附件（与 set_avatar 同一套校验与 meta） */
		if (array_key_exists('avatar', $_REQUEST)) {
			$url = trim((string)$_REQUEST['avatar']);
			if ($url === '') {
				mcp_umeta_delete($uid, 'custom_avatar');
				mcp_umeta_delete($uid, 'custom_avatar_id');
				$avatar = '';
			} else {
				$url = esc_url_raw($url);
				if (!wp_http_validate_url($url)) self::err('头像地址无效', 400);
				$att = attachment_url_to_postid($url);
				if (!$att || !get_post($att)) self::err('请先在站内上传图片', 400);
				mcp_umeta_set($uid, 'custom_avatar', $url);
				mcp_umeta_set($uid, 'custom_avatar_id', $att);
				$avatar = $url;
			}
		}

		if ($changed) {
			$ret = wp_update_user($update);
			if (is_wp_error($ret)) self::err('保存失败：' . $ret->get_error_message(), 400);
		}

		if ($avatar === null) {
			$custom = (string)mcp_umeta_get($uid, 'custom_avatar', true);
			$avatar = $custom !== '' ? $custom : mcp_avatar_url($uid, 120);
		}
		$fresh = get_userdata($uid);
		self::ok(array(
			'name'   => $fresh ? $fresh->display_name : $user->display_name,
			'desc'   => (string)mcp_umeta_get($uid, 'description', true),
			'avatar' => $avatar,
		));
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
		$max = function_exists('zib_get_user_checkin_reward_continuous_max_day') ? (int)zib_get_user_checkin_reward_continuous_max_day() : 7;
		/* 【修正】旧实现 continuous = count(checkin_reward_days)，那是「本周期内已奖励的天数」
		   （满 7 天会被主题重置），不是连续签到天数。连续天数主题单独存在 checkin_continuous_day，
		   用 zib_get_user_checkin_continuous_day() 读取，与网站端「已连续签到 N 天」口径一致。 */
		$continuous = function_exists('zib_get_user_checkin_continuous_day')
			? (int)zib_get_user_checkin_continuous_day($uid)
			: (int)self::checkin_meta($uid, 'checkin_continuous_day');
		$today = self::checkin_today_reward($uid);
		return array(
			'all'        => function_exists('zib_get_user_checkin_all_day') ? (int)zib_get_user_checkin_all_day($uid) : (int)self::checkin_meta($uid, 'checkin_all_day'),
			'continuous' => $continuous,
			'max'        => $max,
			'today'      => $today,   // 本次签到所得奖励 {points, integral, day}；未签到时为今天可得
		);
	}

	/** 读签到相关 user meta：优先走主题 zib_get_user_meta（与主题读写路径一致），主题不在时退回 WP 原生 */
	private static function checkin_meta($uid, $key) {
		$v = function_exists('zib_get_user_meta') ? zib_get_user_meta($uid, $key, true) : mcp_umeta_get($uid, $key, true);
		return $v;
	}

	/** 连续奖励周期天数（主题固定 7） */
	private static function checkin_cycle_max() {
		return function_exists('zib_get_user_checkin_reward_continuous_max_day') ? (int)zib_get_user_checkin_reward_continuous_max_day() : 7;
	}

	/**
	 * 奖励表：第 1 天取 checkin_reward_points / checkin_reward_integral，
	 * 第 2..max 天取 continuous_checkin_reward 的 points_N / integral_N（与主题 zib_get_user_checkin_should_reward 同源）。
	 * 游客也按配置下发，供登录页预览。
	 */
	private static function checkin_reward_table() {
		$max  = self::checkin_cycle_max();
		$list = array();
		for ($day = 1; $day <= $max; $day++) {
			if ($day === 1) {
				$points   = (int)self::theme_pz('checkin_reward_points', 0);
				$integral = (int)self::theme_pz('checkin_reward_integral', 0);
			} else {
				$points   = (int)self::theme_pz('continuous_checkin_reward', 0, 'points_' . $day);
				$integral = (int)self::theme_pz('continuous_checkin_reward', 0, 'integral_' . $day);
			}
			$list[] = array('day' => $day, 'points' => $points, 'integral' => $integral);
		}
		return $list;
	}

	/**
	 * 下一次签到的奖励与「周期第几天」。
	 * 主题逻辑：day = zib_get_user_checkin_reward_continuous_day($uid) + 1，大于 max 则回到 1。
	 * 已签到时该值即「明天」在周期中的位置；未签到时即今天的位置。
	 */
	private static function checkin_next_reward($uid, $fallback_day = 1) {
		$day = (int)$fallback_day;
		if ($uid && function_exists('zib_get_user_checkin_reward_continuous_day')) {
			$day = (int)zib_get_user_checkin_reward_continuous_day($uid) + 1;
		}
		$max = self::checkin_cycle_max();
		if ($day > $max || $day < 1) $day = 1;

		$reward = array('points' => 0, 'integral' => 0);
		if ($uid && function_exists('zib_get_user_checkin_should_reward')) {
			$sr    = zib_get_user_checkin_should_reward($uid);
			$reward = array(
				'points'   => (int)($sr['points'] ?? 0),
				'integral' => (int)($sr['integral'] ?? 0),
			);
			$day = isset($sr['continuous_day']) ? (int)$sr['continuous_day'] : $day;
			if ($day > $max || $day < 1) $day = 1;
		} else {
			/* 主题函数缺失：按配置表自己算 */
			$table = self::checkin_reward_table();
			if (isset($table[$day - 1])) {
				$reward = array('points' => $table[$day - 1]['points'], 'integral' => $table[$day - 1]['integral']);
			}
		}
		return array('points' => $reward['points'], 'integral' => $reward['integral'], 'day' => $day);
	}

	/**
	 * 今日奖励：已签到 → checkin_detail[今天] 实得；未签到 → 今天签到可得（should_reward）。
	 * 返回 {points, integral, day}，day 为今天在周期中的位置。
	 */
	private static function checkin_today_reward($uid) {
		$today = date('Y-m-d', strtotime((string)current_time('mysql')));
		$detail = (array)self::checkin_meta($uid, 'checkin_detail');
		$row = (is_array($detail) && isset($detail[$today]) && is_array($detail[$today])) ? $detail[$today] : null;
		if ($row) {
			/* 今天已签：周期位置 = 本周期已奖励天数（含今天） */
			$day = function_exists('zib_get_user_checkin_reward_continuous_day') ? (int)zib_get_user_checkin_reward_continuous_day($uid) : 0;
			if ($day < 1) $day = 1;
			return array('points' => (int)($row['points'] ?? 0), 'integral' => (int)($row['integral'] ?? 0), 'day' => $day);
		}
		return self::checkin_next_reward($uid, 1);
	}

	/** 最近签到记录：checkin_detail = ['Y-m-d' => {integral, points, time}]，按日期倒序，最多 30 条 */
	private static function checkin_records($uid) {
		$detail = self::checkin_meta($uid, 'checkin_detail');
		if (!is_array($detail) || !$detail) return array();
		krsort($detail, SORT_STRING);   // 键是 Y-m-d，字符串倒序即日期倒序
		$out = array();
		foreach ($detail as $date => $row) {
			if (!is_array($row)) continue;
			$out[] = array(
				'date'     => (string)$date,
				'points'   => (int)($row['points'] ?? 0),
				'integral' => (int)($row['integral'] ?? 0),
				'time'     => (string)($row['time'] ?? ''),
			);
			if (count($out) >= 30) break;
		}
		return $out;
	}

	/**
	 * mobile_community_checkin_info（登录 + 游客）
	 *
	 * data 字段（原生签到页按此渲染）：
	 *   isLogin    是否登录
	 *   enabled    主题是否开启签到（checkin_s）
	 *   checked    今日是否已签到
	 *   all        累计签到天数            zib_get_user_checkin_all_day
	 *   continuous 当前连续签到天数        zib_get_user_checkin_continuous_day
	 *   max        连续奖励周期（7）        zib_get_user_checkin_reward_continuous_max_day
	 *   today      {points, integral, day} 今日已得奖励；未签到时为今天可得
	 *   next       {points, integral, day} 下一次签到（已签到=明天）的奖励与周期位置
	 *   rewards    [{day, points, integral}] × max  周期内每天奖励
	 *   records    [{date, points, integral, time}] 最近 30 条，日期倒序
	 *   points     积分余额 zibpay_get_user_points
	 *   integral   经验值   zib_get_user_integral
	 *   level      等级     zib_get_user_level
	 * 游客：isLogin=false，checked=false，数值字段为 0，records 为空，rewards / max / enabled 仍按配置下发。
	 */
	public static function checkin_info() {
		self::$t0 = microtime(true);
		$uid      = get_current_user_id();
		$is_login = ($uid && is_user_logged_in());

		$enabled = (bool)self::theme_pz('checkin_s', false);
		$max     = self::checkin_cycle_max();
		$rewards = self::checkin_reward_table();

		if (!$is_login) {
			$first = isset($rewards[0]) ? $rewards[0] : array('points' => 0, 'integral' => 0);
			self::ok(apply_filters('mcp_checkin_info', array(
				'isLogin'    => false,
				'enabled'    => $enabled,
				'checked'    => false,
				'all'        => 0,
				'continuous' => 0,
				'max'        => $max,
				'today'      => array('points' => 0, 'integral' => 0, 'day' => 1),
				'next'       => array('points' => $first['points'], 'integral' => $first['integral'], 'day' => 1),
				'rewards'    => $rewards,
				'records'    => array(),
				'points'     => 0,
				'integral'   => 0,
				'level'      => 0,
			), 0));
		}

		if (function_exists('zib_get_user_the_checkin_details')) {
			$checked = (bool)zib_get_user_the_checkin_details($uid);
		} else {
			/* 主题函数缺失：直接看 checkin_detail 里有没有今天 */
			$today  = date('Y-m-d', strtotime((string)current_time('mysql')));
			$detail = (array)self::checkin_meta($uid, 'checkin_detail');
			$checked = isset($detail[$today]);
		}

		$all = function_exists('zib_get_user_checkin_all_day') ? (int)zib_get_user_checkin_all_day($uid) : (int)self::checkin_meta($uid, 'checkin_all_day');
		$continuous = function_exists('zib_get_user_checkin_continuous_day')
			? (int)zib_get_user_checkin_continuous_day($uid)
			: (int)self::checkin_meta($uid, 'checkin_continuous_day');

		$points   = function_exists('zibpay_get_user_points') ? (int)zibpay_get_user_points($uid) : (int)mcp_umeta_get($uid, 'points', true);
		$integral = function_exists('zib_get_user_integral') ? (int)zib_get_user_integral($uid) : (int)mcp_umeta_get($uid, 'level_integral', true);
		if (function_exists('zib_get_user_level')) {
			$level = (int)zib_get_user_level($uid);
		} else {
			$level = (int)mcp_umeta_get($uid, 'level', true);
		}
		if ($level < 1) $level = 1;

		self::ok(apply_filters('mcp_checkin_info', array(
			'isLogin'    => true,
			'enabled'    => $enabled,
			'checked'    => $checked,
			'all'        => $all,
			'continuous' => $continuous,
			'max'        => $max,
			'today'      => self::checkin_today_reward($uid),
			'next'       => self::checkin_next_reward($uid, 1),
			'rewards'    => $rewards,
			'records'    => self::checkin_records($uid),
			'points'     => $points,
			'integral'   => $integral,
			'level'      => $level,
		), $uid));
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
		$ids = array_values(array_filter(array_map('intval', (array)mcp_umeta_get($uid, $metaKey, true))));

		// 获赞/收藏是帖子列表
		if ($type === 'liked' || $type === 'fav') {
			$posts = $ids ? get_posts(array('post__in' => $ids, 'post_type' => 'post', 'posts_per_page' => 30, 'post_status' => 'publish')) : array();
			$items = array();
			foreach ($posts as $p) {
				$items[] = array(
					'id'    => $p->ID,
					'title' => $p->post_title,
					'desc'  => wp_trim_words(wp_strip_all_tags($p->post_content), 40, '…'),
					'cover' => self::post_cover_url($p, 'thumbnail'),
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
				'avatar' => mcp_avatar_url($u->ID, 96),
				'lv'     => (int)mcp_umeta_get($u->ID, 'level', true),
				'desc'   => (string)mcp_umeta_get($u->ID, 'description', true),
			);
		}
		self::ok(array('type' => $type, 'items' => $items, 'isPost' => false));
	}

	/* ================================================================ App：账号注销（个人信息删除） */
	public static function delete_account() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!MCP_Security::rate_limit('delete_account', 3, 3600)) self::err('操作太频繁，请稍后再试', 429);

		$uid  = get_current_user_id();
		$user = get_userdata($uid);
		if (!$user) self::err('用户不存在', 404);
		/* 管理员账号不允许在 App 内自助注销，避免误删站点唯一管理员导致后台失联 */
		if (user_can($uid, 'manage_options') || in_array('administrator', (array)$user->roles, true)) {
			self::err('管理员账号不能在 App 内注销，请在 WordPress 后台「用户」中处理', 403);
		}

		$password = isset($_REQUEST['password']) ? (string)wp_unslash($_REQUEST['password']) : '';
		if ($password === '' || !wp_check_password($password, $user->user_pass, $uid)) {
			self::err('密码不正确', 403);
		}
		$confirm = isset($_REQUEST['confirm']) ? trim((string)wp_unslash($_REQUEST['confirm'])) : '';
		if ($confirm !== '注销' && strtoupper($confirm) !== 'DELETE') {
			self::err('请输入「注销」确认', 400);
		}

		if (!function_exists('wp_delete_user')) {
			require_once ABSPATH . 'wp-admin/includes/user.php';
		}
		if (!function_exists('wp_delete_user')) self::err('当前环境不支持注销用户', 500);

		/* 删除用户及其名下内容（WordPress：$reassign 为 null 时删除该用户的文章/链接）。
		   同时清理认证 Cookie，旧登录态立即失效。 */
		$deleted = wp_delete_user($uid);
		if (!$deleted) self::err('注销失败，请稍后重试或联系管理员', 500);
		wp_clear_auth_cookie();
		self::ok(array('deleted' => true, 'msg' => '账号已注销，感谢你的使用'));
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
				'likes' => 0, 'follow' => 0, 'fans' => 0, 'bg' => '', 'works' => 0, 'isSelf' => false,
				'following' => false, 'medal' => array()));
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
		$lv = (int)mcp_umeta_get($target, 'level', true);
		$lv = max(1, min((int)$lv, self::user_level_max()));
		list($follow, $fans) = self::user_follow_stats($target);
		/* 跟随子比主题：用户封面 cover_image；主题默认封面 user_cover_img */
		$bg     = mcp_umeta_get($target, 'cover_image', true);
		if (!$bg) $bg = mcp_umeta_get($target, 'mcp_cover', true); // App 内用户自定义背景
		if (!$bg) $bg = mcp_umeta_get($target, 'cover', true);
		if (!$bg && function_exists('get_user_cover_img_url')) $bg = get_user_cover_img_url($target);
		if (!$bg) $bg = mcp_get_opt('default_cover');
		$works  = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$target
		));

		/* 能力位：只描述「当前登录者」$self 能做什么，不是被查看的 $target；
		   判定口径与 audit_list（posts_audit || manage_options）、plate_admin_data（plate_add）保持一致。
		   未登录访问他人主页（$self=0）给 null，前端据此不显示管理类入口。 */
		$caps = $self ? array(
			'audit'      => (function_exists('zib_bbs_user_can') && zib_bbs_user_can($self, 'posts_audit')) || current_user_can('manage_options'),
			'plateAdmin' => function_exists('zib_bbs_current_user_can') ? (bool)zib_bbs_current_user_can('plate_add') : true,
		) : null;

		self::ok(apply_filters('mcp_user_data', array(
			'logged' => true,
			'isSelf' => $isSelf,
			'following' => self::is_following($target),
			'id'     => intval($target),
			'name'   => $tu->display_name,
			'desc'   => (string)mcp_umeta_get($target, 'description', true),
			'avatar' => mcp_avatar_url($target, 120),
			'lv'     => $lv,
			'uid'    => $tu->user_login,
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
			'medal'  => self::wear_medal_payload($target),
			/* 资料隐私只对本人返回（子比 privacy user meta）。
			   【问题】原来完全没返回这个字段，导致 App 里每次打开「资料隐私」弹窗
			   读到的都是空对象 —— 已保存的勾选状态丢失，看起来「每次都要重新设置」。 */
			'privacy' => $isSelf ? (function ($u) {
				$p = mcp_umeta_get($u, 'privacy', true);
				return is_array($p) ? $p : array();
			})($target) : new stdClass(),
			/* 当前登录者的能力位（见上方 $caps 说明）；未登录时为 null */
			'caps'   => $caps,
		), $target));
	}

}
