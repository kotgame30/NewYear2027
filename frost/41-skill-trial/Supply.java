package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.minecraft.resources.ResourceLocation;

/** Check the ordinary workbench chain and actual powder drops in this campaign. */
final class Supply implements Trial.Extra {
    ItemStack grid(Trial t,int width,String wanted,Object... items){
        var slots=new ArrayList<ItemStack>();
        for(Object v:items) slots.add(v instanceof Item item ? new ItemStack(item) : (ItemStack)v);
        var in=CraftingInput.of(width,items.length/width,slots);
        var recipe=t.w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,in,t.w);
        var product=recipe.map(r->r.value().assemble(in,t.w.registryAccess())).orElse(ItemStack.EMPTY);
        row("supply","expected",wanted,"actual",recipe.map(r->r.id().toString()).orElse("-"),
              "product",BuiltInRegistries.ITEM.getKey(product.getItem()).toString(),"count",product.getCount());
        return product;
    }
    int drops, kills;
    public boolean run(Trial t,int tick){
        if(tick==0){
            var i=Items.IRON_INGOT;var w=Items.SPRUCE_PLANKS;var x=ItemStack.EMPTY;
            var l=Items.SPRUCE_LOG;var c=Items.COPPER_INGOT;
            var box=grid(t,3,"tacz:iron_ammo_box",w,i,w,w,x,w,w,w,w);
            grid(t,2,"tacz:ammo_workbench",c,c,i,box);
            grid(t,3,"tacz:gun_smith_table",l,l,l,i,Items.IRON_BLOCK,i,i,x,i);
            var p=Items.GUNPOWDER;var s=Items.SAND;
            grid(t,3,"minecraft:tnt",p,s,p,s,p,s,p,s,p);
            t.a.ready();t.a.getInventory().clearContent();
        }
        var center=Trial.SITE.offset(3,0,3);
        var bounds=new AABB(center).inflate(2);
        var old=Set.copyOf(t.w.getEntitiesOfClass(ItemEntity.class,bounds));
        var target=EntityType.CREEPER.create(t.w);
        target.setNoAi(true);target.moveTo(center.getBottomCenter());
        if(t.w.addFreshEntity(target)){
            if(target.hurt(t.w.damageSources().playerAttack(t.a),80f)&&target.isDeadOrDying())kills++;
            for(ItemEntity d:t.w.getEntitiesOfClass(ItemEntity.class,bounds,q->!old.contains(q))){
                if(d.getItem().is(Items.GUNPOWDER))drops+=d.getItem().getCount();
                d.discard();
            }
            target.discard();
        }
        if(tick<31)return false;
        row("creepers","killed",kills,"powder",drops,"loot",t.w.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT),
           "mobSpawn",t.w.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING));
        return true;
    }
}
