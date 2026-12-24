package frostbases;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A single assignment uses the existing local permit slot. A supplier is never
 * a trusted visitor. They can deposit one agreed refill and have no read capability. */
enum GuestRole {
    VIEW("Просмотр",0),
    TWINE("Нить",0), SNOWBALLS("Снежки",0),
    AMBER("Янтарь",Still.AMBER), FROST("Иней",Still.SNOW),
    FRAIL("Хрупкость",Still.FRAIL), VEIL("Пелена",Still.WHITE);

    final String label;
    private final int mix;
    GuestRole(String label,int mix){this.label=label;this.mix=mix;}
    static GuestRole read(String name) {
        for(var role:values())if(role.name().equals(name))return role;
        return null;
    }
    boolean accepts(Station f) {
        if(this==VIEW)return true;
        if(f.enabled || f.busy() || f.started>=0)return false;
        if(mix!=0)return f.still!=null && f.still.acceptsOrder(mix);
        return f.type==(this==TWINE?PowerType.SNARE:PowerType.SENTRY) && f.charge<f.guard.capacity();
    }
    GuestRole next(Station f){
        var list=values();
        for(int i=1;i<list.length;i++){
            var option=list[(ordinal()+i)%list.length];
            if(option.accepts(f))return option;
        }
        return VIEW;
    }
    boolean supply(Station f,ServerPlayer p,ItemStack held){
        if(this==VIEW || !accepts(f) || held.isEmpty() || held!=p.getMainHandItem() || p.isShiftKeyDown())return false;
        int previous=f.charge;
        if(mix!=0)f.still.pour(p,held,mix);
        else if(held.is(this==TWINE?Items.STRING:Items.SNOWBALL))f.guard.refill(p,held);
        return f.charge>previous;
    }
}
