package o3.st.root1;

/** Posted after a payload line so the UI renders the coordinator's latest state. */
final class RefreshTask implements Runnable {
    private final Main main;

    RefreshTask(Main main) {
        this.main = main;
    }

    @Override
    public void run() {
        main.refreshStatus();
    }
}
