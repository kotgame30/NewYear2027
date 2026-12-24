package qa.skills;

import com.google.gson.Gson;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.util.*;

final class Probe {
    static final String name = System.getProperty("fw.audit", "");
    static final Gson JSON = new Gson();
    static final Path out = Path.of(name+".ndjson");

    static boolean armed() {
        var requested = System.getProperty("fw.test.copy", "");
        return !requested.isBlank() && name.matches("[a-zA-Z0-9-]+")
                && Path.of("").toAbsolutePath().normalize().equals(Path.of(requested).toAbsolutePath().normalize())
                && Files.isRegularFile(Path.of(".qa-allow"));
    }

    static synchronized void row(String test, Object... pairs) {
        var data = new LinkedHashMap<String,Object>();
        data.put("test", test);
        if (pairs.length % 2 != 0) throw new IllegalArgumentException("Expected key/value pairs");
        for (int i=0; i<pairs.length; i+=2) data.put(pairs[i].toString(), pairs[i+1]);
        try {
            Files.writeString(out, JSON.toJson(data)+"\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static Class<?> type(Object o) throws Exception {
        return o instanceof String s ? Class.forName(s) : o instanceof Class<?> c ? c : o.getClass();
    }
    static Object field(Object o, String key) throws Exception {
        var f = type(o).getDeclaredField(key);
        f.setAccessible(true);
        return f.get(o);
    }
    static Object call(Object o, String key, Class<?>[] types, Object... values) throws Exception {
        var m = type(o).getDeclaredMethod(key, types);
        m.setAccessible(true);
        return m.invoke(o, values);
    }
    static Object construct(String cls, Class<?>[] types, Object... values) throws Exception {
        var m = Class.forName(cls).getDeclaredConstructor(types);
        m.setAccessible(true);
        return m.newInstance(values);
    }
    static void end() {
        System.out.println("P01 END "+name);
    }
    static void fail(Throwable e) {
        e.printStackTrace();
        System.out.println("P01 FAIL "+name);
        end();
    }
}
