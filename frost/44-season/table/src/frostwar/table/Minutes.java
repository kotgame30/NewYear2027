package frostwar.table;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A public notebook. It has no reference to the referee, roles, night or draft ballots.
 * Only spoken words and the final public count cross its boundary. */
final class Minutes {
    private enum Topic { DOUBT, TRUST }
    private final List<String> names;
    private final boolean[] role = new boolean[6];
    private final boolean[] opinion = new boolean[6];
    private final Topic[] draft = new Topic[6];
    private final List<String> lines = new ArrayList<>();
    private String text = "";
    private int day;

    Minutes(List<String> names) { this.names = List.copyOf(names); }

    void begin(int current) {
        day = current;
        Arrays.fill(role, false);
        Arrays.fill(opinion, false);
        Arrays.fill(draft, null);
    }

    private void write(String message) {
        lines.add("День " + day + "   " + message);
        text = String.join("\n", lines.reversed());
    }

    String text() { return text; }

    void count(String title, String tally) {
        write("ИТОГ  ·  " + title + "\n" + tally);
    }

    void buttons(int seat, boolean[] dead, List<Round.Option> options) {
        if (dead[seat]) return;
        if (draft[seat] != null) {
            String prefix = draft[seat] == Topic.DOUBT ? "Сомневаюсь в " : "Ручаюсь за ";
            for (int i = 0; i < 6; i++)
                if (seat != i && !dead[i]) options.add(new Round.Option("say_" + i, prefix + names.get(i)));
            options.add(new Round.Option("say_back", "Назад"));
            return;
        }
        if (!role[seat]) {
            options.add(new Round.Option("say_doctor", "Заявить «Я врач»"));
            options.add(new Round.Option("say_detective", "Заявить «Я сыщик»"));
        }
        if (!opinion[seat]) {
            options.add(new Round.Option("doubt", "Усомниться…"));
            options.add(new Round.Option("trust", "Защитить словом…"));
        }
    }

    String hint(int seat) {
        if (draft[seat] != null) return "Выберите имя для публичного заявления. «Назад» ничего не записывает.";
        if (opinion[seat] && role[seat]) return "Оба заявления записаны. Сверьте слова и голоса в протоколе.";
        if (role[seat]) return "До суда можно ещё усомниться в ком-то или поручиться за него.";
        if (opinion[seat]) return "Можешь ещё назваться врачом или сыщиком. Эти слова никто не проверяет.";
        return "Можешь назваться врачом или сыщиком, даже если блефуешь. Ещё можно высказаться об одном игроке. Оба заявления останутся в протоколе.";
    }

    boolean speak(int seat, boolean[] dead, String key) {
        if (dead[seat]) return false;
        String name = names.get(seat);
        if (draft[seat] != null) {
            if (key.equals("say_back")) {
                draft[seat] = null;
                return true;
            }
            for (int i = 0; i < 6; i++) {
                if (i == seat || dead[i] || !key.equals("say_" + i)) continue;
                String phrase = draft[seat] == Topic.DOUBT ? "Сомневаюсь в " : "Ручаюсь за ";
                write("Слова  ·  " + name + "   «" + phrase + names.get(i) + "»");
                opinion[seat] = true;
                draft[seat] = null;
                return true;
            }
            return false;
        }
        if (!role[seat] && (key.equals("say_doctor") || key.equals("say_detective"))) {
            write("Слова  ·  " + name + (key.equals("say_doctor") ? "   «Я врач»" : "   «Я сыщик»"));
            role[seat] = true;
            return true;
        }
        if (!opinion[seat] && (key.equals("doubt") || key.equals("trust"))) {
            draft[seat] = key.equals("doubt") ? Topic.DOUBT : Topic.TRUST;
            return true;
        }
        return false;
    }
}
