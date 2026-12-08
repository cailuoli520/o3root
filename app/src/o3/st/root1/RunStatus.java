package o3.st.root1;

/**
 * Single source of truth for the status card and the warning banner.
 *
 * <p>Views are only written by {@link Main#renderStatus()}; probe, lifecycle
 * and payload callbacks update this model instead of touching TextViews
 * directly. That keeps a late probe from erasing a firmware gate or a
 * UID-0 success written by the payload.</p>
 *
 * <p>Uses int tones instead of a nested enum because the bundled D8
 * (8.2.2-dev) crashes on enum class files produced by this JDK.</p>
 */
final class RunStatus {
    static final int NORMAL = 0;
    static final int MUTED = 1;
    static final int OK = 2;
    static final int WARN = 3;
    static final int BAD = 4;
    static final int ACCENT = 5;

    static final String DEFAULT_WARNING =
            "请先在 Shizuku 中通过无线调试以 shell 模式启动（无需电脑）";

    String shizuku = "未连接";
    int shizukuTone = BAD;
    String chain = "检测中…";
    int chainTone = MUTED;
    String selinux = "未知";
    int selinuxTone = MUTED;
    String companion = "伴生待检测";
    int companionTone = MUTED;
    String companionLoad = "";
    int companionLoadTone = MUTED;
    String companionParam = "";
    int companionParamTone = MUTED;
    String ksu = "检测中…";
    int ksuTone = MUTED;
    String phase = "初始化中…";
    int phaseTone = MUTED;
    String gate = "";
    int gateTone = MUTED;

    String warning = DEFAULT_WARNING;
    int warningTone = WARN;
    String warningOwner = "default";
    int warningPriority = 0;
    boolean shizukuConnected = false;

    synchronized void setShizuku(String text, int tone) {
        shizuku = text == null ? "" : text;
        shizukuTone = tone;
    }

    synchronized void setChain(String text, int tone) {
        chain = text == null ? "" : text;
        chainTone = tone;
    }

    synchronized void setSelinux(String text, int tone) {
        selinux = text == null ? "" : text;
        selinuxTone = tone;
    }

    synchronized void setCompanion(String text, int tone) {
        companion = text == null ? "" : text;
        companionTone = tone;
    }

    synchronized void setCompanionLoad(String text, int tone) {
        companionLoad = text == null ? "" : text;
        companionLoadTone = tone;
    }

    synchronized void setCompanionParam(String text, int tone) {
        companionParam = text == null ? "" : text;
        companionParamTone = tone;
    }

    synchronized void setKsu(String text, int tone) {
        ksu = text == null ? "" : text;
        ksuTone = tone;
    }

    synchronized void setPhase(String text, int tone) {
        phase = text == null ? "" : text;
        phaseTone = tone;
    }

    synchronized void setGate(String text, int tone) {
        gate = text == null ? "" : text;
        gateTone = tone;
    }

    synchronized void clearGate() {
        gate = "";
        gateTone = MUTED;
    }

    /** Only a warning with equal or higher priority may replace the current one. */
    synchronized void setWarning(String owner, int priority, String text, int tone) {
        if (priority < warningPriority) {
            return;
        }
        warningOwner = owner == null ? "unknown" : owner;
        warningPriority = priority;
        warning = text == null ? "" : text;
        warningTone = tone;
    }

    /** Clear only the caller's own warning; another owner's warning is retained. */
    synchronized void clearWarning(String owner) {
        if (owner != null && owner.equals(warningOwner)) {
            warningOwner = shizukuConnected ? "none" : "default";
            warningPriority = 0;
            warning = shizukuConnected ? "" : DEFAULT_WARNING;
            warningTone = shizukuConnected ? MUTED : WARN;
        }
    }

    /** Connected Shizuku makes the startup reminder obsolete. */
    synchronized void setShizukuConnected(boolean connected) {
        shizukuConnected = connected;
        if (connected && "default".equals(warningOwner)) {
            warningOwner = "none";
            warningPriority = 0;
            warning = "";
            warningTone = MUTED;
        } else if (!connected && "none".equals(warningOwner)) {
            warningOwner = "default";
            warningPriority = 0;
            warning = DEFAULT_WARNING;
            warningTone = WARN;
        }
    }
}
