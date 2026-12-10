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

# 3) 同步到全部交付副本（工作副本、插件、上传包、仓库插件、仓库 app-spa、APK 内置）
TARGETS="
/root/app/mobile-community-panel/assets/app
/root/app/app-upload/app
/root/app/leaf-community-repo/plugin/assets/app
/root/app/leaf-community-repo/app-spa
/root/app/mobile-community-app/assets/www
"
for DEST in $TARGETS; do
  rm -rf "$DEST"
  mkdir -p "$DEST"
  cp -r "$SRC/." "$DEST/"
  # 仓库 app-spa 不跟踪 min 产物（.gitignore），但线上必须靠它兜底 → 强制补齐
  cp -f "$SRC/js/mcm.min.js" "$DEST/js/" 2>/dev/null || true
  cp -f "$SRC/css/mcm.min.css" "$DEST/css/" 2>/dev/null || true
  cp -f "$SRC/css/mcm-tokens.min.css" "$DEST/css/" 2>/dev/null || true
done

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
echo "交付副本一致性校验通过（5 处）"
rm -f /root/app/app-upload/app-upload.zip
cd /root/app/app-upload && zip -qr app-upload.zip app

# 4) 同步版本清单到插件内（保证本地副本与插件版本一致）
cp "$SRC/update.json" /root/app/mobile-community-panel/assets/app/update.json 2>/dev/null || true

# 5) 自动重建插件 zip（避免"插件包内前端是旧的"这类事故）
PLUGIN_ZIP="/root/app/mobile-community-panel-v${BUILD_VER}.zip"
rm -f "$PLUGIN_ZIP"
cd /root/app && zip -qr "$PLUGIN_ZIP" mobile-community-panel
echo "插件包已重建: $PLUGIN_ZIP"

echo "BUILD OK: $(ls -la $SRC/js/mcm.min.js $SRC/css/mcm.min.css | awk '{print $5}' | tr '\n' ' ')"
