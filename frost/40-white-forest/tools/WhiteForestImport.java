// Optional, offline import from a *backup*. Run as a Java 21 source file in
// the extracted installer, before Start-DeepWinter has created its runtime.
// The source and existing destinations are never opened for writing.
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import java.util.zip.ZipFile;
import java.util.zip.GZIPInputStream;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;
import static java.nio.file.StandardOpenOption.*;

public final class WhiteForestImport {
    private static final String INDEX_PIN = "DIGEST_OF_LAYOUT";
    private static final int SECTOR = 4096;
    private static final String OUTER = "frost-outer-lucky.tsv";
    private static final String CAMPAIGN = "white-forest.campaign";
    private static final String CLIENT = "Frost1211";
    private static final Path SETUP = Path.of("").toAbsolutePath().normalize();
    private static final Path TARGET = SETUP.resolve("runtime-white-forest");
    private static final Path TEMPLATE = SETUP.resolve(CLIENT + ".zip");
    private static final Path INDEX = SETUP.resolve("white-forest-map.tsv");

    private record Patch(String oldHash, String newHash) {
        boolean changes() { return !oldHash.equals(newHash); }
    }
    private final Map<String,Map<Integer,Patch>> plan = new TreeMap<>();
    private final List<String> sites;
    private final int area;

    private static void require(boolean value, String reason) throws IOException {
        if (!value) throw new IOException(reason);
    }
    private static MessageDigest sha256() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static String hex(byte[] bytes) { return HexFormat.of().formatHex(bytes); }
    private static String hash(Path file) throws IOException {
        MessageDigest md = sha256();
        try (InputStream stream = Files.newInputStream(file);
             DigestInputStream digest = new DigestInputStream(stream, md)) {
            digest.transferTo(OutputStream.nullOutputStream());
        }
        return hex(md.digest());
    }
    private static String hash(List<String> rows) {
        return hex(sha256().digest((String.join("\n", rows) + "\n").getBytes(StandardCharsets.US_ASCII)));
    }
    private static List<String> lines(Path file) throws IOException {
        return Files.readAllLines(file, StandardCharsets.US_ASCII);
    }

    // A client-only copy can carry fjord.campaign without ever building the theatre.
    // The dedicated 0.9.13 builder cannot safely graft it onto already ticked terrain.
    // Parse only SnowPlay's small versioned SavedData schema. Never synthesize readiness.
    private static void requireTheatre(Path src) throws IOException {
        Path file = src.resolve("data/frost_snow_play.dat");
        String fail = "Use an initialized 0.9.13 dedicated campaign backup with Magpie Theatre ready.";
        require(Files.isRegularFile(file, NOFOLLOW_LINKS), fail);
        byte[] raw;
        try (GZIPInputStream in = new GZIPInputStream(Files.newInputStream(file))) {
            raw = in.readNBytes(65537);
        }
        require(raw.length <= 65536, fail);
        long anchor = (1662L << 38) | ((-1597L & 0x3ffffffL) << 12) | 68L;
        boolean ready = false, inFjord = false;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw))) {
            require(in.readUnsignedByte() == 10 && in.readUTF().isEmpty(), fail);
            Set<String> root = new HashSet<>(), fields = new HashSet<>();
            for (int type; (type = in.readUnsignedByte()) != 0;) {
                String name = in.readUTF();
                require(root.add(name), fail);
                if (type == 3 && name.equals("DataVersion")) {
                    require(in.readInt() == 3955, fail);
                    continue;
                }
                require(type == 10 && name.equals("data"), fail);
                for (int kind; (kind = in.readUnsignedByte()) != 0;) {
                    String key = in.readUTF();
                    require(fields.add(key), fail);
                    switch (key) {
                        case "Ready" -> ready = kind == 1 && in.readUnsignedByte() == 1;
                        case "Anchor" -> inFjord = kind == 4 && in.readLong() == anchor;
                        case "Step" -> { require(kind == 3, fail); in.readInt(); }
                        case "Done" -> {
                            require(kind == 9, fail);
                            int tag = in.readUnsignedByte(), count = in.readInt();
                            require(count >= 0 && (tag == 8 || tag == 0 && count == 0), fail);
                            for (int i = 0; i < count; i++) in.readUTF();
                        }
                        default -> throw new IOException(fail);
                    }
                }
            }
            require(ready && inFjord && root.contains("DataVersion") && in.available() == 0, fail);
        }
    }

    private WhiteForestImport(Path src) throws IOException {
        require(hash(INDEX).equals(INDEX_PIN), "Map index is missing or corrupted");
        require(hash(TEMPLATE).equals(Files.readString(SETUP.resolve("world.sha256")).strip()),
                "Map checksum mismatch");
        require(Files.isRegularFile(src.resolve("level.dat"), NOFOLLOW_LINKS)
                && Files.isRegularFile(src.resolve("fjord.campaign"), NOFOLLOW_LINKS)
                && Files.readString(src.resolve("fjord.campaign")).strip().equals("fjord-v1")
                && Files.notExists(src.resolve(".lodge-only"), NOFOLLOW_LINKS)
                && Files.notExists(src.resolve(CAMPAIGN), NOFOLLOW_LINKS),
                "Expected a 0.9.13 Fjord backup without White Forest");
        requireTheatre(src);
        List<String> rows = lines(INDEX);
        String[] header = rows.removeFirst().split("\t");
        require(header.length == 6 && header[0].equals("fjord-v1"), "Map index format");
        area = Integer.parseInt(header[1]);
        sites = lines(src.resolve(OUTER));
        require(hash(lines(src.resolve("lucky-sites.tsv"))).equals(header[3])
                && hash(sites).equals(header[4]), "Different campaign or changed lucky sites");
        int terrain = 0, actors = 0, protectedFiles = 0;
        for (String line : rows) {
            String[] v = line.split("\t");
            if (v[0].equals("site")) {
                String prev = String.join("\t", v[1], v[2], v[3], v[4]);
                int i = sites.indexOf(prev);
                require(i >= 0 && i == sites.lastIndexOf(prev), "Lucky site " + v[1]);
                sites.set(i, String.join("\t", v[1], v[5], v[6], v[7]));
            } else {
                require(v.length == 5 && v[0].matches("region|entities|poi")
                        && v[1].matches("r\\.-?\\d+\\.-?\\d+\\.mca"), "Invalid region key");
                String key = v[0] + "/" + v[1];
                int slot = Integer.parseInt(v[2]);
                Patch p = new Patch(v[3],v[4]);
                require(slot >= 0 && slot < 1024
                        && plan.computeIfAbsent(key, k -> new TreeMap<>()).put(slot,p) == null,
                        "Duplicate record");
                protectedFiles++;
                if (p.changes()) {
                    if (v[0].equals("region")) terrain++;
                    else if (v[0].equals("entities")) actors++;
                    else throw new IOException("Unexpected POI edits");
                }
            }
        }
        require(area > 0 && terrain == area && actors == Integer.parseInt(header[2])
                && protectedFiles == 3 * area && hash(sites).equals(header[5]), "Incomplete map index");
    }

    // Only the compressed payload (including its length and compression flag)
    // is compared. A different timestamp or a compacted region is harmless.
    private static final class Region {
        final byte[][] rows = new byte[1024][];
        final int[] times = new int[1024];
        Region(byte[] raw) throws IOException {
            if (raw == null) return;
            require(raw.length >= 2 * SECTOR && raw.length % SECTOR == 0, "Invalid region size");
            ByteBuffer buf = ByteBuffer.wrap(raw);
            BitSet seen = new BitSet();
            for (int i = 0; i < 1024; i++) {
                int entry = buf.getInt(4 * i);
                times[i] = buf.getInt(SECTOR + 4 * i);
                if (entry == 0) continue;
                int start = entry >>> 8, count = entry & 255;
                require(start >= 2 && count > 0 && start + count <= raw.length / SECTOR
                        && seen.nextClearBit(start) == start && seen.get(start, start + count).isEmpty(),
                        "Bad region sector " + i);
                seen.set(start, start + count);
                int pos = start * SECTOR;
                int size = buf.getInt(pos);
                require(size >= 1 && size <= SECTOR * count - 4, "Invalid record size " + i);
                rows[i] = Arrays.copyOfRange(raw, pos, pos + size + 4);
            }
        }
        static Region from(Path file) throws IOException {
            return new Region(Files.notExists(file,NOFOLLOW_LINKS) ? null : Files.readAllBytes(file));
        }
        String id(int slot) {
            return rows[slot] == null ? "-" : hex(sha256().digest(rows[slot]));
        }
        void write(Path file) throws IOException {
            ByteBuffer header = ByteBuffer.allocate(2 * SECTOR);
            int next = 2;
            for (int i=0; i<1024; i++) {
                header.putInt(SECTOR + 4 * i, times[i]);
                if (rows[i] == null) continue;
                int sectors = (rows[i].length + SECTOR - 1) / SECTOR;
                require(sectors <= 255 && next < (1 << 24), "Unsupported region size");
                header.putInt(i * 4, (next << 8) | sectors);
                next += sectors;
            }
            Files.createDirectories(file.getParent());
            try (OutputStream out = new BufferedOutputStream(Files.newOutputStream(file, CREATE_NEW, WRITE))) {
                out.write(header.array());
                byte[] pad = new byte[SECTOR];
                for (byte[] row : rows) if (row != null) {
                    out.write(row);
                    out.write(pad, 0, (-row.length) & (SECTOR - 1));
                }
            }
            Region check = from(file);
            require(Arrays.deepEquals(check.rows,rows) && Arrays.equals(check.times,times),
                    "Read-back failed for " + file.getFileName());
        }
    }

    private static boolean replacement(Map<Integer,Patch> edits) {
        return edits != null && edits.values().stream().anyMatch(Patch::changes);
    }
    private void checkArea(Path src) throws IOException {
        for (var entry : plan.entrySet()) {
            String name = entry.getKey();
            Region input = Region.from(src.resolve(name));
            String[] pos = name.substring(name.indexOf('/')+1).split("\\.");
            int baseX = 32 * Integer.parseInt(pos[1]), baseZ = 32 * Integer.parseInt(pos[2]);
            for (var edit : entry.getValue().entrySet()) {
                int i = edit.getKey(), x=baseX+i%32, z=baseZ+i/32;
                require(input.id(i).equals(edit.getValue().oldHash()),
                        "Changed " + name.split("/")[0] + " chunk X=" + x + " Z=" + z
                        + ". Cannot guarantee the area is empty. No import.");
                Path external = src.resolve(name).resolveSibling("c."+x+"."+z+".mcc");
                require(Files.notExists(external,NOFOLLOW_LINKS), "External chunk at " + x + "," + z);
            }
        }
    }
    private void patch(Path src, Path dst) throws IOException {
        try (ZipFile zip = new ZipFile(TEMPLATE.toFile())) {
            for (var entry : plan.entrySet()) {
                String name = entry.getKey();
                if (!replacement(entry.getValue())) continue;
                Region previous = Region.from(src.resolve(name));
                Region addition;
                try (var stream = zip.getInputStream(zip.getEntry(CLIENT + "/" + name))) {
                    addition = new Region(stream.readAllBytes());
                }
                for (var edit : entry.getValue().entrySet()) {
                    int i = edit.getKey();
                    Patch p = edit.getValue();
                    require(previous.id(i).equals(p.oldHash()) && addition.id(i).equals(p.newHash()),
                            "Record changed during import or wrong template: " + name + "/" + i);
                    if (p.changes()) {
                        previous.rows[i] = addition.rows[i];
                        previous.times[i] = addition.times[i];
                    }
                }
                previous.write(dst.resolve(name));
            }
        }
        Files.write(dst.resolve(OUTER), sites, StandardCharsets.US_ASCII, CREATE_NEW, WRITE);
        require(lines(dst.resolve(OUTER)).equals(sites), "Copied lucky sites changed");
        Files.writeString(dst.resolve(CAMPAIGN), "white-forest-v1\n", CREATE_NEW, WRITE);
    }

    private static void regular(Path p, BasicFileAttributes a) throws IOException {
        require(!a.isOther() && !a.isSymbolicLink() && (a.isRegularFile() || a.isDirectory())
                && p.toRealPath().equals(p), "Unexpected link or special file in backup: " + p.getFileName());
    }
    private void copyTree(Path src, Path dst) throws IOException {
        // Preflight visits the same tree with dst == null before any write.
        Files.walkFileTree(src, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes a) throws IOException {
                regular(p,a);
                if (dst != null) Files.createDirectory(dst.resolve(src.relativize(p)));
                return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path p, BasicFileAttributes a) throws IOException {
                regular(p,a);
                String rel = src.relativize(p).toString().replace('\\','/');
                if (dst != null && !rel.equals("session.lock") && !rel.equals(OUTER) && !replacement(plan.get(rel))) {
                    Path target = dst.resolve(src.relativize(p));
                    Files.copy(p,target);
                    require(Files.mismatch(p,target) == -1, "Backup changed while copying " + p.getFileName());
                }
                return FileVisitResult.CONTINUE;
            }
        });
    }
    private void install(Path src) throws IOException {
        copyTree(src,null);
        checkArea(src);
        Path staging = Files.createTempDirectory(SETUP,"white-forest-partial-");
        try {
            Path dst = staging.resolve(CLIENT);
            copyTree(src,dst);
            patch(src,dst);
            Files.writeString(staging.resolve("frost-1211.marker"), CLIENT + "\n", CREATE_NEW, WRITE);
            require(Files.notExists(TARGET,NOFOLLOW_LINKS), "Destination already exists");
            Files.move(staging,TARGET); // same directory, no replacement
        } catch (IOException | RuntimeException e) {
            System.err.println("Incomplete private copy left at " + staging.getFileName() + ". Do not publish it.");
            throw e;
        }
        System.out.println("OK. Imported " + area + " terrain chunks into a new private runtime. Start with Start-DeepWinter.cmd.");
    }
    private static void run(String[] args) throws IOException {
        require(args.length == 2 && args[0].equals("--backup"),
                "From the unstarted installer: java WhiteForestImport.java --backup <offline-backup-of-Frost1211>");
        require(Files.notExists(TARGET,NOFOLLOW_LINKS), "Destination exists. Use a freshly extracted setup.");
        Path backup = Path.of(args[1]).toAbsolutePath().normalize();
        Path src = backup.toRealPath();
        require(!Files.isSymbolicLink(backup) && Files.isDirectory(src,NOFOLLOW_LINKS)
                && !SETUP.toRealPath().startsWith(src), "Use a separate, local offline backup directory.");
        Path lock = src.resolve("session.lock");
        if (Files.notExists(lock,NOFOLLOW_LINKS)) {
            new WhiteForestImport(src).install(src);
        } else {
            regular(lock,Files.readAttributes(lock,BasicFileAttributes.class,NOFOLLOW_LINKS));
            try (var ch = FileChannel.open(lock, READ); var held = ch.tryLock(0,Long.MAX_VALUE,true)) {
                require(held != null, "The backup is open by Minecraft. Use an offline copy.");
                new WhiteForestImport(src).install(src);
            }
        }
    }
    public static void main(String[] args) {
        try { run(args); }
        catch (Exception e) {
            System.err.println("Import stopped. " + e.getMessage());
            System.exit(2);
        }
    }
}
