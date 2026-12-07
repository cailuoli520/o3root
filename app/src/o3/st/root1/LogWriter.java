package o3.st.root1;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Off-main-thread append-only writer for run.log.
 *
 * <p>The UI thread only enqueues a line. A daemon worker drains a small batch
 * and appends it with one open/write/close, so a chatty payload cannot block
 * the status card. The file is truncated at 2 MiB; the in-memory log is
 * separately capped by Main.</p>
 */
final class LogWriter implements Runnable {
    private static final int QUEUE_LIMIT = 8192;
    private static final long MAX_FILE_BYTES = 2L * 1024L * 1024L;

    private final File file;
    private final ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(QUEUE_LIMIT);
    private final Thread worker;
    private volatile boolean closed;

    LogWriter(File file) {
        this.file = file;
        this.worker = new Thread(this, "o3root-log-writer");
        this.worker.setDaemon(true);
        this.worker.start();
    }

    void write(String line) {
        if (closed || line == null) {
            return;
        }
        if (!queue.offer(line)) {
            /* A stalled disk must not grow memory without bound; drop the
               oldest pending line and keep the newest evidence. */
            queue.poll();
            queue.offer(line);
        }
    }

    void close() {
        closed = true;
        worker.interrupt();
    }

    public void run() {
        try {
            while (!closed) {
                String first = queue.poll(1, TimeUnit.SECONDS);
                if (first == null) {
                    continue;
                }
                StringBuilder batch = new StringBuilder(first).append('\n');
                /* Give the producer a short window so a burst becomes one
                   append instead of one syscall per line. */
                Thread.sleep(120);
                String next;
                while (batch.length() < 64 * 1024 && (next = queue.poll()) != null) {
                    batch.append(next).append('\n');
                }
                append(batch.toString());
            }
        } catch (InterruptedException ignored) {
        } catch (Throwable ignored) {
        }
    }

    private void append(String text) {
        try {
            if (file.length() + text.length() > MAX_FILE_BYTES) {
                new FileOutputStream(file, false).close();
            }
            FileOutputStream out = new FileOutputStream(file, true);
            OutputStreamWriter w = new OutputStreamWriter(out, "UTF-8");
            w.write(text);
            w.close();
        } catch (Throwable ignored) {
        }
    }
}
