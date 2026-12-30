import java.util.ArrayList;
import java.util.jar.JarFile;
import java.nio.file.Path;

/** Check bytecode and type descriptors without running mod constructors or static initializers. */
public final class Link {
    public static void main(String[] args) {
        try {
            ClassLoader loader = Link.class.getClassLoader();
            if (args.length != 3) throw new IllegalArgumentException();
            for (String file : java.util.List.of(args[0], args[1])) {
                Path expected = Path.of(file).toRealPath();
                var names = new ArrayList<String>();
                try (var jar = new JarFile(expected.toFile())) {
                    jar.stream().filter(e -> e.getName().endsWith(".class")).forEach(e ->
                        names.add(e.getName().substring(0, e.getName().length() - 6).replace('/', '.')));
                }
                if (names.isEmpty()) throw new IllegalStateException();
                for (String name : names) {
                    var c = Class.forName(name, false, loader);
                    var path = Path.of(c.getProtectionDomain().getCodeSource().getLocation().toURI()).toRealPath();
                    if (!path.equals(expected)) throw new IllegalStateException();
                    c.getDeclaredConstructors();
                    c.getDeclaredFields();
                    c.getDeclaredMethods();
                }
            }
            try {
                Adapters.validate(args[2].equalsIgnoreCase("0.8.0-A"));
            } catch (Throwable bad) {
                System.exit(3);
            }
        } catch (Throwable ex) {
            System.exit(2);
        }
    }
}
