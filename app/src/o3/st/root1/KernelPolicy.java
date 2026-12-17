package o3.st.root1;

/**
 * O3 kernel allowlist and the root chain each kernel may use.
 *
 * <p>The legacy g805aa6adea19 kernel supports both the default CVE-2026-98260
 * chain and the experimental Wacom chain. The newer gc3cd730ba182 beta kernel
 * has the POSIX-timer fix that closes the default chain, but its Wacom/HID
 * code is still statically identical to the legacy kernel. Therefore the beta
 * kernel is Wacom-only: it must never fall through to the default chain.</p>
 *
 * <p>Pure, exact-match policy (no Android dependencies) so it can be unit
 * tested on the host. O1 kernels are handled separately by O1Profile.</p>
 */
final class KernelPolicy {
    static final String LEGACY_O3_KERNEL =
            "6.18.21-android17-5-g805aa6adea19-abogki565292102-4k";
    static final String BETA_O3_KERNEL =
            "6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k";

    static final int KERNEL_UNKNOWN = 0;
    static final int KERNEL_LEGACY_O3 = 1;
    static final int KERNEL_BETA_O3 = 2;

    private KernelPolicy() {
    }

    static int classify(String kernel) {
        if (LEGACY_O3_KERNEL.equals(kernel)) {
            return KERNEL_LEGACY_O3;
        }
        if (BETA_O3_KERNEL.equals(kernel)) {
            return KERNEL_BETA_O3;
        }
        return KERNEL_UNKNOWN;
    }

    static boolean isLegacyO3(String kernel) {
        return classify(kernel) == KERNEL_LEGACY_O3;
    }

    static boolean isBetaO3(String kernel) {
        return classify(kernel) == KERNEL_BETA_O3;
    }

    /** Only the legacy kernel may use CVE-2026-98260. */
    static boolean allowsDefault(String kernel) {
        return isLegacyO3(kernel);
    }

    /** Both known O3 kernels may only run the experimental Wacom chain when selected. */
    static boolean allowsWacom(String kernel) {
        int k = classify(kernel);
        return k == KERNEL_LEGACY_O3 || k == KERNEL_BETA_O3;
    }

    /** Beta candidate must use Wacom and must never silently fall back to default. */
    static boolean requiresWacom(String kernel) {
        return isBetaO3(kernel);
    }

    /** Beta is an unverified candidate: payload needs explicit O3W_ALLOW_UNVERIFIED opt-in. */
    static boolean needsUnverifiedOptIn(String kernel) {
        return isBetaO3(kernel);
    }

    static String summary(String kernel) {
        int k = classify(kernel);
        if (k == KERNEL_LEGACY_O3) {
            return "legacy O3: default+Wacom";
        }
        if (k == KERNEL_BETA_O3) {
            return "beta O3: Wacom-only static candidate";
        }
        return "unknown O3 kernel";
    }
}
