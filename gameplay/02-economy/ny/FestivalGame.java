package ny;

import java.util.*;
import java.util.function.BooleanSupplier;

final class FestivalGame {
    static final int SHOP_PRICE = 3;
    static final int BASE_COINS = 2;
    static final int HINT_PRICE = 2;
    static final int SHIELD_PRICE = 2;
    enum Supply {
        PIE(2), SNOWBALLS(2), TEA(1);
        final int price;
        Supply(int price) { this.price = price; }
    }
    enum Opening { CLOSED, OPENED, BLOCKED, GRANTED }
    enum Tactic { CLOSED, UNAVAILABLE, OWNED, FUNDS, READY, BOUGHT }
    enum RaidHit { CLOSED, USED, PROTECTED, NO_COINS, STOLEN }
    enum Shield { AVAILABLE, ARMED, SPENT }
    enum Purchase { CLOSED, OWNED, FUNDS, SPACE, BOUGHT }
    record Score(UUID id, String name, int coins, int points, int caches, int defenses) {}

    private static final class Guest {
        String name;
        int coins;
        int points;
        int caches;
        int defenses;
        boolean usedBase;
        boolean contractDone;
        boolean compass;
        Shield shield = Shield.AVAILABLE;
        UUID hintRound;
        int hintVouchers;
        final EnumSet<Supply> purchased = EnumSet.noneOf(Supply.class);
        final Set<String> opened = new HashSet<>();

        Guest(String name) { this.name = name; }
    }

    private final Map<UUID, Guest> guests = new HashMap<>();
    private final Set<UUID> raiders = new HashSet<>();
    private final Set<UUID> raided = new HashSet<>();
    private boolean running;
    private boolean enrollment;
    private int remaining;
    private int raidRemaining;
    private int raidWarning;
    private int raidDuration;

    boolean running() { return running; }
    int remaining() { return remaining; }
    int raidRemaining() { return raidRemaining; }
    int raidWarning() { return raidWarning; }

    void start(int seconds) {
        running = true;
        enrollment = true;
        remaining = seconds;
    }

    void openLobby() { enrollment = true; }

    boolean tick() {
        if (!running) return false;
        if (raidRemaining > 0) raidRemaining--;
        if (--remaining > 0) {
            if (raidWarning > 0 && --raidWarning == 0) {
                raiders.clear();
                raidRemaining = Math.min(raidDuration, remaining);
            }
            return false;
        }
        finish();
        return true;
    }

    void finish() {
        running = false;
        enrollment = false;
        remaining = 0;
        closeRaid();
    }

    void reset() {
        finish();
        guests.clear();
        raiders.clear();
        raided.clear();
    }

    void join(UUID id, String name) {
        if (enrollment) guests.computeIfAbsent(id, ignored -> new Guest(name)).name = name;
    }

    boolean joined(UUID id) { return guests.containsKey(id); }

    Opening claimLucky(UUID id, String point, int coins, BooleanSupplier deliver) {
        Guest guest = guests.get(id);
        if (!running || guest == null) return Opening.CLOSED;
        if (guest.opened.contains(point)) return Opening.OPENED;
        if (!deliver.getAsBoolean()) return Opening.BLOCKED;
        guest.opened.add(point);
        guest.coins += coins;
        return Opening.GRANTED;
    }

    boolean useBase(UUID id) {
        Guest guest = guests.get(id);
        if (!running || guest == null || guest.usedBase) return false;
        guest.usedBase = true;
        guest.coins += BASE_COINS;
        return true;
    }

    boolean buy(UUID id) {
        Guest guest = guests.get(id);
        if (!canPay(guest,SHOP_PRICE)) return false;
        guest.coins -= SHOP_PRICE;
        guest.points++;
        return true;
    }

    Purchase buySupply(UUID id, Supply supply, BooleanSupplier deliver) {
        Guest guest = guests.get(id);
        if (!running || guest == null) return Purchase.CLOSED;
        if (guest.purchased.contains(supply)) return Purchase.OWNED;
        if (!canPay(guest,supply.price)) return Purchase.FUNDS;
        if (!deliver.getAsBoolean()) return Purchase.SPACE;
        guest.coins -= supply.price;
        guest.purchased.add(supply);
        return Purchase.BOUGHT;
    }

    Opening claimHintVoucher(UUID id,String point) {
        return claimLucky(id,point,0,() -> {
            guests.get(id).hintVouchers++;
            return true;
        });
    }

    int hintVouchers(UUID id) {
        Guest guest = guests.get(id);
        return guest == null ? 0 : guest.hintVouchers;
    }

    Tactic hintOffer(UUID id, UUID round) {
        Guest guest = guests.get(id);
        if (!running || guest == null) return Tactic.CLOSED;
        if (round == null) return Tactic.UNAVAILABLE;
        if (round.equals(guest.hintRound)) return Tactic.OWNED;
        return guest.hintVouchers == 0 && guest.coins < HINT_PRICE ? Tactic.FUNDS : Tactic.READY;
    }

    Tactic buyHint(UUID id, UUID round) {
        Tactic offer = hintOffer(id, round);
        if (offer != Tactic.READY) return offer;
        Guest guest = guests.get(id);
        if (guest.hintVouchers > 0) guest.hintVouchers--;
        else guest.coins -= HINT_PRICE;
        guest.hintRound = round;
        return Tactic.BOUGHT;
    }

    boolean compass(UUID id) {
        Guest guest=guests.get(id);
        return running && guest!=null && guest.compass && !guest.contractDone;
    }

    Tactic compassOffer(UUID id,boolean target) {
        Guest guest=guests.get(id);
        if (!running || guest==null) return Tactic.CLOSED;
        if (!target || guest.contractDone) return Tactic.UNAVAILABLE;
        if (guest.compass) return Tactic.OWNED;
        return guest.hintVouchers>0 || guest.coins>=HINT_PRICE ? Tactic.READY : Tactic.FUNDS;
    }

    Tactic buyCompass(UUID id,boolean target) {
        Tactic offer=compassOffer(id,target);
        if(offer!=Tactic.READY)return offer;
        Guest guest=guests.get(id);
        if(guest.hintVouchers>0)guest.hintVouchers--;
        else guest.coins-=HINT_PRICE;
        guest.compass=true;
        return Tactic.BOUGHT;
    }

    Tactic shieldOffer(UUID id, boolean raidBase) {
        Guest guest = guests.get(id);
        if (!running || guest == null) return Tactic.CLOSED;
        if (!raidBase) return Tactic.UNAVAILABLE;
        if (guest.shield != Shield.AVAILABLE || raided.contains(id)) return Tactic.OWNED;
        return guest.coins < SHIELD_PRICE ? Tactic.FUNDS : Tactic.READY;
    }

    Tactic buyShield(UUID id, boolean raidBase) {
        Tactic offer = shieldOffer(id, raidBase);
        if (offer != Tactic.READY) return offer;
        Guest guest = guests.get(id);
        guest.coins -= SHIELD_PRICE;
        guest.shield = Shield.ARMED;
        return Tactic.BOUGHT;
    }

    boolean boughtSupply(UUID id, Supply supply) {
        Guest guest = guests.get(id);
        return guest != null && guest.purchased.contains(supply);
    }

    private boolean canPay(Guest guest, int price) {
        return running && guest != null && guest.coins >= price;
    }

    boolean planRaid(int warning, int seconds) {
        if (!running || raidWarning > 0 || raidRemaining > 0 || warning < 1 || seconds < 1
            || remaining <= warning) return false;
        raidWarning = warning;
        raidDuration = seconds;
        return true;
    }

    void closeRaid() {
        raidWarning = 0;
        raidRemaining = 0;
    }

    Shield armShield(UUID id) {
        Guest guest = guests.get(id);
        if (!running || guest == null || raided.contains(id)) return Shield.SPENT;
        if (guest.shield == Shield.AVAILABLE) guest.shield = Shield.ARMED;
        return guest.shield;
    }

    boolean canFight(UUID attacker, UUID target, boolean attackerInZone, boolean targetInZone) {
        return running && raidRemaining > 0 && attackerInZone && targetInZone
            && !attacker.equals(target) && joined(attacker) && joined(target);
    }

    RaidHit raid(UUID attacker, UUID target, boolean attackerInZone, boolean baseInZone) {
        if (!canFight(attacker, target, attackerInZone, baseInZone)) return RaidHit.CLOSED;
        if (raiders.contains(attacker) || raided.contains(target)) return RaidHit.USED;
        Guest defender = guests.get(target);
        if (defender.coins == 0) return RaidHit.NO_COINS;
        if (defender.shield == Shield.ARMED) {
            defender.shield = Shield.SPENT;
            defender.defenses++;
            raiders.add(attacker);
            return RaidHit.PROTECTED;
        }
        defender.coins--;
        guests.get(attacker).coins++;
        raiders.add(attacker);
        raided.add(target);
        return RaidHit.STOLEN;
    }

    boolean contractDone(UUID id) {
        Guest guest=guests.get(id);
        return guest!=null && guest.contractDone;
    }

    boolean completeContract(UUID id) {
        Guest guest=guests.get(id);
        if(!running || guest==null || guest.contractDone) return false;
        guest.contractDone=true;
        guest.points++;
        return true;
    }

    boolean grantEventCoins(UUID id,int coins) {
        Guest guest = guests.get(id);
        if (!running || guest==null) return false;
        guest.coins += coins;
        return true;
    }

    boolean grantEventVoucher(UUID id) {
        Guest guest = guests.get(id);
        if (!running || guest==null) return false;
        guest.hintVouchers++;
        return true;
    }

    Purchase buyCaravan(UUID id,BooleanSupplier deliver) {
        Guest guest = guests.get(id);
        if (!running || guest==null) return Purchase.CLOSED;
        if (!canPay(guest,1)) return Purchase.FUNDS;
        if (!deliver.getAsBoolean()) return Purchase.SPACE;
        guest.coins--;
        return Purchase.BOUGHT;
    }

    void bonusCoins() {
        if (running) guests.values().forEach(guest -> guest.coins++);
    }

    void recordCache(UUID id) {
        Guest guest = guests.get(id);
        if (running && guest != null) guest.caches++;
    }

    Score score(UUID id) {
        Guest guest = guests.get(id);
        return guest == null ? null : new Score(id, guest.name, guest.coins, guest.points, guest.caches, guest.defenses);
    }

    List<Score> ranking() {
        return guests.keySet().stream().map(this::score)
            .sorted(Comparator.comparingInt(Score::points).reversed().thenComparing(Score::name))
            .toList();
    }
}


