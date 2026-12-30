package fw.aware;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** Compact, scrollable recipe lines in the native Atlas, using the vanilla item renderer. */
final class QuietPage {
    private record Row(ItemStack result,List<ItemStack> items){}
    private static final Map<String,Row> rows=new HashMap<>();

    private static Row recipe(String name){
        var connection=Minecraft.getInstance().getConnection();
        if(connection!=null&&Minecraft.getInstance().level!=null){
            var live=connection.getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath("frosteye",name));
            if(live.isEmpty())return null;
            var recipe=live.get().value();
            var items=new ArrayList<ItemStack>();
            for(var ingredient:recipe.getIngredients()){
                ItemStack[] choices=ingredient.getItems();
                if(choices.length>0)items.add(choices[0]);
            }
            return new Row(recipe.getResultItem(Minecraft.getInstance().level.registryAccess()),List.copyOf(items));
        }
        // Local UI preview, before a client has received the server recipe book.
        try(var file=QuietPage.class.getResourceAsStream("/data/frosteye/recipe/"+name+".json")){
            if(file==null)return null;
            var json=JsonParser.parseReader(new InputStreamReader(file,StandardCharsets.UTF_8)).getAsJsonObject();
            var out=json.getAsJsonObject("result");
            var product=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(out.get("id").getAsString())),out.get("count").getAsInt());
            List<ItemStack> ingredients=new ArrayList<>();
            for(var v:json.getAsJsonArray("ingredients"))
                ingredients.add(new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(v.getAsJsonObject().get("item").getAsString()))));
            return new Row(product,ingredients);
        }catch(java.io.IOException ex){return null;}
    }
    static void invalidate(){rows.clear();}
    static int height(int id){
        if(id==90)return 41;
        int n=Stealth.recipes(id).size();
        return n==0?0:12+n*66;
    }
    private static void item(GuiGraphics g,ItemStack icon,int x,int y,int size){
        g.pose().pushPose();g.pose().translate(x,y,0);
        g.pose().scale(size/16f,size/16f,1);
        g.renderItem(icon,0,0);
        g.pose().popPose();
    }
    static void draw(SkillBook page,GuiGraphics g,int id,int top,int x,int y){
        if(id==90){
            page.text(g,"Присед + ПКМ по снегу пустой рукой",1174,top+11,2.14f,0xff19534c,460,false);
            return;
        }
        top+=8;
        for(var name:Stealth.recipes(id)){
            var r=rows.computeIfAbsent(name,QuietPage::recipe);
            int right=1639;
            if(r!=null&&top+62>=page.viewY&&top<page.viewEnd){
                boolean over=y>=top&&y<top+60&&x>=1173&&x<right;
                g.fill(1173,top,right,top+60,0xffb18a52);
                g.fill(1175,top+2,right-2,top+58,over?0xfff6dfad:0xffe6c796);
                g.fill(1176,top+3,1229,top+57,0xff222a40);
                item(g,r.result,1180,top+7,45);
                int pitch=r.items.size()==4?46:52;
                int left=right-9-r.items.size()*pitch;
                String label=r.result.getHoverName().getString();
                if(r.result.getCount()>1)label+=" ×"+r.result.getCount();
                String note="На верстаке";
                for(int i=0;i<r.items.size();i++){
                    int bx=left+i*pitch;
                    var icon=r.items.get(i);
                    if(over&&x>=bx&&x<bx+pitch){
                        g.fill(bx+1,top+7,bx+pitch-1,top+53,0x55fff2cf);
                        note=icon.getHoverName().getString();
                    }
                    item(g,icon,bx+pitch/2-19,top+11,38);
                }
                page.text(g,label,1240,top+10,2.27f,0xff332017,left-1243,false);
                page.text(g,note,1240,top+34,1.95f,0xff165347,left-1243,false);
            }
            top+=66;
        }
    }
}
