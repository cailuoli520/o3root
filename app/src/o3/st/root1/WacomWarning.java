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
        m.setWacomChain(true);
        m.append("Wacom 链：已开启（CVE-2026-99491 实验链，保持生效直至手动关闭）");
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
