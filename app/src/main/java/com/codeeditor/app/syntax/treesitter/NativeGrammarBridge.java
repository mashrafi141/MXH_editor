package com.codeeditor.app.syntax.treesitter;

/** JNI access to upstream Tree-sitter language descriptors compiled into libmxh_grammars.so. */
public final class NativeGrammarBridge {
    static {
        System.loadLibrary("mxh_grammars");
    }

    private NativeGrammarBridge() { }

    public static native long getLanguage(String grammarId);
}
