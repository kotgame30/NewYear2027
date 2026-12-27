package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.inventory.GunSmithTableMenu;

/** Inspect loaded registries, exercise TaCZ's real container and check a stale weapon on a disposable copy. */
final class Craft implements Trial.Extra {
    ResourceLocation id(String key){return ResourceLocation.parse("tacz:"+key);}
    List<String> contents(Trial.Guest p){
        var items=new ArrayList<String>();
        for(int i=0;i<p.getInventory().getContainerSize();i++){
            ItemStack s=p.getInventory().getItem(i);
            if(!s.isEmpty())items.add(s.getCount()+"x"+desc(s));
        }
        return items;
    }
    String desc(ItemStack s){
        if (s.getItem() instanceof IGun g) return g.getGunId(s).toString();
        if (s.getItem() instanceof IAmmo a)return a.getAmmoId(s).toString();
        return s.getItem().toString();
    }
    void craft(Trial t,String name,ResourceLocation item,boolean enough){
        var player=t.a;var bag=player.getInventory();
        bag.clearContent();
        if(enough){
            int slot=0;
            for(var i:List.of(Items.IRON_INGOT,Items.COPPER_INGOT,Items.LAPIS_LAZULI,Items.IRON_NUGGET,Items.SPRUCE_LOG,Items.GUNPOWDER))
                bag.setItem(12+(slot++),new ItemStack(i,64));
        }
        var menu=new GunSmithTableMenu(3,bag,id(name));
        var m=t.w.getRecipeManager();boolean select=menu.canSelectRecipe(item,m);
        var area=new AABB(player.blockPosition()).inflate(2);
        var previous=Set.copyOf(t.w.getEntitiesOfClass(ItemEntity.class,area));
        menu.doCraft(item,player);
        var nearby=t.w.getEntitiesOfClass(ItemEntity.class,area,x->!previous.contains(x));
        row("workbench","bench",name,"key",item.toString(),"allowed",select,"sufficient",enough,
            "after",contents(player),"count",nearby.stream().mapToInt(x->x.getItem().getCount()).sum(),"dropped",nearby.stream().map(x->desc(x.getItem())).toList());
        nearby.forEach(x->x.discard());bag.clearContent();
    }
    IGunOperator op;
    ItemStack stale;
    @Override public boolean run(Trial t,int tick)throws Exception{
        if(tick==0){
            var recipe=t.w.getRecipeManager();
            var registered=recipe.getRecipes().stream().filter(e->e.value() instanceof GunSmithTableRecipe)
                .map(e->e.id()).sorted().toList();
            row("catalog","guns",TimelessAPI.getAllCommonGunIndex().stream().map(e->e.getKey().toString()).sorted().toList(),
                "ammo",TimelessAPI.getAllCommonAmmoIndex().stream().map(e->e.getKey().toString()).sorted().toList(),
                "parts",TimelessAPI.getAllCommonAttachmentIndex().stream().map(e->e.getKey().toString()).sorted().toList(),
                "recipes",registered.stream().map(Object::toString).toList(),
                "powder",recipe.byKey(id("gunpowder")).isPresent(),
                "attachmentBench",recipe.byKey(id("attachment_workbench")).isPresent(),
                "gunBench",recipe.byKey(id("gun_smith_table")).isPresent(),
                "ammoBench",recipe.byKey(id("ammo_workbench")).isPresent());
            for(var key:registered){
                String table=key.getPath().startsWith("gun/")?"gun_smith_table":"ammo_workbench";
                craft(t,table,key,true);
                craft(t,table,key,false);
                craft(t,table.equals("gun_smith_table")?"ammo_workbench":"gun_smith_table",key,true);
            }
            for(String bench:List.of("gun_smith_table","ammo_workbench","attachment_workbench"))
                for(String path:List.of("gun/taurus943","gun/ak47","ammo/50bmg","attachments/scope_mk5"))
                    craft(t,bench,id(path),true);
            var p=t.a;
            p.ready();p.getInventory().clearContent();
            stale=GunItemBuilder.create().setId(id("taurus943")).setAmmoCount(3).setAmmoInBarrel(true)
                .setFireMode(FireMode.SEMI).build(t.w.registryAccess());
            p.setItemInHand(InteractionHand.MAIN_HAND,stale);
            row("stale","stage","draw","item",desc(stale),"empty",stale.isEmpty());
            if(!stale.isEmpty()){
                op=IGunOperator.fromLivingEntity(p);op.initialData();op.draw(p::getMainHandItem);
            }
        }
        if(op!=null)t.a.doTick();
        if(tick==36){
            row("stale","stage","attempt","status",op==null?"not-created":op.shoot(()->90f,()->0f).name(),
                "item",desc(stale),"after",contents(t.a));
        }
        return tick>=45;
    }
}
