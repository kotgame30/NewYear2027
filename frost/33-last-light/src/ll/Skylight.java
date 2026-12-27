package fw.ll;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.*;
import static net.minecraft.world.level.block.Blocks.*;

/** Extend the original viewing slot and open a sightline from the wet gallery.
 * One chunk, one synchronous preflight. Unknown blocks cancel the entire installation.
 * No tick loop after a decision. No loot API, block drops, force-loading or commands. */
final class Skylight {
    private static final Set<ServerLevel> checked=Collections.newSetFromMap(new WeakHashMap<>());
    private record Run(int x,int z,int low,int high,Block old,Block next){}
    private static Block material(String name){
        return switch(name){
            case "air" -> AIR;
            case "glass" -> GLASS;
            case "stone" -> STONE;
            case "stone_bricks" -> STONE_BRICKS;
            case "chiseled_stone_bricks" -> CHISELED_STONE_BRICKS;
            case "deepslate_bricks" -> DEEPSLATE_BRICKS;
            case "polished_andesite" -> POLISHED_ANDESITE;
            case "polished_deepslate" -> POLISHED_DEEPSLATE;
            case "oxidized_cut_copper" -> OXIDIZED_CUT_COPPER;
            case "sea_lantern" -> SEA_LANTERN;
            case "light_blue_stained_glass" -> LIGHT_BLUE_STAINED_GLASS;
            case "pearlescent_froglight" -> PEARLESCENT_FROGLIGHT;
            default -> throw new IllegalArgumentException(name);
        };
    }
    private static Run run(String line){
        String[] f=line.split(" ");
        return new Run(Integer.parseInt(f[0]),Integer.parseInt(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),material(f[4]),material(f[5]));
    }
    static void visit(ServerLevel w){
        if(checked.contains(w)||w.getChunkSource().getChunkNow(135,-177)==null)return;
        checked.add(w);
        Nocturne.set(w,"llglass","well",0);
        var plan=new LinkedHashMap<BlockPos,Block>();
        var survey=new HashMap<BlockPos,Block>();
        int originals=0,changed=0;
        for(String line:Nocturne.lines("well.txt")){
            var r=run(line);
            for(int y=r.low;y<=r.high;y++){
                boolean top=r.z>=-2827&&r.z<=-2822&&y>=90&&y<=140;
                boolean side=r.z==-2821&&y>=103&&y<=106;
                boolean lower=r.z>=-2819&&r.z<=-2817&&y>=90&&y<=102;
                boolean lens=y==140&&r.x>=2166&&r.x<=2170&&r.z>=-2826&&r.z<=-2823;
                Block required=lens?LIGHT_BLUE_STAINED_GLASS:side||y==140||lower&&y==102?GLASS:AIR;
                if(r.x<2162||r.x>2174||!(top||side||lower)||r.next!=required)
                    throw new IllegalStateException("Invalid conservatory window");
                var pos=new BlockPos(r.x,y,r.z);
                var state=w.getBlockState(pos);
                if(state.hasBlockEntity()||(state!=r.old.defaultBlockState()&&state!=r.next.defaultBlockState())){
                    System.out.println("D03 OCULUS skipped custom masonry "+pos);
                    return;
                }
                if(r.old!=r.next){
                    if(state.is(r.old))originals++;else changed++;
                    if(state.is(r.old)){plan.put(pos,r.next);survey.put(pos,r.old);}
                }
            }
        }
        // Never continue a partial or user-remodelled section. The whole job is in one chunk.
        if(changed>0||originals!=1817){
            if(changed==1817)Nocturne.set(w,"llglass","well",1);
            System.out.println("D03 OCULUS "+(changed==1817?"present":"skipped custom section"));
            return;
        }
        // Install the walkable glass before clearing the masonry underneath it.
        var backup=new LinkedHashMap<BlockPos,Block>();
        int flags=Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
        for(Block next:List.of(GLASS,LIGHT_BLUE_STAINED_GLASS,AIR))for(var edit:plan.entrySet())if(edit.getValue()==next){
            var pos=edit.getKey();
            var old=w.getBlockState(pos);
            if(old.hasBlockEntity()||old!=survey.get(pos).defaultBlockState()||!w.setBlock(pos,next.defaultBlockState(),flags)||!w.getBlockState(pos).is(next)){
                // If a server add-on denied an edit, restore masonry before lifting cover.
                for(var entry:backup.reversed().entrySet())if(w.getBlockState(entry.getKey()).is(plan.get(entry.getKey())))
                    w.setBlock(entry.getKey(),entry.getValue().defaultBlockState(),flags);
                System.out.println("D03 OCULUS veto at "+pos);
                return;
            }
            backup.put(pos,old.getBlock());
        }
        Nocturne.set(w,"llglass","well",1);
        System.out.println("D03 OCULUS installed "+plan.size());
    }
}
