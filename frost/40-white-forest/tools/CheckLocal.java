// Optional check for a prepared, local-only copy. Does not write any files.
import java.nio.file.*;
import java.util.*;
import java.security.*;
import java.io.*;
class CheckLocal {
    static void require(boolean expected, String message) throws IOException {
        if (!expected) throw new IOException(message);
    }
    static String read(String path) throws IOException {
        return Files.readString(Path.of(path)).strip();
    }
    public static void main(String[] args) throws Exception {
        require(Runtime.version().feature() == 21, "Java 21 required");
        require(read("frost-1211.marker").equals("Frost1211")
                && read("Frost1211/fjord.campaign").equals("fjord-v1")
                && read("Frost1211/white-forest.campaign").equals("white-forest-v1")
                && Files.isRegularFile(Path.of("Frost1211/level.dat"))
                && Files.notExists(Path.of("Frost1211/.lodge-only")), "Expected the White Forest campaign");
        Properties config = new Properties();
        try (var in = Files.newInputStream(Path.of("server.properties"))) { config.load(in); }
        for (String line : List.of("level-name=Frost1211","server-ip=127.0.0.1","server-port=39504",
                "online-mode=true","enforce-secure-profile=true","enable-query=false","enable-rcon=false")) {
            int eq = line.indexOf('=');
            require(line.substring(eq+1).equals(config.getProperty(line.substring(0,eq))), "Expected " + line);
        }
        Set<String> names = new HashSet<>();
        for (String row : Files.readAllLines(Path.of("../local-sha256.txt"))) {
            String[] bits = row.split("  ",2);
            String name = bits[1];
            require(name.matches("[a-zA-Z0-9._+-]+\\.jar") && names.add(name), "Bad entry");
            var hash = MessageDigest.getInstance("SHA-256");
            try (var in = new DigestInputStream(Files.newInputStream(Path.of("mods",name)),hash)) {
                in.transferTo(OutputStream.nullOutputStream());
            }
            require(HexFormat.of().formatHex(hash.digest()).equals(bits[0]), "Changed mod: " + name);
        }
        try (var paths = Files.list(Path.of("mods"))) {
            var jars = paths.map(p -> p.getFileName().toString()).filter(n -> n.toLowerCase(Locale.ROOT).endsWith(".jar")).toList();
            require(jars.size()==27 && names.size()==27 && names.containsAll(jars), "Wrong library set");
        }
        System.out.println("White Forest  |  Frost1211  |  127.0.0.1:39504  |  /stop");
    }
}
