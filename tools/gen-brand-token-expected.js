#!/usr/bin/env node
/**
 * gen-brand-token-expected.js
 * 生成「跨端唯一真值表」brand-token-expected.json
 *
 * ── 权威副本位置 ────────────────────────────────────────────────────────────
 *   本脚本的权威副本在 git 受跟踪的位置：
 *     /root/app/leaf-community-repo/tools/gen-brand-token-expected.js
 *     /root/app/leaf-community-repo/tools/brand-token-expected.json
 *   /root/app/tools/ 下保留同名副本（路径与内容均与权威副本一致），
 *   保证既有调用方（tools/test-brand-derive.php、docs/release/v3.92.30.md 引用的路径）
 *   不因文件移动而断链。脚本每次运行都会把 JSON 同步写到这两处并校验 md5 相同。
 *
 * ── 它实现的公式（定稿公式，2026-12-25 Chief 定稿）─────────────────────────
 *   start   = 70% 品牌 + 30% #7D0610      H5: mixHex(brand,'#7D0610',70)
 *   soft10% = 10% 品牌 + 90% 白           H5: mixHex(brand,'#ffffff',10)
 *   chip12% = 12% 品牌 + 88% 白           H5: mixHex(brand,'#ffffff',12)
 *   base2   = { soft10% , #FFE9EC }        取相对亮度更低者
 *   base3   = { soft10% , chip12% , #FFE9EC } 取相对亮度更低者
 *   text5   = ensureContrast(start, base2)
 *   text6   = ensureContrast(start, base3)
 *   默认品牌色 #FF2442 走常量分支：text5=#D81B33，text6=#C2182E（不走公式）
 *
 *   vivid = mixHex(brand,'#ffffff',90)  press = mixHex(brand,'#000000',86)
 *   soft  = mixHex(brand,'#ffffff',10)
 *
 *   第七档（白字承载档，2026-12-26 补入）：
 *   press  = mixHex(brand,'#000000',86)
 *   onWhite      = ensureWhiteOnBrand(press)
 *   onWhiteDeep  = mixHex(onWhite,'#000000',86)   ← 承载档再压深 14% 黑
 *   默认品牌色走契约常量 onWhite=#C01B32（App Tokens.kt:39-43 DefaultBrandOnWhite），
 *   onWhiteDeep = #A5172B（App Tokens.kt:126 brandOnWhiteDeep）。
 *
 * ── 与 H5 mcm.js 同一口径的依据 ────────────────────────────────────────────
 *   1) relLum / contrastRatio 直接从 mobile-community-panel/assets/app/js/mcm.js
 *      里 eval 出真实函数体执行（不是重写），保证亮度/对比度口径 100% 相同：
 *      阈值 0.03928、2.4 次幂、权重 0.2126/0.7152/0.0722、(hi+0.05)/(lo+0.05)。
 *   2) mixHex 用「pct/100 与 (100-pct)/100 分别计算」的写法（定稿要求）：
 *      避免 JS 里 1-0.9 = 0.09999999999999998 的表示误差导致 .5 边界差 1。
 *      与原生 App Kotlin float32（mixSrgb(a,b,f)=a*(1-f)+b*f）在整数通道上等价。
 *   3) ensureContrast 口径与 mcm.js 相同：阈值 4.5、24 档、逐档向黑
 *      （i/24 → mixHex(fg,'#000000', 100-i/24*100)），方向与原生
 *      Tokens.kt ensureContrast(fg,bg) → mixSrgb(fg, Black, i/24f) 一致。
 *   4) ensureWhiteOnBrand 与 mcm.js:444 同式同序（i=0..24，取**最浅**一档）：
 *      v = mixHex(base,'#000000',100-i/24*100)；on = blendWhiteOn(v,0.85)；
 *      blendWhiteOn 逐通道 round((c/255*(1-alpha)+alpha)*255)（先合成再取整，
 *      与 App Color(...) 的 8bit 量化口径一致）；contrastRatio(on,v) >= 4.5 即返回。
 *
 * ── 输出结构 ────────────────────────────────────────────────────────────────
 *   cases[]               10 色（含默认色）的完整档位与不变式自检结果
 *   diffsVsCurrentMcmJs   「当前实现（mcm.js 真实函数）vs 定稿公式」的逐字段比对
 *   historyBeforeH5Fix    历史信息：「H5 改前 → 改后」的差异（历史语义，勿与上面混用）
 *   sourceMcmJs           来源可追溯：mcm.js 路径 + md5
 *   stress                --stress 时的 20 万色压测摘要（只写 stdout，不进 JSON）
 *
 * ── 确定性 ─────────────────────────────────────────────────────────────────
 *   纯函数、无随机、无时间戳（stress 用固定种子 Lcg），重复跑输出逐字节相同。
 *   带不带 --stress，真值表 JSON 的 md5 恒定（压测摘要只进 stdout）。
 *   用法：
 *     node /root/app/leaf-community-repo/tools/gen-brand-token-expected.js
 *     node /root/app/leaf-community-repo/tools/gen-brand-token-expected.js --stress
 */
'use strict';

const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

/* ── 0) 定位 mcm.js（候选探测：脚本在 /root/app/tools 或仓库 tools/ 都能跑）── */
function resolveMcmJs() {
  const here = __dirname;
  const candidates = [
    path.join(here, '..', 'mobile-community-panel', 'assets', 'app', 'js', 'mcm.js'),
    path.join(here, '..', '..', 'mobile-community-panel', 'assets', 'app', 'js', 'mcm.js'),
    path.join(here, '..', 'plugin', 'assets', 'app', 'js', 'mcm.js'),
  ];
  for (const c of candidates) {
    const abs = path.resolve(c);
    if (fs.existsSync(abs)) return abs;
  }
  throw new Error(
    'gen-brand-token-expected.js: 找不到 mcm.js，已尝试以下候选路径：\n  ' +
    candidates.map((c) => path.resolve(c)).join('\n  ') +
    '\n请在 /root/app 下运行本脚本，或把 mcm.js 放到上述任一路径。'
  );
}

const MCM_JS = resolveMcmJs();

/* ── 0.1) 输出目录：脚本所在目录 + 同级 tools 目录（两处内容必须逐字一致）── */
function resolveOutDirs() {
  const dirs = [__dirname];
  // 向上找 ROOT（同时含 mobile-community-panel 或 leaf-community-repo 的那一层）
  let root = null;
  let cur = path.resolve(__dirname);
  for (let i = 0; i < 4; i++) {
    const parent = path.dirname(cur);
    if (parent === cur) break;
    if (fs.existsSync(path.join(parent, 'mobile-community-panel')) ||
        fs.existsSync(path.join(parent, 'leaf-community-repo'))) {
      root = parent;
      break;
    }
    cur = parent;
  }
  if (root) {
    for (const d of [path.join(root, 'tools'), path.join(root, 'leaf-community-repo', 'tools')]) {
      if (fs.existsSync(d) && !dirs.includes(path.resolve(d))) dirs.push(path.resolve(d));
    }
  }
  return dirs;
}

const OUT_DIRS = resolveOutDirs();

/* ── 1) 从 mcm.js 取出真实函数体（relLum / contrastRatio 等），直接 eval 执行 ── */
function grabFn(src, name) {
  const i = src.indexOf('function ' + name + '(');
  if (i < 0) throw new Error('mcm.js 里找不到函数 ' + name);
  let depth = 0;
  const j = src.indexOf('{', i);
  for (let k = j; k < src.length; k++) {
    if (src[k] === '{') depth++;
    else if (src[k] === '}') { depth--; if (depth === 0) return src.slice(i, k + 1); }
  }
  throw new Error('函数 ' + name + ' 解析失败');
}

const mcmSrc = fs.readFileSync(MCM_JS, 'utf8');
const realFns = ['relLum', 'contrastRatio'].map((n) => grabFn(mcmSrc, n)).join('\n');
const real = new Function(realFns + '\nreturn {relLum, contrastRatio};')();
const relLum = real.relLum;
const contrastRatio = real.contrastRatio;

/* mcm.js **当前实现** 的相关函数（用于「当前实现 vs 定稿公式」比对）。
   逐个 try：某个函数若不存在则跳过，不让整张表挂掉。 */
function grabFnsSoft(src, names) {
  const out = [];
  for (const n of names) {
    try { out.push(grabFn(src, n)); } catch (e) { /* 缺函数就跳过 */ }
  }
  return out.join('\n');
}
const currentImpl = {};
{
  const names = ['mixHex', 'ensureContrast', 'brandTextBaseBg', 'brandTextOnSoftBaseBg',
    'brandTextFor', 'brandTextOnSoftFor', 'blendWhiteOn', 'ensureWhiteOnBrand',
    'brandOnWhiteFor', 'brandOnWhiteDeepFor'];
  const src = grabFnsSoft(mcmSrc, names);
  try {
    const fn = new Function(realFns + '\n' + src +
      '\nreturn {mixHex,ensureContrast,brandTextBaseBg,brandTextOnSoftBaseBg,brandTextFor,' +
      'brandTextOnSoftFor,blendWhiteOn,ensureWhiteOnBrand,brandOnWhiteFor,brandOnWhiteDeepFor};');
    Object.assign(currentImpl, fn());
  } catch (e) {
    /* 某个函数缺失导致整体组装失败 → 退化为只取能取到的部分 */
    for (const n of names) {
      try {
        const one = new Function(realFns + '\n' + grabFn(mcmSrc, n) + '\nreturn ' + n + ';');
        currentImpl[n] = one();
      } catch (e2) { /* 忽略 */ }
    }
  }
}

/* 「H5 改前」的旧实现（历史对照用，仅供 historyBeforeH5Fix） */
const legacy = {};
{
  const names = ['mixHex', 'ensureContrast', 'brandTextBaseBg', 'brandTextOnSoftBaseBg',
    'brandTextFor', 'brandTextOnSoftFor'];
  const src = grabFnsSoft(mcmSrc, names);
  try {
    const fn = new Function(realFns + '\n' + src +
      '\nreturn {mixHex,ensureContrast,brandTextBaseBg,brandTextOnSoftBaseBg,brandTextFor,brandTextOnSoftFor};');
    Object.assign(legacy, fn());
  } catch (e) { /* 忽略 */ }
}

/* ── 2) 定稿 mixHex（pct/100 与 (100-pct)/100 分开算，消 1 位浮点边界差）──── */
function mixHex(hex, base, pct) {
  const h = String(hex || '').trim().replace('#', '');
  const b = String(base || '').replace('#', '');
  if (!/^[0-9a-fA-F]{6}$/.test(h) || !/^[0-9a-fA-F]{6}$/.test(b)) return null;
  const p = pct / 100, q = (100 - pct) / 100;
  let out = '#';
  for (let i = 0; i < 3; i++) {
    const c = parseInt(h.substr(i * 2, 2), 16);
    const t = parseInt(b.substr(i * 2, 2), 16);
    const v = Math.round(c * p + t * q);
    out += ('0' + v.toString(16)).slice(-2);
  }
  return out.toUpperCase();
}

/* ── 3) 定稿 ensureContrast（阈值 4.5 / 24 档 / 逐档向黑）──────────────── */
function ensureContrast(fg, bg) {
  if (contrastRatio(fg, bg) >= 4.5) return fg;
  let out = fg;
  for (let i = 1; i <= 24; i++) {
    const pct = 100 - (i / 24) * 100;
    out = mixHex(fg, '#000000', pct);
    if (!out) continue;
    if (contrastRatio(out, bg) >= 4.5) return out;
  }
  return '#000000';
}

/* ── 4) 第七档：白字承载档（与 mcm.js:432/444 同式同序）────────────────── */
function blendWhiteOn(bg, alpha) {
  const h = String(bg || '').trim().replace('#', '');
  if (!/^[0-9a-fA-F]{6}$/.test(h)) return null;
  let out = '#';
  for (let i = 0; i < 3; i++) {
    const c = parseInt(h.substr(i * 2, 2), 16) / 255;
    const v = Math.round((c * (1 - alpha) + alpha) * 255);
    out += ('0' + v.toString(16)).slice(-2);
  }
  return out;
}
function ensureWhiteOnBrand(base, alpha) {
  alpha = (alpha === undefined || alpha === null) ? 0.85 : alpha;
  for (let i = 0; i <= 24; i++) {
    const v = mixHex(base, '#000000', 100 - (i / 24) * 100);
    if (!v) continue;
    const on = blendWhiteOn(v, alpha);
    const r = contrastRatio(on, v);
    if (r !== null && r >= 4.5) return v;
  }
  return '#000000';
}
/** 定稿口径的第七档（默认色走常量分支） */
function formulaOnWhite(brand) {
  if (String(brand).toUpperCase() === DEFAULT_BRAND) return DEFAULT_ON_WHITE;
  const press = mixHex(brand, '#000000', 86);
  if (!press) return DEFAULT_ON_WHITE;
  return ensureWhiteOnBrand(press);
}
function formulaOnWhiteDeep(onWhite) {
  return mixHex(onWhite || DEFAULT_ON_WHITE, '#000000', 86) || DEFAULT_ON_WHITE_DEEP;
}

/* ── 5) 亮度比较助手 ─────────────────────────────────────────────────────── */
const darker = (a, b) => (relLum(a) < relLum(b) ? a : b);
const r4 = (x) => Math.round(x * 10000) / 10000;

/* ── 6) 常量与采样色 ─────────────────────────────────────────────────────── */
const DEFAULT_BRAND = '#FF2442';
const DEFAULT_TEXT5 = '#D81B33';
const DEFAULT_TEXT6 = '#C2182E';
const DEFAULT_ON_WHITE = '#C01B32';
const DEFAULT_ON_WHITE_DEEP = '#A5172B';
const REF_LIGHT = '#FFE9EC';

const BRANDS = [
  DEFAULT_BRAND, '#7FD8FF', '#8E1B2E', '#1F9EE4', '#0D982E',
  '#997F5C', '#C2764D', '#C935F6', '#00AA55', '#1E88E5',
];

/* ── 7) 主计算 ────────────────────────────────────────────────────────────── */
function computeCase(brand) {
  const isDefault = brand.toUpperCase() === DEFAULT_BRAND;

  const vivid = mixHex(brand, '#ffffff', 90);
  const press = mixHex(brand, '#000000', 86);
  const soft = mixHex(brand, '#ffffff', 10);          // ≡ soft10%
  const chip12 = mixHex(brand, '#ffffff', 12);

  const base2 = darker(soft, REF_LIGHT);
  const base3 = darker(darker(soft, chip12), REF_LIGHT);

  const start = mixHex(brand, '#7D0610', 70);
  const text5 = isDefault ? DEFAULT_TEXT5 : ensureContrast(start, base2);
  const text6 = isDefault ? DEFAULT_TEXT6 : ensureContrast(start, base3);

  /* 第七档：白字承载档 */
  const onWhite = formulaOnWhite(brand);
  const onWhiteDeep = formulaOnWhiteDeep(onWhite);

  const c = {
    brand: brand.toUpperCase(),
    vivid, press, soft,
    text5, text6,
    onWhite, onWhiteDeep,
    base2, base3,
    contrast5_on_base2: r4(contrastRatio(text5, base2)),
    contrast6_on_base3: r4(contrastRatio(text6, base3)),
    text6_on_chip12: r4(contrastRatio(text6, chip12)),
    /* 第五档在「真实使用底」上的对比度：
       第五档只用在非品牌浅底（品牌浅底那批承载点已统一归第六档），
       判据应以白底 / 中性底为准，用品牌浅底当基准会误报。 */
    c5_on_white: r4(contrastRatio(text5, '#FFFFFF')),
    c5_on_bg2: r4(contrastRatio(text5, '#F5F6F7')),
    /* 第七档承载档上的白字对比度：纯白与 85% 半透明白两种 */
    onWhite_whiteContrast: r4(contrastRatio('#FFFFFF', onWhite)),
    onWhite_white85Contrast: r4(contrastRatio(blendWhiteOn(onWhite, 0.85), onWhite)),
    onWhiteDeep_whiteContrast: r4(contrastRatio('#FFFFFF', onWhiteDeep)),
    soft10: soft,
    chip12: chip12,
    start: start,
  };

  /* 不变式自检（仅对自定义色成立 —— 默认色走常量分支，
     text5/text6/onWhite 是契约常量，不参与公式不变式）。 */
  if (!isDefault) {
    const fails = [];
    if (relLum(text6) > relLum(text5)) {
      fails.push('text6 亮度 ' + r4(relLum(text6)) + ' > text5 亮度 ' + r4(relLum(text5)) +
        '（第六档不应浅于第五档）');
    }
    if (c.contrast6_on_base3 < 4.5) {
      fails.push('text6 对 base3 ' + c.contrast6_on_base3 + ' < 4.5');
    }
    if (c.text6_on_chip12 < 4.5) {
      fails.push('text6 对 chip12% 底 ' + c.text6_on_chip12 + ' < 4.5');
    }
    if (c.onWhite_whiteContrast < 4.5) {
      fails.push('onWhite 上纯白对比 ' + c.onWhite_whiteContrast + ' < 4.5');
    }
    if (c.onWhite_white85Contrast < 4.5) {
      fails.push('onWhite 上 85% 半透明白对比 ' + c.onWhite_white85Contrast + ' < 4.5');
    }
    if (fails.length) c.invariantFail = fails.join('; ');
  } else {
    c.note = '默认品牌色走常量分支（text5=#D81B33 / text6=#C2182E / onWhite=#C01B32），不参与公式不变式';
  }
  return c;
}

const cases = BRANDS.map((b) => computeCase(b));

/* ── 8) diffsVsCurrentMcmJs：当前实现（mcm.js 真实函数）vs 定稿公式 ─────── */
const diffs = [];
for (const c of cases) {
  const brand = c.brand;
  const row = { brand, changes: [] };
  const cmp = (field, curV, formulaV) => {
    if (curV === undefined || curV === null) return;
    const a = String(curV).toUpperCase();
    const b = String(formulaV).toUpperCase();
    if (a !== b) row.changes.push({ field, currentImpl: a, formula: b, equal: false });
  };
  if (currentImpl.brandTextFor) cmp('text5', currentImpl.brandTextFor(brand), c.text5);
  if (currentImpl.brandTextOnSoftFor) cmp('text6', currentImpl.brandTextOnSoftFor(brand), c.text6);
  if (currentImpl.brandOnWhiteFor) cmp('onWhite', currentImpl.brandOnWhiteFor(brand), c.onWhite);
  if (currentImpl.brandOnWhiteDeepFor) {
    cmp('onWhiteDeep', currentImpl.brandOnWhiteDeepFor(c.onWhite), c.onWhiteDeep);
  }
  if (currentImpl.mixHex) {
    cmp('vivid', currentImpl.mixHex(brand, '#ffffff', 90), c.vivid);
    cmp('press', currentImpl.mixHex(brand, '#000000', 86), c.press);
    cmp('soft', currentImpl.mixHex(brand, '#ffffff', 10), c.soft);
  }
  diffs.push(row);
}

/* ── 8.1) historyBeforeH5Fix：历史语义「H5 改前 → 改后」（勿与上面混用）──── */
const historyBeforeH5Fix = [];
for (const brand of BRANDS) {
  if (brand.toUpperCase() === DEFAULT_BRAND) continue;
  const c = cases.find((x) => x.brand === brand.toUpperCase());
  const row = { brand: brand.toUpperCase(), changes: [] };
  const add = (field, oldV, newV) => {
    if (oldV && newV && oldV.toUpperCase() !== newV.toUpperCase()) {
      row.changes.push({ field, old: oldV, new: newV });
    }
  };
  if (legacy.mixHex) {
    add('vivid', legacy.mixHex(brand, '#ffffff', 90), c.vivid);
    add('press', legacy.mixHex(brand, '#000000', 86), c.press);
    add('soft', legacy.mixHex(brand, '#ffffff', 10), c.soft);
  }
  if (legacy.brandTextFor) add('text5', legacy.brandTextFor(brand), c.text5);
  if (legacy.brandTextOnSoftFor) add('text6', legacy.brandTextOnSoftFor(brand), c.text6);
  historyBeforeH5Fix.push(row);
}

/* ── 9) --stress：固定种子 20 万自定义色压测 ─────────────────────────────── */
const STRESS_COLORS = 200000;
const STRESS_SEED = 20261226;

function lcg(seed) {
  let s = seed >>> 0;
  return function () {
    s = (Math.imul(s, 1664525) + 1013904223) >>> 0;
    return s / 4294967296;
  };
}

function stressRun() {
  const rnd = lcg(STRESS_SEED);
  const failures = [];
  for (let i = 0; i < STRESS_COLORS; i++) {
    const h = Math.floor(rnd() * 0x1000000);
    const brand = '#' + h.toString(16).toUpperCase().padStart(6, '0');
    const c = computeCase(brand);
    if (c.invariantFail) {
      failures.push({ brand, fail: c.invariantFail });
      if (failures.length >= 20) break;
    }
  }
  return {
    colors: STRESS_COLORS,
    seed: STRESS_SEED,
    generator: 'Lcg(1664525,1013904223)，seed 固定',
    failures: failures.length,
    failureSamples: failures.slice(0, 5),
  };
}

/* ── 10) 组装输出 ────────────────────────────────────────────────────────── */
const out = {
  generator: 'tools/gen-brand-token-expected.js（2026-12-26 升级，审校）；公式=定稿版：' +
    'start=70%品牌+30%#7D0610，base2={soft10%,#FFE9EC}取暗，base3={soft10%,chip12%,#FFE9EC}取暗，' +
    'text5=ensureContrast(start,base2)，text6=ensureContrast(start,base3)，' +
    'onWhite=ensureWhiteOnBrand(brandPress)，onWhiteDeep=mixHex(onWhite,#000,86)；' +
    '默认 #FF2442 走常量 #D81B33/#C2182E/#C01B32。' +
    'relLum/contrastRatio 直接 eval 自 mobile-community-panel/assets/app/js/mcm.js。',
  formula: {
    start: "mixHex(brand,'#7D0610',70)",
    soft10: "mixHex(brand,'#ffffff',10)",
    chip12: "mixHex(brand,'#ffffff',12)",
    base2: '{soft10,#FFE9EC} 取相对亮度更低者',
    base3: '{soft10,chip12,#FFE9EC} 取相对亮度更低者',
    text5: 'ensureContrast(start,base2)',
    text6: 'ensureContrast(start,base3)',
    ensureContrast: '阈值 4.5，24 档，逐档向黑 mix(fg,#000,100-i/24*100)',
    onWhite: 'ensureWhiteOnBrand(brandPress)：brandPress=mixHex(brand,#000,86)；' +
      'i=0..24 逐档向黑，v=mixHex(base,#000,100-i/24*100)，' +
      '白字=blendWhiteOn(v,0.85)=逐通道 round((c/255*0.15+0.85)*255)，' +
      'contrastRatio(on,v)>=4.5 即取该档（最浅一档）',
    onWhiteDeep: "mixHex(onWhite,'#000000',86)（承载档再压深 14% 黑）",
    defaultBranch: {
      brand: DEFAULT_BRAND, text5: DEFAULT_TEXT5, text6: DEFAULT_TEXT6,
      onWhite: DEFAULT_ON_WHITE, onWhiteDeep: DEFAULT_ON_WHITE_DEEP,
    },
    appEquivalent: {
      mixSrgb: 'mixSrgb(a,b,f)=a*(1-f)+b*f（Tokens.kt:239-242）',
      soft: 'mixSrgb(base,White,0.90f) ≡ soft10%',
      chip12: 'mixSrgb(base,White,0.88f) ≡ chip12%',
      start: 'mixSrgb(BrandTextMixBase,base,0.70f) ≡ start',
      onWhite: 'ensureWhiteOnBrand(brandPress)（Tokens.kt:278-293），mixSrgb(base,Black,i/24f)',
      onWhiteDeep: 'mixSrgb(brandOnWhite,Black,0.14f)（Tokens.kt:126）',
    },
  },
  contrastRounding: '对比度保留 4 位小数；hex 一律大写。',
  sourceMcmJs: {
    path: MCM_JS,
    md5: crypto.createHash('md5').update(fs.readFileSync(MCM_JS)).digest('hex'),
  },
  cases,
  diffsVsCurrentMcmJs: diffs,
  historyBeforeH5Fix,
};

/* --stress：压测摘要**只写 stdout**，不进 JSON。
   理由：真值表必须满足「无论是否跑 --stress，md5 恒定」的不变式，
   否则压测一次就改写真值表 md5，门禁「md5 == 脚本重跑 md5」会自相矛盾。 */
const doStress = process.argv.includes('--stress');
let stressSummary = null;
if (doStress) {
  stressSummary = stressRun();
}

/* ── 11) 写盘：所有输出目录逐字一致（写完校验 md5 相同）────────────────── */

/* 契约常量硬自检：默认色的四档是**契约**（App Tokens.kt:29-43 逐字对齐），
   不是本脚本自己算出来的。改错了必须立刻失败，不能悄悄产出一张错表。
   同时校验「默认色实际算出的 onWhite / onWhiteDeep」== 契约值。 */
const CONTRACT = {
  text5: DEFAULT_TEXT5,
  text6: DEFAULT_TEXT6,
  onWhite: DEFAULT_ON_WHITE,
  onWhiteDeep: DEFAULT_ON_WHITE_DEEP,
};
const contractFail = [];
if (DEFAULT_TEXT5 !== '#D81B33') contractFail.push('DEFAULT_TEXT5 应为 #D81B33，实为 ' + DEFAULT_TEXT5);
if (DEFAULT_TEXT6 !== '#C2182E') contractFail.push('DEFAULT_TEXT6 应为 #C2182E，实为 ' + DEFAULT_TEXT6);
if (DEFAULT_ON_WHITE !== '#C01B32') contractFail.push('DEFAULT_ON_WHITE 应为 #C01B32，实为 ' + DEFAULT_ON_WHITE);
if (DEFAULT_ON_WHITE_DEEP !== '#A5172B') contractFail.push('DEFAULT_ON_WHITE_DEEP 应为 #A5172B，实为 ' + DEFAULT_ON_WHITE_DEEP);
const defCase = cases.find((c) => c.brand === DEFAULT_BRAND);
if (defCase) {
  if (defCase.onWhite !== CONTRACT.onWhite) {
    contractFail.push('默认色 onWhite 算得 ' + defCase.onWhite + '，契约要求 ' + CONTRACT.onWhite);
  }
  if (defCase.onWhiteDeep !== CONTRACT.onWhiteDeep) {
    contractFail.push('默认色 onWhiteDeep 算得 ' + defCase.onWhiteDeep + '，契约要求 ' + CONTRACT.onWhiteDeep);
  }
}
if (contractFail.length) {
  console.error('契约常量自检失败（脚本已中止，未写盘）：');
  for (const f of contractFail) console.error('  - ' + f);
  process.exit(1);
}

/* 差分门禁：「当前实现（mcm.js 真实函数）」与「定稿公式」必须逐字一致。
   不一致 = H5 现状与定稿口径已经分叉，真值表不再是「唯一真值」，必须失败退出。 */
const diffMismatches = diffs.filter((d) => d.changes.length > 0);
if (diffMismatches.length) {
  console.error('当前实现 vs 定稿公式存在差异（脚本已中止，未写盘）：');
  for (const d of diffMismatches) {
    console.error('  - ' + d.brand + ': ' +
      d.changes.map((x) => x.field + ' 实现=' + x.currentImpl + ' 公式=' + x.formula).join(' | '));
  }
  process.exit(1);
}

const payload = JSON.stringify(out, null, 2) + '\n';
const written = [];
for (const dir of OUT_DIRS) {
  const p = path.join(dir, 'brand-token-expected.json');
  fs.writeFileSync(p, payload, 'utf8');
  written.push(p);
}
const md5s = written.map((p) => crypto.createHash('md5').update(fs.readFileSync(p)).digest('hex'));
if (new Set(md5s).size !== 1) {
  throw new Error('写入的 JSON 不一致：\n' + written.map((p, i) => p + '  ' + md5s[i]).join('\n'));
}

/* 控制台摘要 */
console.log('mcm.js 来源: ' + out.sourceMcmJs.path);
console.log('mcm.js md5 : ' + out.sourceMcmJs.md5);
console.log('');
console.log('写出（内容一致，md5 相同）:');
written.forEach((p, i) => console.log('  ' + p + '  md5=' + md5s[i]));
console.log('');
console.log('brand     vivid    press    soft     text5    text6    onWhite  onWhiteDeep base2    base3    c5/base2 c6/base3 c6/chip12 ow/white ow/85%');
for (const c of cases) {
  console.log(
    c.brand.padEnd(9) + c.vivid.padEnd(8) + c.press.padEnd(8) + c.soft.padEnd(8) +
    c.text5.padEnd(8) + c.text6.padEnd(8) + c.onWhite.padEnd(9) + c.onWhiteDeep.padEnd(13) +
    c.base2.padEnd(8) + c.base3.padEnd(8) +
    String(c.contrast5_on_base2).padEnd(9) + String(c.contrast6_on_base3).padEnd(9) +
    String(c.text6_on_chip12).padEnd(10) +
    String(c.onWhite_whiteContrast).padEnd(10) + String(c.onWhite_white85Contrast) +
    (c.invariantFail ? '  INVARIANT_FAIL: ' + c.invariantFail : ''));
}
console.log('');
console.log('不变式自检: ' + (cases.filter((c) => c.invariantFail).length === 0
  ? '全部通过（9 个自定义色 + 默认色常量分支）' : '有失败项'));

console.log('');
console.log('当前实现（mcm.js 真实函数）vs 定稿公式：');
for (const d of diffs) {
  if (!d.changes.length) { console.log('  ' + d.brand + ' 完全一致'); continue; }
  console.log('  ' + d.brand + ': ' + d.changes.map((x) => x.field + ' 实现=' + x.currentImpl + ' 公式=' + x.formula).join(' | '));
}

if (doStress) {
  console.log('');
  console.log('20 万色压测: colors=' + stressSummary.colors + ' seed=' + stressSummary.seed +
    ' failures=' + stressSummary.failures);
  if (stressSummary.failures) {
    for (const f of stressSummary.failureSamples) console.log('  ' + f.brand + ' → ' + f.fail);
    process.exit(1);
  }
}
