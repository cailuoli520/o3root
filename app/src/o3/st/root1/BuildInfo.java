package o3.st.root1;

/**
 * Build variant constants. This tracked copy is the stable release shape
 * (console compiled out). The beta build generates an override under
 * build/gen and excludes this file from javac; see app/build.sh.
 */
final class BuildInfo {
    static final boolean CONSOLE = false;
    /* true when the O1 shadow syscall-table flow is compiled into this build
       (the stable APK ships it). The flow still requires a known O1 kernel and
       explicit user consent, and falls back to the rootd-only profile when the
       shadow shim cannot be loaded. */
    static final boolean O1_SHADOW = true;
    static final String VERSION = "3.3.7.1";
}
