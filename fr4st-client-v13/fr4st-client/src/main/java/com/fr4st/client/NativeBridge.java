package com.fr4st.client;

/**
 * Optional, explicitly loaded native extension.
 * Set -Dfr4st.native.path to an absolute path to Fr4stNative.dll.
 * This does not inject into or modify another process.
 */
public final class NativeBridge {
    private static boolean loaded;
    private static String buildInfo = "Native extension not loaded";

    private NativeBridge() {}

    public static void initialize() {
        String path = System.getProperty("fr4st.native.path", "").trim();
        if (path.isEmpty()) return;
        try {
            System.load(path);
            buildInfo = nativeBuildInfo();
            loaded = true;
        } catch (LinkageError | SecurityException | IllegalArgumentException ex) {
            buildInfo = "Native extension unavailable: " + ex.getClass().getSimpleName();
        }
    }

    public static boolean isLoaded() {
        return loaded;
    }

    public static String buildInfo() {
        return buildInfo;
    }

    private static native String nativeBuildInfo();
}
