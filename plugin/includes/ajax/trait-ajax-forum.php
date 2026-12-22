<?php
/**
 * MCP_Ajax_Forum —— Forum 域接口（版块列表 / Tab / 关注 / 版主 / 审核 / 帖子管理）
 *
 * 从 class-mcp-ajax.php 按业务域迁出的第三批（行为不变，方法体逐字保留）。
 * 由 class MCP_Ajax 通过 `use MCP_Ajax_Forum;` 引入：
 * 这 11 个 handler 只调用共享 helper（ok / err / post_cover_url），它们留在主类；
 * 本域没有专用私有 helper 需要迁移。
 */
if (!defined('ABSPATH')) exit;

trait MCP_Ajax_Forum {

	/**
	 * 论坛页「版块」栏目：完整列出版块（照子比主题 zib_bbs_get_home_tab_content_plate 的做法）。
	 *
	 * 主题的原始逻辑：
	 *   1. get_terms(taxonomy=plate_cat) 取「版块分类」，按版块数量倒序
	 *   2. 每个分类下 get_posts(post_type=plate, tax_query=plate_cat, showposts=-1)
	 *   3. 版块本身是一个 post，归属某个版块分类
	 *
	 * 【为什么单独做接口】之前想让版块走 get_circles 的 boards，但那边
	 * 有总数上限，文章分类一多就把论坛版块全截掉了，App 论坛页的「版块」
	 * 栏目因此一直是空的。这里直连 plate / plate_cat，没有上限。
	 */
	public static function get_forum_plates() {
		if (!post_type_exists('plate')) {
			/* 主题论坛板块未启用：明确返回而不是 500 */
			self::ok(array('groups' => array(), 'total' => 0, 'enabled' => 0));
		}

		$groups = array();
		$total  = 0;

		/* 【约定】版块相关一律优先调子比主题现成的函数，不自己拼 query。
		   - zib_bbs_get_plate_cats_orderby() : 取版块分类（主题按版块数/浏览量排序）
		   - zib_bbs_get_plate_query()        : 取版块（主题已处理 tax_query / 筛选 / 权限）
		   自己写 get_terms/get_posts 容易漏掉主题的筛选条件和排序口径，
		   导致「后台设了一堆版块，App 显示不全/顺序不对」。 */

		/* 版块分类 */
		$cats = array();
		if (function_exists('zib_bbs_get_plate_cats_orderby')) {
			$cats = zib_bbs_get_plate_cats_orderby('count', false);
			if (is_wp_error($cats)) $cats = array();
		}

		/* 取版块：优先用主题的 query 构造函数 */
		$fetch = function ($cat_id) {
			$args = $cat_id ? array('cat' => $cat_id) : array();
			if (function_exists('zib_bbs_get_plate_query')) {
				$q = zib_bbs_get_plate_query($args);
				if ($q && !is_wp_error($q)) return $q->posts;
				return array();
			}
			/* 主题函数不可用时的兜底（照主题的 query 参数写） */
			$fallback = array(
				'post_type'      => 'plate',
				'post_status'    => 'publish',
				'posts_per_page' => -1,
				'orderby'        => 'modified',
				'order'          => 'DESC',
				'no_found_rows'  => true,
			);
			if ($cat_id && taxonomy_exists('plate_cat')) {
				$fallback['tax_query'] = array(array(
					'taxonomy'         => 'plate_cat',
					'field'            => 'term_id',
					'terms'            => (array)$cat_id,
					'include_children' => true,
				));
			}
			return get_posts($fallback);
		};

		$pack = function ($pl) {
			$pid = (int)$pl->ID;
			/* 版块内帖子数：优先用主题算好的（zib_bbs_get_plate_posts_count），
			   没有才自己数 plate_id meta */
			$cnt = 0;
			if (function_exists('zib_bbs_get_plate_posts_count')) {
				$cnt = (int)zib_bbs_get_plate_posts_count($pid);
			} else {
				global $wpdb;
				$cnt = (int)$wpdb->get_var($wpdb->prepare(
					"SELECT COUNT(*) FROM {$wpdb->postmeta} pm
					 INNER JOIN {$wpdb->posts} p ON p.ID = pm.post_id
					 WHERE pm.meta_key = 'plate_id' AND pm.meta_value = %d
					   AND p.post_type = 'forum_post' AND p.post_status = 'publish'",
					$pid
				));
			}
			$icon = get_post_meta($pid, 'icon', true);
			$cover = self::post_cover_url($pid, 'medium');
			return array(
				'id'    => $pid,
				'name'  => $pl->post_title,
				'desc'  => wp_strip_all_tags((string)$pl->post_excerpt),
				'icon'  => $icon ? esc_url_raw($icon) : '',
				'cover' => $cover ?: '',
				'url'   => get_permalink($pid) ?: '',
				'count' => $cnt,
			);
		};

		/* 有分类：按分类分组 */
		foreach ((array)$cats as $c) {
			$plates = $fetch($c->term_id);
			if (!$plates) continue;
			$items = array();
			foreach ($plates as $pl) { $items[] = $pack($pl); }
			$total += count($items);
			$groups[] = array(
				'id'     => (int)$c->term_id,
				'name'   => $c->name,
				'plates' => $items,
			);
		}

		/* 未归类版块（没有 plate_cat，或分类已删） */
		$all = $fetch(0);
		if ($all) {
			$grouped = array();
			foreach ($groups as $g) { foreach ($g['plates'] as $pp) { $grouped[(int)$pp['id']] = 1; } }
			$loose = array();
			foreach ($all as $pl) {
				if (isset($grouped[(int)$pl->ID])) continue;
				$loose[] = $pack($pl);
			}
			if ($loose) {
				$total += count($loose);
				/* 有分类时把它作为一个分组放最后；没分类时直接作为唯一分组 */
				$groups[] = array(
					'id'     => 0,
					'name'   => count($groups) ? '未分类版块' : '全部版块',
					'plates' => $loose,
				);
			}
		}

		self::ok(array('groups' => $groups, 'total' => $total, 'enabled' => 1));
	}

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

	/* ================================================================
	   版块关注（主题 user meta follow_plate，落库走 zib_bbs_follow_plate_toggle）
	   ================================================================ */
	public static function follow_plate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		$pid = absint($_REQUEST['id'] ?? 0);
		if (!$pid) self::err('缺少版块', 400);
		$post = get_post($pid);
		if (!$post || $post->post_type !== 'plate') self::err('版块不存在', 404);

		/* 付费关注：主题要求先付钱才能关注，这里如实拦住，不在 App 内绕过 */
		if (function_exists('zib_bbs_get_plate_follow_pay_options')) {
			$opt = zib_bbs_get_plate_follow_pay_options($pid);
			$uid = get_current_user_id();
			$cur = (array)mcp_umeta_get($uid, 'follow_plate', true);
			if (!empty($opt['s']) && !in_array($pid, $cur)) {
				self::err('该版块需要付费关注，请前往网页端完成', 402);
			}
		}

		if (!function_exists('zib_bbs_follow_plate_toggle')) self::err('本站未启用论坛模块', 400);
		$res = zib_bbs_follow_plate_toggle($pid, get_current_user_id());
		if (!is_array($res)) self::err('操作失败', 500);
		self::ok(array(
			'followed' => !empty($res['active']) ? 1 : 0,
			'count'    => (int)($res['count'] ?? get_post_meta($pid, 'follow_count', true)),
		));
	}

	public static function get_follow_plates() {
		if (!is_user_logged_in()) self::ok(array('logged' => 0, 'items' => array()));
		$uid = get_current_user_id();
		$ids = (array)mcp_umeta_get($uid, 'follow_plate', true);
		$ids = array_filter(array_map('absint', $ids));
		$items = array();
		foreach ($ids as $id) {
			$p = get_post($id);
			if (!$p || $p->post_status !== 'publish') continue;
			$items[] = array(
				'id'    => $id,
				'name'  => $p->post_title,
				'desc'  => wp_trim_words(wp_strip_all_tags($p->post_excerpt ?: $p->post_content), 24, '…'),
				'icon'  => self::post_cover_url($id, 'thumbnail'),
				'count' => (int)get_post_meta($id, 'follow_count', true),
			);
		}
		self::ok(array('logged' => 1, 'items' => $items));
	}

	/**
	 * 版块管理：列表 / 详情 / 保存
	 *
	 * 复刻 zib_bbs_ajax_save_plate 的校验与落库：
	 *   · 标题 2–10 字、简介 6–60 字
	 *   · 必须选分类，且要有在该分类建版块的权限
	 *   · 新建必须传图标
	 *   · 落库用 wp_insert_post + wp_set_post_terms(plate_cat)
	 *
	 * 图标走 App 已有的 upload_image 先传成 attachment，这里用 ID 关联，
	 * 不再重复实现一遍文件上传（主题的 zib_php_upload 依赖 $_FILES 键名和表单结构）。
	 */
	public static function save_plate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$plate_id = absint($_REQUEST['plate_id'] ?? 0);

		if ($plate_id) {
			if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can('plate_edit', $plate_id)) {
				self::err('您没有编辑此版块的权限', 403);
			}
		} else {
			if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can('plate_add')) {
				self::err('您没有创建版块的权限', 403);
			}
		}

		$cat = absint($_REQUEST['cat'] ?? 0);
		if (!$cat) self::err('请选择版块分类', 400);
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('select_plate_cat', $cat, $plate_id)) {
			self::err('您没有在此分类创建版块的权限', 403);
		}

		$title = isset($_REQUEST['title']) ? trim(wp_strip_all_tags((string)$_REQUEST['title'])) : '';
		$desc  = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		$type  = sanitize_key($_REQUEST['type'] ?? '');
		$iconId = absint($_REQUEST['icon_id'] ?? 0);

		$len = function ($x) {
			return function_exists('zib_new_strlen') ? zib_new_strlen($x)
				: (function_exists('mb_strlen') ? mb_strlen($x) : strlen($x));
		};

		if ($title === '') self::err('请输入版块标题', 400);
		if ($len($title) > 10) self::err('标题太长，不能超过 10 个字', 400);
		if ($len($title) < 2)  self::err('标题太短，至少 2 个字', 400);
		if ($desc === '') self::err('请输入版块简介', 400);
		if ($len($desc) > 60) self::err('简介太长，不能超过 60 个字', 400);
		if ($len($desc) < 6)  self::err('简介太短，至少 6 个字', 400);

		/* 版块类型白名单
		 *
		 * 不能用 zib_bbs_get_user_can_plate_type()：9.2 里它是**空实现**，
		 * inc/functions/bbs/inc/user.php:35-38 函数体第一行就是 return array();（后面全是死代码），
		 * 而且参数是「是否编辑」布尔值（$is_edit），旧代码却把 $plate_id 传了进去（签名错位）。
		 * 用 isset($allowed[$type]) 判权限 → 只要前端传了 type 就恒假，建/改版块永远 403。
		 *
		 * 主题里同源的两个枚举同样被注释停用：
		 *   inc/functions/bbs/inc/plate.php:35-43  zib_bbs_get_plate_type_options() 也是 return array();
		 *   inc/functions/bbs/action/ajax-plate.php:225 主题自己的保存逻辑用的就是这个空函数，
		 *   所以主题网页端同样存不进类型 —— 这是主题侧的停用功能，不是权限校验。
		 *
		 * 这里按主题死代码里保留的设计枚举做白名单（标准/图片/视频），
		 * 真正的「能不能在某个分类建/改版块」由上面的 plate_add / plate_edit / select_plate_cat
		 * 走 zib_bbs_current_user_can()（inc/functions/bbs/inc/user.php:425 起，实现真实可用）判定。 */
		if ($type !== '') {
			$allowedTypes = array('' => 1, 'image' => 1, 'video' => 1);
			if (!isset($allowedTypes[$type])) self::err('未知的版块类型', 400);
		}

		if (!$plate_id && !$iconId) self::err('请上传版块图标', 400);

		$args = array(
			'ID'           => $plate_id,
			'post_type'    => 'plate',
			'post_title'   => $title,
			'post_status'  => 'publish',
			'post_content' => '',
			'post_excerpt' => $desc,
			'meta_input'   => array('plate_type' => $type),
		);
		if (!$plate_id) $args['post_author'] = get_current_user_id();

		do_action('zib_pre_insert_post', $args);
		$inId = wp_insert_post($args, true);
		if (is_wp_error($inId)) self::err($inId->get_error_message(), 500);

		wp_set_post_terms($inId, array($cat), 'plate_cat');

		/* 图标：设成特色图 */
		if ($iconId) {
			if (function_exists('zib_update_post_meta')) {
				zib_update_post_meta($inId, 'cover_image_id', $iconId);
			} else {
				update_post_meta($inId, 'cover_image_id', $iconId);
			}
			set_post_thumbnail($inId, $iconId);
		}

		self::ok(array(
			'id'    => (int)$inId,
			'msg'   => $plate_id ? '版块已更新' : '版块已创建',
			'url'   => get_permalink($inId),
		));
	}

	/** 版块分类 + 我管理的版块 */
	public static function plate_admin_data() {
		$uid = get_current_user_id();
		$cats = array();
		foreach ((array)get_terms(array('taxonomy' => 'plate_cat', 'hide_empty' => false)) as $t) {
			if (!is_object($t)) continue;
			$can = function_exists('zib_bbs_current_user_can')
				? zib_bbs_current_user_can('select_plate_cat', $t->term_id) : true;
			if (!$can) continue;   /* 没权限的分类不列出来 */
			$cats[] = array('id' => (int)$t->term_id, 'name' => $t->name, 'count' => (int)$t->count);
		}

		/* 我创建或我管理的版块 */
		$mine = array();
		$posts = get_posts(array(
			'post_type'      => 'plate',
			'posts_per_page' => 50,
			'post_status'    => 'publish',
			'author'         => $uid ? $uid : -1,
		));
		foreach ($posts as $p) {
			$iconId = (int)get_post_meta($p->ID, 'cover_image_id', true);
			$mine[] = array(
				'id'    => (int)$p->ID,
				'title' => get_the_title($p),
				'desc'  => (string)$p->post_excerpt,
				'icon'  => $iconId ? (wp_get_attachment_image_url($iconId, 'medium') ?: '') : '',
			);
		}

		self::ok(array(
			'logged' => $uid ? 1 : 0,
			'cats'   => $cats,
			'mine'   => $mine,
			'canAdd' => function_exists('zib_bbs_current_user_can')
				? (zib_bbs_current_user_can('plate_add') ? 1 : 0) : 1,
		));
	}

	/** 待审核列表（版主后台用） */
	public static function audit_list() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		$uid = get_current_user_id();

		$canAudit = function_exists('zib_bbs_user_can') ? zib_bbs_user_can($uid, 'posts_audit') : false;
		if (!$canAudit && !current_user_can('manage_options')) self::err('您没有审核权限', 403);

		$page = max(1, absint($_REQUEST['page'] ?? 1));
		$per = 20;
		$q = new WP_Query(array(
			'post_type'      => array('forum_post', 'plate'),
			'post_status'    => 'pending',
			'posts_per_page' => $per,
			'paged'          => $page,
			'orderby'        => 'date',
			'order'          => 'ASC',
		));

		$items = array();
		foreach ($q->posts as $p) {
			$author = get_userdata($p->post_author);
			$items[] = array(
				'id'     => (int)$p->ID,
				'type'   => $p->post_type,
				'title'  => get_the_title($p),
				'excerpt'=> mb_substr(wp_strip_all_tags((string)$p->post_content), 0, 80),
				'user'   => $author ? $author->display_name : '匿名',
				'time'   => mysql2date('Y-m-d H:i', $p->post_date),
				'plate'  => (string)get_post_meta($p->ID, 'plate_id', true)
					? get_the_title((int)get_post_meta($p->ID, 'plate_id', true)) : '',
			);
		}
		self::ok(array(
			'items'    => $items,
			'total'    => (int)$q->found_posts,
			'has_more' => $page < (int)$q->max_num_pages,
		));
	}

	/**
	 * 内容审核（版主 / 管理员）
	 *
	 * 主题 zib_bbs_ajax_plate_or_posts_audit() 的四条路径：
	 *   pending + reject → 保持 pending，必须填驳回原因，通知作者
	 *   pending + 其他   → publish（通过）
	 *   非 pending       → 打回 pending（撤销审核）
	 * 权限用主题的 posts_audit / plate_audit 能力位判定，App 不自己判。
	 */
	public static function audit_post() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);

		$id = absint($_REQUEST['id'] ?? 0);
		$post = get_post($id);
		if (!$post) self::err('内容不存在', 404);

		$method = sanitize_key($_REQUEST['method'] ?? '');
		$reason = isset($_REQUEST['msg']) ? trim(wp_strip_all_tags((string)$_REQUEST['msg'])) : '';

		/* 权限：按 post_type 走主题对应能力位 */
		$cap = ($post->post_type === 'plate') ? 'plate_audit' : 'posts_audit';
		if (function_exists('zib_bbs_current_user_can') && !zib_bbs_current_user_can($cap, $post)) {
			self::err('您没有审核该内容的权限', 403);
		}

		if ($post->post_status === 'pending') {
			if ($method === 'reject') {
				if ($reason === '') self::err('请填写驳回原因或修改建议', 400);
				/* 通知作者
				 *
				 * 9.2 的签名只有 1 个参数：zib_newmsg_publish_to_pending($post)
				 * （inc/functions/message/functions/new.php:345），多传的第二参数会被 PHP 静默丢弃。
				 * 它真正的取数方式：
				 *   :348   if (empty($post->post_author) || empty($_REQUEST['msg_s'])) return;  ← 没有 msg_s 就完全不通知
				 *   :352   $msg = trim(strip_tags($_REQUEST['msg']))                          ← 驳回原因读的是请求里的 msg
				 * 主题自己的审核弹窗也是这么提交的：inc/functions/bbs/inc/edit.php:2386 传 msg_s=1、:2318 传 msg。
				 * 所以这里不传第二参，改为把 msg_s / msg 写进请求再调，保证作者真的收到带原因的待审消息。 */
				if (function_exists('zib_newmsg_publish_to_pending')) {
					$old_msg_s = isset($_REQUEST['msg_s']) ? $_REQUEST['msg_s'] : null;
					$old_msg   = isset($_REQUEST['msg']) ? $_REQUEST['msg'] : null;
					$_REQUEST['msg_s'] = '1';
					$_REQUEST['msg']   = $reason;
					zib_newmsg_publish_to_pending($post);
					/* 还原请求，避免影响同一请求里的后续逻辑 */
					if ($old_msg_s === null) unset($_REQUEST['msg_s']); else $_REQUEST['msg_s'] = $old_msg_s;
					if ($old_msg === null) unset($_REQUEST['msg']); else $_REQUEST['msg'] = $old_msg;
				}
				self::ok(array('status' => 'pending', 'msg' => '已驳回此内容，并已通知作者'));
			}
			$updated = wp_update_post(array('ID' => $post->ID, 'post_status' => 'publish'));
			if (!$updated) self::err('操作失败，请刷新页面重试', 500);
			self::ok(array('status' => 'publish', 'msg' => '内容已审核发布'));
		}

		/* 非 pending → 打回待审 */
		$updated = wp_update_post(array('ID' => $post->ID, 'post_status' => 'pending'));
		if (!$updated) self::err('操作失败，请刷新页面重试', 500);
		self::ok(array('status' => 'pending', 'msg' => '内容已驳回审核'));
	}

	/** 论坛帖管理：精华 / 置顶（复用主题权限与 action）。 */
	public static function post_moderate() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) return;
		if (!MCP_Security::rate_limit('moderate', 30, 60)) self::err('操作过于频繁，请稍后再试', 429);
		$pid = absint($_REQUEST['id'] ?? 0);
		$act = sanitize_key($_REQUEST['act'] ?? '');
		$post = $pid ? get_post($pid) : null;
		if (!$post) self::err('内容不存在', 404);
		if (!in_array($act, array('essence', 'topping', 'comments'), true)) self::err('不支持的操作', 400);
		if ($act === 'comments') {
			if (!function_exists('zib_bbs_current_user_can') || !zib_bbs_current_user_can('comment_close', $pid)) self::err('暂无关闭评论权限', 403);
			$closed = !comments_open($post);
			wp_update_post(array('ID' => $pid, 'comment_status' => $closed ? 'open' : 'closed'));
			self::ok(array('locked' => $closed ? 0 : 1, 'msg' => $closed ? '评论已开启' : '评论已关闭'));
		}
		$cap = $act === 'essence' ? 'posts_essence_set' : 'posts_topping_set';
		if (!function_exists('zib_bbs_current_user_can') || !zib_bbs_current_user_can($cap, $pid)) self::err('暂无此操作权限', 403);
		if ($act === 'essence') {
			$cancel = !empty($_REQUEST['cancel']);
			$val = $cancel ? '' : '1';
			update_post_meta($pid, 'essence', $val);
			do_action('bbs_posts_essence_set', $pid, $val);
			self::ok(array('essence' => $cancel ? 0 : 1, 'msg' => $cancel ? '已取消精华' : '已设为精华'));
		} else {
			$cancel = !empty($_REQUEST['cancel']);
			$topping = $cancel ? 0 : 1;
			update_post_meta($pid, 'topping', $topping);
			do_action('bbs_posts_topping_set', $pid, $topping);
			self::ok(array('topping' => $topping, 'msg' => $topping ? '已置顶' : '已取消置顶'));
		}
	}

	/**
	 * 申请成为版主
	 *
	 * 直接调主题的 zib_bbs_apply_moderator_create($plate_id, $desc)：
	 * 它内部会
	 *   · 给 admin 发一条 type=moderator_apply 的消息
	 *   · 给版块作者也发一份（如果作者有审核权限）
	 *   · 按需发邮件
	 *   · 消息里带「立即处理」按钮
	 * 自己拼消息会漏掉作者那份和邮件，而且标题格式也会跟网站端不一致。
	 */
	public static function apply_moderator() {
		if (!is_user_logged_in()) self::err('请先登录', 401);
		if (!MCP_Security::verify_write_nonce()) self::err('页面已过期，请刷新后重试', 403);
		if (!MCP_Security::rate_limit('apply_mod', 3, 3600)) self::err('提交过于频繁，请稍后再试', 429);

		$plate_id = absint($_REQUEST['plate_id'] ?? 0);
		$desc = isset($_REQUEST['desc']) ? trim(wp_strip_all_tags((string)$_REQUEST['desc'])) : '';
		if (!$plate_id) self::err('请选择要申请的版块', 400);

		$plate = get_post($plate_id);
		if (!$plate) self::err('版块不存在', 404);

		/* 已经是版主就不必申请 */
		if (function_exists('zib_bbs_is_the_moderator') && zib_bbs_is_the_moderator($plate_id)) {
			self::err('您已是该版块的版主', 400);
		}

		/* 已有申请在流程中 */
		if (function_exists('zib_bbs_get_apply_moderator_processing') && zib_bbs_get_apply_moderator_processing()) {
			self::err('您的版主申请正在审核中，请耐心等待', 400);
		}

		/* 权限矩阵交给主题判定 */
		if (function_exists('zib_bbs_current_user_can')
			&& !zib_bbs_current_user_can('apply_moderator', $plate_id)) {
			self::err('您没有申请版主的权限', 403);
		}

		if (!function_exists('zib_bbs_apply_moderator_create')) {
			self::err('主题未启用版主申请', 500);
		}

		$ok = zib_bbs_apply_moderator_create($plate_id, $desc);
		if (!$ok) self::err('提交失败，请稍后再试', 500);

		self::ok(array('submitted' => 1, 'msg' => '申请已提交，请等待审核'));
	}

	/** 可申请版主列表 + 当前申请状态 */
	public static function moderator_status() {
		$uid = get_current_user_id();
		if (!$uid) self::ok(array('logged' => 0, 'plates' => array(), 'pending' => 0));

		$plates = array();
		$posts = get_posts(array(
			'post_type'      => 'plate',
			'posts_per_page' => 100,
			'post_status'    => 'publish',
			'orderby'        => 'title',
			'order'          => 'ASC',
		));
		foreach ($posts as $p) {
			$can = function_exists('zib_bbs_current_user_can')
				? zib_bbs_current_user_can('apply_moderator', $p->ID) : true;
			$isMod = function_exists('zib_bbs_is_the_moderator') ? zib_bbs_is_the_moderator($p->ID) : false;
			if (!$can || $isMod) continue;   /* 不能申请或已是版主的就不列出来 */
			$plates[] = array(
				'id'    => (int)$p->ID,
				'name'  => $p->post_title,
				'count' => function_exists('zib_bbs_get_plate_moderator_count')
					? (int)zib_bbs_get_plate_moderator_count($p->ID) : 0,
			);
		}

		$pending = 0;
		$pendingPlate = '';
		if (function_exists('zib_bbs_get_apply_moderator_processing')) {
			$proc = zib_bbs_get_apply_moderator_processing();
			if ($proc) {
				$pending = 1;
				$meta = is_object($proc) && isset($proc->meta) ? (array)$proc->meta : array();
				$pid = (int)($meta['plate_id'] ?? 0);
				if ($pid) $pendingPlate = get_the_title($pid);
			}
		}

		self::ok(array(
			'logged'       => 1,
			'plates'       => $plates,
			'pending'      => $pending,
			'pendingPlate' => $pendingPlate,
		));
	}

}
