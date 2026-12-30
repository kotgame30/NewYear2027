package fw.aware;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.registries.DeferredItem;
import java.util.*;
import static net.minecraft.commands.Commands.*;
import static com.mojang.brigadier.arguments.IntegerArgumentType.*;

/** Bound volumes and loose leaves have distinct item identities, so only matching leaves bind a volume. */
final class Bindings {
    static final Map<Integer,DeferredItem<Volume>> volumes=new LinkedHashMap<>();
    static final Map<Integer,List<DeferredItem<Leaf>>> leaves=new LinkedHashMap<>();
    static final String[] NUM={"I","II","III"};
    static String key(Chapters.Book b){return b.key().substring(b.key().lastIndexOf('.')+1);}
    static Item.Properties properties(String title,String kind,String... lines){
        int color=switch(kind){
            case "legendary"->0xffbf55;
            case "epic"->0xdda6ff;
            case "rare"->0x83ceff;
            default->0x82e6a3;
        };
        List<Component> details=new ArrayList<>();
        for(String text:lines)details.add(Component.literal(text).withStyle(s->s.withItalic(false).withColor(0xa6e5ec)));
        return new Item.Properties().component(DataComponents.ITEM_NAME,Component.literal(title).withColor(color))
            .component(DataComponents.LORE,new ItemLore(details));
    }
    static final class Volume extends Item {
        final int root;
        Volume(Chapters.Book b,NorthArms.Plan plan){
            super(properties("Тайная книга · "+b.name(),b.kind(),"Чертёж · «"+plan.name()+"»",
                "ПКМ · открыть специализацию и чертёж",
                "Для ковки изучи "+plan.need()+" навыка из "+b.nodes().length,
                "До прочтения книгу можно передать"));
            root=b.id();
        }
    }
    static final class Leaf extends Item {
        final int root,part;
        Leaf(Chapters.Book b,int number){
            super(properties("Фрагмент "+NUM[number-1]+" · "+b.name(),b.kind(),
                "Чертёж · «"+NorthArms.plan(b.number()).name()+"»", "Сложи I, II и III одной книги", "В инвентаре или на верстаке · любой порядок"));
            root=b.id();part=number;
        }
    }
    static void init(){
        for(var b:Chapters.books){
            String key=key(b);
            volumes.put(b.id(),Pierce.ITEMS.register("codex_"+key,()->new Volume(b,NorthArms.plan(b.number()))));
            if(!"rare".equals(b.kind()))continue;
            List<DeferredItem<Leaf>> parts=new ArrayList<>();
            for(int i=1;i<=3;i++){
                int part=i;
                parts.add(Pierce.ITEMS.register("fragment_"+key+"_"+part,()->new Leaf(b,part)));
            }
            leaves.put(b.id(),List.copyOf(parts));
        }
        if(volumes.size()!=21||leaves.size()!=4)throw new IllegalStateException("Unexpected northern library");
        NightRelics.tabs.register("northern_library",()->CreativeModeTab.builder()
            .title(Component.literal("Тайные книги")).icon(()->Codex.volume(154))
            .displayItems((ctx,tab)->{
                for(var b:Chapters.books)tab.accept(volumes.get(b.id()).get());
                for(var set:leaves.values())for(var piece:set)tab.accept(piece.get());
            }).build());
    }
    static ItemStack leaf(int root,int part){
        var set=leaves.get(root);
        return set==null||part<1||part>set.size()?ItemStack.EMPTY:new ItemStack(set.get(part-1).get());
    }
    static LiteralArgumentBuilder<CommandSourceStack> fragments(){
        var cmd=literal("fragment").requires(s->s.hasPermission(2));
        for(var b:Chapters.books)if(leaves.containsKey(b.id())){
            cmd.then(literal(Integer.toString(b.number())).then(argument("part",integer(1,3)).executes(c->{
                var user=c.getSource().getPlayerOrException();
                user.getInventory().placeItemBackInInventory(leaf(b.id(),getInteger(c,"part")));
                return 1;
            })));
        }
        return cmd;
    }
}
