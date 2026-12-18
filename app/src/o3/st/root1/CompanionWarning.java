package o3.st.root1;

import android.content.DialogInterface;
import android.view.View;

class ClickLspMode implements View.OnClickListener {
    private final Main m;

    ClickLspMode(Main m) {
        this.m = m;
    }

    public void onClick(View v) {
        m.onLspModeClicked();
    }
}

class LspEnable implements DialogInterface.OnClickListener {
    private final Main m;

    LspEnable(Main m) {
        this.m = m;
    }

    public void onClick(DialogInterface d, int which) {
        m.setCompanionEnableLsp(true, true);
    }
}
