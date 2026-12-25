package o3.st.root1;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.SpannableString;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import rikka.shizuku.Shizuku;

public class Main extends Activity implements PayloadSink, PayloadCoordinator.Listener {

    // palette, filled by applyPalette() from the current system night mode
    private int BG, CARD, CARD_EDGE, TEXT, MUTED, ACCENT, WARN, LOG, OK, BAD;
    private int DEV, LOG_BG, LOG_EDGE, BTN_TEXT;
    private int DIVIDER, CHIP_BG, CHIP_EDGE, WARN_BG, WARN_EDGE, BAD_BG, BAD_EDGE;

    private LinearLayout rootView;
    private LinearLayout cardView;
    private LinearLayout optionsCard;
    private TextView titleView, subView, devView, kernelView, warnView, logTitleView;
    private boolean binderAlive;
    private boolean shizukuPerm;
    private boolean shizukuNonShell;
    private boolean installingMgr;
    private boolean lastNight;
    private boolean lastWide;
    private boolean lastCentered;

    private TextView tvShizuku;
    private TextView tvChain;
    private TextView tvSelinux;
    private TextView tvKsu;
    private TextView tvPhase;
    private TextView logView;
    private ScrollView logScroll;
    private Button btn;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private PayloadCoordinator coordinator;
    private boolean autoFollowLog = true;
    private boolean userTouchingLog;
    private boolean programmaticScroll;
    private int logFilter;
    private TextView logFilterView;
    private TextView copyView;
    private TextView exportView;
    private TextView diagView;
    private String payloadPath;
    private TextView koTitleView;
    private TextView koView;
    private TextView koPickView;
    private TextView clearKoView;
    private byte[] customKoBytes;
    private String customKoLabel;
    private String customKoExtPath;
    private KoResult customKoCheck;
    private boolean customKoForced;
    private volatile boolean running;
    private volatile boolean safeAbort;
    private String safeAbortBootId;
    private volatile boolean rootOk;
    private volatile boolean ksuOk;
    private boolean rootdAlive;
    private String runBootId;
    private boolean fwOk;
    private boolean mgrOk;
    private String mgrFork;
    private String mgrPkg;
    private boolean o1Profile;
    private boolean o1Confirmed;
    private String o1DevName;
    private boolean o1Exact;
    private boolean o1Shadow;
    private boolean o1ShadowActive;
    private boolean o1Adaptive;
    private RunStatus status;
    private AssetStore assets;
    private int o1ShadowUid;
    private boolean wacomChain;
    private LinearLayout o1ModeRow;
    private View o1ModeDivider;
    private TextView o1ModeTitleView;
    private TextView o1ModeView;
    private TextView o1ModeBadgeView;
    private LinearLayout wacomRow;
    private View wacomDivider;
    private TextView wacomTitleView;
    private TextView wacomModeView;
    private Switch wacomSwitch;
    private boolean companionEnableLsp;
    private LinearLayout lspRow;
    private View lspDivider;
    private TextView lspTitleView;
    private TextView lspModeView;
    private Switch lspSwitch;
    private O1LkmValidator o1KoCheck;
    private boolean firmwareLog = true;
    private final ArrayList<View> dividers = new ArrayList<>();
    private final ArrayList<TextView> chipViews = new ArrayList<>();

    static final String EXPECT_FP =
            "Xiaomi/yingtian/yingtian:17/CP2A.260605.016/OS4.0.16.0.XBMCNXM:user/release-keys";
    static final String EXPECT_KERNEL = KernelPolicy.LEGACY_O3_KERNEL;
    /* O1 (XRING) device/kernel matching lives in O1Profile. */
    static final String WARN_DEFAULT = RunStatus.DEFAULT_WARNING;

    private static final int REQ_KO = 1002;
    static final String PREFS = "o3root";

    private static WeakReference<Main> INSTANCE = new WeakReference<>(null);
    private BindListener bindListener;
    private PermListener permListener;

    private static String curFp() {
        return Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
    }

    private static String curKv() {
        return System.getProperty("os.version", "");
    }

    private boolean isPromotedBetaWacom() {
        return KernelPolicy.isPromotedBetaWacom(curFp(), curKv());
    }

    private boolean isUnverifiedBetaWacom() {
        return KernelPolicy.isUnverifiedBetaWacom(curFp(), curKv());
    }

    static Main instance() {
        return INSTANCE.get();
    }

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        INSTANCE = new WeakReference<>(this);
        coordinator = PayloadCoordinator.init(this);
        status = coordinator.status();
        logFilter = coordinator.logFilter();
        payloadPath = getApplicationInfo().nativeLibraryDir + "/libo3p.so";
        applyPalette();
        lastNight = isNight();
        setContentView(buildUi());
        applyWindowTheme();
        List<String> snapshot = coordinator.bindAndSnapshot(this);
        boolean firstStart = coordinator.claimStartup();
        replayCoordinator(snapshot);
        if (firstStart) {
            append("Oxygen Root v" + BuildInfo.VERSION);
            append("payload=" + payloadPath);
        }
        assets = AssetStore.open(this);
        if (BuildInfo.O1_SHADOW) {
            if (!assets.has(AssetStore.SHADOW_KO)) {
                o1Shadow = false;
                if (firstStart) {
                    append("组件缺失：O1 影子垫片缺失，已回退 O1 skip-KSU 模式");
                }
            } else {
                o1Shadow = true;
                if (firstStart) {
                    append("组件就绪：O1 影子垫片");
                }
            }
        }
        if (!assets.has(AssetStore.COMPANION_KO)) {
            if (firstStart) {
                append("组件缺失：伴生隐藏模块（o3selhide），SELinux 状态伪装不可用");
            }
        } else {
            if (firstStart) {
                append("组件就绪：伴生隐藏模块（o3selhide）");
            }
        }
        String initFp = curFp();
        String initKv = curKv();
        if (KernelPolicy.isPromotedBetaWacom(initFp, initKv)) {
            wacomChain = true;
        } else if (KernelPolicy.isUnverifiedBetaWacom(initFp, initKv)) {
            wacomChain = getSharedPreferences(PREFS, 0)
                    .getBoolean(KernelPolicy.PREF_KEY_WACOM_BETA_UNVERIFIED, false);
        } else if (KernelPolicy.isBetaO3(initKv)) {
            wacomChain = false;
        } else {
            wacomChain = getSharedPreferences(PREFS, 0)
                    .getBoolean(KernelPolicy.PREF_KEY_WACOM_LEGACY, false);
        }
        if (firstStart && assets.hasWacom()) {
            append(KernelPolicy.isPromotedBetaWacom(initFp, initKv)
                    ? "组件就绪：CVE-2026-99491 · Wacom 主链（o3w）"
                    : "组件就绪：CVE-2026-99491 · Wacom 链（o3w）");
        }
        String lspKey = CompanionPolicy.prefKey(initKv);
        boolean lspDef = CompanionPolicy.defaultEnableLsp(Build.FINGERPRINT, initKv);
        companionEnableLsp = lspKey != null
                && CompanionPolicy.supportsLspToggle(Build.FINGERPRINT, initKv)
                && getSharedPreferences(PREFS, 0).getBoolean(lspKey, lspDef);
        o1Adaptive = getSharedPreferences(PREFS, 0).getBoolean("o1_adaptive", false);
        restoreCustomKo();
        boolean preserveRunStatus = coordinator.hasRunState();
        firmwareLog = firstStart;
        checkFirmware(preserveRunStatus);
        firmwareLog = true;
        updateWacomModeView();
        updateLspModeView();
        updateKoView();
        bindListener = new BindListener(this);
        permListener = new PermListener(this);
        Shizuku.addBinderReceivedListenerSticky(bindListener);
        Shizuku.addBinderDeadListener(bindListener);
        Shizuku.addRequestPermissionResultListener(permListener);
        if (!Shizuku.pingBinder()) {
            uiBinder(false);
        }
        if (!preserveRunStatus) {
            String cachedParam = getSharedPreferences(PREFS, 0)
                    .getString("companion_actual_" + readBootId(), "");
            if (cachedParam.length() > 0) {
                status.setCompanionParam(cachedParam, RunStatus.MUTED);
            }
            String cachedLoad = getSharedPreferences(PREFS, 0)
                    .getString("companion_loaded_" + readBootId(), "");
            if ("1".equals(cachedLoad)) {
                status.setCompanionLoad("已加载", RunStatus.OK);
            } else if ("0".equals(cachedLoad)) {
                status.setCompanionLoad("加载失败", RunStatus.BAD);
            }
        }
        renderStatus();
        applyButton();
    }

    /** Reattach a recreated Activity to the still-running coordinator. */
    private void replayCoordinator(List<String> snapshot) {
        running = coordinator.running();
        safeAbort = coordinator.safeAbort();
        rootOk = coordinator.rootOk();
        ksuOk = coordinator.ksuOk();
        safeAbortBootId = coordinator.safeAbortBootId();
        if (logView != null) {
            for (String line : snapshot) {
                if (logLevel(line) >= logFilter) {
                    appendToView(line);
                }
            }
        }
        applyButton();
    }

    protected void onResume() {
        super.onResume();
        if (autoFollowLog) {
            logView.post(new ScrollBottom(this));
        }
        if (!running) {
            adoptManager(detectManager());
            probeState();
        }
        if (safeAbort) {
            safeAbortBootId = coordinator.safeAbortBootId();
            String id = readBootId();
            if (id != null && safeAbortBootId != null && !id.equals(safeAbortBootId)) {
                safeAbort = false;
                safeAbortBootId = null;
                coordinator.clearSafeAbort();
                append("重启后已清除安全中止状态");
                status.clearWarning("safeAbort");
                status.clearGate();
                status.setPhase("就绪", RunStatus.MUTED);
                renderStatus();
                applyButton();
            }
        }
    }

    protected void onDestroy() {
        if (bindListener != null) {
            Shizuku.removeBinderReceivedListener(bindListener);
            Shizuku.removeBinderDeadListener(bindListener);
            bindListener = null;
        }
        if (permListener != null) {
            Shizuku.removeRequestPermissionResultListener(permListener);
            permListener = null;
        }
        if (INSTANCE.get() == this) {
            INSTANCE.clear();
        }
        coordinator.unbind(this);
        ui.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private boolean isNight() {
        int m = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        return m == Configuration.UI_MODE_NIGHT_YES;
    }

    private TextView supView;
    private final ArrayList<TextView> mutedLabels = new ArrayList<>();

    private void applyPalette() {
        if (isNight()) {
            /* liquid-oxygen (LOX) palette: deep navy surfaces, ice-blue accents, emerald status OK */
            BG = 0xFF060B12; CARD = 0xFF0C1620; CARD_EDGE = 0xFF1C3040;
            TEXT = 0xFFE8F6FF; MUTED = 0xFF8FB0C4; DEV = 0xFF7B9EB3;
            ACCENT = 0xFF3DB8FF; WARN = 0xFFFFC857;
            LOG = 0xFFC2E2F2; LOG_BG = 0xFF08121B; LOG_EDGE = 0xFF18303F;
            BTN_TEXT = 0xFF03141E; OK = 0xFF34D399; BAD = 0xFFFF7A8E;
            DIVIDER = 0xFF162836; CHIP_BG = 0xFF112230; CHIP_EDGE = 0xFF213C50;
            WARN_BG = 0xFF1F1A0D; WARN_EDGE = 0xFF5A4315;
            BAD_BG = 0xFF231116; BAD_EDGE = 0xFF5E2430;
        } else {
            /* liquid-oxygen (LOX) palette, light variant */
            BG = 0xFFF2FAFF; CARD = 0xFFFFFFFF; CARD_EDGE = 0xFFD3E7F4;
            TEXT = 0xFF0A1B26; MUTED = 0xFF47616F; DEV = 0xFF54707F;
            ACCENT = 0xFF0B7FC4; WARN = 0xFFB45309;
            LOG = 0xFF22394A; LOG_BG = 0xFFF6FBFE; LOG_EDGE = 0xFFD3E7F4;
            BTN_TEXT = 0xFFFFFFFF; OK = 0xFF0F8A5F; BAD = 0xFFC0392B;
            DIVIDER = 0xFFE5F1F8; CHIP_BG = 0xFFECF6FC; CHIP_EDGE = 0xFFC4E0F2;
            WARN_BG = 0xFFFFF8EB; WARN_EDGE = 0xFFF3D19E;
            BAD_BG = 0xFFFFF1F0; BAD_EDGE = 0xFFF5B7B1;
        }
    }

    private AlertDialog.Builder dialogBuilder() {
        int theme = isNight()
                ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert;
        return new AlertDialog.Builder(this, theme);
    }

    private void applyWindowTheme() {
        Window w = getWindow();
        w.setStatusBarColor(BG);
        w.setNavigationBarColor(BG);
        int flags = isNight() ? 0
                : (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        w.getDecorView().setSystemUiVisibility(flags);
    }

    private void restyle() {
        if (rootView == null) {
            return;
        }
        rootView.setBackgroundColor(BG);
        cardView.setBackground(roundStroked(CARD, 14, CARD_EDGE));
        if (optionsCard != null) {
            optionsCard.setBackground(roundStroked(CARD, 14, CARD_EDGE));
        }
        titleView.setTextColor(TEXT);
        subView.setTextColor(ACCENT);
        subView.setBackground(roundStroked(CHIP_BG, 10, CHIP_EDGE));
        devView.setTextColor(DEV);
        if (kernelView != null) {
            kernelView.setTextColor(MUTED);
        }
        logTitleView.setTextColor(TEXT);
        logScroll.setBackground(roundStroked(LOG_BG, 12, LOG_EDGE));
        logView.setTextColor(LOG);
        if (supView != null) {
            supView.setTextColor(ACCENT);
        }
        for (TextView ml : mutedLabels) {
            ml.setTextColor(MUTED);
        }
        for (View dv : dividers) {
            dv.setBackgroundColor(DIVIDER);
        }
        for (TextView chip : chipViews) {
            chip.setBackground(roundStroked(CHIP_BG, 8, CHIP_EDGE));
            chip.setTextColor(ACCENT);
        }
        if (koTitleView != null) {
            koTitleView.setTextColor(TEXT);
        }
        if (o1ModeTitleView != null) {
            o1ModeTitleView.setTextColor(TEXT);
        }
        if (wacomTitleView != null) {
            wacomTitleView.setTextColor(TEXT);
        }
        if (lspTitleView != null) {
            lspTitleView.setTextColor(TEXT);
        }
        if (logView != null && !coordinator.logs().isEmpty()) {
            rebuildLogView();
        }
        if (koView != null) {
            updateKoView();
        }
        updateKoPickView();
        if (clearKoView != null) {
            clearKoView.setBackground(roundStroked(WARN_BG, 8, WARN_EDGE));
            clearKoView.setTextColor(WARN);
        }
        updateO1ModeView();
        updateWacomModeView();
        updateLspModeView();
        renderStatus();
        applyButton();
        applyWindowTheme();
        if (binderAlive && !running) {
            probeState();
        }
    }

    public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        if (isWideLayout() != lastWide || isCenteredPortrait() != lastCentered) {
            recreate();
            return;
        }
        boolean night = (cfg.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (night == lastNight) {
            return;
        }
        lastNight = night;
        applyPalette();
        restyle();
        append("theme -> " + (night ? "dark" : "light") + " (system uiMode)");
    }

    private int dp(int v) {
        float d = getResources().getDisplayMetrics().density;
        return (int) (v * d + 0.5f);
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        return g;
    }

    private GradientDrawable roundStroked(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = round(color, radiusDp);
        g.setStroke(dp(1), strokeColor);
        return g;
    }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(Typeface.DEFAULT_BOLD);
        }
        return t;
    }

    private View divider() {
        View v = new View(this);
        v.setBackgroundColor(DIVIDER);
        dividers.add(v);
        return v;
    }

    private TextView chip(String label, View.OnClickListener click) {
        TextView t = text(label, 11, ACCENT, false);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(36));
        t.setPadding(dp(10), 0, dp(10), 0);
        t.setBackground(roundStroked(CHIP_BG, 8, CHIP_EDGE));
        t.setOnClickListener(click);
        chipViews.add(t);
        return t;
    }

    private LinearLayout statusRow(String label, TextView value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        TextView l = text(label, 13, MUTED, false);
        mutedLabels.add(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.addView(l, lp);
        value.setTextSize(13);
        value.setTextColor(TEXT);
        value.setGravity(Gravity.END);
        value.setPadding(dp(12), 0, 0, 0);
        row.addView(value, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return row;
    }

    private int toneColor(int tone) {
        return toneColorFor(tone);
    }

    private int toneColorFor(int tone) {
        return tone == RunStatus.NORMAL ? TEXT
                : (tone == RunStatus.OK ? OK
                : (tone == RunStatus.WARN ? WARN
                : (tone == RunStatus.BAD ? BAD
                : (tone == RunStatus.ACCENT ? ACCENT : MUTED))));
    }

    /** Chain row is configuration, not a probe result. */
    private void updateChainStatus() {
        String fp = curFp();
        String kv = curKv();
        if (o1ShadowActive) {
            String mode = o1Adaptive ? "自适应" : "传统 tiann";
            status.setChain("O1 影子表 · " + mode,
                    o1Adaptive ? RunStatus.WARN : RunStatus.ACCENT);
        } else if (o1Profile) {
            status.setChain("O1 rootd（不加载 LKM）", RunStatus.ACCENT);
        } else if (KernelPolicy.isPromotedBetaWacom(fp, kv)) {
            if (assets != null && !assets.hasWacom()) {
                status.setChain("CVE-2026-99491 · Wacom 资产缺失", RunStatus.BAD);
            } else {
                status.setChain("CVE-2026-99491 · Wacom 主链", RunStatus.ACCENT);
            }
        } else if (KernelPolicy.isUnverifiedBetaWacom(fp, kv)) {
            if (wacomChain) {
                status.setChain("CVE-2026-99491 · Wacom 候选链（未验证）", RunStatus.WARN);
            } else {
                status.setChain("CVE-2026-98260 · 此内核已禁用", RunStatus.WARN);
            }
        } else if (KernelPolicy.isBetaO3(kv)) {
            status.setChain("CVE-2026-98260 · 此内核已禁用", RunStatus.BAD);
        } else if (wacomChain) {
            status.setChain("CVE-2026-99491 · Wacom 实验链", RunStatus.WARN);
        } else {
            status.setChain("CVE-2026-98260 · 默认链", RunStatus.MUTED);
        }
    }

    private void updateCompanionGate() {
        String fp = Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        boolean eff = CompanionPolicy.effectiveEnableLsp(fp, kv, companionEnableLsp);
        String label;
        if (!CompanionPolicy.supportsLspToggle(fp, kv)) {
            label = "伴生隐藏关（受限）";
        } else if (CompanionPolicy.isBetaO3Profile(fp, kv)) {
            label = eff ? "伴生隐藏开（手动）" : "伴生隐藏关（默认）";
        } else {
            label = eff ? "伴生隐藏开（默认）" : "伴生隐藏关（手动）";
        }
        status.setCompanion(label, RunStatus.MUTED);
    }

    /** Keep the subtitle pill concise and honest about the active chain. */
    private void updateSubtitle() {
        if (subView == null) {
            return;
        }
        String fp = curFp();
        String kv = curKv();
        String chain;
        boolean warnPill = false;
        if (o1ShadowActive) {
            chain = "O1 影子表";
            warnPill = o1Adaptive;
        } else if (o1Profile) {
            chain = "O1 rootd";
        } else if (KernelPolicy.isPromotedBetaWacom(fp, kv)) {
            chain = "99491 主链";
            warnPill = (assets != null && !assets.hasWacom());
        } else if (KernelPolicy.isUnverifiedBetaWacom(fp, kv)) {
            chain = wacomChain ? "99491 候选" : "仅 99491 链";
            warnPill = true;
        } else if (KernelPolicy.isBetaO3(kv)) {
            chain = "仅 99491 链";
            warnPill = true;
        } else if (wacomChain) {
            chain = "99491 实验";
            warnPill = true;
        } else {
            chain = "98260 默认";
        }
        subView.setText("v" + BuildInfo.VERSION + " · " + chain);
        if (warnPill) {
            subView.setTextColor(WARN);
            subView.setBackground(roundStroked(WARN_BG, 10, WARN_EDGE));
        } else {
            subView.setTextColor(ACCENT);
            subView.setBackground(roundStroked(CHIP_BG, 10, CHIP_EDGE));
        }
    }

    /** The only method allowed to write the status card and warning banner. */
    void renderStatus() {
        if (tvShizuku == null || tvChain == null || tvSelinux == null
                || tvKsu == null || tvPhase == null || warnView == null) {
            return;
        }
        updateChainStatus();
        updateSubtitle();
        String shizukuText;
        int shizukuTone;
        String chainText;
        int chainTone;
        String selinuxText;
        int selinuxTone;
        String companionText;
        String companionLoadText;
        int companionLoadTone;
        String companionParamText;
        String ksuText;
        int ksuTone;
        String phaseText;
        int phaseTone;
        String warningText;
        int warningTone;
        synchronized (status) {
            shizukuText = status.shizuku;
            shizukuTone = status.shizukuTone;
            chainText = status.chain;
            chainTone = status.chainTone;
            selinuxText = status.selinux;
            selinuxTone = status.selinuxTone;
            companionText = status.companion;
            companionLoadText = status.companionLoad;
            companionLoadTone = status.companionLoadTone;
            companionParamText = status.companionParam;
            ksuText = status.ksu;
            ksuTone = status.ksuTone;
            boolean hasGate = status.gate != null && status.gate.length() > 0;
            phaseText = hasGate ? status.gate : status.phase;
            phaseTone = hasGate ? status.gateTone : status.phaseTone;
            warningText = status.warning;
            warningTone = status.warningTone;
        }

        tvShizuku.setText(shizukuText);
        tvShizuku.setTextColor(toneColor(shizukuTone));
        tvChain.setText(chainText);
        tvChain.setTextColor(toneColor(chainTone));

        SpannableStringBuilder sel = new SpannableStringBuilder();
        int start = sel.length();
        sel.append(selinuxText);
        sel.setSpan(new ForegroundColorSpan(toneColor(selinuxTone)),
                start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        start = sel.length();
        sel.append(" · ");
        sel.setSpan(new ForegroundColorSpan(MUTED),
                start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (companionLoadText != null && companionLoadText.length() > 0) {
            start = sel.length();
            sel.append("伴生").append(companionLoadText);
            sel.setSpan(new ForegroundColorSpan(toneColor(companionLoadTone)),
                    start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        } else {
            start = sel.length();
            sel.append(companionText);
            sel.setSpan(new ForegroundColorSpan(MUTED),
                    start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        if (companionParamText != null && companionParamText.length() > 0) {
            start = sel.length();
            sel.append("\n参数：").append(companionParamText);
            sel.setSpan(new ForegroundColorSpan(MUTED),
                    start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            sel.setSpan(new RelativeSizeSpan(0.86f),
                    start, sel.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tvSelinux.setText(sel);

        String ksuDisplay = ksuText;
        if (o1Profile && !o1ShadowActive) {
            if (rootdAlive) {
                ksuDisplay = ksuText + " · rootd 运行中";
            }
        } else if (mgrOk && mgrFork != null) {
            ksuDisplay = ksuText + "（" + DeviceNames.friendlyFork(mgrFork) + "）";
        } else if (fwOk) {
            ksuDisplay = ksuText + "（未装管理器）";
        }
        tvKsu.setText(ksuDisplay);
        tvKsu.setTextColor(toneColor(ksuTone));

        tvPhase.setText(phaseText);
        tvPhase.setTextColor(toneColor(phaseTone));

        boolean hasWarning = warningText != null && warningText.length() > 0;
        warnView.setVisibility(hasWarning ? View.VISIBLE : View.GONE);
        if (hasWarning) {
            warnView.setText(warningText);
            warnView.setTextColor(toneColor(warningTone));
            int bg = warningTone == RunStatus.BAD ? BAD_BG
                    : (warningTone == RunStatus.WARN ? WARN_BG : CHIP_BG);
            int edge = warningTone == RunStatus.BAD ? BAD_EDGE
                    : (warningTone == RunStatus.WARN ? WARN_EDGE : CHIP_EDGE);
            warnView.setBackground(roundStroked(bg, 10, edge));
        }
    }

    private LinearLayout buildUi() {
        boolean wide = isWideLayout();
        boolean centered = isCenteredPortrait();
        lastWide = wide;
        lastCentered = centered;
        dividers.clear();
        chipViews.clear();
        mutedLabels.clear();

        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        applyRootInsets(root);

        /* Full-width compact header so left & right columns share a clean top baseline. */
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = text("Oxygen Root", 26, TEXT, true);
        titleView = title;
        titleRow.addView(title, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView sub = text("v" + BuildInfo.VERSION + " · 98260 默认", 11, ACCENT, false);
        subView = sub;
        sub.setPadding(dp(10), dp(4), dp(10), dp(4));
        sub.setBackground(roundStroked(CHIP_BG, 10, CHIP_EDGE));
        if (BuildInfo.CONSOLE) {
            sub.setOnLongClickListener(new ConsoleEntry(this));
        }
        titleRow.addView(sub);
        header.addView(titleRow);

        String dev = DeviceNames.line();
        TextView devv = text(dev, 11, DEV, false);
        devView = devv;
        devv.setPadding(0, dp(4), 0, 0);
        header.addView(devv);

        String kernelTxt = "内核：" + System.getProperty("os.version", "?");
        TextView kv = text(kernelTxt, 11, MUTED, false);
        kernelView = kv;
        kv.setPadding(0, dp(2), 0, 0);
        header.addView(kv);

        TextView sup = text(DeviceNames.supportedShort() + "  查看详情 ›", 11, ACCENT, false);
        supView = sup;
        sup.setGravity(Gravity.CENTER_VERTICAL);
        sup.setMinHeight(dp(28));
        sup.setPadding(0, dp(2), 0, dp(2));
        sup.setOnClickListener(new ClickSupportedDevices(this));
        header.addView(sup);

        root.addView(header);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        LinearLayout.LayoutParams contentLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        contentLp.topMargin = dp(10);
        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        LinearLayout right = new LinearLayout(this);
        right.setOrientation(LinearLayout.VERTICAL);

        LinearLayout card = new LinearLayout(this);
        cardView = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundStroked(CARD, 14, CARD_EDGE));
        card.setPadding(dp(14), dp(6), dp(14), dp(6));
        left.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tvShizuku = text("未连接", 13, BAD, false);
        tvChain = text("检测中…", 13, MUTED, false);
        tvSelinux = text("未知", 13, MUTED, false);
        tvKsu = text("检测中…", 13, MUTED, false);
        tvPhase = text("初始化中…", 13, MUTED, false);
        LinearLayout shizukuRow = statusRow("Shizuku", tvShizuku);
        shizukuRow.setOnClickListener(new ClickShizuku(this));
        card.addView(shizukuRow);
        card.addView(divider(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        card.addView(statusRow("内核链", tvChain));
        card.addView(divider(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        card.addView(statusRow("SELinux / 伴生", tvSelinux));
        card.addView(divider(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        card.addView(statusRow("KernelSU", tvKsu));
        card.addView(divider(), new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        card.addView(statusRow("当前状态", tvPhase));

        TextView warn = text(WARN_DEFAULT, 12, WARN, false);
        warnView = warn;
        warn.setPadding(dp(12), dp(9), dp(12), dp(9));
        warn.setBackground(roundStroked(WARN_BG, 10, WARN_EDGE));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wlp.topMargin = dp(10);
        left.addView(warn, wlp);

        btn = new Button(this);
        btn.setText("开始提权（UID 0）");
        btn.setTextSize(15);
        btn.setTextColor(BTN_TEXT);
        btn.setAllCaps(false);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackground(round(ACCENT, 12));
        btn.setEnabled(false);
        btn.setOnClickListener(new ClickStart(this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(50));
        blp.topMargin = dp(12);
        left.addView(btn, blp);

        LinearLayout optCard = new LinearLayout(this);
        optionsCard = optCard;
        optCard.setOrientation(LinearLayout.VERTICAL);
        optCard.setBackground(roundStroked(CARD, 14, CARD_EDGE));
        optCard.setPadding(dp(14), dp(4), dp(14), dp(4));
        LinearLayout.LayoutParams oclp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        oclp.topMargin = dp(12);
        left.addView(optCard, oclp);

        LinearLayout koRow = new LinearLayout(this);
        koRow.setOrientation(LinearLayout.HORIZONTAL);
        koRow.setGravity(Gravity.CENTER_VERTICAL);
        koRow.setPadding(0, dp(8), 0, dp(8));
        koRow.setMinimumHeight(dp(48));
        LinearLayout koTextCol = new LinearLayout(this);
        koTextCol.setOrientation(LinearLayout.VERTICAL);
        koTitleView = text("内核模块", 13, TEXT, false);
        koView = text("自适应（KSU / Next / SukiSU Ultra·Nova）", 11, MUTED, false);
        koView.setPadding(0, dp(2), dp(8), 0);
        koTextCol.addView(koTitleView);
        koTextCol.addView(koView);
        koRow.addView(koTextCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        koPickView = chip("选择 .ko", new ClickPickKo(this));
        koPickView.setMinHeight(dp(36));
        koRow.addView(koPickView);
        clearKoView = text("清除", 11, WARN, false);
        clearKoView.setGravity(Gravity.CENTER);
        clearKoView.setMinHeight(dp(36));
        clearKoView.setPadding(dp(10), 0, dp(10), 0);
        clearKoView.setBackground(roundStroked(WARN_BG, 8, WARN_EDGE));
        clearKoView.setVisibility(View.GONE);
        clearKoView.setOnClickListener(new ClickClearKo(this));
        LinearLayout.LayoutParams cklp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cklp.leftMargin = dp(6);
        koRow.addView(clearKoView, cklp);
        koRow.setOnLongClickListener(new LongClearKo(this));
        optCard.addView(koRow);

        o1ModeDivider = divider();
        o1ModeDivider.setVisibility(View.GONE);
        optCard.addView(o1ModeDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        o1ModeRow = new LinearLayout(this);
        o1ModeRow.setOrientation(LinearLayout.HORIZONTAL);
        o1ModeRow.setGravity(Gravity.CENTER_VERTICAL);
        o1ModeRow.setPadding(0, dp(8), 0, dp(8));
        o1ModeRow.setMinimumHeight(dp(48));
        o1ModeRow.setVisibility(View.GONE);
        o1ModeRow.setOnClickListener(new ClickO1Mode(this));
        LinearLayout o1TextCol = new LinearLayout(this);
        o1TextCol.setOrientation(LinearLayout.VERTICAL);
        o1ModeTitleView = text("O1 模块模式", 13, TEXT, false);
        o1ModeView = text("传统（tiann + 影子表）", 11, MUTED, false);
        o1ModeView.setPadding(0, dp(2), dp(8), 0);
        o1TextCol.addView(o1ModeTitleView);
        o1TextCol.addView(o1ModeView);
        o1ModeRow.addView(o1TextCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        o1ModeBadgeView = chip("切换", new ClickO1Mode(this));
        o1ModeRow.addView(o1ModeBadgeView);
        optCard.addView(o1ModeRow);

        wacomDivider = divider();
        optCard.addView(wacomDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        wacomRow = new LinearLayout(this);
        wacomRow.setOrientation(LinearLayout.HORIZONTAL);
        wacomRow.setGravity(Gravity.CENTER_VERTICAL);
        wacomRow.setPadding(0, dp(8), 0, dp(8));
        wacomRow.setMinimumHeight(dp(48));
        wacomRow.setOnClickListener(new ClickWacomMode(this));
        LinearLayout wacomTextCol = new LinearLayout(this);
        wacomTextCol.setOrientation(LinearLayout.VERTICAL);
        wacomTitleView = text("Wacom 实验链（CVE-2026-99491）", 13, TEXT, false);
        wacomModeView = text("已关闭（当前使用 CVE-2026-98260 默认链）", 11, MUTED, false);
        wacomModeView.setPadding(0, dp(2), dp(8), 0);
        wacomTextCol.addView(wacomTitleView);
        wacomTextCol.addView(wacomModeView);
        wacomRow.addView(wacomTextCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        wacomSwitch = new Switch(this);
        wacomSwitch.setClickable(false);
        wacomSwitch.setFocusable(false);
        wacomRow.addView(wacomSwitch);
        optCard.addView(wacomRow);

        lspDivider = divider();
        optCard.addView(lspDivider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));

        lspRow = new LinearLayout(this);
        lspRow.setOrientation(LinearLayout.HORIZONTAL);
        lspRow.setGravity(Gravity.CENTER_VERTICAL);
        lspRow.setPadding(0, dp(8), 0, dp(8));
        lspRow.setMinimumHeight(dp(48));
        lspRow.setOnClickListener(new ClickLspMode(this));
        LinearLayout lspTextCol = new LinearLayout(this);
        lspTextCol.setOrientation(LinearLayout.VERTICAL);
        lspTitleView = text("伴生 LSPosed / SELinux 隐藏", 13, TEXT, false);
        lspModeView = text("默认关闭（仅影响伴生参数 enable_lsp）", 11, MUTED, false);
        lspModeView.setPadding(0, dp(2), dp(8), 0);
        lspTextCol.addView(lspTitleView);
        lspTextCol.addView(lspModeView);
        lspRow.addView(lspTextCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        lspSwitch = new Switch(this);
        lspSwitch.setClickable(false);
        lspSwitch.setFocusable(false);
        lspRow.addView(lspSwitch);
        optCard.addView(lspRow);

        TextView lt = text("运行日志", 13, TEXT, true);
        logTitleView = lt;
        LinearLayout lh = new LinearLayout(this);
        lh.setOrientation(LinearLayout.HORIZONTAL);
        lh.setGravity(Gravity.CENTER_VERTICAL);
        lh.setPadding(0, 0, 0, dp(6));
        lh.setMinimumHeight(dp(40));
        lh.addView(lt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        logFilterView = chip(filterName(logFilter) + " ▾", new ClickLogFilter(this));
        lh.addView(logFilterView);

        copyView = chip("复制", new ClickCopyLog(this));
        lh.addView(copyView, marginStart(6));
        exportView = chip("导出日志", new ClickExport(this));
        lh.addView(exportView, marginStart(6));
        diagView = chip("诊断包", new ClickDiagnostics(this));
        lh.addView(diagView, marginStart(6));
        right.addView(lh);

        logScroll = new ScrollView(this);
        logScroll.setBackground(roundStroked(LOG_BG, 12, LOG_EDGE));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        right.addView(logScroll, slp);

        logView = new TextView(this);
        logView.setTextSize(10.5f);
        logView.setLineSpacing(dp(2), 1.0f);
        logView.setTextColor(LOG);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(dp(12), dp(10), dp(12), dp(10));
        logView.setTextIsSelectable(true);
        logView.setText("", TextView.BufferType.EDITABLE);
        logScroll.addView(logView);
        logScroll.setOnScrollChangeListener(new LogScrollTracker(this));
        logScroll.setOnTouchListener(new LogTouchTracker(this));
        logView.addOnLayoutChangeListener(new LogLayoutTracker(this));

        if (wide) {
            ScrollView leftScroll = new ScrollView(this);
            leftScroll.setFillViewport(true);
            leftScroll.addView(left, new android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            content.addView(leftScroll, new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 0.42f));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.MATCH_PARENT, 0.58f);
            rlp.leftMargin = dp(16);
            content.addView(right, rlp);
        } else {
            content.addView(left, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
            rlp.topMargin = dp(12);
            content.addView(right, rlp);
        }
        root.addView(content, contentLp);
        return root;
    }

    private LinearLayout.LayoutParams marginStart(int dpLeft) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(dpLeft);
        return lp;
    }

    /** Landscape tablets get a side-by-side log; portrait tablets keep the long single column. */
    private boolean isWideLayout() {
        Configuration cfg = getResources().getConfiguration();
        return cfg.screenWidthDp >= 720 && cfg.screenWidthDp > cfg.screenHeightDp;
    }

    private boolean isCenteredPortrait() {
        Configuration cfg = getResources().getConfiguration();
        return !isWideLayout() && cfg.screenWidthDp >= 600;
    }

    /** Edge-to-edge root padding: content safe from status/navigation bars and cutouts. */
    private void applyRootInsets(final LinearLayout root) {
        Configuration cfg = getResources().getConfiguration();
        int side = dp(18);
        if (isCenteredPortrait()) {
            side = Math.max(side, dp((cfg.screenWidthDp - 640) / 2));
        }
        final int top = dp(14);
        final int bottom = dp(14);
        root.setPadding(side, top, side, bottom);
        getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener(new RootInsetsListener(side, top, side, bottom));
    }

    void showSupportedDevicesDialog() {
        dialogBuilder()
                .setTitle("机型与内核适配范围")
                .setMessage(DeviceNames.supportedDetail())
                .setPositiveButton("知道了", null)
                .show();
    }

    public void append(final String line) {
        coordinator.record(line);
        ui.post(new AppendTask(this, line));
    }

    void appendNow(String line) {
        boolean follow = autoFollowLog && !userTouchingLog;
        if (logLevel(line) >= logFilter) {
            appendToView(line);
            if (follow) {
                logView.post(new ScrollBottom(this));
                logView.postDelayed(new ScrollBottom(this), 80);
            }
        }
    }

    /** Appends one decorated line into the TextView's own editable buffer.
     *  setText() on a selectable TextView resets the selection and can make
     *  the surrounding ScrollView jump to the top, so keep appending. */
    private void appendToView(String line) {
        android.text.Editable ed = logView.getEditableText();
        if (ed != null) {
            ed.append(decor(line));
            ed.append("\n");
            if (ed.length() > 220000) {
                ed.delete(0, 80000);
            }
        } else {
            logView.append(decor(line));
            logView.append("\n");
        }
    }

    /** Verbosity of one raw log line: 0 = detail, 1 = important, 2 = key. */
    static int logLevel(String line) {
        if (line == null || line.isEmpty()) {
            return 0;
        }
        if (line.startsWith("\u2714") || line.startsWith("\u2718")
                || line.startsWith("UIDNOW uid=0") || line.startsWith("KSU_MODULE LIVE")
                || line.startsWith("SAFE_ABORT reason=")
                || line.startsWith("WACOM_CHAIN rc=") || line.startsWith("WACOM_KSU_LIVE=")
                || line.startsWith("O3W_PROFILE blocked")
                || line.startsWith("O3SHADOW_LOAD rc=") || line.startsWith("O3SHADOW_ROLLBACK")
                || line.startsWith("COMPANION_MODULE_LIVE=") || line.startsWith("COMPANION load rc=")
                || line.startsWith("\u5168\u90e8\u5b8c\u6210")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981\u901a\u8fc7")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981\u672a\u901a\u8fc7")
                || line.startsWith("\u56fa\u4ef6\u4e0d\u53d7\u652f\u6301")
                || line.startsWith("\u7ec4\u4ef6\u7f3a\u5931\uff1a")
                || line.startsWith("\u672a\u83b7\u5f97 UID 0")
                || line.startsWith("\u8bca\u65ad:")
                || line.startsWith("payload exit=") || line.startsWith("Kernel panic")) {
            return 2;
        }
        if (line.startsWith("\u2605") || line.startsWith("\u26a0")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981")
                || line.startsWith("\u72b6\u6001\u63a2\u6d4b\uff1a")
                || line.startsWith("\u7ba1\u7406\u5668\u5df2\u8bc6\u522b\uff1a")
                || line.startsWith("Shizuku ")
                || line.startsWith("\u7ec4\u4ef6\u5c31\u7eea\uff1a")
                || line.startsWith("Wacom \u94fe") || line.startsWith("wacom chain")
                || line.startsWith("O3W_PROFILE")
                || line.startsWith("POLCAP_RESTORE")
                || line.startsWith("FS_RESTORE")
                || line.startsWith("COMPANION_PARAM=") || line.startsWith("companion params:")
                || line.startsWith("=== running payload")
                || line.startsWith("binder ") || line.startsWith("KSU_")
                || line.startsWith("O3SHADOW_") || line.startsWith("CUSTOM_KO")
                || line.startsWith("custom ko") || line.startsWith("SELINUX_RESTORE")
                || line.startsWith("ROOTD") || line.startsWith("SEL_OK")
                || line.startsWith("PTR_OK") || line.startsWith("FULLROOT")
                || line.startsWith("ROOT PROOF") || line.startsWith("VERDICT")
                || line.startsWith("installer ") || line.startsWith("probe ")
                || line.startsWith("manager ") || line.startsWith("log -> ")
                || line.startsWith("log share") || line.startsWith("O3P_")
                || line.startsWith("SELWRITE") || line.startsWith("CREDPTR")
                || line.startsWith("KALLSYMS_PATCH")
                || line.startsWith("Oxygen Root v") || line.startsWith("O3 Root v")) {
            return 1;
        }
        return 0;
    }

    private static String filterName(int f) {
        return f == 0 ? "\u5168\u90e8" : f == 1 ? "\u91cd\u8981" : "\u5173\u952e";
    }

    void cycleLogFilter() {
        logFilter = (logFilter + 1) % 3;
        coordinator.setLogFilter(logFilter);
        logFilterView.setText(filterName(logFilter) + " \u25be");
        rebuildLogView();
        Toast.makeText(this, "\u65e5\u5fd7\u7b5b\u9009\uff1a" + filterName(logFilter),
                Toast.LENGTH_SHORT).show();
    }

    private void rebuildLogView() {
        android.text.Editable ed = logView.getEditableText();
        if (ed == null) {
            return;
        }
        programmaticScroll = true;
        ed.clear();
        for (String line : coordinator.logs().lines()) {
            if (logLevel(line) >= logFilter) {
                ed.append(decor(line));
                ed.append("\n");
            }
        }
        programmaticScroll = false;
        if (autoFollowLog && !userTouchingLog) {
            logView.post(new ScrollBottom(this));
            logView.postDelayed(new ScrollBottom(this), 80);
        }
    }

    private void shareLog(File f) {
        try {
            Uri uri = LogShareProvider.uriFor(f);
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_STREAM, uri);
            send.putExtra(Intent.EXTRA_SUBJECT, "Oxygen Root log");
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            Intent chooser = Intent.createChooser(send, "\u5206\u4eab\u65e5\u5fd7");
            chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(chooser);
            append("log share -> \u7cfb\u7edf\u5206\u4eab\u9762\u677f");
        } catch (Throwable t) {
            append("\u5206\u4eab\u5931\u8d25: " + t);
        }
    }

    private CharSequence decor(String line) {
        int color = LOG;
        boolean bold = false;
        String pre = "";
        if (line.startsWith("固件门禁通过") || line.startsWith("组件就绪：")) {
            color = OK; bold = true; pre = "✔ ";
        } else if (line.startsWith("固件门禁未通过") || line.startsWith("固件不受支持")
                || line.startsWith("组件缺失：") || line.startsWith("SAFE_ABORT reason=")
                || line.startsWith("O3W_PROFILE blocked")) {
            color = BAD; bold = true; pre = "✘ ";
        } else if (line.startsWith("binder received") || line.startsWith("binder uid=")
                || line.startsWith("Shizuku 在线") || line.startsWith("状态探测：")
                || line.startsWith("管理器已识别：")) {
            color = ACCENT; pre = "● ";
        } else if (line.startsWith("=== running payload")) {
            color = ACCENT; bold = true; pre = "▶ ";
        } else if (line.startsWith("UIDNOW uid=0") || line.startsWith("WACOM_CHAIN rc=0")) {
            color = OK; bold = true; pre = "★ ";
        } else if (line.startsWith("KSU_MODULE LIVE") || line.startsWith("WACOM_KSU_LIVE=1")
                || line.startsWith("O3SHADOW_LOAD rc=0")
                || line.startsWith("COMPANION_MODULE_LIVE=1")
                || line.startsWith("COMPANION load rc=0")) {
            color = OK; bold = true; pre = "★ ";
        } else if (line.startsWith("KSU_MODULE ABSENT") || line.startsWith("O3SHADOW_ROLLBACK")) {
            color = WARN; pre = "⚠ ";
        } else if (line.startsWith("ROOTD sock ready") || line.startsWith("ROOTD fork")) {
            color = ACCENT; pre = "· ";
        } else if (line.startsWith("全部完成")) {
            color = OK; bold = true; pre = "✔ ";
        } else if (line.startsWith("未获得 UID 0")) {
            color = BAD; bold = true; pre = "✘ ";
        } else if (line.startsWith("诊断:")) {
            color = WARN; pre = "⚠ ";
        } else if (line.startsWith("installer status=0")) {
            color = OK; bold = true; pre = "✔ ";
        } else if (line.startsWith("installer status=")) {
            color = WARN; pre = "⚠ ";
        } else if (line.startsWith("installer:")) {
            color = MUTED; pre = "· ";
        } else if (line.startsWith("payload exit=") || line.startsWith("am start ->")
                || line.startsWith("top ->") || line.startsWith("probe ->")
                || line.startsWith("KSU_")) {
            color = MUTED;
        } else if (line.startsWith("custom ko") || line.startsWith("O1 自定义模块")) {
            color = (line.indexOf("失败") >= 0 || line.indexOf("未通过") >= 0
                    || line.indexOf("不通过") >= 0) ? WARN : ACCENT;
            pre = "· ";
        } else if (line.startsWith("CUSTOM_KO")) {
            color = (line.indexOf("reject") >= 0 || line.indexOf("fallback") >= 0) ? WARN : ACCENT;
            pre = "· ";
        } else if (line.startsWith("Oxygen Root v") || line.startsWith("O3 Root v")) {
            color = ACCENT; bold = true;
        } else if (line.startsWith("checkSelfPermission=") || line.startsWith("requesting permission")
                || line.startsWith("permission result=") || line.startsWith("theme ->")
                || line.startsWith("Wacom 链") || line.startsWith("wacom chain")
                || line.startsWith("O3W_PROFILE ")) {
            color = ACCENT;
        }
        CharSequence body = pre + line;
        SpannableString ss = new SpannableString(body);
        ss.setSpan(new ForegroundColorSpan(color), 0, ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if (bold) {
            ss.setSpan(new StyleSpan(Typeface.BOLD), 0, ss.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return ss;
    }

    void logScrolled() {
        if (!programmaticScroll) {
            autoFollowLog = nearBottom();
        }
    }

    void logTouch(boolean down) {
        userTouchingLog = down;
        if (!down) {
            autoFollowLog = nearBottom();
        }
    }

    void logLayoutChanged() {
        if (autoFollowLog && !userTouchingLog) {
            logView.post(new ScrollBottom(this));
        }
    }

    void scrollBottomNow() {
        if (!autoFollowLog || userTouchingLog) {
            return;
        }
        int y = logView.getBottom() - logScroll.getHeight();
        if (y < 0) {
            y = 0;
        }
        programmaticScroll = true;
        logScroll.scrollTo(0, y);
        programmaticScroll = false;
    }

    boolean nearBottom() {
        if (logView.getHeight() <= logScroll.getHeight() + dp(24)) {
            return true;
        }
        int y = logScroll.getScrollY();
        return y + logScroll.getHeight() >= logView.getBottom() - dp(24);
    }

    public void uiBinder(boolean alive) {
        ui.post(new BinderTask(this, alive));
    }

    private boolean isPackageInstalled(String pkg) {
        try {
            getPackageManager().getPackageInfo(pkg, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean checkShizukuPermSafe() {
        try {
            return Shizuku.checkSelfPermission() == 0;
        } catch (Throwable t) {
            return false;
        }
    }

    void binderNow(boolean alive) {
        binderAlive = alive;
        status.setShizukuConnected(alive);
        if (alive) {
            String uid;
            String ctx;
            try {
                uid = String.valueOf(Shizuku.getUid());
            } catch (Throwable t) {
                uid = "?";
            }
            try {
                ctx = Shizuku.getSELinuxContext();
            } catch (Throwable t) {
                ctx = "?";
            }
            shizukuPerm = checkShizukuPermSafe();
            shizukuNonShell = !"?".equals(uid)
                    && (!"2000".equals(uid) || (ctx == null || ctx.indexOf("u:r:shell") < 0));
            if (shizukuNonShell) {
                status.setShizuku("非 shell 模式（uid=" + uid + "）", RunStatus.WARN);
                status.setWarning("shizukuMode", 70,
                        "Shizuku 当前未运行在 shell 模式（" + ctx + "），请在 Shizuku 中通过无线调试重启后再执行",
                        RunStatus.WARN);
            } else {
                status.clearWarning("shizukuMode");
                if (shizukuPerm) {
                    status.setShizuku("已授权 · uid=" + uid + "（shell）", RunStatus.OK);
                } else {
                    status.setShizuku("在线 · 待授权（uid=" + uid + "）", RunStatus.WARN);
                }
            }
            if (!running && !safeAbort && !rootOk && !ksuOk
                    && (status.gate == null || status.gate.length() == 0)) {
                status.setPhase(shizukuPerm ? "环境就绪，待执行" : "等待 Shizuku 授权",
                        shizukuPerm ? RunStatus.MUTED : RunStatus.WARN);
            }
            renderStatus();
            applyButton();
            if (coordinator.acceptBinderSig(uid + "|" + ctx + "|" + shizukuPerm)) {
                append("Shizuku 在线：uid=" + uid + " ctx=" + ctx
                        + (shizukuPerm ? "（已授权）" : "（待授权）"));
            }
            if (!running) {
                adoptManager(detectManager());
                probeState();
            }
        } else {
            shizukuPerm = false;
            shizukuNonShell = false;
            status.clearWarning("shizukuMode");
            boolean installed = isPackageInstalled("moe.shizuku.privileged.api");
            status.setShizuku(installed ? "未运行 ›" : "未安装 ›", RunStatus.BAD);
            if (!running) {
                status.setKsu("未知", RunStatus.MUTED);
                status.setPhase(installed ? "等待 Shizuku 启动" : "未安装 Shizuku",
                        installed ? RunStatus.MUTED : RunStatus.BAD);
            }
            renderStatus();
            applyButton();
            if (coordinator.acceptBinderSig("dead|" + installed)) {
                append(installed ? "Shizuku 未运行：请先通过无线调试启动 Shizuku"
                        : "Shizuku 未安装：点击状态行可前往安装");
            }
        }
    }

    private void checkFirmware(boolean preserveRunStatus) {
        String fp = Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        flog("fingerprint=" + fp);
        flog("kernel=" + kv);
        flog("LSPosed companion gate: " + CompanionPolicy.describe(fp, kv, companionEnableLsp));
        fwOk = false;
        if (!preserveRunStatus) {
            status.clearWarning("firmware");
            status.clearGate();
        }
        boolean kernelOk = KernelPolicy.allowsDefault(kv);
        boolean betaWacomOnly = KernelPolicy.isBetaO3(kv);
        boolean o1Kernel = O1Profile.isAnalysedKernel(kv);
        /* OS4.0.0.x on O1 may carry other builds of the same 6.18.21
           android17 4K series; accept the series and warn instead of
           pinning the one build that was analysed. */
        boolean o1Series = O1Profile.isSeries(kv);
        boolean yt = fp.contains("/yingtian/");
        boolean lh = fp.contains("/lhasa/");
        String o1Dev = O1Profile.detectDevice(fp);
        /* The O1 branch must only run for an O1 device: the verified
           yingtian/lhasa kernel is itself 6.18.21-android17...-4k, so a
           series match alone must not shadow the normal gate. */
        boolean o1Gate = o1Dev != null && (o1Kernel || o1Series);
        if (!kernelOk && !o1Gate && !betaWacomOnly) {
            fwOk = false;
            flog("固件门禁未通过：内核不是已验证的 yingtian/lhasa 构建，"
                    + "也不属于受支持的 O1 系列");
            if (o1Kernel || o1Series) {
                flog("（检测到 O1 系列内核，但设备代号不是 dijun / jinghu / violin）");
            }
            if (!preserveRunStatus) {
                status.setGate("固件门禁未通过", RunStatus.BAD);
                status.setWarning("firmware", 80,
                        "当前内核与已验证版本不一致：" + kv + "；为避免写坏内核对象，已禁用一键提权",
                        RunStatus.BAD);
                status.setPhase("就绪", RunStatus.MUTED);
            }
            renderStatus();
            applyButton();
            return;
        }
        if (o1Gate) {
            fwOk = true;
            o1Profile = true;
            o1DevName = o1Dev;
            o1Exact = o1Kernel;
            o1ShadowActive = o1Shadow && o1Kernel;
            if (o1Shadow) {
                flog("O1 影子垫片就绪："
                        + (o1ShadowActive ? "精确内核匹配，启用影子表模式"
                                         : "当前为未分析内核，回退 skip-KSU 模式"));
            }
            /* O1's sys_call_table lives in the EL2-protected "Kernel code"
               range, so the KernelSU LKM's text patch cannot land; its
               sys_enter tracepoint hook would then turn execve/newfstatat for
               pid1/zygote/uid2000 into -ENOSYS. The O1 profile therefore runs
               with O3P_NOKSU=1 and relies on @o3p_rootd only: no manager
               install, no custom .ko. */
            if (o1ShadowActive) {
                if (o1ModeDivider != null) {
                    o1ModeDivider.setVisibility(View.VISIBLE);
                }
                if (o1ModeRow != null) {
                    o1ModeRow.setVisibility(View.VISIBLE);
                }
                if (customKoBytes != null) {
                    o1KoCheck = O1LkmValidator.validate(customKoBytes, kv);
                    flog("O1 自定义模块验证："
                            + (o1KoCheck.level == CustomKo.FAIL ? "不通过"
                               : (o1KoCheck.level == CustomKo.WARN ? "警告" : "通过"))
                            + " — " + o1KoCheck.reason);
                }
                if (koPickView != null) {
                    koPickView.setText("选择 .ko");
                    koPickView.setTextColor(ACCENT);
                }
                updateO1ModeView();
                updateKoView();
            } else {
                if (o1ModeDivider != null) {
                    o1ModeDivider.setVisibility(View.GONE);
                }
                if (o1ModeRow != null) {
                    o1ModeRow.setVisibility(View.GONE);
                }
                if (customKoBytes != null) {
                    clearCustomKo("O1 宽松模式不加载 LKM，已取消自定义模块");
                }
                if (koView != null) {
                    koView.setText("O1 宽松模式不加载 LKM（由 @o3p_rootd 提供 root）");
                    koView.setTextColor(MUTED);
                }
                if (koPickView != null) {
                    koPickView.setText("O1 不支持");
                    koPickView.setTextColor(DEV);
                }
            }
            if (!preserveRunStatus) {
                status.setKsu(o1ShadowActive ? "影子模式（待加载）" : "O1 不加载",
                        RunStatus.MUTED);
            }
            if (o1Kernel) {
                if (o1ShadowActive) {
                    flog("固件门禁通过（O1 影子模式：" + o1Dev + " / " + kv + "）");
                    flog("⚠ O1 影子模式：加载 tiann KernelSU LKM 与 o3ksu_shadow 影子表垫片；"
                            + "需要 KernelSU 管理器；失败会自动卸载 LKM，重启可恢复，不写分区");
                    if (!preserveRunStatus) {
                        status.setWarning("firmware", 80,
                                "O1 影子模式（实验性）：需 KernelSU 管理器；失败自动回滚，重启可恢复",
                                RunStatus.WARN);
                    }
                } else {
                    flog("固件门禁通过（O1 实验性：" + o1Dev + " / " + kv + "）");
                    flog("⚠ O1 支持为社区实测（jinghu / OS4.0.0.16）反馈可用，维护者未独立复验；"
                            + "O1 模式不加载 KernelSU，root 由 @o3p_rootd 提供");
                    if (!preserveRunStatus) {
                        status.setWarning("firmware", 80,
                                "O1 实验性支持（社区实测，维护者未复验）：不加载 KernelSU，root 由 rootd 提供",
                                RunStatus.WARN);
                    }
                }
            } else {
                if (o1Shadow) {
                    flog("O1 影子模式仅支持已分析的精确内核构建；"
                            + "当前为未分析构建，已回退到 skip-KSU 实验模式");
                }
                flog("固件门禁通过（O1 宽松模式：" + o1Dev + " / " + kv + "）");
                flog("⚠ 该内核构建未做静态分析：按 OS4.0.0 / 6.18.21-android17 系列放行，"
                        + "偏移可能不匹配；如失败请导出日志反馈");
                if (!preserveRunStatus) {
                    status.setWarning("firmware", 80,
                            "O1 宽松模式（内核构建未验证）：如失败请导出日志反馈",
                            RunStatus.WARN);
                }
            }
            if (!preserveRunStatus) {
                status.setPhase("就绪", RunStatus.MUTED);
            }
            updateCompanionGate();
            renderStatus();
            return;
        }
        if (betaWacomOnly) {
            /* The beta kernel fixes CVE-2026-98260's timer lifetime, so the
               default chain must stay closed.  yingtian beta is promoted as
               the default Wacom primary chain (still disclosing the known
               non-fatal cred-window Oops); lhasa beta remains an unverified
               static candidate requiring explicit opt-in. */
            if (!yt && !lh) {
                fwOk = false;
                flog("固件门禁未通过：beta 内核仅支持 yingtian / lhasa");
                if (!preserveRunStatus) {
                    status.setGate("未识别的设备", RunStatus.BAD);
                    status.setWarning("firmware", 80,
                            "未识别的设备：" + fp + "；beta 内核仅支持 yingtian / lhasa",
                            RunStatus.BAD);
                    status.setPhase("就绪", RunStatus.MUTED);
                }
                updateCompanionGate();
                renderStatus();
                applyButton();
                return;
            }
            boolean promotedBeta = KernelPolicy.isPromotedBetaWacom(fp, kv);
            if (promotedBeta) {
                wacomChain = true;
            }
            if (!promotedBeta && !wacomChain && !ksuOk) {
                fwOk = false;
                flog("固件门禁：lhasa beta 内核 gc3cd730ba182 默认链已禁用（CVE-2026-98260 已修复），需手动开启 Wacom 候选开关");
                if (!preserveRunStatus) {
                    status.setGate("需开启 Wacom 候选开关", RunStatus.WARN);
                    status.setWarning("firmware", 80,
                            "检测到 lhasa beta 内核（gc3cd730ba182）：CVE-2026-98260 默认链已禁用；lhasa 仍为未验证静态候选，请确认风险后开启下方「Wacom 候选链（CVE-2026-99491）」再执行",
                            RunStatus.WARN);
                    status.setPhase("就绪", RunStatus.MUTED);
                }
                updateCompanionGate();
                renderStatus();
                applyButton();
                return;
            }
            if (assets == null || !assets.hasWacom()) {
                fwOk = false;
                flog("固件门禁：beta 内核的 Wacom 资产缺失，已阻止回退默认链");
                if (!preserveRunStatus) {
                    status.setGate("Wacom 资产缺失", RunStatus.BAD);
                    status.setWarning("firmware", 80,
                            "beta 内核仅允许 Wacom 链，但 Wacom 资产缺失；已阻止回退默认链",
                            RunStatus.BAD);
                    status.setPhase("就绪", RunStatus.MUTED);
                }
                updateCompanionGate();
                renderStatus();
                applyButton();
                return;
            }
            fwOk = true;
            boolean betaLspOn = CompanionPolicy.effectiveEnableLsp(fp, kv, companionEnableLsp);
            if (promotedBeta) {
                flog("固件门禁通过（yingtian / beta gc3cd730ba182；默认启用 CVE-2026-99491 Wacom 主链）");
                flog("说明：该 beta 内核已修复默认链（CVE-2026-98260），已默认启用 Wacom 主链；已知存在非致命 cred 窗口 Oops；"
                        + (betaLspOn ? "伴生隐藏已手动开启（enable_lsp=1，同时隐藏 selinuxfs 与 Netlink 标签）"
                                     : "伴生 LSPosed 隐藏默认关闭（ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）"));
                if (!preserveRunStatus) {
                    status.clearGate();
                    status.clearWarning("firmware");
                    status.setWarning("firmware", 10,
                            "yingtian beta 已默认启用 Wacom 主链（CVE-2026-99491；默认链已禁用；含已知非致命 cred 窗口 Oops；"
                                    + (betaLspOn ? "伴生隐藏已手动开启）" : "伴生 LSPosed 隐藏默认关闭）"),
                            RunStatus.ACCENT);
                    status.setPhase("就绪", RunStatus.MUTED);
                }
            } else {
                flog("固件门禁通过（lhasa / beta gc3cd730ba182；已开启 Wacom 未验证候选链）");
                flog("⚠ lhasa beta 静态候选（未真机验证）：默认链（CVE-2026-98260）已禁用，"
                        + (betaLspOn ? "已选 enable_lsp=1（同时隐藏 selinuxfs 与 Netlink 标签）"
                                     : "伴生 LSPosed 隐藏默认关闭（ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）"));
                if (!preserveRunStatus) {
                    status.clearGate();
                    status.clearWarning("firmware");
                    status.setWarning("firmware", 80,
                            betaLspOn
                                    ? "Wacom-only 静态候选（lhasa 未真机验证）：默认链已禁用，已选 enable_lsp=1（同时隐藏 selinuxfs 与 Netlink 标签）"
                                    : "Wacom-only 静态候选（lhasa 未真机验证）：默认链已禁用，伴生 LSPosed 隐藏默认关闭（ksu 标签仍隐藏，lsposed_file 不隐藏）",
                            RunStatus.WARN);
                    status.setPhase("就绪", RunStatus.MUTED);
                }
            }
            updateCompanionGate();
            renderStatus();
            applyButton();
            return;
        }
        if (yt && fp.contains("OS4.0.16.0.XBMCNXM")) {
            fwOk = true;
            flog("固件门禁通过（yingtian / OS4.0.16.0.XBMCNXM）");
        } else if (lh) {
            fwOk = true;
            flog("固件门禁通过（lhasa；内核与 yingtian 一致，允许执行）");
            if (!fp.contains("OS4.0.26.0.XPNCNXM")) {
                flog("提示：lhasa 系统版本非 OS4.0.26.0.XPNCNXM，但内核一致，允许执行");
            }
        } else if (yt) {
            fwOk = true;
            flog("固件门禁通过（yingtian；内核一致，允许执行）");
        } else {
            fwOk = false;
            flog("固件门禁未通过：未识别的设备（支持 yingtian / lhasa；O1 实验性：dijun / jinghu / violin）");
            if (!preserveRunStatus) {
                status.setGate("未识别的设备", RunStatus.BAD);
                status.setWarning("firmware", 80,
                        "未识别的设备：" + fp + "；本版本支持 yingtian / lhasa，"
                                + "以及 O1 系列（OS4.0.0.x、6.18.21-android17）",
                        RunStatus.BAD);
                status.setPhase("就绪", RunStatus.MUTED);
            }
            applyButton();
            renderStatus();
            return;
        }
        if (!preserveRunStatus) {
            status.clearGate();
            status.clearWarning("firmware");
            status.setPhase("就绪", RunStatus.MUTED);
        }
        updateCompanionGate();
        renderStatus();
    }

    void installLog(String s) {
        append("installer: " + s);
    }

    void installPrompt(Intent it) {
        if (it == null) {
            append("installer: 系统未返回确认界面");
            return;
        }
        it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(it);
            append("installer: 等待系统安装确认");
        } catch (Throwable x) {
            append("installer: 打开确认界面失败 " + x);
        }
    }

    void installResult(int status, String msg) {
        installingMgr = false;
        append("installer status=" + status + " msg=" + msg);
        if (status == 0) {
            adoptManager(detectManager());
            if (!mgrOk) {
                mgrOk = true;
                mgrFork = "tiann";
                mgrPkg = "me.weishu.kernelsu";
            }
            append("KernelSU 管理器安装完成");
        } else {
            append("管理器安装未完成：可重试，或用文件管理器手动安装 APK 内 assets/ksu-manager.apk");
        }
        applyButton();
        probeState();
    }

    public void probeState() {
        if (!Shizuku.pingBinder()) {
            return;
        }
        if (!mgrOk) {
            adoptManager(detectManager());
        }
        try {
            if (Shizuku.checkSelfPermission() != 0) {
                probeNoPerm();
                return;
            }
        } catch (Throwable t) {
            probeNoPerm();
            return;
        }
        new Thread(new StateProbe(this), "probe").start();
    }

    void probeNoPerm() {
        shizukuPerm = false;
        if (coordinator.acceptProbeSig("noperm")) {
            append("状态探测：等待 Shizuku 授权（点击主按钮即可授权）");
        }
        if (!mgrOk) {
            adoptManager(detectManager());
        }
        status.setSelinux("未知", RunStatus.MUTED);
        if (!o1ShadowActive) {
            status.setKsu("未知", RunStatus.MUTED);
        }
        if (!running && !safeAbort) {
            status.setPhase("等待 Shizuku 授权", RunStatus.WARN);
        }
        renderStatus();
        applyButton();
    }

    void probeFailed(String raw) {
        append("状态探测失败：" + raw);
        adoptManager(detectManager());
        status.setSelinux("未知", RunStatus.MUTED);
        if (!o1ShadowActive) {
            status.setKsu("未知", RunStatus.MUTED);
        }
        status.setPhase("状态探测失败", RunStatus.WARN);
        renderStatus();
        applyButton();
        append("探测失败：若未授予 Shizuku 权限请先授权，否则导出诊断包反馈");
    }

    private String detectManager() {
        try {
            String[] forks = {"tiann", "next", "sukisu-nova", "sukisu"};
            String[] pkgs = {"me.weishu.kernelsu", "com.rifsxd.ksunext",
                    "com.sukisu.nova", "com.sukisu.ultra"};
            for (int i = 0; i < 4; i++) {
                try {
                    getPackageManager().getPackageInfo(pkgs[i], 0);
                    return forks[i];
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void adoptManager(String fork) {
        if (fork == null) {
            return;
        }
        mgrOk = true;
        mgrFork = fork;
        if (fork.equals("tiann")) {
            mgrPkg = "me.weishu.kernelsu";
        } else if (fork.equals("next")) {
            mgrPkg = "com.rifsxd.ksunext";
        } else if (fork.equals("sukisu-nova")) {
            mgrPkg = "com.sukisu.nova";
        } else {
            mgrPkg = "com.sukisu.ultra";
        }
    }

    private void styleButton(String label, boolean enabled, int bgColor, int fgColor, float alpha) {
        if (btn == null) {
            return;
        }
        btn.setText(label);
        btn.setEnabled(enabled);
        btn.setBackground(round(bgColor, 12));
        btn.setTextColor(fgColor);
        btn.setAlpha(alpha);
    }

    private void applyButton() {
        if (btn == null) {
            return;
        }
        if (running) {
            styleButton("正在执行…", false, ACCENT, BTN_TEXT, 0.65f);
            return;
        }
        if (safeAbort) {
            styleButton("重启设备后重试", false, BAD, BTN_TEXT, 0.55f);
            return;
        }
        if (installingMgr) {
            styleButton("正在安装管理器…", false, ACCENT, BTN_TEXT, 0.65f);
            return;
        }
        if (!fwOk) {
            String fpNow = curFp();
            if (KernelPolicy.isBetaO3Profile(fpNow, curKv())) {
                if (assets == null || !assets.hasWacom()) {
                    styleButton("Wacom 资产缺失", false, CHIP_BG, BAD, 0.85f);
                } else {
                    styleButton("需开启 Wacom 候选链", false, CHIP_BG, WARN, 0.85f);
                }
            } else {
                styleButton("固件不受支持", false, CHIP_BG, MUTED, 0.85f);
            }
        } else if (!mgrOk && (!o1Profile || o1ShadowActive)) {
            styleButton("安装 KernelSU 管理器", true, ACCENT, BTN_TEXT, 1f);
        } else if (!binderAlive) {
            styleButton("请先启动 Shizuku", false, CHIP_BG, MUTED, 0.85f);
        } else if (!shizukuPerm) {
            styleButton("授予 Shizuku 权限", true, ACCENT, BTN_TEXT, 1f);
        } else if (o1Profile && !o1ShadowActive) {
            styleButton(rootOk ? "再次执行" : "开始提权（UID 0）", true, ACCENT, BTN_TEXT, 1f);
        } else if (ksuOk) {
            styleButton("打开 KernelSU", true, OK, BTN_TEXT, 1f);
        } else {
            styleButton("开始提权（UID 0）", true, ACCENT, BTN_TEXT, 1f);
        }
    }

    /** Firmware probe logs are useful once per process, not on every rebind. */
    private void flog(String s) {
        if (firmwareLog) {
            append(s);
        }
    }

    public void probeNow(String out) {
        ui.post(new ProbeTask(this, out));
    }

    void probeApply(String s) {
        if (s == null) {
            s = "";
        }
        String raw = s.trim();
        if ("NO_PERM".equals(raw)) {
            probeNoPerm();
            return;
        }
        if (raw.startsWith("ERR")) {
            probeFailed(raw);
            return;
        }
        String[] parts = raw.split("\n");
        int cnt = -1;
        if (parts.length > 0) {
            try {
                cnt = Integer.parseInt(parts[0].trim());
            } catch (Throwable ignored) {
            }
        }
        String enf = parts.length > 1 ? parts[1].trim() : "";
        String fork = null;
        for (int i = 2; i < parts.length; i++) {
            String f = parts[i].trim();
            if (f.equals("tiann") || f.equals("next") || f.equals("sukisu")
                    || f.equals("sukisu-nova")) {
                fork = f;
                break;
            }
        }
        for (int i = 2; i < parts.length; i++) {
            String f = parts[i].trim();
            if (f.startsWith("rootd=")) {
                try {
                    rootdAlive = Integer.parseInt(f.substring("rootd=".length())) > 0;
                } catch (Throwable ignored) {
                    rootdAlive = false;
                }
            }
        }
        int shim = -1;
        for (int i = 2; i < parts.length; i++) {
            String f = parts[i].trim();
            if (f.startsWith("shim=")) {
                try {
                    shim = Integer.parseInt(f.substring("shim=".length()));
                } catch (Throwable ignored) {
                    shim = -1;
                }
            }
        }
        if (fork == null) {
            fork = detectManager();
        }
        adoptManager(fork);
        shizukuPerm = true;
        if (binderAlive && !shizukuNonShell) {
            try {
                status.setShizuku("已授权 · uid=" + Shizuku.getUid() + "（shell）", RunStatus.OK);
            } catch (Throwable ignored) {
            }
        }
        if (mgrOk && coordinator.acceptManagerSig(mgrFork + "|" + mgrPkg)) {
            append("管理器已识别：" + DeviceNames.friendlyFork(mgrFork) + "（" + mgrPkg + "）");
        }
        String probeSig = cnt + "|" + enf + "|" + shim + "|" + fork + "|" + rootdAlive;
        if (coordinator.acceptProbeSig(probeSig)) {
            StringBuilder line = new StringBuilder();
            line.append("状态探测：KSU=").append(cnt > 0 ? "已加载" : "未加载")
                    .append(" · SELinux=").append(enf.length() == 0 ? "未知" : enf);
            if (o1ShadowActive) {
                line.append(" · 垫片=").append(shim > 0 ? "就绪" : "未加载");
            }
            if (o1Profile) {
                line.append(" · rootd=").append(rootdAlive ? "运行中" : "未运行");
            }
            append(line.toString());
        }
        if (enf.length() > 0) {
            int selTone = enf.indexOf("Permissive") >= 0 ? RunStatus.WARN
                    : (enf.indexOf("Enforcing") >= 0 ? RunStatus.OK : RunStatus.MUTED);
            status.setSelinux(enf, selTone);
        }
        if (o1ShadowActive) {
            if (cnt > 0 && shim > 0) {
                ksuOk = true;
                status.setKsu("影子表已加载", RunStatus.OK);
            } else if (cnt > 0) {
                ksuOk = false;
                status.setKsu("KSU 已加载 · 影子表未确认", RunStatus.WARN);
            } else {
                ksuOk = false;
                status.setKsu("影子模式（待加载）", RunStatus.MUTED);
            }
        } else {
            if (cnt > 0) {
                ksuOk = true;
                status.setKsu("已加载", RunStatus.OK);
            } else if (cnt == 0) {
                ksuOk = false;
                status.setKsu(o1Profile ? "O1 不加载" : "未加载", RunStatus.MUTED);
            }
        }
        if (!running && !safeAbort) {
            if (ksuOk) {
                status.setPhase(o1ShadowActive ? "影子表已加载" : "KernelSU 已加载",
                        RunStatus.OK);
            } else if (o1Profile && rootdAlive) {
                status.setPhase("rootd 运行中", RunStatus.OK);
            } else if (status.gate == null || status.gate.length() == 0) {
                status.setPhase("环境就绪，待执行", RunStatus.MUTED);
            }
        }
        renderStatus();
        applyButton();
    }

    public void uiPermission(int grant) {
        ui.post(new PermTask(this, grant));
    }

    void permNow(int grant) {
        append("permission result=" + grant);
        if (grant == 0) {
            shizukuPerm = true;
            if (binderAlive && !shizukuNonShell) {
                try {
                    status.setShizuku("已授权 · uid=" + Shizuku.getUid() + "（shell）", RunStatus.OK);
                } catch (Throwable ignored) {
                }
            }
            adoptManager(detectManager());
            append("已授权 Shizuku：状态已更新，再次点击按钮即可开始");
            probeState();
        } else {
            shizukuPerm = false;
            append("未授予 Shizuku 权限，无法继续执行");
            applyButton();
        }
    }

    public void onStartClicked() {
        if (!fwOk) {
            append("固件不受支持，已阻止执行");
            return;
        }
        if (!mgrOk) {
            adoptManager(detectManager());
        }
        if (!mgrOk && (!o1Profile || o1ShadowActive)) {
            append("KernelSU 管理器未安装：开始安装内置管理器…");
            installingMgr = true;
            applyButton();
            new Thread(new ManagerInstaller(this), "installer").start();
            return;
        }
        if (o1ShadowActive && !o1Adaptive && customKoBytes == null && mgrOk && mgrFork != null
                && !"tiann".equals(mgrFork)) {
            append("O1 传统模式仅支持 KernelSU（当前检测到 "
                    + DeviceNames.friendlyFork(mgrFork) + "）；请安装内置管理器，或在「O1 模块模式」切换为自适应");
            return;
        }
        if (o1ShadowActive) {
            String muidPkg = ((o1Adaptive || customKoBytes != null) && mgrPkg != null)
                    ? mgrPkg : "me.weishu.kernelsu";
            o1ShadowUid = managerUid(muidPkg);
            append("O1 影子模式（" + (o1Adaptive ? "自适应" : "传统") + "）：fork="
                    + (o1Adaptive && mgrFork != null ? mgrFork : "tiann")
                    + " manager=" + muidPkg + " uid=" + o1ShadowUid);
        }
        if (running) {
            append("正在执行中，请稍候");
            return;
        }
        if (!Shizuku.pingBinder()) {
            append("Shizuku 未运行：请先在 Shizuku 中通过无线调试以 shell 模式启动");
            return;
        }
        int perm = Shizuku.checkSelfPermission();
        append("checkSelfPermission=" + perm);
        if (perm != 0) {
            append("requesting permission...");
            Shizuku.requestPermission(1001);
            return;
        }
        if (ksuOk) {
            append("KernelSU 已加载，正在打开管理器");
            new Thread(new DelayLaunch(this, 100), "launch").start();
            return;
        }
        startPayload();
    }

    void startPayload() {
        if (o1Profile && !o1Confirmed) {
            showO1Warning();
            return;
        }
        startPayloadRun();
    }

    void showO1Warning() {
        if (o1ShadowActive) {
            showO1ShadowWarning();
            return;
        }
        String dev = o1DevName == null ? "?" : o1DevName;
        String kv = System.getProperty("os.version", "");
        String mode = o1Exact ? "已分析构建（实验性）" : "未分析构建（宽松模式）";
        AlertDialog.Builder b = dialogBuilder();
        b.setTitle("O1 实验性支持：风险确认");
        b.setMessage("检测到 O1 机型：" + dev + " / " + mode + "\n"
                + kv + "\n\n"
                + "社区测试已在 Xiaomi Pad 7 Ultra（jinghu / OS4.0.0.16）上完成提权；"
                + "OS4.0.5.0 / 4.0.6.0 的内核已静态比对（仅 selinux_state 偏移变化）；"
                + "维护者尚未独立复验，不同 O1 机型 / OEM 构建的内核布局仍可能不同。"
                + "开始前请确认：\n"
                + "• O1 上 KernelSU 系 LKM 的 sys_call_table 补丁被 EL2 只读保护，"
                + "本应用会自动跳过内置模块，root 由 @o3p_rootd 提供（不是 KernelSU）\n"
                + "• 若内核布局与本版本假设不一致，写内核页可能失败，导致重启 / panic，"
                + "极端情况需要 fastboot 或 EDL 恢复\n"
                + "• 宽松模式的内核没有逐一比对偏移，风险更高\n"
                + "• root 仅在本次开机有效，不写分区\n\n"
                + (wacomChain ? "⚠ 本次启用了实验性 wacom 内核链：该链在 O1 上仅做静态标定，"
                        + "未经真机验证，失败风险更高。\n\n" : "")
                + "确认后才会开始提权流程（含 Shizuku 授权与载荷执行）。");
        b.setPositiveButton("继续", new O1WarnNext(this));
        b.setNegativeButton("取消", null);
        b.show();
    }

    void showO1ShadowWarning() {
        String dev = o1DevName == null ? "?" : o1DevName;
        String kv = System.getProperty("os.version", "");
        AlertDialog.Builder b = dialogBuilder();
        b.setTitle("O1 影子模式：风险与说明");
        b.setMessage("这是 O1 影子模式（v" + BuildInfo.VERSION + "）：会在 O1 上加载 tiann KernelSU LKM，"
                + "并安装 o3ksu_shadow 影子系统调用表垫片。\n"
                + "设备：" + dev + "\n" + kv + "\n\n"
                + (wacomChain ? "• 已保存的 Wacom 实验链选项不会在影子模式使用。\n" : "")
                + "开始前请确认：\n"
                + "• 已安装 tiann KernelSU 管理器（缺失时应用会用内置 APK 代装）\n"
                + "• 不写分区、不做持久化；仅本次开机有效，重启即恢复\n"
                + "• 加载失败时载荷会自动卸载 KernelSU（O3SHADOW_ROLLBACK），"
                + "不会把系统留在 -ENOSYS 状态；仍建议准备好 fastboot\n"
                + "• SELinux 预期保持 Enforcing；如异常请重启并导出诊断包反馈\n"
                + "• 请勿在主力机上测试\n\n"
                + "预期成功标记：KSU_MODULE LIVE → O3SHADOW_PREP got=6 → "
                + "O3SHADOW_SYM got=5 → O3SHADOW_LOAD rc=0；随后管理器应显示"
                + "「工作中［越狱模式］」。\n\n"
                + "测试后请导出诊断包，并连同 /data/local/tmp/o3shadow_report.txt 反馈到项目 Issue。");
        b.setPositiveButton("我了解，继续", new O1WarnNext(this));
        b.setNegativeButton("取消", null);
        b.show();
    }

    void showO1Checkbox() {
        CheckBox cb = new CheckBox(this);
        cb.setText("我已了解这是实验性支持，愿意承担设备无法启动的风险，"
                + "并确认自己可以恢复这台设备。");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        box.setPadding(p, dp(4), p, 0);
        box.addView(cb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = dialogBuilder();
        b.setTitle(o1ShadowActive
                ? "再次确认：O1 影子模式实验性支持"
                : "再次确认：O1 实验性支持");
        b.setView(box);
        b.setPositiveButton("开始提权", new O1WarnStart(this));
        b.setNegativeButton("取消", null);
        AlertDialog d = b.show();
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        pos.setEnabled(false);
        cb.setOnCheckedChangeListener(new O1WarnCheck(pos));
    }

    void startAfterO1Warning() {
        o1Confirmed = true;
        append(o1ShadowActive
                ? "O1 影子模式：用户已确认风险，开始加载 KernelSU + 影子表"
                : "O1: 用户已确认实验性风险，开始提权流程");
        startPayloadRun();
    }

    void startPayloadRun() {
        if (running) {
            return;
        }
        if (safeAbort) {
            append("⚠ 需要先重启设备：上次尝试已安全中止，继续运行可能触发内核崩溃");
            return;
        }
        String fpNow = curFp();
        String kvNow = curKv();
        boolean betaWacomOnly = KernelPolicy.isBetaO3(kvNow);
        boolean promotedBeta = KernelPolicy.isPromotedBetaWacom(fpNow, kvNow);
        boolean unverifiedBeta = KernelPolicy.isUnverifiedBetaWacom(fpNow, kvNow);
        boolean effectiveWacom = promotedBeta
                || (unverifiedBeta && wacomChain)
                || (!betaWacomOnly && wacomChain);
        if (betaWacomOnly && (o1Profile || o1ShadowActive
                || (!promotedBeta && !unverifiedBeta)
                || !effectiveWacom
                || assets == null || !assets.hasWacom())) {
            append("Wacom-only：beta 内核仅允许 Wacom 链，当前条件不满足，已阻止启动（不回退默认链）");
            checkFirmware(false);
            return;
        }
        running = true;
        rootOk = false;
        status.clearGate();
        status.setPhase("正在执行提权…", RunStatus.ACCENT);
        applyButton();
        if (o1ShadowActive) {
            append("O1 影子模式：加载 tiann KernelSU LKM（6.18.32 build）与 "
                    + "o3ksu_shadow 垫片；影子表接管后真实 sys_call_table 不被写入");
            if (wacomChain) {
                append("O1 影子模式：Wacom 链已禁用，本次仍走影子表链");
            }
            status.setKsu("影子模式（加载中）", RunStatus.MUTED);
        } else if (o1Profile) {
            append("O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），"
                    + "root 由 @o3p_rootd 提供");
            status.setKsu("O1 模式", RunStatus.MUTED);
        }
        renderStatus();
        append("=== running payload as Shizuku shell ===");
        final String kvRun = System.getProperty("os.version", "");
        final String companionParam = CompanionPolicy.params(
                Build.FINGERPRINT, kvRun, companionEnableLsp);
        append("companion params: " + companionParam);
        if (CompanionPolicy.effectiveEnableLsp(Build.FINGERPRINT, kvRun, companionEnableLsp)) {
            append("companion: enable_lsp=1 同时隐藏 selinuxfs 探针与 Netlink 的 ksu/ksu_file/lsposed_file 标签");
        }
        runBootId = readBootId();
        if (runBootId != null) {
            append("boot_id=" + runBootId);
        }
        if (o1ShadowActive) {
            String of = (o1Adaptive && mgrFork != null) ? mgrFork : "tiann";
            append("O1 影子模式（" + (o1Adaptive ? "自适应" : "传统") + "）：fork=" + of
                    + (customKoBytes != null ? "，使用自定义 .ko" : ""));
            PayloadRunner pr = new PayloadRunner(payloadPath, coordinator, of,
                    customKoBytes, customKoLabel, customKoExtPath, customKoForced,
                    "o1", null, true, o1ShadowUid);
            pr.setAssets(assets);
            pr.setShadowAsset(AssetStore.SHADOW_KO);
            if (assets.has(AssetStore.COMPANION_KO)) {
                pr.setCompanionAsset(AssetStore.COMPANION_KO);
                pr.setCompanion(null, companionParam);
            }
            coordinator.start(pr, true, true);
        } else {
            PayloadRunner pr2 = new PayloadRunner(payloadPath, coordinator, mgrFork, customKoBytes, customKoLabel,
                    customKoExtPath, customKoForced, o1Profile ? "o1" : null);
            pr2.setAssets(assets);
            if (betaWacomOnly) {
                pr2.setWacomOnly(true, KernelPolicy.needsUnverifiedOptIn(fpNow, kvNow));
            }
            if (assets.has(AssetStore.COMPANION_KO)) {
                pr2.setCompanionAsset(AssetStore.COMPANION_KO);
                pr2.setCompanion(null, companionParam);
            }
            if (effectiveWacom && (!o1Profile
                    || O1Profile.supportsWacom(kvNow))) {
                if (assets.hasWacom()) {
                    if (promotedBeta) {
                        append("Wacom 链：本次运行使用 CVE-2026-99491 Wacom 主链（yingtian beta，默认链不参与）");
                    } else if (unverifiedBeta) {
                        append("Wacom 链：本次运行使用 CVE-2026-99491 Wacom 候选链（lhasa beta，未真机验证）");
                    } else {
                        append("Wacom 链：本次运行使用 CVE-2026-99491 Wacom 实验链（默认链不参与）");
                    }
                    pr2.setWacomAssets(AssetStore.WACOM_BIN, AssetStore.WACOM_FIXCRED,
                            AssetStore.WACOM_FSFIX, AssetStore.WACOM_RELINK);
                } else {
                    append("Wacom 链：组件缺失，本次回退默认链");
                }
            }
            if (betaWacomOnly && !effectiveWacom) {
                append("Wacom-only：beta 内核禁止默认链，已阻止启动");
                running = false;
                applyButton();
                return;
            }
            coordinator.start(pr2, false, o1Profile);
        }
    }

    @Override
    public void onLine(String line) {
        onLine(line, true);
    }

    @Override
    public void onLine(String line, boolean statusChanged) {
        running = coordinator.running();
        safeAbort = coordinator.safeAbort();
        rootOk = coordinator.rootOk();
        ksuOk = coordinator.ksuOk();
        safeAbortBootId = coordinator.safeAbortBootId();
        ui.post(new AppendTask(this, line));
        if (line != null && line.indexOf("SAFE_ABORT reason=") >= 0) {
            ui.post(new SafeAbortTask(this));
        } else if (statusChanged) {
            ui.post(new RefreshTask(this));
        }
    }

    void onSafeAbort() {
        running = false;
        applyButton();
        refreshStatus();
        Toast.makeText(this, "已安全中止，请重启设备后重试", Toast.LENGTH_LONG).show();
    }

    public void onExit(int code) {
        ui.post(new ExitTask(this, code));
    }

    void exitNow(int code) {
        running = false;
        append("payload exit=" + code);
        diagnose();
        if (safeAbort) {
            // SAFE_ABORT already locked the UI into "reboot required"; a later
            // process exit must not re-enable the run button.
            onSafeAbort();
            return;
        }
        if (o1ShadowActive && rootOk && ksuOk && code == 0) {
            status.setKsu("影子表已加载", RunStatus.OK);
            status.setPhase("已完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            applyButton();
            append("✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻；"
                    + "正在打开 KernelSU 管理器（若仍显示旧状态，请强停管理器后重开）；"
                    + "请回传诊断包与 /data/local/tmp/o3shadow_report.txt");
            new Thread(new DelayLaunch(this, 1200), "launch").start();
        } else if (o1ShadowActive && rootOk && (!ksuOk || code != 0)) {
            status.setKsu("影子表未加载", RunStatus.WARN);
            status.setPhase("未完成", RunStatus.WARN);
            renderStatus();
            applyButton();
            append("⚠ O1 影子表未加载成功（payload exit=" + code + "）："
                    + (code != 0 ? "载荷在垫片/模块加载阶段非正常退出，KernelSU 可能只完成了一半初始化，管理器不会进入工作模式；"
                                 : "若日志出现 O3SHADOW_ROLLBACK，说明垫片安装失败且 KernelSU 已自动卸载；")
                    + "请重启后导出诊断包（含 /data/local/tmp/o3shadow_report.txt）并反馈到项目 Issue");
        } else if (o1Profile && rootOk && !ksuOk) {
            status.setKsu("O1 不加载", RunStatus.ACCENT);
            status.setPhase("已完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            applyButton();
            append("✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）");
        } else if (ksuOk) {
            status.setKsu("已加载", RunStatus.OK);
            status.setPhase("已完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            applyButton();
            append("全部完成，正在打开 KernelSU 管理器…");
            new Thread(new DelayLaunch(this, 1200), "launch").start();
        } else {
            probeState();
            status.setPhase(rootOk ? "已获取 UID 0，KSU 未加载" : "未完成",
                    rootOk ? RunStatus.WARN : RunStatus.BAD);
            renderStatus();
            btn.setText(rootOk ? "重试 KernelSU" : "重新执行");
            btn.setEnabled(true);
            btn.setBackground(round(ACCENT, 12));
            btn.setTextColor(BTN_TEXT);
            btn.setAlpha(1f);
            append(rootOk ? "已获得 UID 0，但 KernelSU 未加载" : "未获得 UID 0，可再试一次");
        }
        // KernelSU restores Enforcing itself on O3; the payload's transient
        // Permissive line must not stay red after a successful run.
        if (code == 0 && (rootOk || ksuOk)) {
            probeState();
        }
    }

    String readBootId() {
        return coordinator == null ? null : coordinator.bootId();
    }

    /** Worker-thread-safe UI refresh after the coordinator has updated the model. */
    void refreshStatus() {
        renderStatus();
        applyButton();
    }

    private int managerUid(String pkg) {
        try {
            return getPackageManager().getPackageUid(pkg, 0);
        } catch (Throwable t) {
            return -1;
        }
    }

    void copyLog() {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) {
                append("复制失败: 剪贴板不可用");
                return;
            }
            cm.setPrimaryClip(ClipData.newPlainText("Oxygen Root log", coordinator.logs().text()));
            Toast.makeText(this, "日志已复制", Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            append("复制失败: " + t);
        }
    }

    void exportLog() {
        try {
            File dir = getExternalFilesDir(null);
            if (dir == null) {
                dir = getFilesDir();
            }
            File f = new File(dir, "o3root-log-" + System.currentTimeMillis() + ".log");
            FileOutputStream out = new FileOutputStream(f);
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write("# 内存日志缓存（最多 200000 字符；完整 run.log 在应用私有目录）\n");
            w.write("# boot_id=" + readBootId() + "\n");
            w.write(coordinator.logs().text());
            w.close();
            append("log -> " + f.getAbsolutePath());
            shareLog(f);
        } catch (Throwable t) {
            append("导出失败: " + t);
        }
    }

    void exportDiagnostics() {
        StringBuilder meta = new StringBuilder();
        meta.append("Oxygen Root diagnostics\n");
        meta.append("version=").append(BuildInfo.VERSION).append("\n");
        meta.append("boot_id=").append(readBootId()).append("\n");
        meta.append("fingerprint=").append(Build.FINGERPRINT).append("\n");
        meta.append("model=").append(Build.MANUFACTURER).append(" ").append(Build.MODEL).append("\n");
        meta.append("android=").append(Build.VERSION.RELEASE).append(" sdk=").append(Build.VERSION.SDK_INT).append("\n");
        meta.append("kernel=").append(System.getProperty("os.version", "")).append("\n");
        meta.append("status shizuku=").append(status.shizuku)
                .append(" chain=").append(status.chain)
                .append(" selinux=").append(status.selinux)
                .append(" companion=").append(status.companion)
                .append(" companion_load=").append(status.companionLoad)
                .append(" companion_param=").append(status.companionParam)
                .append(" ksu=").append(status.ksu)
                .append(" phase=").append(status.phase)
                .append(" gate=").append(status.gate).append("\n");
        String memoryLog = coordinator.logs().text();
        new Thread(new DiagnosticsTask(this, meta.toString(), memoryLog), "diagnostics").start();
    }

    String buildDiagnostics(String meta, String memoryLog) {
        StringBuilder sb = new StringBuilder();
        sb.append(meta).append("\n");
        sb.append("=== in-memory log (capped) ===\n").append(memoryLog).append("\n");
        LogWriter writer = coordinator.writer();
        if (writer != null) {
            writer.flush();
        }
        sb.append("=== run.log ===\n").append(readText(new File(getFilesDir(), "run.log"), 2 * 1024 * 1024)).append("\n");
        String remote;
        if (!Shizuku.pingBinder()) {
            remote = "(Shizuku 未连接：无法读取 o3w.log / o3shadow_report.txt)";
        } else {
            try {
                remote = PayloadRunner.runShellSync(
                        "echo '=== o3w.log ==='; "
                                + "cat /data/local/tmp/o3w/o3w.log 2>/dev/null; "
                                + "echo '=== o3shadow_report ==='; "
                                + "cat /data/local/tmp/o3shadow_report.txt 2>/dev/null");
            } catch (Throwable t) {
                remote = "(读取 shell 日志失败: " + t + ")";
            }
        }
        sb.append("=== shell logs ===\n").append(remote).append("\n");
        return sb.toString();
    }

    File writeDiagnostics(String text) throws Exception {
        File dir = getExternalFilesDir(null);
        if (dir == null) {
            dir = getFilesDir();
        }
        File f = new File(dir, "o3root-diag-" + System.currentTimeMillis() + ".txt");
        FileOutputStream out = new FileOutputStream(f);
        OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
        w.write(text);
        w.close();
        return f;
    }

    private String readText(File f, int limit) {
        try {
            if (!f.isFile()) {
                return "(missing)";
            }
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[8192];
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            int n;
            while ((n = in.read(b)) > 0 && bos.size() < limit) {
                bos.write(b, 0, n);
            }
            in.close();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "(read failed: " + t + ")";
        }
    }

    void postDiagDone(File f) {
        ui.post(new DiagDone(this, f));
    }

    void diagDone(File f) {
        append("diagnostics -> " + f.getAbsolutePath());
        shareLog(f);
        Toast.makeText(this, "诊断包已生成", Toast.LENGTH_SHORT).show();
    }

    void diagnose() {
        if (rootOk && ksuOk) {
            return;
        }
        if (o1Profile && rootOk && !o1ShadowActive) {
            return;
        }
        String s = coordinator.logs().text();
        int mark = s.lastIndexOf("=== running payload");
        if (mark >= 0) {
            s = s.substring(mark);
        }
        String now = readBootId();
        if (runBootId != null && now != null && !runBootId.equals(now)) {
            append("诊断: 运行期间设备重启过（boot_id 变化）——请重新运行");
            return;
        }
        int vUaf = s.lastIndexOf("VERDICT NO_UAF_TRIGGER");
        int vRec = s.lastIndexOf("VERDICT NO_RECLAIM");
        if (vRec < 0) {
            vRec = s.lastIndexOf("PAGERECLAIM_MISS");
        }
        int vStale = s.lastIndexOf("VERDICT NO_STALE_LINK");
        int vOff = s.lastIndexOf("BAD_OFFSET");
        int vSlide = s.lastIndexOf("KSU_SKIP no_slide");
        int best = Math.max(Math.max(vUaf, vRec), Math.max(vStale, vOff));
        best = Math.max(best, vSlide);
        String tip = null;
        if (s.indexOf("O3W_PROFILE blocked") >= 0) {
            tip = "Wacom 载荷（o3w）拒绝了未验证配置——若为 yingtian beta，请确认内置 o3w 已完成转正重建；若为未验证候选机型请开启候选开关";
        } else if (best < 0) {
            if (s.indexOf("KSU_INSMOD_OUT:[rc=0") < 0 && s.indexOf("KSU_INSMOD_OUT") >= 0) {
                tip = "KSU 模块加载失败（insmod 返回非 0）——检查内核版本或已有其它 root 方案";
            } else if (s.indexOf("O3SHADOW_SYM got=0") >= 0) {
                tip = "影子表解析 KernelSU 模块符号失败（kallsyms 受限/SELinux 强制）——看 SELINUX_RESTORE 与 O3SHADOW_KLOG";
            } else if (s.indexOf("SELINUX_RESTORE rc=-") >= 0) {
                tip = "恢复 SELinux Enforcing 失败——系统仍为 Permissive，请回传日志";
            } else if (s.indexOf("KSU_PATCH symtabs=") >= 0 && s.indexOf("missing=0") < 0) {
                tip = "KSU 符号缺失——内核与内置模块版本不匹配";
            } else if (!rootOk) {
                tip = "载荷未取得成功标志，请查看上方日志";
            }
        } else if (best == vRec) {
            tip = "页回收失败——先清理后台应用再重试；连续失败建议重启设备";
        } else if (best == vUaf) {
            tip = "竞态未命中（UAF 未触发）——再点一次通常就能中";
        } else if (best == vStale) {
            tip = "内核对象状态异常（stale link 校验失败）——重试";
        } else if (best == vOff) {
            tip = "对象偏移不匹配——当前固件/内核可能不受支持";
        } else {
            tip = "未取到 KASLR slide——重试";
        }
        if (o1ShadowActive && tip == null && s.indexOf("O3SHADOW_LOAD rc=0") < 0) {
            tip = s.indexOf("O3SHADOW_ROLLBACK") >= 0
                    ? "影子表安装失败，KernelSU 已自动卸载（看 O3SHADOW_PREP/SYM/LOAD 与 o3shadow_report.txt）"
                    : "影子表未安装（看 O3SHADOW_* 标记与 /data/local/tmp/o3shadow_report.txt）";
        }
        if (tip != null) {
            append("诊断: " + tip);
        }
    }

    // ---- custom .ko (user supplied LKM) ----

    void pickKo() {
        if ((isPromotedBetaWacom() || wacomChain) && !o1ShadowActive) {
            if (isPromotedBetaWacom()) {
                append("Wacom 主链使用内置自适应模块；已选自定义 .ko 会保留但不参与（当前 beta 内核禁用默认链）");
                Toast.makeText(this, "Wacom 主链不参与自定义 .ko", Toast.LENGTH_SHORT).show();
            } else {
                append("Wacom 链使用内置自适应模块；已选自定义 .ko 会保留但不参与，关闭 Wacom 后可继续选择");
                Toast.makeText(this, "Wacom 链不参与自定义 .ko；关闭 Wacom 后可选择", Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (o1Profile && !o1ShadowActive) {
            append("O1 模式不支持自定义内核模块：sys_call_table 受 EL2 Stage-2 只读保护，"
                    + "KernelSU 系 LKM 的 hook 会让 pid1/zygote/adbd 的系统调用返回 -ENOSYS；"
                    + "本次 root 由 @o3p_rootd 提供");
            Toast.makeText(this, "O1 模式不支持自定义内核模块", Toast.LENGTH_SHORT).show();
            return;
        }
        if (running) {
            append("正在运行，稍后再选择内核模块");
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_KO);
            append("custom ko: 选择自定义 .ko 文件");
        } catch (Throwable t) {
            append("custom ko: 无法打开文件选择器 " + t);
        }
    }

    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_KO) {
            return;
        }
        if (res != RESULT_OK || data == null || data.getData() == null) {
            append("custom ko: 已取消选择");
            return;
        }
        Uri uri = data.getData();
        String label = displayName(uri);
        append("custom ko: 读取 " + label);
        new Thread(new KoReadTask(this, uri, label), "ko-read").start();
    }

    private String displayName(Uri uri) {
        String name = null;
        try {
            Cursor c = getContentResolver().query(uri, null, null, null, null);
            if (c != null) {
                try {
                    int idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (idx >= 0 && c.moveToFirst()) {
                        name = c.getString(idx);
                    }
                } finally {
                    c.close();
                }
            }
        } catch (Throwable ignored) {
        }
        if (name == null || name.length() == 0) {
            String p = uri.getPath();
            name = (p == null || p.lastIndexOf('/') < 0)
                    ? "custom.ko" : p.substring(p.lastIndexOf('/') + 1);
        }
        return name;
    }

    void postKoRead(String label, byte[] data, String err, KoResult r) {
        ui.post(new KoApplyTask(this, label, data, err, r));
    }

    void applyKoRead(String label, byte[] data, String err, KoResult r) {
        if (err != null || data == null || r == null) {
            customKoBytes = null;
            customKoLabel = null;
            customKoCheck = null;
            customKoForced = false;
            updateKoView();
            renderStatus();
            append("custom ko: 读取失败 " + (err == null ? "" : err) + "；继续使用自适应");
            return;
        }
        append("custom ko: " + label + " name=" + r.name
                + " vermagic=" + (r.vermagic.length() == 0 ? "?" : r.vermagic));
        if (o1ShadowActive) {
            applyO1KoRead(label, data);
            return;
        }
        if (r.level == CustomKo.FAIL) {
            append("custom ko: 兼容性验证未通过 — " + r.reason);
            customKoBytes = data;
            customKoLabel = label;
            customKoCheck = r;
            customKoForced = false;
            updateKoView();
            showKoFailDialog();
            return;
        }
        if (r.level == CustomKo.WARN) {
            append("custom ko: 兼容性警告 — " + r.reason);
        }
        adoptCustomKo(label, data, r, false);
    }

    private void showKoFailDialog() {
        try {
            dialogBuilder()
                    .setTitle("自定义 .ko 兼容性验证未通过")
                    .setMessage(customKoCheck.reason
                            + "。退回自适应将使用内置的 KernelSU / KernelSU-Next / SukiSU Ultra·Nova 模块（推荐）。")
                    .setPositiveButton("退回自适应", new KoChoice(this, KoChoice.FALLBACK))
                    .setNeutralButton("仍然尝试", new KoChoice(this, KoChoice.FORCE))
                    .setNegativeButton("取消", new KoChoice(this, KoChoice.CANCEL))
                    .show();
        } catch (Throwable t) {
            append("custom ko: 无法显示对话框 " + t + "；已退回自适应");
            clearCustomKo("兼容性验证未通过，已退回自适应");
        }
    }

    void koDialogChoice(int action) {
        if (action == KoChoice.FALLBACK) {
            clearCustomKo("已选择退回自适应（内置模块）");
        } else if (action == KoChoice.FORCE) {
            if (customKoBytes != null && customKoCheck != null) {
                append("custom ko: 用户选择仍然尝试（未通过验证）");
                adoptCustomKo(customKoLabel, customKoBytes, customKoCheck, true);
            }
        } else {
            clearCustomKo("已取消，继续使用自适应（内置模块）");
        }
    }

    void adoptCustomKo(String label, byte[] data, KoResult r, boolean forced) {
        customKoBytes = data;
        customKoLabel = label;
        customKoCheck = r;
        customKoForced = forced;
        customKoExtPath = CustomKoStore.persist(this, data, label, forced);
        if (customKoExtPath == null) {
            append("custom ko: 外部暂存失败");
        }
        updateKoView();
        renderStatus();
        append("custom ko: 已采用 " + label + (forced ? "（未通过验证，强制使用）" : "")
                + "；加载失败时载荷会自动退回内置模块；下次启动自动沿用");
    }

    void clearCustomKo(String why) {
        customKoBytes = null;
        customKoLabel = null;
        customKoCheck = null;
        customKoForced = false;
        customKoExtPath = null;
        CustomKoStore.delete(this);
        updateKoView();
        renderStatus();
        append("custom ko: " + why);
    }

    void clearKoFromLongPress() {
        if (customKoBytes == null) {
            append("custom ko: 当前为自适应模式，无需清除");
            return;
        }
        clearCustomKo("已清除自定义模块，恢复自适应（内置模块）");
        try {
            Toast.makeText(this, "已恢复自适应（内置模块）", Toast.LENGTH_SHORT).show();
        } catch (Throwable ignored) {
        }
    }

    void restoreCustomKo() {
        CustomKoStore.Stored s = CustomKoStore.load(this);
        if (s == null) {
            return;
        }
        if (s.error != null) {
            CustomKoStore.delete(this);
            append("custom ko: " + s.error);
            return;
        }
        KoResult r = CustomKo.validate(s.data, System.getProperty("os.version", ""));
        if (r.level == CustomKo.FAIL && !s.forced) {
            CustomKoStore.delete(this);
            append("custom ko: 上次选择的文件未通过验证（" + r.reason + "），已清除");
            return;
        }
        customKoBytes = s.data;
        customKoLabel = s.label;
        customKoCheck = r;
        customKoForced = s.forced;
        customKoExtPath = s.file.getAbsolutePath();
        updateKoView();
        append("custom ko: 已恢复上次选择 " + s.label
                + (s.forced ? "（强制）" : "") + " name=" + r.name);
    }

    void updateKoView() {
        if (koView == null) {
            return;
        }
        updateKoPickView();
        if (clearKoView != null) {
            clearKoView.setVisibility(customKoBytes != null ? View.VISIBLE : View.GONE);
        }
        if ((isPromotedBetaWacom() || wacomChain) && !o1Profile) {
            if (isPromotedBetaWacom()) {
                koView.setText(customKoBytes == null
                        ? "Wacom 主链默认使用内置自适应模块"
                        : "Wacom 主链不参与自定义模块（" + customKoLabel + " 已保留）");
                koView.setTextColor(MUTED);
            } else {
                koView.setText(customKoBytes == null
                        ? "Wacom 链默认使用内置自适应模块"
                        : "Wacom 链不参与自定义模块（" + customKoLabel + " 已保留）");
                koView.setTextColor(WARN);
            }
            return;
        }
        if (o1ShadowActive) {
            String fork = (o1Adaptive && mgrFork != null)
                    ? DeviceNames.friendlyFork(mgrFork) : "KernelSU";
            String mode = o1Adaptive ? "自适应" : "传统";
            if (customKoBytes != null && o1KoCheck != null) {
                String s = "O1 自定义：" + customKoLabel + "（" + mode + "，影子模式）";
                if (customKoForced) {
                    s = s + " ⚠ 强制使用";
                    koView.setTextColor(WARN);
                } else if (o1KoCheck.level == CustomKo.WARN) {
                    s = s + " ⚠ 同系列不同构建";
                    koView.setTextColor(WARN);
                } else {
                    s = s + " ✔ 验证通过";
                    koView.setTextColor(OK);
                }
                koView.setText(s);
            } else {
                koView.setText("影子系统调用表 + 内置 " + fork + "（" + mode + "模式）");
                koView.setTextColor(MUTED);
            }
            return;
        }
        if (o1Profile) {
            koView.setText("O1 宽松模式不加载 LKM（由 @o3p_rootd 提供 root）");
            koView.setTextColor(MUTED);
            return;
        }
        if (customKoBytes == null || customKoCheck == null) {
            koView.setText("自适应（KSU / Next / SukiSU Ultra·Nova）");
            koView.setTextColor(MUTED);
            return;
        }
        String s = "自定义：" + customKoLabel;
        if (customKoForced) {
            s = s + " ⚠ 未通过验证（强制）";
            koView.setTextColor(WARN);
        } else if (customKoCheck.level == CustomKo.FAIL) {
            s = s + " ⚠ 未通过验证（待选择）";
            koView.setTextColor(WARN);
        } else if (customKoCheck.level == CustomKo.WARN) {
            s = s + " ⚠ 同系列不同构建";
            koView.setTextColor(WARN);
        } else {
            s = s + " ✔ " + customKoCheck.kernelRelease;
            koView.setTextColor(OK);
        }
        koView.setText(s);
    }

    private void updateKoPickView() {
        if (koPickView == null) {
            return;
        }
        boolean wacomActive = (isPromotedBetaWacom() || wacomChain) && !o1ShadowActive;
        boolean blocked = (o1Profile && !o1ShadowActive) || wacomActive;
        String label;
        if (wacomActive) {
            label = "Wacom 已接管";
        } else if (blocked) {
            label = "O1 不支持";
        } else {
            label = "选择 .ko";
        }
        koPickView.setText(label);
        koPickView.setTextColor(blocked ? MUTED : ACCENT);
        koPickView.setBackground(roundStroked(CHIP_BG, 8, CHIP_EDGE));
        koPickView.setAlpha(blocked ? 0.55f : 1f);
    }

    void updateO1ModeView() {
        if (o1ModeView == null) {
            return;
        }
        o1ModeView.setText(o1Adaptive
                ? "自适应（实验性，按已装管理器自动匹配分支）"
                : "传统（tiann + 影子表，推荐）");
        o1ModeView.setTextColor(o1Adaptive ? WARN : MUTED);
    }

    void updateWacomModeView() {
        if (wacomModeView == null) {
            return;
        }
        String fp = curFp();
        String kv = curKv();
        if (o1ShadowActive) {
            if (wacomDivider != null) {
                wacomDivider.setVisibility(View.VISIBLE);
            }
            if (wacomRow != null) {
                wacomRow.setVisibility(View.VISIBLE);
            }
            if (wacomTitleView != null) {
                wacomTitleView.setText("Wacom 实验链（CVE-2026-99491）");
            }
            wacomModeView.setText("O1 影子模式下已禁用（点按查看说明）");
            wacomModeView.setTextColor(MUTED);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(false);
                wacomSwitch.setAlpha(0.45f);
            }
            return;
        }
        if (o1Profile && !O1Profile.supportsWacom(kv)) {
            if (wacomDivider != null) {
                wacomDivider.setVisibility(View.GONE);
            }
            if (wacomRow != null) {
                wacomRow.setVisibility(View.GONE);
            }
            return;
        }
        if (wacomDivider != null) {
            wacomDivider.setVisibility(View.VISIBLE);
        }
        if (wacomRow != null) {
            wacomRow.setVisibility(View.VISIBLE);
        }
        boolean promotedBeta = KernelPolicy.isPromotedBetaWacom(fp, kv);
        boolean unverifiedBeta = KernelPolicy.isUnverifiedBetaWacom(fp, kv);
        if (wacomTitleView != null) {
            if (promotedBeta) {
                wacomTitleView.setText("Wacom 主链（CVE-2026-99491）");
            } else if (KernelPolicy.isBetaO3(kv)) {
                wacomTitleView.setText("Wacom 候选链（CVE-2026-99491）");
            } else {
                wacomTitleView.setText("Wacom 实验链（CVE-2026-99491）");
            }
        }
        boolean ready = assets != null && assets.hasWacom();
        if (!ready) {
            wacomModeView.setText("组件缺失，当前不可用");
            wacomModeView.setTextColor(WARN);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(false);
                wacomSwitch.setAlpha(0.45f);
            }
            return;
        }
        if (o1Profile) {
            wacomModeView.setText(wacomChain
                    ? "已开启（O1 未经真机验证，点按关闭）"
                    : "已关闭（O1 未经真机验证）");
            wacomModeView.setTextColor(WARN);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(wacomChain);
                wacomSwitch.setAlpha(1f);
            }
            return;
        }
        if (promotedBeta) {
            wacomModeView.setText("已默认启用（yingtian beta 主链；CVE-2026-98260 已修复；点按查看说明）");
            wacomModeView.setTextColor(ACCENT);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(true);
                wacomSwitch.setAlpha(0.65f);
            }
            return;
        }
        if (unverifiedBeta) {
            wacomModeView.setText(wacomChain
                    ? "已开启（lhasa beta 静态候选，未真机验证）"
                    : "已关闭（lhasa beta 默认链已禁用，静态候选未真机验证）");
            wacomModeView.setTextColor(WARN);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(wacomChain);
                wacomSwitch.setAlpha(1f);
            }
            return;
        }
        if (KernelPolicy.isBetaO3(kv)) {
            wacomModeView.setText("当前设备不支持此 beta 内核");
            wacomModeView.setTextColor(BAD);
            if (wacomSwitch != null) {
                wacomSwitch.setChecked(false);
                wacomSwitch.setAlpha(0.45f);
            }
            return;
        }
        wacomModeView.setText(wacomChain
                ? "已开启（当前使用 CVE-2026-99491 实验链）"
                : "已关闭（当前使用 CVE-2026-98260 默认链）");
        wacomModeView.setTextColor(wacomChain ? WARN : MUTED);
        if (wacomSwitch != null) {
            wacomSwitch.setChecked(wacomChain);
            wacomSwitch.setAlpha(1f);
        }
    }

    void onWacomModeClicked() {
        String fp = curFp();
        String kv = curKv();
        if (o1ShadowActive) {
            append("O1 影子模式：Wacom 链已禁用（影子表与 Wacom 链组合尚未验证）");
            dialogBuilder()
                    .setTitle("O1 影子模式暂不支持 Wacom 链")
                    .setMessage("当前 O1 精确内核走影子表链，Wacom 链与影子表的组合尚未经过真机验证。\n\n"
                            + "为避免在未验证路径上改写内核对象，O1 影子模式已禁用 Wacom 开关，本次仍使用影子表链。\n\n"
                            + "已保存的开关偏好不会被清除，不影响后续状态恢复。")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        if (o1Profile && !O1Profile.supportsWacom(kv)) {
            append("Wacom 链仅支持 O3（yingtian / lhasa）与 O1 当前内核，O1 旧代内核不可用");
            return;
        }
        boolean ready = assets != null && assets.hasWacom();
        if (!ready) {
            append("Wacom 链组件缺失，无法开启");
            return;
        }
        if (KernelPolicy.isPromotedBetaWacom(fp, kv)) {
            showWacomPromotedInfo();
            return;
        }
        if (KernelPolicy.isBetaO3(kv) && !KernelPolicy.isUnverifiedBetaWacom(fp, kv)) {
            append("Wacom 链：beta 内核仅支持 yingtian / lhasa");
            return;
        }
        if (wacomChain) {
            setWacomChain(false);
            if (KernelPolicy.isUnverifiedBetaWacom(fp, kv)) {
                append("Wacom 候选链：已关闭（lhasa beta 内核已禁用 CVE-2026-98260 默认链）");
            } else {
                append("Wacom 链：已关闭（回到默认链）");
            }
            return;
        }
        showWacomWarning();
    }

    void setWacomChain(boolean on) {
        String fp = curFp();
        String kv = curKv();
        if (KernelPolicy.isPromotedBetaWacom(fp, kv)) {
            wacomChain = true;
            updateWacomModeView();
            updateKoView();
            renderStatus();
            return;
        }
        wacomChain = on;
        String key = KernelPolicy.wacomPrefKey(fp, kv);
        if (key == null && o1Profile) {
            key = KernelPolicy.PREF_KEY_WACOM_LEGACY;
        }
        if (key != null) {
            getSharedPreferences(PREFS, 0).edit().putBoolean(key, on).apply();
        }
        updateWacomModeView();
        updateKoView();
        if (KernelPolicy.isBetaO3(kv)) {
            boolean oldLog = firmwareLog;
            firmwareLog = false;
            checkFirmware(running || safeAbort || ksuOk);
            firmwareLog = oldLog;
        }
        renderStatus();
    }

    void confirmWacomEnable() {
        String fp = curFp();
        String kv = curKv();
        setWacomChain(true);
        if (KernelPolicy.isUnverifiedBetaWacom(fp, kv)) {
            append("Wacom 候选链：已开启（lhasa beta 静态候选，未真机验证；独立保存直至手动关闭）");
        } else {
            append("Wacom 链：已开启（CVE-2026-99491 实验链，保持生效直至手动关闭）");
        }
    }

    void showWacomPromotedInfo() {
        dialogBuilder()
                .setTitle("yingtian beta：Wacom 主链（CVE-2026-99491）")
                .setMessage("当前 yingtian beta 内核（gc3cd730ba182）已修复默认链（CVE-2026-98260），"
                        + "本版本已默认启用并锁定 CVE-2026-99491 · Wacom 主链：\n\n"
                        + "• 提权瞬间会短暂接管内核 file_systems 并在加载模块前自动还原校验；\n"
                        + "• 每次冷启动仅可尝试一次，失败可能需要重启设备，且本次忽略自定义 .ko；\n"
                        + "• 已知存在非致命 cred 窗口 Oops（不影响本次启动与日常使用）；\n"
                        + "• 伴生 LSPosed / SELinux 隐藏默认关闭，可按需在下方开关自行开启。\n\n"
                        + "该内核无法切回默认链，因此本开关保持开启。")
                .setPositiveButton("知道了", null)
                .show();
    }

    void showWacomWarning() {
        if (o1Profile) {
            showWacomO1Warning();
            return;
        }
        boolean unverifiedBeta = isUnverifiedBetaWacom();
        dialogBuilder()
                .setTitle(unverifiedBeta
                        ? "开启 Wacom 候选链（lhasa beta，未真机验证）"
                        : "开启 Wacom 实验链（CVE-2026-99491）")
                .setMessage((unverifiedBeta
                        ? "开启后将使用 CVE-2026-99491 · Wacom 候选链（lhasa beta）：\n\n"
                        : "开启后将切换为 CVE-2026-99491 · Wacom 实验链，替代 CVE-2026-98260 默认链：\n\n")
                        + "• 无僵尸进程与 POSIX timer，避免 reap 触发的 rb_next 内核崩溃；\n"
                        + "• 提权瞬间会短暂接管内核 file_systems 并在加载模块前自动还原校验；\n"
                        + "• 每次冷启动仅可尝试一次，失败可能需要重启设备，且本次忽略自定义 .ko。\n\n"
                        + (unverifiedBeta ? "⚠ 当前为 lhasa beta 候选内核（gc3cd730ba182）：\n"
                                + "• lhasa（18 Fold）仅静态确认 Wacom/HID 代码与旧 O3 内核一致，尚未在 beta 真机验证；\n"
                                + "• 默认链（CVE-2026-98260）在该内核已修复，本版已禁用，失败不会回退默认链；\n"
                                + "• 伴生 LSPosed / SELinux 隐藏默认关闭，可按需在下方开关自选（开启后同时隐藏 selinuxfs 与 Netlink 标签）；失败可能重启或 panic，请确认可恢复再试。\n\n" : "")
                        + "确定要开启吗？开启后将保持生效，直到手动关闭。")
                .setPositiveButton("确认开启", new WacomEnable(this))
                .setNegativeButton("取消", null)
                .show();
    }

    void showWacomO1Warning() {
        CheckBox cb = new CheckBox(this);
        cb.setText("我已了解：O1 上该链仅经过静态反汇编标定，未在真机验证；"
                + "运行后若偏移或时序不匹配，可能导致重启、panic，极端情况需要 fastboot/EDL 恢复；"
                + "我确认这台设备可以自行恢复。");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        box.setPadding(p, dp(4), p, 0);
        box.addView(cb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = dialogBuilder();
        b.setTitle("O1 Wacom 实验链（CVE-2026-99491，未经真机验证）");
        b.setMessage("这是仅按 O1 当前内核放行的实验路径：\n"
                + "• 结构体偏移已用 O1/O3 反汇编 + O3 BTF 静态核对（与 O3 一致），"
                + "但整链时序/竞态未在 O1 硬件上跑过；\n"
                + "• 首次运行会短暂接管内核 file_systems 并自动还原；失败可能需重启，"
                + "不写分区、重启即恢复；\n"
                + "• O1 上由 @o3p_rootd 提供 root；该路径不加载 O3 内置 KernelSU 模块，"
                + "后续是否交接 KSU 以实际运行日志为准；\n"
                + "• 仅建议测试机使用，主力机请勿开启。\n\n"
                + "勾选下方确认后才能开启。");
        b.setView(box);
        b.setPositiveButton("确认开启（实验）", new WacomEnable(this));
        b.setNegativeButton("取消", null);
        AlertDialog d = b.show();
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        pos.setEnabled(false);
        cb.setOnCheckedChangeListener(new WacomO1Check(pos));
    }

    void updateLspModeView() {
        if (lspModeView == null) {
            return;
        }
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        boolean hasComp = assets != null && assets.has(AssetStore.COMPANION_KO);
        if (!hasComp) {
            lspModeView.setText("伴生模块（o3selhide.ko）缺失，当前不可用");
            lspModeView.setTextColor(WARN);
            if (lspSwitch != null) {
                lspSwitch.setChecked(false);
                lspSwitch.setAlpha(0.45f);
            }
            return;
        }
        if (!CompanionPolicy.supportsLspToggle(fp, kv)) {
            lspModeView.setText("当前机型/内核不支持（固定 enable_lsp=0，仅 v9 状态页与 seqno）");
            lspModeView.setTextColor(MUTED);
            if (lspSwitch != null) {
                lspSwitch.setChecked(false);
                lspSwitch.setAlpha(0.45f);
            }
            return;
        }
        boolean eff = CompanionPolicy.effectiveEnableLsp(fp, kv, companionEnableLsp);
        boolean lhasa = fp.contains("/lhasa/");
        if (CompanionPolicy.isBetaO3Profile(fp, kv)) {
            if (eff) {
                lspModeView.setText(lhasa
                        ? "已开启（enable_lsp=1；lhasa beta 未真机验证；同时隐藏 selinuxfs 与 Netlink 标签）"
                        : "已开启（enable_lsp=1；同时隐藏 selinuxfs 与 Netlink 标签，Duck / Maple 实测消除 SELinux 告警）");
                lspModeView.setTextColor(WARN);
            } else {
                lspModeView.setText("已关闭（beta 默认关闭；ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）");
                lspModeView.setTextColor(MUTED);
            }
        } else {
            if (eff) {
                lspModeView.setText(lhasa
                        ? "已开启（enable_lsp=1；lhasa 同内核默认开启，未单独验证；隐藏 selinuxfs 与 Netlink 标签）"
                        : "已开启（enable_lsp=1；已验证默认开启；同时隐藏 selinuxfs 与 Netlink 标签）");
                lspModeView.setTextColor(MUTED);
            } else {
                lspModeView.setText("已关闭（enable_lsp=0；保持 v9 状态页与 seqno 回退，ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏）");
                lspModeView.setTextColor(WARN);
            }
        }
        if (lspSwitch != null) {
            lspSwitch.setChecked(eff);
            lspSwitch.setAlpha(1f);
        }
    }

    void onLspModeClicked() {
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        if (assets == null || !assets.has(AssetStore.COMPANION_KO)) {
            append("伴生模块（o3selhide.ko）缺失，无法切换 enable_lsp");
            return;
        }
        if (!CompanionPolicy.supportsLspToggle(fp, kv)) {
            append("伴生 LSPosed / SELinux 隐藏：当前机型/内核不支持开启，保持 enable_lsp=0");
            return;
        }
        if (CompanionPolicy.effectiveEnableLsp(fp, kv, companionEnableLsp)) {
            setCompanionEnableLsp(false, true);
            return;
        }
        showLspEnableWarning();
    }

    void setCompanionEnableLsp(boolean on, boolean logChange) {
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        String key = CompanionPolicy.prefKey(kv);
        boolean eff = CompanionPolicy.effectiveEnableLsp(fp, kv, on);
        companionEnableLsp = eff;
        if (key != null && CompanionPolicy.supportsLspToggle(fp, kv)) {
            getSharedPreferences(PREFS, 0).edit().putBoolean(key, eff).apply();
        }
        updateLspModeView();
        updateCompanionGate();
        if (KernelPolicy.isBetaO3(kv)) {
            boolean oldLog = firmwareLog;
            firmwareLog = false;
            checkFirmware(running || safeAbort || ksuOk);
            firmwareLog = oldLog;
        }
        renderStatus();
        if (logChange) {
            String bootHint = (ksuOk || rootOk) ? "；模块参数仅加载期生效，需重启后重新提权才变更" : "";
            if (eff) {
                append("伴生 LSPosed / SELinux 隐藏：已开启（enable_lsp=1；同时隐藏 selinuxfs 与 Netlink 的 ksu/ksu_file/lsposed_file 标签"
                        + bootHint + "）");
            } else {
                append("伴生 LSPosed / SELinux 隐藏：已关闭（enable_lsp=0，保持 v9 状态页与 seqno 回退；ksu 标签仍隐藏，lsposed_file 与 LSPosed 探针不隐藏"
                        + bootHint + "）");
            }
        }
    }

    void showLspEnableWarning() {
        String fp = Build.FINGERPRINT == null ? "" : Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        boolean beta = CompanionPolicy.isBetaO3Profile(fp, kv);
        boolean lhasa = fp.contains("/lhasa/");
        String betaNote = "";
        if (beta) {
            if (lhasa) {
                betaNote = "⚠ 当前为 lhasa beta 候选内核（gc3cd730ba182）：\n"
                        + "• 本开关仅控制伴生参数 enable_lsp，不会绕过 beta Wacom-only 门禁（默认链仍禁用）；\n"
                        + "• lhasa（18 Fold）beta 尚未进行真机验证，请确认可恢复后再决定是否开启。\n\n";
            } else {
                betaNote = "⚠ 当前为 yingtian beta 内核（gc3cd730ba182，Wacom 主链）：\n"
                        + "• 本开关仅控制伴生参数 enable_lsp，不影响 Wacom 主链门禁（默认链仍禁用）；\n"
                        + "• yingtian beta 已完成本地真机实测，仍保持默认关闭，是否开启由使用者自行决定。\n\n";
            }
        }
        String bootNote = (ksuOk || rootOk)
                ? "提示：enable_lsp 为内核模块加载期只读参数，当前开机已加载的模块不会热切换，需重启后重新提权才生效。\n\n"
                : "";
        dialogBuilder()
                .setTitle("开启伴生 LSPosed / SELinux 隐藏（enable_lsp=1）")
                .setMessage("开启后将在提权加载 o3selhide.ko 时传入 enable_lsp=1：\n\n"
                        + "• 对 uid≥10000 改写传统 selinuxfs / LSPosed 探针（apk_data execute、system_server/self execmem）；探针注册失败时自动回退 v9 行为；\n"
                        + "• 同时规范化 selinux_inode_setxattr 的返回：ksu/ksu_file 标签始终处理，开启本开关还处理 lsposed_file；\n"
                        + "• yingtian beta 实测可消除 Duck Build 1200 与 Maple 中的 SELinux / LSPosed 告警（第三方 Zygisk、HMA、无障碍或 ADB 等环境项不在本模块处理范围）。\n\n"
                        + betaNote
                        + bootNote
                        + "确定要开启吗？开启后将保持生效，直到手动关闭。")
                .setPositiveButton("确认开启", new LspEnable(this))
                .setNegativeButton("取消", null)
                .show();
    }

    void onO1ModeClicked() {
        if (!o1ShadowActive) {
            append("O1 当前不是精确内核构建，无法切换内核模块模式");
            return;
        }
        if (o1Adaptive) {
            setO1Adaptive(false);
            append("O1 模块模式：已切回传统（tiann）");
        } else {
            showO1AdaptiveWarning();
        }
    }

    void showO1AdaptiveWarning() {
        CheckBox cb = new CheckBox(this);
        cb.setText("我已了解：自适应模式为实验性，按已装管理器选择 KernelSU 分支，"
                + "非 tiann 分支尚未在 O1 真机验证；失败会自动卸载 LKM，不写分区，重启可恢复。");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        box.setPadding(p, dp(4), p, 0);
        box.addView(cb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = dialogBuilder();
        b.setTitle("开启 O1 自适应模块模式（实验性）");
        b.setMessage("按当前安装的管理器自动选择 KernelSU 分支（KernelSU / KernelSU-Next / "
                + "SukiSU-Ultra / SukiSU-Nova）：\n"
                + "• 影子系统调用表仍会接管，失败时自动卸载 LKM 并重启可恢复；\n"
                + "• 非 tiann 分支尚未在 O1 真机验证；\n"
                + "• 自定义 .ko 需先通过兼容性校验。");
        b.setView(box);
        b.setPositiveButton("确认开启", new O1AdaptiveStart(this));
        b.setNegativeButton("取消", null);
        AlertDialog d = b.show();
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        pos.setEnabled(false);
        cb.setOnCheckedChangeListener(new O1AdaptiveCheck(pos));
    }

    void startAfterAdaptiveWarning() {
        setO1Adaptive(true);
        append("O1 模块模式：已开启自适应（实验性）");
    }

    void setO1Adaptive(boolean v) {
        o1Adaptive = v;
        getSharedPreferences(PREFS, 0).edit().putBoolean("o1_adaptive", v).apply();
        updateO1ModeView();
        updateKoView();
        renderStatus();
    }

    void applyO1KoRead(String label, byte[] data) {
        o1KoCheck = O1LkmValidator.validate(data, System.getProperty("os.version", ""));
        customKoBytes = data;
        customKoLabel = label;
        customKoForced = false;
        customKoExtPath = CustomKoStore.persist(this, data, label, false);
        updateKoView();
        renderStatus();
        append("O1 自定义模块：" + label + " — "
                + (o1KoCheck.level == CustomKo.FAIL ? "不通过"
                   : (o1KoCheck.level == CustomKo.WARN ? "警告" : "通过"))
                + "：" + o1KoCheck.reason);
        dialogBuilder()
                .setTitle(o1KoCheck.level == CustomKo.FAIL
                        ? "O1 自定义模块兼容性：不通过"
                        : "O1 自定义模块兼容性：" + (o1KoCheck.level == CustomKo.OK ? "通过" : "警告"))
                .setMessage(o1KoCheck.report)
                .setPositiveButton(o1KoCheck.level == CustomKo.FAIL ? "仍然尝试" : "采用",
                        new O1KoAdopt(this))
                .setNeutralButton("退回自适应", new O1KoClear(this))
                .setNegativeButton("取消", null)
                .show();
    }

    void adoptO1Ko() {
        if (customKoBytes == null) {
            return;
        }
        customKoForced = o1KoCheck != null && o1KoCheck.level == CustomKo.FAIL;
        customKoExtPath = CustomKoStore.persist(this, customKoBytes, customKoLabel, customKoForced);
        updateKoView();
        renderStatus();
        append("O1 自定义模块: 已采用 " + customKoLabel
                + (customKoForced ? "（未通过验证，强制使用）" : ""));
    }

    void clearO1Ko() {
        clearCustomKo("O1 已退回自适应内置模块");
    }

    public void launchManager() {
        String pkg = mgrPkg != null ? mgrPkg : "me.weishu.kernelsu";
        String comp = oneLine(PayloadRunner.runShellSync(
                "cmd package resolve-activity --brief " + pkg + " 2>/dev/null | tail -1"));
        String target = comp.indexOf('/') > 0 ? comp : (pkg + "/.ui.MainActivity");
        String out = PayloadRunner.runShellSync(
                "am start -W -n " + target + " 2>&1 | head -6");
        append("am start -> " + oneLine(out) + " [" + target + "]");
        boolean bad = out == null || out.indexOf("Error") >= 0 || out.indexOf("Exception") >= 0
                || out.indexOf("Warning") >= 0;
        if (bad) {
            try {
                Intent i = new Intent(Intent.ACTION_MAIN);
                i.addCategory(Intent.CATEGORY_LAUNCHER);
                i.setPackage(pkg);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                startActivity(i);
                append("intent 兜底已发送");
            } catch (Throwable t) {
                append("intent 兜底失败: " + t);
            }
        }
        String top = PayloadRunner.runShellSync(
                "dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity");
        append("top -> " + oneLine(top));
    }

    void openShizuku() {
        String pkg = "moe.shizuku.privileged.api";
        Intent i = null;
        try {
            i = getPackageManager().getLaunchIntentForPackage(pkg);
        } catch (Throwable ignored) {
        }
        if (i == null) {
            i = new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + pkg));
        }
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
            append("打开 Shizuku：启动 " + pkg);
        } catch (Throwable t) {
            append("打开 Shizuku 失败: " + t);
        }
    }

    private static String oneLine(String s) {
        if (s == null) {
            return "";
        }
        return s.trim().replace('\n', ' ');
    }
}
