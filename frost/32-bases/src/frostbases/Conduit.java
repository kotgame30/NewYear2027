package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Fold the flat sides of an existing casing out to the wall. The brush
 * transfers a finish, never a second block, its inventory or its properties. */
final class Conduit {
    private Conduit(){}
    static final BlockState DEFAULT=Blocks.STONE_BRICKS.defaultBlockState();
    private static boolean architectural(ResourceLocation key){
        if(key==null || !key.getNamespace().equals("minecraft"))return false;
        String s=key.getPath();
        if(s.endsWith("_planks") || s.endsWith("_log") || s.endsWith("_wood") ||
           s.endsWith("_concrete") || s.endsWith("_wool") || s.endsWith("_terracotta") ||
           s.endsWith("_cut_copper") || s.endsWith("_bricks") || s.endsWith("_tiles"))return true;
        return switch(s){
            case "stone","smooth_stone","cobblestone","mossy_cobblestone","andesite","diorite","granite",
                 "polished_andesite","polished_diorite","polished_granite","snow_block","packed_mud","mud_bricks",
                 "deepslate","cobbled_deepslate","polished_deepslate","bricks","tuff","polished_tuff",
                 "bookshelf","cut_copper","copper_block","iron_block","sandstone","red_sandstone","terracotta",
                 "smooth_quartz","quartz_block","blackstone","polished_blackstone","dark_prismarine" -> true;
            default -> false;
        };
    }
    private static BlockState sample(BlockState s){
        return architectural(BuiltInRegistries.BLOCK.getKey(s.getBlock()))?WallCover.sampleState(s):null;
    }
    static void write(CompoundTag t,BlockState s){
        t.putString("lining",BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
        if(s.getBlock() instanceof RotatedPillarBlock)
            t.putString("grain",s.getValue(RotatedPillarBlock.AXIS).getSerializedName());
    }
    static BlockState read(CompoundTag t){
        if(!t.contains("lining"))return DEFAULT;
        var id=ResourceLocation.tryParse(t.getString("lining"));
        if(!architectural(id))return DEFAULT;
        var s=BuiltInRegistries.BLOCK.getOptional(id).map(block->sample(block.defaultBlockState())).orElse(DEFAULT);
        if(s.getBlock() instanceof RotatedPillarBlock)s=s.setValue(RotatedPillarBlock.AXIS,switch(t.getString("grain")){
            case "x"->Direction.Axis.X;case "z"->Direction.Axis.Z;default->Direction.Axis.Y;
        });
        return s;
    }
    private static BlockState nearby(PowerNode n){
        var level=n.getLevel();
        var count=new LinkedHashMap<BlockState,Integer>();
        var here=n.getBlockPos();
        for(var d:List.of(Direction.WEST,Direction.EAST,Direction.NORTH,Direction.SOUTH,Direction.UP,Direction.DOWN)){
            if(n.type()!=PowerType.CABLE && d==n.front())continue;
            var at=here.relative(d);
            if(!level.hasChunkAt(at))continue;
            var s=sample(level.getBlockState(at));
            if(s==null && level.getBlockEntity(at) instanceof PowerNode other && other.lined() &&
                Objects.equals(n.owner(),other.owner()))s=other.lining;
            if(s!=null)count.merge(s,1,Integer::sum);
        }
        BlockState result=DEFAULT;
        int most=0;
        for(var e:count.entrySet())if(e.getValue()>most){result=e.getKey();most=e.getValue();}
        return result;
    }
    static void fit(PowerNode n,ServerPlayer p,InteractionHand hand){
        var w=p.serverLevel();
        var pos=n.getBlockPos();
        var state=n.getBlockState();
        var service=ShelterService.forLevel(w);
        if(service==null || !n.permitted(p) || service.paused() || service.reserved(pos) ||
            !n.type().recess() || w!=n.getLevel() || w.getBlockEntity(pos)!=n || !p.mayBuild()){
            ShelterService.hint(p,"Обшивку меняет установщик на доступном участке");return;
        }
        if(PhysicalPanel.repeating(n,p,13))return;
        boolean add=!n.lined();
        var next=state.setValue(PowerBlock.LINED,add);
        var was=n.lining;
        if(add){
            if(!w.isUnobstructed(next,pos,CollisionContext.empty())){
                ShelterService.hint(p,"Освободи место в стене или отойди от провода");return;
            }
            var stack=hand==InteractionHand.MAIN_HAND?p.getOffhandItem():p.getMainHandItem();
            if(stack.getItem() instanceof BlockItem item){
                var choice=sample(item.getBlock().defaultBlockState());
                if(choice==null){
                    ShelterService.hint(p,"Для образца подойдут доски, кирпич, камень или снег");return;
                }
                n.lining=choice;
            }else n.lining=nearby(n);
        }
        if(!w.setBlock(pos,next,Block.UPDATE_ALL)){n.lining=was;return;}
        if(!add)n.lining=DEFAULT;
        n.persist();
        n.sound(add?EquipmentSeries.Signal.LATCH:EquipmentSeries.Signal.CONTACT);
        ShelterService.hint(p,add?"Обшивка на месте · кисть откроет доступ":"Обшивка снята · образец можно взять во вторую руку");
    }
}
