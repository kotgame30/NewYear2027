package fw.aware;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.inventory.*;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.*;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;
import static fw.aware.Alchemy.*;
import net.minecraft.world.entity.projectile.Snowball;
import net.minecraft.world.phys.*;
public class Elixir extends Item {
 final int id;
 Elixir(int i){super(new Item.Properties().stacksTo(8));id=i;}
 @Override public Component getName(ItemStack s){return Component.literal(recipes[id].name());}
 @Override public UseAnim getUseAnimation(ItemStack s){return id<8?UseAnim.DRINK:UseAnim.NONE;}
 @Override public int getUseDuration(ItemStack s,LivingEntity u){return Infusion.oil(id)?Infusion.TIME:24;}
 @Override public void onUseTick(Level level,LivingEntity user,ItemStack s,int remaining){
  if(Infusion.oil(id)&&user instanceof ServerPlayer p)Infusion.pour(p,s,remaining);
 }
 static long time(Entity p){return p.level().getGameTime();}
 static int load(ServerPlayer p){var d=state(p);return (int)Math.max(0,d.getInt("load")-Math.max(0,time(p)-d.getLong("loadAt"))/20);}
 static void addLoad(ServerPlayer p,int n){
  int value=Math.min(100,load(p)+(int)Math.ceil(n*(1-.2*r(p,5))));
  state(p).putInt("load",value);state(p).putLong("loadAt",time(p));
  if(value>=75){effect(p,MobEffects.WEAKNESS,180,0);effect(p,MobEffects.MOVEMENT_SLOWDOWN,120,0);}
  Cloak.msg(p,"Нагрузка · "+value+"/100"+(value>=75?" · Перегрузка":""));
 }
 static void effect(LivingEntity x,Holder<MobEffect> fx,int ticks,int strength){x.addEffect(new MobEffectInstance(fx,ticks,strength));}
 static int scaled(int n,int q){return Math.round(n*(1+.15f*q));}
 static void consume(ServerPlayer p,ItemStack s,boolean glass){if(!p.isCreative()){s.shrink(1);if(glass)p.getInventory().placeItemBackInInventory(Items.GLASS_BOTTLE.getDefaultInstance());}}
 static boolean apply(ServerPlayer p,int i,CompoundTag d){
  long t=time(p);var st=state(p);int q=d.getInt("quality"),amount=scaled(35+d.getInt("boost")*10,q);
  switch(i){
   case 0-> {st.putLong("warm",t+scaled(1200,q));p.setTicksFrozen(0);}
   case 1-> {int n=Smoke.energy(p,t);if(n>=100)return false;p.getPersistentData().putInt("fwSmokeEnergy",Math.min(100,n+amount));p.getPersistentData().putLong("fwSmokeAt",t);}
   case 2-> {if(Vitals.mana(p)>=100)return false;Vitals.setMana(p,Vitals.mana(p)+amount);}
   case 3-> {if(p.getHealth()>=p.getMaxHealth()&&p.getPersistentData().getLong("fwBleed")<=t||st.getLong("care")>t)return false;heal(p,scaled(4,q));}
   case 4-> {if(Cloak.heavy(p)||p.getPersistentData().getLong("fwVeilUntil")>t||Cloak.active.containsKey(p))return false;
    int len=scaled(120,q);Cloak.active.put(p,t+len);Cloak.cooldown(p,t,1500);Cloak.signal(p,len);}
   case 5->st.putLong("stone",t+scaled(400,q));
   case 6->{int len=scaled(1200,q);effect(p,MobEffects.NIGHT_VISION,len,0);st.putLong("hunter",t+len);st.putLong("hunterStart",t);p.addTag("fw_hunter");}
   case 7->{boolean cured=p.removeEffect(MobEffects.POISON);if(d.getInt("power")>=2)cured|=p.removeEffect(MobEffects.WEAKNESS);if(!cured)return false;st.putLong("clean",t+scaled(60,q));}
   default->{return false;}
  }return true;
 }
 @Override public ItemStack finishUsingItem(ItemStack s,Level level,LivingEntity e){
  if(e instanceof ServerPlayer p&&Infusion.oil(id))Infusion.finish(p,s);
  if(e instanceof ServerPlayer p&&id<8){
   var d=data(s);int second=d.getInt("second")-1;
   boolean first=apply(p,id,d);d.putInt("power",d.getInt("secondaryRank"));boolean extra=second>=0&&second<8&&second!=id&&apply(p,second,d);
   if(first||extra){int load=Transmute.loadFor(s);consume(p,s,true);addLoad(p,load);
    if(first&&id!=3)Reactions.flash(p,id,false);if(extra&&second!=3)Reactions.flash(p,second,false);
   }else Cloak.msg(p,"Нет эффекта · бутылка сохранена");
  }return s;
 }
 @Override public InteractionResultHolder<ItemStack> use(Level l,Player user,InteractionHand hand){
  ItemStack s=user.getItemInHand(hand);
  if(id<8){user.startUsingItem(hand);return InteractionResultHolder.consume(s);}
  if(Infusion.oil(id))return Infusion.start(user,hand);
  if(user instanceof ServerPlayer p){
    if(state(p).getLong("throw")>time(p))return InteractionResultHolder.fail(s);
    var ball=new Snowball(l,p);ball.setItem(s.copyWithCount(1));ball.shootFromRotation(p,p.getXRot(),p.getYRot(),0,1.15f,.45f);
    if(!l.addFreshEntity(ball))return InteractionResultHolder.fail(s);
    state(p).putLong("throw",time(p)+60);
    net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Reactions.Burst(p.position(),id,hand==InteractionHand.OFF_HAND?1:0,12,p.getId()));
    for(int k=12;k<16;k++)p.getCooldowns().addCooldown(items.get(k).get(),60);
    consume(p,s,false);Cloak.stop(p);
    l.playSound(null,p.blockPosition(),SoundEvents.SPLASH_POTION_THROW,SoundSource.PLAYERS,.6f,1);
  }return InteractionResultHolder.sidedSuccess(s,l.isClientSide);
 }
 static void heal(ServerPlayer p,int hp){p.getPersistentData().remove("fwBleed");p.getPersistentData().remove("fwBleedAt");p.heal(hp);state(p).putLong("care",time(p)+200);
  Reactions.flash(p,3,false);}
 static boolean help(ServerPlayer p,ServerPlayer to,ItemStack s,boolean emergency){
  if(data(s).getInt("second")!=0||Alchemy.id(s)!=3||!to.isAlive()||to.isSpectator()||p.distanceTo(to)>3||!p.hasLineOfSight(to)||p!=to&&!Aim.allied(p,to)||state(to).getLong("care")>time(p)||to.getHealth()>=to.getMaxHealth()&&to.getPersistentData().getLong("fwBleed")<=time(p))return false;
  if(emergency){
   int en=Smoke.energy(p,time(p));if(r(p,9)==0||state(p).getLong("aid")>time(p)||en<25)return false;
   state(p).putLong("aid",time(p)+900);p.getPersistentData().putInt("fwSmokeEnergy",en-25);p.getPersistentData().putLong("fwSmokeAt",time(p));
  }else if(r(p,6)==0)return false;
  heal(to,emergency||r(p,6)==2?6:4);Trials11.medic(p,to,3);consume(p,s,true);return true;
 }
 static void aid(ServerPlayer p){
  if(!p.isAlive()||p.isSpectator())return;
  int i=find(p,s->Alchemy.id(s)==3&&data(s).getInt("second")==0);var v=p.getLookAngle().scale(3);
  var hit=net.minecraft.world.entity.projectile.ProjectileUtil.getEntityHitResult(p.level(),p,p.getEyePosition(),p.getEyePosition().add(v),p.getBoundingBox().expandTowards(v).inflate(1),x->x instanceof ServerPlayer&&x!=p,.05f);
  if(i<0||!help(p,hit==null?p:(ServerPlayer)hit.getEntity(),p.getInventory().getItem(i),true))Cloak.msg(p,"Нужен бальзам, раненая цель и 25 выносливости · откат 45 с");
 }
}
