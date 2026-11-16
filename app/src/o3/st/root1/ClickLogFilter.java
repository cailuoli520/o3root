package o3.st.root1;

import android.view.View;

/** Cycles the LogBox verbosity filter: all -> important -> key -> all. */
final class ClickLogFilter implements View.OnClickListener {
    private final Main main;

    ClickLogFilter(Main main) {
        this.main = main;
    }

    @Override
    public void onClick(View v) {
        main.cycleLogFilter();
    }
}
