/* ============================================================
   落叶社区 移动端 SPA v1.1 —— 原生 JS
   后端：mobile-community-panel 插件（admin-ajax.php）
   协议（与插件 class-mcp-ajax.php 一一对应）：
     mobile_community_get_list    data = [ {id,title,url,desc,cover,thumb,avatar,user,lv_num,likes,...} ]
     mobile_community_get_circles data = { banner:[{img,text,url}], circles:[{id,name,desc,icon,color,url}], ... }
     mobile_community_get_msg     data = { chats:[{id,name,avatar,lv,online,preview,time,url}], cats:[], isLogin }
     mobile_community_get_user    data = { logged,name,avatar,lv,uid,likes,follow,fans,bg,works }
   统一信封：{ code:200, msg, data, has_more, total }
   ============================================================ */
(function () {
  'use strict';

  /* ============================================================
   * 【API】统一接口配置（唯一需要修改的地方）
   *  1. 'direct' —— 直连后端：换域名只改 BASE_URL
   *  2. 'proxy'  —— Nginx 代理：只改 Nginx proxy_pass，前端永不改
   * ============================================================ */
  var API_CONFIG = {
    API_MODE: 'direct',
    /* 默认同源（空串 = 相对路径）：H5 与接口同域，部署到任何域名都无需改代码。
       需要指向其他后端时用 ?api_base=https://other.com 覆盖，或改这一行。 */
    BASE_URL:  '',
    PROXY_BASE: '/mcm-api',
    USE_MOCK: false            // 后端插件已就绪：直连真实接口；离线调试可临时改 true
  };

  // 最终请求基地址：惰性取值（api_base 等覆盖参数先生效再拼接），业务代码永远不直接碰 URL
  function ajaxUrl() { return (API_CONFIG.API_MODE === 'proxy' ? API_CONFIG.PROXY_BASE : API_CONFIG.BASE_URL) + '/wp-admin/admin-ajax.php'; }

  var ACTIONS = {
    list: 'mobile_community_get_list',
    circles: 'mobile_community_get_circles',
    msg: 'mobile_community_get_msg',
    user: 'mobile_community_get_user',
    post: 'mobile_community_get_post',
    cats: 'mobile_community_get_cats',
    comments: 'mobile_community_get_comments',
    addComment: 'mobile_community_add_comment',
    createPost: 'mobile_community_create_post',
    setCover: 'mobile_community_set_cover',
    sendMsg: 'mobile_community_send_msg',
    msgHistory: 'mobile_community_get_msg_history',
    publishMeta: 'mobile_community_get_publish_meta',
    like: 'mobile_community_like_post',
    favorite: 'mobile_community_favorite_post',
    follow: 'mobile_community_follow_user',
    privacy: 'mobile_community_set_privacy',
    avatar: 'mobile_community_set_avatar',
    updateProfile: 'mobile_community_update_profile',
    checkin: 'mobile_community_checkin',
    checkinInfo: 'mobile_community_checkin_info',
    userList: 'mobile_community_get_user_list',
    upload: 'mobile_community_upload_image',
    orders: 'mobile_community_get_orders',
    update: 'mobile_community_check_update',
    updatePost: 'mobile_community_update_post',
    appLogin: 'mobile_community_app_login',
    appLogout: 'mobile_community_app_logout',
    getNonce: 'mobile_community_get_nonce',
    forumTabs: 'mobile_community_get_forum_tabs',
    forumPlates: 'mobile_community_get_forum_plates',
    msgDetail: 'mobile_community_get_msg_detail',
    getLevel: 'mobile_community_get_level',
    getBindings: 'mobile_community_get_bindings',
    getMedals: 'mobile_community_get_medals',
    getNotify: 'mobile_community_get_notify_prefs',
    setNotify: 'mobile_community_set_notify_prefs',
    getWallet: 'mobile_community_get_wallet',
    getAddresses: 'mobile_community_get_addresses',
    saveAddress: 'mobile_community_save_address',
    delAddress: 'mobile_community_del_address',
    delComment: 'mobile_community_del_comment',
    regStatus: 'mobile_community_reg_status',
    appRegister: 'mobile_community_app_register',
    userProfile: 'mobile_community_get_user_profile',
    getDrafts: 'mobile_community_get_drafts',
    saveDraft: 'mobile_community_save_draft',
    delDraft: 'mobile_community_del_draft',
    getCart: 'mobile_community_get_cart',
    cartAdd: 'mobile_community_cart_add',
    cartUpdate: 'mobile_community_cart_update',
    cartDel: 'mobile_community_cart_del',
    getDiscounts: 'mobile_community_get_discounts',
    submitOrderComment: 'mobile_community_submit_order_comment',
    orderPreview: 'mobile_community_order_preview',
    shopReady: 'mobile_community_shop_ready',
    shopNonce: 'mobile_community_shop_nonce',
    chargeCard: 'mobile_community_charge_card',
    chargeOffline: 'mobile_community_charge_offline',
    chargeInfo: 'mobile_community_charge_info',
    orderDetail: 'mobile_community_get_order_detail',
    getAfterSale: 'mobile_community_get_after_sale',
    applyAfterSale: 'mobile_community_apply_after_sale',
    afterSaleRecords: 'mobile_community_after_sale_records',
    getRewards: 'mobile_community_get_rewards',
    saveRewards: 'mobile_community_save_rewards',
    userRewards: 'mobile_community_user_rewards',
    reportReasons: 'mobile_community_report_reasons',
    submitReport: 'mobile_community_submit_report',
    followPlate: 'mobile_community_follow_plate',
    getFollowPlates: 'mobile_community_get_follow_plates',
    getBlacklist: 'mobile_community_get_blacklist',
    toggleBlacklist: 'mobile_community_toggle_blacklist',
    scorePost: 'mobile_community_score_post',
    submitVote: 'mobile_community_submit_vote',
    adoptAnswer: 'mobile_community_adopt_answer',
    authApply: 'mobile_community_auth_apply',
    authStatus: 'mobile_community_auth_status',
    banAppeal: 'mobile_community_ban_appeal',
    banStatus: 'mobile_community_ban_status',
    applyMod: 'mobile_community_apply_moderator',
    modStatus: 'mobile_community_moderator_status',
    auditPost: 'mobile_community_audit_post',
    auditList: 'mobile_community_audit_list',
    savePlate: 'mobile_community_save_plate',
    plateAdminData: 'mobile_community_plate_admin_data',
    wearMedal: 'mobile_community_wear_medal',
    hotSearch: 'mobile_community_hot_search',
    getPoster: 'mobile_community_get_poster'
  };

  /* URL 调试钩子：?api_base=http://127.0.0.1:8099&use_mock=1&mcm_page=profile&mcm_login=1 */
  function qp(k) { var m = location.search.match(new RegExp('[?&]' + k + '=([^&]+)')); return m ? decodeURIComponent(m[1]) : ''; }
  (function applyQueryOverrides() {
    if (qp('api_base')) API_CONFIG.BASE_URL = qp('api_base');
    if (qp('use_mock')) API_CONFIG.USE_MOCK = qp('use_mock') === '1';
  })();

  /* 带超时的 fetch：服务器慢时不要让请求无限挂着（移动端会先判超时再报网络异常） */
  function fetchWithTimeout(url, opts, ms) {
    ms = ms || 25000;
    return new Promise(function (resolve, reject) {
      var done = false;
      var timer = setTimeout(function () {
        if (done) return;
        done = true;
        reject(new Error('timeout'));
      }, ms);
      fetch(url, opts).then(function (r) {
        if (done) return;
        done = true; clearTimeout(timer); resolve(r);
      }).catch(function (e) {
        if (done) return;
        done = true; clearTimeout(timer); reject(e);
      });
    });
  }

  function api(action, params) {
    var body = Object.assign({ action: action, page: 1, per_page: 10, type: 'post', tax: '' }, params || {});
    if (window.MCM_NONCE) body._mcp_nonce = window.MCM_NONCE; /* 写接口安全校验（app_shell 注入） */
    if (!API_CONFIG.USE_MOCK) {
      return fetchWithTimeout(ajaxUrl(), {
        method: 'POST',
        headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
        body: new URLSearchParams(body).toString(),
        credentials: 'include'
      }).then(function (r) { return r.json(); });
    }
    return mockApi(action, body);
  }

  /* ============================================================
   * 写操作 nonce 自取（修 App 静态入口 403）
   *  背景：Android WebView 首选加载静态 /app/index.html，该文件没有
   *        window.MCM_NONCE（只有动态入口 ?mcp_app=1 才由 PHP 注入），
   *        而后端 verify_write_nonce() 强制校验 → 评论/发帖/编辑/点赞/
   *        上传在 App 里全部 403。
   *  方案：启动时若 window.MCM_NONCE 缺失，先请求公开接口
   *        action=mobile_community_get_nonce 取回 nonce 再放行写操作。
   *        取不到时保留重试（不写空串），并在 toast 中明确提示。
   * ============================================================ */
  var nonceReady = null;          /* Promise：nonce 首次就绪 */
  var nonceRetryTimer = null;
  var nonceFailedNotified = false;

  function rawPost(action, params) {
    return fetch(ajaxUrl(), {
      method: 'POST',
      headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
      body: new URLSearchParams(params || {}).toString(),
      credentials: 'include'
    }).then(function (r) { return r.json(); });
  }

  /**
   * 强制重新获取 nonce。
   * WordPress 的 nonce 与「当前用户 ID + 会话 token」绑定：
   * 页面加载时未登录 → 注入的是 uid=0 的 nonce，登录后该 nonce 立即失效，
   * 导致点赞/评论/发帖全部被判为未登录。所以登录、登出、切换账号后必须重建。
   */
  function refreshNonce() {
    window.MCM_NONCE = '';
    nonceReady = null;
    nonceFailedNotified = false;
    return ensureNonce();
  }

  /** 确保 window.MCM_NONCE 就绪；返回 Promise（失败 reject，供写接口提示） */
  /* 注入的 nonce 记一个取到时间：超过 6 小时就主动换新，
     别等到用户点按钮失败才被动重试（WP nonce 本身 12–24 小时过期，
     留一半余量足够安全，又不会频繁请求）。 */
  var NONCE_TTL = 6 * 3600 * 1000;
  var nonceAt = 0;
  function nonceStale() {
    return !nonceAt || (Date.now() - nonceAt > NONCE_TTL);
  }

  function ensureNonce() {
    if (window.MCM_NONCE && String(window.MCM_NONCE).length && !nonceStale()) {
      nonceReady = Promise.resolve(window.MCM_NONCE);
      return nonceReady;
    }
    if (window.MCM_NONCE && String(window.MCM_NONCE).length && !nonceAt) {
      /* 首次见到注入的 nonce，记时间后直接用 */
      nonceAt = Date.now();
      nonceReady = Promise.resolve(window.MCM_NONCE);
      return nonceReady;
    }
    if (nonceReady) return nonceReady;
    nonceReady = rawPost(ACTIONS.getNonce, { action: ACTIONS.getNonce })
      .then(function (res) {
        var n = res && res.code === 200 && res.data && res.data.nonce;
        if (n) {
          window.MCM_NONCE = n;
          nonceAt = Date.now();
          nonceFailedNotified = false;
          return n;
        }
        throw new Error('nonce-empty');
      })
      .catch(function (err) {
        /* 取不到：不写空串（避免静默 403），清掉缓存以便下次重试 */
        nonceReady = null;
        if (!nonceFailedNotified) {
          nonceFailedNotified = true;
          toast('登录态校验失败，请重新进入');
        }
        if (!nonceRetryTimer) {
          nonceRetryTimer = setTimeout(function () {
            nonceRetryTimer = null;
            ensureNonce().catch(function () { });
          }, 3000);
        }
        throw err;
      });
    return nonceReady;
  }

  /** 写接口专用：确保 nonce 就绪后再发请求 */
  /**
   * 写操作
   *
   * 【坑】原来只调一次 ensureNonce() 就直接提交。但 ensureNonce 看到
   * window.MCM_NONCE 有值就原样返回 —— 哪怕这个值已经过期。
   * WP 的 nonce 有生命周期（默认 12–24 小时），页面被缓存、或者 App 挂在后台
   * 很久再回来，注入的 nonce 就是死的。用户表现为「顶一下踩一下」报
   * 「页面已过期，请刷新后重试」，而且刷新前一直失败。
   *
   * 现在：遇到 nonce 类失败（403 + 提示里含"过期/校验/刷新"）就丢掉旧值、
   * 重新取一次 nonce 再重试一遍。用户无感知，只有第二次还失败才报错。
   */
  var NONCE_FAIL_RE = /过期|校验失败|刷新页面|csrf|nonce/i;

  function isNonceFailure(res) {
    if (!res) return false;
    if (res.code === 403) return true;
    return NONCE_FAIL_RE.test(String(res.msg || ''));
  }

  function apiWrite(action, params) {
    return ensureNonce().then(function () {
      return api(action, params).then(function (res) {
        if (!isNonceFailure(res)) return res;
        /* 可能是拿了个过期 nonce：作废它，重新取，再试一次 */
        window.MCM_NONCE = '';
        nonceReady = null;
        return ensureNonce().then(function () {
          return api(action, params);
        });
      });
    });
  }

  /* 启动即自取 nonce（不阻塞首屏渲染） */
  if (!window.MCM_NONCE) {
    try { ensureNonce().catch(function () { }); } catch (e) { }
  }

  /* 弹层统一挂载点：必须放进 .mcm-app 里，否则 `.mcm-app .mcm-modal-mask` 这类
     带前缀的样式全部失效，弹层会变成无样式的裸 HTML（曾导致「个人页背景图」「更新面板」
     直接裸露在页面里、还能重复叠加）。 */
  function mountOverlay(el, id) {
    if (id) {
      var old = document.getElementById(id);
      if (old && old.parentNode) old.parentNode.removeChild(old);   // 幂等：先清旧的
    }
    var host = qs('.mcm-app') || document.body;
    host.appendChild(el);
    return el;
  }

  /* ================= 数据缓存（localStorage，SWR：先画缓存秒开，再静默刷新覆盖） ================= */
  /* 品牌色混色：把后台 hex 与纯白/纯黑按比例混出派生色，产出实色 hex。
     为什么不在 CSS 里直接 color-mix()：老 WebView 不支持 color-mix，
     自定义属性一旦被写成无效值就整条失效（背景/文字会掉色）。
     JS 侧算成实色，所有浏览器都跟随后台改色；CSS 里的 color-mix 派生式
     保留为「JS 没跑到」时的第二层。 */
  function mixHex(hex, base, pct) {
    var h = String(hex || '').trim().replace('#', '');
    if (!/^[0-9a-fA-F]{6}$/.test(h)) return null;
    var b = String(base || '').replace('#', '');
    if (!/^[0-9a-fA-F]{6}$/.test(b)) return null;
    /* 两个比例分开算，不要用 (1 - p)：
       1 - 0.9 在 IEEE754 下 = 0.09999999999999998，
       于是 255 * (1 - 0.9) = 25.499999999999993 → Math.round = 25，
       而原生 App 的 mixSrgb() 用 Float32 算得 25.5 → 取整 26，两端差 1（Δ=1）。
       改成 (100 - pct) / 100 后 JS 与 App 的 30 个派生色逐字全等（Δ=0）。 */
    var p = pct / 100, q = (100 - pct) / 100, out = '#';
    for (var i = 0; i < 3; i++) {
      var c = parseInt(h.substr(i * 2, 2), 16);
      var t = parseInt(b.substr(i * 2, 2), 16);
      var v = Math.round(c * p + t * q);
      out += ('0' + v.toString(16)).slice(-2);
    }
    return out;
  }
  /* WCAG 相对亮度与对比度（口径与原生 App Tokens.kt:132-141 一致：
     阈值 0.03928 / 2.4 次幂 / 0.2126-0.7152-0.0722 权重）。 */
  function relLum(hex) {
    var h = String(hex || '').trim().replace('#', '');
    if (!/^[0-9a-fA-F]{6}$/.test(h)) return null;
    var c = [0, 1, 2].map(function (i) {
      var v = parseInt(h.substr(i * 2, 2), 16) / 255;
      return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    });
    return 0.2126 * c[0] + 0.7152 * c[1] + 0.0722 * c[2];
  }
  function contrastRatio(a, b) {
    var la = relLum(a), lb = relLum(b);
    if (la === null || lb === null) return null;
    var hi = Math.max(la, lb), lo = Math.min(la, lb);
    return (hi + 0.05) / (lo + 0.05);
  }
  /* 等效 App ensureContrast（Tokens.kt:142-149）：对比度不足 4.5 就一档一档向黑压。
     基准底色 = 实际会承载品牌文字的**最不利浅底**，不是纯白、也不是 #F5F6F7：
       相对亮度：#FFE9EC(品牌浅底) 0.856 < #F5F6F7 0.920 < #fff 1.0
       深色文字的对比度 = (L底+0.05)/(L字+0.05) → 底越暗对比度越低，
       所以拿 #F5F6F7 当基准会漏判：「对 #F5F6F7 达标」推不出「对品牌浅底达标」。
     承载品牌文字的浅底清单（css/mcm.css 中 background 为 var(--mcm-brand-soft) 的规则）：
       .mcm-chip-price / .mcm-pub-cat.on / .mcm-editor-bar button.on / .mcm-forum-plate /
       .mcm-thread-quote-tag / .mcm-thread-plate / .mcm-addr-def / .mcm-ucard-lv /
       .mcm-as-type.on / .mcm-rp-reason.on / .mcm-sr-chip:active / .mcm-spec-opt.is-on /
       .mcm-charge-btn-line —— 底色都是 --mcm-brand-soft（默认品牌色下 = #FFE9EC，最暗）。
     取「当前品牌色派生的 brand-soft」与 #FFE9EC 中更暗的一个作为基准：
       默认品牌色下两者都是 #FFE9EC；
       自定义浅品牌色下 brand-soft 更亮 → 基准仍是 #FFE9EC；
       自定义深品牌色下 brand-soft 更暗 → 基准取更暗的那个，保证不会漏判。
      注：上面这 13 处「品牌浅底 + 品牌字」现已改用第六档 --mcm-brand-text-on-soft
        （浅底专用档），本基准底继续服务第五档 brand-text 的其余使用点（白底/中性浅底）。 */
  function ensureContrast(fg, bg) {
    var c = contrastRatio(fg, bg);
    if (c === null) return fg;
    if (c >= 4.5) return fg;
    for (var i = 1; i <= 24; i++) {
      /* lerp(fg, Black, i/24)：mixHex 的 pct 是「第一个参数的占比」，
         所以这里传 (100 - i/24)% 的 fg，其余给黑 —— 与 App lerp(fg, Color.Black, i/24f) 同向。 */
      var out = mixHex(fg, '#000000', 100 - i / 24 * 100);
      if (!out) continue;
      var r = contrastRatio(out, bg);
      if (r !== null && r >= 4.5) return out;
    }
    return '#000000';
  }
  /* 基准底色：品牌浅底 --mcm-brand-soft 的静态值 #FFE9EC 与「当前品牌色派生浅底」取更暗者 */
  function brandTextBaseBg(brand) {
    var soft = mixHex(brand, '#ffffff', 10);
    if (!soft) return '#FFE9EC';
    return (relLum(soft) < relLum('#FFE9EC')) ? soft : '#FFE9EC';
  }
  /* 品牌色「作文字」时的可读色（App McmColors.brandText：Tokens.kt:29 默认值 + :142-149 校正）。
     默认品牌色 #FF2442 → #D81B33（App 固定值，且与 CSS 静态兜底逐字一致）；
     自定义色 → 先按 CSS @supports 同式起步（品牌 70% + #7D0610 30%），
     再 ensureContrast 压到对「最不利浅底」≥4.5:1。 */
  function brandTextFor(brand) {
    if (String(brand || '').trim().toUpperCase() === '#FF2442') return '#D81B33';
    var base = mixHex(brand, '#7D0610', 70);
    if (!base) return '#D81B33';
    return ensureContrast(base, brandTextBaseBg(brand));
  }
  /* 第六档：品牌浅底上的品牌字（--mcm-brand-text-on-soft），默认 #C2182E。
     为什么必须比 brand-text 深一档：#D81B33 在品牌浅底 #FFE9EC 上只有 4.39:1（AA 不达标），
     而「浅底 + 品牌字」是全站最常见的选中态（价格胶囊 / 选中 chip / 版块标 / 等级标…）。
     默认品牌色 #FF2442 → #C2182E（与 CSS 静态兜底逐字一致）；
     自定义色 → 起步色与第五档同式（品牌 70% + #7D0610 30%），
     再 ensureContrast 压到对「最不利浅底」≥4.5:1。
     为什么起步色与第五档同式：定稿口径要求第六档不比第五档更浅 ——
       旧口径（品牌 50% + #850C1A 50%）起步色比第五档浅，自定义色下第六档可能反而更亮，
       违反 base3 ≤ base2 ⇒ text6 亮度 ≤ text5 的不变式。
       改为与第五档同一起点后，两档只在「基准底」上分叉：base3 更暗 ⇒ ensureContrast 压得
       不比第五档浅 ⇒ text6 亮度 ≤ text5 恒成立（相等的场景：两档落在同一档校正结果）。
     基准底比 brandTextBaseBg 更保守一档：浅底品牌字不止压在 brand-soft（#FFE9EC）上，
     还压在「品牌 12% + 白」的 chip 底（#FFE5E8）上 —— 后者更暗（L 0.8312 < 0.8559），
     底越暗对比度越低，所以取更暗的那个当基准，避免自定义色下漏判。 */
  function brandTextOnSoftBaseBg(brand) {
    var base = '#FFE9EC';
    var cands = [mixHex(brand, '#ffffff', 10), mixHex(brand, '#ffffff', 12)];
    for (var i = 0; i < cands.length; i++) {
      var c = cands[i];
      if (c && relLum(c) !== null && relLum(c) < relLum(base)) base = c;
    }
    return base;
  }
  function brandTextOnSoftFor(brand) {
    if (String(brand || '').trim().toUpperCase() === '#FF2442') return '#C2182E';
    /* 起步色与第五档 brandTextFor() 同式：品牌 70% + #7D0610 30%（定稿口径） */
    var base = mixHex(brand, '#7D0610', 70);
    if (!base) return '#C2182E';
    return ensureContrast(base, brandTextOnSoftBaseBg(brand));
  }
  /* 第七档：品牌色「承载白字」时的底色（--mcm-brand-on-white），默认 #C01B32。
     什么时候用：**白字压在品牌底上**（实心主按钮 / 角标 / 自己的气泡 / 商城底栏主按钮…）时用这一档，
     而不是 --mcm-brand —— 默认品牌色 #FF2442 上压纯白只有 3.76:1（<4.5，AA 不达标）。
     算法与原生 App ensureWhiteOnBrand()（Tokens.kt:278-293）**同式同序**：
       起点 = brandPress（品牌 86% + 黑 14%），再向黑逐档 mixSrgb(base, Black, i/24)（i = 0..24），
       取**最浅**（第一个）满足「白字压在它上面 ≥4.5:1」的一档。
     「白字」的判定口径与 App 一致：白字可能是半透明的（85% / 90%），按**合成后的实际呈现色**算 ——
       on = 底色 ×(1-alpha) + 白 ×alpha，对比度 = contrast(on, 底色)。
     默认品牌色走契约常量 #C01B32（与 App DefaultBrandOnWhite、Tokens.kt:39-43 逐字相同），
     不走公式（公式在默认色下会解出 brandPress 本身，与两端契约冲突）。 */
  function blendWhiteOn(bg, alpha) {
    var h = String(bg || '').trim().replace('#', '');
    if (!/^[0-9a-fA-F]{6}$/.test(h)) return null;
    var out = '#';
    for (var i = 0; i < 3; i++) {
      var c = parseInt(h.substr(i * 2, 2), 16) / 255;
      /* 先合成再取整到 8bit：与 App Color(...) 的量化口径一致（App 的 Color 内部就取整到字节） */
      var v = Math.round((c * (1 - alpha) + alpha) * 255);
      out += ('0' + v.toString(16)).slice(-2);
    }
    return out;
  }
  function ensureWhiteOnBrand(base, alpha) {
    alpha = (alpha === undefined || alpha === null) ? 0.85 : alpha;
    for (var i = 0; i <= 24; i++) {
      /* lerp(base, Black, i/24)：mixHex 的 pct 是「第一个参数的占比」，
         所以这里传 (100 - i/24)% 的 base、其余给黑 —— 与 App mixSrgb(base, Color.Black, i/24f) 同向。 */
      var v = mixHex(base, '#000000', 100 - i / 24 * 100);
      if (!v) continue;
      var on = blendWhiteOn(v, alpha);
      var r = contrastRatio(on, v);
      if (r !== null && r >= 4.5) return v;
    }
    return '#000000';
  }
  function brandOnWhiteFor(brand) {
    if (String(brand || '').trim().toUpperCase() === '#FF2442') return '#C01B32';
    var press = mixHex(brand, '#000000', 86);
    if (!press) return '#C01B32';
    return ensureWhiteOnBrand(press);
  }
  /* 承载档的渐变深端：在承载档基础上再压深 14% 黑（App brandOnWhiteDeep，Tokens.kt:123-126）。
     默认色下 = #C01B32 压 14% 黑 = #A5172B，与 App 逐字相同。 */
  function brandOnWhiteDeepFor(onWhite) {
    return mixHex(onWhite || '#C01B32', '#000000', 86) || '#A5172B';
  }
  /* 把品牌色 + 派生色写到 .mcm-app 元素自身的 inline style。
     为什么必须写在元素上（而不是 <html>）：
       令牌层 css/mcm-tokens.css 与 PHP 注入
       (mobile-community-panel/includes/class-mcp-frontend.php:93-107 产出
        .mcm-app{--mcm-brand:#…;--mcm-brand-press:#…})
       都在 .mcm-app 选择器上就地声明，同特异性且更靠近元素 ——
       写在 <html> 上会被它们盖掉（实测：读到的还是子比色 #f04494，不是后台色）。
       inline style 优先级高于任何样式表规则，能同时压过这两层。 */
  function applyBrandVars(brand) {
    var el = document.getElementById('mcmApp') || document.querySelector('.mcm-app');
    if (!el) {
      /* SPA 外壳还没进 DOM（脚本在 <head>，.mcm-app 在 body）：先记下，DOM 就绪后补写 */
      window.MCM_BRAND_PENDING = brand;
      if (!window.MCM_BRAND_PENDING_BOUND) {
        window.MCM_BRAND_PENDING_BOUND = 1;
        document.addEventListener('DOMContentLoaded', function () {
          if (window.MCM_BRAND_PENDING) applyBrandVars(window.MCM_BRAND_PENDING);
        });
      }
      return;
    }
    /* 派生色：口径以原生 App 为准（AppConfig/Tokens.kt:122-124），两端必须完全一致：
         soft  = 品牌 10% + 白 90%  → #FFE9EC（默认品牌色下）
         press = 品牌 86% + 黑 14%  → #DB1F39
         vivid = 品牌 90% + 白 10%  → #FF3A55（亮一档，比品牌色**浅**）
       CSS 侧 css/mcm-tokens.css 用同比例的 color-mix()，两套算法必须一致；
       这里在 JS 里算成实色 hex，是为老 WebView（无 color-mix）与 canvas 场景兜底。 */
    var soft = mixHex(brand, '#ffffff', 10) || mixHex('#FF2442', '#ffffff', 10);
    var press = mixHex(brand, '#000000', 86) || brand;
    var vivid = mixHex(brand, '#ffffff', 90) || brand;
    /* 品牌文字色：App 的第五档 brandText（Tokens.kt:29）。默认品牌色下 = #D81B33，
       与 CSS 令牌层静态兜底（css/mcm-tokens.css 的 --mcm-brand-text: #D81B33）逐字一致；
       自定义色下按 ensureContrast 压到对最不利浅底 ≥4.5:1。
       CSS @supports 里的 color-mix 用同一式子（品牌 70% + #7D0610 30%），
       JS inline 会压过它 —— 两套算法必须一致，否则同一品牌色下 CSS 与 JS 出的文字色会差一档。 */
    var brandText = brandTextFor(brand);
    /* 第六档：品牌浅底上的品牌字（默认 #C2182E）。
       浅底（品牌浅底 / 12% 白 chip 底）上的品牌字必须用这一档，brand-text 在 #FFE9EC 上只有 4.39:1。
       同样要写进 .mcm-app 的 inline style：只写在 CSS 令牌层会被 PHP 注入层 /
       tokens.css 的 .mcm-app 规则盖掉（v3.92.29 踩过的 inline 遮蔽坑）。 */
    var brandTextOnSoft = brandTextOnSoftFor(brand);
    /* 第七档：品牌色「承载白字」时的底色（默认 #C01B32）。
       白字压品牌底在默认品牌色下只有 3.76:1（<4.5），这一档把它提到 6.10:1；
       自定义色下由 ensureWhiteOnBrand() 从 brandPress 逐档向黑取「最浅满足白字 ≥4.5 的一档」。
       同样写进 .mcm-app 的 inline style（优先级高于 PHP 注入层 / tokens.css 的 .mcm-app 规则）。 */
    var brandOnWhite = brandOnWhiteFor(brand);
    var brandOnWhiteDeep = brandOnWhiteDeepFor(brandOnWhite);
    el.style.setProperty('--mcm-brand', brand);
    el.style.setProperty('--mcm-brand-soft', soft);
    el.style.setProperty('--mcm-brand-press', press);
    el.style.setProperty('--mcm-brand-vivid', vivid);
    el.style.setProperty('--mcm-brand-text', brandText);
    el.style.setProperty('--mcm-brand-text-on-soft', brandTextOnSoft);
    el.style.setProperty('--mcm-brand-on-white', brandOnWhite);
    el.style.setProperty('--mcm-brand-on-white-deep', brandOnWhiteDeep);
    /* 供 canvas 海报等拿不到 CSS 变量的地方取当前品牌色 */
    window.MCM_BRAND_COLOR = brand;
    window.MCM_BRAND_ON_WHITE = brandOnWhite;
    window.MCM_BRAND_ON_WHITE_DEEP = brandOnWhiteDeep;
  }
  /**
   * 应用后台「外观」配置为 CSS 变量。
   * 所有颜色/圆角/密度都从变量来，客户换视觉不用改代码 —— 这是 DIY 与商业授权的基础。
   */
  function applyTheme(t) {
    if (!t) return;
    var root = document.documentElement;
    /* 品牌色全站只有一个变量：--mcm-brand。
       真相源 = 后台「App 品牌色」theme.brand（默认 #FF2442，
       PHP 侧 mobile-community-panel/includes/ajax/trait-ajax-system.php:803-806）。
       后台改成什么色，H5 全站（含商城三块、排序栏短横、底栏渐变）跟着变。
       上一轮那个「商城新 UI 专用品牌色变量」本轮收掉：
       它只为商城新 UI 单独开一套品牌红，导致同一屏出现两种红，已删除。 */
    applyBrandVars(t.brand || '#FF2442');
    if (typeof t.radius === 'number') {
      root.style.setProperty('--mcm-r-md', t.radius + 'px');
      root.style.setProperty('--mcm-r-lg', (t.radius + 4) + 'px');
      root.style.setProperty('--mcm-r-sm', Math.max(0, t.radius - 4) + 'px');
    }
    /* 密度：统一改左右边距与列表间距，一处生效全站 */
    var dens = { compact: { g: 10, gap: 6 }, normal: { g: 13, gap: 8 }, loose: { g: 16, gap: 12 } };
    var d = dens[t.density] || dens.normal;
    root.style.setProperty('--mcm-gutter', d.g + 'px');
    root.style.setProperty('--mcm-density-gap', d.gap + 'px');
    document.body && document.body.setAttribute('data-mcm-density', t.density || 'normal');
    if (t.brandName) window.MCM_BRAND = t.brandName;
  }
  /* 模块是否开启（后台「外观 → 功能模块开关」） */
  function modOn(key) {
    if (!window.MCM_MODS) return true;
    return !!window.MCM_MODS[key];
  }
  /* 品牌名：优先后台配置，其次站点名，最后兜底 */
  function brandName() {
    return window.MCM_BRAND || '社区';
  }

  function cacheGet(key, ttl) {
    try {
      var raw = localStorage.getItem('mcm_cache:' + key);
      if (!raw) return null;
      var o = JSON.parse(raw);
      if (!o) return null;
      if (Date.now() - o.t > (ttl || 300000)) return null;
      return o.d;
    } catch (e) { return null; }
  }

  /**
   * 过期也返回（SWR 的关键）。
   *
   * 【为什么需要】cacheGet 一过期就返回 null，列表就只能干等网络 ——
   * 用户隔了半天再打开 App，缓存明明还在本地却完全用不上。
   * 正确做法：先用旧数据显示（不白屏），同时后台请求新数据覆盖。
   *
   * @returns {data, age} 或 null
   */
  function cacheGetStale(key) {
    try {
      var raw = localStorage.getItem('mcm_cache:' + key);
      if (!raw) return null;
      var o = JSON.parse(raw);
      if (!o || !o.d) return null;
      return { data: o.d, age: Date.now() - (o.t || 0) };
    } catch (e) { return null; }
  }
  function cacheSet(key, data) {
    try { localStorage.setItem('mcm_cache:' + key, JSON.stringify({ t: Date.now(), d: data })); } catch (e) { }
  }

  /* ================= 模拟数据（离线开发用，形状与插件一致） ================= */
  function mockApi(action, body) {
    return new Promise(function (resolve) {
      setTimeout(function () {
        if (action === ACTIONS.list) {
          var total = 12, start = (body.page - 1) * body.per_page;
          if (start >= total) return resolve({ code: 200, msg: 'success', data: [], has_more: false, total: total });
          var data = [];
          for (var i = 0; i < Math.min(body.per_page, total - start); i++) {
            var n = start + i + 1;
            data.push({ id: n, title: '秋日落叶限定的街角咖啡馆，随手一拍都是氛围感', desc: '这家店藏在梧桐树后面，太出片了。',
              cover: 'https://picsum.photos/seed/mcm' + n + '/400/' + (260 + (n % 4) * 90),
              avatar: 'https://i.pravatar.cc/48?img=' + ((n % 12) + 1), user: '落叶' + n, lv_num: (n % 6) + 1,
              likes: (n * 37) % 900, url: '', thumb: '', type: 'post', time: '2026-12-01' });
          }
          return resolve({ code: 200, msg: 'success', data: data, has_more: start + body.per_page < total, total: total });
        }
        if (action === ACTIONS.circles) {
          return resolve({ code: 200, msg: 'success', data: {
            banner: [{ img: '', text: '社区新版本上线,体验升级', url: '' }],
            circles: [
              { id: 1, name: '官方公告', desc: '社区动态与活动', icon: '📢', color: '#e3effd', url: '' },
              { id: 2, name: '游戏动漫', desc: '游戏动漫同好聚集', icon: '🎮', color: '#eceafc', url: '' },
              { id: 3, name: '摄影日常', desc: '记录光影瞬间', icon: '📷', color: '#fde3ec', url: '' },
              { id: 4, name: '美食分享', desc: '吃货集中营', icon: '🍜', color: '#fdeedd', url: '' },
              { id: 5, name: '运动健身', desc: '一起动起来', icon: '💪', color: '#e2f6e9', url: '' },
              { id: 6, name: '音乐交流', desc: '耳朵的栖息地', icon: '🎵', color: '#fde3ec', url: '' }
            ], boards: [], notice: null, homeTabs: [], isLogin: false, loginUrl: '', postUrl: '' },
            has_more: false, total: 6 });
        }
        if (action === ACTIONS.msg) {
          return resolve({ code: 200, msg: 'success', data: {
            chats: [
              { id: 1, name: '超级管理员', avatar: 'https://i.pravatar.cc/96?img=60', lv: 2, online: true, preview: '👌', time: '3 天前', url: '' },
              { id: 2, name: '官方小助手', avatar: '', lv: 1, online: false, preview: '欢迎来到' + brandName() + ',有什么可以帮您?', time: '3 天前', url: '' }
            ], cats: [], isLogin: true, total: 2 }, has_more: false, total: 2 });
        }
        if (action === ACTIONS.post) {
          var pid = parseInt(body.id, 10) || 0;
          return resolve({ code: 200, msg: 'success', data: {
            id: pid, title: '秋日落叶限定的街角咖啡馆，随手一拍都是氛围感',
            url: '', user: '落叶1', avatar: 'https://i.pravatar.cc/96?img=1', lv: 1,
            time: '2026-12-01 10:24', views: 46, likes: 13, comments: 2,
            content: '<p>这家店藏在梧桐树后面，太出片了。</p><h2>一、怎么找到它</h2><p>跟着落叶走就对了。</p><blockquote>拍照记得关闪光灯</blockquote>'
          }, has_more: false, total: 1 });
        }
        if (action === ACTIONS.user) {
          return resolve({ code: 200, msg: 'success', data: {
            logged: true, name: '123456', avatar: 'https://i.pravatar.cc/120?img=15', lv: 1,
            uid: '123456', likes: 0, follow: 1, fans: 1, bg: 'https://picsum.photos/seed/profilebg/750/380', works: 2 },
            has_more: false, total: 1 });
        }
        return resolve({ code: 404, msg: '未知接口', data: [], has_more: false, total: 0 });
      }, 250);
    });
  }

  /* ================= 工具 ================= */
  /* App 内打开站内页时附加 mcp_clean=1：插件检测后不输出面板壳，文章页纯净显示 */
  function withClean(url) {
    if (!url) return url;
    if (url.indexOf('mcp_clean=1') > -1) return url;
    return url + (url.indexOf('?') > -1 ? '&' : '?') + 'mcp_clean=1';
  }
  /* HTML 转义：textContent→innerHTML 只转义 & < >，这里再补上 " 和 '。
     原因：大量用法是拼进双引号属性（value="…"、data-name="…"、src="…"），
     只转 & < > 时昵称里的 a" onfocus="… 能注入事件处理器。
     补引号不影响任何现有用法：文本位置 &quot; / &#39; 照常显示成引号；
     属性位置浏览器解析时还原成原字符，getAttribute() 读回来仍是原值。
     （全文件没有任何把 esc() 结果拼进内联事件属性或 <script> 块的写法。） */
  function esc(s) {
    var d = document.createElement('div');
    d.textContent = s == null ? '' : String(s);
    return d.innerHTML.replace(/"/g, '&quot;').replace(/'/g, '&#39;');
  }
  function qs(sel, root) { return (root || document).querySelector(sel); }
  function qsa(sel, root) { return Array.prototype.slice.call((root || document).querySelectorAll(sel)); }

  /* 全局 Toast：所有占位交互必须有可见反馈（App 里 console.log 用户看不到） */
  var toastTimer = null;
  function toast(msg) {
    var t = qs('.mcm-toast');
    if (!t) { t = document.createElement('div'); t.className = 'mcm-toast'; (qs('.mcm-app') || document.body).appendChild(t); }
    t.textContent = msg;
    t.style.display = 'block';
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { t.style.display = 'none'; }, 1800);
  }

  /* App 环境标记：WebView 用它判断 SPA 是否真正加载成功（防 404/白屏全点死） */
  /* 预加载：先用上次缓存渲染频道与首页，避免每次打开都白屏等接口 */
  /* 注意：这里只定义，真正执行放到 IIFE 末尾（所有 var/函数都已就绪），
     否则会因 SYSTEM_CH / renderTabbar 等还未初始化而抛错（曾导致底栏渲染失败）。 */
  function preloadFromCache() {
    /* 优先级：服务端内联配置（最新） > localStorage 缓存（可能过期）。
       【重要】旧实现先用 MCM_BOOT_CFG 渲染，紧接着又从 localStorage 读回旧值覆盖它，
       导致后台改了频道后 App 冷启动仍显示最多 7 天前的旧配置 —— 表现为「删不掉/改不了」。
       现在内联配置存在时直接 return，不再读缓存。 */
    var usedInline = false;
    try {
      var bc = window.MCM_BOOT_CFG;
      if (bc && bc.channels) {
        usedInline = true;
        channelsData = bc.channels;
        circleData = circleData || {};
        circleData.channels = bc.channels;
        if (bc.gap) document.documentElement.style.setProperty('--mcm-gap', bc.gap + 'px');
        window.MCM_HOME_TABS_ON = bc.homeTabsOn !== false;
        window.MCM_PULL_REFRESH = bc.pullRefresh !== false;
        applyTheme(bc.theme);
        window.MCM_MODS = bc.mods || null;
        window.MCM_LAYOUT = (bc.theme && bc.theme.layout) || 'waterfall';
        window.MCM_COVER_RATIO = (bc.theme && bc.theme.coverRatio) || 'auto';
        if (bc.shopNav) circleData.shopNav = bc.shopNav;
        if (bc.shopSlides) circleData.shopSlides = bc.shopSlides;
        cacheSet('channels', bc.channels);   /* 同步刷新缓存，避免下次读到旧值 */
        try { renderTabbar(); } catch (e0) { }
      }
    } catch (e1) { }

    if (!usedInline) {
      /* 只有服务端没内联（老版本插件/异常）才退回本地缓存 */
      var ch = cacheGet('channels', 7 * 24 * 3600 * 1000);
      if (ch && ch.length) {
        channelsData = ch;
        try { renderTabbar(); } catch (e) { }
      }
    }
    /* 首页列表交给 ListController 的 SWR：命中缓存先画、再静默刷新。
       这里不再插入卡片，避免缓存内容与真实数据叠加渲染两份。 */
  }

  window.__MCM_APP__ = true;

  var heartSvg = '<svg class="mcm-heart" viewBox="0 0 24 24"><path d="M12 20.5C7 17 3.5 14 3.5 10.5A4.2 4.2 0 0 1 7.7 6.2 4.6 4.6 0 0 1 12 8.8a4.6 4.6 0 0 1 4.3-2.6 4.2 4.2 0 0 1 4.2 4.3c0 3.5-3.5 6.5-8.5 10z"/></svg>';

  /* 字母头像：头像图加载失败时兜底（Gravatar 国内常不可达） */
  /* 1×1 透明 GIF：图片失败后用它占住 src。
     实测（Chromium/WebView）：失败过的 <img> 即使 removeAttribute('src')，
     左上角仍会残留一个破图小图标；换成能解析成功的透明像素才会彻底消失。
     留白由 CSS 的 .mcm-cover-fail 负责，所以这里必须是透明的。 */
  var TRANSPARENT_PX = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';
  /* 取不到首字母时的中性人形占位（空名字 / 纯空白名）。
     底图透明，灰底由 img 自身的 background（--mcm-bg-2 / --mcm-bg-3）提供；
     描边灰色与 .mcm-cover-fail 那支破图 SVG 同色，保证全站失败态是同一套视觉。 */
  function neutralAvatar() {
    var svg = "<svg xmlns='http://www.w3.org/2000/svg' width='96' height='96'>" +
      "<g fill='none' stroke='#b6bac2' stroke-width='4' stroke-linecap='round' stroke-linejoin='round'>" +
      "<circle cx='48' cy='37' r='15'/><path d='M23 76c2.5-13.5 12.5-20.5 25-20.5S70.5 62.5 73 76'/></g></svg>";
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }
  function letterAvatar(name) {
    name = String(name == null ? '' : name).replace(/^\s+|\s+$/g, '');
    var ch = name.charAt(0);
    var cc = name.charCodeAt(0);
    /* 增补平面字符（emoji 等）占两个码元，只取 charAt(0) 会切出半个乱码 */
    if (cc >= 0xD800 && cc <= 0xDBFF && name.length > 1) ch = name.substr(0, 2);
    ch = ch.toUpperCase();
    /* 名字为空/纯空白：不显示「?」这种像出错的符号，改中性人形 */
    if (!ch) return neutralAvatar();
    var colors = ['#4aa3f0', '#9b6ef3', '#ff8a3d', '#3ecf6f', '#ff5722', '#fb2c53', '#f0b24a'];
    var h = 0; for (var i = 0; i < name.length; i++) h = (h * 31 + name.charCodeAt(i)) >>> 0;
    var c = colors[h % colors.length];
    var svg = "<svg xmlns='http://www.w3.org/2000/svg' width='96' height='96'><rect width='96' height='96' fill='" + c + "'/><text x='48' y='62' text-anchor='middle' font-size='42' fill='#fff' font-family='Arial'>" + ch + "</text></svg>";
    return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
  }
  window.__mcmAvatarFallback = function (el) {
    el.onerror = null;
    /* 不传 '?' 兜底：名字缺失时交给 letterAvatar 出中性人形，而不是渲染一个问号 */
    el.src = letterAvatar(el.getAttribute('data-name') || '');
    el.classList.add('mcm-loaded');
  };

  /* LV.01 格式徽章（橙色描边胶囊） */
  function lvTag(lv) { lv = Math.max(1, Math.min(6, parseInt(lv, 10) || 1)); var p = lv < 10 ? '0' + lv : '' + lv; return '<span class="mcm-lv">LV.' + p + '</span>'; }
  /* 可选徽章：后端有 v / audit / official 字段才渲染 */
  function optBadges(o) {
    o = o || {}; var h = '';
    if (o.v) h += '<span class="mcm-badge-v"><i>V</i></span>';
    if (o.audit) h += '<span class="mcm-badge-audit">审</span>';
    if (o.official) h += '<span class="mcm-badge-official">官方</span>';
    /* 付费/会员角标（子比 posts_zibpay）：已解锁显示「已购」灰标，未解锁显示价格 */
    if (o.pay) {
      if (o.unlocked) {
        h += '<span class="mcm-badge-paid">已购</span>';
      } else {
        var pr = (o.price !== null && o.price !== undefined) ? Number(o.price) : 0;
        var label;
        if (o.price_unit === 'points') label = pr > 0 ? (pr + '积分') : '积分';
        else label = pr > 0 ? ('￥' + pr) : '付费';
        h += '<span class="mcm-badge-pay">' + label + '</span>';
      }
    } else if (o.vip) {
      h += '<span class="mcm-badge-vip">VIP</span>';
    }
    return h;
  }

  /* 单列列表式：图左文右，一屏能看更多条（文字型站点用） */
  function cardListHtml(p) {
    return '<div class="mcm-card mcm-card-row" data-post-id="' + esc(p.id) + '" data-url="' + esc(p.url || '') + '">' +
      '<img class="mcm-card-thumb mcm-lazy" decoding="async" data-src="' + esc(p.cover || p.thumb || '') + '" alt="">' +
      '<div class="mcm-card-body">' +
        '<p class="mcm-card-title">' + esc(p.title) + '</p>' +
        (p.desc ? '<p class="mcm-card-desc">' + esc(p.desc) + '</p>' : '') +
        '<div class="mcm-card-foot">' +
          '<span class="mcm-card-user">' + esc(p.user) + '</span>' +
          optBadges(p) +
          '<span class="mcm-card-like" data-pid="' + esc(p.id) + '">' + heartSvg + '<i>' + (p.likes || 0) + '</i></span>' +
        '</div>' +
      '</div></div>';
  }
  /* 三列网格：纯图浏览（图集型站点用） */
  function cardGridHtml(p) {
    return '<div class="mcm-card mcm-card-grid" data-post-id="' + esc(p.id) + '" data-url="' + esc(p.url || '') + '">' +
      '<img class="mcm-card-cover mcm-lazy" decoding="async" data-src="' + esc(p.cover || p.thumb || '') + '" alt="">' +
      '<span class="mcm-card-grid-like" data-pid="' + esc(p.id) + '">' + heartSvg + '<i>' + (p.likes || 0) + '</i></span>' +
    '</div>';
  }

  /* 双列瀑布流卡片 */
  function cardHtml(p) {
    return '<div class="mcm-card" data-post-id="' + esc(p.id) + '" data-url="' + esc(p.url || '') + '">' +
      '<img class="mcm-card-cover mcm-lazy" decoding="async" data-src="' + esc(p.cover || p.thumb || '') + '" alt="">' +
      '<div class="mcm-card-body">' +
        '<p class="mcm-card-title">' + esc(p.title) + '</p>' +
        (p.desc ? '<p class="mcm-card-desc">' + esc(p.desc) + '</p>' : '') +
        '<div class="mcm-card-foot">' +
          (p.avatar ? '<img class="mcm-card-avatar mcm-lazy" decoding="async" data-src="' + esc(p.avatar) + '" data-name="' + esc(p.user) + '" alt="">' : '') +
          '<span class="mcm-card-user">' + esc(p.user) + '</span>' +
          optBadges(p) +
          '<span class="mcm-card-like" data-pid="' + esc(p.id) + '">' + heartSvg + '<i>' + (p.likes || 0) + '</i></span>' +
        '</div>' +
      '</div></div>';
  }
  /* 作品卡：图片 + 左下角白色爱心（我的页） */
  function workHtml(p) {
    return '<div class="mcm-work-card" data-post-id="' + esc(p.id) + '" data-url="' + esc(p.url || '') + '">' +
      '<img class="mcm-work-cover mcm-lazy" data-src="' + esc(p.cover || p.thumb || '') + '" alt="">' +
      '<span class="mcm-work-like">' + heartSvg + '<i>' + (p.likes || 0) + '</i></span>' +
    '</div>';
  }
  function waterfallHtml(items, render) {
    var layout = window.MCM_LAYOUT || 'waterfall';
    var ratio = window.MCM_COVER_RATIO || 'auto';
    var rcls = ratio === 'auto' ? '' : ' mcm-ratio-' + ratio;

    /* 列表式：单列，图左文右 */
    if (layout === 'list') {
      var lr = render || cardListHtml;
      return '<div class="mcm-list-flow">' + items.map(function (c) { return lr(c); }).join('') + '</div>';
    }
    /* 网格：三列纯图 */
    if (layout === 'grid') {
      var gr = render || cardGridHtml;
      return '<div class="mcm-grid-flow' + rcls + '">' + items.map(function (c) { return gr(c); }).join('') + '</div>';
    }
    /* 瀑布流（默认） */
    render = render || cardHtml;
    var l = [], r = [];
    items.forEach(function (c, i) { (i % 2 === 0 ? l : r).push(render(c)); });
    return '<div class="mcm-waterfall' + rcls + '"><div class="mcm-waterfall-col">' + l.join('') +
      '</div><div class="mcm-waterfall-col">' + r.join('') + '</div></div>';
  }

  /* 失败后自动重试：页面级请求专用。失败只显示骨架屏并继续重试，永不显示错误页。 */
  function retryUntil(fn, delayMs) {
    var n = 0;
    var tick = function () {
      n++;
      var d = Math.min(8000, (delayMs || 500) * n);
      setTimeout(function () {
        try { fn(); } catch (e) { setTimeout(tick, d); }
      }, d);
    };
    tick();
  }

  /* 骨架屏（任何失败态都退化成它：用户看到的永远是「内容正在加载」，不存在错误页） */
  function skeletonHtml() {
    var card = function (tall) {
      return '<div class="mcm-sk-card"><div class="mcm-sk-cover' + (tall ? ' tall' : '') + '"></div>' +
        '<div class="mcm-sk-line"></div><div class="mcm-sk-line short"></div><div class="mcm-sk-foot"></div></div>';
    };
    return '<div class="mcm-skeleton mcm-skeleton-wrap mcm-skeleton-inline" aria-hidden="true">' +
      '<div class="mcm-skeleton-grid">' +
        '<div class="mcm-skeleton-col">' + card() + card(1) + card() + '</div>' +
        '<div class="mcm-skeleton-col">' + card(1) + card() + card(1) + '</div>' +
      '</div></div>';
  }

  /* 状态渲染：产品里不存在「错误页」。
     error 一律渲染成骨架屏（= 仍在加载），上层会持续重试直到成功或拿到缓存。 */
  function stateHtml(kind, text) {
    if (kind === 'loading') return '<div class="mcm-load-state"><span class="mcm-spinner"></span>加载中…</div>';
    if (kind === 'end') return '<div class="mcm-load-state">— 没有更多了 —</div>';
    if (kind === 'none') return '';                 /* 还有下一页：底部留空即可 */
    if (kind === 'error') return skeletonHtml();   /* 不显示任何错误文字与重试按钮 */
    return '<div class="mcm-empty"><div class="mcm-empty-icon">' + MCM_ICON.leaf(40) + '</div>' + esc(text || '暂无内容') + '</div>';
  }

  /* 图片懒加载 */
  /* 滚动容器是 #mcmContent 而不是视口，observer 的 root 必须指向它。
     这个表达式在脚本执行期求值，那时 #mcmContent 可能尚未就绪（拿到 null），
     root 变成视口 → 容器内滚动永远不触发观察 → 图片一直停在 data-src。
     改为惰性创建，首次 bindLazy 时再决定 root。 */
  var lazyObs = null;
  function getLazyObs() {
    if (lazyObs) return lazyObs;
    if (!('IntersectionObserver' in window)) return null;
    var rootEl = qs('#mcmContent');
    lazyObs = new IntersectionObserver(function (entries) {
        entries.forEach(function (en) {
          if (!en.isIntersecting) return;
          var img = en.target; lazyObs.unobserve(img);
          /* 失败判定只在 lazyLoad 里实现一份，这里不再重复写 onerror，
             否则两处逻辑迟早漂移（之前就是这样：改一处漏一处）。 */
          lazyLoad(img);
        });
      /* 不指定 root（= 视口）。#mcmContent 高度≈视口，用视口作基准更稳；
         之前用 root: #mcmContent 时若该元素在识别阶段还没进文档，
         observer 会静默失效，图片永远停在 data-src。 */
      }, { rootMargin: '600px' });
    return lazyObs;
  }
  /* 真正把 data-src 换成 src（observer 与同步兜底共用）
     —— 全站图片的失败判定只在这一处，九宫格 / 封面卡 / 头像都走它。 */
  function lazyLoad(img) {
    var src = img.getAttribute('data-src') || '';
    img.removeAttribute('data-src');
    if (!src) { img.classList.add('mcm-cover-fail', 'mcm-loaded'); return; }
    img.onload = function () { img.classList.add('mcm-loaded'); };
    img.onerror = function () {
      img.onerror = null;   /* 兜底只走一次，避免兜底图自身再失败时递归 */
      /* 带头像名字的 img（哪怕是空串）一律走头像兜底，绝不退成破图：
         有首字母 → 字母色块；取不到 → 中性人形。
         判 hasAttribute 而不是取值真值 —— data-name="" 也是头像，
         旧写法在这里会掉进封面兜底，头像位置露出灰破图。 */
      if (img.hasAttribute('data-name')) {
        img.src = letterAvatar(img.getAttribute('data-name'));
        img.classList.add('mcm-loaded');
        return;
      }
      /* 内容图（九宫格、封面卡）：占位块由 CSS 的 .mcm-cover-fail 画。
         src 换成透明像素而不是删除 —— 删除后破图图标会留在角上（实测）。 */
      img.classList.add('mcm-cover-fail', 'mcm-loaded');
      img.src = TRANSPARENT_PX;
    };
    img.src = src;
    if (img.complete && img.naturalWidth > 0) img.classList.add('mcm-loaded');
  }

  /* bindLazy 时同步判断一次是否已在视口内，是就直接加载。
     IntersectionObserver 在容器内滚动 + 动态插入的组合下不总是可靠触发，
     之前表现为首屏图片一直停在 data-src（灰色占位）。 */
  function inViewport(el, margin) {
    var r = el.getBoundingClientRect();
    var vh = window.innerHeight || document.documentElement.clientHeight;
    var vw = window.innerWidth || document.documentElement.clientWidth;
    return r.bottom > -margin && r.top < vh + margin && r.right > -margin && r.left < vw + margin;
  }

  function bindLazy(root) {
    var obs = getLazyObs();
    qsa('.mcm-lazy[data-src]', root).forEach(function (img) {
      if (inViewport(img, 600)) { lazyLoad(img); return; }
      if (obs) { obs.observe(img); return; }
      lazyLoad(img);
    });
  }
  /* 滚动时补一次，覆盖 observer 漏掉的情况（节流 200ms） */
  var lazyScrollTimer = null;
  function onLazyScroll() {
    if (lazyScrollTimer) return;
    lazyScrollTimer = setTimeout(function () {
      lazyScrollTimer = null;
      var host = qs('#mcmContent') || document;
      qsa('.mcm-lazy[data-src]', host).forEach(function (img) {
        if (inViewport(img, 600)) lazyLoad(img);
      });
    }, 200);
  }

  /* 滚动兜底：内容区滚动时补加载 */
  (function () {
    var host = qs('#mcmContent');
    if (host) host.addEventListener('scroll', onLazyScroll, { passive: true });
    window.addEventListener('scroll', onLazyScroll, { passive: true });
  })();

  /* ================= 检查更新（三件套版本一览 + APK 一键下载） ================= */
  function localAppInfo() {
    try {
      if (window.MCM && window.MCM.getInfo) return JSON.parse(window.MCM.getInfo());
    } catch (e) { }
    return { code: 0, name: 'web', platform: 'browser' };
  }
  /**
   * 启动时自动检查更新（不弹窗、不打扰）：
   * 发现新版本且用户没忽略过，就主动弹更新提示。
   * 用户点「稍后」会记住该版本，同一版本不再骚扰。
   */
  function autoCheckUpdate() {
    var local = localAppInfo();
    var ignored = '';
    try { ignored = localStorage.getItem('mcm_update_skip') || ''; } catch (e) { }
    api(ACTIONS.update, {}).then(function (res) {
      if (!res || res.code !== 200) return;
      var d = res.data || {};
      var apk = (d.update && d.update.apk) || null;
      if (!apk || !apk.url) return;
      /* 原生环境才比较 versionCode；浏览器里 local.code 为 0，不打扰 */
      if (!local.code) return;
      if (!(apk.versionCode > local.code)) return;
      if (ignored && ignored === String(apk.versionName)) return;   /* 用户忽略过这一版 */
      openUpdateDialog(d, local, apk, true);
    }).catch(function () { /* 静默失败，绝不打扰 */ });
  }

  /* 手动检查更新（设置页按钮） */
  function checkAppUpdate() {
    toast('检查更新中…');
    api(ACTIONS.update, {}).then(function (res) {
      if (res.code !== 200) { toast('更新服务不可用'); return; }
      var d = res.data || {};
      var apk = (d.update && d.update.apk) || null;
      openUpdateDialog(d, localAppInfo(), apk, false);
    }).catch(function () { toast('检查失败，请稍后再试'); });
  }

  /* 渲染更新弹窗。isAuto=true 表示启动时自动检测触发的（标题文案不同） */
  function openUpdateDialog(d, local, apk, isAuto) {
    (function () {
      /* 只有「确认是原生 App」且「服务端版本确实更高」才给下载按钮。
         原来的三元写反了：浏览器里 local.code 为 0 会走 true 分支，
         导致网页版也显示「下载新版」——用户点进去是个 APK，白跑一趟。 */
      var canUpdate = !!(apk && apk.url && local.code && Number(apk.versionCode) > Number(local.code));
      var pluginNew = !!(d.pluginLatest && d.plugin && d.pluginLatest !== d.plugin);
      var m = document.createElement('div');
      m.className = 'mcm-modal-mask';
      m.id = 'mcmUpdateModal';
      m.innerHTML = '<div class="mcm-update-modal">' +
        '<div class="mcm-update-head">' +
          '<div class="mcm-update-logo">' + MCM_ICON.leaf(26) + '</div>' +
          '<div class="mcm-update-title">麦麦</div>' +
        '</div>' +
        '<div class="mcm-update-ver-row">' +
          '<span class="mcm-update-ver">v' + esc(local.name || '—') + '</span>' +
          (canUpdate ? '<span class="mcm-update-chip mcm-update-chip-new">发现新版本 v' + esc(apk.versionName) + '</span>'
                     : '<span class="mcm-update-chip">已是最新</span>') +
        '</div>' +
        (canUpdate && apk.changelog ? '<div class="mcm-update-log">' + esc(apk.changelog) + '</div>' : '') +
        '<div class="mcm-update-meta">' +
          '<div><span>客户端</span><b>v' + esc(local.name || '—') + '</b></div>' +
          '<div><span>最新客户端</span><b class="' + (canUpdate ? 'is-new' : '') + '">v' + esc(apk.versionName || d.apkVer || '—') + '</b></div>' +
          '<div><span>插件 / 前端</span><b>v' + esc(d.plugin) + '</b></div>' +
          '<div><span>最新插件</span><b class="' + (pluginNew ? 'is-new' : '') + '">v' + esc(d.pluginLatest || d.plugin) + '</b></div>' +
          (d.source ? '<div class="mcm-update-src"><span>更新源</span><b>' + esc(shortHost(d.source)) + '</b></div>' : '') +
        '</div>' +
        (canUpdate
          ? '<button class="mcm-update-btn mcm-update-btn-primary" id="mcmUpdateDl">下载新版 v' + esc(apk.versionName) + '</button>'
          : '<button class="mcm-update-btn" id="mcmUpdateClose">关闭</button>') +
        (canUpdate ? '<button class="mcm-update-link" id="mcmUpdateLater">稍后再说</button>' : '') +
      '</div>';
      mountOverlay(m, m.id);
      /* 两个按钮互斥渲染：有更新时只有「稍后再说」，已最新时只有「关闭」。
         必须判空 —— 否则 qs 拿到 null 调 addEventListener 会抛错，
         后面的「稍后再说」绑定就永远执行不到（关不掉弹窗、也记不住忽略）。 */
      var closeBtn = qs('#mcmUpdateClose');
      if (closeBtn) closeBtn.addEventListener('click', function () { m.remove(); });
      /* 自动检测弹出来的，「稍后再说」要把这一版记下来，同一版本不再打扰 */
      var laterBtn = qs('#mcmUpdateLater');
      if (laterBtn) laterBtn.addEventListener('click', function () {
        if (isAuto && apk && apk.versionName) {
          try { localStorage.setItem('mcm_update_skip', String(apk.versionName)); } catch (e) { }
        }
        m.remove();
      });
      m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
      var dl = qs('#mcmUpdateDl');
      if (dl) dl.addEventListener('click', function () {
        var urls = (apk.urls && apk.urls.length) ? apk.urls : [apk.url];
        var target = urls[0] || apk.url;
        if (!target) { toast('下载地址缺失'); return; }
        dl.disabled = true;
        dl.textContent = '准备下载…';
        var hasBridge = !!(window.MCM && typeof window.MCM.download === 'function');
        if (!hasBridge) {
          toast('开始下载，请留意通知栏');
          m.remove();
          setTimeout(function () { window.location.href = target; }, 200);
          return;
        }
        /* 有原生桥：就地显示真实进度，不再盲等 */
        var box = m.querySelector('.mcm-update-meta');
        if (box) {
          var prog = document.createElement('div');
          prog.className = 'mcm-dl-progress';
          prog.innerHTML = '<div class="mcm-dl-bar"><i id="mcmDlBar" style="width:0%"></i></div>' +
                           '<div class="mcm-dl-pct" id="mcmDlPct">0%</div>';
          box.parentNode.insertBefore(prog, box.nextSibling);
        }
        window.MCM.download(target);
        var tries = 0;
        var timer = setInterval(function () {
          tries++;
          var raw = null;
          try { raw = window.MCM.getDownloadProgress(); } catch (e) { }
          var st = null;
          try { st = raw ? JSON.parse(raw) : null; } catch (e) { }
          if (st && st.pct >= 0) {
            var bar = qs('#mcmDlBar'), pct = qs('#mcmDlPct');
            if (bar) bar.style.width = st.pct + '%';
            if (pct) pct.textContent = st.pct + '%' + (st.total > 0 ? '（' + Math.round(st.bytes / 1048576 * 10) / 10 + ' / ' + Math.round(st.total / 1048576 * 10) / 10 + ' MB）' : '');
            dl.textContent = '下载中 ' + st.pct + '%';
            if (st.status === 'done') {
              clearInterval(timer);
              dl.textContent = '下载完成，正在安装…';
              if (pct) pct.textContent = '完成，请点击通知栏安装';
            } else if (st.status === 'fail') {
              clearInterval(timer);
              dl.disabled = false; dl.textContent = '下载失败，重试';
              if (pct) pct.textContent = '下载失败，请重试';
            }
          }
          if (tries > 1200) clearInterval(timer); // 最长约 10 分钟
        }, 500);
      });
    })();
  }

  /* ================= App 内登录弹窗（不离开 App，wp_signon 静默种 Cookie） ================= */
  /* ==============================================================
     购物车（复用主题 shop_cart user meta）
     ============================================================== */
  function openCartPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageCart');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageCart';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.cart = 'mcmPageCart';
    el.innerHTML = dynPageHead('购物车') + skeletonHtml();
    showPage('cart');

    function paint(d) {
      var items = d.items || [];
      var body = items.length
        ? items.map(function (it, i) {
            return '<div class="mcm-cart-item" data-ci="' + i + '">' +
              (it.thumb
                ? '<img class="mcm-cart-img" src="' + esc(it.thumb) + '" alt="">'
                : '<span class="mcm-cart-img mcm-img-fallback">' + MCM_ICON.image(20) + '</span>') +
              '<div class="mcm-cart-main">' +
                '<div class="mcm-cart-title">' + esc(it.title) + '</div>' +
                (it.okey ? '<div class="mcm-cart-opt">' + esc(it.okey) + '</div>' : '') +
                '<div class="mcm-cart-bottom">' +
                  '<span class="mcm-cart-price">¥' + esc(String(it.price)) + '</span>' +
                  '<span class="mcm-cart-q">' +
                    '<button type="button" data-cq="-1">−</button>' +
                    '<i>' + it.count + '</i>' +
                    '<button type="button" data-cq="1">+</button>' +
                  '</span>' +
                '</div>' +
              '</div>' +
              '<button type="button" class="mcm-cart-del" data-cdel>' + MCM_ICON.clear(15) + '</button>' +
            '</div>';
          }).join('')
        : '<div class="mcm-cart-empty">购物车还是空的</div>';

      el.innerHTML = dynPageHead('购物车') + '<div class="mcm-cart-list">' + body + '</div>' +
        (items.length
          ? '<div class="mcm-cart-foot">' +
              '<div class="mcm-cart-sum">合计 <b>¥' + esc(String(d.total)) + '</b></div>' +
              '<button class="mcm-cart-go" id="mcmCartGo">结算（' + d.count + '）</button>' +
            '</div>'
          : '');
      el.__items = items;
    }

    function load() {
      api(ACTIONS.getCart, {}).then(function (res) {
        var d = (res && res.data) || {};
        if (!d.logged) { el.innerHTML = dynPageHead('购物车') + '<div class="mcm-cart-empty">登录后查看购物车</div>'; return; }
        paint(d);
      }).catch(function () { el.innerHTML = dynPageHead('购物车') + skeletonHtml(); });
    }
    load();

    if (!el.__bound) {
      el.__bound = true;
      el.addEventListener('click', function (e) {
        var card = e.target.closest('[data-ci]');
        var go = document.querySelector('#mcmCartGo');
        if (e.target.closest('#mcmCartGo')) {
          /* 结算：把购物车塞进下单面板（取第一条，多条时提示） */
          var its = el.__items || [];
          if (!its.length) return;
          if (its.length > 1) toast('暂支持单件结算，已为你选中第一件');
          var it = its[0];
          openBuyPanel('buy', { id: it.id, title: it.title, price: it.price, stock: 999 }, it.count);
          return;
        }
        if (!card) return;
        var idx = +card.getAttribute('data-ci');
        var item = (el.__items || [])[idx];
        if (!item) return;

        if (e.target.closest('[data-cdel]')) {
          apiWrite(ACTIONS.cartDel, { product_id: item.id, options: item.okey || '' }).then(function (r) {
            if (r && r.code === 200) { toast('已移出购物车'); load(); }
            else toast((r && r.msg) || '操作失败');
          }).catch(function () { toast('网络异常'); });
          return;
        }
        var q = e.target.closest('[data-cq]');
        if (q) {
          var next = item.count + Number(q.getAttribute('data-cq'));
          if (next < 1) { toast('数量不能小于 1'); return; }
          apiWrite(ACTIONS.cartUpdate, { product_id: item.id, options: item.okey || '', count: next })
            .then(function (r) {
              if (r && r.code === 200) load();
              else toast((r && r.msg) || '操作失败');
            }).catch(function () { toast('网络异常'); });
        }
      });
    }
  }

  /* 运行时创建的页面没有静态 header，用这个统一生成（带返回） */
  function dynPageHead(title) {
    return '<div class="mcm-header-page mcm-header-dyn">' +
      '<button class="mcm-icon-btn mcm-dyn-back" data-jump="back" aria-label="返回">' +
        '<svg viewBox="0 0 24 24" class="mcm-svg" fill="none" stroke="currentColor" stroke-width="2.2">' +
          '<path d="M15 19l-7-7 7-7" stroke-linecap="round" stroke-linejoin="round"/></svg>' +
      '</button>' +
      '<h1 class="mcm-header-title">' + esc(title) + '</h1>' +
    '</div>';
  }

  /* ==============================================================
     草稿箱（服务端：post_status=draft，换设备也能看到）
     ============================================================== */
  function openDraftsPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageDrafts');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageDrafts';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.drafts = 'mcmPageDrafts';
    el.innerHTML = dynPageHead('草稿箱') + skeletonHtml();
    showPage('drafts');

    function paint(items) {
      el.innerHTML = dynPageHead('草稿箱') + '<div class="mcm-draft-list">' +
        (items.length
          ? items.map(function (d) {
              return '<div class="mcm-draft" data-did="' + d.id + '">' +
                '<div class="mcm-draft-main" data-dedit>' +
                  '<div class="mcm-draft-title">' + esc(d.title || '（无标题草稿）') + '</div>' +
                  '<div class="mcm-draft-ex">' + esc(d.excerpt || '还没有内容') + '</div>' +
                  '<div class="mcm-draft-meta">' +
                    '<span class="mcm-draft-type">' + ({ post: '文章', forum: '帖子', shop: '商品' }[d.type] || '文章') + '</span>' +
                    '<span class="mcm-draft-time">' + esc(d.time) + '</span>' +
                  '</div>' +
                '</div>' +
                '<div class="mcm-draft-ops">' +
                  '<button type="button" class="mcm-draft-op" data-dedit>继续编辑</button>' +
                  '<button type="button" class="mcm-draft-op" data-ddel>删除</button>' +
                '</div>' +
              '</div>';
            }).join('')
          : '<div class="mcm-draft-empty">还没有草稿</div>') +
      '</div>';
    }

    function load() {
      api(ACTIONS.getDrafts, {}).then(function (res) {
        var d = (res && res.data) || {};
        el.__items = d.items || [];
        paint(el.__items);
      }).catch(function () { el.innerHTML = skeletonHtml(); });
    }
    load();

    if (!el.__bound) {
      el.__bound = true;
      el.addEventListener('click', function (e) {
        var card = e.target.closest('[data-did]');
        if (!card) return;
        var id = card.getAttribute('data-did');
        var item = (el.__items || []).filter(function (x) { return String(x.id) === String(id); })[0];

        if (e.target.closest('[data-ddel]')) {
          if (!confirm('删除这篇草稿？删了就找不回来了')) return;
          apiWrite(ACTIONS.delDraft, { id: id }).then(function (r) {
            if (r && r.code === 200) { toast('已删除'); load(); }
            else toast((r && r.msg) || '删除失败');
          }).catch(function () { toast('网络异常'); });
          return;
        }
        if (e.target.closest('[data-dedit]') && item) {
          /* 拿全文再进发布页编辑 */
          api(ACTIONS.getPost, { id: item.id, raw: 1 }).then(function (res2) {
            var d2 = (res2 && res2.data) || {};
            openPublish({
              id: item.id,
              title: item.title,
              content: d2.content || '',
              cat_id: '',
              isDraft: true
            }, item.type);
          }).catch(function () { toast('打不开这篇草稿'); });
        }
      });
    }
  }

  /* 用户资料卡：点昵称/头像查看（字段受对方隐私设置约束） */
  function openUserCard(userId, userName) {
    var params = {};
    if (userId) params.id = userId;
    else if (userName) params.name = userName;
    else return;
    if (qs('#mcmUserCard')) return;

    api(ACTIONS.userProfile, params).then(function (res) {
      if (!res || res.code !== 200 || !res.data) {
        toast((res && res.msg) || '无法查看该用户资料');
        return;
      }
      var u = res.data;
      var rows = (u.rows || []).map(function (r) {
        return '<div class="mcm-ucard-row">' +
          '<span class="mcm-ucard-lb">' + esc(r.label) + '</span>' +
          '<span class="mcm-ucard-vl">' + esc(r.value) + '</span>' +
        '</div>';
      }).join('');

      var m = document.createElement('div');
      m.className = 'mcm-modal-mask';
      m.id = 'mcmUserCard';
      m.innerHTML =
        '<div class="mcm-ucard">' +
          '<button type="button" class="mcm-ucard-x" id="mcmUcardClose">' + MCM_ICON.clear(18) + '</button>' +
          '<div class="mcm-ucard-head">' +
            (u.avatar
              ? '<span class="mcm-ucard-avwrap">' +
                  '<img class="mcm-ucard-av" src="' + esc(u.avatar) + '" alt="">' +
                  /* 主题的 VIP/等级头像框，有就叠在头像上 */
                  (u.avatarBadge ? '<img class="mcm-ucard-frame" src="' + esc(u.avatarBadge) + '" alt="">' : '') +
                '</span>'
              : '<span class="mcm-ucard-av mcm-avatar-fallback">' + MCM_ICON.user(24) + '</span>') +
            '<div class="mcm-ucard-nm">' +
              '<b>' + esc(u.name) + '</b>' +
              (u.lv ? '<span class="mcm-ucard-lv">LV' + u.lv + '</span>' : '') +
            '</div>' +
          '</div>' +
          (rows ? '<div class="mcm-ucard-body">' + rows + '</div>'
                : '<div class="mcm-ucard-empty">这位用户还没有公开更多资料</div>') +
          (u.isSelf ? '' :
            '<button type="button" class="mcm-ucard-btn" id="mcmUcardFollow">关注 TA</button>' +
            '<button type="button" class="mcm-ucard-report" id="mcmUcardReport">举报 TA</button>' +
            '<button type="button" class="mcm-ucard-report" id="mcmUcardBlock">加入黑名单</button>') +
        '</div>';
      mountOverlay(m, m.id);
      qs('#mcmUcardClose').addEventListener('click', function () { m.remove(); });
      m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });

      var bb = qs('#mcmUcardBlock');
      if (bb) {
        bb.addEventListener('click', function () {
          apiWrite(ACTIONS.toggleBlacklist, { user_id: u.id }).then(function (r) {
            if (r && r.code === 200) {
              var on = !!(r.data && r.data.blocked);
              bb.textContent = on ? '已在黑名单' : '加入黑名单';
              toast(on ? '已加入黑名单，不再接收对方私信' : '已移出黑名单');
            } else toast((r && r.msg) || '操作失败');
          }).catch(function () { toast('网络异常'); });
        });
      }
      var rb = qs('#mcmUcardReport');
      if (rb) {
        rb.addEventListener('click', function () {
          m.remove();
          openReportModal({ userId: u.id, name: u.name });
        });
      }
      var fb = qs('#mcmUcardFollow');
      if (fb) {
        fb.addEventListener('click', function () {
          if (!isLogged()) { openLoginModal(); return; }
          apiWrite(ACTIONS.followUser, { id: u.id }).then(function (r) {
            if (r && r.code === 200) { fb.textContent = '已关注'; fb.disabled = true; toast('已关注'); }
            else toast((r && r.msg) || '操作失败');
          }).catch(function () { toast('网络异常'); });
        });
      }
    }).catch(function () { toast('网络异常'); });
  }

  /* 注册弹窗：字段与主题 user_signup 一致 */
  function openRegisterModal() {
    if (qs('#mcmRegModal')) return;
    /* 先查注册开闸状态，站点不开放或强制验证码时如实告知 */
    api(ACTIONS.regStatus, {}).then(function (res) {
      var d = (res && res.data) || {};
      if (!d.open) { toast('本站暂未开放注册，请联系站长'); return; }
      if (d.needVerify) {
        /* 站点开了人机验证：不在 App 内硬闯，引导去网页 */
        toast('本站注册需要人机验证，正在打开网页版…');
        var u = (window.MCM_BOOT_CFG && MCM_BOOT_CFG.siteUrl ? MCM_BOOT_CFG.siteUrl : (location.origin)) + '/wp-login.php?action=register';
        setTimeout(function () { window.open(u, '_blank'); }, 900);
        return;
      }
      buildRegisterModal(d);
    }).catch(function () { toast('网络异常'); });
  }

  function buildRegisterModal(cfg) {
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask mcm-login-mask';
    m.id = 'mcmRegModal';
    m.innerHTML =
      '<div class="mcm-login-modal" role="dialog" aria-modal="true">' +
        '<button type="button" class="mcm-login-close" id="mcmRegClose" aria-label="关闭">' + MCM_ICON.clear(18) + '</button>' +
        '<div class="mcm-login-brand">' + MCM_ICON.leaf(30) + '</div>' +
        '<h2 class="mcm-login-title">注册账号</h2>' +
        '<p class="mcm-login-sub">注册后可发帖、评论、私信</p>' +
        '<label class="mcm-field">' +
          '<span class="mcm-field-label">用户名</span>' +
          '<input class="mcm-login-input" id="mcmRegName" type="text" autocomplete="username" placeholder="登录时使用，不可重复">' +
        '</label>' +
        '<label class="mcm-field">' +
          '<span class="mcm-field-label">邮箱</span>' +
          '<input class="mcm-login-input" id="mcmRegEmail" type="email" inputmode="email" autocomplete="email" placeholder="用于找回密码">' +
        '</label>' +
        '<label class="mcm-field mcm-pwd-wrap">' +
          '<span class="mcm-field-label">密码</span>' +
          '<input class="mcm-login-input" id="mcmRegPass" type="password" autocomplete="new-password" placeholder="至少 ' + (cfg.minPass || 6) + ' 位">' +
        '</label>' +
        '<label class="mcm-field">' +
          '<span class="mcm-field-label">确认密码</span>' +
          '<input class="mcm-login-input" id="mcmRegPass2" type="password" autocomplete="new-password" placeholder="再输入一次">' +
        '</label>' +
        '<div class="mcm-login-err" id="mcmRegErr" role="alert" hidden></div>' +
        '<button class="mcm-login-submit" id="mcmRegGo">注 册</button>' +
        '<button class="mcm-login-switch" id="mcmBackLogin">已有账号？<b>去登录</b></button>' +
      '</div>';
    mountOverlay(m, m.id);
    var err = qs('#mcmRegErr'), go = qs('#mcmRegGo');
    var showErr = function (t) { err.textContent = t; err.hidden = !t; };
    var close = function () { m.remove(); };
    qs('#mcmRegClose').addEventListener('click', close);
    m.addEventListener('click', function (e) { if (e.target === m) close(); });
    qs('#mcmBackLogin').addEventListener('click', function () { close(); openLoginModal(); });

    qs('#mcmRegGo').addEventListener('click', function () {
      if (go.disabled) return;
      var name = qs('#mcmRegName').value.trim();
      var email = qs('#mcmRegEmail').value.trim();
      var p1 = qs('#mcmRegPass').value;
      var p2 = qs('#mcmRegPass2').value;
      if (!name) { showErr('请填写用户名'); return; }
      if (!/^[\w\-.]{2,20}$/.test(name)) { showErr('用户名只能用字母数字和 _ - .'); return; }
      if (!email || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email)) { showErr('请填写有效邮箱'); return; }
      if (p1.length < (cfg.minPass || 6)) { showErr('密码至少 ' + (cfg.minPass || 6) + ' 位'); return; }
      if (p1 !== p2) { showErr('两次输入的密码不一致'); return; }
      showErr('');
      go.disabled = true; go.textContent = '注册中…';
      /* 注册是 nopriv 接口，不需要 nonce；用 api() 而不是 apiWrite()，
         否则游客状态下 ensureNonce() 取不到 nonce 会直接报「网络异常」 */
      api(ACTIONS.appRegister, { name: name, email: email, password2: p1, repassword: p2 })
        .then(function (r) {
          if (r && r.code === 200) {
            if (r.data && r.data.need_verify) {
              showErr(r.data.msg || '本站注册需要人机验证');
              go.disabled = false; go.textContent = '注 册';
              return;
            }
            toast('注册成功');
            close();
            refreshUser().then(function () { if (homeCtrl) homeCtrl.reload(); });
          } else {
            showErr((r && r.msg) || '注册失败');
            go.disabled = false; go.textContent = '注 册';
          }
        }).catch(function () {
          showErr('网络异常，请重试');
          go.disabled = false; go.textContent = '注 册';
        });
    });
  }

  function openLoginModal(opts) {
    opts = opts || {};
    if (qs('#mcmLoginModal')) return;
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask mcm-login-mask';
    m.id = 'mcmLoginModal';
    m.innerHTML =
      '<div class="mcm-login-modal" role="dialog" aria-modal="true" aria-labelledby="mcmLoginTitle">' +
        '<button type="button" class="mcm-login-close" id="mcmLoginClose" aria-label="关闭">' +
          MCM_ICON.clear(18) +
        '</button>' +
        '<div class="mcm-login-brand">' + MCM_ICON.leaf(30) + '</div>' +
        '<h2 class="mcm-login-title" id="mcmLoginTitle">登录' + esc(brandName()) + '</h2>' +
        '<p class="mcm-login-sub">登录后可发帖、评论、私信</p>' +
        '<label class="mcm-field">' +
          '<span class="mcm-field-label">账号</span>' +
          '<input class="mcm-login-input" id="mcmLoginUser" type="text" autocomplete="username" ' +
            'inputmode="email" placeholder="用户名或邮箱" value="' + esc(opts.log || '') + '">' +
        '</label>' +
        '<label class="mcm-field mcm-pwd-wrap">' +
          '<span class="mcm-field-label">密码</span>' +
          '<input class="mcm-login-input" id="mcmLoginPass" type="password" autocomplete="current-password" placeholder="请输入密码">' +
          '<button type="button" class="mcm-pwd-eye" id="mcmPwdEye" aria-label="显示密码">' +
            '<svg viewBox="0 0 24 24" width="19" height="19"><path d="M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6z" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="12" cy="12" r="2.6" fill="currentColor"/></svg>' +
          '</button>' +
        '</label>' +
        '<div class="mcm-login-row">' +
          '<label class="mcm-check"><input type="checkbox" id="mcmRemember" checked><span>记住我</span></label>' +
          '<button type="button" class="mcm-text-btn" id="mcmForgot">忘记密码？</button>' +
        '</div>' +
        '<div class="mcm-login-err" id="mcmLoginErr" role="alert" hidden></div>' +
        '<button class="mcm-login-submit" id="mcmLoginGo">登 录</button>' +
        '<button class="mcm-login-switch" id="mcmGoRegister">还没有账号？<b>立即注册</b></button>' +
        '<button class="mcm-login-cancel" id="mcmLoginCancel">暂不登录，先逛逛</button>' +
      '</div>';
    mountOverlay(m, m.id);
    var elUser = qs('#mcmLoginUser'), elPass = qs('#mcmLoginPass');
    var err = qs('#mcmLoginErr'), go = qs('#mcmLoginGo');
    var showErr = function (t) { err.textContent = t; err.hidden = !t; };
    var close = function () { m.remove(); };
    qs('#mcmLoginClose').addEventListener('click', close);
    qs('#mcmLoginCancel').addEventListener('click', close);
    m.addEventListener('click', function (e) { if (e.target === m) close(); });
    qs('#mcmPwdEye').addEventListener('click', function () {
      elPass.type = elPass.type === 'password' ? 'text' : 'password';
      this.setAttribute('aria-label', elPass.type === 'password' ? '显示密码' : '隐藏密码');
    });
    qs('#mcmForgot').addEventListener('click', function () {
      toast('请到网站「找回密码」页面重置');
    });
    qs('#mcmGoRegister').addEventListener('click', function () {
      close();
      openRegisterModal();
    });
    var submit = function () {
      if (go.disabled) return;
      var log = elUser.value.trim(), pwd = elPass.value;
      if (!log) { showErr('请输入用户名或邮箱'); if (elUser) elUser.focus(); return; }
      if (!pwd) { showErr('请输入密码'); if (elPass) elPass.focus(); return; }
      showErr('');
      go.disabled = true; go.textContent = '登录中…';
      /* 【API】mobile_community_app_login：wp_signon 后 Set-Cookie，成功后局部刷新资料而非整页 reload */
      api(ACTIONS.appLogin, { log: log, pwd: pwd, remember: qs('#mcmRemember').checked ? 1 : 0 }).then(function (res) {
        if (res && res.code === 200 && res.data && res.data.logged) {
          userData = res.data;
          toast('登录成功');
          close();
          try { localStorage.removeItem('mcm_login_fail'); } catch (e) { }
          refreshAfterLogin();
        } else {
          showErr((res && res.msg) || '账号或密码不正确');
          go.disabled = false; go.textContent = '登 录';
        }
      }).catch(function () {
        showErr('网络异常，请检查网络后重试');
        go.disabled = false; go.textContent = '登 录';
      });
    };
    go.addEventListener('click', submit);
    elPass.addEventListener('keydown', function (e) { if (e.key === 'Enter') submit(); });
    elUser.addEventListener('keydown', function (e) { if (e.key === 'Enter') elPass.focus(); });
    if (opts.log) setTimeout(function () { if (elPass) elPass.focus(); }, 120);
    else setTimeout(function () { if (elUser) elUser.focus(); }, 120);
  }

  /* 登录成功后：刷新当前页数据（不再整页 reload，避免丢状态与重复请求） */
  function refreshAfterLogin() {
    /* 关键：登录后 nonce 必须重建（WP nonce 绑定用户 ID，旧 nonce 已失效），
       否则后续点赞/评论/发帖都会被服务端判为未登录，表现就是"登录后还让我登录"。 */
    refreshNonce();
    try {
      initProfile();
      if (currentPage === 'home' && homeCtrl) homeCtrl.reload();
      if (currentPage === 'message') initMessage();
      if (currentPage === 'circles') initCircles();
      renderHomeTabs();
    } catch (e) { }
  }

  /* ============================================================
   * 列表页通用控制器（瀑布流 + 分页 + 下拉刷新）
   * 修：#mcmContent 的 scroll/touch 监听收敛为【单例】，由下面的
   *     listScrollHub 统一分发；每个控制器只注册/注销自己的回调，
   *     页面反复进出不会再让请求翻倍（旧控制器继续往脱离 DOM 的容器写数据）。
   * ============================================================ */
  var listScrollHub = (function () {
    var content = qs('#mcmContent');
    var cbs = [];            /* 当前活跃控制器的回调集合 */
    var hub = { content: content };
    function register(fn) {
      cbs.push(fn);
      return function () { var i = cbs.indexOf(fn); if (i > -1) cbs.splice(i, 1); };
    }
    function each(method, arg) {
      for (var i = 0; i < cbs.length; i++) {
        try { cbs[i][method] && cbs[i][method](arg); } catch (e) { }
      }
    }
    if (content) {
      content.addEventListener('scroll', function () { each('onScroll'); }, { passive: true });
      /* 下拉刷新：单例手势状态机 */
      var pr = qs('#mcmPullRefresh');
      var startY = 0, pulling = false;
      content.addEventListener('touchstart', function (e) {
        if (content.scrollTop > 0 || !e.touches || !e.touches[0]) { pulling = false; return; }
        startY = e.touches[0].clientY; pulling = true;
      }, { passive: true });
      content.addEventListener('touchmove', function (e) {
        if (!pulling || !e.touches || !e.touches[0]) return;
        var dy = e.touches[0].clientY - startY;
        /* 只允许「向下拉」；向上滑属于正常滚动，不触发刷新 */
        if (dy > 60) { pulling = false; each('onPull'); }
      }, { passive: true });
      /*
        [刷新停不下来的根因之一]
        原来只在 touchend 里等 600ms 收圈，而且定时器不可取消：
        · 手指按着不动就一直没有 touchend → 转圈无限
        · 手势被系统打断（来电、多指、切后台）只发 touchcancel → 收不到 touchend
        · 连续下拉会叠加多个 600ms 定时器，先到的把转圈关掉、后到的又关一次
        现在：touchend / touchcancel 都收圈，定时器存句柄并可取消，
        收圈本身也由各 controller 的加载结束驱动（见 notifyPullEnd）。
      */
      var endTimer = null;
      var onGestureEnd = function () {
        pulling = false;
        if (endTimer) { clearTimeout(endTimer); endTimer = null; }
        endTimer = setTimeout(function () {
          endTimer = null;
          each('onPullEnd');
        }, 600);
      };
      content.addEventListener('touchend', onGestureEnd, { passive: true });
      content.addEventListener('touchcancel', onGestureEnd, { passive: true });
    }
    hub.register = register;
    return hub;
  })();

  function ListController(pageEl, opts) {
    var state = { page: 1, hasMore: true, loading: false, items: [] };
    var destroyed = false;
    /* 只移除调用方预置的「加载态」占位（否则列表渲染完后它会永久挂在顶部，看起来像两个加载）。
       绝不能清理其它节点——「我的」页的资料卡/统计/按钮就写在同一个容器里，
       一刀切会把它整块删掉，页面只剩瀑布流。 */
    if (pageEl) {
      Array.prototype.slice.call(pageEl.children).forEach(function (n) {
        if (n.classList && n.classList.contains('mcm-load-state')) pageEl.removeChild(n);
      });
    }
    var listHost = document.createElement('div');
    listHost.className = 'mcm-list-host';
    pageEl.appendChild(listHost);
    var foot = document.createElement('div');
    foot.className = 'mcm-list-foot';
    pageEl.appendChild(foot);

    /* 底部状态：error 态同样不显示错误文字与按钮，只显示「加载中」。
       上层会持续重试，用户感知到的永远是加载动画。 */
    function renderFoot(kind, text) {
      if (kind === 'error') { foot.innerHTML = stateHtml('loading'); return; }
      foot.innerHTML = stateHtml(kind, text);
    }

    var retryCount = 0;
    /* 持续重试：间隔递增到 8 秒封顶，永不放弃，永不显示错误 */
    /* 重试必须有上限。
       无限重试 + 下拉转圈绑定在重试上 = 接口一直非 200 时永远转圈（用户说的「一直刷新」）。
       超过上限就停下来，把决定权交回用户（下拉可再试）。 */
    var MAX_RETRY = 6;
    function scheduleRetry() {
      if (destroyed) return;
      retryCount++;
      state.loading = false;
      notifyPullEnd();                 /* 立刻结束转圈，不要挂在重试链上 */
      if (retryCount > MAX_RETRY) {
        renderFoot('none');
        if (!listHost.children.length) {
          foot.innerHTML = stateHtml('empty', opts.emptyText || '暂无内容');
        }
        return;
      }
      renderFoot('loading');
      var delay = Math.min(8000, 500 * retryCount);
      setTimeout(function () { if (!destroyed) load(true); }, delay);
    }
    function load(reset) {
      if (destroyed || state.loading) return;
      state.loading = true;
      if (reset) {
        state.page = 1; state.hasMore = true; foot.innerHTML = '';
        /* SWR 第一步：任何缓存（含过期的）先画出来，绝不让用户对着空白等网络。
           注意用的变量/函数必须和下面这段一致（listHost / opts.render / bindLazy），
           否则会抛 ReferenceError 把整个列表初始化打断。 */
        if (opts.cacheKey) {
          try {
            var ck0 = (typeof opts.cacheKey === 'function') ? opts.cacheKey() : opts.cacheKey;
            var stale = ck0 ? cacheGetStale(ck0) : null;
            if (stale && stale.data && stale.data.length && !listHost.children.length) {
              state.items = stale.data;
              listHost.innerHTML = opts.render(stale.data);
              bindLazy(listHost);
            }
          } catch (e) { }
        }
        /* SWR：命中新鲜缓存也先画（秒开），随后请求真实数据覆盖 */
        if (opts.cacheKey) {
          try {
            var c = cacheGet(typeof opts.cacheKey === 'function' ? opts.cacheKey() : opts.cacheKey);
            if (c && (!Array.isArray(c) || c.length)) {
              state.items = c;
              listHost.innerHTML = opts.render(c);
              bindLazy(listHost);
            }
          } catch (e) { }
        }
      }
      renderFoot('loading');
      var __req;
      try { __req = opts.request(state.page); }
      catch (e) { __req = Promise.reject(e); }
      __req.then(function (res) {
        if (destroyed) return;
        if (!res || res.code !== 200) {
          /* 兜底：请求失败且列表为空时，直接把缓存画出来（弱网/断网也不空白） */
          if (reset && !listHost.children.length && opts.cacheKey) {
            try {
              var ck = (typeof opts.cacheKey === 'function') ? opts.cacheKey() : opts.cacheKey;
              var cc = cacheGet(ck, 7 * 24 * 3600 * 1000);
              if (cc && cc.length) {
                state.items = cc;
                listHost.innerHTML = opts.render(cc);
                bindLazy(listHost);
                renderFoot('loading');
                scheduleRetry();   /* 已有内容可看，同时后台继续重试刷新 */
                return;
              }
            } catch (e) { }
          }
          /* 业务失败：有缓存先画缓存；没有则继续重试（永不落地错误态） */
          if (reset && !listHost.children.length) {
            scheduleRetry();
            return;
          }
          renderFoot('loading');
          return;
        }
        var items = Array.isArray(res.data) ? res.data : (res.data && res.data.chats) || [];
        state.items = reset ? items : state.items.concat(items);
        state.hasMore = !!res.has_more;
        listHost.innerHTML = state.items.length ? opts.render(state.items) : '';
        /* 不变量：只要列表里已经有内容，就绝不允许出现「空态」。
           （并发重试时，旧请求可能把底部写成空态，而列表里其实有卡片） */
        var hasContent = state.items.length > 0 || listHost.children.length > 0;
        if (!hasContent) foot.innerHTML = opts.emptyHtml ? opts.emptyHtml() : stateHtml('empty', opts.emptyText);
        else if (state.hasMore) renderFoot('none');
        else renderFoot('end');
        bindLazy(listHost);
        retryCount = 0;
        /* 真实数据已渲染 → 移除首屏骨架屏（在此之前保留，避免中间空白） */
        var sk = pageEl.querySelector('.mcm-skeleton');
        if (sk && sk.parentNode) sk.parentNode.removeChild(sk);
        state.page++;
        if (reset && opts.cacheKey && state.items.length) {
          cacheSet(typeof opts.cacheKey === 'function' ? opts.cacheKey() : opts.cacheKey, state.items);
        }
        if (opts.onLoaded) opts.onLoaded(res);
      }).catch(function () {
        if (destroyed) return;
        /* 失败不报错、也永不放弃：持续重试（间隔递增，上限 8 秒）。
           用户看到的永远是骨架屏/加载动画；产品里不存在「网络异常」这个状态。
           一旦网络恢复或拿到缓存，立刻出内容。 */
        if (reset && !listHost.children.length) {
          scheduleRetry();
          return;
        }
        /* 请求抛错/超时：先用缓存兜底，实在没有才显示错误 */
        if (reset && !listHost.children.length && opts.cacheKey) {
          try {
            var ck2 = (typeof opts.cacheKey === 'function') ? opts.cacheKey() : opts.cacheKey;
            var cc2 = cacheGet(ck2, 7 * 24 * 3600 * 1000);
            if (cc2 && cc2.length) {
              state.items = cc2;
              listHost.innerHTML = opts.render(cc2);
              bindLazy(listHost);
              renderFoot('loading');
              scheduleRetry();
              return;
            }
          } catch (e) { }
        }
        /* 兜底：没有任何错误态可渲染，继续重试 */
        scheduleRetry();
      }).then(function () {
        state.loading = false;
        notifyPullEnd();
      });
    }

    var content = qs('#mcmContent');
    function onScroll() {
      if (destroyed || pageEl.hidden) return;
      if (content.scrollTop + content.clientHeight >= content.scrollHeight - 80) load(false);
    }
    function onPull() {
      if (destroyed || pageEl.hidden) return;
      if (state.loading) return;
      retryCount = 0;                 /* 用户主动下拉 = 重置重试计数 */
      var pr = qs('#mcmPullRefresh');
      if (pr) { pr.classList.add('mcm-refreshing'); var t = qs('.mcm-pull-text', pr); if (t) t.textContent = '刷新中…'; }
      load(true);
      /* 兜底：无论请求是否回来，最多 8 秒一定收圈，绝不永久转 */
      if (pullWatchdog) clearTimeout(pullWatchdog);
      pullWatchdog = setTimeout(function () { pullWatchdog = null; notifyPullEnd(); }, 8000);
    }
    /* 只有「当前可见页」的 controller 才有权收圈 */
    var pullWatchdog = null;
    function notifyPullEnd() {
      if (destroyed || pageEl.hidden) return;
      if (pullWatchdog) { clearTimeout(pullWatchdog); pullWatchdog = null; }
      var pr = qs('#mcmPullRefresh');
      if (pr) { pr.classList.remove('mcm-refreshing'); var t = qs('.mcm-pull-text', pr); if (t) t.textContent = '下拉刷新'; }
    }
    function onPullEnd() { notifyPullEnd(); }
    /* 注册到单例 hub；destroy 时自动注销 */
    var unregister = listScrollHub.register({
      onScroll: onScroll,
      onPull: onPull,
      onPullEnd: onPullEnd
    });

    function onPageClick(e) {
      if (destroyed) return;
      var like = e.target.closest('.mcm-card-like');
      if (like) {
        if (!isLogged()) { openLoginModal(); return; }
        like.classList.toggle('liked');
        toast(like.classList.contains('liked') ? '已点赞' : '已取消点赞');
        /* 【API】like_post：失败回滚 */
        apiWrite(ACTIONS.like, { id: like.getAttribute('data-pid') }).then(function (res) {
          if (res.code !== 200) {
            like.classList.toggle('liked');
            toast(res.msg || '点赞失败');
          } else {
            like.querySelector('i').textContent = res.data.likes;
          }
        }).catch(function () { like.classList.toggle('liked'); toast('网络异常'); });
        return;
      }
      /* 所有可点卡片类型都要认：文章/作品/商品/论坛帖/消息条目
         （先后漏过 .mcm-shop-card、.mcm-thread、.mcm-msglist-item，
           表现都是「点了没反应」—— 消息列表点不开详情就是最后一个） */
      var card = e.target.closest('.mcm-card, .mcm-work-card, .mcm-shop-card, .mcm-thread, .mcm-msglist-item');
      if (card) {
        /* 消息条目用的是 data-msg-id，其它卡片用 data-post-id */
        var pid = card.getAttribute('data-post-id') || card.getAttribute('data-msg-id');
        var item = null;
        for (var i = 0; i < state.items.length; i++) {
          if (String(state.items[i].id) === String(pid)) { item = state.items[i]; break; }
        }
        if (opts.onOpen && item) { opts.onOpen(item); return; }
        if (pid) { openReader(pid); return; } /* App 内阅读器渲染 */
        var url = card.getAttribute('data-url');
        if (url) window.location.href = withClean(url);
        else toast('帖子地址待后端返回');
      }
    }
    pageEl.addEventListener('click', onPageClick);

    load(true);
    return {
      reload: function () { load(true); },
      /* 销毁：注销 hub 回调 + 移除页面点击监听 + 清空容器，避免旧控制器继续写数据 */
      destroy: function () {
        if (destroyed) return;
        destroyed = true;
        unregister && unregister();
        pageEl.removeEventListener('click', onPageClick);
        state.items = [];
        if (listHost.parentNode) listHost.parentNode.removeChild(listHost);
        if (foot.parentNode) foot.parentNode.removeChild(foot);
      }
    };
  }

  /* 统一的控制器登记处：同一页面重建前先销毁上一个 */
  var ctrlRegistry = {};
  function mountCtrl(key, factory) {
    if (ctrlRegistry[key] && ctrlRegistry[key].destroy) {
      try { ctrlRegistry[key].destroy(); } catch (e) { }
    }
    ctrlRegistry[key] = factory();
    return ctrlRegistry[key];
  }
  function destroyCtrl(key) {
    if (ctrlRegistry[key] && ctrlRegistry[key].destroy) {
      try { ctrlRegistry[key].destroy(); } catch (e) { }
    }
    delete ctrlRegistry[key];
  }

  /* ================= 页面：首页 ================= */
  var homeTabs = qs('#mcmHomeTabs');
  var homeCtrl = null;
  /* 顶栏标签 → 插件能力映射：推荐=文章 发现=全站 精选=付费 影视=论坛；关注=登录后按作者过滤 */
  /* 首页顶部 Tab：不再写死，改为「关注(登录可见) + 网站真实分类」 */
  var homeTabsData = [{ key: 'recommend', label: '推荐', type: 'post', tax: '' }];

  /* ---------------- DIY 频道：底部 Tab 与页面由后台配置驱动 ---------------- */
  var channelsData = null;
  var currentChannelType = 'feed';   // 当前所在频道的类型（feed/forum/shop/cat/msg/me）
  /* 频道 → 内部页面。已有页面（首页/论坛/商城/消息/我的）直接复用，
     其余（如自定义分类频道）走动态页 ch_<key>，避免重复创建容器。 */
  var SYSTEM_CH = {
    msg: 'message', me: 'profile',
    home: 'home', forum: 'forum', shop: 'shop'
  };
  function isChannelPage(name) {
    if (!name) return false;
    var list = (channelsData && channelsData.length) ? channelsData : null;
    if (!list) return tabPages.indexOf(name) > -1;
    for (var i = 0; i < list.length; i++) {
      if (channelPage(list[i]) === name) return true;
    }
    return false;
  }
  function channelPage(c) {
    if (c.key && SYSTEM_CH[c.key]) return SYSTEM_CH[c.key];
    if (SYSTEM_CH[c.type] && c.type !== 'feed') return SYSTEM_CH[c.type];
    return 'ch_' + c.key;
  }

  function renderTabbar() {
    var bar = qs('#mcmTabbar');
    if (!bar) return;
    try { syncHeaderMeBtn(); } catch (e0) { }
    try { _renderTabbarInner(bar); } catch (e) {
      /* 渲染失败时保留模板里已有的 Tab，避免整条底栏消失导致页面看起来空白 */
      if (window.console && console.warn) console.warn('[mcm] tabbar render failed: ' + (e && e.message ? e.message : e));
    }
  }
  /**
   * 顶栏的「个人中心」入口只在必要时出现。
   *
   * 【问题】底栏已经有「我的」频道时，顶栏再放一个小人图标是重复的。
   * 当初加它是为了兜底（用户可能把底栏「我的」删掉）。
   * 现在改成动态判断：
   *   底栏有 me 频道   → 隐藏顶栏小人
   *   底栏没有 me 频道 → 显示（否则用户进不去个人中心）
   */
  function syncHeaderMeBtn() {
    var hasMe = false;
    var list = (channelsData && channelsData.length) ? channelsData : [];
    for (var i = 0; i < list.length; i++) {
      if (list[i] && list[i].type === 'me') { hasMe = true; break; }
    }
    qsa('.mcm-me-btn').forEach(function (b) {
      b.style.display = hasMe ? 'none' : '';
    });
  }

  function _renderTabbarInner(bar) {
    /* 兜底必须与服务端 channels_payload() 的默认四项完全一致。
       【旧实现】这里硬编码 5 个（含「消息」），服务端默认只有 4 个，
       两边不一致会让「接口没返回时」底栏凭空多出一个频道。 */
    var list = (channelsData && channelsData.length) ? channelsData : [
      { key: 'home',  name: '首页', icon: 'home',  type: 'feed' },
      { key: 'forum', name: '论坛', icon: 'chat',  type: 'forum' },
      { key: 'shop',  name: '商城', icon: 'shop',  type: 'shop' },
      { key: 'me',    name: '我的', icon: 'user',  type: 'me' }
    ];
    /* 左右两组 + 中间发布按钮绝对居中：无论频道数是奇是偶，+ 永远在正中间，
       视觉上两侧对称（不再出现「左 2 右 3」这种错位）。 */
    var half = Math.floor(list.length / 2);
    var left  = list.slice(0, half);
    var right = list.slice(half);          // 奇数时右侧多一个，但 + 仍居中
    var item = function (c) {
      return '<button class="mcm-tab-item" data-page="' + esc(channelPage(c)) + '">' +
        '<span class="mcm-tab-svg">' + MCM_ICON.resolve(c.icon || 'grid', 22) + '</span>' +
        '<span class="mcm-tab-label">' + esc(c.name) + '</span></button>';
    };
    var addBtn = '<button class="mcm-tab-add" id="mcmAddBtn" aria-label="发布">' +
      '<svg viewBox="0 0 24 24" class="mcm-tab-svg"><line x1="12" y1="6" x2="12" y2="18" stroke="#fff" stroke-width="2.4" stroke-linecap="round"/><line x1="6" y1="12" x2="18" y2="12" stroke="#fff" stroke-width="2.4" stroke-linecap="round"/></svg></button>';
    var html = '<div class="mcm-tabbar-side mcm-tabbar-left">' + left.map(item).join('') + '</div>' +
               addBtn +
               '<div class="mcm-tabbar-side mcm-tabbar-right">' + right.map(item).join('') + '</div>';
    bar.innerHTML = html;
    /* 底部 Tab 数量影响宽度：3~6 个都均分 */
    bar.style.setProperty('--mcm-tab-count', list.length + 1);
    /* 重新绑定发布按钮 */
    /* 发布按钮统一在下面的全局处理器里绑定（这里再绑一次会导致 openPublish 被调两次），
       类型由 publishTypeForPage() 按当前页面决定。 */
  }
  function renderHomeTabs() {
    var host = qs('#mcmHomeTabs');
    if (!host) return;
    /* 后台「首页显示分类 Tab」关闭时只留「推荐」一个 */
    if (window.MCM_HOME_TABS_ON === false) {
      host.innerHTML = '<span class="mcm-tabnav-item active" data-tab="recommend">推荐</span>';
      return;
    }
    var list = [];
    if (userData && userData.logged) list.push({ key: 'follow', label: '关注', type: 'post', tax: 'follow' });
    list = list.concat(homeTabsData);
    var cur = (qs('.mcm-tabnav-item.active', host) || {}).getAttribute
      ? qs('.mcm-tabnav-item.active', host).getAttribute('data-tab') : 'recommend';
    host.innerHTML = list.map(function (t) {
      return '<span class="mcm-tabnav-item' + (t.key === cur ? ' active' : '') + '" data-tab="' + esc(t.key) + '">' + esc(t.label) + '</span>';
    }).join('');
  }
  function loadHomeTabs() {
    /* 【API】get_cats：网站真实分类（不再用写死的 影视/精选/发现） */
    return api(ACTIONS.cats, {}).then(function (res) {
      var cats = (res.code === 200 && res.data) ? res.data : [];
      homeTabsData = [{ key: 'recommend', label: '推荐', type: 'post', tax: '' }].concat(
        cats.slice(0, 8).map(function (c) {
          return { key: 'cat_' + c.id, label: c.name, type: 'post', tax: String(c.id) };
        })
      );
      renderHomeTabs();
      return homeTabsData;
    }).catch(function () { renderHomeTabs(); return homeTabsData; });
  }
  function initHome() {
    /* 并行：立刻用默认「推荐」拉列表，同时后台取分类配置。
       原先是串行（先等 get_cats 再请求 get_list），首屏要 3~5 秒，
       慢网直接超时显示空白，必须下拉刷新才出来。 */
    homeCtrl = mountCtrl('home', function () { return ListController(qs('#mcmPageHome'), {
      emptyText: '暂无帖子',
      emptyHtml: function () {
        var tab = qs('.mcm-tabnav-item.active', homeTabs).getAttribute('data-tab');
        if (tab === 'follow' && !isLogged()) {
          return '<div class="mcm-empty"><div class="mcm-empty-icon">' + MCM_ICON.eye(40) + '</div>登录后查看关注作者的动态' +
            '<button class="mcm-login-btn" id="mcmTabFollowLogin" style="margin-top:12px">立即登录</button></div>';
        }
        return stateHtml('empty', '暂无帖子');
      },
      request: function (page) {
        /* 防御：配置未加载（离线/弱网）时 tab 元素可能不存在，
           不能直接 getAttribute（会同步抛错，导致缓存兜底与错误态都走不到）。 */
        var tabEl = qs('.mcm-tabnav-item.active', homeTabs);
        var tab = tabEl ? tabEl.getAttribute('data-tab') : 'recommend';
        var cfg = null;
        homeTabsData.forEach(function (t) { if (t.key === tab) cfg = t; });
        if (!cfg) cfg = { type: 'post', tax: '' };
        if (tab === 'follow' && !isLogged()) {
          return Promise.resolve({ code: 200, msg: 'success', data: [], has_more: false, total: 0 });
        }
        /* 【API】get_list：type 区分内容源；tax=follow 由插件按关注作者过滤 */
        return api(ACTIONS.list, { page: page, per_page: 10, type: cfg.type, tax: cfg.tax });
      },
      render: function (items) { return waterfallHtml(items); },
      cacheKey: function () {
        /* 防御：配置未加载（离线/弱网）时 tab 元素可能不存在，
           此时退回默认 key，仍能命中缓存，不至于整页空白。 */
        try {
          var act = qs('.mcm-tabnav-item.active', homeTabs);
          return 'home:' + (act ? act.getAttribute('data-tab') : 'recommend');
        } catch (e) { return 'home:recommend'; }
      },
      onOpen: function (item) { openReader(item.id); }
    }); });
    /* 分类配置并行加载：回来后只更新 Tab，不打断已发出的列表请求 */
    loadHomeTabs().then(function () {
      try { renderHomeTabs(); } catch (e) { }
    });
    homeTabs.addEventListener('click', function (e) {
      var t = e.target.closest('.mcm-tabnav-item');
      if (!t || t.classList.contains('active')) return;
      qsa('.mcm-tabnav-item', homeTabs).forEach(function (x) { x.classList.remove('active'); });
      t.classList.add('active');
      homeCtrl.reload();
    });
  }

  /* ================= 页面：圈子 ================= */
  var circleTabs = qs('#mcmCircleTabs');
  var circleData = null;
  var circlesHomeHTML = null;
  function renderCirclesFeed(listType) {
    var el = qs('#mcmPageCircles');
    qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
    qsa('.mcm-banner, .mcm-section-title, .mcm-circle-grid', el).forEach(function (n) { n.remove(); });
    el.__circlesCtrl = mountCtrl('circles', function () { return ListController(el, {
      emptyText: listType === 'shop' ? '商城暂无商品' : '暂无内容',
      request: function (page) {
        /* 【API】get_list：动态=文章流 商城=商品流（原生切换，无网页） */
        return api(ACTIONS.list, { page: page, per_page: 10, type: listType, tax: '' });
      },
      render: function (items) { return waterfallHtml(items); },
      onOpen: function (item) { openReader(item.id); }
    }); });
  }
  function renderCirclesHome() {
    var el = qs('#mcmPageCircles');
    qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
    el.innerHTML = circlesHomeHTML || '';
    bindLazy(el);
  }
  function initCircles() {
    var el = qs('#mcmPageCircles');
    el.innerHTML = stateHtml('loading');
    api(ACTIONS.circles, {}).catch(function () { return { code: 0, msg: '网络异常，请重试' }; }).then(function (res) {
      if (res.code !== 200) { el.innerHTML = stateHtml('error', res.msg); return; }
      circleData = res.data || {};
      /* 后台配置实际落地（此前下发但前端从未读取，导致「改了后台没反应」） */
      try {
        if (circleData.gap) document.documentElement.style.setProperty('--mcm-gap', circleData.gap + 'px');
        if (circleData.lazy === false) {
          /* 关闭懒加载：直接把 data-src 全部还原为 src */
          document.querySelectorAll('img.mcm-lazy[data-src]').forEach(function (im) {
            if (!im.src || im.src.indexOf('data:') === 0) im.src = im.getAttribute('data-src');
          });
        }
        window.MCM_PULL_REFRESH = circleData.pullRefresh !== false;
        window.MCM_HOME_TABS_ON = circleData.homeTabsOn !== false;
        /* 配置可能晚于首页初始化到达：重新渲染一次分类 Tab，否则开关不生效 */
        try { if (typeof renderHomeTabs === 'function') renderHomeTabs(); } catch (e4) { }
        /* 同理：「我的」页功能入口的 DIY 配置（profileEntries / profileEntryOrder /
           profileEntryLabels）也在这份响应里，到货后原地重画一次功能行。
           复用这一次 get_circles 的结果，不额外发请求。 */
        try { renderProfileTools(); } catch (e5) { }
      } catch (e3) { }

      /* DIY 频道：后台配置优先，收到后立即重建底部导航 */
      if (circleData.channels && circleData.channels.length) {
        channelsData = circleData.channels;
        try { cacheSet('channels', circleData.channels); } catch (e2) { }
        try { renderTabbar(); } catch (e) { }
      }
      /* 轮播：只渲染真正有图的项。没图就不显示轮播区，
         绝不渲染空的渐变色块（那看起来就是「图片加载不出来」）。 */
      var banner = (circleData.banner || []).filter(function (b) { return b && b.img; });
      var circles = (circleData.circles || circleData.boards || []);
      var bannerHtml = '';
      if (banner.length) {
        bannerHtml =
          '<div class="mcm-banner"><div class="mcm-banner-track">' +
            banner.map(function (b) {
              return '<div class="mcm-banner-item" data-url="' + esc(b.url || '') + '">' +
                '<img class="mcm-banner-img" src="' + esc(b.img) + '" alt="">' +
                (b.text ? '<div class="mcm-banner-strip"><span class="mcm-banner-text">' + esc(b.text) + '</span></div>' : '') +
              '</div>';
            }).join('') +
          '</div>' +
          (banner.length > 1 ? '<div class="mcm-banner-dots">' + banner.map(function (_, i) {
            return '<span class="mcm-banner-dot' + (i === 0 ? ' active' : '') + '"></span>';
          }).join('') + '</div>' : '') +
          '</div>';
      }
      el.innerHTML = bannerHtml + circleGroupsHTML(circleData.circleGroups, circles);
      circlesHomeHTML = el.innerHTML;
      /* 多图轮播：自动播 + 手动滑 + 圆点可点 */
      if (banner.length > 1) {
        var track = qs('.mcm-banner-track', el), dots = qsa('.mcm-banner-dot', el), idx = 0;
        var go = function (i) {
          idx = (i + banner.length) % banner.length;
          track.style.transform = 'translateX(-' + idx * 100 + '%)';
          dots.forEach(function (dt, j) { dt.classList.toggle('active', j === idx); });
        };
        setInterval(function () { if (!el.hidden) go(idx + 1); }, 3000);
        var bx = 0;
        var wrap = qs('.mcm-banner', el);
        wrap.addEventListener('touchstart', function (e) { bx = e.touches[0].clientX; }, { passive: true });
        wrap.addEventListener('touchend', function (e) {
          var dx = e.changedTouches[0].clientX - bx;
          if (dx < -40) go(idx + 1); else if (dx > 40) go(idx - 1);
        }, { passive: true });
        dots.forEach(function (dt, i) { dt.addEventListener('click', function () { go(i); }); });
      }
      /* 图片加载失败：隐藏该张，避免露出裂图；若全部失败则整块移除 */
      qsa('.mcm-banner-img', el).forEach(function (im) {
        im.addEventListener('error', function () {
          var item = im.closest('.mcm-banner-item');
          if (item) item.classList.add('mcm-banner-broken');
          if (!qsa('.mcm-banner-img:not(.mcm-banner-broken)', el).length) {
            var w = qs('.mcm-banner', el);
            if (w && w.parentNode) w.parentNode.removeChild(w);
          }
        });
      });
    });
    if (!el.__circlesBound) {
      el.__circlesBound = true;
      el.addEventListener('click', function (e) {
        var c = e.target.closest('.mcm-circle-card');
        if (c) openBoard(c.getAttribute('data-circle-id'), c.getAttribute('data-url'), c.getAttribute('data-cat-id'), c.getAttribute('data-src'));
        /* 轮播点击跳转 */
        var bi = e.target.closest('.mcm-banner-item');
        if (bi) {
          var u = bi.getAttribute('data-url');
          if (u) window.location.href = withClean(u);
        }
      });
    }
    circleTabs.addEventListener('click', function (e) {
      var t = e.target.closest('.mcm-tabnav-item');
      if (!t || t.classList.contains('active')) return;
      qsa('.mcm-tabnav-item', circleTabs).forEach(function (x) { x.classList.remove('active'); });
      t.classList.add('active');
      var sub = t.getAttribute('data-tab');
      if (sub === 'shop') renderCirclesFeed('shop');
      else if (sub === 'moment') renderCirclesFeed('post');
      else renderCirclesHome();
    });
  }

  /* 圈子页分区渲染：主页板块（文章分类）/ 论坛版块 / 商城分类 三类互不混淆 */
  function circleGroupsHTML(groups, fallback) {
    var card = function (c) {
      return '<div class="mcm-circle-card" data-circle-id="' + esc(c.id) + '" data-cat-id="' + esc(c.tax || c.cat_id || 0) + '" data-src="' + esc(c.src || 'cat') + '" data-url="' + esc(c.url || '') + '">' +
        '<span class="mcm-circle-icon" style="background:' + esc(c.color || '#eef0f3') + '">' + MCM_ICON.resolve(c.icon, 26) + '</span>' +
        '<span style="min-width:0"><span class="mcm-circle-name">' + esc(c.name) + '</span>' +
        (c.desc ? '<span class="mcm-circle-desc">' + esc(c.desc) + '</span>' : '') + '</span>' +
      '</div>';
    };
    var sec = function (title, list) {
      if (!list || !list.length) return '';
      return '<div class="mcm-section-title">' + title + '</div>' +
        '<div class="mcm-circle-grid">' + list.map(card).join('') + '</div>';
    };
    if (!groups) {
      /* 后端未分组（旧版）：退化为单区 */
      return sec('全部板块', fallback || []);
    }
    var html = sec('主页板块', groups.post) + sec('论坛版块', groups.forum) + sec('商城分类', groups.shop);
    return html || sec('暂无板块', []);
  }

  /* ================= 通用频道页（DIY）：一个渲染器支持 feed / forum / shop / cat =================
     后台配什么类型，这里就渲染什么样式；名称、图标、顺序全由配置决定，不写死。
     页面容器按需动态创建，不预先写进 HTML 模板。 */
  var chCtrls = {};
  function ensureChPage(pageId) {
    var el = qs('#' + pageId);
    if (el) return el;
    el = document.createElement('div');
    el.className = 'mcm-page';
    el.id = pageId;
    el.hidden = true;
    qs('#mcmContent').appendChild(el);
    pageMap[pageId] = pageId;
    return el;
  }
  function renderChannel(ch) {
    var pageId = channelPage(ch);
    if (SYSTEM_CH[ch.type]) return;               // msg/me 走各自系统页
    var el = ensureChPage(pageId);
    if (chCtrls[pageId]) return;                  // 已建过

    var headerHost = qs('.mcm-header-page[data-header="' + pageId + '"]');
    if (!headerHost) {
      headerHost = document.createElement('div');
      headerHost.className = 'mcm-header-page';
      headerHost.setAttribute('data-header', pageId);
      headerHost.innerHTML = '<h1 class="mcm-header-title">' + esc(ch.name) + '</h1>' +
        (ch.type !== 'feed' && ch.type !== 'cat' ? '' : '') +
        '<button class="mcm-icon-btn" data-jump="search" aria-label="搜索">' +
        '<svg viewBox="0 0 24 24" class="mcm-svg"><circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2"/><line x1="16.5" y1="16.5" x2="21" y2="21" stroke="currentColor" stroke-width="2" stroke-linecap="round"/></svg></button>';
      qs('.mcm-app').insertBefore(headerHost, qs('#mcmTabbar'));
    }

    el.innerHTML = '<div class="mcm-list-host"></div><div class="mcm-list-foot"></div>';
    var reqType = ch.type === 'shop' ? 'shop' : (ch.type === 'forum' ? 'forum' : 'post');
    var tax = ch.tax || '';

    chCtrls[pageId] = mountCtrl(pageId, function () {
      return ListController(el, {
        emptyText: ch.name + '暂无内容',
        perPage: ch.type === 'forum' ? 15 : 10,
        request: function (page) {
          /* 【API】get_list：按频道类型请求对应数据 */
          return api(ACTIONS.list, { page: page, per_page: ch.type === 'forum' ? 15 : 10, type: reqType, tax: tax, sort: 'latest' });
        },
        render: function (rows) {
          if (!rows.length) return stateHtml('empty', ch.name + '暂无内容');
          if (ch.type === 'forum' || ch.type === 'cat') return forumListHtml(rows);
          if (ch.type === 'shop') return shopGridHtml(rows);
          return waterfallHtml(rows, cardHtml);
        },
        onOpen: function (item) { if (item && item.id) openReader(item.id); }
      });
    });
    /* 兜底点击（ListController 未提供 onOpen 时） */
    if (!el.__mcmChBound) {
      el.__mcmChBound = true;
      el.addEventListener('click', function (e) {
        var n = e.target.closest('[data-post-id]');
        if (n && ch.type !== 'feed') openReader(n.getAttribute('data-post-id'));
      });
    }
  }
  /* 列表式帖子（论坛/分类） */
  /* ============================================================
     论坛帖子卡（参考葫芦侠的信息密度，按「麦麦」品牌重做）
       标题两行 →「楼主说」摘要 → 一排配图（最多 3 张，第 3 张带「N图」角标）
       → 底部：头像 + 昵称 + 时间 ／ 浏览 + 回复
     opts.inBoard = true：已经在版块页里，不再重复显示版块徽章与话题
     ============================================================ */
  /* 数字缩写：12345 → 1.2万；3230000000 → 32.3亿（版块头热度/话题用） */
  function fmtCount(n) {
    n = Number(n);
    if (!isFinite(n) || n < 0) return '';
    if (n >= 1e8) return (Math.round(n / 1e7) / 10) + '亿';
    if (n >= 1e4) return (Math.round(n / 1e3) / 10) + '万';
    return String(Math.round(n));
  }
  /* 取第一个有效数字：后端字段名不统一时的兼容层 */
  function pickNum(o, keys) {
    if (!o) return null;
    for (var i = 0; i < keys.length; i++) {
      var v = o[keys[i]];
      if (v === null || v === undefined || v === '' || v === false) continue;
      var n = Number(v);
      if (isFinite(n)) return n;
    }
    return null;
  }
  /* 行的置顶/公告标记：兼容多种字段名；后端没给就返回 ''（整块公告区不渲染） */
  function rowPinKind(r) {
    if (!r) return '';
    var isNotice = r.is_notice || r.notice || r.is_announce || r.announce || r.bbs_notice;
    if (isNotice && String(isNotice) !== '0' && isNotice !== false) return 'notice';
    var isTop = r.is_top || r.top || r.sticky || r.is_sticky || r.pinned || r.bbs_top;
    if (isTop && String(isTop) !== '0' && isTop !== false) return 'top';
    return '';
  }
  /* 配图：优先后端图组，退化为封面；imgCount 只用来算「N图」角标 */
  function threadImgs(r) {
    var out = [];
    var raw = r.images || r.img_list || r.pics || r.gallery;
    if (raw && raw.length) {
      for (var i = 0; i < raw.length; i++) {
        var it = raw[i];
        var u = (typeof it === 'string') ? it : (it && (it.url || it.src || it.img)) || '';
        if (u) out.push(u);
      }
    }
    if (!out.length && (r.cover || r.thumb)) out.push(r.cover || r.thumb);
    return out;
  }
  var THREAD_SAY = '楼主说';   /* 摘要标签文案（改文案只改这里） */
  /* 九宫格：1 张单图 / 2-3 张一行 / 4 张 2×2 / 5-9 张 3×3；超过 9 张第 9 位显示「+N」 */
  /**
   * 帖子配图排列（按用户要求）：
   *   1-3 张  → 全部横向显示
   *   4-8 张  → 只显示前 3 张，第 3 张右下角标「N张」总数
   *   9 张及以上 → 3×3 九宫格，第 9 张标「+N」
   */
  function threadGridHtml(imgs, total) {
    var real = Math.min(imgs.length, total || imgs.length);
    if (!real) return '';
    var show, cls, badge = '';
    if (real <= 3) {
      show = real; cls = 'n' + real;
    } else if (real < 9) {
      show = 3;    cls = 'n3';          /* 4-8 张：只露 3 张，靠角标提示还有 */
      badge = real + '张';
    } else {
      show = 9;    cls = 'n9';
      if (real > 9) badge = '+' + (real - 9);
      else badge = real + '张';
    }
    var h = '<div class="mcm-thread-imgs ' + cls + '">';
    for (var i = 0; i < show; i++) {
      var isLast = (i === show - 1);
      h += '<span class="mcm-thread-img">' +
        '<img class="mcm-lazy" data-src="' + esc(imgs[i]) + '" alt="">' +
        (isLast && badge ? '<i class="mcm-thread-img-more">' + badge + '</i>' : '') +
        '</span>';
    }
    return h + '</div>';
  }

  /* 视频：列表页直接播放，不跳详情 */
  function threadVideoHtml(v, poster) {
    if (!v || !v.url) return '';
    var pos = v.poster || poster || '';
    return '<div class="mcm-thread-video" data-video-src="' + esc(v.url) + '">' +
      (pos ? '<img class="mcm-thread-video-poster mcm-lazy" data-src="' + esc(pos) + '" alt="">' : '') +
      '<button type="button" class="mcm-thread-video-play" aria-label="播放">' +
        MCM_ICON.resolve('play', 30) +
      '</button>' +
    '</div>';
  }

  function threadCardHtml(r, opts) {
    opts = opts || {};
    var imgs = threadImgs(r);
    var total = Math.max(imgs.length, parseInt(r.imgCount, 10) || 0);
    /* 有视频就不显示九宫格 —— 视频优先，避免列表过长 */
    var vid = r.video && r.video.url ? r.video : null;
    var pin = rowPinKind(r);
    var cmt = pickNum(r, ['comments', 'comment_count', 'reply_count', 'replies']);
    var h = '<div class="mcm-thread" data-post-id="' + esc(r.id) + '">';
    h += '<div class="mcm-thread-title">' +
      (pin ? '<span class="mcm-pin-tag ' + pin + '">' + (pin === 'notice' ? '公告' : '置顶') + '</span>' : '') +
      esc(r.title) + '</div>';
    if (r.desc) h += '<div class="mcm-thread-quote"><span class="mcm-thread-quote-tag">' + THREAD_SAY + '</span>' + esc(r.desc) + '</div>';
    if (vid) {
      h += threadVideoHtml(vid, imgs[0] || r.cover || '');
    } else if (imgs.length) {
      h += threadGridHtml(imgs, total);
    }
    h += '<div class="mcm-thread-foot">' +
      '<span class="mcm-thread-who">' +
        (r.avatar
          ? '<img class="mcm-thread-avatar mcm-lazy" data-src="' + esc(r.avatar) + '" data-name="' + esc(r.user || '') + '" alt="">'
          : '<span class="mcm-thread-avatar mcm-thread-avatar-ph"></span>') +
        '<span class="mcm-thread-name">' + esc(r.user || '') + '</span>' +
        (r.time ? '<span class="mcm-thread-time">' + esc(r.time) + '</span>' : '') +
      '</span>' +
      '<span class="mcm-thread-metas">' +
        (!opts.inBoard
          ? (r.plate_name
              ? '<span class="mcm-thread-plate">' + esc(r.plate_name) + '</span>'
              : '<span class="mcm-thread-plate mcm-thread-plate-none">未分类</span>')
          : '') +
        (!opts.inBoard && r.topic ? '<span class="mcm-thread-topic">#' + esc(r.topic) + '#</span>' : '') +
        '<span class="mcm-thread-stat">' + MCM_ICON.eye(14) + esc(r.views || 0) + '</span>' +
        '<span class="mcm-thread-stat">' + MCM_ICON.comment(14) + (cmt === null ? 0 : cmt) + '</span>' +
      '</span>' +
    '</div>';
    return h + '</div>';
  }
  function forumListHtml(rows, opts) {
    return '<div class="mcm-thread-list">' + rows.map(function (r) { return threadCardHtml(r, opts); }).join('') + '</div>';
  }
  /* 商品网格（0.5.2 稿结构：图（+角标）→ 标题 → 价格 → 销量 + 分类标签）
     角标与分类标签口径与原生 App ShopScreen 同源：
       · stock=0 → 「已售罄」中性深底角标；1≤stock≤5 → 「仅剩 N 件」品牌承载档底角标；
       · cat 取 card_item 已下发的 shop_cat 名称（接口不改，前端直接渲染）。 */
  function shopGridHtml(rows) {
    return '<div class="mcm-shop-grid">' + rows.map(function (r) {
      var unit = (r.priceUnit === 'points') ? '积分' : '￥';
      var price = (r.price !== null && r.price !== undefined && Number(r.price) > 0)
        ? (unit + r.price) : '免费';
      var sales = Number(r.sales || 0);
      var soldTxt = sales >= 10000 ? (Math.round(sales / 1000) / 10) + '万' : sales;
      var stock = Number(r.stock);
      var soldOut = (stock === 0);
      var lowStock = (stock > 0 && stock <= 5);
      var badge = soldOut ? '已售罄' : (lowStock ? '仅剩 ' + stock + ' 件' : '');
      var salesTxt = sales > 0 ? ('已售 ' + soldTxt) : '新品上架';
      if (soldOut) salesTxt += ' · 已售罄';
      var cat = String(r.cat || '').trim();
      return '<div class="mcm-shop-card" data-post-id="' + esc(r.id) + '">' +
        '<div class="mcm-shop-cover-wrap">' +
          '<img class="mcm-shop-cover mcm-lazy" data-src="' + esc(r.cover || '') + '" alt="">' +
          (badge ? '<span class="mcm-shop-stock-tip' + (soldOut ? ' off' : '') + '">' + badge + '</span>' : '') +
        '</div>' +
        '<div class="mcm-shop-body">' +
          '<div class="mcm-shop-title">' + esc(r.title) + '</div>' +
          '<div class="mcm-shop-foot">' +
            '<span class="mcm-shop-price">' + price + '</span>' +
          '</div>' +
          '<div class="mcm-shop-meta">' +
            '<span class="mcm-shop-meta-txt">' + salesTxt + '</span>' +
            (cat ? '<span class="mcm-shop-cat">' + esc(cat) + '</span>' : '') +
          '</div>' +
        '</div>' +
      '</div>';
    }).join('') + '</div>';
  }

  /* 商城模块开关（与原生 App 同一份配置、同一套 key：search / banner / nav / sort）
     判定口径与插件侧 mcp_sortable_enabled_fill + mcp_option_is_hard_off 一致：
       · 拿不到原始值（旧插件 / 旧缓存未下发 shopModulesRaw）→ 默认开启，绝不让网页版商城少东西；
       · 键缺失 = 后台从未表态 = 默认开启；
       · 值为 0 / '0' / false = 管理员显式关闭 = 不渲染；
       · 空串 = 老版本遗留的未表态空值 = 默认开启。
     shopModules（补齐后的启用列表）只作兜底：拿不到 raw 时按列表判断，列表里没有则不渲染。 */
  function mcmShopModuleEnabled(key) {
    var raw = circleData && circleData.shopModulesRaw;
    if (raw && typeof raw === 'object') {
      if (!Object.prototype.hasOwnProperty.call(raw, key)) return true;
      var v = raw[key];
      if (v === false || v === 0 || v === '0') return false;
      return true;
    }
    var mods = circleData && circleData.shopModules;
    if (Array.isArray(mods)) return mods.indexOf(key) !== -1;
    return true;
  }

  /* 商城排序项表（与原生 App 的 SHOP_SORTS 同表同序）：
     ''=综合 / date=最新 / views=最热 / sales_volume=销量 / favorite_count=收藏 / score=评分 */
  var SHOP_SORT_TABLE = [
    ['', '综合'], ['date', '最新'], ['views', '最热'],
    ['sales_volume', '销量'], ['favorite_count', '收藏'], ['score', '评分']
  ];
  /* 后台排序全关或字段缺失时的回落（与 App 的 DEFAULT_SHOP_SORTS 一致） */
  var SHOP_SORT_DEFAULT = ['', 'date', 'views', 'sales_volume', 'favorite_count', 'score'];

  /* 排序项来源：插件只下发后台开启的排序 key（顺序固定，见 trait-ajax-system.php 的 shopSorts）；
     字段缺失或为空 → 回落默认六项（与 App 端 AppConfig 解析 shopSorts 的口径一致）。 */
  function shopSortKeys() {
    var keys = circleData && circleData.shopSorts;
    if (Array.isArray(keys) && keys.length) {
      return keys.map(function (k) { return String(k); });
    }
    return SHOP_SORT_DEFAULT.slice();
  }

  /* 金刚区入口（后台可配）：插件下发 circleData.shopNav。
     【口径】与原生 App 端一致（cfg.shopNav.isNotEmpty() 才渲染）：
       · 字段不存在（旧插件没有这个键）→ 兜底内置五项；
       · 字段存在但是空数组（后台清空且插件未回填）→ 不渲染金刚区。 */
  function shopCatsItems() {
    var items = circleData && circleData.shopNav;
    if (Array.isArray(items)) return items;
    return [
      { icon: 'fire',  name: '热卖榜',   action: 'filter_hot' },
      { icon: 'star',  name: '新品',     action: 'filter_new' },
      { icon: 'shop',  name: '全部商品', action: 'filter_all' },
      { icon: 'inbox', name: '我的订单', action: 'go_orders' },
      { icon: 'heart', name: '我的收藏', action: 'go_fav' }
    ];
  }

  /* 金刚区覆盖的排序项：热卖→销量 / 新品→最新 / 全部→综合
     【口径】与原生 App 端 ShopScreen.kt 同一条判定式：
       只有「金刚区确实渲染」（nav 模块开启 且 插件下发的条目非空）时才去重；
       金刚区关掉（或压根没有条目）时保留这些排序项，
       否则「综合/最新/销量」在界面上完全没有入口。
     注意：这里用插件下发的原始条目 circleData.shopNav 判断，不看本地兜底五项 ——
     兜底只影响金刚区渲染，不影响去重，保证两边判定一致。 */
  function shopNavCoveredSorts() {
    if (!mcmShopModuleEnabled('nav')) return [];
    var raw = circleData && circleData.shopNav;
    if (!Array.isArray(raw) || !raw.length) return [];
    var out = [];
    raw.forEach(function (it) {
      var act = (it && it.action) || '';
      if (act === 'filter_hot') out.push('sales_volume');
      else if (act === 'filter_new') out.push('date');
      else if (act === 'filter_all' || act === '') out.push('');
    });
    return out;
  }

  /* 实际渲染的排序项：按后台 key 顺序取表，剔除未知 key 与被金刚区覆盖的项 */
  function shopSortOptions() {
    var covered = shopNavCoveredSorts();
    var out = [];
    shopSortKeys().forEach(function (k) {
      for (var i = 0; i < SHOP_SORT_TABLE.length; i++) {
        if (SHOP_SORT_TABLE[i][0] !== k) continue;
        if (covered.indexOf(k) === -1) out.push(SHOP_SORT_TABLE[i]);
        return;
      }
    });
    return out;
  }

  /* 金刚区选中态：与 App 端 navSelected() 同口径（按当前排序值判定，不按 action 名拼串） */
  function shopNavSelected(action) {
    var s = String(shopSort || '');
    if (action === 'filter_hot') return s === 'sales_volume';
    if (action === 'filter_new') return s === 'date';
    if (action === 'filter_all' || !action) return s === '';
    return false;
  }

  /* 商城金刚区（快捷入口）：每项带真实动作，后台可配置 */
  function shopCatsHtml() {
    if (!mcmShopModuleEnabled('nav')) return '';
    var items = shopCatsItems();
    if (!items.length) return '';
    return '<div class="mcm-shop-nav">' + items.map(function (it) {
      var on = shopNavSelected(it.action) ? ' on' : '';
      return '<button type="button" class="mcm-shop-nav-item' + on + '" aria-pressed="' + (on ? 'true' : 'false') + '" data-action="' + esc(it.action || 'filter_all') + '" data-url="' + esc(it.url || '') + '">' +
        '<span class="mcm-shop-nav-icon">' + MCM_ICON.resolve(it.icon || 'grid', 22) + '</span>' +
        '<span class="mcm-shop-nav-label">' + esc(it.name || '') + '</span>' +
      '</button>';
    }).join('') + '</div>';
  }

  /* 金刚区点击：筛选商品 / 跳转 */
  document.addEventListener('click', function (e) {
    var btn = e.target.closest('.mcm-shop-nav-item');
    if (!btn) return;
    var act = btn.getAttribute('data-action') || 'filter_all';
    var url = btn.getAttribute('data-url') || '';
    if (act === 'filter_hot') { shopSort = 'sales_volume'; refreshShop(); }
    else if (act === 'filter_new') { shopSort = 'date'; refreshShop(); }
    else if (act === 'filter_all') { shopSort = ''; refreshShop(); }
    else if (act === 'go_orders') {
      /* 我的订单：App 内列表，不跳网页 */
      if (!isLogged()) { openLoginModal(); return; }
      if (url) { window.location.href = withClean(url); return; }
      openOrders();
    }
    else if (act === 'go_fav') {
      if (!isLogged()) { openLoginModal(); return; }
      showPage('profile');
      setTimeout(function () {
        var tabs = qsa('#mcmPageProfile .mcm-profile-tab');
        for (var i = 0; i < tabs.length; i++) {
          if (tabs[i].textContent.indexOf('收藏') > -1) { tabs[i].click(); break; }
        }
      }, 400);
    }
    else if (act === 'link' && url) window.location.href = withClean(url);
  });

  /* App 内「我的订单」：读子比 zib_order 表 */
  function openOrders() {
    /* 游客守卫：get_orders 没有 nopriv 注册，未登录时 WP 直接返回 "0"，
       旧代码在 res.code 处抛错 → catch 里 retryUntil 无限重试，页面永远卡在骨架屏。 */
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageUserList');
    if (!el) { toast('订单页加载中'); return; }
    qs('#mcmUserListTitle') && (qs('#mcmUserListTitle').textContent = '我的订单');
    el.innerHTML = stateHtml('loading');
    showPage('userlist');
    api(ACTIONS.orders || 'mobile_community_get_orders', { page: 1 }).then(function (res) {
      /* 后端返回 {items:[...]}；兜底兼容裸数组，避免格式变动后订单页永远空 */
      var d = (res && res.data) || {};
      var rows = Array.isArray(d) ? d : (d.items || []);
      if (res.code !== 200) { el.innerHTML = stateHtml('error', res.msg || '加载失败'); return; }
      if (!rows.length) { el.innerHTML = stateHtml('empty', '还没有订单'); return; }
      el.innerHTML = '<div class="mcm-order-list">' + rows.map(function (o) {
        var st = o.status_text || o.status || '';
        return '<div class="mcm-order-item">' +
          '<div class="mcm-order-top">' +
            '<span class="mcm-order-no">订单 ' + esc(o.order_num || o.id || '') + '</span>' +
            '<span class="mcm-order-st">' + esc(st) + '</span>' +
          '</div>' +
          '<div class="mcm-order-mid">' +
            '<img class="mcm-order-img" src="' + esc(o.thumb || '') + '" alt="">' +
            '<div class="mcm-order-info">' +
              '<div class="mcm-order-name">' + esc(o.title || o.product_name || '') + '</div>' +
              '<div class="mcm-order-meta">' + esc(o.time || '') + ' · x' + esc(o.count || 1) + '</div>' +
            '</div>' +
            '<div class="mcm-order-price">' + esc(o.price || '') + '</div>' +
          '</div>' +
          '<div class="mcm-order-ops">' +
            '<button type="button" class="mcm-order-det" data-odet="' + esc(o.id) + '">查看详情</button>' +
            (o.can_comment ? '<button type="button" class="mcm-order-cmt" data-ocmt="' + esc(o.id) + '">评价</button>' : '') +
          '</div>' +
        '</div>';
      }).join('') + '</div>';
    }).catch(function () { el.innerHTML = skeletonHtml(); retryUntil(openOrders, 600); });
  }

  /* ==============================================================
     订单详情（商品 / 收货信息 / 支付 / 物流轨迹）
     ============================================================== */
  function openOrderDetail(orderId) {
    var el = qs('#mcmPageOrderDetail');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageOrderDetail';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.orderdetail = 'mcmPageOrderDetail';
    el.innerHTML = dynPageHead('订单详情') + skeletonHtml();
    showPage('orderdetail');

    api(ACTIONS.orderDetail, { id: orderId }).then(function (res) {
      if (!res || res.code !== 200 || !res.data) {
        el.innerHTML = dynPageHead('订单详情') + stateHtml('error', (res && res.msg) || '加载失败');
        return;
      }
      var d = res.data;
      var p = d.product || {};
      var c = d.consignee || {};
      var ex = d.express;

      /* 物流轨迹 */
      var expressHtml = '';
      if (ex && (ex.number || (ex.traces && ex.traces.length))) {
        expressHtml =
          '<div class="mcm-od-card">' +
            '<div class="mcm-od-h">物流信息</div>' +
            (ex.company || ex.number
              ? '<div class="mcm-od-ex">' + esc([ex.company, ex.number].filter(Boolean).join(' · ')) + '</div>'
              : '') +
            (ex.traces && ex.traces.length
              ? '<div class="mcm-od-traces">' + ex.traces.map(function (t, i) {
                  return '<div class="mcm-od-trace' + (i === 0 ? ' latest' : '') + '">' +
                    '<span class="mcm-od-dot"></span>' +
                    '<div class="mcm-od-tmain">' +
                      '<div class="mcm-od-ttext">' + esc(t.text) + '</div>' +
                      '<div class="mcm-od-ttime">' + esc(t.time) + '</div>' +
                    '</div>' +
                  '</div>';
                }).join('') + '</div>'
              : '<div class="mcm-od-nodata">暂无物流轨迹</div>') +
          '</div>';
      } else if (d.status === 'sended' || d.status === 'finished') {
        expressHtml = '<div class="mcm-od-card"><div class="mcm-od-h">物流信息</div>' +
          '<div class="mcm-od-nodata">该订单为虚拟发货或暂无物流单号</div></div>';
      }

      el.innerHTML = dynPageHead('订单详情') +
        '<div class="mcm-od-wrap">' +
          '<div class="mcm-od-status">' + esc(d.status_text || '') + '</div>' +

          '<div class="mcm-od-card">' +
            '<div class="mcm-od-prod">' +
              (p.thumb
                ? '<img class="mcm-od-img" src="' + esc(p.thumb) + '" alt="">'
                : '<span class="mcm-od-img mcm-img-fallback">' + MCM_ICON.image(20) + '</span>') +
              '<div class="mcm-od-pinfo">' +
                '<div class="mcm-od-ptitle">' + esc(p.title || '') + '</div>' +
                '<div class="mcm-od-pmeta">x' + esc(String(p.count || 1)) + '</div>' +
              '</div>' +
              '<div class="mcm-od-pprice">' + esc(d.price || '') + '</div>' +
            '</div>' +
          '</div>' +

          ((c.name || c.address)
            ? '<div class="mcm-od-card">' +
                '<div class="mcm-od-h">收货信息</div>' +
                '<div class="mcm-od-kv"><span>收货人</span><b>' + esc(c.name) + '</b></div>' +
                '<div class="mcm-od-kv"><span>电话</span><b>' + esc(c.phone) + '</b></div>' +
                '<div class="mcm-od-kv"><span>地址</span><b>' + esc(c.address) + '</b></div>' +
              '</div>'
            : '') +

          expressHtml +

          '<div class="mcm-od-card">' +
            '<div class="mcm-od-h">订单信息</div>' +
            '<div class="mcm-od-kv"><span>订单号</span><b>' + esc(d.order_num) + '</b></div>' +
            '<div class="mcm-od-kv"><span>下单时间</span><b>' + esc(d.time || '—') + '</b></div>' +
            (d.pay_time ? '<div class="mcm-od-kv"><span>支付时间</span><b>' + esc(d.pay_time) + '</b></div>' : '') +
            (d.pay_type ? '<div class="mcm-od-kv"><span>支付方式</span><b>' + esc(d.pay_type) + '</b></div>' : '') +
          '</div>' +

          '<div id="mcmOdAsSlot"></div>' +
          (d.can_comment
            ? '<button class="mcm-od-cmt" data-ocmt="' + esc(d.id) + '">评价这单</button>'
            : '') +
          '<button class="mcm-od-as" id="mcmOdAs" data-asid="' + esc(d.id) + '">申请售后</button>' +
        '</div>';

      /* 售后记录：有记录时展示进度，没有就留空 */
      api(ACTIONS.afterSaleRecords, { id: d.id }).then(function (r2) {
        var recs = (r2 && r2.data && r2.data.items) || [];
        var slot = qs('#mcmOdAsSlot', el);
        if (!slot || !recs.length) return;
        var badge = { 1: '待处理', 2: '处理中', 3: '处理完成', 4: '已取消', 5: '已驳回' };
        slot.innerHTML = '<div class="mcm-od-card">' +
          '<div class="mcm-od-h">售后记录</div>' +
          recs.map(function (r) {
            var cls = r.status === 3 ? 'done' : (r.status === 5 ? 'fail' : 'doing');
            return '<div class="mcm-as-rec ' + cls + '">' +
              '<div class="mcm-as-rec-top">' +
                '<span class="mcm-as-rec-type">' + esc(r.type_text) + '</span>' +
                '<span class="mcm-as-rec-st">' + esc(r.status_text || badge[r.status] || '') + '</span>' +
              '</div>' +
              (r.price > 0 ? '<div class="mcm-as-rec-kv"><span>金额</span><b>¥' + esc(String(r.price)) + '</b></div>' : '') +
              (r.reason ? '<div class="mcm-as-rec-kv"><span>原因</span><b>' + esc(r.reason) + '</b></div>' : '') +
              (r.remark ? '<div class="mcm-as-rec-kv"><span>说明</span><b>' + esc(r.remark) + '</b></div>' : '') +
              (r.author_remark ? '<div class="mcm-as-rec-kv"><span>商家回复</span><b>' + esc(r.author_remark) + '</b></div>' : '') +
              '<div class="mcm-as-rec-time">申请 ' + esc(r.apply_time || '—') +
                (r.end_time ? ' · 完成 ' + esc(r.end_time) : '') + '</div>' +
            '</div>';
          }).join('') +
        '</div>';
      }).catch(function () { });
    }).catch(function () {
      el.innerHTML = dynPageHead('订单详情') + stateHtml('error', '网络异常');
    });
  }

  /* ==============================================================
     黑名单（屏蔽后不再接收对方私信）
     ============================================================== */
  function openBlacklistPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageBlacklist');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageBlacklist';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.blacklist = 'mcmPageBlacklist';
    el.innerHTML = dynPageHead('黑名单') + skeletonHtml();
    showPage('blacklist');

    function paint(items) {
      el.innerHTML = dynPageHead('黑名单') +
        '<div class="mcm-bl-list">' +
          (items.length
            ? items.map(function (u) {
                return '<div class="mcm-bl" data-bl="' + u.id + '">' +
                  (u.avatar
                    ? '<img class="mcm-bl-av" src="' + esc(u.avatar) + '" alt="">'
                    : '<span class="mcm-bl-av mcm-avatar-fallback">' + MCM_ICON.user(18) + '</span>') +
                  '<div class="mcm-bl-nm">' + esc(u.name) + '</div>' +
                  '<button type="button" class="mcm-bl-btn" data-unbl="' + u.id + '">移出</button>' +
                '</div>';
              }).join('')
            : '<div class="mcm-bl-empty">黑名单是空的<br><span>屏蔽的用户不会再给你发私信</span></div>') +
        '</div>';
    }

    function load() {
      api(ACTIONS.getBlacklist, {}).then(function (res) {
        var d = (res && res.data) || {};
        el.__items = d.items || [];
        paint(el.__items);
      }).catch(function () { el.innerHTML = dynPageHead('黑名单') + skeletonHtml(); });
    }
    load();

    if (!el.__bound) {
      el.__bound = true;
      el.addEventListener('click', function (e) {
        var b = e.target.closest('[data-unbl]');
        if (!b) return;
        e.preventDefault();
        var id = b.getAttribute('data-unbl');
        apiWrite(ACTIONS.toggleBlacklist, { user_id: id }).then(function (r) {
          if (r && r.code === 200) { toast('已移出黑名单'); load(); }
          else toast((r && r.msg) || '操作失败');
        }).catch(function () { toast('网络异常'); });
      });
    }
  }

  /* ==============================================================
     我关注的版块
     ============================================================== */
  function openFollowPlatesPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageFollowPlates');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageFollowPlates';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.followplates = 'mcmPageFollowPlates';
    el.innerHTML = dynPageHead('关注的版块') + skeletonHtml();
    showPage('followplates');

    function paint(items) {
      el.innerHTML = dynPageHead('关注的版块') +
        '<div class="mcm-fp-list">' +
          (items.length
            ? items.map(function (p) {
                return '<div class="mcm-fp" data-fp="' + p.id + '">' +
                  (p.icon
                    ? '<img class="mcm-fp-ic" src="' + esc(p.icon) + '" alt="">'
                    : '<span class="mcm-fp-ic mcm-fp-ic-txt">' + esc((p.name || '版')[0]) + '</span>') +
                  '<div class="mcm-fp-main">' +
                    '<div class="mcm-fp-nm">' + esc(p.name) + '</div>' +
                    (p.desc ? '<div class="mcm-fp-desc">' + esc(p.desc) + '</div>' : '') +
                  '</div>' +
                  '<button type="button" class="mcm-fp-btn" data-unfollow="' + p.id + '">已关注</button>' +
                '</div>';
              }).join('')
            : '<div class="mcm-fp-empty">还没有关注任何版块</div>') +
        '</div>';
    }

    function load() {
      api(ACTIONS.getFollowPlates, {}).then(function (res) {
        var d = (res && res.data) || {};
        el.__items = d.items || [];
        paint(el.__items);
      }).catch(function () { el.innerHTML = dynPageHead('关注的版块') + skeletonHtml(); });
    }
    load();

    if (!el.__bound) {
      el.__bound = true;
      el.addEventListener('click', function (e) {
        var b = e.target.closest('[data-unfollow]');
        if (b) {
          e.preventDefault();
          var id = b.getAttribute('data-unfollow');
          apiWrite(ACTIONS.followPlate, { id: id }).then(function (r) {
            if (r && r.code === 200) { toast('已取消关注'); load(); }
            else toast((r && r.msg) || '操作失败');
          }).catch(function () { toast('网络异常'); });
          return;
        }
        var card = e.target.closest('[data-fp]');
        if (card && readerData !== null) {
          /* 点版块进列表 */
          var id = card.getAttribute('data-fp');
          showPage('forum');
        }
      });
    }
  }

  /* ==============================================================
     举报（原因取自站点配置，提交后给管理员发站内信）
     ============================================================== */
  function openReportModal(opt) {
    opt = opt || {};
    if (!isLogged()) { openLoginModal(); return; }
    if (qs('#mcmReportModal')) return;

    api(ACTIONS.reportReasons, {}).then(function (res) {
      var d = (res && res.data) || {};
      if (!d.enabled) { toast('本站未开启举报功能'); return; }
      var reasons = d.reasons || [];

      var m = document.createElement('div');
      m.className = 'mcm-modal-mask';
      m.id = 'mcmReportModal';
      m.innerHTML = '<div class="mcm-login-modal">' +
        '<div class="mcm-login-title">举报</div>' +
        (opt.name ? '<p class="mcm-login-sub">' + esc(opt.name) + '</p>' : '') +
        '<div class="mcm-pub-label">选择原因</div>' +
        '<div class="mcm-rp-reasons" id="mcmRpReasons">' +
          reasons.map(function (r, i) {
            return '<button type="button" class="mcm-rp-reason" data-r="' + esc(r) + '">' + esc(r) + '</button>';
          }).join('') +
          '<button type="button" class="mcm-rp-reason" data-r="other">其它原因</button>' +
        '</div>' +
        '<textarea class="mcm-login-input mcm-ocmt-ta" id="mcmRpOther" rows="2" placeholder="请填写举报原因" hidden></textarea>' +
        '<div class="mcm-pub-label" style="margin-top:10px">补充说明<span class="mcm-pub-label-sub">（选填）</span></div>' +
        '<textarea class="mcm-login-input mcm-ocmt-ta" id="mcmRpDesc" rows="2" placeholder="描述一下具体情况"></textarea>' +
        '<div class="mcm-login-err" id="mcmRpErr" hidden></div>' +
        '<button class="mcm-login-submit" id="mcmRpGo">提交举报</button>' +
        '<button class="mcm-login-cancel" id="mcmRpCancel">取消</button>' +
      '</div>';
      mountOverlay(m, m.id);

      var picked = '';
      var err = qs('#mcmRpErr');
      var showErr = function (t) { err.textContent = t; err.hidden = !t; };
      m.addEventListener('click', function (e) {
        var b = e.target.closest('.mcm-rp-reason');
        if (b) {
          qsa('.mcm-rp-reason', m).forEach(function (x) { x.classList.remove('on'); });
          b.classList.add('on');
          picked = b.getAttribute('data-r');
          qs('#mcmRpOther').hidden = (picked !== 'other');
          if (picked === 'other') qs('#mcmRpOther').focus();
          showErr('');
          return;
        }
        if (e.target === m) m.remove();
      });
      qs('#mcmRpCancel').addEventListener('click', function () { m.remove(); });

      qs('#mcmRpGo').addEventListener('click', function () {
        var go = this;
        if (go.disabled) return;
        if (!picked) { showErr('请选择举报原因'); return; }
        var payload = {
          user_id: opt.userId || '',
          post_id: opt.postId || '',
          reason: picked === 'other' ? 'other' : picked,
          reason_other: picked === 'other' ? qs('#mcmRpOther').value.trim() : '',
          desc: qs('#mcmRpDesc').value.trim(),
          url: opt.url || ''
        };
        if (picked === 'other' && !payload.reason_other) { showErr('请填写举报原因'); return; }
        showErr('');
        go.disabled = true; go.textContent = '提交中…';
        apiWrite(ACTIONS.submitReport, payload).then(function (r) {
          if (r && r.code === 200) {
            toast('已提交，感谢你的反馈');
            m.remove();
          } else {
            showErr((r && r.msg) || '提交失败');
            go.disabled = false; go.textContent = '提交举报';
          }
        }).catch(function () {
          showErr('网络异常，请重试');
          go.disabled = false; go.textContent = '提交举报';
        });
      });
    }).catch(function () { toast('网络异常'); });
  }

  /* ==============================================================
     打赏收款设置（微信 / 支付宝收款码 + 打赏文案）
     ============================================================== */
  function openRewardsPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageRewards');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageRewards';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.rewards = 'mcmPageRewards';
    el.innerHTML = dynPageHead('打赏收款') + skeletonHtml();
    showPage('rewards');

    var state = { title: '', wechat: 0, alipay: 0, wechat_url: '', alipay_url: '' };

    function paint() {
      var slot = function (key, label, url) {
        return '<div class="mcm-rw-slot" data-rw="' + key + '">' +
          '<div class="mcm-rw-lb">' + label + '</div>' +
          (url
            ? '<img class="mcm-rw-img" src="' + esc(url) + '" alt="">' +
              '<button type="button" class="mcm-rw-del" data-rwdel="' + key + '">移除</button>'
            : '<button type="button" class="mcm-rw-add" data-rwadd="' + key + '">' +
                MCM_ICON.image(22) + '<span>上传收款码</span></button>') +
        '</div>';
      };
      el.innerHTML = dynPageHead('打赏收款') +
        '<div class="mcm-rw-wrap">' +
          '<div class="mcm-pub-label">打赏文案</div>' +
          '<input class="mcm-login-input" id="mcmRwTitle" maxlength="30" placeholder="文章很赞！支持一下吧" value="' + esc(state.title || '') + '">' +
          '<div class="mcm-pub-label" style="margin-top:16px">收款码</div>' +
          '<div class="mcm-rw-slots">' +
            slot('wechat', '微信', state.wechat_url) +
            slot('alipay', '支付宝', state.alipay_url) +
          '</div>' +
          '<p class="mcm-rw-hint">读者点「打赏」时会看到这两张收款码，扫码即可支持你</p>' +
          '<button class="mcm-rw-save" id="mcmRwSave">保存</button>' +
          '<input type="file" id="mcmRwFile" accept="image/*" hidden>' +
        '</div>';

      var pending = null;
      qsa('[data-rwadd]', el).forEach(function (b) {
        b.addEventListener('click', function () {
          pending = b.getAttribute('data-rwadd');
          qs('#mcmRwFile').click();
        });
      });
      qs('#mcmRwFile').addEventListener('change', function () {
        var f = this.files[0];
        if (!f || !pending) { this.value = ''; return; }
        var input = this;
        toast('上传中…');
        ensureNonce().then(function () {
          var fd = new FormData();
          fd.append('file', f);
          fd.append('action', ACTIONS.upload);
          fd.append('_mcp_nonce', window.MCM_NONCE || '');
          return fetch(ajaxUrl(), { method: 'POST', body: fd, credentials: 'include' }).then(function (r) { return r.json(); });
        }).then(function (res) {
          if (res && res.code === 200) {
            state[pending] = res.data.id;
            state[pending + '_url'] = res.data.url;
            save(function () { paint(); toast('已上传'); });
          } else toast((res && res.msg) || '上传失败');
        }).catch(function () { toast('网络异常'); }).then(function () { input.value = ''; });
      });
      qsa('[data-rwdel]', el).forEach(function (b) {
        b.addEventListener('click', function () {
          var k = b.getAttribute('data-rwdel');
          state[k] = 0; state[k + '_url'] = '';
          save(function () { paint(); toast('已移除'); });
        });
      });
      qs('#mcmRwSave').addEventListener('click', function () {
        state.title = qs('#mcmRwTitle').value.trim();
        save(function () { toast('已保存'); });
      });
    }

    function save(cb) {
      apiWrite(ACTIONS.saveRewards, {
        title: state.title,
        wechat: state.wechat,
        alipay: state.alipay
      }).then(function (r) {
        if (r && r.code === 200) { if (cb) cb(); }
        else toast((r && r.msg) || '保存失败');
      }).catch(function () { toast('网络异常'); });
    }

    api(ACTIONS.getRewards, {}).then(function (res) {
      var d = (res && res.data) || {};
      state.title = d.title || '';
      state.wechat = d.wechat || 0;
      state.alipay = d.alipay || 0;
      state.wechat_url = d.wechat_url || '';
      state.alipay_url = d.alipay_url || '';
      paint();
    }).catch(function () { el.innerHTML = dynPageHead('打赏收款') + skeletonHtml(); });
  }

  /* 售后申请：类型 + 原因 + 金额 + 说明（规则全在主题侧） */
  function openAfterSale(orderId) {
    api(ACTIONS.getAfterSale, { id: orderId }).then(function (res) {
      if (!res || res.code !== 200 || !res.data) {
        toast((res && res.msg) || '售后信息加载失败'); return;
      }
      var d = res.data;
      if (!d.can_apply) {
        toast('当前状态：' + (d.status_text || '处理中') + '，不能重复申请');
        return;
      }
      var types = d.types || [];
      if (!types.length) { toast('这件商品当前不支持申请售后'); return; }

      var m = document.createElement('div');
      m.className = 'mcm-modal-mask';
      m.id = 'mcmAsModal';
      m.innerHTML = '<div class="mcm-login-modal">' +
        '<div class="mcm-login-title">申请售后</div>' +
        '<p class="mcm-login-sub">选择售后类型</p>' +
        '<div class="mcm-as-types" id="mcmAsTypes">' +
          types.map(function (t, i) {
            return '<button type="button" class="mcm-as-type' + (i === 0 ? ' on' : '') + '" data-t="' + esc(t.key) + '">' + esc(t.name) + '</button>';
          }).join('') +
        '</div>' +
        '<div class="mcm-pub-label" style="margin-top:12px">原因</div>' +
        '<select class="mcm-pub-select" id="mcmAsReason" style="width:100%"></select>' +
        '<div class="mcm-pub-label" style="margin-top:10px" id="mcmAsPriceLb">退款金额（最多 ¥' + esc(String(d.max_price || 0)) + '）</div>' +
        '<input class="mcm-login-input" id="mcmAsPrice" type="number" min="0" step="0.01" placeholder="0.00">' +
        '<div class="mcm-pub-label" style="margin-top:10px">说明<span class="mcm-pub-label-sub">（选填）</span></div>' +
        '<textarea class="mcm-login-input mcm-ocmt-ta" id="mcmAsRemark" rows="2" placeholder="补充说明一下情况"></textarea>' +
        '<div class="mcm-login-err" id="mcmAsErr" hidden></div>' +
        '<button class="mcm-login-submit" id="mcmAsGo">提交申请</button>' +
        '<button class="mcm-login-cancel" id="mcmAsCancel">取消</button>' +
      '</div>';
      mountOverlay(m, m.id);

      var cur = types[0];
      var err = qs('#mcmAsErr');
      var showErr = function (t) { err.textContent = t; err.hidden = !t; };

      /* 原因下拉随类型切换 */
      var fillReasons = function () {
        var sel = qs('#mcmAsReason');
        var list = cur.reasons || [];
        sel.innerHTML = list.length
          ? list.map(function (r) { return '<option value="' + esc(r) + '">' + esc(r) + '</option>'; }).join('')
          : '<option value="">（无需选择）</option>';
        /* 需要填金额的类型才显示金额框 */
        var needPrice = ['refund', 'refund_return', 'insured_price'].indexOf(cur.key) > -1;
        qs('#mcmAsPriceLb').hidden = !needPrice;
        qs('#mcmAsPrice').hidden = !needPrice;
        if (needPrice && !qs('#mcmAsPrice').value) qs('#mcmAsPrice').value = String(d.max_price || '');
      };
      fillReasons();

      m.addEventListener('click', function (e) {
        var b = e.target.closest('.mcm-as-type');
        if (b) {
          qsa('.mcm-as-type', m).forEach(function (x) { x.classList.remove('on'); });
          b.classList.add('on');
          cur = types.filter(function (t) { return t.key === b.getAttribute('data-t'); })[0] || cur;
          fillReasons();
          showErr('');
          return;
        }
        if (e.target === m) m.remove();
      });
      qs('#mcmAsCancel').addEventListener('click', function () { m.remove(); });

      qs('#mcmAsGo').addEventListener('click', function () {
        var go = this;
        if (go.disabled) return;
        var payload = {
          order_id: orderId,
          type: cur.key,
          reason: qs('#mcmAsReason').value || '',
          remark: qs('#mcmAsRemark').value.trim()
        };
        var needPrice = ['refund', 'refund_return', 'insured_price'].indexOf(cur.key) > -1;
        if (needPrice) {
          var pv = parseFloat(qs('#mcmAsPrice').value);
          if (!pv || pv <= 0) { showErr('请输入退款金额'); return; }
          payload.price = pv;
        }
        showErr('');
        go.disabled = true; go.textContent = '提交中…';
        apiWrite(ACTIONS.applyAfterSale, payload).then(function (r) {
          if (r && r.code === 200) {
            toast('已提交，等待商家处理');
            m.remove();
            if (qs('#mcmPageOrderDetail')) openOrderDetail(orderId);
          } else {
            showErr((r && r.msg) || '提交失败');
            go.disabled = false; go.textContent = '提交申请';
          }
        }).catch(function () {
          showErr('网络异常，请重试');
          go.disabled = false; go.textContent = '提交申请';
        });
      });
    }).catch(function () { toast('网络异常'); });
  }

  /* 订单评价弹窗：三维评分 + 文字（分数阈值与主题一致，1-5 星） */
  function openOrderComment(orderId, title) {
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmOcmtModal';
    var starRow = function (key, label) {
      var st = '';
      for (var i = 1; i <= 5; i++) {
        st += '<button type="button" class="mcm-ocmt-star" data-k="' + key + '" data-v="' + i + '">★</button>';
      }
      return '<div class="mcm-ocmt-row">' +
        '<span class="mcm-ocmt-lb">' + label + '</span>' +
        '<span class="mcm-ocmt-stars" data-group="' + key + '">' + st + '</span>' +
      '</div>';
    };
    m.innerHTML = '<div class="mcm-login-modal mcm-ocmt">' +
      '<div class="mcm-login-title">评价订单</div>' +
      (title ? '<p class="mcm-login-sub">' + esc(title) + '</p>' : '') +
      starRow('product', '商品') +
      starRow('service', '服务') +
      starRow('shipping', '物流') +
      '<textarea class="mcm-login-input mcm-ocmt-ta" id="mcmOcmtText" rows="3" placeholder="说说这次的体验（选填）"></textarea>' +
      '<div class="mcm-login-err" id="mcmOcmtErr" hidden></div>' +
      '<button class="mcm-login-submit" id="mcmOcmtGo">提交评价</button>' +
      '<button class="mcm-login-cancel" id="mcmOcmtCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);
    var scores = { product: 5, service: 5, shipping: 5 };
    var err = qs('#mcmOcmtErr');
    var paint = function () {
      qsa('.mcm-ocmt-stars', m).forEach(function (g) {
        var key = g.getAttribute('data-group');
        qsa('.mcm-ocmt-star', g).forEach(function (b) {
          b.classList.toggle('on', Number(b.getAttribute('data-v')) <= scores[key]);
        });
      });
    };
    paint();
    m.addEventListener('click', function (e) {
      var b = e.target.closest('.mcm-ocmt-star');
      if (b) { scores[b.getAttribute('data-k')] = Number(b.getAttribute('data-v')); paint(); return; }
      if (e.target === m) m.remove();
    });
    qs('#mcmOcmtCancel').addEventListener('click', function () { m.remove(); });
    qs('#mcmOcmtGo').addEventListener('click', function () {
      var go = this;
      if (go.disabled) return;
      if (scores.product < 1 || scores.service < 1) {
        err.textContent = '请给商品和服务打分'; err.hidden = false; return;
      }
      err.hidden = true;
      go.disabled = true; go.textContent = '提交中…';
      apiWrite(ACTIONS.submitOrderComment, {
        order_id: orderId,
        comment: qs('#mcmOcmtText').value.trim(),
        score_product: scores.product,
        score_service: scores.service,
        score_shipping: scores.shipping
      }).then(function (r) {
        if (r && r.code === 200) {
          toast('评价成功');
          m.remove();
          var pge = qs('#mcmPageOrders');
          if (pge) openOrders();
        } else {
          err.textContent = (r && r.msg) || '评价失败';
          err.hidden = false;
          go.disabled = false; go.textContent = '提交评价';
        }
      }).catch(function () {
        err.textContent = '网络异常，请重试';
        err.hidden = false;
        go.disabled = false; go.textContent = '提交评价';
      });
    });
  }

  /* 版块关注按钮 */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-bfollow]');
    if (!b) return;
    e.preventDefault();
    if (!isLogged()) { openLoginModal(); return; }
    var id = b.getAttribute('data-bfollow');
    if (!id) { toast('该版块暂不支持关注'); return; }
    if (b.dataset.busy) return;
    b.dataset.busy = '1';
    apiWrite(ACTIONS.followPlate, { id: id }).then(function (r) {
      delete b.dataset.busy;
      if (r && r.code === 200) {
        var on = !!(r.data && r.data.followed);
        b.textContent = on ? '已关注' : '+ 关注';
        b.classList.toggle('on', on);
        toast(on ? '已关注该版块' : '已取消关注');
      } else {
        toast((r && r.msg) || '操作失败');
      }
    }).catch(function () { delete b.dataset.busy; toast('网络异常'); });
  });

  /* 文章举报（阅读页头部更多菜单里用 data-report-post 触发） */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-report-post]');
    if (!b) return;
    e.preventDefault();
    openReportModal({
      postId: b.getAttribute('data-report-post'),
      name: b.getAttribute('data-report-title') || '',
      url: b.getAttribute('data-report-url') || ''
    });
  });

  /* 售后入口 */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-asid]');
    if (!b) return;
    e.preventDefault();
    openAfterSale(b.getAttribute('data-asid'));
  });

  /* 订单详情入口 */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-odet]');
    if (!b) return;
    e.preventDefault();
    openOrderDetail(b.getAttribute('data-odet'));
  });

  /* 订单评价入口（委托，订单列表是动态渲染的） */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-ocmt]');
    if (!b) return;
    e.preventDefault();
    var card = b.closest('.mcm-order-item');
    var nm = card ? (qs('.mcm-order-name', card) || {}).textContent : '';
    openOrderComment(b.getAttribute('data-ocmt'), nm);
  });

  /* 列表页视频：点击就地播放，同一时间只允许一个在播 */
  document.addEventListener('click', function (e) {
    var btn = e.target.closest('.mcm-thread-video-play');
    if (!btn) return;
    e.preventDefault();
    e.stopPropagation();          /* 不要触发卡片点击进详情 */
    var box = btn.closest('.mcm-thread-video');
    if (!box) return;
    var src = box.getAttribute('data-video-src');
    if (!src) return;

    /* 暂停其它正在播放的视频 */
    qsa('.mcm-thread-video.playing video').forEach(function (v) {
      try { v.pause(); } catch (err) { }
      var ob = v.closest('.mcm-thread-video');
      if (ob) { ob.classList.remove('playing'); v.parentNode.removeChild(v); }
    });

    var video = document.createElement('video');
    video.src = src;
    video.controls = true;
    video.setAttribute('playsinline', '');
    video.setAttribute('webkit-playsinline', '');
    video.setAttribute('preload', 'auto');
    video.className = 'mcm-thread-video-el';
    box.appendChild(video);
    box.classList.add('playing');
    try { video.play(); } catch (err) { }
  }, true);

  /* 重绘金刚区（排序变化后同步选中态） */
  function refreshShopNav() {
    var el = qs('#mcmPageShop');
    if (!el) return;
    var nav = qs('.mcm-shop-nav', el);
    if (nav) nav.outerHTML = shopCatsHtml();
  }

  /* 同步排序栏选中态：当前 sort 不在栏内（如由金刚区「热卖榜/新品」触发）时不误高亮第一项，
     与原生 App 端 ShopSortBar 的 selectedIndex=-1 口径一致。 */
  function syncShopSortState() {
    qsa('.mcm-shop-sort-btn').forEach(function (x) {
      if (String(x.getAttribute('data-sort') || '') === String(shopSort || '')) x.classList.add('on');
      else x.classList.remove('on');
    });
  }

  /* 刷新商城列表（保持当前分类，只换排序） */
  function refreshShop() {
    var el = qs('#mcmPageShop');
    if (!el) return;
    /* 重渲染金刚区高亮态 */
    refreshShopNav();
    syncShopSortState();
    if (shopCtrl) shopCtrl.reload();
  }

  /* ================= 页面：论坛（版块导航 + 列表式帖子，不用瀑布流） =================
     参考贴吧/NGA：顶部版块横向切换，下方是「标题 + 作者 + 回复/浏览」的单列列表。 */
  var forumCtrl = null;
  var forumTabsData = null;     // 子比 bbs_home_tab 配置
  var forumCurTab = null;
  function initForum() {
    var el = qs('#mcmPageForum');

    var build = function () {
      var tabs = forumTabsData || [{ key: 'synthesis', title: '综合', type: 'synthesis' }];
      if (!forumCurTab) forumCurTab = tabs[0];

      var nav = tabs.map(function (t, i) {
        return '<button class="mcm-board-tab' + (forumCurTab && t.key === forumCurTab.key ? ' active' : '') +
          '" data-ftab="' + esc(t.key) + '" data-idx="' + i + '">' + esc(t.title) + '</button>';
      }).join('');

      el.innerHTML = '<div class="mcm-board-tabs">' + nav + '</div>' +
        '<div class="mcm-list-host"></div><div class="mcm-list-foot"></div>';

      destroyCtrl('forum');

      /* 「版块」栏目（子比 bbs_home_tab 的 type=plate）：渲染版块网格，不是帖子列表。
         【问题】此前所有栏目都按帖子列表渲染，点「版块」看到的还是一堆帖子，
         用户会以为「版块没显示」。 */
      if (forumCurTab && forumCurTab.type === 'plate') {
        var host = qs('.mcm-list-host', el);
        var foot = qs('.mcm-list-foot', el);
        if (host) host.__mcmBoardGridBound = false;
        if (host) host.innerHTML = skeletonHtml();
        if (foot) foot.innerHTML = '';
        /* 专用接口：直连 plate / plate_cat，不受 get_circles 的 boards 上限影响。
           子比主题的版块栏目也是这么做的（按版块分类分组 -> 组内列版块）。 */
        api(ACTIONS.forumPlates, {}).then(function (res) {
          var h2 = qs('.mcm-list-host', el);
          if (!h2) return;
          if (!res || res.code !== 200) { h2.innerHTML = skeletonHtml(); return; }
          var d = res.data || {};
          var groups = d.groups || [];
          if (!d.enabled) { h2.innerHTML = stateHtml('empty', '站点未启用论坛版块'); return; }
          if (!groups.length) { h2.innerHTML = stateHtml('empty', '还没有版块'); return; }

          var html = '';
          for (var gi = 0; gi < groups.length; gi++) {
            var g = groups[gi];
            var pv = g.plates || [];
            if (!pv.length) continue;
            html += '<div class="mcm-plate-group">' +
              '<div class="mcm-plate-group-title">' + esc(g.name || '') +
                '<span class="mcm-plate-group-count">' + pv.length + '</span></div>' +
              '<div class="mcm-board-grid">' +
              pv.map(function (b, bi) {
                /* 图标按序号轮换配色：同一页里全是同色圆点会显得模板化、也分不清版块 */
                return '<button type="button" class="mcm-board-card" data-plate="' + esc(b.id) + '"' +
                  ' data-ci="' + (bi % 5) + '" data-url="' + esc(b.url || '') + '">' +
                  '<span class="mcm-board-card-icon">' +
                    (b.cover ? '<img src="' + esc(b.cover) + '" alt="">' : MCM_ICON.resolve('chat', 22)) +
                  '</span>' +
                  '<span class="mcm-board-card-name">' + esc(b.name || '') + '</span>' +
                  (Number(b.count) > 0 ? '<span class="mcm-board-card-count">' + esc(b.count) + ' 帖</span>' : '') +
                '</button>';
              }).join('') +
              '</div></div>';
          }
          h2.innerHTML = html || stateHtml('empty', '还没有版块');
          if (h2.__mcmPlateBound) return;
          h2.__mcmPlateBound = true;
          h2.addEventListener('click', function (e) {
            var c = e.target.closest('.mcm-board-card');
            if (!c) return;
            openBoard('forum_' + c.getAttribute('data-plate'), c.getAttribute('data-url'),
              c.getAttribute('data-plate'), 'forum');
          });
        }).catch(function () {
          var h3 = qs('.mcm-list-host', el);
          if (h3) h3.innerHTML = skeletonHtml();
        });
        return;
      }

      forumCtrl = mountCtrl('forum', function () {
        return ListController(el, {
          emptyText: '这个栏目还没有帖子',
          /* 按栏目缓存：切回看过的栏目直接出内容 */
          cacheKey: function () { return 'forum:' + ((forumCurTab && forumCurTab.key) || 'all'); },
          request: function (page) {
            /* 【API】get_list：按子比栏目配置请求（type/orderby/filter/bbs_type 与网站 /论坛 一致） */
            var t = forumCurTab || {};
            var params = { page: page, per_page: 15, type: 'forum' };
            if (t.orderby) params.sort = t.orderby;
            if (t.filter && t.filter.length) params.filter = t.filter.join(',');
            if (t.bbs_type && t.bbs_type.length) params.bbs_type = t.bbs_type.join(',');
            if (t.type === 'follow') params.tax = 'follow';
            return api(ACTIONS.list, params);
          },
          render: function (rows) {
            if (!rows.length) return stateHtml('empty', '这个栏目还没有帖子');
            return forumListHtml(rows);
          },
          onOpen: function (item) { if (item && item.id) openReader(item.id); }
        });
      });
    };

    /* 首次：拉取子比栏目配置，再渲染 */
    if (!forumTabsData) {
      api(ACTIONS.forumTabs, { action: ACTIONS.forumTabs }).then(function (res) {
        if (res && res.code === 200 && res.data && res.data.tabs && res.data.tabs.length) {
          forumTabsData = res.data.tabs;
          var ai = parseInt(res.data.activeIndex, 10) || 1;
          forumCurTab = forumTabsData[Math.min(ai - 1, forumTabsData.length - 1)] || forumTabsData[0];
        }
        build();
      }).catch(function () { build(); });
    } else {
      build();
    }

    /* 栏目切换 */
    if (!el.__mcmForumBound) {
      el.__mcmForumBound = true;
      el.addEventListener('click', function (e) {
        var tab = e.target.closest('.mcm-board-tab');
        if (!tab) return;
        var idx = parseInt(tab.getAttribute('data-idx'), 10) || 0;
        var prevType = forumCurTab ? forumCurTab.type : '';
        if (forumTabsData && forumTabsData[idx]) forumCurTab = forumTabsData[idx];
        qsa('#mcmPageForum .mcm-board-tab').forEach(function (t) { t.classList.remove('active'); });
        tab.classList.add('active');
        /* 「版块」栏目没有 ListController（渲染的是版块网格），
           进出这个栏目都必须重建，否则会残留上一个栏目的内容。 */
        var nextType = forumCurTab ? forumCurTab.type : '';
        if (prevType === 'plate' || nextType === 'plate') { build(); return; }
        if (forumCtrl) forumCtrl.reload();
      });
    }
  }

  /* ================= 页面：商城（分类 + 商品双列网格） ================= */
  var shopCtrl = null;
  var shopCatId = 0;
  var shopSort = '';   // ''=全部 | hot=热卖 | new=新品
  /* ================= 商城页新增块：搜索条 / 筛选 / 购物车（0.5.2） =================
     与原生 App 对齐的三块（H5 此前完全没有）：
       · 搜索条行：内容区第一行，左搜索条 + 右购物车（48 热区，带件数角标）
       · 筛选行：金刚区下方，左标题（跟随当前分类）+ 右「筛选」胶囊（32），点开底部弹层
       · 购物车入口：与搜索条同行右侧，角标取 get_cart 的 count（≥1 才显示）
     数据与接口 100% 现成：搜索复用站内搜索弹层 + get_list 的 s；
     筛选用 get_list 已支持的 min_price / max_price / in_stock；角标用 get_cart 的 count。
     不新增后端接口、不改 PHP。 */
  /* 商城筛选条件：价格区间 + 只看有货。
     分类不在这里做 —— H5 分类唯一入口是顶部分类 Tab，筛选弹层刻意不放分类 chip
     （与原生 App 的产品口径差异，见 0.5.2.1 / 0.5.2.3），避免两套选中口径打架。 */
  var shopFilter = { price: '', min: '', max: '', stock: false };
  /* 价格区间选项：与原生 App 的 SHOP_PRICE_RANGES（ShopScreen.kt:1016-1022）逐项一致 */
  var SHOP_PRICE_RANGES = [
    { label: '不限', min: '', max: '' },
    { label: '¥0–50', min: '0', max: '50' },
    { label: '¥50–100', min: '50', max: '100' },
    { label: '¥100–200', min: '100', max: '200' },
    { label: '¥200 以上', min: '200', max: '' }
  ];
  /* 已生效筛选数：价格区间 1 + 只看有货 1（分类走顶栏 Tab，不计入）。
     与 App 的 shopFilterCount（ShopScreen.kt:1207-1210）口径一致，只去掉分类项。 */
  function shopFilterCount(f) {
    f = f || shopFilter;
    return ((f.min || f.max) ? 1 : 0) + (f.stock ? 1 : 0);
  }
  /* 购物车 / 筛选图标：图标库里没有这两个语义图标，按图标库规范（24×24 视窗 / 1.8 描边 /
     currentColor / 圆头圆角）就地内联，与设计稿 shop-h5/h5-shop.html 的图形一致。 */
  function mcmIconCart(size) {
    return '<svg class="mcm-ic" viewBox="0 0 24 24" width="' + (size || 22) + '" height="' + (size || 22) +
      '" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' +
      '<path d="M3 4h2l2.2 11.2a2 2 0 0 0 2 1.6h7.9a2 2 0 0 0 2-1.5L21 8H6"/>' +
      '<circle cx="10" cy="20" r="1.2"/><circle cx="18" cy="20" r="1.2"/></svg>';
  }
  function mcmIconFilter(size) {
    return '<svg class="mcm-ic" viewBox="0 0 24 24" width="' + (size || 13) + '" height="' + (size || 13) +
      '" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' +
      '<path d="M4 6h16M7 12h10M10 18h4"/></svg>';
  }
  /* 当前分类名（筛选行标题跟随分类切换） */
  function shopCatName() {
    if (!shopCatId) return '全部商品';
    var groups = (circleData && circleData.circleGroups) ? circleData.circleGroups : null;
    var cats = groups ? (groups.shop || []) : [];
    for (var i = 0; i < cats.length; i++) {
      if (String(cats[i].tax) === String(shopCatId)) return cats[i].name || '全部商品';
    }
    return '全部商品';
  }
  /* 购物车角标：件数取 get_cart 的 count（≥1 才显示）；登录态以 get_cart 返回的 logged 为准
     —— userData 只有打开过「我的」页才有值，不能拿它当登录态来源（否则老用户看不到角标）。 */
  function refreshShopCartBadge() {
    var badge = qs('#mcmShopCartBadge');
    if (!badge) return;
    api(ACTIONS.getCart, {}).then(function (res) {
      var d = (res && res.data) || {};
      if (!d.logged) { badge.hidden = true; badge.textContent = ''; return; }
      var n = Number(d.count || 0);
      badge.textContent = n > 99 ? '99+' : String(n);
      badge.hidden = !(n >= 1);
    }).catch(function () { badge.hidden = true; badge.textContent = ''; });
  }
  /* 筛选底部弹层：H5 原先只有居中 modal（.mcm-login-modal），没有底部 sheet，这里新增一个。 */
  function openShopFilterSheet() {
    var old = qs('#mcmShopFilterSheet');
    if (old && old.parentNode) old.parentNode.removeChild(old);
    var draft = { price: shopFilter.price, min: shopFilter.min, max: shopFilter.max, stock: shopFilter.stock };
    var m = document.createElement('div');
    m.className = 'mcm-sheet-mask'; m.id = 'mcmShopFilterSheet';
    var chipHtml = SHOP_PRICE_RANGES.map(function (r) {
      return '<button type="button" class="mcm-sheet-chip' + (draft.price === r.label ? ' on' : '') +
        '" data-price="' + esc(r.label) + '">' + esc(r.label) + '</button>';
    }).join('');
    m.innerHTML =
      '<div class="mcm-sheet" role="dialog" aria-label="筛选">' +
        '<div class="mcm-sheet-handle"></div>' +
        '<div class="mcm-sheet-title">筛选</div>' +
        '<div class="mcm-sheet-sub">价格区间</div>' +
        '<div class="mcm-sheet-chips" id="mcmShopPriceChips">' + chipHtml + '</div>' +
        '<div class="mcm-sheet-switchrow">' +
          '<span class="mcm-sheet-switch-label">只看有货</span>' +
          '<button type="button" class="mcm-sheet-switch' + (draft.stock ? ' on' : '') +
            '" id="mcmShopStockSwitch" role="switch" aria-checked="' + (draft.stock ? 'true' : 'false') + '"><i></i></button>' +
        '</div>' +
        '<div class="mcm-sheet-actions">' +
          '<button type="button" class="mcm-sheet-reset" id="mcmShopFilterReset">重置</button>' +
          '<button type="button" class="mcm-sheet-done" id="mcmShopFilterDone">完成（' + shopFilterCount(draft) + '）</button>' +
        '</div>' +
      '</div>';
    mountOverlay(m, m.id);

    var doneBtn = qs('#mcmShopFilterDone', m);
    var paintChips = function () {
      qsa('[data-price]', m).forEach(function (b) {
        b.classList.toggle('on', b.getAttribute('data-price') === draft.price);
      });
    };
    qsa('[data-price]', m).forEach(function (b) {
      b.addEventListener('click', function () {
        var label = b.getAttribute('data-price');
        var hit = null;
        for (var i = 0; i < SHOP_PRICE_RANGES.length; i++) {
          if (SHOP_PRICE_RANGES[i].label === label) hit = SHOP_PRICE_RANGES[i];
        }
        if (!hit) return;
        draft.price = hit.label; draft.min = hit.min; draft.max = hit.max;
        paintChips();
        doneBtn.textContent = '完成（' + shopFilterCount(draft) + '）';
      });
    });
    var sw = qs('#mcmShopStockSwitch', m);
    sw.addEventListener('click', function () {
      draft.stock = !draft.stock;
      sw.classList.toggle('on', draft.stock);
      sw.setAttribute('aria-checked', draft.stock ? 'true' : 'false');
      doneBtn.textContent = '完成（' + shopFilterCount(draft) + '）';
    });
    qs('#mcmShopFilterReset', m).addEventListener('click', function () {
      draft.price = ''; draft.min = ''; draft.max = ''; draft.stock = false;
      sw.classList.remove('on'); sw.setAttribute('aria-checked', 'false');
      paintChips();
      doneBtn.textContent = '完成（' + shopFilterCount(draft) + '）';
    });
    doneBtn.addEventListener('click', function () {
      shopFilter.price = draft.price; shopFilter.min = draft.min;
      shopFilter.max = draft.max; shopFilter.stock = draft.stock;
      m.remove();
      refreshShopFilterChip();
      if (shopCtrl) shopCtrl.reload();
    });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
  }
  /* 筛选胶囊文案与选中态：有条件时「筛选 · N」+ 品牌红 */
  function refreshShopFilterChip() {
    var chip = qs('#mcmShopFilterChip');
    if (!chip) return;
    var n = shopFilterCount();
    var label = chip.querySelector('.mcm-shop-filter-chip-text');
    if (label) label.textContent = n ? ('筛选 · ' + n) : '筛选';
    chip.classList.toggle('on', n > 0);
  }
  function initShop() {
    var el = qs('#mcmPageShop');
    var groups = (circleData && circleData.circleGroups) ? circleData.circleGroups : null;
    var cats = groups ? (groups.shop || []) : [];

    /* 顶栏分类 Tab（横向滚动） */
    var tabsEl = qs('#mcmShopTabs');
    if (tabsEl) {
      tabsEl.innerHTML = '<span class="mcm-tabnav-item' + (!shopCatId ? ' active' : '') + '" data-tax="0">全部</span>' +
        cats.map(function (c) {
          return '<span class="mcm-tabnav-item' + (String(c.tax) === String(shopCatId) ? ' active' : '') + '" data-tax="' + esc(c.tax) + '">' + esc(c.name) + '</span>';
        }).join('');
    }

    /* 商城页结构：分类 Tab（顶栏）+ 搜索条行 + 轮播 + 金刚区 + 筛选行 + 排序栏 + 商品网格。
       搜索条行放内容区第一行（0.6 商城风格：原顶栏的购物车动作并入内容区）；
       筛选行放金刚区下方、排序栏上方。
       轮播数据来自插件后台或主题幻灯片小工具（shopSlides）；没有数据、或后台把轮播开关
       （shopBannerOn）关掉，就不渲染轮播区 —— 与原生 App 的 shopBannerOn && slides.isNotEmpty() 同口径。 */

    /* 搜索条行：左搜索条 + 右购物车（48 热区 + 件数角标）。
       搜索条走后台 shopModules 的 search 键（与原生 App 同口径）；关掉时这一行只留购物车
       —— 与 App 的 search 关闭分支（ShopScreen.kt:226-249）一致。 */
    var showSearch = mcmShopModuleEnabled('search');
    var searchRow = '<div class="mcm-shop-searchrow" id="mcmShopSearchRow">' +
      (showSearch
        ? '<button type="button" class="mcm-shop-searchbar" id="mcmShopSearchBtn">' +
            MCM_ICON.search(16) +
            '<span class="mcm-shop-search-ph">搜索商品</span>' +
            '<span class="mcm-shop-search-go">搜索</span>' +
          '</button>'
        : '<span class="mcm-shop-searchrow-gap"></span>') +
      '<button type="button" class="mcm-shop-cart" id="mcmShopCartBtn" aria-label="购物车">' +
        mcmIconCart(22) +
        '<span class="mcm-shop-cart-badge" id="mcmShopCartBadge" hidden></span>' +
      '</button>' +
    '</div>';

    /* 筛选行：左标题（跟随当前分类名）+ 右「筛选」胶囊（32 高）。
       有生效条件时文案变「筛选 · N」并转品牌红（与 App 的 shopFilterCount 同口径）。 */
    var fcount = shopFilterCount();
    var filterRow = '<div class="mcm-shop-filterrow" id="mcmShopFilterRow">' +
      '<span class="mcm-shop-filter-title" id="mcmShopFilterTitle">' + esc(shopCatName()) + '</span>' +
      '<button type="button" class="mcm-shop-filter-chip' + (fcount ? ' on' : '') + '" id="mcmShopFilterChip">' +
        mcmIconFilter(13) +
        '<span class="mcm-shop-filter-chip-text">' + (fcount ? ('筛选 · ' + fcount) : '筛选') + '</span>' +
      '</button>' +
    '</div>';
    var slides = ((circleData && circleData.shopSlides) || []).filter(function (x) { return x && x.img; });
    var bannerHtml = '';
    if (slides.length && circleData.shopBannerOn !== false) {
      bannerHtml =
        '<div class="mcm-shop-banner" id="mcmShopBanner"><div class="mcm-shop-banner-track">' +
          slides.map(function (sl) {
            return '<div class="mcm-shop-banner-item" data-url="' + esc(sl.url || '') + '">' +
              '<img class="mcm-shop-banner-img" src="' + esc(sl.img) + '" alt="">' +
              (sl.text ? '<div class="mcm-shop-banner-strip"><span>' + esc(sl.text) + '</span></div>' : '') +
            '</div>';
          }).join('') +
        '</div>' +
        (slides.length > 1 ? '<div class="mcm-shop-banner-dots">' +
          slides.map(function (_, i) { return '<span class="mcm-shop-banner-dot' + (i === 0 ? ' active' : '') + '"></span>'; }).join('') +
        '</div>' : '') +
        '</div>';
    }

    /* 排序栏：与原生 App 同一套开关（shopModules 的 sort 键）——后台显式关闭才不渲染；
       排序项读后台配置 shopSorts，并剔除被金刚区覆盖的 3 项（口径与 App 端一致）。 */
    var sorts = shopSortOptions();
    var sortBar = (mcmShopModuleEnabled('sort') && sorts.length)
      ? '<div class="mcm-shop-sort" id="mcmShopSort">' +
        sorts
          .map(function (it) {
            var on = (String(shopSort || '') === String(it[0])) ? ' on' : '';
            return '<button type="button" class="mcm-shop-sort-btn' + on + '" data-sort="' + it[0] + '">' + it[1] + '</button>';
          }).join('') +
        '</div>'
      : '';
    /* 金刚区：位置在轮播之后、排序栏之前（与原生 App 的模块顺序一致）；
       开关走 shopModules 的 nav 键，数据源为插件下发的 circleData.shopNav。 */
    var navHtml = shopCatsHtml();
    el.innerHTML = searchRow + bannerHtml + navHtml + filterRow + sortBar + '<div class="mcm-list-host"></div><div class="mcm-list-foot"></div>';
    destroyCtrl('shop');

    /* 搜索条：打开已存在的站内搜索弹层，并按商城范围出结果（type=shop）。
       弹层与结果页都是现成能力，这里只是带一个 scope 进去，不新做搜索页。 */
    var searchBtn = qs('#mcmShopSearchBtn', el);
    if (searchBtn) searchBtn.addEventListener('click', function () { openSearchModal('shop'); });
    /* 购物车入口：进已存在的购物车页（不重写购物车页）。
       购物车页用 isLogged() 判登录，而 userData 只有打开过「我的」页才有值；
       这里先取一次用户信息补上登录态，避免「已登录却弹登录框」的假入口。 */
    var cartBtn = qs('#mcmShopCartBtn', el);
    if (cartBtn) cartBtn.addEventListener('click', function () {
      if (isLogged()) { openCartPage(); return; }
      api(ACTIONS.user, {}).then(function (res) {
        if (res && res.code === 200 && res.data) userData = res.data;
        if (isLogged()) openCartPage(); else openLoginModal();
      }).catch(function () { openLoginModal(); });
    });
    /* 筛选胶囊：打开底部弹层 */
    var filterBtn = qs('#mcmShopFilterChip', el);
    if (filterBtn) filterBtn.addEventListener('click', function () { openShopFilterSheet(); });
    /* 购物车角标：每次进商城页都重新拉一次 */
    refreshShopCartBadge();

    /* 轮播：自动播放 + 手势 + 点击跳转 + 裂图兜底 */
    if (slides.length > 1) {
      (function () {
        var box = qs('#mcmShopBanner', el);
        if (!box) return;
        var track = qs('.mcm-shop-banner-track', box);
        var dots = qsa('.mcm-shop-banner-dot', box);
        var idx = 0, timer = null;
        var go = function (i) {
          idx = (i + slides.length) % slides.length;
          track.style.transform = 'translateX(-' + idx * 100 + '%)';
          dots.forEach(function (d, k) { d.classList.toggle('active', k === idx); });
        };
        var start = function () { clearInterval(timer); timer = setInterval(function () { if (!el.hidden) go(idx + 1); }, 4000); };
        start();
        var sx = 0;
        box.addEventListener('touchstart', function (e) { sx = e.touches[0].clientX; clearInterval(timer); }, { passive: true });
        box.addEventListener('touchend', function (e) {
          var dx = e.changedTouches[0].clientX - sx;
          if (Math.abs(dx) > 40) go(idx + (dx < 0 ? 1 : -1));
          start();
        }, { passive: true });
      })();
    }
    /* 裂图兜底：单张失败隐藏该张；全部失败则整块移除，避免留一个空框 */
    qsa('.mcm-shop-banner-img', el).forEach(function (im) {
      im.addEventListener('error', function () {
        var item = im.closest('.mcm-shop-banner-item');
        if (item) item.classList.add('mcm-banner-broken');
        if (!qsa('.mcm-shop-banner-img:not(.mcm-banner-broken)', el).length) {
          var w = qs('#mcmShopBanner', el);
          if (w && w.parentNode) w.parentNode.removeChild(w);
        }
      });
    });
    var shopBannerBox = qs('#mcmShopBanner', el);
    if (shopBannerBox) {
      shopBannerBox.addEventListener('click', function (e) {
        var it = e.target.closest('.mcm-shop-banner-item');
        if (!it) return;
        var u = it.getAttribute('data-url');
        if (u) window.location.href = withClean(u);
      });
    }

    /* 排序切换（后台显式关闭 sort 模块时排序栏不渲染，这里要容错） */
    var sortBox = qs('#mcmShopSort', el);
    if (sortBox) sortBox.addEventListener('click', function (ev) {
      var b = ev.target.closest('.mcm-shop-sort-btn');
      if (!b) return;
      shopSort = b.getAttribute('data-sort') || '';
      qsa('.mcm-shop-sort-btn', el).forEach(function (x) { x.classList.remove('on'); });
      b.classList.add('on');
      /* 排序变化 → 金刚区选中态同步（选中「销量」时金刚区「热卖榜」要跟着亮） */
      refreshShopNav();
      if (shopCtrl) shopCtrl.reload();
    });

    shopCtrl = mountCtrl('shop', function () {
      return ListController(el, {
        emptyText: '商城暂无商品',
        /* 按「分类 + 排序」缓存：切回看过的组合直接出内容 */
        cacheKey: function () {
          /* 缓存按「分类 + 排序」分组：换了筛选条件必须换 key，否则会命中旧条件的列表。
             无筛选时保持原 key（'shop:分类:排序'），启动预取（prefetchChannels）还能命中。 */
          var k = 'shop:' + (shopCatId || 0) + ':' + (shopSort || 'all');
          if (shopFilter.min || shopFilter.max || shopFilter.stock) {
            k += ':' + (shopFilter.min || '') + '-' + (shopFilter.max || '') + '-' + (shopFilter.stock ? '1' : '0');
          }
          return k;
        },
        request: function (page) {
          /* 【API】get_list type=shop：子比商城商品 */
          /* 排序直接传子比的 key：date / views / favorite_count / score / sales_volume */
          /* 价格区间 / 只看有货：插件 get_list 已支持 min_price / max_price / in_stock
             （trait-ajax-content.php:35、:56-58），PHP 层过滤见 class-mcp-ajax.php:344-354 */
          var req = { page: page, per_page: 10, type: 'shop', tax: shopCatId || '', sort: shopSort || '' };
          if (shopFilter.min) req.min_price = shopFilter.min;
          if (shopFilter.max) req.max_price = shopFilter.max;
          if (shopFilter.stock) req.in_stock = 1;
          return api(ACTIONS.list, req);
        },
        render: function (rows) {
          /* 统一走 shopGridHtml（之前这里内联了旧模板，导致商品卡增强不生效） */
          if (!rows.length) return stateHtml('empty', '商城暂无商品');
          return shopGridHtml(rows);
        },
        onOpen: function (item) { if (item && item.id) openReader(item.id); }
      });
    });

    if (tabsEl && !tabsEl.__mcmShopBound) {
      tabsEl.__mcmShopBound = true;
      tabsEl.addEventListener('click', function (e) {
        var t = e.target.closest('.mcm-tabnav-item');
        if (!t) return;
        shopCatId = parseInt(t.getAttribute('data-tax'), 10) || 0;
        qsa('#mcmShopTabs .mcm-tabnav-item').forEach(function (x) { x.classList.remove('active'); });
        t.classList.add('active');
        /* 筛选行标题跟随当前分类（分类唯一入口是顶栏 Tab） */
        var ft = qs('#mcmShopFilterTitle', el);
        if (ft) ft.textContent = shopCatName();
        if (shopCtrl) shopCtrl.reload();
      });
    }
  }

  /* ================= 页面：板块详情 ================= */
  /* 板块排序 Tab：只保留后端真正支持的排序（latest/comment/views），
     不再摆「置顶/推荐/精选/获赞」这类点了却拉同一份数据的假 Tab。 */
  var boardTabs = ['最新', '最热', '最多回复', '最多浏览'];
  var boardCtrl = null;
  var BOARD_SORTS = { '最新': 'latest', '最热': 'comment', '最多回复': 'comment', '最多浏览': 'views' };

  /* ============================================================
     版块页（参考葫芦侠社区的版块列表页，按「麦麦」品牌重做）
       版块头（图标 + 名称 + 热度/话题/帖子 + 参与头像）
       → 功能行（达人堂 | 签到）
       → 公告/置顶区（彩色标签，单行截断）
       → 子标签栏（横向滚动，选中带下划线）
       → 帖子卡片列表
     数据源：get_circles 的 boards（原始项）+ circles（合并项）。
     字段缺失一律优雅降级：没有热度就不显示热度，没有头像就不显示头像行，
     没有子分类就退回排序 Tab，公告/置顶一条都没有就整块不渲染 —— 绝不渲染空壳。
     ============================================================ */
  var boardState = null;   /* 当前版块页运行态：meta / info / subs / 当前子标签 */

  /* boards 里找原始项：先按 id，再按 src + tax */
  function boardRaw(circleId, meta) {
    var list = (circleData && circleData.boards) || [];
    var i, b;
    for (i = 0; i < list.length; i++) { if (String(list[i].id) === String(circleId)) return list[i]; }
    for (i = 0; i < list.length; i++) {
      b = list[i];
      if (String(b.src || '') === String(meta.src || '') && String(b.tax || b.cat_id || 0) === String(meta.tax || 0)) return b;
    }
    return null;
  }
  /* 版块补充信息：circles 合并项打底，boards 原始项覆盖 */
  function boardInfo(circleId, meta) {
    var found = null;
    var all = ((circleData && circleData.circles) || []).concat((circleData && circleData.boards) || []);
    for (var i = 0; i < all.length; i++) { if (String(all[i].id) === String(circleId)) { found = all[i]; break; } }
    var raw = boardRaw(circleId, meta);
    var info = {};
    var k;
    for (k in found) { if (Object.prototype.hasOwnProperty.call(found, k)) info[k] = found[k]; }
    for (k in raw) { if (Object.prototype.hasOwnProperty.call(raw, k)) info[k] = raw[k]; }
    info._found = found;
    return info;
  }
  /* 参与用户头像：兼容字符串数组与对象数组 */
  function boardAvatars(info) {
    var raw = info.avatars || info.users || info.members || info.user_avatars || [];
    var out = [];
    if (!raw || !raw.length) return out;
    for (var i = 0; i < raw.length; i++) {
      var it = raw[i];
      var url = (typeof it === 'string') ? it : (it && (it.avatar || it.url || it.src || it.img)) || '';
      if (url) out.push({ url: url, name: (it && it.name) || '' });
    }
    return out;
  }
  /* 子分类：兼容字符串数组与对象数组；返回 {key,name,tax,param,value} */
  function boardSubs(info) {
    var raw = info.subs || info.sub_cats || info.subcats || info.children || info.sub_tags || info.tags || [];
    var out = [];
    if (!raw || !raw.length) return out;
    for (var i = 0; i < raw.length; i++) {
      var s = raw[i];
      if (!s) continue;
      var isStr = (typeof s === 'string');
      var name = isStr ? s : (s.name || s.title || '');
      if (!name) continue;
      out.push({
        key: isStr ? String(i) : String(s.id || s.key || s.tax || i),
        name: name,
        tax: isStr ? null : (s.tax !== undefined ? s.tax : (s.cat_id !== undefined ? s.cat_id : null)),
        param: isStr ? '' : (s.param || ''),
        value: isStr ? '' : (s.value !== undefined ? s.value : '')
      });
    }
    return out;
  }
  /* 版块头 */
  function boardHeadHtml(meta, info, avatars, needBack) {
    var stat = function (label, val, id) {
      if (val === null || val === undefined || val === '') return '';
      return '<span class="mcm-board-stat"><i>' + label + '</i><b' + (id ? ' id="' + id + '"' : '') + '>' + esc(fmtCount(val)) + '</b></span>';
    };
    var stats = stat('热度', info.heat) + stat('话题', info.topics) + stat('帖子', info.posts, 'mcmBoardPosts');
    var h = '<div class="mcm-board-head' + (needBack ? ' has-back' : '') + '">';
    /* 顶栏（主代理负责）里已经有返回箭头时不再重复画一个 */
    if (needBack) {
      h += '<button class="mcm-board-back" data-back="1" aria-label="返回"><svg viewBox="0 0 24 24" class="mcm-svg"><polyline points="15 5 8 12 15 19" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg></button>';
    }
    h += '<div class="mcm-board-head-main">' +
      '<span class="mcm-board-icon" style="background:' + esc(meta.color || 'var(--mcm-brand-soft)') + '">' + MCM_ICON.resolve(meta.icon, 26) + '</span>' +
      '<div class="mcm-board-head-txt">' +
        '<div class="mcm-board-name">' + esc(meta.name) + '</div>' +
        (meta.desc ? '<div class="mcm-board-desc">' + esc(meta.desc) + '</div>' : '') +
        '<div class="mcm-board-stats" id="mcmBoardStats">' + stats + '</div>' +
      '</div>' +
    '</div>';
    /* 论坛版块才有关注（作品分类不是可关注对象） */
    if (meta && meta.src === 'forum') {
      h += '<button type="button" class="mcm-board-follow" data-bfollow="' + esc(meta.id || meta.tax || '') + '">+ 关注</button>';
    }
    h += '<div class="mcm-board-users" id="mcmBoardUsers"' + (avatars.length ? '' : ' hidden') + '>' +
      avatars.slice(0, 4).map(function (u) {
        return '<img class="mcm-board-user mcm-lazy" data-src="' + esc(u.url) + '" data-name="' + esc(u.name) + '" alt="">';
      }).join('') + '</div>';
    return h + '</div>';
  }
  /* 功能行：达人堂 | 签到 */
  function boardToolsHtml() {
    return '<div class="mcm-board-tools">' +
      '<button type="button" class="mcm-board-tool" data-tool="talent">' +
        '<span class="mcm-board-tool-ic talent">' + MCM_ICON.star(16) + '</span>' +
        '<span class="mcm-board-tool-tx">达人堂</span></button>' +
      '<i class="mcm-board-tool-split" aria-hidden="true"></i>' +
      '<button type="button" class="mcm-board-tool" data-tool="checkin">' +
        '<span class="mcm-board-tool-ic checkin">' + MCM_ICON.clock(16) + '</span>' +
        '<span class="mcm-board-tool-tx">签到</span></button>' +
    '</div>';
  }
  /* 公告/置顶区：站点公告（get_circles.notice）+ 带置顶/公告标记的帖子；一条都没有就不渲染 */
  function boardPinsHtml(rows, notice) {
    var pins = [];
    if (notice && notice.text) pins.push({ kind: 'notice', title: notice.text, id: '', url: notice.url || '' });
    (rows || []).forEach(function (r) {
      var k = rowPinKind(r);
      if (k) pins.push({ kind: k, title: r.title || '', id: r.id, url: '' });
    });
    if (!pins.length) return '';
    return '<div class="mcm-board-pins">' + pins.map(function (p) {
      var attrs = p.id ? ' data-post-id="' + esc(p.id) + '"' : (p.url ? ' data-url="' + esc(p.url) + '"' : '');
      return '<div class="mcm-board-pin' + (p.id || p.url ? ' is-link' : '') + '"' + attrs + '>' +
        '<span class="mcm-pin-tag ' + p.kind + '">' + (p.kind === 'notice' ? '公告' : '置顶') + '</span>' +
        '<span class="mcm-board-pin-title">' + esc(p.title) + '</span>' +
      '</div>';
    }).join('') + '</div>';
  }
  /* 子标签栏（横向滚动 + 选中下划线） */
  /* 排序栏：始终渲染，与子分类栏并存 */
  function boardSortsHtml(sorts, activeKey) {
    return '<div class="mcm-board-subs mcm-board-sorts" id="mcmBoardSorts">' + sorts.map(function (s) {
      /* 同时带 mcm-board-tab 类：兼容旧样式与既有选择器 */
      return '<button type="button" class="mcm-board-sub mcm-board-tab' + (String(s.key) === String(activeKey) ? ' active' : '') + '"'
        + ' data-sort-key="' + esc(s.key) + '" data-sort="' + esc(s.sort || '') + '">' + esc(s.name) + '</button>';
    }).join('') + '</div>';
  }

  function boardSubsHtml(subs, activeKey) {
    return '<div class="mcm-board-subs" id="mcmBoardSubs">' + subs.map(function (s) {
      return '<button type="button" class="mcm-board-sub' + (String(s.key) === String(activeKey) ? ' active' : '') +
        '" data-sub="' + esc(s.key) + '">' + esc(s.name) + '</button>';
    }).join('') + '</div>';
  }
  /* 版块头随数据回填：帖子数用列表 total；boards 没给头像时用首屏作者头像顶上 */
  function syncBoardHead(items, total) {
    var el = qs('#mcmPageBoard');
    var st = boardState;
    if (!el || !st) return;
    var box = qs('#mcmBoardStats', el);
    /* 帖子数：boards 的 count 优先（版块真实总量），没有才用列表 total（当前子标签下的条数） */
    var posts = st.info.posts;
    if (posts === null || posts === undefined) {
      posts = (total !== null && total !== undefined && isFinite(Number(total)) && Number(total) > 0) ? Number(total) : null;
    }
    if (box && posts !== null && posts !== undefined) {
      var node = qs('#mcmBoardPosts', box);
      if (!node) {
        box.insertAdjacentHTML('beforeend', '<span class="mcm-board-stat"><i>帖子</i><b id="mcmBoardPosts"></b></span>');
        node = qs('#mcmBoardPosts', box);
      }
      if (node) node.textContent = fmtCount(posts);
    }
    if (!st.avatarsFromApi && !st.avatarsDone && items && items.length) {
      var seen = {}, list = [];
      for (var i = 0; i < items.length && list.length < 4; i++) {
        var r = items[i], u = r && r.avatar;
        if (!u || seen[u]) continue;
        seen[u] = 1; list.push({ url: u, name: r.user || '' });
      }
      if (list.length) {
        var host = qs('#mcmBoardUsers', el);
        if (host) {
          host.innerHTML = list.map(function (x) {
            return '<img class="mcm-board-user mcm-lazy" data-src="' + esc(x.url) + '" data-name="' + esc(x.name) + '" alt="">';
          }).join('');
          host.hidden = false;
          bindLazy(host);
          st.avatarsDone = true;
        }
      }
    }
  }

  function openBoard(circleId, circleUrl, catId, src) {
    var el = qs('#mcmPageBoard');
    /* 【API】板块详情信息：circles / boards 带出名称、图标、颜色与扩展字段 */
    var meta = { id: circleId, name: '板块', icon: 'grid', color: '', desc: '', src: src || 'cat', tax: 0, url: circleUrl || '' };
    var info = boardInfo(circleId, meta);
    var found = info._found;
    if (found) {
      meta.name = found.name || meta.name;
      meta.icon = found.icon || meta.icon;
      meta.src  = found.src || src || 'cat';
      meta.tax  = parseInt(found.tax || found.cat_id || catId || 0, 10) || 0;
      meta.color = found.color || '';
      meta.desc = info.desc || found.desc || '';
      meta.url = found.url || meta.url;
    }
    info.heat   = pickNum(info, ['heat', 'hot', 'heat_num', 'heat_count', 'hot_num']);
    info.topics = pickNum(info, ['topics', 'topic_count', 'topic_num', 'topicCount']);
    info.posts  = pickNum(info, ['count', 'posts', 'post_count', 'post_num']);
    if (info.posts !== null && !(info.posts > 0)) info.posts = null;   /* 0 视为未提供，改用列表 total */
    var avatars = boardAvatars(info);
    /* 子标签：有子分类就显示子分类（首项「全部」），否则退回排序 Tab —— 同一位置、同一形态 */
    /* 子分类与排序是两个独立维度，必须并存。
       【问题】旧实现「有子分类就完全不渲染排序」，导致有子分类的版块无法排序。
       现在：子分类栏（有才显示）+ 排序栏（始终显示）分开渲染。 */
    var subs = boardSubs(info);
    if (subs.length) {
      subs.unshift({ key: '__all', name: '全部', tax: meta.tax, param: '', value: '' });
    }
    var sorts = boardTabs.map(function (t) {
      return { key: 'sort_' + t, name: t, tax: null, sort: BOARD_SORTS[t], param: '', value: '', isSort: true };
    });
    boardState = {
      meta: meta, info: info, subs: subs, sorts: sorts,
      sub: subs.length ? subs[0] : null, sort: sorts[0],
      avatarsFromApi: avatars.length > 0, avatarsDone: false
    };
    /* 顶栏已有返回入口就不再重复画浮钮 */
    var hdr = qs('.mcm-header-page[data-header="board"]');
    var needBack = !(hdr && hdr.querySelector('[data-back], [aria-label*="返回"], .mcm-header-back, [data-jump="back"]'));
    var notice = (circleData && circleData.notice && circleData.notice.text) ? circleData.notice : null;
    /* 分类板块 → type=post + tax=分类ID；论坛版块 → type=forum + tax=plate_id（后端按 plate_id meta 过滤） */
    var listType = (meta.src === 'forum') ? 'forum' : ((meta.src === 'shop') ? 'shop' : 'post');

    el.innerHTML = boardHeadHtml(meta, info, avatars, needBack) + boardToolsHtml()
      + (subs.length ? boardSubsHtml(subs, subs[0].key) : '')
      + boardSortsHtml(sorts, sorts[0].key);
    bindLazy(el);
    // 重建板块页：先移除上一任控制器的列表/页脚容器，防止反复进出累积 DOM
    qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
    boardCtrl = mountCtrl('board', function () { return ListController(el, {
      emptyText: '该板块暂无帖子',
      request: function (page) {
        var sub = (boardState && boardState.sub) || {};
        var srt = (boardState && boardState.sort) || {};
        /* 【API】get_list：tax=板块真实分类 ID（circles 返回 cat_id）
           子分类决定 tax，排序栏决定 sort —— 两个维度独立生效 */
        var params = { page: page, per_page: 10, type: listType,
          tax: (sub.tax !== null && sub.tax !== undefined) ? sub.tax : (meta.tax || ''),
          sort: srt.sort || '' };
        if (sub.param) params[sub.param] = sub.value;   /* 子分类自带参数名时透传 */
        return api(ACTIONS.list, params);
      },
      render: function (items) {
        syncBoardHead(items, null);
        var pinned = [], rest = [];
        items.forEach(function (r) { (rowPinKind(r) ? pinned : rest).push(r); });
        var h = boardPinsHtml(pinned, notice);
        if (rest.length) {
          h += (listType === 'forum') ? forumListHtml(rest, { inBoard: true })
            : (listType === 'shop' ? shopGridHtml(rest) : waterfallHtml(rest));
        }
        return h || stateHtml('empty', '该板块暂无帖子');
      },
      cacheKey: function () { return 'board:' + circleId + ':' + ((boardState && boardState.sub && boardState.sub.key) || ''); },
      onLoaded: function (res) { syncBoardHead(res.data, res.total); },
      onOpen: function (item) { openReader(item.id); }
    }); });
    /* 事件委托 + 幂等标记：反复打开板块页不累积监听器 */
    if (!el.__mcmBoardBound) {
      el.__mcmBoardBound = true;
      el.addEventListener('click', function (e) {
        var s = e.target.closest('.mcm-board-sub');
        if (s) {
          var st = boardState;
          if (!st) return;
          /* 排序栏：只改 sort，不动子分类 */
          var sortKey = s.getAttribute('data-sort-key');
          if (sortKey) {
            if (st.sort && String(st.sort.key) === String(sortKey)) return;
            for (var j = 0; j < st.sorts.length; j++) {
              if (String(st.sorts[j].key) === String(sortKey)) { st.sort = st.sorts[j]; break; }
            }
            qsa('#mcmBoardSorts .mcm-board-sub', el).forEach(function (x) { x.classList.toggle('active', x === s); });
            if (boardCtrl) boardCtrl.reload();
            return;
          }
          /* 子分类栏：只改 tax/param，不动排序 */
          var key = s.getAttribute('data-sub');
          if (String(st.sub && st.sub.key) === String(key)) return;
          for (var i = 0; i < st.subs.length; i++) {
            if (String(st.subs[i].key) === String(key)) { st.sub = st.subs[i]; break; }
          }
          qsa('#mcmBoardSubs .mcm-board-sub', el).forEach(function (x) { x.classList.toggle('active', x === s); });
          if (boardCtrl) boardCtrl.reload();
          return;
        }
        var tool = e.target.closest('.mcm-board-tool');
        if (tool) {
          /* 【API】checkin：走子比原生签到；达人堂暂无后端，给可见反馈 */
          if (tool.getAttribute('data-tool') === 'checkin') doCheckin();
          else toast('达人堂即将开放');
          return;
        }
        var pin = e.target.closest('.mcm-board-pin');
        if (pin) {
          var pid = pin.getAttribute('data-post-id');
          if (pid) { openReader(pid); return; }
          var u = pin.getAttribute('data-url');
          if (u) { window.location.href = withClean(u); return; }
          toast('公告暂无详情链接');
        }
      });
    }
    showPage('board');
  }

  /* ================= 页面：帖子阅读器（App 内渲染正文，不跳网页） ================= */
  var readerData = null;

  /* 顶栏一次性绑定（修「关注」状态反转）
   * #mcmReaderFollow / #mcmReaderShare / #mcmReaderPeer / #mcmReaderEdit
   * 都是模板里的静态 DOM；每次 openReader() 都 addEventListener 会让监听器
   * 累积，偶数次打开后 classList.toggle('on') 相互抵消 → 关注按钮无反应。
   * 方案：统一委托到顶栏容器 .mcm-header-reader，用 data-role 区分，打标记保证只绑一次。 */
  function bindReaderTopbarOnce() {
    var bar = qs('.mcm-header-reader');
    if (!bar) return;   /* 元素不存在时直接返回，避免 null.addEventListener 中断整个阅读器渲染 */
    if (!bar || bar.dataset.bound === '1') return;
    bar.dataset.bound = '1';
    bar.addEventListener('click', function (e) {
      var followBtn = e.target.closest('#mcmReaderFollow');
      if (followBtn) {
        if (!isLogged()) { openLoginModal(); return; }
        if (followBtn.dataset.busy) return;
        followBtn.dataset.busy = '1';
        /* 【API】follow_user：写子比 follow-user/followed-user + 触发 do_action('follow-user') */
        apiWrite(ACTIONS.follow, { id: readerData.author_id }).then(function (res) {
          if (res.code === 200 && res.data) {
            followBtn.classList.toggle('on', !!res.data.following);
            followBtn.textContent = res.data.following ? '已关注' : '关注';
            toast(res.data.following ? '关注成功' : '已取消关注');
          } else { toast(res.msg || '操作失败'); }
        }).catch(function () { toast('网络异常'); }).then(function () { delete followBtn.dataset.busy; });
        return;
      }
      if (e.target.closest('#mcmReaderShare')) { openReaderMore(); return; }
      var ed = e.target.closest('#mcmReaderEdit');
      if (ed && !ed.hidden) { if (readerData) openPublish(readerData); return; }
      if (e.target.closest('.mcm-reader-peer-avatar, .mcm-reader-peer-name')) {
        if (readerData && readerData.author_id) openAuthorPage({ id: readerData.author_id });
      }
    });
  }

  /* 调试钩子：?mcm_page= 之类之外，允许 console/自动化直接打开帖子（不影响正常逻辑） */
  function openReader(postId) {
    var el = qs('#mcmPageReader');
    el.innerHTML = stateHtml('loading');
    showPage('reader');
    /* 【API】get_post：插件返回正文 HTML/作者/互动数 */
    api(ACTIONS.post, { id: postId }).then(function (res) {
      if (res.code !== 200) {
        el.innerHTML = stateHtml('error', res.msg || '加载失败');
        return;
      }
      readerData = res.data;
      /* 正文白名单化：仅去掉 script/style（后端已过滤），保留图片/标题/引用/链接 */
      var box = document.createElement('div');
      box.innerHTML = (readerData.content || '')
        + voteHtml(readerData)
        + (modOn('score') ? scoreBarHtml(readerData) : '')
        + (modOn('attachment') ? attachmentsHtml(readerData.attachments) : '');
      /* 正文标题够多就挂目录 */
      try { if (modOn('toc')) mountToc(tocFromContent(box)); } catch (e0) { }
      /* 商品额外加载优惠活动 */
      var shopId = readerData.shop ? readerData.id : (readerData.type === 'shop_product' ? readerData.id : 0);
      if (shopId) {
        api(ACTIONS.getDiscounts, { id: shopId }).then(function (r2) {
          var ds = (r2 && r2.data && r2.data.items) || [];
          if (!ds.length) return;
          box.insertAdjacentHTML('beforeend', discountsHtml(ds));
        }).catch(function () { });
      }
      qsa('script,style', box).forEach(function (n) { n.remove(); });
      qsa('iframe,img', box).forEach(function (n) {
        n.removeAttribute('width'); n.removeAttribute('height');
        n.removeAttribute('loading'); n.setAttribute('loading', 'lazy');
      });
      qsa('table', box).forEach(function (t) { /* 表格横滚容器，防撑破版面 */
        var w = document.createElement('div');
        w.className = 'mcm-table-wrap';
        t.parentNode.insertBefore(w, t);
        w.appendChild(t);
      });
      /* 顶栏作者信息（对齐真实 App） */
      var av = qs('#mcmReaderAvatar');
      if (readerData.avatar) { av.src = readerData.avatar; av.setAttribute('data-name', readerData.user || ''); av.onerror = function () { window.__mcmAvatarFallback && window.__mcmAvatarFallback(this); }; av.style.display = ''; }
      else av.style.display = 'none';
      qs('#mcmReaderName').textContent = readerData.user || '作者';
      /* 顶栏按钮：只绑定一次（静态 DOM，重复 addEventListener 会让「关注」状态反转） */
      bindReaderTopbarOnce();

      el.innerHTML =
        '<div class="mcm-reader">' +
          /* 商品：多图横滑相册（小红书式），普通文章仍用单封面 */
          (readerData.shop && readerData.shop.gallery && readerData.shop.gallery.length
            ? '<div class="mcm-pg" id="mcmPg"><div class="mcm-pg-track">' +
                readerData.shop.gallery.map(function (g, gi) {
                  return '<div class="mcm-pg-item"><img src="' + esc(g) + '" alt=""></div>';
                }).join('') +
              '</div>' +
              (readerData.shop.gallery.length > 1
                ? '<div class="mcm-pg-idx" id="mcmPgIdx">1/' + readerData.shop.gallery.length + '</div>'
                : '') +
              '</div>'
            : (readerData.cover ? '<img class="mcm-reader-cover" src="' + esc(readerData.cover) + '" alt="">' : '')) +
          '<div class="mcm-reader-head">' +
            /* 论坛帖：版块面包屑 + 类型/精华标识（普通文章不显示） */
            (readerData.forum ? (
              '<div class="mcm-forum-crumb">' +
                (readerData.forum.plate_name ? '<span class="mcm-forum-plate" data-plate="' + esc(readerData.forum.plate_id) + '">' + esc(readerData.forum.plate_name) + '</span>' : '') +
                (readerData.forum.bbs_type === 'question' ? '<span class="mcm-forum-tag q">问答</span>' : '') +
                (readerData.forum.bbs_type === 'vote' ? '<span class="mcm-forum-tag v">投票</span>' : '') +
                (readerData.forum.essence ? '<span class="mcm-forum-tag e">精华</span>' : '') +
              '</div>'
            ) : '') +
            '<h1 class="mcm-reader-title">' + esc(readerData.title) + '</h1>' +
            /* 商品：价格区（实付价 + 划线原价 + 销量/库存） */
            (readerData.shop ? (function (sh) {
              var unit = sh.unit === 'points' ? '积分' : '￥';
              var h = '<div class="mcm-shop-price-box">';
              h += '<span class="mcm-shop-now">' + unit + esc(sh.price) + '</span>';
              if (sh.origin_price) h += '<span class="mcm-shop-origin">' + unit + esc(sh.origin_price) + '</span>';
              h += '<span class="mcm-shop-sales-txt">' + (sh.sales || 0) + ' 人已买</span>';
              if (sh.stock >= 0) h += '<span class="mcm-shop-stock">库存 ' + sh.stock + '</span>';
              h += '</div>';
              if (sh.specs && sh.specs.length) {
                h += '<div class="mcm-shop-specs">' + sh.specs.map(function (sp) {
                  return '<span class="mcm-shop-spec">' + esc(sp.name) + (sp.stock >= 0 ? '（' + sp.stock + '）' : '') + '</span>';
                }).join('') + '</div>';
              }
              return h;
            })(readerData.shop) : '') +
            '<div class="mcm-reader-meta">' +
              '<span class="mcm-reader-time">' + esc(readerData.time) + ' · ' + esc(readerData.views || 0) + ' 阅读</span>' +
            '</div>' +
          '</div>' +
          '<div class="mcm-reader-content" id="mcmReaderContent"></div>' +
        '</div>' +
        '<div class="mcm-reader-bar">' +
          '<div class="mcm-reader-input">' +
            '<span class="mcm-reader-input-ph" id="mcmReaderInputPh">' + MCM_ICON.edit(16) + ' 说点什么…</span>' +
            '<button class="mcm-reader-send" id="mcmReaderSend" hidden>发送</button>' +
          '</div>' +
          '<div class="mcm-reader-actions' + (readerData.shop ? ' shop' : '') + '">' +
            /* 商品页只保留收藏（点赞/评论在商品场景意义不大，也避免底部过挤） */
            (readerData.shop ? '' : '<button class="mcm-reader-act" id="mcmReaderLike">' + MCM_ICON.heart(22) + '<i>' + (readerData.likes || 0) + '</i></button>') +
            '<button class="mcm-reader-act" id="mcmReaderFav">' + MCM_ICON.star(22) + '<i>' + (readerData.fav || 0) + '</i></button>' +
            (readerData.shop ? '' : '<button class="mcm-reader-act" id="mcmReaderCmt">' + MCM_ICON.comment(22) + '<i>' + (readerData.comments || 0) + '</i></button>') +
            (readerData.shop ? '<div class="mcm-shop-bar">' +
              '<button class="mcm-shop-bar-btn" id="mcmShopCart">加入购物车</button>' +
              '<button class="mcm-shop-bar-btn primary" id="mcmShopBuy">立即购买</button>' +
            '</div>' : '') +
          '</div>' +
        '</div>';
      var contentHost = qs('#mcmReaderContent');
      contentHost.appendChild(box);
      renderReaderBody(box);
      var like = qs('#mcmReaderLike');
      if (like) like.addEventListener('click', function () {
        if (!isLogged()) { openLoginModal(); return; }
        var nEl = like.querySelector('i');
        like.classList.toggle('liked'); /* 乐观更新 */
        nEl.textContent = (parseInt(nEl.textContent, 10) || 0) + (like.classList.contains('liked') ? 1 : -1);
        toast(like.classList.contains('liked') ? '已点赞' : '已取消点赞');
        /* 【API】like_post：服务端按用户元去重切换 like meta */
        apiWrite(ACTIONS.like, { id: readerData.id }).then(function (res) {
          if (res.code === 200) {
            like.classList.toggle('liked', !!res.data.liked);
            nEl.textContent = res.data.likes;
          } else {
            like.classList.toggle('liked');
            nEl.textContent = (parseInt(nEl.textContent, 10) || 0) + (like.classList.contains('liked') ? 1 : -1);
            toast(res.msg || '点赞失败');
          }
        }).catch(function () {
          like.classList.toggle('liked');
          nEl.textContent = (parseInt(nEl.textContent, 10) || 0) + (like.classList.contains('liked') ? 1 : -1);
          toast('网络异常');
        });
      });
      /* 顶栏「作者头像/昵称」与「编辑」入口统一由 bindReaderTopbarOnce() 委托处理 */
      /* 可编辑 → 顶栏显示编辑入口（发布与编辑是两种操作，分开） */
      var ed = qs('#mcmReaderEdit');
      if (ed) { ed.hidden = !readerData.can_edit; }
      /* 商品页没有评论按钮，绑定前必须判空（否则 null.addEventListener 抛错，
         导致整个阅读器渲染中断、显示「网络异常」） */
      var cmtBtn = qs('#mcmReaderCmt');
      if (cmtBtn) cmtBtn.addEventListener('click', function () { toggleReaderComments(); });
      /* 分享按钮在顶栏（见上方绑定） */
      /* 底部评论输入行：点击展开输入框，发送走 add_comment */
      var inputBar = qs('.mcm-reader-input');
      var ph = qs('#mcmReaderInputPh');
      var sendBtn = qs('#mcmReaderSend');
      var real = null;
      /* 输入栏可能不存在（商品页/精简布局），必须判空，否则 null.addEventListener
         会让整个阅读器渲染中断并显示「网络异常」 */
      if (inputBar && ph && sendBtn) inputBar.addEventListener('click', function () {
        if (real) { real.focus(); return; }
        if (!isLogged()) { openLoginModal(); return; }
        real = document.createElement('input');
        real.className = 'mcm-reader-input-real';
        real.placeholder = '说点什么…';
        ph.style.display = 'none';
        inputBar.insertBefore(real, sendBtn);
        sendBtn.hidden = false;
        real.addEventListener('input', function () { sendBtn.disabled = !real.value.trim(); });
        real.addEventListener('keydown', function (ev) {
          if (ev.key === 'Enter') { ev.preventDefault(); doSend(); }
        });
        real.focus();
      });
      var doSend = function () {
        if (!real || !real.value.trim()) return;
        var text = real.value.trim();
        sendBtn.disabled = true;
        apiWrite(ACTIONS.addComment, { id: readerData.id, content: text, parent: replyTo ? replyTo.id : 0 }).then(function (res) {
          if (res.code === 200) {
            toast('评论成功');
            real.value = ''; sendBtn.hidden = true; ph.style.display = '';
            replyTo = null;
            /* 子比原生「评论可见」：正文含 reply-show 时必须重新加载正文才会解锁隐藏内容
               （对齐子比 comment.js：评论成功 → 重新加载） */
            var needReload = !!qs('#mcmReaderContent [reply-show]');
            if (needReload) {
              toast('评论成功，正在解锁隐藏内容…');
              reloadReaderContent();
            } else {
              renderReaderComments();
            }
          } else { toast(res.msg || '评论失败'); }
        }).catch(function () { toast('网络异常'); }).then(function () { sendBtn.disabled = false; });
      };
      if (sendBtn) sendBtn.addEventListener('click', doSend);

      var fav = qs('#mcmReaderFav');
      if (fav) fav.addEventListener('click', function () {
        if (!isLogged()) { openLoginModal(); return; }
        if (fav.dataset.busy) return;
        fav.dataset.busy = '1';
        /* 【API】favorite_post：写子比 favorite-posts + 触发 do_action('favorite-posts') */
        apiWrite(ACTIONS.favorite, { id: readerData.id }).then(function (res) {
          if (res.code === 200 && res.data) {
            fav.classList.toggle('liked', !!res.data.faved);
            var n = fav.querySelector('i');
            if (n) n.textContent = res.data.count;
            toast(res.data.faved ? '已收藏' : '已取消收藏');
          } else { toast(res.msg || '操作失败'); }
        }).catch(function () { toast('网络异常'); }).then(function () { delete fav.dataset.busy; });
      });
      renderReaderComments();   // 评论区常驻，打开即加载
      /* 正文为空：只给提示，不再提供「跳网页」按钮（H5 内闭环，不把用户送出应用） */
      if (!String(readerData.content || '').replace(/<[^>]*>/g, '').trim()) {
        qs('#mcmReaderContent').insertAdjacentHTML('beforeend',
          '<div class="mcm-empty">正文为空，可能是付费或需登录后查看</div>');
      }
    }).catch(function (err) {
      /* 暴露真实原因，便于定位（渲染错误也会走这里） */
      if (window.console && console.warn) console.warn('[mcm] reader failed: ' + (err && err.stack ? err.stack : err));
      el.innerHTML = skeletonHtml();     /* 骨架屏，不显示错误 */
      if (!window.__mcmReaderRetrying) {
        window.__mcmReaderRetrying = true;
        retryUntil(function () { window.__mcmReaderRetrying = false; openReader(postId); }, 600);
      }
    });
  }
  qs('#mcmReaderBack') && qs('#mcmReaderBack').addEventListener('click', function () { history.back(); });

  /* 商品相册：横滑时更新「1/N」索引 */
  document.addEventListener('scroll', function (e) {
    var pg = e.target && e.target.closest ? e.target.closest('#mcmPg .mcm-pg-track') : null;
    if (!pg) return;
    var idxEl = qs('#mcmPgIdx');
    if (!idxEl) return;
    var n = pg.children.length || 1;
    var cur = Math.round(pg.scrollLeft / (pg.clientWidth || 1)) + 1;
    idxEl.textContent = Math.min(n, Math.max(1, cur)) + '/' + n;
  }, true);

  /* 商品优惠活动（主题 shop_discount）：只展示，抵扣由后端计算 */
  function discountsHtml(list) {
    if (!list || !list.length) return '';
    var usable = list.filter(function (d) { return d.valid; });
    var show = usable.length ? usable : list;
    return '<div class="mcm-disc">' +
      '<div class="mcm-disc-title">优惠活动</div>' +
      show.map(function (d) {
        var tag = { reduction: '满减', discount: '折扣', gift: '赠品' }[d.type] || '优惠';
        return '<div class="mcm-disc-item' + (d.valid ? '' : ' invalid') + '">' +
          '<span class="mcm-disc-tag">' + tag + '</span>' +
          '<span class="mcm-disc-nm">' + esc(d.name) + '</span>' +
          (d.desc ? '<span class="mcm-disc-desc">' + esc(d.desc) + '</span>' : '') +
          (d.valid ? '' : '<span class="mcm-disc-off">不可用</span>') +
        '</div>';
      }).join('') +
    '</div>';
  }

  /* ==============================================================
     分享海报：Canvas 本地绘制（封面 + 标题 + 二维码 + 站点名）
     二维码来自主题的 zib_get_qrcode_base64，不自己编码
     ============================================================== */
  function openPoster(postId) {
    api(ACTIONS.getPoster, { id: postId }).then(function (res) {
      if (!res || res.code !== 200 || !res.data) {
        toast((res && res.msg) || '海报数据加载失败'); return;
      }
      var d = res.data;
      var W = 640, H = 900;
      var cv = document.createElement('canvas');
      cv.width = W; cv.height = H;
      var ctx = cv.getContext('2d');

      var draw = function () {
        /* 背景 */
        ctx.fillStyle = '#ffffff';
        ctx.fillRect(0, 0, W, H);

        /* 封面区（有就画，没有画渐变） */
        var coverH = 420;
        if (coverImg && coverImg.width) {
          /* cover 裁剪填充 */
          var sw = coverImg.width, sh = coverImg.height;
          var scale = Math.max(W / sw, coverH / sh);
          var dw = sw * scale, dh = sh * scale;
          ctx.drawImage(coverImg, (W - dw) / 2, (coverH - dh) / 2, dw, dh);
        } else {
          var g = ctx.createLinearGradient(0, 0, W, coverH);
          /* 渐变跟随当前品牌色（原来硬写 #ff7a8a/#ff2442，后台改色后海报还是旧红） */
          /* 渐变两端改用「承载白字档」：原来的「品牌 60% + 白 40% → 品牌」是**亮→红**渐变，
             而站点名是 90% 半透明白字，压在亮端上只有 1.2:1（完全读不出来）。
             改成 承载档深端 → 承载档（#A5172B → #C01B32）后白字 ≥6:1，渐变仍跟随品牌色。 */
          g.addColorStop(0, window.MCM_BRAND_ON_WHITE_DEEP || '#A5172B');
          g.addColorStop(1, window.MCM_BRAND_ON_WHITE || '#C01B32');
          ctx.fillStyle = g;
          ctx.fillRect(0, 0, W, coverH);
          ctx.fillStyle = 'rgba(255,255,255,.9)';
          ctx.font = '600 30px -apple-system, sans-serif';
          ctx.textAlign = 'center';
          ctx.fillText(d.site || '', W / 2, coverH / 2);
        }

        /* 标题 */
        ctx.textAlign = 'left';
        ctx.fillStyle = '#1a1a1a';
        ctx.font = '700 34px -apple-system, "PingFang SC", sans-serif';
        wrapText(ctx, d.title || '', 40, coverH + 66, W - 80, 48, 3);

        /* 摘要 */
        if (d.desc) {
          ctx.fillStyle = '#8a8f98';
          ctx.font = '400 22px -apple-system, "PingFang SC", sans-serif';
          wrapText(ctx, d.desc, 40, coverH + 186, W - 80, 34, 2);
        }

        /* 分隔线 */
        ctx.strokeStyle = '#f0f1f4';
        ctx.lineWidth = 1;
        ctx.beginPath();
        ctx.moveTo(40, H - 200);
        ctx.lineTo(W - 40, H - 200);
        ctx.stroke();

        /* 底部：二维码 + 站点信息 */
        if (qrImg && qrImg.width) {
          ctx.drawImage(qrImg, 40, H - 176, 136, 136);
        } else {
          ctx.strokeStyle = '#e3e6ea';
          ctx.strokeRect(40, H - 176, 136, 136);
          ctx.fillStyle = '#c6cad0';
          ctx.font = '400 14px sans-serif';
          ctx.textAlign = 'center';
          ctx.fillText('二维码', 108, H - 100);
          ctx.textAlign = 'left';
        }

        ctx.fillStyle = '#1a1a1a';
        ctx.font = '600 24px -apple-system, "PingFang SC", sans-serif';
        ctx.fillText(d.site || '', 200, H - 120);
        ctx.fillStyle = '#9aa0a6';
        ctx.font = '400 20px -apple-system, "PingFang SC", sans-serif';
        ctx.fillText('长按识别二维码阅读全文', 200, H - 84);
        if (d.author) {
          ctx.fillText('作者 · ' + d.author, 200, H - 52);
        }

        showPoster(cv);
      };

      /* 图片加载（跨域图不能脏 canvas，失败就不画） */
      var pending = 0;
      var coverImg = null, qrImg = null;
      var done = function () { pending--; if (pending <= 0) draw(); };
      if (d.cover) {
        pending++;
        coverImg = new Image();
        coverImg.crossOrigin = 'anonymous';
        coverImg.onload = done;
        coverImg.onerror = function () { coverImg = null; done(); };
        coverImg.src = d.cover;
      }
      if (d.qrcode) {
        pending++;
        qrImg = new Image();
        qrImg.onload = done;
        qrImg.onerror = function () { qrImg = null; done(); };
        qrImg.src = d.qrcode;
      }
      if (pending === 0) draw();
    }).catch(function () { toast('网络异常'); });
  }

  /* 按宽度折行（最多 maxLines 行，超出加省略号） */
  function wrapText(ctx, text, x, y, maxW, lineH, maxLines) {
    var chars = String(text || '').split('');
    var line = '', lines = [];
    for (var i = 0; i < chars.length; i++) {
      var test = line + chars[i];
      if (ctx.measureText(test).width > maxW && line) {
        lines.push(line);
        line = chars[i];
        if (lines.length >= maxLines) break;
      } else {
        line = test;
      }
    }
    if (lines.length < maxLines && line) lines.push(line);
    if (lines.length === maxLines) {
      var last = lines[maxLines - 1];
      while (ctx.measureText(last + '…').width > maxW && last.length > 1) {
        last = last.slice(0, -1);
      }
      lines[maxLines - 1] = last + '…';
    }
    lines.forEach(function (l, i) { ctx.fillText(l, x, y + i * lineH); });
  }

  /* 海报预览 + 长按保存 */
  function showPoster(cv) {
    if (qs('#mcmPosterModal')) return;
    var dataUrl = '';
    try { dataUrl = cv.toDataURL('image/png'); } catch (e) { dataUrl = ''; }

    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmPosterModal';
    m.innerHTML = '<div class="mcm-poster-wrap">' +
      (dataUrl
        ? '<img class="mcm-poster-img" src="' + dataUrl + '" alt="分享海报">'
        : '<div class="mcm-poster-fail">海报生成失败</div>') +
      '<p class="mcm-poster-tip">长按图片保存，或截图分享</p>' +
      '<button type="button" class="mcm-poster-close" id="mcmPosterClose">关闭</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmPosterClose').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
  }

  /* 长文目录：从正文 h2/h3 生成，悬浮按钮展开侧栏 */
  function tocFromContent(box) {
    if (!box) return [];
    var hs = qsa('h2, h3', box);
    var list = [];
    hs.forEach(function (h, i) {
      var t = (h.textContent || '').trim();
      if (!t) return;
      var id = 'mcmH' + i;
      h.id = id;
      list.push({ id: id, text: t, level: h.tagName === 'H2' ? 2 : 3 });
    });
    return list;
  }

  function mountToc(list) {
    var old = qs('#mcmTocBtn');
    if (old) old.remove();
    var oldPanel = qs('#mcmTocPanel');
    if (oldPanel) oldPanel.remove();
    /* 少于 3 个标题不值得做目录 */
    if (!list || list.length < 3) return;

    var btn = document.createElement('button');
    btn.id = 'mcmTocBtn';
    btn.className = 'mcm-toc-btn';
    btn.setAttribute('aria-label', '目录');
    btn.innerHTML = '<svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"><path d="M4 6h16M4 12h16M4 18h16"/></svg>';
    qs('#mcmContent').appendChild(btn);

    var panel = document.createElement('div');
    panel.id = 'mcmTocPanel';
    panel.className = 'mcm-toc-panel';
    panel.innerHTML = '<div class="mcm-toc-head">目录<span class="mcm-toc-x" id="mcmTocX">×</span></div>' +
      '<div class="mcm-toc-list">' +
        list.map(function (t, i) {
          return '<button type="button" class="mcm-toc-item lv' + t.level + '" data-tocid="' + t.id + '">' +
            (i + 1) + '. ' + esc(t.text) + '</button>';
        }).join('') +
      '</div>';
    qs('#mcmContent').appendChild(panel);

    var close = function () { panel.classList.remove('open'); };
    btn.addEventListener('click', function () {
      panel.classList.toggle('open');
    });
    qs('#mcmTocX', panel).addEventListener('click', close);
    panel.addEventListener('click', function (e) {
      if (e.target === panel) close();
      var b = e.target.closest('[data-tocid]');
      if (!b) return;
      var t = document.getElementById(b.getAttribute('data-tocid'));
      if (t) {
        t.scrollIntoView({ behavior: 'smooth', block: 'start' });
        close();
      }
    });
  }

  /* 内容评分条（子比 score / score_detail） */
  /* 切页时移除目录浮层，避免留在别的页面上 */
  function clearToc() {
    ['#mcmTocBtn', '#mcmTocPanel'].forEach(function (sel) {
      var n = qs(sel);
      if (n) n.remove();
    });
  }

  /**
   * 投票卡片
   * 数据结构来自接口：{title, type: single|multiple|pk, options: [], counts: {idx:n}, all, users, mine}
   * 已投票 → 显示各选项占比条；未投票 → 可点选。
   */
  function voteHtml(d) {
    /* 投票数据挂在 forum.vote 下（接口结构：data.forum.vote），不是顶层 */
    var v = d && d.forum && d.forum.vote;
    if (!v || !v.options || v.options.length < 2) return '';
    var counts = v.counts || {};
    var all = Number(v.all || 0);
    var mine = !!v.mine;
    var multi = v.type === 'multiple';
    var typeLabel = { single: '单选', multiple: '多选', pk: 'PK' }[v.type] || '';

    var opts = v.options.map(function (label, i) {
      var n = Number(counts[i] || 0);
      var pct = all > 0 ? Math.round(n / all * 100) : 0;
      return '<button type="button" class="mcm-vote-opt' + (mine ? ' is-done' : '') + '"' +
        ' data-vote-idx="' + i + '"' + (mine ? ' disabled' : '') + '>' +
        '<span class="mcm-vote-bar" style="width:' + (mine ? pct : 0) + '%"></span>' +
        '<span class="mcm-vote-lb">' + esc(label) + '</span>' +
        (mine ? '<span class="mcm-vote-num">' + n + ' 票 · ' + pct + '%</span>' : '') +
      '</button>';
    }).join('');

    return '<div class="mcm-vote" data-vote-post="' + esc(d.id) + '" data-vote-multi="' + (multi ? 1 : 0) + '">' +
      '<div class="mcm-vote-head">' +
        '<span class="mcm-vote-tt">' + esc(v.title || '投票') + '</span>' +
        '<span class="mcm-vote-type">' + esc(typeLabel) + '</span>' +
      '</div>' +
      '<div class="mcm-vote-opts">' + opts + '</div>' +
      '<div class="mcm-vote-foot">' +
        (mine
          ? '<span>共 ' + all + ' 票 · ' + (v.users || 0) + ' 人参与</span>'
          : '<span>' + (multi ? '可多选，选好后点投票' : '请选择一个选项') + '</span>' +
            '<button type="button" class="mcm-vote-submit" data-vote-submit="1">投票</button>') +
      '</div>' +
    '</div>';
  }

  function scoreBarHtml(d) {
    if (!d) return '';
    var total = Number(d.score || 0);
    return '<div class="mcm-score" data-score-post="' + esc(d.id) + '">' +
      '<span class="mcm-score-lb">这篇内容怎么样？</span>' +
      '<span class="mcm-score-total" id="mcmScoreTotal">' + (total > 0 ? '+' : '') + total + '</span>' +
      '<span class="mcm-score-acts">' +
        '<button type="button" data-score="up">顶 +1</button>' +
        '<button type="button" data-score="down">踩 −1</button>' +
      '</span>' +
    '</div>';
  }

  /* 投票交互：未投时点选项可选中（多选可切），点「投票」提交 */
  document.addEventListener('click', function (e) {
    var bar = e.target.closest('.mcm-vote');
    if (!bar) return;
    var multi = bar.getAttribute('data-vote-multi') === '1';

    var opt = e.target.closest('[data-vote-idx]');
    if (opt && !opt.disabled) {
      if (multi) {
        opt.classList.toggle('is-pick');
      } else {
        qsa('[data-vote-idx]', bar).forEach(function (o) { o.classList.remove('is-pick'); });
        opt.classList.add('is-pick');
      }
      return;
    }

    var sub = e.target.closest('[data-vote-submit]');
    if (!sub) return;
    if (!isLogged()) { openLoginModal(); return; }

    var picks = qsa('.mcm-vote-opt.is-pick', bar).map(function (o) {
      return Number(o.getAttribute('data-vote-idx'));
    });
    if (!picks.length) { toast('请先选择一个选项'); return; }
    if (sub.dataset.busy) return;
    sub.dataset.busy = '1';
    sub.textContent = '提交中…';

    apiWrite(ACTIONS.submitVote, { id: bar.getAttribute('data-vote-post'), voted: picks })
      .then(function (r) {
        delete sub.dataset.busy;
        if (r && r.code === 200 && r.data) {
          if (r.data.msg) toast(r.data.msg);
          /* 用返回的统计就地重绘，不整页刷新 */
          if (readerData && readerData.forum && readerData.forum.vote && r.data.data) {
            var vv = readerData.forum.vote;
            vv.counts = r.data.data.counts || {};
            vv.all    = r.data.data.all || 0;
            vv.users  = r.data.data.users || 0;
            vv.mine   = 1;
            var host = qs('.mcm-vote', qs('#mcmReaderContent') || document);
            if (host) {
              var wrap = document.createElement('div');
              wrap.innerHTML = voteHtml(readerData);
              host.parentNode.replaceChild(wrap.firstChild, host);
            }
          }
        } else {
          sub.textContent = '投票';
          toast((r && r.msg) || '投票失败');
        }
      })
      .catch(function () {
        delete sub.dataset.busy;
        sub.textContent = '投票';
        toast('网络异常');
      });
  });

  /* 评分点击（委托） */
  document.addEventListener('click', function (e) {
    var b = e.target.closest('[data-score]');
    if (!b) return;
    e.preventDefault();
    if (!isLogged()) { openLoginModal(); return; }
    var bar = b.closest('[data-score-post]');
    if (!bar) return;
    var pid = bar.getAttribute('data-score-post');
    var dir = b.getAttribute('data-score');
    if (b.dataset.busy) return;
    b.dataset.busy = '1';
    apiWrite(ACTIONS.scorePost, { id: pid, dir: dir }).then(function (r) {
      delete b.dataset.busy;
      if (r && r.code === 200 && r.data) {
        var d = r.data;
        var el = qs('#mcmScoreTotal', bar);
        if (el) el.textContent = (d.total > 0 ? '+' : '') + d.total;
        toast(d.limited ? (d.msg || '已达上限') : (dir === 'up' ? '已顶 +1' : '已踩 −1'));
      } else {
        toast((r && r.msg) || '操作失败');
      }
    }).catch(function () { delete b.dataset.busy; toast('网络异常'); });
  });

  /* 阅读页「更多」：分享链接 + 举报这篇 */
  function openReaderMore() {
    if (!readerData) return;
    if (qs('#mcmReaderMore')) return;
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmReaderMore';
    m.innerHTML = '<div class="mcm-sheet">' +
      '<button type="button" class="mcm-sheet-item" id="mcmRmShare">分享这篇</button>' +
      (modOn('poster') ? '<button type="button" class="mcm-sheet-item" id="mcmRmPoster">生成分享长图</button>' : '') +
      (modOn('report') ? '<button type="button" class="mcm-sheet-item danger" id="mcmRmReport">举报这篇</button>' : '') +
      '<button type="button" class="mcm-sheet-item" id="mcmRmCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);
    var close = function () { m.remove(); };
    m.addEventListener('click', function (e) { if (e.target === m) close(); });
    qs('#mcmRmCancel').addEventListener('click', close);

    qs('#mcmRmShare').addEventListener('click', function () {
      close();
      var url = readerData.url || location.href;
      var title = readerData.title || '';
      if (navigator.share) {
        navigator.share({ title: title, url: url }).catch(function () { });
        return;
      }
      /* 没有原生分享就复制链接 */
      try {
        var ta = document.createElement('textarea');
        ta.value = url;
        document.body.appendChild(ta);
        ta.select();
        document.execCommand('copy');
        document.body.removeChild(ta);
        toast('链接已复制');
      } catch (err) { toast('复制失败，请手动复制地址栏'); }
    });

    /* 这两个入口可能被后台模块开关关掉，节点不存在时不能直接绑 */
    var posterBtn = qs('#mcmRmPoster');
    if (posterBtn) {
      posterBtn.addEventListener('click', function () {
        close();
        openPoster(readerData.id);
      });
    }

    var reportBtn = qs('#mcmRmReport');
    if (reportBtn) {
      reportBtn.addEventListener('click', function () {
        close();
        openReportModal({
          postId: readerData.id,
          name: readerData.title || '',
          url: readerData.url || location.href
        });
      });
    }
  }

  /* 文章附件（子比编辑器 data-download-file 插入的附件） */
  function attachmentsHtml(list) {
    if (!list || !list.length) return '';
    return '<div class="mcm-attach">' +
      '<div class="mcm-attach-title">附件（' + list.length + '）</div>' +
      list.map(function (a) {
        return '<a class="mcm-attach-item" href="' + esc(a.url) + '" target="_blank" rel="noopener" download>' +
          '<span class="mcm-attach-ic">' + MCM_ICON.fileDown(16) + '</span>' +
          '<span class="mcm-attach-nm">' + esc(a.name) + '</span>' +
          (a.size ? '<span class="mcm-attach-sz">' + esc(a.size) + '</span>' : '') +
        '</a>';
      }).join('') +
    '</div>';
  }

  /* 商品：立即购买 / 加入购物车 → App 内下单面板（不跳网页） */
  document.addEventListener('click', function (e) {
    if (e.target.closest('#mcmShopBuy')) { openBuyPanel('buy'); }
    else if (e.target.closest('#mcmShopCart')) {
      /* 加入购物车：直接写 shop_cart，不需要填地址、不进下单面板 */
      if (!isLogged()) { openLoginModal(); return; }
      if (!readerData || !readerData.id) return;
      apiWrite(ACTIONS.cartAdd, { product_id: readerData.id, count: 1 }).then(function (r) {
        if (r && r.code === 200) toast('已加入购物车');
        else toast((r && r.msg) || '加入失败');
      }).catch(function () { toast('网络异常'); });
    }
  });

  /* ============ App 内购买面板 ============
     用户明确要求不要跳网页，所以下单流程放在 App 内：
     选数量 → 填/确认收货地址 → 提交（直接调子比 shop_submit_order） */
  /**
   * 商品规格选择器
   * 数据来自接口 shop.specs：[{index, name, opts:[{index,name,img}]}]
   * 无规格商品返回空串，下单时规格串用 '0'。
   */
  function specsHtml(sh) {
    if (!sh || !sh.specs || !sh.specs.length) return '';
    return sh.specs.map(function (sp) {
      var opts = (sp.opts || []).map(function (o) {
        return '<button type="button" class="mcm-spec-opt" data-spec="' + sp.index + '"' +
          ' data-opt="' + o.index + '">' + esc(o.name) + '</button>';
      }).join('');
      return '<div class="mcm-buy-sec">' +
        '<div class="mcm-buy-lbl">' + esc(sp.name) + '</div>' +
        '<div class="mcm-spec-row" data-spec-group="' + sp.index + '">' + opts + '</div>' +
      '</div>';
    }).join('');
  }

  /**
   * 把选中的规格拼成子比要的字符串
   * 规则（主题 zib_shop_product_options_key_splicing）：|规格索引_选项索引
   * 多组规格直接相连：|0_1|1_2
   * 无规格商品返回 '0'
   */
  function buildOptionsStr(sh, picked) {
    if (!sh || !sh.specs || !sh.specs.length) return '0';
    var parts = [];
    for (var i = 0; i < sh.specs.length; i++) {
      var idx = sh.specs[i].index;
      if (picked[idx] === undefined || picked[idx] === null) return null;  /* 有规格没选 */
      parts.push('|' + idx + '_' + picked[idx]);
    }
    return parts.join('');
  }

  /**
   * 把主题下单接口的错误翻成人话
   * 优先按 code 判断（比 msg 稳定），再按关键词兜底。
   */
  function orderErrText(res) {
    var d = (res && res.data) || {};
    var code = String((res && res.code) || d.code || '');
    var msg = String((res && res.msg) || d.msg || '');
    var map = {
      products_error:       '商品不存在或已下架，请刷新后重试',
      login_error:          '请先登录再下单',
      mix_error:            '积分商品和现金商品不能一起结算，请分开购买',
      address_error:        '请先填写收货地址',
      email_error:          '请填写正确的邮箱',
      price_error:          '商品价格已变动，请关闭面板后重新打开',
      payment_method_error: '请选择支付方式',
      product_error:        '商品参数有变化（规格或库存），请重新选择',
      user_required_error:  '还有必填信息没填完',
      add_payment_error:    '站点未启用在线支付，请联系商家'
    };
    if (map[code]) return map[code];
    if (/支付数据创建失败|add_payment/i.test(msg)) return '站点未启用在线支付，请联系商家';
    if (/订单创建失败/.test(msg)) return '下单失败，请稍后重试或联系商家';
    if (/参数错误/.test(msg)) return '商品参数缺失（可能是规格没选全），请重新选择';
    return msg || '提交失败，请稍后重试';
  }

  function openBuyPanel(mode, item, presetQty) {
    if (!isLogged()) { openLoginModal(); return; }
    /* item：从购物车结算时直接传商品；否则取当前阅读页的商品数据 */
    var sh = item || (readerData && readerData.shop);
    if (!sh) return;
    var qty0 = presetQty || 1;
    var unit = sh.unit === 'points' ? '积分' : '￥';
    var qty = qty0;
    var addr = { name: '', phone: '', address: '' };

    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmBuyMask';
    m.innerHTML =
      '<div class="mcm-modal mcm-buy-modal">' +
        '<div class="mcm-buy-h">' +
          '<img class="mcm-buy-img" src="' + esc((sh.gallery && sh.gallery[0]) || readerData.cover || '') + '" alt="">' +
          '<div class="mcm-buy-hi">' +
            '<div class="mcm-buy-price">' + unit + esc(sh.price) + '</div>' +
            (sh.stock >= 0 ? '<div class="mcm-buy-stock">库存 ' + sh.stock + ' 件</div>' : '') +
          '</div>' +
          '<button type="button" class="mcm-buy-x" id="mcmBuyX">' + MCM_ICON.clear(18) + '</button>' +
        '</div>' +
        /* 规格选择：子比下单必须传规格串（|规格索引_选项索引），
           不传或数量对不上会直接报「参数错误」—— 这是之前下不了单的主因之一 */
        specsHtml(sh) +
        '<div class="mcm-buy-sec">' +
          '<div class="mcm-buy-lbl">数量</div>' +
          '<div class="mcm-buy-qty">' +
            '<button type="button" class="mcm-buy-q" data-d="-1">－</button>' +
            '<span id="mcmBuyQty">1</span>' +
            '<button type="button" class="mcm-buy-q" data-d="1">＋</button>' +
          '</div>' +
        '</div>' +
        '<div id="mcmBuyReqWrap"></div>' +
        '<div class="mcm-buy-sec" id="mcmBuyEmailSec" hidden>' +
          '<div class="mcm-buy-lbl">邮箱</div>' +
          '<input class="mcm-buy-in" id="mcmBuyEmail" placeholder="用于接收发货信息" type="email" maxlength="60">' +
        '</div>' +
        '<div class="mcm-buy-sec">' +
          '<div class="mcm-buy-lbl">收货信息</div>' +
          '<input class="mcm-buy-in" id="mcmBuyName" placeholder="收货人姓名" maxlength="20">' +
          '<input class="mcm-buy-in" id="mcmBuyPhone" placeholder="手机号" type="tel" maxlength="20">' +
          '<textarea class="mcm-buy-in mcm-buy-textarea" id="mcmBuyAddr" placeholder="详细收货地址" rows="2"></textarea>' +
          '<button type="button" class="mcm-buy-pickaddr" id="mcmBuyPickAddr">从地址簿选择</button>' +
        '</div>' +
        '<div class="mcm-buy-foot">' +
          '<div class="mcm-buy-total">合计 <b id="mcmBuyTotal">' + unit + esc(sh.price) + '</b></div>' +
          '<button type="button" class="mcm-buy-go" id="mcmBuyGo">' + (mode === 'cart' ? '加入购物车' : '提交订单') + '</button>' +
        '</div>' +
        '<div class="mcm-login-err" id="mcmBuyErr"></div>' +
      '</div>';
    mountOverlay(m, 'mcmBuyMask');

    /* 已选规格：{规格索引: 选项索引} */
    var picked = {};
    /* 规格按钮：同一组内单选，切换时更新高亮与总价 */
    qsa('[data-spec]', m).forEach(function (b) {
      b.addEventListener('click', function () {
        var gi = b.getAttribute('data-spec');
        picked[gi] = Number(b.getAttribute('data-opt'));
        qsa('[data-spec="' + gi + '"]', m).forEach(function (x) {
          x.classList.toggle('is-on', x === b);
        });
      });
    });
    /* 每组规格都默认选第一个：用户不用点也能直接下单，
       想换再点。原来只在「只有一组规格」时才默认选，
       两组规格的场景下全空，容易让人以为面板坏了。 */
    (sh.specs || []).forEach(function (sp) {
      var first = qs('[data-spec="' + sp.index + '"]', m);
      if (first) first.click();
    });

    /* 图片加载失败：隐藏裂图占位，避免面板顶部出现一个破损图标 */
    var buyImg = qs('.mcm-buy-img', m);
    if (buyImg) {
      buyImg.addEventListener('error', function () { buyImg.classList.add('mcm-img-fail'); });
      if (buyImg.complete && buyImg.naturalWidth === 0) buyImg.classList.add('mcm-img-fail');
    }

    /* 自动带出默认收货地址，避免每次手填 */
    api(ACTIONS.getAddresses, {}).then(function (res) {
      var items = (res && res.data && res.data.items) || [];
      if (!items.length) return;
      var def = items.filter(function (x) { return x.default; })[0] || items[0];
      if (qs('#mcmBuyName', m)) qs('#mcmBuyName', m).value = def.name || '';
      if (qs('#mcmBuyPhone', m)) qs('#mcmBuyPhone', m).value = def.phone || '';
      if (qs('#mcmBuyAddr', m)) {
        qs('#mcmBuyAddr', m).value = [def.province, def.city, def.address].filter(Boolean).join(' ');
      }
    }).catch(function () { });

    /* 从地址簿挑选 */
    var pickBtn = qs('#mcmBuyPickAddr', m);
    if (pickBtn) {
      pickBtn.addEventListener('click', function () {
        openAddressPage(true);
        var pge = qs('#mcmPageAddress');
        if (pge) {
          pge.__pickCb = function (a) {
            if (!a) return;
            if (qs('#mcmBuyName', m)) qs('#mcmBuyName', m).value = a.name || '';
            if (qs('#mcmBuyPhone', m)) qs('#mcmBuyPhone', m).value = a.phone || '';
            if (qs('#mcmBuyAddr', m)) {
              qs('#mcmBuyAddr', m).value = [a.province, a.city, a.address].filter(Boolean).join(' ');
            }
            toast('已填入收货地址');
          };
        }
      });
    }

    var price = Number(sh.price) || 0;
    var updTotal = function () {
      qs('#mcmBuyTotal', m).textContent = unit + (price * qty).toFixed(2).replace(/\.00$/, '');
      qs('#mcmBuyQty', m).textContent = qty;
    };
    qs('#mcmBuyX', m).addEventListener('click', function () { m.remove(); });
    qsa('.mcm-buy-q', m).forEach(function (b) {
      b.addEventListener('click', function () {
        qty = Math.max(1, Math.min(sh.stock >= 0 ? sh.stock : 99, qty + Number(b.getAttribute('data-d'))));
        updTotal();
      });
    });

    qs('#mcmBuyGo', m).addEventListener('click', function () {
      var name = qs('#mcmBuyName', m).value.trim();
      var phone = qs('#mcmBuyPhone', m).value.trim();
      var address = qs('#mcmBuyAddr', m).value.trim();
      var errEl = qs('#mcmBuyErr', m);
      if (!name) { errEl.textContent = '请填写收货人姓名'; return; }
      if (!/^1[3-9]\d{9}$/.test(phone)) { errEl.textContent = '请填写正确的手机号'; return; }
      if (!address) { errEl.textContent = '请填写收货地址'; return; }
      errEl.textContent = '';
      var goBtn = qs('#mcmBuyGo', m);
      goBtn.disabled = true;
      goBtn.textContent = '提交中…';

      /* 规格必须先选全：主题会校验「选项数量 === product_options 数量」，
         缺一个就报参数错误 */
      var pid = (item && item.id) || (readerData && readerData.id);
      var optStr = buildOptionsStr(sh, picked);
      if (optStr === null) {
        errEl.textContent = '请选择' + (sh.specs || []).map(function (x) { return x.name; }).join(' / ');
        return;
      }

      /* 先预览拿真实金额与支付方式，再提交。
         主题下单会校验 round($_POST['price'],2) === 实际应付金额，
         不传 price 就是 0，必然报「订单金额发生变化，请重新提交」。 */
      api(ACTIONS.orderPreview, { id: pid, qty: qty, options: optStr }).then(function (pv) {
        if (!pv || pv.code !== 200 || !pv.data) {
          throw new Error((pv && pv.msg) || '无法获取订单金额');
        }
        var prev = pv.data;

        /* 没有支付插件时，直接给明确提示，不发注定失败的请求 */
        if (!prev.canPay) {
          errEl.textContent = '站点未启用在线支付，请先联系商家';
          goBtn.disabled = false;
          goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
          return;
        }

        var body = new URLSearchParams();
        body.append('action', 'shop_submit_order');
        /* 主题的格式是 products[商品ID][规格串] = 数量，
           不是 products[商品ID][count]。写错就报「商品参数错误」。 */
        /* 对象形式：products[id][规格串][count] / [user_required][i][name|value]
           商品有必填项时必须用这种写法，否则主题读不到值 → 报「请填写XXX」 */
        var reqs = qsa('[data-req]', m).map(function (n) {
          return { name: n.getAttribute('data-req'), value: (n.value || '').trim() };
        });
        var missing = reqs.filter(function (r) { return !r.value; });
        if (missing.length) {
          errEl.textContent = '请填写' + missing.map(function (r) { return r.name; }).join('、');
          goBtn.disabled = false;
          goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
          return;
        }

        body.append('products[' + pid + '][' + optStr + '][count]', String(qty));
        reqs.forEach(function (r, i) {
          body.append('products[' + pid + '][' + optStr + '][user_required][' + i + '][name]', r.name);
          body.append('products[' + pid + '][' + optStr + '][user_required][' + i + '][value]', r.value);
        });
        if (prev.needAddress) {
          body.append('address_data[name]', name);
          body.append('address_data[phone]', phone);
          body.append('address_data[address]', address);
        }
        /* 金额与支付方式必须带上，否则主题校验不过 */
        if (prev.payModo === 'points') {
          body.append('points', String(prev.payPoints));
        } else {
          body.append('price', String(prev.payPrice));
          var m0 = (prev.methods && prev.methods[0]) ? prev.methods[0].key : 'balance';
          body.append('payment_method', m0);
        }
        /* 商品必填项（如游戏ID、服务器）：不填会被主题拒，报「请填写XXX」 */
        var reqWrap = qs('#mcmBuyReqWrap', m);
        if (reqWrap && prev.userRequired && prev.userRequired.length) {
          reqWrap.innerHTML = '<div class="mcm-buy-sec">' +
            '<div class="mcm-buy-lbl">' +
              prev.userRequired.map(function (x) { return esc(x.name); }).join(' / ') +
            '</div>' +
            prev.userRequired.map(function (x, i) {
              return '<input class="mcm-buy-in" data-req="' + esc(x.name) + '"' +
                ' placeholder="' + esc(x.name) + (x.desc ? '（' + esc(x.desc) + '）' : '') + '"' +
                ' maxlength="80">';
            }).join('') +
          '</div>';
        }

        /* 邮箱：主题 email_fill=required 时不填直接报「请输入邮箱」。
           原来这里写死空串，所以必然失败。现在用真实输入，预填当前账号邮箱。 */
        var email = '';
        var emailSec = qs('#mcmBuyEmailSec', m);
        if (prev.needEmail) {
          if (emailSec) emailSec.hidden = false;
          var ei = qs('#mcmBuyEmail', m);
          if (ei) {
            if (!ei.value) ei.value = prev.userEmail || '';
            email = (ei.value || '').trim();
          }
          if (prev.emailFill === 'required' && !email) {
            errEl.textContent = '请填写邮箱，用于接收发货信息';
            if (ei) ei.focus();
            goBtn.disabled = false;
            goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
            return;
          }
          if (email && !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
            errEl.textContent = '邮箱格式不正确';
            goBtn.disabled = false;
            goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
            return;
          }
          if (email) body.append('user_email', email);
        }
        var nonce = window.MCM_NONCE || '';
        if (nonce) body.append('_mcp_nonce', nonce);

        /* 子比 zib_shop_ajax_submit_order() 是「先校验 nonce，再判是否登录」。
           所以一旦 nonce 缺失或失效，用户看到的是「环境异常」而不是「请先登录」，
           很容易误判成站点故障。这里分三步处理：
             1) 取 nonce 时顺带拿登录态：未登录直接提示登录，不提交；
             2) 拿到 nonce 再提交；
             3) 若仍报「环境异常」，重取一次 nonce 重试（应对 nonce 过期 / 缓存脏读）。 */
        function postOrder(nc) {
          var b = new URLSearchParams(body.toString());
          if (nc) b.set('_wpnonce', nc);
          return fetchWithTimeout(ajaxUrl(), {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded; charset=UTF-8' },
            body: b.toString(),
            credentials: 'include'
          }, 40000).then(function (r) { return r.json(); });
        }
        function isEnvErr(res) {
          var msg = (res && (res.msg || (res.data && res.data.msg))) || '';
          return /环境异常/.test(String(msg));
        }
        return api(ACTIONS.shopNonce, {}).then(function (nr) {
          var d = (nr && nr.code === 200 && nr.data) ? nr.data : null;
          /* 明确未登录：给出可操作的提示，而不是让主题回「环境异常」 */
          if (d && d.logged === 0) {
            errEl.textContent = '请先登录后再下单';
            goBtn.disabled = false;
            goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
            return null;
          }
          return postOrder(d && d.submit ? d.submit : '').then(function (res) {
            if (!isEnvErr(res)) return res;
            /* 兜底：nonce 可能已失效，重取一次再试 */
            return api(ACTIONS.shopNonce, {}).then(function (nr2) {
              var d2 = (nr2 && nr2.code === 200 && nr2.data) ? nr2.data : null;
              if (!d2 || !d2.submit) return res;   /* 拿不到新 nonce，原样返回错误 */
              return postOrder(d2.submit);
            });
          });
        });
      }).then(function (res) {
        if (!res) return;   /* 上面已处理（无支付插件等） */
        if (res && (res.success || res.code === 200 || res.status === 'success')) {
          m.remove();
          toast(mode === 'cart' ? '已加入购物车' : '订单已提交');
          var payUrl = (res.data && (res.data.pay_url || res.data.url)) || '';
          if (payUrl) {
            /* 支付页在同一 WebView 内打开（不跳出 App） */
            window.location.href = payUrl;
          } else {
            toast('订单已创建，请在「我的 → 订单」查看');
          }
        } else {
          errEl.textContent = orderErrText(res);
          goBtn.disabled = false;
          goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
        }
      }).catch(function (err) {
        errEl.textContent = err && err.message === 'timeout' ? '提交超时，请重试' : '网络异常，请重试';
        goBtn.disabled = false;
        goBtn.textContent = mode === 'cart' ? '加入购物车' : '提交订单';
      });
    });
  }

  var replyTo = null;
  /* 阅读器评论区：常驻内联在正文下方（无需点击展开） */
  function toggleReaderComments() {
    var sec = qs('#mcmReaderComments');
    if (sec) sec.scrollIntoView({ behavior: 'smooth', block: 'start' });
    else renderReaderComments();
  }
  /* 正文渲染后处理：图片失败占位、视频点击播放、隐藏内容提示可点 */
  function renderReaderBody(box) {
    if (!box) return;
    /* 图片失败：不撑空白，改为紧凑占位（避免整块空白） */
    qsa('img', box).forEach(function (im) {
      im.onerror = function () {
        im.classList.add('mcm-img-broken');
        im.removeAttribute('src');
      };
    });
    /* 视频：点击全屏播放（原生 video 标签） */
    qsa('video', box).forEach(function (v) { v.addEventListener('click', function () { v.play(); }); });
    /* 论坛投票帖：在正文后渲染投票选项（子比 vote meta） */
    try {
      var fv = (readerData && readerData.forum && readerData.forum.vote) ? readerData.forum.vote : null;
      if (fv && fv.options && fv.options.length && !box.querySelector('.mcm-vote')) {
        var voted = fv.voted || null;
        var total = 0;
        fv.options.forEach(function (o) { total += (o.count || 0); });
        var vh = '<div class="mcm-vote"><div class="mcm-vote-h">投票 · 共 ' + total + ' 人参与</div>';
        fv.options.forEach(function (o, i) {
          var pct = total ? Math.round((o.count || 0) * 100 / total) : 0;
          vh += '<div class="mcm-vote-opt' + (voted !== null ? ' done' : '') + '" data-idx="' + i + '">' +
            '<div class="mcm-vote-bar" style="width:' + (voted !== null ? pct : 0) + '%"></div>' +
            '<span class="mcm-vote-txt">' + esc(o.text || o.title || '') + '</span>' +
            (voted !== null ? '<span class="mcm-vote-pct">' + pct + '%</span>' : '') +
          '</div>';
        });
        box.insertAdjacentHTML('beforeend', vh + '</div>');
      }
    } catch (e5) { }

    /* 「评论可见」隐藏块：点击提示去评论（对齐子比：点击滚动到评论框） */
    qsa('[reply-show]', box).forEach(function (h) {
      h.style.cursor = 'pointer';
      h.addEventListener('click', function () {
        var bar = qs('.mcm-reader-input');
        if (bar) { bar.click(); toast('请在下方发表评论，评论后即可查看隐藏内容'); }
      });
    });
  }

  /* 重新加载阅读器正文（用于「评论可见」解锁，不整页刷新、不丢滚动位置） */
  function reloadReaderContent() {
    if (!readerData || !readerData.id) { renderReaderComments(); return; }
    api(ACTIONS.post, { id: readerData.id }).then(function (res) {
      if (res.code === 200 && res.data) {
        readerData = res.data;
        var host = qs('#mcmReaderContent');
        if (host) {
          host.innerHTML = '';
          var box = document.createElement('div');
          box.innerHTML = readerData.content || '';
          qsa('script,style', box).forEach(function (n) { n.remove(); });
          qsa('iframe,img', box).forEach(function (n) {
            n.removeAttribute('width'); n.removeAttribute('height');
            n.removeAttribute('loading'); n.setAttribute('loading', 'lazy');
          });
          host.appendChild(box);
          renderReaderBody(box);
        }
        renderReaderComments();
      } else {
        renderReaderComments();
      }
    }).catch(function () { renderReaderComments(); });
  }

  function renderReaderComments() {
    var host = qs('#mcmReaderContent');
    if (!host) return;
    var old = qs('#mcmReaderComments');
    if (old) old.parentNode.removeChild(old);   /* 去重：重复调用不叠加 */
    var sec = document.createElement('div');
    sec.id = 'mcmReaderComments';
    sec.className = 'mcm-cmtsec';
    sec.innerHTML = '<div class="mcm-cmt-title">共 <b id="mcmCmtCount">0</b> 条评论</div>' +
      '<div id="mcmCmtList" class="mcm-cmt-list"><span class="mcm-spinner"></span></div>';
    host.appendChild(sec);   /* 常驻内联：紧接正文下方 */
    api(ACTIONS.comments, { id: readerData.id }).then(function (res) {
      var list = qs('#mcmCmtList');
      if (res.code !== 200) { list.innerHTML = stateHtml('error', res.msg); return; }
      var rows = (res.data && res.data.items) || [];
      var cntEl = qs('#mcmCmtCount');
      if (cntEl) cntEl.textContent = rows.length;
      var nameById = {};
      rows.forEach(function (c) { nameById[c.id] = c.user; });
      list.innerHTML = rows.length ? rows.map(function (c) {
        var parentName = c.parent && nameById[c.parent] ? '<span class="mcm-chip mcm-cmt-chip">回复 @' + esc(nameById[c.parent]) + '</span>' : '';
        /* 小红书式：底部一行「时间 · 地点 回复」，点赞数右对齐 */
        var metaBits = [];
        if (c.time) metaBits.push('<span class="mcm-cmt-time">' + esc(c.time) + '</span>');
        if (c.location) metaBits.push('<span class="mcm-cmt-loc">' + esc(c.location) + '</span>');
        metaBits.push('<span class="reply" data-cid="' + c.id + '" data-cuser="' + esc(c.user) + '">回复</span>');
        /* 问答帖：已采纳显示徽章，能采纳的给出按钮 */
        if (c.adopted) metaBits.push('<span class="mcm-cmt-adopted">✓ 已采纳</span>');
        else if (c.canAdopt) metaBits.push('<span class="adopt" data-adoptcid="' + c.id + '">采纳</span>');
        /* 自己发的评论给个删除入口（权限最终由后端 zib_current_user_can 判定） */
        if (c.mine) metaBits.push('<span class="del" data-delcid="' + c.id + '">删除</span>');
        return '<div class="mcm-cmt-item' + (c.adopted ? ' is-adopted' : '') + '" data-cid="' + c.id + '" data-cuser="' + esc(c.user) + '">' +
          (c.avatar
            ? '<img class="mcm-cmt-avatar" src="' + esc(c.avatar) + '" data-name="' + esc(c.user) + '" onerror="window.__mcmAvatarFallback&&window.__mcmAvatarFallback(this)" alt="">'
            : '<span class="mcm-cmt-avatar mcm-avatar-fallback">' + MCM_ICON.user(16) + '</span>') +
          '<div class="mcm-cmt-main">' +
            '<div class="mcm-cmt-user" data-ucard-name="' + esc(c.user) + '">' + esc(c.user) + '</div>' +
            '<div class="mcm-cmt-content">' + parentName + esc(c.content) + '</div>' +
            '<div class="mcm-cmt-meta">' + metaBits.join('') + '</div>' +
          '</div>' +
          '<span class="mcm-cmt-like">' + MCM_ICON.heart(15) + '<i>' + (c.likes || 0) + '</i></span>' +
        '</div>';
      }).join('') : '<div class="mcm-cmt-empty">还没有评论，抢个沙发</div>';
      /* 点昵称看资料卡 */
      qsa('[data-ucard-name]', list).forEach(function (n) {
        n.addEventListener('click', function () {
          openUserCard(0, n.getAttribute('data-ucard-name'));
        });
      });
      /* 采纳回答：确认后提交，成功后重绘评论区（不走整页刷新） */
      qsa('.mcm-cmt-meta .adopt', list).forEach(function (a) {
        a.addEventListener('click', function () {
          if (!isLogged()) { openLoginModal(); return; }
          if (!confirm('采纳这个回答？采纳后不可取消。')) return;
          var cid = a.getAttribute('data-adoptcid');
          a.textContent = '提交中…';
          apiWrite(ACTIONS.adoptAnswer, { comment_id: cid, desc: '' }).then(function (r) {
            if (r && r.code === 200) {
              toast((r.data && r.data.msg) || '已采纳');
              renderReaderComments();
            } else {
              a.textContent = '采纳';
              toast((r && r.msg) || '采纳失败');
            }
          }).catch(function () {
            a.textContent = '采纳';
            toast('网络异常');
          });
        });
      });

      qsa('.mcm-cmt-meta .del', list).forEach(function (d) {
        d.addEventListener('click', function () {
          var cid = d.getAttribute('data-delcid');
          if (!confirm('删除这条评论？')) return;
          apiWrite(ACTIONS.delComment, { comment_id: cid }).then(function (r) {
            if (r && r.code === 200) { toast('已删除'); renderReaderComments(); }
            else toast((r && r.msg) || '删除失败');
          }).catch(function () { toast('网络异常'); });
        });
      });
      qsa('.mcm-cmt-meta .reply', list).forEach(function (r) {
        r.addEventListener('click', function () {
          var bar = qs('.mcm-reader-input');
          replyTo = { id: r.getAttribute('data-cid'), user: r.getAttribute('data-cuser') };
          if (bar) bar.click();
          toast('回复 @' + r.getAttribute('data-cuser'));
        });
      });
    }).catch(function () { qs('#mcmCmtList').innerHTML = skeletonHtml(); retryUntil(renderReaderComments, 600); });
  }

  /* ================= 页面：设置 ================= */
  var settingsCache = {};
  /** 版块管理：我管理的版块 + 新建 */
  function openPlateAdmin() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPagePlateAdmin');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPagePlateAdmin';
      el.hidden = true;
      qs('#mcmContent').appendChild(el);
    }
    pageMap.plateAdmin = 'mcmPagePlateAdmin';
    el.innerHTML = dynPageHead('版块管理') + stateHtml('loading');
    showPage('plateAdmin');

    api(ACTIONS.plateAdminData, {}).then(function (r) {
      if (!r || r.code !== 200) {
        el.innerHTML = dynPageHead('版块管理') + stateHtml('error', (r && r.msg) || '加载失败');
        return;
      }
      var d = r.data || {};
      var mine = d.mine || [];
      var cats = d.cats || [];

      var listHtml = mine.length
        ? '<div class="mcm-plate-mine">' + mine.map(function (p) {
            return '<div class="mcm-plate-row">' +
              '<span class="mcm-plate-ic">' +
                (p.icon ? '<img src="' + esc(p.icon) + '" alt="">' : esc((p.title || '?').charAt(0))) +
              '</span>' +
              '<span class="mcm-plate-main">' +
                '<b>' + esc(p.title) + '</b>' +
                (p.desc ? '<i>' + esc(p.desc) + '</i>' : '') +
              '</span>' +
            '</div>';
          }).join('') + '</div>'
        : '<div class="mcm-auth-tip" style="padding:0 13px 13px">你还没有创建过版块。</div>';

      var addHtml = d.canAdd && cats.length
        ? '<div class="mcm-auth-form">' +
            '<div class="mcm-auth-lb">新建版块</div>' +
            '<select class="mcm-auth-input" id="mcmPlateCat">' +
              cats.map(function (c) { return '<option value="' + c.id + '">' + esc(c.name) + '</option>'; }).join('') +
            '</select>' +
            '<input class="mcm-auth-input" id="mcmPlateTitle" maxlength="10" placeholder="版块标题（2-10 字）" style="margin-top:10px">' +
            '<textarea class="mcm-auth-textarea" id="mcmPlateDesc" rows="3" maxlength="60" placeholder="版块简介（6-60 字）" style="margin-top:10px"></textarea>' +
            '<div class="mcm-auth-lb">版块图标</div>' +
            '<input type="file" id="mcmPlateIcon" accept="image/*" class="mcm-plate-file">' +
            '<button type="button" class="mcm-btn-primary mcm-auth-submit" id="mcmPlateSubmit">创建版块</button>' +
          '</div>'
        : (d.canAdd ? '' : '<div class="mcm-auth-tip" style="padding:0 13px">你没有创建版块的权限。</div>');

      el.innerHTML = dynPageHead('版块管理') + listHtml + addHtml;
      bindPlateAdmin(el);
    }).catch(function () {
      el.innerHTML = dynPageHead('版块管理') + stateHtml('error', '网络异常');
    });
  }

  function bindPlateAdmin(host) {
    var btn = qs('#mcmPlateSubmit', host);
    if (!btn) return;
    btn.addEventListener('click', function () {
      var title = (qs('#mcmPlateTitle').value || '').trim();
      var desc = (qs('#mcmPlateDesc').value || '').trim();
      var file = qs('#mcmPlateIcon').files[0];
      if (title.length < 2) { toast('版块标题至少 2 个字'); return; }
      if (desc.length < 6) { toast('版块简介至少 6 个字'); return; }
      if (!file) { toast('请选择版块图标'); return; }

      btn.disabled = true;
      btn.textContent = '上传图标…';

      /* 先传图拿到 attachment ID，再提交版块 */
      var fd = new FormData();
      fd.append('file', file);
      var up = function () {
        var url = ACTIONS.upload + '&_mcp_nonce=' + encodeURIComponent(window.MCM_NONCE || '');
        return fetch(url, { method: 'POST', credentials: 'include', body: fd })
          .then(function (r) { return r.json(); });
      };
      up().then(function (ur) {
        if (!ur || ur.code !== 200 || !ur.data || !ur.data.id) {
          btn.disabled = false; btn.textContent = '创建版块';
          toast((ur && ur.msg) || '图标上传失败');
          return;
        }
        btn.textContent = '创建中…';
        apiWrite(ACTIONS.savePlate, {
          cat: qs('#mcmPlateCat').value,
          title: title,
          desc: desc,
          icon_id: ur.data.id
        }).then(function (r) {
          if (r && r.code === 200) {
            toast((r.data && r.data.msg) || '版块已创建');
            openPlateAdmin();
          } else {
            btn.disabled = false; btn.textContent = '创建版块';
            toast((r && r.msg) || '创建失败');
          }
        }).catch(function () {
          btn.disabled = false; btn.textContent = '创建版块';
          toast('网络异常');
        });
      }).catch(function () {
        btn.disabled = false; btn.textContent = '创建版块';
        toast('网络异常');
      });
    });
  }

  /** 内容审核：待审列表 + 通过/驳回 */
  function openAuditPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageAudit');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageAudit';
      el.hidden = true;
      qs('#mcmContent').appendChild(el);
    }
    pageMap.audit = 'mcmPageAudit';
    el.innerHTML = dynPageHead('内容审核') + stateHtml('loading');
    showPage('audit');

    var load = function () {
      api(ACTIONS.auditList, {}).then(function (r) {
        if (!r || r.code !== 200) {
          el.innerHTML = dynPageHead('内容审核') + stateHtml('error', (r && r.msg) || '加载失败');
          return;
        }
        var d = r.data || {};
        var items = d.items || [];
        if (!items.length) {
          el.innerHTML = dynPageHead('内容审核') +
            '<div class="mcm-auth-done"><div class="mcm-auth-badge">✓ 没有待审内容</div>' +
            '<p class="mcm-auth-tip">所有提交的内容都已处理完。</p></div>';
          return;
        }
        el.innerHTML = dynPageHead('内容审核') +
          '<div class="mcm-audit-head">共 <b>' + (d.total || items.length) + '</b> 条待审</div>' +
          '<div class="mcm-audit-list">' +
          items.map(function (it) {
            return '<div class="mcm-audit-item" data-audit-id="' + it.id + '">' +
              '<div class="mcm-audit-tt">' + esc(it.title || '(无标题)') + '</div>' +
              (it.excerpt ? '<div class="mcm-audit-ex">' + esc(it.excerpt) + '…</div>' : '') +
              '<div class="mcm-audit-meta">' + esc(it.user) + ' · ' + esc(it.time) +
                (it.plate ? ' · ' + esc(it.plate) : '') + '</div>' +
              '<div class="mcm-audit-acts">' +
                '<button type="button" class="mcm-audit-pass" data-audit-pass="' + it.id + '">通过</button>' +
                '<button type="button" class="mcm-audit-rej" data-audit-rej="' + it.id + '">驳回</button>' +
              '</div>' +
            '</div>';
          }).join('') +
          '</div>';
        bindAudit(el, load);
      }).catch(function () {
        el.innerHTML = dynPageHead('内容审核') + stateHtml('error', '网络异常');
      });
    };
    load();
  }

  function bindAudit(host, reload) {
    var doAudit = function (id, method, msg) {
      apiWrite(ACTIONS.auditPost, { id: id, method: method, msg: msg || '' }).then(function (r) {
        if (r && r.code === 200) {
          toast((r.data && r.data.msg) || '已处理');
          reload();
        } else {
          toast((r && r.msg) || '操作失败');
        }
      }).catch(function () { toast('网络异常'); });
    };
    qsa('[data-audit-pass]', host).forEach(function (b) {
      b.addEventListener('click', function () {
        if (!confirm('通过这条内容？通过后会公开发布。')) return;
        doAudit(b.getAttribute('data-audit-pass'), 'pass');
      });
    });
    qsa('[data-audit-rej]', host).forEach(function (b) {
      b.addEventListener('click', function () {
        var reason = prompt('驳回原因（会通知作者，必填）：');
        if (reason === null) return;
        if (!reason.trim()) { toast('请填写驳回原因'); return; }
        doAudit(b.getAttribute('data-audit-rej'), 'reject', reason.trim());
      });
    });
  }

  /** 申请成为版主 */
  function openModeratorPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageModerator');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageModerator';
      el.hidden = true;
      qs('#mcmContent').appendChild(el);
    }
    pageMap.moderator = 'mcmPageModerator';
    el.innerHTML = dynPageHead('申请版主') + stateHtml('loading');
    showPage('moderator');

    api(ACTIONS.modStatus, {}).then(function (r) {
      var d = (r && r.data) || {};
      if (!d.logged) { el.innerHTML = dynPageHead('申请版主') + '<div class="mcm-pad"><div class="mcm-login-hint">登录后申请版主</div></div>'; return; }

      if (d.pending) {
        el.innerHTML = dynPageHead('申请版主') +
          '<div class="mcm-auth-done">' +
            '<div class="mcm-auth-badge mcm-auth-pending">⏳ 审核中</div>' +
            '<p class="mcm-auth-tip">你申请的版块：' + esc(d.pendingPlate || '—') +
              '<br>管理员审核后会通知你，审核期间不能重复提交。</p>' +
          '</div>';
        return;
      }

      var plates = d.plates || [];
      if (!plates.length) {
        el.innerHTML = dynPageHead('申请版主') +
          '<div class="mcm-auth-done"><p class="mcm-auth-tip">目前没有可申请的版块，或者你已经是版主。</p></div>';
        return;
      }

      el.innerHTML = dynPageHead('申请版主') +
        '<div class="mcm-auth-form">' +
          '<p class="mcm-auth-tip">选择要申请的版块，并说明你的理由。提交后由管理员审核。</p>' +
          '<label class="mcm-auth-lb">选择版块</label>' +
          '<select class="mcm-auth-input" id="mcmModPlate">' +
            plates.map(function (p) {
              return '<option value="' + p.id + '">' + esc(p.name) +
                (p.count ? '（现有 ' + p.count + ' 名版主）' : '（暂无版主）') + '</option>';
            }).join('') +
          '</select>' +
          '<label class="mcm-auth-lb">申请理由</label>' +
          '<textarea class="mcm-auth-textarea" id="mcmModDesc" rows="5" maxlength="300" placeholder="说说你为什么适合，以及打算怎么管理这个版块"></textarea>' +
          '<button type="button" class="mcm-btn-primary mcm-auth-submit" id="mcmModSubmit">提交申请</button>' +
        '</div>';

      qs('#mcmModSubmit').addEventListener('click', function () {
        var btn = this;
        var desc = (qs('#mcmModDesc').value || '').trim();
        if (desc.length < 10) { toast('申请理由至少写 10 个字'); return; }
        btn.disabled = true;
        btn.textContent = '提交中…';
        apiWrite(ACTIONS.applyMod, {
          plate_id: qs('#mcmModPlate').value,
          desc: desc
        }).then(function (res) {
          if (res && res.code === 200) {
            toast((res.data && res.data.msg) || '申请已提交');
            openModeratorPage();
          } else {
            btn.disabled = false;
            btn.textContent = '提交申请';
            toast((res && res.msg) || '提交失败');
          }
        }).catch(function () {
          btn.disabled = false;
          btn.textContent = '提交申请';
          toast('网络异常');
        });
      });
    }).catch(function () {
      el.innerHTML = dynPageHead('申请版主') + stateHtml('error', '加载失败，请稍后再试');
    });
  }

  /**
   * 账号禁封申诉页
   * 禁封状态下用户登不上，所以这个页面允许未登录访问（user_id 从链接带过来或取当前登录）。
   */
  function openBanAppeal() {
    var el = qs('#mcmPageBanAppeal');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageBanAppeal';
      el.hidden = true;
      qs('#mcmContent').appendChild(el);
    }
    pageMap.banAppeal = 'mcmPageBanAppeal';
    el.innerHTML = dynPageHead('账号申诉') + stateHtml('loading');
    showPage('banAppeal');

    /* 【API】ban_status：插件读的是 $_REQUEST['user_id']，取不到才退回 get_current_user_id()。
       原来这里传空对象 → 插件按 uid=0 走，直接返回「未封禁」，被封的用户永远看不到申诉表单。
       user_id 依次取：当前登录用户 id（get_user 返回的 id 字段）→ 链接上的 ?user_id=（禁封用户登不上，只能从链接带）。 */
    var banUid = (userData && userData.id) || qp('user_id') || 0;
    api(ACTIONS.banStatus, { user_id: banUid }).then(function (r) {
      var d = (r && r.data) || {};
      if (!d.banned) {
        el.innerHTML = dynPageHead('账号申诉') +
          '<div class="mcm-auth-done"><p class="mcm-auth-tip">当前账号状态正常，无需申诉。</p></div>';
        return;
      }
      if (d.pending) {
        el.innerHTML = dynPageHead('账号申诉') +
          '<div class="mcm-auth-done">' +
            '<div class="mcm-auth-badge mcm-auth-pending">⏳ 已提交申诉</div>' +
            '<p class="mcm-auth-tip">你的申诉正在处理中，请耐心等待结果。</p>' +
          '</div>';
        return;
      }
      el.innerHTML = dynPageHead('账号申诉') +
        '<div class="mcm-auth-form">' +
          '<div class="mcm-ban-info">' +
            '<div class="mcm-ban-row"><span>状态</span><b>' + (d.type === 2 ? '禁止登录' : '小黑屋') + '</b></div>' +
            (d.reason ? '<div class="mcm-ban-row"><span>原因</span><b>' + esc(d.reason) + '</b></div>' : '') +
            (d.time ? '<div class="mcm-ban-row"><span>开始</span><b>' + esc(d.time) + '</b></div>' : '') +
            '<div class="mcm-ban-row"><span>结束</span><b>' + esc(d.expire || '永久') + '</b></div>' +
          '</div>' +
          '<label class="mcm-auth-lb">申诉说明</label>' +
          '<textarea class="mcm-auth-textarea" id="mcmBanMsg" rows="5" maxlength="500" placeholder="说明情况，方便管理员复核"></textarea>' +
          '<label class="mcm-auth-lb">联系方式</label>' +
          '<input class="mcm-auth-input" id="mcmBanContact" maxlength="60" placeholder="邮箱或手机号，方便回复你（选填）">' +
          '<button type="button" class="mcm-btn-primary mcm-auth-submit" id="mcmBanSubmit">提交申诉</button>' +
        '</div>';

      qs('#mcmBanSubmit').addEventListener('click', function () {
        var btn = this;
        var msg = (qs('#mcmBanMsg').value || '').trim();
        if (msg.length < 5) { toast('请把申诉说明写清楚一些'); return; }
        var contact = (qs('#mcmBanContact').value || '').trim();
        var payload = { '申诉说明': msg };
        if (contact) payload['联系方式'] = contact;
        btn.disabled = true;
        btn.textContent = '提交中…';
        apiWrite(ACTIONS.banAppeal, { data: payload }).then(function (res) {
          if (res && res.code === 200) {
            toast((res.data && res.data.msg) || '申诉已提交');
            openBanAppeal();
          } else {
            btn.disabled = false;
            btn.textContent = '提交申诉';
            toast((res && res.msg) || '提交失败');
          }
        }).catch(function () {
          btn.disabled = false;
          btn.textContent = '提交申诉';
          toast('网络异常');
        });
      });
    }).catch(function () {
      el.innerHTML = dynPageHead('账号申诉') + stateHtml('error', '加载失败，请稍后再试');
    });
  }

  /**
   * 身份认证页
   * 三种状态：未申请（表单）/ 审核中（提示）/ 已认证（展示身份）
   */
  function openAuthPage() {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageAuth');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageAuth';
      el.hidden = true;
      /* 必须挂在 #mcmContent（滚动容器）里：挂到 .mcm-app 下会脱离
         flex 布局上下文，header 会被推到屏幕底部、内容区塌成空白。 */
      qs('#mcmContent').appendChild(el);
    }
    pageMap.auth = 'mcmPageAuth';
    el.innerHTML = dynPageHead('身份认证') + stateHtml('loading');
    showPage('auth');

    api(ACTIONS.authStatus, {}).then(function (r) {
      var d = (r && r.data) || {};
      if (d.authed) {
        el.innerHTML = dynPageHead('身份认证') +
          '<div class="mcm-auth-done">' +
            '<div class="mcm-auth-badge">✓ 已认证</div>' +
            '<div class="mcm-auth-name">' + esc(d.name || '认证用户') + '</div>' +
            (d.desc ? '<div class="mcm-auth-desc">' + esc(d.desc) + '</div>' : '') +
            '<p class="mcm-auth-tip">你的身份已通过审核，会在昵称旁显示认证标识。</p>' +
          '</div>';
        return;
      }
      if (d.pending) {
        el.innerHTML = dynPageHead('身份认证') +
          '<div class="mcm-auth-done">' +
            '<div class="mcm-auth-badge mcm-auth-pending">⏳ 审核中</div>' +
            '<p class="mcm-auth-tip">你的申请已提交，管理员审核后会通知你。审核期间不能重复提交。</p>' +
          '</div>';
        return;
      }
      /* 未申请：表单 */
      el.innerHTML = dynPageHead('身份认证') +
        '<div class="mcm-auth-form">' +
          '<p class="mcm-auth-tip">认证后昵称旁会显示专属标识。提交后由管理员审核。</p>' +
          '<label class="mcm-auth-lb">身份名称</label>' +
          '<input class="mcm-auth-input" id="mcmAuthName" maxlength="16" placeholder="4-16 个字，如「某某科技官方」">' +
          '<label class="mcm-auth-lb">身份简介</label>' +
          '<input class="mcm-auth-input" id="mcmAuthDesc" maxlength="60" placeholder="一句话说明你的身份（选填）">' +
          '<label class="mcm-auth-lb">申请说明</label>' +
          '<textarea class="mcm-auth-textarea" id="mcmAuthMsg" rows="4" maxlength="300" placeholder="说明申请理由，方便管理员核对（选填）"></textarea>' +
          '<button type="button" class="mcm-btn-primary mcm-auth-submit" id="mcmAuthSubmit">提交申请</button>' +
        '</div>';

      qs('#mcmAuthSubmit').addEventListener('click', function () {
        var btn = this;
        var name = (qs('#mcmAuthName').value || '').trim();
        if (name.length < 4) { toast('身份名称不能少于 4 个字'); return; }
        btn.disabled = true;
        btn.textContent = '提交中…';
        apiWrite(ACTIONS.authApply, {
          name: name,
          desc: (qs('#mcmAuthDesc').value || '').trim(),
          msg: (qs('#mcmAuthMsg').value || '').trim()
        }).then(function (res) {
          if (res && res.code === 200) {
            toast((res.data && res.data.msg) || '申请已提交');
            openAuthPage();
          } else {
            btn.disabled = false;
            btn.textContent = '提交申请';
            toast((res && res.msg) || '提交失败');
          }
        }).catch(function () {
          btn.disabled = false;
          btn.textContent = '提交申请';
          toast('网络异常');
        });
      });
    }).catch(function () {
      el.innerHTML = dynPageHead('身份认证') + stateHtml('error', '加载失败，请稍后再试');
    });
  }

  /**
   * 设置页（方案 B：职能归位 + 搜索直达）
   *
   * 【为什么改成这样】
   * 原来 26 项平铺、1815px、要滚 2.2 屏，用户找「清除缓存」得滚 1.6 屏。
   * 根因不是分组不对，而是把 7 个「功能目的地」当成了设置项：
   * 钱包 / 订单 / 购物车 / 收货地址 / 草稿箱 / 打赏收款 / 每日签到
   * —— 这些用户从「我的」页找，不会来设置页翻。
   *
   * 现在：
   *   · 7 个目的地还给「我的」页
   *   · 设置页只留真设置（当前 13 项，登录态含「退出登录」）
   *   · 首屏直接给最常用的 4 项（消息通知 / 身份认证 / 黑名单 / 清除缓存）+ 搜索框，一屏放得下
   *   · 长尾项靠搜索，1 次输入直达（比原来滚 1.6 屏快）
   */
  /* 设置页内部 render 的句柄：改完昵称 / 头像后原地重画一次，不重新发请求 */
  var settingsRerender = null;
  /* 设置页的管理类入口：只有 get_user 明确返回「当前登录者」具备该能力（=== true）才出现。
     caps 缺省（旧缓存 / 游客 / 老版本插件）→ 空数组，设置页仍是多少条就是多少条，不会多出无权入口。 */
  function settingsCapItems(u) {
    var caps = (u && u.caps) || {};
    var out = [];
    if (caps.audit === true) {
      out.push({ g: '内容管理', icon: 'eye', label: '内容审核', desc: '处理待审核的帖子（需权限）', act: function () { openAuditPage(); } });
    }
    if (caps.plateAdmin === true) {
      out.push({ g: '内容管理', icon: 'grid', label: '版块管理', desc: '创建和管理你的版块', act: function () { openPlateAdmin(); } });
    }
    return out;
  }
  function openSettings() {
    var el = qs('#mcmPageSettings');
    var u = userData || {};

    /* 全部 13 项真设置（登录态含「退出登录」）。group 只是展示用归类，搜索不看分组。
       已下线的 6 项（隐私设置 / 界面主题 / 账户与安全 / 我的等级 / 内容审核 / 版块管理）
       只从这张表里摘掉，对应函数全部留在原地：openLevelPage 仍被「我的」页 LV 徽章调用，
       其余函数保留代码但已无入口，等后续统一处理。 */
    var ALL = [
      /* alias：只参与搜索匹配的别名，不显示出来，也不影响分组 / 排序。
         原「通知与隐私」分组改名「通知」后，搜「隐私」搜不到消息通知了，这里把它补回来。 */
      { g: '通知',       icon: 'bell',      label: '消息通知',   desc: '评论 / 点赞 / 系统消息',        alias: '隐私 消息提醒',  act: function () { openNotifyPage(); },   pinned: 1 },

      { g: '账号与安全', icon: 'check',     label: '身份认证',   desc: '申请认证身份，显示专属标识',    act: function () { openAuthPage(); },     pinned: 1 },
      { g: '账号与安全', icon: 'block',     label: '黑名单',     desc: '屏蔽后不再接收对方私信',        alias: '拉黑 屏蔽',     act: function () { openBlacklistPage(); }, pinned: 1 },
      /* live：小字实时读 userData，desc 不再使用（见 descOf），故不写死 */
      { g: '账号与安全', icon: 'user',      label: '账号资料',   live: 1,  act: function () { openProfileModal(); } },
      { g: '账号与安全', icon: 'megaphone', label: '账号申诉',   desc: '账号被限制时提交申诉',          act: function () { openBanAppeal(); } },

      { g: '内容管理',   icon: 'users',     label: '申请版主',   desc: '申请成为某个版块的管理者',      act: function () { openModeratorPage(); } },
      { g: '内容管理',   icon: 'forum',     label: '关注的版块', desc: '你关注的论坛版块',              act: function () { openFollowPlatesPage(); } },
      { g: '内容管理',   icon: 'star',      label: '我的勋章',   desc: '查看并佩戴成就勋章',            act: function () { openMedalsPage(); } },
      { g: '内容管理',   icon: 'image',     label: '个人页背景图', desc: '自定义你的主页背景',          act: function () { setCover(); } },

      { g: '通用',       icon: 'broom',     label: '清除缓存',   desc: '释放本地存储的列表缓存',        act: function () { clearCache(); },       pinned: 1 },
      { g: '通用',       icon: 'share',     label: '检查更新',   desc: '当前 v' + (localVer().name || '—'), act: function () { checkAppUpdate(); } },
      { g: '通用',       icon: 'leaf',      label: '关于' + brandName(), desc: '版本与备案信息',       act: function () { showAbout(); } }
    ].concat(settingsCapItems(u)).concat(u.logged ? [
      { g: '通用', icon: 'logout', label: '退出登录', desc: '切换账号或退出当前账号', act: function () { doLogout(); }, danger: true }
    ] : []);

    var expanded = false;     /* 是否展开全部 */
    var keyword = '';         /* 搜索词 */

    /* 小字取值：live 条目实时读 userData（改完昵称回来、或者列表重画后都是新值） */
    var descOf = function (it) {
      return it.live ? ((userData && userData.name) || '未登录') : it.desc;
    };

    var itemHtml = function (it) {
      return '<div class="mcm-set-item' + (it.danger ? ' mcm-set-danger' : '') + '" data-set-label="' + esc(it.label) + '">' +
        '<span class="mcm-set-icon">' + MCM_ICON.resolve(it.icon, 18) + '</span>' +
        '<span class="mcm-set-main">' +
          '<span class="mcm-set-label">' + esc(it.label) + '</span>' +
          '<span class="mcm-set-desc">' + esc(descOf(it)) + '</span>' +
        '</span>' +
        '<span class="mcm-set-arrow">' + MCM_ICON.resolve('arrow', 16) + '</span>' +
      '</div>';
    };

    /* 按分组渲染，空组自动跳过 */
    var renderGroups = function (list) {
      var order = ['通知', '账号与安全', '内容管理', '通用'];
      var out = '';
      order.forEach(function (g) {
        var rows = list.filter(function (it) { return it.g === g; });
        if (!rows.length) return;
        out += '<div class="mcm-set-group">' +
          '<div class="mcm-set-title">' + esc(g) + '</div>' +
          '<div class="mcm-set-list">' + rows.map(itemHtml).join('') + '</div>' +
        '</div>';
      });
      return out;
    };

    /* 页面拆成三块容器：身份卡（cardDom）、搜索框（searchDom，常驻节点）、列表（listDom）。
       render() 只重画身份卡和列表 —— 搜索框不参与重画，输入框节点始终是同一个，
       否则 input 事件一触发就把输入框销毁，键入第一个字后光标和焦点全丢。 */
    var render = function () {
      var list = ALL;
      var searching = keyword.trim() !== '';
      if (searching) {
        var kw = keyword.trim().toLowerCase();
        list = ALL.filter(function (it) {
          return (it.label + ' ' + descOf(it) + ' ' + it.g + ' ' + (it.alias || '')).toLowerCase().indexOf(kw) > -1;
        });
      } else if (!expanded) {
        list = ALL.filter(function (it) { return it.pinned; });
      }

      /* 身份卡只在首屏出现（展开 / 搜索时不显示，与拆分前一致） */
      cardDom.innerHTML = (searching || expanded) ? '' : profileCardHtml();

      if (searching) {
        listDom.innerHTML =
          list.length
            ? '<div class="mcm-set-searchhint">找到 ' + list.length + ' 项</div>' + renderGroups(list)
            : '<div class="mcm-set-empty">没有匹配「' + esc(keyword) + '」的设置</div>';
      } else if (expanded) {
        listDom.innerHTML = renderGroups(list) +
          '<div class="mcm-set-collapse"><button type="button" data-set-collapse="1">收起</button></div>';
      } else {
        /* 占位 <i hidden>：css 里 .mcm-settings .mcm-set-group:first-child .mcm-set-title 会加 10px 上边距。
           拆分前收起态的分组前面有身份卡（不是首子元素），这条规则不生效；拆成三块后分组成了
           列表容器的首子元素，规则会突然生效把「通知」标题压下去 10px。放一个 display:none 的
           占位元素挡在前面，首屏外观与拆分前逐像素一致。展开 / 搜索态本来就生效，不加占位。 */
        listDom.innerHTML = '<i hidden></i>' + renderGroups(list) +
          '<div class="mcm-set-more"><button type="button" data-set-expand="1">查看全部 ' + ALL.length + ' 项设置</button></div>' +
          '<div class="mcm-set-foot">钱包 · 订单 · 购物车等功能入口已移到「我的」</div>';
      }
      bindEvents();
    };

    var bindEvents = function () {
      /* 逐项点击 */
      qsa('[data-set-label]', el).forEach(function (n, i) {
        n.addEventListener('click', function () {
          var lb = n.getAttribute('data-set-label');
          var it = ALL.filter(function (x) { return x.label === lb; })[0];
          if (it && it.act) it.act();
        });
      });
      /* 顶部身份卡：进昵称 / 简介弹窗（原来开的是改头像弹窗）。
         必须放在 bindEvents 里：render() 每次都会把身份卡节点换掉，
         只在首屏绑一次的话，展开 / 搜索 / 收起之后它就点不动了。 */
      var pc = qs('[data-set-profile]', el);
      if (pc) pc.addEventListener('click', function () { openProfileModal(); });
      var ex = qs('[data-set-expand]', el);
      if (ex) ex.addEventListener('click', function () { expanded = true; render(); });
      var co = qs('[data-set-collapse]', el);
      if (co) co.addEventListener('click', function () {
        expanded = false;
        keyword = '';
        /* 搜索框现在是常驻节点，回到首屏时要把输入框里的字一起清掉 */
        var si = qs('#mcmSetSearch', el);
        if (si) si.value = '';
        render();
      });
      /* 搜索框的 input 监听不在这里绑：它绑在常驻节点上，只绑一次（见下方） */
    };

    /* 顶部身份卡：做成函数，render() 每次都按最新的 userData 现算，
       改完昵称 / 头像回来后不会退回旧值 */
    var profileCardHtml = function () {
      var cu = userData || {};
      return '<div class="mcm-set-profile" data-set-profile="1">' +
        '<img class="mcm-set-pav" src="' + esc(cu.avatar || '') + '" alt="" onerror="this.style.display=\'none\'">' +
        '<div class="mcm-set-pmain">' +
          '<div class="mcm-set-pname">' + esc(cu.name || '未登录') +
            (cu.lv ? '<span class="mcm-lv">LV.' + esc(cu.lv) + '</span>' : '') +
          '</div>' +
          '<div class="mcm-set-pdesc">' + (cu.logged ? '编辑资料与账号设置' : '登录后同步你的数据') + '</div>' +
        '</div>' +
        '<span class="mcm-set-parrow">编辑 ›</span>' +
      '</div>';
    };

    var searchBox =
      '<div class="mcm-set-search">' +
        '<span class="mcm-set-searchic">' + MCM_ICON.resolve('search', 17) + '</span>' +
        '<input id="mcmSetSearch" type="search" placeholder="搜索设置项，如「通知」「缓存」" autocomplete="off">' +
      '</div>';

    /* 三块容器按「身份卡 / 搜索框 / 列表」的顺序挂进去，搜索框只写一次、之后不再重画 */
    var cardDom = document.createElement('div');
    var searchDom = document.createElement('div');
    var listDom = document.createElement('div');
    searchDom.innerHTML = searchBox;
    el.innerHTML = dynPageHead('设置') + '<div class="mcm-settings"></div>';
    var host = qs('.mcm-settings', el);
    host.appendChild(cardDom);
    host.appendChild(searchDom);
    host.appendChild(listDom);

    /* input 只绑一次（常驻节点，绑在 bindEvents 里会被反复叠加监听） */
    var searchInput = qs('#mcmSetSearch', el);
    if (searchInput) {
      searchInput.addEventListener('input', function () { keyword = this.value || ''; render(); });
    }

    render();
    /* 把 render 交给外部：改完昵称后原地重画一次（不重新请求、不丢展开 / 搜索状态） */
    settingsRerender = render;

    showPage('settings');
  }


  /* 更新源显示：只保留主机名，避免长 URL 被裁切看不懂 */
  function shortHost(u) {
    var s = String(u || '');
    if (!s) return '';
    var m = s.match(/^https?:\/\/([^\/]+)/i);
    var host = m ? m[1] : s.split('/')[0];
    if (/jsdelivr/.test(host)) return 'jsDelivr 镜像';
    if (/github\.com/.test(host)) return 'GitHub Release';
    if (/ghproxy|gh-proxy|ghfast|gitmirror/.test(host)) return 'GitHub 加速';
    if (/^本地/.test(host) || host.indexOf('本地') === 0) return '站点本地';
    return host;
  }

  function localVer() {
    try { if (window.MCM && window.MCM.getInfo) return JSON.parse(window.MCM.getInfo()); } catch (e) { }
    return { code: 0, name: 'web' };
  }
  function togglePrivacy() {
    var on = settingsCache.privacy !== false;
    settingsCache.privacy = !on;
    try { localStorage.setItem('mcm_privacy', settingsCache.privacy ? '1' : '0'); } catch (e) { }
    toast(settingsCache.privacy ? '落叶号已设为可见' : '落叶号已设为隐藏');
  }
  function toggleSwitch(key, label) {
    var cur = settingsCache[key] !== false;
    settingsCache[key] = !cur;
    try { localStorage.setItem('mcm_' + key, settingsCache[key] ? '1' : '0'); } catch (e) { }
    toast(label + (settingsCache[key] ? '已开启' : '已关闭'));
  }
  function clearCache() {
    try {
      var n = 0;
      for (var i = 0; i < localStorage.length; i++) {
        var k = localStorage.key(i);
        if (k && k.indexOf('mcm_cache:') === 0) { localStorage.removeItem(k); n++; }
      }
      toast(n ? '已清除 ' + n + ' 项缓存' : '暂无缓存');
    } catch (e) { toast('清除失败'); }
  }
  /** 设置个人页背景图：上传或填链接，存 user meta */
  function setCover() {
    if (!isLogged()) { openLoginModal(); return; }
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmCoverModal';
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">个人页背景图</div>' +
      /* 预览：选完图立刻能看到效果 */
      '<div class="mcm-cover-preview" id="mcmCoverPreview">' +
        ((userData && userData.bg) ? '<img src="' + esc(userData.bg) + '" alt="">' : '<span>暂无背景图</span>') +
      '</div>' +
      /* 上传按钮：之前只有「填链接」，App 里根本没法传图 */
      '<button type="button" class="mcm-login-submit mcm-cover-pick" id="mcmCoverPick">从相册选择上传</button>' +
      '<input class="mcm-login-input" id="mcmCoverUrl" placeholder="或直接填图片链接（留空恢复默认）" value="' + esc((userData && userData.bg) || '') + '">' +
      '<div class="mcm-login-err" id="mcmCoverErr"></div>' +
      '<button class="mcm-login-submit" id="mcmCoverSave">保存</button>' +
      '<button class="mcm-login-cancel" id="mcmCoverCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);

    /* 相册选图 → 上传 → 填回输入框并预览 */
    qs('#mcmCoverPick').addEventListener('click', function () {
      pickAndUploadImage(function (url) {
        qs('#mcmCoverUrl').value = url;
        var pv = qs('#mcmCoverPreview');
        if (pv) pv.innerHTML = '<img src="' + esc(url) + '" alt="">';
        toast('已上传，点「保存」生效');
      });
    });
    qs('#mcmCoverCancel').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
    qs('#mcmCoverSave').addEventListener('click', function () {
      var url = qs('#mcmCoverUrl').value.trim();
      var err = qs('#mcmCoverErr');
      /* 【API】set_cover：存 user meta，登录用户可自由设置 */
      apiWrite(ACTIONS.setCover, { url: url }).then(function (res) {
        if (res.code === 200) {
          userData.bg = res.data.cover;
          m.remove();
          toast(url ? '背景图已更新' : '已恢复默认背景');
          initProfile();
        } else { err.textContent = res.msg || '保存失败'; }
      }).catch(function () { err.textContent = '网络异常'; });
    });
  }
  /* 退出登录：清会话 + 重建 nonce（用户 ID 变回 0，旧 nonce 失效） */
  function doLogout() {
    if (!isLogged()) { openLoginModal(); return; }
    apiWrite(ACTIONS.appLogout, {}).then(function () {
      /* 无论接口返回如何，本地状态一律重置，避免"退了还显示已登录" */
      userData = { logged: false, name: '', avatar: '', id: 0 };
      checkinInfo = null;
      checkinBusy = false;
      /* 把「我的」页签到格上的角标和文案清掉（页面可能隐藏着，也一并清，避免换号登录时闪一下上个账号的状态） */
      applyCheckinState();
      try { localStorage.removeItem('mcm_user'); } catch (e) { }
      refreshNonce();
      toast('已退出登录');
      showPage('home');
      if (homeCtrl) homeCtrl.reload();
      renderHomeTabs();
    }).catch(function () {
      userData = { logged: false, name: '', avatar: '', id: 0 };
      checkinInfo = null;
      checkinBusy = false;
      applyCheckinState();
      refreshNonce();
      toast('已退出登录');
    });
  }

  /* 子比原生：签到
     状态（是否已签到 / 站点是否开启签到）存模块变量，图标行每次重画都能重新贴回去 */
  var checkinInfo = null;
  var checkinBusy = false;   /* 签到请求在途：连点只发一次 */
  function applyCheckinState() {
    var btn = qs('#mcmPageProfile .mcm-profile-tools [data-ptool="checkin"]');
    if (!btn) return;   /* 后台把签到入口隐藏 / 重排了，没有这一格就跳过 */
    var st = checkinInfo;
    if (!st || st.enabled !== true) {
      /* 无状态（游客 / 未开启 / 请求失败 / 已登出）：角标和文案都恢复默认 */
      btn.removeAttribute('data-checkin');
      var i0 = qs('i', btn);
      if (i0) i0.textContent = '签到';
      if (btn.hasAttribute('aria-label')) btn.setAttribute('aria-label', '签到');
      return;
    }
    var done = st.checked === true;
    btn.setAttribute('data-checkin', done ? 'done' : 'todo');
    var lbl = done ? '已签到' : '签到';
    var i = qs('i', btn);
    if (i) i.textContent = lbl;
    /* 后台关掉入口文字时按钮只有 aria-label，也要跟着变 */
    if (btn.hasAttribute('aria-label')) btn.setAttribute('aria-label', lbl);
  }
  function loadCheckinInfo() {
    /* 【API】checkin_info：只读，有 nopriv；游客由 isLogin / enabled 兜住，这里只对登录用户请求 */
    api(ACTIONS.checkinInfo, {}).then(function (res) {
      /* 请求在途时用户可能已经退出登录 / 换了账号：晚到的响应一律丢弃，不写状态也不碰界面 */
      if (!userData || !userData.logged) return;
      if (!res || res.code !== 200 || !res.data) { checkinInfo = null; applyCheckinState(); return; }
      var d = res.data;
      checkinInfo = {
        enabled: (d.enabled === true || d.enabled === 1),
        checked: (d.checked === true || d.checked === 1),
        continuous: parseInt(d.continuous, 10) || 0
      };
      applyCheckinState();
    }).catch(function () {
      if (!userData || !userData.logged) return;
      checkinInfo = null; applyCheckinState();
    });
  }
  function doCheckin() {
    if (!isLogged()) { openLoginModal(); return; }
    /* 签到请求还没回来：连点直接忽略，避免重复发请求 */
    if (checkinBusy) return;
    /* 站点没开签到（checkin_info 明确返回 enabled=false）：不发请求。
       checkinInfo 为 null（请求还没回来 / 失败）时不拦，照常走请求。 */
    if (checkinInfo && checkinInfo.enabled === false) { toast('站点未开启签到'); return; }
    /* 已签到：不再发请求，直接提示 */
    if (checkinInfo && checkinInfo.enabled === true && checkinInfo.checked === true) {
      toast('今天已经签到过' + (checkinInfo.continuous ? ' · 连续 ' + checkinInfo.continuous + ' 天' : ''));
      return;
    }
    checkinBusy = true;
    toast('签到中…');
    /* 【API】checkin：调 zib_user_checkin，积分与 user_checkined 钩子全部生效 */
    apiWrite(ACTIONS.checkin, {}).then(function (res) {
      checkinBusy = false;
      /* 请求在途时已登出 / 换号：晚到的响应不写状态、不提示 */
      if (!userData || !userData.logged) return;
      if (res.code === 200 && res.data) {
        var d = res.data.detail || {};
        var today = d.today || {};
        var pts = (parseInt(today.points, 10) || 0) + (parseInt(today.integral, 10) || 0);
        var msg = (res.data.msg || '签到成功') +
          (d.continuous ? ' · 连续 ' + d.continuous + ' 天' : '') +
          (pts ? ' · +' + pts + ' 积分' : '');
        toast(msg);
        /* 原地切成「已签到」，不重进页面、不重新请求 get_user */
        checkinInfo = {
          enabled: true,
          checked: true,
          continuous: parseInt(d.continuous, 10) || (checkinInfo && checkinInfo.continuous) || 0
        };
        applyCheckinState();
      } else { toast(res.msg || '签到失败'); }
    }).catch(function () {
      checkinBusy = false;
      if (!userData || !userData.logged) return;
      toast('网络异常');
    });
  }

  /* 子比原生：资料隐私（privacy user meta） */
  function openPrivacyModal() {
    if (!isLogged()) { openLoginModal(); return; }
    var cur = (userData.privacy && typeof userData.privacy === 'object') ? userData.privacy : {};
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask'; m.id = 'mcmPrivacyModal';
    var rows = [
      { k: 'hide_list', t: '隐藏我的作品列表', d: '别人看不到你发布的帖子' },
      { k: 'hide_follow', t: '隐藏我的关注列表', d: '别人看不到你关注的人' },
      { k: 'hide_like', t: '隐藏我的点赞记录', d: '别人看不到你赞过的内容' },
      { k: 'hide_favorite', t: '隐藏我的收藏列表', d: '别人看不到你收藏的内容' }
    ];
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">资料隐私</div>' +
      '<p class="mcm-login-sub">与子比主题个人中心设置一致</p>' +
      rows.map(function (r) {
        return '<label class="mcm-priv-row"><span><b>' + r.t + '</b><i>' + r.d + '</i></span>' +
          '<input type="checkbox" data-k="' + r.k + '"' + (cur[r.k] ? ' checked' : '') + '></label>';
      }).join('') +
      '<div class="mcm-login-err" id="mcmPrivErr" hidden></div>' +
      '<button class="mcm-login-submit" id="mcmPrivSave">保存</button>' +
      '<button class="mcm-login-cancel" id="mcmPrivCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmPrivCancel').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
    qs('#mcmPrivSave').addEventListener('click', function () {
      var payload = {};
      qsa('[data-k]', m).forEach(function (i) { payload[i.getAttribute('data-k')] = i.checked ? 1 : 0; });
      /* 【API】set_privacy：写子比 privacy user meta */
      apiWrite(ACTIONS.privacy, payload).then(function (res) {
        if (res.code === 200 && res.data) {
          userData.privacy = res.data.privacy;
          m.remove(); toast('隐私设置已保存');
        } else { var e2 = qs('#mcmPrivErr'); e2.textContent = res.msg || '保存失败'; e2.hidden = false; }
      }).catch(function () { var e2 = qs('#mcmPrivErr'); e2.textContent = '网络异常'; e2.hidden = false; });
    });
  }

  /* 子比原生：自定义头像（custom_avatar meta） */
  function openAvatarModal() {
    if (!isLogged()) { openLoginModal(); return; }
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask'; m.id = 'mcmAvatarModal';
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">设置头像</div>' +
      '<p class="mcm-login-sub">上传后写入子比 custom_avatar，全站同步显示</p>' +
      '<div class="mcm-avatar-preview"><img id="mcmAvatarPrev" src="' + esc((userData && userData.avatar) || '') + '" alt=""></div>' +
      '<input type="file" id="mcmAvatarFile" accept="image/*" hidden>' +
      '<button class="mcm-login-submit" id="mcmAvatarPick">选择图片</button>' +
      '<button class="mcm-login-cancel" id="mcmAvatarReset">恢复默认头像</button>' +
      '<button class="mcm-login-cancel" id="mcmAvatarCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmAvatarCancel').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
    qs('#mcmAvatarPick').addEventListener('click', function () { qs('#mcmAvatarFile', m).click(); });
    qs('#mcmAvatarFile', m).addEventListener('change', function () {
      var f = this.files[0]; if (!f) return;
      toast('头像上传中…');
      var fd = new FormData();
      fd.append('file', f); fd.append('action', ACTIONS.upload); fd.append('_mcp_nonce', window.MCM_NONCE || '');
      fetch(ajaxUrl(), { method: 'POST', body: fd, credentials: 'include' })
        .then(function (r) { return r.json(); })
        .then(function (res) {
          if (res.code !== 200) { toast(res.msg || '上传失败'); return; }
          /* 【API】set_avatar：写子比 custom_avatar meta */
          return apiWrite(ACTIONS.avatar, { url: res.data.url });
        }).then(function (res) {
          if (res && res.code === 200) {
            userData.avatar = res.data.avatar;
            qs('#mcmAvatarPrev', m).src = res.data.avatar;
            toast('头像已更新');
          } else if (res) { toast(res.msg || '设置失败'); }
        }).catch(function () { toast('网络异常'); });
    });
    qs('#mcmAvatarReset').addEventListener('click', function () {
      apiWrite(ACTIONS.avatar, { url: '' }).then(function (res) {
        if (res.code === 200) { userData.avatar = ''; m.remove(); toast('已恢复默认头像'); }
        else toast(res.msg || '重置失败');
      }).catch(function () { toast('网络异常'); });
    });
  }

  /* 子比原生：编辑昵称 / 简介（写 WP display_name + user description） */
  function openProfileModal() {
    if (!isLogged()) { openLoginModal(); return; }
    var u = userData || {};
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask'; m.id = 'mcmProfileModal';
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">账号资料</div>' +
      '<p class="mcm-login-sub">昵称与简介会同步到站内个人主页</p>' +
      '<label class="mcm-auth-lb" for="mcmProfName">昵称</label>' +
      /* maxlength 按 UTF-16 码元计数，所以给到码点上限的 2 倍：30 个 emoji 占 60 个码元才不会被浏览器截断；
         真正的 2–30 / ≤200（按码点）由保存时的 Array.from().length 校验把关。 */
      '<input class="mcm-auth-input" id="mcmProfName" maxlength="60" placeholder="2-30 个字符" value="' + esc(u.name || '') + '">' +
      '<label class="mcm-auth-lb" for="mcmProfDesc">简介</label>' +
      '<textarea class="mcm-auth-textarea" id="mcmProfDesc" rows="4" maxlength="400" placeholder="介绍一下自己（选填，200 字以内）">' + esc(u.desc || u.bio || u.description || '') + '</textarea>' +
      '<div class="mcm-login-err" id="mcmProfErr" hidden></div>' +
      '<button type="button" class="mcm-login-submit" id="mcmProfSave">保存</button>' +
      '<button type="button" class="mcm-login-cancel" id="mcmProfCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);

    var showErr = function (msg) {
      var e2 = qs('#mcmProfErr', m);
      e2.textContent = msg; e2.hidden = false;
    };
    qs('#mcmProfCancel', m).addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
    qs('#mcmProfSave', m).addEventListener('click', function () {
      var btn = this;
      var name = (qs('#mcmProfName', m).value || '').trim();
      var desc = (qs('#mcmProfDesc', m).value || '').trim();
      /* 前端校验与插件 update_profile 保持一致：昵称 2-30 个字符，简介 ≤200 字符。
         插件用 mb_strlen(…, 'UTF-8') 按字符数算，这里必须按码点计数（Array.from），
         否则一个 emoji（UTF-16 里占 2 个码元）会被前端误判成 2 个字符而提前拦下。 */
      var nameLen = Array.from(name).length;
      var descLen = Array.from(desc).length;
      if (nameLen < 2 || nameLen > 30) { showErr('昵称需为 2-30 个字符'); return; }
      if (descLen > 200) { showErr('简介最多 200 个字符'); return; }
      var e3 = qs('#mcmProfErr', m);
      e3.textContent = ''; e3.hidden = true;
      btn.disabled = true;
      btn.textContent = '保存中…';
      /* 【API】update_profile：写 display_name / description，返回 {name, desc, avatar} */
      apiWrite(ACTIONS.updateProfile, { name: name, desc: desc }).then(function (res) {
        if (res && res.code === 200 && res.data) {
          userData.name = res.data.name;
          userData.desc = res.data.desc;
          m.remove();
          /* 「我的」页头部 + 设置页（身份卡昵称与「账号资料」小字）都按新 userData 重画，不重新发请求 */
          refreshProfileHead();
          if (settingsRerender) settingsRerender();
          toast('资料已保存');
        } else {
          btn.disabled = false;
          btn.textContent = '保存';
          showErr((res && res.msg) || '保存失败');
        }
      }).catch(function () {
        btn.disabled = false;
        btn.textContent = '保存';
        showErr('网络异常');
      });
    });
  }

  function showAbout() {
    var v = localVer();
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask'; m.id = 'mcmAboutModal';
    /* 关于页信息全部来自后台「品牌与主体信息」，不写死任何公司/版权 */
    var org = (window.MCM_BOOT_CFG && window.MCM_BOOT_CFG.org) || {};
    var rows = '';
    var row = function (label, val) {
      return val ? '<div><span>' + esc(label) + '</span><b>' + esc(val) + '</b></div>' : '';
    };
    rows += row('产品名称', org.name || brandName());
    rows += row('主体', org.company);
    rows += row('联系方式', org.contact);
    rows += row('客户端版本', 'v' + (v.name || '—') + ' (' + (v.code || 0) + ')');
    rows += row('前端构建', window.MCM_BUILD || '未知');
    rows += row('页面来源', location.host);

    var links = '';
    if (org.privacyUrl) {
      links += '<a class="mcm-about-link" href="' + esc(org.privacyUrl) + '" target="_blank" rel="noopener">隐私政策</a>';
    }
    var foot = '';
    if (org.icp) foot += '<div class="mcm-about-foot">' + esc(org.icp) + '</div>';
    if (org.copyright) foot += '<div class="mcm-about-foot">' + esc(org.copyright) + '</div>';

    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">关于' + esc(org.name || brandName()) + '</div>' +
      '<div class="mcm-update-meta">' + rows + '</div>' +
      (links ? '<div class="mcm-about-links">' + links + '</div>' : '') +
      foot +
      '<button class="mcm-login-cancel" id="mcmAboutClose">关闭</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmAboutClose').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
  }

  /* ================= 页面：用户关系列表（获赞/关注/粉丝，子比真实数据） ================= */
  var userListCtrl = null;
  function openUserList(type, label) {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageUserList');
    qs('#mcmUserListTitle').textContent = label || '列表';
    el.innerHTML = stateHtml('loading');
    showPage('userlist');
    destroyCtrl('userlist');
    userListCtrl = mountCtrl('userlist', function () { return ListController(el, {
      emptyText: '暂无' + (label || '') + '记录',
      request: function (page) {
        /* 【API】get_user_list：按子比 like-posts / favorite-posts / follow-user / followed-user 取真实数据 */
        return api(ACTIONS.userList, { type: type, page: page }).then(function (res) {
          if (res.code !== 200) return res;
          var d = res.data || {};
          return { code: 200, msg: 'success', data: d.items || [], has_more: false, total: (d.items || []).length };
        });
      },
      render: function (rows) {
        if (!rows.length) return stateHtml('empty', '暂无' + (label || '') + '记录');
        var isPost = false;
        return '<div class="mcm-ulist">' + rows.map(function (r) {
          if (r.title !== undefined) {   // 帖子型（获赞/收藏）
            isPost = true;
            return '<div class="mcm-ulist-item" data-post-id="' + esc(r.id) + '">' +
              (r.cover ? '<img class="mcm-ulist-cover" src="' + esc(r.cover) + '" alt="">' : '') +
              '<div class="mcm-ulist-main"><div class="mcm-ulist-title">' + esc(r.title) + '</div>' +
              '<div class="mcm-ulist-desc">' + esc(r.desc || '') + '</div></div>' +
              '<div class="mcm-ulist-meta">' + esc(r.time || '') + '</div></div>';
          }
          // 用户型（关注/粉丝）
          return '<div class="mcm-ulist-item" data-user-id="' + esc(r.id) + '">' +
            (r.avatar ? '<img class="mcm-ulist-avatar" src="' + esc(r.avatar) + '" alt="">'
                      : '<span class="mcm-ulist-avatar mcm-avatar-fallback">' + MCM_ICON.user(18) + '</span>') +
            '<div class="mcm-ulist-main"><div class="mcm-ulist-title">' + esc(r.name) + lvTag(r.lv) + '</div>' +
            '<div class="mcm-ulist-desc">' + esc(r.desc || '') + '</div></div></div>';
        }).join('') + '</div>';
      },
      onOpen: function (item) {
        if (item && item.postId) openReader(item.postId);
        else if (item && item.userId) openAuthorPage({ id: item.userId });
      }
    }); });
    /* 委托：列表项点击 → 帖子详情 / 作者主页 */
    if (!el.__mcmULBound) {
      el.__mcmULBound = true;
      el.addEventListener('click', function (e) {
        var it = e.target.closest('.mcm-ulist-item');
        if (!it) return;
        var pid = it.getAttribute('data-post-id');
        if (pid) { openReader(pid); return; }
        var uid = it.getAttribute('data-user-id');
        if (uid) openAuthorPage({ id: uid });
      });
    }
  }

  /* ================= 页面：作者主页（他人公开资料） ================= */
  function openAuthorPage(data) {
    if (!data || !data.id) return;
    var el = qs('#mcmPageAuthor');
    el.innerHTML = stateHtml('loading');
    showPage('author');
    /* 【API】get_user&uid：他人公开主页 */
    api(ACTIONS.user, { uid: data.id }).then(function (res) {
      if (res.code !== 200) { el.innerHTML = stateHtml('error', res.msg); return; }
      var u = res.data;
      el.innerHTML =
        (u.bg ? '<img class="mcm-profile-bg" src="' + esc(u.bg) + '" style="height:120px" alt="">'
              : '<div class="mcm-profile-bg" style="height:120px;background:linear-gradient(120deg,#8fb5f0,#b78de0 55%,#e08fae)"></div>') +
        '<div class="mcm-profile-head">' +
          '<img class="mcm-profile-avatar" src="' + esc(u.avatar) + '" data-name="' + esc(u.name) + '" onerror="window.__mcmAvatarFallback&&window.__mcmAvatarFallback(this)" alt="">' +
          '<div class="mcm-profile-stats">' +
            '<div class="mcm-stat"><div class="mcm-stat-num">' + esc(u.likes || 0) + '</div><div class="mcm-stat-label">获赞</div></div>' +
            '<div class="mcm-stat"><div class="mcm-stat-num">' + esc(u.follow || 0) + '</div><div class="mcm-stat-label">关注</div></div>' +
            '<div class="mcm-stat"><div class="mcm-stat-num">' + esc(u.fans || 0) + '</div><div class="mcm-stat-label">粉丝</div></div>' +
          '</div>' +
        '</div>' +
        '<div class="mcm-profile-name-row"><span class="mcm-profile-name">' + esc(u.name) + '</span>' + lvTag(u.lv) +
          '<button class="mcm-secret-btn" id="mcmAuthorFollow">+ 关注</button></div>' +
        '<div class="mcm-profile-tabs"><span class="mcm-profile-tab active">作品 ' + esc(u.works || 0) + '</span></div>';
      qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
      mountCtrl('author', function () { return ListController(el, {
        emptyText: 'TA 还没有发布作品',
        request: function (page) {
          /* 【API】get_list：tax=user:<ID> 作者真过滤 */
          return api(ACTIONS.list, { page: page, per_page: 10, type: 'post', tax: 'user:' + u.id });
        },
        render: function (items) { return waterfallHtml(items); },
        onOpen: function (item) { openReader(item.id); }
      }); });
      var af = qs('#mcmAuthorFollow');
      if (af) af.addEventListener('click', function () {
        if (!isLogged()) { openLoginModal(); return; }
        if (af.dataset.busy) return;
        af.dataset.busy = '1';
        /* 【API】follow_user：子比 follow-user/followed-user + do_action('follow-user') */
        apiWrite(ACTIONS.follow, { id: authorId }).then(function (res) {
          if (res.code === 200 && res.data) {
            af.classList.toggle('on', !!res.data.following);
            af.textContent = res.data.following ? '已关注' : '+ 关注';
            toast(res.data.following ? '关注成功' : '已取消关注');
          } else { toast(res.msg || '操作失败'); }
        }).catch(function () { toast('网络异常'); }).then(function () { delete af.dataset.busy; });
      });
    }).catch(function () { el.innerHTML = skeletonHtml(); retryUntil(function () { openUserList(type, label); }, 600); });
  }

  /* ================= 页面：原生搜索结果 ================= */
  var searchCtrl = null;
  function openSearchResults(kw, scope) {
    var el = qs('#mcmPageSearch');
    /* scope='shop'：从商城页搜索条进来，只出商品结果（get_list 的 type=shop 已支持） */
    var isShop = (scope === 'shop');
    qs('#mcmSearchTitle').textContent = isShop ? ('「' + kw + '」的商品') : ('「' + kw + '」的搜索结果');
    qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
    el.innerHTML = '';
    searchCtrl = mountCtrl('search', function () { return ListController(el, {
      emptyText: isShop ? '没有找到相关商品' : '没有找到相关内容',
      request: function (page) {
        /* 【API】get_list：s=关键词 原生搜索（文章+商城）；商城范围只查商品 */
        return api(ACTIONS.list, { page: page, per_page: 10, type: isShop ? 'shop' : 'all', tax: '', s: kw });
      },
      render: function (items) { return isShop ? shopGridHtml(items) : waterfallHtml(items); },
      onOpen: function (item) { openReader(item.id); }
    }); });
    showPage('search');
  }

  /* ================= 页面：消息 ================= */
  var msgUnread = {};
  /* 登录态单一来源：一律以 userData.logged 为准。
     曾经用独立变量 msgIsLogin，只在 initMessage 里赋值，
     导致「已经登录但没进过消息页」时进消息页仍弹登录。 */
  function isLogged() { return !!(userData && userData.logged); }
  /* 消息分类：严格对应子比 zib_message 的真实 type，一个分类一份数据，不重复映射
     posts=内容互动（评论/回复/投稿） | like=赞与关注 | system=系统与订单 */
  /* 与子比主题消息中心（msg-center.php）的五个分类对齐：
     未读消息 / 文章评论 / 点赞喜欢 / 私信消息 / 系统通知。
     「私信消息」在下方单独有私聊列表，这里只放前四个消息分类。 */
  var msgNavDef = [
    { key: 'news',   label: '未读',     cat: 'news',   bg: '#e0f5f3', icon: 'inbox',   color: '#12b3a1' },
    { key: 'posts',  label: '文章评论', cat: 'posts',  bg: '#e3effd', icon: 'comment', color: '#3d7eff' },
    { key: 'like',   label: '点赞喜欢', cat: 'like',   bg: '#fde3ec', icon: 'heart',   color: '#fb2c53' },
    { key: 'system', label: '系统通知', cat: 'system', bg: '#fdeedd', icon: 'bell',    color: '#ff9c2e' }
  ];
  function initMessage() {
    var el = qs('#mcmPageMessage');
    el.innerHTML = stateHtml('loading');
    /* 【API】get_msg：chats=私聊会话（子比 zib_message 表）；游客 chats 为空 */
    api(ACTIONS.msg, {}).catch(function () { return { code: 0, msg: '网络异常，请重试' }; }).then(function (res) {
      if (res.code !== 200) { el.innerHTML = stateHtml('error', res.msg); return; }
      var d = res.data || {};
      /* 接口回包只用于兜底同步登录态，不作为唯一来源 */
      var chats = d.chats || [];
      el.innerHTML =
        '<div class="mcm-msg-nav">' +
          msgNavDef.map(function (n) {
            var unread = msgUnread[n.cat] || 0;
            return '<div class="mcm-msg-nav-item" data-nav="' + n.key + '">' +
              '<span class="mcm-msg-nav-icon" style="background:' + n.bg + ';color:' + n.color + '">' + MCM_ICON.resolve(n.icon, 24) +
                (unread ? '<i class="mcm-msg-badge">' + (unread > 99 ? '99+' : unread) + '</i>' : '') +
              '</span>' +
              '<span class="mcm-msg-nav-label">' + n.label + '</span></div>';
          }).join('') +
        '</div>' +
        '<div class="mcm-msg-divider"></div>' +
        '<div style="font-size:13px;color:#9a9aa0;padding:8px 16px 2px">私聊</div>' +
        (chats.length
          ? chats.map(function (m) {
              return '<div class="mcm-chat-item" data-user-id="' + esc(m.id) + '" data-name="' + esc(m.name) + '" data-avatar="' + esc(m.avatar) + '" data-lv="' + esc(m.lv) + '" data-online="' + (m.online ? 1 : 0) + '">' +
                '<span class="mcm-chat-avatar-wrap">' +
                  (m.avatar ? '<img class="mcm-chat-avatar" src="' + esc(m.avatar) + '" data-name="' + esc(m.name) + '" onerror="window.__mcmAvatarFallback&&window.__mcmAvatarFallback(this)" alt="">' : '<span class="mcm-chat-avatar mcm-avatar-fallback">' + MCM_ICON.user(22) + '</span>') +
                  (m.online ? '<span class="mcm-online-dot"></span>' : '') +
                '</span>' +
                '<span class="mcm-chat-main"><span class="mcm-chat-name-row">' +
                  '<span class="mcm-chat-name">' + esc(m.name) + '</span>' + lvTag(m.lv) + optBadges(m) +
                '</span><div class="mcm-chat-preview">' + esc(m.preview) + '</div></span>' +
                '<span class="mcm-chat-time">' + esc(m.time) + '</span>' +
              '</div>';
            }).join('')
          : (d.isLogin
              ? stateHtml('empty', '暂无私聊消息')
              : '<div class="mcm-empty"><div class="mcm-empty-icon">' + MCM_ICON.lock(40) + '</div>登录后查看私聊消息' +
                '<button class="mcm-login-btn" id="mcmMsgLogin" style="margin-top:12px">立即登录</button></div>'));
      bindLazy(el);
      /* 各类型未读数（子比原生统计） */
      ['like', 'posts', 'system', 'private'].forEach(function (c) {
        api(ACTIONS.msg, { cat: c }).then(function (r) {
          if (r.code === 200 && r.data && typeof r.data.unread === 'number') msgUnread[c] = r.data.unread;
        }).catch(function () { });
      });
    });
    el.addEventListener('click', function (e) {
      var nav = e.target.closest('.mcm-msg-nav-item');
      if (nav) {
        var label = nav.querySelector('.mcm-msg-nav-label').textContent;
        var def = null;
        msgNavDef.forEach(function (d) { if (d.key === nav.getAttribute('data-nav')) def = d; });
        openMsgList(def ? def.cat : 'posts', label);
        return;
      }
      if (e.target.closest('#mcmMsgLogin')) { openLoginModal(); return; }
      var item = e.target.closest('.mcm-chat-item');
      if (item) openChat({
        id: item.getAttribute('data-user-id'),
        name: item.getAttribute('data-name'),
        avatar: item.getAttribute('data-avatar'),
        lv: item.getAttribute('data-lv'),
        online: item.getAttribute('data-online') === '1'
      });
    });
  }

  /* ================= 页面：私聊聊天窗口 ================= */
  function openChat(peer) {
    var el = qs('#mcmPageChat');
    qs('#mcmChatPeer').innerHTML =
      (peer.avatar
        ? '<img class="mcm-chat-avatar" src="' + esc(peer.avatar) + '" data-name="' + esc(peer.name) + '" onerror="window.__mcmAvatarFallback&&window.__mcmAvatarFallback(this)" alt="">'
        : '<span class="mcm-chat-avatar mcm-avatar-fallback">' + MCM_ICON.user(20) + '</span>') +
      '<span class="mcm-chat-peer-info"><span class="mcm-chat-peer-name-row">' +
        '<span class="mcm-chat-peer-name">' + esc(peer.name) + '</span>' + lvTag(peer.lv) +
      '</span>' +
      '<div class="mcm-chat-peer-status' + (peer.online ? '' : ' off') + '">' + (peer.online ? '在线' : '离线') + '</div></span>';

    /* 【API】聊天历史 + 发送：历史走 get_msg_history（后端已实现），发送走 send_msg */
    /* 【API】get_msg_history：拉真实私信历史；失败显示空态 */
    var renderMsgs = function (items) {
      var box = qs('.mcm-chat-msgs', el);
      if (!box) return;
      if (!items || !items.length) {
        box.innerHTML = '<div class="mcm-empty" style="padding:40px 20px"><div class="mcm-empty-icon">' + MCM_ICON.chat(40) + '</div>还没有聊天记录，发条消息吧</div>';
        return;
      }
      box.innerHTML = items.map(function (m) {
        return '<div class="mcm-bubble-row' + (m.me ? ' me' : '') + '">' +
          (m.me
            ? (userData && userData.avatar ? '<img class="mcm-bubble-avatar" src="' + esc(userData.avatar) + '" alt="">' : '')
            : (peer.avatar ? '<img class="mcm-bubble-avatar" src="' + esc(peer.avatar) + '" alt="">' : '')) +
          '<div class="mcm-bubble-wrap"><div class="mcm-bubble ' + (m.me ? 'me' : 'them') + '">' + esc(m.content) + '</div>' +
          '<div class="mcm-bubble-meta">' + esc(m.time) + (m.me ? '<span class="mcm-read-mark">' + (m.read ? '已读' : '已送达') + '</span>' : '') + '</div></div>' +
        '</div>';
      }).join('');
    };
    el.innerHTML = '<div class="mcm-chat-msgs"><div class="mcm-chat-loading"><span class="mcm-spinner"></span>加载消息…</div></div>' +
    '<div class="mcm-chat-inputbar">' +
      '<button class="mcm-round-btn" data-cmd="plus">＋</button>' +
      '<button class="mcm-round-btn mcm-plain" data-cmd="voice"><svg viewBox="0 0 24 24" class="mcm-svg"><rect x="9" y="3" width="6" height="11" rx="3" fill="currentColor"/><path d="M6 11a6 6 0 0 0 12 0M12 17v4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg></button>' +
      '<input class="mcm-chat-input" id="mcmChatInput" placeholder="发消息…">' +
      '<button class="mcm-round-btn mcm-plain" data-cmd="emoji"><svg viewBox="0 0 24 24" class="mcm-svg"><circle cx="12" cy="12" r="8.5" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="9" cy="10" r="1.2" fill="currentColor"/><circle cx="15" cy="10" r="1.2" fill="currentColor"/><path d="M8.5 14a4.5 4.5 0 0 0 7 0" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/></svg></button>' +
      '<button class="mcm-send-btn" id="mcmChatSend">发送</button>' +
    '</div>';
    showPage('chat');
    /* 【API】get_msg_history：拉真实私信会话记录 */
    api(ACTIONS.msgHistory, { peer: peer.id }).then(function (res) {
      if (res.code === 200) renderMsgs((res.data && res.data.items) || []);
      else renderMsgs([]);
    }).catch(function () { renderMsgs([]); });

    var input = qs('#mcmChatInput'), send = qs('#mcmChatSend');
    input.addEventListener('input', function () { send.classList.toggle('mcm-send-active', !!input.value.trim()); });
    send.addEventListener('click', function () {
      var text = input.value.trim();
      if (!text) return;
      if (!isLogged()) { openLoginModal(); return; }
      send.disabled = true;
      /* 【API】send_msg：写入子比私信表（ZibMsg::add） */
      apiWrite(ACTIONS.sendMsg, { to: peer.id, content: text }).then(function (res) {
        if (res.code === 200) {
          var box = qs('.mcm-chat-msgs', el);
          box.insertAdjacentHTML('beforeend',
            '<div class="mcm-bubble-row me">' +
            (userData.avatar ? '<img class="mcm-bubble-avatar" src="' + esc(userData.avatar) + '" alt="">' : '') +
            '<div class="mcm-bubble-wrap"><div class="mcm-bubble me">' + esc(text) +
            '</div><div class="mcm-bubble-meta">刚刚</div></div></div>');
          input.value = '';
          send.classList.remove('mcm-send-active');
          qs('#mcmContent').scrollTop = qs('#mcmContent').scrollHeight;
        } else {
          toast(res.msg || '发送失败');
        }
      }).catch(function () { toast('网络异常'); }).then(function () { send.disabled = false; });
    });
  }
  qs('#mcmChatBack').addEventListener('click', function () { showPage('message'); });

  /* ================= 页面：我的 ================= */
  /* 我的页 Tab：全部对应后端真实数据（作品=mine=all、收藏=favorite-posts、赞=like-posts） */
  var profileTabs = [
    { label: '作品', mine: '' },
    { label: '私密', mine: 'private' },
    { label: '收藏', mine: 'fav' },
    { label: '赞', mine: 'liked' }
  ];
  var profileCtrl = null;

  /* --------------------------------------------------------------
     「我的」页功能入口行（钱包/订单/购物车/地址/草稿/打赏/签到/设置）
     入口的「显示哪些 / 顺序 / 是否带文字」由后台插件 get_circles 下发的
     profileEntries / profileEntryOrder / profileEntryLabels 决定
     （PHP: class-mcp-ajax.php get_circles，选项在 class-mcp-options.php
      的 profile_entries / profile_entry_order / profile_entry_labels）。
     取值规则：
       · profileEntries 是数组 → 完全以后台为准：空数组就是「管理员全关了」，
         整行不渲染；数组里混进前端不认识的新 key 时只过滤掉那几条，剩下的照常渲染。
       · profileEntries 缺失 / 不是数组 → 才退回下面这 8 个写死的入口。
       · profileEntryOrder 是数组 → 按它排序（未知 key 过滤，没出现在 order 里的排最后）。
         只有 order、没有 entries 时也按 order 排这 8 个。
     注意：后台只下发 key 与开关，没有下发「入口名称」，名称只能用这里的中文名。
     -------------------------------------------------------------- */
  var PROFILE_ENTRIES = [
    { key: 'wallet',   label: '钱包',   icon: 'wallet' },
    { key: 'orders',   label: '订单',   icon: 'receipt' },
    { key: 'cart',     label: '购物车', icon: 'shop' },
    { key: 'address',  label: '地址',   icon: 'location' },
    { key: 'drafts',   label: '草稿',   icon: 'doc' },
    { key: 'rewards',  label: '打赏',   icon: 'gift' },
    { key: 'checkin',  label: '签到',   icon: 'calendar' },
    { key: 'settings', label: '设置',   icon: 'gear' }
  ];
  function profileEntryList() {
    var known = {};
    PROFILE_ENTRIES.forEach(function (e) { known[e.key] = e; });
    var cfg = circleData || {};
    var enabled = cfg.profileEntries;
    var order = cfg.profileEntryOrder;

    /* 只保留前端认识的 key，并按首次出现去重。
       未知 key 逐条丢弃，不牵连整行 —— 插件升级加了新入口、H5 还没跟上时，
       管理员在后台做的开关和排序不能因此全部失效。 */
    var keepKnown = function (arr) {
      var seen = {};
      var out = [];
      arr.forEach(function (k) {
        if (typeof k !== 'string' || !known[k] || seen[k]) return;
        seen[k] = true;
        out.push(known[k]);
      });
      return out;
    };

    /* 入口集合：数组（含空数组）以后台为准；只有字段缺失 / 不是数组才退回写死的 8 个 */
    var list = Array.isArray(enabled) ? keepKnown(enabled) : PROFILE_ENTRIES.slice();

    /* 顺序：order 是数组就按它排；order 里没提到的入口排在后面并保持原有相对顺序
       （Array.prototype.sort 在现代引擎里是稳定排序）。 */
    if (Array.isArray(order)) {
      var pos = {};
      order.forEach(function (k, i) {
        if (typeof k === 'string' && known[k] && pos[k] === undefined) pos[k] = i;
      });
      list = list.slice().sort(function (a, b) {
        var pa = pos[a.key] === undefined ? 999 : pos[a.key];
        var pb = pos[b.key] === undefined ? 999 : pos[b.key];
        return pa - pb;
      });
    }

    /* profileEntryLabels：后台是「是否显示文字」开关（布尔），不是名称表。
       缺省视为显示文字；只有明确为 false / 0 / '' 时才只渲染图标。 */
    var labels = cfg.profileEntryLabels;
    var showLabels = !(labels === false || labels === 0 || labels === '0' || labels === '');
    return { list: list, labels: showLabels };
  }
  function profileToolsHtml() {
    var cfg = profileEntryList();
    return cfg.list.map(function (e) {
      var icon = MCM_ICON[e.icon] ? MCM_ICON[e.icon](22) : MCM_ICON.grid(22);
      /* 文字被后台关掉时按钮里只剩 SVG，读屏只会念「按钮」——补 aria-label 用内置中文名。
         图标本身是纯装饰，统一 aria-hidden（只加在图标行这一层，不动 mcm-icons.js 的 wrap()）。 */
      return '<button type="button" class="mcm-ptool" data-ptool="' + e.key + '"' +
          (cfg.labels ? '' : ' aria-label="' + esc(e.label) + '"') + '>' +
        '<span class="mcm-ptool-ic" aria-hidden="true">' + icon + '</span>' +
        (cfg.labels ? '<i>' + e.label + '</i>' : '') +
      '</button>';
    }).join('');
  }
  /* 画完按钮后同步容器显隐：后台把入口全部关掉（profileEntries: []，或过滤掉未知 key 后一个不剩）时
     整行 hidden —— 容器自带的 padding:12px 0 4px 不再留出 16px 空白；
     display:none 同时让读屏读不到这个空分组。有按钮时 hidden 置回 false，外观与原来完全一致。
     （hidden 生效靠 css/mcm.css 里已有的 .mcm-app [hidden] { display:none !important }。） */
  /* 只同步容器显隐（按钮已经在 DOM 里时用，不重写 innerHTML） */
  function syncProfileToolsRowHidden(row) {
    if (!row) return;
    row.hidden = !row.querySelector('.mcm-ptool');
  }
  /* 重画按钮 + 同步显隐（配置到货后整行重画用） */
  function syncProfileToolsRow(row) {
    if (!row) return;
    row.innerHTML = profileToolsHtml();
    syncProfileToolsRowHidden(row);
    /* 重画会把签到格上的状态（data-checkin / 文案）一起冲掉，这里统一贴回去 */
    applyCheckinState();
  }
  /* 后台配置可能晚于「我的」页首屏到达（get_circles 是异步的），到货后原地重画一次 */
  function renderProfileTools() {
    var row = qs('#mcmPageProfile .mcm-profile-tools');
    if (!row) return;
    /* innerHTML 重画会把横向滚动位置归零：先记住再还原，用户滑到第 6 格时不会被弹回最左 */
    var left = row.scrollLeft;
    syncProfileToolsRow(row);
    row.scrollLeft = left;
  }

  /* --------------------------------------------------------------
     「我的」页布局模板
     大厂常见三种结构，用户可在设置里切换，后端配置作为默认值：
       immersive  沉浸式：背景图 + 浮层白卡（小红书/抖音）
       centered   居中式：渐变底 + 头像居中 + 数据三栏（微博/B站）
       compact    极简式：白底紧凑列表（支付宝/微信）
     -------------------------------------------------------------- */
  var PROFILE_TPL = [
    { key: 'xhs',       name: '小红书式', desc: '头像独占一行，昵称在下方，清爽左对齐' },
    { key: 'immersive', name: '沉浸式',   desc: '背景图铺满，信息浮在卡片上' },
    { key: 'centered',  name: '居中式',   desc: '头像居中，数据居中排列' },
    { key: 'compact',   name: '极简式',   desc: '紧凑列表，一屏看更多' }
  ];
  function profileTpl() {
    try {
      var v = localStorage.getItem('mcm_profile_tpl');
      if (v && /^(xhs|immersive|centered|compact)$/.test(v)) return v;
    } catch (e) { }
    /* profile_tpl 配置项已删除（无下发字段）：模板选择只看 localStorage 或默认 xhs */
    var d = 'xhs';
    return /^(xhs|immersive|centered|compact)$/.test(d) ? d : 'xhs';
  }
  function setProfileTpl(k) {
    try { localStorage.setItem('mcm_profile_tpl', k); } catch (e) { }
  }
  var profileMine = '';
  var userData = null;
  /**
   * 「我的」页头部：按模板渲染。
   * @param u      用户资料
   * @param stats  数据项 [{n,label}]
   * @param opts   {isSelf}
   */
  function profileHeadHtml(u, stats, tpl) {
    /* 头像加载失败兜底：与他人主页 / 评论 / 私聊同一套 window.__mcmAvatarFallback，
       否则头像 URL 挂掉时「我的」页头部会直接露出裂图。 */
    var avatar = u.avatar
      ? '<img class="mcm-profile-avatar" src="' + esc(u.avatar) + '" data-name="' + esc(u.name || '') + '" onerror="window.__mcmAvatarFallback&&window.__mcmAvatarFallback(this)" alt="">'
      : '<span class="mcm-profile-avatar mcm-avatar-fallback">' + MCM_ICON.user(30) + '</span>';
    var lv = lvTag(u.lv);
    /* 已佩戴勋章（get_user 的 medal{name,icon}）：位置在昵称和 LV 之间。
       medal 为空数组 / name 为空 → 不渲染（回到没勋章的样子）；
       icon 为空串时用 22px 圆底 + 14px 星形兜底；icon 是 URL，走 esc。 */
    var medal = '';
    if (u.medal && u.medal.name) {
      var mName = String(u.medal.name);
      var mInner = u.medal.icon
        ? '<img src="' + esc(u.medal.icon) + '" alt="">'
        : '<span class="mcm-medal-fb">' + (MCM_ICON.star ? MCM_ICON.star(14) : '') + '</span>';
      medal = '<span class="mcm-medal-badge" role="img" aria-label="佩戴勋章：' + esc(mName) + '" title="勋章：' + esc(mName) + '">' + mInner + '</span>';
    }
    /* 昵称文本必须包一层 .mcm-ph-nm（min-width:0 + 省略号）：长昵称自己截断，
       勋章和 LV 是 flex:none，不会被挤走也不会换行。四套模板共用这一份。 */
    var nameHtml = '<span class="mcm-ph-nm">' + esc(u.name || '未登录') + '</span>' + medal + lv;
    var uidRow = u.logged
      ? '<span class="mcm-profile-uid">落叶号 ' + esc(u.uid) + '</span>'
      : '<span class="mcm-profile-uid">登录后查看落叶号</span>';
    var statHtml = stats.map(function (x) {
      return '<span class="mcm-ps"><b>' + esc(x.n || 0) + '</b><i>' + x.label + '</i></span>';
    }).join('');

    if (tpl === 'xhs') {
      /* 小红书式：头像独占一行 → 昵称另起一行 → 号 → 简介 → 数据 → 按钮。
         关键差别是「头像和昵称不挤同一行」，这是显不显土的分水岭。 */
      /* 简介：插件 get_user 返回的键是 desc（PHP:8244-8267），旧代码只读 bio / description，
         所以后台填了简介这里一直是空的。desc 优先，另两个键留作旧数据兜底。 */
      var bio = (u.desc || u.bio || u.description || '').toString().trim();
      var xbg = (u.bg || '');
      return '<div class="mcm-profile-head mcm-ph-xhs' + (xbg ? ' has-bg' : '') + '">' +
        /* 有自定义背景图时，顶部铺一条横幅，头像压在下边缘（小红书的做法） */
        (xbg ? '<div class="mcm-xhs-banner" style="background-image:url(&quot;' + esc(xbg) + '&quot;)"></div>' : '') +
        '<div class="mcm-xhs-top">' +
          '<div class="mcm-xhs-avatar">' + avatar + '</div>' +
          '<button type="button" class="mcm-xhs-qr" data-ptool="qrcode" aria-label="二维码">' +
            '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7">' +
              '<rect x="3" y="3" width="7" height="7" rx="1.2"/><rect x="14" y="3" width="7" height="7" rx="1.2"/>' +
              '<rect x="3" y="14" width="7" height="7" rx="1.2"/><path d="M14 14h3.2v3.2H14zM19.2 19.2H21V21h-1.8z"/>' +
            '</svg>' +
          '</button>' +
        '</div>' +
        '<div class="mcm-ph-name mcm-xhs-name">' + nameHtml + '</div>' +
        (u.logged
          ? '<div class="mcm-profile-uid mcm-xhs-uid" data-ptool="copyuid">落叶号 ' + esc(u.uid) +
            '<span class="mcm-xhs-cp">复制</span></div>'
          : '<div class="mcm-profile-uid mcm-xhs-uid">登录后查看落叶号</div>') +
        (bio ? '<div class="mcm-xhs-bio">' + esc(bio) + '</div>' : '') +
        '<div class="mcm-xhs-stats">' + statHtml + '</div>' +
        '<div class="mcm-xhs-btns">' +
          '<button type="button" class="mcm-xhs-btn mcm-xhs-btn-main" data-ptool="editprofile">编辑资料</button>' +
          '<button type="button" class="mcm-xhs-btn mcm-xhs-btn-line" data-ptool="share">分享主页</button>' +
        '</div>' +
      '</div>';
    }

    if (tpl === 'centered') {
      /* 居中式：渐变底 + 头像居中 + 数据三栏 */
      var cbg = (u.bg || '');
      return '<div class="mcm-profile-head mcm-ph-centered">' +
        '<div class="mcm-ph-bg"' + (cbg ? ' style="background-image:url(&quot;' + esc(cbg) + '&quot;);background-size:cover;background-position:center"' : '') + '></div>' +
        '<div class="mcm-ph-body">' +
          '<div class="mcm-ph-avatar-wrap">' + avatar + '</div>' +
          '<div class="mcm-ph-name">' + nameHtml + '</div>' +
          '<div class="mcm-ph-uid-row">' + uidRow + '</div>' +
          '<div class="mcm-ph-stats">' + statHtml + '</div>' +
        '</div>' +
      '</div>';
    }

    if (tpl === 'compact') {
      /* 极简式：头像左、信息右，数据一行，占用高度最小 */
      var kbg = (u.bg || '');
      return '<div class="mcm-profile-head mcm-ph-compact' + (kbg ? ' has-bg' : '') + '">' +
        (kbg ? '<div class="mcm-xhs-banner mcm-compact-banner" style="background-image:url(&quot;' + esc(kbg) + '&quot;)"></div>' : '') +
        '<div class="mcm-ph-row">' +
          avatar +
          '<div class="mcm-ph-info">' +
            '<div class="mcm-ph-name">' + nameHtml + '</div>' +
            uidRow +
          '</div>' +
        '</div>' +
        '<div class="mcm-ph-stats">' + statHtml + '</div>' +
      '</div>';
    }

    /* 沉浸式（默认）：背景图铺满 + 白色浮层卡片 */
    var bg = (u.bg || '');
    return '<div class="mcm-profile-head mcm-ph-immersive"' +
        (bg ? ' style="background-image:url(&quot;' + esc(bg) + '&quot;)"' : '') + '>' +
      '<div class="mcm-ph-shade"></div>' +
      '<div class="mcm-ph-card">' +
        avatar +
        '<div class="mcm-ph-info">' +
          '<div class="mcm-ph-name">' + nameHtml + '</div>' +
          uidRow +
          '<div class="mcm-ph-stats">' + statHtml + '</div>' +
        '</div>' +
      '</div>' +
    '</div>';
  }

  /**
   * 原地重画「我的」页头部（不改列表、不重新请求）。
   * 用于改完昵称 / 简介后让头部立刻跟着变；事件是委托在 #mcmPageProfile 上的，
   * 换掉头部节点不会丢监听。
   */
  function refreshProfileHead() {
    var el = qs('#mcmPageProfile');
    var head = el && qs('.mcm-profile-head', el);
    if (!head || !userData) return;
    var u = userData;
    var stats = [
      { n: u.likes, label: '获赞' }, { n: u.follow, label: '关注' }, { n: u.fans, label: '粉丝' }
    ];
    var box = document.createElement('div');
    box.innerHTML = profileHeadHtml(u, stats, profileTpl());
    var fresh = box.firstElementChild;
    if (fresh) head.parentNode.replaceChild(fresh, head);
  }

  /* ==============================================================
     我的等级（数据全部来自主题的 level / level_integral 字段）
     ============================================================== */
  function openLevelPage() {
    var el = qs('#mcmPageLevel');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageLevel';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.level = 'mcmPageLevel';
    el.innerHTML = skeletonHtml();
    showPage('level');

    api(ACTIONS.getLevel, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = skeletonHtml(); return; }
      var d = res.data || {};
      if (!d.logged) {
        el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">登录后查看等级与经验</div></div>';
        return;
      }
      var tips = (d.tips || []).map(function (t, i) {
        return '<div class="mcm-lv-task' + (i === 0 ? ' done' : '') + '">' +
          '<span class="mcm-lv-task-e">' + (i === 0 ? '✅' : ['💬', '📤', '👥'][i % 3]) + '</span>' +
          '<span class="mcm-lv-task-n">' + esc(t.name) + '</span>' +
          '<span class="mcm-lv-task-p">+' + t.value + '</span></div>';
      }).join('');

      var logs = (d.detail || []).map(function (r) {
        return '<div class="mcm-lv-log">' +
          '<span class="mcm-lv-log-l">' + esc(r.name) + '<i>' + esc(r.time) + '</i></span>' +
          '<span class="mcm-lv-log-r' + (r.value < 0 ? ' neg' : '') + '">' + (r.value > 0 ? '+' : '') + r.value + '</span>' +
        '</div>';
      }).join('');

      el.innerHTML =
        '<div class="mcm-lv-card">' +
          '<div class="mcm-lv-top">' +
            '<span class="mcm-lv-badge">LV.' + esc(d.level) + '</span>' +
            '<span class="mcm-lv-name">' + esc(d.levelName) + '</span>' +
          '</div>' +
          '<div class="mcm-lv-bar"><i style="width:' + esc(d.percent) + '%"></i></div>' +
          '<div class="mcm-lv-meta"><span>' + esc(d.integral) + ' EXP</span>' +
            '<span>' + (d.isMax ? '已满级' : esc(d.nextIntegral) + ' EXP') + '</span></div>' +
          '<div class="mcm-lv-tip">' + (d.isMax ? '已达到最高等级' :
            ('距 LV.' + (d.level + 1) + ' 还差 ' + Math.max(0, d.nextIntegral - d.integral) + ' EXP')) + '</div>' +
        '</div>' +
        (d.todayIntegral > 0
          ? '<div class="mcm-lv-today">今日累计 <b>+' + esc(d.todayIntegral) + '</b>' +
            (d.dayMax ? '<i>单日超过 ' + esc(d.dayMax) + ' 后不再累计</i>' : '') + '</div>'
          : '') +
        (tips ? '<div class="mcm-lv-sec-t">如何获得经验</div><div class="mcm-lv-tasks">' + tips + '</div>' : '') +
        '<div class="mcm-lv-sec-t">经验明细</div>' +
        (logs ? '<div class="mcm-lv-logs">' + logs + '</div>'
              : '<div class="mcm-lv-empty">还没有经验记录</div>');
    }).catch(function () { el.innerHTML = skeletonHtml(); });
  }

  /* ==============================================================
     收货地址簿（复用主题 shop_addresses user meta）
     ============================================================== */
  function openAddressPage(pickMode) {
    /* 游客守卫：get_addresses 没有 nopriv 注册，未登录时 !res 命中骨架屏，卡死不动 */
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageAddress');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageAddress';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.address = 'mcmPageAddress';
    el.innerHTML = dynPageHead('收货地址') + skeletonHtml();
    showPage('address');
    /* pickMode：从下单面板进来时，选中地址后回填并返回 */
    el.__pickMode = !!pickMode;

    function paint(items) {
      var list = items.map(function (a) {
        var full = [a.province, a.city, a.address].filter(Boolean).join(' ');
        return '<div class="mcm-addr" data-addr-id="' + esc(a.id) + '">' +
          '<div class="mcm-addr-main" data-addr-pick>' +
            '<div class="mcm-addr-top">' +
              '<b>' + esc(a.name) + '</b>' +
              '<span class="mcm-addr-phone">' + esc(a.phone) + '</span>' +
              (a.default ? '<span class="mcm-addr-def">默认</span>' : '') +
            '</div>' +
            '<div class="mcm-addr-detail">' + esc(full) + '</div>' +
          '</div>' +
          '<div class="mcm-addr-ops">' +
            '<button type="button" class="mcm-addr-op" data-addr-edit>编辑</button>' +
            '<button type="button" class="mcm-addr-op" data-addr-del>删除</button>' +
          '</div>' +
        '</div>';
      }).join('');
      el.innerHTML = dynPageHead('收货地址') + '<div class="mcm-addr-list">' +
        (list || '<div class="mcm-addr-empty">还没有收货地址，先添加一个吧</div>') +
      '</div>' +
      '<button class="mcm-addr-add" id="mcmAddrAdd">+ 新建收货地址</button>';
    }

    function load() {
      api(ACTIONS.getAddresses, {}).then(function (res) {
        if (!res || res.code !== 200) { el.innerHTML = skeletonHtml(); return; }
        var d = res.data || {};
        if (!d.logged) { el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">登录后管理收货地址</div></div>'; return; }
        el.__items = d.items || [];
        paint(el.__items);
      }).catch(function () { el.innerHTML = skeletonHtml(); });
    }
    load();

    if (!el.__mcmAddrBound) {
      el.__mcmAddrBound = true;
      el.addEventListener('click', function (e) {
        /* 新建 / 编辑 */
        if (e.target.closest('#mcmAddrAdd')) { addrForm(null, load); return; }
        var card = e.target.closest('[data-addr-id]');
        if (!card) return;
        var id = card.getAttribute('data-addr-id');
        var item = (el.__items || []).filter(function (x) { return String(x.id) === String(id); })[0];

        if (e.target.closest('[data-addr-del]')) {
          if (!confirm('删除这个收货地址？')) return;
          apiWrite(ACTIONS.delAddress, { id: id }).then(function (r) {
            if (r && r.code === 200) { toast('已删除'); load(); }
            else toast((r && r.msg) || '删除失败');
          }).catch(function () { toast('网络异常'); });
          return;
        }
        if (e.target.closest('[data-addr-edit]')) { addrForm(item, load); return; }
        /* 选地址：回填到下单面板 */
        if (e.target.closest('[data-addr-pick]') && el.__pickMode && el.__pickCb) {
          el.__pickCb(item);
          history.back();
        }
      });
    }
  }

  /* 地址新增/编辑表单 */
  function addrForm(item, onDone) {
    var it = item || {};
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmAddrModal';
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">' + (item ? '编辑地址' : '新建地址') + '</div>' +
      '<input class="mcm-login-input" id="mcmAddrName" placeholder="收货人姓名" value="' + esc(it.name || '') + '">' +
      '<input class="mcm-login-input" id="mcmAddrPhone" type="tel" placeholder="手机号" maxlength="11" value="' + esc(it.phone || '') + '">' +
      '<div class="mcm-addr-row2">' +
        '<input class="mcm-login-input" id="mcmAddrProv" placeholder="省 / 直辖市" value="' + esc(it.province || '') + '">' +
        '<input class="mcm-login-input" id="mcmAddrCity" placeholder="市 / 区" value="' + esc(it.city || '') + '">' +
      '</div>' +
      '<textarea class="mcm-login-input mcm-addr-ta" id="mcmAddrDetail" rows="2" placeholder="详细地址（街道、门牌号）">' + esc(it.address || '') + '</textarea>' +
      '<label class="mcm-addr-defcheck"><input type="checkbox" id="mcmAddrDefault"' + (it.default ? ' checked' : '') + '> 设为默认地址</label>' +
      '<div class="mcm-login-err" id="mcmAddrErr"></div>' +
      '<button class="mcm-login-submit" id="mcmAddrSave">保存</button>' +
      '<button class="mcm-login-cancel" id="mcmAddrCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmAddrCancel').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });

    qs('#mcmAddrSave').addEventListener('click', function () {
      var err = qs('#mcmAddrErr');
      var payload = {
        name: qs('#mcmAddrName').value.trim(),
        phone: qs('#mcmAddrPhone').value.trim(),
        province: qs('#mcmAddrProv').value.trim(),
        city: qs('#mcmAddrCity').value.trim(),
        address: qs('#mcmAddrDetail').value.trim(),
        is_default: qs('#mcmAddrDefault').checked ? 1 : 0
      };
      if (it.id) payload.id = it.id;
      if (!payload.name || !payload.phone || !payload.address) {
        err.textContent = '姓名、手机号、详细地址必填'; return;
      }
      if (!/^1[3-9]\d{9}$/.test(payload.phone)) { err.textContent = '手机号格式不正确'; return; }
      apiWrite(ACTIONS.saveAddress, payload).then(function (r) {
        if (r && r.code === 200) {
          m.remove(); toast('已保存');
          if (onDone) onDone();
        } else { err.textContent = (r && r.msg) || '保存失败'; }
      }).catch(function () { err.textContent = '网络异常'; });
    });
  }

  /* ==============================================================
     我的钱包（余额 / 积分，来自子比支付模块；未开通时明确说明）
     ============================================================== */
  /**
   * 充值页
   *
   * 没有支付网关时能落地的只有两种充值方式：
   *   卡密（用户输入 → 立即到账）
   *   线下转账（提交申请 → 商家确认后到账）
   * 这两个都不需要商户资质。
   */
  function openChargePage() {
    var el = qs('#mcmPageCharge');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageCharge';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.charge = 'mcmPageCharge';
    el.innerHTML = dynPageHead('充值') + skeletonHtml();
    showPage('charge');

    api(ACTIONS.chargeInfo, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = dynPageHead('充值') + skeletonHtml(); return; }
      var d = res.data || {};
      var opts = d.options || [];
      var hasCard = opts.some(function (o) { return o.key === 'card'; });
      var hasOff  = opts.some(function (o) { return o.key === 'offline'; });

      el.innerHTML = dynPageHead('充值') +
        '<div class="mcm-charge-bal">' +
          '<span>当前余额</span>' +
          '<b>¥' + esc(d.balance || 0) + '</b>' +
          '<i>积分 ' + esc(d.points || 0) + '</i>' +
        '</div>' +

        (hasCard ?
        '<div class="mcm-charge-sec">' +
          '<div class="mcm-charge-t">卡密充值</div>' +
          '<div class="mcm-charge-tip">输入卡密，确认后立即到账</div>' +
          '<input class="mcm-buy-in" id="mcmCardCode" placeholder="请输入卡密" autocomplete="off">' +
          '<button type="button" class="mcm-charge-btn" id="mcmCardGo">立即充值</button>' +
          '<div class="mcm-charge-err" id="mcmCardErr"></div>' +
        '</div>' : '') +

        (hasOff ?
        '<div class="mcm-charge-sec">' +
          '<div class="mcm-charge-t">线下转账</div>' +
          '<div class="mcm-charge-tip">转账后提交申请，商家确认后到账' +
            (d.payee ? '　收款信息：' + esc(d.payee) : '') + '</div>' +
          '<input class="mcm-buy-in" id="mcmOffAmount" placeholder="转账金额（元）" type="number" inputmode="decimal">' +
          '<textarea class="mcm-buy-in mcm-buy-textarea" id="mcmOffNote" placeholder="备注：转账时间 / 流水号 / 昵称" rows="2"></textarea>' +
          '<button type="button" class="mcm-charge-btn mcm-charge-btn-line" id="mcmOffGo">提交申请</button>' +
          '<div class="mcm-charge-err" id="mcmOffErr"></div>' +
        '</div>' : '') +

        ((d.applies && d.applies.length) ?
        '<div class="mcm-charge-sec">' +
          '<div class="mcm-charge-t">申请记录</div>' +
          d.applies.map(function (a) {
            var st = Number(a.status) === 1 ? '已到账' : '待确认';
            return '<div class="mcm-charge-log">' +
              '<span>¥' + esc(a.amount) + '<i>' + esc(a.create_time || '') + '</i></span>' +
              '<b class="' + (Number(a.status) === 1 ? 'ok' : '') + '">' + st + '</b>' +
            '</div>';
          }).join('') +
        '</div>' : '') +

        (!hasCard && !hasOff ?
          '<div class="mcm-login-hint">站点暂未开放充值，请联系管理员</div>' : '');

      /* 卡密充值 */
      var cg = qs('#mcmCardGo', el);
      if (cg) cg.addEventListener('click', function () {
        var code = (qs('#mcmCardCode', el).value || '').trim();
        var e2 = qs('#mcmCardErr', el);
        if (!code) { e2.textContent = '请输入卡密'; return; }
        cg.disabled = true; cg.textContent = '提交中…';
        apiWrite(ACTIONS.chargeCard, { code: code }).then(function (r) {
          if (r && r.code === 200) {
            toast('充值成功 +' + (r.data.type === 'points' ? r.data.amount + ' 积分' : '¥' + r.data.amount));
            openChargePage();
          } else {
            e2.textContent = (r && r.msg) || '充值失败';
            cg.disabled = false; cg.textContent = '立即充值';
          }
        }).catch(function () {
          e2.textContent = '网络异常，请重试';
          cg.disabled = false; cg.textContent = '立即充值';
        });
      });

      /* 线下申请 */
      var og = qs('#mcmOffGo', el);
      if (og) og.addEventListener('click', function () {
        var amt = (qs('#mcmOffAmount', el).value || '').trim();
        var note = (qs('#mcmOffNote', el).value || '').trim();
        var e3 = qs('#mcmOffErr', el);
        if (!amt || Number(amt) <= 0) { e3.textContent = '请填写转账金额'; return; }
        og.disabled = true; og.textContent = '提交中…';
        apiWrite(ACTIONS.chargeOffline, { amount: amt, note: note }).then(function (r) {
          if (r && r.code === 200) {
            toast('已提交，等待商家确认');
            openChargePage();
          } else {
            e3.textContent = (r && r.msg) || '提交失败';
            og.disabled = false; og.textContent = '提交申请';
          }
        }).catch(function () {
          e3.textContent = '网络异常，请重试';
          og.disabled = false; og.textContent = '提交申请';
        });
      });
    }).catch(function () { el.innerHTML = dynPageHead('充值') + skeletonHtml(); });
  }

  function openWalletPage() {
    /* 游客守卫：get_wallet 没有 nopriv 注册，未登录时 res 解析成 0 → !res 命中骨架屏，卡死不动 */
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageWallet');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageWallet';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.wallet = 'mcmPageWallet';
    el.innerHTML = skeletonHtml();
    showPage('wallet');

    /* 金额格式化：整数不带小数，有小数时去掉末尾的 0（128.50 → 128.5） */
    var money = function (v) {
      var n = Number(v) || 0;
      var t = n.toFixed(2).replace(/0+$/, '').replace(/\.$/, '');
      return t === '' || t === '-' ? '0' : t;
    };

    api(ACTIONS.getWallet, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = skeletonHtml(); return; }
      var d = res.data || {};
      if (!d.logged) { el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">登录后查看钱包</div></div>'; return; }

      if (!d.enabled) {
        el.innerHTML = '<div class="mcm-pad">' +
          '<div class="mcm-login-hint">站点未开通余额功能<br>' +
          '<span style="font-size:11.5px;color:#c6cad0">需要在后台启用支付模块（子比支付）后才会显示</span></div>' +
          (d.points ? '<div class="mcm-wallet-card" style="margin-top:16px">' +
            '<div class="mcm-wallet-lb">积分</div>' +
            '<div class="mcm-wallet-num">' + esc(d.points) + '</div>' +
          '</div>' : '') +
        '</div>';
        return;
      }

      var recs = (d.records || []).map(function (r) {
        return '<div class="mcm-wallet-log">' +
          '<span class="mcm-wallet-log-l">' + esc(r.type || '余额变动') +
            (r.desc ? '<i>' + esc(r.desc) + '</i>' : '') + '</span>' +
          '<span class="mcm-wallet-log-r' + (r.value < 0 ? ' neg' : '') + '">' +
            (r.value > 0 ? '+' : '') + money(r.value) + '</span>' +
        '</div>';
      }).join('');

      el.innerHTML =
        '<div class="mcm-wallet-card">' +
          '<div class="mcm-wallet-lb">账户余额（元）</div>' +
          '<div class="mcm-wallet-num">' + esc(money(d.balance)) + '</div>' +
          '<div class="mcm-wallet-sub">积分 ' + esc(d.points) + '</div>' +
        '</div>' +
        /* 有站内充值能力就用站内页，没有才回落到主题的发卡链接 */
        '<div class="mcm-wallet-charge-row">' +
          '<button type="button" class="mcm-wallet-charge" id="mcmWalletCharge">充值</button>' +
        '</div>' +
        '<div class="mcm-wallet-sec-t">收支明细</div>' +
        (recs ? '<div class="mcm-wallet-logs">' + recs + '</div>'
              : '<div class="mcm-lv-empty">还没有收支记录</div>');

      var cb = qs('#mcmWalletCharge', el);
      if (cb) cb.addEventListener('click', function () { openChargePage(); });
    }).catch(function () { el.innerHTML = skeletonHtml(); });
  }

  /* ==============================================================
     我的勋章（主题 user_medal.php：medal_details + user_medal_args）
     ============================================================== */
  function openMedalsPage() {
    var el = qs('#mcmPageMedals');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageMedals';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.medals = 'mcmPageMedals';
    el.innerHTML = dynPageHead('我的勋章') + skeletonHtml();
    showPage('medals');

    api(ACTIONS.getMedals, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = dynPageHead('我的勋章') + skeletonHtml(); return; }
      var d = res.data || {};
      if (!d.logged) { el.innerHTML = dynPageHead('我的勋章') + '<div class="mcm-pad"><div class="mcm-login-hint">登录后查看勋章</div></div>'; return; }
      if (!d.enabled) { el.innerHTML = dynPageHead('我的勋章') + '<div class="mcm-pad"><div class="mcm-login-hint">站点未启用勋章功能</div></div>'; return; }

      var groups = d.groups || [];
      var head = '<div class="mcm-medal-head">' +
        '<div class="mcm-medal-count"><b>' + esc(d.owned) + '</b><i>/ ' + esc(d.total) + '</i></div>' +
        '<div class="mcm-medal-tip">已获得的勋章' +
          (d.wearing ? '　当前佩戴：' + esc(d.wearing) : '') + '</div>' +
        (d.wearing ? '<button type="button" class="mcm-medal-off" data-medal-off="1">取下勋章</button>' : '') +
      '</div>';

      var body = groups.map(function (g) {
        var got = g.items.filter(function (x) { return x.owned; }).length;
        return '<div class="mcm-medal-sec">' +
          '<div class="mcm-medal-sec-t">' + esc(g.cat) +
            '<span>' + got + '/' + g.items.length + '</span></div>' +
          '<div class="mcm-medal-grid">' +
          g.items.map(function (it) {
            return '<div class="mcm-medal' + (it.owned ? ' got' : '') + (it.wearing ? ' wearing' : '') + '"' +
              (it.owned ? ' data-medal-name="' + esc(it.name) + '"' : '') + '>' +
              '<div class="mcm-medal-ic">' +
                (it.icon ? '<img src="' + esc(it.icon) + '" alt="">' : '<span>' + esc((it.name || '?').charAt(0)) + '</span>') +
              '</div>' +
              '<div class="mcm-medal-nm">' + esc(it.name) + '</div>' +
              (it.desc ? '<div class="mcm-medal-ds">' + esc(it.desc) + '</div>' : '') +
              (it.wearing ? '<div class="mcm-medal-wtag">已佩戴</div>'
                : (it.owned ? '<div class="mcm-medal-wear">佩戴</div>' : '')) +
            '</div>';
          }).join('') +
          '</div></div>';
      }).join('');

      el.innerHTML = dynPageHead('我的勋章') + head + (body || '<div class="mcm-lv-empty">还没有配置勋章</div>');
      bindMedalWear(el);
    }).catch(function () { el.innerHTML = dynPageHead('我的勋章') + skeletonHtml(); });
  }

  /** 勋章佩戴 / 取下 */
  function bindMedalWear(host) {
    var submit = function (name) {
      apiWrite(ACTIONS.wearMedal, { name: name }).then(function (r) {
        if (r && r.code === 200) {
          toast((r.data && r.data.msg) || '已更新');
          openMedalsPage();
        } else {
          toast((r && r.msg) || '操作失败');
        }
      }).catch(function () { toast('网络异常'); });
    };
    qsa('.mcm-medal[data-medal-name]', host).forEach(function (n) {
      n.addEventListener('click', function () {
        if (n.classList.contains('wearing')) return;   /* 已佩戴的不重复提交 */
        submit(n.getAttribute('data-medal-name'));
      });
    });
    var off = qs('[data-medal-off]', host);
    if (off) off.addEventListener('click', function () { submit(''); });
  }

  /* ==============================================================
     消息通知设置（主题字段 message_shield = 屏蔽列表）
     ============================================================== */
  function openNotifyPage() {
    var el = qs('#mcmPageNotify');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageNotify';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.notify = 'mcmPageNotify';
    el.innerHTML = skeletonHtml();
    showPage('notify');

    function paint(items) {
      el.innerHTML = '<div class="mcm-notify-tip">关闭后将不再收到该类通知，网页端设置同步生效。</div>' +
        '<div class="mcm-notify-card">' +
        items.map(function (it) {
          return '<label class="mcm-notify-row">' +
            '<span class="mcm-notify-mid"><b>' + esc(it.name) + '</b><i>' + esc(it.desc) + '</i></span>' +
            '<span class="mcm-switch' + (it.receive ? ' on' : '') + '" data-nk="' + esc(it.key) + '"' +
              ' data-on="' + (it.receive ? 1 : 0) + '"><i></i></span>' +
          '</label>';
        }).join('') + '</div>';
    }

    api(ACTIONS.getNotify, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = skeletonHtml(); return; }
      var d = res.data || {};
      if (!d.logged) { el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">登录后设置通知</div></div>'; return; }
      paint(d.items || []);
    }).catch(function () { el.innerHTML = skeletonHtml(); });

    /* 点开关 → 立即保存 */
    if (!el.__mcmNotifyBound) {
      el.__mcmNotifyBound = true;
      el.addEventListener('click', function (e) {
        var sw = e.target.closest('.mcm-switch');
        if (!sw) return;
        var on = sw.getAttribute('data-on') === '1' ? 0 : 1;
        sw.setAttribute('data-on', on ? '1' : '0');
        sw.classList.toggle('on', !!on);

        var payload = {};
        qsa('.mcm-switch', el).forEach(function (n) {
          payload['receive_' + n.getAttribute('data-nk')] = (n.getAttribute('data-on') === '1' ? 1 : 0);
        });
        apiWrite(ACTIONS.setNotify, payload).then(function (r) {
          if (r && r.code === 200) toast('已保存');
          else toast((r && r.msg) || '保存失败');
        }).catch(function () { toast('网络异常'); });
      });
    }
  }

  /* ==============================================================
     账户与安全（手机/邮箱/微信/QQ，读主题 oauth_{type}_openid）
     ============================================================== */
  function openBindingsPage() {
    var el = qs('#mcmPageBindings');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageBindings';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.bindings = 'mcmPageBindings';
    el.innerHTML = skeletonHtml();
    showPage('bindings');

    api(ACTIONS.getBindings, {}).then(function (res) {
      if (!res || res.code !== 200) { el.innerHTML = skeletonHtml(); return; }
      var d = res.data || {};
      if (!d.logged) {
        el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">登录后查看账户信息</div></div>';
        return;
      }
      var row = function (icon, bg, name, desc, bound, masked, actionText) {
        return '<div class="mcm-bind-row">' +
          '<span class="mcm-bind-ic" style="background:' + bg + '">' + icon + '</span>' +
          '<span class="mcm-bind-mid"><b>' + esc(name) + '</b>' +
            (desc ? '<i>' + esc(desc) + '</i>' : '') + '</span>' +
          '<span class="mcm-bind-rt">' +
            (bound ? '<span class="mcm-pill on">' + (masked ? esc(masked) : '已绑定') + '</span>'
                   : '<span class="mcm-pill off">未绑定</span>' +
                     (actionText ? '<span class="mcm-bind-act">' + actionText + '</span>' : '')) +
          '</span>' +
        '</div>';
      };
      var ph = d.phone || {}, em = d.email || {}, wx = d.wechat || {}, qq = d.qq || {};
      el.innerHTML =
        '<div class="mcm-bind-sec-t">账号信息</div>' +
        '<div class="mcm-bind-card">' +
          row('📱', '#eef6ff', '手机号', '', ph.bound, ph.masked, '去绑定') +
          row('✉️', '#fff4e6', '邮箱', '', em.bound, em.masked, '去绑定') +
        '</div>' +
        '<div class="mcm-bind-sec-t">第三方账号</div>' +
        '<div class="mcm-bind-card">' +
          row('💚', '#e8f7ee', wx.title || '微信', wx.bound ? (wx.name || '') : '', wx.bound, '', '去绑定') +
          row('🐧', '#eef4ff', qq.title || 'QQ', qq.bound ? (qq.name || '') : '', qq.bound, '', '去绑定') +
        '</div>' +
        '<div class="mcm-bind-sec-t">说明</div>' +
        '<div class="mcm-bind-note">绑定信息与网站账号完全一致，由子比主题统一管理。' +
          '绑定手机号可用于找回密码，绑定第三方账号可一键登录。</div>';
    }).catch(function () { el.innerHTML = skeletonHtml(); });
  }

  /** 「我的」页布局切换：三套模板，选完立即重绘并记住 */
  function openProfileTplModal() {
    var cur = profileTpl();
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask';
    m.id = 'mcmTplModal';
    m.innerHTML = '<div class="mcm-login-modal">' +
      '<div class="mcm-login-title">页面布局</div>' +
      '<p class="mcm-login-sub">选一个你喜欢的「我的」页样式</p>' +
      PROFILE_TPL.map(function (t) {
        return '<button type="button" class="mcm-tpl-row' + (t.key === cur ? ' active' : '') + '" data-tpl="' + t.key + '">' +
          '<span class="mcm-tpl-demo mcm-tpl-demo-' + t.key + '"></span>' +
          '<span class="mcm-tpl-info"><b>' + esc(t.name) + '</b><i>' + esc(t.desc) + '</i></span>' +
          '<span class="mcm-tpl-check">' + (t.key === cur ? '✓' : '') + '</span>' +
        '</button>';
      }).join('') +
      '<button class="mcm-login-cancel" id="mcmTplClose">关闭</button>' +
    '</div>';
    mountOverlay(m, m.id);
    qs('#mcmTplClose').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) {
      if (e.target === m) { m.remove(); return; }
      var b = e.target.closest('[data-tpl]');
      if (!b) return;
      setProfileTpl(b.getAttribute('data-tpl'));
      m.remove();
      initProfile();
      toast('已切换为「' + (PROFILE_TPL.filter(function (x) { return x.key === profileTpl(); })[0] || {}).name + '」');
    });
  }

  function initProfile() {
    var el = qs('#mcmPageProfile');
    el.innerHTML = stateHtml('loading');
    /* 【API】get_user：游客 logged=false → 登录引导 */
    api(ACTIONS.user, {}).catch(function () { return { code: 0, msg: '网络异常，请重试' }; }).then(function (res) {
      if (res.code !== 200) { el.innerHTML = stateHtml('error', res.msg); return; }
      var u = res.data || {};
      userData = u;
      var stats = [
        { n: u.likes, label: '获赞' }, { n: u.follow, label: '关注' }, { n: u.fans, label: '粉丝' }
      ];
      var tpl = profileTpl();
      /* 有背景图时给页面加标记：让 CSS 把父级 padding 归零，
         背景才能一直铺到状态栏后面（否则顶部留一条白边）。 */
      el.classList.toggle('has-bg-head',
        !!(u.bg && (tpl === 'xhs' || tpl === 'immersive' || tpl === 'compact')));
      el.innerHTML =
        profileHeadHtml(u, stats, tpl) +
        /* 功能入口行：单行横向可滑，首屏 5 格。
           显示哪些 / 顺序 / 是否带文字读后台 get_circles 的 DIY 配置，
           拿不到就退回写死的 8 个（见 profileEntryList）。 */
        '<div class="mcm-profile-tools" role="group" aria-label="常用入口">' +
          profileToolsHtml() +
        '</div>' +
        '<div class="mcm-profile-tabs">' +
          '<span class="mcm-profile-tab active">作品 ' + esc(u.works || 0) + '</span>' +
          profileTabs.slice(1).map(function (t) { return '<span class="mcm-profile-tab" data-idx="' + profileTabs.indexOf(t) + '">' + t.label + '</span>'; }).join('') +
        '</div>';
      /* 首屏也要按后台配置决定图标行显隐（后台全关时整行不留空白）。
         按钮刚写在上面，这里只同步 hidden，不要再重写一遍 innerHTML。 */
      syncProfileToolsRowHidden(qs('.mcm-profile-tools', el));
      /* 签到状态：已拿到的先贴回去，登录用户再请求一次 checkin_info（只读） */
      applyCheckinState();
      if (u.logged) loadCheckinInfo();
      if (u.logged) {
        profileCtrl = mountCtrl('profile', function () { return ListController(el, {
          emptyText: '还没有发布作品',
          request: function (page) {
            /* 【API】get_list：作品=tax=user:<id>；收藏=mine=fav；赞=mine=liked（后端按子比 user meta 真过滤） */
            if (profileMine === 'fav' || profileMine === 'liked' || profileMine === 'private') {
              return api(ACTIONS.list, { page: page, per_page: 10, type: 'post', mine: profileMine });
            }
            return api(ACTIONS.list, { page: page, per_page: 10, type: 'post', tax: 'user:' + (u.id || '') });
          },
          render: function (items) { return waterfallHtml(items, workHtml); },
          cacheKey: 'profile-works',
          onOpen: function (item) { openReader(item.id); }
        }); });
      } else {
        /* 游客登录引导 */
        var mask = document.createElement('div');
        mask.className = 'mcm-guest-mask';
        mask.style.position = 'relative';
        mask.innerHTML = '<div>登录后查看你的作品</div><button class="mcm-login-btn">立即登录</button>';
        el.appendChild(mask);
        mask.addEventListener('click', function (e) {
          if (e.target.closest('.mcm-login-btn')) openLoginModal(); // App 内弹窗登录，不跳转站点
        });
      }
      /* 事件委托 + 幂等标记：反复进入我的页不累积监听器 */
      if (!el.__mcmProfileBound) {
        el.__mcmProfileBound = true;
        el.addEventListener('click', function (e) {
          /* 功能行：消息 / 隐私 / 布局 / 设置 */
          var pt = e.target.closest('[data-ptool]');
          if (pt) {
            var k = pt.getAttribute('data-ptool');
            if (k === 'msg') { showPage('message'); return; }
            if (k === 'secret') { openPrivacyModal(); return; }
            if (k === 'theme') { openProfileTplModal(); return; }
            if (k === 'settings') { openSettings(); return; }
            /* 头部「编辑资料」：直接开昵称 / 简介弹窗，不再和图标行的「设置」指向同一页 */
            if (k === 'editprofile') { openProfileModal(); return; }
          if (k === 'wallet')   { openWalletPage(); return; }
          if (k === 'orders')   { openOrders(); return; }
          if (k === 'cart')     { openCartPage(); return; }
          if (k === 'address')  { openAddressPage(false); return; }
          if (k === 'drafts')   { openDraftsPage(); return; }
          if (k === 'rewards')  { openRewardsPage(); return; }
          if (k === 'checkin')  { doCheckin(); return; }
            if (k === 'copyuid') {
              var uid = (userData && userData.uid) || '';
              if (!uid) return;
              var done = function () { toast('已复制落叶号：' + uid); };
              if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(uid).then(done, done);
              } else { done(); }
              return;
            }
            if (k === 'share') {
              var url = location.origin + '/?mcp_app=1';
              var t2 = '我在' + brandName() + '的主页';
              if (navigator.share) {
                navigator.share({ title: t2, url: url }).catch(function () { });
              } else if (navigator.clipboard && navigator.clipboard.writeText) {
                navigator.clipboard.writeText(url).then(function () { toast('主页链接已复制'); },
                                                          function () { toast('复制失败'); });
              } else { toast('主页链接：' + url); }
              return;
            }
            if (k === 'qrcode') {
              /* 没有二维码生成器时，退化为分享链接，避免点了没反应 */
              toast('二维码：长按主页链接可保存');
              return;
            }
            return;
          }
          var t = e.target.closest('.mcm-profile-tab');
          if (t && !t.classList.contains('active')) {
            qsa('.mcm-profile-tab', el).forEach(function (x) { x.classList.remove('active'); });
            t.classList.add('active');
            var idx = parseInt(t.getAttribute('data-idx'), 10);
            profileMine = (!isNaN(idx) && profileTabs[idx]) ? profileTabs[idx].mine : '';
            if (profileCtrl) profileCtrl.reload();
          }
          /* 这些按钮必须排在 .mcm-secret-btn 之前判断：
             它们历史上复用同一个 class，漏判就会打开错误的弹窗
             （「消息」按钮之前就是被隐私弹窗接走的）。 */
          if (e.target.closest('#mcmSettingsBtn')) { openSettings(); return; }
          if (e.target.closest('#mcmProfileMsgBtn')) { showPage('message'); return; }
          if (e.target.closest('.mcm-secret-btn')) { openPrivacyModal(); return; }
          var uidRow = e.target.closest('.mcm-profile-uid-row');
          if (uidRow && userData && userData.uid) {
            var copyIt = function () { toast('已复制落叶号：' + userData.uid); };
            if (navigator.clipboard && navigator.clipboard.writeText) {
              navigator.clipboard.writeText(userData.uid).then(copyIt, copyIt);
            } else {
              var ta = document.createElement('textarea'); ta.value = userData.uid;
              document.body.appendChild(ta); ta.select();
              try { document.execCommand('copy'); } catch (err) { }
              ta.remove(); copyIt();
            }
            return;
          }
          /* 头部统计（获赞 / 关注 / 粉丝）：
             渲染出来的是 .mcm-ps（<b>数字</b><i>标签</i>），旧代码只找 .mcm-stat，
             所以这三个数字一直点不动。两种结构都认，标签从 <i> 或 .mcm-stat-label 里取。 */
          var stat = e.target.closest('.mcm-ps, .mcm-stat');
          if (stat) {
            var lblNode = stat.querySelector('.mcm-stat-label') || stat.querySelector('i');
            var lbl = lblNode ? lblNode.textContent : '';
            var map = { '获赞': 'liked', '关注': 'follow', '粉丝': 'followed' };
            var t = map[lbl];
            if (t) openUserList(t, lbl);
            else toast((lbl || '该数据') + '暂未支持');
            return;
          }
          /* 等级徽章（LV.01）：点了进等级页 */
          if (e.target.closest('.mcm-lv')) { openLevelPage(); return; }
          if (e.target.closest('.mcm-profile-avatar')) { openAvatarModal(); return; }
        });
      }
    });
  }

  /* ================= 页面：发布 / 编辑（重构版：分区表单 + 工具条 + 草稿） ================= */
  var publishCats = null;
  var editingPost = null;
  var draftTimer = null;

  /* 富文本编辑器：工具条 + 正文区 + 底部插入栏 */
  function buildEditor(host, initialHtml) {
    host.innerHTML =
      '<div class="mcm-editor">' +
        '<div class="mcm-editor-bar">' +
          '<button type="button" data-cmd="bold" title="加粗">' + MCM_ICON.bold(17) + '</button>' +
          '<button type="button" data-cmd="h2" title="小标题">' + MCM_ICON.h2(17) + '</button>' +
          '<button type="button" data-cmd="italic" title="斜体">' + MCM_ICON.italic(17) + '</button>' +
          '<button type="button" data-cmd="quote" title="引用">' + MCM_ICON.quote(17) + '</button>' +
          '<button type="button" data-cmd="ul" title="无序列表">' + MCM_ICON.list(17) + '</button>' +
          '<button type="button" data-cmd="ol" title="有序列表"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M9 6h11M9 12h11M9 18h11" stroke-linecap="round"/><text x="3" y="8" font-size="6" fill="currentColor" stroke="none">1</text><text x="3" y="14" font-size="6" fill="currentColor" stroke="none">2</text><text x="3" y="20" font-size="6" fill="currentColor" stroke="none">3</text></svg></button>' +
          '<button type="button" data-cmd="strike" title="删除线"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"><path d="M6 12h12" stroke-linecap="round"/><path d="M8 7c0-1.5 1.8-2.5 4-2.5s4 1 4 2.5M8 17c0 1.5 1.8 2.5 4 2.5s4-1 4-2.5" stroke-linecap="round"/></svg></button>' +
          '<button type="button" data-cmd="code" title="代码块"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="2"><path d="M9 8l-4 4 4 4M15 8l4 4-4 4" stroke-linecap="round" stroke-linejoin="round"/></svg></button>' +
          '<button type="button" data-cmd="link" title="链接">' + MCM_ICON.link(17) + '</button>' +
          '<button type="button" data-cmd="hide" title="隐藏内容（回复可见）"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.9"><path d="M2 12s3.5-6 10-6 10 6 10 6-3.5 6-10 6-10-6-10-6z"/><path d="M4 4l16 16" stroke-linecap="round"/></svg></button>' +
          '<button type="button" data-cmd="pay" title="付费可见"><svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.9"><circle cx="12" cy="12" r="9"/><path d="M12 7v10M9.2 9.6h4.2a2 2 0 010 4H9.2" stroke-linecap="round"/></svg></button>' +
          '<button type="button" data-cmd="clear" title="清除格式">' + MCM_ICON.clear(17) + '</button>' +
        '</div>' +
        '<div class="mcm-editor-body" id="mcmEditorBody" contenteditable="true" data-ph="分享你的想法…"></div>' +
        '<div class="mcm-editor-foot">' +
          '<button type="button" class="mcm-editor-tool" id="mcmEditorImage">' + MCM_ICON.image(18) + '<span>图片</span></button>' +
          '<span class="mcm-editor-count" id="mcmEditorCount">0 字</span>' +
        '</div>' +
      '</div>';
    var body = qs('#mcmEditorBody', host);
    if (initialHtml) body.innerHTML = initialHtml;
    /* 工具条：mousedown 阻止默认，保住 contenteditable 的选区（否则点按钮就丢焦点，命令无效） */
    var bar = qs('.mcm-editor-bar', host);
    bar.addEventListener('mousedown', function (e) {
      if (e.target.closest('button')) e.preventDefault();
    });
    var exec = function (cmd, val) {
      body.focus();
      try {
        if (cmd === 'h2') { document.execCommand('formatBlock', false, 'h2'); }
        else if (cmd === 'quote') { document.execCommand('formatBlock', false, 'blockquote'); }
        else if (cmd === 'p') { document.execCommand('formatBlock', false, 'p'); }
        else if (cmd === 'ul') { document.execCommand('insertUnorderedList'); }
        else if (cmd === 'ol') { document.execCommand('insertOrderedList'); }
        else if (cmd === 'strike') { document.execCommand('strikeThrough'); }
        else if (cmd === 'code') {
          /* 选中内容包进 <pre><code>，没选中就插入空代码块 */
          var sel = window.getSelection();
          var pick = sel && sel.toString();
          if (pick) {
            document.execCommand('insertHTML', false, '<pre><code>' + pick.replace(/[<>&]/g, function (c) {
              return { '<': '&lt;', '>': '&gt;', '&': '&amp;' }[c];
            }) + '</code></pre>');
          } else {
            document.execCommand('insertHTML', false, '<pre><code>代码</code></pre>');
          }
        }
        else if (cmd === 'clear') { document.execCommand('removeFormat'); }
        else { document.execCommand(cmd, false, val || null); }
      } catch (e) { }
      updateCount();
      syncActive();
    };
    qsa('.mcm-editor-bar button', host).forEach(function (b) {
      b.addEventListener('click', function (ev) {
        ev.preventDefault();
        var cmd = b.getAttribute('data-cmd');
        if (cmd === 'link') {
          var u = prompt('输入链接地址', 'https://');
          if (u && /^https?:\/\//i.test(u)) exec('createLink', u);
          else if (u) toast('链接需以 http(s):// 开头');
          return;
        }
        if (cmd === 'image') { qs('#mcmEditorImage', host).click(); return; }
        /* 子比的两种隐藏短代码：与网站编辑器插入的是同一套标记，
           这样发出去在网页端也能被主题正常解析 */
        if (cmd === 'hide' || cmd === 'pay') {
          var sel = window.getSelection();
          var picked = sel ? sel.toString() : '';
          var wrap = cmd === 'hide' ? ['[hide]', '[/hide]'] : ['[hide-pay]', '[/hide-pay]'];
          var inner = picked || (cmd === 'hide' ? '回复后可见的内容' : '付费后可见的内容');
          body.focus();
          document.execCommand('insertHTML', false, wrap[0] + inner + wrap[1]);
          updateCount(); scheduleDraft();
          return;
        }
        exec(cmd);
      });
    });
    /* 工具条高亮当前格式（让用户知道生效了） */
    var syncActive = function () {
      qsa('.mcm-editor-bar button', host).forEach(function (b) {
        var c = b.getAttribute('data-cmd');
        var on = false;
        try {
          if (c === 'bold') on = document.queryCommandState('bold');
          else if (c === 'italic') on = document.queryCommandState('italic');
          else if (c === 'ul') on = document.queryCommandState('insertUnorderedList');
        } catch (e) { }
        b.classList.toggle('on', !!on);
      });
    };
    body.addEventListener('keyup', syncActive);
    body.addEventListener('mouseup', syncActive);
    var count = qs('#mcmEditorCount', host);

    /* 占位符状态：:empty 对 <br>、零宽字符、图片节点都不生效，用类兜底 */
    var syncEmpty = function () {
      var t = (body.textContent || '').replace(/[\s\u200b\u200c\u200d]/g, '');
      var hasMedia = !!body.querySelector('img,video,iframe,hr');
      body.classList.toggle('is-empty', !t && !hasMedia);
    };

    /* 字数：只算真实文字，图片/视频不算字数（原来 textContent 会把它们算进去，
       出现过「正文 20 来字却显示 1041 字」） */
    var updateCount = function () {
      var clone = body.cloneNode(true);
      /* 移除不参与计数的节点 */
      clone.querySelectorAll('img,video,iframe,hr').forEach(function (n) { n.remove(); });
      var t = (clone.textContent || '').replace(/[\s\u200b\u200c\u200d]/g, '');
      count.textContent = t.length + ' 字';
      syncEmpty();
      return t.length;
    };

    /* 图片加载失败 → 加类显示占位块，避免 alt 文件名裸露 */
    body.addEventListener('error', function (e) {
      var t = e.target;
      if (t && t.tagName === 'IMG') t.classList.add('mcm-img-broken');
    }, true);

    body.addEventListener('input', function () { updateCount(); scheduleDraft(); });
    updateCount();
    /* 图片上传：直接内联触发，不依赖 pickAndUploadImage 的间接层（曾出现点了没反应） */
    var imgBtn = qs('#mcmEditorImage', host);
    if (imgBtn) {
      imgBtn.addEventListener('click', function (e) {
        e.preventDefault();
        e.stopPropagation();
        var inp = document.createElement('input');
        inp.type = 'file';
        inp.accept = 'image/*';
        inp.style.display = 'none';
        (qs('.mcm-app') || document.body).appendChild(inp);
        inp.addEventListener('change', function () {
          var f = inp.files && inp.files[0];
          if (!f) { inp.remove(); return; }
          if (f.size > 8 * 1024 * 1024) { toast('图片不能超过 8MB'); inp.remove(); return; }
          toast('图片上传中…');
          var fd = new FormData();
          fd.append('file', f);
          fd.append('action', ACTIONS.upload);
          fd.append('_mcp_nonce', window.MCM_NONCE || '');
          fetchWithTimeout(ajaxUrl(), { method: 'POST', body: fd, credentials: 'include' }, 40000)
            .then(function (r) { return r.json(); })
            .then(function (res) {
              if (res && res.code === 200 && res.data && res.data.url) {
                body.focus();
                try {
                  document.execCommand('insertHTML', false, '<img src="' + res.data.url + '" alt="">');
                } catch (err) {
                  body.insertAdjacentHTML('beforeend', '<img src="' + res.data.url + '" alt="">');
                }
                updateCount();
                toast('图片已插入');
              } else {
                toast((res && res.msg) || '上传失败（请确认已登录）');
              }
            })
            .catch(function (err) {
              toast(err && err.message === 'timeout' ? '上传超时，请重试' : '上传失败，请检查网络');
            })
            .then(function () { inp.remove(); });
        });
        inp.click();
      });
    }
    return {
      html: function () { return body.innerHTML.trim(); },
      text: function () { return body.textContent.trim(); },
      isEmpty: function () { return !body.textContent.trim() && !body.querySelector('img'); },
      count: updateCount
    };
  }

  /* 选择图片 → 上传 → 回传 URL（写接口：先确保 nonce 就绪） */
  function pickAndUploadImage(cb) {
    var inp = document.createElement('input');
    inp.type = 'file'; inp.accept = 'image/*';
    inp.onchange = function () {
      var f = inp.files[0]; if (!f) return;
      toast('图片上传中…');
      ensureNonce().then(function () {
        var fd = new FormData();
        fd.append('file', f);
        fd.append('action', ACTIONS.upload);
        fd.append('_mcp_nonce', window.MCM_NONCE || '');
        return fetch(ajaxUrl(), { method: 'POST', body: fd, credentials: 'include' })
          .then(function (r) { return r.json(); });
      }).then(function (res) {
          if (res && res.code === 200) cb(res.data.url);
          else toast((res && res.msg) || '上传失败');
        }).catch(function () { toast('网络异常'); });
    };
    inp.click();
  }

  /* 草稿：自动保存标题/正文/分类/封面到 localStorage */
  function scheduleDraft() {
    clearTimeout(draftTimer);
    draftTimer = setTimeout(saveDraft, 1200);
  }
  function saveDraft() {
    try {
      var t = qs('#mcmPubTitle'), b = qs('#mcmEditorBody'), c = qs('#mcmPubCat');
      if (!t || !b) return;
      localStorage.setItem('mcm_draft', JSON.stringify({
        title: t.value, content: b.innerHTML, cat: c ? c.value : '', ts: Date.now()
      }));
    } catch (e) { }
  }
  function clearDraft() { try { localStorage.removeItem('mcm_draft'); } catch (e) { } }
  function readDraft() {
    try { var d = JSON.parse(localStorage.getItem('mcm_draft') || 'null'); return (d && Date.now() - d.ts < 86400000) ? d : null; } catch (e) { return null; }
  }

  /* 发布（新建）或 编辑（改已有） */
  function openPublish(editing, presetType) {
    if (!isLogged()) { openLoginModal(); return; }
    editingPost = editing || null;
    var el = qs('#mcmPagePublish');
    var isEdit = !!editing;
    var draft = isEdit ? null : readDraft();
    /* 标题随锁定类型变化，别再一律叫「发布帖子」 */
    var P_TITLE = { post: '发布文章', forum: '发布帖子', shop: '发布商品' };
    qs('#mcmPublishTitle').textContent = isEdit
      ? '编辑内容'
      : (P_TITLE[presetType || 'post'] || '发布');

    var pubMeta = null;
    /* 布局按「写内容在前、配置在后、高级项折叠」重排：
       标题 → 编辑器 → 封面 → 发布到 → 更多设置（折叠）→ 底部固定操作。
       原实现标题和编辑器在最末尾，打开页面先看到「发布类型/商品价格」。 */
    el.innerHTML =
      '<div class="mcm-publish">' +
        '<div class="mcm-pub-native" id="mcmPubNative" hidden>' +
          '<span class="mcm-pub-native-txt">需要上传图片、插入区块？</span>' +
          '<button type="button" class="mcm-pub-native-btn" id="mcmPubNativeBtn">用完整编辑器</button>' +
        '</div>' +
        '<div class="mcm-pub-titlewrap">' +
          '<input class="mcm-pub-title mcm-pub-title-main" id="mcmPubTitle" placeholder="填写标题会有更多赞哦～" maxlength="80" value="' +
            esc(isEdit ? (editing.title || '') : (draft ? draft.title : '')) + '">' +
        '</div>' +
        '<div class="mcm-pub-section mcm-pub-editor-sec">' +
          '<div id="mcmPubEditorHost"></div>' +
        '</div>' +
        '<div class="mcm-pub-section mcm-pub-cover">' +
          '<div class="mcm-pub-cover-box" id="mcmPubCoverBox">' +
            '<button type="button" class="mcm-pub-cover-add" id="mcmPubCoverBtn">' + MCM_ICON.image(20) + '<span>添加封面（选填）</span></button>' +
            '<img id="mcmPubCoverPreview" class="mcm-pub-cover-preview" hidden alt="">' +
            '<button type="button" class="mcm-pub-cover-del" id="mcmPubCoverDel" hidden>' + MCM_ICON.clear(16) + '</button>' +
          '</div>' +
          '<input type="file" id="mcmPubCoverFile" accept="image/*" hidden>' +
        '</div>' +
        '<div class="mcm-pub-sec-t">发布到</div>' +
        /* 类型完全由当前页面决定，界面上不出现任何类型相关的元素；
           这里只留一个隐藏值供提交时使用。 */
        '<input type="hidden" id="mcmPubType" value="' + esc(presetType || 'post') + '">' +

        '<div class="mcm-pub-section mcm-pub-flat mcm-pub-cats">' +
          '<div class="mcm-pub-label mcm-pub-cat-label">选择分类</div>' +
          '<div class="mcm-pub-cat-list" id="mcmPubCatList"><span class="mcm-pub-cat-empty">加载中…</span></div>' +
          '<input type="hidden" id="mcmPubCat" value="' + esc(isEdit ? (editing.cat_id || '') : (draft ? draft.cat : '')) + '">' +
        '</div>' +
        '<div class="mcm-pub-section mcm-pub-flat" id="mcmPubTopicSec" hidden>' +
          '<div class="mcm-pub-label">话题<span class="mcm-pub-label-sub">（选填，可多选）</span></div>' +
          '<div class="mcm-pub-cat-list mcm-pub-multi" id="mcmPubTopicList"></div>' +
          '<div class="mcm-pub-label" style="margin-top:10px">标签<span class="mcm-pub-label-sub">（选填，可多选）</span></div>' +
          '<div class="mcm-pub-cat-list mcm-pub-multi" id="mcmPubTagList"></div>' +
        '</div>' +
        '<div class="mcm-pub-fold" id="mcmPubMoreBtn">' +
          '<span>更多设置<em>摘要 / 帖子类型 / 隐藏 / 付费 / 投票</em></span>' +
          '<span class="mcm-pub-fold-arw">展开 ⌄</span>' +
        '</div>' +
        '<div class="mcm-pub-more" id="mcmPubMore" hidden>' +
          /* ---- 商品：按后台 product_config 的真实字段组织 ---- */
          '<div class="mcm-pub-section" id="mcmPubPriceSec" hidden>' +
            '<div class="mcm-pub-label">起始价格<span class="mcm-pub-label-sub">（元，必填）</span></div>' +
            '<input class="mcm-pub-title" style="font-size:16px;font-weight:500" id="mcmPubPrice" type="number" min="0" step="0.01" placeholder="0.00" value="">' +
            '<div class="mcm-pub-label" style="margin-top:10px">支付方式</div>' +
            '<select class="mcm-pub-select" id="mcmPubShopPay">' +
              '<option value="money">现金</option><option value="points">积分</option>' +
            '</select>' +
            '<div class="mcm-pub-label" style="margin-top:10px">库存</div>' +
            '<div class="mcm-pub-pay-row">' +
              '<select class="mcm-pub-select" id="mcmPubStockType"><option value="all">统一库存</option><option value="opts">按规格</option></select>' +
              '<input class="mcm-pub-title" style="font-size:16px;font-weight:500;flex:1" id="mcmPubStockAll" type="number" min="0" placeholder="999" value="999">' +
            '</div>' +
          '</div>' +
          /* 商品规格：标签式输入（像淘宝那样，打完字回车变成标签）+ 自动 SKU 表 */
          '<div class="mcm-pub-section" id="mcmPubOptsSec" hidden>' +
            '<div class="mcm-pub-label">商品规格<span class="mcm-pub-label-sub">（选填，最多 2 组）</span></div>' +
            '<div id="mcmPubOptsList"></div>' +
            '<button type="button" class="mcm-pub-vote-add" id="mcmPubOptsAdd">+ 添加规格组</button>' +
            /* SKU 表：选完规格自动生成所有组合，逐行填库存 */
            '<div class="mcm-pub-sku" id="mcmPubSkuWrap" hidden>' +
              '<div class="mcm-pub-sku-head">' +
                '<span>规格组合</span>' +
                '<span class="mcm-pub-sku-batch">' +
                  '<input type="number" min="0" id="mcmPubBatchStock" placeholder="批量库存">' +
                  '<button type="button" id="mcmPubBatchApply">填充</button>' +
                '</span>' +
              '</div>' +
              '<div id="mcmPubSkuList"></div>' +
            '</div>' +
          '</div>' +
          /* 配送与发货 */
          '<div class="mcm-pub-section" id="mcmPubShipSec" hidden>' +
            '<div class="mcm-pub-label">配送方式</div>' +
            '<select class="mcm-pub-select" id="mcmPubShipType">' +
              '<option value="virtual">虚拟发货</option><option value="express">快递配送</option><option value="self">到店自提</option>' +
            '</select>' +
            '<div class="mcm-pub-label" style="margin-top:10px">配送说明<span class="mcm-pub-label-sub">（选填）</span></div>' +
            '<textarea class="mcm-pub-desc" id="mcmPubShipDesc" rows="2" placeholder="如：付款后 24 小时内发货"></textarea>' +
            '<label class="mcm-pub-check"><input type="checkbox" id="mcmPubAutoDelivery"> 自动发货（付款后立即发放卡密/内容）</label>' +
            '<textarea class="mcm-pub-desc" id="mcmPubFixedContent" rows="3" placeholder="自动发货内容：一行一个卡密，或网盘链接与提取码" style="margin-top:8px"></textarea>' +
          '</div>' +
          '<div class="mcm-pub-section">' +
            '<div class="mcm-pub-label">摘要<span class="mcm-pub-label-sub">（选填，列表显示的简介）</span></div>' +
            '<textarea class="mcm-pub-desc" id="mcmPubDesc" rows="2" maxlength="120" placeholder="一句话介绍这篇内容"></textarea>' +
          '</div>' +
          '<div class="mcm-pub-section mcm-pub-flat" id="mcmPubBbsSec" hidden>' +
            '<div class="mcm-pub-label">帖子类型</div>' +
            '<div class="mcm-pub-cat-list" id="mcmPubBbsList"></div>' +
            '<input type="hidden" id="mcmPubBbsType" value="">' +
          '</div>' +
          '<div class="mcm-pub-section" id="mcmPubVoteSec" hidden>' +
            '<div class="mcm-pub-label">投票选项<span class="mcm-pub-label-sub">（至少 2 项，最多 20 项）</span></div>' +
            '<div id="mcmPubVoteList"></div>' +
            '<button type="button" class="mcm-pub-vote-add" id="mcmPubVoteAdd">+ 添加选项</button>' +
            '<label class="mcm-pub-check"><input type="checkbox" id="mcmPubVoteMulti"> 允许多选</label>' +
          '</div>' +
          '<div class="mcm-pub-section" id="mcmPubHideSec">' +
            '<div class="mcm-pub-label">隐藏内容<span class="mcm-pub-label-sub">（选填）</span></div>' +
            '<div class="mcm-pub-cat-list" id="mcmPubHideList"></div>' +
            '<input type="hidden" id="mcmPubHideType" value="">' +
            '<textarea class="mcm-pub-desc" id="mcmPubHideContent" rows="2" placeholder="需要满足条件才显示的内容，留空不生效"></textarea>' +
          '</div>' +
          '<div class="mcm-pub-section" id="mcmPubPaySec" hidden>' +
            '<div class="mcm-pub-label">付费阅读<span class="mcm-pub-label-sub">（选填，留空免费）</span></div>' +
            '<div class="mcm-pub-pay-row">' +
              '<select class="mcm-pub-select" id="mcmPubPayMode"><option value="money">金额（元）</option><option value="points">积分</option></select>' +
              '<input class="mcm-pub-title" style="font-size:16px;font-weight:500;flex:1" id="mcmPubPayAmount" type="number" min="0" step="0.01" placeholder="0" value="">' +
            '</div>' +
            '<div class="mcm-pub-label" style="margin-top:10px">免费试读<span class="mcm-pub-label-sub">（选填，付费前可见的部分）</span></div>' +
            '<textarea class="mcm-pub-desc" id="mcmPubPayFree" rows="2" placeholder="留空则全文付费"></textarea>' +
          '</div>' +
        '</div>' +
        '<div class="mcm-pub-foot">' +
          '<button class="mcm-pub-draft" id="mcmPubDraft">存草稿</button>' +
          '<button class="mcm-pub-submit" id="mcmPubGo">' + (isEdit ? '保存修改' : '发布') + '</button>' +
        '</div>' +
        '<div class="mcm-login-err" id="mcmPubErr"></div>' +
      '</div>';
    var editor = buildEditor(qs('#mcmPubEditorHost', el), isEdit ? (editing.content || '') : (draft ? draft.content : ''));
    showPage('publish');

    /* 发布类型 + 分类（对齐子比：文章=category / 论坛帖=版块 / 商品=shop_cat） */
    var catList = qs('#mcmPubCatList', el);
    var typeSec = qs('#mcmPubTypeSec', el);
    var curType = function () { return qs('#mcmPubType', el).value || 'post'; };
    var metaOf = function (k) {
      if (!pubMeta || !pubMeta.types) return null;
      for (var i = 0; i < pubMeta.types.length; i++) if (pubMeta.types[i].key === k) return pubMeta.types[i];
      return null;
    };
    var fillCats = function () {
      var t = metaOf(curType());
      var terms = (t && t.terms) ? t.terms : [];
      qs('.mcm-pub-cat-label', el) && (qs('.mcm-pub-cat-label', el).textContent = (t && t.taxonomy === 'plate') ? '选择版块' : '选择分类');
      if (!terms.length) { catList.innerHTML = '<span class="mcm-pub-cat-empty">暂无可用项，可直接发布</span>'; return; }
      var cur = qs('#mcmPubCat', el).value;
      catList.innerHTML = terms.map(function (c) {
        return '<button type="button" class="mcm-pub-cat' + (String(c.id) === String(cur) ? ' on' : '') + '" data-id="' + esc(c.id) + '">' + esc(c.name) + '</button>';
      }).join('');
    };
    api(ACTIONS.publishMeta, {}).then(function (res) {
      if (res.code === 200 && res.data) {
        pubMeta = res.data;
        fillCats();
        /* 类型已锁定，话题/标签必须在这里填 —— 放到下面 syncVoteSec 之后的话
           pubMeta 还没回来，会渲染成「暂无」 */
        if (curType() === 'forum') {
          var ts0 = qs('#mcmPubTopicSec', el);
          if (ts0) ts0.hidden = false;
          fillMulti('#mcmPubTopicList', null, 'topics');
          fillMulti('#mcmPubTagList', null, 'tags');
        }
        /* 商品类型才显示价格 */
        var needPrice = metaOf(curType()) && metaOf(curType()).need_price;
        if (needPrice) qs('#mcmPubPriceSec', el) && (qs('#mcmPubPriceSec', el).hidden = false);
        /* 帖子类型：仅论坛帖显示问答/投票 */
        var bbsList = qs('#mcmPubBbsList', el), bbsSec = qs('#mcmPubBbsSec', el);
        if (bbsList && pubMeta.bbsTypes) {
          bbsList.innerHTML = pubMeta.bbsTypes.map(function (b) {
            return '<button type="button" class="mcm-pub-cat' + (b.key === '' ? ' on' : '') + '" data-bbs="' + esc(b.key) + '">' + esc(b.label) + '</button>';
          }).join('');
          bbsList.addEventListener('click', function (ev) {
            var b = ev.target.closest('[data-bbs]'); if (!b) return;
            qsa('[data-bbs]', bbsList).forEach(function (x) { x.classList.remove('on'); });
            b.classList.add('on'); qs('#mcmPubBbsType', el).value = b.getAttribute('data-bbs');
            try { syncVoteSec(); } catch (e) { }
          });
        }
        /* 隐藏内容类型 */
        var hideList = qs('#mcmPubHideList', el);
        if (hideList && pubMeta.hideTypes) {
          hideList.innerHTML = pubMeta.hideTypes.map(function (h) {
            return '<button type="button" class="mcm-pub-cat" data-hide="' + esc(h.key) + '">' + esc(h.label) + '</button>';
          }).join('');
          hideList.addEventListener('click', function (ev) {
            var b = ev.target.closest('[data-hide]'); if (!b) return;
            var was = b.classList.contains('on');
            qsa('[data-hide]', hideList).forEach(function (x) { x.classList.remove('on'); });
            if (!was) { b.classList.add('on'); qs('#mcmPubHideType', el).value = b.getAttribute('data-hide'); }
            else { qs('#mcmPubHideType', el).value = ''; }
          });
        }
        /* 论坛帖显示帖子类型；文章/论坛帖显示付费设置 */
        var syncSections = function () {
          var t = curType();
          if (bbsSec) bbsSec.hidden = (t !== 'forum');
          var paySec = qs('#mcmPubPaySec', el);
          if (paySec) paySec.hidden = (t === 'shop');   // 商品用单独的 product_config
          /* 商品专属区块 */
          var isShop = (t === 'shop');
          ['#mcmPubOptsSec', '#mcmPubShipSec'].forEach(function (sel) {
            var n = qs(sel, el);
            if (n) n.hidden = !isShop;
          });
          var pSec = qs('#mcmPubPriceSec', el);
          if (pSec) pSec.hidden = !isShop;
        };
        syncSections();

        /* 原生编辑器入口 */
        var nat = qs('#mcmPubNative', el), natBtn = qs('#mcmPubNativeBtn', el);
        if (nat && pubMeta.editorUrls) {
          nat.hidden = false;
          natBtn.addEventListener('click', function () {
            var u = pubMeta.editorUrls[curType()] || pubMeta.editorUrls['post'];
            if (u) window.location.href = u;
          });
        }
      }
    }).catch(function () {
      /* 退化到只看分类 */
      api(ACTIONS.cats, {}).then(function (res) {
        if (res.code === 200 && res.data) { publishCats = res.data; pubMeta = { types: [{ key: 'post', terms: publishCats, taxonomy: 'category' }] }; fillCats(); }
      }).catch(function () { });
    });
    catList.addEventListener('click', function (e) {
      var b = e.target.closest('.mcm-pub-cat');
      if (!b) return;
      qsa('.mcm-pub-cat', catList).forEach(function (x) { x.classList.remove('on'); });
      b.classList.add('on');
      qs('#mcmPubCat', el).value = b.getAttribute('data-id');
      scheduleDraft();
    });

    /* 「更多设置」折叠：默认收起，高级项不占视线 */
    var foldBtn = qs('#mcmPubMoreBtn', el);
    var foldBox = qs('#mcmPubMore', el);
    /* 发商品时价格/库存是必填，默认展开，别让用户还要多点一下 */
    if (foldBtn && foldBox && (presetType || '') === 'shop') {
      foldBox.hidden = false;
      foldBtn.classList.add('open');
      var arw0 = qs('.mcm-pub-fold-arw', foldBtn);
      if (arw0) arw0.textContent = '收起 ⌃';
    }
    if (foldBtn && foldBox) {
      foldBtn.addEventListener('click', function () {
        var open = !foldBox.hidden;
        foldBox.hidden = open;
        foldBtn.classList.toggle('open', !open);
        qs('.mcm-pub-fold-arw', foldBtn).textContent = open ? '展开 ⌄' : '收起 ⌃';
      });
    }

    /* 话题 / 标签：论坛帖才显示，多选 */
    var fillMulti = function (sel, list, key) {
      var box = qs(sel, el);
      if (!box) return;
      var items = (pubMeta && pubMeta[key]) || [];
      if (!items.length) { box.innerHTML = '<span class="mcm-pub-cat-empty">暂无</span>'; return; }
      box.innerHTML = items.map(function (t) {
        return '<span class="mcm-pub-cat mcm-pub-cat-mini" data-id="' + esc(t.id) + '">' + esc(t.name) + '</span>';
      }).join('');
    };
    var syncMultiBind = function (sel) {
      var box = qs(sel, el);
      if (!box || box.__multiBound) return;
      box.__multiBound = true;
      box.addEventListener('click', function (e) {
        var b = e.target.closest('.mcm-pub-cat');
        if (!b) return;
        b.classList.toggle('on');   /* 多选：只切换，不清别的 */
        scheduleDraft();
      });
    };
    syncMultiBind('#mcmPubTopicList');
    syncMultiBind('#mcmPubTagList');

    /* 帖子类型选「投票」时展开投票选项 */
    var voteSec = qs('#mcmPubVoteSec', el);
    var voteList = qs('#mcmPubVoteList', el);
    var addVoteRow = function (val) {
      if (!voteList) return;
      if (voteList.children.length >= 20) return;
      var i = voteList.children.length + 1;
      var row = document.createElement('div');
      row.className = 'mcm-pub-vote-row';
      row.innerHTML = '<input class="mcm-pub-title" style="font-size:15px" placeholder="选项 ' + i + '" value="' + esc(val || '') + '">' +
        '<button type="button" class="mcm-pub-vote-del">×</button>';
      voteList.appendChild(row);
    };
    if (qs('#mcmPubVoteAdd', el)) {
      qs('#mcmPubVoteAdd', el).addEventListener('click', function () { addVoteRow(''); });
    }
    if (voteList) {
      voteList.addEventListener('click', function (e) {
        if (!e.target.closest('.mcm-pub-vote-del')) return;
        var row = e.target.closest('.mcm-pub-vote-row');
        if (row && voteList.children.length > 1) row.remove();
      });
    }
    /* 监听类型切换：vote → 显示投票区并预置两个空选项 */
    var syncVoteSec = function () {
      if (!voteSec) return;
      var isVote = (qs('#mcmPubBbsType', el) || {}).value === 'vote';
      voteSec.hidden = !isVote;
      if (isVote && !voteList.children.length) { addVoteRow(''); addVoteRow(''); }
    };

    /* 投票区按当前 bbs 类型初始化（话题/标签在 pubMeta 回调里填） */
    try { syncVoteSec(); } catch (e0) { }

    /* ==============================================================
       商品规格（参考淘宝/拼多多商家版）
       --------------------------------------------------------------
       1. 规格名 + 标签式选项：输完按回车变成标签，点 × 删除
       2. 选完自动生成 SKU 组合表（笛卡尔积），不用自己算
       3. 支持批量填库存
       4. 组合键按子比格式拼：|规格索引_选项索引|... → stock_opts
       ============================================================== */
    var optsList = qs('#mcmPubOptsList', el);
    var skuWrap  = qs('#mcmPubSkuWrap', el);
    var skuList  = qs('#mcmPubSkuList', el);

    /* 规格数据：groups = [{name, opts:[{name, price}]}] */
    var specGroups = [];

    var renderSkuTable = function () {
      if (!skuWrap || !skuList) return;
      var valid = specGroups.filter(function (g) { return g.name && g.opts.length; });
      if (!valid.length) { skuWrap.hidden = true; skuList.innerHTML = ''; return; }

      /* 笛卡尔积：每组取一个选项 */
      var combos = [[]];
      valid.forEach(function (g, gi) {
        var next = [];
        combos.forEach(function (c) {
          g.opts.forEach(function (o, oi) {
            next.push(c.concat([{ gi: gi, oi: oi, name: o.name, price: o.price || 0 }]));
          });
        });
        combos = next;
      });
      if (combos.length > 60) combos = combos.slice(0, 60);   /* 防爆表 */

      skuWrap.hidden = false;
      skuList.innerHTML = combos.map(function (c) {
        var key = c.map(function (x) { return '|' + x.gi + '_' + x.oi; }).join('');
        var label = c.map(function (x) { return x.name; }).join(' / ');
        var idx = c.reduce(function (a, x) { return a + (x.price || 0); }, 0);
        return '<div class="mcm-pub-skurow" data-sku="' + esc(key) + '">' +
          '<span class="mcm-pub-skurow-nm">' + esc(label) + '</span>' +
          (idx ? '<span class="mcm-pub-skurow-add">+' + idx + '</span>' : '') +
          '<input class="mcm-pub-title mcm-pub-optnum" type="number" min="0" placeholder="库存" data-sku-stock>' +
        '</div>';
      }).join('');
    };

    var renderGroups = function () {
      if (!optsList) return;
      optsList.innerHTML = specGroups.map(function (g, gi) {
        return '<div class="mcm-pub-optgroup" data-g="' + gi + '">' +
          '<div class="mcm-pub-optgroup-head">' +
            '<input class="mcm-pub-title" style="font-size:15px;flex:1" placeholder="规格名，如：颜色" ' +
              'value="' + esc(g.name || '') + '" data-gname>' +
            '<button type="button" class="mcm-pub-vote-del" data-delgroup>×</button>' +
          '</div>' +
          '<div class="mcm-pub-chips">' +
            g.opts.map(function (o, oi) {
              return '<span class="mcm-pub-chip" data-oi="' + oi + '">' + esc(o.name) + '<i data-delchip>×</i></span>';
            }).join('') +
          '</div>' +
          '<input class="mcm-pub-title mcm-pub-chipinput" placeholder="输入选项后回车，如：红色" data-chipinput>' +
        '</div>';
      }).join('');
      renderSkuTable();
    };

    if (qs('#mcmPubOptsAdd', el)) {
      qs('#mcmPubOptsAdd', el).addEventListener('click', function () {
        if (specGroups.length >= 2) { toast('最多 2 组规格'); return; }
        specGroups.push({ name: '', opts: [] });
        renderGroups();
      });
    }

    if (optsList) {
      /* 规格名输入 */
      optsList.addEventListener('input', function (e) {
        var gi = e.target.getAttribute('data-gname') !== null ? e.target.closest('[data-g]') : null;
        if (gi) {
          specGroups[+gi.getAttribute('data-g')].name = e.target.value;
          renderSkuTable();
        }
      });
      /* 选项：回车添加标签 */
      optsList.addEventListener('keydown', function (e) {
        if (!e.target.hasAttribute('data-chipinput') || e.key !== 'Enter') return;
        e.preventDefault();
        var box = e.target.closest('[data-g]');
        var gi = +box.getAttribute('data-g');
        var v = (e.target.value || '').trim();
        if (!v) return;
        if (specGroups[gi].opts.length >= 10) { toast('每组最多 10 个选项'); return; }
        if (specGroups[gi].opts.some(function (o) { return o.name === v; })) { toast('该选项已存在'); return; }
        specGroups[gi].opts.push({ name: v, price: 0 });
        e.target.value = '';
        renderGroups();
        var fresh = qs('[data-g="' + gi + '"] [data-chipinput]', optsList);
        if (fresh) fresh.focus();
      });
      /* 删除规格组 / 删除标签 */
      optsList.addEventListener('click', function (e) {
        if (e.target.closest('[data-delgroup]')) {
          var g = e.target.closest('[data-g]');
          specGroups.splice(+g.getAttribute('data-g'), 1);
          renderGroups();
          return;
        }
        if (e.target.closest('[data-delchip]')) {
          var chip = e.target.closest('.mcm-pub-chip');
          var box = e.target.closest('[data-g]');
          specGroups[+box.getAttribute('data-g')].opts.splice(+chip.getAttribute('data-oi'), 1);
          renderGroups();
        }
      });
    }

    /* 批量填库存 */
    if (qs('#mcmPubBatchApply', el)) {
      qs('#mcmPubBatchApply', el).addEventListener('click', function () {
        var v = (qs('#mcmPubBatchStock', el) || {}).value || '0';
        qsa('[data-sku-stock]', el).forEach(function (n) { n.value = v; });
        toast('已填充 ' + qsa('[data-sku-stock]', el).length + ' 个组合');
      });
    }

    /* 封面 */
    var attachId = 0;
    var pv = qs('#mcmPubCoverPreview', el);
    var addBtn = qs('#mcmPubCoverBtn', el);
    var delBtn = qs('#mcmPubCoverDel', el);
    var setCoverPreview = function (url) {
      if (url) { pv.src = url; pv.hidden = false; addBtn.hidden = true; delBtn.hidden = false; }
      else { pv.removeAttribute('src'); pv.hidden = true; addBtn.hidden = false; delBtn.hidden = true; }
    };
    addBtn.addEventListener('click', function () { qs('#mcmPubCoverFile', el).click(); });
    delBtn.addEventListener('click', function () { attachId = 0; setCoverPreview(''); scheduleDraft(); });
    qs('#mcmPubCoverFile', el).addEventListener('change', function () {
      var f = this.files[0]; if (!f) return;
      var self = this;
      toast('封面上传中…');
      ensureNonce().then(function () {
        var fd = new FormData();
        fd.append('file', f);
        fd.append('action', ACTIONS.upload);
        fd.append('_mcp_nonce', window.MCM_NONCE || '');
        return fetch(ajaxUrl(), { method: 'POST', body: fd, credentials: 'include' })
          .then(function (r) { return r.json(); });
      }).then(function (res) {
          if (res && res.code === 200) { attachId = res.data.id; setCoverPreview(res.data.url); toast('封面已添加'); }
          else toast((res && res.msg) || '上传失败');
        }).catch(function () { toast('网络异常'); })
        .then(function () { self.value = ''; });
    });

    /* 存草稿：写到服务端（post_status=draft），换设备也能继续写 */
    var draftId = isEdit && editing && editing.isDraft ? editing.id : 0;
    qs('#mcmPubDraft', el).addEventListener('click', function () {
      var title = qs('#mcmPubTitle', el).value.trim();
      var content = editor.html();
      if (!title && editor.isEmpty()) { toast('还没有内容可保存'); return; }
      var btn = qs('#mcmPubDraft', el);
      if (btn.disabled) return;
      btn.disabled = true;
      apiWrite(ACTIONS.saveDraft, {
        id: draftId || '',
        title: title,
        content: content,
        type: qs('#mcmPubType', el).value || 'post'
      }).then(function (r) {
        btn.disabled = false;
        if (r && r.code === 200) {
          draftId = (r.data && r.data.id) || draftId;
          saveDraft();                 /* 本地也留一份，断网时不丢 */
          toast('草稿已保存到云端');
        } else {
          saveDraft();
          toast((r && r.msg) || '已存到本地');
        }
      }).catch(function () {
        btn.disabled = false;
        saveDraft();
        toast('网络异常，已存到本地');
      });
    });

    /* 提交 */
    qs('#mcmPubGo', el).addEventListener('click', function () {
      var title = qs('#mcmPubTitle', el).value.trim();
      var content = editor.html();
      var cat = qs('#mcmPubCat', el).value || '';
      var err = qs('#mcmPubErr', el);
      var go = qs('#mcmPubGo', el);
      if (!title) { err.textContent = '请填写标题'; return; }
      if (editor.isEmpty()) { err.textContent = '请填写正文内容'; return; }
      if (go.disabled) return;
      go.disabled = true; go.textContent = isEdit ? '保存中…' : '发布中…';
      err.textContent = '';
      var payload = {
        title: title, content: content, cat: cat, attach_id: attachId,
        type: (qs('#mcmPubType', el) ? qs('#mcmPubType', el).value : 'post'),
        desc: (qs('#mcmPubDesc', el) ? qs('#mcmPubDesc', el).value.trim() : ''),
        bbs_type: (qs('#mcmPubBbsType', el) ? qs('#mcmPubBbsType', el).value : ''),
        hide_type: (qs('#mcmPubHideType', el) ? qs('#mcmPubHideType', el).value : ''),
        hide_content: (qs('#mcmPubHideContent', el) ? qs('#mcmPubHideContent', el).value.trim() : ''),
        pay_mode: (qs('#mcmPubPayMode', el) ? qs('#mcmPubPayMode', el).value : 'money'),
        pay_amount: (qs('#mcmPubPayAmount', el) ? qs('#mcmPubPayAmount', el).value : ''),
        pay_free: (qs('#mcmPubPayFree', el) ? qs('#mcmPubPayFree', el).value.trim() : '')
      };
      /* 积分价格：付费方式选「积分」时把金额框的值当积分数传 */
      if (payload.pay_mode === 'points') {
        payload.points_price = parseInt(payload.pay_amount, 10) || 0;
      }
      /* 话题与标签（论坛多选） */
      var pickedTopics = [];
      qsa('#mcmPubTopicList .mcm-pub-cat.on', el).forEach(function (n) { pickedTopics.push(n.getAttribute('data-id')); });
      if (pickedTopics.length) payload['topics[]'] = pickedTopics;
      var pickedTags = [];
      qsa('#mcmPubTagList .mcm-pub-cat.on', el).forEach(function (n) { pickedTags.push(n.getAttribute('data-id')); });
      if (pickedTags.length) payload['tags[]'] = pickedTags;
      /* 投票选项 */
      if (payload.bbs_type === 'vote') {
        var vopts = [];
        qsa('#mcmPubVoteList input', el).forEach(function (n) {
          var v = (n.value || '').trim();
          if (v) vopts.push(v);
        });
        if (vopts.length < 2) { err.textContent = '投票至少填 2 个选项'; go.disabled = false; go.textContent = isEdit ? '保存修改' : '发布'; return; }
        vopts.forEach(function (v, i) { payload['vote_options[' + i + ']'] = v; });
        if (qs('#mcmPubVoteMulti', el) && qs('#mcmPubVoteMulti', el).checked) payload.vote_multiple = 1;
      }
      if (payload.type === 'shop') {
        payload.price = qs('#mcmPubPrice', el) ? (qs('#mcmPubPrice', el).value || 0) : 0;
        payload.shop_pay_modo = qs('#mcmPubShopPay', el) ? qs('#mcmPubShopPay', el).value : 'money';
        payload.stock_type = qs('#mcmPubStockType', el) ? qs('#mcmPubStockType', el).value : 'all';
        payload.stock_all = qs('#mcmPubStockAll', el) ? (qs('#mcmPubStockAll', el).value || 0) : 0;
        payload.shipping_type = qs('#mcmPubShipType', el) ? qs('#mcmPubShipType', el).value : 'virtual';
        payload.shipping_desc = qs('#mcmPubShipDesc', el) ? qs('#mcmPubShipDesc', el).value.trim() : '';
        if (qs('#mcmPubAutoDelivery', el) && qs('#mcmPubAutoDelivery', el).checked) {
          payload.auto_delivery = 1;
          payload.fixed_content = qs('#mcmPubFixedContent', el) ? qs('#mcmPubFixedContent', el).value : '';
        }
        /* 规格：只提交有效的组（有名字且有选项） */
        var validGroups = specGroups.filter(function (g) { return g.name && g.opts.length; });
        validGroups.forEach(function (g, gi) {
          payload['product_options[' + gi + '][name]'] = g.name;
          g.opts.forEach(function (o, oi) {
            payload['product_options[' + gi + '][opts][' + oi + '][name]'] = o.name;
            payload['product_options[' + gi + '][opts][' + oi + '][price_change]'] = o.price || 0;
          });
        });
        /* SKU 表：把每行库存按组合键提交，后端写进 stock_opts */
        if (validGroups.length && skuList) {
          var si = 0;
          qsa('.mcm-pub-skurow', skuList).forEach(function (row) {
            var st = (qs('[data-sku-stock]', row) || {}).value || 0;
            payload['skus[' + si + '][key]'] = row.getAttribute('data-sku');
            payload['skus[' + si + '][stock]'] = st;
            si++;
          });
          if (si) payload.stock_type = 'opts';
        }
      }
      var call = isEdit
        ? apiWrite(ACTIONS.updatePost, Object.assign({ id: editing.id }, payload))
        : apiWrite(ACTIONS.createPost, payload);
      call.then(function (res) {
        if (res.code === 200) {
          toast(isEdit ? '已保存' : (res.data.status === 'publish' ? '发布成功' : '已提交，待审核'));
          clearDraft();
          if (homeCtrl) homeCtrl.reload();
          setTimeout(function () { history.back(); }, 700);
        } else {
          err.textContent = res.msg || (isEdit ? '保存失败' : '发布失败');
          go.disabled = false; go.textContent = isEdit ? '保存修改' : '发布';
        }
      }).catch(function () {
        err.textContent = '网络异常，请重试';
        go.disabled = false; go.textContent = isEdit ? '保存修改' : '发布';
      });
    });
  }

  /* ================= 页面：消息分类列表（获赞/评论/粉丝/提到我/通知） ================= */
  var msgListCtrl = null;
  /* ==============================================================
     消息详情（App 内看全文，不再跳网页版）
     ============================================================== */
  function openMsgDetail(msgId) {
    var el = qs('#mcmPageMsgDetail');
    if (!el) {
      el = document.createElement('div');
      el.className = 'mcm-page';
      el.id = 'mcmPageMsgDetail';
      qs('#mcmContent').appendChild(el);
    }
    pageMap.msgdetail = 'mcmPageMsgDetail';
    el.innerHTML = skeletonHtml();
    showPage('msgdetail');

    api(ACTIONS.msgDetail, { id: msgId }).then(function (res) {
      if (!res || res.code !== 200) {
        /* 接口失败时不要留空白：把后端给的提示显示出来 */
        el.innerHTML = '<div class="mcm-pad"><div class="mcm-login-hint">' +
          esc((res && res.msg) || '消息加载失败') + '</div></div>';
        return;
      }
      var d = res.data || {};
      var body = (d.content || '').split('\n').map(function (line) {
        var t = line.trim();
        return t ? '<p class="mcm-md-p">' + esc(t) + '</p>' : '';
      }).join('');

      el.innerHTML =
        '<div class="mcm-md-card">' +
          '<h1 class="mcm-md-title">' + esc(d.title || '消息') + '</h1>' +
          '<div class="mcm-md-meta">' + esc(d.time || '') + '</div>' +
          '<div class="mcm-md-body">' + (body || '<p class="mcm-md-p">（无正文）</p>') + '</div>' +
        '</div>' +
        (d.post_id
          ? '<button class="mcm-md-go" data-post="' + esc(d.post_id) + '">查看相关帖子</button>'
          : '');
    }).catch(function () {
      el.innerHTML = skeletonHtml();
    });

    /* 「查看相关帖子」 */
    if (!el.__mcmMsgDetailBound) {
      el.__mcmMsgDetailBound = true;
      el.addEventListener('click', function (e) {
        var b = e.target.closest('[data-post]');
        if (!b) return;
        openReader(parseInt(b.getAttribute('data-post'), 10));
      });
    }
  }

  function openMsgList(cat, label) {
    if (!isLogged()) { openLoginModal(); return; }
    var el = qs('#mcmPageMsgList');
    qs('#mcmMsgListTitle').textContent = label;
    qsa('.mcm-list-host, .mcm-list-foot', el).forEach(function (n) { n.remove(); });
    el.innerHTML = stateHtml('loading');
    msgListCtrl = mountCtrl('msglist', function () { return ListController(el, {
      emptyText: '暂无相关消息',
      request: function (page) {
        /* 【API】get_msg&cat：插件从 zib_message 按类型取行（v1 每页固定 30 条，不分页） */
        return api(ACTIONS.msg, { cat: cat, page: page }).then(function (res) {
          if (res.code !== 200) return res;
          var rows = (res.data && res.data.items) || [];
          if (page > 1) rows = [];
          return { code: 200, msg: 'success', data: rows, has_more: false, total: rows.length };
        });
      },
      render: function (rows) {
        if (!rows.length) return '<div class="mcm-empty"><div class="mcm-empty-icon">' + MCM_ICON.inbox(40) + '</div>暂无相关消息</div>';
        return '<div class="mcm-msglist">' + rows.map(function (r) {
          return '<div class="mcm-msglist-item" data-msg-id="' + esc(r.id) + '" data-link="' + esc(r.link || '') + '">' +
            '<div class="mcm-msglist-main">' +
              '<div class="mcm-msglist-title">' + esc(r.title) + '</div>' +
              '<div class="mcm-msglist-preview">' + esc(r.preview) + '</div>' +
            '</div>' +
            '<div class="mcm-msglist-time">' + esc(r.time) + '</div>' +
          '</div>';
        }).join('') + '</div>';
      },
      onOpen: function (item) {
        /* 一律先进 App 内的消息详情页看全文 ——
           原来只有带 post_id 的消息能打开，其余要么跳网页版（在 WebView 里
           被底栏挡住、滚不到底），要么直接 toast「暂无详情」。 */
        if (item && item.id) { openMsgDetail(item.id); return; }
        toast('该消息暂无详情');
      }
    }); });
    showPage('msglist');
  }

  /* ================= 路由：Tab 切换 ================= */
  var pageMap = { home: 'mcmPageHome', circles: 'mcmPageCircles', board: 'mcmPageBoard',
                  message: 'mcmPageMessage', chat: 'mcmPageChat', profile: 'mcmPageProfile',
                  reader: 'mcmPageReader', search: 'mcmPageSearch',
                  publish: 'mcmPagePublish', msglist: 'mcmPageMsgList', author: 'mcmPageAuthor',
                  settings: 'mcmPageSettings', userlist: 'mcmPageUserList',
                  auth: 'mcmPageAuth',
                  level: 'mcmPageLevel', bindings: 'mcmPageBindings',
                  medals: 'mcmPageMedals', notify: 'mcmPageNotify', wallet: 'mcmPageWallet',
                  msgdetail: 'mcmPageMsgDetail', address: 'mcmPageAddress', drafts: 'mcmPageDrafts', cart: 'mcmPageCart',
                  forum: 'mcmPageForum', shop: 'mcmPageShop' };
  var tabPages = ['home', 'forum', 'shop', 'message', 'profile'];
  var currentPage = 'home';

  /* ==============================================================
     左右滑动切换频道（App 基本交互）
     --------------------------------------------------------------
     规则：
       · 水平位移 > 55px 且明显大于垂直位移（避免误触发）
       · 触摸目标在横向滚动容器里时不拦截（频道 Tab、九宫格、视频等）
       · 首尾到底不循环，跟手机会一样有边界
     ============================================================== */
  var swX = 0, swY = 0, swLock = false, swOn = false;
  var SWIPE_MIN = 55;      /* 触发阈值 px */
  var SWIPE_RATIO = 1.5;   /* 横向位移要是纵向的几倍才算滑动 */

  /**
   * 当前页面内可滑动的 Tab 组。
   *
   * 【为什么要这个】用户要的「左右滑动」主要指页面内的分类 Tab
   * （首页分类 / 论坛栏目 / 商城分类 / 消息分类 / 我的页 Tab），
   * 不是只有最外层频道之间的切换。
   * 返回 null 表示当前页没有可切的 Tab，才退化成切频道。
   */
  function swipeTabGroup() {
    var map = {
      home:    { box: '#mcmHomeTabs',                       item: '.mcm-tabnav-item' },
      forum:   { box: '#mcmPageForum .mcm-board-tabs',      item: '.mcm-board-tab' },
      /* 商城的分类 Tab 在顶栏里（#mcmShopTabs），不在页面容器内 */
      shop:    { box: '#mcmShopTabs',                       item: '.mcm-tabnav-item' },
      /* 消息页的 4 个入口是「跳转」不是「切换」（点了进 mcmPageMsgList），
         不属于 Tab，不能参与滑动切 Tab，否则会把用户莫名甩进列表页 */
      profile: { box: '#mcmPageProfile .mcm-profile-tabs',  item: '.mcm-profile-tab' }
    };
    var cfg = map[currentPage];
    if (!cfg) return null;
    var box = qs(cfg.box);
    if (!box) return null;
    /* 可见性用尺寸判断，不能用 offsetParent === null ——
       商城/圈子这类 Tab 放在 position:fixed 的顶栏里，offsetParent 恒为 null，
       会被误判成「隐藏」导致滑动失效 */
    var r = box.getBoundingClientRect();
    if (r.width === 0 && r.height === 0) return null;
    var items = qsa(cfg.item, box);
    if (items.length < 2) return null;

    var idx = -1;
    for (var i = 0; i < items.length; i++) {
      if (items[i].classList.contains('active') || items[i].classList.contains('on')) { idx = i; break; }
    }
    if (idx < 0) idx = 0;
    return { items: items, index: idx };
  }

  function swipePageList() {
    var list = (channelsData && channelsData.length) ? channelsData : [
      { key: 'home', type: 'feed' }, { key: 'forum', type: 'forum' },
      { key: 'shop', type: 'shop' }, { key: 'me', type: 'me' }
    ];
    return list.map(function (c) { return channelPage(c); });
  }

  function bindSwipe() {
    var host = qs('#mcmContent') || document.body;
    if (host.__mcmSwipeBound) return;
    host.__mcmSwipeBound = true;

    /* 只拦真正横向滚动的容器 + 表单 + 全屏浮层。
       【关键】不能拦 .mcm-waterfall —— 那是首页/论坛的主内容区，
       拦了就等于全站不能滑动（第一版就是这么错的）。 */
    /* Tab 栏不再拦截 —— 用户就是要在这类横向 Tab 上左右滑来切分类。
       仍然要拦的是：表单控件、全屏浮层、真正需要横向滚动的画廊。 */
    var BLOCK = '.mcm-scroll-x,.mcm-gallery,.mcm-tabbar,' +
                'input,textarea,select,.mcm-modal-mask,.mcm-reader';

    host.addEventListener('touchstart', function (e) {
      if (e.touches.length !== 1) { swOn = false; return; }
      var t = e.target;
      swLock = !!(t.closest && t.closest(BLOCK));
      swX = e.touches[0].clientX;
      swY = e.touches[0].clientY;
      swOn = !swLock;
    }, { passive: true });

    host.addEventListener('touchend', function (e) {
      if (!swOn || swLock) return;
      var t = e.changedTouches && e.changedTouches[0];
      if (!t) return;
      var dx = t.clientX - swX;
      var dy = t.clientY - swY;
      if (Math.abs(dx) < SWIPE_MIN) return;
      if (Math.abs(dx) < Math.abs(dy) * SWIPE_RATIO) return;

      /* 优先切页面内的 Tab：这才是用户要的「标签滑动」 */
      var grp = swipeTabGroup();
      if (grp) {
        var tNext = grp.index + (dx < 0 ? 1 : -1);
        if (tNext >= 0 && tNext < grp.items.length) {
          try { if (navigator.vibrate) navigator.vibrate(8); } catch (err) { }
          grp.items[tNext].click();
        }
        return;   /* 有 Tab 时不要再去切频道 */
      }

      /* 当前页没有 Tab，才退化为频道切换 */
      var pages = swipePageList();
      var idx = pages.indexOf(currentPage);
      if (idx < 0) return;
      var next = dx < 0 ? idx + 1 : idx - 1;
      if (next < 0 || next >= pages.length) return;

      try { if (navigator.vibrate) navigator.vibrate(8); } catch (err) { }
      showPage(pages[next]);
    }, { passive: true });
  }

  function showPage(name, noPush) {
    currentPage = name;
    /* 切换页面时关掉与原页面绑定的浮层。
       【问题】购买面板是独立挂在 .mcm-app 上的 DOM，不随页面切换消失，
       退出商品页后它仍然盖在新页面上 —— 表现为「退出商品页面了它都没关闭」。 */
    ['mcmBuyMask'].forEach(function (id) {
      var o = document.getElementById(id);
      if (o && o.parentNode) o.parentNode.removeChild(o);
    });
    /* 目录浮层同理：只在阅读页生效，切走就清掉 */
    if (name !== 'reader') {
      ['mcmTocBtn', 'mcmTocPanel'].forEach(function (id) {
        var o = document.getElementById(id);
        if (o && o.parentNode) o.parentNode.removeChild(o);
      });
    }
    /* DIY 频道页可能尚未创建：先按需创建，再统一设置可见性，
       否则新页创建在遍历之后，会停在 hidden 状态（表现为点了没内容）。 */
    if (name.indexOf('ch_') === 0 && channelsData) {
      for (var ci = 0; ci < channelsData.length; ci++) {
        if ('ch_' + channelsData[ci].key === name) {
          currentChannelType = channelsData[ci].type || 'feed';
          renderChannel(channelsData[ci]); break;
        }
      }
    } else if (name === 'home') currentChannelType = 'feed';
    else if (name === 'forum') currentChannelType = 'forum';
    else if (name === 'shop') currentChannelType = 'shop';
    Object.keys(pageMap).forEach(function (k) {
      var pel = qs('#' + pageMap[k]);
      if (pel) pel.hidden = (k !== name);
    });
    qsa('.mcm-header-page').forEach(function (h) { h.hidden = (h.getAttribute('data-header') !== name); });
    /* 无顶栏的页面：折叠整个 header 容器，避免空占 54px 造成顶部空白 */
    var HEADERLESS = ['profile'];
    var hasHeader = HEADERLESS.indexOf(name) === -1 &&
      !!qs('.mcm-header-page[data-header="' + name + '"]:not([hidden])');
    qs('.mcm-app').classList.toggle('mcm-no-header', !hasHeader);
    /* 非 Tab 页面必须真正不占位：visibility:hidden 仍会占 56px，导致底栏下方出现空白 */
    /* 底栏显示条件：固定 Tab 页 或 任意频道页（DIY 后频道页名字不固定，
       若只比对写死的 tabPages，点自定义频道会整条底栏消失 → 页面看起来空白） */
    var showTabbar = tabPages.indexOf(name) > -1 || isChannelPage(name);
    var tabbar = qs('#mcmTabbar');
    tabbar.style.visibility = showTabbar ? 'visible' : 'hidden';
    tabbar.style.display = showTabbar ? '' : 'none';
    qsa('.mcm-tab-item').forEach(function (t) { t.classList.toggle('active', t.getAttribute('data-page') === name); });
    qs('#mcmContent').scrollTop = 0;
    /* 频道页按需初始化（首次进入才建控制器，避免启动时并发请求） */
    if (name === 'forum' && !forumCtrl) initForum();
    if (name === 'shop') { if (!shopCtrl) initShop(); else refreshShopCartBadge(); }
    /* 写入历史栈：Android 返回键走 popstate 逐级回退（聊天→消息、板块→圈子、其余→首页） */
    if (!noPush) { try { history.pushState({ page: name }, '', location.href); } catch (e) { } }
  }
  window.addEventListener('popstate', function (ev) {
    var st = ev.state && ev.state.page;
    if (st && pageMap[st]) { showPage(st, true); return; }
    var parent = currentPage === 'chat' ? 'message' : (currentPage === 'board' ? 'circles' : 'home'); /* reader 由历史栈状态精确恢复 */
    if (parent !== currentPage) showPage(parent, true);
  });

  qs('#mcmTabbar').addEventListener('click', function (e) {
    var t = e.target.closest('.mcm-tab-item');
    if (t) showPage(t.getAttribute('data-page'));
  });
  /**
   * 发布类型由「当前所在页面」锁死，不让用户自己选：
   *   论坛页 → 只能发论坛帖
   *   商城页 → 只能发商品
   *   其他（首页/分类/消息等）→ 只能发文章
   */
  function publishTypeForPage() {
    if (currentPage === 'forum') return 'forum';
    if (currentPage === 'shop') return 'shop';
    return 'post';
  }

  /* 用事件委托绑定：底栏是动态渲染的，脚本执行到这里时 #mcmAddBtn 可能还不存在，
     直接 addEventListener 会绑到 null 上（表现为点发布按钮没反应）。 */
  document.addEventListener('click', function (e) {
    if (!e.target.closest('#mcmAddBtn')) return;
    e.preventDefault();
    if (!(userData && userData.logged)) { openLoginModal(); return; }
    openPublish(null, publishTypeForPage());
  });
  /* 全局 data-jump 占位：搜索 / 菜单 / 更多等，全部给可见反馈 */
  document.addEventListener('click', function (e) {
    if (e.target.closest('[data-back]')) { history.back(); return; }
    var j = e.target.closest('[data-jump]');
    if (e.target.closest('#mcmTabFollowLogin')) { openLoginModal(); return; }
    if (j) {
      var key = j.getAttribute('data-jump');
      if (key === 'chat-more') toast('更多设置对接中');
      else if (key === 'search') openSearchModal();
      /* 二级页返回：等级/账户安全等页面的顶栏返回按钮 */
      else if (key === 'back') { history.back(); return; }
      /* 顶栏个人中心固定入口：底栏「我的」被删掉时仍可进入 */
      else if (key === 'me') {
        if (!isLogged()) { openLoginModal(); return; }
        showPage('profile');
      }
    }
  });
  /* 站内搜索：弹窗输入 → /?s=关键词 净化视图（App 内打开） */
  /* 搜索历史（本地，最多 10 条） */
  var SEARCH_HIST_KEY = 'mcm_search_hist';
  function searchHistory() {
    try {
      var a = JSON.parse(localStorage.getItem(SEARCH_HIST_KEY) || '[]');
      return Array.isArray(a) ? a.slice(0, 10) : [];
    } catch (e) { return []; }
  }
  function pushSearchHistory(kw) {
    try {
      var a = searchHistory().filter(function (x) { return x !== kw; });
      a.unshift(kw);
      localStorage.setItem(SEARCH_HIST_KEY, JSON.stringify(a.slice(0, 10)));
    } catch (e) { }
  }
  function clearSearchHistory() {
    try { localStorage.removeItem(SEARCH_HIST_KEY); } catch (e) { }
  }

  function openSearchModal(scope) {
    if (qs('#mcmSearchModal')) return;
    var m = document.createElement('div');
    m.className = 'mcm-modal-mask'; m.id = 'mcmSearchModal';

    var chips = function (list, kind) {
      if (!list.length) return '';
      return '<div class="mcm-sr-block" data-srkind="' + kind + '">' +
        '<div class="mcm-sr-head"><span>' + (kind === 'hist' ? '最近搜索' : '热门搜索') + '</span>' +
          (kind === 'hist' ? '<button type="button" class="mcm-sr-clear" data-srclear>清空</button>' : '') +
        '</div>' +
        '<div class="mcm-sr-chips">' +
          list.map(function (w) {
            return '<button type="button" class="mcm-sr-chip" data-srkw="' + esc(w) + '">' + esc(w) + '</button>';
          }).join('') +
        '</div>' +
      '</div>';
    };

    m.innerHTML = '<div class="mcm-login-modal mcm-search-modal">' +
      '<div class="mcm-sr-bar">' +
        '<input class="mcm-sr-input" id="mcmSearchKw" placeholder="' + (scope === 'shop' ? '搜索商品' : '搜索站内内容') + '" autocomplete="off">' +
        '<button class="mcm-sr-go" id="mcmSearchGo">搜索</button>' +
      '</div>' +
      '<div id="mcmSrBody"></div>' +
      '<button class="mcm-login-cancel" id="mcmSearchCancel">取消</button>' +
    '</div>';
    mountOverlay(m, m.id);

    var paint = function (hot) {
      var body = qs('#mcmSrBody', m);
      if (!body) return;
      var hist = searchHistory();
      var html = chips(hist, 'hist') + chips(hot || [], 'hot');
      body.innerHTML = html || '<div class="mcm-sr-empty">输入关键词开始搜索</div>';
      /* 点标签直接搜 */
      qsa('[data-srkw]', body).forEach(function (b) {
        b.addEventListener('click', function () { doSearch(b.getAttribute('data-srkw')); });
      });
      var cl = qs('[data-srclear]', body);
      if (cl) cl.addEventListener('click', function () {
        clearSearchHistory();
        paint(hot);
        toast('已清空搜索历史');
      });
    };
    paint([]);

    /* 热词异步来，不阻塞弹窗 */
    api(ACTIONS.hotSearch, {}).then(function (res) {
      var words = (res && res.data && res.data.words) || [];
      if (words.length) paint(words);
    }).catch(function () { });

    var doSearch = function (kw) {
      kw = String(kw || '').trim();
      if (!kw) return;
      pushSearchHistory(kw);
      m.remove();
      openSearchResults(kw, scope);
    };

    qs('#mcmSearchCancel').addEventListener('click', function () { m.remove(); });
    m.addEventListener('click', function (e) { if (e.target === m) m.remove(); });
    qs('#mcmSearchGo').addEventListener('click', function () { doSearch(qs('#mcmSearchKw').value); });
    qs('#mcmSearchKw').addEventListener('keydown', function (e) {
      if (e.key === 'Enter') doSearch(this.value);
    });
    setTimeout(function () { var k = qs('#mcmSearchKw'); if (k) k.focus(); }, 150);
  }
  /* 回到顶部悬浮钮：列表滚过 1.5 屏出现 */
  var backtop = document.createElement('button');
  backtop.className = 'mcm-backtop';
  backtop.id = 'mcmBackTop';
  backtop.hidden = true;
  backtop.setAttribute('aria-label', '回到顶部');
  backtop.innerHTML = '<svg viewBox="0 0 24 24" width="20" height="20"><polyline points="6 14 12 8 18 14" fill="none" stroke="#fb2c53" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/></svg>';
  qs('.mcm-app').appendChild(backtop);
  backtop.addEventListener('click', function () {
    qs('#mcmContent').scrollTo({ top: 0, behavior: 'smooth' });
  });
  qs('#mcmContent').addEventListener('scroll', function () {
    var show = this.scrollTop > 400;
    if (backtop.hidden !== !show) backtop.hidden = !show;
  }, { passive: true });

  /* 正文图片点击全屏预览（lightbox） */
  function openLightbox(src) {
    var old = qs('.mcm-lightbox');
    if (old) old.remove();
    var lb = document.createElement('div');
    lb.className = 'mcm-lightbox';
    lb.innerHTML = '<img src="' + src + '" alt="">';
    (qs('.mcm-app') || document.body).appendChild(lb);
    lb.addEventListener('click', function () { lb.remove(); });
  }
  document.addEventListener('click', function (e) {
    var img = e.target.closest('.mcm-reader-content img');
    if (img && img.src) openLightbox(img.src);
  });

  /* 脚本异常兜底提示（不静默死掉） */
  var lastErrToast = 0;
  window.addEventListener('error', function (ev) {
    var now = Date.now();
    if (now - lastErrToast > 3000) { lastErrToast = now; toast('页面异常，正在降级处理'); }
    if (console && console.error) console.error('[mcm] error:', ev.message);
  });

  /* ================= 启动 ================= */
  /* 前端资产自检：发现页面加载的是过期压缩版时给出提示（避免"改了没变化"无从查起） */
  (function () {
    try {
      var stamp = window.MCM_BUILD || 'dev';
      var links = [].slice.call(document.querySelectorAll('link[rel=stylesheet], script[src]'));
      var hasMin = links.some(function (l) { return (l.href || l.src || '').indexOf('mcm.min.') > -1; });
      if (hasMin && document.querySelector('link[href*="mcm.min.css"]')) {
        // 构建号与文件名一致性检查：min 文件带 v= 戳则正常
        var minLink = document.querySelector('script[src*="mcm.min.js"]');
        if (minLink && minLink.src.indexOf('v=') === -1) {
          console.warn('[mcm] 压缩资源未带版本戳，可能存在缓存：', minLink.src);
        }
      }
    } catch (e) { }
  })();
  function safeInit(fn) { try { fn(); } catch (e) { if (console && console.error) console.error('[mcm] init failed:', e); } }
  showPage('home');
  safeInit(initHome);
  safeInit(initCircles);
  safeInit(initMessage);
  safeInit(initProfile);
  /* 预加载缓存（此刻所有 var/函数都已初始化，安全） */
  try { preloadFromCache(); } catch (e) { }

  /**
   * 空闲预取：首页稳定后，把其他频道的首屏数据悄悄拉一遍存进缓存。
   * 用户切过去时直接命中缓存秒开，不用等网络 —— 这是正规 App 的常规做法。
   *
   * 用 requestIdleCallback（不支持就延时 3 秒），保证不影响首页首屏。
   */
  function prefetchChannels() {
    if (window.__mcmPrefetched) return;
    window.__mcmPrefetched = true;
    var targets = [
      { k: 'forum:synthesis', p: { page: 1, per_page: 15, type: 'forum' } },
      { k: 'shop:0:all', p: { page: 1, per_page: 10, type: 'shop' } },
      { k: 'forumplates', p: null }   /* 版块列表单独处理 */
    ];
    var run = function () {
      targets.forEach(function (t) {
        var key = 'mcm_cache:' + t.k;
        try {
          var old = localStorage.getItem(key);
          if (old) {
            var o = JSON.parse(old);
            /* 5 分钟内的缓存不重复拉，省流量 */
            if (o && Date.now() - (o.t || 0) < 300000) return;
          }
        } catch (e) { }
        if (!t.p) return;
        api(ACTIONS.list, t.p).then(function (res) {
          if (res && res.code === 200 && res.data && res.data.length) {
            cacheSet(t.k, res.data);
          }
        }).catch(function () { });
      });
    };
    try {
      if (window.requestIdleCallback) window.requestIdleCallback(run, { timeout: 5000 });
      else setTimeout(run, 3000);
    } catch (e) { setTimeout(run, 3000); }
  }

  /* 左右滑动切换频道：DOM 就绪后绑定一次 */
  try { bindSwipe(); } catch (e) { }

  /* 启动 4 秒后静默检查更新：不打扰启动，只在真有新版本时主动弹提示。
     只在原生 App 里做（浏览器访问时 localAppInfo().code 为 0，会直接跳过）。 */
  try {
    setTimeout(function () { try { autoCheckUpdate(); } catch (e) { } }, 4000);
  } catch (e) { }
  /* 首页稳定后预取其他频道，切过去秒开 */
  try {
    setTimeout(function () { try { prefetchChannels(); } catch (e) { } }, 2500);
  } catch (e) { }

  /* 调试钩子：允许自动化/控制台直接打开帖子详情（供验证与排障） */
  try { window.__mcmOpenReader = openReader; window.__mcmIsLogged = isLogged; } catch (e) { }

  /* 调试钩子：?mcm_page=xxx 直开指定页；?mcm_login=1 直开登录弹窗 */
  var startPage = qp('mcm_page');
  if (startPage && pageMap[startPage]) showPage(startPage);
  if (qp('mcm_login') === '1') openLoginModal();
})();
