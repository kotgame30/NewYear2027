package fw.wardrobe;

import com.momosoftworks.coldsweat.api.event.common.insulation.InsulationTickEvent;
import com.momosoftworks.coldsweat.api.insulation.Insulation;
import com.momosoftworks.coldsweat.common.capability.handler.ItemInsulationManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.ItemAttributeModifierEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@Mod("frostwardrobe")
public final class FrostWardrobe {
    public FrostWardrobe() {
        NeoForge.EVENT_BUS.addListener(FrostWardrobe::insulate);
        NeoForge.EVENT_BUS.addListener(FrostWardrobe::attributes);
        NeoForge.EVENT_BUS.addListener(FrostWardrobe::clonePlayer);
        NeoForge.EVENT_BUS.addListener(FrostWardrobe::migrate);
    }

    // Cold Sweat applies this sum with its native insulation curve. Only the
    // four actual clothing slots count, not the backpack, hotbar or cursor.
    private static void insulate(InsulationTickEvent e) {
        var p=e.getPlayer();
        Clothes clothes=Clothes.of(p);
        double cold=0, heat=0;
        for(int i=0;i<Clothes.COUNT;i++) {
            ItemStack stack=clothes.getItem(i);
            // Do not count the same body part twice if a command temporarily
            // put a second piece in the ordinary armor slot.
            if(Clothes.part(stack)!=i || clothes.wornAsArmor(i)) continue;
            Warmth warmth=warmth(p,stack);
            cold+=warmth.cold();
            heat+=warmth.heat();
        }
        if(cold!=0) e.setProperty("cold_insulators",e.getProperty("cold_insulators")+cold);
        if(heat!=0) e.setProperty("heat_insulators",e.getProperty("heat_insulators")+heat);
    }

    public record Warmth(double cold, double heat) {}
    public static Warmth warmth(Player p, ItemStack stack) {
        double cold=0, heat=0;
        // ARMOR includes built-in values and any attached sewn lining.
        for(var source:ItemInsulationManager.getInsulatorsForStack(stack, Insulation.Slot.ARMOR)) {
            if(!source.test(p,stack)) continue;
            for(var value:source.insulation()){
                cold+=value.getCold();
                heat+=value.getHeat();
            }
        }
        return new Warmth(cold,heat);
    }

    private static void attributes(ItemAttributeModifierEvent e) {
        if(Clothes.part(e.getItemStack())>=0) e.clearModifiers();
    }

    private static void migrate(PlayerTickEvent.Pre e) {
        if(e.getEntity() instanceof ServerPlayer p && p.tickCount%10==0) Clothes.of(p).migrate();
    }

    // Vanilla dropEquipment already removed garments on normal deaths.
    // Remaining stacks follow the player across keepInventory respawn and End returns.
    private static void clonePlayer(PlayerEvent.Clone e) {
        var old=Clothes.of(e.getOriginal());
        var next=Clothes.of(e.getEntity());
        for(int i=0;i<Clothes.COUNT;i++) next.setItem(i,old.getItem(i).copy());
    }
}
