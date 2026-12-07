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
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.ref.WeakReference;
import java.util.ArrayList;

import rikka.shizuku.Shizuku;

public class Main extends Activity implements PayloadSink {

    // palette, filled by applyPalette() from the current system night mode
    private int BG, CARD, CARD_EDGE, TEXT, MUTED, ACCENT, WARN, LOG, OK, BAD;
    private int DEV, LOG_BG, LOG_EDGE, BTN_TEXT;

    private LinearLayout rootView;
    private LinearLayout cardView;
    private TextView titleView, subView, devView, warnView, logTitleView;
    private boolean binderAlive;
    private boolean lastNight;

    private TextView tvShizuku;
    private TextView tvChain;
    private TextView tvSelinux;
    private TextView tvKsu;
    private TextView tvPhase;
    private TextView logView;
    private ScrollView logScroll;
    private Button btn;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder logBuf = new StringBuilder();
    private LogWriter logWriter;
    private boolean autoFollowLog = true;
    private boolean userTouchingLog;
    private boolean programmaticScroll;
    private final ArrayList<String> logLines = new ArrayList<>();
    private int logFilter;
    private TextView logFilterView;
    private TextView copyView;
    private TextView exportView;
    private TextView diagView;
    private String payloadPath;
    private TextView koView;
    private TextView koPickView;
    private TextView clearKoView;
    private byte[] customKoBytes;
    private String customKoLabel;
    private String customKoExtPath;
    private KoResult customKoCheck;
    private boolean customKoForced;
    private boolean running;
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
    private final RunStatus status = new RunStatus();
    private byte[] shadowKoBytes;
    private int o1ShadowUid;
    private byte[] companionKoBytes;
    private boolean wacomChain;
    private TextView wacomModeView;
    private byte[] wacomBinBytes;
    private byte[] wacomFixcredBytes;
    private byte[] wacomFsfixBytes;
    private byte[] wacomRelinkBytes;
    private TextView o1ModeView;
    private O1LkmValidator o1KoCheck;

    static final String EXPECT_FP =
            "Xiaomi/yingtian/yingtian:17/CP2A.260605.016/OS4.0.16.0.XBMCNXM:user/release-keys";
    static final String EXPECT_KERNEL =
            "6.18.21-android17-5-g805aa6adea19-abogki565292102-4k";
    /* O1 (XRING) device/kernel matching lives in O1Profile. */
    static final String WARN_DEFAULT = RunStatus.DEFAULT_WARNING;

    private static final int REQ_KO = 1002;
    static final String KO_FILE = "custom-ko.ko";
    static final String KO_META = "custom-ko.meta";
    static final String PREFS = "o3root";

    private static WeakReference<Main> INSTANCE = new WeakReference<>(null);
    private BindListener bindListener;
    private PermListener permListener;

    static Main instance() {
        return INSTANCE.get();
    }

    protected void onCreate(Bundle b) {
        super.onCreate(b);
        INSTANCE = new WeakReference<>(this);
        logWriter = new LogWriter(new File(getFilesDir(), "run.log"));
        payloadPath = getApplicationInfo().nativeLibraryDir + "/libo3p.so";
        applyPalette();
        lastNight = isNight();
        setContentView(buildUi());
        applyWindowTheme();
        append("Oxygen Root v" + BuildInfo.VERSION + " · CVE-2026-98260");
        append("payload=" + payloadPath);
        if (BuildInfo.O1_SHADOW) {
            shadowKoBytes = loadAsset("o3ksu_shadow.ko");
            if (shadowKoBytes == null) {
                o1Shadow = false;
                append("O1 shadow build：垫片资产缺失，已回退 O1 skip-KSU 模式");
            } else {
                o1Shadow = true;
                append("O1 shadow build（垫片 " + shadowKoBytes.length + " B）");
            }
        }
        companionKoBytes = loadAsset("o3selhide.ko");
        if (companionKoBytes == null) {
            append("status companion：资产缺失，SELinux status 隐藏不可用");
        } else {
            append("status companion（" + companionKoBytes.length + " B）");
        }
        wacomBinBytes = loadAsset("o3w");
        wacomFixcredBytes = loadAsset("fixcred.ko");
        wacomFsfixBytes = loadAsset("fsfix.ko");
        wacomRelinkBytes = loadAsset("ksu_relink");
        wacomChain = getSharedPreferences(PREFS, 0).getBoolean("wacom_chain", false);
        if (wacomBinBytes != null && wacomFixcredBytes != null && wacomFsfixBytes != null
                && wacomRelinkBytes != null) {
            append("wacom chain（实验性）: 资产就绪 " + wacomBinBytes.length + " B");
        }
        o1Adaptive = getSharedPreferences(PREFS, 0).getBoolean("o1_adaptive", false);
        restoreCustomKo();
        checkFirmware();
        updateWacomModeView();
        updateKoView();
        bindListener = new BindListener(this);
        permListener = new PermListener(this);
        Shizuku.addBinderReceivedListenerSticky(bindListener);
        Shizuku.addBinderDeadListener(bindListener);
        Shizuku.addRequestPermissionResultListener(permListener);
        uiBinder(Shizuku.pingBinder());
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
        renderStatus();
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
            String id = readBootId();
            if (id != null && !id.equals(safeAbortBootId)) {
                safeAbort = false;
                safeAbortBootId = null;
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
        if (logWriter != null) {
            logWriter.close();
            logWriter = null;
        }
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
            /* liquid-oxygen (LOX) palette: deep navy surfaces, ice-blue accents */
            BG = 0xFF060B12; CARD = 0xFF0C1620; CARD_EDGE = 0xFF1C3040;
            TEXT = 0xFFE8F6FF; MUTED = 0xFF8FB0C4; DEV = 0xFF6E93A8;
            ACCENT = 0xFF3DB8FF; WARN = 0xFFFFC857;
            LOG = 0xFFC2E2F2; LOG_BG = 0xFF08121B; LOG_EDGE = 0xFF18303F;
            BTN_TEXT = 0xFF02131D; OK = 0xFF7BE0FF; BAD = 0xFFFF7A8E;
        } else {
            /* liquid-oxygen (LOX) palette, light variant */
            BG = 0xFFF2FAFF; CARD = 0xFFFFFFFF; CARD_EDGE = 0xFFD3E7F4;
            TEXT = 0xFF0A1B26; MUTED = 0xFF47616F; DEV = 0xFF54707F;
            ACCENT = 0xFF0B7FC4; WARN = 0xFFB45309;
            LOG = 0xFF22394A; LOG_BG = 0xFFF6FBFE; LOG_EDGE = 0xFFD3E7F4;
            BTN_TEXT = 0xFFFFFFFF; OK = 0xFF0C86A8; BAD = 0xFFC0392B;
        }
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
        titleView.setTextColor(TEXT);
        subView.setTextColor(MUTED);
        devView.setTextColor(DEV);
        logTitleView.setTextColor(MUTED);
        logScroll.setBackground(roundStroked(LOG_BG, 12, LOG_EDGE));
        logView.setTextColor(LOG);
        if (supView != null) {
            supView.setTextColor(MUTED);
        }
        for (TextView ml : mutedLabels) {
            ml.setTextColor(MUTED);
        }
        if (logView != null && !logLines.isEmpty()) {
            rebuildLogView();
        }
        btn.setBackground(round(ACCENT, 14));
        btn.setTextColor(BTN_TEXT);
        if (koView != null) {
            updateKoView();
        }
        updateKoPickView();
        if (clearKoView != null) {
            clearKoView.setTextColor(WARN);
        }
        updateO1ModeView();
        updateWacomModeView();
        if (logFilterView != null) {
            logFilterView.setTextColor(ACCENT);
        }
        if (copyView != null) {
            copyView.setTextColor(ACCENT);
        }
        if (exportView != null) {
            exportView.setTextColor(ACCENT);
        }
        if (diagView != null) {
            diagView.setTextColor(ACCENT);
        }
        renderStatus();
        applyWindowTheme();
        if (binderAlive && !running) {
            probeState();
        }
    }

    public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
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

    private LinearLayout statusRow(String label, TextView value) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));
        TextView l = text(label, 13, MUTED, false);
        mutedLabels.add(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(l, lp);
        value.setTextSize(13);
        value.setTextColor(TEXT);
        row.addView(value, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        return row;
    }

    private int toneColor(int tone) {
        switch (tone) {
            case RunStatus.OK:
                return OK;
            case RunStatus.WARN:
                return WARN;
            case RunStatus.BAD:
                return BAD;
            case RunStatus.ACCENT:
                return ACCENT;
            case RunStatus.NORMAL:
                return TEXT;
            default:
                return MUTED;
        }
    }

    private static int toneRank(int tone) {
        switch (tone) {
            case RunStatus.BAD:
                return 5;
            case RunStatus.WARN:
                return 4;
            case RunStatus.ACCENT:
                return 3;
            case RunStatus.OK:
                return 2;
            case RunStatus.MUTED:
                return 1;
            default:
                return 0;
        }
    }

    private static int worse(int a, int b) {
        return toneRank(a) >= toneRank(b) ? a : b;
    }

    /** Chain row is configuration, not a probe result. */
    private void updateChainStatus() {
        if (o1ShadowActive) {
            String mode = o1Adaptive ? "自适应" : "tiann";
            status.setChain("O1 影子表 + 内置 KSU（" + mode + "）",
                    o1Adaptive ? RunStatus.WARN : RunStatus.ACCENT);
        } else if (o1Profile) {
            status.setChain("O1 rootd（不加载 LKM）", RunStatus.ACCENT);
        } else if (wacomChain) {
            status.setChain("Wacom 实验链", RunStatus.WARN);
        } else {
            status.setChain("CVE-2026-98260 默认链", RunStatus.MUTED);
        }
    }

    private void updateCompanionGate() {
        boolean on = CompanionPolicy.isVerifiedProfile(
                Build.FINGERPRINT, System.getProperty("os.version", ""));
        status.setCompanion(on ? "伴生 gate ON" : "伴生 gate OFF",
                on ? RunStatus.OK : RunStatus.MUTED);
    }

    private String configSummary() {
        boolean on = CompanionPolicy.isVerifiedProfile(
                Build.FINGERPRINT, System.getProperty("os.version", ""));
        String chain;
        if (o1ShadowActive) {
            chain = wacomChain ? "O1影子(忽略Wacom)" : "O1影子";
        } else if (o1Profile) {
            chain = "O1 rootd";
        } else {
            chain = wacomChain ? "Wacom" : "默认链";
        }
        String ko;
        if (customKoBytes == null) {
            ko = "内置KO";
        } else if (wacomChain && !o1Profile) {
            ko = "自定义KO(保留)";
        } else {
            ko = "自定义KO";
        }
        String mgr = mgrOk && mgrFork != null ? mgrFork : "未装";
        return "配置: " + chain + " · " + ko + " · 管理器 " + mgr
                + " · 伴生 " + (on ? "ON" : "OFF");
    }

    /** Keep the subtitle honest about which chain is active. */
    private void updateSubtitle() {
        if (subView == null) {
            return;
        }
        String chain;
        if (o1ShadowActive) {
            chain = "O1 影子表";
        } else if (o1Profile) {
            chain = "O1 rootd";
        } else if (wacomChain) {
            chain = "Wacom 实验链";
        } else {
            chain = "CVE-2026-98260";
        }
        subView.setText("v" + BuildInfo.VERSION + " · " + chain + " · OS4");
    }

    /** The only method allowed to write the status card and warning banner. */
    void renderStatus() {
        if (tvShizuku == null || tvChain == null || tvSelinux == null
                || tvKsu == null || tvPhase == null || warnView == null) {
            return;
        }
        updateChainStatus();
        updateSubtitle();
        tvShizuku.setText(status.shizuku);
        tvShizuku.setTextColor(toneColor(status.shizukuTone));
        tvChain.setText(status.chain);
        tvChain.setTextColor(toneColor(status.chainTone));
        String companion = status.companion;
        if (status.companionLoad != null && status.companionLoad.length() > 0) {
            companion = companion + " · " + status.companionLoad;
        }
        if (status.companionParam != null && status.companionParam.length() > 0) {
            companion = companion + " · 实际参数 " + status.companionParam;
        }
        tvSelinux.setText(status.selinux + " · " + companion);
        tvSelinux.setTextColor(toneColor(worse(worse(status.selinuxTone, status.companionTone),
                worse(status.companionLoadTone, status.companionParamTone))));
        tvKsu.setText(o1Profile && rootdAlive ? status.ksu + " · rootd 运行中" : status.ksu);
        tvKsu.setTextColor(toneColor(status.ksuTone));
        boolean hasGate = status.gate != null && status.gate.length() > 0;
        tvPhase.setText((hasGate ? status.gate : status.phase) + "\n" + configSummary());
        tvPhase.setTextColor(toneColor(hasGate ? status.gateTone : status.phaseTone));
        boolean hasWarning = status.warning != null && status.warning.length() > 0;
        warnView.setVisibility(hasWarning ? View.VISIBLE : View.GONE);
        warnView.setText(hasWarning ? status.warning : WARN_DEFAULT);
        warnView.setTextColor(toneColor(status.warningTone));
    }

    private LinearLayout buildUi() {
        LinearLayout root = new LinearLayout(this);
        rootView = root;
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(26), dp(18), dp(16));

        TextView title = text("Oxygen Root", 30, TEXT, true);
        titleView = title;
        root.addView(title);

        TextView sub = text("v" + BuildInfo.VERSION + " · CVE-2026-98260 · OS4", 12, MUTED, false);
        subView = sub;
        sub.setPadding(0, dp(4), 0, 0);
        if (BuildInfo.CONSOLE) {
            sub.setOnLongClickListener(new ConsoleEntry(this));
        }
        root.addView(sub);

        String dev = DeviceNames.line();
        TextView devv = text(dev, 11, DEV, false);
        devView = devv;
        devv.setPadding(0, dp(10), 0, 0);
        root.addView(devv);

        String supTxt = DeviceNames.supported()
                + "\n内核：" + System.getProperty("os.version");
        TextView sup = text(supTxt, 11, MUTED, false);
        supView = sup;
        sup.setPadding(0, dp(3), 0, 0);
        root.addView(sup);

        LinearLayout card = new LinearLayout(this);
        cardView = card;
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(roundStroked(CARD, 14, CARD_EDGE));
        card.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clp.topMargin = dp(16);
        root.addView(card, clp);

        tvShizuku = text("未连接", 13, BAD, false);
        tvShizuku.setOnClickListener(new ClickShizuku(this));
        tvChain = text("检测中…", 13, MUTED, false);
        tvSelinux = text("未知", 13, MUTED, false);
        tvKsu = text("检测中…", 13, MUTED, false);
        tvPhase = text("就绪", 13, MUTED, false);
        card.addView(statusRow("Shizuku", tvShizuku));
        card.addView(statusRow("内核链", tvChain));
        card.addView(statusRow("SELinux / 伴生", tvSelinux));
        card.addView(statusRow("KernelSU", tvKsu));
        card.addView(statusRow("阶段 / 门禁", tvPhase));

        TextView warn = text(WARN_DEFAULT, 11, WARN, false);
        warnView = warn;
        warn.setPadding(0, dp(14), 0, 0);
        root.addView(warn);

        btn = new Button(this);
        btn.setText("Continue to UID 0");
        btn.setTextSize(16);
        btn.setTextColor(BTN_TEXT);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setBackground(round(ACCENT, 14));
        btn.setEnabled(false);
        btn.setOnClickListener(new ClickStart(this));
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        blp.topMargin = dp(14);
        root.addView(btn, blp);

        LinearLayout koRow = new LinearLayout(this);
        koRow.setOrientation(LinearLayout.HORIZONTAL);
        koRow.setGravity(Gravity.CENTER_VERTICAL);
        koRow.setPadding(0, dp(10), 0, 0);
        koView = text("内核模块: 自适应（内置 KSU / Next / SukiSU（Ultra / Nova））", 11, MUTED, false);
        koRow.addView(koView, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        koPickView = text("选择 .ko", 11, ACCENT, false);
        koPickView.setOnClickListener(new ClickPickKo(this));
        koRow.addView(koPickView);
        clearKoView = text("清除", 11, WARN, false);
        clearKoView.setPadding(dp(12), 0, 0, 0);
        clearKoView.setVisibility(View.GONE);
        clearKoView.setOnClickListener(new ClickClearKo(this));
        koRow.addView(clearKoView);
        koRow.setOnLongClickListener(new LongClearKo(this));
        root.addView(koRow);

        o1ModeView = text("O1 内核模块模式: 传统（tiann + 影子表；点按切换）", 11, ACCENT, false);
        o1ModeView.setPadding(0, dp(8), 0, 0);
        o1ModeView.setVisibility(View.GONE);
        o1ModeView.setOnClickListener(new ClickO1Mode(this));
        root.addView(o1ModeView);

        wacomModeView = text("实验性 Wacom 内核链: 关闭（点按切换；未真机验证）", 11, MUTED, false);
        wacomModeView.setPadding(0, dp(8), 0, 0);
        wacomModeView.setOnClickListener(new ClickWacomMode(this));
        root.addView(wacomModeView);

        TextView lt = text("LogBox", 11, MUTED, false);
        logTitleView = lt;
        LinearLayout lh = new LinearLayout(this);
        lh.setOrientation(LinearLayout.HORIZONTAL);
        lh.setGravity(Gravity.CENTER_VERTICAL);
        lh.setPadding(0, dp(16), 0, dp(6));
        lh.addView(lt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        logFilterView = text("日志: 全部", 11, ACCENT, false);
        logFilterView.setPadding(0, 0, dp(14), 0);
        logFilterView.setOnClickListener(new ClickLogFilter(this));
        lh.addView(logFilterView);
        TextView cp = text("复制", 11, ACCENT, false);
        copyView = cp;
        cp.setPadding(0, 0, dp(14), 0);
        cp.setOnClickListener(new ClickCopyLog(this));
        lh.addView(cp);
        TextView ex = text("导出缓存", 11, ACCENT, false);
        exportView = ex;
        ex.setPadding(0, 0, dp(14), 0);
        ex.setOnClickListener(new ClickExport(this));
        lh.addView(ex);
        TextView dg = text("诊断包", 11, ACCENT, false);
        diagView = dg;
        dg.setOnClickListener(new ClickDiagnostics(this));
        lh.addView(dg);
        root.addView(lh);

        logScroll = new ScrollView(this);
        logScroll.setBackground(roundStroked(LOG_BG, 12, LOG_EDGE));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(logScroll, slp);

        logView = new TextView(this);
        logView.setTextSize(9);
        logView.setTextColor(LOG);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setPadding(dp(10), dp(10), dp(10), dp(10));
        logView.setTextIsSelectable(true);
        logView.setText("", TextView.BufferType.EDITABLE);
        logScroll.addView(logView);
        logScroll.setOnScrollChangeListener(new LogScrollTracker(this));
        logScroll.setOnTouchListener(new LogTouchTracker(this));
        logView.addOnLayoutChangeListener(new LogLayoutTracker(this));
        return root;
    }

    public void append(final String line) {
        ui.post(new AppendTask(this, line));
    }

    void appendNow(String line) {
        if (logBuf.length() > 200000) {
            logBuf.delete(0, 80000);
        }
        logBuf.append(line).append('\n');
        logLines.add(line);
        while (logLines.size() > 4000) {
            logLines.remove(0);
        }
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
                || line.startsWith("\u5168\u90e8\u5b8c\u6210")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981\u901a\u8fc7")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981\u672a\u901a\u8fc7")
                || line.startsWith("\u56fa\u4ef6\u4e0d\u53d7\u652f\u6301")
                || line.startsWith("\u672a\u83b7\u5f97 UID 0")
                || line.startsWith("\u8bca\u65ad:")
                || line.startsWith("payload exit=") || line.startsWith("Kernel panic")) {
            return 2;
        }
        if (line.startsWith("\u2605") || line.startsWith("\u26a0")
                || line.startsWith("\u56fa\u4ef6\u95e8\u7981")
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
        logFilterView.setText("\u65e5\u5fd7: " + filterName(logFilter));
        rebuildLogView();
        Toast.makeText(this, "\u65e5\u5fd7\u663e\u793a: " + filterName(logFilter),
                Toast.LENGTH_SHORT).show();
    }

    private void rebuildLogView() {
        android.text.Editable ed = logView.getEditableText();
        if (ed == null) {
            return;
        }
        programmaticScroll = true;
        ed.clear();
        for (String line : logLines) {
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
        if (line.startsWith("固件门禁通过")) {
            color = OK; bold = true; pre = "✔ ";
        } else if (line.startsWith("固件门禁未通过") || line.startsWith("固件不受支持")) {
            color = BAD; bold = true; pre = "✘ ";
        } else if (line.startsWith("binder received") || line.startsWith("binder uid=")) {
            color = ACCENT; pre = "● ";
        } else if (line.startsWith("=== running payload")) {
            color = ACCENT; bold = true; pre = "▶ ";
        } else if (line.startsWith("UIDNOW uid=0")) {
            color = OK; bold = true; pre = "★ ";
        } else if (line.startsWith("KSU_MODULE LIVE")) {
            color = OK; bold = true; pre = "★ ";
        } else if (line.startsWith("KSU_MODULE ABSENT")) {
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
        } else if (line.startsWith("custom ko")) {
            color = (line.indexOf("失败") >= 0 || line.indexOf("未通过") >= 0) ? WARN : ACCENT;
            pre = "· ";
        } else if (line.startsWith("CUSTOM_KO")) {
            color = (line.indexOf("reject") >= 0 || line.indexOf("fallback") >= 0) ? WARN : ACCENT;
            pre = "· ";
        } else if (line.startsWith("Oxygen Root v") || line.startsWith("O3 Root v")) {
            color = ACCENT; bold = true;
        } else if (line.startsWith("checkSelfPermission=") || line.startsWith("requesting permission")
                || line.startsWith("permission result=") || line.startsWith("theme ->")) {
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

    void writeFile(String line) {
        LogWriter w = logWriter;
        if (w != null) {
            w.write(line);
        }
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
            status.setShizuku("已连接 uid=" + uid + " " + ctx, RunStatus.OK);
            if (!running && (status.gate == null || status.gate.length() == 0)) {
                status.setPhase("Shizuku 已连接，待启动", RunStatus.MUTED);
            }
            renderStatus();
            btn.setEnabled(!running);
            append("binder uid=" + uid + " ctx=" + ctx);
            if (!running) {
                adoptManager(detectManager());
                probeState();
            }
        } else {
            boolean installed = isPackageInstalled("moe.shizuku.privileged.api");
            status.setShizuku(installed ? "未运行" : "未安装", RunStatus.BAD);
            if (!running) {
                status.setKsu("未知", RunStatus.MUTED);
                status.setPhase(installed ? "等待 Shizuku 连接" : "未安装 Shizuku",
                        installed ? RunStatus.MUTED : RunStatus.BAD);
            }
            renderStatus();
            btn.setEnabled(false);
            append("binder dead");
        }
    }

    private void checkFirmware() {
        String fp = Build.FINGERPRINT;
        String kv = System.getProperty("os.version", "");
        append("fingerprint=" + fp);
        append("kernel=" + kv);
        append("LSPosed companion gate: " + CompanionPolicy.describe(fp, kv));
        status.clearWarning("firmware");
        status.clearGate();
        boolean kernelOk = EXPECT_KERNEL.equals(kv);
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
        if (!kernelOk && !o1Gate) {
            fwOk = false;
            append("固件门禁未通过：内核不是已验证的 yingtian/lhasa 构建，"
                    + "也不属于受支持的 O1 系列");
            if (o1Kernel || o1Series) {
                append("（检测到 O1 系列内核，但设备代号不是 dijun / jinghu / violin）");
            }
            status.setGate("固件门禁未通过", RunStatus.BAD);
            status.setWarning("firmware", 80,
                    "当前内核与已验证版本不一致：" + kv + "；为避免写坏内核对象，已禁用一键提权",
                    RunStatus.BAD);
            status.setPhase("就绪", RunStatus.MUTED);
            renderStatus();
            if (btn != null) {
                btn.setEnabled(false);
            }
            return;
        }
        if (o1Gate) {
            fwOk = true;
            o1Profile = true;
            o1DevName = o1Dev;
            o1Exact = o1Kernel;
            o1ShadowActive = o1Shadow && o1Kernel;
            if (o1Shadow) {
                append("O1 影子模式 资产就绪；"
                        + (o1ShadowActive ? "精确内核对齐，启用影子表模式"
                                         : "当前为未分析内核构建，回退 skip-KSU 模式"));
            }
            /* O1's sys_call_table lives in the EL2-protected "Kernel code"
               range, so the KernelSU LKM's text patch cannot land; its
               sys_enter tracepoint hook would then turn execve/newfstatat for
               pid1/zygote/uid2000 into -ENOSYS. The O1 profile therefore runs
               with O3P_NOKSU=1 and relies on @o3p_rootd only: no manager
               install, no custom .ko. */
            if (o1ShadowActive) {
                if (o1ModeView != null) {
                    o1ModeView.setVisibility(View.VISIBLE);
                }
                if (customKoBytes != null) {
                    o1KoCheck = O1LkmValidator.validate(customKoBytes, kv);
                    append("O1 自定义模块验证: "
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
                if (customKoBytes != null) {
                    clearCustomKo("O1 宽松模式不加载 LKM，自定义模块未启用");
                }
                if (koView != null) {
                    koView.setText("内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）");
                    koView.setTextColor(MUTED);
                }
                if (koPickView != null) {
                    koPickView.setText("O1 不支持");
                    koPickView.setTextColor(DEV);
                }
            }
            status.setKsu(o1ShadowActive ? "影子模式（待加载）" : "O1 不加载",
                    RunStatus.MUTED);
            if (o1Kernel) {
                if (o1ShadowActive) {
                    append("固件门禁通过（O1 影子模式：" + o1Dev + " / " + kv + "）");
                    append("⚠ O1 影子模式：加载 tiann KernelSU LKM 与 o3ksu_shadow 影子表垫片；"
                            + "需要 KernelSU 管理器；失败会自动卸载 LKM，重启可恢复，不写分区");
                    status.setWarning("firmware", 80,
                            "O1 影子模式（实验性）：需 KernelSU 管理器；失败自动回滚，重启可恢复",
                            RunStatus.WARN);
                } else {
                    append("固件门禁通过（O1 实验性：" + o1Dev + " / " + kv + "）");
                    append("⚠ O1 支持为社区实测（jinghu / OS4.0.0.16）反馈可用，维护者未独立复验；"
                            + "O1 模式不加载 KernelSU，root 由 @o3p_rootd 提供");
                    status.setWarning("firmware", 80,
                            "O1 实验性支持（社区实测，维护者未复验）：不加载 KernelSU，root 由 rootd 提供",
                            RunStatus.WARN);
                }
            } else {
                if (o1Shadow) {
                    append("O1 影子模式仅支持已分析的精确内核构建；"
                            + "当前为未分析构建，已回退到 skip-KSU 实验模式");
                }
                append("固件门禁通过（O1 宽松模式：" + o1Dev + " / " + kv + "）");
                append("⚠ 该内核构建未做静态分析：按 OS4.0.0 / 6.18.21-android17 系列放行，"
                        + "偏移可能不匹配；如失败请导出日志反馈");
                status.setWarning("firmware", 80,
                        "O1 宽松模式（内核构建未验证）：如失败请导出日志反馈",
                        RunStatus.WARN);
            }
            status.setPhase("就绪", RunStatus.MUTED);
            updateCompanionGate();
            renderStatus();
            return;
        }
        if (yt && fp.contains("OS4.0.16.0.XBMCNXM")) {
            fwOk = true;
            append("固件门禁通过（yingtian / OS4.0.16.0.XBMCNXM）");
        } else if (lh) {
            fwOk = true;
            append("固件门禁通过（lhasa；内核与 yingtian OS4.0.16 为同一 build，偏移/符号通用）");
            if (!fp.contains("OS4.0.26.0.XPNCNXM")) {
                append("提示：lhasa build 串与已验证的 OS4.0.26.0.XPNCNXM 不同，但内核一致，继续执行");
            }
        } else if (yt) {
            fwOk = true;
            append("固件门禁通过（yingtian；build 串非 4.0.16，但内核一致，继续执行）");
        } else {
            fwOk = false;
            append("固件门禁未通过：未识别的设备（支持 yingtian / lhasa；O1 实验性：dijun / jinghu / violin）");
            status.setGate("未识别的设备", RunStatus.BAD);
            status.setWarning("firmware", 80,
                    "未识别的设备：" + fp + "；本版本支持 yingtian / lhasa，"
                            + "以及 O1 系列（OS4.0.0.x、6.18.21-android17）",
                    RunStatus.BAD);
            status.setPhase("就绪", RunStatus.MUTED);
            if (btn != null) {
                btn.setEnabled(false);
            }
            renderStatus();
            return;
        }
        status.clearGate();
        status.clearWarning("firmware");
        status.setPhase("就绪", RunStatus.MUTED);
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
        append("installer status=" + status + " msg=" + msg);
        if (status == 0) {
            adoptManager(detectManager());
            if (!mgrOk) {
                mgrOk = true;
                mgrFork = "tiann";
                mgrPkg = "me.weishu.kernelsu";
            }
            append("KernelSU 管理器安装完成");
            applyButton();
        } else {
            btn.setText("安装 KernelSU 管理器");
            append("管理器安装未完成：可重试，或用文件管理器手动安装 APK 内 assets/ksu-manager.apk");
        }
        btn.setEnabled(true);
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
        append("probe: 需要 Shizuku 授权（点按钮可授权）");
        if (!mgrOk) {
            adoptManager(detectManager());
        }
        status.setSelinux("未知", RunStatus.MUTED);
        if (!o1ShadowActive) {
            status.setKsu("未知", RunStatus.MUTED);
        }
        status.setPhase("等待 Shizuku 授权", RunStatus.MUTED);
        renderStatus();
        applyButton();
    }

    void probeFailed(String raw) {
        append("probe -> " + raw);
        adoptManager(detectManager());
        status.setSelinux("未知", RunStatus.MUTED);
        if (!o1ShadowActive) {
            status.setKsu("未知", RunStatus.MUTED);
        }
        status.setPhase("状态探测失败", RunStatus.WARN);
        renderStatus();
        applyButton();
        append("probe 失败：若 Shizuku 权限未授予，点按钮授权；否则导出日志反馈");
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

    private void applyButton() {
        if (running) {
            return;
        }
        if (safeAbort) {
            btn.setText("重启设备后重试");
            btn.setEnabled(false);
            return;
        }
        if (!fwOk) {
            btn.setEnabled(false);
        } else if (!mgrOk && (!o1Profile || o1ShadowActive)) {
            btn.setText("安装 KernelSU 管理器");
            btn.setEnabled(true);
        } else if (o1Profile) {
            btn.setText(rootOk ? "再次运行" : "Continue to UID 0");
            btn.setEnabled(Shizuku.pingBinder());
        } else if (ksuOk) {
            btn.setText("打开 KernelSU");
            btn.setEnabled(true);
        } else {
            btn.setText("Continue to UID 0");
            btn.setEnabled(Shizuku.pingBinder());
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
        StringBuilder pd = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) {
                pd.append("|");
            }
            pd.append(parts[i].trim());
        }
        append("probe -> " + pd);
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
        if (mgrOk) {
            append("manager -> fork=" + mgrFork + " pkg=" + mgrPkg);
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
        renderStatus();
        applyButton();
    }

    public void uiPermission(int grant) {
        ui.post(new PermTask(this, grant));
    }

    void permNow(int grant) {
        append("permission result=" + grant);
        if (grant == 0) {
            adoptManager(detectManager());
            append("已授权：仅刷新状态，请点击按钮继续");
            probeState();
        } else {
            append("权限未授予，未开始执行");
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
            btn.setEnabled(false);
            btn.setText("正在安装管理器…");
            new Thread(new ManagerInstaller(this), "installer").start();
            return;
        }
        if (o1ShadowActive && !o1Adaptive && customKoBytes == null && mgrOk && mgrFork != null
                && !"tiann".equals(mgrFork)) {
            append("O1 传统模式仅支持 tiann KernelSU 管理器（当前检测到 "
                    + mgrFork + "）；请安装内置管理器，或在“O1 内核模块模式”里切换为自适应");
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
            append("正在运行，请稍候");
            return;
        }
        if (!Shizuku.pingBinder()) {
            append("Shizuku 未运行：请先在 Shizuku 里用无线调试启动");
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
            append("KernelSU 已加载，直接打开");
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
        AlertDialog.Builder b = new AlertDialog.Builder(this);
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
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("O1 影子模式：风险与说明");
        b.setMessage("这是 O1 影子模式（v" + BuildInfo.VERSION + "）：会在 O1 上加载 tiann KernelSU LKM，"
                + "并安装 o3ksu_shadow 影子 syscall 表垫片。\n"
                + "设备：" + dev + "\n" + kv + "\n\n"
                + (wacomChain ? "• 已保存的 Wacom 实验链选项不会在影子模式使用。\n" : "")
                + "开始前请确认：\n"
                + "• 已安装 tiann KernelSU 管理器（缺失时应用会用内置 APK 代装）\n"
                + "• 不写分区、不做持久化；仅当前开机有效，重启即恢复\n"
                + "• 加载失败时载荷会自动卸载 KernelSU（O3SHADOW_ROLLBACK），"
                + "不会把系统留在 -ENOSYS 状态；仍建议准备好 fastboot\n"
                + "• SELinux 预期保持 Enforcing；如异常请重启并回传日志\n"
                + "• 请勿在主力机上测试\n\n"
                + "预期成功日志：KSU_MODULE LIVE → O3SHADOW_PREP got=6 → "
                + "O3SHADOW_SYM got=5 → O3SHADOW_LOAD rc=0；随后 KernelSU 管理器应显示"
                + "“工作中［越狱模式］”。\n\n"
                + "测试后请把完整运行日志、/data/local/tmp/o3shadow_report.txt 与设备信息"
                + "回传到 项目 GitLab issue（125-group1/o3rrrr）。");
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
        AlertDialog.Builder b = new AlertDialog.Builder(this);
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
        running = true;
        rootOk = false;
        status.clearGate();
        status.setPhase("载荷运行中", RunStatus.ACCENT);
        btn.setEnabled(false);
        btn.setText("运行中…");
        if (o1ShadowActive) {
            append("O1 影子模式：加载 tiann KernelSU LKM（6.18.32 build）与 "
                    + "o3ksu_shadow 垫片；影子表接管后真实 sys_call_table 不被写入");
            if (wacomChain) {
                append("O1 影子模式：Wacom 开关已禁用，本次仍走影子表链");
            }
            status.setKsu("影子模式（加载中）", RunStatus.MUTED);
        } else if (o1Profile) {
            append("O1 模式：跳过内置 KernelSU LKM（sys_call_table 受 EL2 保护），"
                    + "root 由 @o3p_rootd 提供");
            status.setKsu("O1 模式", RunStatus.MUTED);
        }
        renderStatus();
        append("=== running payload as Shizuku shell ===");
        final String companionParam = CompanionPolicy.params(Build.FINGERPRINT,
                System.getProperty("os.version", ""));
        append("companion params: " + companionParam);
        runBootId = readBootId();
        if (runBootId != null) {
            append("boot_id=" + runBootId);
        }
        if (o1ShadowActive) {
            String of = (o1Adaptive && mgrFork != null) ? mgrFork : "tiann";
            append("O1 影子模式（" + (o1Adaptive ? "自适应" : "传统") + "）：fork=" + of
                    + (customKoBytes != null ? "，使用自定义 .ko" : ""));
            PayloadRunner pr = new PayloadRunner(payloadPath, this, of,
                    customKoBytes, customKoLabel, customKoExtPath, customKoForced,
                    "o1", shadowKoBytes, true, o1ShadowUid);
            pr.setCompanion(companionKoBytes, companionParam);
            new Thread(pr, "payload").start();
        } else {
            PayloadRunner pr2 = new PayloadRunner(payloadPath, this, mgrFork, customKoBytes, customKoLabel,
                    customKoExtPath, customKoForced, o1Profile ? "o1" : null);
            pr2.setCompanion(companionKoBytes, companionParam);
            if (wacomChain && (!o1Profile
                    || O1Profile.supportsWacom(System.getProperty("os.version", "")))) {
                append("Wacom 链: 本次运行使用实验性 wacom 路径（默认链不参与）");
                pr2.setWacom(wacomBinBytes, wacomFixcredBytes, wacomFsfixBytes, wacomRelinkBytes);
            }
            new Thread(pr2, "payload").start();
        }
    }

    public void onLine(String line) {
        append(line);
        int cp = line.indexOf("COMPANION_PARAM=");
        if (cp >= 0) {
            String p = line.substring(cp + "COMPANION_PARAM=".length()).trim();
            cacheCompanion(p, null);
            ui.post(new StatusTask(this, 8, p));
        }
        if (line.indexOf("COMPANION_MODULE_LIVE=") >= 0) {
            boolean live = line.indexOf("COMPANION_MODULE_LIVE=1") >= 0;
            cacheCompanion(null, Boolean.valueOf(live));
            ui.post(new StatusTask(this, live ? 9 : 10));
        }
        if (line.indexOf("COMPANION load rc=") >= 0) {
            boolean ok = line.indexOf("COMPANION load rc=0") >= 0;
            cacheCompanion(null, Boolean.valueOf(ok));
            int pp = line.indexOf("param=");
            if (pp >= 0) {
                String p = line.substring(pp + "param=".length()).trim();
                if (p.length() > 0) {
                    cacheCompanion(p, null);
                    ui.post(new StatusTask(this, 8, p));
                }
            }
            ui.post(new StatusTask(this, ok ? 9 : 10));
        }
        if (line.indexOf("COMPANION open_err=") >= 0) {
            cacheCompanion(null, Boolean.FALSE);
            ui.post(new StatusTask(this, 10));
        }
        if (line.indexOf("UIDNOW uid=0") >= 0) {
            rootOk = true;
            ui.post(new StatusTask(this, 2));
        }
        if (line.indexOf("WACOM_CHAIN rc=0") >= 0) {
            rootOk = true;
            ui.post(new StatusTask(this, 2));
        }
        if (line.indexOf("WACOM_KSU_LIVE=1") >= 0) {
            ksuOk = true;
            ui.post(new StatusTask(this, 3));
        }
        if (line.indexOf("AFTER_WACOM_KSU_LIVE=1") >= 0) {
            ksuOk = true;
            ui.post(new StatusTask(this, 3));
        }
        if (line.indexOf("Permissive") >= 0) {
            ui.post(new StatusTask(this, 1));
        }
        if (line.indexOf("SELINUX_RESTORE") >= 0 && line.indexOf("enforce=1") >= 0) {
            ui.post(new StatusTask(this, 7));
        }
        if (line.indexOf("KSU_MODULE LIVE") >= 0) {
            // In shadow mode the LKM being listed is NOT enough: its initialisation
            // aborts if the dispatcher/shim fails. Only O3SHADOW_LOAD rc=0 means usable.
            if (!o1ShadowActive) {
                ksuOk = true;
                ui.post(new StatusTask(this, 3));
            }
        }
        if (line.indexOf("O3SHADOW_LOAD rc=-") >= 0) {
            ksuOk = false;
            ui.post(new StatusTask(this, 6));
        }
        if (line.indexOf("KSU_PATCH_OK") >= 0) {
            ui.post(new StatusTask(this, 4));
        }
        if (line.indexOf("O3SHADOW_LOAD rc=0") >= 0) {
            ksuOk = true;
            ui.post(new StatusTask(this, 5));
        }
        if (line.indexOf("O3SHADOW_ROLLBACK") >= 0) {
            ksuOk = false;
            ui.post(new StatusTask(this, 6));
        }
        if (line.indexOf("SAFE_ABORT reason=") >= 0) {
            safeAbort = true;
            safeAbortBootId = readBootId();
            running = false;
            rootOk = false;
            ksuOk = false;
            ui.post(new SafeAbortTask(this));
        }
    }

    void onSafeAbort() {
        running = false;
        btn.setText("重启设备后重试");
        btn.setEnabled(false);
        status.setPhase("安全中止", RunStatus.BAD);
        status.setGate("需要重启", RunStatus.BAD);
        status.setKsu("未完成", RunStatus.BAD);
        status.setWarning("safeAbort", 90,
                "安全中止：本次没有拿到可验证的内核页，已停在安全的中间状态。"
                        + "请重启设备后再试；重启时可能会看到一次系统异常重启，这是保护机制的预期表现。",
                RunStatus.BAD);
        renderStatus();
        Toast.makeText(this, "已安全中止，请重启设备后重试", Toast.LENGTH_LONG).show();
    }

    public void onExit(int code) {
        ui.post(new ExitTask(this, code));
    }

    void exitNow(int code) {
        running = false;
        append("payload exit=" + code);
        diagnose();
        btn.setEnabled(true);
        if (o1ShadowActive && rootOk && ksuOk && code == 0) {
            btn.setText("打开 KernelSU");
            status.setKsu("影子表已加载", RunStatus.OK);
            status.setPhase("完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            append("✔ O1 影子模式成功：KernelSU LKM 工作中，@o3p_rootd 常驻；"
                    + "正在打开 KernelSU 管理器（若仍显示旧状态，请强停管理器后重开）；"
                    + "请回传日志与 /data/local/tmp/o3shadow_report.txt");
            new Thread(new DelayLaunch(this, 1200), "launch").start();
        } else if (o1ShadowActive && rootOk && (!ksuOk || code != 0)) {
            btn.setText("再次运行");
            status.setKsu("影子表未加载", RunStatus.WARN);
            status.setPhase("未完成", RunStatus.WARN);
            renderStatus();
            append("⚠ O1 影子表未加载成功（payload exit=" + code + "）："
                    + (code != 0 ? "载荷在垫片/模块加载阶段非正常退出，KernelSU 可能只完成了一半初始化，管理器不会进入工作模式；"
                                 : "若日志出现 O3SHADOW_ROLLBACK，说明垫片安装失败且 KernelSU 已自动卸载；")
                    + "请重启后把日志（含 KSU_TP_NOP_RELOC / O3SHADOW_* / O3SHADOW_KLOG）与 "
                    + "/data/local/tmp/o3shadow_report.txt 发到 issue #3");
        } else if (o1Profile && rootOk && !ksuOk) {
            btn.setText("再次运行");
            status.setKsu("O1 不加载", RunStatus.ACCENT);
            status.setPhase("完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            append("✔ 已获得 UID 0（O1 模式：@o3p_rootd 常驻；KernelSU 未加载）");
        } else if (ksuOk) {
            btn.setText("打开 KernelSU");
            status.setKsu("已加载", RunStatus.OK);
            status.setPhase("完成", RunStatus.OK);
            status.clearGate();
            status.clearWarning("safeAbort");
            renderStatus();
            append("全部完成，正在打开 KernelSU…");
            new Thread(new DelayLaunch(this, 1200), "launch").start();
        } else {
            probeState();
            status.setPhase(rootOk ? "UID 0 已获得，KSU 未加载" : "未完成",
                    rootOk ? RunStatus.WARN : RunStatus.BAD);
            renderStatus();
            if (rootOk) {
                btn.setText("重试 KernelSU");
                append("已获得 UID 0，但 KernelSU 未加载");
            } else {
                btn.setText("重试");
                append("未获得 UID 0，可再试一次");
            }
        }
        // KernelSU restores Enforcing itself on O3; the payload's transient
        // Permissive line must not stay red after a successful run.
        if (code == 0 && (rootOk || ksuOk)) {
            probeState();
        }
    }

    void statusNow(int what, String value) {
        if (what == 1) {
            status.setSelinux("Permissive", RunStatus.WARN);
        } else if (what == 2) {
            status.setPhase("UID 0 已获得", RunStatus.OK);
        } else if (what == 3) {
            if (!o1ShadowActive) {
                status.setKsu("已加载", RunStatus.OK);
            }
        } else if (what == 4) {
            if (!o1ShadowActive) {
                status.setKsu("打补丁完成", RunStatus.WARN);
            }
        } else if (what == 5) {
            status.setKsu("影子表已加载", RunStatus.OK);
        } else if (what == 6) {
            status.setKsu("影子表未加载", RunStatus.WARN);
        } else if (what == 7) {
            status.setSelinux("Enforcing", RunStatus.OK);
        } else if (what == 8) {
            status.setCompanionParam(value == null ? "" : value, RunStatus.MUTED);
        } else if (what == 9) {
            status.setCompanionLoad("已加载", RunStatus.OK);
        } else if (what == 10) {
            status.setCompanionLoad("加载失败", RunStatus.BAD);
        }
        renderStatus();
    }

    String readBootId() {
        try {
            java.io.FileInputStream in = new java.io.FileInputStream("/proc/sys/kernel/random/boot_id");
            byte[] b = new byte[64];
            int n = in.read(b);
            in.close();
            if (n > 0) {
                return new String(b, 0, n, "UTF-8").trim();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private void cacheCompanion(String param, Boolean loaded) {
        String id = readBootId();
        if (id == null || id.length() == 0) {
            return;
        }
        android.content.SharedPreferences.Editor e = getSharedPreferences(PREFS, 0).edit();
        if (param != null) {
            e.putString("companion_actual_" + id, param);
        }
        if (loaded != null) {
            e.putString("companion_loaded_" + id, loaded.booleanValue() ? "1" : "0");
        }
        e.apply();
    }

    private byte[] loadAsset(String name) {
        try {
            java.io.InputStream in = getAssets().open(name);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) > 0) {
                bos.write(b, 0, n);
            }
            in.close();
            return bos.toByteArray();
        } catch (Throwable t) {
            append("asset " + name + " 读取失败: " + t);
            return null;
        }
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
            cm.setPrimaryClip(ClipData.newPlainText("Oxygen Root log", logBuf.toString()));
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
            w.write(logBuf.toString());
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
        String memoryLog = logBuf.toString();
        new Thread(new DiagnosticsTask(this, meta.toString(), memoryLog), "diagnostics").start();
    }

    String buildDiagnostics(String meta, String memoryLog) {
        StringBuilder sb = new StringBuilder();
        sb.append(meta).append("\n");
        sb.append("=== in-memory log (capped) ===\n").append(memoryLog).append("\n");
        LogWriter writer = logWriter;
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
        String s = logBuf.toString();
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
        if (best < 0) {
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
        if (wacomChain && !o1ShadowActive) {
            append("Wacom 链使用内置自适应模块；已选自定义 .ko 会保留但不参与，关闭 Wacom 后可继续选择");
            Toast.makeText(this, "Wacom 链不参与自定义 .ko；关闭 Wacom 后可选择", Toast.LENGTH_SHORT).show();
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
            new AlertDialog.Builder(this)
                    .setTitle("自定义 .ko 兼容性验证未通过")
                    .setMessage(customKoCheck.reason
                            + "。退回自适应将使用内置的 KernelSU / KernelSU-Next / SukiSU Ultra / SukiSU Nova 模块（推荐）。")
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
        customKoExtPath = persistKo(data, label, forced);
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
        deleteKoFiles();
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

    private File koDir() {
        return getExternalFilesDir(null);
    }

    private File koFile() {
        File d = koDir();
        return d == null ? null : new File(d, KO_FILE);
    }

    private File koMeta() {
        File d = koDir();
        return d == null ? null : new File(d, KO_META);
    }

    private void deleteKoFiles() {
        try {
            File f = koFile();
            if (f != null && f.exists()) {
                f.delete();
            }
            File m = koMeta();
            if (m != null && m.exists()) {
                m.delete();
            }
        } catch (Throwable ignored) {
        }
    }

    private String persistKo(byte[] data, String label, boolean forced) {
        try {
            File f = koFile();
            File m = koMeta();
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
            append("custom ko: 外部暂存失败 " + t);
            return null;
        }
    }

    void restoreCustomKo() {
        File f = koFile();
        if (f == null || !f.exists()) {
            return;
        }
        boolean forced = false;
        String label = "custom.ko";
        try {
            File m = koMeta();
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
        long len = f.length();
        if (len <= 0 || len > CustomKo.MAX_BYTES) {
            deleteKoFiles();
            append("custom ko: 上次选择的文件已失效，已清除");
            return;
        }
        byte[] data = null;
        try {
            FileInputStream in = new FileInputStream(f);
            data = new byte[(int) len];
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
            deleteKoFiles();
            append("custom ko: 上次选择的文件读取失败，已清除");
            return;
        }
        KoResult r = CustomKo.validate(data, System.getProperty("os.version", ""));
        if (r.level == CustomKo.FAIL && !forced) {
            deleteKoFiles();
            append("custom ko: 上次选择的文件未通过验证（" + r.reason + "），已清除");
            return;
        }
        customKoBytes = data;
        customKoLabel = label;
        customKoCheck = r;
        customKoForced = forced;
        customKoExtPath = f.getAbsolutePath();
        updateKoView();
        append("custom ko: 已恢复上次选择 " + label
                + (forced ? "（强制）" : "") + " name=" + r.name);
    }

    void updateKoView() {
        if (koView == null) {
            return;
        }
        updateKoPickView();
        if (clearKoView != null) {
            clearKoView.setVisibility(customKoBytes != null ? View.VISIBLE : View.GONE);
        }
        if (wacomChain && !o1Profile) {
            koView.setText(customKoBytes == null
                    ? "内核模块: Wacom 链使用内置自适应模块"
                    : "内核模块: Wacom 链使用内置自适应模块（已选 " + customKoLabel
                            + " 保留，不参与本次）");
            koView.setTextColor(WARN);
            return;
        }
        if (o1ShadowActive) {
            String fork = (o1Adaptive && mgrFork != null) ? mgrFork : "tiann";
            String mode = o1Adaptive ? "自适应" : "传统";
            if (customKoBytes != null && o1KoCheck != null) {
                String s = "内核模块: O1 自定义 " + customKoLabel + "（" + mode + "，影子模式）";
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
                koView.setText("内核模块: 影子 syscall 表 + 内置 " + fork
                        + " KernelSU（" + mode + "模式）");
                koView.setTextColor(MUTED);
            }
            return;
        }
        if (o1Profile) {
            koView.setText("内核模块: O1 模式不加载 LKM（@o3p_rootd 提供 root）");
            koView.setTextColor(MUTED);
            return;
        }
        if (customKoBytes == null || customKoCheck == null) {
            koView.setText("内核模块: 自适应（内置 KSU / Next / SukiSU（Ultra / Nova））");
            koView.setTextColor(MUTED);
            return;
        }
        String s = "内核模块: 自定义 " + customKoLabel;
        if (customKoForced) {
            s = s + " ⚠ 未通过验证";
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
        boolean blocked = (o1Profile && !o1ShadowActive)
                || (wacomChain && !o1ShadowActive);
        String label;
        if (blocked && wacomChain) {
            label = "Wacom 链不参与";
        } else if (blocked) {
            label = "O1 不支持";
        } else {
            label = "选择 .ko";
        }
        koPickView.setText(label);
        koPickView.setTextColor(blocked ? DEV : ACCENT);
        koPickView.setAlpha(blocked ? 0.55f : 1f);
    }

    void updateO1ModeView() {
        if (o1ModeView == null) {
            return;
        }
        o1ModeView.setText(o1Adaptive
                ? "O1 内核模块模式: 自适应（实验性；按已装管理器选择 fork；点按切换）"
                : "O1 内核模块模式: 传统（tiann + 影子表；点按切换）");
        o1ModeView.setTextColor(o1Adaptive ? WARN : ACCENT);
    }

    void updateWacomModeView() {
        if (wacomModeView == null) {
            return;
        }
        if (o1ShadowActive) {
            wacomModeView.setVisibility(View.VISIBLE);
            wacomModeView.setText("实验性 Wacom 内核链: O1 影子模式暂不支持（点按查看原因）");
            wacomModeView.setTextColor(MUTED);
            return;
        }
        if (o1Profile && !O1Profile.supportsWacom(System.getProperty("os.version", ""))) {
            wacomModeView.setVisibility(View.GONE);
            return;
        }
        wacomModeView.setVisibility(View.VISIBLE);
        boolean ready = wacomBinBytes != null && wacomFixcredBytes != null
                && wacomFsfixBytes != null && wacomRelinkBytes != null;
        if (!ready) {
            wacomModeView.setText("实验性 Wacom 内核链: 资产缺失，不可用");
            wacomModeView.setTextColor(WARN);
            return;
        }
        if (o1Profile) {
            wacomModeView.setText(wacomChain
                    ? "实验性 Wacom 内核链: 开启（O1 未经真机验证；点按关闭）"
                    : "实验性 Wacom 内核链: 关闭（O1 未经真机验证；点按切换）");
            wacomModeView.setTextColor(WARN);
            return;
        }
        wacomModeView.setText(wacomChain
                ? "实验性 Wacom 内核链: 开启（绕过僵尸链；点按关闭）"
                : "实验性 Wacom 内核链: 关闭（点按切换）");
        wacomModeView.setTextColor(wacomChain ? WARN : MUTED);
    }

    void onWacomModeClicked() {
        if (o1ShadowActive) {
            append("O1 影子模式：Wacom 链已禁用（影子表链与 Wacom 链组合尚未验证）");
            new AlertDialog.Builder(this)
                    .setTitle("O1 影子模式暂不支持 Wacom 链")
                    .setMessage("当前 O1 精确内核走影子表链，Wacom 链与影子表的组合尚未在真机验证。\n\n"
                            + "为避免在未验证路径上改写内核对象，O1 影子模式已禁用 Wacom 开关；"
                            + "本次仍使用默认影子表链。\n\n"
                            + "持久化设置不会被清除：切回 O3 后仍按原开关生效。")
                    .setPositiveButton("知道了", null)
                    .show();
            return;
        }
        if (o1Profile && !O1Profile.supportsWacom(System.getProperty("os.version", ""))) {
            append("Wacom 链仅支持 yingtian/lhasa（O3）与 O1 当前内核，O1 旧代内核不可用");
            return;
        }
        boolean ready = wacomBinBytes != null && wacomFixcredBytes != null
                && wacomFsfixBytes != null && wacomRelinkBytes != null;
        if (!ready) {
            append("Wacom 链资产缺失，无法开启");
            return;
        }
        if (wacomChain) {
            setWacomChain(false);
            append("Wacom 链: 已关闭（回到默认链）");
            return;
        }
        showWacomWarning();
    }

    void setWacomChain(boolean on) {
        wacomChain = on;
        getSharedPreferences(PREFS, 0).edit().putBoolean("wacom_chain", on).apply();
        updateWacomModeView();
        updateKoView();
        renderStatus();
    }

    void showWacomWarning() {
        if (o1Profile) {
            showWacomO1Warning();
            return;
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("实验性 Wacom 内核链")
                .setMessage("该路径完全绕过默认的 CVE-2026-98260 链：\n"
                        + "· 无僵尸进程、无 POSIX timer，不会出现 reap 触发的 rb_next panic；\n"
                        + "· 首次运行会短暂接管内核 file_systems 并自动还原；\n"
                        + "· 仍需一次冷启动机会，失败可能需重启；仅作实验选项，默认链不受影响。\n\n"
                        + "确定要启用吗？启用后会保持开启，直到手动关闭。")
                .setPositiveButton("启用", new WacomEnable(this))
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
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("O1 实验性 Wacom 链（未经真机验证）");
        b.setMessage("这是仅按 O1 当前内核放行的实验路径：\n"
                + "• 结构体偏移已用 O1/O3 反汇编 + O3 BTF 静态核对（与 O3 一致），"
                + "但整链时序/竞态未在 O1 硬件上跑过；\n"
                + "• 首次运行会短暂接管内核 file_systems 并自动还原；失败可能需重启，"
                + "不写分区、重启即恢复；\n"
                + "• O1 上由 @o3p_rootd 提供 root；该路径不加载 O3 内置 KernelSU 模块，"
                + "后续是否交接 KSU 以实际运行日志为准；\n"
                + "• 仅建议测试机使用，主力机请勿开启。\n\n"
                + "勾选下方确认后才能启用。");
        b.setView(box);
        b.setPositiveButton("启用（实验）", new WacomEnable(this));
        b.setNegativeButton("取消", null);
        AlertDialog d = b.show();
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        pos.setEnabled(false);
        cb.setOnCheckedChangeListener(new WacomO1Check(pos));
    }

    void onO1ModeClicked() {
        if (!o1ShadowActive) {
            append("O1 当前不是精确内核构建，无法切换内核模块模式");
            return;
        }
        if (o1Adaptive) {
            setO1Adaptive(false);
            append("O1 内核模块模式：已切回传统（tiann）");
        } else {
            showO1AdaptiveWarning();
        }
    }

    void showO1AdaptiveWarning() {
        CheckBox cb = new CheckBox(this);
        cb.setText("我已了解：自适应模式为实验性，按已装管理器选择 KernelSU fork，"
                + "非 tiann fork 尚未在 O1 真机验证；失败会自动卸载 LKM，不写分区，重启可恢复。");
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(20);
        box.setPadding(p, dp(4), p, 0);
        box.addView(cb, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle("启用 O1 自适应内核模块模式（实验性）");
        b.setMessage("按当前安装的管理器自动选择 KernelSU fork（tiann / KernelSU-Next / "
                + "SukiSU Ultra / SukiSU Nova）。\n"
                + "• 影子 syscall 表仍会接管；失败会自动卸载 LKM，重启可恢复，不写分区\n"
                + "• 非 tiann fork 只做过代理测试，尚未在 O1 真机验证\n"
                + "• 自定义 .ko 需要先通过兼容性验证");
        b.setView(box);
        b.setPositiveButton("启用自适应模式", new O1AdaptiveStart(this));
        b.setNegativeButton("取消", null);
        AlertDialog d = b.show();
        Button pos = d.getButton(AlertDialog.BUTTON_POSITIVE);
        pos.setEnabled(false);
        cb.setOnCheckedChangeListener(new O1AdaptiveCheck(pos));
    }

    void startAfterAdaptiveWarning() {
        setO1Adaptive(true);
        append("O1 内核模块模式：已启用自适应（实验性）");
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
        customKoExtPath = persistKo(data, label, false);
        updateKoView();
        renderStatus();
        append("O1 自定义模块: " + label + " — "
                + (o1KoCheck.level == CustomKo.FAIL ? "不通过"
                   : (o1KoCheck.level == CustomKo.WARN ? "警告" : "通过"))
                + "：" + o1KoCheck.reason);
        new AlertDialog.Builder(this)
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
        customKoExtPath = persistKo(customKoBytes, customKoLabel, customKoForced);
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
