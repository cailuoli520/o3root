package o3.st.root1;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.lang.reflect.Method;

import rikka.shizuku.Shizuku;

public class PayloadRunner implements Runnable {
    private final String payloadPath;
    private final PayloadSink sink;
    private final String fork;
    private final byte[] customKo;
    private final String customKoLabel;
    private final String customKoExtPath;
    private final boolean customKoForce;
    private final String selinuxProfile;
    private byte[] shadowKo;
    private final boolean o1Shadow;
    private final int shadowUid;
    private byte[] companionKo;
    private String companionParam = "min_uid=10000 enable_lsp=0";
    private byte[] wacomBin;
    private byte[] wacomFixcred;
    private byte[] wacomFsfix;
    private byte[] wacomRelink;
    private AssetStore assets;
    private String shadowAsset;
    private String companionAsset;
    private String wacomBinAsset;
    private String wacomFixcredAsset;
    private String wacomFsfixAsset;
    private String wacomRelinkAsset;
    private boolean wacomOnly;
    private boolean wacomAllowUnverified;

    public PayloadRunner(String payloadPath, PayloadSink sink) {
        this(payloadPath, sink, null, null, null, null, false);
    }

    public PayloadRunner(String payloadPath, PayloadSink sink, String fork) {
        this(payloadPath, sink, fork, null, null, null, false);
    }

    public PayloadRunner(String payloadPath, PayloadSink sink, String fork,
                         byte[] customKo, String customKoLabel, String customKoExtPath,
                         boolean customKoForce) {
        this(payloadPath, sink, fork, customKo, customKoLabel, customKoExtPath,
                customKoForce, null);
    }

    public PayloadRunner(String payloadPath, PayloadSink sink, String fork,
                         byte[] customKo, String customKoLabel, String customKoExtPath,
                         boolean customKoForce, String selinuxProfile) {
        this(payloadPath, sink, fork, customKo, customKoLabel, customKoExtPath,
                customKoForce, selinuxProfile, null, false, -1);
    }

    public PayloadRunner(String payloadPath, PayloadSink sink, String fork,
                         byte[] customKo, String customKoLabel, String customKoExtPath,
                         boolean customKoForce, String selinuxProfile,
                         byte[] shadowKo, boolean o1Shadow, int shadowUid) {
        this.payloadPath = payloadPath;
        this.sink = sink;
        this.fork = fork;
        this.customKo = customKo;
        this.customKoLabel = customKoLabel;
        this.customKoExtPath = customKoExtPath;
        this.customKoForce = customKoForce;
        this.selinuxProfile = selinuxProfile;
        this.shadowKo = shadowKo;
        this.o1Shadow = o1Shadow;
        this.shadowUid = shadowUid;
    }

    /** Beta O3 kernels: never fall back to the default chain if Wacom staging fails. */
    void setWacomOnly(boolean only, boolean allowUnverified) {
        this.wacomOnly = only;
        this.wacomAllowUnverified = allowUnverified;
    }

    static String buildWacomEnv(String wd, String handoff, boolean allowUnverified) {
        String env = "export O3P_ROOT_CHAIN='wacom'; "
                + "export O3P_WACOM_DIR='" + wd + "'; "
                + "export O3P_WACOM_HANDOFF='" + handoff + "'; ";
        if (allowUnverified) {
            env = env + "export O3W_ALLOW_UNVERIFIED=1; ";
        }
        return env;
    }

    public void run() {
        try {
            loadAssets();
            String env = "";
            if (o1Shadow) {
                /* O1 shadow mode: load the tiann KernelSU LKM and install
                   the o3ksu_shadow shim. The shim keeps a private copy of
                   sys_call_table; the real (EL2-protected) table is never
                   written. The payload rolls the LKM back if the shim fails. */
                String f = (fork == null || fork.length() == 0) ? "tiann" : fork;
                env = "export O3P_SELINUX_PROFILE='o1'; export O3P_KSU_FORK=" + f + "; "
                        + "export O3P_O1_SHADOW=1; ";
                if (shadowUid > 0) {
                    env = env + "export O3P_O1_SHADOW_UID=" + shadowUid + "; ";
                }
                if (shadowKo != null && shadowKo.length > 0) {
                    String shadowPath = stageShadowKo(shadowKo);
                    if (shadowPath != null) {
                        env = env + "export O3P_SHADOW_KO='" + shadowPath + "'; ";
                    } else {
                        sink.onLine("shadow ko: 未能推送到设备，影子表无法加载");
                    }
                } else {
                    sink.onLine("shadow ko: 资产缺失，影子表无法加载");
                }
            } else {
                env = fork == null ? "" : ("export O3P_KSU_FORK=" + fork + "; ");
                if (selinuxProfile != null && selinuxProfile.length() > 0) {
                    env = env + "export O3P_SELINUX_PROFILE='" + selinuxProfile + "'; ";
                    if ("o1".equals(selinuxProfile)) {
                        /* O1: sys_call_table is in the EL2-protected "Kernel
                           code" range, so the KernelSU LKM's text patch cannot
                           land; its sys_enter tracepoint hook would then turn
                           execve/newfstatat into -ENOSYS for pid1/zygote/uid2000.
                           Skip the built-in LKM and use @o3p_rootd instead. */
                        env = env + "export O3P_NOKSU=1; ";
                    }
                }
            }
            String customPath = null;
            if (customKo != null && customKo.length > 0) {
                customPath = stageCustomKo(customKo, customKoLabel, customKoExtPath);
                if (customPath != null) {
                    env = env + "export O3P_CUSTOM_KO='" + customPath + "'; ";
                    if (customKoForce) {
                        env = env + "export O3P_CUSTOM_KO_FORCE=1; ";
                    }
                } else {
                    sink.onLine("custom ko: 未能推送到设备，本次使用自适应内置模块");
                }
            }
            if (companionKo != null && companionKo.length > 0) {
                String compPath = stageCompanionKo(companionKo);
                if (compPath != null) {
                    env = env + "export O3P_COMPANION_KO='" + compPath + "'; "
                            + "export O3P_COMPANION_PARAM='" + companionParam + "'; ";
                } else {
                    sink.onLine("status companion: 未能推送到设备，SELinux status 隐藏不可用");
                }
            }
            if (wacomBin != null) {
                String wd = "/data/local/tmp/o3w";
                String o3wPath = stageExecBlob(wacomBin, wd + "/o3w", "o3w chain");
                String fcPath = stageKoBlob(wacomFixcred, wd + "/fixcred.ko", "fixcred.ko");
                String fsPath = stageKoBlob(wacomFsfix, wd + "/fsfix.ko", "fsfix.ko");
                String rlPath = stageExecBlob(wacomRelink, wd + "/ksu_relink", "ksu_relink");
                if (o3wPath != null && fcPath != null && fsPath != null && rlPath != null) {
                    env = env + buildWacomEnv(wd, payloadPath, wacomAllowUnverified);
                    if (wacomOnly && !wacomAllowUnverified) {
                        sink.onLine("wacom chain: 本次使用 CVE-2026-99491 Wacom 主链");
                    } else if (wacomAllowUnverified) {
                        sink.onLine("wacom chain: 本次使用实验性 wacom 路径（未验证候选放行）");
                    } else {
                        sink.onLine("wacom chain: 本次使用实验性 wacom 路径");
                    }
                } else {
                    sink.onLine(wacomOnly
                            ? "wacom chain: 资产推送失败（Wacom-only 模式不回退默认链）"
                            : "wacom chain: 资产推送失败，回退默认链");
                    wacomBin = null;
                }
            }
            if (wacomOnly && wacomBin == null) {
                sink.onLine("Wacom-only: Wacom 资产未就绪或推送失败，已阻止回退默认链");
                sink.onExit(-1);
                return;
            }
            String bin = "/data/local/tmp/o3p_" + System.currentTimeMillis() + ".bin";
            String cmd = env + "cp '" + payloadPath + "' " + bin
                    + " && chmod 755 " + bin
                    + " && cd /data/local/tmp"
                    + " && " + bin + " 10000 14000 300 1 6 1 8000 800";
            sink.onLine("payload=" + payloadPath + " fork=" + (fork == null ? "auto" : fork)
                    + (customPath == null ? "" : " custom-ko=" + customPath));
            Process p = newProcess(new String[]{"/system/bin/sh", "-c", cmd},
                    new String[]{}, "/data/local/tmp");
            StreamPump out = new StreamPump(p.getInputStream(), sink, "payload-out");
            StreamPump err = new StreamPump(p.getErrorStream(), sink, "payload-err");
            out.start();
            err.start();
            int code = p.waitFor();
            out.join(3000);
            err.join(3000);
            sink.onExit(code);
        } catch (Throwable t) {
            sink.onLine("RUNNER " + t);
            sink.onExit(-1);
        }
    }

    /* Copy the chosen .ko to /data/local/tmp so the payload can read it.
       Two independent paths: the world-readable external copy is copied by the
       Shizuku shell; if that fails the bytes are piped over stdin. */
    private String stageCustomKo(byte[] data, String label, String extPath) {
        String path = "/data/local/tmp/o3p_custom_" + System.currentTimeMillis() + ".ko";
        try {
            if (extPath != null) {
                String cmd = "rm -f /data/local/tmp/o3p_custom_*.ko 2>/dev/null; "
                        + "cp '" + extPath + "' '" + path + "' 2>/dev/null; "
                        + "chmod 644 '" + path + "' 2>/dev/null; "
                        + "wc -c < '" + path + "' 2>/dev/null";
                long size = sizeOf(runShellSync(cmd));
                if (size == data.length) {
                    sink.onLine("custom ko -> " + path + " (" + data.length + " B, "
                            + (label == null ? "?" : label) + ")");
                    return path;
                }
            }
            String cmd = "rm -f /data/local/tmp/o3p_custom_*.ko 2>/dev/null; "
                    + "cat > '" + path + "'; chmod 644 '" + path + "'; wc -c < '" + path + "'";
            Process p = newProcess(new String[]{"/system/bin/sh", "-c", cmd},
                    new String[]{}, "/data/local/tmp");
            OutputStream in = p.getOutputStream();
            in.write(data);
            in.flush();
            in.close();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[512];
            int n;
            while ((n = p.getInputStream().read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            int code = p.waitFor();
            long size = sizeOf(new String(bos.toByteArray(), "UTF-8"));
            if (code == 0 && size == data.length) {
                sink.onLine("custom ko -> " + path + " (" + data.length + " B, stdin fallback)");
                return path;
            }
            sink.onLine("custom ko: 推送失败 rc=" + code + " size=" + size);
            return null;
        } catch (Throwable t) {
            sink.onLine("custom ko: 推送失败 " + t);
            return null;
        }
    }

    void setCompanion(byte[] data) {
        setCompanion(data, null);
    }

    void setCompanion(byte[] data, String param) {
        this.companionKo = data;
        if (param != null && param.length() > 0) {
            this.companionParam = param;
        }
    }

    /* Experimental wacom chain: o3w binary + helper .ko files + ksu_relink. */
    void setWacom(byte[] bin, byte[] fixcred, byte[] fsfix, byte[] relink) {
        this.wacomBin = bin;
        this.wacomFixcred = fixcred;
        this.wacomFsfix = fsfix;
        this.wacomRelink = relink;
    }

    void setAssets(AssetStore store) {
        this.assets = store;
    }

    void setShadowAsset(String name) {
        this.shadowAsset = name;
    }

    void setCompanionAsset(String name) {
        this.companionAsset = name;
    }

    void setWacomAssets(String bin, String fixcred, String fsfix, String relink) {
        this.wacomBinAsset = bin;
        this.wacomFixcredAsset = fixcred;
        this.wacomFsfixAsset = fsfix;
        this.wacomRelinkAsset = relink;
    }

    /** Called on the payload worker so the Activity thread never reads assets. */
    private void loadAssets() {
        if (assets == null) {
            return;
        }
        if (shadowKo == null && shadowAsset != null) {
            shadowKo = assets.read(shadowAsset);
            if (shadowKo == null) {
                sink.onLine("shadow ko: 资产读取失败");
            }
        }
        if (companionKo == null && companionAsset != null) {
            companionKo = assets.read(companionAsset);
            if (companionKo == null) {
                sink.onLine("status companion: 资产读取失败");
            }
        }
        if (wacomBin == null && wacomBinAsset != null) {
            wacomBin = assets.read(wacomBinAsset);
            wacomFixcred = assets.read(wacomFixcredAsset);
            wacomFsfix = assets.read(wacomFsfixAsset);
            wacomRelink = assets.read(wacomRelinkAsset);
            if (wacomBin == null || wacomFixcred == null || wacomFsfix == null
                    || wacomRelink == null) {
                sink.onLine(wacomOnly
                        ? "wacom chain: 资产读取失败（Wacom-only 模式不回退默认链）"
                        : "wacom chain: 资产读取失败，回退默认链");
                wacomBin = null;
            }
        }
    }

    private String stageExecBlob(byte[] data, String path, String label) {
        try {
            String dir = path.substring(0, path.lastIndexOf('/'));
            String cmd = "mkdir -p '" + dir + "' 2>/dev/null; rm -f '" + path + "' 2>/dev/null; "
                    + "cat > '" + path + "'; chmod 755 '" + path + "'; wc -c < '" + path + "'";
            Process p = newProcess(new String[]{"/system/bin/sh", "-c", cmd},
                    new String[]{}, "/data/local/tmp");
            OutputStream in = p.getOutputStream();
            in.write(data);
            in.flush();
            in.close();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[512];
            int n;
            while ((n = p.getInputStream().read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            int code = p.waitFor();
            long size = sizeOf(new String(bos.toByteArray(), "UTF-8"));
            if (code == 0 && size == data.length) {
                sink.onLine(label + " -> " + path + " (" + data.length + " B)");
                return path;
            }
            sink.onLine(label + ": 推送失败 rc=" + code + " size=" + size);
        } catch (Throwable t) {
            sink.onLine(label + ": 推送失败 " + t);
        }
        return null;
    }

    /* Push the selinux status companion to /data/local/tmp over stdin. */
    private String stageCompanionKo(byte[] data) {
        return stageKoBlob(data, "/data/local/tmp/o3selhide.ko", "companion ko");
    }

    /* Push the shadow shim to /data/local/tmp over stdin (the app's private
       files are not readable by the shell uid). */
    private String stageShadowKo(byte[] data) {
        return stageKoBlob(data, "/data/local/tmp/o3ksu_shadow.ko", "shadow ko");
    }

    /* Push a .ko blob to /data/local/tmp over stdin (the app's private files
       are not readable by the shell uid). */
    private String stageKoBlob(byte[] data, String path, String label) {
        try {
            String cmd = "rm -f '" + path + "' 2>/dev/null; cat > '" + path + "'; "
                    + "chmod 644 '" + path + "'; wc -c < '" + path + "'";
            Process p = newProcess(new String[]{"/system/bin/sh", "-c", cmd},
                    new String[]{}, "/data/local/tmp");
            OutputStream in = p.getOutputStream();
            in.write(data);
            in.flush();
            in.close();
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[512];
            int n;
            while ((n = p.getInputStream().read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            int code = p.waitFor();
            long size = sizeOf(new String(bos.toByteArray(), "UTF-8"));
            if (code == 0 && size == data.length) {
                sink.onLine(label + " -> " + path + " (" + data.length + " B)");
                return path;
            }
            sink.onLine(label + ": 推送失败 rc=" + code + " size=" + size);
            return null;
        } catch (Throwable t) {
            sink.onLine(label + ": 推送失败 " + t);
            return null;
        }
    }

    private static long sizeOf(String out) {
        if (out == null) {
            return -1;
        }
        String digits = out.trim().replaceAll("[^0-9]", "");
        if (digits.length() == 0) {
            return -1;
        }
        try {
            return Long.parseLong(digits);
        } catch (Throwable t) {
            return -1;
        }
    }

    public static Process newProcess(String[] cmd, String[] env, String dir) throws Exception {
        Method m = Shizuku.class.getDeclaredMethod("newProcess",
                String[].class, String[].class, String.class);
        m.setAccessible(true);
        Object o = m.invoke(null, cmd, env, dir);
        return (Process) o;
    }

    public static String runShellSync(String cmd) {
        try {
            Process p = newProcess(new String[]{"/system/bin/sh", "-c", cmd},
                    new String[]{}, "/data/local/tmp");
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = p.getInputStream().read(buf)) > 0) {
                bos.write(buf, 0, n);
            }
            p.waitFor();
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            Throwable c = t;
            while (c.getCause() != null) {
                c = c.getCause();
            }
            return "ERR " + t.getClass().getSimpleName() + ": " + c;
        }
    }
}
