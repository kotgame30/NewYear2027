import java.nio.file.*;
import java.util.*;
import javax.tools.ToolProvider;
import java.net.URLClassLoader;

/** Run from this directory using a JDK: java Verify.java */
class Verify {
    public static void main(String[] args) throws Exception {
        var javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null || Runtime.version().feature() < 21) throw new IllegalStateException("JDK 21 required");
        var out = Files.createTempDirectory(Path.of("."), "build-test-");
        try {
            var files = new ArrayList<>(List.of("-encoding","UTF-8","-proc:none","-source","21","-target","21","-d",out.toString()));
            for (String root : List.of("src","test")) try (var walk=Files.walk(Path.of(root))) {
                walk.map(Path::toString).filter(p->p.endsWith(".java")).forEach(files::add);
            }
            if (javac.run(null,null,null,files.toArray(String[]::new)) != 0) throw new IllegalStateException("Compilation failed");
            try (var loader = new URLClassLoader(new java.net.URL[]{out.toUri().toURL()}, ClassLoader.getPlatformClassLoader())) {
                for (String test:List.of("MafiaTest","ShelterTest","TableTest","MinutesTest"))
                    loader.loadClass("frostwar.table."+test).getMethod("main",String[].class).invoke(null,(Object)args);
            }
        } finally {
            try (var walk=Files.walk(out)) {
                for (var p:walk.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
            }
        }
    }
}
