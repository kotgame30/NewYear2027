package fw.aware;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BrewingStandBlockEntity;

/** A real brewing cycle has to transform a player's input. Picking up a ready bottle never pays.
 * Store attribution on the stand, so the owner can close the menu or reload a chunk during brewing.
 * No metadata or restriction is added to a bottle or reagent. */
public final class SeasonBrewing {
    private SeasonBrewing(){}
    private static final String TOKEN="frosteye:season_brew";
    public static ItemStack[] input(BrewingStandMenu menu){
        ItemStack[] s=new ItemStack[4];
        for(int i=0;i<4;i++)s[i]=menu.getSlot(i).getItem().copy();
        return s;
    }
    private static String contents(ItemStack s){
        var v=s.get(DataComponents.POTION_CONTENTS);
        return v==null?"":v.potion().flatMap(q->q.unwrapKey()).map(k->k.location().toString()).orElse("");
    }
    private static String key(ItemStack s){return BuiltInRegistries.ITEM.getKey(s.getItem()).toString();}
    public static void mark(ServerPlayer player,BrewingStandMenu menu,ItemStack[] old){
        if(!SeasonProgress.active(player)||player.containerMenu!=menu||
                !(menu.getSlot(0).container instanceof BrewingStandBlockEntity be)||be.getLevel()!=player.level())return;
        boolean supplied=false;
        for(int i=0;i<4;i++){
            ItemStack now=menu.getSlot(i).getItem();
            if(!now.isEmpty()&&!ItemStack.isSameItemSameComponents(old[i],now))supplied=true;
        }
        var d=be.getPersistentData();
        if(be.getItem(3).isEmpty()){
            if(d.contains(TOKEN)){d.remove(TOKEN);be.setChanged();}
            return;
        }
        if(!supplied)return;
        var token=new CompoundTag();
        token.putString("ingredient",key(be.getItem(3)));
        token.putUUID("owner",player.getUUID());
        for(int i=0;i<3;i++)token.putString("input"+i,contents(be.getItem(i)));
        d.put(TOKEN,token);be.setChanged();
    }
    public static void before(ServerLevel l,BlockPos pos,NonNullList<ItemStack> stacks){
        if(!(l.getBlockEntity(pos) instanceof BrewingStandBlockEntity be))return;
        var d=be.getPersistentData();if(!d.contains(TOKEN))return;
        var token=d.getCompound(TOKEN);
        if(!key(stacks.get(3)).equals(token.getString("ingredient"))){d.remove(TOKEN);return;}
        for(int i=0;i<3;i++)if(!contents(stacks.get(i)).equals(token.getString("input"+i)))token.remove("input"+i);
    }
    public static void after(ServerLevel l,BlockPos pos,NonNullList<ItemStack> stacks){
        if(!(l.getBlockEntity(pos) instanceof BrewingStandBlockEntity be))return;
        var d=be.getPersistentData();if(!d.contains(TOKEN))return;
        var token=d.getCompound(TOKEN);d.remove(TOKEN);be.setChanged();
        if(!token.hasUUID("owner"))return;
        if(!(l.getPlayerByUUID(token.getUUID("owner")) instanceof ServerPlayer p)||!SeasonProgress.active(p))return;
        for(int i=0;i<3;i++){
            var stack=stacks.get(i);var effect=stack.get(DataComponents.POTION_CONTENTS);
            if(effect==null||!effect.hasEffects()||!token.contains("input"+i))continue;
            String id=contents(stack);
            if(!id.isEmpty()&&!id.equals(token.getString("input"+i)))
                SeasonProgress.potion(p,id.replace(":strong_",":").replace(":long_",":"));
        }
    }
}
