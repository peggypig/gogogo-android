#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
CORE_REF="${GOGOGO_CORE_REF:-v0.1.1}"
CORE_DIR="${GOGOGO_CORE_DIR:-$ROOT/.core/gogogo}"
CORE_REPO="${GOGOGO_CORE_REPO:-https://github.com/peggypig/gogogo.git}"
OUT_DIR="$ROOT/app/src/main/jniLibs/arm64-v8a"
OUT="$OUT_DIR/libgogogo.so"
GO_BIN="${GO_BIN:-go}"

if [[ ! -d "$CORE_DIR/.git" ]]; then
  mkdir -p "$(dirname "$CORE_DIR")"
  git clone --depth 1 --branch "$CORE_REF" "$CORE_REPO" "$CORE_DIR"
fi

git -C "$CORE_DIR" fetch --depth 1 origin "refs/tags/$CORE_REF:refs/tags/$CORE_REF" >/dev/null 2>&1 || true
git -C "$CORE_DIR" checkout --detach "$CORE_REF" >/dev/null

mkdir -p "$OUT_DIR"

BUILD_TIME="$(date -u +%Y-%m-%dT%H:%M:%SZ)"
(
  cd "$CORE_DIR"
  CGO_ENABLED=0 GOOS=android GOARCH=arm64 "$GO_BIN" build \
    -trimpath \
    -buildmode=pie \
    -ldflags="-s -w -X gogogo/internal/cli.Version=$CORE_REF -X gogogo/internal/cli.BuildTime=$BUILD_TIME" \
    -o "$OUT" \
    ./cmd/gogogo
)

chmod 755 "$OUT"
python3 "$ROOT/scripts/verify-elf.py" "$OUT"

printf 'built %s\n' "$OUT"
printf 'core %s @ %s\n' "$CORE_REF" "$(git -C "$CORE_DIR" rev-parse HEAD)"
