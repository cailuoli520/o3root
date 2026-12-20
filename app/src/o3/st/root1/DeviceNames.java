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

    /** Concise single-line range shown in the header; full list opens on tap. */
    static String supported() {
        return supportedShort();
    }

    static String supportedShort() {
        return "适配范围：O3（yingtian / lhasa）· O1（实验性）";
    }

    static String supportedDetail() {
        return "O3 主力机型（CVE-2026-98260 默认链 / CVE-2026-99491 Wacom 链 + 伴生隐藏）：\n"
                + "• Xiaomi Pad 9 Pro Max（yingtian）— 旧 O3 默认链与 Wacom 链均已真机验证；beta 内核默认启用 Wacom 主链\n"
                + "• Xiaomi 18 Fold（lhasa）— 与 yingtian 同一内核镜像（未单独真机验证）\n\n"
                + "O1 实验性机型（dijun / jinghu / violin）：\n"
                + "• Xiaomi Pad 7 Ultra（jinghu）— 社区实测通过（影子表 / skip-KSU）\n"
                + "• Xiaomi 15S Pro（dijun）/ Xiaomi Pad 7S Pro（violin）— 同系列门禁放行（未真机验证）\n\n"
                + "O3 正式内核（默认链 + Wacom 可选链）：\n" + Main.EXPECT_KERNEL
                + "\n\nO3 beta 内核（默认链已禁用，仅 CVE-2026-99491 Wacom 链）：\n"
                + KernelPolicy.BETA_O3_KERNEL + "\n"
                + "• yingtian beta — Wacom 主链默认启用（含已知非致命 cred 窗口 Oops；伴生 LSPosed 隐藏默认关闭，可按需开启）\n"
                + "• lhasa beta — 未验证静态候选，需手动开启开关（未单独真机验证）";
    }

    static String friendlyFork(String fork) {
        if ("tiann".equals(fork)) {
            return "KernelSU";
        }
        if ("next".equals(fork)) {
            return "KernelSU-Next";
        }
        if ("sukisu-nova".equals(fork)) {
            return "SukiSU-Nova";
        }
        if ("sukisu".equals(fork)) {
            return "SukiSU-Ultra";
        }
        return fork == null || fork.isEmpty() ? "未知" : fork;
    }
}
