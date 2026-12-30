package frostbases;

import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.neoforge.common.NeoForge;
import frostbases.api.ShelterEvents;
import frostbases.api.ShelterEvents.Hazard;
import static frostbases.CombatRay.*;

/** All decisions are about one live server entity. No broad sensor state
 * or read permit is evidence against an individual. Weak keys deliberately
 * expire on a real logout or respawn. No saved target queues. */
final class CombatSafety {
    private CombatSafety(){}
    private record Incident(UUID site,UUID owner,long until){}
    private record Watch(UUID head,long until){}
    private static final WeakHashMap<ServerPlayer,Incident> HOSTILE=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,Watch> TRACKED=new WeakHashMap<>();
    private static final WeakHashMap<LivingEntity,Long> SPENT=new WeakHashMap<>();

    // Forced movement has its own recovery. A snare can hold someone
    // for a pressure wave, but a bank of rams cannot juggle that player.
    private static final WeakHashMap<LivingEntity,Long> DISPLACED=new WeakHashMap<>();
    static boolean settling(Station f,LivingEntity e){
        return DISPLACED.getOrDefault(e,0L)>f.clock();
    }
    static void displaced(Station f,LivingEntity e){
        DISPLACED.put(e,f.service().store.until(f.type==PowerType.SQUALL?Rules.GAP.get():48));
    }
    static void freshRun(ServerPlayer p){
        SPENT.remove(p);TRACKED.remove(p);HOSTILE.remove(p);DISPLACED.remove(p);
        Ambush.freshRun(p);Guard.freshRun(p);DyeTrail.newAttempt(p);
    }
    static void breach(ServerPlayer p,Base home){
        if(p==null || home==null || home.detached() || p.isCreative() || YardPractice.owns(p,home.owner()))return;
        var s=ShelterService.forLevel(p.level());
        if(s==null || !s.player(p) || s.protectedPlayer(p) || !s.online(home) ||
            s.store.at(p.blockPosition())!=home || s.reserved(p.blockPosition()))return;
        HOSTILE.put(p,new Incident(home.id(),home.owner(),s.store.now+180));
    }
    static void tamper(ServerPlayer p,BlockPos pos){
        if(p==null || pos==null || !p.level().hasChunkAt(pos))return;
        var s=ShelterService.forLevel(p.level());
        if(s==null || s.reserved(pos))return;
        Base home=s.store.at(pos);
        if(home==null || !(p.level().getBlockEntity(pos) instanceof PowerNode node) || node.type()==PowerType.DUMMY ||
            !home.owner().equals(node.owner()))return;
        breach(p,home);
    }
    private static boolean current(Station f,Base home,Incident mark){
        return home!=null && mark!=null && home.id().equals(mark.site) && home.owner().equals(mark.owner) && mark.until>f.clock();
    }
    static boolean covered(Station f,LivingEntity e){
        return SPENT.getOrDefault(e,0L)>f.clock();
    }
    static void control(Station f,LivingEntity e){
        int gap=Rules.TURRET_GAP.get();
        if(f.type==PowerType.TORCHJET)gap=Math.max(gap,Rules.JET_RUN.get()+2);
        SPENT.put(e,f.clock()+gap);
        TRACKED.remove(e);
    }
    private static boolean elsewhere(Station f,LivingEntity e){
        var watch=TRACKED.get(e);
        return watch!=null && watch.until>f.clock() && !f.serial.equals(watch.head);
    }
    static void follow(Station f,LivingEntity e){
        TRACKED.put(e,new Watch(f.serial,f.clock()+3));
    }
    static void release(Station f,LivingEntity e){
        var watch=TRACKED.get(e);
        if(watch!=null && f.serial.equals(watch.head))TRACKED.remove(e);
    }

    enum Verdict { DENY, PRACTICE, MONSTER, INTERIOR, BREACH }
    /** The paid pair may keep its own reservation. All the other checks
     * are repeated independently on each pulse, flight tick and impact. */
    static Verdict decide(Combat c,Base home,LivingEntity e,boolean paid,boolean sight){
        return decide(c,home,e,paid,sight,false);
    }
    /** A sidestep or a dropped shutter after the rail clamp closes can
     * waste the shot. Ownership, PvP, location and immunity are never frozen.
     * A real impact still goes through the full visible-sector check. */
    static boolean committed(Combat c,Base home,LivingEntity e){
        return c.f.type==PowerType.RAILGUN && !c.practice() && decide(c,home,e,false,false,true)!=Verdict.DENY;
    }
    private static Verdict decide(Combat c,Base home,LivingEntity e,boolean paid,boolean sight,boolean clamped){
        var f=c.f;
        if(e==null || e.level()!=f.n.getLevel() || !f.enabled || !f.live || f.jam || f.sabotaged() ||
            f.n.grid==null || !f.n.grid.current() || f.group==null || !c.bound(home) ||
            e.isInvisible() || !Guard.boundary(f,home,e,false) || !clamped && !c.inside(e))return Verdict.DENY;
        var desk=f.group.desk(f);
        if(!c.practice() && desk!=null && (!desk.live || desk.jam || desk.mode==3))return Verdict.DENY;
        Verdict result;
        if(c.practice()){
            if(!(e instanceof ArmorStand stand) || stand.isMarker())return Verdict.DENY;
            result=Verdict.PRACTICE;
        }else if(c.monsters()){
            if(!(e instanceof Enemy) || e instanceof ServerPlayer || e.isPassenger())return Verdict.DENY;
            var master=f.level().getServer().getPlayerList().getPlayer(f.n.owner());
            if(master!=null && (master.isAlliedTo(e) || e.isAlliedTo(master)))return Verdict.DENY;
            result=Verdict.MONSTER;
        }else{
            if(!c.humans() || !(e instanceof ServerPlayer p) || home==null || home.detached())return Verdict.DENY;
            boolean incident=current(f,home,HOSTILE.get(p));
            if(!incident && (c.strict() || !interior(home,p)))return Verdict.DENY;
            result=incident?Verdict.BREACH:Verdict.INTERIOR;
        }
        // A slowed raider may be acquired by a gun. The gun still has
        // to aim, give warning and respect the shared salvo interval.
        if(!c.practice() && (!paid && (covered(f,e) || elsewhere(f,e)) ||
            f.type==PowerType.SQUALL && settling(f,e)))return Verdict.DENY;
        if(sight){
            var centre=e.getBoundingBox().getCenter();
            if(f.type==PowerType.TORCHJET && !c.practice()){
                if(e.isInWater() || wet(f,e.blockPosition()) || !spray(f,home,pivot(f),centre,true).sees(e))
                    return Verdict.DENY;
            }else if(!scan(f,home,pivot(f),centre,true,true).sees(e))return Verdict.DENY;
        }
        return result;
    }

    private static boolean interior(Base home,LivingEntity e){
        var pos=e.blockPosition();
        return home!=null && home.contains(pos.offset(-1,-1,-1)) && home.contains(pos.offset(1,1,1));
    }

    /** A mechanical treadle senses weight even through invisibility.
     * A gun still needs a visible target. A signal alone is never a victim. */
    static boolean trap(Station f,Base home,ServerPlayer p){
        if(p==null || !f.enabled || !f.live || f.jam || f.group==null || f.n.grid==null ||
            !f.n.grid.current() || p.isPassenger() || p.isSpectator() ||
            !Guard.boundary(f,home,p,false) || home==null || !interior(home,p) && !current(f,home,HOSTILE.get(p)))
            return false;
        var desk=f.group.desk(f);
        return desk==null || desk.live && !desk.jam && desk.mode!=3;
    }

    /** The veto is issued once, before the debit. Neither a second pellet,
     * a hit particle nor the re-check after a mod callback creates a reward. */
    static final class Operation {
        final UUID id=UUID.randomUUID();
        final UUID owner,base,device,who;
        final Hazard hazard;
        private boolean finished;
        Operation(Station f,Base home,LivingEntity e){
            this(f,home,e,switch(f.type){
                case LANCER->Hazard.LANCER;
                case RATCHET->Hazard.RATCHET;
                case TORCHJET->Hazard.TORCHJET;
                case RAILGUN->Hazard.RAILGUN;
                default->Hazard.GUST;
            });
        }
        Operation(Station f,Base home,LivingEntity e,Hazard cause){
            owner=f.n.owner();base=home==null?null:home.id();device=f.serial;who=e.getUUID();
            hazard=cause;
        }
        boolean start(){
            return !NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(id,owner,base,device,who,hazard,false)).isCanceled();
        }
        void finish(boolean applied){
            if(finished)return;
            finished=true;
            if(applied)NeoForge.EVENT_BUS.post(new ShelterEvents.Defence(id,owner,base,device,who,hazard,true));
            else NeoForge.EVENT_BUS.post(new ShelterEvents.DefenceAborted(id,owner,base,device,who,hazard));
        }
    }
}
