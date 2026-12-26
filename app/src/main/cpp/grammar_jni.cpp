#include <jni.h>
#include <cstring>

struct TSLanguage;
extern "C" {
const TSLanguage *tree_sitter_javascript(void);
const TSLanguage *tree_sitter_typescript(void);
const TSLanguage *tree_sitter_tsx(void);
const TSLanguage *tree_sitter_go(void);
const TSLanguage *tree_sitter_rust(void);
const TSLanguage *tree_sitter_html(void);
const TSLanguage *tree_sitter_css(void);
const TSLanguage *tree_sitter_scss(void);
const TSLanguage *tree_sitter_dart(void);
const TSLanguage *tree_sitter_php(void);
const TSLanguage *tree_sitter_ruby(void);
const TSLanguage *tree_sitter_swift(void);
const TSLanguage *tree_sitter_sql(void);
const TSLanguage *tree_sitter_bash(void);
const TSLanguage *tree_sitter_yaml(void);
const TSLanguage *tree_sitter_toml(void);
const TSLanguage *tree_sitter_markdown(void);
const TSLanguage *tree_sitter_lua(void);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_codeeditor_app_syntax_treesitter_NativeGrammarBridge_getLanguage(
    JNIEnv *env, jclass, jstring grammarId) {
    if (grammarId == nullptr) return 0;
    const char *id = env->GetStringUTFChars(grammarId, nullptr);
    const TSLanguage *language = nullptr;
    if (id == nullptr) return 0;
    if      (strcmp(id, "javascript") == 0) language = tree_sitter_javascript();
    else if (strcmp(id, "typescript") == 0) language = tree_sitter_typescript();
    else if (strcmp(id, "tsx") == 0) language = tree_sitter_tsx();
    else if (strcmp(id, "go") == 0) language = tree_sitter_go();
    else if (strcmp(id, "rust") == 0) language = tree_sitter_rust();
    else if (strcmp(id, "html") == 0) language = tree_sitter_html();
    else if (strcmp(id, "css") == 0) language = tree_sitter_css();
    else if (strcmp(id, "scss") == 0) language = tree_sitter_scss();
    else if (strcmp(id, "dart") == 0) language = tree_sitter_dart();
    else if (strcmp(id, "php") == 0) language = tree_sitter_php();
    else if (strcmp(id, "ruby") == 0) language = tree_sitter_ruby();
    else if (strcmp(id, "swift") == 0) language = tree_sitter_swift();
    else if (strcmp(id, "sql") == 0) language = tree_sitter_sql();
    else if (strcmp(id, "bash") == 0) language = tree_sitter_bash();
    else if (strcmp(id, "yaml") == 0) language = tree_sitter_yaml();
    else if (strcmp(id, "toml") == 0) language = tree_sitter_toml();
    else if (strcmp(id, "markdown") == 0) language = tree_sitter_markdown();
    else if (strcmp(id, "lua") == 0) language = tree_sitter_lua();
    env->ReleaseStringUTFChars(grammarId, id);
    return reinterpret_cast<jlong>(language);
}
