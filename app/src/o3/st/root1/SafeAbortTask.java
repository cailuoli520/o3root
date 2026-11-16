package o3.st.root1;

/** Posted by {@link Main#onLine} when the payload reports SAFE_ABORT. */
final class SafeAbortTask implements Runnable {
    private final Main main;

    SafeAbortTask(Main main) {
        this.main = main;
    }

    @Override
    public void run() {
        main.onSafeAbort();
    }
}
