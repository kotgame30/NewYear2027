package fw.ll;

import fw.trials.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import static net.minecraft.world.level.block.Blocks.*;
import static fw.ll.Nocturne.*;

/** Only these ten commissioned barrels are part of the Aurora loot table.
 * check_return.py compares this list with the functions used on first load. */
public final class Rekindle implements Site {
    private static final int[][] STORES={
        {2096,-2856},{2111,-2849},{2096,-2824},{2096,-2823},{2111,-2813},
        {2097,-2808},{2098,-2808},{2121,-2813},{2125,-2813},{2145,-2814}
    };
    public Dungeon dungeon(){return Dungeon.GLASS;}
    public boolean loaded(ServerLevel w){return get(w,"llglass","nocturne")==1&&w.getScoreboard().getObjective("llposts")!=null;}
    public boolean inside(BlockPos pos){return Zone.in(pos);}
    public String hint(ServerLevel w){
        if(get(w,"llglass","vent")==0)return "Теплицы";
        if(get(w,"llglass","heat")==0)return "Котельная";
        if(get(w,"llglass","solved")==0)return "Витражный цех";
        return "Мёртвое дерево";
    }
    public void importPrevious(ServerLevel w){
        if(get(w,"llposts","cleared")>0)Returns.legacy(w,dungeon(),null,ItemStack.EMPTY);
    }
    public void chunks(ServerLevel w,Set<ChunkPos> work){
        for(int[] p:STORES)include(work,new BlockPos(p[0],103,p[1]),0);
        for(var pane:panes)for(BlockPos p:pane)include(work,p,0);
        include(work,SteamLine.DRIVE,2);include(work,SteamLine.ICE,2);
        include(work,new BlockPos(2206,103,-2832),2);
        include(work,new BlockPos(2258,103,-2832),2);
        include(work,new BlockPos(2257,150,-2841),2);
        include(work,new BlockPos(2122,104,-2847),2);
    }
    public void restore(ServerLevel w,int next){
        for(int i=0;i<posts.size();i++){
            if(w.getEntity(posts.get(i).id()) instanceof Actor a&&a.post==i)a.discard();
            set(w,"llposts","post"+i,0);
        }
        if(w.getEntity(boss) instanceof Actor a)a.discard();
        set(w,"llposts","cleared",0);
        for(int i=0;i<3;i++)glass(w,i,false);
        for(String flag:List.of("vent","heat","drain","purge","focus","solved","gateTravel","optLock","clock"))
            set(w,"llglass",flag,0);
        set(w,"llglass","mirror1",Rotation.lens(next,1));
        set(w,"llglass","mirror2",Rotation.lens(next,2));
        GlassThreshold.forget();
        for(int z=-2834;z<=-2830;z++)for(int y=103;y<=106;y++){
            var gate=new BlockPos(2258,y,z);
            var ice=new BlockPos(2206,y,z);
            if(w.getBlockState(gate).isAir())w.setBlock(gate,BARRIER.defaultBlockState(),18);
            if(w.getBlockState(ice).isAir()||w.getBlockState(ice).is(BARRIER))w.setBlock(ice,PACKED_ICE.defaultBlockState(),18);
        }
        for(int i=-1;i<=1;i++){
            var vent=new BlockPos(2257+i,150,-2841);
            if(w.getBlockState(vent).is(OCHRE_FROGLIGHT))w.setBlock(vent,POLISHED_BLACKSTONE.defaultBlockState(),18);
            var light=new BlockPos(2122+i*2,104,-2847);
            if(w.getBlockState(light).is(LIGHT))w.setBlock(light,AIR.defaultBlockState(),18);
        }
        SteamLine.rearm(w);
        for(int i=0;i<STORES.length;i++){
            int[] p=STORES[i];var pos=new BlockPos(p[0],103,p[1]);
            if(w.getBlockEntity(pos) instanceof BarrelBlockEntity bin){
                Restock.fill(bin,pos,dungeon(),next,i>=7?2:1);
                set(w,"llposts","aurora_cache_"+(i==9?"10":"0"+(i+1)),1);
            }
        }
    }
}
