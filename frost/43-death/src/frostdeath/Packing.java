package frostdeath;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Detached simulation. The same image supplies the preview and the atomic inventory write. */
public final class Packing {
    private final ServerPlayer player;
    private final Inventory image;
    private final List<ItemStack> before=new ArrayList<>();
    private final Map<Outfit.Place,ItemStack> equipment=new LinkedHashMap<>();
    private final int oldHand;
    private CompoundTag roadReceipts;
    void roadReceipts(CompoundTag receipts){roadReceipts=receipts.copy();}
    public Packing(ServerPlayer player){
        this.player=player;
        image=new Inventory(player);
        oldHand=image.selected=player.getInventory().selected;
        for(int i=0;i<image.getContainerSize();i++) {
            var item=player.getInventory().getItem(i);
            before.add(item.copy());
            image.setItem(i,item.copy());
        }
    }
    int ceiling(ItemStack sample){return Math.min(image.getMaxStackSize(),sample.getMaxStackSize());}
    private int put(int i,ItemStack from,int wanted,boolean vacant) {
        ItemStack slot=image.getItem(i);
        if(slot.isEmpty()!=vacant||(!vacant&&!ItemStack.isSameItemSameComponents(slot,from)))return 0;
        int n=Math.min(wanted,ceiling(from)-slot.getCount());
        if(n<=0)return 0;
        image.setItem(i,from.copyWithCount(n+slot.getCount()));
        return n;
    }
    int home(Outfit.Place place,ItemStack src,int want,boolean select){
        if(want<1||want>src.getCount())return 0;
        if(place.extra()){
            if(want!=1||equipment.containsKey(place)||!Outfit.available(player,place,src))return 0;
            equipment.put(place,src.copy());
            return 1;
        }
        if(!place.simple())return 0;
        int i=place.index();
        boolean armour=i>=36&&i<40;
        if(armour&&(!image.getItem(i).isEmpty()||!player.inventoryMenu.getSlot(8-(i-36)).mayPlace(src)))return 0;
        int n=put(i,src,armour?1:want,image.getItem(i).isEmpty());
        if(n>0&&select&&i<9)image.selected=i;
        return n;
    }
    /** For pickups never displace anything. A preferred position is optional. */
    public int insert(ItemStack src,int want,int preferred){
        if(want<1||src.isEmpty()||want>src.getCount())return 0;
        int left=want;
        if(preferred>=0&&preferred<=40)left-=home(Outfit.Place.vanilla(preferred),src,want,false);
        for(int pass=0;pass<2&&left>0;pass++)
            for(int i=0;i<36&&left>0;i++)left-=put(i,src,left,pass==1);
        return want-left;
    }
    boolean consume(ItemStack required){
        if(required.isEmpty())return false;
        for(int i=0;i<36;i++){
            var stack=image.getItem(i);
            if(ItemStack.isSameItemSameComponents(stack,required)&&stack.getCount()>=required.getCount()){
                stack.shrink(required.getCount());return true;
            }
        }
        return false;
    }
    void validate(){
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(player.getInventory().getItem(i),before.get(i)))
            throw new IllegalStateException("Inventory changed during transfer");
        equipment.forEach((place,stack)->{
            if(!Outfit.available(player,place,stack))throw new IllegalStateException("Slot changed during transfer");
        });
    }
    CompoundTag snapshot(){
        validate();
        var out=player.saveWithoutId(new CompoundTag());
        var items=image.save(new ListTag());
        var check=new Inventory(player);
        check.load(items);
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(check.getItem(i),image.getItem(i)))
            throw new IllegalStateException("Unstable player inventory slot "+i);
        if(roadReceipts!=null){
            // The tag in saveWithoutId may still refer to the live persistent data.
            var extra=out.getCompound("NeoForgeData").copy();
            extra.put(RoadNotes.KEY,roadReceipts.copy());out.put("NeoForgeData",extra);
        }
        out.put("Inventory",items);
        out.putInt("SelectedItemSlot",image.selected);
        out.remove("SelectedItem");
        if(!image.getSelected().isEmpty())out.put("SelectedItem",image.getSelected().save(player.registryAccess()));
        equipment.forEach((place,stack)->Outfit.provider(place).stage(player,place,stack,out));
        return out;
    }
    void install(){
        if(roadReceipts!=null)player.getPersistentData().put(RoadNotes.KEY,roadReceipts.copy());
        var inv=player.getInventory();
        for(int i=0;i<before.size();i++)if(!ItemStack.matches(before.get(i),image.getItem(i)))
            inv.setItem(i,image.getItem(i));
        equipment.forEach((place,stack)->{
            var port=Outfit.provider(place);
            port.install(player,place,stack);
            if(!ItemStack.matches(port.worn(player,place),stack))throw new IllegalStateException("Wearable did not match committed image");
        });
        if(image.selected!=oldHand){
            inv.selected=image.selected;
            player.connection.send(new ClientboundSetCarriedItemPacket(inv.selected));
        }
        inv.setChanged();
        player.inventoryMenu.broadcastChanges();
        if(player.containerMenu!=player.inventoryMenu)player.containerMenu.broadcastChanges();
    }
}
