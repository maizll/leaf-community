#!/usr/bin/env bash
# 系统维护：定期清理 /root/app 下的历史产物与缓存
#
# 设计原则：
#   1) 默认 dry-run，只打印将要删除的内容，不动任何文件；加 --apply 才真删。
#   2) 只删「可再生成」的东西：历史发布副本、重复备份、构建缓存、临时日志。
#      绝不碰：源码目录、当前版本产物、git 仓库对象、DS Bot 自身数据。
#   3) 保留窗口按版本数计（--keep-versions N），避免误删最近版本。
#   4) 每次输出清理前后可用空间，便于长期观察趋势。
#
# 用法：
#   bash tools/maintenance/cleanup.sh              # 干跑，打印计划
#   bash tools/maintenance/cleanup.sh --apply      # 实际执行
#   bash tools/maintenance/cleanup.sh --apply --keep-versions 5 --min-free-gb 20
#
# 退出码：0 = 正常（含 dry-run）；1 = 参数错误；2 = 空间仍不足且已尽力清理。

set -uo pipefail

APP_DIR="${APP_DIR:-/root/app}"
KEEP_VERSIONS=4
MIN_FREE_GB=10
APPLY=0
SKIP_BUILD=0

while [ $# -gt 0 ]; do
  case "$1" in
    --apply) APPLY=1 ;;
    --skip-build) SKIP_BUILD=1 ;;
    --keep-versions) KEEP_VERSIONS="${2:?--keep-versions 需要数值}"; shift ;;
    --min-free-gb) MIN_FREE_GB="${2:?--min-free-gb 需要数值}"; shift ;;
    -h|--help) sed -n '2,25p' "$0"; exit 0 ;;
    *) echo "未知参数：$1" >&2; exit 1 ;;
  esac
  shift
done

LOG_DIR="${APP_DIR}/logs/maintenance"
mkdir -p "$LOG_DIR"
RUN_LOG="${LOG_DIR}/cleanup-$(date +%Y%m%d-%H%M%S).log"

say() { echo "$@" | tee -a "$RUN_LOG"; }
rule() { say "───────────────────────────────────────────────"; }

free_gb() { df -BG --output=avail "$APP_DIR" 2>/dev/null | tail -1 | tr -dc '0-9'; }
freed_total=0
free_start="$(free_gb)"

# 删除一个文件并累计释放量
drop() {
  local f="$1" reason="$2" sz
  [ -e "$f" ] || return 0
  sz=$(du -k "$f" 2>/dev/null | awk '{print $1}')
  if [ "$APPLY" -eq 1 ]; then
    rm -rf "$f" && freed_total=$((freed_total + sz))
    say "  删除 $f  ($((sz / 1024))M) — $reason"
  else
    say "  将删 $f  ($((sz / 1024))M) — $reason"
  fi
}

say "=== 系统维护清理 ==="
say "时间：$(date '+%F %T')"
say "目标：${APP_DIR}"
say "模式：$( [ "$APPLY" -eq 1 ] && echo '实际执行' || echo 'dry-run（不删除）' )"
say "保留最近版本数：${KEEP_VERSIONS}；目标空闲：${MIN_FREE_GB}G"
rule

# ── 0. 当前在线版本（update.json）：当前版本的 zip/APK 永不清
current_ver=""
current_apk_ver=""
UJ="${APP_DIR}/leaf-community-repo/update.json"
if [ -f "$UJ" ]; then
  current_ver=$(grep -oE '"version"[[:space:]]*:[[:space:]]*"[0-9][0-9.]*"' "$UJ" 2>/dev/null | head -1 | grep -oE '[0-9][0-9.]*' || true)
  current_apk_ver=$(grep -oE '"versionName"[[:space:]]*:[[:space:]]*"[0-9][0-9.]*-native"' "$UJ" 2>/dev/null | head -1 | sed -E 's/.*"([0-9][0-9.]*)-native"/\1/' || true)
fi
say "当前在线版本：插件 ${current_ver:-未知} / APK ${current_apk_ver:-未知}（永不清）"

# ── 1. 历史发布 APK 副本（按版本号保留最近 N 个 + 当前版本）
rule
say "[1/6] 历史发布 APK 副本"
apk_files=()
while IFS= read -r f; do [ -n "$f" ] && apk_files+=("$f"); done < <(ls -1 "${APP_DIR}/leaf-community-repo"/maizll-leaf-community-v*-native.apk 2>/dev/null | sort -V)
apk_keep_versions=""
if [ "${#apk_files[@]}" -gt 0 ]; then
  mapfile -t apk_all_versions < <(for f in "${apk_files[@]}"; do basename "$f" | sed -E 's/^maizll-leaf-community-v([0-9][0-9.]*)-native\.apk$/\1/'; done | sort -uV)
  apk_keep_versions=$(printf '%s\n' "${apk_all_versions[@]}" | tail -n "$KEEP_VERSIONS")
  [ -n "$current_apk_ver" ] && apk_keep_versions="${apk_keep_versions}"$'\n'"${current_apk_ver}"
  apk_keep_versions=$(printf '%s\n' "$apk_keep_versions" | sed '/^$/d' | sort -uV)
fi
for f in "${apk_files[@]}"; do
  v=$(basename "$f" | sed -E 's/^maizll-leaf-community-v([0-9][0-9.]*)-native\.apk$/\1/')
  printf '%s\n' "$apk_keep_versions" | grep -qxF "$v" && continue
  drop "$f" "历史发布 APK 副本（仅保留最近 ${KEEP_VERSIONS} 个版本）"
done
if [ "${#apk_files[@]}" -gt 0 ]; then
  say "  共 ${#apk_files[@]} 个 APK 副本，保留版本：$(echo $apk_keep_versions)"
fi

# ── 2. 历史插件 zip（按版本号跨目录保留最近 N 个 + 当前版本）
rule
say "[2/6] 历史插件 zip"
zip_files=()
while IFS= read -r f; do [ -n "$f" ] && zip_files+=("$f"); done < <(ls -1 "${APP_DIR}"/mobile-community-panel-v*.zip "${APP_DIR}/leaf-community-repo"/mobile-community-panel-v*.zip 2>/dev/null | sort -V)
zip_keep_versions=""
if [ "${#zip_files[@]}" -gt 0 ]; then
  mapfile -t zip_all_versions < <(for f in "${zip_files[@]}"; do basename "$f" | sed -E 's/^mobile-community-panel-v([0-9][0-9.]*)\.zip$/\1/'; done | sort -uV)
  zip_keep_versions=$(printf '%s\n' "${zip_all_versions[@]}" | tail -n "$KEEP_VERSIONS")
  [ -n "$current_ver" ] && zip_keep_versions="${zip_keep_versions}"$'\n'"${current_ver}"
  zip_keep_versions=$(printf '%s\n' "$zip_keep_versions" | sed '/^$/d' | sort -uV)
fi
for f in "${zip_files[@]}"; do
  v=$(basename "$f" | sed -E 's/^mobile-community-panel-v([0-9][0-9.]*)\.zip$/\1/')
  printf '%s\n' "$zip_keep_versions" | grep -qxF "$v" && continue
  drop "$f" "历史插件 zip（仅保留最近 ${KEEP_VERSIONS} 个版本）"
done
if [ "${#zip_files[@]}" -gt 0 ]; then
  say "  共 ${#zip_files[@]} 个 zip（$(printf '%s\n' "${zip_all_versions[@]}" | wc -l | tr -d ' ') 个版本），保留版本：$(echo $zip_keep_versions)"
fi

# ── 3. 冗余发布备份（bundle + worktree.tar.gz 各保留最近 2 份）
rule
say "[3/6] 发布前备份"
for pat in "leaf-community-repo-pre-*.bundle" "leaf-community-repo-pre-*-worktree.tar.gz"; do
  list=$(ls -1 ${APP_DIR}/backups/$pat 2>/dev/null | sort)
  keep=$(echo "$list" | tail -2)
  for f in $list; do
    printf '%s\n' "$keep" | grep -qxF "$f" && continue
    drop "$f" "旧发布前备份（保留最近 2 份）"
  done
done

# ── 4. Gradle 缓存（只清构建产物，不清 wrapper 分发，避免离线构建失效）
rule
say "[4/6] Gradle 构建缓存"
BUILD_DIR="${APP_DIR}/mobile-community-app-native/app/build"
# 保留 outputs/apk/release：verify_artifacts.sh 的 APK= 指向
# app/build/outputs/apk/release/app-release.apk，整块删掉会把成品门禁打挂（实测 434/4）。
BUILD_KEEP="outputs/apk/release"
if [ "$SKIP_BUILD" -eq 1 ]; then
  say "  已按 --skip-build 跳过（避免与进行中的构建/门禁冲突）"
elif [ ! -d "$BUILD_DIR" ]; then
  say "  无 app/build（无需清理）"
elif [ "$APPLY" -eq 1 ]; then
  b1=$(du -sk "$BUILD_DIR" 2>/dev/null | awk '{print $1}')
  # 只删可再生的构建中间物：build 下除 outputs 外全删；outputs 下除 apk 外全删；apk 下除 release 外全删
  find "$BUILD_DIR" -mindepth 1 -maxdepth 1 ! -name outputs -exec rm -rf {} + 2>/dev/null
  [ -d "$BUILD_DIR/outputs" ] && find "$BUILD_DIR/outputs" -mindepth 1 -maxdepth 1 ! -name apk -exec rm -rf {} + 2>/dev/null
  [ -d "$BUILD_DIR/outputs/apk" ] && find "$BUILD_DIR/outputs/apk" -mindepth 1 -maxdepth 1 ! -name release -exec rm -rf {} + 2>/dev/null
  b2=$(du -sk "$BUILD_DIR" 2>/dev/null | awk '{print $1}')
  freed_total=$((freed_total + b1 - b2))
  say "  已清 app/build 的可再生中间物，保留 ${BUILD_KEEP}"
  if [ -f "$BUILD_DIR/$BUILD_KEEP/app-release.apk" ]; then
    say "  保留的成品 APK：$BUILD_DIR/$BUILD_KEEP/app-release.apk（verify 门禁依赖）"
  else
    say "  ⚠️ ${BUILD_KEEP}/app-release.apk 不存在（本次清理前就没有，verify 的 APK 断言仍会挂）"
  fi
else
  say "  将清 ${BUILD_DIR} 中除 ${BUILD_KEEP} 外的可再生中间物"
fi
say "  保留 ~/.gradle/caches 与 wrapper（离线构建需要，不动）"

# ── 5. 临时文件与旧日志
rule
say "[5/6] 临时文件与旧日志"
while IFS= read -r f; do
  drop "$f" "超过 1 天的临时文件"
done < <(find "${APP_DIR}" -maxdepth 1 -type f -name '*.tmp' -mtime +1 2>/dev/null)
if [ -d "${LOG_DIR}" ]; then
  while IFS= read -r f; do
    drop "$f" "超过 14 天的维护日志"
  done < <(find "$LOG_DIR" -maxdepth 1 -type f -name 'cleanup-*.log' -mtime +14 2>/dev/null)
fi
while IFS= read -r f; do
  drop "$f" "超过 3 天的 /tmp 日志"
done < <(find /tmp -maxdepth 1 -type f \( -name '*.log' -o -name 'fe_test.log' \) -mtime +3 2>/dev/null | head -20)

# ── 6. 复核空闲空间
rule
say "[6/6] 空间复核"
free_before="$free_start"
free_after="$(free_gb)"
say "  空闲：${free_before}G → ${free_after}G"
if [ "$APPLY" -eq 1 ]; then
  say "  本次累计释放约 $((freed_total / 1024))M"
fi
if [ "$free_after" -lt "$MIN_FREE_GB" ]; then
  say "  ⚠ 空闲仍低于 ${MIN_FREE_GB}G，请人工检查大目录（du -sh /root/app/*）"
  exit 2
fi
say "  ✅ 空闲空间满足要求（>= ${MIN_FREE_GB}G）"
say "日志：${RUN_LOG}"
exit 0
