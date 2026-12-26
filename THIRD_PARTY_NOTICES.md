# Third-party notices

## Android Tree-sitter runtime and bundled grammars

MXH Editors uses the Android Tree-sitter Java/JNI binding and its Python, C, C++, Java, Kotlin,
JSON and XML grammar AARs from `io.github.wadamzmail.androidide.treesitter:4.3.3`.
The Android binding is distributed under LGPL-2.1-or-later. Upstream project:
https://github.com/AndroidIDEOfficial/android-tree-sitter

## Additional native grammars

The following grammar sources are fetched at build time from their upstream repositories and
compiled into `libmxh_grammars.so`. Their upstream projects publish permissive licenses (primarily
MIT); retain each repository's LICENSE and attribution when redistributing the application:

- JavaScript: https://github.com/tree-sitter/tree-sitter-javascript
- TypeScript / TSX: https://github.com/tree-sitter/tree-sitter-typescript
- Go: https://github.com/tree-sitter/tree-sitter-go
- Rust: https://github.com/tree-sitter/tree-sitter-rust
- HTML: https://github.com/tree-sitter/tree-sitter-html
- CSS: https://github.com/tree-sitter/tree-sitter-css
- SCSS: https://github.com/serenadeai/tree-sitter-scss
- Dart: https://crates.io/crates/tree-sitter-dart (upstream grammar: https://github.com/UserNobody14/tree-sitter-dart)
- PHP: https://github.com/tree-sitter/tree-sitter-php
- Ruby: https://github.com/tree-sitter/tree-sitter-ruby
- Swift: https://crates.io/crates/tree-sitter-swift (upstream grammar: https://github.com/alex-pinkus/tree-sitter-swift)
- SQL: https://github.com/DerekStride/tree-sitter-sql
- Bash / Shell: https://github.com/tree-sitter/tree-sitter-bash
- YAML: https://github.com/tree-sitter-grammars/tree-sitter-yaml
- TOML: https://github.com/tree-sitter-grammars/tree-sitter-toml
- Markdown: https://github.com/tree-sitter-grammars/tree-sitter-markdown
- Lua: https://github.com/tree-sitter-grammars/tree-sitter-lua

The additional native grammars are not taken from the AGPL-3.0 Windbell/Android-Windbell project.
The build downloads the upstream grammar source; the installed app parses locally and does not
contact a server.
