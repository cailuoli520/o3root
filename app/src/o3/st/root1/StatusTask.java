package o3.st.root1;

public class StatusTask implements Runnable {
    private final Main main;
    private final int what;
    private final String value;

    public StatusTask(Main main, int what) {
        this(main, what, null);
    }

    public StatusTask(Main main, int what, String value) {
        this.main = main;
        this.what = what;
        this.value = value;
    }

    public void run() {
        main.statusNow(what, value);
    }
}
