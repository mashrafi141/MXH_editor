#!/usr/bin/env bash
set -euo pipefail

# Reproducibly cross-compiles official gopls as an Android Bionic PIE executable into
# app/src/main/jniLibs/<abi>/libgopls.so with 16KB page-size alignment on 64-bit ABIs.
# Note: On-device full Go package loading additionally requires a `go` toolchain in PATH.

ROOT_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SDK_DIR="${ANDROID_SDK_ROOT:-/opt/android/sdk}"
NDK_DIR="${ANDROID_NDK_HOME:-$(ls -d "$SDK_DIR"/ndk/* | sort -V | tail -n 1)}"
NDK_BIN="$NDK_DIR/toolchains/llvm/prebuilt/linux-x86_64/bin"
GO_BIN="${GO_BIN:-$(command -v go || echo /tmp/mxh-toolchain/go/bin/go)}"
API_LEVEL="${API_LEVEL:-26}"
BUILD_DIR="${MXH_GO_BUILD:-/tmp/mxh-go-build}"
OUT_JNILIBS="$ROOT_DIR/app/src/main/jniLibs"
GOPLS_TAG="${GOPLS_TAG:-gopls/v0.25.0}"
ABIS=(${ABIS:-arm64-v8a armeabi-v7a x86_64})

mkdir -p "$BUILD_DIR/src"
if [ ! -d "$BUILD_DIR/src/tools" ]; then
  git clone --depth 1 --branch "$GOPLS_TAG" https://go.googlesource.com/tools "$BUILD_DIR/src/tools"
fi

for abi in "${ABIS[@]}"; do
  mkdir -p "$OUT_JNILIBS/$abi"
  case "$abi" in
    arm64-v8a)   goarch=arm64; goarm="";  cc="$NDK_BIN/aarch64-linux-android${API_LEVEL}-clang"; ld="-Wl,-z,max-page-size=16384" ;;
    armeabi-v7a) goarch=arm;   goarm="7"; cc="$NDK_BIN/armv7a-linux-androideabi${API_LEVEL}-clang"; ld="" ;;
    x86_64)      goarch=amd64; goarm="";  cc="$NDK_BIN/x86_64-linux-android${API_LEVEL}-clang"; ld="-Wl,-z,max-page-size=16384" ;;
    *) echo "Unsupported ABI: $abi" >&2; exit 1 ;;
  esac
  echo ">>> Building gopls ($GOPLS_TAG) for $abi"
  (cd "$BUILD_DIR/src/tools/gopls" && \
    GOOS=android GOARCH="$goarch" GOARM="$goarm" CGO_ENABLED=1 CC="$cc" \
    CGO_LDFLAGS="$ld" \
    "$GO_BIN" build -buildmode=pie -trimpath -ldflags="-s -w" -o "$OUT_JNILIBS/$abi/libgopls.so" .)
  ls -lh "$OUT_JNILIBS/$abi/libgopls.so"
  file "$OUT_JNILIBS/$abi/libgopls.so"
done
