package o3.st.root1;

/**
 * Compatibility gate and user opt-in policy for the mainline SELinux status
 * companion ({@code o3selhide.ko}).
 *
 * <p>The LSPosed/access rewrite ({@code enable_lsp=1}) defaults to ON only on
 * the legacy verified O3 kernel ({@link KernelPolicy#LEGACY_O3_KERNEL},
 * yingtian verified; lhasa shares the kernel build without an independent
 * device run). On the beta O3 candidate kernel ({@link KernelPolicy#BETA_O3_KERNEL}),
 * {@code enable_lsp} defaults to safe OFF and requires an explicit user toggle
 * (yingtian beta had a local full-feature run; lhasa beta remains unverified).
 * Every other device/kernel (including O1 and unknown builds) keeps
 * {@code enable_lsp=0} regardless of user preference.</p>
 *
 * <p>With {@code enable_lsp=1}, the companion also normalizes live-policy
 * security.selinux setxattr probes for {@code ksu}/{@code ksu_file} and
 * {@code lsposed_file}; ksu labels are normalized even when the switch is OFF.
 * Duck Build 1200 reports the socket contexts as unrecognized with this hook.
 * Maple v3.6.0 can still emit its separate SELinux modification (side-channel)
 * suspicious finding, so do not claim full CLEAN.</p>
 *
 * <p>Keep {@link #VERIFIED_KERNEL} in sync with {@code Main.EXPECT_KERNEL}.
 * Pure exact-match policy (no Android dependencies) for host unit tests.</p>
 */
final class CompanionPolicy {
    static final String VERIFIED_KERNEL = KernelPolicy.LEGACY_O3_KERNEL;
    static final String BASE_PARAMS = "min_uid=10000";
    static final String PREF_KEY_LEGACY = "companion_enable_lsp_legacy";
    static final String PREF_KEY_BETA = "companion_enable_lsp_beta";

    private CompanionPolicy() {
    }

    private static boolean isO3Device(String fingerprint) {
        return fingerprint != null
                && (fingerprint.contains("/yingtian/") || fingerprint.contains("/lhasa/"));
    }

    static boolean isVerifiedProfile(String fingerprint, String kernel) {
        return isO3Device(fingerprint) && VERIFIED_KERNEL.equals(kernel);
    }

    static boolean isBetaO3Profile(String fingerprint, String kernel) {
        return isO3Device(fingerprint) && KernelPolicy.isBetaO3(kernel);
    }

    /** Only O3 legacy and O3 beta profiles expose the user enable_lsp switch. */
    static boolean supportsLspToggle(String fingerprint, String kernel) {
        return isVerifiedProfile(fingerprint, kernel) || isBetaO3Profile(fingerprint, kernel);
    }

    /** Legacy verified O3 defaults ON; beta O3 and all other profiles default safe OFF. */
    static boolean defaultEnableLsp(String fingerprint, String kernel) {
        return isVerifiedProfile(fingerprint, kernel);
    }

    /** Separate pref keys per kernel generation so legacy ON never leaks into beta OFF. */
    static String prefKey(String kernel) {
        if (KernelPolicy.isLegacyO3(kernel)) {
            return PREF_KEY_LEGACY;
        }
        if (KernelPolicy.isBetaO3(kernel)) {
            return PREF_KEY_BETA;
        }
        return null;
    }

    static boolean effectiveEnableLsp(String fingerprint, String kernel, boolean userEnabled) {
        return supportsLspToggle(fingerprint, kernel) && userEnabled;
    }

    static String params(String fingerprint, String kernel) {
        return params(fingerprint, kernel, defaultEnableLsp(fingerprint, kernel));
    }

    static String params(String fingerprint, String kernel, boolean userEnabled) {
        return BASE_PARAMS + " enable_lsp="
                + (effectiveEnableLsp(fingerprint, kernel, userEnabled) ? "1" : "0");
    }

    static String describe(String fingerprint, String kernel) {
        return describe(fingerprint, kernel, defaultEnableLsp(fingerprint, kernel));
    }

    static String describe(String fingerprint, String kernel, boolean userEnabled) {
        if (!supportsLspToggle(fingerprint, kernel)) {
            return "OFF（未验证机型/内核，保持 v9 状态页与 seqno 回退）";
        }
        boolean lhasa = fingerprint != null && fingerprint.contains("/lhasa/");
        if (isBetaO3Profile(fingerprint, kernel)) {
            if (!userEnabled) {
                return "OFF（beta 候选默认关闭，保持 v9 状态页与 seqno 回退；ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）";
            }
            if (lhasa) {
                return "ON（用户手动开启；lhasa beta 未真机验证；Netlink 标签已隐藏，仍可能被侧信道标可疑）";
            }
            return "ON（用户手动开启；yingtian beta 已本地实测；Netlink 标签已隐藏，仍可能被侧信道标可疑）";
        }
        if (!userEnabled) {
            return "OFF（用户已手动关闭，保持 v9 状态页与 seqno 回退；ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）";
        }
        if (lhasa) {
            return "ON（lhasa 同内核默认开启，未单独真机验证；Netlink 标签已隐藏，仍可能被侧信道标可疑）";
        }
        return "ON（已验证 yingtian 内核默认开启；Netlink 标签已隐藏，仍可能被侧信道标可疑）";
    }
}
