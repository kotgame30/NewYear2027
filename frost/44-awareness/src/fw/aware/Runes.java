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

@EventBusSubscriber(modid="frosteye")
public final class Runes {
 static final ResourceKey<DamageType> KEY=ResourceKey.create(net.minecraft.core.registries.Registries.DAMAGE_TYPE,ResourceLocation.fromNamespaceAndPath("frosteye","weave"));
 static final ResourceLocation SNARE=ResourceLocation.fromNamespaceAndPath("frosteye","binding");
 record Snare(ServerPlayer owner,long until,double slow){}
 static final Map<LivingEntity,Snare> roots=new HashMap<>();
 static final Map<LivingEntity,Shield> shields=new HashMap<>();
 static final class Shield {
  final Magic m;final long until;final int spell;final float factor;float hp;
  LivingEntity well;int charges;
  void syncBuds(){
   if(spell!=51)return;
   Vec3 v=Omen.middle(m.p);
   Omen.emit(m.p,m.p,51,Omen.MARK,charges,(int)Math.max(1,Math.min(until,m.springUntil)-m.now()),v,v);
  }
  Shield(Magic m,int id,long t,float hp,float factor){this.m=m;this.spell=id;this.until=t;this.hp=hp;this.factor=factor;}
 }
 static Shield shield(Magic m,LivingEntity x,int id,int ticks,float hp,float factor){
  var s=new Shield(m,id,m.now()+ticks,hp,factor);shields.put(x,s);Omen.aura(m.p,x,id,(int)hp,ticks);return s;
 }
 static boolean shielded(LivingEntity x){var s=shields.get(x);return s!=null&&s.hp>0&&s.until>x.level().getGameTime();}
 static boolean scripted(LivingEntity x){
  return x.getTags().contains("fw_protected_slow")||x.getPersistentData().getLong("fwArenaSlowUntil")>x.level().getGameTime()||Melee.dungeonBoss(x);
 }
 static boolean slow(Magic m,LivingEntity x,double amount,int ticks){
  long t=m.now();
  if(!Aim.enemy(m.p,x)||Crush.fixed(x)||x.getPersistentData().getLong("fwArcaneControl")>t||x.getTags().contains("fw_control_immune"))return false;
  var a=x.getAttribute(Attributes.MOVEMENT_SPEED);if(a==null)return false;
  a.removeModifier(SNARE);a.addTransientModifier(new AttributeModifier(SNARE,-amount,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
  roots.put(x,new Snare(m.p,t+ticks,amount));x.getPersistentData().putLong("fwArcaneControl",t+160);
  if(amount>=1){x.setDeltaMovement(x.getDeltaMovement().multiply(0,1,0));x.hurtMarked=true;}
  return true;
 }
 static void free(LivingEntity x){
  var a=x.getAttribute(Attributes.MOVEMENT_SPEED);if(a!=null)a.removeModifier(SNARE);
 }
 static void release(ServerPlayer p,LivingEntity x){
  var s=roots.get(x);if(s!=null&&s.owner==p){free(x);roots.remove(x);}
 }
 static void clear(ServerPlayer p){
  shields.entrySet().removeIf(q->q.getValue().m.p==p||q.getKey()==p);
  roots.entrySet().removeIf(q->{if(q.getValue().owner==p||q.getKey()==p){free(q.getKey());return true;}return false;});
 }
 static void reset(){roots.clear();shields.clear();}
 @SubscribeEvent public static void tick(ServerTickEvent.Post e){
  roots.entrySet().removeIf(q->{
   var x=q.getKey();var s=q.getValue();if(!Aim.live(s.owner,x)||s.until<=x.level().getGameTime()){free(x);return true;}
   if(s.slow>=1&&x.getDeltaMovement().horizontalDistanceSqr()>.001)x.setDeltaMovement(x.getDeltaMovement().multiply(0,1,0));
   return false;
  });
  shields.entrySet().removeIf(q->{
   var s=q.getValue();
   if(s.charges>0&&(s.well!=s.m.spring||s.m.springUntil<=s.m.now())){s.charges=0;s.syncBuds();}
   return s.until<=s.m.now()||!Aim.friend(s.m.p,q.getKey());
  });
 }
 static final class SpellHit extends DamageSource {
  final int spell;final boolean residue;
  SpellHit(Magic m,int spell){this(m,spell,false);}
  SpellHit(Magic m,int spell,boolean residue){super(m.level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(KEY),m.p,m.p);this.spell=spell;this.residue=residue;}
 }
 static float damage(Magic m,LivingEntity x,int id,double hp){return damage(m,x,id,hp,false);}
 static float damage(Magic m,LivingEntity x,int id,double hp,boolean residue){
  if(hp<=0||!Aim.enemy(m.p,x)||m.p.isRemoved()||!m.p.isAlive())return 0;
  if(id==41||id==44||id==45)hp*=Trail.iceFactor(x);
  if((id==58||id==59||id==62||id==63||id==156)&&(x.fireImmune()||x.hasEffect(MobEffects.FIRE_RESISTANCE)))return 0;
  float before=x.getHealth();float absorb=x.getAbsorptionAmount();int grace=x.invulnerableTime;
  boolean landed=x.hurt(new SpellHit(m,id,residue),(float)hp);
  // A small periodic tick must not create free immunity against the next sword swing.
  if(x.invulnerableTime>grace&&x.invulnerableTime<=20)x.invulnerableTime=grace;
  if(!landed)return 0;
  return Math.max(0,Math.min((float)hp,before-x.getHealth()+absorb-x.getAbsorptionAmount()));
 }
 static void scan(Magic m){
  if(m.r(54)<1&&m.r(72)<1)return;
  var p=m.p;var x=Aim.pick(p,14,false,.13);
  if(x==null)x=Aim.pick(p,10,true,.18);
  if(x==null||x.isInvisibleTo(p))return;
  if(m.r(72)>0&&x.hasEffect(MobEffects.POISON)&&Aim.friend(p,x))Omen.local(p,x,72,Omen.INFO,0,x.getEffect(MobEffects.POISON).getDuration()&65535,x.position());
  if(m.r(54)==0)return;
  long now=m.now(),ice=0,fire=0,hex=0;
  // At most one private update per visible school, even in a raid.
  for(var source:Magic.active.values()){
   if(source.level!=m.level)continue;
   ice=Math.max(ice,source.crack(x)-now);
   var b=source.flames.get(x);if(b!=null)fire=Math.max(fire,b.next-now+20L*(b.remaining-1));
   if(source.sealed(x))hex=Math.max(hex,source.sealUntil-now);
  }
  if(ice>0)Omen.local(p,x,41,Omen.INFO,0,(int)ice,x.position());
  if(fire>0)Omen.local(p,x,58,Omen.INFO,0,(int)fire,x.position());
  if(hex>0)Omen.local(p,x,64,Omen.INFO,0,(int)hex,x.position());
 }
 static boolean bolt(DamageSource s){
  return s.getDirectEntity() instanceof Projectile||s.is(net.minecraft.tags.DamageTypeTags.IS_PROJECTILE)||s instanceof SpellHit h&&!h.residue&&(h.spell==41||h.spell==58);
 }
 @SubscribeEvent(priority=EventPriority.HIGH) public static void mist(LivingIncomingDamageEvent e){
  if(!(e.getEntity() instanceof ServerPlayer p)||e.getAmount()<=0)return;
  var m=Magic.active.get(p);if(m==null||m.mist==null||m.mist!=e.getSource().getEntity()||m.mistUntil<=m.now()||!bolt(e.getSource()))return;
  m.mist=null;m.mistUntil=0;e.setCanceled(true);Omen.stop(p,p,58);Omen.pulse(p,58,3,Omen.middle(p));
 }
 // Charge only the primary, accepted physical strike, after vanilla shield and armour reductions.
 static float blade(ServerPlayer p,LivingEntity x,float hp){
  var melee=Melee.state(p);long t=Melee.now(p);
  if(!northatlas.AtlasPoints.canUse(p)||melee.special||melee.ordinary!=x.getId()||melee.last!=t||!Aim.enemy(p,x)||!Melee.sword(p.getMainHandItem())||!Aim.sees(p,x,3))return hp;
  int skill=Loadout.get(p,3);
  if(skill==Chapters.SEVER||skill==Chapters.RETURN)return Oaths.melee(p,x,hp,skill);
  int dedication=Relics.dedication(p.getMainHandItem());
  if(skill==48&&!Pilgrimage.primed(p,x)){Pilgrimage.physical(p,x,false);return hp;}
  if(skill!=48||Magic.of(p).left(48)>0)Pilgrimage.physical(p,x,false);
  if(!Arcana.attack(skill)&&dedication==0&&rank(p,48)<1)return hp;
  var m=Magic.of(p);
  if(dedication!=0&&m.r(152)>0){
   // Keep the first strike physical when both skills are bound. A second ordinary
   // attack still uses the rune if the player chooses to skip the finisher.
   boolean prepareEcho=skill==48&&!m.bladeReady(x)&&Chapters.has(p,Chapters.ECHO)
       &&Mastery.assigned(p,152)&&m.left(152)<=0&&m.mana()>=m.price(152)+m.price(48);
   m.bladeTarget=x;m.bladeSlot=p.getInventory().selected;m.bladeUntil=t+60;m.blade=p.getMainHandItem();
   Omen.local(p,x,152,Omen.IMPRINT,dedication,60,Omen.middle(x));
   if(prepareEcho)return hp;
  }
  if(!Arcana.attack(skill)||m.r(skill)<1||m.cast!=null||m.work!=null||m.left(skill)>0||m.mana()<m.price(skill)||skill==66&&!m.sealed(x))return hp;
  m.pay(skill);int r=m.r(skill);
  switch(skill){
   case 42 -> {slow(m,x,r==1?.10:.15,Trail.chilled(x,r==1?12:16));Weave.crack(m,x);}
   case 48 -> {hp*=r==1?1.10f:1.15f;HighMagic.answer(m,x);}
   case 60 -> Weave.burn(m,x,1+r);
   case 66 -> hp*=r==1?1.15f:1.25f;
  }
  Omen.emit(p,x,skill,Omen.RELEASE,r,9,p.getEyePosition(),Omen.middle(x));Omen.impact(p,x,skill,r);
  if(skill==48)Pilgrimage.physical(p,x,true);Pilgrimage.strike(m,skill,x);return hp;
 }

 @SubscribeEvent(priority=EventPriority.LOWEST) public static void before(LivingDamageEvent.Pre e){
  LivingEntity x=e.getEntity();if(x.level().isClientSide()||e.getNewDamage()<=0)return;
  DamageSource src=e.getSource();float hp=e.getNewDamage();
  if(src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)||src.is(DamageTypes.FELL_OUT_OF_WORLD))return;
  if(src.is(DamageTypes.PLAYER_ATTACK)&&src.getDirectEntity() instanceof ServerPlayer player)hp=blade(player,x,hp);
  if(src.getEntity() instanceof LivingEntity attacker){
   float reduction=0;
   for(var book:Magic.active.values()){
    long t=book.now();
    if(book.weakness.getOrDefault(attacker,0L)>t)reduction=Math.max(reduction,.2f);
    if(book.chill==attacker&&book.chillUntil>t){
     book.chill=null;reduction=.4f;Omen.stop(book.p,attacker,41);
    }
   }
   hp*=1-reduction;
  }
  var sh=shields.get(x);
  boolean protectedByShield=sh!=null&&shielded(x)&&Aim.friend(sh.m.p,x);
  var user=x instanceof ServerPlayer q?Magic.active.get(q):null;
  if(user!=null){
   var p=user.p;long t=user.now();hp=HighMagic.ward(p,src,hp);
   float scalar=0;
   if(user.swapUntil>t){scalar=user.r(55)>1?.4f:.25f;user.swapUntil=0;Omen.stop(p,p,55);}
   if(user.veilUntil>t){
    user.veilUntil=0;scalar=Math.max(scalar,user.r(68)>1?.5f:.35f);Omen.stop(p,p,68);
    if(src.getEntity() instanceof LivingEntity attacker&&Aim.enemy(p,attacker))Weave.hex(user,attacker);
   }
   if(scalar>0)hp*=1-scalar;
   else if(user.keeper!=null&&(!protectedByShield||user.keeper.covered(hp)>Math.min(hp*sh.factor,sh.hp))){
    // The bear spends its cover only on a hit where it is the better shield.
    float before=hp;hp=user.keeper.intercept(hp);
    if(before>hp)protectedByShield=false;
   }
   if(user.guard!=null&&user.guard.protects(src.getEntity())){
    Summons.grave(user,Math.min(user.guard.getHealth(),hp));hp-=Math.min(user.guard.getHealth(),hp);Omen.impact(p,user.guard,157,2);user.guard.discard();user.guard=null;
   }
  }
  if(hp>0){float prior=hp;hp=Summons.take(x,hp,protectedByShield?Math.min(hp*sh.factor,sh.hp):0);if(hp<prior)protectedByShield=false;}
  if(hp>0&&protectedByShield){
   float taken=Math.min(hp*sh.factor,sh.hp);hp-=taken;sh.hp-=taken;
   if(taken>0){
    if(sh.spell==158&&sh.m.p==x)HighMagic.wing(sh.m,sh.hp<=0);
    Omen.impact(sh.m.p,x,sh.spell,2);
    if(sh.charges>0&&sh.well==sh.m.spring&&sh.well!=null&&sh.m.springUntil>sh.m.now()){
     sh.charges--;sh.syncBuds();Weave.heal(sh.m,sh.well,1);Omen.impact(sh.m.p,sh.well,71,2);
    }
   }
   if(sh.hp<=0){shields.remove(x);Omen.stop(sh.m.p,x,sh.spell);}
  }
  if(hp>0&&x instanceof ServerPlayer player&&src instanceof SpellHit spell&&Relics.resists(player,spell.spell))hp*=.9f;
  if(hp>0&&x instanceof ServerPlayer player)hp=DefenseDamage.reduce(player,src,hp);
  hp=Oaths.mitigate(x,src,hp);
  if(hp>0){
   var star=Magic.starOn(x);
   if(star!=null&&Relics.connected(star)){
    float share=Math.min(Math.min(hp*.5f,4-star.debt),star.p.getHealth()-1);
    if(share>0){
     HighMagic.wing(star,false);hp-=share;star.debt+=share;star.p.setHealth(star.p.getHealth()-share);star.combat();
     Omen.emit(star.p,x,158,Omen.LINK,1,13,Omen.middle(x),Omen.middle(star.p));
    }
   }
  }
  e.setNewDamage(Math.max(hp,0));
 }
 @SubscribeEvent public static void after(LivingDamageEvent.Post e){
  if(e.getEntity().level().isClientSide())return;
  if(e.getEntity() instanceof ServerPlayer defender)DefenseDamage.after(defender,e.getSource(),e.getNewDamage());
  if(e.getNewDamage()<=0)return;
  if(e.getEntity() instanceof ServerPlayer p){
   var m=Magic.active.get(p);if(m!=null)m.hit(e.getNewDamage());else remember(p);
  }
  if(e.getSource().getEntity() instanceof ServerPlayer p)remember(p);
 }
 static void remember(ServerPlayer p){var t=Melee.now(p);var d=Codex.data(p);d.putLong("combat",t+160);d.putLong("rest",t+600);}
}
