package fw.market;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** A sealed consignment. Components, quantity and the serial live in the
 * same journal as payment. A screen is only a view of that consignment. */
final class ClaimTray {
    private ClaimTray(){}
    static CompoundTag seal(CompoundTag root,ServerPlayer p,List<ItemStack> goods,boolean choose){
        if(goods.isEmpty()||goods.size()>8)throw new IllegalArgumentException("Invalid tray size");
        int serial=Math.incrementExact(root.getInt("traySerial"));
        root.putInt("traySerial",serial);
        var row=new CompoundTag();
        row.putInt("number",serial);row.putUUID("owner",p.getUUID());row.putUUID("job",UUID.randomUUID());
        row.putInt("size",goods.size());row.putBoolean("choice",choose);
        for(int i=0;i<goods.size();i++){
            var stack=goods.get(i);
            if(stack.isEmpty()||stack.getCount()>stack.getMaxStackSize())throw new IllegalArgumentException("Invalid goods");
            row.put("goods"+i,stack.save(p.registryAccess()));
        }
        return row;
    }
    static boolean belongs(CompoundTag row,ServerPlayer p){
        return row.hasUUID("job")&&row.hasUUID("owner")&&row.getUUID("owner").equals(p.getUUID());
    }
    static boolean open(CompoundTag row){return row.hasUUID("job")&&!row.getBoolean("taken");}
    static ItemStack load(ServerPlayer p,CompoundTag row,int index){
        return ItemStack.parse(p.registryAccess(),row.getCompound("goods"+index)).orElse(ItemStack.EMPTY);
    }
    static boolean visible(CompoundTag row,int i){
        return !row.getBoolean("taken")||!row.getBoolean("choice")||row.getInt("index")==i;
    }
    static void view(JsonObject form,ServerPlayer p,CompoundTag row){
        if(!belongs(row,p))return;
        form.addProperty("serial",row.getInt("number"));form.addProperty("taken",row.getBoolean("taken"));
        form.addProperty("choose",row.getBoolean("choice"));
        var items=new ArrayList<ItemStack>();
        for(int i=0;i<row.getInt("size");i++)if(visible(row,i))items.add(load(p,row,i));
        describe(form,items);
    }
    static void describe(JsonObject form,List<ItemStack> goods){
        var items=new JsonArray();
        for(var item:goods){
            var cell=new JsonObject();boolean missing=item.isEmpty();
            cell.addProperty("item",missing?"minecraft:barrier":Cash.id(item));
            cell.addProperty("count",item.getCount());
            cell.addProperty("label",missing?"Ожидает возврата мода":item.getHoverName().getString());
            // Dedicated servers have English language tables. A translated name
            // belongs to the viewer. Keep hand-written names on sealed rewards.
            if(!missing&&item.getHoverName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tr
                &&tr.getArgs().length==0)cell.addProperty("lang",tr.getKey());
            cell.addProperty("foil",item.hasFoil());
            items.add(cell);
        }
        form.add("items",items);
    }
    /** Must be called inside Ledger.commit on its staged inventory. No partial pickup. */
    static String take(CompoundTag root,ServerPlayer p,Bag bag,CompoundTag row,UUID expected,int index,String source,String fact){
        if(!open(row)||!belongs(row,p)||!row.getUUID("job").equals(expected))return "Эта партия уже выдана.";
        int size=row.getInt("size");
        if(size<1||size>8||index>=size||index< -1||row.getBoolean("choice")!=(index>=0))return "Проверь выбор.";
        String item="";int count=0;
        for(int i=0;i<size;i++){
            if(index>=0&&i!=index)continue;
            var stack=load(p,row,i);
            if(stack.isEmpty())return "В этой сборке нет предмета. Номер сохранён.";
            if(!bag.add(stack))return "Освободи место в инвентаре. Партия подождёт.";
            if(item.isEmpty())item=Cash.id(stack);
            count+=stack.getCount();
        }
        row.putBoolean("taken",true);row.putInt("index",index);
        MarketEvents.record(root,expected,p.getUUID(),fact,source,item,count,"collected",0,0);
        return null;
    }
}
