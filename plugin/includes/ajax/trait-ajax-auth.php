<?php
/**
 * MCP_Ajax_Auth —— Auth 域接口（登录 / 注册 / 找回 / 免密 / 第三方 / 绑定 / 验证码）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第五批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Auth;` 引入：
 * 共享 helper（ok / err / account_capabilities / ban_status_payload / theme_pz / user_follow_stats / user_level_max 等）留在主类；
 * Auth 专用 helper（bind_* / captcha_issue / captcha_check / signup_captcha_check / signin_captcha_check /
 * find_user_by_target / user_payload）随本 trait。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Auth {

	/* ================================================================ App：第三方 OAuth 授权入口地址 */
	public static function oauth_url() {
		$type = sanitize_key($_REQUEST['type'] ?? '');
		if (!in_array($type, array('qq','weixin','weixingzh','weibo','douyin','gitee','baidu','alipay','dingtalk','huawei','xiaomi','github','google','microsoft','facebook','twitter','apple'), true)) {
			self::err('不支持的登录方式', 400);
		}
		if (!function_exists('zib_get_oauth_login_url')) self::err('站点主题未提供第三方登录', 400);
		$rurl = !empty($_REQUEST['rurl']) ? esc_url_raw(wp_unslash($_REQUEST['rurl'])) : home_url('/');
		$url = zib_get_oauth_login_url($type, $rurl);
		if (!$url) self::err('该第三方登录方式未启用', 400);
		if (!empty($_REQUEST['bind'])) {
			$url = add_query_arg('bind', $type, $url);
		}
		self::ok(array('type' => $type, 'url' => (string)$url));
	}

	/** 账户与安全：手机/邮箱/微信/QQ 绑定状态（全部读主题与 WP 原生字段） */
	public static function get_bindings() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0));
		$uid  = get_current_user_id();
		$user = get_userdata($uid);

		$mask = function ($s, $keepHead = 3, $keepTail = 4) {
			$s = (string)$s;
			$n = mb_strlen($s);
			if ($n <= $keepHead + $keepTail) return $s;
			return mb_substr($s, 0, $keepHead) . str_repeat('*', $n - $keepHead - $keepTail) . mb_substr($s, -$keepTail);
		};
		$maskMail = function ($m) {
			$m = (string)$m;
			if (strpos($m, '@') === false) return $m;
			list($a, $d) = explode('@', $m, 2);
			$a2 = mb_strlen($a) <= 2 ? mb_substr($a, 0, 1) . '***' : mb_substr($a, 0, 2) . '***';
			return $a2 . '@' . $d;
		};

		$phone = (string)mcp_umeta_get($uid, 'phone_number', true);
		$out = array(
			'logged' => 1,
			'phone'  => array(
				'bound'  => $phone !== '' ? 1 : 0,
				'masked' => $phone !== '' ? $mask($phone) : '',
			),
			'email'  => array(
				'bound'  => ($user && $user->user_email) ? 1 : 0,
				'masked' => ($user && $user->user_email) ? $maskMail($user->user_email) : '',
			),
		);

		/* 第三方：oauth_{type}_openid（兼容旧键） */
		foreach (array('wechat' => '微信', 'weixin' => '微信', 'weixingzh' => '微信公众号', 'qq' => 'QQ', 'weibo' => '微博') as $t => $nm) {
			$openid = (string)mcp_umeta_get($uid, 'oauth_' . $t . '_openid', true);
			if ($openid === '') continue;
			$key = ($t === 'weixin' || $t === 'weixingzh') ? 'wechat' : $t;
			if (!isset($out[$key])) {
				$out[$key] = array('bound' => 1, 'name' => $nm, 'title' => $nm);
			}
		}
		/* 未绑定的也给占位，前端好显示「去绑定」 */
		foreach (array('wechat' => '微信', 'qq' => 'QQ') as $k => $nm) {
			if (!isset($out[$k])) $out[$k] = array('bound' => 0, 'name' => '', 'title' => $nm);
		}

		/* 全量渠道：已启用 OAuth + 已绑定但暂时关闭开关的渠道；App 动态渲染绑定/解绑 */
		$account = self::account_capabilities();
		$type_names = array();
		if (function_exists('zib_get_social_type_data')) {
			$data = zib_get_social_type_data();
			if (is_array($data)) foreach ($data as $k => $v) if (is_array($v) && !empty($v['name'])) $type_names[$k] = (string)$v['name'];
		}
		$all_types = !empty($account['oauthSupported']) ? $account['oauthSupported'] : array_keys($type_names);
		$providers = array();
		foreach ($all_types as $t) {
			$openid = (string)mcp_umeta_get($uid, 'oauth_' . $t . '_openid', true);
			$enabled = in_array($t, $account['oauth'], true);
			if (!$enabled && $openid === '') continue;
			$info = mcp_umeta_get($uid, 'oauth_' . $t . '_getUserInfo', true);
			$name = '';
			if (is_array($info)) $name = (string)($info['name'] ?? ($info['nick_name'] ?? ''));
			$providers[] = array(
				'type'   => $t,
				'title'  => isset($type_names[$t]) ? $type_names[$t] : $t,
				'bound'  => $openid !== '' ? 1 : 0,
				'name'   => $name,
			);
		}
		$out['providers'] = $providers;

		self::ok($out);
	}

	/** 第三方账号解绑（对齐主题 user_oauth_untying：删除 openid / getUserInfo，校验归属） */
	public static function oauth_untying() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('oauth_untying', 20, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid = get_current_user_id();
		$type = sanitize_key((string)($_REQUEST['type'] ?? ''));
		$account = self::account_capabilities();
		$allow = !empty($account['oauthSupported']) ? $account['oauthSupported'] : array('qq','weixin','weixingzh','weibo','douyin','gitee','baidu','alipay','dingtalk','huawei','xiaomi','github','google','microsoft','facebook','twitter','apple');
		if ($type === '' || !in_array($type, $allow, true)) self::err('不支持的第三方账号类型', 400);
		$openid = (string)mcp_umeta_get($uid, 'oauth_' . $type . '_openid', true);
		if ($openid === '') self::err('尚未绑定该第三方账号', 400);
		delete_user_meta($uid, 'oauth_' . $type . '_openid');
		mcp_umeta_set($uid, 'oauth_' . $type . '_getUserInfo', false);
		do_action('zib_user_oauth_untying', $uid, $type);
		self::ok(array('unbound' => 1, 'type' => $type, 'msg' => '已解除绑定'));
	}

	/**
	 * 账号绑定：发送验证码（邮箱/手机号）。
	 * 参数：type=email|phone，purpose=old|new，target（purpose=new 时必填）。
	 * 原邮箱/原手机号修改必须先在 purpose=old 流程验证通过（old_ok 30 分钟有效）。
	 */
	public static function bind_send() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$account = self::account_capabilities();
		if ($type === 'phone' && empty($account['bindPhone'])) self::err('站点未开启手机号绑定', 400);
		$purpose = (($_REQUEST['purpose'] ?? '') === 'old') ? 'old' : 'new';
		$current = self::bind_current_value($uid, $type);

		if ($purpose === 'old') {
			if ($current === '') self::err($type === 'email' ? '当前未绑定邮箱' : '当前未绑定手机号', 400);
			$target = $current;
		} else {
			$need_old = ($current !== '') && !($type === 'email' && empty($account['emailCaptch']));
			if ($need_old && !get_transient(self::bind_old_ok_key($uid, $type))) {
				self::err($type === 'email' ? '请先验证原邮箱' : '请先验证原手机号', 400);
			}
			$target = trim((string)($_REQUEST['target'] ?? ''));
			if (!self::bind_valid_target($type, $target)) {
				self::err($type === 'email' ? '邮箱格式错误' : '手机号码格式有误', 400);
			}
			if ($current !== '' && strcasecmp($current, $target) === 0) {
				self::err($type === 'email' ? '修改邮箱不能与现邮箱相同' : '手机号不能与现手机号相同', 400);
			}
			if (self::bind_target_taken($uid, $type, $target)) {
				self::err($type === 'email' ? '该邮箱已有绑定账号' : '该手机号已被绑定', 400);
			}
		}

		$cdkey = 'mcp_bind_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);

		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code);
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);

		set_transient(self::bind_code_key($uid, $type, $purpose), array(
			'hash'     => password_hash($code, PASSWORD_DEFAULT),
			'target'   => $target,
			'exp'      => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);

		self::ok(array(
			'sent'    => 1,
			'type'    => $type,
			'purpose' => $purpose,
			'msg'     => $purpose === 'old'
				? ('验证码已发送至原' . ($type === 'email' ? '邮箱' : '手机'))
				: '验证码已发送',
			'target'  => self::bind_mask($type, $target),
		));
	}

	/** 验证原邮箱/原手机号（修改绑定前的前置步骤）→ 写入 old_ok 30 分钟 */
	public static function bind_verify_old() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$current = self::bind_current_value($uid, $type);
		if ($current === '') self::err($type === 'email' ? '当前未绑定邮箱' : '当前未绑定手机号', 400);
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($code === '') self::err('请输入验证码', 400);
		$check = self::bind_check_code($uid, $type, 'old', $current, $code);
		if (!empty($check['error'])) self::err((string)($check['msg'] ?? '验证码错误'), 400);
		set_transient(self::bind_old_ok_key($uid, $type), 1, 1800);
		self::ok(array('verified' => 1, 'msg' => $type === 'email' ? '原邮箱验证成功' : '原手机号验证成功'));
	}

	/** 提交绑定/修改：校验新目标验证码 → 更新 WP 邮箱或主题 phone_number，并触发主题钩子 */
	public static function bind_commit() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('bind_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid  = get_current_user_id();
		$type = self::bind_norm_type($_REQUEST['type'] ?? '');
		if (!$type) self::err('参数错误', 400);
		$account = self::account_capabilities();
		if ($type === 'phone' && empty($account['bindPhone'])) self::err('站点未开启手机号绑定', 400);
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if (!self::bind_valid_target($type, $target)) {
			self::err($type === 'email' ? '邮箱格式错误' : '手机号码格式有误', 400);
		}
		$current = self::bind_current_value($uid, $type);
		$need_old = ($current !== '') && !($type === 'email' && empty($account['emailCaptch']));
		if ($need_old && !get_transient(self::bind_old_ok_key($uid, $type))) {
			self::err($type === 'email' ? '请先验证原邮箱' : '请先验证原手机号', 400);
		}
		if ($current !== '' && strcasecmp($current, $target) === 0) {
			self::err($type === 'email' ? '修改邮箱不能与现邮箱相同' : '手机号不能与现手机号相同', 400);
		}
		if (self::bind_target_taken($uid, $type, $target)) {
			self::err($type === 'email' ? '该邮箱已有绑定账号' : '该手机号已被绑定', 400);
		}
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($code === '') self::err('请输入验证码', 400);
		$check = self::bind_check_code($uid, $type, 'new', $target, $code);
		if (!empty($check['error'])) self::err((string)($check['msg'] ?? '验证码错误'), 400);

		if ($type === 'email') {
			$r = wp_update_user(array('ID' => $uid, 'user_email' => $target));
			if (is_wp_error($r)) self::err($r->get_error_message(), 400);
			do_action('zib_user_bind_email', $uid, $target, $current);
		} else {
			update_user_meta($uid, 'phone_number', $target);
			if ($current !== '') do_action('zib_user_update_bind_phone', $uid, $target, $current);
			do_action('zib_user_bind_phone', $uid, $target, $current);
		}
		delete_transient(self::bind_old_ok_key($uid, $type));
		self::ok(array(
			'bound' => 1,
			'type'  => $type,
			'msg'   => $type === 'email'
				? ($current !== '' ? '邮箱修改成功' : '邮箱绑定成功')
				: ($current !== '' ? '手机号修改成功' : '手机号绑定成功'),
		));
	}

	private static function bind_norm_type($t) {
		$t = (string)$t;
		return ($t === 'email' || $t === 'phone') ? $t : '';
	}

	private static function bind_code_key($uid, $type, $purpose) {
		return 'mcp_bind_' . $purpose . '_' . $type . '_' . (int)$uid;
	}

	private static function bind_old_ok_key($uid, $type) {
		return 'mcp_bind_oldok_' . $type . '_' . (int)$uid;
	}

	private static function bind_current_value($uid, $type) {
		if ($type === 'email') {
			$u = get_userdata($uid);
			return ($u && !empty($u->user_email)) ? strtolower(trim((string)$u->user_email)) : '';
		}
		return trim((string)get_user_meta($uid, 'phone_number', true));
	}

	private static function bind_valid_target($type, $target) {
		if ($target === '') return false;
		if ($type === 'email') return (bool)filter_var($target, FILTER_VALIDATE_EMAIL);
		if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) return (bool)ZibSMS::is_phonenumber($target);
		return (bool)preg_match('/^1[3-9]\d{9}$/', $target);
	}

	private static function bind_target_taken($uid, $type, $target) {
		if ($type === 'email') {
			$id = function_exists('email_exists') ? email_exists($target) : 0;
			return $id && (int)$id !== (int)$uid;
		}
		if (function_exists('zib_get_user_by')) {
			$u = zib_get_user_by('phone', $target);
			if ($u && isset($u->ID)) return (int)$u->ID !== (int)$uid;
		}
		if (class_exists('WP_User_Query')) {
			$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'fields' => 'ID', 'number' => 1));
			$ids = $q->get_results();
			return !empty($ids) && (int)$ids[0] !== (int)$uid;
		}
		return false;
	}

	private static function bind_mask($type, $target) {
		$s = (string)$target;
		if ($type === 'email') {
			if (strpos($s, '@') === false) return $s;
			list($a, $d) = explode('@', $s, 2);
			return (mb_strlen($a) <= 2 ? mb_substr($a, 0, 1) . '***' : mb_substr($a, 0, 2) . '***') . '@' . $d;
		}
		$n = strlen($s);
		return $n >= 7 ? substr($s, 0, 3) . str_repeat('*', $n - 7) . substr($s, -4) : $s;
	}

	private static function bind_send_code($type, $target, $code, $scene = 'bind') {
		if ($type === 'email') {
			$site = function_exists('get_bloginfo') ? get_bloginfo('name') : '网站';
			if ($scene === 'signin') {
				$subject = '[' . $site . '] 登录验证码';
				$body = "您正在登录网站，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			} elseif ($scene === 'signup') {
				$subject = '[' . $site . '] 注册验证码';
				$body = "您正在注册账号，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			} else {
				$subject = '[' . $site . '] 邮箱绑定验证码';
				$body = "您正在绑定或修改邮箱，验证码为：{$code}\n\n验证码 10 分钟内有效，请勿泄露给他人。\n如非本人操作请忽略本邮件。";
			}
			$ok = wp_mail($target, $subject, $body);
			return $ok ? array('error' => 0, 'msg' => '验证码已发送至您的邮箱') : array('error' => 1, 'msg' => '验证码发送失败，请稍后重试');
		}
		if (!class_exists('ZibSMS')) return array('error' => 1, 'msg' => '站点未配置短信服务，请联系管理员');
		$res = ZibSMS::send($target, $code);
		if (is_array($res) && empty($res['error']) && !empty($res['result'])) {
			return array('error' => 0, 'msg' => (string)($res['msg'] ?? '验证码短信已发送'));
		}
		return array('error' => 1, 'msg' => is_array($res) && !empty($res['msg']) ? (string)$res['msg'] : '短信发送失败，请稍后重试');
	}

	private static function bind_check_code($uid, $type, $purpose, $target, $code) {
		$key = self::bind_code_key($uid, $type, $purpose);
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) return array('error' => 1, 'msg' => '请先获取验证码');
		if ((int)($stored['exp'] ?? 0) < time()) {
			delete_transient($key);
			return array('error' => 1, 'msg' => '验证码已过期，请重新获取');
		}
		if (strcasecmp((string)($stored['target'] ?? ''), (string)$target) !== 0) {
			return array('error' => 1, 'msg' => '验证码与当前绑定目标不匹配');
		}
		if (!password_verify((string)$code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			return array('error' => 1, 'msg' => '验证码错误');
		}
		delete_transient($key);
		return array('error' => 0);
	}

	/**
	 * 注册开闸状态：是否允许注册、是否强制人机验证。
	 * 站点开了验证码时不在 App 内硬闯 —— 注册请求必须过验证，
	 * 这里如实把状态告诉前端，由前端决定走「App 内注册」还是「去网页注册」。
	 */
	public static function reg_status() {
		$open = (bool)get_option('users_can_register');
		$verify = function_exists('_pz') ? (string)_pz('user_verification_type', 'slider') : '';
		$needVerify = false;
		/* 只在站点把验证绑到注册流程时才算需要 */
		if ($verify && $verify !== 'none') {
			$needVerify = (bool)_pz('user_signup_verification_s', false);
		}
		self::ok(array(
			'open'       => $open ? 1 : 0,
			'needVerify' => $needVerify ? 1 : 0,
			'verifyType' => $verify,
			'minPass'    => 6,
			'logged'     => is_user_logged_in() ? 1 : 0,
			'account'    => self::account_capabilities(),
		));
	}

	/** 注册验证码：按主题 user_signup_captch / captch_type 发送邮箱/手机验证码。 */
	public static function signup_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signup_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signupCaptcha'])) self::err('本站注册无需验证码', 400);
		$type = $account['signupCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		if ($type === 'email') {
			if (!filter_var($target, FILTER_VALIDATE_EMAIL)) self::err('邮箱格式错误', 400);
			if (email_exists($target)) self::err('该邮箱已注册，请登录', 400);
		} else {
			if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
				$ok_phone = (bool)ZibSMS::is_phonenumber($target);
				if (!$ok_phone) self::err('手机号码格式有误', 400);
			} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
				self::err('手机号码格式有误', 400);
			}
			if (self::find_user_by_target('phone', $target)) self::err('该手机号已注册，请登录', 400);
		}
		$cdkey = 'mcp_signup_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'signup');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_signup_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => '验证码已发送'));
	}

	/** 注册人机验证：按主题 user_verification_type 下发图形验证码或滑块拼图。 */
	public static function signup_captcha() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signup_captcha', 30, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signupVerify'])) self::err('本站注册无需人机验证', 400);
		self::captcha_issue('signup');
	}

	/** 登录人机验证：按主题 user_verification_type 下发图形验证码或滑块拼图。 */
	public static function signin_captcha() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_captcha', 30, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['signinVerify'])) self::err('本站登录无需人机验证', 400);
		self::captcha_issue('signin');
	}

	/** 生成并下发图形验证码/滑块拼图；$scope=signup|signin，校验时按 token 一次性消费。 */
	private static function captcha_issue($scope) {
		if (!function_exists('imagecreatetruecolor')) self::err('服务器未启用图形验证码组件', 500);
		$theme_type = function_exists('_pz') ? (string)_pz('user_verification_type', 'slider') : 'slider';
		$kind = ($theme_type === 'image') ? 'image' : 'slider';
		$token = bin2hex(random_bytes(16));

		if ($kind === 'image') {
			$chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
			$code = '';
			for ($i = 0; $i < 4; $i++) $code .= $chars[random_int(0, strlen($chars) - 1)];
			$w = 120; $h = 44;
			$img = imagecreatetruecolor($w, $h);
			$bg = imagecolorallocate($img, 246, 247, 250);
			imagefilledrectangle($img, 0, 0, $w, $h, $bg);
			for ($i = 0; $i < 6; $i++) {
				$line = imagecolorallocate($img, random_int(170, 220), random_int(170, 220), random_int(170, 220));
				imageline($img, random_int(0, $w), random_int(0, $h), random_int(0, $w), random_int(0, $h), $line);
			}
			$font = function_exists('get_template_directory') ? get_template_directory() . '/fonts/img-code.ttf' : '';
			for ($i = 0; $i < 4; $i++) {
				$color = imagecolorallocate($img, random_int(30, 120), random_int(30, 120), random_int(30, 120));
				if ($font && is_file($font) && function_exists('imagettftext')) {
					imagettftext($img, 20, random_int(-18, 18), 10 + $i * 26, 31, $color, $font, $code[$i]);
				} else {
					imagestring($img, 5, 12 + $i * 26, 14, $code[$i], $color);
				}
			}
			ob_start();
			imagejpeg($img, null, 86);
			$raw = ob_get_clean();
			imagedestroy($img);
			set_transient('mcp_' . $scope . '_captcha_' . $token, array('kind' => 'image', 'answer' => strtolower($code), 'exp' => time() + 300), 300);
			self::ok(array(
				'type' => 'image', 'token' => $token,
				'img' => 'data:image/jpeg;base64,' . base64_encode((string)$raw),
				'hint' => '请输入图片中的 4 位字符',
			));
		}

		/* 滑块拼图：278x170 背景 + 42x42 拼图块；只下发缺口纵坐标，不下发横坐标 */
		$w = 278; $h = 170; $side = 42;
		$clean = imagecreatetruecolor($w, $h);
		$src = null;
		if (function_exists('get_template_directory')) {
			$files = glob(get_template_directory() . '/img/captcha/*.jpg');
			if (is_array($files) && $files) $src = @imagecreatefromjpeg($files[array_rand($files)]);
		}
		if ($src) {
			imagecopyresampled($clean, $src, 0, 0, 0, 0, $w, $h, imagesx($src), imagesy($src));
			imagedestroy($src);
		} else {
			$c1 = imagecolorallocate($clean, random_int(120, 200), random_int(140, 210), random_int(180, 230));
			imagefilledrectangle($clean, 0, 0, $w, $h, $c1);
			for ($i = 0; $i < 8; $i++) {
				$col = imagecolorallocate($clean, random_int(80, 200), random_int(80, 200), random_int(80, 200));
				imagefilledellipse($clean, random_int(0, $w), random_int(0, $h), random_int(30, 90), random_int(30, 90), $col);
			}
		}
		$x = random_int(70, $w - $side - 10);
		$y = random_int(20, $h - $side - 20);
		$piece = imagecreatetruecolor($side, $side);
		imagecopy($piece, $clean, 0, 0, $x, $y, $side, $side);
		$border = imagecolorallocate($piece, 255, 255, 255);
		imagerectangle($piece, 0, 0, $side - 1, $side - 1, $border);
		$hole = imagecolorallocate($clean, 35, 38, 48);
		imagefilledrectangle($clean, $x, $y, $x + $side - 1, $y + $side - 1, $hole);
		ob_start(); imagejpeg($clean, null, 82); $bg_raw = ob_get_clean();
		ob_start(); imagepng($piece); $piece_raw = ob_get_clean();
		imagedestroy($clean); imagedestroy($piece);
		set_transient('mcp_' . $scope . '_captcha_' . $token, array('kind' => 'slider', 'x' => $x, 'exp' => time() + 300, 'attempts' => 0), 300);
		self::ok(array(
			'type' => 'slider', 'token' => $token,
			'bg' => 'data:image/jpeg;base64,' . base64_encode((string)$bg_raw),
			'piece' => 'data:image/png;base64,' . base64_encode((string)$piece_raw),
			'y' => $y, 'x' => 0, 'width' => $w, 'height' => $h, 'pieceSize' => $side,
			'hint' => '拖动滑块，将拼图块对齐缺口',
		));
	}

	private static function signup_captcha_check() { return self::captcha_check('signup'); }

	private static function signin_captcha_check() { return self::captcha_check('signin'); }

	/** 校验人机验证（一次性消费），$scope=signup|signin；返回 true 或错误消息。 */
	private static function captcha_check($scope) {
		$token = sanitize_text_field(wp_unslash($_REQUEST['captcha_token'] ?? ''));
		if ($token === '') return '请先完成人机验证';
		$key = 'mcp_' . $scope . '_captcha_' . $token;
		$st = get_transient($key);
		if (!is_array($st)) return '人机验证已过期，请刷新后重试';
		if ((int)($st['exp'] ?? 0) < time()) { delete_transient($key); return '人机验证已过期，请刷新后重试'; }
		if (($st['kind'] ?? '') === 'image') {
			$answer = strtolower(trim((string)($_REQUEST['captcha_answer'] ?? '')));
			if ($answer === '' || !hash_equals((string)($st['answer'] ?? ''), $answer)) return '图形验证码错误';
			delete_transient($key);
			return true;
		}
		if (($st['kind'] ?? '') === 'slider') {
			$offset = isset($_REQUEST['captcha_offset']) ? (int)$_REQUEST['captcha_offset'] : -999;
			if (abs($offset - (int)($st['x'] ?? -100)) > 8) {
				$st['attempts'] = (int)($st['attempts'] ?? 0) + 1;
				if ($st['attempts'] >= 5) delete_transient($key);
				else set_transient($key, $st, max(1, (int)$st['exp'] - time()));
				return '滑块位置不正确，请重试';
			}
			delete_transient($key);
			return true;
		}
		delete_transient($key);
		return '人机验证类型不支持';
	}

	/** App 原生注册：邀请码 + 邮箱/手机验证码 + 协议勾选 + 人机验证。 */
	public static function app_register() {
		if (is_user_logged_in()) self::err('你已经登录了', 400);
		$account = self::account_capabilities();
		if (!empty($account['closeSign']) || !empty($account['closeSignup'])) {
			self::err('本站暂未开放注册', 403, array('account' => $account));
		}
		if (!get_option('users_can_register') || empty($account['signupOpen'])) self::err('本站暂未开放注册', 403, array('account' => $account));

		$name  = sanitize_user(wp_unslash($_REQUEST['name'] ?? ''), true);
		$pass  = (string)wp_unslash($_REQUEST['password2'] ?? '');
		$pass2 = (string)wp_unslash($_REQUEST['repassword'] ?? '');
		$emailInput = sanitize_email(wp_unslash($_REQUEST['email'] ?? ''));
		$type = $account['signupCaptchaType'] === 'phone' ? 'phone' : 'email';
		$signupCaptcha = !empty($account['signupCaptcha']);

		if ($name === '') self::err('请填写用户名', 400);
		$passLen = function_exists('mb_strlen') ? mb_strlen($pass) : strlen($pass);
		if ($passLen < 6) self::err('密码至少 6 位', 400);
		$needConfirm = !(!empty($account['signupNoRepass']) && $signupCaptcha);
		if ($needConfirm && $pass !== $pass2) self::err('两次输入的密码不一致', 400);

		/* 邮箱/手机：验证码模式按主题 captch_type 选择目标 */
		$target = '';
		if ($signupCaptcha) {
			if ($type === 'email') {
				$target = $emailInput;
				if ($target === '' || !is_email($target)) self::err('请填写有效的邮箱', 400);
				if (email_exists($target)) self::err('该邮箱已注册，请登录', 400);
			} else {
				$target = trim((string)wp_unslash($_REQUEST['phone'] ?? ''));
				if ($target === '') self::err('请填写手机号', 400);
				if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
					$ok_phone = (bool)ZibSMS::is_phonenumber($target);
					if (!$ok_phone) self::err('手机号码格式有误', 400);
				} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
					self::err('手机号码格式有误', 400);
				}
				if (self::find_user_by_target('phone', $target)) self::err('该手机号已注册，请登录', 400);
				if ($emailInput === '' || !is_email($emailInput)) self::err('请填写有效的邮箱', 400);
				if (email_exists($emailInput)) self::err('该邮箱已注册，请登录', 400);
			}
			$signupCode = trim((string)wp_unslash($_REQUEST['signup_code'] ?? ''));
			if ($signupCode === '') self::err($type === 'email' ? '请输入邮箱验证码' : '请输入短信验证码', 400);
			$email = $emailInput;
		} else {
			$email = $emailInput;
			if ($email === '' || !is_email($email)) self::err('请填写有效的邮箱', 400);
			if (email_exists($email)) self::err('该邮箱已注册，请登录', 400);
		}

		if (username_exists($name)) self::err('这个用户名已被占用', 400);

		/* 用户协议勾选 */
		if (!empty($account['agreement']) && empty($_REQUEST['agree'])) {
			self::err('请先阅读并同意用户协议和隐私政策', 400);
		}

		/* 邀请码 */
		$inviteObj = false;
		$inviteCode = trim((string)wp_unslash($_REQUEST['invite_code'] ?? ''));
		if (!empty($account['inviteRequired']) && $inviteCode === '') self::err('请输入邀请码', 400);
		if ($inviteCode !== '') {
			if (!function_exists('zib_get_valid_invit_code')) self::err('邀请码验证组件不可用，请稍后再试', 500);
			$code_sql = function_exists('esc_sql') ? esc_sql($inviteCode) : addslashes($inviteCode);
			$inviteObj = zib_get_valid_invit_code($code_sql);
			if (empty($inviteObj->id)) self::err('邀请码无效或已使用', 400);
		}

		/* 人机验证（图形验证码 / 滑块） */
		if (!empty($account['signupVerify'])) {
			$v = self::signup_captcha_check();
			if ($v !== true) self::err((string)$v, 400);
		}

		/* 邮箱/手机验证码放在其他校验之后消费，避免邀请码/协议错误时浪费验证码 */
		if ($signupCaptcha) {
			$code = isset($signupCode) ? $signupCode : '';
			$ckey = 'mcp_signup_code_' . $type . '_' . md5(strtolower($target));
			$stored = get_transient($ckey);
			if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
			if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($ckey); self::err('验证码已过期，请重新获取', 400); }
			if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
			if (!password_verify($code, (string)$stored['hash'])) {
				$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
				if ($stored['attempts'] >= 5) delete_transient($ckey);
				else set_transient($ckey, $stored, max(1, (int)$stored['exp'] - time()));
				self::err('验证码错误', 400);
			}
			delete_transient($ckey);
		}

		$uid = wp_create_user($name, $pass, $email);
		if (is_wp_error($uid)) self::err($uid->get_error_message(), 400);
		if (!$uid) self::err('注册失败，请稍后再试', 500);

		$role = get_option('default_role') ?: 'subscriber';
		$u = new WP_User($uid);
		$u->set_role($role);

		if ($inviteObj && function_exists('zib_use_invit_code')) {
			zib_use_invit_code($uid, $inviteObj);
		}
		if ($type === 'phone' && $signupCaptcha) {
			update_user_meta($uid, 'phone_number', $target);
		}

		wp_set_current_user($uid);
		wp_set_auth_cookie($uid, true, is_ssl());
		do_action('wp_login', $name, get_user_by('id', $uid));
		self::ok(array(
			'id' => (int)$uid, 'name' => $name, 'logged' => 1,
			'msg' => '注册成功，欢迎您：' . $name, 'account' => $account,
		));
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

		$lv = (int)mcp_umeta_get($uid, 'level', true);
		$lv = max(1, min((int)$lv, self::user_level_max()));

		// 关注/粉丝：与子比同源（follow-user / followed-user）
		list($follow, $fans) = self::user_follow_stats($uid);
		/* 跟随子比主题：用户封面 cover_image；主题默认封面 user_cover_img */
		$bg     = mcp_umeta_get($uid, 'cover_image', true);
		if (!$bg) $bg = mcp_umeta_get($uid, 'mcp_cover', true);
		if (!$bg) $bg = mcp_umeta_get($uid, 'cover', true);
		if (!$bg && function_exists('get_user_cover_img_url')) $bg = get_user_cover_img_url($uid);
		if (!$bg) $bg = mcp_get_opt('default_cover');

		$works = (int)$wpdb->get_var($wpdb->prepare(
			"SELECT COUNT(*) FROM {$wpdb->posts} WHERE post_author = %d AND post_status = 'publish' AND post_type IN ('post','forum_post')",
			$uid
		));

		return apply_filters('mcp_user_data', array(
			'logged' => true,
			'id'     => intval($uid),
			'name'   => $u ? $u->display_name : '',
			'desc'   => (string)mcp_umeta_get($uid, 'description', true),
			'avatar' => mcp_avatar_url($uid, 120),
			'lv'     => $lv,
			'uid'    => $u ? $u->user_login : '',
			'likes'  => max(0, $likes),
			'follow' => $follow,
			'fans'   => $fans,
			'bg'     => $bg ? $bg : '',
			'works'  => $works,
			/* 资料隐私：登录/刷新用户资料时一并带回，弹窗才能显示已保存的勾选状态 */
			'privacy' => (function ($u) {
				$p = mcp_umeta_get($u, 'privacy', true);
				return is_array($p) ? $p : array();
			})($uid),
		), $uid);
	}

	/* ================================================================ App 内登录（SPA 弹窗直连，无页面跳转） */
	public static function app_login() {
		self::$t0 = microtime(true);

		/* 统一账号能力：主题关闭注册/登录或关闭账号密码登录时，App 登录接口也必须拦住 */
		$account = self::account_capabilities();
		if (!empty($account['closeSign'])) {
			self::err('站点已关闭注册/登录功能', 403, array('account' => $account));
		}
		if (!empty($account['closeSignin'])) {
			self::err('站点已关闭账号密码登录', 403, array('account' => $account));
		}

		// 已登录直接返回资料（幂等）
		if (is_user_logged_in()) {
			$payload = self::user_payload(get_current_user_id());
			$payload['account'] = $account;
			self::ok($payload);
		}

		if (!MCP_Security::rate_limit('login', 10, 600)) self::err('尝试过于频繁，请 10 分钟后再试', 429);
		$log = isset($_REQUEST['log']) ? wp_unslash($_REQUEST['log']) : '';
		$pwd = isset($_REQUEST['pwd']) ? (string)$_REQUEST['pwd'] : '';
		if ($log === '' || $pwd === '') self::err('请输入账号和密码', 400);

		/* 登录人机验证：遵循主题 user_verification_type 与 verification_signin_exclude；
		   排除账号仍显示验证（与主题一致），但后端跳过校验。 */
		if (!empty($account['signinVerify'])) {
			$exclude = function_exists('_pz') ? (string)_pz('verification_signin_exclude', '') : '';
			if ($exclude === '' || $exclude !== $log) {
				$cap = self::captcha_check('signin');
				if ($cap !== true) self::err((string)$cap, 400, array('account' => $account));
			}
		}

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

			/* 封禁登录失败：把 user_id 与封禁信息带回 App，登录页才能直接进入申诉
			   只有密码校验通过才附带，避免仅凭账号探测封禁状态/用户 ID。 */
			$target = get_user_by('login', $log);
			if (!$target) $target = get_user_by('email', $log);
			if ($target && !empty($target->user_pass) && function_exists('wp_check_password')
				&& wp_check_password($pwd, $target->user_pass, (int)$target->ID)) {
				$ban = self::ban_status_payload((int)$target->ID);
				if (!empty($ban['banned'])) {
					self::err($msg, 401, array('user_id' => (int)$target->ID, 'ban' => $ban, 'account' => $account));
				}
			}
			self::err($msg, 401);
		}

		/* 子比主题的「禁止登录(2)」在前台由 template_redirect 拦截；
		   admin-ajax 不走该钩子，所以 App 登录成功后必须主动识别并拦截，
		   同时清掉刚建立的登录 Cookie，返回 user_id + 封禁信息供申诉页使用。 */
		$login_ban = self::ban_status_payload((int)$u->ID);
		if (!empty($login_ban['banned']) && (int)$login_ban['type'] === 2) {
			if (function_exists('wp_clear_auth_cookie')) wp_clear_auth_cookie();
			if (function_exists('wp_set_current_user')) wp_set_current_user(0);
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$u->ID, 'ban' => $login_ban, 'account' => $account));
		}
		// 确保认证 Cookie 对站点根路径有效（App 从 /app/ 加载，路径不匹配就会退化为未登录）
		if (!headers_sent() && defined('COOKIEPATH') && COOKIEPATH !== '/') {
			foreach ($_COOKIE as $ck => $cv) {
				if (strpos($ck, 'wordpress_logged_in') === 0) {
					$_COOKIE[$ck] = $cv;
				}
			}
		}
		$payload = self::user_payload($u->ID);
		$payload['account'] = $account;
		self::ok($payload);
	}

	/** 免密登录：发送邮箱/手机验证码（按主题 user_signin_nopas_s/type）。 */
	public static function signin_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['nopassLoginOpen'])) self::err('站点未开启免密登录', 403, array('account' => $account));
		$type = $account['signinNopassType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		$user = null;
		if ($type === 'email') {
			if (!filter_var($target, FILTER_VALIDATE_EMAIL)) self::err('邮箱格式错误', 400);
			$user = get_user_by('email', $target);
		} else {
			if (class_exists('ZibSMS') && method_exists('ZibSMS', 'is_phonenumber')) {
				$phone_ok = (bool)ZibSMS::is_phonenumber($target);
				if (!$phone_ok) self::err('手机号码格式有误', 400);
			} elseif (!preg_match('/^1[3-9]\d{9}$/', $target)) {
				self::err('手机号码格式有误', 400);
			}
			if (function_exists('zib_get_user_by')) $user = zib_get_user_by('phone', $target);
			if (!$user) {
				$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
				$rows = $q->get_results();
				if (!empty($rows)) $user = $rows[0];
			}
		}
		if (!$user) self::err($type === 'email' ? '未找到此邮箱注册账户' : '未找到此手机号注册账户', 404);
		$ban = self::ban_status_payload((int)$user->ID);
		if (!empty($ban['banned']) && (int)$ban['type'] === 2) {
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$user->ID, 'ban' => $ban, 'account' => $account));
		}
		$cdkey = 'mcp_signin_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'signin');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_signin_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => $type === 'email' ? '验证码已发送至邮箱' : '验证码已发送至手机'));
	}

	/** 免密登录：校验邮箱/手机验证码并建立登录态。 */
	public static function signin_nopass() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('signin_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		if (empty($account['nopassLoginOpen'])) self::err('站点未开启免密登录', 403, array('account' => $account));
		$type = $account['signinNopassType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		$code = trim((string)($_REQUEST['code'] ?? ''));
		if ($target === '' || $code === '') self::err('请输入账号和验证码', 400);
		$key = 'mcp_signin_code_' . $type . '_' . md5(strtolower($target));
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
		if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($key); self::err('验证码已过期，请重新获取', 400); }
		if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
		if (!password_verify($code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			self::err('验证码错误', 400);
		}
		delete_transient($key);
		$user = null;
		if ($type === 'email') {
			$user = get_user_by('email', $target);
		} else {
			if (function_exists('zib_get_user_by')) $user = zib_get_user_by('phone', $target);
			if (!$user) {
				$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
				$rows = $q->get_results();
				if (!empty($rows)) $user = $rows[0];
			}
		}
		if (!$user || empty($user->ID)) self::err('未找到该账号', 404);
		$ban = self::ban_status_payload((int)$user->ID);
		if (!empty($ban['banned']) && (int)$ban['type'] === 2) {
			self::err('您的账号已被禁封，暂时无法登录', 423, array('user_id' => (int)$user->ID, 'ban' => $ban, 'account' => $account));
		}
		wp_set_current_user((int)$user->ID, isset($user->user_login) ? $user->user_login : '');
		wp_set_auth_cookie((int)$user->ID, true, is_ssl());
		do_action('wp_login', isset($user->user_login) ? $user->user_login : '', $user);
		$payload = self::user_payload((int)$user->ID);
		$payload['account'] = $account;
		self::ok($payload);
	}

	/** 找回密码：发送验证码（按主题 user_repas_captch_type）。 */
	public static function reset_send() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('reset_send', 5, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		$type = $account['resetCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		if ($target === '') self::err($type === 'email' ? '请输入邮箱' : '请输入手机号', 400);
		$user = self::find_user_by_target($type, $target);
		if (!$user || empty($user->ID)) self::err($type === 'email' ? '该邮箱尚未注册或绑定账号' : '该手机号尚未注册或绑定账号', 404);
		if (function_exists('apply_filters') && !apply_filters('allow_password_reset', true, (int)$user->ID)) {
			self::err('此用户不允许重置密码', 400);
		}
		$current = get_current_user_id();
		if ($current && (int)$current !== (int)$user->ID) self::err('登录状态下只能重置当前账号密码', 403);
		$cdkey = 'mcp_reset_cd_' . $type . '_' . md5(strtolower($target));
		if (get_transient($cdkey)) self::err('验证码发送过于频繁，请稍后再试', 429);
		$code = function_exists('zib_get_captcha') ? (string)zib_get_captcha(6) : (string)random_int(100000, 999999);
		$sent = self::bind_send_code($type, $target, $code, 'reset');
		if (!empty($sent['error'])) self::err((string)($sent['msg'] ?? '验证码发送失败'), 400);
		set_transient('mcp_reset_code_' . $type . '_' . md5(strtolower($target)), array(
			'hash' => password_hash($code, PASSWORD_DEFAULT),
			'target' => $target,
			'exp' => time() + 600,
			'attempts' => 0,
		), 600);
		set_transient($cdkey, 1, 60);
		self::ok(array('sent' => 1, 'type' => $type, 'msg' => '验证码已发送'));
	}

	/** 找回密码：校验验证码、重置密码并建立登录态。 */
	public static function reset_password() {
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('reset_verify', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$account = self::account_capabilities();
		$type = $account['resetCaptchaType'] === 'phone' ? 'phone' : 'email';
		$target = trim((string)($_REQUEST['target'] ?? ''));
		$code = trim((string)($_REQUEST['code'] ?? ''));
		$new = (string)($_REQUEST['new_password'] ?? '');
		$confirm = (string)($_REQUEST['confirm_password'] ?? '');
		if ($target === '' || $code === '') self::err('请输入账号和验证码', 400);
		$len = function_exists('mb_strlen') ? mb_strlen($new) : strlen($new);
		if ($len < 6) self::err('密码至少 6 位', 400);
		if ($new !== $confirm) self::err('两次输入的密码不一致', 400);
		$key = 'mcp_reset_code_' . $type . '_' . md5(strtolower($target));
		$stored = get_transient($key);
		if (!is_array($stored) || empty($stored['hash'])) self::err('请先获取验证码', 400);
		if ((int)($stored['exp'] ?? 0) < time()) { delete_transient($key); self::err('验证码已过期，请重新获取', 400); }
		if (strcasecmp((string)($stored['target'] ?? ''), $target) !== 0) self::err('验证码与账号不匹配', 400);
		if (!password_verify($code, (string)$stored['hash'])) {
			$stored['attempts'] = (int)($stored['attempts'] ?? 0) + 1;
			if ($stored['attempts'] >= 5) delete_transient($key);
			else set_transient($key, $stored, max(1, (int)$stored['exp'] - time()));
			self::err('验证码错误', 400);
		}
		delete_transient($key);
		$user = self::find_user_by_target($type, $target);
		if (!$user || empty($user->ID)) self::err('未找到该账号', 404);
		$current = get_current_user_id();
		if ($current && (int)$current !== (int)$user->ID) self::err('登录状态下只能重置当前账号密码', 403);
		$r = wp_update_user(array('ID' => (int)$user->ID, 'user_pass' => $new));
		if (is_wp_error($r)) self::err($r->get_error_message(), 400);
		if (!$current) {
			wp_set_current_user((int)$user->ID, isset($user->user_login) ? $user->user_login : '');
			wp_set_auth_cookie((int)$user->ID, true, is_ssl());
			do_action('wp_login', isset($user->user_login) ? $user->user_login : '', $user);
		}
		self::ok(array('reset' => 1, 'logged' => 1, 'user_id' => (int)$user->ID, 'msg' => '密码重设成功！请牢记新密码', 'account' => $account));
	}

	/** 修改密码（登录用户）：oauth_new 用户无需原密码，普通用户校验原密码。 */
	public static function change_password() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		MCP_Security::verify_write_nonce();
		if (!MCP_Security::rate_limit('change_password', 10, 600)) self::err('操作过于频繁，请稍后再试', 429);
		$uid = get_current_user_id();
		$old = (string)($_REQUEST['old_password'] ?? '');
		$new = (string)($_REQUEST['new_password'] ?? '');
		$confirm = (string)($_REQUEST['confirm_password'] ?? '');
		$len = function_exists('mb_strlen') ? mb_strlen($new) : strlen($new);
		if ($len < 6) self::err('密码至少 6 位', 400);
		if ($new !== $confirm) self::err('两次输入的密码不一致', 400);
		$oauth_new = get_user_meta($uid, 'oauth_new', true);
		if (!$oauth_new) {
			if ($old === '') self::err('请输入原密码', 400);
			if ($old === $new) self::err('新密码和原密码不能相同', 400);
			$user = get_userdata($uid);
			if (!$user || empty($user->user_pass) || !wp_check_password($old, $user->user_pass, $uid)) self::err('原密码错误', 400);
		}
		$r = wp_update_user(array('ID' => $uid, 'user_pass' => $new));
		if (is_wp_error($r)) self::err($r->get_error_message(), 400);
		delete_user_meta($uid, 'oauth_new');
		self::ok(array('changed' => 1, 'msg' => '修改成功，下次请使用新密码登录', 'account' => self::account_capabilities()));
	}

	/** 按邮箱/手机号查用户（找回密码/免密登录共用）。 */
	private static function find_user_by_target($type, $target) {
		if ($type === 'email') return get_user_by('email', $target);
		if (function_exists('zib_get_user_by')) {
			$u = zib_get_user_by('phone', $target);
			if ($u) return $u;
		}
		$q = new WP_User_Query(array('meta_key' => 'phone_number', 'meta_value' => $target, 'number' => 1));
		$rows = $q->get_results();
		return !empty($rows) ? $rows[0] : null;
	}

	/* ================================================================ App 内登出 */
	public static function app_logout() {
		self::$t0 = microtime(true);
		if (!is_user_logged_in()) self::err('尚未登录', 400);
		wp_logout();
		self::ok(array('logged' => false));
	}

}
