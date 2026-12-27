package fw.theatre;

import fw.trials.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;

public final class Encore implements Site {
    public Dungeon dungeon(){return Dungeon.THEATRE;}
    public boolean loaded(ServerLevel w){return Theatre.world==w;}
    public boolean inside(BlockPos p){return SnowPlay.inside(p);}
    public String hint(ServerLevel w){
        if(!SnowPlay.done("jump"))return "I · Мастерская";
        if(!SnowPlay.done("lights"))return "II · Ложи";
        if(!SnowPlay.done("masks"))return "III · Костюмерная";
        if(!SnowPlay.done("guard"))return "IV · Механик";
        return "V · Сцена";
    }
    public static boolean pending(ServerLevel w,ServerPlayer p){return Trophies.of(w).waiting(p);}
    public static void reserve(ServerLevel w,UUID id){Trophies.of(w).reserve(id);}
    public void importPrevious(ServerLevel w){
        if(SnowPlay.done("victory"))Returns.legacy(w,dungeon(),Trophies.of(w).first(),ItemStack.EMPTY);
    }
    public void chunks(ServerLevel w,Set<ChunkPos> work){SnowPlay.plan(this,work);}
    public void restore(ServerLevel w,int next){
        Theatre.reset("new run");Theatre.waitEmpty=false;Theatre.previous.clear();
        SnowPlay.rearm(w,next);
    }
}
