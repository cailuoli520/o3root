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
            "需要 Shizuku 以 shell 模式运行（无线调试启动，无需电脑）";

    String shizuku = "未连接";
    int shizukuTone = BAD;
    String chain = "检测中…";
    int chainTone = MUTED;
    String selinux = "未知";
    int selinuxTone = MUTED;
    String companion = "伴生待定";
    int companionTone = MUTED;
    String companionLoad = "";
    int companionLoadTone = MUTED;
    String companionParam = "";
    int companionParamTone = MUTED;
    String ksu = "检测中…";
    int ksuTone = MUTED;
    String phase = "就绪";
    int phaseTone = MUTED;
    String gate = "";
    int gateTone = MUTED;

    String warning = DEFAULT_WARNING;
    int warningTone = WARN;
    String warningOwner = "default";
    int warningPriority = 0;
    boolean shizukuConnected = false;

    /** Immutable-enough copy used to protect a live run from onCreate re-probing. */
    static final class Snapshot {
        String shizuku, chain, selinux, companion, companionLoad, companionParam;
        String ksu, phase, gate, warning, warningOwner;
        int shizukuTone, chainTone, selinuxTone, companionTone, companionLoadTone;
        int companionParamTone, ksuTone, phaseTone, gateTone, warningTone, warningPriority;
        boolean shizukuConnected;
    }

    Snapshot snapshot() {
        Snapshot s = new Snapshot();
        s.shizuku = shizuku; s.shizukuTone = shizukuTone;
        s.chain = chain; s.chainTone = chainTone;
        s.selinux = selinux; s.selinuxTone = selinuxTone;
        s.companion = companion; s.companionTone = companionTone;
        s.companionLoad = companionLoad; s.companionLoadTone = companionLoadTone;
        s.companionParam = companionParam; s.companionParamTone = companionParamTone;
        s.ksu = ksu; s.ksuTone = ksuTone;
        s.phase = phase; s.phaseTone = phaseTone;
        s.gate = gate; s.gateTone = gateTone;
        s.warning = warning; s.warningTone = warningTone;
        s.warningOwner = warningOwner; s.warningPriority = warningPriority;
        s.shizukuConnected = shizukuConnected;
        return s;
    }

    void restore(Snapshot s) {
        if (s == null) {
            return;
        }
        shizuku = s.shizuku; shizukuTone = s.shizukuTone;
        chain = s.chain; chainTone = s.chainTone;
        selinux = s.selinux; selinuxTone = s.selinuxTone;
        companion = s.companion; companionTone = s.companionTone;
        companionLoad = s.companionLoad; companionLoadTone = s.companionLoadTone;
        companionParam = s.companionParam; companionParamTone = s.companionParamTone;
        ksu = s.ksu; ksuTone = s.ksuTone;
        phase = s.phase; phaseTone = s.phaseTone;
        gate = s.gate; gateTone = s.gateTone;
        warning = s.warning; warningTone = s.warningTone;
        warningOwner = s.warningOwner; warningPriority = s.warningPriority;
        shizukuConnected = s.shizukuConnected;
    }

    void setShizuku(String text, int tone) {
        shizuku = text == null ? "" : text;
        shizukuTone = tone;
    }

    void setChain(String text, int tone) {
        chain = text == null ? "" : text;
        chainTone = tone;
    }

    void setSelinux(String text, int tone) {
        selinux = text == null ? "" : text;
        selinuxTone = tone;
    }

    void setCompanion(String text, int tone) {
        companion = text == null ? "" : text;
        companionTone = tone;
    }

    void setCompanionLoad(String text, int tone) {
        companionLoad = text == null ? "" : text;
        companionLoadTone = tone;
    }

    void setCompanionParam(String text, int tone) {
        companionParam = text == null ? "" : text;
        companionParamTone = tone;
    }

    void setKsu(String text, int tone) {
        ksu = text == null ? "" : text;
        ksuTone = tone;
    }

    void setPhase(String text, int tone) {
        phase = text == null ? "" : text;
        phaseTone = tone;
    }

    void setGate(String text, int tone) {
        gate = text == null ? "" : text;
        gateTone = tone;
    }

    void clearGate() {
        gate = "";
        gateTone = MUTED;
    }

    /** Only a warning with equal or higher priority may replace the current one. */
    void setWarning(String owner, int priority, String text, int tone) {
        if (priority < warningPriority) {
            return;
        }
        warningOwner = owner == null ? "unknown" : owner;
        warningPriority = priority;
        warning = text == null ? "" : text;
        warningTone = tone;
    }

    /** Clear only the caller's own warning; another owner's warning is retained. */
    void clearWarning(String owner) {
        if (owner != null && owner.equals(warningOwner)) {
            warningOwner = shizukuConnected ? "none" : "default";
            warningPriority = 0;
            warning = shizukuConnected ? "" : DEFAULT_WARNING;
            warningTone = shizukuConnected ? MUTED : WARN;
        }
    }

    /** Connected Shizuku makes the startup reminder obsolete. */
    void setShizukuConnected(boolean connected) {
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
