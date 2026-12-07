package o3.st.root1;

import java.util.ArrayList;
import java.util.List;

/**
 * In-memory log cache shared by the UI, clipboard export and diagnostics.
 * Keeps the same caps the Activity historically applied inline: a 200k-char
 * text buffer and the most recent 4000 lines for filtering/rebuilds.
 */
final class LogStore {
    private static final int TEXT_CAP = 200000;
    private static final int TEXT_TRIM = 80000;
    private static final int LINE_CAP = 4000;

    private final StringBuilder text = new StringBuilder();
    private final ArrayList<String> lines = new ArrayList<>();

    synchronized void append(String line) {
        if (text.length() > TEXT_CAP) {
            text.delete(0, TEXT_TRIM);
        }
        text.append(line).append('\n');
        lines.add(line);
        while (lines.size() > LINE_CAP) {
            lines.remove(0);
        }
    }

    synchronized boolean isEmpty() {
        return lines.isEmpty();
    }

    synchronized List<String> lines() {
        return new ArrayList<>(lines);
    }

    synchronized String text() {
        return text.toString();
    }
}
