package o3.st.root1;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;

/** Owns the persisted custom-.ko payload and its small metadata sidecar. */
final class CustomKoStore {
    static final String KO_FILE = "custom-ko.ko";
    static final String KO_META = "custom-ko.meta";

    static final class Stored {
        final byte[] data;
        final String label;
        final boolean forced;
        final File file;
        final String error;

        Stored(byte[] data, String label, boolean forced, File file, String error) {
            this.data = data;
            this.label = label;
            this.forced = forced;
            this.file = file;
            this.error = error;
        }
    }

    private CustomKoStore() {
    }

    static File file(Context c) {
        File dir = c.getExternalFilesDir(null);
        return dir == null ? null : new File(dir, KO_FILE);
    }

    static File meta(Context c) {
        File dir = c.getExternalFilesDir(null);
        return dir == null ? null : new File(dir, KO_META);
    }

    /** Returns null when no custom module is stored; error is non-null on a bad entry. */
    static Stored load(Context c) {
        File f = file(c);
        if (f == null || !f.exists()) {
            return null;
        }
        long len = f.length();
        if (len <= 0 || len > CustomKo.MAX_BYTES) {
            return new Stored(null, null, false, f, "上次选择的文件已失效，已清除");
        }
        boolean forced = false;
        String label = "custom.ko";
        try {
            File m = meta(c);
            if (m != null && m.exists()) {
                BufferedReader r = new BufferedReader(
                        new InputStreamReader(new FileInputStream(m), "UTF-8"));
                String l1 = r.readLine();
                String l2 = r.readLine();
                r.close();
                forced = "1".equals(l1 == null ? "" : l1.trim());
                if (l2 != null && l2.trim().length() > 0) {
                    label = l2.trim();
                }
            }
        } catch (Throwable ignored) {
        }
        byte[] data = new byte[(int) len];
        try {
            FileInputStream in = new FileInputStream(f);
            int off = 0;
            while (off < data.length) {
                int n = in.read(data, off, data.length - off);
                if (n <= 0) {
                    break;
                }
                off += n;
            }
            in.close();
            if (off != data.length) {
                data = null;
            }
        } catch (Throwable t) {
            data = null;
        }
        if (data == null) {
            return new Stored(null, label, forced, f, "上次选择的文件读取失败，已清除");
        }
        return new Stored(data, label, forced, f, null);
    }

    /** Persists data and metadata; returns the external path, or null on failure. */
    static String persist(Context c, byte[] data, String label, boolean forced) {
        try {
            File f = file(c);
            File m = meta(c);
            if (f == null || m == null) {
                return null;
            }
            FileOutputStream out = new FileOutputStream(f);
            out.write(data);
            out.close();
            OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(m), "UTF-8");
            w.write((forced ? "1" : "0") + "\n"
                    + (label == null || label.length() == 0 ? "custom.ko" : label) + "\n");
            w.close();
            return f.getAbsolutePath();
        } catch (Throwable t) {
            return null;
        }
    }

    static void delete(Context c) {
        try {
            File f = file(c);
            if (f != null && f.exists()) {
                f.delete();
            }
            File m = meta(c);
            if (m != null && m.exists()) {
                m.delete();
            }
        } catch (Throwable ignored) {
        }
    }
}