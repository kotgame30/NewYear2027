package frostwar.table;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.StringJoiner;

/** One server-owned table. A ballot is public only once its deadline has passed. */
public final class Mafia implements Round {
    private enum Phase {
        SUSPICION("Подозрения", 70), DEBATE("Обсуждение", 85),
        VOTE("Суд", 30), RUNOFF("Второй тур", 40), NIGHT("Ночь", 35),
        END("Итоги", 0);

        final String title;
        final int seconds;
        Phase(String title, int seconds) { this.title = title; this.seconds = seconds; }
    }

    private static final int NONE = -1, PASS = -2, LAST_DAY = 5;
    private static final String RULES =
        "Изгоните мафию. Она победит при двух живых или после пятого суда.";
    private final List<String> names;
    private final Random random;
    private final Minutes minutes;
    private final int killer, doctor, detective;
    private final boolean[] dead = new boolean[6];
    private final boolean[] finalists = new boolean[6];
    private final int[] pending = new int[6], predictions = new int[6];
    private int day = 1, alive = 6, kits = 2;
    private Phase phase = Phase.SUSPICION;
    private String morning = "", ballots = "", verdict = "", report = "", outcome = "";

    public Mafia(List<String> names, long seed) {
        this.names = List.copyOf(names);
        if (this.names.size() != 6 || this.names.stream().distinct().count() != 6)
            throw new IllegalArgumentException("Для мафии нужны шесть разных имён");
        minutes = new Minutes(this.names);
        minutes.begin(day);
        random = new Random(seed);
        var seats = new ArrayList<>(List.of(0, 1, 2, 3, 4, 5));
        Collections.shuffle(seats, random);
        killer = seats.get(0);
        doctor = seats.get(1);
        detective = seats.get(2);
        Arrays.fill(pending, NONE);
        Arrays.fill(predictions, NONE);
    }

    @Override public int seconds() { return phase.seconds; }
    @Override public boolean finished() { return phase == Phase.END; }

    private String role(int s) {
        if (s == killer) return "мафия";
        if (s == doctor) return "врач";
        if (s == detective) return "сыщик";
        return "мирный житель";
    }

    private String roster(boolean runoff) {
        var list = new StringJoiner(", ");
        for (int i = 0; i < 6; i++)
            if (!dead[i] && (!runoff || finalists[i])) list.add(names.get(i));
        return list.toString();
    }

    private String publicText() {
        String threshold = "Порог изгнания — " + (alive / 2 + 1) + ".";
        return switch (phase) {
            case SUSPICION -> morning + "В игре — " + roster(false) +
                ".\nОбсудите алиби и отметьте подозреваемого. Итоги откроем вместе.\n" + RULES;
            case DEBATE -> "Подозрения — " + ballots +
                ".\nКто готов подтвердить чужое алиби? Сверьте протокол. Заявления — со слов игроков. Роли не проверяются.\n" + threshold;
            case VOTE -> "Кого изгнать? " + threshold +
                "\nПри спорном итоге лидеры выйдут во второй тур.\n" + RULES;
            case RUNOFF -> "Голоса — " + ballots + ".\nКандидаты — " + roster(true) +
                ".\n" + threshold + " Иначе никто не выйдет из игры.";
            case NIGHT -> verdict + "\nГолоса — " + ballots +
                ".\nТишина в Discord до рассвета. Действия ночи тайные.";
            case END -> outcome + "\n" + verdict +
                "\nМафия — " + names.get(killer) + ". Врач — " + names.get(doctor) +
                ". Сыщик — " + names.get(detective) + ".";
        };
    }

    private String personal(int s) {
        String intro = "Вы — " + role(s) + ". ";
        int prediction = predictions[s];
        if (finished()) {
            if (prediction < 0) return intro.trim();
            return "Ваш прогноз — " + names.get(prediction) +
                (prediction == killer ? ". Верно!" : ". Мимо!");
        }
        if (dead[s]) return "Вы выбыли. Храните молчание. " +
            (prediction >= 0 ? "Ваш прогноз — " + names.get(prediction) + "."
                : "Угадайте мафию. Прогноз личный, фиксируется в конце фазы.");
        if (s == killer) return intro + (phase == Phase.NIGHT ?
            "Выберите жертву." : "Ночью выбирайте жертву. Днём выдавайте себя за мирного.");
        if (s == doctor) return intro + "Аптечек осталось — " + kits + ". " +
            (kits > 0 ? "Ночью можно защитить одного, даже себя. Каждая защита стоит аптечку."
                : "Ваши действия ночью закончились.");
        if (s == detective) return intro +
            "Ночью выберите цель. К ней добавится случайный игрок. Узнаете, есть ли мафия в этой паре." +
            (report.isEmpty() ? "" : "\n" + report);
        return intro + (phase == Phase.NIGHT ? "Дождитесь рассвета." :
            "Сверяйте показания и голоса. Ложное алиби может выдать мафию.");
    }

    private boolean eligible(int seat, int target) {
        if (finished() || dead[target]) return false;
        if (dead[seat]) return predictions[seat] == NONE;
        return switch (phase) {
            case DEBATE, END -> false;
            case SUSPICION, VOTE -> seat != target;
            case RUNOFF -> seat != target && finalists[target];
            case NIGHT -> (seat == doctor && kits > 0) ||
                ((seat == killer || seat == detective) && seat != target);
        };
    }

    private String passLabel(int s) {
        if (dead[s]) return "Без прогноза";
        return switch (phase) {
            case VOTE, RUNOFF -> "Никого не изгонять";
            case SUSPICION -> "Пока без подозрений";
            default -> s == doctor ? "Сберечь аптечку" : "Пропустить";
        };
    }

    @Override public View view(int seat) {
        if (seat < 0 || seat >= 6) throw new IllegalArgumentException("seat");
        var options = new ArrayList<Option>();
        for (int i = 0; i < 6; i++)
            if (eligible(seat, i)) options.add(new Option("p" + i, names.get(i)));
        if (!options.isEmpty()) options.add(new Option("pass", passLabel(seat)));
        String privateText = personal(seat);
        if (phase == Phase.DEBATE && !dead[seat]) {
            minutes.buttons(seat, dead, options);
            privateText += "\n" + minutes.hint(seat);
        }
        if (!finished() && pending[seat] != NONE)
            privateText += "\nВыбор — " + (pending[seat] == PASS ? passLabel(seat) : names.get(pending[seat]));
        String title = finished() ? "Мафия · Итоги" : "День " + day + "/" + LAST_DAY + " · " + phase.title;
        return new View(title, publicText(), privateText, options, minutes.text());
    }

    @Override public boolean choose(int seat, String key) {
        if (seat < 0 || seat >= 6 || key == null) return false;
        if (phase == Phase.DEBATE && !dead[seat]) return minutes.speak(seat, dead, key);
        boolean any = false;
        for (int i = 0; i < 6; i++) {
            if (!eligible(seat, i)) continue;
            any = true;
            if (key.equals("p" + i)) {
                pending[seat] = i;
                return true;
            }
        }
        if (!any || !key.equals("pass")) return false;
        pending[seat] = PASS;
        return true;
    }

    @Override public void advance() {
        if (finished()) return;
        for (int i = 0; i < 6; i++)
            if (dead[i] && pending[i] >= 0) predictions[i] = pending[i];
        switch (phase) {
            case SUSPICION -> {
                ballots = ballotList();
                minutes.count("Подозрения до суда", ballots);
                phase = Phase.DEBATE;
            }
            case DEBATE -> phase = Phase.VOTE;
            case VOTE, RUNOFF -> holdCourt();
            case NIGHT -> resolveNight();
            case END -> {}
        }
        Arrays.fill(pending, NONE);
    }

    private String ballotList() {
        var list = new StringJoiner(", ");
        for (int i = 0; i < 6; i++)
            if (!dead[i] && pending[i] >= 0)
                list.add(names.get(i) + " → " + names.get(pending[i]));
        return list.length() == 0 ? "нет" : list.toString();
    }

    private void holdCourt() {
        ballots = ballotList();
        var summary = new StringJoiner(", ");
        for (int i = 0; i < 6; i++) {
            if (dead[i]) continue;
            String vote = pending[i] >= 0 ? names.get(pending[i]) :
                pending[i] == PASS ? "никого" : "нет голоса";
            summary.add(names.get(i) + " → " + vote);
        }
        minutes.count(phase == Phase.RUNOFF ? "Второй тур" : "Суд", summary.toString());
        int[] counts = new int[6];
        int best = 0, leader = NONE, pass = 0;
        for (int i = 0; i < 6; i++) {
            if (dead[i]) continue;
            int candidate = pending[i];
            if (candidate == PASS) pass++;
            if (candidate >= 0 && ++counts[candidate] > best) {
                best = counts[candidate];
                leader = candidate;
            }
        }
        if (best > alive / 2) {
            eliminate(leader);
            verdict = "Суд изгнал " + names.get(leader) + ".";
        } else if (phase == Phase.VOTE && best > 0 && pass <= alive / 2) {
            for (int i = 0; i < 6; i++) finalists[i] = counts[i] == best;
            phase = Phase.RUNOFF;
            return;
        } else verdict = "Никого не изгнали.";
        if (!endIfNeeded(day == LAST_DAY)) phase = Phase.NIGHT;
    }

    private void resolveNight() {
        int victim = pending[killer];
        int guard = dead[doctor] ? NONE : pending[doctor];
        if (guard >= 0) kits--;
        if (victim >= 0 && victim != guard) {
            eliminate(victim);
            morning = "Ночью погиб " + names.get(victim) + ".";
        } else morning = "Ночь прошла без жертв.";
        morning = verdict + " " + morning;
        if (alive <= 2) verdict = morning;
        if (endIfNeeded(false)) return;

        int suspect = pending[detective];
        if (!dead[detective] && suspect >= 0) {
            String prefix = "Ночь " + day + " — ";
            if (dead[suspect]) report = prefix + "цель погибла до проверки.";
            else {
                var partners = new ArrayList<Integer>();
                for (int i = 0; i < 6; i++)
                    if (!dead[i] && i != detective && i != suspect) partners.add(i);
                int other = partners.get(random.nextInt(partners.size()));
                report = prefix + names.get(suspect) + " и " + names.get(other) +
                    (other == killer || suspect == killer ? ". Среди них мафия." : ". Оба невиновны.");
            }
        }
        day++;
        minutes.begin(day);
        morning += "\n";
        phase = Phase.SUSPICION;
    }

    private void eliminate(int s) { dead[s] = true; alive--; }

    private boolean endIfNeeded(boolean deadline) {
        if (dead[killer]) outcome = "Город победил! Мафия изгнана.";
        else if (alive <= 2) outcome = "Мафия победила! В живых осталось двое.";
        else if (deadline) outcome = "Мафия победила! Пять судов позади.";
        else return false;
        phase = Phase.END;
        return true;
    }
}
