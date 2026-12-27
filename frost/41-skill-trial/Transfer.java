package qa.skills;
import java.nio.file.*;
import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.SavedData;
import static qa.skills.Probe.*;
import static qa.skills.Interactions.*;

/** Detached inventory fixture, private survey atlas, northern atlas and campaign history.
 * Does not read/write login data. Fresh test copies, real storage, fixed synthetic actors. */
@SuppressWarnings("unchecked")
final class Transfer implements Trial.Extra {
    static final UUID PIN=UUID.fromString("12340000-0000-0000-0000-000000000041");
    public boolean run(Trial t,int tick)throws Exception{
        if(tick>0)return true;
        boolean before=name.equals("bridge-before");
        Handover.run(t);
        var inv=t.a.getInventory();
        inv.clearContent();
        var path=Path.of("Frost1211","qa-synthetic-items.nbt");
        if(before){
            inv.setItem(0,(ItemStack)call(SERVICE,"fresh",new Class[]{ServerPlayer.class,int.class},t.a,7101));
            inv.setItem(1,new ItemStack(Items.DIAMOND_SWORD));
            inv.getItem(1).setDamageValue(213);
            inv.setItem(2,new ItemStack(Items.IRON_INGOT,18));
            inv.setItem(3,new ItemStack(Items.BREAD,7));
            inv.setItem(40,new ItemStack(Items.SHIELD));
            var tag=new CompoundTag();tag.put("items",inv.save(new ListTag()));NbtIo.writeCompressed(tag,path);
        }else inv.load(NbtIo.readCompressed(path,NbtAccounter.unlimitedHeap()).getList("items",Tag.TAG_COMPOUND));
        var key=(UUID)call(PRIVATE,"key",new Class[]{ItemStack.class},inv.getItem(0));
        var db=call("privateatlas.FolioStore","get",new Class[]{MinecraftServer.class},t.w.getServer());
        Object folio=((Map<?,?>)field(db,"volumes")).get(key);
        var page=call(folio,"page",new Class[]{ResourceLocation.class},t.w.dimension().location());
        var pins=(Map<UUID,Object>)field(page,"pins");
        var land=(Map<Long,Object>)field(page,"land");
        if(before){
            var ink=field("privateatlas.Folio$Ink","EMPTY");
            var no=new UUID(0,0);
            var pin=construct("privateatlas.Folio$Pin",new Class[]{UUID.class,int.class,String.class,int.class,int.class,boolean.class,ink.getClass(),UUID.class},
                    PIN,4,"Вход под снегом",1696,-1568,true,ink,no);
            pins.put(PIN,pin);
            land.put(0L,construct("privateatlas.Folio$Terrain",new Class[]{ResourceLocation.class,long.class},
                    ResourceLocation.parse("minecraft:snowy_plains"),0x50005000500050L));
            call(db,"put",new Class[]{UUID.class,folio.getClass()},key,folio);
        }
        var mark=pins.get(PIN);
        row("inventorySave","fieldBook",key.toString(),"pin",mark==null?"-":field(mark,"title"),"tiles",land.size(),
           "holder",call(SERVICE,"locate",LOCATE,t.a,key),"other",call(SERVICE,"locate",LOCATE,t.b,key),
           "blade",inv.getItem(1).is(Items.DIAMOND_SWORD),"wear",inv.getItem(1).getDamageValue(),
           "iron",inv.getItem(2).getCount(),"bread",inv.getItem(3).getCount(),"shield",inv.getItem(40).is(Items.SHIELD));
        t.finish();return true;
    }
}
