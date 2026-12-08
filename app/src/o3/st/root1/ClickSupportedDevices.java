package o3.st.root1;

import android.view.View;

/** Opens the supported devices breakdown dialog from the header compatibility chip. */
public class ClickSupportedDevices implements View.OnClickListener {
    private final Main main;

    public ClickSupportedDevices(Main main) {
        this.main = main;
    }

    public void onClick(View v) {
        main.showSupportedDevicesDialog();
    }
}
