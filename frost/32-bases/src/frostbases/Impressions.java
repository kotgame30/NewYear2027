package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** A single short-lived paper exposure. Nearby players receive the appearance of
 * the held sheet but never its pixels. The server takes an image only on request,
 * from the requesting operator's own most recent monitor report. */
final class Impressions extends SavedData {
    static final int WIDTH=64, HEIGHT=36, BYTES=WIDTH*HEIGHT*2;
    private static final String KEY="frostbases_print";
    private static final int MAX=48;
    private record Print(UUID maker,long end,byte[] pixels){}
    private final Map<UUID,Print> live=new HashMap<>();
    private static final Factory<Impressions> FACTORY=new Factory<>(Impressions::new,Impressions::load);
    static Impressions at(ServerLevel w){return w.getDataStorage().computeIfAbsent(FACTORY,"frostbases_prints");}
    private static Impressions load(CompoundTag root,HolderLookup.Provider ignored){
        var box=new Impressions();
        for(var t:root.getList("prints",Tag.TAG_COMPOUND)){
            if(box.live.size()>=MAX)break;
            var n=(CompoundTag)t;
            var frame=n.getByteArray("rgb");
            if(frame.length!=BYTES || !n.hasUUID("sheet") || !n.hasUUID("maker"))continue;
            box.live.put(n.getUUID("sheet"),new Print(n.getUUID("maker"),n.getLong("end"),frame));
        }
        return box;
    }
    @Override public CompoundTag save(CompoundTag root,HolderLookup.Provider ignored){
        var list=new ListTag();
        live.forEach((id,print)->{
            var row=new CompoundTag();
            row.putUUID("sheet",id);row.putUUID("maker",print.maker);
            row.putLong("end",print.end);row.putByteArray("rgb",print.pixels);list.add(row);
        });
        root.putInt("format",1);root.put("prints",list);return root;
    }
    void prune(long now){
        if(live.values().removeIf(q->q.end<=now))setDirty();
    }
    // A reference alone is not a request path. Always resolve the actual stack
    // held by the server player. There is no client request taking an ID.
    static UUID key(ItemStack sheet){
        if(!sheet.is(FrostBases.IMPRESSION.get()) || sheet.getCount()!=1)return null;
        var data=sheet.get(DataComponents.CUSTOM_DATA);
        if(data==null || !data.getUnsafe().hasUUID(KEY))return null;
        return data.getUnsafe().getUUID(KEY);
    }
    record Offer(boolean ready,String label){}
    static Offer status(ServerPlayer p,long now){
        int slot=InventoryPaper.find(p.getInventory());
        if(slot<0)return new Offer(false,"Нужен чистый лист");
        ItemStack paper=p.getInventory().getItem(slot);
        if(paper.getCount()>1 && p.getInventory().getFreeSlot()<0)return new Offer(false,"Освободите слот");
        var photos=at(p.serverLevel());photos.prune(now);
        if(photos.live.size()>=MAX)return new Offer(false,"Кассета занята");
        int used=0;
        long first=Long.MAX_VALUE;
        for(var print:photos.live.values())if(print.maker.equals(p.getUUID())){
            first=Math.min(first,print.end);used++;
        }
        if(used>=Rules.PRINT_LIMIT.get())return new Offer(false,"Через "+Math.max(1,(first-now+1199)/1200)+" мин");
        return new Offer(true,"Снять кадр");
    }
    private static byte[] develop(CompoundTag last){
        int w=last.getInt("width"),h=w*9/16;
        byte[] source=last.getByteArray("rgb");
        if(w<WIDTH || w>128 || w%16!=0 || source.length!=w*h*2)return null;
        // Only sample the already flattened view, never the world or its UI.
        byte[] result=new byte[BYTES];
        int i=0;
        for(int y=0;y<HEIGHT;y++)for(int x=0;x<WIDTH;x++){
            int pos=2*(((2*y+1)*h/(2*HEIGHT))*w+(2*x+1)*w/(2*WIDTH));
            result[i++]=source[pos];result[i++]=source[pos+1];
        }
        return result;
    }
    static boolean expose(Station f,ServerPlayer p,CompoundTag last){
        if(!f.owner(p) || !status(p,f.clock()).ready())return false;
        byte[] pixels=develop(last);
        if(pixels==null)return false;
        int slot=InventoryPaper.find(p.getInventory());
        if(slot<0)return false;
        var stock=p.getInventory().getItem(slot);
        var box=at(p.serverLevel());
        UUID id=UUID.randomUUID();
        var print=new ItemStack(FrostBases.IMPRESSION.get());
        CustomData.update(DataComponents.CUSTOM_DATA,print,t->t.putUUID(KEY,id));
        if(stock.getCount()==1)p.getInventory().setItem(slot,print);
        else{
            int free=p.getInventory().getFreeSlot();
            if(free<0)return false;
            p.getInventory().setItem(free,print);
            stock.shrink(1);
        }
        box.live.put(id,new Print(p.getUUID(),f.service().store.until(1200L*Rules.PRINT_MINUTES.get()),pixels));
        box.setDirty();p.getInventory().setChanged();
        f.n.sound(EquipmentSeries.Signal.PAPER_PRINT);
        return true;
    }
    static final class Sheet extends Item {
        Sheet(){super(new Properties().stacksTo(1));}
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> lines,TooltipFlag flag) {
            BenchNotes.detail(lines,"impression",null);
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand){
            var held=p.getItemInHand(hand);
            if(p instanceof ServerPlayer sp){
                var service=ShelterService.forLevel(w);
                if(service==null || !service.player(sp) || sp.containerMenu!=sp.inventoryMenu ||
                    !sp.containerMenu.getCarried().isEmpty())return InteractionResultHolder.fail(held);
                var box=at(sp.serverLevel());
                box.prune(service.store.now);
                var id=key(held);
                var print=box.live.get(id);
                if(print==null){
                    ShelterService.hint(sp,"Отпечаток выцвел");
                    return InteractionResultHolder.fail(held);
                }
                int left=Math.clamp((print.end-service.store.now+19)/20,1,7200);
                sp.openMenu(new SimpleMenuProvider((window,inv,user)->
                    new PrintMenu(window,sp,hand,id,print.end),Component.translatable("item.frostbases.impression")),
                    buf->{buf.writeByteArray(print.pixels);buf.writeVarInt(left);});
            }
            return InteractionResultHolder.sidedSuccess(held,w.isClientSide);
        }
    }
}
