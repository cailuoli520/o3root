package o3.st.root1;

import java.io.File;

public class DiagDone implements Runnable {
    private final Main main;
    private final File file;

    public DiagDone(Main main, File file) {
        this.main = main;
        this.file = file;
    }

    public void run() {
        main.diagDone(file);
    }
}
