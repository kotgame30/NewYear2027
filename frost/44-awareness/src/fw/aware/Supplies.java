package fw.aware;

import net.minecraft.world.item.*;
import net.minecraft.world.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.registries.DeferredItem;
import static fw.aware.Chapters.*;

final class Supplies extends Item {
    static final DeferredItem<Item> BANDAGE=item("linen_wrap",WRAP,16),BALM=item("balm_kit",SATCHEL,8),
        ANTIDOTE=item("antidote_kit",CHECK,8),PART=item("metal_part",SALVAGE,64),SUGAR=item("sugar_buffer",BUFFER,8),
        HONEY=item("honey_buffer",MOON,8),DUST=item("amber_sediment",RESIDUE,16),
        TENT=item("field_tent",CANVAS,1),POT_ITEM=item("camp_pot",POT,1),SOUP=item("camp_soup",BUNK,1),
        SAMPLE=item("quartz_sample",SETTING,1),LAMP=item("frozen_lantern",LANTERN,8);
    static DeferredItem<Item> item(String id,int kind,int count){return Pierce.ITEMS.register(id,()->new Supplies(kind,count));}
    static void init(){}
    final int kind;
    Supplies(int kind,int count){super(new Properties().stacksTo(count));this.kind=kind;}
    static boolean kit(ItemStack s){return s.is(BALM.get())||s.is(ANTIDOTE.get());}
    static boolean consumable(ItemStack s){return kit(s)||s.is(BANDAGE.get())||s.is(HONEY.get())||s.is(SUGAR.get())||s.is(DUST.get());}
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack s=player.getItemInHand(hand);
        if(!kit(s)&&kind!=BUFFER&&kind!=MOON&&kind!=BUNK)return InteractionResultHolder.pass(s);
        if(player instanceof ServerPlayer p&&Mastery.free(p)){
            if(kit(s))FieldCare.kit(p,s);
            else if(kind==BUNK)Camp.soup(p,s);
            else Workshop.drink(p,s);
        }
        return InteractionResultHolder.sidedSuccess(s,level.isClientSide);
    }
}
