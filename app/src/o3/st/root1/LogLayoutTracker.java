package o3.st.root1;

import android.view.View;

public class LogLayoutTracker implements View.OnLayoutChangeListener {
    private final Main main;

    public LogLayoutTracker(Main main) {
        this.main = main;
    }

    public void onLayoutChange(View v, int l, int t, int r, int b,
                               int ol, int ot, int orb, int ob) {
        main.logLayoutChanged();
    }
}
