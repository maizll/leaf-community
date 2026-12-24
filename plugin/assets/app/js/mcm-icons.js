/* ============================================================
   落叶社区 · SVG 图标库
   统一规范：24×24 视窗、1.8 描边、圆头圆角、currentColor 描边（实心图标例外）
   用法：MCM_ICON.megaphone()  →  <svg ...></svg>
   ============================================================ */
window.MCM_ICON = (function () {
  'use strict';
  var wrap = function (body, size) {
    return '<svg class="mcm-ic" viewBox="0 0 24 24" width="' + (size || 24) + '" height="' + (size || 24) +
      '" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round">' + body + '</svg>';
  };
  var solid = function (body, size) {
    return '<svg class="mcm-ic" viewBox="0 0 24 24" width="' + (size || 24) + '" height="' + (size || 24) + '" fill="currentColor">' + body + '</svg>';
  };

  var P = {
    /* 板块类 */
    megaphone: function (s) { return wrap('<path d="M4 10.5v3a1 1 0 0 0 1 1h1.6l4.4 3.4V6.1L6.6 9.5H5a1 1 0 0 0-1 1z"/><path d="M14.5 9a4 4 0 0 1 0 6"/><path d="M17 6.5a7.5 7.5 0 0 1 0 11"/><path d="M7.5 14.5v4h3"/>', s); },
    game: function (s) { return wrap('<path d="M8.5 7h7a5 5 0 0 1 5 5v3.5a2.5 2.5 0 0 1-4.4 1.6L14.6 15H9.4l-1.5 2.1A2.5 2.5 0 0 1 3.5 15.5V12a5 5 0 0 1 5-5z"/><path d="M7.5 10.5v2M6.5 11.5h2M15.8 11h.01M17.8 12.5h.01"/>', s); },
    camera: function (s) { return wrap('<path d="M4 8h3l1.5-2h7L17 8h3a1 1 0 0 1 1 1v9a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V9a1 1 0 0 1 1-1z"/><circle cx="12" cy="13" r="3.4"/>', s); },
    food: function (s) { return wrap('<path d="M3.5 10.5h13a6.5 6.5 0 0 1-13 0z"/><path d="M3 10.5h14"/><path d="M15 3.5 19 7"/><path d="M13.5 4 17.5 7.5"/>', s); },
    fitness: function (s) { return wrap('<path d="M6.5 8v8M4 10v4M17.5 8v8M20 10v4M6.5 12h11"/>', s); },
    music: function (s) { return wrap('<path d="M9 18V6l10-2v12"/><circle cx="6.5" cy="18" r="2.5"/><circle cx="16.5" cy="16" r="2.5"/>', s); },
    grid: function (s) { return wrap('<rect x="3" y="3" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="3" width="7.5" height="7.5" rx="2"/><rect x="3" y="13.5" width="7.5" height="7.5" rx="2"/><rect x="13.5" y="13.5" width="7.5" height="7.5" rx="2"/>', s); },
    /* 设置页补的四个：原来引用了不存在的名字，会全部 fallback 成 grid，
       表现为「打赏收款 / 关注的版块 / 退出登录」图标一模一样 */
    wallet: function (s) { return wrap('<rect x="3" y="6" width="18" height="13" rx="2.5"/><path d="M3 10h18"/><path d="M16.5 14.5h1.5"/><path d="M6 6V4.8a1 1 0 0 1 1.3-1L18 6"/>', s); },
    forum: function (s) { return wrap('<path d="M4 5.5h16a1.5 1.5 0 0 1 1.5 1.5v8a1.5 1.5 0 0 1-1.5 1.5H9.5L5 20v-3.5H4A1.5 1.5 0 0 1 2.5 15V7A1.5 1.5 0 0 1 4 5.5z"/><path d="M7 10h10M7 13h6"/>', s); },
    logout: function (s) { return wrap('<path d="M14.5 4.5H18a1.5 1.5 0 0 1 1.5 1.5v12a1.5 1.5 0 0 1-1.5 1.5h-3.5"/><path d="M10 8l-4 4 4 4"/><path d="M6 12h9"/>', s); },
    theme: function (s) { return wrap('<circle cx="12" cy="12" r="4"/><path d="M12 2.5v2M12 19.5v2M2.5 12h2M19.5 12h2M5.2 5.2l1.4 1.4M17.4 17.4l1.4 1.4M18.8 5.2l-1.4 1.4M6.6 17.4l-1.4 1.4"/>', s); },
    /* 设置页去重：原来 user 用了 4 次、lock/star/doc 各 3 次，用户分不清哪行是哪行 */
    check: function (s) { return wrap('<circle cx="12" cy="12" r="9"/><path d="M8 12.2l2.6 2.6L16.2 9"/>', s); },
    location: function (s) { return wrap('<path d="M12 21s7-6.2 7-11a7 7 0 1 0-14 0c0 4.8 7 11 7 11z"/><circle cx="12" cy="10" r="2.6"/>', s); },
    broom: function (s) { return wrap('<path d="M14 4l6 6"/><path d="M9.5 8.5l6 6"/><path d="M11 11l-5.5 5.5a2 2 0 0 0 0 2.8l.2.2a2 2 0 0 0 2.8 0L14 14"/><path d="M4 20l2-2"/>', s); },
    block: function (s) { return wrap('<circle cx="12" cy="12" r="9"/><path d="M5.6 5.6l12.8 12.8"/>', s); },
    receipt: function (s) { return wrap('<path d="M6 3.5h12a1 1 0 0 1 1 1v16l-3-2-2 2-2-2-2 2-2-2-3 2v-16a1 1 0 0 1 1-1z"/><path d="M9 8h6M9 12h6"/>', s); },
    gift: function (s) { return wrap('<rect x="3.5" y="9" width="17" height="11" rx="1.5"/><path d="M2.5 9h19M12 9v11"/><path d="M12 9c-1.5 0-4.5-.6-4.5-2.8A2.2 2.2 0 0 1 9.8 4C11.6 4 12 9 12 9zM12 9c1.5 0 4.5-.6 4.5-2.8A2.2 2.2 0 0 0 14.2 4C12.4 4 12 9 12 9z"/>', s); },
    fire: function (s) { return wrap('<path d="M12 21a6 6 0 0 0 6-6c0-4-3-6.5-4-9.5-1 2-2 3-3.5 4C9 10.8 8 12.5 8 15a4 4 0 0 0 4 6z"/><path d="M12 21a2.5 2.5 0 0 0 2.5-2.5c0-1.5-1-2.5-2.5-4-1.5 1.5-2.5 2.5-2.5 4A2.5 2.5 0 0 0 12 21z"/>', s); },
    shield: function (s) { return wrap('<path d="M12 3l7.5 3v5.5c0 4.4-3.1 8.2-7.5 9.5-4.4-1.3-7.5-5.1-7.5-9.5V6L12 3z"/><path d="M9 12l2.2 2.2L15.5 10"/>', s); },

    /* 状态/空态 */
    /* 附件 */
    fileDown: function (s) { return wrap('<path d="M14 3v5h5"/><path d="M14 3H6a2 2 0 00-2 2v14a2 2 0 002 2h12a2 2 0 002-2V8z"/><path d="M12 12v5M9.5 14.5L12 17l2.5-2.5"/>', s); },
    leaf: function (s) { return wrap('<path d="M5 19c0-8 5-13 14-14 1 9-4 14-11 14H5z"/><path d="M5 19c3-4 6-6 10-8"/>', s); },
    user: function (s) { return wrap('<circle cx="12" cy="8" r="3.6"/><path d="M4.5 20c1.3-3.8 4-5.6 7.5-5.6s6.2 1.8 7.5 5.6"/>', s); },
    users: function (s) { return wrap('<circle cx="9" cy="8" r="3.2"/><path d="M2.5 19c1.1-3.3 3.4-5 6.5-5s5.4 1.7 6.5 5"/><circle cx="17" cy="9" r="2.4"/><path d="M16 14.5c2.6.3 4.4 1.8 5.3 4.5"/>', s); },
    lock: function (s) { return wrap('<rect x="4.5" y="10" width="15" height="10" rx="2.5"/><path d="M8 10V7.5a4 4 0 0 1 8 0V10"/>', s); },
    eye: function (s) { return wrap('<path d="M2.5 12S6 6 12 6s9.5 6 9.5 6-3.5 6-9.5 6-9.5-6-9.5-6z"/><circle cx="12" cy="12" r="2.6"/>', s); },
    inbox: function (s) { return wrap('<path d="M3.5 13.5 6 5.5h12l2.5 8v5a1 1 0 0 1-1 1h-15a1 1 0 0 1-1-1z"/><path d="M3.5 13.5H9a3 3 0 0 0 6 0h5.5"/>', s); },

    /* 编辑器工具条 */
    bold: function (s) { return solid('<path d="M7 4h6.2a4 4 0 0 1 0 8H7zm0 8h7a4 4 0 0 1 0 8H7z"/>', s); },
    italic: function (s) { return solid('<path d="M10 4h8M6 20h8M14 4 10 20"/>', s); },
    h2: function (s) { return solid('<path d="M3 5v14M11 5v14M3 12h8M15 9a3 3 0 1 1 4.5 2.6L15 19h6"/>', s); },
    quote: function (s) { return solid('<path d="M9.5 6C7 6 5 8 5 10.5S7 15 9 15c-.3 1.5-1.2 2.4-2.5 3 .5.5 1.2.8 2 .8 2.2 0 4-2.2 4-5V10.5C12.5 8 11.3 6 9.5 6zm9 0C16 6 14 8 14 10.5s2 4.5 4 4.5c-.3 1.5-1.2 2.4-2.5 3 .5.5 1.2.8 2 .8 2.2 0 4-2.2 4-5V10.5C21.5 8 20.3 6 18.5 6z"/>', s); },
    list: function (s) { return solid('<circle cx="5" cy="7" r="1.4"/><circle cx="5" cy="12" r="1.4"/><circle cx="5" cy="17" r="1.4"/><path d="M9.5 7H20M9.5 12H20M9.5 17H20" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" fill="none"/>', s); },
    link: function (s) { return wrap('<path d="M10 13.5a4 4 0 0 0 5.7 0l2.8-2.8a4 4 0 1 0-5.7-5.7l-1.3 1.3"/><path d="M14 10.5a4 4 0 0 0-5.7 0l-2.8 2.8a4 4 0 1 0 5.7 5.7l1.3-1.3"/>', s); },
    image: function (s) { return wrap('<rect x="3" y="4.5" width="18" height="15" rx="2.5"/><circle cx="8.5" cy="10" r="1.6"/><path d="M4 17.5 9 12.5l3.5 3.5L16 13l4 4.5"/>', s); },
    clear: function (s) { return wrap('<path d="M6 6l12 12M18 6L6 18"/>', s); },
    eraser: function (s) { return wrap('<path d="m4 15 6-6 7 7-3 3H7z"/><path d="M14 4 20 10l-6 6"/>', s); },

    /* 消息类 */
    comment: function (s) { return wrap('<path d="M4 5.5A1.5 1.5 0 0 1 5.5 4h13A1.5 1.5 0 0 1 20 5.5v9a1.5 1.5 0 0 1-1.5 1.5H10l-4.4 3.8A.6.6 0 0 1 4 19.3z"/>', s); },
    heart: function (s) { return wrap('<path d="M12 20.5C7 17 3.5 14 3.5 10.5A4.2 4.2 0 0 1 7.7 6.2 4.6 4.6 0 0 1 12 8.8a4.6 4.6 0 0 1 4.3-2.6 4.2 4.2 0 0 1 4.2 4.3c0 3.5-3.5 6.5-8.5 10z"/>', s); },
    /* 视频播放三角（列表页视频封面用） */
    play: function (s) { return wrap('<path d="M8 5.2v13.6L19 12z" stroke-linejoin="round"/>', s); },
    bell: function (s) { return wrap('<path d="M12 3a6 6 0 0 1 6 6v4l1.5 3h-15L6 13V9a6 6 0 0 1 6-6z"/><path d="M10 18.5a2 2 0 0 0 4 0"/>', s); },
    at: function (s) { return wrap('<circle cx="12" cy="12" r="3.2"/><path d="M15.2 8.8v4.7a2.6 2.6 0 0 0 5.2 0V12a8.4 8.4 0 1 0-3.4 6.7"/>', s); },
    share: function (s) { return wrap('<path d="M14 5h5v5"/><path d="M19 5l-8 8"/><path d="M19 13v5a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 5 18V7a1.5 1.5 0 0 1 1.5-1.5H11"/>', s); },
    doc: function (s) { return wrap('<path d="M6 3.5h7l5 5V20a1 1 0 0 1-1 1H6a1 1 0 0 1-1-1V4.5a1 1 0 0 1 1-1z"/><path d="M13 3.5V9h5"/>', s); },
    clock: function (s) { return wrap('<circle cx="12" cy="12" r="8.5"/><path d="M12 7.5V12l3 2"/>', s); },
    bookmark: function (s) { return wrap('<path d="M6.5 4.5h11a1 1 0 0 1 1 1v14l-6.5-4-6.5 4v-14a1 1 0 0 1 1-1z"/>', s); },
    star: function (s) { return wrap('<path d="m12 4 2.5 5.2 5.7.8-4.1 4 1 5.7-5.1-2.7-5.1 2.7 1-5.7-4.1-4 5.7-.8z"/>', s); },
    edit: function (s) { return wrap('<path d="M4 20h4l10-10-4-4L4 16v4z"/><path d="M14 6l4 4"/>', s); },
    chat: function (s) { return wrap('<path d="M4 5.5A1.5 1.5 0 0 1 5.5 4h13A1.5 1.5 0 0 1 20 5.5v9a1.5 1.5 0 0 1-1.5 1.5H10l-4.4 3.8A.6.6 0 0 1 4 19.3z"/>', s); }
  };

  /* 后台板块图标键 → 图标函数；兼容历史 emoji 配置 */
  var EMOJI_MAP = {
    '📢': 'megaphone', '📣': 'megaphone', '🔔': 'megaphone',
    '🎮': 'game', '🕹': 'game', '👾': 'game',
    '📷': 'camera', '📸': 'camera', '🎥': 'camera', '🖼': 'camera',
    '🍜': 'food', '🍲': 'food', '🍚': 'food', '🍛': 'food',
    '💪': 'fitness', '🏋': 'fitness', '⚽': 'fitness', '🏃': 'fitness',
    '🎵': 'music', '🎧': 'music', '🎤': 'music', '🎸': 'music',
    '📚': 'doc', '📖': 'doc', '💻': 'grid', '🖥': 'grid', '📱': 'grid'
  };

  /* 取图标：key 或 emoji 都支持；未知则用 grid */
  /* DIY 频道用图标（缺任何一个都会 fallback 成网格，导致所有频道图标一样） */
  P.home = function (s) {
    return wrap('<path d="M4 11 12 4l8 7v8a1 1 0 0 1-1 1h-4v-6h-6v6H5a1 1 0 0 1-1-1z"/>', s);
  };
  P.compass = function (s) {
    return wrap('<circle cx="12" cy="12" r="8.5"/><polygon points="15.5 8.5 13 13 8.5 15.5 11 11"/>', s);
  };
  P.shop = function (s) {
    return wrap('<path d="M4 7h16l-1.4 11.2a2 2 0 0 1-2 1.8H7.4a2 2 0 0 1-2-1.8L4 7z"/><path d="M9 7a3 3 0 0 1 6 0"/>', s);
  };
  P.arrow = function (s) {
    return wrap('<path d="M9 5l7 7-7 7"/>', s);
  };
  P.search = function (s) {
    return wrap('<circle cx="11" cy="11" r="7"/><path d="M16.5 16.5L21 21"/>', s);
  };
  P.calendar = function (s) {
    return wrap('<rect x="3.5" y="5" width="17" height="15.5" rx="2"/><path d="M3.5 9.5h17"/><path d="M8 3v4M16 3v4"/><path d="M8 13h2M14 13h2M8 17h2M14 17h2"/>', s);
  };
  P.fire = function (s) {
    return wrap('<path d="M12 3c3 4 4.5 6 4.5 8.5a4.5 4.5 0 0 1-9 0C7.5 9 9 7 12 3z"/><path d="M12 20a2.5 2.5 0 0 1-2.5-2.5c0-1.5 1-2.5 2.5-3.5 1.5 1 2.5 2 2.5 3.5A2.5 2.5 0 0 1 12 20z"/>', s);
  };
  P.book = function (s) {
    return wrap('<path d="M4 5a2 2 0 0 1 2-2h11v16H6a2 2 0 0 0-2 2V5z"/><path d="M8 7h7M8 10.5h7"/>', s);
  };
  /* 「我的」页功能行的「设置」入口：齿轮。
     原来借用 edit（铅笔）当设置图标，语义不对；按图标库规范 24×24 / 1.8 描边 / 圆头圆角 / currentColor。 */
  P.gear = function (s) {
    return wrap('<path d="M10.38 5.50L10.40 2.94A9.20 9.20 0 0 1 13.60 2.94L13.62 5.50A6.70 6.70 0 0 1 15.45 6.26L17.28 4.46A9.20 9.20 0 0 1 19.54 6.72L17.74 8.55A6.70 6.70 0 0 1 18.50 10.38L21.06 10.40A9.20 9.20 0 0 1 21.06 13.60L18.50 13.62A6.70 6.70 0 0 1 17.74 15.45L19.54 17.28A9.20 9.20 0 0 1 17.28 19.54L15.45 17.74A6.70 6.70 0 0 1 13.62 18.50L13.60 21.06A9.20 9.20 0 0 1 10.40 21.06L10.38 18.50A6.70 6.70 0 0 1 8.55 17.74L6.72 19.54A9.20 9.20 0 0 1 4.46 17.28L6.26 15.45A6.70 6.70 0 0 1 5.50 13.62L2.94 13.60A9.20 9.20 0 0 1 2.94 10.40L5.50 10.38A6.70 6.70 0 0 1 6.26 8.55L4.46 6.72A9.20 9.20 0 0 1 6.72 4.46L8.55 6.26A6.70 6.70 0 0 1 10.38 5.50Z"/><circle cx="12" cy="12" r="2.9"/>', s);
  };

  P.resolve = function (key, size) {
    if (!key) return P.grid(size);
    var k = EMOJI_MAP[key] || key;
    var fn = P[k] || P.grid;
    return fn(size);
  };

  return P;
})();
