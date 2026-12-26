#!/usr/bin/env bash
set -euo pipefail

# Reproducibly fetches (once) and compiles all 18 ABI-13/14 Tree-sitter grammar targets into
# app/src/main/jniLibs/<abi>/libmxh_grammars.so for arm64-v8a, armeabi-v7a, and x86_64.
# Compatible with android-tree-sitter 4.3.3 (LANGUAGE_VERSION 13..14 only).

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SDK_DIR="${ANDROID_SDK_ROOT:-/opt/android/sdk}"
NDK_DIR="${ANDROID_NDK_HOME:-$(ls -d "$SDK_DIR"/ndk/* | sort -V | tail -n 1)}"
CMAKE_BIN="${CMAKE_BIN:-$SDK_DIR/cmake/3.22.1/bin/cmake}"
NINJA_BIN="${NINJA_BIN:-$SDK_DIR/cmake/3.22.1/bin/ninja}"
STRIP_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-strip"
READELF_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin/llvm-readelf"

CACHE_DIR="${MXH_TS_CACHE:-/tmp/mxh-ts-build-cache}"
BUILD_ROOT="${MXH_TS_BUILD:-/tmp/mxh-ts-build}"
OUT_JNILIBS="$ROOT_DIR/app/src/main/jniLibs"
ABIS=(${ABIS:-arm64-v8a armeabi-v7a x86_64})
API_LEVEL="${API_LEVEL:-26}"

mkdir -p "$CACHE_DIR" "$BUILD_ROOT"

fetch_git() {
  local name="$1" repo="$2" ref="$3"
  local dst="$CACHE_DIR/$name"
  if [ ! -d "$dst/.git" ]; then
    echo ">>> Fetching $name ($repo @ $ref)"
    if [[ "$ref" =~ ^[0-9a-f]{40}$ ]]; then
      mkdir -p "$dst"
      git -C "$dst" init -q
      git -C "$dst" remote add origin "https://github.com/$repo.git"
      git -C "$dst" fetch --depth 1 origin "$ref"
      git -C "$dst" checkout -q FETCH_HEAD
    else
      git clone --depth 1 --branch "$ref" "https://github.com/$repo.git" "$dst"
    fi
  fi
}

fetch_crate() {
  local name="$1" url="$2"
  local dst="$CACHE_DIR/$name"
  if [ ! -d "$dst" ]; then
    echo ">>> Fetching crate $name"
    mkdir -p "$dst"
    curl -sL "$url" -o "$dst/pkg.crate"
  fi
}

fetch_git ts_javascript tree-sitter/tree-sitter-javascript v0.23.1
fetch_git ts_typescript tree-sitter/tree-sitter-typescript v0.23.2
fetch_git ts_go tree-sitter/tree-sitter-go v0.23.4
fetch_git ts_rust tree-sitter/tree-sitter-rust v0.23.3
fetch_git ts_html tree-sitter/tree-sitter-html v0.23.2
fetch_git ts_css tree-sitter/tree-sitter-css v0.23.2
fetch_git ts_scss serenadeai/tree-sitter-scss master
fetch_git ts_dart UserNobody14/tree-sitter-dart e81af6ab94a728ed99c30083be72d88e6d56cf9e
fetch_git ts_php tree-sitter/tree-sitter-php v0.23.12
fetch_git ts_ruby tree-sitter/tree-sitter-ruby v0.23.1
fetch_crate ts_swift https://crates.io/api/v1/crates/tree-sitter-swift/0.7.0/download
fetch_git ts_sql DerekStride/tree-sitter-sql b9d109588d5b5ed986c857464830c2f0bef53f18
fetch_git ts_bash tree-sitter/tree-sitter-bash v0.23.3
fetch_git ts_yaml tree-sitter-grammars/tree-sitter-yaml v0.7.2
fetch_git ts_toml tree-sitter-grammars/tree-sitter-toml v0.7.0
fetch_git ts_markdown tree-sitter-grammars/tree-sitter-markdown v0.3.2
fetch_git ts_lua tree-sitter-grammars/tree-sitter-lua v0.3.0

python3 - "$CACHE_DIR" <<'PYEOF'
import pathlib, re, sys, tarfile
cache = pathlib.Path(sys.argv[1])
checks = [
    ("ts_javascript", "src/parser.c"),
    ("ts_typescript", "typescript/src/parser.c"),
    ("ts_typescript", "tsx/src/parser.c"),
    ("ts_go", "src/parser.c"),
    ("ts_rust", "src/parser.c"),
    ("ts_html", "src/parser.c"),
    ("ts_css", "src/parser.c"),
    ("ts_scss", "src/parser.c"),
    ("ts_dart", "src/parser.c"),
    ("ts_php", "php/src/parser.c"),
    ("ts_ruby", "src/parser.c"),
    ("ts_sql", "src/parser.c"),
    ("ts_bash", "src/parser.c"),
    ("ts_yaml", "src/parser.c"),
    ("ts_toml", "src/parser.c"),
    ("ts_markdown", "tree-sitter-markdown/src/parser.c"),
    ("ts_lua", "src/parser.c"),
]
bad = []
for name, rel in checks:
    p = cache / name / rel
    m = re.search(r"#define\s+LANGUAGE_VERSION\s+(\d+)", p.read_text(errors="ignore"))
    ver = m.group(1) if m else "MISSING"
    print(f"ABI check {name}/{rel}: {ver}")
    if ver not in ("13", "14"):
        bad.append((name, rel, ver))
swift_tgz = cache / "ts_swift" / "pkg.crate"
swift_unpack = cache / "ts_swift" / "unpacked"
if not swift_unpack.exists():
    with tarfile.open(swift_tgz, "r:gz") as tf:
        tf.extractall(swift_unpack)
swift_parsers = list(swift_unpack.glob("*/src/parser.c"))
if swift_parsers:
    m = re.search(r"#define\s+LANGUAGE_VERSION\s+(\d+)", swift_parsers[0].read_text(errors="ignore"))
    ver = m.group(1) if m else "MISSING"
    print(f"ABI check ts_swift: {ver}")
    if ver not in ("13", "14"):
        bad.append(("ts_swift", str(swift_parsers[0]), ver))
else:
    bad.append(("ts_swift", "parser.c", "MISSING"))
if bad:
    raise SystemExit(f"Incompatible Tree-sitter ABI versions: {bad}")
PYEOF

FETCH_ARGS=(
  -DFETCHCONTENT_SOURCE_DIR_TS_JAVASCRIPT="$CACHE_DIR/ts_javascript"
  -DFETCHCONTENT_SOURCE_DIR_TS_TYPESCRIPT="$CACHE_DIR/ts_typescript"
  -DFETCHCONTENT_SOURCE_DIR_TS_GO="$CACHE_DIR/ts_go"
  -DFETCHCONTENT_SOURCE_DIR_TS_RUST="$CACHE_DIR/ts_rust"
  -DFETCHCONTENT_SOURCE_DIR_TS_HTML="$CACHE_DIR/ts_html"
  -DFETCHCONTENT_SOURCE_DIR_TS_CSS="$CACHE_DIR/ts_css"
  -DFETCHCONTENT_SOURCE_DIR_TS_SCSS="$CACHE_DIR/ts_scss"
  -DFETCHCONTENT_SOURCE_DIR_TS_DART="$CACHE_DIR/ts_dart"
  -DFETCHCONTENT_SOURCE_DIR_TS_PHP="$CACHE_DIR/ts_php"
  -DFETCHCONTENT_SOURCE_DIR_TS_RUBY="$CACHE_DIR/ts_ruby"
  -DFETCHCONTENT_SOURCE_DIR_TS_SWIFT="$CACHE_DIR/ts_swift"
  -DFETCHCONTENT_SOURCE_DIR_TS_SQL="$CACHE_DIR/ts_sql"
  -DFETCHCONTENT_SOURCE_DIR_TS_BASH="$CACHE_DIR/ts_bash"
  -DFETCHCONTENT_SOURCE_DIR_TS_YAML="$CACHE_DIR/ts_yaml"
  -DFETCHCONTENT_SOURCE_DIR_TS_TOML="$CACHE_DIR/ts_toml"
  -DFETCHCONTENT_SOURCE_DIR_TS_MARKDOWN="$CACHE_DIR/ts_markdown"
  -DFETCHCONTENT_SOURCE_DIR_TS_LUA="$CACHE_DIR/ts_lua"
)

for abi in "${ABIS[@]}"; do
  echo "=== Building libmxh_grammars.so for $abi ==="
  bdir="$BUILD_ROOT/$abi"
  "$CMAKE_BIN" -S "$ROOT_DIR/app/src/main/cpp" -B "$bdir" -G Ninja \
    -DCMAKE_MAKE_PROGRAM="$NINJA_BIN" \
    -DCMAKE_TOOLCHAIN_FILE="$NDK_DIR/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$abi" \
    -DANDROID_PLATFORM="android-$API_LEVEL" \
    -DCMAKE_BUILD_TYPE=Release \
    "${FETCH_ARGS[@]}"
  "$CMAKE_BIN" --build "$bdir" --parallel
  mkdir -p "$OUT_JNILIBS/$abi"
  "$STRIP_BIN" --strip-unneeded -o "$OUT_JNILIBS/$abi/libmxh_grammars.so" "$bdir/libmxh_grammars.so"
  ls -lh "$OUT_JNILIBS/$abi/libmxh_grammars.so"
  "$READELF_BIN" -s --dyn-syms "$OUT_JNILIBS/$abi/libmxh_grammars.so" | grep -c "tree_sitter_" || true
done
echo "=== All libmxh_grammars.so builds completed ==="
