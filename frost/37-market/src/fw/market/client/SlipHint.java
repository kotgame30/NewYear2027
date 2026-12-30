package fw.market.client;

import fw.market.CatalogIcon;
import fw.market.guide.MarketBook.Row;
import fw.market.guide.MarketBook.State;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.*;
import net.minecraft.world.item.*;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** A short line on an actual recipe ingredient. Some materials have more
 * categories than JEI can fit on its first row of tabs. Keep those tabs and
 * the player's own keybindings intact. No recipe viewer, no extra tooltip. */
public final class SlipHint {
    private SlipHint(){}
    private static Screen screen;
    private static Supplier<ItemStack> hover;
    private static final Map<Item,List<Link>> byItem=new IdentityHashMap<>();
    private static boolean drawing;
    private static int rank(State s){
        return switch(s){
            case REPEAT,ALLOWANCE,CURRENT->0;
            case CHECK_LOCAL,ROTATING->4;
            default->8;
        };
    }
    private record Link(Row row,ItemStack focus,ItemStack other,boolean getting){
        int score(){return rank(row.state())+(row.route().coins()?2:0)+(getting?0:1);}
        int price(){return row.route().cost().qty();}
    }
    private static void add(Link link){
        byItem.computeIfAbsent(link.focus.getItem(),k->new ArrayList<>()).add(link);
    }
    public static void attach(Screen current,Supplier<ItemStack> selected){
        clear();screen=current;hover=selected;
    }
    public static void clear(){byItem.clear();screen=null;hover=null;}
    public static void refresh(List<Row> rows){
        byItem.clear();
        if(screen==null)return;
        for(var row:rows){
            var route=row.route();
            ItemStack a=CatalogIcon.stack(route.cost().icon()),b=CatalogIcon.stack(route.result().icon());
            if(a.isEmpty()||b.isEmpty())continue;
            add(new Link(row,b,a,true));
            if(!route.coins())add(new Link(row,a,b,false));
        }
        var order=Comparator.comparingInt(Link::score).thenComparingInt(Link::price);
        for(var values:byItem.values())values.sort(order);
    }
    private static MutableComponent describe(Link link){
        var r=link.row;var offer=r.route();var state=r.state();
        var out=Component.literal(offer.vendor()).withColor(0xffcc79);
        String end=switch(state){
            case LIMIT->"Позже в этой смене";
            case WAIT->"В новую смену";
            case SOLD_OUT->"Завоз разобрали";
            case ROTATING->"Бывает в продаже";
            case CHECK_LOCAL->"Торговля на паузе";
            default->"";
        };
        out.append(Component.literal("  ·  ").withColor(0x858b96));
        if(!end.isEmpty())return out.append(Component.literal(end).withColor(0xd5a588));
        int a=offer.cost().qty(),b=offer.result().qty();
        if(offer.coins()){
            out.append(Component.literal(a+" мон. за "+b+" шт.").withColor(0xa6e3cb));
            return out.append(Component.literal(offer.fixedPrice(state)?" · Припасы":" · без скидок").withColor(0xb9c9d2));
        }
        String material=link.other.getHoverName().getString();
        String terms=link.getting?a+" × "+material+" → "+b+" шт.":a+" шт. → "+b+" × "+material;
        return out.append(Component.literal(terms).withColor(0xa6e3cb));
    }
    public static void show(ItemTooltipEvent e){
        if(screen==null||drawing||hover==null||byItem.isEmpty())return;
        var mc=Minecraft.getInstance();
        if(mc.screen!=screen||!mc.isSameThread()||mc.player==null)return;
        var sample=e.getItemStack();
        var choices=byItem.get(sample.getItem());
        if(choices==null)return;
        drawing=true;
        try{
            if(!ItemStack.isSameItemSameComponents(sample,hover.get()))return;
            int count=0;
            for(var link:choices){
                if(!ItemStack.isSameItemSameComponents(sample,link.focus))continue;
                if(count>0&&rank(link.row.state())>0)break;
                var text=describe(link);
                if(mc.font.width(text)>Math.min(236,screen.width-40))continue;
                var lines=e.getToolTip();
                if(lines.stream().noneMatch(a->a.getString().equals(text.getString())))lines.add(text);
                if(++count==2)break;
            }
        }catch(RuntimeException|LinkageError unavailable){
            // A resource swap can invalidate JEI's slot during this frame.
        }finally{drawing=false;}
    }
}
