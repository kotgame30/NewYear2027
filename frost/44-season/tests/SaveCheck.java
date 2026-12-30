package fw.season;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** Logic-only. Argument is a new, empty test folder. */
public final class SaveCheck {
    record Entry(UUID token, int generation) {}
    static void need(boolean b) { if (!b) throw new AssertionError("storage"); }
    static RecordStore<Entry> open(Path test) throws IOException {
        return new RecordStore<>(test, "receipt", Entry.class, () -> new Entry(UUID.randomUUID(),0), v -> {
            need(v.token != null && v.generation >= 0);
        });
    }
    static void flush(RecordStore<Entry> store) throws InterruptedException {
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
        while (!store.failed() && !store.idle() && System.nanoTime() < end) {
            store.pump();
            Thread.sleep(2);
        }
    }
    public static void main(String[] args) throws Exception {
        Path test=Files.createDirectory(Path.of(args[0]));
        Path dir=test.resolve("data/fw30");
        Path a=dir.resolve("receipt.bin"), b=dir.resolve("receipt.bak");
        AtomicInteger seen=new AtomicInteger();
        UUID key=UUID.randomUUID();
        try (var store=open(test)) {
            for (int i=1;i<=12;i++) {
                int n=i;
                need(store.submit(new Entry(key,n), () -> need(seen.incrementAndGet()==n)));
                need(store.tail().generation==i && store.value().generation==0);
                need(!store.submit(store.tail(),null));
            }
            need(seen.get()==0);
            flush(store);
            need(store.idle() && store.value().generation==12 && seen.get()==12);
        }
        byte[] source=Files.readAllBytes(a);
        Files.write(a,new byte[]{0});
        try (var store=open(test)) {
            need(store.value().token.equals(key) && Files.mismatch(a,b)==-1);
        }
        Files.createDirectory(dir.resolve("blocked"));
        try (var store=open(test)) {
            Files.move(a,dir.resolve("blocked/saved"));
            Files.createDirectory(a);
            Files.write(a.resolve("keep"),new byte[]{1});
            store.submit(new Entry(key,13),seen::incrementAndGet);
            flush(store);
            need(store.failed() && !store.writable() && seen.get()==12 && store.value().generation==12);
        }
        Files.move(a,dir.resolve("blocked/test"));
        try (var store=open(test)) { need(store.value().generation==12); }
        source[source.length-1]^=1;
        Files.write(a,source);
        Files.write(b,source);
        boolean stopped=false;
        try (var ignored=open(test)) { throw new AssertionError("invalid state accepted"); }
        catch (IOException expected) { stopped=true; }
        need(stopped);
        System.out.println("OK ordered snapshots, validation, rollback on I/O failure");
    }
}
