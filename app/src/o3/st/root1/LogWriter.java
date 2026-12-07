package o3.st.root1;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.util.concurrent.ArrayBlockingQueue;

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
    private final Object gate = new Object();
    private boolean writing;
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
        synchronized (gate) {
            gate.notifyAll();
        }
    }

    void close() {
        closed = true;
        synchronized (gate) {
            gate.notifyAll();
        }
        worker.interrupt();
        try {
            worker.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        drainRemaining();
    }

    /** Wait until the batcher has written everything queued before a read. */
    void flush() {
        long deadline = System.currentTimeMillis() + 1500;
        while (System.currentTimeMillis() < deadline) {
            boolean idle;
            synchronized (gate) {
                idle = queue.isEmpty() && !writing;
            }
            if (idle) {
                return;
            }
            try {
                Thread.sleep(10);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    public void run() {
        try {
            while (true) {
                String first;
                /* The take and the writing flag must move under the same lock.
                   Otherwise flush() can observe an empty queue with writing=false
                   after poll() removed the line but before this thread marked
                   itself busy, and return before the batch is on disk. */
                synchronized (gate) {
                    first = queue.poll();
                    if (first == null) {
                        if (closed) {
                            break;
                        }
                        try {
                            gate.wait();
                        } catch (InterruptedException e) {
                            if (closed) {
                                break;
                            }
                        }
                        continue;
                    }
                    writing = true;
                }
                StringBuilder batch = new StringBuilder(first).append('\n');
                /* Give the producer a short window so a burst becomes one
                   append instead of one syscall per line. */
                try {
                    Thread.sleep(120);
                } catch (InterruptedException ignored) {
                    /* close() interrupts us; still write the batch already taken. */
                }
                String next;
                while (batch.length() < 64 * 1024 && (next = queue.poll()) != null) {
                    batch.append(next).append('\n');
                }
                append(batch.toString());
                synchronized (gate) {
                    writing = false;
                }
                if (closed) {
                    break;
                }
            }
        } catch (Throwable ignored) {
        } finally {
            synchronized (gate) {
                writing = false;
            }
        }
    }

    private void drainRemaining() {
        StringBuilder rest = new StringBuilder();
        String line;
        while ((line = queue.poll()) != null) {
            rest.append(line).append('\n');
        }
        if (rest.length() > 0) {
            append(rest.toString());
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
