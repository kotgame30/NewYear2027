package fw.market;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.bus.api.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Protect just the local staging volume. The wilderness between parking sites stays open. */
public final class SiteGuard {
    public static boolean at(String id,BlockPos p){
        var b=SiteBook.current;var f=SiteBook.moved(id);
        if(b==null||f==null||f.road())return false;
        var h=b.design(f);return h.bounds.has(f.source(p).subtract(f.origin()));
    }
    private static boolean protects(Object level,BlockPos p){
        var b=SiteBook.current;if(b==null||level!=b.level)return false;
        if(Dispatch.protectedStop(p))return true;
        for(var id:SitePlan.HOMES)if(at(id,p))return true;
        return false;
    }
    private static boolean interaction(Level w,BlockPos pos){
        return w.isClientSide?w.dimension()==Level.OVERWORLD&&fw.market.client.SiteView.covered(pos):protects(w,pos);
    }
    @SubscribeEvent public void destroy(LivingDestroyBlockEvent e){
        if(protects(e.getEntity().level(),e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public void drops(BlockDropsEvent e){
        // Some mods go straight to dropResources without a player's BreakEvent.
        // Match a real template cell. Never suppress fishing, mob or quest loot.
        var b=SiteBook.current;if(b==null||e.getLevel()!=b.level)return;
        var pos=e.getPos();
        for(String id:SitePlan.HOMES){
            var f=SiteBook.moved(id);if(f==null)continue;
            var expected=b.design(f).cells.get(f.source(pos).subtract(f.origin()));
            if(expected!=null&&expected.is(e.getState().getBlock())){
                e.setCanceled(true);return;
            }
        }
    }
    // Buckets do their own raycast in Item.use and can bypass RightClickBlock.
    @SubscribeEvent(priority=EventPriority.HIGH)
    public void bucket(PlayerInteractEvent.RightClickItem e){
        var stack=e.getItemStack();
        if(!(stack.getItem() instanceof BucketItem))return;
        var w=e.getLevel();var p=e.getEntity();
        var from=p.getEyePosition();
        boolean collect=stack.is(Items.BUCKET);
        var hit=w.clip(new ClipContext(from,from.add(p.getViewVector(1).scale(p.blockInteractionRange())),
            ClipContext.Block.OUTLINE,collect?ClipContext.Fluid.SOURCE_ONLY:ClipContext.Fluid.NONE,p));
        if(hit.getType()!=net.minecraft.world.phys.HitResult.Type.BLOCK)return;
        var pos=hit.getBlockPos();
        if(interaction(w,pos)||!collect&&interaction(w,pos.relative(hit.getDirection()))){
            e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);
        }
    }
    @SubscribeEvent public void breaking(BlockEvent.BreakEvent e){
        if(protects(e.getLevel(),e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public void placing(BlockEvent.EntityPlaceEvent e){
        if(protects(e.getLevel(),e.getPos()))e.setCanceled(true);
    }
    @SubscribeEvent public void explosion(ExplosionEvent.Detonate e){
        if(SiteBook.current!=null&&e.getLevel()==SiteBook.current.level)e.getAffectedBlocks().removeIf(p->protects(e.getLevel(),p));
    }
    @SubscribeEvent public void moving(PistonEvent.Pre e){
        var b=SiteBook.current;if(b==null||e.getLevel()!=b.level)return;
        var w=b.level;var p=e.getPos();
        if(protects(w,p)||protects(w,p.relative(e.getDirection()))){e.setCanceled(true);return;}
        var r=e.getStructureHelper();
        if(r!=null&&r.resolve()&&(r.getToDestroy().stream().anyMatch(x->protects(w,x))||
           r.getToPush().stream().anyMatch(x->protects(w,x)||protects(w,x.relative(r.getPushDirection())))))e.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGH)
    public void use(PlayerInteractEvent.RightClickBlock e){
        if(!interaction(e.getLevel(),e.getPos()))return;
        // Deny the item phase on both sides. Doors, quest latches, fishing rods,
        // mounted seats and all six trade surfaces keep their own interactions.
        e.setUseItem(TriState.FALSE);
        if(e.getEntity() instanceof ServerPlayer p&&e.getHand()==InteractionHand.MAIN_HAND&&at("yeti",e.getPos())&&sit(p,e.getPos())){
            e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);return;
        }
        var state=e.getLevel().getBlockState(e.getPos());
        // Groundwork consumes the keyed caches at the normal event priority below.
        if(state.is(Blocks.CHEST)&&(e.getLevel().isClientSide||at("beaver",e.getPos())||at("walrus",e.getPos())))return;
        // The Atlas fuel listener consumes coal/logs in this same event.
        // Suppress vanilla cooking without hiding the interaction from it.
        if(state.getBlock() instanceof CampfireBlock)e.setUseBlock(TriState.FALSE);
        if(state.is(Blocks.BARREL)||state.is(Blocks.CHEST)||state.getBlock() instanceof SignBlock){
            e.setCancellationResult(InteractionResult.FAIL);e.setCanceled(true);
        }
    }
    public static boolean sit(ServerPlayer p,BlockPos pos){
        var f=SiteBook.moved("yeti");if(f==null||p.serverLevel()!=SiteBook.current.level||SiteBook.locked("yeti"))return false;
        var local=f.source(pos).subtract(f.origin());
        var w=p.serverLevel();
        // In the old bath the raised footboard hides the seat from floor height.
        // Either part leads to the same seat, including occupancy and quest checks.
        if(local.getY()==0&&local.getZ()==2&&local.getX()>=-2&&local.getX()<=0&&
           w.getBlockState(pos).is(Blocks.SPRUCE_STAIRS)){
            pos=f.local(local.getX(),0,3);
            local=f.source(pos).subtract(f.origin());
        }
        if(local.getY()!=0||local.getZ()!=3||local.getX()<-2||local.getX()>1||
            p.isSpectator()||p.isPassenger()||p.isShiftKeyDown()||!p.getMainHandItem().isEmpty()||
            !pos.closerToCenterThan(p.position(),4.5)||!w.getBlockState(pos).is(Blocks.SPRUCE_SLAB)||
            !w.isEmptyBlock(pos.above())||!w.getEntitiesOfClass(groundwork.BathSeat.class,new AABB(pos)).isEmpty())return false;
        var seat=groundwork.BathSeat.TYPE.get().create(w);if(seat==null)return false;
        seat.moveTo(pos.getX()+.5,pos.getY()+.48,pos.getZ()+.5,f.yaw(180),0);
        if(!w.addFreshEntity(seat))return false;
        if(!p.startRiding(seat,true)){seat.discard();return false;}
        var hearth=w.getBlockState(f.local(-2,0,-2));
        boolean hot=hearth.is(Blocks.CAMPFIRE)&&hearth.getValue(CampfireBlock.LIT);
        if(hot)groundwork.QuestBridge.bathSat.accept(p);
        p.displayClientMessage(Component.literal(hot?"На полке тепло. Shift — встать.":"Очаг остыл. Shift — встать."),true);
        return true;
    }
    @SubscribeEvent public void warmth(ServerTickEvent.Post e){
        var f=SiteBook.moved("yeti");if(f==null||SiteBook.locked("yeti"))return;
        var w=e.getServer().overworld();long now=w.getGameTime();
        if(now%20!=0||groundwork.Integrated.freezes(w)||!w.hasChunkAt(f.anchor()))return;
        var state=w.getBlockState(f.local(-2,0,-2));
        if(!state.is(Blocks.CAMPFIRE)||!state.getValue(CampfireBlock.LIT))return;
        for(var player:w.players()){
            var here=f.source(player.position());
            if(!Market.active(player)||here.x<1652.9||here.x>1657.85||here.z< -1572.4||here.z> -1565.6||
               here.y<64.9||here.y>67.1||player.getPersistentData().getLong("FrostBanyaNextWarmth")>now)continue;
            player.getPersistentData().putLong("FrostBanyaNextWarmth",now+1800);
            if(!player.hasEffect(MobEffects.REGENERATION))player.addEffect(new MobEffectInstance(MobEffects.REGENERATION,120,0));
            player.displayClientMessage(Component.literal("Тепло бани"),true);
            w.sendParticles(ParticleTypes.CLOUD,player.getX(),player.getY()+.18,player.getZ(),4,.3,.14,.3,.012);
        }
    }
}
