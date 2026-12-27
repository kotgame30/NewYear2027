package d03;

import java.util.Map;
import fw.trials.Dungeon;
import fw.trials.Returns;
import net.minecraft.server.level.ServerPlayer;
import static d03.GlassQA.*;

/**
 * Test-only. A copy of the just-finished Survival run. Stage outside the stairs,
 * wait for a real return or advance only the test clock and let W11 restore everything.
 * No table, block, item, health, progress key or puzzle writes from this fixture.
 */
final class Second {
    volatile boolean advanced;
    volatile String failure;
    int at;
    long entered=Long.MIN_VALUE;
    static Object field(Object o,String k)throws Exception{
        var f=(o instanceof Class<?> c?c:o.getClass()).getDeclaredField(k);f.setAccessible(true);
        return f.get(o);
    }
    void start(ServerPlayer p){
        try{
            if(mode.startsWith("secondclock")){
                int n=Returns.round(p.serverLevel(),Dungeon.GLASS);
                if(!p.gameMode.getGameModeForPlayer().isSurvival()||n<1||n>2||!p.isAlive())
                    throw new AssertionError("Invalid clock staging");
                System.out.println("D03 ELAPSED loaded="+n+" now="+System.currentTimeMillis()+" at="+p.position());
                // The client may have been offline while the W11 deadline passed.
                // Never set the deadline here. Leave the dungeon to allow the normal reset.
                p.teleportTo(p.serverLevel(),2172.5,69,-2675.5,180,0);
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                advanced=true;
                return;
            }
            if(!p.gameMode.getGameModeForPlayer().isSurvival()||Returns.round(p.serverLevel(),Dungeon.GLASS)!=1||
                value(p,"llposts","cleared")!=1||val(p,"gateTravel")!=36||val(p,"drain")!=1||
                p.distanceToSqr(2168.5,141,-2782.5)>16)throw new AssertionError("Expected complete W11 round 1 and steam");
            var entries=(Map<?,?>)field(field(field(Returns.class,"live"),"data"),"entries");
            var state=field(entries.get(Dungeon.GLASS),"round");
            var f=state.getClass().getDeclaredField("readyAt");f.setAccessible(true);
            long remaining=f.getLong(state)-System.currentTimeMillis();
            if(remaining<=0||remaining>5400000)throw new AssertionError("Unexpected return clock "+remaining);
            p.teleportTo(p.serverLevel(),2172.5,69,-2675.5,180,0);
            p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            System.out.println("D03 CLOSED round=1 outside="+p.position()+" clockMs="+remaining+" health="+p.getHealth()+" armor="+p.getArmorValue());
            f.setLong(state,1L);
            advanced=true;
        }catch(Throwable e){e.printStackTrace();failure=e.toString();}
    }
    void ready(Walk w,ServerPlayer p){
        try{
            if(w.ready||Returns.round(p.serverLevel(),Dungeon.GLASS)!=2)return;
            w.read(p);
            if(w.kills!=0||w.m1!=1||w.m2!=2||w.vent!=0||w.heat!=0||w.travel!=0||w.solved!=0||
               w.drain!=0||w.cleared!=0||!p.isAlive())throw new AssertionError("Invalid restored state "+w.state());
            // W11 restores the map while empty. Conservatory resets the optional
            // plates on the first *occupied* tick of the newly restored visit.
            if(entered==Long.MIN_VALUE){
                System.out.println("D03 RESTORED OUTSIDE "+w.state()+" at="+p.position());
                p.teleportTo(p.serverLevel(),2168.5,69,-2675.5,180,0);
                p.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
                entered=p.serverLevel().getGameTime();
                return;
            }
            if(p.serverLevel().getGameTime()<=entered+2)return;
            if(w.petals!=0||p.distanceToSqr(2168.5,69,-2675.5)>4||
               !p.gameMode.getGameModeForPlayer().isSurvival())
                throw new AssertionError("Invalid status at first re-entry "+w.state());
            System.out.println("D03 ROUND2 "+w.state()+" game="+p.gameMode.getGameModeForPlayer()+" armor="+p.getArmorValue());
            w.ready=true;
        }catch(Throwable e){e.printStackTrace();failure=e.toString();}
    }
    boolean stage(Walk w){
        if(failure!=null){w.fail("second round "+failure);return true;}
        if(w.ready){if(at==0)at=w.age;return w.age-at<34;}
        if(w.age>1600){w.fail("second round timeout");return true;}
        if(w.age==42)w.q.server(this::start);
        if(advanced&&w.age%8==0)w.q.server(p->ready(w,p));
        return true;
    }
}
