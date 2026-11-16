package o3.st.root1;

import android.view.MotionEvent;
import android.view.View;

public class LogTouchTracker implements View.OnTouchListener {
    private final Main main;

    public LogTouchTracker(Main main) {
        this.main = main;
    }

    public boolean onTouch(View v, MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            main.logTouch(true);
        } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            main.logTouch(false);
        }
        return false;
    }
}
