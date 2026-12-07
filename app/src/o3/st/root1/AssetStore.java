package o3.st.root1;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;

/**
 * Main-thread-safe existence checks plus payload-thread-only byte reads.
 *
 * <p>Only existence flags are kept in memory. The actual .ko/o3w blobs are read on the
 * payload worker after the user has started the run.</p>
 */
final class AssetStore {
    static final String SHADOW_KO = "o3ksu_shadow.ko";
    static final String COMPANION_KO = "o3selhide.ko";
    static final String WACOM_BIN = "o3w";
    static final String WACOM_FIXCRED = "fixcred.ko";
    static final String WACOM_FSFIX = "fsfix.ko";
    static final String WACOM_RELINK = "ksu_relink";

    private static final String[] KNOWN = {
            SHADOW_KO, COMPANION_KO, WACOM_BIN, WACOM_FIXCRED, WACOM_FSFIX, WACOM_RELINK
    };

    private final Context context;
    private final boolean[] present;

    private AssetStore(Context context, boolean[] present) {
        this.context = context;
        this.present = present;
    }

    static AssetStore open(Context c) {
        Context app = c.getApplicationContext();
        boolean[] present = new boolean[KNOWN.length];
        for (int i = 0; i < KNOWN.length; i++) {
            present[i] = probe(app, KNOWN[i]);
        }
        return new AssetStore(app, present);
    }

    /**
     * Probe by opening the fixed asset instead of enumerating the asset root.
     * Incremental installs (IncrementalFS / APK v4) and some ROMs return an
     * empty {@code list("")} even though the individual assets open fine.
     */
    private static boolean probe(Context app, String name) {
        try {
            InputStream in = app.getAssets().open(name);
            in.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    boolean has(String name) {
        for (int i = 0; i < KNOWN.length; i++) {
            if (KNOWN[i].equals(name)) {
                return present[i];
            }
        }
        return false;
    }

    boolean hasWacom() {
        return has(WACOM_BIN) && has(WACOM_FIXCRED) && has(WACOM_FSFIX) && has(WACOM_RELINK);
    }

    /** Reads one asset; call from the payload worker, never from onCreate. */
    byte[] read(String name) {
        if (!has(name)) {
            return null;
        }
        try {
            InputStream in = context.getAssets().open(name);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                bos.write(b, 0, n);
            }
            in.close();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }
}
