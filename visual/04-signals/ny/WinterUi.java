package ny;

import java.util.Arrays;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

final class WinterUi {
    private WinterUi() {}

    static Component title(String name) { return Component.text("❄  ",NamedTextColor.AQUA)
        .append(Component.text(name,NamedTextColor.DARK_AQUA)); }

    static Component detail(String line) {
        return Component.text(line,NamedTextColor.WHITE).decoration(TextDecoration.ITALIC,false);
    }

    static Component label(String name) { return Component.text(name,NamedTextColor.AQUA).decoration(TextDecoration.ITALIC,false); }

    static ItemStack card(Material material,String name,String... lines) {
        return card(material,name,Arrays.asList(lines));
    }

    static ItemStack card(Material material,String name,List<String> lines) {
        ItemStack item=FestivalItems.named(material,1,name);
        item.editMeta(meta -> {
            meta.displayName(label(name));
            if (!lines.isEmpty()) meta.lore(lines.stream().map(WinterUi::detail).toList());
        });
        return item;
    }

    static void frame(Inventory inventory) {
        ItemStack frost=new ItemStack(Material.LIGHT_BLUE_STAINED_GLASS_PANE);
        frost.editMeta(meta -> meta.displayName(Component.empty()));
        inventory.setItem(0,frost);
        inventory.setItem(7,frost.clone());
    }

    static void confirm(Player player) {
        player.playSound(player.getLocation(),"newyeargate:cue.ok",SoundCategory.PLAYERS,0.22f,1f);
        player.playSound(player.getLocation(),Sound.BLOCK_NOTE_BLOCK_HAT,SoundCategory.PLAYERS,0.28f,1.35f);
    }
}

