package o3.st.root1;

/**
 * O3 kernel allowlist and the root chain each kernel may use.
 *
 * <p>The legacy g805aa6adea19 kernel supports both the default CVE-2026-98260
 * chain and the experimental Wacom chain. The newer gc3cd730ba182 beta kernel
 * has the POSIX-timer fix that closes the default chain, but its Wacom/HID
 * code is still statically identical to the legacy kernel. Therefore the beta
 * kernel is Wacom-only: it must never fall through to the default chain.
 * On yingtian beta, Wacom is promoted as the default locked primary chain;
 * lhasa beta remains an unverified static candidate requiring explicit user
 * opt-in and an isolated preference key.</p>
 *
 * <p>Pure, exact-match policy (no Android dependencies) so it can be unit
 * tested on the host. O1 kernels are handled separately by O1Profile.</p>
 */
final class KernelPolicy {
    static final String LEGACY_O3_KERNEL =
            "6.18.21-android17-5-g805aa6adea19-abogki565292102-4k";
    static final String BETA_O3_KERNEL =
            "6.18.21-android17-5-gc3cd730ba182-abogki587179908-4k";

    static final String PREF_KEY_WACOM_LEGACY = "wacom_chain";
    static final String PREF_KEY_WACOM_BETA_UNVERIFIED = "wacom_chain_beta_unverified";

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
            return "beta O3: Wacom-only candidate";
        }
        return "unknown O3 kernel";
    }

    static boolean isYingtian(String fingerprint) {
        return fingerprint != null && fingerprint.contains("/yingtian/");
    }

    static boolean isLhasa(String fingerprint) {
        return fingerprint != null && fingerprint.contains("/lhasa/");
    }

    static boolean isO3Device(String fingerprint) {
        return isYingtian(fingerprint) || isLhasa(fingerprint);
    }

    static boolean isBetaO3Profile(String fingerprint, String kernel) {
        return isO3Device(fingerprint) && isBetaO3(kernel);
    }

    /** Only yingtian on the exact beta kernel is promoted as the default Wacom primary chain. */
    static boolean isPromotedBetaWacom(String fingerprint, String kernel) {
        return isYingtian(fingerprint) && isBetaO3(kernel);
    }

    /** lhasa beta remains an unverified static candidate requiring explicit user opt-in. */
    static boolean isUnverifiedBetaWacom(String fingerprint, String kernel) {
        return isLhasa(fingerprint) && isBetaO3(kernel);
    }

    static boolean defaultWacomEnabled(String fingerprint, String kernel) {
        return isPromotedBetaWacom(fingerprint, kernel);
    }

    static boolean canToggleWacom(String fingerprint, String kernel) {
        return isUnverifiedBetaWacom(fingerprint, kernel)
                || (isO3Device(fingerprint) && isLegacyO3(kernel));
    }

    static boolean effectiveWacomEnabled(String fingerprint, String kernel, boolean userPref) {
        if (isPromotedBetaWacom(fingerprint, kernel)) {
            return true;
        }
        if (isUnverifiedBetaWacom(fingerprint, kernel)) {
            return userPref;
        }
        if (isO3Device(fingerprint) && isLegacyO3(kernel)) {
            return userPref;
        }
        return false;
    }

    /**
     * Separate preference key per O3 generation so legacy wacom_chain never leaks
     * into lhasa beta. Promoted yingtian beta is locked on and uses no pref key.
     */
    static String wacomPrefKey(String fingerprint, String kernel) {
        if (isPromotedBetaWacom(fingerprint, kernel)) {
            return null;
        }
        if (isUnverifiedBetaWacom(fingerprint, kernel)) {
            return PREF_KEY_WACOM_BETA_UNVERIFIED;
        }
        if (isO3Device(fingerprint) && isLegacyO3(kernel)) {
            return PREF_KEY_WACOM_LEGACY;
        }
        return null;
    }

    /**
     * Promoted yingtian beta returns false so the app pairs with a device-gated
     * verified=1 o3w payload without blanket-exporting O3W_ALLOW_UNVERIFIED=1;
     * lhasa beta returns true and still requires explicit unverified opt-in.
     */
    static boolean needsUnverifiedOptIn(String fingerprint, String kernel) {
        return isUnverifiedBetaWacom(fingerprint, kernel);
    }

    static String summary(String fingerprint, String kernel) {
        if (isPromotedBetaWacom(fingerprint, kernel)) {
            return "beta O3 (yingtian): promoted Wacom primary";
        }
        if (isUnverifiedBetaWacom(fingerprint, kernel)) {
            return "beta O3 (lhasa): Wacom-only unverified candidate";
        }
        if (isBetaO3(kernel)) {
            return "beta O3: unsupported device";
        }
        if (isLegacyO3(kernel)) {
            return "legacy O3: default+Wacom";
        }
        return "unknown O3 kernel";
    }
}
