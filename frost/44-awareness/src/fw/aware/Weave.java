package fw.aware;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.network.PacketDistributor;
import static fw.aware.Codex.rank;

/** Per-caster effects and two-spell recipes. Timed damage never re-enters the sequence. */
final class Weave {
 // 1..15 follow the approved recipe sheet. The caster must supply both spells.
 static final int[] first={0,49,41,41,64,43,49,49,64,71,58,64,71,64,58,68};
 static final int[] second={0,41,56,58,41,70,56,62,47,51,56,53,56,59,73,70};
 static final String[] names={"","Иней на рунах","Белый клык","Паровая завеса","Стылое сердце","Талый свет","Рунная гончая","Печная руна","Обратный ток","Живой заслон","Огненный волк","Последняя тень","Верный спутник","Чёрный фитиль","Тёплый пепел","Сумеречный оберег"};
 static final class Burn {
  long next;int remaining;
  Burn(long t,int count){next=t+20;remaining=count;}
 }
 static void burn(Magic m,LivingEntity x,int seconds){
  if(x.fireImmune()||x.hasEffect(MobEffects.FIRE_RESISTANCE)||x.isInWaterOrRain())return;
  int duration=seconds+(m.kin(3)?1:0);
  m.flames.put(x,new Burn(m.now(),duration));Omen.aura(m.p,x,58,0,duration*20);
 }
 static int extinguish(Magic m,LivingEntity x){
  Burn b=m.flames.remove(x);if(b==null)return 0;
  Omen.stop(m.p,x,58);return b.remaining;
 }
 static void crack(Magic m,LivingEntity x){m.cracks.put(x,m.now()+100);Omen.aura(m.p,x,41,0,100);}
 static void shatter(Magic m,LivingEntity x){m.cracks.remove(x);Omen.stop(m.p,x,41);}
 static void hex(Magic m,LivingEntity x){
  if(m.seal!=null&&m.seal!=x)Omen.stop(m.p,m.seal,64);
  m.seal=x;m.sealUntil=m.now()+120;Omen.aura(m.p,x,64,0,120);
 }
 static void consume(Magic m){
  if(m.seal==null)return;
  var x=m.seal;m.seal=null;m.sealUntil=0;Omen.stop(m.p,x,64);
  if(m.r(67)>0){
   m.give(3*m.r(67));Omen.emit(m.p,x,67,Omen.LINK,0,12,Omen.middle(x),Omen.middle(m.p));
  }
 }
 static float heal(Magic m,LivingEntity x,double amount){
  if(!Aim.friend(m.p,x)||amount<=0)return 0;
  float before=x.getHealth();x.heal((float)Math.min(Oaths.healing(x,amount),x.getMaxHealth()-before));return x.getHealth()-before;
 }
 static double direct(Magic m,double amount){return amount*(m.kin(5)?1.1:1);}
 static boolean impact(Magic m,Aim a,LivingEntity x){
  var p=m.p;int id=a.id;long t=m.now();
  a.x=x;
  if(id==41){
   if(Runes.damage(m,x,id,(m.r(id)==1?6:8)*(m.kin(0)?1.1:1)-a.absorbed)<=0)return false;
   crack(m,x);
   if(m.on(64,a)&&m.sealed(x)){consume(m);int duration=Trail.chilled(x,80);m.chill=x;m.chillUntil=t+duration;m.link(4,x,Omen.middle(x));Omen.aura(p,x,id,4,duration);}
  }else if(id==58){
   if(Runes.damage(m,x,id,3+m.r(id)-a.absorbed)<=0)return false;
   burn(m,x,4);
   if(m.on(41,a)&&m.crack(x)>t){
    shatter(m,x);m.mist=x;m.mistUntil=t+60;m.link(3,x,Omen.middle(x));Omen.aura(p,p,id,3,60);
   }
  }else return false;
  Omen.impact(p,x,id,0);Pilgrimage.strike(m,id,x);return true;
 }
 static boolean apply(Magic m,Aim a){
  var p=m.p;int id=a.id;long t=m.now();var x=a.x;int r=m.r(id);
  switch(id){
   case 43 -> {
    if(!a.wallSpace())return false;
    m.wall=new Fields.Wall(m,a,r==1?60:100);
   }
   case 44 -> {
    int count=0;Omen.pulse(p,id,0,a.at);
    for(var e:Aim.around(p,a.at,3,4,null))if(Runes.damage(m,e,id,m.kin(0)?5.5:5)>0){
     crack(m,e);count++;Omen.impact(p,e,id,count);
    }
   }
   case 45 -> {
    if(m.crack(x)<=t||Runes.damage(m,x,id,8)<=0)return false;
    shatter(m,x);Omen.impact(p,x,id,0);
    for(var e:Aim.around(p,x.position(),3,2,x))if(Runes.damage(m,e,id,4,true)>0)
     Omen.emit(p,e,id,Omen.LINK,1,7,Omen.middle(x),Omen.middle(e));
   }
   case 47 -> {
    boolean hit=false;
    Vec3 dest=Fields.limit(m,a);
    Omen.emit(p,x,id,Omen.FLY,r,6,p.getEyePosition().add(0,-.35,0),dest);
    if(m.trap!=null&&m.trap.onPath(p,dest))Fields.explode(m,m.trap.at,null);
    if(x!=null&&Aim.enemy(p,x)&&x.getBoundingBox().inflate(.6).contains(dest)&&Runes.damage(m,x,id,(3+r)*(m.kin(1)?1.1:1))>0){
     hit=true;Omen.impact(p,x,id,0);
     if(!Crush.fixed(x)){
      var direction=x.position().subtract(p.position()).multiply(1,0,1).normalize();
      x.knockback(.26+.085*r,-direction.x,-direction.z);x.hurtMarked=true;
     }
     if(m.on(64,a)&&m.sealed(x)){consume(m);m.give(8);m.link(8,x,Omen.middle(x));}
    }
    if(!hit)a.x=null;
   }
   case 49 -> {
    if(!Aim.permitted(p,BlockPos.containing(a.at))||!Aim.dry(p,a.at,.3,.2))return false;
    m.trap=new Fields.Trap(m,a.at,r==1?5:7);
   }
   case 51 -> {
    if(Runes.shielded(p))return false;
    var sh=Runes.shield(m,p,id,60,2+r,.30f);
    if(m.pair(71,id)&&m.spring!=null&&m.springUntil>t){
     sh.well=m.spring;sh.charges=2;sh.syncBuds();m.link(9,m.spring,Omen.middle(p));
    }
   }
   case 53 -> {
    if(!Aim.permitted(p,BlockPos.containing(a.at))||!Aim.dry(p,a.at,.6,1.8))return false;
    m.image=Eidolon.make(m,id,a.at,Math.round((r+1)*20*(m.kin(2)?1.1f:1)),null);
    if(m.image==null)return false;
    if(m.pair(64,id)&&m.seal!=null&&m.seal==m.previous&&m.sealed(m.seal)&&Aim.sees(p,m.seal,10)){
     consume(m);m.image.imbue(11);m.link(11,m.image,Omen.middle(m.image));
    }
    m.image.divert();
   }
   case 55 -> {
    if(!Aim.corridor(p,x.position()))return false;
    var start=p.position();
    if(!net.neoforged.neoforge.event.EventHooks.onEnderTeleport(p,a.at.x,a.at.y,a.at.z).isCanceled()){
     p.connection.teleport(a.at.x,a.at.y,a.at.z,p.getYRot(),p.getXRot());p.resetFallDistance();
    }else return false;
    x.discard();m.image=null;m.swapUntil=t+60;
    Omen.emit(p,p,id,Omen.LINK,r,14,start,a.at);Omen.aura(p,p,id,r,60);
   }
   case 56 -> {
    var w=Eidolon.make(m,id,Eidolon.spawnPoint(p),120,x);if(w==null)return false;m.wolf=w;
    int key=0;
    if(m.on(41,a)&&m.crack(x)>t)key=2;
    else if(m.pair(49,id)&&m.trap!=null&&m.trap.end>t){
     key=6;w.trap=m.trap;m.trap=null;Omen.stop(p,null,49);
    }else if(m.on(58,a)&&m.embers(x)>0)key=10;
    else if(m.pair(71,id)&&m.spring!=null&&m.springUntil>t){key=12;w.patient=m.spring;}
    if(key>0){w.imbue(key);m.link(key,w,Omen.middle(w));}
   }
   case 57 -> {
    boolean match=m.r(54)>0&&(m.sealed(x)||m.embers(x)>0||m.crack(x)>t);
    if(Runes.damage(m,x,id,match?8:6)<=0)return false;
    Omen.emit(p,x,id,Omen.LINK,match?1:0,19,p.getEyePosition(),Omen.middle(x));Omen.impact(p,x,id,0);
    if(match)Omen.passive(p,54);
    if(m.wolf!=null&&Aim.live(p,m.wolf))m.wolf.bite(x,true);
   }
   case 59 -> {
    boolean fire=m.embers(x)>0;
    if(Runes.damage(m,x,id,4+r+(fire?4:0))<=0)return false;
    Omen.impact(p,x,id,fire?1:0);
    if(fire){extinguish(m,x);if(m.r(61)>0){m.give(m.r(61)==1?4:7);Omen.emit(p,x,61,Omen.LINK,0,13,Omen.middle(x),Omen.middle(p));}}
    if(m.on(64,a)&&m.sealed(x)){consume(m);m.fuses.put(x,t+40);m.link(13,x,Omen.middle(x));Omen.aura(p,x,59,13,40);}
   }
   case 62 -> {
    m.trailEnd=t+80;m.trailUntil=m.pair(49,id)&&m.trap!=null?m.since+80:0;Fields.trail(m);
   }
   case 63 -> {
    if(!a.unobstructed())return false;Omen.pulse(p,id,0,a.at);
    for(var e:Aim.around(p,a.at,3,3,null))if(Runes.damage(m,e,id,8)>0){burn(m,e,3);Omen.impact(p,e,id,1);}
   }

   case 64 -> {
    if(Runes.damage(m,x,id,2+r)<=0)return false;hex(m,x);Omen.impact(p,x,id,0);
   }
   case 65 -> {
    boolean marked=m.sealed(x);
    float amount=Runes.damage(m,x,id,3+r+(marked?2:0));if(amount<=0)return false;
    if(marked){var trial=Pilgrimage.trials.get(p);if(trial!=null&&trial.id==5&&trial.wait)trial.echo=true;consume(m);}
    heal(m,p,Math.min(amount,marked?(m.kin(4)?5:4):2));
    Omen.emit(p,x,id,Omen.LINK,marked?1:0,16,Omen.middle(x),Omen.middle(p));
   }
   case 68 -> {m.veilUntil=t+80;Omen.aura(p,p,id,r,80);}
   case 69 -> {
    if(Runes.damage(m,x,id,5)<=0)return false;
    boolean marked=m.sealed(x);if(marked){consume(m);m.weakness.put(x,t+80);}
    boolean caught=Runes.slow(m,x,.35,40);
    if(caught)Omen.aura(p,x,id,marked?1:0,40);else Omen.impact(p,x,id,-1);
   }
   case 70,71,73,74 -> {
    if(!Aim.friend(p,x))return false;
    if(id==70){
     boolean poison=x.hasEffect(MobEffects.POISON)&&m.r(72)>0;
     double hp=direct(m,4+r)+(poison?2:0);
     if(poison)Omen.passive(p,72);
     if(m.pair(68,id)&&m.veilUntil>t&&!Runes.shielded(x)){
      Runes.shield(m,x,id,100,2,1);hp-=2;m.link(15,x,Omen.middle(x));
     }else if(m.pair(43,id)&&m.wall!=null&&m.wall.end>t){
      m.wall.patient=x;m.wall.sign(m,true);m.link(5,x,m.wall.at);Omen.pulse(p,43,5,m.wall.at);
     }
     HighMagic.heal(m,a,hp);
    }else if(id==71){
     for(var other:Magic.active.values())if(other.spring==x){other.spring=null;other.springUntil=0;}
     m.spring=x;m.springUntil=t+(r==1?120:160);m.springNext=t+20;Omen.aura(p,x,id,r,(int)(m.springUntil-t));
    }else if(id==73){
     x.removeEffect(MobEffects.POISON);
     if(r==2&&x.hasEffect(MobEffects.MOVEMENT_SLOWDOWN)&&!x.getEffect(MobEffects.MOVEMENT_SLOWDOWN).isInfiniteDuration()&&!Runes.scripted(x))
      x.removeEffect(MobEffects.MOVEMENT_SLOWDOWN);
     double hp=direct(m,1+r);
     if(m.pair(58,id)&&m.previous!=null&&m.embers(m.previous)>0&&Aim.sees(p,m.previous,11)){
      hp+=Math.min(3,extinguish(m,m.previous));m.link(14,x,Omen.middle(m.previous));
     }
     heal(m,x,hp);
    }else{
     if(Runes.shielded(x))return false;
     Runes.shield(m,x,id,100,2+2*r,.5f);
    }
    Omen.emit(p,x,id,Omen.LINK,r,14,p.getEyePosition(),Omen.middle(x));
   }
   case 75 -> {
    var targets=p.level().getEntitiesOfClass(LivingEntity.class,p.getBoundingBox().inflate(6),e->Aim.friend(p,e)&&e.distanceToSqr(p)<=36&&Aim.sees(p,e,6));
    targets.sort(Comparator.comparingDouble(e->e.getHealth()/e.getMaxHealth()));
    for(var e:targets.subList(0,Math.min(3,targets.size()))){
     boolean low=e.getHealth()<e.getMaxHealth()*.5;
     heal(m,e,direct(m,5)+(low?3:0));Omen.aura(p,e,id,low?1:0,26);
    }
    Omen.pulse(p,id,0,p.position());
   }
   default -> {return false;}
  }
  Pilgrimage.strike(m,id,x);
  return true;
 }
 static void tick(Magic m){
  long t=m.now();var p=m.p;
  m.cracks.entrySet().removeIf(q->q.getValue()<=t||!Aim.live(p,q.getKey()));
  m.weakness.entrySet().removeIf(q->q.getValue()<=t||!Aim.live(p,q.getKey()));
  if(m.seal!=null&&(t>=m.sealUntil||!Aim.live(p,m.seal)))m.seal=null;
  if(m.mist!=null&&(t>=m.mistUntil||!Aim.live(p,m.mist)))m.mist=null;
  if(m.chill!=null&&(t>=m.chillUntil||!Aim.live(p,m.chill)))m.chill=null;
  for(var it=m.flames.entrySet().iterator();it.hasNext();){
   var next=it.next();var x=next.getKey();var burn=next.getValue();
   if(!Aim.enemy(p,x)||x.isInWaterOrRain()||x.hasEffect(MobEffects.FIRE_RESISTANCE)){it.remove();Omen.stop(p,x,58);continue;}
   if(t>=burn.next){
    burn.next+=20;Runes.damage(m,x,58,1,true);if(--burn.remaining<=0)it.remove();
   }
  }
  for(var it=m.fuses.entrySet().iterator();it.hasNext();){
   var fuse=it.next();var enemy=fuse.getKey();
   if(!Aim.enemy(p,enemy)){it.remove();continue;}
   if(t>=fuse.getValue()){it.remove();Runes.damage(m,enemy,59,3,true);Omen.impact(p,enemy,59,13);}
  }
  if(m.spring!=null){
   if(!Aim.friend(p,m.spring))m.spring=null;
   else if(t>=m.springNext){
    heal(m,m.spring,1);m.springNext+=20;
    if(t>=m.springUntil)m.spring=null;
   }
  }
 }
 static void dodge(ServerPlayer p){
  for(var m:Magic.active.values())if(m.fuses.remove(p)!=null)Omen.stop(m.p,p,59);
 }
}
