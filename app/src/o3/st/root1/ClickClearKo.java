package o3.st.root1;

import android.view.View;

/** Explicit clear control next to the .ko picker; long-press stays as a shortcut. */
public class ClickClearKo implements View.OnClickListener {
    private final Main main;

    public ClickClearKo(Main main) {
        this.main = main;
    }

    public void onClick(View v) {
        main.clearKoFromLongPress();
    }
}
