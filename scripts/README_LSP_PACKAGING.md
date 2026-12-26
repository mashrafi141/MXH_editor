# Reproducible Offline LSP Packaging Guide (`app/src/main/jniLibs/`)

MXH Editors targets **Android API 36**. Android 10 (API 29) and newer prohibit executing binaries extracted into writable app-private storage (`filesDir`). Production offline language servers must therefore be packaged as **Android PIE executables** under:

```text
app/src/main/jniLibs/
├── arm64-v8a/
│   ├── libclangd.so
│   ├── libgopls.so
│   └── ...
├── armeabi-v7a/
│   └── ...
└── x86_64/
    └── ...
```

Gradle is already configured with `useLegacyPackaging = true`, and `AndroidManifest.xml` specifies `android:extractNativeLibs="true"`, so `ApplicationInfo.nativeLibraryDir` holds read-only, executable files at runtime.

> **Important:** Do **not** place desktop Linux binaries, shell scripts, or plain JAR/JS files in `jniLibs/`. Android rejects non-Bionic/non-PIE executables at launch.

## Server Build Strategies & Requirements

| Server | Entry Point | Runtime / Build Notes | License |
|---|---|---|---|
| **clangd** (C/C++) | `libclangd.so` | Cross-compile LLVM/clangd with Android NDK (`aarch64-linux-android`, `armv7a-linux-androideabi`, `x86_64-linux-android`) with `-fPIE -pie`. Include required libc++/resource headers. | Apache-2.0 with LLVM Exception |
| **gopls** (Go) | `libgopls.so` | Build with `GOOS=android GOARCH=arm64 CGO_ENABLED=1 CC=$NDK/toolchains/llvm/prebuilt/linux-x86_64/bin/aarch64-linux-android26-clang go build -buildmode=pie -o libgopls.so golang.org/x/tools/gopls`. Note: Go toolchain/stdlib headers are required in the workspace for full type analysis. | BSD-3-Clause |
| **rust-analyzer** (Rust) | `librust-analyzer.so` | Cross-compile with `cargo build --release --target aarch64-linux-android` using Android NDK linker. Full crate resolution requires Cargo + target sysroot on-device. | MIT / Apache-2.0 |
| **pylsp** (Python) | `libpylsp.so` | Requires an embedded Android-built CPython runtime (`libpython3.*.so`), stdlib archive, `python-lsp-server` wheels, and a native C PIE launcher (`libpylsp.so`) that initializes Python and runs `pylsp` over stdio. | MIT (pylsp), PSF (CPython) |
| **typescript-language-server** (JS/TS) | `libtypescript-language-server.so` | Requires an Android-built Node.js runtime (`libnode.so`), bundled `typescript` + `typescript-language-server` JS payload, and a native PIE launcher invoking Node with `--stdio`. | Apache-2.0 (TLS), MIT (Node) |
| **jdtls** (Java) | `libjdtls.so` | Requires an Android-compatible JRE/OpenJDK runtime + Eclipse JDT LS OSGi bundle and a native PIE launcher. Desktop JDT LS archives will not run standalone. | EPL-2.0 |
| **kotlin-language-server** (Kotlin) | `libkotlin-language-server.so` | Requires an Android-compatible JVM runtime + Kotlin language server payload and a native PIE launcher. | MIT |

## Verification Checklist After Bundling

1. Verify ELF target & PIE flag for every binary:
   ```bash
   file app/src/main/jniLibs/arm64-v8a/libclangd.so
   readelf -h app/src/main/jniLibs/arm64-v8a/libclangd.so | grep -E "Machine|Type"
   ```
   Expected: `ELF 64-bit LSB pie executable, ARM aarch64`.
2. Rebuild the APK (`./gradlew :app:assembleDebug`).
3. Verify the APK includes each `.so` under `lib/<abi>/`.
4. Install on a physical Android device or emulator matching the ABI.
5. Open **Offline Language Servers** in MXH Editors and confirm the status badge reads **Bundled (Stopped)**, then open a matching source file and confirm it transitions to **Running** with working completion, hover, formatting, references, symbols, and diagnostics.
6. Update `THIRD_PARTY_NOTICES.md` with exact upstream versions and license texts for every bundled binary.

## Current Repository Status

No production language-server executables are bundled in `app/src/main/jniLibs/` at this time. The host build environment lacks `clangd`/`go`/`rustc` cross-compilation toolchains and an Android emulator for runtime validation.
