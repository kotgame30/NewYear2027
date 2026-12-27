package frostbases;

import frostbases.PowerFlow.Point;
import java.util.ArrayList;
import java.util.Locale;
import java.util.List;

/** Standalone six-circuit benchmark and topology-rebuild regression.
 * Does not simulate Minecraft ticks, chunk I/O, sensors or rendering. */
public final class PowerLifecycleCheck {
    private static void check(boolean ok,String message){
        if(!ok)throw new AssertionError(message);
    }
    private static void splitAndRejoin(){
        Point bank=new Point(),meter=new Point(),critical=new Point(),lamp=new Point();
        meter.meter();bank.join(meter);meter.join(critical);meter.join(lamp);
        meter.trace(0,bank);meter.trace(1,critical);meter.trace(2,lamp);
        var flow=new PowerFlow(4);flow.begin();
        bank.reset(30,8,true,12);meter.reset(30,0,false);critical.reset(30,0,false);lamp.reset(30,0,false);
        for(var p:List.of(bank,meter,critical,lamp))flow.add(p);
        check(flow.lighting(lamp,8)==8,"initial ordinary discharge");
        check(flow.critical(critical,6)==6 && bank.taken==14,"protected discharge");
        check(meter.reading(0)==-14 && meter.reading(2)==8,"initial currents");
        for(var p:List.of(bank,meter,critical,lamp))p.clear();
        // Inactive/oversize cells won't receive reset() this tick.
        check(meter.through==0 && meter.reading(0)==0 && meter.reading(1)==0 && meter.reading(2)==0,
              "no phantom readings after disconnected/oversize rebuild");
        bank.join(meter);meter.trace(0,bank);
        var isolated=new PowerFlow(2);isolated.begin();
        bank.reset(30,0,true,12);meter.reset(30,0,false);
        isolated.add(bank);isolated.add(meter);
        check(!isolated.supply() && meter.reading(0)==0,"protected portion alone is not public supply");
        critical.join(lamp);
        var remote=new PowerFlow(2);remote.begin();
        critical.reset(30,0,false);lamp.reset(30,0,false);remote.add(critical);remote.add(lamp);
        check(remote.critical(critical,6)==0 && remote.lighting(lamp,1)==0,"no energy across removed cable/chunk");
        for(var p:List.of(bank,meter,critical,lamp))p.clear();
        bank.join(meter);meter.join(critical);meter.join(lamp);
        meter.trace(0,bank);meter.trace(1,critical);meter.trace(2,lamp);
        flow=new PowerFlow(4);flow.begin();
        bank.reset(30,0,true,12);meter.reset(30,0,false);critical.reset(30,0,false);lamp.reset(30,0,false);
        for(var p:List.of(bank,meter,critical,lamp))flow.add(p);
        check(flow.lighting(lamp,1)==0 && flow.critical(critical,6)==6 && bank.taken==6,"reconnect does not release protected reserve");
    }
    private static final class Circuit {
        static final int CABLES=240,LOADS=120;
        final List<Point> nodes=new ArrayList<>();
        final Point generator=new Point(),bank=new Point();
        final List<Point> essential=new ArrayList<>(),ordinary=new ArrayList<>();
        final PowerFlow flow;
        Circuit(){
            nodes.add(generator);nodes.add(bank);
            Point prior=generator;
            for(int i=0;i<CABLES;i++){
                Point wire=new Point();nodes.add(wire);prior.join(wire);prior=wire;
                if(i==32)wire.join(bank);
                if(i%2==0){
                    Point load=new Point();nodes.add(load);wire.join(load);
                    if(i%8==0)essential.add(load);else ordinary.add(load);
                }
            }
            flow=new PowerFlow(nodes.size());
        }
        void tick(){
            flow.begin();
            for(var p:nodes){
                p.reset(p==bank||p==generator?Integer.MAX_VALUE:128,p==generator?64:p==bank?24:0,p==bank,p==bank?24:0);
                flow.add(p);
            }
            int paid=0;
            for(var p:essential)paid+=flow.critical(p,2);
            for(var p:ordinary)paid+=flow.lighting(p,2);
            check(paid==generator.taken+bank.taken && generator.taken<=64 && bank.taken<=48,"six-network transfer ledger");
        }
    }
    public static void main(String[] args){
        splitAndRejoin();
        var worlds=new ArrayList<Circuit>();for(int i=0;i<6;i++)worlds.add(new Circuit());
        for(int tick=0;tick<50;tick++)for(var c:worlds)c.tick();
        long start=System.nanoTime();
        for(int tick=0;tick<250;tick++)for(var c:worlds)c.tick();
        System.out.printf(Locale.ROOT,"PASS: split, stale meters, reserve confinement, reconnect; 6 x %d allocator nodes and %d loads, mean %.3f ms for six worlds per simulated tick%n",
            worlds.getFirst().nodes.size(),Circuit.LOADS,(System.nanoTime()-start)/250_000_000d);
    }
}