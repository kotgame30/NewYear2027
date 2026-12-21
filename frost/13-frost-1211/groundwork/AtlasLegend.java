package groundwork;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;

/** A deliberately independent paper book: no atlas UUID, secret mapping or account stored in any atlas. */
final class AtlasLegend {
    static final String TITLE="Полевая легенда", AUTHOR="Полевые записи";
    static final int MAX_TEXT=240;
    private static final int MAX_LINES=4, MAX_LINE=60;

    static boolean blank(ItemStack book){
        if(!book.is(Items.WRITABLE_BOOK) || book.getCount()!=1 || book.has(DataComponents.CUSTOM_NAME)
                || book.has(DataComponents.CUSTOM_DATA))return false;
        var lore=book.get(DataComponents.LORE);
        if(lore!=null && !lore.lines().isEmpty())return false;
        var content=book.get(DataComponents.WRITABLE_BOOK_CONTENT);
        return content==null || content.pages().stream().allMatch(page->page.raw().isBlank());
    }

    static List<String> entries(String text){
        if(text==null || text.length()>MAX_TEXT)return List.of();
        var out=new ArrayList<String>();
        for(String raw:text.split("\n",-1)){
            if(raw.codePoints().anyMatch(c->Character.isISOControl(c) || Character.getType(c)==Character.FORMAT
                    || Character.getType(c)==Character.SURROGATE || Character.getType(c)==Character.LINE_SEPARATOR
                    || Character.getType(c)==Character.PARAGRAPH_SEPARATOR))return List.of();
            String line=raw.strip();
            if(line.isEmpty())continue;
            if(line.length()>MAX_LINE || out.size()>=MAX_LINES)return List.of();
            out.add(line);
        }
        return List.copyOf(out);
    }

    static ItemStack create(String text){
        var lines=entries(text);
        if(lines.isEmpty())return ItemStack.EMPTY;
        return written(TITLE,lines);
    }

    /** The detached leaf never carries source identity, target links or world coordinates. */
    static ItemStack leaf(CompoundTag note){
        var lines=new ArrayList<String>();
        String label=note.getString("label");
        lines.add(label.isBlank()?"Лист без подписи":label);
        for(String[] slot:new String[][]{{"seen","Наблюдение"},{"guess","Догадка"},{"answer","Разгадка"}}){
            String value=note.getString(slot[0]);
            if(!value.isBlank())lines.add(slot[1]+": "+value);
        }
        if(lines.size()==1)return ItemStack.EMPTY;
        return written("Полевой листок",lines);
    }

    private static ItemStack written(String title,List<String> lines){
        List<Filterable<Component>> pages=lines.stream()
            .map(line->Filterable.<Component>passThrough(Component.literal(line))).toList();
        var book=new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT,new WrittenBookContent(
            Filterable.passThrough(title),AUTHOR,0,pages,true));
        return book;
    }

    private AtlasLegend(){}
}
