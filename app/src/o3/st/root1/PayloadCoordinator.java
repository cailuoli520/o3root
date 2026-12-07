package o3.st.root1;

import android.content.Context;

import java.io.File;

/**
 * Process-level owner of the payload run: status, logs, writer and run flags.
 *
 * <p>An Activity may be destroyed while the payload is still running. The
 * runner therefore reports to this coordinator, not to the Activity. A new
 * Activity binds as a Listener and replays the stored log/status.</p>
 */
final class PayloadCoordinator implements PayloadSink {
    interface Listener {
        void onLine(String line);

        void onExit(int code);
    }

    private static PayloadCoordinator instance;

    private final RunStatus status = new RunStatus();
    private final LogStore logs = new LogStore();
    private final LogWriter writer;
    private volatile Listener listener;
    private volatile boolean running;
    private volatile boolean safeAbort;
    private volatile boolean rootOk;
    private volatile boolean ksuOk;
    private volatile boolean o1Shadow;
    private volatile int lastExit = Integer.MIN_VALUE;
    private volatile String safeAbortBootId;

    private PayloadCoordinator(Context context) {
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

    void bind(Listener l) {
        listener = l;
    }

    void unbind(Listener l) {
        if (listener == l) {
            listener = null;
        }
    }

    void record(String line) {
        if (line == null) {
            return;
        }
        logs.append(line);
        writer.write(line);
    }

    synchronized void start(PayloadRunner runner, boolean o1ShadowMode) {
        if (running) {
            return;
        }
        running = true;
        safeAbort = false;
        safeAbortBootId = null;
        rootOk = false;
        ksuOk = false;
        o1Shadow = o1ShadowMode;
        new Thread(runner, "payload").start();
    }

    void clearSafeAbort() {
        safeAbort = false;
        safeAbortBootId = null;
    }

    @Override
    public void onLine(String line) {
        record(line);
        updateFlags(line);
        Listener l = listener;
        if (l != null) {
            l.onLine(line);
        }
    }

    @Override
    public void onExit(int code) {
        running = false;
        lastExit = code;
        Listener l = listener;
        if (l != null) {
            l.onExit(code);
        } else {
            record("payload exit=" + code);
        }
    }

    private void updateFlags(String line) {
        if (line.indexOf("UIDNOW uid=0") >= 0 || line.indexOf("WACOM_CHAIN rc=0") >= 0) {
            rootOk = true;
        }
        if (line.indexOf("WACOM_KSU_LIVE=1") >= 0
                || line.indexOf("AFTER_WACOM_KSU_LIVE=1") >= 0) {
            ksuOk = true;
        }
        if (line.indexOf("KSU_MODULE LIVE") >= 0 && !o1Shadow) {
            ksuOk = true;
        }
        if (line.indexOf("O3SHADOW_LOAD rc=-") >= 0
                || line.indexOf("O3SHADOW_ROLLBACK") >= 0) {
            ksuOk = false;
        }
        if (line.indexOf("SAFE_ABORT reason=") >= 0) {
            safeAbort = true;
            running = false;
            rootOk = false;
            ksuOk = false;
        }
    }
}
