package o3.st.root1;

/**
 * O1 (XRING) profile policy in one place.
 *
 * <p>The O1 flow differs from the yingtian/lhasa flow in its entry gate, its
 * kernel constants and its KSU load strategy (shadow syscall table).  Keeping
 * the device/kernel matching here lets {@link Main} stay a UI state machine and
 * gives the payload-side policy a single place to mirror.
 *
 * <p>Rules (static analysis, 2026-11):
 * <ul>
 *   <li>Device codenames: dijun / jinghu / violin.</li>
 *   <li>Analysed kernels: the legacy OS4.0.0.x build and the current
 *       OS4.0.5.0 / OS4.0.6.0 build.  Only these may enable shadow mode.</li>
 *   <li>Any other {@code 6.18.21-android17...-4k} kernel on an O1 codename is
 *       accepted in relaxed mode: no KernelSU, rootd only.</li>
 * </ul>
 */
final class O1Profile {
    static final String[] DEVICES = {"dijun", "jinghu", "violin"};

    /* Index 0 is the legacy OS4.0.0.x build; index 1 is the current one.
       The payload selects the matching selinux_state constant from
       uname().release, so both builds stay supported. */
    static final String[] KERNELS = {
            "6.18.21-android17-5-g1d099fcb35e0-abogki538445360-4k",
            "6.18.21-android17-5-g284297031c53-abogki553682993-4k",
    };

    static final String LEGACY_KERNEL = KERNELS[0];
    static final String CURRENT_KERNEL = KERNELS[1];

    /** O1 current kernel: wacom chain profile skeleton (P0 offsets pending). */
    static final String WACOM_KERNEL = CURRENT_KERNEL;

    /** True when the wacom chain skeleton may be offered for this kernel. */
    static boolean supportsWacom(String kernelVersion) {
        return CURRENT_KERNEL.equals(kernelVersion);
    }

    private O1Profile() {
    }

    /** @return the O1 codename found in the full fingerprint, or null. */
    static String detectDevice(String fingerprint) {
        if (fingerprint == null) {
            return null;
        }
        for (String dev : DEVICES) {
            if (fingerprint.contains("/" + dev + "/")) {
                return dev;
            }
        }
        return null;
    }

    /** A kernel build that was statically analysed (shadow mode allowed). */
    static boolean isAnalysedKernel(String kernelVersion) {
        if (kernelVersion == null) {
            return false;
        }
        for (String k : KERNELS) {
            if (k.equals(kernelVersion)) {
                return true;
            }
        }
        return false;
    }

    /** Any 6.18.21 android17 4K O1-series kernel (relaxed mode candidate). */
    static boolean isSeries(String kernelVersion) {
        return kernelVersion != null
                && kernelVersion.startsWith("6.18.21-android17")
                && kernelVersion.endsWith("-4k");
    }

    /** Gate pass: an O1 codename plus an analysed or same-series kernel. */
    static boolean isGatePass(String fingerprint, String kernelVersion) {
        return detectDevice(fingerprint) != null
                && (isAnalysedKernel(kernelVersion) || isSeries(kernelVersion));
    }
}
