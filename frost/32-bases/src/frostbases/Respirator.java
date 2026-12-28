package frostbases;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/** The same serialised, finite cartridge is used in the mask and exhaust.
 * This is ordinary head equipment with no armour attributes or extra slot. */
public final class Respirator extends Item implements Equipable {
    public static final int CAPACITY=384;
    private static final String KEY="airLife";
    private record Breath(ItemStack mask,long until){}
    private static final Map<ServerPlayer,Breath> NEXT=new WeakHashMap<>();
    Respirator(){super(new Properties().stacksTo(1));}
    @Override public EquipmentSlot getEquipmentSlot(){return EquipmentSlot.HEAD;}
    @Override public EquipmentSlot getEquipmentSlot(ItemStack stack){return EquipmentSlot.HEAD;}
    @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand){
        var held=p.getItemInHand(hand);
        if(!p.getItemBySlot(EquipmentSlot.HEAD).isEmpty()){
            if(p instanceof ServerPlayer sp)ShelterService.hint(sp,"Сними шлем · респиратор занимает его место");
            return InteractionResultHolder.fail(held);
        }
        return swapWithEquipmentSlot(this,w,p,hand);
    }
    public static int left(ItemStack item){
        if(item.isEmpty() || item.getCount()!=1 && !(item.getItem() instanceof Cartridge))return 0;
        var data=item.get(DataComponents.CUSTOM_DATA);
        if(data==null || !data.getUnsafe().contains(KEY))
            return item.getItem() instanceof Cartridge?CAPACITY:0;
        return Math.clamp(data.getUnsafe().getInt(KEY),0,CAPACITY);
    }
    private static void set(ItemStack item,int amount){
        CustomData.update(DataComponents.CUSTOM_DATA,item,t->t.putInt(KEY,Math.clamp(amount,0,CAPACITY)));
    }
    static int percent(int n){return Math.clamp((n*100+CAPACITY-1)/CAPACITY,0,100);}
    static ItemStack cartridge(int n){
        if(n<=0)return ItemStack.EMPTY;
        var stack=new ItemStack(FrostBases.FILTER.get());
        if(n<CAPACITY)set(stack,n);
        return stack;
    }
    static boolean clean(ItemStack item){
        if(!(item.getItem() instanceof Cartridge) || left(item)<=0)return false;
        for(var part:item.getComponentsPatch().entrySet())if(part.getKey()!=DataComponents.CUSTOM_DATA)return false;
        var tag=item.get(DataComponents.CUSTOM_DATA);
        if(tag==null)return true;
        var data=tag.getUnsafe();
        return data.getAllKeys().equals(Set.of(KEY)) && data.contains(KEY,net.minecraft.nbt.Tag.TAG_INT) &&
            data.getInt(KEY)>0 && data.getInt(KEY)<CAPACITY;
    }
    /** One breath interval per wearer, even when two plumes overlap.
     * Breathing protection never stops foot contact or removes visible fog. */
    static boolean breathe(ServerPlayer p,long now){
        var mask=p.getItemBySlot(EquipmentSlot.HEAD);
        if(!(mask.getItem() instanceof Respirator))return false;
        // A final paid breath covers every plume in its interval, only with this mask.
        var last=NEXT.get(p);
        if(last!=null && last.mask()==mask && last.until()>now)return true;
        int n=left(mask);
        if(n<=0)return false;
        NEXT.put(p,new Breath(mask,now+10));
        if(p.hasInfiniteMaterials())return true;
        int after=Math.max(0,n-4);
        set(mask,after);
        p.getInventory().setChanged();
        if(after==0)ShelterService.hint(p,"Фильтр исчерпан · выйди из облака");
        else if(n==CAPACITY || n>CAPACITY/4 && after<=CAPACITY/4 || n>CAPACITY/10 && after<=CAPACITY/10)
            ShelterService.hint(p,"Фильтр · "+percent(after)+" % · смола остаётся на полу");
        return true;
    }
    private static void info(ItemStack s,List<Component> out){
        int n=left(s);
        out.add(Component.literal(n==0?"Нет рабочего фильтра":"Фильтр · "+percent(n)+" %").withStyle(n<=CAPACITY/4?ChatFormatting.GOLD:ChatFormatting.AQUA));
    }
    private static int colour(ItemStack s){return left(s)>CAPACITY/4?0x56ccb5:0xf28c4c;}
    private static int width(ItemStack s){return (left(s)*13+CAPACITY-1)/CAPACITY;}
    @Override public boolean isBarVisible(ItemStack s){return true;}
    @Override public int getBarColor(ItemStack s){return colour(s);}
    @Override public int getBarWidth(ItemStack s){return width(s);}
    @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> out,TooltipFlag flags){
        info(s,out);
        out.add(Component.literal("Надень вместо шлема. Затем используй фильтр в руке.").withStyle(ChatFormatting.GRAY));
        out.add(Component.literal("Защита от вдыхания. Дым закрывает обзор, смола липнет к ногам.").withStyle(ChatFormatting.GRAY));
    }

    public static final class Cartridge extends Item {
        Cartridge(){super(new Properties().stacksTo(16));}
        @Override public boolean isBarVisible(ItemStack s){return left(s)<CAPACITY;}
        @Override public int getBarColor(ItemStack s){return colour(s);}
        @Override public int getBarWidth(ItemStack s){return width(s);}
        @Override public void appendHoverText(ItemStack s,TooltipContext ctx,List<Component> out,TooltipFlag flags){
            info(s,out);
            out.add(Component.literal("ПКМ в воздухе · вставить в надетый респиратор").withStyle(ChatFormatting.GRAY));
            out.add(Component.literal("ПКМ по рукояти машины · улавливать смесь").withStyle(ChatFormatting.GRAY));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level w,Player p,InteractionHand hand){
            var held=p.getItemInHand(hand);
            var mask=p.getItemBySlot(EquipmentSlot.HEAD);
            if(!(mask.getItem() instanceof Respirator) || mask.getCount()!=1 || !clean(held)){
                if(p instanceof ServerPlayer sp)ShelterService.hint(sp,"Надень респиратор и возьми рабочий фильтр");
                return InteractionResultHolder.fail(held);
            }
            if(p instanceof ServerPlayer sp){
                var service=ShelterService.forLevel(w);
                if(service==null || !service.player(sp) || !p.containerMenu.getCarried().isEmpty())return InteractionResultHolder.fail(held);
                int old=left(mask),replacement=left(held);
                if(old>=replacement){
                    ShelterService.hint(sp,"В маске уже стоит фильтр · "+percent(old)+" %");
                    return InteractionResultHolder.fail(held);
                }
                set(mask,replacement);NEXT.remove(sp);
                if(!sp.hasInfiniteMaterials()){
                    if(held.getCount()==1)sp.setItemInHand(hand,cartridge(old));
                    else{
                        held.shrink(1);
                        if(old>0)Fittings.give(sp,cartridge(old));
                    }
                }
                p.getInventory().setChanged();
                ShelterService.hint(sp,"Респиратор · "+percent(replacement)+" % · фильтр установлен");
            }
            return InteractionResultHolder.sidedSuccess(p.getItemInHand(hand),w.isClientSide);
        }
    }
}
