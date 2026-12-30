package fw.aware;

import com.tacz.guns.api.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.api.item.*;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.entity.shooter.ShooterDataHolder;
import io.netty.buffer.ByteBuf;
import java.util.*;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.*;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.*;
import net.neoforged.neoforge.network.PacketDistributor;
import northatlas.AtlasPoints;
import static northatlas.FirearmSkills.*;

/** TaCZ owns input, inventory, scheduling, spread sampling and all damage. Only
 * the server may start a paid action. No client-supplied bullet or target. */
@EventBusSubscriber(modid="frosteye")
public final class Firearms {
    private Firearms(){}
    // TaCZ's first round trip can span the whole first world load. Ask TaCZ for
    // one more *standard* handshake after play starts, never once shooting.
    // The client supplies neither timestamps nor a shot, and all TaCZ checks stay on.
    private static final Set<ServerPlayer> clockReady=Collections.newSetFromMap(new WeakHashMap<>());
    static void readyForShots(ServerPlayer p){
        if(p.connection==null||p.isFakePlayer()||!clockReady.add(p))return;
        var h=IGunOperator.fromLivingEntity(p).getDataHolder();
        if(h.shootTimestamp<0&&h.lastShootTimestamp<0&&!h.reloadStateType.isReloading()&&!h.isBolting)
            PacketDistributor.sendToPlayer(p,com.tacz.guns.network.message.ServerMessageSyncBaseTimestamp.INSTANCE);
    }
    static final int[] ACTIVE={RANGE,CHECK,STEP,VOLLEY};
    static boolean active(int id){return id>=RANGE&&id<=VOLLEY;}
    static boolean attack(int id){return id==RANGE||id==CHECK;}
    static final Set<String> LIGHT=Set.of("glock_17","b93r","uzi","hk_mp5a5","db_long","m870","m1014","caliber_seven","whiteout");
    static final Set<String> LONG=Set.of("ak47","m4a1","sks_tactical","kar98","rpk","polar_night");
    static boolean eligible(ResourceLocation id){
        return NorthArms.gunId(id)>0||id!=null&&"tacz".equals(id.getNamespace())&&(LIGHT.contains(id.getPath())||LONG.contains(id.getPath()));
    }
    static ResourceLocation model(ItemStack stack){
        if(stack.isEmpty()||!(stack.getItem() instanceof IGun gun))return null;
        var id=gun.getGunId(stack);return eligible(id)?id:null;
    }
    static int rounds(ItemStack stack){
        if(!(stack.getItem() instanceof IGun gun))return 0;
        return gun.getCurrentAmmoCount(stack)+(gun.hasBulletInBarrel(stack)?1:0);
    }
    static final AttachmentType[] SOCKETS=AttachmentType.values();
    static boolean fitted(ItemStack stack){
        if(stack.getItem() instanceof IGun gun)for(var type:SOCKETS)
            if(type!=AttachmentType.NONE){
                var id=gun.getAttachmentId(stack,type);
                if(!DefaultAssets.isEmptyAttachmentId(id)&&!com.tacz.guns.util.VirtualOemAttachment.isBuiltinAttachment(id))return true;
            }
        return false;
    }
    public static float aimFactor(int rank){return 1f-.06f*rank;}
    public static float reloadFactor(int rank){return 1f-.05f*rank;}
    public static float swapFactor(int rank){return rank>=2?.60f:rank==1?.75f:1f;}
    static int skill(ServerPlayer p,int id){return northatlas.FirearmSkills.owned(p,id);}
    public static float aimTime(LivingEntity who,float seconds){
        if(who instanceof ServerPlayer p&&model(p.getMainHandItem())!=null&&AtlasPoints.canUse(p))
            return seconds*aimFactor(skill(p,AIM));
        return seconds;
    }
    public static float reloadScale(LivingEntity who,ItemStack gun){
        if(who instanceof ServerPlayer p&&model(gun)!=null&&AtlasPoints.canUse(p))
            return reloadFactor(skill(p,RELOAD))*GunMaster.feed(p)*SteelShot.reload(gun);
        return 1f;
    }

    public static long reloadClock(LivingEntity who,ItemStack gun,long elapsed){
        if(who instanceof ServerPlayer p&&model(gun)!=null&&AtlasPoints.canUse(p))
            return GunMaster.clock(p,gun,elapsed,reloadFactor(skill(p,RELOAD))*SteelShot.reload(gun));
        return elapsed;
    }
    /** STATUS is private to the shooter. Only the appearance of an accelerated
     * reload goes to observers who already receive TaCZ's reload event. */
    static final int STATUS=0, READY_STANCE=1, READY_RANGE=2, READY_CHECK=4, VOLLEY_LIVE=8, FOCUSING=16;
    static final int EMPTY=1, SWAP_DRAW=2, DISTANT=3, STOP=4, SALVO=5, IMPACT=7, LOOT=8, RELOAD_CUE=9;
    record Signal(int kind,int a,int b) implements CustomPacketPayload{
        static final Type<Signal> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","ranged"));
        public Type<Signal> type(){return TYPE;}
        static final StreamCodec<ByteBuf,Signal> CODEC=new StreamCodec<>(){
            public void encode(ByteBuf b,Signal s){b.writeByte(s.kind).writeInt(s.a).writeInt(s.b);}
            public Signal decode(ByteBuf b){return new Signal(b.readUnsignedByte(),b.readInt(),b.readInt());}
        };
    }
    static void send(ServerPlayer p,int kind,int a,int b){
        if(p.connection!=null&&!p.isFakePlayer())PacketDistributor.sendToPlayer(p,new Signal(kind,a,b));
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void reload(GunReloadEvent e){
        if(e.getEntity() instanceof ServerPlayer p&&model(e.getGunItemStack())!=null&&AtlasPoints.canUse(p)){
            int r=skill(p,RELOAD);GunMaster.startFeed(p,e.getGunItemStack());
            if(r>0)PacketDistributor.sendToPlayersTrackingEntity(p,new Signal(RELOAD_CUE,p.getId(),r));
        }
    }
    static final class State{
        ResourceLocation model,empty;
        Vec3 anchor;
        long planted,aimStart=-1,volleyUntil,swapUntil;
        int cell=-1,emptySlot=-1,lastMask=-1,lastFlags=-1;
        boolean moving;
        Shot shot;
        float spread=1;
        void clearSwap(){empty=null;emptySlot=-1;swapUntil=0;}
    }
    static final Map<ServerPlayer,State> states=new IdentityHashMap<>();
    static State state(ServerPlayer p){return states.computeIfAbsent(p,k->new State());}
    static void reset(ServerPlayer p){
        var s=states.remove(p);
        if(s!=null&&p.connection!=null&&!p.hasDisconnected())send(p,STATUS,0,0);
    }
    static long until(ServerPlayer p,int id){return Alchemy.state(p).getLong("cooldown."+key(id));}
    static int length(int id,int level){return switch(id){case RANGE->120;case CHECK->180;case STEP->level==2?200:240;case VOLLEY->500;default->0;};}
    static int cost(int id){return switch(id){case RANGE->18;case CHECK->20;case STEP->15;case VOLLEY->30;default->0;};}
    static int timer(ServerPlayer p,int id,long t){
        int total=Trail.span(p,id,length(id,skill(p,id)));
        long left=until(p,id)-t;
        if(id==STEP){
            long shared=p.getPersistentData().getLong("fwSharedDashUntil")-t;
            if(shared>left)return SteelTimers.pack(id,Math.max(20,(int)shared),shared);
        }
        return SteelTimers.pack(id,total,left);
    }
    static boolean available(ServerPlayer p,int id,long t){
        return until(p,id)<=t&&Melee.energy(p)>=cost(id)&&skill(p,id)>0;
    }
    static void pay(ServerPlayer p,int id,long t){
        int ticks=Trail.cooldown(p,id,length(id,skill(p,id)));
        Alchemy.state(p).putLong("cooldown."+key(id),t+ticks);
        Melee.energy(p,Melee.energy(p)-cost(id));
        Melee.state(p).clockChanged=true;
    }
    static boolean busy(ServerPlayer p){
        var m=Melee.state(p);return Mastery.busy(p)||m.busy()||m.stepEnd>Melee.now(p)||p.isSleeping()||p.isPassenger()
            ||p.isUsingItem()||Defense.acting(p)||Magic.busy(p)||Stealth.occupied(p)||p.getPersistentData().getLong("fwMeleeLock")>Melee.now(p);
    }
    static boolean cast(ServerPlayer p,int id,int side){
        if((id!=STEP&&id!=VOLLEY)||!p.getServer().isSameThread()||!Defense.valid(p)||p.containerMenu!=p.inventoryMenu||!Defense.assigned(p,id))return false;
        long t=Melee.now(p);
        if(model(p.getMainHandItem())==null){Cloak.msg(p,"Возьмите огнестрельное оружие");return false;}
        if(!available(p,id,t)){Cloak.msg(p,until(p,id)>t?"Навык восстанавливается":"Нужно выносливости · "+cost(id));return false;}
        var holder=IGunOperator.fromLivingEntity(p).getDataHolder();
        if(busy(p)||holder.reloadStateType.isReloading()||holder.isBolting||IGunOperator.fromLivingEntity(p).getSynDrawCoolDown()>0){
            Cloak.msg(p,"Завершите текущий приём");return false;
        }
        State s=state(p);
        if(id==VOLLEY){
            pay(p,id,t);s.volleyUntil=t+60;
            send(p,SALVO,60,0);
            p.playNotifySound(SoundEvents.ARMOR_EQUIP_IRON.value(),SoundSource.PLAYERS,.34f,1.35f);
        }else{
            if(!supported(p)||p.getPersistentData().getLong("fwSharedDashUntil")>t){
                Cloak.msg(p,"Нужна опора и готовый рывок");return false;
            }
            Vec3 v=Vec3.directionFromRotation(0,p.getYRot()+(side==0?180:-90*Integer.signum(side)));
            double dist=Dash.stride(p,STEP,v,skill(p,STEP)+1);
            if(dist<.3){Cloak.msg(p,"Путь закрыт");return false;}
            pay(p,id,t);
            dist=NightMoves.edge(p,v,dist);
            int ticks=Dash.ticks(STEP,dist);
            var d=p.getPersistentData();d.putLong("fwSharedDashUntil",t+20);d.putLong("fwStealthAfterMelee",t+200);
            d.putLong("fwMeleeLock",t+ticks);
            s.planted=t+ticks;s.aimStart=-1;
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(p,new Dash.Run(p.getId(),v.x,v.z,dist,STEP));
            Defense.sound(p,SoundEvents.BREEZE_SLIDE,.38f,1.42f);
        }
        Cloak.stop(p);return true;
    }

    // Only the main, unobstructed hotbar qualifies. ItemEntity.playerTouch is
    // authoritative for ownership, pickup delay, cancellation and free space.
    static void pickup(ServerPlayer p){
        var ammo=new HashSet<ResourceLocation>();
        for(int i=0;i<9;i++){
            var model=model(p.getInventory().getItem(i));
            if(model!=null)TimelessAPI.getCommonGunIndex(model).ifPresent(g->ammo.add(g.getGunData().getAmmoId()));
        }
        if(ammo.isEmpty())return;
        var box=p.getBoundingBox().inflate(3,.5,3);
        int picked=0;
        for(var item:p.level().getEntitiesOfClass(ItemEntity.class,box,x->x.isAlive()&&!x.hasPickUpDelay())){
            var stack=item.getItem();
            if(!(stack.getItem() instanceof IAmmo type)||!ammo.contains(type.getAmmoId(stack)))continue;
            Vec3 here=item.getBoundingBox().getCenter();
            if(p.getBoundingBox().distanceToSqr(here)>9||p.level().clip(new ClipContext(p.getEyePosition(),here,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getType()!=HitResult.Type.MISS)continue;
            int n=stack.getCount();item.playerTouch(p);
            if(item.isRemoved()||stack.getCount()<n)picked++;
            if(picked>=8)break;
        }
        if(picked>0)send(p,LOOT,0,0);
    }
    // ServerPlayer can briefly report onGround=false during the physics pass
    // even when the feet have not moved. Test a narrow slice immediately
    // below the soles. Never arm a planted shot while jumping or swimming.
    static boolean supported(ServerPlayer p){
        if(p.getAbilities().flying||p.isFallFlying()||p.isPassenger()||p.isInWaterOrBubble()||p.isInLava()||p.getDeltaMovement().y>.01)return false;
        if(p.onGround())return true;
        var box=p.getBoundingBox();
        return !p.level().noCollision(p,new AABB(box.minX+.01,box.minY-.012,box.minZ+.01,box.maxX-.01,box.minY,box.maxZ-.01));
    }
    static boolean steady(ServerPlayer p,State s,long t){
        return !s.moving&&supported(p)&&s.anchor!=null&&s.anchor.distanceToSqr(p.position())<.0016&&t-s.planted>=10;
    }
    static boolean aimed(State s,ShooterDataHolder hand,long t){
        return hand.isAiming&&hand.aimingProgress>=.99f&&s.aimStart>=0&&t-s.aimStart>=16;
    }
    static boolean hip(ShooterDataHolder hand){return !hand.isAiming&&hand.aimingProgress<=.05f;}
    @SubscribeEvent public static void tick(PlayerTickEvent.Post e){
        if(!(e.getEntity() instanceof ServerPlayer p)||p.isFakePlayer()||p.connection==null)return;
        if(!AtlasPoints.canUse(p)){reset(p);return;}
        int ranks=mask(p);
        if(ranks==0&&model(p.getMainHandItem())==null){reset(p);return;}
        var s=state(p);long t=Melee.now(p);var gun=model(p.getMainHandItem());
        if(decode(ranks,PICKUP)>0&&(p.tickCount&3)==0)pickup(p);
        if(s.empty!=null&&t>=s.swapUntil)s.clearSwap();
        int flags=0;
        if(gun!=null){
            var hand=IGunOperator.fromLivingEntity(p).getDataHolder();
            boolean same=gun.equals(s.model)&&s.cell==p.getInventory().selected;
            if(!same){s.model=gun;s.cell=p.getInventory().selected;s.aimStart=-1;s.anchor=p.position();s.planted=t;}
            s.moving=!supported(p)||p.isSprinting()||p.position().distanceToSqr(s.anchor)>.0016;
            if(s.moving){s.anchor=p.position();s.planted=t;}
            if(!hand.isAiming||hand.reloadStateType.isReloading()||hand.isBolting||!same||t<p.getPersistentData().getLong("fwMeleeLock"))s.aimStart=-1;
            else if(s.aimStart<0)s.aimStart=t;
            if(decode(ranks,STANCE)>0&&steady(p,s,t)&&!hand.reloadStateType.isReloading()&&rounds(p.getMainHandItem())>0)flags|=READY_STANCE;
            int attack=Loadout.get(p,3);
            if(attack(attack)&&available(p,attack,t)&&!hand.reloadStateType.isReloading()&&!hand.isBolting&&rounds(p.getMainHandItem())>0&&!busy(p)){
                if(attack==RANGE&&s.aimStart>=0)flags|=aimed(s,hand,t)?READY_RANGE:FOCUSING;
                if(attack==CHECK&&hip(hand))flags|=READY_CHECK;
            }
            if(t<s.volleyUntil)flags|=VOLLEY_LIVE;
        }else{s.model=null;s.aimStart=-1;s.anchor=null;s.shot=null;}
        if(ranks!=s.lastMask||flags!=s.lastFlags){
            send(p,STATUS,ranks,flags);s.lastMask=ranks;s.lastFlags=flags;
        }
    }

    // Every trigger creates a group. TaCZ may schedule multiple cartridges
    // (burst) and each cartridge may spawn many pellets. One ticket per group.
    public static final class Shot{
        final long tick;
        int cartridges,chain;
        java.util.UUID enemy;
        NightArms.Round round;
        int checkRank;
        float range=1;
        boolean hit,suppress;
        int forge;boolean awake,contact,wave,steady,finalRound;
        public float armor;
        UUID lock;
        UUID precision;
        Vec3 origin;
        ResourceLocation gun;
        final Set<Integer> passed=new HashSet<>();
        Shot(long tick){this.tick=tick;}
    }
    public interface Flight {
        void frosteye$mark(float factor,Shot group);
        Shot frosteye$group();
    }
    @SubscribeEvent(priority=EventPriority.LOWEST) public static void trigger(GunShootEvent e){
        if(e.getShooter() instanceof ServerPlayer p&&AtlasPoints.canUse(p)&&model(e.getGunItemStack())!=null)
            state(p).shot=new Shot(Melee.now(p));
    }
    static float pattern(ServerPlayer p,State s,Shot shot,ResourceLocation id,ShooterDataHolder hand,long t){
        float spread=1;
        boolean first=shot.cartridges++==0;
        if(first){
            int selected=Loadout.get(p,3);
            if(attack(selected)&&p.containerMenu==p.inventoryMenu&&available(p,selected,t)&&!busy(p)&&s.model!=null&&id.equals(s.model)
                    &&s.cell==p.getInventory().selected){
                if(selected==RANGE&&aimed(s,hand,t)){
                    pay(p,RANGE,t);shot.range=skill(p,RANGE)==2?1.25f:1.15f;
                    send(p,DISTANT,0,0);
                }else if(selected==CHECK&&hip(hand)){
                    pay(p,CHECK,t);shot.checkRank=skill(p,CHECK);send(p,STOP,0,0);
                }
            }
            int stance=skill(p,STANCE);
            if(stance>0&&steady(p,s,t))spread*=stance==2?.75f:.85f;
        }
        s.planted=t;
        if(supported(p)&&(s.moving||s.anchor!=null&&s.anchor.distanceToSqr(p.position())>.0016)&&LIGHT.contains(id.getPath()))
            spread*=1f-.10f*skill(p,FEEL);
        if(t<s.volleyUntil)spread*=.80f;
        return spread;
    }
    public static float prepare(LivingEntity who,ItemStack stack,Projectile projectile,int pellet,float base,ShooterDataHolder hand){
        if(!(who instanceof ServerPlayer p)||!(projectile instanceof Flight flight)||!AtlasPoints.canUse(p))return base;
        var id=model(stack);if(id==null)return base;
        var s=states.get(p);if(s==null)return GunMaster.suppressed(p)?base*1.2f:base;
        var shot=s.shot;long t=Melee.now(p);
        if(shot==null||t-shot.tick>20)return GunMaster.suppressed(p)?base*1.2f:base;
        if(pellet==0){
            float next=GunMaster.pattern(p,GunMaster.state(p),hand,base);
            s.spread=pattern(p,s,shot,id,hand,t)*(base>0?next/base:1);
            NightArms.cartridge(p,stack,shot,id);
            if(shot.cartridges==1){GunMaster.cartridge(p,shot,id,hand);SteelShot.cartridge(p,stack,shot);}
        }
        NightArms.mark(projectile,shot,pellet);
        flight.frosteye$mark(shot.cartridges==1?shot.range:1f,shot);
        return base*s.spread;
    }

    @SubscribeEvent public static void fired(GunFirePostEvent e){
        if(!(e.getShooter() instanceof ServerPlayer p)||!AtlasPoints.canUse(p))return;
        var gun=e.getGunItemStack();var id=model(gun);if(id==null)return;
        if(rounds(gun)==0&&skill(p,SWAP)>0){
            var s=state(p);s.empty=id;s.emptySlot=p.getInventory().selected;s.swapUntil=Melee.now(p)+40;send(p,EMPTY,40,0);
        }
    }
    public static void drawn(LivingEntity who,ShooterDataHolder hand){
        if(!(who instanceof ServerPlayer p))return;
        var s=states.get(p);if(s==null)return;
        s.aimStart=-1;s.model=null;s.shot=null;
        if(s.empty==null)return;
        long now=Melee.now(p);var next=p.getMainHandItem();
        boolean ok=s.swapUntil>now&&s.emptySlot!=p.getInventory().selected&&s.emptySlot>=0&&s.emptySlot<9;
        var previous=ok?p.getInventory().getItem(s.emptySlot):ItemStack.EMPTY;
        ok=ok&&s.empty.equals(model(previous))&&rounds(previous)==0;
        s.clearSwap();
        int r=skill(p,SWAP);var id=model(next);
        if(!ok||r==0||id==null||rounds(next)==0||!AtlasPoints.canUse(p))return;
        TimelessAPI.getCommonGunIndex(id).ifPresent(index->{
            long saved=Math.round(index.getGunData().getDrawTime()*1000f*(1-swapFactor(r)));
            hand.drawTimestamp-=saved;
            send(p,SWAP_DRAW,r,(int)saved);
        });
    }

    static final ResourceLocation SLOW=ResourceLocation.fromNamespaceAndPath("frosteye","stagger_shot");
    static final Map<LivingEntity,Long> slowed=new IdentityHashMap<>();
    static void removeSlow(LivingEntity x){
        var speed=x.getAttribute(Attributes.MOVEMENT_SPEED);if(speed!=null)speed.removeModifier(SLOW);
    }
    @SubscribeEvent public static void hit(LivingDamageEvent.Post e){
        if(e.getNewDamage()<=0||!(e.getSource().getDirectEntity() instanceof Flight bullet)
                ||!(e.getSource().getEntity() instanceof ServerPlayer p)||!Defense.valid(p))return;
        Shot shot=bullet.frosteye$group();var target=e.getEntity();
        if(shot==null||shot.checkRank<1||shot.hit||!DefenseTargets.enemy(p,target))return;
        shot.hit=true;
        var speed=target.getAttribute(Attributes.MOVEMENT_SPEED);long t=Melee.now(p);
        if(speed==null||slowed.containsKey(target))return;
        int r=shot.checkRank;
        speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW,r==2?-.30:-.20,AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        slowed.put(target,t+(r==2?20:16));
        send(p,IMPACT,target.getId(),r);
        target.level().playSound(null,target.blockPosition(),SoundEvents.CHAIN_HIT,SoundSource.PLAYERS,.37f,1.55f);
    }
    @SubscribeEvent public static void expire(ServerTickEvent.Post e){
        var it=slowed.entrySet().iterator();
        while(it.hasNext()){
            var pair=it.next();var x=pair.getKey();
            if(!x.isAlive()||x.level().getGameTime()>=pair.getValue()){removeSlow(x);it.remove();}
        }
    }
    @SubscribeEvent public static void dimension(PlayerEvent.PlayerChangedDimensionEvent e){
        if(e.getEntity() instanceof ServerPlayer p)reset(p);
    }
    @SubscribeEvent public static void left(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){states.remove(p);clockReady.remove(p);}}
    @SubscribeEvent public static void died(LivingDeathEvent e){if(e.getEntity() instanceof ServerPlayer p)reset(p);}
    @SubscribeEvent public static void stopped(ServerStoppedEvent e){clockReady.clear();states.clear();slowed.keySet().forEach(Firearms::removeSlow);slowed.clear();}
}
