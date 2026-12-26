# MXH Editors 2.5.0 — Tree-sitter implementation status

## Added in source
- Native CMake build for upstream JavaScript, TypeScript, TSX, Go, Rust, HTML, CSS, SCSS, Dart,
  PHP, Ruby, Swift, SQL, Bash, YAML, TOML, Markdown and Lua grammars.
- Existing Android Tree-sitter AAR grammars retained for Python, C, C++, Java, Kotlin, JSON and XML.
- Stable per-document parser sessions, bounded LRU session cache, native resource cleanup.
- Incremental edit synchronization using TSInputEdit and previous syntax trees.
- UTF-16LE byte/Compose UTF-16 offset mapping, including surrogate-pair-safe edit boundaries.
- File-aware TSX grammar selection.
- Additional file extensions for Markdown, YAML, TOML and Lua.

## Explicitly not included
- Tree-sitter does not provide LSP completion, type checking or code execution.
- GitHub integration and code execution remain excluded as requested.

## Verification status
- Source-level grammar registry / CMake target checks: run locally.
- Kotlin edit-coordinate helper: validated with standalone Kotlin compilation and executable tests (newline edits, UTF-16 byte offsets and emoji surrogate pairs).
- Tree-sitter engine and unit/instrumented test source: compiled against minimal Compose/JUnit/API stubs to catch Kotlin syntax/type issues.
- Grammar registry and extension mapping: 24 language families verified; 18 native grammar IDs (including the TSX variant) match the JNI bridge and CMake targets.
- CMake grammar target wiring and JNI bridge: configured and linked successfully against local stand-in parser sources; this validates build wiring only, not upstream grammar compilation.
- CMake configure/build with actual upstream source downloads: not verified here because the execution
  environment cannot resolve external hosts. A CMake configure smoke test with local stand-in grammar
  trees is performed separately; this does not replace a real NDK build.
- Android Gradle compilation, APK packaging, ABI loading and device runtime: not verified here.
