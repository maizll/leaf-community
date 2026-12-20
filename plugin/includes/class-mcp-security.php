<?php
/**
 * 移动端社区面板 - 安全层（统一入口）
 *  - verify_write_nonce()  写接口 nonce 校验（App 在线模式由 app_shell 注入 window.MCM_NONCE）
 *  - rate_limit()          用户+IP 瞬态限流（登录/评论/发帖/点赞/上传）
 *  - browser_cache_headers() 游客读接口浏览器缓存头 + 命中标记
 */
if (!defined('ABSPATH')) exit;

class MCP_Security {

	/**
	 * 校验写操作 nonce。
	 *
	 * 【必须显式 return true】
	 * 调用方大量写成 `if (!MCP_Security::verify_write_nonce()) { ... }`。
	 * 如果这个函数成功时只是隐式返回 null，那 `!null === true`，
	 * 调用方就会把「校验通过」当成「校验失败」——
	 * 表现为顶/踩、认证、申诉、勋章、版主、审核、版块、草稿、购物车、
	 * 地址、评价、售后等所有写操作全部报错或静默不执行。
	 *
	 * @return bool 始终返回 true（失败时已通过 MCP_Ajax::err 终止请求）
	 */
	public static function verify_write_nonce() {
		if (!isset($_REQUEST['_mcp_nonce']) || !wp_verify_nonce($_REQUEST['_mcp_nonce'], 'mcp_write')) {
			MCP_Ajax::err('安全校验失败，请刷新页面后重试', 403);
		}
		return true;
	}

	public static function rate_limit($scope, $max, $window) {
		$uid = get_current_user_id();
		$ip  = isset($_SERVER['REMOTE_ADDR']) ? preg_replace('/[^0-9a-fA-F:.]/', '', (string)$_SERVER['REMOTE_ADDR']) : '0';
		$key = 'mcp_rl_' . md5($scope . '|' . $uid . '|' . $ip);
		$n   = intval(get_transient($key));
		if ($n >= $max) return false;
		set_transient($key, $n + 1, $window);
		return true;
	}

	public static function browser_cache_headers() {
		if (headers_sent()) return;
		if (!is_user_logged_in()) header('Cache-Control: public, max-age=60');
		header('X-MCP-Cache: ' . (MCP_Ajax::cache_hit() ? 'HIT' : 'MISS'));
	}
}
