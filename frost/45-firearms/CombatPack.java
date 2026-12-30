package northatlas;

import com.google.gson.*;
import java.util.*;
import java.util.zip.ZipFile;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import net.neoforged.fml.loading.FMLPaths;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** The existing Atlas mixin calls this before TaCZ enumerates gun packs on either side. */
public final class CombatPack {
    private static boolean ready;
    private static final String PREFIX = "assets/tacz/custom/tacz_default_gun/";
    private static final String OLD = "7e41be188b3a155aded2b10470cd523646e42ac812ab5101907a6087ac53a389";

    private static String hash(Path path) throws Exception {
        var md = MessageDigest.getInstance("SHA-256");
        try (var stream = new DigestInputStream(Files.newInputStream(path), md)) {
            stream.transferTo(OutputStream.nullOutputStream());
        }
        return HexFormat.of().formatHex(md.digest());
    }

    private static void patch(JsonObject into, JsonObject settings) {
        for (var entry : settings.entrySet()) {
            var key = entry.getKey();
            var value = entry.getValue();
            if (value.isJsonNull()) into.remove(key);
            else if (value.isJsonObject()) patch(into.getAsJsonObject(key), value.getAsJsonObject());
            else into.add(key, value);
        }
    }

    private static byte[] tune(String path, byte[] raw, JsonObject rules) {
        var edits = rules.getAsJsonObject("patches");
        if (!edits.has(path)) return raw;
        var changes = edits.get(path);
        if (changes.isJsonArray()) return changes.toString().getBytes(UTF_8);
        // TaCZ uses both block and line comments in its original JSON.
        var doc = JsonParser.parseString(new String(raw, UTF_8)).getAsJsonObject();
        var values = changes.getAsJsonObject().deepCopy();
        if (values.has("refit_camera")) {
            // Affect only the overview inside M. Keep the barrel, sight and first person anchors.
            var pivot = values.remove("refit_camera").getAsJsonArray();
            int count = 0;
            for (var geometry : doc.getAsJsonArray("minecraft:geometry")) {
                for (var value : geometry.getAsJsonObject().getAsJsonArray("bones")) {
                    var bone = value.getAsJsonObject();
                    if ("refit_view".equals(bone.get("name").getAsString())) {
                        bone.add("pivot", pivot);
                        count++;
                    }
                }
            }
            if (count != 1) throw new IllegalStateException("Missing refit view in " + path);
        }
        if (values.has("tabs")) {
            var tabs = new JsonArray();
            var wanted = values.remove("tabs").getAsJsonObject();
            for (var item : doc.getAsJsonArray("tabs")) {
                var tab = item.getAsJsonObject();
                String key = tab.get("id").getAsString();
                if (wanted.has(key)) {
                    patch(tab, wanted.getAsJsonObject(key));
                    tabs.add(tab);
                }
            }
            if (tabs.size() != wanted.size()) throw new IllegalStateException("Missing tabs in " + path);
            doc.add("tabs", tabs);
        }
        patch(doc, values);
        return doc.toString().getBytes(UTF_8);
    }

    private static void checkDirectory(Path folder) throws IOException {
        if (!Files.isDirectory(folder, NOFOLLOW_LINKS) || Files.isSymbolicLink(folder))
            throw new IOException("Expected a real directory: " + folder);
    }

    // Hashes are calculated with the same transformer at build time. The expected
    // file set is in the Atlas JAR, never inferred from an arbitrary local directory.
    static JsonObject expand(Path jar, Path staging, JsonObject rules) throws Exception {
        JsonObject files = new JsonObject();
        try (var archive = new ZipFile(jar.toFile())) {
            for (var item : rules.getAsJsonArray("keep")) {
                var name = item.getAsString();
                Path dest = staging.resolve(name).normalize();
                if (!dest.startsWith(staging) || dest.equals(staging)) throw new IOException(name);
                Files.createDirectories(dest.getParent());
                try (var raw = archive.getInputStream(archive.getEntry(PREFIX + name))) {
                    Files.write(dest, tune(name, raw.readAllBytes(), rules), StandardOpenOption.CREATE_NEW);
                }
                files.addProperty(name, hash(dest));
            }
        }
        return files;
    }

    private static void verify(Path pack, JsonObject expected) throws Exception {
        checkDirectory(pack);
        int checked = 0;
        try (var stream = Files.walk(pack)) {
            for (var it = stream.iterator(); it.hasNext();) {
                var file = it.next();
                if (Files.isDirectory(file, NOFOLLOW_LINKS)) continue;
                String name = pack.relativize(file).toString().replace('\\', '/');
                if (!Files.isRegularFile(file, NOFOLLOW_LINKS) || !expected.has(name)
                        || !expected.get(name).getAsString().equals(hash(file)))
                    throw new IOException("Unrecognised or modified TaCZ file, kept untouched: " + file);
                checked++;
            }
        }
        if (checked != expected.size()) throw new IOException("Missing files in " + pack);
    }

    // Move only a byte-verified 0.9.16 pack. Keep the whole recovery copy outside
    // the directory scanned by TaCZ, so old gun ids cannot be registered twice.
    static String install(Path home, JsonObject rules) throws Exception {
        var jar = home.resolve("mods").resolve(rules.get("jar").getAsString());
        if (!rules.get("sha256").getAsString().equals(hash(jar))) throw new IOException("Expected original TaCZ 1.2.0-hotfix2");
        Path root = home.resolve("tacz");
        Files.createDirectories(root);
        checkDirectory(root);
        Path pack = root.resolve("tacz_default_gun");
        Path marker = root.resolve("frost-0916.json");
        var expected = rules.getAsJsonObject("files");
        boolean upgrade = Files.exists(pack, NOFOLLOW_LINKS);
        if (upgrade) {
            if (!Files.exists(marker, NOFOLLOW_LINKS)) {
                verify(pack, expected);
                return "verified";
            }
            if (!Files.isRegularFile(marker, NOFOLLOW_LINKS) || !OLD.equals(hash(marker)))
                throw new IOException("Foreign TaCZ manifest, kept untouched: " + marker);
            verify(pack, JsonParser.parseString(Files.readString(marker)).getAsJsonObject());
        } else if (Files.exists(marker, NOFOLLOW_LINKS)) {
            throw new IOException("Legacy manifest without its pack: " + marker);
        }
        var staging = Files.createTempDirectory(home, ".arsenal-r8-");
        try {
            if (!expand(jar, staging, rules).equals(expected)) throw new IOException("Inconsistent R8 transformation");
            if (upgrade) {
                var save = Files.createTempDirectory(home, "frost-before-r8-");
                var oldPack = save.resolve(pack.getFileName());
                var oldMarker = save.resolve(marker.getFileName());
                Files.move(pack, oldPack);
                try {
                    Files.move(marker, oldMarker);
                    Files.move(staging, pack);
                } catch (Exception failed) {
                    if (Files.exists(oldMarker)) Files.move(oldMarker, marker);
                    Files.move(oldPack, pack);
                    throw failed;
                }
                return "upgraded; backup " + save.getFileName();
            }
            Files.move(staging, pack);
            return "created";
        } finally {
            if (Files.isDirectory(staging, NOFOLLOW_LINKS)) {
                try (var files = Files.walk(staging)) {
                    for (var file : files.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
                }
            }
        }
    }

    public static synchronized void prepare() {
        if (ready) return;
        try (var in = CombatPack.class.getResourceAsStream("/northatlas/combat.json")) {
            var rules = JsonParser.parseReader(new InputStreamReader(in, UTF_8)).getAsJsonObject();
            var action = install(FMLPaths.GAMEDIR.get().toAbsolutePath().normalize(), rules);
            System.out.println("FROST Arsenal R8 " + action + " (12 guns, 5 calibres, 20 accessories)");
            ready = true;
        } catch (Exception e) {
            throw new IllegalStateException("FROST WAR Arsenal R8 could not prepare TaCZ: " + e.getMessage(), e);
        }
    }
}
