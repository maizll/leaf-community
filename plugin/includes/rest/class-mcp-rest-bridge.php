<?php
/**
 * MCP REST 薄层桥接 —— 收尾阶段 B（System 域只读接口试点）
 *
 * 目标：不改任何 handler 方法体、不改旧 admin-ajax 行为，把现有 handler 复用在
 *       wp-json/mcp/v1/* 路由上。
 *
 * 现实问题：handler 直接读 $_REQUEST，并以 self::ok()/self::err() → wp_send_json() 结束
 * （wp_send_json 内部是 exit/die 语义），不能直接在 REST 回调里 return。
 *
 * 桥接方案（两种出口都兜住）：
 *  1) ok()/err() 出口 —— 主类 ok()/err() 里加了“捕获模式”：MCP_Rest_Bridge::isCapturing()
 *     为真时不发 JSON，而是抛 MCP_Rest_Capture($envelope) 中断 handler（等价 exit）。
 *  2) 直接 wp_send_json() 的 handler —— 调用期间临时加两个 WP 过滤器：
 *       · wp_doing_ajax        → true（让 wp_send_json 走 wp_die 而不是 die）
 *       · wp_die_ajax_handler  → 返回一个只抛 MCP_Rest_Capture 的回调
 *     wp_send_json 先 echo JSON 再进 wp_die，于是 JSON 落在输出缓冲里，捕获后解析成 envelope。
 *
 * 未进入捕获模式时，ok()/err() 与 wp_doing_ajax 等行为与改动前一致（旧 admin-ajax 路径不受影响）。
 * 注意：捕获依赖异常中断，若某个 handler 用 catch (Throwable) 包住了 ok()/err()/wp_send_json，
 * 异常会被其吞掉，这类 handler 接入 REST 前需先审视（当前 3 个试点 handler 均无此写法）。
 */
if (!defined('ABSPATH')) exit;

class MCP_Rest_Capture extends Exception {
	/** @var array|null 捕获到的响应 envelope（ok/err 直接给出；wp_send_json 出口为 null，由输出缓冲解析） */
	public $envelope;

	public function __construct($envelope = null) {
		parent::__construct('mcp-rest-capture');
		$this->envelope = $envelope;
	}
}

class MCP_Rest_Bridge {

	/** @var bool 捕获模式开关：只在 REST 回调内部为 true */
	private static $capturing = false;

	public static function isCapturing() {
		return self::$capturing;
	}

	/**
	 * 在受控环境里调用一个 admin-ajax handler 并捕获它的响应 envelope。
	 *
	 * @param callable $callable array('MCP_Ajax', 'handler')
	 * @param array    $params   合并后的请求参数（写入 $_REQUEST / $_GET / $_POST）
	 * @param string   $method   GET | POST | …
	 * @param array    $files    multipart 上传的文件参数（写入 $_FILES；默认空数组）
	 * @return array|null 捕获到的 envelope；handler 既没输出也没走 ok/err 时返回 null
	 */
	public static function invoke($callable, array $params = array(), $method = 'GET', array $files = array()) {
		if (self::$capturing) {
			throw new RuntimeException('MCP_Rest_Bridge: nested invoke is not supported');
		}
		$prevRequest = $_REQUEST;
		$prevGet     = $_GET;
		$prevPost    = $_POST;
		$prevFiles   = $_FILES;

		self::$capturing = true;
		$_REQUEST = $params;
		$_FILES   = $files;
		if (strtoupper((string) $method) === 'POST') {
			$_POST = $params;
			$_GET  = array();
		} else {
			$_GET  = $params;
			$_POST = array();
		}

		$filtersAdded = false;
		$doingAjaxFilter = function () { return true; };
		$dieHandlerFilter = function () {
			return function () {
				throw new MCP_Rest_Capture(null);
			};
		};
		if (function_exists('add_filter') && function_exists('remove_filter')) {
			add_filter('wp_doing_ajax', $doingAjaxFilter, PHP_INT_MAX);
			add_filter('wp_die_ajax_handler', $dieHandlerFilter, PHP_INT_MAX);
			$filtersAdded = true;
		}

		$obLevel = ob_get_level();
		$envelope = null;
		$thrown = null;
		ob_start();
		try {
			call_user_func($callable);
		} catch (MCP_Rest_Capture $e) {
			$envelope = $e->envelope;
		} catch (Throwable $e) {
			$thrown = $e;
		}
		$out = '';
		while (ob_get_level() > $obLevel) {
			$out = ob_get_clean() . $out;
		}

		if ($filtersAdded) {
			remove_filter('wp_doing_ajax', $doingAjaxFilter, PHP_INT_MAX);
			remove_filter('wp_die_ajax_handler', $dieHandlerFilter, PHP_INT_MAX);
		}
		self::$capturing = false;
		$_REQUEST = $prevRequest;
		$_GET     = $prevGet;
		$_POST    = $prevPost;
		$_FILES   = $prevFiles;

		if ($thrown !== null) {
			throw $thrown;
		}
		if ($envelope === null) {
			$decoded = json_decode(trim($out), true);
			if (is_array($decoded)) $envelope = $decoded;
		}
		return $envelope;
	}
}
