package frostbases;

import java.util.Random;
import frostbases.PowerFlow.Point;

/** Standalone check, run against production PowerFlow.java on JDK 21. No Minecraft libraries. */
public final class PowerFlowCheck {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("FE routing invariant failed");
    }

    private static void ring() {
        Point a = new Point(), b = new Point(), c = new Point(), d = new Point(), backup = new Point();
        a.join(b); b.join(c); c.join(d); d.join(a); backup.join(d);
        b.meter(); b.trace(1,a); b.trace(3,c);
        PowerFlow flow = new PowerFlow(5);
        a.reset(30, 20, false);
        b.reset(4, 0, false);
        c.reset(30, 0, false);
        d.reset(7, 0, false);
        backup.reset(9, 9, true);
        flow.begin();
        flow.add(a); flow.add(backup);
        check(flow.deliver(c, 12, true, true) == 0);
        check(a.taken == 0 && b.through == 0 && d.through == 0 && c.through == 0);
        check(b.reading(1)==0 && b.reading(3)==0);
        check(flow.deliver(c, 11, true, true) == 11);
        check(b.reading(1)==-4 && b.reading(3)==4);
        check(b.through == 4 && d.through == 7 && c.through == 11 && a.taken == 11 && backup.taken == 0);
        check(flow.deliver(c, 1, true, false) == 0);
        check(flow.deliver(backup, 8, false, false) == 0 && backup.taken == 0);
    }

    private static void reserve() {
        Point s = new Point(), t = new Point(), b = new Point(), b2 = new Point();
        s.join(t); t.join(b); t.join(b2);
        PowerFlow f = new PowerFlow(4);
        f.begin();
        s.reset(11, 3, false); t.reset(32, 0, false); b.reset(20, 6, true); b2.reset(20, 11, true);
        f.add(s); f.add(b); f.add(b2);
        check(f.deliver(t, 12, true, true) == 12);
        check(s.taken == 3 && b.taken == 6 && b2.taken == 3);
        check(f.deliver(b, 5, false, false) == 0);
        check(f.deliver(t, 9, true, true) == 0);
        check(f.deliver(t, 9, true, false) == 8);
        check(!f.supply());
    }

    private static void priority() {
        Point light = new Point(), engine = new Point(), link = new Point(), wind = new Point(), cell = new Point();
        engine.join(light); light.join(link); link.join(wind); light.join(cell);
        PowerFlow f = new PowerFlow(5);
        wind.renewable = true;
        f.begin();
        engine.reset(12, 12, false); light.reset(32, 0, false); link.reset(4, 0, false);
        wind.reset(12, 12, false); cell.reset(12, 9, true);
        f.add(engine); f.add(wind); f.add(cell);
        // A partly blocked "free" path does not starve the nearer engine or an exact load.
        check(f.deliver(light, 26, true, true) == 0);
        check(engine.taken == 0 && wind.taken == 0 && cell.taken == 0 && link.through == 0);
        check(f.deliver(light, 3, true, true) == 3 && engine.taken == 0 && wind.taken == 3);
        check(f.deliver(light, 14, true, true) == 14);
        check(wind.taken == 4 && engine.taken == 12 && cell.taken == 1);
    }

    private static void fuzz() {
        Random random = new Random(20771231L);
        for (int k = 0; k < 5000; k++) {
            int n = 2 + random.nextInt(50);
            Point[] cells = new Point[n];
            int[] capacity = new int[n], supply = new int[n];
            boolean[] reserve = new boolean[n];
            PowerFlow f = new PowerFlow(n);
            for (int i = 0; i < n; i++) {
                cells[i] = new Point();
                if (i > 0 && random.nextInt(8) != 0) cells[i].join(cells[random.nextInt(i)]);
                if (i > 2 && random.nextBoolean()) cells[i].join(cells[random.nextInt(i)]);
            }
            int[] old = new int[n];
            for (int tick = 0; tick < 3; tick++) {
                f.begin();
                int actual = 0;
                for (int i = 0; i < n; i++) {
                    capacity[i] = 1 + random.nextInt(60);
                    supply[i] = random.nextInt(4) == 0 ? random.nextInt(45) : 0;
                    reserve[i] = random.nextBoolean();
                    cells[i].reset(capacity[i], supply[i], reserve[i]);
                    cells[i].renewable = !reserve[i] && (i % 3 == 0);
                    f.add(cells[i]);
                }
                for (int j = 0; j < n; j++) {
                    int wanted = 1 + random.nextInt(32);
                    boolean drain = random.nextBoolean(), exact = random.nextBoolean();
                    for (int i = 0; i < n; i++) old[i] = cells[i].taken;
                    int got = f.deliver(cells[random.nextInt(n)], wanted, drain, exact);
                    check(got >= 0 && got <= wanted && (!exact || got == 0 || got == wanted));
                    actual += got;
                    int sum = 0;
                    for (int i = 0; i < n; i++) {
                        Point p = cells[i];
                        check(p.taken >= old[i] && p.taken <= supply[i] && p.taken + p.available == supply[i]);
                        check(p.through <= capacity[i] && p.through >= p.taken);
                        if (!drain && reserve[i]) check(p.taken == old[i]);
                        sum += p.taken;
                    }
                    check(sum == actual);
                }
            }
        }
    }

    private static void safety(){
        Point wire=new Point(), panel=new Point(), motor=new Point(), battery=new Point(), feed=new Point();
        feed.join(wire);battery.join(wire);wire.join(panel);wire.join(motor);
        var flow=new PowerFlow(5);
        for(int pass=0;pass<2;pass++){
            feed.reset(30,2,false);wire.reset(9,0,false);battery.reset(5,3,true);panel.reset(20,0,false);motor.reset(20,0,false);
            flow.begin();
            for(var p:new Point[]{wire,panel,motor,battery,feed})flow.add(p);
            flow.offerCore(wire,8);
            check(flow.unused(true)==5);
            check(flow.critical(panel,10)==0 && wire.through==0 && feed.taken==0 && battery.taken==0 && wire.fromCore==0);
            check(flow.deliver(motor,6,true,true)==0 && wire.fromCore==0);
            check(flow.critical(panel,4)==4 && feed.taken==2 && battery.taken==2 && wire.fromCore==0);
            check(flow.critical(panel,5)==5 && battery.taken==3 && wire.fromCore==4 && wire.through==9);
            check(flow.critical(panel,1)==0 && !flow.supply());
            check(flow.deliver(motor,2,true,false)==0);
        }
    }

    private static void protectedBattery(){
        // Real path, protected split, rollback, and a branch that has only reserved charge.
        Point bank=new Point(),wire=new Point(),lock=new Point(),shop=new Point(),light=new Point(),gen=new Point();
        bank.join(wire);wire.join(lock);wire.join(shop);wire.join(light);wire.join(gen);
        PowerFlow flow=new PowerFlow(6);
        for(int pass=0;pass<2;pass++){
            bank.reset(32,3,true,7);wire.reset(15,0,false);lock.reset(20,0,false);shop.reset(20,0,false);
            light.reset(20,0,false);gen.reset(20,2,false);
            flow.begin();
            for(var p:new Point[]{bank,wire,lock,shop,light,gen})flow.add(p);
            check(flow.unused(true)==5);
            check(flow.deliver(shop,6,true,true)==0 && wire.through==0 && bank.taken==0);
            check(flow.deliver(shop,5,true,true)==5 && bank.taken==3 && gen.taken==2);
            check(flow.lighting(light,1)==0 && bank.taken==3);
            // Insufficient exact critical request rolls back protected draw too.
            check(flow.critical(lock,8)==0 && bank.taken==3 && wire.through==5);
            check(flow.critical(lock,7)==7 && bank.taken==10 && wire.through==12);
            check(flow.critical(lock,1)==0 && flow.deliver(shop,1,true,false)==0);
        }
        // Charging another battery cannot siphon either kind of storage.
        Point a=new Point(), b=new Point();
        a.join(b);a.reset(20,5,true,5);b.reset(20,0,true,0);
        PowerFlow pair=new PowerFlow(2);pair.begin();pair.add(a);pair.add(b);
        check(pair.deliver(b,10,false,false)==0 && a.taken==0);
    }
    public static void main(String[] args) {
        protectedBattery();
        safety();
        ring();
        reserve();
        priority();
        fuzz();
        System.out.println("PASS: protected battery split, restricted emergency reserve, renewable priority, ring, split source, signed contacts, atomic rollback, reserve isolation, 5000 seeded networks x 3 ticks");
    }
}
