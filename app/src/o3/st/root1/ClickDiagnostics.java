package o3.st.root1;

import android.view.View;

public class ClickDiagnostics implements View.OnClickListener {
    private final Main main;

    public ClickDiagnostics(Main main) {
        this.main = main;
    }

    public void onClick(View v) {
        main.exportDiagnostics();
    }
}
