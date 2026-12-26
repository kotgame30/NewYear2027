package frostbases;

import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

/** One physical wall block per new liner. No inventories or interactive sample blocks. */
final class Conduit {
    private Conduit(){}
    static final BlockState DEFAULT=Blocks.STONE_BRICKS.defaultBlockState();
    private static boolean architectural(ResourceLocation key){
        if(key==null)return false;
        if(key.getNamespace().equals(FrostBases.ID))
            return Set.of("timber","masonry","concrete","steel","composite").contains(key.getPath());
        if(!key.getNamespace().equals("minecraft"))return false;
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
    /** A cable liner is a thin shell, never a full fortified wall. Values
     * are an explicit campaign scale, not copied from arbitrary blocks. */
    record Protection(float hardness,float blast) {}
    static final Protection BARE=new Protection(2.5f,6f);
    static Protection protection(BlockState sample){
        if(sample==null)return BARE;
        if(sample.getBlock() instanceof Fort.Armour armour)return switch(armour.material()){
            case TIMBER -> new Protection(10,8);
            case MASONRY -> new Protection(16,12);
            case CONCRETE -> new Protection(22,18);
            case STEEL -> new Protection(30,25);
            case COMPOSITE -> new Protection(38,30);
            default -> BARE;
        };
        var id=BuiltInRegistries.BLOCK.getKey(sample.getBlock());
        if(!id.getNamespace().equals("minecraft"))return BARE;
        String key=id.getPath();
        if(key.endsWith("_wool")||key.equals("snow_block"))return BARE;
        if(key.endsWith("_planks")||key.endsWith("_log")||key.endsWith("_wood")||key.equals("bookshelf"))
            return new Protection(6,6);
        if(key.equals("iron_block")||key.equals("copper_block")||key.equals("cut_copper")||key.endsWith("_cut_copper"))
            return new Protection(14,12);
        return new Protection(9,8);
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
    static BlockState material(ItemStack s){
        if(!(s.getItem() instanceof BlockItem item) || !ItemStack.isSameItemSameComponents(s,item.getDefaultInstance()))return null;
        return sample(item.getBlock().defaultBlockState());
    }
    static boolean fit(PowerNode n,ServerPlayer p,ItemStack material){
        var w=p.serverLevel();
        var pos=n.getBlockPos();
        var service=ShelterService.forLevel(w);
        boolean add=!n.lined();
        if(service==null || !n.permitted(p) || service.paused() || service.reserved(pos) ||
            !n.type().recess() || w!=n.getLevel() || w.getBlockEntity(pos)!=n || !p.mayBuild() ||
            add && (!n.type().embedded() || material.isEmpty()) || !add && !material.isEmpty())return false;
        var next=n.getBlockState().setValue(PowerBlock.LINED,add);
        var was=n.lining;
        if(add){
            if(!w.isUnobstructed(next,pos,CollisionContext.empty())){
                ShelterService.hint(p,"Освободи нишу или отойди от провода");return false;
            }
            var choice=material(material);
            if(choice==null)return false;
            n.lining=choice;
        }
        if(!w.setBlock(pos,next,Block.UPDATE_ALL)){n.lining=was;return false;}
        if(add){
            n.fittings.wallPaid=!p.isCreative();
            material.consume(1,p);
            p.getInventory().setChanged();
        }else{
            n.lining=DEFAULT;
            // Do not generate materials from a 0.8 veneer or a creative sample.
            boolean returnBlock=n.fittings.wallPaid;n.fittings.wallPaid=false;
            if(returnBlock)Fittings.give(p,new ItemStack(was.getBlock()));
        }
        n.persist();n.sound(add?EquipmentSeries.Signal.LATCH:EquipmentSeries.Signal.CONTACT);return true;
    }
}
