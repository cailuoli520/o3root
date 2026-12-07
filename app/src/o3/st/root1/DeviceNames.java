package o3.st.root1;

import android.os.Build;

/**
 * User-facing device labels.
 *
 * <p>The gate policy lives in {@link O1Profile}; this class only maps a build
 * codename to the marketing name shown in the header, so a supported device
 * never shows a bare model code like "M367FC".
 */
final class DeviceNames {
    private DeviceNames() {
    }

    static String codename() {
        String d = Build.DEVICE;
        return d == null || d.isEmpty() ? "?" : d;
    }

    private static boolean isO1(String codename) {
        for (String dev : O1Profile.DEVICES) {
            if (dev.equals(codename)) {
                return true;
            }
        }
        return false;
    }

    /** Marketing name for analysed codenames, otherwise manufacturer + model. */
    static String marketing() {
        String d = codename();
        if ("yingtian".equals(d)) {
            return "Xiaomi Pad 9 Pro Max";
        }
        if ("lhasa".equals(d)) {
            return "Xiaomi 18 Fold";
        }
        if ("jinghu".equals(d)) {
            return "Xiaomi Pad 7 Ultra";
        }
        if ("dijun".equals(d)) {
            return "Xiaomi 15S Pro";
        }
        if ("violin".equals(d)) {
            return "Xiaomi Pad 7S Pro";
        }
        if (isO1(d)) {
            return "Xiaomi O1 设备";
        }
        String m = Build.MANUFACTURER == null ? "" : Build.MANUFACTURER.trim();
        if (!m.isEmpty()) {
            m = Character.toUpperCase(m.charAt(0)) + m.substring(1);
        }
        String model = Build.MODEL == null ? "?" : Build.MODEL;
        return m.isEmpty() ? model : m + " " + model;
    }

    /** "Xiaomi Pad 9 Pro Max · yingtian · Android 17" */
    static String line() {
        return marketing() + " · " + codename() + " · Android " + Build.VERSION.RELEASE;
    }

    /** One line that names the whole supported range instead of one model. */
    static String supported() {
        return "适配机型：O3：Pad 9 Pro Max（yingtian）/ 18 Fold（lhasa） ·   O1：Pad 7 Ultra（jinghu）/ 15S Pro（dijun）/ Pad 7S Pro（violin）";
    }
}
