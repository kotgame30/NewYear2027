package privateatlas;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

public final class IntelSheet {
    private static final String KEY="frost_atlas_sheet";
    private static final int LIMIT=29_999_984;
    private static final ResourceLocation PAPER=ResourceLocation.fromNamespaceAndPath("frost_private_atlas","print_sheet");
    public record Point(ResourceLocation type,String title,int x,int z) {
        public boolean valid() {
            return type!=null && type.toString().length()<=120 && title!=null && !title.isBlank()
                && title.length()<=80 && title.codePoints().noneMatch(c -> Character.isISOControl(c)
                    || Character.getType(c)==Character.FORMAT || Character.getType(c)==Character.SURROGATE || c==167)
                && x>=-LIMIT && x<=LIMIT && z>=-LIMIT && z<=LIMIT;
        }
    }
    static boolean isSheet(ItemStack stack) {
        var data=stack.get(DataComponents.CUSTOM_DATA);
        return stack.is(Items.PAPER)&&data!=null&&data.contains(KEY);
    }
    public static Point read(ItemStack stack,ResourceLocation dimension) {
        if(!isSheet(stack))return null;
        CustomData data=stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag=data.copyTag().getCompound(KEY);
        if(tag.getInt("v")!=1 || !tag.getString("dim").equals(dimension.toString())
           || !tag.contains("x",Tag.TAG_INT) || !tag.contains("z",Tag.TAG_INT))return null;
        String type=tag.getString("type");
        if(type.length()>120)return null;
        Point point=new Point(ResourceLocation.tryParse(type),tag.getString("title"),tag.getInt("x"),tag.getInt("z"));
        return point.valid()?point:null;
    }
    private IntelSheet(){}
}
