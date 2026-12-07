package o3.st.root1;

import android.graphics.Insets;
import android.view.View;
import android.view.WindowInsets;

/** Named listener (no lambda) for the edge-to-edge root padding. */
final class RootInsetsListener implements View.OnApplyWindowInsetsListener {
    private final int left, top, right, bottom;

    RootInsetsListener(int left, int top, int right, int bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }

    @Override
    public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
        Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                | WindowInsets.Type.displayCutout());
        v.setPadding(left + bars.left, top + bars.top,
                right + bars.right, bottom + bars.bottom);
        return insets;
    }
}
