package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import com.tacz.guns.api.entity.*;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.*;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.HitboxHelper;

/** Time-series of real TaCZ launches. A fixture resets between samples only.
 * Cadence uses continuous fire requests and manual pump calls against a durable target. */
final class Range implements Trial.Extra {
    record Case(String id,int distance,String mode,int run) {}
    ArrayDeque<Case> todo=new ArrayDeque<>();
    Case c; Trial t; Trial.Guest player,target;
    IGunOperator op;
    ItemStack gun,ammo;
    IGun api;
    int tick,initial,start=-1,release=-1,fire,heads,hit,post,spawns,positive,shot,first,done;
    long realStart,firstNano,lastNano;
    int reload,loaded=-1;
    String result=""; boolean veto;
    final Map<UUID,Integer> bulletID=new HashMap<>();
    final Set<UUID> landed=new HashSet<>(),confirmed=new HashSet<>();
    final List<Integer> timings=new ArrayList<>(), impacts=new ArrayList<>();
    final Set<String> statuses=new LinkedHashSet<>();
    float total;
    int rounds(){return api.getCurrentAmmoCount(gun)+(api.hasBulletInBarrel(gun)?1:0);}
    float pitch(){return (float)Math.toDegrees(Math.atan2(c.mode.equals("head")?.08:.72,c.distance));}
    final boolean motion=name.startsWith("motion-");
    double speed;
    String spread="";
    void plan(){
        var ids=List.of("glock_17","sks_tactical","m870");
        if(motion){
            for(String id:ids)for(int i=1;i<=6;i++)for(int dist:new int[]{3,10,25})
                for(String stance:List.of("body","still","move"))todo.add(new Case(id,dist,stance,i));
            return;
        }
        for(String id:ids){
            for(String m:List.of("body","head","iron","diamond","wall","shield","back","cancel","miss","deny","partial")){
                if(m.equals("body")||m.equals("head")||m.equals("iron")){
                    int n=name.startsWith("long-")?4:1;
                    for(int i=1;i<=n;i++)for(int d:new int[]{3,10,25})todo.add(new Case(id,d,m,i));
                }else todo.add(new Case(id,3,m,1));
            }
            todo.add(new Case(id,3,"pace",1));
            todo.add(new Case(id,3,"reload",1));
        }
    }
    void listen(){
        var bus=NeoForge.EVENT_BUS;
        bus.addListener(this::begin);
        bus.addListener(this::fired);
        bus.addListener(this::spawned);
        bus.addListener(this::pre);
        bus.addListener(this::post);
        bus.addListener(this::hurt);
        bus.addListener(this::deny);
        bus.addListener(this::onReload);
    }
    void begin(GunShootEvent e){if(c!=null&&e.getShooter()==player&&c.mode.equals("cancel")){veto=true;e.setCanceled(true);}}
    void onReload(GunReloadEvent e){if(c!=null&&e.getEntity()==player)reload++;}
    void fired(GunFireEvent e){if(c!=null&&e.getShooter()==player){fire++;timings.add(tick-start);}}
    void spawned(net.neoforged.neoforge.event.entity.EntityJoinLevelEvent e){
        if(c!=null&&e.getEntity() instanceof EntityKineticBullet b&&b.getOwner()==player){
            bulletID.put(b.getUUID(),shot);spawns++;
        }
    }
    void pre(EntityHurtByGunEvent.Pre e){
        if(c!=null&&e.getAttacker()==player&&e.getHurtEntity()==target){
            hit++;if(e.isHeadShot())heads++;
        }
    }
    void post(EntityHurtByGunEvent.Post e){
        if(c!=null&&e.getAttacker()==player&&e.getHurtEntity()==target&&e.getBullet()!=null){
            landed.add(e.getBullet().getUUID());post++;
        }
    }
    void deny(net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e){
        if(c!=null&&e.getEntity()==target&&c.mode.equals("deny")&&e.getSource().getEntity()==player)e.setCanceled(true);
    }
    void hurt(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e){
        if(c==null||e.getEntity()!=target||e.getNewDamage()<=0||e.getSource().getEntity()!=player)return;
        if(e.getSource().getDirectEntity() instanceof EntityKineticBullet b){
            if(!bulletID.containsKey(b.getUUID()))return;
            confirmed.add(b.getUUID());positive++;
            if(total==0){first=tick;firstNano=System.nanoTime();}
            total+=e.getNewDamage(); impacts.add(tick-start);
            if(total>=19.999f&&done<0){done=tick;lastNano=System.nanoTime();}
        }
    }
    void wall(boolean enabled){
        if(!c.mode.equals("wall")&&!c.mode.equals("partial"))return;
        for(int dx=c.mode.equals("partial")?0:-1;dx<=1;dx++)for(int y=0;y<3;y++){
            var p=Trial.SITE.offset(dx,y,2);
            t.w.setBlock(p,(enabled?Blocks.STONE:Blocks.AIR).defaultBlockState(),3);
        }
    }
    void locate(){
        var pos=Trial.SITE.getBottomCenter().add(c.mode.equals("partial")?-.46:0,0,0);
        player.setPos(pos);player.setDeltaMovement(Vec3.ZERO);player.setXRot(pitch());player.setYRot(0);player.setOnGround(true);
        if(motion){
            double v=c.mode.equals("move")?.215*(c.run%2==0?1:-1):0;
            double offset=Math.max(-18,Math.min(5,tick-start-22))*v;
            player.setPos(pos.add(offset,0,0));
            player.setDeltaMovement(v,0,0);
            player.xxa=(float)-Math.signum(v);player.zza=0;
        }
        target.setPos(pos.add(c.mode.equals("miss")?5:0,0,c.distance));target.setDeltaMovement(Vec3.ZERO);
        target.setOnGround(true);target.setYRot(c.mode.equals("back")?0:180);
        HitboxHelper.onPlayerTick(target);
    }
    void equip(){
        c=todo.remove();start=tick;realStart=System.nanoTime();veto=false;
        result="";fire=heads=hit=post=spawns=positive=shot=reload=0;
        loaded=release=first=done=-1;total=0;
        bulletID.clear();landed.clear();confirmed.clear();timings.clear();impacts.clear();statuses.clear();
        var a=player;var b=target;
        a.stopUsingItem();b.stopUsingItem();
        a.getInventory().clearContent();
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(c.mode.equals("pace")?120:20);
        a.ready();b.ready();b.getFoodData().setFoodLevel(13);b.held(Items.AIR);b.armor(c.mode.equals("diamond"));
        if(c.mode.equals("iron")){
            b.wear(EquipmentSlot.HEAD,Items.IRON_HELMET);b.wear(EquipmentSlot.CHEST,Items.IRON_CHESTPLATE);
            b.wear(EquipmentSlot.LEGS,Items.IRON_LEGGINGS);b.wear(EquipmentSlot.FEET,Items.IRON_BOOTS);
        }
        if(c.mode.equals("shield")||c.mode.equals("back"))b.faceShield();
        locate(); wall(true);
        String ammoId=switch(c.id){case "glock_17"->"9mm";case "sks_tactical"->"762x39";default->"12g";};
        int count=switch(c.id){case "glock_17"->17;case "sks_tactical"->10;default->5;};
        boolean load=c.mode.equals("reload");
        gun=GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+c.id)).setAmmoCount(load?0:count-1)
            .setAmmoInBarrel(!load).setFireMode(FireMode.SEMI).build(t.w.registryAccess());
        ammo=AmmoItemBuilder.create().setId(ResourceLocation.parse("tacz:"+ammoId)).setCount(24).build();
        a.setItemInHand(InteractionHand.MAIN_HAND,gun);a.getInventory().setItem(10,ammo);
        api=(IGun)gun.getItem();op=IGunOperator.fromLivingEntity(a);op.initialData();op.draw(a::getMainHandItem);initial=rounds();
    }

    void finish(){
        var both=new HashSet<>(confirmed);both.retainAll(landed);
        long skills=both.stream().map(bulletID::get).filter(Objects::nonNull).distinct().count();
        row("range","gun",c.id,"mode",c.mode,"d",c.distance,"run",c.run,"armor",target.getArmorValue(),
          "spread",spread,"vx",speed,"aim",op.getSynAimingProgress(),"result",result,"statuses",statuses,"shots",timings,"impacts",impacts,
          "initial",initial,"left",rounds(),"reserve",ammo.getCount(),"reload",reload,"loaded",loaded,
          "spawn",spawns,"contact",hit,"head",heads,"reported",post,"positive",positive,
          "creditedBullets",both.size(),"creditedShots",skills,"shield",target.isBlocking(),"cancel",veto,
          "hp",target.getMaxHealth()-target.getHealth(),"sum",total,"lethal",done<0?-1:done-first,
          "ms",done<0?-1:(lastNano-firstNano)/1000000);
        wall(false);
        op.aim(false);op.cancelReload();
        target.stopUsingItem();target.armor(false);
    }
    public boolean run(Trial trial,int tick) throws Exception{
        this.tick=tick;
        if(tick==0){
            t=trial;player=t.a;target=t.c;t.clear(t.a);t.clear(t.c);
            t.clearDeck();t.b.setPos(Trial.SITE.offset(-5,0,0).getBottomCenter());
            for(int z=6;z<33;z++){
                t.w.setBlock(Trial.SITE.offset(0,-1,z),Blocks.SEA_LANTERN.defaultBlockState(),2);
            }
            plan();listen();
        }
        if(tick<56)return false;
        if(c==null) equip();
        locate();player.doTick();target.doTick();locate();
        int elapsed=tick-start;
        if(motion)HitboxHelper.onPlayerTick(player);
        if(elapsed==11)op.aim(!motion||c.mode.equals("body"));
        if(elapsed<22 || (System.nanoTime()-realStart)<950000000L)return false;
        if(release<0)release=tick;
        int now=tick-release;
        if(c.mode.equals("reload")){
            if(now==0)op.reload();
            if(now==148&&!api.hasBulletInBarrel(gun)&&!op.getSynIsBolting())op.bolt();
            if(now==4||now==159)statuses.add(op.shoot(this::pitch,()->0f).name());
            if(now==148)loaded=rounds();
            if(now<167)return false;
        }else if(c.mode.equals("pace")){
            if(done<0&&now<125&&fire<9){
                if(c.id.equals("m870")&&!api.hasBulletInBarrel(gun)&&!op.getSynIsBolting())op.bolt();
                shot=fire+1;var res=op.shoot(this::pitch,()->0f);
                statuses.add(res.name()); result=res.name();
            }
            if(now<132&&(done<0||tick-done<5))return false;
        }else{
            if(now==0){
                if(motion){
                    speed=HitboxHelper.getPlayerVelocity(player).x;
                    spread=com.tacz.guns.resource.pojo.data.gun.InaccuracyType.getInaccuracyType(player).name();
                }
                shot=1;result=op.shoot(this::pitch,()->0f).name();
            }
            if(now<6)return false;
        }
        finish();c=null;
        if(todo.isEmpty()){
            target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(20);
            target.ready();
            return true;
        }
        return false;
    }
}
