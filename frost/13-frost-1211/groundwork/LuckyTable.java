package groundwork;

import java.util.*;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

/** Immutable server rules. A row pairs at most one stack with an independent behaviour. */
record LuckyTable(List<Row> rows) {
    private static final String PREFIX = "lucky.outcome.";
    enum Effect { NONE, STAR, AURORA, SHARE, ECHO, FROST, STEPS, CHOIR }
    enum Place {
        ANY, ORIGINAL, WILD, SKY, COVERED;
        boolean accepts(boolean wild, boolean sky) {
            return switch (this) {
                case ANY -> true;
                case ORIGINAL -> !wild;
                case WILD -> wild;
                case SKY -> sky;
                case COVERED -> !sky;
            };
        }
    }

    record Row(String id, List<Integer> weights, Place place, Effect effect,
               List<String> items, int min, int max, int limit, boolean bonus) {
        int weight(int tier, boolean wild, boolean sky, ToIntFunction<String> used) {
            if (!place.accepts(wild, sky) || (limit != 0 && used.applyAsInt(id) >= limit)) return 0;
            return weights.get(tier);
        }
    }

    // The registry adapter returns 0 if the item is absent or air.
    static LuckyTable load(Properties p, ToIntFunction<String> stackSize) {
        var rows = new ArrayList<Row>();
        for (String key : p.stringPropertyNames().stream().filter(k -> k.startsWith(PREFIX)).sorted().toList()) {
            String id = key.substring(PREFIX.length());
            try {
                if (!id.matches("[a-z0-9_]{1,48}")) throw new IllegalArgumentException("Invalid id");
                String value = p.getProperty(key).trim();
                if (value.equals("off")) continue;
                String[] parts = value.split("\\|", -1);
                if (parts.length != 7) throw new IllegalArgumentException("Expected 7 fields");
                var weights = Arrays.stream(parts[0].split(",", -1)).map(s -> range(s, 0, 10000)).toList();
                if (weights.size() != 3) throw new IllegalArgumentException("Expected weights for all three colours");
                Place place = Place.valueOf(parts[1].toUpperCase(Locale.ROOT));
                Effect effect = Effect.valueOf(parts[2].toUpperCase(Locale.ROOT));
                List<String> items = parts[3].equals("-") ? List.of() : List.of(parts[3].split(",", -1));
                String[] sizes = parts[4].split("-", -1);
                if (sizes.length != 2) throw new IllegalArgumentException("Expected min-max");
                int min = range(sizes[0], items.isEmpty() ? 0 : 1, items.isEmpty() ? 0 : 99);
                int max = range(sizes[1], min, items.isEmpty() ? 0 : 99);
                for (String item : items) {
                    if (!item.matches("[a-z0-9_.-]+:[a-z0-9_./-]+") || stackSize.applyAsInt(item) < max)
                        throw new IllegalArgumentException("Missing item or oversized stack for " + item);
                }
                int limit = range(parts[5], 0, 1000000);
                boolean bonus = switch (parts[6]) {
                    case "yes" -> true;
                    case "no" -> false;
                    default -> throw new IllegalArgumentException("Expected yes or no");
                };
                rows.add(new Row(id, weights, place, effect, items, min, max, limit, bonus));
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(key + " — " + ex.getMessage(), ex);
            }
        }
        if (rows.size() > 1024) throw new IllegalArgumentException("Too many lucky outcomes");
        var table = new LuckyTable(List.copyOf(rows));
        // A draw must remain possible for every colour and location even after all caps are exhausted.
        for (int tier = 0; tier < 3; tier++)
            for (int mask = 0; mask < 4; mask++)
                if (table.total(tier, (mask & 1) != 0, (mask & 2) != 0, ignored -> Integer.MAX_VALUE) == 0)
                    throw new IllegalArgumentException("Missing unlimited lucky outcome for tier " + tier + ", mask " + mask);
        return table;
    }

    private static int range(String text, int min, int max) {
        int n = Integer.parseInt(text);
        if (n < min || n > max) throw new IllegalArgumentException("Out of range " + text);
        return n;
    }

    private int total(int tier, boolean wild, boolean sky, ToIntFunction<String> used) {
        int total = 0;
        for (var row : rows) total += row.weight(tier, wild, sky, used);
        return total;
    }

    Row pick(int tier, boolean wild, boolean sky, ToIntFunction<String> used, IntUnaryOperator random) {
        int ticket = random.applyAsInt(total(tier, wild, sky, used));
        for (var row : rows) {
            ticket -= row.weight(tier, wild, sky, used);
            if (ticket < 0) return row;
        }
        throw new IllegalStateException("Lucky outcome out of range");
    }
}
