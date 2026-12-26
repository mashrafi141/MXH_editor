# MXH Editors Tree-sitter setup

## Runtime model

- Tree-sitter parsing and highlighting run locally inside the Android app.
- The first source build requires internet access, Android NDK and CMake 3.22.1 because CMake fetches
  upstream grammar repositories (tagged releases where available; SQL/SCSS/Markdown use upstream branches) and compiles their C/C++ parser sources into
  `libmxh_grammars.so`.
- After the APK is built and installed, syntax parsing does not need a server or network connection.
- The AndroidIDE Tree-sitter AAR provides the native Tree-sitter runtime and the Python, C, C++, Java,
  Kotlin, JSON and XML grammars. Additional grammars are built from their upstream repositories.

## Grammar coverage

Python, C, C++, Java, Kotlin, JSON, XML, JavaScript, TypeScript, TSX, Go, Rust, HTML, CSS, SCSS,
Dart, PHP, Ruby, Swift, SQL, Shell/Bash, YAML, TOML, Markdown and Lua. Dart and Swift parser C sources are taken from their MIT-licensed crates.io source archives; they are compiled into the same native grammar library.

Grammar availability does not mean full language intelligence. Tree-sitter supplies syntax trees,
syntax-aware token ranges and error nodes. Completion, type checking, refactoring and symbol
resolution require a separate language server and are not provided by Tree-sitter alone.

## Incremental parsing

The editor maintains one bounded parser/tree session per document URI. On subsequent edits it finds
the smallest contiguous changed region, constructs a UTF-16LE `TSInputEdit` (byte offsets and point
columns are two bytes per UTF-16 code unit), edits the previous tree, then passes that edited tree to
`TSParser.parseString(oldTree, newSource)`. This lets Tree-sitter reuse unchanged subtrees. A clean
full parse is used as a recovery path if the incremental operation fails. Sessions are limited to
eight open documents and release native resources on eviction or explicit close.

## Build

Open the project in Android Studio with Android NDK and CMake 3.22.1 installed, then sync and build.
The initial CMake configure downloads grammar source from GitHub and crates.io. Subsequent builds can reuse CMake's
FetchContent cache. Runtime operation is offline.

## Limitations

- The parser is bounded to 2,000,000 UTF-16 code units per document as a safety limit for mobile
  memory use. Larger documents continue to receive the existing regex fallback highlighting.
- Markdown block parsing is included; its upstream project documents known parser inaccuracies and
  a separate inline grammar for full CommonMark inline structure.
- Grammar ABI compatibility and runtime behavior must be confirmed by a successful Android NDK build
  and device test for each ABI. This environment cannot run that build when dependency/network access
  is unavailable.
