package northatlas;

import com.google.gson.JsonParser;
import java.nio.file.Files;
import java.nio.file.Path;

/** Build tool only. Create the digest list or exercise the same installer in a disposable profile. */
public final class Index {
    public static void main(String[] args) throws Exception {
        Path rulesPath = Path.of(args[0]);
        var rules = JsonParser.parseString(Files.readString(rulesPath)).getAsJsonObject();
        if (args.length == 2) {
            System.out.println(CombatPack.install(Path.of(args[1]).toAbsolutePath().normalize(), rules));
        } else {
            var output = Path.of(args[2]).toAbsolutePath().normalize();
            Files.createDirectory(output);
            rules.add("files", CombatPack.expand(Path.of(args[1]), output, rules));
            Files.writeString(rulesPath, rules.toString());
        }
    }
}
