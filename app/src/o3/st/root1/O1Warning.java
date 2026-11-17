package o3.st.root1;

import android.content.DialogInterface;
import android.widget.Button;
import android.widget.CompoundButton;

/** Two-step confirmation shown before any payload run on an O1 device. */
class O1WarnNext implements DialogInterface.OnClickListener {
    private final Main main;

    O1WarnNext(Main main) {
        this.main = main;
    }

    public void onClick(DialogInterface d, int which) {
        main.showO1Checkbox();
    }
}

class O1WarnCheck implements CompoundButton.OnCheckedChangeListener {
    private final Button button;

    O1WarnCheck(Button button) {
        this.button = button;
    }

    public void onCheckedChanged(CompoundButton b, boolean checked) {
        button.setEnabled(checked);
    }
}

class O1WarnStart implements DialogInterface.OnClickListener {
    private final Main main;

    O1WarnStart(Main main) {
        this.main = main;
    }

    public void onClick(DialogInterface d, int which) {
        main.startAfterO1Warning();
    }
}

/** Cycles the O1 mode between traditional (tiann) and adaptive (detected fork). */
class ClickO1Mode implements android.view.View.OnClickListener {
    private final Main main;

    ClickO1Mode(Main main) {
        this.main = main;
    }

    public void onClick(android.view.View v) {
        main.onO1ModeClicked();
    }
}

/** Enables the positive button once the adaptive-mode checkbox is ticked. */
class O1AdaptiveCheck implements CompoundButton.OnCheckedChangeListener {
    private final Button button;

    O1AdaptiveCheck(Button button) {
        this.button = button;
    }

    public void onCheckedChanged(CompoundButton b, boolean checked) {
        button.setEnabled(checked);
    }
}

class O1AdaptiveStart implements DialogInterface.OnClickListener {
    private final Main main;

    O1AdaptiveStart(Main main) {
        this.main = main;
    }

    public void onClick(DialogInterface d, int which) {
        main.startAfterAdaptiveWarning();
    }
}

/** Adopts the O1 custom LKM after its compatibility report was shown. */
class O1KoAdopt implements DialogInterface.OnClickListener {
    private final Main main;

    O1KoAdopt(Main main) {
        this.main = main;
    }

    public void onClick(DialogInterface d, int which) {
        main.adoptO1Ko();
    }
}

class O1KoClear implements DialogInterface.OnClickListener {
    private final Main main;

    O1KoClear(Main main) {
        this.main = main;
    }

    public void onClick(DialogInterface d, int which) {
        main.clearO1Ko();
    }
}
