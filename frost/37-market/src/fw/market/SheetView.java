package fw.market;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** Read-only adapter for Field Atlas 0.9.0. No folio, names, locations or ids in a wire view. */
record SheetView(int revision,String text) {
    private static boolean reported;
    private static Object field(Object o,String name)throws ReflectiveOperationException{
        var f=o.getClass().getDeclaredField(name);f.setAccessible(true);return f.get(o);
    }
    private static Map<?,?> contents(Object o,String name)throws ReflectiveOperationException{
        return (Map<?,?>)field(o,name);
    }
    static SheetView inspect(ServerPlayer p,int slot,ItemStack item){
        if(!Cash.sheet(item)||item.getCount()!=1)return null;
        try{
            var tag=item.get(DataComponents.CUSTOM_DATA).copyTag();
            UUID id=tag.getUUID("frost_carrier");
            if(!Set.of("frost_carrier","frost_wax").containsAll(tag.getAllKeys()))return null;
            var service=Class.forName("privateatlas.FolioService");
            var locate=service.getDeclaredMethod("locate",ServerPlayer.class,UUID.class);
            var exclusive=service.getDeclaredMethod("exclusive",ServerPlayer.class,UUID.class);
            locate.setAccessible(true);exclusive.setAccessible(true);
            if((int)locate.invoke(null,p,id)!=Bag.real(slot)||!(boolean)exclusive.invoke(null,p,id))return null;
            var get=Class.forName("privateatlas.FolioStore").getDeclaredMethod("get",MinecraftServer.class);
            get.setAccessible(true);
            var store=get.invoke(null,p.getServer());
            var writable=store.getClass().getDeclaredMethod("writable");writable.setAccessible(true);
            if(!(boolean)writable.invoke(store))return null;
            Object book=contents(store,"volumes").get(id);
            if(book==null||!(boolean)field(book,"sheet")||(boolean)field(book,"archive"))return null;
            int trails=0,stops=0,marks=0,plans=0,tiles=0;
            for(var page:contents(book,"pages").values()){
                marks+=contents(page,"pins").size();plans+=contents(page,"plans").size();
                tiles+=contents(page,"land").size();
                for(var path:contents(page,"routes").values()){
                    trails++;stops+=(int)field(path,"total");
                }
            }
            String kind=switch(tag.getByte("frost_wax")){
                case 2->"Область";case 3->"План";case 4->"Маршрут";case 5->"Путеводитель с печатью";
                default->"Печатный лист";
            };
            String volume=(trails>0?"\nМаршрутов "+trails+" · этапов "+stops:"")+
                (marks>0?"\nОтметок "+marks:"")+(plans>0?"\nПланов "+plans:"")+(tiles>0?"\nУчастков "+tiles:"");
            if(volume.isEmpty())return null;
            return new SheetView((int)field(book,"revision"),kind+volume);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError unavailable){
            if(!reported){
                reported=true;
                com.mojang.logging.LogUtils.getLogger().warn("FrostMarket SheetView.inspect: expected Field Atlas 0.9.0 FolioService.locate/exclusive and FolioStore.get().volumes",unavailable);
            }
            return null;
        }
    }
}
