package o3.st.root1;

import android.view.View;

public class LogScrollTracker implements View.OnScrollChangeListener {
    private final Main main;

    public LogScrollTracker(Main main) {
        this.main = main;
    }

    public void onScrollChange(View v, int sx, int sy, int ox, int oy) {
        main.logScrolled();
    }
}
