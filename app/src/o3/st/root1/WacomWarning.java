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
        m.append("Wacom 链: 已开启（实验性；本次运行生效）");
    }
}
