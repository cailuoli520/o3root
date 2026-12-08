package o3.st.root1;

import android.content.Context;
import android.content.SharedPreferences;

import java.io.File;
import java.io.FileInputStream;
import java.util.List;

/**
 * Process-level owner of the payload run: status, logs, writer and run flags.
 *
 * <p>An Activity may be destroyed while the payload is still running. The
 * runner therefore reports to this coordinator, not to the Activity. A new
 * Activity binds as a Listener and replays the stored log/status.</p>
 */
final class PayloadCoordinator implements PayloadSink {
    interface Listener {
        void onLine(String line, boolean statusChanged);

        void onExit(int code);
    }

    private static PayloadCoordinator instance;

    private final RunStatus status = new RunStatus();
    private final LogStore logs = new LogStore();
    private final LogWriter writer;
    private final Context appContext;
    private final Object lock = new Object();
    private volatile Listener listener;
    private volatile boolean running;
    private volatile boolean safeAbort;
    private volatile boolean rootOk;
    private volatile boolean ksuOk;
    private volatile boolean o1Shadow;
    private volatile boolean o1Profile;
    private volatile int logFilter;
    private volatile int lastExit = Integer.MIN_VALUE;
    private volatile String safeAbortBootId;
    private boolean startupClaimed;
    private String lastBinderSig;
    private String lastProbeSig;
    private String lastManagerSig;

    private PayloadCoordinator(Context context) {
        appContext = context;
        writer = new LogWriter(new File(context.getFilesDir(), "run.log"));
    }

    static synchronized PayloadCoordinator init(Context context) {
        if (instance == null) {
            instance = new PayloadCoordinator(context.getApplicationContext());
        }
        return instance;
    }

    RunStatus status() {
        return status;
    }

    LogStore logs() {
        return logs;
    }

    LogWriter writer() {
        return writer;
    }

    boolean running() {
        return running;
    }

    boolean safeAbort() {
        return safeAbort;
    }

    boolean rootOk() {
        return rootOk;
    }

    boolean ksuOk() {
        return ksuOk;
    }

    int lastExit() {
        return lastExit;
    }

    String safeAbortBootId() {
        return safeAbortBootId;
    }

    void setSafeAbortBootId(String id) {
        safeAbortBootId = id;
    }

    int logFilter() {
        return logFilter;
    }

    void setLogFilter(int f) {
        logFilter = f;
    }

    boolean acceptBinderSig(String sig) {
        synchronized (lock) {
            if (sig != null && sig.equals(lastBinderSig)) {
                return false;
            }
            lastBinderSig = sig;
            return true;
        }
    }

    boolean acceptProbeSig(String sig) {
        synchronized (lock) {
            if (sig != null && sig.equals(lastProbeSig)) {
                return false;
            }
            lastProbeSig = sig;
            return true;
        }
    }

    boolean acceptManagerSig(String sig) {
        synchronized (lock) {
            if (sig != null && sig.equals(lastManagerSig)) {
                return false;
            }
            lastManagerSig = sig;
            return true;
        }
    }

    void resetProbeDedupe() {
        synchronized (lock) {
            lastProbeSig = null;
            lastManagerSig = null;
        }
    }

    /** Atomically attach a listener and return the log snapshot it should replay. */
    List<String> bindAndSnapshot(Listener l) {
        synchronized (lock) {
            listener = l;
            return logs.lines();
        }
    }

    void unbind(Listener l) {
        synchronized (lock) {
            if (listener == l) {
                listener = null;
            }
        }
    }

    void record(String line) {
        if (line == null) {
            return;
        }
        synchronized (lock) {
            logs.append(line);
            writer.write(line);
        }
    }

    synchronized void start(PayloadRunner runner, boolean o1ShadowMode) {
        start(runner, o1ShadowMode, o1ShadowMode);
    }

    synchronized void start(PayloadRunner runner, boolean o1ShadowMode, boolean o1ProfileMode) {
        if (running) {
            return;
        }
        running = true;
        safeAbort = false;
        safeAbortBootId = null;
        rootOk = false;
        ksuOk = false;
        o1Shadow = o1ShadowMode;
        o1Profile = o1ProfileMode;
        lastExit = Integer.MIN_VALUE;
        resetProbeDedupe();
        status.setPhase("正在执行提权…", RunStatus.ACCENT);
        status.clearGate();
        new Thread(runner, "payload").start();
    }

    void clearSafeAbort() {
        synchronized (lock) {
            safeAbort = false;
            safeAbortBootId = null;
        }
    }

    /** True once the process has rendered its one-time startup banner. */
    synchronized boolean claimStartup() {
        if (startupClaimed) {
            return false;
        }
        startupClaimed = true;
        return true;
    }

    /** A run, a safe abort or a finished run is enough to preserve run state. */
    boolean hasRunState() {
        return running || safeAbort || rootOk || ksuOk || lastExit != Integer.MIN_VALUE;
    }

    String bootId() {
        try {
            FileInputStream in = new FileInputStream("/proc/sys/kernel/random/boot_id");
            byte[] b = new byte[64];
            int n = in.read(b);
            in.close();
            if (n > 0) {
                return new String(b, 0, n, "UTF-8").trim();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    @Override
    public void onLine(String line) {
        synchronized (lock) {
            logs.append(line);
            writer.write(line);
            boolean changed = updateFlags(line);
            Listener l = listener;
            if (l != null) {
                l.onLine(line, changed);
            }
        }
    }

    @Override
    public void onExit(int code) {
        running = false;
        lastExit = code;
        synchronized (lock) {
            Listener l = listener;
            if (l != null) {
                l.onExit(code);
            } else {
                logs.append("payload exit=" + code);
                writer.write("payload exit=" + code);
                updateExitStatus(code);
            }
        }
    }

    private boolean updateFlags(String line) {
        if (line == null) {
            return false;
        }
        boolean changed = false;
        if (line.indexOf("COMPANION_PARAM=") >= 0) {
            int cp = line.indexOf("COMPANION_PARAM=");
            String p = line.substring(cp + "COMPANION_PARAM=".length()).trim();
            status.setCompanionParam(p, RunStatus.MUTED);
            cacheCompanion(p, null);
            changed = true;
        }
        if (line.indexOf("COMPANION_MODULE_LIVE=") >= 0) {
            boolean live = line.indexOf("COMPANION_MODULE_LIVE=1") >= 0;
            status.setCompanionLoad(live ? "已加载" : "加载失败",
                    live ? RunStatus.OK : RunStatus.BAD);
            cacheCompanion(null, Boolean.valueOf(live));
            changed = true;
        }
        if (line.indexOf("COMPANION load rc=") >= 0) {
            boolean ok = line.indexOf("COMPANION load rc=0") >= 0;
            status.setCompanionLoad(ok ? "已加载" : "加载失败",
                    ok ? RunStatus.OK : RunStatus.BAD);
            cacheCompanion(null, Boolean.valueOf(ok));
            int pp = line.indexOf("param=");
            if (pp >= 0) {
                String p = line.substring(pp + "param=".length()).trim();
                if (p.length() > 0) {
                    status.setCompanionParam(p, RunStatus.MUTED);
                    cacheCompanion(p, null);
                }
            }
            changed = true;
        }
        if (line.indexOf("COMPANION open_err=") >= 0) {
            status.setCompanionLoad("加载失败", RunStatus.BAD);
            cacheCompanion(null, Boolean.FALSE);
            changed = true;
        }
        if (line.indexOf("UIDNOW uid=0") >= 0 || line.indexOf("WACOM_CHAIN rc=0") >= 0) {
            rootOk = true;
            if (!safeAbort) {
                status.setPhase("已获取 UID 0，加载模块中…", RunStatus.OK);
            }
            changed = true;
        }
        if (line.indexOf("WACOM_KSU_LIVE=1") >= 0
                || line.indexOf("AFTER_WACOM_KSU_LIVE=1") >= 0) {
            ksuOk = true;
            if (!o1Shadow) {
                status.setKsu("已加载", RunStatus.OK);
            }
            changed = true;
        }
        if (line.indexOf("KSU_MODULE LIVE") >= 0 && !o1Shadow) {
            ksuOk = true;
            status.setKsu("已加载", RunStatus.OK);
            changed = true;
        }
        if (line.indexOf("O3SHADOW_LOAD rc=-") >= 0
                || line.indexOf("O3SHADOW_ROLLBACK") >= 0) {
            ksuOk = false;
            status.setKsu("影子表未加载", RunStatus.WARN);
            changed = true;
        }
        if (line.indexOf("O3SHADOW_LOAD rc=0") >= 0) {
            ksuOk = true;
            status.setKsu("影子表已加载", RunStatus.OK);
            changed = true;
        }
        if (line.indexOf("KSU_PATCH_OK") >= 0 && !o1Shadow) {
            status.setKsu("正在重定位…", RunStatus.WARN);
            changed = true;
        }
        if (line.indexOf("Permissive") >= 0
                || line.indexOf("selinux enforce=0") >= 0) {
            status.setSelinux("Permissive", RunStatus.WARN);
            changed = true;
        }
        if (line.indexOf("SELINUX_RESTORE") >= 0 && line.indexOf("enforce=1") >= 0) {
            status.setSelinux("Enforcing", RunStatus.OK);
            changed = true;
        }
        if (line.indexOf("SAFE_ABORT reason=") >= 0) {
            safeAbort = true;
            running = false;
            rootOk = false;
            ksuOk = false;
            safeAbortBootId = bootId();
            status.setPhase("安全中止 · 需重启", RunStatus.BAD);
            status.setGate("安全中止 · 需重启", RunStatus.BAD);
            status.setKsu("未完成", RunStatus.BAD);
            status.setWarning("safeAbort", 90,
                    "安全中止：本次未捕获可验证内核页，已停在安全状态。"
                            + "请重启设备后再试；重启时可能出现一次系统异常重启，属于保护机制的预期表现。",
                    RunStatus.BAD);
            changed = true;
        }
        return changed;
    }

    private void updateExitStatus(int code) {
        if (safeAbort) {
            return;
        }
        if (ksuOk) {
            status.setKsu(o1Shadow ? "影子表已加载" : "已加载", RunStatus.OK);
            status.setPhase("已完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
        } else if (o1Profile && !o1Shadow && rootOk) {
            status.setKsu("O1 不加载", RunStatus.ACCENT);
            status.setPhase("已完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
        } else if (rootOk) {
            status.setPhase("已获取 UID 0，KSU 未加载", RunStatus.WARN);
            status.setKsu(o1Shadow ? "影子表未加载" : "未加载", RunStatus.WARN);
        } else {
            status.setPhase("未完成", RunStatus.BAD);
        }
    }

    private void cacheCompanion(String param, Boolean loaded) {
        String id = bootId();
        if (id == null || id.length() == 0) {
            return;
        }
        SharedPreferences.Editor e = appContext.getSharedPreferences("o3root", 0).edit();
        if (param != null) {
            e.putString("companion_actual_" + id, param);
        }
        if (loaded != null) {
            e.putString("companion_loaded_" + id, loaded.booleanValue() ? "1" : "0");
        }
        e.apply();
    }
}
