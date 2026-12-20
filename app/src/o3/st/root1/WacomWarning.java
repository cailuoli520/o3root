package o3.st.root1;

import android.content.DialogInterface;
import android.view.View;

class ClickWacomMode implements View.OnClickListener {
    private final Main m;

    ClickWacomMode(Main m) {
        this.m = m;
    }

    public void onClick(View v) {
        m.onWacomModeClicked();
    }
}

class WacomEnable implements DialogInterface.OnClickListener {
    private final Main m;

    WacomEnable(Main m) {
        this.m = m;
    }

    public void onClick(DialogInterface d, int which) {
        m.confirmWacomEnable();
    }
}

class WacomO1Check implements android.widget.CompoundButton.OnCheckedChangeListener {
    private final android.widget.Button next;

    WacomO1Check(android.widget.Button next) {
        this.next = next;
    }

    public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
        if (next != null) {
            next.setEnabled(isChecked);
        }
    }
}
