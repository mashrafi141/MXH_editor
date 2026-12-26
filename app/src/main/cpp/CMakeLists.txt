cmake_minimum_required(VERSION 3.22.1)
project(mxh_grammars LANGUAGES C CXX)

include(FetchContent)
if(POLICY CMP0169)
    cmake_policy(SET CMP0169 OLD)
endif()
set(CMAKE_C_STANDARD 11)
set(CMAKE_C_STANDARD_REQUIRED ON)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
set(CMAKE_POSITION_INDEPENDENT_CODE ON)
set(FETCHCONTENT_QUIET OFF)

# Grammars are fetched at build time from their upstream MIT-licensed repositories.
# They are compiled into the APK; no runtime server or network access is required.
function(mxh_fetch name repository tag)
    FetchContent_Declare(${name}
        GIT_REPOSITORY "https://github.com/${repository}.git"
        GIT_TAG "${tag}"
        GIT_SHALLOW TRUE
        GIT_PROGRESS TRUE)
    FetchContent_GetProperties(${name})
    if(NOT ${name}_POPULATED)
        FetchContent_Populate(${name})
    endif()
    set(${name}_SOURCE_DIR "${${name}_SOURCE_DIR}" PARENT_SCOPE)
endfunction()

function(mxh_fetch_crate name url)
    FetchContent_Declare(${name}
        URL "${url}"
        DOWNLOAD_NO_EXTRACT TRUE)
    FetchContent_GetProperties(${name})
    if(NOT ${name}_POPULATED)
        FetchContent_Populate(${name})
    endif()
    file(GLOB crate_archives LIST_DIRECTORIES FALSE "${${name}_SOURCE_DIR}/*")
    list(LENGTH crate_archives archive_count)
    if(archive_count LESS 1)
        message(FATAL_ERROR "Could not download source archive for ${name}")
    endif()
    set(unpack_dir "${${name}_SOURCE_DIR}/unpacked")
    if(NOT EXISTS "${unpack_dir}")
        file(MAKE_DIRECTORY "${unpack_dir}")
        list(GET crate_archives 0 crate_archive)
        execute_process(
            COMMAND "${CMAKE_COMMAND}" -E tar xzf "${crate_archive}"
            WORKING_DIRECTORY "${unpack_dir}"
            RESULT_VARIABLE extract_result)
        if(NOT extract_result EQUAL 0)
            message(FATAL_ERROR "Could not extract source archive for ${name}")
        endif()
    endif()
    file(GLOB extracted_roots LIST_DIRECTORIES TRUE "${unpack_dir}/*")
    set(grammar_root "")
    foreach(candidate IN LISTS extracted_roots)
        if(EXISTS "${candidate}/src/parser.c")
            set(grammar_root "${candidate}")
            break()
        endif()
    endforeach()
    if(grammar_root STREQUAL "")
        message(FATAL_ERROR "No generated parser.c found in ${name} source archive")
    endif()
    set(${name}_SOURCE_DIR "${grammar_root}" PARENT_SCOPE)
endfunction()

function(mxh_add_grammar target source_dir)
    if(NOT EXISTS "${source_dir}/parser.c")
        message(FATAL_ERROR "Tree-sitter grammar ${target} has no parser.c at ${source_dir}")
    endif()
    set(grammar_sources "${source_dir}/parser.c")
    foreach(scanner scanner.c scanner.cc)
        if(EXISTS "${source_dir}/${scanner}")
            list(APPEND grammar_sources "${source_dir}/${scanner}")
        endif()
    endforeach()
    add_library(${target} OBJECT ${grammar_sources})
    target_include_directories(${target} PRIVATE "${source_dir}")
    set_property(GLOBAL APPEND PROPERTY MXH_GRAMMAR_OBJECTS "$<TARGET_OBJECTS:${target}>")
endfunction()

# Official/community grammars with permissive upstream licenses. Tagged releases are used where
# available; SCSS and Markdown use their active upstream branches. Existing base grammars remain
# in the AndroidIDE AAR dependency.
mxh_fetch(ts_javascript tree-sitter/tree-sitter-javascript v0.25.0)
mxh_add_grammar(grammar_javascript "${ts_javascript_SOURCE_DIR}/src")

mxh_fetch(ts_typescript tree-sitter/tree-sitter-typescript v0.23.2)
mxh_add_grammar(grammar_typescript "${ts_typescript_SOURCE_DIR}/typescript/src")
mxh_add_grammar(grammar_tsx "${ts_typescript_SOURCE_DIR}/tsx/src")

mxh_fetch(ts_go tree-sitter/tree-sitter-go v0.25.0)
mxh_add_grammar(grammar_go "${ts_go_SOURCE_DIR}/src")

mxh_fetch(ts_rust tree-sitter/tree-sitter-rust v0.24.0)
mxh_add_grammar(grammar_rust "${ts_rust_SOURCE_DIR}/src")

mxh_fetch(ts_html tree-sitter/tree-sitter-html v0.23.2)
mxh_add_grammar(grammar_html "${ts_html_SOURCE_DIR}/src")

mxh_fetch(ts_css tree-sitter/tree-sitter-css v0.23.2)
mxh_add_grammar(grammar_css "${ts_css_SOURCE_DIR}/src")

mxh_fetch(ts_scss serenadeai/tree-sitter-scss master)
mxh_add_grammar(grammar_scss "${ts_scss_SOURCE_DIR}/src")

# These upstream Git repositories omit generated parser.c files. The crates.io source archives
# include the generated parser and scanner C files, so only C compilation is needed (no Rust runtime).
mxh_fetch_crate(ts_dart https://crates.io/api/v1/crates/tree-sitter-dart/0.3.0/download)
mxh_add_grammar(grammar_dart "${ts_dart_SOURCE_DIR}/src")

mxh_fetch(ts_php tree-sitter/tree-sitter-php v0.24.2)
mxh_add_grammar(grammar_php "${ts_php_SOURCE_DIR}/php/src")

mxh_fetch(ts_ruby tree-sitter/tree-sitter-ruby v0.23.1)
mxh_add_grammar(grammar_ruby "${ts_ruby_SOURCE_DIR}/src")

mxh_fetch_crate(ts_swift https://crates.io/api/v1/crates/tree-sitter-swift/0.7.1/download)
mxh_add_grammar(grammar_swift "${ts_swift_SOURCE_DIR}/src")

# SQL publishes its generated parser on the gh-pages branch (not on main).
mxh_fetch(ts_sql DerekStride/tree-sitter-sql gh-pages)
mxh_add_grammar(grammar_sql "${ts_sql_SOURCE_DIR}/src")

mxh_fetch(ts_bash tree-sitter/tree-sitter-bash v0.25.1)
mxh_add_grammar(grammar_bash "${ts_bash_SOURCE_DIR}/src")

mxh_fetch(ts_yaml tree-sitter-grammars/tree-sitter-yaml v0.7.2)
mxh_add_grammar(grammar_yaml "${ts_yaml_SOURCE_DIR}/src")

mxh_fetch(ts_toml tree-sitter-grammars/tree-sitter-toml v0.7.0)
mxh_add_grammar(grammar_toml "${ts_toml_SOURCE_DIR}/src")

mxh_fetch(ts_markdown tree-sitter-grammars/tree-sitter-markdown split_parser)
mxh_add_grammar(grammar_markdown "${ts_markdown_SOURCE_DIR}/tree-sitter-markdown/src")

mxh_fetch(ts_lua tree-sitter-grammars/tree-sitter-lua v0.4.1)
mxh_add_grammar(grammar_lua "${ts_lua_SOURCE_DIR}/src")

get_property(grammar_objects GLOBAL PROPERTY MXH_GRAMMAR_OBJECTS)
add_library(mxh_grammars SHARED grammar_jni.cpp ${grammar_objects})
find_library(log_lib log)
target_link_libraries(mxh_grammars PRIVATE ${log_lib})
