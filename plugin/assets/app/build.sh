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
css = css.replace(/\s*([{}:;,>+~])\s*/g, '\$1');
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
css = css.replace(/\s*([{}:;,>+~])\s*/g, '\$1');
css = css.replace(/;}/g, '}');
css = css.replace(/\n+/g, '');
css = css.replace(/ {2,}/g, ' ');
fs.writeFileSync('css/mcm-tokens.min.css', css);
"

# 2c) 注入构建号（前端可见，便于确认线上跑的是哪一版）
BUILD_VER=$(grep -oE "MCP_VER', '[0-9.]+'" /root/app/mobile-community-panel/mobile-community-panel.php | grep -oE "[0-9.]+" | head -1)
BUILD_VER=${BUILD_VER:-dev}
node -e "
const fs=require('fs');
const p='index.html';
let h=fs.readFileSync(p,'utf8');
h=h.replace(/<script src=\"js\/mcm-icons.js\"><\/script>/, '<script>window.MCM_BUILD=\"$BUILD_VER\";</script><script src=\"js/mcm-icons.js\"><\/script>');
fs.writeFileSync(p,h);
console.log('build stamp:', '$BUILD_VER');
"

# 3) 同步到插件 assets/app 与 app-upload
for DEST in /root/app/mobile-community-panel/assets/app /root/app/app-upload/app; do
  rm -rf "$DEST"
  mkdir -p "$DEST"
  cp -r "$SRC/." "$DEST/"
done
rm -f /root/app/app-upload/app-upload.zip
cd /root/app/app-upload && zip -qr app-upload.zip app

echo "BUILD OK: $(ls -la $SRC/js/mcm.min.js $SRC/css/mcm.min.css | awk '{print $5}' | tr '\n' ' ')"
