package o3.st.root1;

/**
 * Compatibility gate for the mainline SELinux status companion.
 *
 * <p>The LSPosed/access rewrite is verified on the yingtian OS4.0.21 kernel
 * below; lhasa is the same kernel build but has no independent device run.
 * Every other profile loads the companion with
 * {@code enable_lsp=0}: the v9 status-page and seqno behavior stays active,
 * and the module's own probe-registration fallback keeps it that way even if
 * a future kernel exposes the symbols but rejects the kprobes.</p>
 *
 * <p>Keep {@link #VERIFIED_KERNEL} in sync with {@code Main.EXPECT_KERNEL}.
 * The value is matched exactly; a different OEM build keeps the gate off.</p>
 */
final class CompanionPolicy {
    static final String VERIFIED_KERNEL =
            "6.18.21-android17-5-g805aa6adea19-abogki565292102-4k";
    static final String BASE_PARAMS = "min_uid=10000";

    private CompanionPolicy() {
    }

    static boolean isVerifiedProfile(String fingerprint, String kernel) {
        if (fingerprint == null || kernel == null) {
            return false;
        }
        boolean o3Device = fingerprint.contains("/yingtian/")
                || fingerprint.contains("/lhasa/");
        return o3Device && VERIFIED_KERNEL.equals(kernel);
    }

    static String params(String fingerprint, String kernel) {
        return BASE_PARAMS + " enable_lsp="
                + (isVerifiedProfile(fingerprint, kernel) ? "1" : "0");
    }

    static String describe(String fingerprint, String kernel) {
        if (!isVerifiedProfile(fingerprint, kernel)) {
            return "OFF（未验证机型/内核，保持 v9 状态页与 seqno 回退）";
        }
        if (fingerprint != null && fingerprint.contains("/lhasa/")) {
            return "ON（lhasa 同内核，未单独真机验证）";
        }
        return "ON（已验证 yingtian 内核）";
    }
}
