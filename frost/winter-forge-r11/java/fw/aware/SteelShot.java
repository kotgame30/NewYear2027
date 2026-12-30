package fw.aware;

import static fw.aware.NorthArms.*;
import static fw.aware.Chapters.*;
import static fw.aware.Signatures.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.world.entity.projectile.*;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid="frosteye")
public final class SteelShot {
    static final class AimState{
        LivingEntity quarry,locked,glass;
        Vec3 foot,taken;
        int heat,still,trail;
        long cool,hot,tracked,shard,recoil;
        UUID bolt;
        ArrowRain.Volley echo;
        long echoAt;
    }
    static void clear(ServerPlayer p,AimState x){
        if(x.echo!=null)x.echo.drops.clear();
    }
    static int mode(ItemStack s){return Math.clamp(info(s).getInt("setting"),1,3);}
    static float reload(ItemStack h){return id(h)==2&&mode(h)==2?.78f:1;}
    static boolean change(Signatures.State s,boolean crouch){
        var p=s.p;
        if(!crouch)return reject(p,"Присядь у верстака с запчастью в инвентаре");
        if(!(p.pick(5,1,false) instanceof BlockHitResult bh)||bh.getType()!=HitResult.Type.BLOCK||!Workshop.nearby(p,bh.getBlockPos()))
            return reject(p,"Наведи прицел на верстак");
        var b=p.level().getBlockState(bh.getBlockPos()).getBlock();
        if(b!=Blocks.CRAFTING_TABLE&&!Workshop.station(b)&&b!=Blocks.SMITHING_TABLE)return reject(p,"Нужен верстак");
        var hand=IGunOperator.fromLivingEntity(p).getDataHolder();
        if(!Atelier.free(p)||hand.reloadStateType.isReloading()||hand.isAiming)return reject(p,"Меняй механизм вне боя и перезарядки");
        var it=Supplies.PART.get();
        if(!Workshop.needs(p,it,1,false))return reject(p,"Нужна одна запчасть");
        int setting=mode(p.getMainHandItem())%3+1;
        Workshop.needs(p,it,1,true);modify(p.getMainHandItem(),k->k.putInt("setting",setting));
        p.inventoryMenu.broadcastChanges();s.aux[2]=setting;
        delay(p,2,20);mark(p,p,2,ALTER,setting);chime(p,SoundEvents.ANVIL_USE,1.58f);
        Cloak.msg(p,setting(setting));return true;
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void trigger(GunShootEvent e){
        if(!(e.getShooter() instanceof ServerPlayer p)||id(e.getGunItemStack())!=10)return;
        var q=state(p).sights;
        if(q.hot>now(p)){e.setCanceled(true);reject(p,"Ствол перегрет • "+((q.hot-now(p)+19)/20)+" с");}
    }
    static void blow(ServerPlayer p,boolean steam){
        var forward=face(p);var at=p.position();var end=at.add(forward.scale(steam?4.7:6.19));
        for(var foe:Aim.around(p,at,steam?4.7:6.19,9,null)){
            var d=foe.position().subtract(at).normalize();
            if(d.dot(forward)<(steam?.42:.58))continue;
            if(steam)slow(p,foe,30);
            else{
                shove(p,foe,d,.79,.18);
                GunMaster.shaken.put(foe,now(p)+38);
                if(foe instanceof ServerPlayer enemy){
                    ChapterFX.local(enemy,PRESSURE,ChapterFX.HINT,38,-1);
                    var mastery=GunMaster.records.get(enemy);
                    if(mastery!=null)GunMaster.resetAim(enemy,mastery,false);
                    var s=records.get(enemy);if(s!=null){s.sights.locked=null;s.sights.still=0;}
                }
            }
        }
        scene(p,null,10,steam?ALTER:CAST,steam?1:0,17,at,end);
        chime(p,steam?SoundEvents.FIRE_EXTINGUISH:SoundEvents.GENERIC_EXPLODE.value(),steam?1.12f:1.55f);
    }
    /** Called once per successful TaCZ discharge, at pellet zero after ammunition is debited. */
    static void cartridge(ServerPlayer p,ItemStack gun,Firearms.Shot group){
        int i=id(gun);if(i==0||!usable(p,gun,i))return;
        var s=state(p);var q=s.sights;long t=now(p);
        group.forge=i;group.awake=empowered(p,gun);
        Vec3 start=p.getEyePosition();var end=start.add(p.getLookAngle().scale(3));
        if(i==2){
            group.armor=mode(gun)==1?.19f:0;
            group.finalRound=group.awake&&Firearms.rounds(gun)==0;
            group.steady=mode(gun)==3;
            scene(p,null,2,TRACE,group.finalRound?7:mode(gun),9,start,end);
        }else if(i==10){
            q.heat=Math.min(100,q.heat+15);q.cool=t+16;
            if(s.count[10]>=3){
                s.count[10]=0;group.wave=true;blow(p,false);
            }else scene(p,null,10,TRACE,q.heat,8,start,end);
            if(q.heat==100){q.hot=t+50;s.until[10]=q.hot;mark(p,p,10,ALERT,100);}
        }else if(i==21){
            if(q.locked!=null&&q.still>=40&&Aim.enemy(p,q.locked)&&Aim.sees(p,q.locked,96)&&
               GunMaster.ads(IGunOperator.fromLivingEntity(p).getDataHolder()))group.lock=q.locked.getUUID();
            q.locked=null;q.still=0;s.count[21]=0;
            scene(p,null,21,TRACE,group.lock!=null?1:0,11,start,end);
        }
    }
    // TaCZ has already apportioned a cartridge among its pellets and applied range.
    // Balance the native bullet amount once, before headshots and precision bonuses.
    // Read the fired weapon ID, not the current hand. A missing stamp cannot undo this.
    @SubscribeEvent(priority=EventPriority.HIGH) public static void last(com.tacz.guns.api.event.common.EntityHurtByGunEvent.Pre e){
        if(!(e.getAttacker() instanceof ServerPlayer p))return;
        int id=gunId(e.getGunId());
        if(id!=2&&id!=10)return;
        float amount=e.getBaseAmount()*.9f;
        if(id==2&&e.getBullet() instanceof Firearms.Flight b&&e.getHurtEntity() instanceof LivingEntity x&&user(p)&&Aim.enemy(p,x)){
            var shot=b.frosteye$group();
            if(shot!=null&&shot.forge==2&&shot.finalRound)amount*=1.3f;
        }
        e.setBaseAmount(amount);
    }
    static void impact(ServerPlayer p,LivingEntity x,Firearms.Shot shot){
        if(shot==null||shot.forge==0||shot.contact||shot.origin==null||!struck(p,x)||!user(p))return;
        int i=shot.forge;shot.contact=true;
        var s=state(p);var q=s.sights;long t=now(p);
        if(i==2){
            if(shot.steady){s.until[2]=q.recoil=t+54;s.count[2]=1;}
            mark(p,x,2,IMPACT,shot.armor>0?1:shot.steady?3:2);
        }else if(i==10&&!shot.wave&&x.getBoundingBox().distanceToSqr(shot.origin)<=64){
            ForgeMelee.charge(s,10,3);s.open=t+160;
        }else if(i==21){
            if(q.glass==x&&q.shard>t){
                var pos=x.position();
                harm(p,x,shot.awake?4.75:3.75);mark(p,x,21,END,shot.awake?1:0);
                if(shot.awake)for(var enemy:Aim.around(p,pos,3,7,x)){harm(p,enemy,3);slow(p,enemy,28);}
                q.glass=null;s.until[21]=0;s.aux[21]=0;
                chime(p,SoundEvents.GLASS_BREAK,1.2f);
            }else if(x.isAlive()&&x.getUUID().equals(shot.lock)){
                q.glass=x;s.aux[21]=1;s.until[21]=q.shard=t+200;
                scene(p,x,21,FIELD_FX,1,200,Omen.middle(x),x.getEyePosition());chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.75f);
            }
        }
    }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getEntity() instanceof ServerPlayer p)||!user(p))return;
        var d=e.getSource().getDirectEntity();var x=e.getEntity();
        if(d instanceof Firearms.Flight b)impact(p,x,b.frosteye$group());
        if(d instanceof AbstractArrow a){
            var n=a.getPersistentData();
            if(!n.getBoolean("wf.hound")||a.getOwner()!=p||!Aim.enemy(p,x))return;
            hound(p,x,a.getUUID());
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void crossbow(EntityJoinLevelEvent e){
        if(e.loadedFromDisk()||e.getLevel().isClientSide()||!(e.getEntity() instanceof AbstractArrow arrow)||
            !(arrow.getOwner() instanceof ServerPlayer p)||!user(p)||arrow.getWeaponItem()==null)return;
        var bow=arrow.getWeaponItem();
        if(id(bow)!=7||!usable(p,bow,7))return;
        arrow.getPersistentData().putBoolean("wf.hound",true);
        scene(p,arrow,7,TRACE,0,17,arrow.position(),arrow.getDeltaMovement());
    }
    static void hound(ServerPlayer p,LivingEntity x,UUID bolt){
        var tr=Tracker11.records.get(p);var s=state(p);var q=s.sights;long t=now(p);
        if(tr==null||!has(p,THREAD)||tr.dirty||tr.end<=t||!x.getUUID().equals(tr.selected)||s.last[7]+5>t||bolt.equals(q.bolt))return;
        boolean second=q.quarry==x&&q.tracked>t;
        q.bolt=bolt;q.quarry=x;s.last[7]=t;q.tracked=s.until[7]=t+160;
        s.count[7]=second?2:1;q.foot=x.position();
        if(second){slow(p,x,50);harm(p,x,1.25);}
        mark(p,x,7,IMPACT,s.count[7]);chime(p,SoundEvents.WOLF_AMBIENT,1.21f);
    }
    static void print(State s,long t){
        var p=s.p;var q=s.sights;var x=q.quarry;
        if(!Aim.enemy(p,x)||q.tracked<=t||p.distanceToSqr(x)>2304){q.quarry=null;s.count[7]=0;return;}
        if(!x.onGround()||t%3!=0)return;
        var d=x.position().subtract(q.foot);
        if(d.horizontalDistanceSqr()<.48)return;
        q.foot=x.position();
        if(d.lengthSqr()>16)return;
        var f=d.multiply(1,0,1).normalize();
        var foot=Aim.floor(p,x.position(),.45,.67);if(foot==null)return;
        int k=q.trail++&1;
        var spot=foot.add(f.z*(k==0?.14:-.14),.021,-f.x*(k==0?.14:-.14));
        // A server-positioned, depth-tested footprint with no target ID or through-wall outline.
        ForgeWire.send(p,new ForgeWire.Scene(p.getId(),-1,7,FIELD_FX,k,94,spot,spot.add(f)));
    }
    static boolean action(State s,int i,boolean plus,boolean alternate){
        var p=s.p;var q=s.sights;
        switch(i){
            case 2->{return change(s,alternate);}
            case 7->{
                if(!plus)return reject(p,"Погоня открывается после пробуждения");
                var x=q.quarry;
                if(q.tracked<=now(p)||!Aim.enemy(p,x)||!Aim.sees(p,x,25))return reject(p,"Нужна видимая добыча по взятому следу");
                Vec3 dir=x.position().subtract(p.position()).multiply(1,0,1).normalize();
                if(dir.dot(face(p))<.38||!p.onGround()||!room(p,p.position()))return reject(p,"Смотри в сторону добычи и встань на землю");
                p.push(dir.x*.78,.12,dir.z*.78);p.hurtMarked=true;speed(p,48);
                delay(p,7,210);mark(p,x,7,CAST,0);chime(p,SoundEvents.WOLF_GROWL,1.12f);
            }
            case 10->{
                if(!plus)return reject(p,"Продувка откроется после пробуждения");
                if(q.heat<=0)return reject(p,"Ствол уже остыл");
                q.heat=0;q.hot=q.cool=s.until[10]=0;delay(p,10,360);blow(p,true);
            }
            case 20->{return reject(p,"Полный обычный выстрел даст веер. Для второго залпа примени «Дождь стрел»");}
            case 21->{return reject(p,"Держи врага в оптике до блика, затем попади дважды");}
            default->{return false;}
        }
        return true;
    }
    static void stars(ServerPlayer p,Archery.Release r,ArrowFlight.Shot group,AbstractArrow primary){
        if(!usable(p,r.bow(),20))return;
        var s=state(p);
        group.stars=true;group.north=empowered(p,r.bow());
        if(s.count[20]<5||!group.full||group.mode!=0)return;
        s.count[20]=0;group.radiant=true;
        var start=primary.position();var v=primary.getDeltaMovement();
        scene(p,primary,20,CAST,0,22,start,v);
        for(int j=-2;j<=2;j++){
            // Five spectral lanes trail the real arrow. The high centre lane leaves its line unobstructed.
            double elevation=j==0?.096:Math.abs(j)==1?.042:-.012;
            Vec3 up=new Vec3(0,1,0).subtract(v.normalize().scale(v.normalize().y)).normalize();
            var dir=v.yRot(.124f*j).add(up.scale(v.length()*elevation)).normalize().scale(v.length());
            var shot=new Arrow(p.level(),start.x,start.y,start.z,new ItemStack(Items.ARROW),null);
            shot.setOwner(p);shot.pickup=AbstractArrow.Pickup.DISALLOWED;shot.setBaseDamage(1.71);
            shot.shoot(dir.x,dir.y,dir.z,(float)dir.length(),0);
            shot.getPersistentData().putBoolean("wf.ray",true);
            if(p.serverLevel().addFreshEntity(shot)){
                ArrowFlight.attach(p,group,shot,j);
                scene(p,shot,20,TRACE,j,22,start,dir);
            }
        }
        chime(p,SoundEvents.AMETHYST_BLOCK_CHIME,1.43f);
    }
    static void starHit(ArrowFlight.Shot group,LivingEntity x,Vec3 at){
        if(!group.stars||group.radiant||group.gained||group.mode==northatlas.ArcherySkills.RAIN)return;
        var p=group.p;if(!user(p)||!struck(p,x))return;
        group.gained=true;
        var s=state(p);
        int n=group.north&&group.mode==0&&group.origin.distanceToSqr(at)>=576?2:1;
        s.count[20]=Math.min(5,s.count[20]+n);
        if(s.count[20]==5)full(p,20,5);else mark(p,x,20,CHARGE,s.count[20]);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void reloadArrow(EntityJoinLevelEvent e){
        if(e.loadedFromDisk()&&!e.getLevel().isClientSide()&&e.getEntity() instanceof Arrow a&&a.getPersistentData().getBoolean("wf.ray"))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGH) public static void phantom(ProjectileImpactEvent e){
        if(!(e.getProjectile() instanceof AbstractArrow ar)||ar.level().isClientSide||!ar.getPersistentData().getBoolean("wf.ray"))return;
        if(!(ar.getOwner() instanceof ServerPlayer p)||!(e.getRayTraceResult() instanceof EntityHitResult hit)||
            !(hit.getEntity() instanceof LivingEntity x)||!Aim.enemy(p,x)||!ArrowFlight.flying.containsKey(ar)){
            e.setCanceled(true);ar.discard();ArrowFlight.flying.remove(ar);
        }
    }
    static void salvo(ServerPlayer p,ItemStack bow,ArrowRain.Volley wave){
        if(!usable(p,bow,20))return;
        var s=state(p);if(s.count[20]<5)return;
        var q=s.sights;
        s.count[20]=0;q.echo=wave;q.echoAt=now(p)+wave.duration+ArrowRain.WIND+ArrowRain.WARN;
        scene(p,null,20,FIELD_FX,0,(int)(q.echoAt-now(p)),wave.centre,wave.centre.add(wave.run));
    }
    static void optics(State s,long t){
        var p=s.p;var q=s.sights;
        if(q.glass!=null&&(!Aim.enemy(p,q.glass)||t>=q.shard)){q.glass=null;s.aux[21]=0;s.until[21]=0;}
        boolean aiming=s.main==21&&GunMaster.optic(p.getMainHandItem())!=null&&GunMaster.ads(IGunOperator.fromLivingEntity(p).getDataHolder());
        LivingEntity x=aiming?GunMaster.trace(p).target():null;
        if(x==null||!Aim.enemy(p,x)||x.isInvisible()||GunMaster.suppressed(p)){
            q.still=0;q.locked=null;s.count[21]=0;return;
        }
        if(q.locked!=x){q.locked=x;q.still=0;}
        if(q.still<40){
            q.still++;
            if(q.still==8)scene(p,x,21,ALERT,0,23,p.getEyePosition(),p.getEyePosition().add(p.getLookAngle()));
            if(q.still==40)p.playNotifySound(SoundEvents.AMETHYST_CLUSTER_HIT,SoundSource.PLAYERS,.43f,1.76f);
        }
        if(q.still==40&&(s.count[21]<40||t%12==0))
            scene(p,x,21,TRAIL,0,13,p.getEyePosition(),x.getEyePosition());
        s.count[21]=q.still;
    }
    static void step(State s,long t){
        var p=s.p;var q=s.sights;
        if(s.main==2){s.aux[2]=mode(p.getMainHandItem());s.count[2]=q.recoil>t&&s.aux[2]==3?1:0;}
        if(q.quarry!=null)print(s,t);
        if(q.heat>0&&t>=q.cool)q.heat=Math.max(0,q.heat-2);
        if(q.hot>0&&t>=q.hot){q.hot=0;q.heat=0;}
        s.aux[10]=q.heat;
        if(s.open<t)s.count[10]=0;
        if(s.main==21||q.locked!=null||q.glass!=null)optics(s,t);
        if(q.echo!=null&&q.echoAt<=t){
            if(q.echoAt>0){
                var first=q.echo;
                q.echo=new ArrowRain.Volley(p,first.centre,first.run);q.echoAt=-1;
                scene(p,null,20,REPEAT,1,26,first.centre,first.centre.add(first.run));
            }
            if(!q.echo.tick())q.echo=null;
        }
    }
}
