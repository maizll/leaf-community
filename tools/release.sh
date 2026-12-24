#!/usr/bin/env bash
# ============================================================================
# tools/release.sh —— 落叶社区插件一键发版
#
# 把「手搓发版」踩过的坑固化成 5 个阶段，任一步失败即中止并说明原因：
#   阶段 1  前置校验（只读）：MCP_VER 四联一致 / APK 内置包 md5 / 垃圾 css /
#                            仓库镜像与面板逐文件 md5 / 未提交改动（仅告警）
#   阶段 2  打包 + 包内自检（php -l、内置 APK、包内 update.json、js 无 css、体积）
#   阶段 3  全量门禁（verify_artifacts / regress / selftest / 支付矩阵 /
#                     lite-guard / test-offline-apk），全过才继续
#   阶段 4  发版（默认不执行；必须显式 --publish：精确路径 add/commit → tag →
#            push gitee HEAD:main + 推 tag 到 gitee/origin → gh release 4 资产）
#   阶段 5  摘要 + 下一步人工动作
#
# 用法：
#   bash tools/release.sh              # 只跑阶段 1–3（dry-run，安全）
#   bash tools/release.sh --publish    # 门禁全过后推送 + 建 release（会改线上分发包）
#
# 设计约束：
#   * set -u；不用 set -e，每个失败点显式判错，绝不 `|| true` 吞错。
#   * 幂等：同版本重跑会先删旧包再重打，cp 用 -f，git 无改动时跳过 commit。
#   * 不写入任何密钥/token；仓库 slug 从 git remote 解析。
#   * 只用 api.github.com 做发布校验（github.com 在本服务器不可达）。
# ============================================================================
set -u

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)

PANEL_DIR="$ROOT/mobile-community-panel"
PLUGIN_MAIN="$PANEL_DIR/mobile-community-panel.php"
PANEL_APP="$PANEL_DIR/assets/app"
INDEX_HTML="$PANEL_APP/index.html"
PANEL_APK="$PANEL_APP/maizll-leaf-community.apk"
REPO_DIR="$ROOT/leaf-community-repo"
MIRROR_DIR="$REPO_DIR/plugin"

# 内置 APK 是「在线更新脱离 GitHub」的关键资产：必须在包内且内容完全一致
EXPECT_APK_MD5="d9723ca039c12811dc2381dbaa5e7cb5"
EXPECT_APK_SIZE=3706945

# 体积合理区间的经验值（仅告警，不中止）
SIZE_MIN_KB=900
SIZE_MAX_KB=1200

# zip 归档时间戳（固定值 → 同一份源码打出的 zip md5 可复现）
# 取 2000-01-01 是 zip 格式的通用下界（DOS 时间从 1980 起，2000 足够安全且无歧义）。
ZIP_MTIME="2000-01-01 00:00:00 UTC"

# 垃圾文件规则：这些文件不进仓库、不进发版清单，阶段 1 的正向自检也会跳过它们。
# 规则必须与「RELEASE_FILES 不含它们」保持一致，否则自检会永远报缺失而中止发版。
JUNK_FILE_RE='(\.DS_Store$)|(\.orig$)|(\.rej$)|(\.bak$)|(~$)|(\.swp$)|(\.swo$)|(^|/)\.gitkeep$|(^|/)Thumbs\.db$|(^|/)__MACOSX/|(^|/)\.#'

# 五个 update.json：插件源码 / 仓库镜像 / 仓库根 / App 内置 www / 前端源目录
UPDATES=(
  "$ROOT/mobile-community-panel/assets/app/update.json"
  "$ROOT/leaf-community-repo/plugin/assets/app/update.json"
  "$ROOT/leaf-community-repo/update.json"
  "$ROOT/mobile-community-app/assets/www/update.json"
  "$ROOT/mobile-community/update.json"
)

# 发布提交的精确文件清单（相对 $REPO_DIR；与 docs/release/v3.92.27-publish-checklist.md 第 1 节 A 类一致）。
# 禁止 git add -A：仓库里有历史遗留空文件 `"`、未跟踪的 README/ROADMAP/THIRD-PARTY-NOTICES、
# tools/ 与历代版本 zip/APK，add -A 会把它们一并带入发布提交。
# 后续发版若新增插件文件，必须把路径补进这里；其余改动不会进入发布提交。
RELEASE_FILES=(
# 覆盖 mobile-community-panel/ 下全部 56 个文件（不含垃圾文件，见 JUNK_FILE_RE）。
# 少一条 = 该文件的改动不会进入发布提交（镜像目录只是工作副本，不会自动带过去）——
# v3.92.27 之前只有 23 条 plugin/ 条目，mcm.css / mcm.min.css 就是这么差点漏掉的。
# 新增插件文件必须同时做两件事：① 同步到仓库镜像 plugin/；② 补进本清单（阶段 1 ⑤ 正向自检会拦截）。
  maizll-leaf-community.apk
  mobile-community-panel.zip
  update.json
  plugin/BUYER-GUIDE.md
  plugin/README.md
  plugin/mobile-community-panel.php
  plugin/includes/ajax/trait-ajax-asset.php
  plugin/includes/ajax/trait-ajax-auth.php
  plugin/includes/ajax/trait-ajax-content.php
  plugin/includes/ajax/trait-ajax-forum.php
  plugin/includes/ajax/trait-ajax-message.php
  plugin/includes/ajax/trait-ajax-shop.php
  plugin/includes/ajax/trait-ajax-system.php
  plugin/includes/ajax/trait-ajax-user.php
  plugin/includes/class-mcp-admin.php
  plugin/includes/class-mcp-ajax.php
  plugin/includes/class-mcp-content.php
  plugin/includes/class-mcp-frontend.php
  plugin/includes/class-mcp-icons.php
  plugin/includes/class-mcp-options.php
  plugin/includes/class-mcp-security.php
  plugin/includes/class-mcp-update.php
  plugin/includes/class-mcp-wp-update.php
  plugin/includes/class-zibpay-lite.php
  plugin/includes/functions.php
  plugin/includes/rest/class-mcp-rest-bridge.php
  plugin/includes/rest/class-mcp-rest.php
  plugin/assets/admin/preview/card-style.png
  plugin/assets/admin/preview/forum-card.png
  plugin/assets/admin/preview/forum-feed.png
  plugin/assets/admin/preview/forum-moment.png
  plugin/assets/admin/preview/home-columns-1.png
  plugin/assets/admin/preview/home-columns-2.png
  plugin/assets/admin/preview/home-moment.png
  plugin/assets/admin/preview/home-waterfall.png
  plugin/assets/admin/preview/mod-attachment.png
  plugin/assets/admin/preview/mod-blacklist.png
  plugin/assets/admin/preview/mod-drafts.png
  plugin/assets/admin/preview/mod-poster.png
  plugin/assets/admin/preview/mod-report.png
  plugin/assets/admin/preview/mod-score.png
  plugin/assets/admin/preview/mod-toc.png
  plugin/assets/admin/preview/shop-columns-1.png
  plugin/assets/admin/preview/shop-columns-2.png
  plugin/assets/app/build.sh
  plugin/assets/app/css/mcm-tokens.css
  plugin/assets/app/css/mcm-tokens.min.css
  plugin/assets/app/css/mcm.css
  plugin/assets/app/css/mcm.min.css
  plugin/assets/app/index.html
  plugin/assets/app/index.template.html
  plugin/assets/app/js/mcm-icons.js
  plugin/assets/app/js/mcm.js
  plugin/assets/app/js/mcm.min.js
  plugin/assets/app/maizll-leaf-community.apk
  plugin/assets/app/ord.js
  plugin/assets/app/update.json
  plugin/assets/css/mcp-panel.css
  plugin/assets/js/mcp-panel.js
)

# 需要按顺序全过的门禁（命令以函数形式给出，便于带工作目录）
PUBLISH=0
MCP_VER=""
ZIP=""
ZIP_SIZE=0
ZIP_MD5=""

WORK=""
PASS_CNT=0
FAIL_LIST=()
WARN_LIST=()
GATE_TOTAL=0
GATE_PASS=0
GATE_SKIP=0
GATE_FAILED=""
RELEASE_URL=""

# ---------------------------------------------------------------- 输出小工具
say()  { printf '%s\n' "$*"; }
step() { printf '\n\033[1m══════ %s ══════\033[0m\n' "$*"; }
ok()   { printf '  \033[32m✅ %s\033[0m\n' "$*"; PASS_CNT=$((PASS_CNT + 1)); }
bad()  { printf '  \033[31m❌ %s\033[0m\n' "$*"; FAIL_LIST+=("$*"); }
warn() { printf '  \033[33m⚠️  %s\033[0m\n' "$*"; WARN_LIST+=("$*"); }
info() { printf '     %s\n' "$*"; }

die() {
  printf '\n\033[31m✗ 中止：%s\033[0m\n' "$*" >&2
  exit 1
}

cleanup() { [ -n "$WORK" ] && [ -d "$WORK" ] && rm -rf "$WORK"; }
trap cleanup EXIT

need_cmd() {
  command -v "$1" >/dev/null 2>&1 || die "缺少命令：$1（发版脚本依赖它）"
}

# ---------------------------------------------------------------- 进程互斥锁
# 2026-12-24 出现过两个 release.sh 并发跑同一版本（PID 53536 / 57246），互相覆盖
# 产物与 tag。这里用 flock 做进程级互斥：非阻塞抢锁，锁被占用立即中止，绝不并行发版。
# 锁随 fd 关闭自动释放（正常退出 / 异常退出 / Ctrl-C 都会释放），不写额外 pid 文件。
LOCK_FILE="$ROOT/.release.lock"

acquire_lock() {
  # 追加模式打开：抢锁失败的一方不会把持锁者写入的 pid 截断
  : >>"$LOCK_FILE" || die "无法写入锁文件：$LOCK_FILE"
  exec 9>>"$LOCK_FILE" || die "无法打开锁文件：$LOCK_FILE"
  if ! flock -n 9; then
    local holder
    holder=$(tail -n 1 "$LOCK_FILE" 2>/dev/null | tr -dc '0-9')
    die "已有另一个 release.sh 在运行（pid=${holder:-unknown}），请等待或先结束它（锁文件：$LOCK_FILE）"
  fi
  printf '%s\n' "$$" >&9
  info "互斥锁已获取：$LOCK_FILE（pid=$$）"
}

human_kb() { awk -v b="$1" 'BEGIN{printf "%.1f", b/1024}'; }

# json_get <file> <dot.path>：读 JSON 里的字段，失败打印 ERR:xxx / MISS
json_get() {
  python3 - "$1" "$2" <<'PY'
import json, sys
fn, path = sys.argv[1], sys.argv[2]
try:
    data = json.load(open(fn, encoding='utf-8'))
except Exception as exc:
    print('ERR:' + exc.__class__.__name__)
    sys.exit(0)
cur = data
for key in path.split('.'):
    if not isinstance(cur, dict) or key not in cur:
        print('MISS')
        sys.exit(0)
    cur = cur[key]
print(cur)
PY
}

usage() {
  cat <<'EOF'
用法: bash tools/release.sh [--publish]

  不带参数        只跑阶段 1–3（校验 + 打包 + 门禁），dry-run，不推送
  --publish       门禁全过后执行阶段 4：精确路径 commit + tag + push gitee/gh release
  -h, --help      显示本帮助
EOF
}

while [ $# -gt 0 ]; do
  case "$1" in
    --publish) PUBLISH=1 ;;
    -h|--help) usage; exit 0 ;;
    *) die "未知参数：$1（只支持 --publish / --help）" ;;
  esac
  shift
done

need_cmd zip
need_cmd unzip
need_cmd md5sum
need_cmd php
need_cmd python3
need_cmd grep
need_cmd find
need_cmd curl
need_cmd flock

bash_ver_major=${BASH_VERSINFO[0]:-0}
bash_ver_minor=${BASH_VERSINFO[1]:-0}
if [ "$bash_ver_major" -lt 4 ] || { [ "$bash_ver_major" -eq 4 ] && [ "$bash_ver_minor" -lt 4 ]; }; then
  die "需要 bash >= 4.4（当前 $BASH_VERSION）；set -u 下的空数组展开依赖它"
fi

# 抢锁必须早于任何实际动作（打包 / 门禁 / 发版），保证同一机器只有一个发版在跑
acquire_lock

WORK=$(mktemp -d /tmp/mcp-release-XXXXXX) || die "无法创建临时目录"
say "工作目录：$ROOT"
say "临时目录：$WORK"

# ============================================================================
# 阶段 1 · 前置校验（只读，不改任何东西）
# ============================================================================
# 读版本号
read_mcp_ver() {
  [ -f "$PLUGIN_MAIN" ] || die "找不到插件入口：$PLUGIN_MAIN"
  MCP_VER=$(grep -oE "MCP_VER',[[:space:]]*'[0-9][0-9.]*'" "$PLUGIN_MAIN" \
            | head -1 | grep -oE "[0-9][0-9.]*")
  [ -n "$MCP_VER" ] || die "无法从 $PLUGIN_MAIN 解析 MCP_VER（期望 define('MCP_VER', 'x.y.z')）"
  ok "MCP_VER = $MCP_VER（来源：mobile-community-panel/mobile-community-panel.php）"
}

# ① 五个 update.json 的 plugin.version 必须等于 MCP_VER
check_update_json() {
  local f ver
  for f in "${UPDATES[@]}"; do
    if [ ! -f "$f" ]; then
      bad "缺少 update.json：${f#$ROOT/}"
      continue
    fi
    ver=$(json_get "$f" plugin.version)
    case "$ver" in
      MISS) bad "${f#$ROOT/} 缺少 plugin.version 字段" ;;
      ERR:*) bad "${f#$ROOT/} 不是合法 JSON（$ver）" ;;
      "$MCP_VER") ok "${f#$ROOT/} plugin.version = $MCP_VER" ;;
      *) bad "${f#$ROOT/} plugin.version = $ver ≠ MCP_VER=$MCP_VER" ;;
    esac
  done
}

# ② index.html 的 window.MCM_BUILD 与全部 ?v= 必须等于 MCP_VER
check_index_html() {
  if [ ! -f "$INDEX_HTML" ]; then
    bad "缺少前端入口：${INDEX_HTML#$ROOT/}"
    return
  fi
  local build mark_v n_total n_bad v vals
  build=$(grep -oE 'window\.MCM_BUILD[[:space:]]*=[[:space:]]*"[^"]*"' "$INDEX_HTML" | head -1)
  if [ -z "$build" ]; then
    bad "index.html 里找不到 window.MCM_BUILD（版本标记丢失，前端缓存会永远吃旧内容）"
    return
  fi
  mark_v=$(printf '%s' "$build" | grep -oE '"[^"]*"' | tr -d '"')
  [ "$mark_v" = "$MCP_VER" ] \
    && ok "index.html window.MCM_BUILD = $MCP_VER" \
    || bad "index.html window.MCM_BUILD = $mark_v ≠ MCP_VER=$MCP_VER"

  vals=$(grep -oE '\?v=[0-9A-Za-z._-]+' "$INDEX_HTML" | sed 's/?v=//' | sort -u)
  if [ -z "$vals" ]; then
    warn "index.html 里没有任何 ?v= 缓存参数（若是有意去掉请忽略）"
  else
    n_total=$(grep -oE '\?v=[0-9A-Za-z._-]+' "$INDEX_HTML" | wc -l | tr -d ' ')
    n_bad=0
    while IFS= read -r v; do
      [ -z "$v" ] && continue
      if [ "$v" != "$MCP_VER" ]; then
        bad "index.html 存在 ?v=$v（≠ MCP_VER=$MCP_VER）"
        n_bad=$((n_bad + 1))
      fi
    done <<< "$vals"
    [ "$n_bad" -eq 0 ] && ok "index.html 全部 ?v= 均为 $MCP_VER（共 $n_total 处）"
  fi
}

# ③ 内置 APK 存在且 md5/大小匹配
check_builtin_apk() {
  if [ ! -s "$PANEL_APK" ]; then
    bad "内置 APK 缺失：${PANEL_APK#$ROOT/}（在线更新会掉回 GitHub 远程链）"
    return
  fi
  local md5 size
  md5=$(md5sum "$PANEL_APK" | awk '{print $1}')
  size=$(stat -c '%s' "$PANEL_APK")
  [ "$md5" = "$EXPECT_APK_MD5" ] \
    && ok "内置 APK md5 = $EXPECT_APK_MD5" \
    || bad "内置 APK md5 = $md5 ≠ 期望 $EXPECT_APK_MD5"
  [ "$size" = "$EXPECT_APK_SIZE" ] \
    && ok "内置 APK 大小 = $EXPECT_APK_SIZE B" \
    || warn "内置 APK 大小 = $size B（期望 $EXPECT_APK_SIZE B；md5 已核对才可忽略）"
}

# ④ assets/app/js/*.css 必须为 0 个
check_junk_css() {
  local dir="$PANEL_APP/js" n total size f
  if [ ! -d "$dir" ]; then
    bad "缺少前端脚本目录：${dir#$ROOT/}"
    return
  fi
  n=$(find "$dir" -maxdepth 1 -type f -name '*.css' | wc -l | tr -d ' ')
  if [ "$n" -eq 0 ]; then
    ok "assets/app/js/ 无 css 垃圾文件"
    return
  fi
  bad "assets/app/js/ 混进 $n 个未被引用的 css（应删除，css 只属于 assets/app/css/）"
  total=0
  while IFS= read -r f; do
    size=$(stat -c '%s' "$f")
    total=$((total + size))
    info "$(basename "$f")  $(human_kb "$size") KB"
  done < <(find "$dir" -maxdepth 1 -type f -name '*.css' | sort)
  info "合计 $(human_kb "$total") KB 会被打进包，白占体积"
}

# ⑤b 产物 zip 与仓库 plugin/ 逐条目逐字节比对（堵「资源被偷改 / 文件没进包」）
# 背景：handler 方法体指纹只覆盖 8 个 admin-ajax trait 文件（registry 共 127 个 action），
#   assets/ 下的 css/js 与前端渲染类方法都不在指纹保护范围内 —— 前端把
#   mcm-tokens.css 的颜色口径改坏、或某个资源没打进包，指纹一个都发现不了。
# 这里直接比字节：
#   正向  zip 里有、仓库 plugin/ 下没有 → 凭空多出的资源
#   反向  仓库 plugin/ 下有、zip 里没有 → 没进包（用户装上却少功能）
#   逐条  两边都有但内容不同         → 资源被偷改
# 映射：zip 顶层目录是 mobile-community-panel/，仓库侧对应 plugin/。
check_zip_bytes_vs_mirror() {
  local zip="$1"
  if [ ! -d "$MIRROR_DIR" ]; then
    bad "仓库镜像目录不存在：${MIRROR_DIR#$ROOT/}（无法做产物逐字节比对）"
    return
  fi
  local zl="$WORK/ziplist.txt" ml="$WORK/mirror_list.txt"
  unzip -Z1 "$zip" | grep -v '/$' | LC_ALL=C sort > "$zl" || { bad "无法枚举 zip 条目"; return; }
  ( cd "$MIRROR_DIR" && find . -type f -print | sed 's|^\./||' | grep -vE "$JUNK_FILE_RE" | LC_ALL=C sort ) > "$ml"

  local e rel za ma diffs=0 extra=0 missing=0
  # 正向 + 逐条
  while IFS= read -r e; do
    [ -z "$e" ] && continue
    rel="${e#mobile-community-panel/}"
    if [ ! -f "$MIRROR_DIR/$rel" ]; then
      bad "zip 内条目在仓库 plugin/ 下不存在（凭空多出的资源）：$e"
      extra=$((extra + 1))
      continue
    fi
    za=$(unzip -p "$zip" "$e" | md5sum | awk '{print $1}')
    ma=$(md5sum "$MIRROR_DIR/$rel" | awk '{print $1}')
    if [ "$za" != "$ma" ]; then
      bad "zip 内条目与仓库 plugin/ 内容不一致（资源被偷改）：$rel（zip ${za:0:8}… ≠ 仓库 ${ma:0:8}…）"
      diffs=$((diffs + 1))
    fi
  done < "$zl"

  # 反向：仓库有、zip 没有
  while IFS= read -r rel; do
    [ -z "$rel" ] && continue
    if ! grep -qxF "mobile-community-panel/$rel" "$zl"; then
      bad "仓库 plugin/ 有、zip 里没有（文件没进包）：plugin/$rel"
      missing=$((missing + 1))
    fi
  done < "$ml"

  if [ "$extra" -eq 0 ] && [ "$missing" -eq 0 ] && [ "$diffs" -eq 0 ]; then
    ok "产物 zip 与仓库 plugin/ 逐字节一致（$(wc -l < "$zl" | tr -d ' ') 个条目，无多余/缺失/内容差异）"
  else
    info "差异汇总：多余 $extra 项、缺失 $missing 项、内容不同 $diffs 项（发版已中止）"
  fi
}

# ⑤ 仓库镜像 leaf-community-repo/plugin/ 与 mobile-community-panel/ 逐文件 md5 一致
check_mirror() {
  local fa="$WORK/mirror_panel.txt" fb="$WORK/mirror_repo.txt"
  if [ ! -d "$MIRROR_DIR" ]; then
    bad "仓库镜像目录不存在：${MIRROR_DIR#$ROOT/}（从镜像打包会丢修复）"
    return
  fi
  ( cd "$PANEL_DIR" && find . -type f -print | sed 's|^\./||' | sort ) > "$fa" || bad "枚举面板文件失败"
  ( cd "$MIRROR_DIR" && find . -type f -print | sed 's|^\./||' | sort ) > "$fb" || bad "枚举镜像文件失败"

  local f ma mb diffs=0
  while IFS= read -r f; do
    [ -z "$f" ] && continue
    if ! grep -qxF "$f" "$fb"; then
      bad "镜像缺少文件：plugin/$f"
      diffs=$((diffs + 1))
      continue
    fi
    ma=$(md5sum "$PANEL_DIR/$f" | awk '{print $1}')
    mb=$(md5sum "$MIRROR_DIR/$f" | awk '{print $1}')
    if [ "$ma" != "$mb" ]; then
      bad "镜像内容不一致：plugin/$f（面板 ${ma:0:8}… ≠ 镜像 ${mb:0:8}…）"
      diffs=$((diffs + 1))
    fi
  done < "$fa"

  while IFS= read -r f; do
    [ -z "$f" ] && continue
    if ! grep -qxF "$f" "$fa"; then
      bad "镜像多出文件（面板没有）：plugin/$f"
      diffs=$((diffs + 1))
    fi
  done < "$fb"

  [ "$diffs" -eq 0 ] && ok "仓库镜像与面板逐文件一致（$(wc -l < "$fa" | tr -d ' ') 个文件）"
  return 0
}

# ⑥ 仓库 plugin/ 的实际文件必须全部在 RELEASE_FILES 内（正向自检）
# 反向检查（清单内文件必须存在）在阶段 4 的 release_add_files 里；
# 这里补的是正向：镜像里多出来的文件若没进清单，它的改动永远进不了发布提交。
check_release_files_coverage() {
  local list="$WORK/release_files_plugin.txt"
  local actual="$WORK/mirror_plugin_files.txt"
  local f miss=0 n
  if [ ! -d "$MIRROR_DIR" ]; then
    bad "仓库镜像目录不存在：${MIRROR_DIR#$ROOT/}（无法做发版清单覆盖自检）"
    return
  fi
  printf '%s\n' "${RELEASE_FILES[@]}" | grep '^plugin/' | sort > "$list"
  ( cd "$MIRROR_DIR" && find . -type f -print | sed 's|^\./||' \
      | grep -vE "$JUNK_FILE_RE" | sed 's|^|plugin/|' | sort ) > "$actual"
  n=$(wc -l < "$actual" | tr -d ' ')
  while IFS= read -r f; do
    [ -z "$f" ] && continue
    if ! grep -qxF "$f" "$list"; then
      bad "插件文件未进发版清单：$f（该文件的改动不会进入发布提交，请补进 RELEASE_FILES）"
      miss=$((miss + 1))
    fi
  done < "$actual"
  if [ "$miss" -eq 0 ]; then
    ok "插件文件全覆盖：$n 个 plugin/ 文件全部在 RELEASE_FILES 内"
  else
    info "未进清单的文件（$miss 项）："
    while IFS= read -r f; do
      grep -qxF "$f" "$list" || printf '       %s\n' "$f"
    done < "$actual"
  fi
}

# ⑦ 未提交改动：只告警，不中止
check_git_dirty() {
  local dir="$1" label="$2" out n sus
  if [ ! -d "$dir/.git" ]; then
    warn "$label 不是 git 仓库（跳过未提交改动检查）"
    return
  fi
  if ! out=$(git -C "$dir" status --porcelain 2>"$WORK/git-$label.log"); then
    warn "$label git status 执行失败：$(head -1 "$WORK/git-$label.log")"
    return
  fi
  if [ -z "$out" ]; then
    ok "$label 工作区干净（无未提交改动）"
    return
  fi
  n=$(printf '%s\n' "$out" | wc -l | tr -d ' ')
  warn "$label 有 $n 项未提交改动（不中止，请人工确认是否为预期改动）"
  printf '%s\n' "$out" | sed -n '1,12p' | sed 's/^/       /'
  [ "$n" -gt 12 ] && info "…… 其余 $((n - 12)) 项省略（git -C $label status --porcelain 查看）"

  # 已知「故意入库/故意产物」的二进制：
  #   ① 仓库内 plugin/ 下的内置 APK（.gitignore 有例外规则）
  #   ② 仓库根的版本号 zip（本脚本自己 cp 进去的发版资产，历史提交里就是这么入库的）
  sus=$(printf '%s\n' "$out" \
        | grep -E '\.(apk|zip|tar\.gz|idsig|dex|jar|log|tmp|bak|orig|class|o|so)$|(^|/)\.DS_Store$' \
        | grep -vF 'plugin/assets/app/maizll-leaf-community.apk' \
        | grep -vE '^\?\? mobile-community-panel-v[0-9][0-9.]*\.zip$' || :)
  if [ -n "$sus" ]; then
    warn "$label 出现非预期的二进制/临时文件，提交前务必核对："
    printf '%s\n' "$sus" | sed -n '1,10p' | sed 's/^/       /'
  fi
}

phase1() {
  step "阶段 1/5 · 前置校验（只读，不改任何东西）"
  read_mcp_ver
  say ""
  say "① 五个 update.json 的 plugin.version"
  check_update_json
  say ""
  say "② 插件 index.html 的构建号与缓存参数"
  check_index_html
  say ""
  say "③ 内置 APK"
  check_builtin_apk
  say ""
  say "④ 垃圾文件（assets/app/js/*.css）"
  check_junk_css
  say ""
  say "⑤ 仓库镜像与插件一致性"
  check_mirror
  say ""
  say "⑥ 发版清单覆盖（镜像 plugin/ 文件必须全在 RELEASE_FILES 内）"
  check_release_files_coverage
  say ""
  say "⑦ 未提交改动（仅告警）"
  check_git_dirty "$ROOT" "工作区"
  check_git_dirty "$REPO_DIR" "leaf-community-repo"

  if [ "${#FAIL_LIST[@]}" -gt 0 ]; then
    say ""
    say "────── 阶段 1 不一致清单（${#FAIL_LIST[@]} 项）──────"
    local i=1 f
    for f in "${FAIL_LIST[@]}"; do
      say "  $i) $f"
      i=$((i + 1))
    done
    say ""
    die "阶段 1 有 ${#FAIL_LIST[@]} 项不一致，未进入打包（阈值未改动，问题需在源码侧修好）"
  fi
  ok "阶段 1 全部通过"
}

# ============================================================================
# 阶段 2 · 打包 + 包内自检
# ============================================================================
phase2() {
  step "阶段 2/5 · 打包 + 包内自检"

  # ---- 打包一律落在临时目录（$WORK），dry-run 不写任何仓库/根目录路径 ----
  # 旧行为：ZIP 直接写在 $ROOT，再 cp 进 $REPO_DIR。结果是 dry-run 也会覆盖仓库里
  # 已跟踪的 mobile-community-panel.zip（zip 内嵌 mtime → 重打即 md5 漂移），
  # 每跑一次 dry-run 就留一次脏工作区（git status 出现 " M mobile-community-panel.zip"）。
  # 现在：ZIP 只存在于临时目录，只有 --publish 才落地到 $ROOT / $REPO_DIR；
  #       脚本退出时 trap cleanup 删除 $WORK，临时包随之消失。
  local build="$WORK/build" stage="$WORK/stage"
  mkdir -p "$build" || die "无法创建打包目录：$build"
  ZIP="$build/mobile-community-panel-v$MCP_VER.zip"
  rm -f "$ZIP" || die "无法清理旧临时包：$ZIP"

  # ---- 归档时间戳固定 → 同一份源码打出的 zip md5 可复现 ----
  # 已知行为（修复前）：zip 记录源文件 mtime，源码 checkout/改动后 mtime 变，
  #   重打出的 zip 字节必不同 → md5 漂移，"dry-run 的 md5" 与 "发布的 md5" 对不上。
  # 现在：先把插件目录复制到暂存区并统一 touch 成固定时刻，再 zip -X（不写 uid/gid
  #   与扩展时间戳附加字段），使归档内容只取决于文件内容与名字，与 mtime 无关。
  rm -rf "$stage" && mkdir -p "$stage" || die "无法创建暂存目录：$stage"
  cp -a "$PANEL_DIR" "$stage/" || die "复制插件目录到暂存区失败：$PANEL_DIR"
  find "$stage" -exec touch -h -d "$ZIP_MTIME" {} + \
    || die "统一归档时间戳失败（$ZIP_MTIME）"

  info "打包命令：cd <暂存区> && zip -qX -@ <临时包> <排序后的条目清单>（归档时间戳固定为 $ZIP_MTIME，条目顺序按路径排序，md5 可复现）"
  # 条目顺序固定：先目录（带尾斜杠）、后文件，各自按 LC_ALL=C 排序 —— 与文件系统读取顺序无关，
  # 同一份源码在不同机器上打出的 zip md5 一致（v3.92.28 拍板）。
  ( cd "$stage" \
    && { find mobile-community-panel -type d -print | LC_ALL=C sort | sed 's#$#/#'; \
         find mobile-community-panel -type f -print | LC_ALL=C sort; } \
       | grep -v '\.DS_Store$' > "$build/.ziplist" \
    && zip -qX -@ "$ZIP" < "$build/.ziplist" ) \
    || die "打包失败（zip 返回非 0），请检查磁盘空间与权限"
  [ -s "$ZIP" ] || die "打包后 zip 为空：$ZIP"
  ZIP_SIZE=$(stat -c '%s' "$ZIP")
  ZIP_MD5=$(md5sum "$ZIP" | awk '{print $1}')
  ok "已打包 $(basename "$ZIP")（$(human_kb "$ZIP_SIZE") KB，md5 ${ZIP_MD5:0:12}…，临时目录：$build）"

  # ---- 产物逐字节比对（堵「资源被偷改 / 文件没进包」）----
  # 背景：handler 方法体指纹只覆盖 8 个 admin-ajax trait 文件（registry 共 127 个 action），
  #   assets/ 下的 css/js 完全不在指纹保护范围内 —— 前端把 mcm-tokens.css 的颜色口径改坏、
  #   或者某个资源没被打进包，指纹一个都发现不了。
  # 这里直接比「zip 内每个条目」与「仓库 plugin/ 下对应文件」的字节：
  #   正向：zip 里有、仓库里没有 → 凭空多出来的资源；
  #   反向：仓库里有、zip 里没有 → 没进包（用户装了却少功能）；
  #   逐条：两边都有但内容不同 → 资源被偷改。
  # 注意：zip 顶层目录名是 mobile-community-panel/，仓库侧对应 plugin/，映射时要换前缀。
  check_zip_bytes_vs_mirror "$ZIP"

  # ---- 包内自检：解压到临时目录 ----
  local pkg="$WORK/pkg" pdir php_n=0 lint_fail=0 f out
  mkdir -p "$pkg" || die "无法创建解压目录"
  unzip -qq "$ZIP" -d "$pkg" || die "解压自检失败（zip 可能损坏）：$ZIP"
  pdir="$pkg/mobile-community-panel"
  [ -d "$pdir" ] || die "包内缺少顶层目录 mobile-community-panel/（历史包结构是单目录）"

  # 1) php -l 全量
  while IFS= read -r f; do
    php_n=$((php_n + 1))
    if ! out=$(php -l "$f" 2>&1); then
      bad "包内 PHP 语法错误：${f#$pdir/}"
      printf '%s\n' "$out" | sed -n '1,3p' | sed 's/^/       /'
      lint_fail=$((lint_fail + 1))
    fi
  done < <(find "$pdir" -name '*.php' -type f | sort)
  [ "$lint_fail" -eq 0 ] \
    && ok "包内 PHP 语法全部通过（$php_n 个文件）" \
    || bad "包内 PHP 语法错误 $lint_fail 个"

  # 1b) 新结构文件齐全：8 个域 trait + 2 个 REST 文件，且 PHP 总数 >= 22
  local missing_new="" nf
  for nf in \
    includes/ajax/trait-ajax-system.php includes/ajax/trait-ajax-message.php \
    includes/ajax/trait-ajax-forum.php includes/ajax/trait-ajax-asset.php \
    includes/ajax/trait-ajax-auth.php includes/ajax/trait-ajax-user.php \
    includes/ajax/trait-ajax-content.php includes/ajax/trait-ajax-shop.php \
    includes/rest/class-mcp-rest.php includes/rest/class-mcp-rest-bridge.php; do
    [ -f "$pdir/$nf" ] || missing_new="$missing_new $nf"
  done
  if [ -z "$missing_new" ]; then
    ok "包内含 8 个域 trait 与 2 个 REST 文件"
  else
    bad "包内缺新结构文件：$missing_new"
  fi
  [ "$php_n" -ge 22 ] \
    && ok "包内 PHP 文件数 = $php_n（≥ 22）" \
    || bad "包内 PHP 文件数 = $php_n（应 ≥ 22，可能漏打包 trait/rest）"

  # 2) 内置 APK 必须在包内且 md5 正确
  local apk_in="$pdir/assets/app/maizll-leaf-community.apk" apk_md5
  if [ ! -s "$apk_in" ]; then
    bad "包内缺内置 APK：assets/app/maizll-leaf-community.apk（APK 下载会退回远程链）"
  else
    apk_md5=$(md5sum "$apk_in" | awk '{print $1}')
    [ "$apk_md5" = "$EXPECT_APK_MD5" ] \
      && ok "包内内置 APK md5 正确（$(stat -c '%s' "$apk_in") B）" \
      || bad "包内内置 APK md5 = $apk_md5 ≠ 期望 $EXPECT_APK_MD5"
  fi

  # 3) 包内 update.json 版本
  local ver_in
  ver_in=$(json_get "$pdir/assets/app/update.json" plugin.version)
  case "$ver_in" in
    MISS|ERR:*) bad "包内 assets/app/update.json 不可用：$ver_in" ;;
    "$MCP_VER") ok "包内 assets/app/update.json plugin.version = $MCP_VER" ;;
    *) bad "包内 assets/app/update.json plugin.version = $ver_in ≠ MCP_VER=$MCP_VER（错位包）" ;;
  esac

  # 4) 包内不得有 js/*.css
  local listing junk
  if ! listing=$(unzip -Z1 "$ZIP"); then
    bad "无法列出包内文件（unzip -Z1 失败）"
  else
    junk=$(printf '%s\n' "$listing" | grep -E '^mobile-community-panel/assets/app/js/.*\.css$')
    if [ -z "$junk" ]; then
      ok "包内 assets/app/js/ 无 css"
    else
      bad "包内仍有 js/*.css 垃圾：$(printf '%s' "$junk" | tr '\n' ' ')"
    fi
  fi

  # 5) 体积区间（只告警）
  local kb=$((ZIP_SIZE / 1024))
  if [ "$kb" -lt "$SIZE_MIN_KB" ] || [ "$kb" -gt "$SIZE_MAX_KB" ]; then
    warn "包体积 $kb KB 超出经验区间 ${SIZE_MIN_KB}–${SIZE_MAX_KB} KB（仅告警，请确认是否漏文件/多文件）"
  else
    ok "包体积 $kb KB 在经验区间 ${SIZE_MIN_KB}–${SIZE_MAX_KB} KB 内"
  fi

  if [ "${#FAIL_LIST[@]}" -gt 0 ]; then
    say ""
    die "阶段 2 包内自检有 ${#FAIL_LIST[@]} 项不通过，未进入门禁"
  fi

  # ---- 发版资产落地（只在 --publish 时写；dry-run 一律不碰仓库/根目录）----
  if [ "$PUBLISH" -eq 1 ]; then
    # 根目录留一份「主包」：verify_artifacts.sh 默认按版本号找 $APP/mobile-community-panel-v<VER>.zip
    cp -f "$ZIP" "$ROOT/mobile-community-panel-v$MCP_VER.zip" \
      || die "复制失败：$ROOT/mobile-community-panel-v$MCP_VER.zip"
    cp -f "$ZIP" "$REPO_DIR/mobile-community-panel.zip" \
      || die "复制失败：leaf-community-repo/mobile-community-panel.zip"
    cp -f "$ZIP" "$REPO_DIR/mobile-community-panel-v$MCP_VER.zip" \
      || die "复制失败：leaf-community-repo/mobile-community-panel-v$MCP_VER.zip"
    ok "已落地发版资产：mobile-community-panel.zip、mobile-community-panel-v$MCP_VER.zip（md5 与主包一致）"
    say "     注：按仓库约定 zip 不进 git（.gitignore），靠 gh release 上传。"
  else
    ok "dry-run：打包结果只在临时目录，未写入仓库或根目录（工作区保持干净）"
    say "     临时包：$ZIP（脚本退出时自动删除）；发布时同一份源码会得到同样的 md5"
  fi
}

# ============================================================================
# 阶段 3 · 全量门禁
# ============================================================================
rig_preflight() {
  local code_php code_cdp
  code_php=$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 http://127.0.0.1:8099/ 2>/dev/null || true)
  code_cdp=$(curl -s -o /dev/null -w '%{http_code}' --max-time 3 http://127.0.0.1:9222/json/version 2>/dev/null || true)
  if [ "$code_cdp" = "200" ] && [ -n "$code_php" ] && [ "$code_php" != "000" ]; then
    ok "测试台在线（php :8099 = $code_php，CDP :9222 = 200）"
    return 0
  fi
  bad "测试台未就绪（php :8099 = ${code_php:-无}，CDP :9222 = ${code_cdp:-无}），regress 无法执行"
  info "启动测试台（另开终端）："
  info "  cd $ROOT/test-rig && php -S 127.0.0.1:8099 router.php &"
  info "  chromium --headless=new --no-sandbox --disable-gpu --remote-debugging-port=9222 \\"
  info "           --user-data-dir=/tmp/cdptest about:blank &"
  info "重置：bash $ROOT/test-rig/reset_rig.sh"
  return 1
}

run_regress() { ( cd "$ROOT/test-rig" && node ./regress.js ); }
run_verify()  { ( cd "$ROOT" && PLUGIN_ZIP="$ZIP" bash verify_artifacts.sh ); }
run_php()     { ( cd "$ROOT" && php "$@" ); }

gate() { # gate <标签> <命令...>
  local label="$1"; shift
  GATE_TOTAL=$((GATE_TOTAL + 1))
  local log="$WORK/gate-$(printf '%02d' "$GATE_TOTAL").log"
  local rc=0
  say ""
  say "  ── 门禁 $GATE_TOTAL：$label"
  "$@" >"$log" 2>&1 || rc=$?
  if [ "$rc" -eq 0 ]; then
    GATE_PASS=$((GATE_PASS + 1))
    ok "通过：$label"
    tail -n 2 "$log" | sed 's/^/       /'
    return 0
  fi
  GATE_FAILED="$label"
  bad "失败：$label（exit $rc）"
  say "       —— 最后 20 行输出 ——"
  tail -n 20 "$log" | sed 's/^/       /'
  return 1
}

phase3() {
  step "阶段 3/5 · 全量门禁"
  say "  说明：verify_artifacts.sh 通过环境变量 PLUGIN_ZIP 验阶段 2 刚打出来的那个临时包，"
  say "        所以顺序固定为：先打包，再跑门禁；dry-run 也不会因此写入仓库路径。"

  gate "verify_artifacts.sh（成品验收）" run_verify || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  rig_preflight || die "门禁失败：test-rig 未就绪 —— 未进入阶段 4"
  if ! gate "test-rig/regress.js（前端回归）" run_regress; then
    info "提示：test-rig 是共享资源（php :8099 + CDP :9222），同一时刻只该有一个 regress 在跑。"
    info "      若另有进程在改前端或跑回归，失败可能是并行干扰；确认测试台空闲后单独复跑："
    info "      cd $ROOT/test-rig && node ./regress.js"
    die "门禁失败：test-rig/regress.js —— 未进入阶段 4"
  fi
  gate "tools/selftest.php（接口自测）" run_php tools/selftest.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-payment-methods.php（支付矩阵）" run_php tools/test-payment-methods.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-ban-contract.php（封禁申诉契约）" run_php tools/test-ban-contract.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-message-tabs.php（消息分类配置迁移）" run_php tools/test-message-tabs.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-brand-color-source.php（品牌色来源口径）" run_php tools/test-brand-color-source.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-ajax-hooks.php（AJAX 登录态钩子审计）" run_php tools/test-ajax-hooks.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-bindings.php（邮箱/手机号绑定契约）" run_php tools/test-bindings.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-account-capabilities.php（账号能力对象/登录开关）" run_php tools/test-account-capabilities.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-password-actions.php（找回/修改密码）" run_php tools/test-password-actions.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-register-actions.php（原生注册）" run_php tools/test-register-actions.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-oauth-bind.php（第三方绑定/解绑）" run_php tools/test-oauth-bind.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-login-captcha.php（登录人机验证）" run_php tools/test-login-captcha.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-shop-favorites.php（商品收藏）" run_php tools/test-shop-favorites.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-shop-coupon.php（优惠码校验）" run_php tools/test-shop-coupon.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-vip.php（VIP 会员中心）" run_php tools/test-vip.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/test-earnings.php（创作分成/推广中心）" run_php tools/test-earnings.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  gate "tools/check-lite-guard.php（兼容层守卫）" run_php tools/check-lite-guard.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"

  if [ -f "$ROOT/tools/test-offline-apk.php" ]; then
    gate "tools/test-offline-apk.php（离线 APK）" run_php tools/test-offline-apk.php || die "门禁失败：$GATE_FAILED —— 未进入阶段 4"
  else
    GATE_SKIP=$((GATE_SKIP + 1))
    warn "跳过 tools/test-offline-apk.php（文件不存在）"
  fi

  say ""
  ok "门禁结果：通过 $GATE_PASS / $GATE_TOTAL（跳过 $GATE_SKIP）"
}

# ============================================================================
# 阶段 4 · 发版（仅 --publish）
# ============================================================================
repo_slug() {
  local url slug=""
  url=$(git -C "$REPO_DIR" remote get-url origin 2>/dev/null) || return 1
  slug=$(printf '%s' "$url" \
        | sed -E 's#^git@github\.com:##; s#^https?://github\.com/##; s#\.git$##')
  [ -n "$slug" ] || return 1
  printf '%s\n' "$slug"
}

write_notes() {
  local notes="$1" slug="$2"
  {
    say "## 落叶社区 App 插件 v$MCP_VER"
    say ""
    say "### 资产"
    say ""
    say "| 文件 | 大小 | md5 |"
    say "| --- | --- | --- |"
    say "| mobile-community-panel.zip | $(human_kb "$ZIP_SIZE") KB | \`$ZIP_MD5\` |"
    say "| mobile-community-panel-v$MCP_VER.zip | $(human_kb "$ZIP_SIZE") KB | \`$ZIP_MD5\` |"
    say "| 内置 APK maizll-leaf-community.apk | 3706945 B | \`$EXPECT_APK_MD5\` |"
    say ""
    say "### 安装/更新"
    say ""
    say "- 站点后台「上传插件 zip」安装 \`mobile-community-panel.zip\` 即可。"
    say "- 在线更新与 APK 下载都不依赖 GitHub：APK 随插件内置（命中内置包零网络直出），"
    say "  插件包支持站点本地 \`uploads/mcp-package/\` 与自定义源 \`mcp_package_base\`。"
    say "- 若从本 release 直接下载："
    say "  \`https://github.com/$slug/releases/download/v$MCP_VER/mobile-community-panel.zip\`"
    say "  该域名在部分网络不可达，可临时用镜像（不保证长期可用）："
    say "  \`https://gh-proxy.com/https://github.com/$slug/releases/download/v$MCP_VER/mobile-community-panel.zip\`"
    say ""
    say "### 门禁"
    say ""
    say "- 通过 $GATE_PASS / $GATE_TOTAL（verify_artifacts、test-rig 回归、selftest、支付矩阵、lite-guard、离线 APK）"
  } > "$notes" || die "写入 release notes 失败：$notes"
}

push_with_retry() { # push_with_retry <remote> <refspec...>
  local remote="$1"; shift
  local attempt=1 max=4
  [ "$#" -gt 0 ] || die "push_with_retry 缺少 refspec"
  while [ "$attempt" -le "$max" ]; do
    if git -C "$REPO_DIR" -c http.postBuffer=524288000 push "$remote" "$@"; then
      ok "git push $remote $* 成功（第 $attempt 次尝试）"
      return 0
    fi
    bad "git push $remote $* 第 $attempt/$max 次失败（已知服务器侧 TLS 不稳）"
    if [ "$attempt" -lt "$max" ]; then
      say "     25 秒后重试……"
      sleep 25
    fi
    attempt=$((attempt + 1))
  done
  return 1
}

release_add_files() {
  local p staged outside=""
  # 1) 清单内文件必须都在工作区存在，缺一个就中止（避免静默漏提交）
  for p in "${RELEASE_FILES[@]}"; do
    [ -e "$REPO_DIR/$p" ] || die "发版文件缺失：$REPO_DIR/$p（请先完成打包 / 镜像同步）"
  done
  # 2) 逐条精确路径 add（不用 git add -A / git add .）
  for p in "${RELEASE_FILES[@]}"; do
    git -C "$REPO_DIR" add -- "$p" || die "git add 失败：$p"
  done
  # 3) 暂存区只允许出现清单内路径（防止此前手工暂存的无关文件被带进发布提交）
  staged=$(git -C "$REPO_DIR" diff --cached --name-only) || die "读取暂存区失败"
  while IFS= read -r p; do
    [ -n "$p" ] || continue
    if ! printf '%s\n' "${RELEASE_FILES[@]}" | grep -qxF -- "$p"; then
      outside="$outside $p"
    fi
  done <<< "$staged"
  [ -z "$outside" ] || die "暂存区存在清单外文件，拒绝提交：$outside（请先 git reset 后再重跑）"
  ok "已按精确路径暂存 ${#RELEASE_FILES[@]} 个发版文件（未使用 git add -A）"
  info "   清单外的未暂存改动保持原样，不会进入发布提交"
}

ensure_release_tag() {
  local tag="v$MCP_VER" head tgt
  head=$(git -C "$REPO_DIR" rev-parse HEAD) || die "无法读取 HEAD"
  if git -C "$REPO_DIR" rev-parse -q --verify "refs/tags/$tag" >/dev/null 2>&1; then
    tgt=$(git -C "$REPO_DIR" rev-list -n 1 "$tag")
    [ "$tgt" = "$head" ] || die "本地 tag $tag 已存在但指向 $tgt（当前 HEAD $head）；请人工确认后删除重打"
    ok "本地 tag $tag 已存在且指向 HEAD（${head:0:7}）"
  else
    git -C "$REPO_DIR" tag "$tag" || die "创建本地 tag $tag 失败"
    ok "已创建本地 tag $tag（指向 ${head:0:7}）"
  fi
}

phase4() {
  step "阶段 4/5 · 发版（--publish 已显式开启，会推送线上分发包）"
  need_cmd git
  need_cmd gh

  local slug cur_branch tag
  slug=$(repo_slug) || die "无法从 $REPO_DIR 的 origin 解析 owner/repo，请先配置远端"
  tag="v$MCP_VER"
  info "目标仓库（GitHub）：$slug"
  info "TAG：$tag"

  # ---- 远端 / 分支前置检查 ----
  git -C "$REPO_DIR" remote get-url gitee >/dev/null 2>&1 \
    || die "缺少 gitee 远端（发版需推 gitee HEAD:main 与 tag）"
  cur_branch=$(git -C "$REPO_DIR" symbolic-ref --quiet --short HEAD) \
    || die "仓库处于 detached HEAD，请先切到发布分支（当前应为 gitee-clean）"
  info "当前分支：$cur_branch → 推送 gitee HEAD:main"
  info "  origin/main（GitHub main）仍停在旧历史 v3.89.14，与当前 HEAD 无祖先关系；"
  info "  脚本不推 origin main（留给 owner 决定），只推 tag 到 origin。"

  # ---- 提交身份核对（仓库无本地配置时会退化成 root@localhost，与发布历史不一致）----
  local want_author cur_ident an ae
  want_author=$(git -C "$REPO_DIR" log -1 --format='%an <%ae>' 2>/dev/null)
  cur_ident=$(git -C "$REPO_DIR" var GIT_AUTHOR_IDENT 2>/dev/null \
              | sed -E 's/ [0-9]+ [+-][0-9]{4}$//')
  if [ -n "$want_author" ] && [ "$cur_ident" != "$want_author" ]; then
    warn "git 提交身份与最近一次提交不一致：$cur_ident ≠ $want_author"
    an=$(printf '%s' "$want_author" | sed -E 's/ *<.*>$//')
    ae=$(printf '%s' "$want_author" | sed -E 's/^.*<([^>]*)>$/\1/')
    info "  保持发布历史一致，先执行（只改本仓库，不动全局配置）："
    info "  git -C $REPO_DIR config user.name  \"$an\""
    info "  git -C $REPO_DIR config user.email \"$ae\""
  else
    ok "git 提交身份：${cur_ident:-未知}"
  fi

  # ---- 精确路径 add + 提交（禁止 git add -A）----
  release_add_files
  if git -C "$REPO_DIR" diff --cached --quiet; then
    warn "没有待提交的改动，跳过 commit（版本未变或已提交过）"
  else
    git -C "$REPO_DIR" commit -m "release: 插件 $tag（一键发版）" \
      || die "git commit 失败（检查 user.name/user.email 与 hook）"
    ok "已提交：release: 插件 $tag"
  fi

  # ---- 本地 tag（提交之后打，已存在则校验指向 HEAD）----
  ensure_release_tag

  # ---- 推送（最多 4 次，每次间隔 25 秒）----
  # 代码只推 gitee main（发布分支）；tag 同时推 gitee 与 origin(GitHub)。
  push_with_retry gitee HEAD:main \
    || die "git push gitee HEAD:main 连续 4 次失败，已中止（未创建 release；本地提交保留，可手动重推）"
  push_with_retry gitee "refs/tags/$tag" \
    || die "推送 tag $tag 到 gitee 连续 4 次失败，已中止（未创建 release；本地 tag 保留，可手动重推）"
  push_with_retry origin "refs/tags/$tag" \
    || die "推送 tag $tag 到 origin(GitHub) 连续 4 次失败，已中止（未创建 release；本地 tag 保留，可手动重推）"

  # ---- release notes ----
  local notes="/tmp/mcp-release-v$MCP_VER-notes.md"
  write_notes "$notes" "$slug"
  ok "release notes 已生成：$notes"

  # ---- 建 release / 已存在则覆盖上传（幂等）----
  # 4 个资产：update.json 的 apk.url 指向 releases/latest/download/maizll-leaf-community.apk，
  # 必须把根 APK 一并上传，否则 APK 更新链接失效。
  local RELEASE_ASSETS=(
    "mobile-community-panel.zip"
    "mobile-community-panel-v$MCP_VER.zip"
    "update.json"
    "maizll-leaf-community.apk"
  )
  local rel_json="$WORK/release.json" exists=0
  if gh api "repos/$slug/releases/tags/v$MCP_VER" > "$rel_json" 2>"$WORK/gh-api.log"; then
    exists=1
    info "检测到 v$MCP_VER 已存在，改用覆盖上传（幂等重跑）"
  fi

  if [ "$exists" -eq 0 ]; then
    ( cd "$REPO_DIR" && gh release create "v$MCP_VER" \
        --repo "$slug" \
        --title "落叶社区 App 插件 v$MCP_VER" \
        --notes-file "$notes" \
        "${RELEASE_ASSETS[@]}" ) || die "gh release create 失败"
    ok "已创建 release v$MCP_VER"
  else
    ( cd "$REPO_DIR" && gh release upload "v$MCP_VER" \
        --repo "$slug" --clobber \
        "${RELEASE_ASSETS[@]}" ) || die "gh release upload（覆盖）失败"
    gh release edit "v$MCP_VER" --repo "$slug" --notes-file "$notes" \
      || warn "release notes 更新失败（资产已上传）"
    ok "已覆盖上传资产并更新 notes（release v$MCP_VER）"
  fi

  # ---- 用 api.github.com 校验（github.com 在本服务器不可达）----
  gh api "repos/$slug/releases/tags/v$MCP_VER" > "$rel_json" 2>"$WORK/gh-api.log" \
    || die "api.github.com 校验失败：release v$MCP_VER 查不到（$(head -1 "$WORK/gh-api.log")）"
  local names
  names=$(python3 - "$rel_json" <<'PY'
import json, sys
d = json.load(open(sys.argv[1], encoding='utf-8'))
for a in d.get('assets', []):
    print('%-40s %10d  %s' % (a.get('name'), a.get('size', 0), a.get('browser_download_url')))
PY
)
  local need missing=""
  for need in "${RELEASE_ASSETS[@]}"; do
    if ! printf '%s\n' "$names" | grep -qE "^${need//./\\.}[[:space:]]"; then
      missing="$missing $need"
    fi
  done
  if [ -n "$missing" ]; then
    bad "release 缺少资产：$missing"
  else
    ok "release v$MCP_VER 存在且四个资产齐备（来源：api.github.com）"
  fi
  say "      资产列表："
  printf '%s\n' "$names" | sed 's/^/       /'
  RELEASE_URL=$(python3 -c "import json,sys;print(json.load(open(sys.argv[1]))['html_url'])" "$rel_json" 2>/dev/null || true)

  [ -z "$missing" ] || die "阶段 4 资产校验不通过"
}

# ============================================================================
# 阶段 5 · 摘要
# ============================================================================
phase5() {
  step "阶段 5/5 · 发版摘要"
  say "  版本号      : v$MCP_VER"
  say "  主包        : $(basename "$ZIP")"
  say "  包大小      : $(human_kb "$ZIP_SIZE") KB（$ZIP_SIZE B）"
  say "  包 md5      : $ZIP_MD5"
  say "  内置 APK    : 3706945 B / md5 $EXPECT_APK_MD5"
  say "  门禁        : 通过 $GATE_PASS / $GATE_TOTAL（跳过 $GATE_SKIP）"
  if [ "$PUBLISH" -eq 1 ]; then
    say "  是否已发布  : 是（v$MCP_VER${RELEASE_URL:+ → $RELEASE_URL}）"
  else
    say "  是否已发布  : 否（dry-run，未 commit / 未 push / 未建 release）"
  fi
  say "  警告        : ${#WARN_LIST[@]} 项"
  local w
  for w in "${WARN_LIST[@]}"; do
    say "                - $w"
  done

  say ""
  say "  ── 下一步人工动作（脚本不做）──"
  local slug=""
  slug=$(repo_slug 2>/dev/null) || slug=""
  say "  1) 服务器侧 github.com 不可达，发布说明里的 GitHub 直链对外不一定可用。"
  say "     需要外网分发时临时用镜像（不保证长期可用，务必先在真机点一次）："
  say "       https://gh-proxy.com/https://github.com/${slug:-<owner>/<repo>}/releases/download/v$MCP_VER/mobile-community-panel.zip"
  say "  2) 把 $(basename "$ZIP") 放到站点本地 uploads/mcp-package/（或 mcp_package_base 指向的目录），"
  say "     核对 update.json 的 zip_url 指向该本地地址；在线更新与 APK 下载都不走 GitHub。"
  say "  3) 真机验一遍：后台「检查更新」能识别 v$MCP_VER、APK 下载命中的是内置包"
  say "     （$EXPECT_APK_MD5，3706945 B）、安装后版本号与 update.json 一致。"
}

# ============================================================================
# 主流程
# ============================================================================
phase1
phase2
phase3

if [ "$PUBLISH" -eq 1 ]; then
  phase4
else
  step "阶段 4/5 · 发版（已跳过）"
  say "     未传 --publish：不 commit / 不 push / 不建 release"
  say "     \033[33m门禁全过，加 --publish 才会推送\033[0m"
fi

phase5
exit 0
