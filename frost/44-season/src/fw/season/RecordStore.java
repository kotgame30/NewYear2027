package fw.season;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * An ordered, world-local save queue. The owner thread alone may edit and observe.
 * Give submit an independent value and never mutate it again. Publication happens
 * only on the owner thread, after a durable write. A pending receipt is already
 * visible to subsequent deduplication queries via tail(). No network access.
 */
public final class RecordStore<T> implements AutoCloseable {
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final int MAGIC = 0x46573330, MAX = 8 * 1024 * 1024;
    private static final int HEADER = 16, CHECKSUM = 32;
    private final Thread owner = Thread.currentThread();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "FW30 ordered saves");
        t.setDaemon(true);
        return t;
    });
    private record Entry<T>(T value, Future<?> pending, Runnable after) {}
    private record Frame(long revision, byte[] raw) {}
    private final ArrayDeque<Entry<T>> queue = new ArrayDeque<>();
    private final Class<T> type;
    private final Path primary, mirror;
    private final Consumer<T> check;
    private T tail, durable;
    private long revision;
    private volatile boolean failed;
    private boolean closed;

    public RecordStore(Path world, String file, Class<T> type, Supplier<T> empty, Consumer<T> check) throws IOException {
        if (!file.matches("[a-z][a-z0-9_-]{0,40}")) throw new IOException("FW30 S01");
        this.type = type;
        this.check = check;
        Path dir = world.toAbsolutePath().normalize().resolve("data/fw30");
        Files.createDirectories(dir);
        primary = dir.resolve(file + ".bin");
        mirror = dir.resolve(file + ".bak");
        Frame a = read(primary), b = read(mirror);
        if (a == null && b == null) {
            if (!Files.notExists(primary) || !Files.notExists(mirror)) throw new IOException("FW30 S02");
            tail = empty.get();
            check.accept(tail);
        } else {
            if (a != null && b != null && a.revision == b.revision && !Arrays.equals(a.raw, b.raw))
                throw new IOException("FW30 S03");
            Frame best = b != null && (a == null || b.revision > a.revision) ? b : a;
            revision = best.revision;
            try {
                tail = decode(best.raw);
                check.accept(tail);
            } catch (RuntimeException invalid) {
                throw new IOException("FW30 S04");
            }
            if (a == null || a.revision < revision) replace(primary, best.raw);
            if (b == null || b.revision < revision) replace(mirror, best.raw);
        }
        durable = tail;
    }
    private void owner() {
        if (Thread.currentThread() != owner || closed) throw new IllegalStateException("FW30 S05");
    }
    public boolean writable() { return !failed && !closed && queue.size() < 96; }
    public boolean idle() { owner(); return queue.isEmpty() && !failed; }
    public boolean failed() { return failed; }
    public T tail() { owner(); return tail; }
    public T value() { owner(); return durable; }
    public T edit() { return JSON.fromJson(JSON.toJson(tail()), type); }
    public boolean submit(T value, Runnable after) {
        owner();
        if (!writable() || value == tail) return false;
        check.accept(value);
        long number = Math.incrementExact(revision);
        Future<Void> task = worker.submit(() -> {
            if (failed) throw new IOException("FW30 S06");
            try {
                byte[] raw = encode(number, value);
                replace(primary, raw);
                replace(mirror, raw);
            } catch (IOException | RuntimeException e) {
                failed = true;
                throw new IOException("FW30 S07");
            }
            return null;
        });
        queue.addLast(new Entry<>(value, task, after));
        tail = value;
        revision = number;
        return true;
    }
    public void pump() { drain(false); }
    private void drain(boolean stopping) {
        owner();
        while (!queue.isEmpty()) {
            Entry<T> op = queue.getFirst();
            if (!stopping && !op.pending.isDone()) return;
            try {
                op.pending.get();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                failed = true;
                return;
            } catch (ExecutionException unavailable) {
                failed = true;
                return;
            }
            queue.removeFirst();
            durable = op.value;
            if (!stopping && op.after != null) op.after.run();
        }
    }
    @Override public void close() {
        owner();
        worker.shutdown();
        try { drain(true); }
        finally { closed = true; }
    }
    private static byte[] hash(byte[] raw) {
        try {
            var h = java.security.MessageDigest.getInstance("SHA-256");
            h.update(raw, 0, raw.length - CHECKSUM);
            return h.digest();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException("FW30 S08"); }
    }
    private T decode(byte[] raw) {
        return JSON.fromJson(new String(raw, HEADER, raw.length - HEADER - CHECKSUM, StandardCharsets.UTF_8), type);
    }
    private static byte[] encode(long revision, Object object) throws IOException {
        byte[] body = JSON.toJson(object).getBytes(StandardCharsets.UTF_8);
        if (body.length > MAX) throw new IOException("FW30 S09");
        ByteBuffer b = ByteBuffer.allocate(HEADER + body.length + CHECKSUM);
        b.putInt(MAGIC).putLong(revision).putInt(body.length).put(body);
        b.put(hash(b.array()));
        return b.array();
    }
    private static Frame read(Path path) throws IOException {
        if (Files.notExists(path)) return null;
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) throw new IOException("FW30 S10");
        long length = Files.size(path);
        if (length <= HEADER + CHECKSUM || length > MAX + HEADER + CHECKSUM) return null;
        byte[] raw = Files.readAllBytes(path);
        if (raw.length != length) throw new IOException("FW30 S11");
        ByteBuffer b = ByteBuffer.wrap(raw);
        if (b.getInt() != MAGIC) return null;
        long n = b.getLong();
        if (n < 1 || b.getInt() != raw.length - HEADER - CHECKSUM ||
            !Arrays.equals(hash(raw), Arrays.copyOfRange(raw, raw.length - CHECKSUM, raw.length))) return null;
        return new Frame(n, raw);
    }
    private static void replace(Path path, byte[] bytes) throws IOException {
        Path tmp = Files.createTempFile(path.getParent(), "fw_", ".tmp");
        try {
            try (FileChannel f = FileChannel.open(tmp, StandardOpenOption.WRITE)) {
                ByteBuffer b = ByteBuffer.wrap(bytes);
                while (b.hasRemaining()) f.write(b);
                f.force(true);
            }
            Files.move(tmp, path, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
}
