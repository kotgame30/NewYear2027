package privateatlas;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RegionSheet {
    private static final String KEY="frost_region_sheet";
    public static final int SIDE=12;
    private static final int CHUNK_LIMIT=1_875_000;
    private static final int ID_LENGTH=96;
    public record Bounds(int x,int z,int w,int h){
        public static Bounds between(int a,int b,int x,int z){
            long w=Math.abs((long)x-a)+1,h=Math.abs((long)z-b)+1;
            return w>SIDE||h>SIDE?null:new Bounds(Math.min(a,x),Math.min(b,z),(int)w,(int)h);
        }
        public boolean valid(){
            return w>=1&&h>=1&&w<=SIDE&&h<=SIDE&&x>=-CHUNK_LIMIT&&z>=-CHUNK_LIMIT
                &&x<=CHUNK_LIMIT-w&&z<=CHUNK_LIMIT-h;
        }
    }
    public record Cell(int index,ResourceLocation tile){}
    public record Copy(ResourceLocation dimension,Bounds bounds,List<Cell> cells){
        public Copy{cells=List.copyOf(cells);}
        public boolean valid(){
            if(dimension==null||dimension.toString().length()>160||!bounds.valid()||cells.isEmpty()
                ||cells.size()>bounds.w*bounds.h)return false;
            var used=new BitSet();
            for(var c:cells){
                if(c.index<0||c.index>=bounds.w*bounds.h||used.get(c.index)
                    ||c.tile==null||c.tile.toString().length()>ID_LENGTH)return false;
                used.set(c.index);
            }
            return true;
        }
    }
    public static boolean isSheet(ItemStack stack){
        var data=stack.get(DataComponents.CUSTOM_DATA);return stack.is(Items.PAPER)&&data!=null&&data.contains(KEY);
    }
    public static Copy read(ItemStack stack){
        if(!isSheet(stack))return null;
        var tag=stack.get(DataComponents.CUSTOM_DATA).copyTag().getCompound(KEY);
        if(tag.getInt("v")!=1||!tag.contains("x",Tag.TAG_INT)||!tag.contains("z",Tag.TAG_INT))return null;
        var b=new Bounds(tag.getInt("x"),tag.getInt("z"),tag.getInt("w"),tag.getInt("h"));
        if(!b.valid())return null;
        var entries=tag.getList("cells",Tag.TAG_COMPOUND);
        if(entries.isEmpty()||entries.size()>b.w*b.h)return null;
        var list=new ArrayList<Cell>(entries.size());
        for(int i=0;i<entries.size();i++){
            var entry=entries.getCompound(i);String tile=entry.getString("t");
            if(tile.length()>ID_LENGTH||!entry.contains("i",Tag.TAG_INT))return null;
            list.add(new Cell(entry.getInt("i"),ResourceLocation.tryParse(tile)));
        }
        String dim=tag.getString("dim");if(dim.length()>160)return null;
        var copy=new Copy(ResourceLocation.tryParse(dim),b,list);return copy.valid()?copy:null;
    }
    private RegionSheet(){}
}
