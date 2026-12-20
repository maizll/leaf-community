#!/bin/bash
# 落叶社区前端构建：源码压缩 + 三处分发同步（插件 assets/app、app-upload、APK assets/www 由打包脚本处理）
set -e
SRC=/root/app/mobile-community
cd "$SRC"

# 1) JS 压缩（terser，保留 UTF-8）
npx --yes terser@5 js/mcm.js -c -m -o js/mcm.min.js
node --check js/mcm.min.js

# 2) CSS 压缩（安全正则）
node -e "
const fs = require('fs');
let css = fs.readFileSync('css/mcm.css', 'utf8');
css = css.replace(/\/\*[\s\S]*?\*\//g, '');
css = css.replace(/\s*([{}:;,>~])\s*/g, '\$1');
css = css.replace(/;}/g, '}');
css = css.replace(/\n+/g, '');
css = css.replace(/ {2,}/g, ' ');
fs.writeFileSync('css/mcm.min.css', css);
"

# 2b) 令牌 CSS 压缩
node -e "
const fs = require('fs');
let css = fs.readFileSync('css/mcm-tokens.css', 'utf8');
css = css.replace(/\/\*[\s\S]*?\*\//g, '');
css = css.replace(/\s*([{}:;,>~])\s*/g, '\$1');
css = css.replace(/;}/g, '}');
css = css.replace(/\n+/g, '');
css = css.replace(/ {2,}/g, ' ');
fs.writeFileSync('css/mcm-tokens.min.css', css);
"

# 2c) 由模板生成 index.html（每次覆盖重写，杜绝重复注入与版本戳残留）
BUILD_VER=$(grep -oE "MCP_VER', '[0-9.]+'" /root/app/mobile-community-panel/mobile-community-panel.php | grep -oE "[0-9.]+" | head -1)
BUILD_VER=${BUILD_VER:-dev}
node -e "
const fs = require('fs');
let h = fs.readFileSync('index.template.html', 'utf8');
h = h.split('__BUILD__').join('$BUILD_VER');
fs.writeFileSync('index.html', h);
const n = (h.match(/MCM_BUILD/g) || []).length;
console.log('index.html 已按模板生成 · 构建号 ' + '$BUILD_VER' + ' · MCM_BUILD 出现 ' + n + ' 次');
"

# 3) 同步到交付副本（整站即 H5，不再发布到 /app/ 静态目录）
#    保留 3 处：插件内（?mcp_app=1 动态入口读取）、仓库插件、APK 内置
TARGETS="
/root/app/mobile-community-panel/assets/app
/root/app/leaf-community-repo/plugin/assets/app
/root/app/mobile-community-app/assets/www
"
#    下面的 rm -rf "$DEST" 会整目录重建 —— 但 assets/app/*.apk 是「交付物」不是「构建产物」：
#    插件内置 APK（maizll-leaf-community.apk）被 class-mcp-update.php 的 BUNDLED_APK_CODE
#    （当前 125）直接引用，命中它即零网络直出。一旦被静默删除，版本常量与实际文件错位，
#    APK 下载掉回远程镜像链 → 国内服务器 502 复发。
#    因此：删前把每个 DEST 的 *.apk 暂存到 APK_STASH，复制完放回，并逐文件 md5 复核；
#    「构建前有、构建后没了或变了」一律 BUILD FAIL（宁可构建失败，也不要静默埋雷）。
APK_STASH=$(mktemp -d "${TMPDIR:-/tmp}/mcm-apk-stash.XXXXXX")
APK_IDX=0
APK_RESTORED=0
APK_LOST=0

for DEST in $TARGETS; do
  APK_IDX=$((APK_IDX + 1))
  KEEP="$APK_STASH/t$APK_IDX"
  mkdir -p "$KEEP"
  for f in "$DEST"/*.apk; do
    [ -e "$f" ] || continue
    cp -p "$f" "$KEEP/"
  done

  rm -rf "$DEST"
  mkdir -p "$DEST"
  cp -r "$SRC/." "$DEST/"
  # 仓库 app-spa 不跟踪 min 产物（.gitignore），但线上必须靠它兜底 → 强制补齐
  cp -f "$SRC/js/mcm.min.js" "$DEST/js/" 2>/dev/null || true
  cp -f "$SRC/css/mcm.min.css" "$DEST/css/" 2>/dev/null || true
  cp -f "$SRC/css/mcm-tokens.min.css" "$DEST/css/" 2>/dev/null || true

  # 回填暂存的 APK：md5 必须与暂存前完全一致，否则中止构建
  for f in "$KEEP"/*.apk; do
    [ -e "$f" ] || continue
    cp -p "$f" "$DEST/"
    S_MD5=$(md5sum "$f" | awk '{print $1}')
    D_MD5=$(md5sum "$DEST/$(basename "$f")" 2>/dev/null | awk '{print $1}')
    if [ "$S_MD5" != "$D_MD5" ]; then
      echo "BUILD FAIL: 内置 APK 回填后 md5 不一致 → $DEST/$(basename "$f")"
      APK_LOST=1
    else
      APK_RESTORED=$((APK_RESTORED + 1))
      echo "内置 APK 已保留: $(basename "$f") · $S_MD5 · → $DEST"
    fi
  done
done

if [ "$APK_LOST" -ne 0 ]; then
  echo "BUILD FAIL: 内置 APK 丢失/被改（构建前存在，构建后不一致）——APK 下载会掉回远程链"
  exit 1
fi
rm -rf "$APK_STASH"
echo "内置 APK 保留校验通过（回填 $APK_RESTORED 份）"

# 3b) 交付副本一致性自校验：不一致立即中止（防止"改了没生效"复发）
REF_MD5=$(md5sum "$SRC/css/mcm.min.css" | cut -d' ' -f1)
for DEST in $TARGETS; do
  D_MD5=$(md5sum "$DEST/css/mcm.min.css" 2>/dev/null | cut -d' ' -f1)
  if [ "$D_MD5" != "$REF_MD5" ]; then
    echo "BUILD FAIL: 交付副本不一致 → $DEST"
    exit 1
  fi
  if grep -q 'calc([0-9]*px+env' "$DEST/css/mcm.min.css" 2>/dev/null; then
    echo "BUILD FAIL: 交付副本 calc 被压坏 → $DEST"
    exit 1
  fi
  if [ ! -s "$DEST/js/mcm.min.js" ]; then
    echo "BUILD FAIL: 交付副本缺 mcm.min.js → $DEST"
    exit 1
  fi
done
echo "交付副本一致性校验通过（3 处）"
# app-upload.zip 已废弃：整站即 H5，无需手工上传 app 目录

# 4) 同步版本清单到插件内（保证本地副本与插件版本一致）
cp "$SRC/update.json" /root/app/mobile-community-panel/assets/app/update.json 2>/dev/null || true

# 5) 自动重建插件 zip（避免"插件包内前端是旧的"这类事故）
PLUGIN_ZIP="/root/app/mobile-community-panel-v${BUILD_VER}.zip"
rm -f "$PLUGIN_ZIP"
cd /root/app && zip -qr "$PLUGIN_ZIP" mobile-community-panel
echo "插件包已重建: $PLUGIN_ZIP"

echo "BUILD OK: $(ls -la $SRC/js/mcm.min.js $SRC/css/mcm.min.css | awk '{print $5}' | tr '\n' ' ')"
