package fw.market;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.registries.DeferredRegister;

final class Keepsakes {
    private static final Set<String> GOODS=Set.of("frostmarket:rainy_pack","frostmarket:house_reserve","frostmarket:grand_box","frostmarket:claim_stamp");
    static void register(DeferredRegister<Item> items){
        items.register("rainy_pack",()->new Souvenir("rainy_pack",16));
        items.register("house_reserve",()->new Souvenir("house_reserve",8));
        items.register("grand_box",Box::new);
        items.register("claim_stamp",Stamp::new);
    }
    static boolean known(String id){return GOODS.contains(id);}
    static boolean barter(ShopCatalog.Offer o){
        return switch(o.id()){
            case "grinch.pack" -> o.goods().id().equals("frostmarket:rainy_pack")&&o.receive().id().equals("frostmarket:grand_box");
            case "walrus.reserve" -> o.goods().id().equals("frostmarket:house_reserve")&&o.receive().id().equals("minecraft:nautilus_shell");
            default -> false;
        };
    }
    static boolean exact(ItemStack item){
        if(!known(Cash.id(item))||item.isEmpty())return false;
        ItemStack sample=new ItemStack(item.getItem());
        if(item.isDamageableItem()){
            if(item.getDamageValue()<0||item.getDamageValue()>=item.getMaxDamage())return false;
            sample.setDamageValue(item.getDamageValue());
        }
        return ItemStack.isSameItemSameComponents(item,sample);
    }
    static void reaction(ServerPlayer p,ShopCatalog.Offer o){
        if(!o.swap()||!barter(o))return;
        boolean shell=o.id().equals("walrus.reserve");
        p.playNotifySound(shell?SoundEvents.FISHING_BOBBER_SPLASH:SoundEvents.BOOK_PAGE_TURN,SoundSource.NEUTRAL,.48f,shell?.87f:1.04f);
        MarketEvents.cue(p,shell?"walrus":"grinch",shell?"launch_toast":"gift_wrap");
    }
    private static class Souvenir extends Item {
        final String key;
        Souvenir(String key,int max){super(new Properties().stacksTo(max));this.key=key;}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            info.add(Component.translatable("tooltip.frostmarket."+key).withColor(0xe4b65d));
        }
    }
    /** A joke in a box. No embedded stack, no inventory cloning or spawned loot. */
    private static final class Box extends Souvenir {
        Box(){super("grand_box",16);}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(player instanceof ServerPlayer p){
                if(!Market.ready(p)||Page.busy(p)||p.getCooldowns().isOnCooldown(this)||!exact(stack))
                    return InteractionResultHolder.fail(stack);
                int slot=hand==InteractionHand.OFF_HAND?36:p.getInventory().selected;
                String problem=Ledger.commit(p,(root,b)->{
                    if(!ItemStack.matches(stack,b.get(slot)))return "Коробка уже открыта.";
                    b.get(slot).shrink(1);
                    MarketEvents.record(root,java.util.UUID.randomUUID(),p.getUUID(),"gift_open","grinch",
                        "frostmarket:grand_box",1,"use",0,0);
                    return null;
                });
                if(problem!=null)return InteractionResultHolder.fail(stack);
                p.getCooldowns().addCooldown(this,60);
                var w=p.serverLevel();Vec3 eye=p.getEyePosition();
                Vec3 end=eye.add(p.getLookAngle().scale(1.37)).add(0,-.22,0);
                var contact=w.clip(new net.minecraft.world.level.ClipContext(eye,end,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
                var at=eye.lerp(contact.getLocation(),.91);
                w.sendParticles(ParticleTypes.FIREWORK,at.x,at.y,at.z,12,.23,.09,.19,.05);
                w.sendParticles(ParticleTypes.HAPPY_VILLAGER,at.x,at.y,at.z,6,.31,.16,.17,.017);
                w.playSound(null,p.blockPosition(),SoundEvents.FIREWORK_ROCKET_TWINKLE,SoundSource.PLAYERS,.48f,1.08f);
                p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.32f,.78f);
            }
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
        }
    }
    /** Test shelf only. One prepared contact, with an ordinary attributed damage source.
     * No PvP, pets, armour stands, merchants, turrets or area effects in this revision. */
    private static final class Stamp extends Item {
        private static final int HOLD=72000, WINDUP=14;
        Stamp(){super(new Properties().durability(16));}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            info.add(Component.translatable("tooltip.frostmarket.claim_stamp").withColor(0xe4b65d));
        }
        @Override public boolean canAttackBlock(BlockState s,Level w,BlockPos at,Player p){return false;}
        @Override public boolean onLeftClickEntity(ItemStack s,Player p,Entity e){return true;}
        @Override public UseAnim getUseAnimation(ItemStack s){return UseAnim.SPEAR;}
        @Override public int getUseDuration(ItemStack s,LivingEntity who){return HOLD;}
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player user,InteractionHand hand){
            var stack=user.getItemInHand(hand);
            if(hand!=InteractionHand.MAIN_HAND||user.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(stack);
            if(user instanceof ServerPlayer p&&(!Boolean.getBoolean("frost.market.testLots")||
               !Market.ready(p)||Page.busy(p)||Territory.protectedHere(p.serverLevel(),p.blockPosition())||!exact(stack)))
                return InteractionResultHolder.fail(stack);
            user.startUsingItem(hand);
            return InteractionResultHolder.consume(stack);
        }
        @Override public void onUseTick(Level w,LivingEntity who,ItemStack stack,int remaining){
            if(who instanceof ServerPlayer p&&remaining==HOLD-WINDUP&&p.getMainHandItem()==stack&&exact(stack)&&
               Boolean.getBoolean("frost.market.testLots")&&Market.ready(p)&&!Page.busy(p)&&
               !Territory.protectedHere(p.serverLevel(),p.blockPosition()))
                w.playSound(null,p.blockPosition(),SoundEvents.ANVIL_PLACE,SoundSource.PLAYERS,.34f,1.6f);
        }
        @Override public void releaseUsing(ItemStack stack,Level level,LivingEntity who,int left){
            if(!(who instanceof ServerPlayer p)||!(level instanceof ServerLevel w)||left>HOLD-WINDUP||left<=0||
               !Boolean.getBoolean("frost.market.testLots")||!Market.ready(p)||Page.busy(p)||
               p.getMainHandItem()!=stack||!exact(stack)||p.getCooldowns().isOnCooldown(this))return;
            p.getCooldowns().addCooldown(this,36);
            if(Territory.protectedHere(w,p.blockPosition())||!p.isAlive()||p.isSpectator())return;
            p.swing(InteractionHand.MAIN_HAND,true);
            w.playSound(null,p.blockPosition(),SoundEvents.PLAYER_ATTACK_SWEEP,SoundSource.PLAYERS,.33f,.76f);
            Vec3 from=p.getEyePosition(),to=from.add(p.getLookAngle().scale(2.6));
            var hit=ProjectileUtil.getEntityHitResult(p,from,to,new AABB(from,to).inflate(.5),
                e->e.isAlive()&&e.isPickable()&&!e.isSpectator(),2.6*2.6);
            if(hit==null||!(hit.getEntity() instanceof Mob mob)||!(mob instanceof Enemy)||
                mob.getType().getCategory()!=MobCategory.MONSTER||mob.hasCustomName()||mob.isPassenger()||mob.isVehicle()||mob.isInvisibleTo(p)||
                !mob.getType().canSerialize()||mob instanceof net.minecraft.world.entity.boss.wither.WitherBoss||
                Territory.protectedHere(w,mob.blockPosition())||!p.hasLineOfSight(mob)||
                w.clip(new net.minecraft.world.level.ClipContext(from,hit.getLocation(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p))
                    .getType()!=HitResult.Type.MISS)return;
            // Vanilla shield, damage reduction and event cancellation must run before any visual receipt.
            float hp=mob.getHealth()+mob.getAbsorptionAmount();
            if(mob.hurt(p.damageSources().playerAttack(p),5f)&&mob.getHealth()+mob.getAbsorptionAmount()<hp){
                if(mob.isAlive()){
                    var mark=new com.google.gson.JsonObject();
                    mark.addProperty("stamp",mob.getId());
                    mark.addProperty("target",mob.getStringUUID());
                    for(var witness:w.players()){
                        if(witness.distanceToSqr(mob)<=18*18&&!mob.isInvisibleTo(witness)&&witness.hasLineOfSight(mob))
                            Wire.send(witness,mark.toString());
                    }
                }
                vfx(w,p,hit.getLocation());
                stack.hurtAndBreak(1,p,EquipmentSlot.MAINHAND);
            }
        }
        private void vfx(ServerLevel w,ServerPlayer p,Vec3 at){
            w.playSound(null,p.blockPosition(),SoundEvents.ANVIL_LAND,SoundSource.PLAYERS,.44f,1.75f);
            w.sendParticles(ParticleTypes.CRIT,at.x,at.y,at.z,4,.15,.074,.07,.07);
            p.playNotifySound(SoundEvents.BOOK_PUT,SoundSource.PLAYERS,.49f,.65f);
        }
    }
}
