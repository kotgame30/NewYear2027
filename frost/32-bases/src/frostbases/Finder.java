package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;

/** One cell, three bands. Local bearing, alarm receiver and one chosen tag. */
public final class Finder extends Item {
    Finder(){super(new Properties().stacksTo(1));}
    private record Hold(ItemStack item,BlockPos chargeAt,int band,int price){}
    private static final WeakHashMap<ServerPlayer,Hold> HELD=new WeakHashMap<>();
    private static int value(ItemStack s,String key){
        var info=s.get(DataComponents.CUSTOM_DATA);
        return info==null?0:Math.max(0,info.getUnsafe().getInt(key));
    }
    private static int stored(ItemStack s){return Math.min(value(s,"fe"),Rules.FINDER_CAP.get());}
    private static void set(ItemStack item,int amount){
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->{
            t.putInt("fe",amount);t.putInt("capacity",Rules.FINDER_CAP.get());
        });
    }
    static boolean spend(ItemStack s,int cost){
        if(!s.is(FrostBases.FINDER.get()) || stored(s)<cost || cost<=0)return false;
        set(s,stored(s)-cost);return true;
    }
    private static String band(int mode){return mode==0?"Поиск техники":mode==1?"Свой пост":"Метка "+(mode-1);}
    @Override public boolean isBarVisible(ItemStack s){return true;}
    @Override public int getBarColor(ItemStack s){return value(s,"fe")>0?0x5fd3cf:0xff6935;}
    @Override public int getBarWidth(ItemStack s){return Math.clamp(Math.round(13f*value(s,"fe")/Math.max(1,value(s,"capacity"))),0,13);}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.literal(value(s,"fe")+" FE · "+band(value(s,"band"))).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("field.frostbases.band").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("field.frostbases.charge").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("field.frostbases.inspect").withStyle(ChatFormatting.GRAY));
    }
    private static PowerNode power(ServerPlayer p,BlockPos pos){
        var w=p.serverLevel();
        return w.hasChunkAt(pos) && w.getBlockEntity(pos) instanceof PowerNode n && n.bank!=null &&
            (n.type().storage() || n.type()==PowerType.CRANK) && n.permitted(p) && n.livePort()?n:null;
    }
    private InteractionResult begin(ServerPlayer p,InteractionHand hand,ItemStack s,BlockPos target){
        var w=p.serverLevel();
        var service=ShelterService.forLevel(w);
        if(hand!=InteractionHand.MAIN_HAND || service==null || !service.player(p) || p.isUsingItem() ||
                !p.containerMenu.getCarried().isEmpty())return InteractionResult.FAIL;
        HELD.remove(p);
        int mode=Math.min(value(s,"band"),1+Rules.TAG_LIMIT.get());
        if(target!=null && w.hasChunkAt(target) && w.getBlockEntity(target) instanceof PowerNode n){
            if(n.type()==PowerType.MOTH) {
                n.station.coil.arm(p,s);return InteractionResult.CONSUME;
            }
            if(n.type().storage() || n.type()==PowerType.CRANK){
                if(power(p,target)==null){ShelterService.hint(p,"Нужен свой накопитель");return InteractionResult.FAIL;}
                HELD.put(p,new Hold(s,target.immutable(),mode,0));
                p.startUsingItem(hand);return InteractionResult.CONSUME;
            }
        }
        if(p.isShiftKeyDown()){
            if(!p.getOffhandItem().isEmpty()) {
                Marks.inspect(p,p.getOffhandItem());return InteractionResult.CONSUME;
            }
            int next=(mode+1)%(2+Rules.TAG_LIMIT.get());
            CustomData.update(DataComponents.CUSTOM_DATA,s,t->t.putInt("band",next));
            p.playNotifySound(SoundEvents.LEVER_CLICK,SoundSource.PLAYERS,.3f,1.3f);
            ShelterService.hint(p,band(next)+" · удерживайте ПКМ");
            p.getCooldowns().addCooldown(this,6);
            return InteractionResult.CONSUME;
        }
        int skill=FieldTraining.points(FieldTraining.Task.SURVEY,p,p.blockPosition());
        int cost=Math.max(1,Rules.SCAN_COST.get()*(100-5*skill)/100);
        if(stored(s)<cost){
            ShelterService.hint(p,"Разряжен · удерживайте на своём накопителе");
            return InteractionResult.FAIL;
        }
        HELD.put(p,new Hold(s,null,mode,cost));
        p.startUsingItem(hand);return InteractionResult.CONSUME;
    }
    @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand){
        ItemStack stack=p.getItemInHand(hand);
        return new InteractionResultHolder<>(p instanceof ServerPlayer sp?begin(sp,hand,stack,null):InteractionResult.SUCCESS,stack);
    }
    @Override public InteractionResult useOn(UseOnContext ctx){
        return ctx.getPlayer() instanceof ServerPlayer sp?begin(sp,ctx.getHand(),ctx.getItemInHand(),ctx.getClickedPos()):InteractionResult.SUCCESS;
    }
    @Override public int getUseDuration(ItemStack s,LivingEntity e){return 72000;}
    @Override public UseAnim getUseAnimation(ItemStack s){return UseAnim.NONE;}
    @Override public void releaseUsing(ItemStack s,Level w,LivingEntity e,int left){if(e instanceof ServerPlayer p)HELD.remove(p);}
    @Override public void onUseTick(Level w,LivingEntity e,ItemStack s,int left){
        if(!(e instanceof ServerPlayer p))return;
        var hold=HELD.get(p);
        var service=ShelterService.forLevel(w);
        if(hold==null || p.getMainHandItem()!=s || hold.item!=s || service==null || !service.player(p)){
            HELD.remove(p);p.stopUsingItem();return;
        }
        int ticks=72000-left;
        if(hold.chargeAt!=null){
            PowerNode n=power(p,hold.chargeAt);
            if(n==null){p.stopUsingItem();return;}
            int fe=stored(s),cap=Rules.FINDER_CAP.get();
            int amount=n.bank.extractEnergy(cap-fe,false);
            if(amount>0)set(s,fe+amount);
            if(ticks%8==0 || fe+amount==cap)
                ShelterService.hint(p,(amount==0 && fe<cap?"Нет отдачи · ":"Заряд · ")+(fe+amount)+" / "+cap+" FE");
            if(fe+amount>=cap)p.stopUsingItem();
            return;
        }
        if(ticks==0)new FieldPing(band(hold.band),"Настройка…",-1,0).send(p);
        if(ticks<15 || (ticks-15)%16!=0)return;
        if(!spend(s,hold.price)){
            ShelterService.hint(p,"Батарея пуста");p.stopUsingItem();return;
        }
        FieldPing ping=hold.band>1?Marks.listen(p,hold.band-2):Radio.listen(p,hold.band==1);
        ping.send(p);
        if(ping.bars()>0) p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,.33f,.65f+ping.bars()*.19f);
    }
}
