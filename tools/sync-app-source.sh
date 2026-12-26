#!/usr/bin/env bash
# sync-app-source.sh —— 把「权威源码树」app/src 同步到「构建树」app/src。
#
# 背景：仓库树 /root/app/leaf-community-repo/app-source 受 git 跟踪，是唯一权威源；
#       构建树 /root/app/mobile-community-app-native 是构建工具链宿主，不是 git 仓库。
#       此前两者会漂移，导致门禁（读构建树）根本校验不到仓库树的改动。
#       本脚本让构建树永远等于仓库树。
#
# 语义：
#   - 源 = 仓库树；目标 = 构建树。
#   - 只覆盖同名文件，**不做 --delete**（构建树可能有本地注入文件，删了会误伤）。
#   - 默认 dry-run：只打印将改动的文件清单；--apply 才真写。
#
# 用法：
#   bash tools/sync-app-source.sh            # dry-run，只打印
#   bash tools/sync-app-source.sh --apply    # 真同步
#   bash tools/sync-app-source.sh --check    # 只校验一致性（差异非空则 EXIT=1），不改文件
set -uo pipefail

SRC_ROOT="/root/app/leaf-community-repo/app-source"
DST_ROOT="/root/app/mobile-community-app-native"

MODE="${1:---dry-run}"

usage() {
    cat <<'EOF'
用法: bash tools/sync-app-source.sh [--apply|--check]
  （无参数）  dry-run：打印将改动的文件清单，不写盘
  --apply     真同步：覆盖构建树 app/src/main 与 app/src/test
  --check     只校验：两树 app/src 有差异则 EXIT=1（供门禁使用）
EOF
}

case "$MODE" in
    --apply) MODE_APPLY=1; MODE_CHECK=0 ;;
    --check) MODE_APPLY=0; MODE_CHECK=1 ;;
    --dry-run) MODE_APPLY=0; MODE_CHECK=0 ;;
    -h|--help) usage; exit 0 ;;
    *) echo "未知参数: $MODE" >&2; usage; exit 2 ;;
esac

if [ ! -d "$SRC_ROOT/app/src" ]; then
    echo "FATAL: 权威树不存在: $SRC_ROOT/app/src" >&2
    exit 2
fi
if [ ! -d "$DST_ROOT/app/src" ]; then
    echo "FATAL: 构建树不存在: $DST_ROOT/app/src" >&2
    exit 2
fi

CHANGED=0

sync_one() {
    # $1 = 相对子目录（main / test）
    local sub="$1"
    local src_dir="$SRC_ROOT/app/src/$sub"
    local dst_dir="$DST_ROOT/app/src/$sub"

    [ -d "$src_dir" ] || return 0
    mkdir -p "$dst_dir"

    while IFS= read -r rel; do
        local s="$src_dir/$rel"
        local d="$dst_dir/$rel"
        if [ ! -f "$d" ]; then
            echo "  [新增] $sub/$rel"
            CHANGED=$((CHANGED + 1))
            [ "$MODE_APPLY" = "1" ] && { mkdir -p "$(dirname "$d")"; cp -a "$s" "$d"; }
            continue
        fi
        if ! cmp -s "$s" "$d"; then
            echo "  [更新] $sub/$rel"
            CHANGED=$((CHANGED + 1))
            [ "$MODE_APPLY" = "1" ] && cp -a "$s" "$d"
        fi
    done < <(cd "$src_dir" && find . -type f -name '*.kt' | sed 's|^\./||' | sort)
}

echo "权威树: $SRC_ROOT"
echo "构建树: $DST_ROOT"

if [ "$MODE_CHECK" = "1" ]; then
    DIFF_OUT=$(diff -rq "$SRC_ROOT/app/src" "$DST_ROOT/app/src" 2>&1)
    if [ -n "$DIFF_OUT" ]; then
        echo "FAIL: 两树 app/src 存在差异:"
        echo "$DIFF_OUT"
        exit 1
    fi
    echo "OK: 两树 app/src 逐字节零差异"
    exit 0
fi

echo "模式: $([ "$MODE_APPLY" = "1" ] && echo 'APPLY（真写）' || echo 'DRY-RUN（不写盘）')"
echo "将改动的文件:"
sync_one main
sync_one test

if [ "$MODE_APPLY" = "1" ]; then
    echo "同步完成，变更文件数: $CHANGED"
    DIFF_OUT=$(diff -rq "$SRC_ROOT/app/src" "$DST_ROOT/app/src" 2>&1)
    if [ -n "$DIFF_OUT" ]; then
        echo "WARN: 同步后仍有差异（可能是构建树独有文件，本脚本不做 --delete）:"
        echo "$DIFF_OUT"
    else
        echo "OK: 同步后两树 app/src 逐字节零差异"
    fi
else
    echo "dry-run 结束：共 $CHANGED 个文件待更新（未写盘；加 --apply 执行）"
fi
