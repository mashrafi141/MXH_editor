package com.codeeditor.app.syntax.treesitter;

/** JNI access to upstream Tree-sitter language descriptors compiled into libmxh_grammars.so. */
public final class NativeGrammarBridge {
    private static final boolean LOADED;

    static {
        boolean ok;
        try {
            System.loadLibrary("mxh_grammars");
            ok = true;
        } catch (UnsatisfiedLinkError ignored) {
            ok = false;
        }
        LOADED = ok;
    }

    private NativeGrammarBridge() { }

    public static boolean isLoaded() {
        return LOADED;
    }

    public static native long getLanguage(String grammarId);
}
