package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import static fw.aware.Chapters.*;

@EventBusSubscriber(modid="frosteye")
final class HighMagic {
    static final class State {
        LivingEntity rime,echo;
        long ward,rhythm,cinder,wing,cup,candle,dawn,jump;
        float gift;
        boolean pulse,first;
        int still,hud,scribe;
        Vec3 vigil,rise,origin,retreat;
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static State state(ServerPlayer p){return records.computeIfAbsent(p,a->new State());}
    static void forget(ServerPlayer p){
        records.remove(p);NorthIce.records.remove(p);Embers.records.remove(p);Summons.forget(p);
    }
    static boolean cast(ServerPlayer p,int id){
        var m=Magic.of(p);
        if(!m.available()||Codex.data(p).getLong("global")>m.now())return Mastery.reject(p,"Завершите предыдущее заклинание");
        if(id==DAWN){
            if(!Relics.connected(m)||m.debt<3)return Mastery.reject(p,"Примите 3 HP урона за союзника");
            State s=state(p);s.dawn=m.now()+20;s.rise=p.position().add(0,2.38,0);
            ChapterFX.at(p,DAWN,ChapterFX.BUILD,s.rise,20,3);
        }else if(!NorthIce.cast(m,id))return false;
        Codex.data(p).putLong("global",m.now()+13);m.combat();m.regen=0;Codex.data(p).putLong("pause",m.now()+40);
        return true;
    }
    static boolean listen(ServerPlayer p,int id){
        return id==GUARDIAN&&(has(p,HORN)||has(p,TOTEM))||id==SUN&&has(p,ECLIPSE)||
            id==DEBT&&(has(p,LANCE)||has(p,OSSUARY));
    }
    static boolean held(ServerPlayer p,int id){
        for(int i=0;i<3;i++)if(Loadout.get(p,i)==id)return Mastery.held(p,4<<i);
        return false;
    }
    static int cost(Magic m,Aim a){
        var p=m.p;int id=a.id;int n=m.price(id);a.discount=0;
        var s=records.get(p);if(s==null)return n+a.extra;
        if(id==58&&s.cinder>m.now())a.discount=rankOf(p,CINDER)==2?7:4;
        if(id==70&&a.x!=null&&!s.pulse&&a.x==m.star&&Relics.connected(m)&&has(p,PULSE)&&a.x.getHealth()*2<a.x.getMaxHealth())
            a.discount=rankOf(p,PULSE)==2?8:4;
        a.discount=Math.min(n-1,a.discount);
        return n+a.extra-a.discount;
    }
    static void charged(Magic m,Aim a){
        if(a.id==58&&a.discount>0){
            state(m.p).cinder=0;ChapterFX.at(m.p,CINDER,ChapterFX.END,m.p.position(),1,0);
        }
    }
    static void series(Magic m,LivingEntity x,int mark){
        State s=state(m.p);ServerPlayer p=m.p;
        if(has(p,ECHO)){s.echo=x;s.rhythm=m.now()+80;s.scribe=p.getInventory().selected;}
        if(mark==1&&m.crack(x)>m.now()&&has(p,RIME)){
            s.rime=x;s.ward=m.now()+60;ChapterFX.at(p,RIME,ChapterFX.GUARD,p.position(),60,1);
        }
        if(mark==2&&has(p,IMPULSE)&&Mastery.held(p,32)&&Melee.energy(p)>=8&&p.onGround()&&!Hunt.pins.containsKey(p)&&
            p.getAttributeValue(Attributes.MOVEMENT_SPEED)>.008&&p.getPersistentData().getLong("fwSharedDashUntil")<=m.now()){
            Vec3 away=p.position().subtract(x.position()).multiply(1,0,1).normalize();
            var point=Aim.floor(p,p.position().add(away.scale(2)),.49,.49);
            if(point!=null&&away.lengthSqr()>.9&&Aim.corridor(p,point)){
                s.origin=p.position();s.retreat=point;s.jump=m.now();
                p.getPersistentData().putLong("fwSharedDashUntil",s.jump+20);
                Melee.energy(p,Melee.energy(p)-8);ChapterFX.send(p,IMPULSE,ChapterFX.STEP,p,6,0,s.origin,point);
            }
        }
    }
    static void answer(Magic m,LivingEntity x){
        State s=records.get(m.p);
        if(s==null||s.echo!=x||s.rhythm<=m.now()||s.scribe!=m.p.getInventory().selected||!has(m.p,ECHO))return;
        if(Melee.state(m.p).rhythm.pending&&Melee.state(m.p).rhythm.off)return;
        s.rhythm=0;s.echo=null;m.give(8);
        var d=Codex.data(m.p);String key="cd."+Arcana.at(DEDICATION).key();
        d.putLong(key,Math.max(m.now(),d.getLong(key)-60));Melee.state(m.p).clockChanged=true;
        ChapterFX.hit(m.p,ECHO,x);Mastery.sound(m.p,ECHO);
    }
    static float ward(ServerPlayer p,DamageSource source,float hp){
        var s=records.get(p);
        if(s!=null&&s.ward>Mastery.now(p)&&source.getDirectEntity()==s.rime&&s.rime!=null&&source.getEntity()==s.rime){
            s.ward=0;s.rime=null;int rank=rankOf(p,RIME);
            if(rank>0){ChapterFX.at(p,RIME,ChapterFX.BREAK,p.position(),10,0);return hp*(rank==1?.85f:.75f);}
        }
        return hp;
    }
    static void bind(Magic m){
        var s=state(m.p);s.pulse=false;s.first=true;s.hud=-1;s.dawn=0;
    }
    static void wing(Magic m,boolean depleted){
        var p=m.p;var s=state(p);
        if(s.first&&has(p,WING)){
            s.wing=m.now()+40;ChapterFX.at(p,WING,ChapterFX.GUARD,p.position(),40,1);
        }
        s.first=false;
        if(depleted&&has(p,VIGIL))candle(m,s);
    }
    static void candle(Magic m,State s){
        s.vigil=m.p.position();s.still=0;s.candle=m.now()+120;
        ChapterFX.mark(m.p,VIGIL,ChapterFX.LIGHT,null,120,0,s.vigil,s.vigil.add(0,1,0));
    }
    static void endStar(Magic m){
        var p=m.p;var s=state(p);
        if(!Relics.connected(m)||s.dawn>0)return;
        var x=m.star;
        if(has(p,CUP)&&p.isShiftKeyDown()&&m.debt>0&&x.getHealth()>=x.getMaxHealth()){
            s.cup=m.now()+160;s.gift=Math.min(2,m.debt*.5f);
            ChapterFX.local(p,CUP,ChapterFX.GAUGE,160,Math.round(s.gift*10));
        }else{
            Weave.heal(m,x,m.debt*.5);Omen.emit(p,x,158,Omen.LINK,2,14,Omen.middle(p),Omen.middle(x));
        }
        if(m.debt>=2&&has(p,VIGIL)&&p.getHealth()*3<p.getMaxHealth())candle(m,s);
    }
    static float heal(Magic m,Aim a,double hp){
        var p=m.p;var s=state(p);var x=a.x;
        boolean paid=a.discount>0&&a.id==70;
        float healed=Weave.heal(m,x,hp+(s.cup>m.now()?s.gift:0));
        if(healed>0){
            if(a.id==70)Trials11.light(m,x);
            if(paid&&x==m.star){s.pulse=true;ChapterFX.hit(p,PULSE,x);}
            if(s.cup>m.now()){s.cup=0;ChapterFX.hit(p,CUP,x);ChapterFX.local(p,CUP,ChapterFX.END,1,0);}
        }
        return healed;
    }
    @SubscribeEvent public static void hurt(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getEntity() instanceof ServerPlayer p))return;
        Summons.hurt(p);
        var s=records.get(p);
        if(s!=null&&s.candle>Mastery.now(p)&&e.getSource().getEntity() instanceof LivingEntity){
            s.candle=0;ChapterFX.local(p,VIGIL,ChapterFX.END,1,0);
        }
    }
    @SubscribeEvent public static void knock(LivingKnockBackEvent e){
        if(e.getEntity() instanceof ServerPlayer p){
            var s=records.get(p);
            if(s!=null&&s.wing>Mastery.now(p)&&p.onGround()&&!(p.getLastHurtByMob()!=null&&DefenseTargets.boss(p.getLastHurtByMob())))
                e.setStrength(e.getStrength()*.4f);
        }
        Summons.knock(e);
    }
    static void dawn(Magic m,State s){
        if(!Relics.connected(m)){s.dawn=0;ChapterFX.at(m.p,DAWN,ChapterFX.END,m.p.position(),1,0);return;}
        if(m.now()<s.dawn)return;
        s.dawn=0;
        var p=m.p;var list=p.level().getEntitiesOfClass(LivingEntity.class,new AABB(s.rise,s.rise).inflate(5,7,5),
            x->x!=p&&Mastery.ally(p,x)&&x.getHealth()<x.getMaxHealth()&&x.position().distanceToSqr(s.rise.add(0,-2.38,0))<=25&&
                Melee.clear(p,s.rise,x.getEyePosition())&&p.hasLineOfSight(x));
        list.sort(Comparator.comparingDouble(v->v.getHealth()/v.getMaxHealth()));
        for(int i=0;i<Math.min(3,list.size());i++){
            var x=list.get(i);if(Weave.heal(m,x,2)>0)ChapterFX.send(p,DAWN,ChapterFX.LINK,x,16,i,s.rise,x.getEyePosition());
        }
        Omen.stop(p,m.star,158);m.star=null;Mastery.sound(p,DAWN);
    }
    static void tick(ServerPlayer p,long t){
        Magic m=Magic.active.get(p);if(m==null)return;
        NorthIce.tick(m,t);Embers.tick(m,t);Summons.tick(m,t);
        if(t%12==0&&p.isShiftKeyDown()&&has(p,SCRIBE)&&Relics.dedication(p.getMainHandItem())!=0&&m.work==null&&
            p.pick(4,1,false) instanceof BlockHitResult bh&&p.level().getBlockState(bh.getBlockPos()).is(Blocks.SMITHING_TABLE)){
            int rune=Relics.mark(p.getMainHandItem());
            ChapterFX.mark(p,SCRIBE,ChapterFX.WEAPON,p,15,rune,bh.getBlockPos().getCenter(),p.getEyePosition());
            Cloak.msg(p,Relics.detail(rune));
        }
        var s=records.get(p);if(s==null)return;
        if(s.rhythm<=t)s.echo=null;if(s.ward<=t)s.rime=null;
        if(s.retreat!=null&&t>s.jump){
            // Cast completion may arrive either side of PlayerTick.Post. Always
            // begin with the first 1/6 step instead of jumping to the second.
            double v=Math.clamp((t-s.jump)/6.,0,1);var dest=s.origin.lerp(s.retreat,v*(2-v));
            if(!Hunt.pins.containsKey(p)&&p.position().distanceToSqr(dest)<1.1&&Aim.corridor(p,dest))
                p.connection.teleport(dest.x,dest.y,dest.z,p.getYRot(),p.getXRot());
            else s.retreat=null;
            if(v>=1)s.retreat=null;
        }
        if(s.candle>t){
            if(p.distanceToSqr(s.vigil)<1.9&&Melee.clear(p,p.getEyePosition(),s.vigil.add(0,.35,0)))s.still++;else s.still=0;
            if(s.still>=40){
                s.candle=0;Weave.heal(m,p,2);ChapterFX.local(p,VIGIL,ChapterFX.END,1,0);ChapterFX.hit(p,VIGIL,p);
            }
        }
        if(s.dawn>0)dawn(m,s);
        if(m.star!=null&&has(p,PULSE)&&Relics.connected(m)){
            int flags=Math.round(m.star.getHealth()*10)*64+Math.clamp(Math.round((4-m.debt)*10),0,40);
            if(flags!=s.hud||t%10==0){
                s.hud=flags;ChapterFX.mark(p,PULSE,ChapterFX.GAUGE,m.star,12,flags,p.getEyePosition(),m.star.getEyePosition());
            }
        }else if(s.hud>0){s.hud=0;ChapterFX.local(p,PULSE,ChapterFX.END,1,0);}
    }
}
