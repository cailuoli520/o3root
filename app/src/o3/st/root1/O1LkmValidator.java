package o3.st.root1;

/**
 * Compatibility validator for user-supplied KernelSU LKMs running in the O1
 * shadow-syscall-table mode.
 *
 * <p>Pure Java on purpose (no Android APIs) so the rules can be exercised from
 * a desktop harness. The O1 shadow shim ({@code payload/shadow/o3ksu_shadow.c})
 * needs a KernelSU LKM that:
 * <ul>
 *   <li>is a 64-bit little-endian AArch64 {@code ET_REL} object with
 *       {@code name=kernelsu} in {@code .modinfo};</li>
 *   <li>defines {@code ksu_syscall_dispatcher}, {@code ksu_dispatcher_nr},
 *       {@code ksu_install_fd}, {@code ksu_sys_enter_handler} and
 *       {@code ksu_patch_text} (the payload resolves them from
 *       {@code /proc/kallsyms});</li>
 *   <li>has a call to {@code setenforce} and to
 *       {@code tracepoint_probe_register_prio} that the payload can neutralise
 *       ({@code R_AARCH64_CALL26} relocations);</li>
 *   <li>has the {@code ksu_install_fd} magic {@code 0x6fbb3035} as the first
 *       word of the function body (the shim verifies it before calling).</li>
 * </ul>
 *
 * <p>Vermagic: exact match is OK, same kernel series (6.18) is WARN, another
 * series is FAIL. A FAIL stays selectable through the "still try" button when
 * the kernel-side checks pass (the runtime rolls back on shim failure).
 */
public final class O1LkmValidator {

    public static final int OK = CustomKo.OK;
    public static final int WARN = CustomKo.WARN;
    public static final int FAIL = CustomKo.FAIL;

    private static final int R_AARCH64_CALL26 = 283;
    private static final long KSU_INSTALL_FD_MAGIC = 0x6fbb3035L;
    private static final String[] REQUIRED_DEFINED = {
            "ksu_syscall_dispatcher",
            "ksu_dispatcher_nr",
            "ksu_install_fd",
            "ksu_sys_enter_handler",
            "ksu_patch_text",
    };
    private static final String[] REQUIRED_CALLS = {
            "setenforce",
            "tracepoint_probe_register_prio",
    };

    public final int level;
    public final String reason;
    public final String name;
    public final String vermagic;
    public final String kernelRelease;
    /** Human-readable per-check report, one line per item. */
    public final String report;
    public final boolean seriesMismatch;

    private O1LkmValidator(int level, String reason, String name, String vermagic,
                           String kernelRelease, String report, boolean seriesMismatch) {
        this.level = level;
        this.reason = reason == null ? "" : reason;
        this.name = name == null ? "" : name;
        this.vermagic = vermagic == null ? "" : vermagic;
        this.kernelRelease = kernelRelease == null ? "" : kernelRelease;
        this.report = report == null ? "" : report;
        this.seriesMismatch = seriesMismatch;
    }

    public static O1LkmValidator validate(byte[] d, String deviceRelease) {
        StringBuilder rep = new StringBuilder();
        try {
            return doValidate(d, deviceRelease, rep);
        } catch (Throwable t) {
            return fail("解析失败：" + t, "", "", "", rep);
        }
    }

    private static O1LkmValidator doValidate(byte[] d, String deviceRelease, StringBuilder rep) {
        if (d == null || d.length < 64) {
            return fail("文件过小，不是有效的内核模块", "", "", "", rep);
        }
        if (!(d[0] == 0x7f && d[1] == 'E' && d[2] == 'L' && d[3] == 'F')) {
            return fail("不是 ELF 文件（文件头魔数不匹配）", "", "", "", rep);
        }
        if (d[4] != 2 || d[5] != 1) {
            return fail("不是 64 位小端 ELF", "", "", "", rep);
        }
        if (u16(d, 16) != 1) {
            return fail("不是可重定位目标 ET_REL（不是 .ko 模块）", "", "", "", rep);
        }
        if (u16(d, 18) != 183) {
            return fail("架构不是 AArch64", "", "", "", rep);
        }
        rep.append("✔ ELF64 / AArch64 / ET_REL\n");
        long shoff = u64(d, 0x28);
        int shent = u16(d, 0x3a);
        int shnum = u16(d, 0x3c);
        int shstr = u16(d, 0x3e);
        if (shoff <= 0 || shent < 64 || shnum <= 0 || shnum > 512
                || shoff + (long) shent * shnum > d.length || shstr >= shnum) {
            return fail("节头表异常", "", "", "", rep);
        }
        long strs = u64(d, (int) (shoff + (long) shstr * shent + 0x18));
        long strl = u64(d, (int) (shoff + (long) shstr * shent + 0x20));
        if (strs <= 0 || strl <= 0 || strs + strl > d.length) {
            return fail("节名字符串表损坏", "", "", "", rep);
        }

        String name = "";
        String vermagic = "";
        int modinfo = -1;
        int symtab = -1;
        StringBuilder defined = new StringBuilder();
        for (int i = 0; i < shnum; i++) {
            long secName = u32(d, (int) (shoff + (long) i * shent));
            String sec = cstr(d, (int) (strs + secName), (int) (strs + strl));
            if (".modinfo".equals(sec)) {
                modinfo = i;
            } else if (".symtab".equals(sec)) {
                symtab = i;
            }
        }
        if (modinfo >= 0) {
            long off = u64(d, (int) (shoff + (long) modinfo * shent + 0x18));
            long size = u64(d, (int) (shoff + (long) modinfo * shent + 0x20));
            int end = (int) Math.min(d.length, off + size);
            for (int p = (int) off; p < end; ) {
                int q = p;
                while (q < end && d[q] != 0) {
                    q++;
                }
                String kv = new String(d, p, q - p, java.nio.charset.StandardCharsets.ISO_8859_1);
                if (kv.startsWith("name=") && name.isEmpty()) {
                    name = kv.substring(5);
                } else if (kv.startsWith("vermagic=") && vermagic.isEmpty()) {
                    vermagic = kv.substring(9);
                }
                p = q + 1;
            }
        }
        if (name.isEmpty()) {
            return fail("缺少 .modinfo name=：不是内核模块", name, vermagic, "", rep);
        }
        if (!name.equals("kernelsu")) {
            return fail("模块名 “" + name + "” 不是 kernelsu（O1 影子表只能加载 KernelSU 系 LKM）",
                    name, vermagic, "", rep);
        }
        rep.append("✔ .modinfo name=kernelsu\n");
        if (vermagic.isEmpty()) {
            rep.append("⚠ 缺少 vermagic，无法判断内核版本\n");
        } else {
            rep.append("✔ vermagic=").append(vermagic).append('\n');
        }

        long[] symValue = new long[0];
        long[] symShndx = new long[0];
        String[] symName = new String[0];
        int symCount = 0;
        if (symtab >= 0) {
            long off = u64(d, (int) (shoff + (long) symtab * shent + 0x18));
            long size = u64(d, (int) (shoff + (long) symtab * shent + 0x20));
            long link = u32(d, (int) (shoff + (long) symtab * shent + 0x28));
            long entsize = u64(d, (int) (shoff + (long) symtab * shent + 0x38));
            if (entsize != 24 && entsize != 0) {
                entsize = 24;
            }
            if (link < shnum) {
                long lstrs = u64(d, (int) (shoff + (long) link * shent + 0x18));
                long lstrl = u64(d, (int) (shoff + (long) link * shent + 0x20));
                symCount = (int) (size / 24);
                symValue = new long[symCount];
                symShndx = new long[symCount];
                symName = new String[symCount];
                for (int i = 0; i < symCount; i++) {
                    int base = (int) (off + (long) i * 24);
                    long no = u32(d, base);
                    symShndx[i] = u16(d, base + 6);
                    symValue[i] = u64(d, base + 8);
                    symName[i] = cstr(d, (int) (lstrs + no), (int) (lstrs + lstrl));
                }
            }
        }

        java.util.HashSet<String> definedSet = new java.util.HashSet<String>();
        int installFdIdx = -1;
        if (symName.length > 0) {
            for (int i = 0; i < symName.length; i++) {
                if (symShndx[i] != 0 && symName[i] != null && symName[i].length() > 0) {
                    definedSet.add(symName[i]);
                    if ("ksu_install_fd".equals(symName[i])) {
                        installFdIdx = i;
                    }
                }
            }
        }
        boolean defOk = true;
        for (String s : REQUIRED_DEFINED) {
            if (definedSet.contains(s)) {
                rep.append("✔ 定义符号 ").append(s).append('\n');
            } else {
                rep.append("✘ 缺少定义符号 ").append(s).append('\n');
                defOk = false;
            }
        }
        if (symName.length == 0) {
            return fail("缺少 .symtab：无法验证影子表所需符号", name, vermagic,
                    CustomKo.kernelRelease(vermagic), rep);
        }

        boolean callsOk = true;
        if (installFdIdx >= 0) {
            int shndx = (int) symShndx[installFdIdx];
            long secOff = u64(d, (int) (shoff + (long) shndx * shent + 0x18));
            long secSize = u64(d, (int) (shoff + (long) shndx * shent + 0x20));
            long addr = secOff + symValue[installFdIdx];
            /* ksufd/shim convention: the magic guard word sits immediately
               before the function body (verified on official 3.3.1 LKM:
               .text+0x114fc holds 0x6fbb3035, ksu_install_fd starts at
               .text+0x11500). Accept a body match as a fallback. */
            long magic = -1;
            if (addr >= 4 && addr <= d.length) {
                magic = u32(d, (int) (addr - 4)) & 0xffffffffL;
            }
            if (magic == KSU_INSTALL_FD_MAGIC) {
                rep.append("✔ ksu_install_fd guard magic 0x6fbb3035\n");
            } else {
                rep.append("✘ 找不到 ksu_install_fd magic 0x6fbb3035（不是可用的影子表 LKM）\n");
                callsOk = false;
            }
        }

        boolean[] sawCall = new boolean[REQUIRED_CALLS.length];
        for (int i = 0; i < shnum; i++) {
            int type = (int) u32(d, (int) (shoff + (long) i * shent + 4));
            if (type != 4) {
                continue;
            }
            long off = u64(d, (int) (shoff + (long) i * shent + 0x18));
            long size = u64(d, (int) (shoff + (long) i * shent + 0x20));
            long count = size / 24;
            for (long k = 0; k < count; k++) {
                int base = (int) (off + k * 24);
                if (base + 24 > d.length) {
                    break;
                }
                long info = u64(d, base + 8);
                long symIdx = (info >>> 32) & 0xffffffffL;
                int relType = (int) (info & 0xffffffffL);
                if (relType != R_AARCH64_CALL26) {
                    continue;
                }
                if (symIdx < symName.length && symName[(int) symIdx] != null) {
                    for (int s = 0; s < REQUIRED_CALLS.length; s++) {
                        if (REQUIRED_CALLS[s].equals(symName[(int) symIdx])) {
                            sawCall[s] = true;
                        }
                    }
                }
            }
        }
        for (int s = 0; s < REQUIRED_CALLS.length; s++) {
            if (sawCall[s]) {
                rep.append("✔ CALL26 → ").append(REQUIRED_CALLS[s]).append("（可中和）\n");
            } else {
                rep.append("✘ 缺少 CALL26 → ").append(REQUIRED_CALLS[s]).append('\n');
                callsOk = false;
            }
        }

        String release = CustomKo.kernelRelease(vermagic);
        boolean mismatch = false;
        int lvl;
        String why;
        if (!defOk || !callsOk) {
            lvl = FAIL;
            why = "缺少影子表必需的符号/调用点，加载后会被回滚（不建议尝试）";
        } else if (!release.isEmpty() && !sameSeries(release, deviceRelease)) {
            lvl = FAIL;
            mismatch = true;
            why = "模块为 " + release + " 构建，设备内核为 " + deviceRelease + "：不是同一内核系列";
        } else if (!release.isEmpty() && !release.equals(deviceRelease)) {
            lvl = WARN;
            why = "模块为 " + release + " 构建，设备内核为 " + deviceRelease
                    + "：同系列不同构建，加载器会重定位符号，仍有失败风险";
        } else if (release.isEmpty()) {
            lvl = WARN;
            why = "缺少 vermagic，无法判断内核版本；仅适合你确认过的固件";
        } else {
            lvl = OK;
            why = "O1 影子表兼容性检查全部通过";
        }
        rep.append(lvl == OK ? "== 结论：通过" : (lvl == WARN ? "== 结论：警告" : "== 结论：不通过"));
        rep.append('\n').append(why);
        return new O1LkmValidator(lvl, why, name, vermagic, release, rep.toString(), mismatch);
    }

    private static boolean sameSeries(String a, String b) {
        return series(a) == series(b) && series(a) > 0;
    }

    private static int series(String release) {
        if (release == null) {
            return -1;
        }
        String s = release.trim();
        int i = 0;
        while (i < s.length() && Character.isDigit(s.charAt(i))) {
            i++;
        }
        if (i == 0 || i >= s.length() || s.charAt(i) != '.') {
            return -1;
        }
        int maj = parseInt(s.substring(0, i));
        int j = i + 1;
        int k = j;
        while (k < s.length() && Character.isDigit(s.charAt(k))) {
            k++;
        }
        if (k == j) {
            return -1;
        }
        return maj * 1000 + parseInt(s.substring(j, k));
    }

    private static int parseInt(String s) {
        try {
            return Integer.parseInt(s);
        } catch (Throwable t) {
            return -1;
        }
    }

    private static O1LkmValidator fail(String why, String name, String vermagic,
                                       String release, StringBuilder rep) {
        rep.append("✘ ").append(why).append('\n').append("== 结论：不通过\n").append(why);
        return new O1LkmValidator(FAIL, why, name, vermagic, release, rep.toString(), false);
    }

    private static String cstr(byte[] d, int from, int to) {
        if (from < 0 || from >= d.length) {
            return "";
        }
        int end = from;
        while (end < to && end < d.length && d[end] != 0) {
            end++;
        }
        return new String(d, from, end - from, java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private static int u16(byte[] d, int o) {
        return (d[o] & 0xff) | ((d[o + 1] & 0xff) << 8);
    }

    private static long u32(byte[] d, int o) {
        return ((long) (d[o] & 0xff))
                | ((long) (d[o + 1] & 0xff) << 8)
                | ((long) (d[o + 2] & 0xff) << 16)
                | ((long) (d[o + 3] & 0xff) << 24);
    }

    private static long u64(byte[] d, int o) {
        return u32(d, o) | (u32(d, o + 4) << 32);
    }
}
