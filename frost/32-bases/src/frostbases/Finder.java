package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.Entity;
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
    private record Socket(ItemStack item,BlockPos at){}
    private static final WeakHashMap<ServerPlayer,Socket> PORT=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Session> AIR=new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer,Long> BELLS=new WeakHashMap<>();
    private static final class Session {
        final ItemStack receiver;
        final int band,price;
        long last,due;
        boolean tracking;
        int missing;
        Session(ItemStack s,int band,int price,long now){
            receiver=s;this.band=band;this.price=price;last=now;due=now+3;
        }
    }
    private static int value(ItemStack s,String key){
        var info=s.get(DataComponents.CUSTOM_DATA);
        return info==null?0:Math.max(0,info.getUnsafe().getInt(key));
    }
    static int stored(ItemStack s){return Math.min(value(s,"fe"),Rules.FINDER_CAP.get());}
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
    static int tuning(ItemStack rx){return Math.min(value(rx,"band"),1+Rules.TAG_LIMIT.get());}
    static boolean antenna(ItemStack rx){return value(rx,"aerial")>0;}
    static boolean watch(ItemStack rx){return value(rx,"watch")>0;}
    static int price(ServerPlayer p,ItemStack rx){
        int skill=FieldTraining.points(FieldTraining.Task.SURVEY,p,p.blockPosition());
        return Math.max(1,Rules.SCAN_COST.get()*(antenna(rx)?2:1)*(100-5*skill)/100);
    }
    static void setBand(ItemStack rx,int next){
        CustomData.update(DataComponents.CUSTOM_DATA,rx,t->t.putInt("band",next));
    }
    static void configure(ItemStack rx,boolean antenna,boolean watch){
        CustomData.update(DataComponents.CUSTOM_DATA,rx,t->{
            if(antenna)t.putInt("aerial",1);else t.remove("aerial");
            if(watch)t.putInt("watch",1);else t.remove("watch");
        });
    }
    // Called only by the explicit retry of the private, offline drill.
    static void repeat(ServerPlayer p){BELLS.remove(p);}
    static boolean alert(ServerPlayer p,ItemStack s,String text,int bars){
        long now=p.level().getGameTime();
        long last=BELLS.getOrDefault(p,-100L);
        if(now>=last && now-last<54)return true;
        if(!spend(s,price(p,s)))return false;
        BELLS.put(p,now);p.getInventory().setChanged();
        new FieldPing("ТРЕВОГА",text,-1,bars).send(p);
        p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(),SoundSource.PLAYERS,.6f,.88f);
        return true;
    }
    static boolean start(ServerPlayer p,ItemStack rx){
        int band=tuning(rx),cost=price(p,rx);
        if(stored(rx)<cost || rx!=p.getMainHandItem())return false;
        p.closeContainer();
        AIR.put(p,new Session(rx,band,cost,p.level().getGameTime()));
        p.playNotifySound(SoundEvents.LEVER_CLICK,SoundSource.PLAYERS,.27f,1.31f);
        return true;
    }
    @Override public void inventoryTick(ItemStack s,Level level,Entity carrier,int slot,boolean selected){
        if(!(carrier instanceof ServerPlayer p))return;
        Session session=AIR.get(p);
        if(session==null || session.receiver!=s)return;
        long now=level.getGameTime();
        var service=ShelterService.forLevel(level);
        if(!selected || p.getMainHandItem()!=s || p.containerMenu!=p.inventoryMenu || service==null ||
            !service.player(p) || now<session.last || now-session.last>3 || tuning(s)!=session.band){
            AIR.remove(p);return;
        }
        session.last=now;
        if(now<session.due)return;
        session.due=now+16;
        if(!spend(s,session.price)){
            AIR.remove(p);ShelterService.hint(p,"Приёмник разряжен");return;
        }
        var ping=Radio.listen(p,session.band,antenna(s));
        ping.send(p);
        // Use the same paid observation that drives the eight-way dial.
        // No sound at the transmitter, no extra query, no notification
        // about the carrier. A clipped item still on the operator (sector 8)
        // is not an acquisition. Drop lock only after two missed readings.
        boolean remote=session.band>=2 && ping.bars()>0 && ping.sector()>=0 && ping.sector()<8;
        boolean lock=remote && !session.tracking;
        if(remote){
            session.tracking=true;
            session.missing=0;
        }else if(session.tracking && ++session.missing>=2)session.tracking=false;
        if(lock)p.playNotifySound(DeviceSound.event(EquipmentSeries.STANDARD,EquipmentSeries.Signal.RADIO_LOCK),
            SoundSource.PLAYERS,.46f,1f);
        else if(ping.bars()>0)p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,
            session.band>=2?.14f:.21f,.65f+ping.bars()*.19f);
    }
    @Override public boolean isBarVisible(ItemStack s){return true;}
    @Override public int getBarColor(ItemStack s){return value(s,"fe")>0?0x5fd3cf:0xff6935;}
    @Override public int getBarWidth(ItemStack s){return Math.clamp(Math.round(13f*value(s,"fe")/Math.max(1,value(s,"capacity"))),0,13);}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.literal(value(s,"fe")+" FE · "+band(value(s,"band"))).withStyle(ChatFormatting.AQUA));
        if(antenna(s))lines.add(Component.literal("Направленная антенна").withStyle(ChatFormatting.GOLD));
        if(watch(s))lines.add(Component.literal("Дежурный приём на поясе").withStyle(ChatFormatting.GREEN));
        BenchNotes.detail(lines,"finder",null);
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
        PORT.remove(p);AIR.remove(p);
        if(target!=null && w.hasChunkAt(target) && w.getBlockEntity(target) instanceof PowerNode n){
            if(n.type()==PowerType.MOTH) {
                n.station.coil.arm(p,s);return InteractionResult.CONSUME;
            }
            if(n.type().storage() || n.type()==PowerType.CRANK){
                if(power(p,target)==null){ShelterService.hint(p,"Нужен свой накопитель");return InteractionResult.FAIL;}
                PORT.put(p,new Socket(s,target.immutable()));
                p.startUsingItem(hand);return InteractionResult.CONSUME;
            }
        }
        ReceiverMenu.open(p,s);return InteractionResult.CONSUME;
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
    @Override public void releaseUsing(ItemStack s,Level w,LivingEntity e,int left){if(e instanceof ServerPlayer p)PORT.remove(p);}
    @Override public void onUseTick(Level w,LivingEntity e,ItemStack s,int left){
        if(!(e instanceof ServerPlayer p))return;
        var port=PORT.get(p);
        var service=ShelterService.forLevel(w);
        if(port==null || p.getMainHandItem()!=s || port.item!=s || service==null || !service.player(p)){
            PORT.remove(p);p.stopUsingItem();return;
        }
        PowerNode n=power(p,port.at);
        if(n==null){PORT.remove(p);p.stopUsingItem();return;}
        int fe=stored(s),cap=Rules.FINDER_CAP.get();
        int amount=n.bank.extractEnergy(cap-fe,false);
        if(amount>0)set(s,fe+amount);
        if(left%8==0 || fe+amount==cap)
            ShelterService.hint(p,(amount==0 && fe<cap?"Нет отдачи · ":"Заряд · ")+(fe+amount)+" / "+cap+" FE");
        if(fe+amount>=cap){PORT.remove(p);p.stopUsingItem();}
    }
}
