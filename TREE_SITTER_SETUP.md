# MXH Editors — Tree-sitter Setup & Actual Build Status

## Runtime model

- Tree-sitter parsing and highlighting run locally inside the Android app with zero network requirement at runtime.
- **Bundled AAR grammars (verified in APK merged native libs for `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`)**:
  - `libandroid-tree-sitter.so` (runtime)
  - `libtree-sitter-python.so` (Python)
  - `libtree-sitter-c.so` (C)
  - `libtree-sitter-cpp.so` (C++)
  - `libtree-sitter-java.so` (Java)
  - `libtree-sitter-kotlin.so` (Kotlin)
  - `libtree-sitter-json.so` (JSON)
  - `libtree-sitter-xml.so` (XML)
- **Additional 17 CMake-fetched grammars (`libmxh_grammars.so`)**:
  - Registered in `TreeSitterEngine` (`JavaScript`, `TypeScript`, `TSX`, `Go`, `Rust`, `HTML`, `CSS`, `SCSS`, `Dart`, `PHP`, `Ruby`, `Swift`, `SQL`, `Shell/Bash`, `YAML`, `TOML`, `Markdown`, `Lua`).
  - **Not compiled in the current Gradle build**: both `externalNativeBuild` blocks were removed from `app/build.gradle.kts` because CMake `FetchContent` cloning 17 repositories/crates across 3 ABIs exceeded the cloud build timeout (`504 Gateway Time-out`).
  - `NativeGrammarBridge` safely catches `UnsatisfiedLinkError`, exposes `isLoaded()`, and preserves the original JNI method signature `getLanguage(String grammarId)` matching `app/src/main/cpp/grammar_jni.cpp`.
  - When `libmxh_grammars.so` is absent, those languages cleanly fall back to the built-in regex `SyntaxHighlighter`.

## Hardening in This Build

- Cached `TSNode` reflection `Method` handles in `TreeSitterEngine` to avoid repeated lookups during syntax tree walks.
- Separated `GrammarUnavailableException` so transient walk/parse failures do not permanently disable a working AAR grammar.
- Exposed `aarBackedLanguages()`, `extraNativeLanguages()`, `activeSessionCount()`, and `resetAvailabilityCache()`.
- `CodeEditorViewModel` releases Tree-sitter document sessions on tab close, rename, and `onCleared()`.
- Verified via JVM tests (`TreeSitterEngineTest`, 7 tests) covering grammar partitioning, UTF-16LE surrogate-pair and Bengali edit coordinate calculation, and safe session cleanup.

## Device Verification Needed

Because Android-compiled Bionic `.so` libraries cannot be loaded inside Linux host JVM Robolectric tests, live native parsing for the 7 bundled AAR grammars must be verified on an Android device or emulator (`TreeSitterNativeGrammarInstrumentedTest`).
