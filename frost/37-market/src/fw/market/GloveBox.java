package fw.market;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short, interruptible uses. No potion, stat bonus, passive income or scripted words. */
final class GloveBox {
    private enum Kind {
        PACK("rainy_pack",16,19,UseAnim.CUSTOM),
        GLASS("house_reserve",8,33,UseAnim.DRINK),
        SMOKE("cigarette",16,41,UseAnim.TOOT_HORN);
        final String id;
        final int max,ticks;
        final UseAnim anim;
        Kind(String id,int max,int ticks,UseAnim anim){this.id=id;this.max=max;this.ticks=ticks;this.anim=anim;}
    }
    static void register(DeferredRegister<Item> items){
        for(var kind:Kind.values())items.register(kind.id,()->new Prop(kind));
        items.register("paper_case",()->new Item(new Item.Properties().stacksTo(16)){
            @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
                info.add(Component.translatable("tooltip.frostmarket.paper_case").withColor(0xe4b65d));
            }
        });
    }
    private static ItemStack model(String id,int count){
        return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("frostmarket",id)),count);
    }
    private static final String SPACE="space",CHANGED="changed";
    private static final class Prop extends Item {
        final Kind kind;
        Prop(Kind kind){super(new Properties().stacksTo(kind.max));this.kind=kind;}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> info,TooltipFlag f){
            info.add(Component.translatable("tooltip.frostmarket."+kind.id).withColor(0xe4b65d));
            if(kind!=Kind.SMOKE)info.add(Component.translatable("tooltip.frostmarket."+kind.id+"_trade").withColor(0x9ac4b2));
        }
        @Override public UseAnim getUseAnimation(ItemStack s){return kind.anim;}
        @Override public int getUseDuration(ItemStack s,LivingEntity who){return kind.ticks;}
        private static int slot(Player p,InteractionHand h){return h==InteractionHand.OFF_HAND?36:p.getInventory().selected;}
        private boolean dry(Player p){return kind!=Kind.SMOKE||!p.isUnderWater()&&!p.isInLava();}
        private String change(Bag b,int slot,ItemStack expected){
            var held=b.get(slot);
            if(held.isEmpty()||!held.is(this)||!ItemStack.matches(expected,held))return CHANGED;
            held.shrink(1);
            if(kind==Kind.SMOKE)return null;
            ItemStack out=kind==Kind.PACK?model("cigarette",4):new ItemStack(Items.GLASS_BOTTLE);
            if(out.isEmpty())return CHANGED;
            if(held.isEmpty())b.set(slot,out);
            else if(!b.add(out))return SPACE;
            if(kind==Kind.PACK){
                var wrapper=model("paper_case",1);
                if(wrapper.isEmpty()||!b.add(wrapper))return SPACE;
            }
            return null;
        }
        private void room(ServerPlayer p,String reason){
            if(!SPACE.equals(reason))return;
            p.displayClientMessage(Component.translatable(kind==Kind.GLASS?
                    "use.frostmarket.no_glass":"use.frostmarket.no_case"),true);
            p.getCooldowns().addCooldown(this,12);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var held=player.getItemInHand(hand);
            if(player.isSpectator()||!dry(player)||player.getCooldowns().isOnCooldown(this))return InteractionResultHolder.fail(held);
            if(player instanceof ServerPlayer p&&!p.isCreative()){
                if(!Market.ready(p)||Page.busy(p))return InteractionResultHolder.fail(held);
                String reason=change(Bag.of(p),slot(p,hand),held);
                if(reason!=null){room(p,reason);return InteractionResultHolder.fail(held);}
            }
            player.startUsingItem(hand);
            return InteractionResultHolder.consume(held);
        }
        private static void sound(ServerPlayer p,SoundEvent effect,float volume,float pitch){
            p.serverLevel().playSound(null,p.getX(),p.getEyeY()-.26,p.getZ(),effect,SoundSource.PLAYERS,volume,pitch);
        }
        private static Vec3 lip(ServerPlayer p){
            var look=p.getLookAngle();
            var point=p.getEyePosition().add(0,-.173,0);
            var end=point.add(look.scale(.38));
            return p.level().clip(new net.minecraft.world.level.ClipContext(point,end,
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getLocation();
        }
        @Override public void onUseTick(Level level,LivingEntity who,ItemStack s,int left){
            if(!(who instanceof ServerPlayer p))return;
            if(!dry(p)||!p.isCreative()&&(!Market.ready(p)||Page.busy(p))){p.stopUsingItem();return;}
            int t=kind.ticks-left;
            switch(kind){
                case PACK->{
                    if(t==3)sound(p,SoundEvents.BOOK_PAGE_TURN,.44f,.83f);
                    if(t==13)sound(p,SoundEvents.BUNDLE_REMOVE_ONE,.34f,1.31f);
                }
                case GLASS->{
                    if(t==5)sound(p,SoundEvents.BOTTLE_FILL,.26f,1.68f);
                    if(t==9)sound(p,SoundEvents.CHICKEN_EGG,.20f,1.5f);
                }
                case SMOKE->{
                    if(t==7)sound(p,SoundEvents.FLINTANDSTEEL_USE,.23f,1.48f);
                    if(t==12||t==19||t==25||t==29){
                        var e=lip(p);
                        if(t==12)p.serverLevel().sendParticles(ParticleTypes.SMALL_FLAME,e.x,e.y,e.z,1,0,0,0,.001);
                        else p.serverLevel().sendParticles(ParticleTypes.SMOKE,e.x,e.y,e.z,1,.012,.008,.012,.004);
                    }
                }
            }
        }
        @Override public ItemStack finishUsingItem(ItemStack stack,Level level,LivingEntity who){
            if(!(who instanceof ServerPlayer p))return stack;
            var hand=p.getUsedItemHand();
            var expected=stack.copy();
            if(!p.isAlive()||!dry(p)||!ItemStack.matches(expected,p.getItemInHand(hand)))return p.getItemInHand(hand);
            if(!p.isCreative()){
                int pos=slot(p,hand);
                String reason=Ledger.commit(p,(root,b)->Page.busy(p)?CHANGED:change(b,pos,expected));
                if(reason!=null){room(p,reason);return p.getItemInHand(hand);}
            }
            if(kind!=Kind.SMOKE&&Foma.live!=null)Foma.live.voice.opened(Foma.live,p,kind==Kind.PACK?"pack":"drink");
            p.awardStat(Stats.ITEM_USED.get(this));
            p.getCooldowns().addCooldown(this,kind==Kind.SMOKE?32:11);
            switch(kind){
                case PACK->{
                    p.getCooldowns().addCooldown(model("cigarette",1).getItem(),12);
                    sound(p,SoundEvents.BUNDLE_DROP_CONTENTS,.34f,1.24f);
                }
                case GLASS->{
                    sound(p,SoundEvents.BOTTLE_EMPTY,.28f,1.43f);
                    p.getCooldowns().addCooldown(Items.GLASS_BOTTLE,8);
                }
                case SMOKE->{
                    var e=lip(p);var w=p.serverLevel();
                    var v=p.getLookAngle().scale(.048);
                    w.sendParticles(ParticleTypes.SMOKE,e.x,e.y,e.z,0,v.x,v.y+.016,v.z,1);
                    w.sendParticles(ParticleTypes.SMOKE,e.x,e.y+.02,e.z,5,.048,.025,.048,.019);
                    sound(p,SoundEvents.FIRE_EXTINGUISH,.12f,1.04f);
                }
            }
            // LivingEntity.completeUsingItem installs the return value in this same hand.
            // Returning the original stack here would undo just one half of the operation.
            return p.getItemInHand(hand);
        }
    }
}
