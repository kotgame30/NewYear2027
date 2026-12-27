package fw.theatre;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.item.enchantment.*;
import net.minecraft.util.RandomSource;
import static net.minecraft.world.item.Items.*;

/** One physical inventory per prop. Only the server stores stacks, never in the render packet. */
final class StageCache extends SimpleContainer {
    private final SnowDecor.Prop prop;
    private final Set<UUID> viewers=new HashSet<>();
    private final String kind,title,opening,closing;
    private StageCache(SnowDecor.Prop prop){
        super(27);
        this.prop=prop;
        kind=prop.rig.code;
        title=switch(kind){
            case "01_06" -> "Сундук мастера";
            case "01_02" -> "Выдвижной ящик";
            case "03_06" -> "Тайник костюмера";
            case "00_06" -> "Ящик под завалом";
            default -> throw new IllegalArgumentException(kind);
        };
        opening=switch(kind){case "01_02"->"drawer_open";case "00_06"->"unfurl";default->"open";};
        closing=switch(kind){case "01_02"->"drawer_close";case "00_06"->"";default->"close";};
    }
    static void plant(ServerLevel level,net.minecraft.core.BlockPos pos,String id,int tier,boolean fresh){
        if(!(level.getBlockEntity(pos) instanceof SnowDecor.Prop p)||p.rig==null)
            throw new IllegalStateException("Missing trunk "+pos);
        if(!fresh){
            if(p.cache==null)throw new IllegalStateException("No saved inventory "+pos);
            return;
        }
        if(p.cache!=null)throw new IllegalStateException("Repeated loot anchor "+pos);
        p.cache=new StageCache(p);
        p.cache.stock(level,id,tier);
        p.setChanged();
    }
    void save(CompoundTag tag,HolderLookup.Provider access){
        var box=new CompoundTag();
        ContainerHelper.saveAllItems(box,getItems(),true,access);
        tag.put("StageInventory",box);
    }
    static StageCache read(SnowDecor.Prop p,CompoundTag tag,HolderLookup.Provider access){
        var box=new StageCache(p);
        ContainerHelper.loadAllItems(tag.getCompound("StageInventory"),box.getItems(),access);
        return box;
    }
    @Override public void setChanged(){super.setChanged();prop.setChanged();}
    @Override public boolean stillValid(Player p){
        return p.isAlive()&&!p.isSpectator()&&!prop.isRemoved()&&prop.getLevel()==p.level()
            &&prop.getBlockPos().closerToCenterThan(p.getEyePosition(),8)
            && p.level().getBlockEntity(prop.getBlockPos())==prop
            &&p.level() instanceof ServerLevel w&&!groundwork.Integrated.freezes(w);
    }
    boolean show(ServerPlayer user){
        if(!stillValid(user)||viewers.contains(user.getUUID()))return false;
        return user.openMenu(new SimpleMenuProvider((id,inv,p)->ChestMenu.threeRows(id,inv,this),Component.literal(title))).isPresent();
    }
    @Override public void startOpen(Player p){
        if(viewers.add(p.getUUID())&&viewers.size()==1)animate(true);
    }
    @Override public void stopOpen(Player p){
        if(viewers.remove(p.getUUID())&&viewers.isEmpty())animate(false);
    }
    private void animate(boolean open){
        if(!(prop.getLevel() instanceof ServerLevel w)||prop.isRemoved())return;
        var pos=prop.getBlockPos();
        double progress=prop.motion==null?1:Math.clamp(prop.age(0)/prop.motion.ticks(),0.,1.);
        if(SnowDecor.play(w,pos,open?opening:closing)){
            if(prop.motion!=null&&progress<1&&!closing.isEmpty()){
                prop.since-=Math.round(prop.motion.ticks()*(1-progress));
                prop.sync();
            }
            w.playSound(null,pos,open?SoundEvents.CHEST_OPEN:SoundEvents.CHEST_CLOSE,SoundSource.BLOCKS,.56f,kind.equals("01_02")?1.18f:.97f);
        }
    }
    private void item(int slot,Item type,int count){setItem(slot,new ItemStack(type,count));}
    private void special(ServerLevel w,Item type,ResourceKey<Enchantment> effect,int rank,String name){
        var prize=new ItemStack(type);
        prize.enchant(w.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(effect),rank);
        prize.set(DataComponents.CUSTOM_NAME,Component.literal(name));
        setItem(13,prize);
    }
    private void stock(ServerLevel w,String key,int tier){
        if(tier==0){
            int slot=0;
            for(var item:new Item[]{DIAMOND_HELMET,DIAMOND_CHESTPLATE,DIAMOND_LEGGINGS,DIAMOND_BOOTS,DIAMOND_SWORD})item(slot++,item,1);
            item(6,COOKED_BEEF,16);item(8,SHIELD,1);return;
        }
        var rand=RandomSource.create(w.getSeed()^SnowPlay.stockKey(prop.getBlockPos()).asLong());
        if(tier==5){
            switch(kind){
                case "01_02" -> {item(12,IRON_NUGGET,5+rand.nextInt(5)); item(14,ARROW,3+rand.nextInt(5));}
                case "00_06" -> {item(12,TORCH,5);item(14,rand.nextBoolean()?COAL:RAW_IRON,3);}
                case "03_06" -> {item(12,GOLDEN_CARROT,3);item(14,EXPERIENCE_BOTTLE,2);}
                case "01_06" -> {item(12,IRON_INGOT,2);item(14,COOKED_CHICKEN,4);}
            }
            return;
        }
        switch(key){
            case "springs" -> {special(w,BOW,Enchantments.POWER,1,"Тетива кукловода");item(14,ARROW,16);}
            case "supply" -> {item(13,SHIELD,1);item(14,GOLDEN_CARROT,4);}
            case "master" -> {special(w,IRON_AXE,Enchantments.SHARPNESS,3,"Топор бутафора");item(14,EXPERIENCE_BOTTLE,4);}
            case "secret" -> {special(w,CROSSBOW,Enchantments.QUICK_CHARGE,2,"Щелчок затвора");item(14,ARROW,18);}
            case "glass" -> {item(13,SPYGLASS,1);item(14,AMETHYST_SHARD,5);}
            case "back" -> {special(w,IRON_BOOTS,Enchantments.FEATHER_FALLING,3,"Тихий выход");item(14,RABBIT_FOOT,1);}
            case "hidden" -> {special(w,DIAMOND_HELMET,Enchantments.PROTECTION,2,"Маска дублёра");item(14,GOLD_INGOT,3);}
            case "keys" -> {item(13,DIAMOND,2);item(14,EXPERIENCE_BOTTLE,6);}
            case "old" -> {special(w,BOW,Enchantments.POWER,3,"Старая афиша");item(14,ARROW,24);}
            case "booth" -> {special(w,CROSSBOW,Enchantments.MULTISHOT,1,"Залп из ложи");item(14,ARROW,20);}
            case "metal" -> {special(w,DIAMOND_PICKAXE,Enchantments.EFFICIENCY,3,"Резец механика");item(14,IRON_INGOT,7);}
            case "rope" -> {special(w,DIAMOND_BOOTS,Enchantments.FEATHER_FALLING,4,"Шаг канатоходца");item(14,GOLDEN_APPLE,1);}
            case "pit" -> {special(w,DIAMOND_SWORD,Enchantments.SHARPNESS,3,"Камертон");item(14,EXPERIENCE_BOTTLE,8);}
            case "side" -> {special(w,DIAMOND_CHESTPLATE,Enchantments.PROTECTION,3,"Парадный мундир");item(14,GOLDEN_APPLE,2);}
            case "store" -> {item(13,TOTEM_OF_UNDYING,1);item(14,DIAMOND,3);}
            default -> throw new IllegalArgumentException(key);
        }
        item(11,tier<3?COOKED_BEEF:GOLDEN_CARROT,2+tier);
        if(tier>=2){
            var medicine=new ItemStack(POTION);
            medicine.set(DataComponents.POTION_CONTENTS,new PotionContents(tier>=3?Potions.STRONG_HEALING:Potions.HEALING));
            setItem(15,medicine);
        }
        item(4,rand.nextBoolean()?LAPIS_LAZULI:EXPERIENCE_BOTTLE,tier+1);
    }
}
