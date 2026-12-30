package frostwar.table;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.StringJoiner;

/** Последняя вахта. The host calls advance() at the public deadline only. */
public final class Shelter implements Round {
    private enum Phase {
        INTRO(120), TEST(105), POLL(110), STORM(110), RETEST(100),
        AUDIT(85), VOTE(105), RUNOFF(65), END(0);
        final int seconds;
        Phase(int seconds) { this.seconds = seconds; }
    }

    private static final String[] KEYS = {"generator", "filter", "radio"};
    private static final String[] POSTS = {"генератор", "фильтр", "радио"};
    private static final String[] EVENTS = {
        "Бак пробит. Один качает топливо, второй держит обороты.",
        "Забило оба воздуховода. На каждый нужен свой дежурный.",
        "Конвой разделился. Нужна связь сразу на двух частотах."
    };
    private static final String[] CLOSED = {
        "Ток даёт ветропарк.", "Включилась запасная вытяжка.", "Кабель до базы цел."
    };
    private static final String[] KIT = {"маска", "куртка", "сапоги"};
    private static final String[][] LOSS = {
        {"В маске живёт хомяк. Выселить не удалось.", "Стекло маски треснуло на морозе."},
        {"Куртка сгорела у печки. Суп уцелел.", "Куртку отдали замёрзшему пилоту."},
        {"Сапоги ушли под лёд вместе с санями.", "В сапогах спасли уху. Рыбой пахнет до сих пор."}
    };
    private record Worker(String job, int main, int backup, String story) {}
    private static final Worker[] JOBS = {
        new Worker("механик", 0, 1, "Чистили вентиляцию шахты, пока бастовал канареечный цех."),
        new Worker("электрик", 0, 2, "Собрали передатчик из утюга. До сих пор ловит хоккей."),
        new Worker("вентиляционщик", 1, 0, "Завели дизель в минус сорок с третьей колыбельной."),
        new Worker("химик", 1, 2, "Месяц вели ночной эфир для двух полярников и моржа."),
        new Worker("радист", 2, 0, "Чинили мотор ледокола, пока капитан читал инструкцию."),
        new Worker("диспетчер", 2, 1, "Спасли фильтры базы от нашествия тополиного пуха.")
    };
    // Two people need each spare. Every layout leaves four viable original
    // trios and six emergency trios, for each of the six possible disruptions.
    private static final int[][] PAIRS = {
        {0, 1, 2, 5, 3, 4}, {0, 3, 1, 2, 4, 5}, {0, 4, 1, 5, 2, 3}
    };
    private static final int ALL = 63;
    private final List<String> names;
    private final Worker[] workers = new Worker[6];
    private final int[] need = new int[6], variant = new int[6];
    private final int[] choices = new int[6], poll = new int[6], votes = new int[6];
    private final int doubled, single, closed;
    private final String[] tests = new String[6];
    private final boolean[] identified = new boolean[6];
    private Phase phase = Phase.INTRO;
    private int locked, tied, audited = -1;
    private String ending;

    public Shelter(List<String> names, long seed) {
        this.names = List.copyOf(names);
        if (names.size() != 6 || names.stream().distinct().count() != 6)
            throw new IllegalArgumentException("Для вахты нужны шесть разных имён");
        Random rng = new Random(seed);
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(order, rng);
        int[] layout = PAIRS[rng.nextInt(PAIRS.length)];
        List<Integer> gear = new ArrayList<>(List.of(0, 1, 2));
        Collections.shuffle(gear, rng);
        for (int i = 0; i < 6; i++) {
            int seat = order.get(i);
            workers[seat] = JOBS[layout[i]];
            need[seat] = gear.get(i / 2);
            variant[seat] = i % 2;
        }
        doubled = rng.nextInt(3);
        single = (doubled + 1 + rng.nextInt(2)) % 3;
        closed = 3 - doubled - single;
        Arrays.fill(tests, "");
    }

    @Override public int seconds() { return phase.seconds; }
    @Override public boolean finished() { return phase == Phase.END; }
    private static int bit(int seat) { return 1 << seat; }
    private static boolean has(int mask, int seat) { return (mask & bit(seat)) != 0; }
    private boolean storm() { return phase.ordinal() >= Phase.STORM.ordinal(); }
    private boolean testing() { return phase == Phase.TEST || phase == Phase.RETEST; }
    private int required() {
        return switch (phase) {
            case POLL, VOTE -> 3;
            case RUNOFF -> 3 - Integer.bitCount(locked);
            case AUDIT, TEST, RETEST -> 1;
            default -> 0;
        };
    }

    private String list(int mask) {
        StringJoiner j = new StringJoiner(", ");
        for (int i = 0; i < 6; i++) if (has(mask, i)) j.add(names.get(i));
        return j.length() == 0 ? "—" : j.toString();
    }

    private String plan() {
        return (storm() ? "Двое — " + POSTS[doubled] + ", один — " + POSTS[single] + "."
                        : "По одному на генератор, фильтр и радио.")
            + " На складе одна маска, одна куртка и одни сапоги. Вещи делить нельзя.";
    }

    private String roster() {
        StringJoiner rows = new StringJoiner("\n");
        for (int i = 0; i < 6; i++) {
            String row = names.get(i);
            if (storm()) row += " (" + poll[i] + ") · " + POSTS[workers[i].main];
            if (i == audited) row += " + " + POSTS[workers[i].backup];
            else if (!tests[i].isEmpty()) row += " · " + tests[i];
            if (identified[i]) row += " · нужна вещь — " + KIT[need[i]];
            if (phase == Phase.RUNOFF) row += " · голоса " + votes[i];
            rows.add(row);
        }
        return rows.toString();
    }

    private String instructions() {
        return switch (phase) {
            case INTRO -> "До весны в убежище три места. Побеждают трое избранных, если справятся с вахтой. "
                + "Представьтесь по голосовой связи. Что утаить — решать вам.";
            case TEST, RETEST -> "Выберите себе один тест или пропустите. В конце все увидят результат и нужную вам вещь. "
                + (storm() ? "Теперь работает и запасной навык." : "Пока действует только профессия.");
            case POLL -> "Пробное голосование. Отметьте троих, можно себя. При повторной ничьей этот опрос решает исход.";
            case STORM -> EVENTS[doubled] + " " + CLOSED[closed]
                + " Открыты основные посты. Разрешены запасные навыки. В скобках — пробные голоса.";
            case AUDIT -> "Чьё досье вскрыть? У лидера покажем оба навыка и вещь. При равенстве — первый по списку.";
            case VOTE -> "Выберите троих, можно себя. Каждый займёт один пост. Засчитывается только полная тройка. "
                + "В скобках — пробные голоса.";
            case RUNOFF -> "Уже прошли " + list(locked) + ". Из спорных выберите ещё " + required()
                + ". При равенстве решат пробные голоса в скобках, затем порядок списка.";
            default -> "";
        };
    }

    @Override public View view(int seat) {
        if (seat < 0 || seat >= 6) throw new IllegalArgumentException("seat");
        if (finished()) return new View("Последняя вахта · Итог", ending, "", List.of());
        String title = switch (phase) {
            case INTRO -> "У дверей убежища";
            case TEST -> "Проверка допуска";
            case POLL -> "Пробный состав";
            case STORM -> "Авария";
            case RETEST -> "Полевой экзамен";
            case AUDIT -> "Архив базы";
            case VOTE -> "Выбор вахты";
            case RUNOFF -> "Переголосование";
            default -> throw new IllegalStateException();
        };
        String shared = instructions() + "\n" + plan();
        if (phase.ordinal() >= Phase.POLL.ordinal()) shared += "\n" + roster();
        Worker w = workers[seat];
        String mine = "Вы — " + w.job + ". Пост — " + POSTS[w.main] + ". "
            + (storm() ? "Запасной — " + POSTS[w.backup] + ". " : "") + w.story
            + "\n" + LOSS[need[seat]][variant[seat]] + " Нужна вещь со склада — " + KIT[need[seat]] + ".";
        List<Option> options = new ArrayList<>();
        if (required() > 0) {
            int selected = choices[seat];
            int allowed = phase == Phase.RUNOFF ? tied : testing() ? 7 : ALL;
            for (int i = 0; i < 6; i++) if (has(allowed, i)) {
                boolean marked = has(selected, i);
                String label = (marked ? "✓ " : "") + (testing() ? POSTS[i] : names.get(i));
                options.add(new Option(testing() ? KEYS[i] : "vote_" + i, label));
            }
            if (testing()) mine += "\nТест — " + (selected == 0 ? "пропуск" : POSTS[Integer.numberOfTrailingZeros(selected)]);
            else mine += "\nВыбор " + Integer.bitCount(selected) + "/" + required() + " — " + list(selected)
                + ". Повтор снимает отметку.";
        }
        return new View("Последняя вахта · " + title, shared, mine, options);
    }

    @Override public boolean choose(int seat, String key) {
        if (seat < 0 || seat >= 6 || key == null || required() == 0) return false;
        int allowed = phase == Phase.RUNOFF ? tied : testing() ? 7 : ALL;
        for (int i = 0; i < 6; i++) if (has(allowed, i) && key.equals(testing() ? KEYS[i] : "vote_" + i)) {
            int next = choices[seat] ^ bit(i);
            if (Integer.bitCount(next) > required()) {
                if (required() != 1) return false;
                next = bit(i);
            }
            choices[seat] = next;
            return true;
        }
        return false;
    }

    private boolean can(int seat, int post) {
        return workers[seat].main == post || (storm() && workers[seat].backup == post);
    }

    private void publishTests() {
        for (int i = 0; i < 6; i++) if (choices[i] != 0) {
            int post = Integer.numberOfTrailingZeros(choices[i]);
            identified[i] = true;
            tests[i] = (can(i, post) ? "сдано" : "провал") + " (" + POSTS[post] + ")";
        }
    }

    private void tally(int[] counts) {
        for (int ballot : choices) if (Integer.bitCount(ballot) == required())
            for (int i = 0; i < 6; i++) if (has(ballot, i)) counts[i]++;
    }

    private void elect() {
        tally(votes);
        if (Arrays.stream(votes).sum() == 0) {
            ending = "Ни одной полной тройки. Вахта не избрана. Убежище осталось закрытым.";
            phase = Phase.END;
            return;
        }
        for (int count = 6; count >= 0; count--) {
            int equal = 0;
            for (int i = 0; i < 6; i++) if (votes[i] == count) equal |= bit(i);
            int size = Integer.bitCount(locked | equal);
            if (size > 3) {
                tied = equal;
                phase = Phase.RUNOFF;
                return;
            }
            locked |= equal;
            if (size == 3) { resolve(locked); return; }
        }
    }

    private void runoff() {
        int[] repeat = new int[6];
        tally(repeat);
        while (Integer.bitCount(locked) < 3) {
            int best = -1;
            for (int i = 0; i < 6; i++) if (has(tied, i) && !has(locked, i)) {
                if (best < 0 || repeat[i] > repeat[best] || (repeat[i] == repeat[best] && poll[i] > poll[best]))
                    best = i;
            }
            locked |= bit(best);
        }
        resolve(locked);
    }

    private void resolve(int team) {
        int equipment = 0, specialist = -1;
        for (int i = 0; i < 6; i++) if (has(team, i)) {
            equipment |= bit(need[i]);
            if (can(i, single)) {
                boolean both = true;
                for (int j = 0; j < 6; j++) if (j != i && has(team, j) && !can(j, doubled)) both = false;
                if (both) specialist = i;
            }
        }
        String result;
        if (equipment != 7) {
            int duplicate = 0;
            for (int i = 0; i < 6; i++) for (int j = 0; j < i; j++)
                if (has(team, i) && has(team, j) && need[i] == need[j]) duplicate = need[i];
            result = "Вахта сорвана. Двоим нужна одна вещь — " + KIT[duplicate] + ".";
        } else if (specialist < 0) {
            result = "Вахта сорвана. Некому закрыть все посты одновременно.";
        } else {
            result = "Вахта выстояла! Победители\n" + POSTS[doubled] + " — " + list(team ^ bit(specialist))
                + "\n" + POSTS[single] + " — " + names.get(specialist);
        }
        ending = "Избраны " + list(team) + ".\n" + result + "\n" + plan();
        for (int i = 0; i < 6; i++) ending += "\n" + names.get(i) + " (" + votes[i] + ") · "
            + POSTS[workers[i].main] + " / " + POSTS[workers[i].backup] + " · " + KIT[need[i]];
        phase = Phase.END;
    }

    @Override public void advance() {
        switch (phase) {
            case INTRO -> phase = Phase.TEST;
            case TEST -> { publishTests(); phase = Phase.POLL; }
            case POLL -> { tally(poll); Arrays.fill(tests, ""); phase = Phase.STORM; }
            case STORM -> phase = Phase.RETEST;
            case RETEST -> { publishTests(); phase = Phase.AUDIT; }
            case AUDIT -> {
                int[] counts = new int[6];
                tally(counts);
                for (int i = 0; i < 6; i++) if (counts[i] > 0 && (audited < 0 || counts[i] > counts[audited]))
                    audited = i;
                if (audited >= 0) identified[audited] = true;
                phase = Phase.VOTE;
            }
            case VOTE -> elect();
            case RUNOFF -> runoff();
            case END -> { return; }
        }
        Arrays.fill(choices, 0);
    }
}
