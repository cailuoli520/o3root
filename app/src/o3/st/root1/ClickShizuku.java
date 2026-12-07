package o3.st.root1;

import android.view.View;

/** Status-row shortcut to the Shizuku app (or its store page). */
public class ClickShizuku implements View.OnClickListener {
    private final Main main;

    public ClickShizuku(Main main) {
        this.main = main;
    }

    public void onClick(View v) {
        main.openShizuku();
    }
}
