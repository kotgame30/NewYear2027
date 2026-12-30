package fw.aware;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.*;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import northatlas.AtlasPoints;
import static northatlas.ArcherySkills.*;

/** Bow actions bridge the server Atlas wallet to an actual release. The key
 * readies a technique. Only a successful shot spends the shared stamina. */
@EventBusSubscriber(modid="frosteye")
public final class Archery {
    private Archery(){}
    static final int[] ACTIVE={PIERCE,RAPID,FAN,LURE,WIRE,RAIN};
    static final ResourceLocation FOOTING=ResourceLocation.fromNamespaceAndPath("frosteye","bow_footing");
    static final Map<ServerPlayer,State> active=new IdentityHashMap<>();
    static final class State {
        int ranks,lastSent=-1,mode,left,slot;
        long expires;
        boolean paid;
        InteractionHand hand;
        ItemStack bow=ItemStack.EMPTY;
        Hunt.Post first;
        int wireShot;
        Release release;
        void sync(ServerPlayer p){
            lastSent=ranks;
            BowSignal.state(p,ranks,mode,left);
        }
        void clear(ServerPlayer p){
            if(first!=null)Hunt.drop(p,first);
            mode=left=wireShot=0;first=null;bow=ItemStack.EMPTY;hand=null;release=null;paid=false;sync(p);
        }
        void cancel(ServerPlayer p){
            // A boosted draw cannot be kept as a free, full-power normal shot.
            if(mode==RAPID&&p.isUsingItem()&&p.getUseItem()==bow){
                p.stopUsingItem();walk(p,0);
            }
            clear(p);
        }
        boolean same(ServerPlayer p){
            return mode!=0&&p.getItemInHand(hand)==bow&&!bow.isEmpty()
                    &&(hand==InteractionHand.OFF_HAND||slot==p.getInventory().selected)
                    &&expires>Melee.now(p);
        }
    }
    record Release(long tick,int mode,int count,int ammoBefore,ItemStack ammo,ItemStack bow,int charge){}
    static State state(ServerPlayer p){return active.computeIfAbsent(p,k->new State());}
    static boolean active(int i){
        return i==PIERCE||i==RAPID||i==FAN||i==LURE||i==WIRE||i==RAIN;
    }
    static boolean preparing(ServerPlayer p){var s=active.get(p);return NorthernBow.aiming.containsKey(p)||s!=null&&s.mode!=0;}
    static boolean learn(ServerPlayer p,int id,int expected){
  if(id==RAIN&&!SeasonProgress.canStudy(p,id))return false;
        if(!managed(id))return false;
        if(!northatlas.ArcherySkills.learn(p,id,expected,id==RAIN&&Codex.known(p,id),id==RAIN?Codex.invested(p,Codex.read(p)):0))return false;
        State s=state(p);s.ranks=mask(p);s.sync(p);
        if(id==RAIN)p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.42f,1.3f);
        return true;
    }
    static int cooldown(int id){
        return 20*switch(id){
            case PIERCE->14;case POINT_BLANK->6;case RAPID->15;case FAN->18;
            case LURE,PIN->12;case WIRE->25;case RAIN->60;default->0;
        };
    }
    static int cost(int id,int rank){
        return switch(id){case PIERCE->24;case RAPID->22;case FAN->28;case LURE->10;case WIRE->20;case RAIN->rank>=2?35:45;default->0;};
    }
    static long until(ServerPlayer p,int id){return Alchemy.state(p).getLong("cooldown."+key(id));}
    static int timer(ServerPlayer p,int id,long t){return SteelTimers.pack(id,cooldown(id),until(p,id)-t);}
    static void start(ServerPlayer p,int id){
        Alchemy.state(p).putLong("cooldown."+key(id),Melee.now(p)+cooldown(id));
        Melee.state(p).clockChanged=true;
    }
    static void pay(ServerPlayer p,int id){
        start(p,id);Melee.energy(p,Melee.energy(p)-cost(id,owned(p,id)));
    }
    static boolean busy(ServerPlayer p){
        var m=Melee.state(p);
        return Mastery.busy(p)||ArrowRain.raising(p)||m.busy()||m.stepEnd>Melee.now(p)||p.isSleeping()||p.isPassenger()
            ||p.isUsingItem()&&!bow(p.getUseItem())||Defense.acting(p)||Magic.busy(p)||Stealth.occupied(p)
            ||p.getPersistentData().getLong("fwMeleeLock")>Melee.now(p);
    }
    static boolean funded(ServerPlayer p,int id){
        long left=until(p,id)-Melee.now(p);
        if(left>0){Cloak.msg(p,"До готовности "+String.format(Locale.ROOT,"%.1f",left/20.)+" с");return false;}
        int need=cost(id,owned(p,id));
        if(Melee.energy(p)<need){Cloak.msg(p,"Нужно выносливости · "+need);return false;}
        return true;
    }
    static boolean bow(ItemStack stack){return !stack.isEmpty()&&stack.getItem() instanceof BowItem;}
    static InteractionHand hand(ServerPlayer p){
        if(bow(p.getUseItem()))return p.getUsedItemHand();
        return bow(p.getMainHandItem())?InteractionHand.MAIN_HAND:bow(p.getOffhandItem())?InteractionHand.OFF_HAND:null;
    }
    static int fanCount(int rank){return rank>=2?5:3;}
    static int count(ServerPlayer p,ItemStack arrow){
        if(p.hasInfiniteMaterials())return 64;
        int n=0;
        var inv=p.getInventory();
        for(int i=0;i<inv.getContainerSize();i++)if(ItemStack.isSameItemSameComponents(arrow,inv.getItem(i)))n+=inv.getItem(i).getCount();
        return n;
    }
    static boolean ammunition(ServerPlayer p,ItemStack ammo,int n){
        if(!(ammo.getItem() instanceof ArrowItem)){Cloak.msg(p,"Нужна стрела");return false;}
        if(n>1&&count(p,ammo)<n){Cloak.msg(p,"Веер · нужны одинаковые стрелы × "+n);return false;}
        return true;
    }
    static boolean cast(ServerPlayer p,int id){
        if(!active(id)||!p.getServer().isSameThread()||!Defense.valid(p)||p.containerMenu!=p.inventoryMenu||!Defense.assigned(p,id))return false;
        State s=state(p);
        if(s.mode!=0&&!s.same(p))s.cancel(p);
        if(s.mode==id){s.cancel(p);Cloak.msg(p,"Выстрел отменён");return true;}
        if(s.mode!=0){Cloak.msg(p,"Завершите выстрел или уберите лук");return false;}
        var hand=hand(p);
        if(hand==null){Cloak.msg(p,"Возьмите лук");return false;}
        if(busy(p)||id==RAIN&&p.isUsingItem()){Cloak.msg(p,"Сначала завершите действие");return false;}
        if(!funded(p,id))return false;
        ItemStack bow=p.getItemInHand(hand);
        int n=id==FAN?fanCount(owned(p,id)):1;
        if(!ammunition(p,p.getProjectile(bow),n))return false;
        if(id==RAIN)return NorthernBow.begin(p,hand,bow);
        s.ranks=mask(p);s.mode=id;s.left=switch(id){case RAPID->3;case WIRE->2;default->n;};
        s.slot=p.getInventory().selected;s.bow=bow;s.hand=hand;s.expires=Melee.now(p)+300;
        s.sync(p);
        BowSignal.fx(p.serverLevel(),BowSignal.PREPARE,p.getId(),id,hand.ordinal(),p.getEyePosition(),p.getLookAngle());
        p.playNotifySound(SoundEvents.CROSSBOW_LOADING_START.value(),SoundSource.PLAYERS,.43f,id==LURE?1.8f:1.28f);
        return true;
    }
    // A real use tick advances the vanilla charge counter on both sides.
    // Infer the next step from the current counter so no partial progress leaks between draws.
    static int advance(int elapsed,int rank,boolean rapid){
        if(elapsed<0||elapsed>=20)return 1;
        int speed=(100+switch(rank){case 1->8;case 2->15;case 3->20;default->0;})*(rapid?2:1);
        int tick=((elapsed+1)*100+speed-1)/speed;
        return Math.max(1,Math.min(20,tick*speed/100)-elapsed);
    }
    static void accelerate(LivingEntityUseItemEvent.Tick e,int bits,int mode){
        int elapsed=e.getItem().getUseDuration(e.getEntity())-e.getDuration();
        e.setDuration(e.getDuration()+1-advance(elapsed,decode(bits,DRAW),mode==RAPID));
    }
    static void walk(ServerPlayer p,int rank){
        var a=p.getAttribute(Attributes.MOVEMENT_SPEED);if(a==null)return;
        var m=a.getModifier(FOOTING);
        if(rank<=0){if(m!=null)a.removeModifier(FOOTING);return;}
        if(m==null||Math.abs(m.amount()-.15*rank)>1.e-6){
            if(m!=null)a.removeModifier(FOOTING);
            a.addTransientModifier(new AttributeModifier(FOOTING,.15*rank,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void began(LivingEntityUseItemEvent.Start e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!bow(e.getItem())||!AtlasPoints.canUse(p))return;
        int bits=mask(p);if(bits==0&&!NightBow.equipped(p)&&NorthArms.wield(p)!=20)return;
        var s=state(p);s.ranks=bits;
        var hand=p.getMainHandItem()==e.getItem()?InteractionHand.MAIN_HAND:InteractionHand.OFF_HAND;
        int flags=hand.ordinal()|(decode(bits,DRAW)<<1)|(s.mode==FAN?fanCount(decode(bits,FAN))<<4:0);
        BowSignal.fx(p.serverLevel(),BowSignal.DRAWING,p.getId(),s.mode,flags,p.getEyePosition(),p.getLookAngle());
    }
    @SubscribeEvent public static void using(LivingEntityUseItemEvent.Tick e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!bow(e.getItem())||!AtlasPoints.canUse(p))return;
        var s=active.get(p);int bits=s==null?mask(p):s.ranks;
        if(bits==0)return;
        accelerate(e,bits,s!=null&&s.mode!=0&&s.same(p)&&e.getItem()==s.bow?s.mode:0);
        walk(p,decode(bits,STEP));
    }
    @SubscribeEvent public static void stop(LivingEntityUseItemEvent.Stop e){
        if(e.getEntity() instanceof ServerPlayer p&&bow(e.getItem()))walk(p,0);
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void loose(ArrowLooseEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!bow(e.getBow())||!e.hasAmmo()||e.getCharge()<0||BowItem.getPowerForTime(e.getCharge())<.1f)return;
        var s=active.get(p);
        if(s==null||s.ranks==0&&!NightBow.equipped(p)&&NorthArms.wield(p)!=20||!Defense.valid(p))return;
        s.release=null;
        if(s.mode!=0&&(!s.same(p)||s.bow!=e.getBow()||!Defense.assigned(p,s.mode))){
            boolean accelerated=s.mode==RAPID;
            s.clear(p);
            if(accelerated){e.setCanceled(true);return;}
        }
        int mode=s.mode;
        if(mode!=0&&(busy(p)||!s.paid&&!funded(p,mode))){e.setCanceled(true);s.clear(p);return;}
        if(mode==PIERCE&&e.getCharge()<20){
            Cloak.msg(p,"Натяните тетиву до упора");e.setCanceled(true);return;
        }
        if(mode==WIRE&&s.wireShot!=0){Cloak.msg(p,"Дождитесь первой стрелы");e.setCanceled(true);return;}
        int n=mode==FAN?fanCount(decode(s.ranks,FAN)):1;
        var ammo=p.getProjectile(e.getBow());
        if(mode!=0&&!ammunition(p,ammo,n)){e.setCanceled(true);s.clear(p);return;}
        s.release=new Release(Melee.now(p),mode,n,n>1?count(p,ammo):0,ammo.copyWithCount(1),e.getBow(),e.getCharge());
    }
    /** The release token is consumed by the first real bow projectile, never by
     * skeleton arrows, dispenser arrows, a crossbow volley or a cancelled loose event. */
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void launched(EntityJoinLevelEvent e){
        if(e.getLevel().isClientSide||e.loadedFromDisk()||!(e.getEntity() instanceof AbstractArrow arrow)
            ||!(arrow.getOwner() instanceof ServerPlayer p))return;
        var s=active.get(p);
        if(s==null||s.release==null||s.release.tick!=Melee.now(p)||arrow.getWeaponItem()==null||!bow(arrow.getWeaponItem()))return;
        Release r=s.release;s.release=null;
        if(r.mode!=0&&!s.paid){pay(p,r.mode);s.paid=true;}
        boolean full=r.charge>=20;
        // A fully drawn, sighted shot uses the same launch vector as the local guide.
        if(full&&decode(s.ranks,ARC)>0||r.mode==FAN)arrow.shootFromRotation(p,p.getXRot(),p.getYRot(),0,BowItem.getPowerForTime(r.charge)*3,0);
        var group=new ArrowFlight.Shot(p,s.ranks,r.mode,arrow.position(),full);
        NightBow.launch(p,group,r);
        ArrowFlight.attach(p,group,arrow,0);
        SteelShot.stars(p,r,group,arrow);
        if(r.mode==FAN)fan(p,r,arrow,group);
        if(r.mode==WIRE){
            // The first wall must be hit before the second arrow may be released.
            s.wireShot=arrow.getId();
            if(s.first==null)s.expires=Melee.now(p)+160;
            else {s.left=0;s.sync(p);}
        }else if(r.mode==RAPID&&--s.left>0){
            s.expires=Melee.now(p)+200;s.sync(p);
        }else if(r.mode!=0)s.clear(p);
        BowSignal.fx(p.serverLevel(),BowSignal.LOOSE,p.getId(),r.mode,
                (full?2:0)|p.getUsedItemHand().ordinal(),arrow.position(),arrow.getDeltaMovement());
    }
    static void fan(ServerPlayer p,Release r,AbstractArrow primary,ArrowFlight.Shot group){
        // Vanilla has already drawn the centre arrow. Debit only the missing
        // balance, even across stacks, including a free Infinity centre shot.
        if(!p.hasInfiniteMaterials()){
            int need=Math.max(0,r.count-(r.ammoBefore-count(p,r.ammo)));
            var inv=p.getInventory();
            for(int i=0;i<inv.getContainerSize()&&need>0;i++){
                var a=inv.getItem(i);if(!ItemStack.isSameItemSameComponents(a,r.ammo))continue;
                int take=Math.min(a.getCount(),need);a.shrink(take);need-=take;
            }
            inv.setChanged();primary.pickup=AbstractArrow.Pickup.ALLOWED;
        }
        int side=r.count/2;
        for(int k=-side;k<=side;k++){
            if(k==0)continue;
            var stack=r.ammo.copy();
            var a=((ArrowItem)stack.getItem()).createArrow(p.level(),stack,p,r.bow);
            a=((BowItem)r.bow.getItem()).customArrow(a,stack,r.bow);
            a.pickup=p.hasInfiniteMaterials()?AbstractArrow.Pickup.CREATIVE_ONLY:AbstractArrow.Pickup.ALLOWED;
            a.setCritArrow(primary.isCritArrow());
            a.shootFromRotation(p,p.getXRot(),p.getYRot()+k*8f,0,BowItem.getPowerForTime(r.charge)*3,0);
            if(p.serverLevel().addFreshEntity(a))ArrowFlight.attach(p,group,a,k);
        }
        Defense.sound(p,SoundEvents.CROSSBOW_SHOOT,.62f,.93f);
    }
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.connection==null||p.isFakePlayer())return;
        int bits=p.isAlive()&&!p.isSpectator()&&AtlasPoints.canUse(p)?mask(p):0;
        if(bits==0&&(!NightBow.equipped(p)&&NorthArms.wield(p)!=20||!Defense.valid(p))){if(active.containsKey(p))forget(p);return;}
        State s=state(p);s.ranks=bits;
        if(s.lastSent!=bits)s.sync(p);
        if(!bow(p.getUseItem())||decode(bits,STEP)==0)walk(p,0);
        if(s.release!=null&&s.release.tick<Melee.now(p))s.release=null;
        if(s.mode!=0&&(!s.same(p)||!Defense.assigned(p,s.mode)||s.first!=null&&!Hunt.supported(p.serverLevel(),s.first))){
            if(s.mode==WIRE&&s.first!=null)Cloak.msg(p,"Растяжка снята");
            s.cancel(p);
        }
    }
    static void forget(ServerPlayer p){
        var s=active.remove(p);if(s!=null){s.ranks=0;s.cancel(p);}
        walk(p,0);Hunt.forget(p);ArrowRain.forget(p);ArrowFlight.forget(p);
    }
    @SubscribeEvent public static void leave(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent public static void change(PlayerEvent.PlayerChangedDimensionEvent e){if(e.getEntity() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent public static void clone(PlayerEvent.Clone e){if(e.getOriginal() instanceof ServerPlayer p)forget(p);}
    @SubscribeEvent public static void end(ServerStoppedEvent e){active.clear();Hunt.reset();ArrowRain.reset();ArrowFlight.flying.clear();}
}
