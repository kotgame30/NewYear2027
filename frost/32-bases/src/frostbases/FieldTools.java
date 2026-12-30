package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Held work is interruptible. The server pins a single real block and rechecks sight, power,
 * ownership, protection and the shared limit before every debit and before destructive work. */
final class FieldTools extends Item {
    private static final Map<ServerPlayer,Job> WORK=new WeakHashMap<>();
    private final boolean drill;
    FieldTools(boolean drill) { super(new Properties().stacksTo(drill?1:8)); this.drill=drill; }
    private static int numeric(ItemStack stack,String key) {
        var t=stack.get(DataComponents.CUSTOM_DATA);
        return t==null?0:Math.max(0,t.copyTag().getInt(key));
    }
    private static int stored(ItemStack stack) { return numeric(stack,"charge"); }
    private static void write(ItemStack stack,int fe) {
        if (fe<0) throw new IllegalStateException("Negative drill charge");
        CustomData.update(DataComponents.CUSTOM_DATA,stack,t->{
            t.putInt("charge",fe);
            t.putInt("capacity",Rules.DRILL_CAP.get());
        });
    }
    static boolean spend(ItemStack s,int cost){
        if(!s.is(FrostBases.DRILL.get()) || cost<=0)return false;
        int fe=new Part.Charge(s).getEnergyStored();
        if(fe<cost)return false;
        write(s,fe-cost);return true;
    }
    @Override public boolean isBarVisible(ItemStack s) { return drill; }
    @Override public int getBarColor(ItemStack s) { return stored(s)>0?0x60debc:0xe28349; }
    @Override public int getBarWidth(ItemStack s) {
        return Math.clamp(Math.round(13f*stored(s)/Math.max(1,numeric(s,"capacity"))),0,13);
    }
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
        if (drill) lines.add(Component.literal(stored(s)+" FE").withStyle(ChatFormatting.AQUA));
        BenchNotes.detail(lines,drill?"drill":"wedge",null);
    }

    private record Target(BlockPos hit,BlockPos root,BlockState initial,PowerNode node,boolean charging,UUID base) {
        EquipmentSeries finish() { return node==null?EquipmentSeries.STANDARD:node.series(); }
        private boolean same(ServerPlayer p) {
            var w=p.serverLevel();
            var service=ShelterService.forLevel(w);
            if (service==null || !service.player(p) || !w.hasChunkAt(hit) || !w.hasChunkAt(root) ||
                    w.getBlockState(root)!=initial || RaidPolicy.held(w,hit) || RaidPolicy.held(w,root) ||
                    !w.mayInteract(p,root) || !w.getWorldBorder().isWithinBounds(hit)) return false;
            Base here=service.store.at(root);
            if (!Objects.equals(base,here==null?null:here.id())) return false;
            if (node!=null && (!node.complete(w) || !node.editableFootprint())) return false;
            if (charging && !node.permitted(p)) return false;
            if (!charging && !allowed(p,here)) return false;
            var picked=p.pick(Math.min(p.blockInteractionRange(),Rules.REACH.get())+.15,1,false);
            return picked instanceof BlockHitResult bh && bh.getType()==HitResult.Type.BLOCK && bh.getBlockPos().equals(hit);
        }
        private void expose(ServerPlayer p) {
            if(charging)return;
            Base here=ShelterService.forLevel(p.serverLevel()).store.at(root);
            UUID owner=here!=null?here.owner():node!=null?node.owner():null;
            if(owner==null || YardPractice.owns(p,owner))return;
            RaidSeal.breach(p);
            if(here!=null)Combat.breach(p,here);
        }
        private void particles(ServerLevel w,boolean spark) {
            w.sendParticles(spark?ParticleTypes.ELECTRIC_SPARK:ParticleTypes.CRIT,
                hit.getX()+.5,hit.getY()+.55,hit.getZ()+.5,7,.35,.37,.35,.08);
        }
        private void sound(ServerLevel w,EquipmentSeries.Signal signal) {
            var sound=BuiltInRegistries.SOUND_EVENT.get(FrostBases.key(finish().soundPath(signal)));
            w.playSound(null,hit,sound,SoundSource.BLOCKS,1.25f,1);
        }
        int duration() {
            if (charging) return 0;
            int baseTicks=node==null?((Fort.Armour)initial.getBlock()).material().drill:GateBlock.drill(node.type());
            return Math.max(12,Fort.ticks(initial,baseTicks)*Rules.DRILL_TIME.get()/100);
        }
        private boolean commit(ServerPlayer p,boolean destroy) {
            var w=p.serverLevel();
            if (!same(p) || charging) return false;
            var event=new BlockEvent.BreakEvent(w,root,initial,p);
            if (NeoForge.EVENT_BUS.post(event).isCanceled() || !same(p)) return false;
            Base b=ShelterService.forLevel(w).store.at(root);
            int scar=Fort.scar(initial);
            boolean changed=destroy?w.destroyBlock(root,false,p):scar<2 &&
                w.setBlock(root,initial.setValue(Fort.SCAR,scar+1),Block.UPDATE_ALL);
            if (!changed) return false;
            if (b!=null && !YardPractice.owns(p,b.owner())) DamageBook.of(w).spent(b.id(),ShelterService.forLevel(w).store.now);
            particles(w,false); sound(w,EquipmentSeries.Signal.SPLIT);
            return true;
        }
    }

    private static boolean allowed(ServerPlayer p,Base b) {
        if (!p.mayBuild()) return false;
        if (b==null || YardPractice.owns(p,b.owner())) return true;
        var level=p.serverLevel();
        return ShelterService.forLevel(level).online(b) && DamageBook.of(level).left(b.id(),ShelterService.forLevel(level).store.now)>0;
    }
    private static Target find(ServerPlayer p,BlockPos hit) {
        var w=p.serverLevel();
        var service=ShelterService.forLevel(w);
        if (service==null || !service.player(p) || !w.hasChunkAt(hit) || RaidPolicy.held(w,hit)) return null;
        var state=w.getBlockState(hit);
        var node=GateBlock.root(w,hit);
        var pos=hit;
        boolean charging=false;
        if (node!=null && GateBlock.open(node.getBlockState())) return null;
        if (node==null && !(state.getBlock() instanceof Fort.Armour)) {
            if (state.getBlock() instanceof PowerFoot) node=PowerFoot.resolve(w,state,hit);
            else if (w.getBlockEntity(hit) instanceof PowerNode device) node=device;
            if (node==null || !node.type().storage()) return null;
            charging=true;
        }
        if (node!=null) pos=node.getBlockPos();
        var b=service.store.at(pos);
        return new Target(hit.immutable(),pos.immutable(),w.getBlockState(pos),node,charging,b==null?null:b.id());
    }

    private static final class Job {
        final Target target;
        final ToolPulse.Contact bit=new ToolPulse.Contact();
        final Vec3 origin;
        final ItemStack stack;
        final ServerLevel level;
        final int time;
        int progress, lastStage=-1;
        Job(Target target,ServerPlayer p,ItemStack stack) {
            this.target=target;
            this.stack=stack;
            this.level=p.serverLevel();
            origin=p.position();
            time=target.charging?0:target.duration()*(100-5*FieldTraining.points(FieldTraining.Task.DRILL,p,target.root))/100;
        }
    }
    static void stop(ServerPlayer p) {
        var job=WORK.remove(p);
        if (job==null) return;
        job.bit.lift();
        if (job.lastStage>=0) job.level.destroyBlockProgress(-p.getId()-1,job.target.root,-1);
        if (p.isUsingItem() && p.getUseItem()==job.stack) p.stopUsingItem();
    }
    private static void info(ServerPlayer p,String key,Object... values) {
        p.displayClientMessage(Component.translatable("door.frostbases."+key,values),true);
    }
    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getPlayer() instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        var target=find(p,ctx.getClickedPos());
        var stack=ctx.getItemInHand();
        if (target==null || target.charging && !drill) { info(p,"no_target"); return InteractionResult.FAIL; }
        if (!target.same(p)) { info(p,"no_work"); return InteractionResult.FAIL; }
        if (!drill) {
            if (Fort.scar(target.initial)>=2) { info(p,"weak"); return InteractionResult.FAIL; }
            if (p.getCooldowns().isOnCooldown(this) || !target.commit(p,false)) return InteractionResult.FAIL;
            target.expose(p);
            stack.consume(1,p);
            p.getCooldowns().addCooldown(this,Rules.WEDGE.get()*20);
            ToolPulse.wedge(p,ctx.getClickedPos());
            info(p,"split_ok");
            return InteractionResult.CONSUME;
        }
        if (!target.charging && stored(stack)<Rules.DRILL_RATE.get()) {
            info(p,"drill_fill");
            return InteractionResult.FAIL;
        }
        if (target.charging && stored(stack)>=Rules.DRILL_CAP.get()) { info(p,"full"); return InteractionResult.FAIL; }
        // A held use can be submitted again before the first active-item
        // update arrives. Keep the paid stroke, animation and sound lease.
        var existing=WORK.get(p);
        if(existing!=null && p.isUsingItem() && p.getUseItem()==stack &&
            p.getUsedItemHand()==ctx.getHand() && existing.stack==stack && existing.level==p.serverLevel() &&
            existing.target.equals(target) && p.position().distanceToSqr(existing.origin)<=1)
            return InteractionResult.CONSUME;
        stop(p);
        var job=new Job(target,p,stack);
        if (!target.same(p)) return InteractionResult.FAIL;
        WORK.put(p,job);
        target.expose(p);
        p.startUsingItem(ctx.getHand());
        return InteractionResult.CONSUME;
    }

    @Override public int getUseDuration(ItemStack stack,LivingEntity actor) { return drill?72000:0; }
    @Override public UseAnim getUseAnimation(ItemStack stack) { return drill?UseAnim.BRUSH:UseAnim.NONE; }
    @Override public void releaseUsing(ItemStack stack,Level w,LivingEntity entity,int ticks) {
        if (entity instanceof ServerPlayer p) stop(p);
    }
    @Override public void onUseTick(Level w,LivingEntity actor,ItemStack stack,int remaining) {
        if (!(actor instanceof ServerPlayer p)) return;
        var job=WORK.get(p);
        if (job==null) { p.stopUsingItem(); return; }
        Target target=job.target;
        if (job.level!=w || job.stack!=stack || p.getUseItem()!=stack || p.position().distanceToSqr(job.origin)>1 ||
                !target.same(p)) {
            stop(p);
            info(p,"interrupted");
            return;
        }
        int energy=stored(stack);
        if (target.charging) {
            int amount=target.node.bank.extractEnergy(Rules.DRILL_CAP.get()-energy,false);
            if (amount>0) write(stack,energy+amount);
            if (energy+amount>=Rules.DRILL_CAP.get()) { info(p,"full"); stop(p); return; }
            if (amount==0) { info(p,"dry"); stop(p); return; }
            if (job.progress++%8==0) info(p,"charging",energy+amount,Rules.DRILL_CAP.get());
            return;
        }
        int rate=Rules.DRILL_RATE.get();
        if (energy<rate) { stop(p); info(p,"drill_fill"); return; }
        write(stack,energy-rate);
        if (job.progress%8==0) {
            job.bit.stroke(job.level,target.hit,target.finish(),1.25f);
            PowerGrid.boring(job.level,target.hit,p);
            target.particles(job.level,true);
            info(p,"cut",job.progress*100/job.time,energy-rate);
        }
        int stage=Math.min(9,job.progress*10/job.time);
        if (job.lastStage!=stage) {
            job.lastStage=stage;
            w.destroyBlockProgress(-p.getId()-1,target.root,stage);
        }
        if (++job.progress>=job.time) {
            boolean ok=target.commit(p,true);
            stop(p);
            info(p,ok?"cut_ok":"interrupted");
        }
    }

    static boolean repair(ServerPlayer p,BlockPos hit,ItemStack stack) {
        if (!Part.REPAIR_KIT.clean(stack)) return false;
        Target t=find(p,hit);
        if (t==null || t.charging || Fort.scar(t.initial)==0) return false;
        var w=p.serverLevel();
        var b=ShelterService.forLevel(w).store.at(t.root);
        if (YardPractice.raiding(p) || b!=null && !b.owner().equals(p.getUUID()) || t.node!=null && !t.node.access.owner(p) || !t.same(p)) return false;
        if (!w.setBlock(t.root,t.initial.setValue(Fort.SCAR,0),Block.UPDATE_ALL)) return false;
        stack.consume(1,p);
        w.playSound(null,hit,DeviceSound.event(t.finish(),EquipmentSeries.Signal.SOLDER),SoundSource.BLOCKS,.47f,1f);
        ToolPulse.repair(p,hit);
        info(p,"repaired");
        return true;
    }
}
