package frostbases;

import java.util.*;
import static frostbases.PowerNode.Face.DARK;
import static frostbases.PowerNode.Face.LIVE;
import static frostbases.PowerNode.Face.LOW;
import static frostbases.PowerNode.State.*;
import static frostbases.PowerType.*;

/** A connected component. Reused until topology, switch contacts, loaded cells or protection change. */
final class PowerCircuit {
    record Tap(PowerNode node, Node core, int side) {
        boolean underside(){return node.type()==CABLE && side==net.minecraft.core.Direction.UP.ordinal();}
    }
    int standbyDraw,standbyLeft;
    private final List<PowerNode> cells = new ArrayList<>();
    final List<PowerNode> entrances = new ArrayList<>();
    final SignalLine line=new SignalLine();
    private final List<PowerNode> lamps = new ArrayList<>();
    private final List<PowerNode> shop = new ArrayList<>();
    private int[] requests,working;
    private final List<PowerNode> batteries = new ArrayList<>();
    private final List<Tap> controllers = new ArrayList<>();
    private PowerFlow flow;
    private UUID owner;
    private boolean mixed, isolated, hasSource, armed, fuelMissing, generatorReady, energized, draining;
    boolean oversize;
    int produced, consumed, stored, capacity, demand, lit, loads, shortfall, available, balance, generators, reserveCount, discharge;
    private int turn, first;
    private boolean sampled;
    private double trend;
    private int trendCapacity;
    int netTenths, reserved, usable;
    private void updateForecast(){
        trend=sampled && trendCapacity==capacity?trend+(balance-trend)/60d:balance;
        trendCapacity=capacity;
        sampled=true;
        netTenths=(int)Math.round(trend*10);
    }
    // Readings come from the actual allocation, never a second simulation. The
    // last row includes direct FE extraction, controller charging and outlets.
    private final int[] needByLoad=new int[PowerMenu.Load.values().length];
    private final int[] paidByLoad=new int[needByLoad.length];
    int load(PowerMenu.Load load,boolean paid) {
        return (paid?paidByLoad:needByLoad)[load.ordinal()];
    }
    private void count(PowerMenu.Load load,int need,int paid){
        needByLoad[load.ordinal()]+=need;
        paidByLoad[load.ordinal()]+=paid;
    }

    void add(PowerNode n) {
        cells.add(n);
        if(n.station!=null) line.add(n.station);
        if (n.type() == LAMP) lamps.add(n);
        if (n.access != null) entrances.add(n);
        if (n.type().storage()) batteries.add(n);
        if (n.plant!=null || n.exporting()) shop.add(n);
        else if (n.type().source()) generators++;
        if (n.type() != CABLE) see(n.owner());
        isolated |= n.isolated();
    }
    void tap(Tap tap) {
        controllers.add(tap);
        see(tap.core().installer());
    }
    private void see(UUID who) {
        if (who == null || owner != null && !owner.equals(who)) mixed = true;
        else owner = who;
    }
    boolean readable(PowerNode n) { return !mixed && !oversize && owner != null && owner.equals(n.owner()); }

    /** The portable line tester must not expose readings from foreign cables,
     * even if all actual consumers belong to the tester owner. */
    boolean privateReading(PowerNode n){
        return readable(n) && cells.stream().allMatch(cell -> n.owner().equals(cell.owner()));
    }

    void finish(int max) {
        oversize = cells.size() > max;
        if (oversize) return;
        flow = new PowerFlow(cells.size());
        requests = new int[shop.size()];
        working = new int[shop.size()];
        // Stable load order under a brownout. No flashing between competing lamps every game tick.
        entrances.sort(Comparator.comparing((PowerNode n)->n.type()==REMOTE).thenComparing(PowerNode::getBlockPos));
        line.connect();
        lamps.sort(Comparator.comparing(PowerNode::getBlockPos));
    }

    private void prepare(long now) {
        // Use the physical battery inventory at the start of this tick.
        // On split/disconnect a freshly rebuilt component starts the engine rather than
        // applying an old component's charge to a new branch.
        int initialStored=0,initialCapacity=0,initialRate=0;
        for(var battery:batteries)if(battery.enabled()){
            initialStored+=battery.bank.stored();initialCapacity+=battery.type().volume();
            initialRate+=Math.min(battery.type().output(),battery.bank.usable());
        }
        boolean forceRun=!sampled || shortfall>0 || demand>initialRate;
        for(var n:cells)if(n.type().engine())
            n.bank.economy(!mixed && owner!=null,initialStored,initialCapacity,forceRun,now);
        produced = consumed = stored = capacity = demand = lit = loads = shortfall = available = balance = reserveCount = discharge = reserved = usable = 0;
        hasSource = armed = fuelMissing = generatorReady = energized = draining = false;
        flow.begin();
        int cap = Rules.LINE.get();
        for (int i = 0; i < cells.size(); i++) {
            PowerNode n = cells.get(i);
            n.allocated = 0;
            PowerBank bank = n.bank;
            int give = 0;
            if (bank != null) {
                bank.begin(now);
                give = bank.offer();
                if (n.type().source() && !n.exporting()) {
                    hasSource = true;
                    armed |= n.enabled();
                    fuelMissing |= n.type().engine() && n.enabled() && !bank.hasFuel();
                    generatorReady |= n.enabled() && (give > 0 || bank.output() > 0);
                    // Extraction already completed by an external device on a physical socket.
                    produced += bank.output();
                    consumed += bank.output();
                } else if (n.type().storage()) {
                    hasSource = true;
                    armed |= n.enabled();
                    produced += bank.input();
                    consumed += bank.output();
                    balance += bank.input() - bank.output();
                    draining |= bank.output() > 0;
                } else if (give > 0) {
                    hasSource = armed = generatorReady = true;
                }
            }
            int ordinary=n.type().storage()?n.bank.ordinaryOffer():give;
            n.point.reset(n.type() == CABLE || n.type() == DISTRIBUTOR ? cap : Integer.MAX_VALUE,
                ordinary, n.type().storage(),!mixed && owner!=null?give-ordinary:0);
            flow.add(n.point);
        }
        standbyDraw=standbyLeft=0;
        for(var tap:controllers)if(tap.underside()){
            int reserve=tap.core().offer(tap.node(),now,readable(tap.node()));
            flow.offerCore(tap.node().point,reserve);
        }
        Arrays.fill(needByLoad,0);
        Arrays.fill(paidByLoad,0);
        count(PowerMenu.Load.WORKSHOP,consumed,consumed);
        energized = flow.supply() || produced > 0 || consumed > 0;
    }

    void step(long now) {
        if (oversize) {
            for (var n : entrances) n.access.power(false, true);
            for (var n : cells) if (n.panel != null) n.panel.sleep();
            line.stop();
            for (int i = 0; i < cells.size(); i++) cells.get(i).show(OVERSIZE, LOW, 0, false, 0, now);
            return;
        }
        prepare(now);
        // Keep the passage controller alive before spending energy on lighting or reserve.
        for (int i=0; i<entrances.size(); i++) {
            var n=entrances.get(i);
            int need=n.type().upkeep();
            if (need == 0) continue;
            n.allocated=flow.critical(n.point,need);
            demand+=need;
            consumed+=n.allocated;
            shortfall+=need-n.allocated;
            count(PowerMenu.Load.DOORS,need,n.allocated);
        }
        // Deterministic service classes. The same allocation and debit path as the locks.
        for (int i=0;i<line.posts.size();i++) {
            var field=line.posts.get(i);
            PowerNode n=field.n;
            int need=field.cost();
            boolean selfPowered=n.type().portable() && n.fittings.stored()>=need;
            n.allocated=need==0?0:!selfPowered && n.type().lifeSupport()?
                flow.critical(n.point,need):flow.deliver(n.point,need,true,true);
            demand+=need;
            consumed+=n.allocated;
            if(!n.type().portable() || n.fittings.stored()<need)shortfall+=need-n.allocated;
            count(switch(n.type()) {
                case VIEWER,LENS,PERISCOPE->PowerMenu.Load.CAMERAS;
                case SENTRY,DIFFUSER,BLOWER,LANCER,RATCHET,SQUALL,DUMMY,TORCHJET,RAILGUN,DROP_FLOOR,SHOVE,CUT_GATE,PAINT_JET,TINES,SLUICE,BOOSTER,LAST_SEAL->PowerMenu.Load.DEFENCE;
                default->PowerMenu.Load.ALARM;
            },need,n.allocated);
            boolean powered=n.allocated==need;
            if(n.fittings!=null){
                n.fittings.backup=false;
                if(!powered && n.allocated==0 && n.fittings.supply(need))powered=true;
            }
            field.power(powered);
        }
        int cost = Rules.LIGHT.get();
        for (int i = 0; i < lamps.size(); i++) {
            var n = lamps.get(i);
            if (!n.enabled()) continue;
            loads++;
            demand += cost;
            n.allocated = flow.lighting(n.point,cost);
            count(PowerMenu.Load.LIGHTS,cost,n.allocated);
            if (n.allocated > 0) lit++;
            else shortfall += cost;
            consumed += n.allocated;
        }
        // Settle only committed safety loads. No processing, defence
        // actuators, banks or external FE exports may tap this reserve.
        for(var tap:controllers)if(tap.underside() && tap.node().point.fromCore>0){
            int used=tap.node().point.fromCore;
            tap.core().discharge(used,now);
            standbyDraw+=used;standbyLeft+=tap.core().charge();
            produced+=used;
            energized=armed=hasSource=draining=true;
        }
        // Only a trusted, receive-only FrostBases core participates in this two-phase internal
        // transfer. Arbitrary external capabilities never execute inside the allocation pass.
        for (int i = 0; i < controllers.size() && flow.supply(); i++) {
            var tap = controllers.get(i);
            var port = tap.core().input();
            int request = port.receiveEnergy(Rules.RATE.get(), true);
            int sent = flow.deliver(tap.node().point, request, true, false);
            if (sent != 0) {
                if (port.receiveEnergy(sent, false) != sent) throw new IllegalStateException("Controller credit changed within a tick");
                tap.node().point.tap(tap.side(), sent);
                count(PowerMenu.Load.WORKSHOP,sent,sent);
                consumed += sent;
            }
        }
        runShop(now);
        int count = batteries.size();
        if (count != 0) turn = (turn + 1) % count;
        for (int i = 0; i < count && flow.primary() > 0; i++) {
            var n = batteries.get((turn+i) % count);
            if (n.point.taken == 0) n.allocated = flow.deliver(n.point, n.bank.room(), false, false);
        }
        for (int i = 0; i < cells.size(); i++) {
            PowerNode n = cells.get(i);
            if (n.bank == null) continue;
            int sent = n.point.taken;
            n.bank.debit(sent);
            if (n.exporting()) n.bank.credit(n.allocated);
            else if (n.type().storage()) {
                n.bank.credit(n.allocated);
                balance += n.allocated - sent;
                draining |= n.bank.output() > n.bank.input();
                if (n.enabled()) {
                    stored += n.bank.stored();
                    capacity += n.type().volume();
                    reserved+=n.bank.reserveFloor();
                    usable+=n.bank.usable();
                    discharge += n.type().output();
                    reserveCount++;
                }
            } else produced += sent;
        }
        available = flow.primary();
        energized|=consumed>0 || produced>0;
        updateForecast();
    }
    // Flexible loads run after entrances, instruments and lighting. The first
    // pass gives each active consumer a share of the remaining power. Try a
    // second pass for small jobs, blocked routes and uneven demand. Rotation
    // prevents permanent starvation even below one FE per active customer.
    private void runShop(long now){
        int total=shop.size();
        if(total==0)return;
        int active=0;
        for(int i=0;i<total;i++){
            PowerNode n=shop.get(i);
            int req=n.plant==null?n.panel.request:n.plant.demand();
            requests[i]=req;
            if(req>0)working[active++]=i;
        }
        if(active!=0){
            int pending=active;
            first=(first+1)%pending;
            for(int pass=0;pass<2 && flow.supply();pass++){
                for(int j=0;j<pending && flow.supply();j++){
                    int i=working[(first+j)%pending];
                    PowerNode n=shop.get(i);
                    int need=requests[i]-n.allocated;
                    boolean battery=n.plant==null || !n.plant.protectReserve;
                    if(pass==0){
                        int shared=flow.unused(battery);
                        need=Math.min(need,(shared+active-1)/active);
                        active--;
                    }
                    if(need>0)n.allocated+=flow.deliver(n.point,need,battery,false);
                }
            }
        }
        for(int i=0;i<total;i++){
            PowerNode n=shop.get(i);
            demand+=requests[i];consumed+=n.allocated;
            count(PowerMenu.Load.WORKSHOP,requests[i],n.allocated);
            if(n.plant!=null)n.plant.step(now);
        }
    }
    void display(long now){
        line.tick(now);
        for (int i = 0; i < cells.size(); i++) indicate(cells.get(i), now);
    }

    static int scale(int value, int max) {
        if (max < 1 || value < 1) return 0;
        return (int)Math.min(10, Math.ceil(value * 10d / max));
    }

    // The tenth physical detent is also the completion event. Do not
    // announce a full pack (or celebrate it) with one tenth still missing.
    static int fillScale(int value,int capacity) {
        return value>=capacity && capacity>0 ? 10 : Math.min(9,scale(value,capacity));
    }

    private PowerNode.State noPower(PowerNode n) {
        if (n.physical() == 0) return UNPLUGGED;
        if (!hasSource) return isolated ? ISOLATED : NO_SOURCE;
        if (!armed) return SOURCE_OFF;
        if (fuelMissing && !energized) return NO_FUEL;
        if (!energized && !batteries.isEmpty() && stored == 0) return EMPTY;
        return INSUFFICIENT;
    }
    private void indicate(PowerNode n, long now) {
        boolean run = false;
        boolean scarce = standbyDraw>0 || shortfall > 0 || !generatorReady && draining && capacity > 0 && stored * 10L <= capacity;
        PowerNode.Face face = !energized ? DARK : scarce ? LOW : LIVE;
        PowerNode.State state = energized ? scarce ? PowerNode.State.LOW : draining ? BACKUP : READY : noPower(n);
        int steps = scale(stored, capacity);
        int local = n.point.through;
        switch (n.type()) {
            case GENERATOR, TURBO -> {
                local = n.bank.output();
                run = local > 0;
                steps = scale(local, n.type().output());
                if (!n.enabled()) { state = OFF; face = DARK; }
                else if (run) { state = RUNNING; face = LIVE; }
                else if (!n.bank.hasFuel()) { state = NO_FUEL; face = LOW; }
                else if (n.physical() == 0) { state = UNPLUGGED; face = DARK; }
                else { state = IDLE; face = LIVE; }
            }
            case SOLAR, WIND, CRANK -> {
                local = n.bank.output();
                boolean hand = n.type() == CRANK;
                int left = hand ? n.bank.stored() : n.bank.potential();
                steps = scale(left, hand ? n.type().volume() : n.type().output());
                run = n.enabled() && (hand ? n.bank.turning(now) : local > 0 || left > 0);
                if (!n.enabled()) { state = OFF; face = DARK; }
                else if (left == 0 && local == 0) {
                    state = hand ? TURN_HANDLE : n.bank.obstruction();
                    face = state == NIGHT ? DARK : LOW;
                } else if (n.physical() == 0 && local == 0) { state = UNPLUGGED; face = DARK; }
                else if (!hand && n.bank.obstruction() == SHELTERED) { state = SHELTERED; face = LOW; }
                else { state = local > 0 ? RUNNING : IDLE; face = LIVE; }
            }
            case INLET -> {
                local = n.bank.output();
                run = local > 0;
                steps = n.panel.indicate(local, now);
                if (!n.enabled()) { state = OFF; face = DARK; }
                else if (run) { state = n.exporting() ? RUNNING : RECEIVING; face = LIVE; }
                else if (n.exporting() && n.panel.request>0 && n.allocated==0) { state=noPower(n); face=LOW; }
                else if (n.bank.stored() > 0) { state = NO_LOAD; face = LIVE; }
                else if (!n.panel.plugged()) { state = UNPLUGGED; face = DARK; }
                else { state = IDLE; face = DARK; }
            }
            case CALL -> {
                steps = n.panel.countdown(now);
                run = steps > 0;
                face = steps == 1 ? LIVE : run ? LOW : DARK;
                state = run ? RUNNING : READY;
            }
            case CELL, BATTERY, BANK -> {
                local = n.bank.input() - n.bank.output();
                run = local != 0;
                int left = n.bank.stored();
                steps = fillScale(left, n.type().volume());
                if (!n.enabled()) { state = OFF; face = DARK; }
                else if (local > 0) { state = CHARGING; face = LIVE; }
                else if (local < 0) { state = left * 10L <= n.type().volume() ? PowerNode.State.LOW : BACKUP; }
                else if (n.physical() == 0) { state = UNPLUGGED; face = DARK; }
                else if (left == 0) { state = EMPTY; face = LOW; }
                else state = left == n.type().volume() ? FULL : READY;
            }
            case LOCK, HATCH, SECRET, SHUTTER, REMOTE -> {
                boolean mechanical=n.type().upkeep()==0;
                run=mechanical || n.allocated>0;
                n.access.power(run,false);
                local=n.allocated;
                state=run ? READY : noPower(n);
                steps=0;
                face=run ? LIVE : DARK;
            }
            case LAMP -> {
                run = n.allocated > 0;
                local = n.allocated;
                if (!n.enabled()) { state = OFF; face = DARK; }
                else if (run) { state = RUNNING; face = LIVE; }
                else {
                    state = noPower(n);
                    face = state == INSUFFICIENT || state == EMPTY || state == NO_FUEL ? LOW : DARK;
                }
                steps = run ? 10 : 0;
            }
            case DISTRIBUTOR -> {
                if (n.switches() == 0) { state = CLOSED; face = DARK; }
                else if (energized && local > 0 && !scarce) state = RUNNING;
                steps = scale(local, Rules.LINE.get());
                run = local > 0;
            }
            case METER -> {
                if (energized && !scarce && !draining) state = consumed + balance == 0 ? NO_LOAD : RUNNING;
                run = energized;
                local = readable(n) ? consumed : 0;
                if (!readable(n)) steps = 0;
                n.panel.regulate(readable(n) ? stored : 0, readable(n) ? capacity : 0);
            }
            case CABLE -> {
                if (energized && !scarce) state = READY;
                if (!energized && (state == NO_FUEL || state == SOURCE_OFF || state == EMPTY)) state = NO_SOURCE;
                steps = 0;
            }
        }
        if (n.station!=null) {
            Station f=n.station;
            run=f.live && f.busy();
            face=f.fault()?LOW:f.live?LIVE:DARK;
            state=!f.enabled || f.sabotaged()?OFF:!f.live?noPower(n):f.fault()?JAMMED:run?RUNNING:READY;
            steps=f.gauge();
            local=n.allocated;
        }
        if(n.plant!=null){
            local=n.plant.used;
            steps=n.plant.gauge();
            run=n.plant.moving(now);
            boolean stalled=n.plant.want>0 && local==0;
            state=stalled?noPower(n):run?RUNNING:steps==10?FULL:IDLE;
            face=stalled?LOW:run || steps>0?LIVE:DARK;
        }
        if(n.type()==LAMP){
            n.warning=run?LastSeal.lamp(n,line.alarm(n)):0;
            if(run && n.warning==0 && line.warningLight(n))n.warning=1<<9;
        }
        n.show(state, face, steps, run, local, now);
    }
}
