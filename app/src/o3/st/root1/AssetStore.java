package o3.st.root1;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Main-thread-safe existence checks plus payload-thread-only byte reads.
 *
 * <p>Only names are kept in memory. The actual .ko/o3w blobs are read on the
 * payload worker after the user has started the run.</p>
 */
final class AssetStore {
    static final String SHADOW_KO = "o3ksu_shadow.ko";
    static final String COMPANION_KO = "o3selhide.ko";
    static final String WACOM_BIN = "o3w";
    static final String WACOM_FIXCRED = "fixcred.ko";
    static final String WACOM_FSFIX = "fsfix.ko";
    static final String WACOM_RELINK = "ksu_relink";

    private final Context context;
    private final List<String> entries;

    private AssetStore(Context context, List<String> entries) {
        this.context = context;
        this.entries = entries;
    }

    static AssetStore open(Context c) {
        Context app = c.getApplicationContext();
        List<String> names = new ArrayList<>();
        try {
            String[] list = app.getAssets().list("");
            if (list != null) {
                names.addAll(Arrays.asList(list));
            }
        } catch (Throwable ignored) {
        }
        return new AssetStore(app, names);
    }

    boolean has(String name) {
        return name != null && entries.contains(name);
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