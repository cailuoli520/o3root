package o3.st.root1;

import java.io.File;

public class DiagnosticsTask implements Runnable {
    private final Main main;
    private final String meta;
    private final String memoryLog;

    public DiagnosticsTask(Main main, String meta, String memoryLog) {
        this.main = main;
        this.meta = meta;
        this.memoryLog = memoryLog;
    }

    public void run() {
        try {
            String text = main.buildDiagnostics(meta, memoryLog);
            File f = main.writeDiagnostics(text);
            main.postDiagDone(f);
        } catch (Throwable t) {
            main.append("诊断包失败: " + t);
        }
    }
}
