package shelterchecks;

import frostbases.Panel;
import frostbases.RaidPolicy;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import static frostbases.RaidPolicy.Action.*;
import static shelterchecks.Scenario.*;

/** Only for the disposable two-player server and the private demonstration map.
 * Uses the real FrostMarket factory when present, otherwise the exact #59 components. */
final class VaultCoins {
    private VaultCoins(){}
    static ItemStack sample(int count){
        if(net.neoforged.fml.ModList.get().isLoaded("frostmarket")) {
            try {
                var api=Class.forName("fw.market.Cash");
                var minted=(ItemStack)api.getMethod("coin",int.class).invoke(null,count);
                check((Boolean)api.getMethod("standard",ItemStack.class).invoke(null,minted),"Cash.standard(factory)");
                return minted;
            } catch (ReflectiveOperationException e){ throw new IllegalStateException("FrostMarket contract changed",e); }
        }
        var s=new ItemStack(Items.GOLD_NUGGET,count);
        var tag=new CompoundTag();
        tag.putBoolean("lucky_coin",true);
        s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        s.set(DataComponents.CUSTOM_NAME,Component.literal("Монета удачи"));
        return s;
    }

    static void finishes(net.minecraft.server.level.ServerLevel level){
        var recipes=level.getRecipeManager();
        var craft=net.minecraft.world.item.crafting.RecipeType.CRAFTING;
        int n=0;
        var plain=new ItemStack(Items.GOLD_NUGGET);
        for(var holder:recipes.getAllRecipesFor(craft)){
            if(!holder.id().getNamespace().equals("frostbases") || !holder.id().getPath().endsWith("_despicable"))continue;
            var recipe=(net.minecraft.world.item.crafting.ShapedRecipe)holder.value();
            int slot=-1;
            var grid=new java.util.ArrayList<ItemStack>();
            for(var ingredient:recipe.getIngredients()){
                if(ingredient.test(plain)){
                    check(slot<0 && ingredient.test(new ItemStack(Items.YELLOW_WOOL)) &&
                        ingredient.test(new ItemStack(Items.YELLOW_DYE)) && !ingredient.test(sample(1)),"trim alternatives "+holder.id());
                    slot=grid.size();
                }
                var alternatives=ingredient.getItems();
                grid.add(alternatives.length==0?ItemStack.EMPTY:alternatives[0].copyWithCount(1));
            }
            check(slot>=0,"missing nugget "+holder.id());
            for(var trim:new ItemStack[]{plain,sample(1),new ItemStack(Items.YELLOW_WOOL),new ItemStack(Items.YELLOW_DYE)}){
                grid.set(slot,trim);
                var input=net.minecraft.world.item.crafting.CraftingInput.of(recipe.getWidth(),recipe.getHeight(),grid);
                var result=recipes.getRecipeFor(craft,input,level);
                if(trim.has(DataComponents.CUSTOM_DATA)){
                    check(!recipe.matches(input,level) && result.stream().noneMatch(r->r.id().getNamespace().equals("frostbases")),
                        "coin cannot become trim "+holder.id());
                }else check(result.isPresent() && result.get().id().equals(holder.id()),"usable trim "+holder.id());
            }
            n++;
        }
        check(n==62,"all 62 trim variants loaded, found "+n);
        pass("62 workshop finishes accept wool, dye and plain gold, no lucky coin consumed");
    }

    static int quantity(ServerPlayer p,ItemStack target){
        int n=0;
        for(var item:p.getInventory().items)
            if(ItemStack.isSameItemSameComponents(item,target))n+=item.getCount();
        return n;
    }
    static void stock(Panel panel,ItemStack item,int amount){
        var v=panel.view();
        check(v.style()==Panel.Style.GRID,"vault view");
        int n=0;
        for(int i=0;i<v.cells();i++){
            var stack=v.lines().get(i).icon();
            if(ItemStack.isSameItemSameComponents(stack,item))n+=stack.getCount();
        }
        if(item.has(DataComponents.CUSTOM_DATA))check(v.note().startsWith("Монеты удачи в сейфе · "+amount+"\n"),"owner physical total");
        check(n==amount,"owner stock "+item+" expected "+amount+" got "+n);
    }
    static int receipt(Panel panel,ItemStack item){
        var v=panel.view();
        check(v.style()==Panel.Style.RAID && v.lines().size()==2,"limited sample of two cells");
        int found=-1;
        for(int i=0;i<v.lines().size();i++){
            var offered=v.lines().get(i).icon();
            check(offered.getCount()==1,"private quantity");
            if(ItemStack.isSameItemSameComponents(offered,item))found=i;
        }
        check(found>=0,"missing offer "+item);
        return found;
    }
    private static void invalid(Scenario t,BlockPos safe,Consumer<ItemStack> change){
        var probe=sample(1);
        change.accept(probe);
        var owner=t.owner;
        t.hand(owner,probe);
        t.use(owner,safe);
        var panel=panel(owner);
        int shortcut=panel.view().cells();
        check(!panel.clickMenuButton(owner,panel.code(shortcut)) &&
            !panel.clickMenuButton(owner,panel.code(shortcut,true)) &&
            ItemStack.matches(probe,owner.getMainHandItem()),"unrecognised components rejected");
        owner.closeContainer();
    }
    static void step(Scenario t,BlockPos core,BlockPos safe,boolean reloaded){
        var owner=t.owner;
        var guest=t.guest;
        var plain=new ItemStack(Items.GOLD_NUGGET);
        var coin=sample(1);
        if(reloaded){
            check(!RaidPolicy.permits(guest,safe,BREACH) && RaidPolicy.permits(owner,safe,WITHDRAW),"cap and owner after restart");
            check(quantity(guest,coin)==1 && quantity(guest,plain)==64,"two distinct guest stacks survive");
            t.position(owner,safe);
            t.use(owner,safe);
            stock(panel(owner),coin,10);
            stock(panel(owner),plain,2);
            var menu=panel(owner);
            check(menu.clickMenuButton(owner,menu.code(0,true)) && quantity(owner,coin)==1,"one coin by right click");
            stock(panel(owner),coin,9);
            click(owner,0);
            click(owner,1);
            stock(panel(owner),coin,0);
            stock(panel(owner),plain,0);
            check(quantity(owner,coin)==10 && quantity(owner,plain)==2,"recovered unchanged and no duplication");
            check(!RaidPolicy.permits(guest,safe,BREACH),"no reset after owner withdrawal");
            owner.closeContainer();
            pass("after restart 11 coins = 10 + 1 and ordinary nuggets = 2 + 64, cap retained");
            t.finish();
            return;
        }
        switch(t.phase){
            case 1->{
                t.position(guest,safe.east(4));
                t.place(owner,core,"core_standard");
                t.use(owner,core);
                t.next(2);
            }
            case 2->{
                if(!RaidPolicy.permits(owner,core,READ_CONTROLLER))return;
                t.position(owner,safe);
                t.place(owner,safe,"vault_phineas");
                t.use(owner,safe);
                click(owner,"Закрепить");
                owner.closeContainer();
                invalid(t,safe,s->s.remove(DataComponents.CUSTOM_DATA));
                invalid(t,safe,s->s.set(DataComponents.CUSTOM_DATA,CustomData.EMPTY));
                invalid(t,safe,s->s.set(DataComponents.CUSTOM_DATA,CustomData.of(mark(0))));
                invalid(t,safe,s->s.set(DataComponents.CUSTOM_DATA,CustomData.of(mark(2))));
                invalid(t,safe,s->{var tag=mark(1);tag.putInt("lucky_coin",1);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));});
                invalid(t,safe,s->{var tag=mark(1);tag.putInt("hidden",44);s.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));});
                invalid(t,safe,s->s.set(DataComponents.CUSTOM_NAME,Component.literal("Монета").append("!")));
                invalid(t,safe,s->s.remove(DataComponents.CUSTOM_NAME));
                invalid(t,safe,s->s.set(DataComponents.CUSTOM_NAME,Component.literal("Монета Удачи")));
                invalid(t,safe,s->s.set(DataComponents.REPAIR_COST,1));
                invalid(t,safe,s->s.set(DataComponents.MAX_STACK_SIZE,63));
                invalid(t,safe,s->s.set(DataComponents.CONTAINER,net.minecraft.world.item.component.ItemContainerContents.EMPTY));
                t.hand(owner,sample(11));
                t.use(owner,safe);
                var menu=panel(owner);
                check(menu.clickMenuButton(owner,menu.code(menu.view().cells(),true)) && quantity(owner,coin)==10,"one from hand");
                stock(panel(owner),coin,1);
                click(owner,"Вложить");
                stock(panel(owner),coin,11);
                check(quantity(owner,coin)==0,"merged matching stack only");
                owner.closeContainer();
                owner.getInventory().setItem(9,plain.copyWithCount(3));
                t.use(owner,safe);
                click(owner,panel(owner).view().pack());
                stock(panel(owner),coin,11);
                stock(panel(owner),plain,3);
                owner.closeContainer();
                pass("coin tag and components checked, stock merged, ordinary nuggets separate");
                t.position(owner,core.west(2));
                t.position(guest,safe);
                guest.getInventory().selected=0;
                for(int i=1;i<36;i++)guest.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
                guest.getInventory().setItem(1,plain.copyWithCount(63));
                t.hand(guest,t.recipe("lock_probe"));
                check(!RaidPolicy.permits(guest,safe,WITHDRAW) && RaidPolicy.permits(guest,safe,BREACH),"guest sees lock only");
                t.begin();
                t.next(44);
            }
            case 3->{
                if(!(guest.containerMenu instanceof Panel view) || view.view().style()!=Panel.Style.RAID)return;
                click(guest,receipt(view,coin));
                check(quantity(guest,coin)==0 && quantity(guest,plain)==63,"failed delivery consumes nothing");
                guest.getInventory().setItem(2,ItemStack.EMPTY);
                t.use(guest,safe);
                var menu=panel(guest);
                int choose=receipt(menu,coin);
                check(!menu.clickMenuButton(guest,menu.code(choose,true)),"no shortcut for full stack");
                click(guest,choose);
                check(!menu.clickMenuButton(guest,menu.code(choose)) && quantity(guest,coin)==1 && quantity(guest,plain)==63,"one coin once");
                click(guest,receipt(panel(guest),plain));
                check(quantity(guest,coin)==1 && quantity(guest,plain)==64 && !RaidPolicy.permits(guest,safe,BREACH),"same budget for currency and goods");
                t.position(owner,safe);
                t.use(owner,safe);
                stock(panel(owner),coin,10);
                stock(panel(owner),plain,2);
                owner.closeContainer();
                pass("full inventory no charge, one coin and one plain nugget consume both shared picks");
                t.finish();
            }
            default->throw new AssertionError(t.phase);
        }
    }
    private static CompoundTag mark(int value){
        var tag=new CompoundTag();tag.putByte("lucky_coin",(byte)value);return tag;
    }
}
