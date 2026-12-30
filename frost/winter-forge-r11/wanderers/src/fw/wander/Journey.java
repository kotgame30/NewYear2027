package fw.wander;

import java.util.*;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A shuffled bag of eligible encounters, shared by the overworld. A live lease
 * belongs to a single persistent UUID, not to the chunk or the player. A remote
 * unloaded mob is allowed to return for three minutes. A retired copy cannot
 * return for another kill when the old chunk next loads.
 */
final class Journey extends SavedData {
    static final int FIRST=35*20,TIMEOUT=180*20,REST=360*20;
    // One world director, not one timer per player. Additional players are rivals.
    // They add meeting opportunities, never more HP or damage to an existing encounter.
    static int interval(int explorers,RandomSource random){
        if(explorers<=0)throw new IllegalArgumentException("No eligible explorer");
        if(explorers==1)return 20*(105+random.nextInt(31));
        if(explorers==2)return 20*(75+random.nextInt(31));
        if(explorers<=4)return 20*(56+random.nextInt(21));
        if(explorers<=7)return 20*(42+random.nextInt(17));
        return 20*(32+random.nextInt(13));
    }
    static final Factory<Journey> FACTORY=new Factory<>(Journey::new,Journey::read);
    final UUID[] owner=new UUID[Kind.ALL.length];
    final long[] until=new long[Kind.ALL.length];
    final long[] idle=new long[Kind.ALL.length];
    int drawn;
    long next;
    static Journey get(ServerLevel w){return w.getDataStorage().computeIfAbsent(FACTORY,"frostwanderers_journey");}
    static Journey read(CompoundTag t,HolderLookup.Provider access){
        var m=new Journey();
        m.drawn=t.getInt("Drawn");m.next=t.getLong("Next");
        for(var k:Kind.ALL){
            int i=k.ordinal();var r=t.getCompound(k.key);
            if(r.hasUUID("Owner"))m.owner[i]=r.getUUID("Owner");
            m.until[i]=r.getLong("Until");m.idle[i]=r.getLong("Idle");
        }
        return m;
    }
    @Override public CompoundTag save(CompoundTag t,HolderLookup.Provider access){
        t.putInt("Drawn",drawn);t.putLong("Next",next);
        for(var k:Kind.ALL){
            int i=k.ordinal();var r=new CompoundTag();
            if(owner[i]!=null)r.putUUID("Owner",owner[i]);
            r.putLong("Until",until[i]);r.putLong("Idle",idle[i]);t.put(k.key,r);
        }
        return t;
    }
    boolean owns(Walker m){return m.getUUID().equals(owner[m.kind.ordinal()]);}
    void died(Walker m){
        if(!owns(m))return;
        int i=m.kind.ordinal();owner[i]=null;idle[i]=0;until[i]=m.level().getGameTime()+REST;
        setDirty();
    }
    Kind pick(long t,RandomSource random){
        int available=0;
        for(int i=0;i<owner.length;i++)if(owner[i]==null&&until[i]<=t)available|=1<<i;
        if(available==0)return null;
        int pool=available&~drawn;
        if(pool==0)pool=available;
        int pick=random.nextInt(Integer.bitCount(pool));
        for(int i=0;i<owner.length;i++)if((pool&(1<<i))!=0&&pick--==0)return Kind.ALL[i];
        throw new IllegalStateException("Roster");
    }
    private void lease(Walker m){
        int i=m.kind.ordinal();
        if((drawn&(1<<i))!=0)drawn=0;
        drawn|=1<<i;
        owner[i]=m.getUUID();idle[i]=until[i]=0;setDirty();
    }
    void tick(ServerLevel w){
        if(w.getServer().isPaused()||w.getServer().tickRateManager().isFrozen()||groundwork.Integrated.freezes(w))return;
        long now=w.getGameTime();
        if(w.getDifficulty()==Difficulty.PEACEFUL){
            for(int i=0;i<owner.length;i++)if(owner[i]!=null){
                if(w.getEntity(owner[i]) instanceof Walker m)m.discard();
                owner[i]=null;idle[i]=0;setDirty();
            }
            return;
        }
        var explorers=new ArrayList<ServerPlayer>();
        for(var p:w.players())if(Frontier.player(p))explorers.add(p);
        int living=0;
        for(int i=0;i<owner.length;i++)if(owner[i]!=null){
            var e=w.getEntity(owner[i]);
            if(e instanceof Walker m&&m.isAlive()&&w.isPositionEntityTicking(e.blockPosition())
                &&explorers.stream().anyMatch(p->m.distanceToSqr(p)<128*128)){
                if(idle[i]!=0){idle[i]=0;setDirty();}
                living++;continue;
            }
            if(idle[i]==0){idle[i]=now;setDirty();}
            if(now-idle[i]<TIMEOUT){living++;continue;}
            if(e instanceof Walker m)m.discard();
            owner[i]=null;idle[i]=0;setDirty();
        }
        if(explorers.isEmpty()||!w.getServer().isSpawningMonsters()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)||living>=owner.length)return;
        if(next==0){next=now+FIRST;setDirty();return;}
        if(now<next)return;
        // A failed search is cheap and can be retried after players cross a forest or leave a cave.
        next=now+100;setDirty();
        var k=pick(now,w.random);
        if(k==null)return;
        int total=explorers.size();
        // A second spawn behind a lone player's back can pass the separate
        // 90-block *mob* check. Exclude anyone already close to a real walker.
        explorers.removeIf(Journey::occupied);
        for(int a=0;a<3&&!explorers.isEmpty();a++){
            var p=explorers.remove(w.random.nextInt(explorers.size()));
            if(site(w,p,k)){
                next=now+interval(total,w.random);setDirty();
                return;
            }
        }
    }
    static boolean occupied(ServerPlayer p){
        return !p.serverLevel().getEntitiesOfClass(Walker.class,p.getBoundingBox().inflate(88),
            m->!m.echo&&m.isAlive()&&m.distanceToSqr(p)<=88*88).isEmpty();
    }
    private boolean site(ServerLevel w,ServerPlayer p,Kind k){
        var rng=w.random;
        for(int trial=0;trial<18;trial++){
            double angle=rng.nextDouble()*2*Math.PI;
            // At simulation distance 3 the outer part of the annulus rarely
            // ticks. Bias toward the inner part, keeping a few wide searches.
            int outer=trial<12?64:82;
            double radius=Math.sqrt(40*40+rng.nextDouble()*(outer*outer-40*40));
            int x=(int)Math.floor(p.getX()+Math.cos(angle)*radius);
            int z=(int)Math.floor(p.getZ()+Math.sin(angle)*radius);
            Vec3 v=Frontier.surface(w,k,x,z,true);
            if(v==null||Math.abs(p.getY()-v.y)>23)continue;
            if(w.players().stream().anyMatch(q->!q.isSpectator()&&q.distanceToSqr(v)<36*36))continue;
            if(!w.getEntitiesOfClass(Walker.class,new net.minecraft.world.phys.AABB(v,v).inflate(90),m->!m.echo&&m.isAlive()).isEmpty())continue;
            Walker m=Wanderers.MOBS.get(k).get().create(w);
            if(m==null)continue;
            m.moveTo(v.x,v.y,v.z,rng.nextFloat()*360-180,0);
            m.natural=true;
            EventHooks.finalizeMobSpawn(m,w,w.getCurrentDifficultyAt(m.blockPosition()),MobSpawnType.NATURAL,null);
            if(m.isSpawnCancelled()||!m.checkSpawnObstruction(w))continue;
            if(!w.addFreshEntity(m))continue;
            lease(m);
            for(var nearby:w.players())if(nearby.distanceToSqr(v)<99*99&&Frontier.player(nearby))hint(nearby,m);
            return true;
        }
        return false;
    }
    static void hint(ServerPlayer p,Walker m){
        String[] sides={"к востоку","к юго-востоку","к югу","к юго-западу","к западу","к северо-западу","к северу","к северо-востоку"};
        Vec3 d=m.position().subtract(p.position());
        int index=Math.floorMod((int)Math.round(Math.atan2(d.z,d.x)*4/Math.PI),8);
        Wanderers.notice(p,Component.literal("Свежий след "+sides[index]+"  ·  ").withColor(0xB6CFDC)
                .append(m.getName().copy().withColor(m.kind.color)),true);
    }
    List<Component> report(ServerLevel w){
        long now=w.getGameTime();
        int n=(int)w.players().stream().filter(Frontier::player).count();
        var lines=new ArrayList<Component>();
        lines.add(Component.literal("Странники · путников вне убежищ "+n+" · "+(
            w.getDifficulty()==Difficulty.PEACEFUL||!w.getServer().isSpawningMonsters()||!w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)?
            "появление отключено":"до проверки "+Math.max(0,(next-now+19)/20)+" с")).withColor(0xFFE0A0));
        for(var k:Kind.ALL){
            int i=k.ordinal();Entity e=owner[i]==null?null:w.getEntity(owner[i]);
            String status=e!=null?e.blockPosition().toShortString():owner[i]!=null?"вне видимых участков":until[i]>now?
                    "вернётся не раньше чем через "+((until[i]-now+19)/20)+" с":"в резерве";
            lines.add(Wanderers.MOBS.get(k).get().getDescription().copy().withColor(k.color).append(" · "+status));
        }
        return lines;
    }
}
