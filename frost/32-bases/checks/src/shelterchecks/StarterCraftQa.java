package shelterchecks;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A survival player uses the real crafting table result slot, not fabricated kits.
 * Supply is only pre-gathered overworld materials; no FE, Create, or commands
 * are used for crafting. The fixture and test are confined to disposable QA. */
final class StarterCraftQa {
    private static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    private static Item item(String n){return BuiltInRegistries.ITEM.get(ResourceLocation.parse(n));}
    private static void give(ServerPlayer p,Item i,int count){check(p.getInventory().add(new ItemStack(i,count)),"raw inventory capacity");}
    private static int count(ServerPlayer p,Item i){return p.getInventory().items.stream().filter(s->s.is(i)).mapToInt(ItemStack::getCount).sum();}
    private static void slot(CraftingMenu m,ServerPlayer p,Item i,int target){
        int source=-1;
        for(int s=10;s<m.slots.size();s++)if(m.getSlot(s).getItem().is(i)){source=s;break;}
        check(source>=0,"ingredient not in survival inventory: "+i);
        m.clicked(source,0,ClickType.PICKUP,p);
        m.clicked(target,1,ClickType.PICKUP,p);
        if(!m.getCarried().isEmpty())m.clicked(source,0,ClickType.PICKUP,p);
        check(m.getCarried().isEmpty() && m.getSlot(target).getItem().is(i),"one ingredient placed from bag");
    }
    private static void craft(CraftingMenu m,ServerPlayer p,Item expected,int amount,Item... cells){
        check(cells.length==9,"3x3 matrix");
        for(int j=0;j<9;j++)if(cells[j]!=null)slot(m,p,cells[j],j+1);
        var result=m.getSlot(0).getItem();
        check(result.is(expected)&&result.getCount()==amount,"crafting output "+expected+" was "+result);
        int before=count(p,expected);
        m.clicked(0,0,ClickType.QUICK_MOVE,p);
        check(count(p,expected)==before+amount,"survival result shift-click "+expected);
        for(int j=1;j<=9;j++)check(m.getSlot(j).getItem().isEmpty(),"ingredients actually consumed");
    }
    static void run(ServerPlayer p,BlockPos table){
        var w=p.serverLevel();
        check(w.getBlockState(table).is(Blocks.CRAFTING_TABLE),"real starter table");
        p.setGameMode(GameType.SURVIVAL);
        // Spawn the user-equivalent bag only. No FrostBases item or redstone.
        for(int variant=1;variant<=3;variant++){
            p.closeContainer();p.getInventory().clearContent();
            Item trim=variant==1?Items.SNOW_BLOCK:variant==2?Items.GOLD_NUGGET:Items.LAPIS_LAZULI;
            give(p,Items.IRON_INGOT,2);give(p,Items.COPPER_INGOT,8);give(p,trim,4);
            give(p,Items.STRING,2);give(p,Items.PAPER,1);give(p,Items.STICK,2);
            give(p,Items.SPRUCE_PLANKS,2);give(p,Items.STONE,1);give(p,Items.GLASS,1);
            p.getInventory().setItem(20,p.getInventory().removeItemNoUpdate(8));
            p.getInventory().selected=8; // empty hand to open the table
            p.teleportTo(w,table.getX()+1.5,table.getY(),table.getZ()-.1,45,20);
            p.gameMode.useItemOn(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(table).add(0,.5,0),Direction.UP,table,false));
            check(p.containerMenu instanceof CraftingMenu,"open actual vanilla crafting table");
            CraftingMenu m=(CraftingMenu)p.containerMenu;
            Item c=Items.COPPER_INGOT, s=Items.STICK, b=Items.SPRUCE_PLANKS;
            craft(m,p,Items.TRIPWIRE_HOOK,2, Items.IRON_INGOT,null,null,s,null,null,b,null,null);
            craft(m,p,Items.IRON_NUGGET,9, Items.IRON_INGOT,null,null,null,null,null,null,null,null);
            craft(m,p,Items.STONE_BUTTON,1,Items.STONE,null,null,null,null,null,null,null,null);
            craft(m,p,item("frostbases:trip"),2,null,Items.TRIPWIRE_HOOK,null,c,trim,c,null,s,null);
            craft(m,p,item("frostbases:bell"),1,null,c,null,c,trim,c,null,Items.STONE_BUTTON,null);
            craft(m,p,item("frostbases:cable"),12,c,trim,c,null,Items.STRING,null,null,null,null);
            craft(m,p,item("frostbases:mechanical_seal"),4,Items.STRING,null,null,Items.PAPER,null,null,Items.IRON_NUGGET,null,null);
            craft(m,p,item("frostbases:decoy_lens"),2,Items.GLASS,trim,null,c,b,null,null,null,null);
            for(String slug:new String[]{"trip","bell","cable","decoy_lens"}){
                final int v=variant;
                check(p.getInventory().items.stream().filter(x->x.is(item("frostbases:"+slug))).allMatch(x->x.getOrDefault(DataComponents.CUSTOM_MODEL_DATA,new net.minecraft.world.item.component.CustomModelData(0)).value()==v && java.util.Map.of(1,"standard",2,"despicable",3,"phineas").get(v).equals(x.getOrDefault(DataComponents.BLOCK_STATE,net.minecraft.world.item.component.BlockItemStateProperties.EMPTY).properties().get("series"))),"finish survives actual crafting "+slug);
            }
            check(count(p,Items.IRON_INGOT)==0 && count(p,Items.COPPER_INGOT)==0 && count(p,Items.REDSTONE)==0,"no hidden metal or redstone cost");
            check(count(p,Items.IRON_NUGGET)==8 && count(p,Items.TRIPWIRE_HOOK)==1,"actual batch leftovers");
            p.closeContainer();
            System.out.println("FROSTBASES OK raw overworld bag -> survival table, series "+variant+", two contacts, bell, twelve cables, four seals, two decoys, leftovers conserved");
        }
    }
}
