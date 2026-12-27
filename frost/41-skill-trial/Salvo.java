package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import static qa.skills.Trial.SITE;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.HitboxHelper;

/** An observer for the server only. Fire creates a fresh sequence. Projectiles bind
 * to it on creation and keep it through impact. Per-target effects require both
 * an observed TaCZ Post and a positive health event from that projectile. */
final class Salvo implements Trial.Extra {
    record Shot(int round,int shooter,int seq){}
    record Hit(UUID bullet,int target){}
    record Mark(Shot source,int receiver){}
    record Pair(String left,String right,String kind){}
    static final String P="glock_17",R="sks_tactical",S="m870";
    static final Pair[] CASES={new Pair(P,P,"one"),new Pair(R,P,"one"),new Pair(S,S,"one"),
        new Pair(S,S,"two"),new Pair(S,P,"two"),new Pair(S,S,"split"),
        new Pair(S,S,"split"),new Pair(S,S,"split"),new Pair(S,S,"split"),
        new Pair(S,S,"veto"),new Pair(S,S,"miss")};
    Trial t;
    Trial.Guest[] units;
    IGunOperator[] ops=new IGunOperator[2];
    Pair c;
    int n,seq,unassigned,started;
    String[] status=new String[2];
    final Map<UUID,Shot> active=new HashMap<>(),spawn=new HashMap<>();
    final Map<Hit,Float> damage=new HashMap<>();
    final Set<Hit> contacts=new HashSet<>();
    final List<Integer> launches=new ArrayList<>();
    void fire(GunFireEvent e){
        if(c==null||e.getShooter()!=units[0]&&e.getShooter()!=units[1])return;
        int shooter=e.getShooter()==units[0]?0:1;
        active.put(e.getShooter().getUUID(),new Shot(n,shooter,++seq));
        launches.add(t.w.getServer().getTickCount());
    }
    void join(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(c==null||!(e.getEntity() instanceof EntityKineticBullet b)||b.getOwner()!=units[0]&&b.getOwner()!=units[1])return;
        Shot group=active.get(b.getOwner().getUUID());
        if(group==null||group.round!=n)unassigned++;else spawn.put(b.getUUID(),group);
    }
    int receiver(Entity e){return e==units[2]?2:e==units[3]?3:-1;}
    void contact(EntityHurtByGunEvent.Post e){
        if(c!=null&&e.getBullet()!=null&&receiver(e.getHurtEntity())>=0)
            contacts.add(new Hit(e.getBullet().getUUID(),receiver(e.getHurtEntity())));
    }
    void deny(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e){
        if(c!=null&&c.kind.equals("veto")&&receiver(e.getEntity())>=0&&e.getSource().getEntity()==units[0])
            e.setCanceled(true);
    }
    void positive(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
        if(c==null||receiver(e.getEntity())<0||e.getNewDamage()<=0)return;
        if(e.getSource().getDirectEntity() instanceof EntityKineticBullet b)
            damage.merge(new Hit(b.getUUID(),receiver(e.getEntity())),e.getNewDamage(),Float::sum);
    }
    double dx(int i){return (i%2==0?-1:1)*.92;}
    double axis(int i){return switch(c.kind){case "split"->i==2?-.302:.302;case "two"->dx(i);default->i==2?0:4;};}
    float yaw(int i){
        double dest=c.kind.equals("two")?dx(i):c.kind.equals("miss")?2.45:0;
        return (float)-Math.toDegrees(Math.atan2(dest-dx(i),4));
    }
    void place(){
        for(int i=0;i<4;i++){
            var p=units[i];
            p.setPos(SITE.getBottomCenter().add(i<2?dx(i):axis(i),0,i<2?0:4));
            p.setYRot(i<2?yaw(i):180);p.setXRot(i<2?9:0);p.setOnGround(true);p.setDeltaMovement(Vec3.ZERO);
            HitboxHelper.onPlayerTick(p);
        }
    }
    void setup()throws Exception{
        c=CASES[n];active.clear();spawn.clear();damage.clear();contacts.clear();launches.clear();unassigned=0;
        t.clearDeck();
        for(int i=0;i<4;i++){
            var p=units[i];t.clear(p);p.stopUsingItem();p.armor(false);p.getInventory().clearContent();
            p.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);p.ready();p.getFoodData().setFoodLevel(13);
            if(i<2){
                String gun=i==0?c.left:c.right;
                var stack=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+gun)).setAmmoCount(2)
                    .setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
                p.setItemInHand(InteractionHand.MAIN_HAND,stack);ops[i]=IGunOperator.fromLivingEntity(p);
                ops[i].initialData();ops[i].draw(p::getMainHandItem);
            }
        }
        place();
    }
    void summarize(){
        var procs=new HashSet<Mark>();int registered=0;
        for(var h:contacts){
            var src=spawn.get(h.bullet);
            if(!damage.containsKey(h)||src==null)continue;
            registered++;
            procs.add(new Mark(src,h.target));
        }
        float total=damage.values().stream().reduce(0f,Float::sum);
        row("salvo","index",n,"guns",List.of(c.left,c.right),"case",c.kind,"result",status,"ticks",launches,
          "projectiles",spawn.size(),"unbound",unassigned,"damageEvents",damage.size(),"reported",contacts.size(),
          "joint",registered,"distinct",procs.size(),"procs",procs.stream().map(m->m.source.shooter+"."+m.source.seq+"->"+m.receiver).sorted().toList(),
          "health",200-units[2].getHealth()-units[3].getHealth(),"actual",total);
        c=null;
    }
    public boolean run(Trial trial,int tick)throws Exception{
        if(tick==0){
            t=trial;units=new Trial.Guest[]{t.a,t.b,t.c,t.new Guest(4)};
            var bus=NeoForge.EVENT_BUS;bus.addListener(this::fire);bus.addListener(this::join);
            bus.addListener(this::contact);bus.addListener(this::deny);bus.addListener(this::positive);
        }
        if(tick<50)return false;
        int q=(tick-50)%40;
        if(q==0)setup();
        place();for(var p:units)p.doTick();place();
        if(q==12)for(var op:ops)op.aim(true);
        if(q==28){
            for(int i=0;i<2;i++){
                final int sender=i;
                status[i]=ops[i].shoot(()->9f,()->yaw(sender)).name();
            }
        }
        if(q==39){
            for(var op:ops)op.aim(false);
            summarize();n++;
        }
        return n==CASES.length;
    }
}
