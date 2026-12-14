<?php
/**
 * 授权码（插件端 · 安全版）
 *
 * ⚠️ 这里【故意不包含签名算法，也不包含任何密钥】。
 *
 * 原因：插件部署在客户的服务器上，客户对自己的服务器有完全权限。
 * 如果签名密钥写在这里，客户只要读一下 PHP 源码就能拿到密钥，
 * 然后自己签发任意授权码 —— 白嫖打包服务，还没法追溯。
 *
 * 所以插件端的能力被压到最小：
 *   · 只存 / 读授权码字符串
 *   · 只做「格式看起来对不对」的廉价检查（不验签）
 *   · 真正验签、判到期、查域名，全部在打包服务端做（密钥只在那边）
 *
 * 由此带来的攻击面：客户能改插件代码，让后台「显示」成已授权。
 * 但那没有任何用 —— 打包服务端不认，照样拒绝打包。
 * 授权状态的唯一可信来源是打包服务的返回值。
 *
 * @package mobile-community-panel
 */

if (!defined('ABSPATH')) exit;

class MCP_License {

	const OPT = 'mcp_license';

	/** 当前填写的授权码 */
	public static function code() {
		$o = mcp_get_opt();
		return trim((string)($o['license_code'] ?? ''));
	}

	/**
	 * 廉价格式检查：只确认「看起来像一个授权码」，不做任何密码学校验。
	 * 目的是挡住明显的手抖输错（少一段、乱码），不是安全边界。
	 */
	public static function format_ok($code = null) {
		$code = $code === null ? self::code() : trim((string)$code);
		if ($code === '') return false;
		if (!preg_match('/^[A-Za-z0-9\-_]{16,512}$/', $code)) return false;

		$s = strtr($code, '-_', '+/');
		$pad = strlen($s) % 4;
		if ($pad) $s .= str_repeat('=', 4 - $pad);
		$raw = base64_decode($s, true);
		if ($raw === false || $raw === '') return false;

		/* 授权码结构：v1|id|domain|expire|tier|sig —— 共 6 段。
		   加版本前缀是为了日后换签名算法能平滑迁移；
		   这里只数段数，不做任何密码学校验（密钥不在插件里）。 */
		return count(explode('|', $raw)) === 6;
	}

	/**
	 * 展示用状态。
	 * 注意：这是「本地看到的填写情况」，不是权威授权状态。
	 * 权威状态请调用打包服务的 /status 或 /verify。
	 */
	public static function info() {
		$code = self::code();
		if ($code === '') {
			return array('valid' => 0, 'label' => '未填写', 'expire' => '', 'domain' => '', 'reason' => '未填写授权码或卡密');
		}
		if (!self::format_ok($code)) {
			return array('valid' => 0, 'label' => '格式错误', 'expire' => '', 'domain' => '', 'reason' => '卡密格式不正确，请检查是否复制完整');
		}
		/* 格式没问题：从码里读域名和到期日用于展示（不验签，仅展示） */
		$s = strtr($code, '-_', '+/');
		$pad = strlen($s) % 4;
		if ($pad) $s .= str_repeat('=', 4 - $pad);
		$parts = explode('|', (string)base64_decode($s, true));
		/* 6 段结构：0=v1 1=id 2=domain 3=expire 4=tier 5=sig */
		return array(
			'valid'  => 1,
			'label'  => '已填写',
			'expire' => (string)($parts[3] ?? ''),
			'domain' => (string)($parts[2] ?? ''),
			'reason' => '',
		);
	}

	/** 站点当前域名 */
	public static function current_domain() {
		$d = preg_replace('#^https?://#i', '', (string)home_url());
		$d = preg_replace('#/.*$#', '', $d);
		$d = preg_replace('#:\d+$#', '', $d);
		return strtolower(preg_replace('#^www\.#', '', $d));
	}
}
