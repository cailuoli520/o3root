package o3.st.root1;

public class PermProbe implements Runnable {
    private final Main main;

    public PermProbe(Main main) {
        this.main = main;
    }

    public void run() {
        String out = PayloadRunner.runShellSync(StateProbe.probeCommand());
        main.probeNow(out);
        // Permission is granted by the user, but starting the payload is a
        // separate, explicit action. Only refresh the status here.
    }
}
