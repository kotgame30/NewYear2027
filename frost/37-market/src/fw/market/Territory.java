package fw.market;

import java.lang.reflect.*;
import java.nio.file.Files;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.fml.ModList;

/** Read-only, optional FrostBases 0.10. A disabled or missing reader may never
 * silently authorize a change in a world that actually contains a base store. */
final class Territory {
    private static Method service,at,reserved;
    private static Field store;
    private static boolean tried;
    private static void discover(){
        if(tried)return;
        tried=true;
        if(!ModList.get().isLoaded("frostbases"))return;
        try{
            Class<?> type=Class.forName("frostbases.ShelterService");
            var get=type.getDeclaredMethod("forLevel",Level.class);
            store=type.getDeclaredField("store");
            at=store.getType().getDeclaredMethod("at",BlockPos.class);
            reserved=type.getDeclaredMethod("reserved",BlockPos.class);
            for(AccessibleObject member:new AccessibleObject[]{get,store,at,reserved})member.setAccessible(true);
            service=get;
        }catch(ReflectiveOperationException|RuntimeException|LinkageError incompatible){
            System.err.println("[FrostMarket] FrostBases lookup unavailable. Placement in claimed worlds disabled.");
        }
    }
    interface Check { boolean blocked(BlockPos at); }
    static Check bases(ServerLevel w,boolean respectCampaign){
        if(w.dimension()!=Level.OVERWORLD)return pos->false;
        discover();
        try{
            var s=service==null?null:service.invoke(null,w);
            if(s==null){
                boolean known=Files.exists(w.getServer().getWorldPath(LevelResource.ROOT).resolve("data/frostbases.nbt"));
                return pos->known;
            }
            var st=store.get(s);
            if(st==null)return pos->true;
            return pos->{
                try{return at.invoke(st,pos)!=null||respectCampaign&&(boolean)reserved.invoke(s,pos);}
                catch(ReflectiveOperationException|RuntimeException unavailable){return true;}
            };
        }catch(ReflectiveOperationException|RuntimeException unavailable){return pos->true;}
    }
    static boolean protectedHere(ServerLevel w,BlockPos pos){
        return groundwork.Groundwork.protects(w,pos)||bases(w,true).blocked(pos);
    }
}
