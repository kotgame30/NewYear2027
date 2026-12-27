package fw.trials;

import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.registries.*;

final class Relics {
    private static final DeferredRegister<Item> ITEMS=DeferredRegister.create(Registries.ITEM,"frosttrials");
    private static final DeferredHolder<Item,Folio> BOOK=ITEMS.register("sealed_folio",Folio::new);
    static void register(IEventBus bus){
        ITEMS.register(bus);
        NeoForge.EVENT_BUS.addListener(Relics::lens);
    }
    static ItemStack prism(){
        // Retain the native zoom, first-person view and animation.
        ItemStack glass=new ItemStack(Items.SPYGLASS);
        CompoundTag a=new CompoundTag();a.putBoolean("fwPrism",true);
        glass.set(DataComponents.CUSTOM_DATA,CustomData.of(a));
        glass.set(DataComponents.CUSTOM_NAME,Component.literal("§bПризма последнего света"));
        glass.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        glass.set(DataComponents.LORE,new ItemLore(List.of(Component.literal("§7Рассмотри моба, чтобы увидеть его здоровье и расстояние."))));
        return glass;
    }
    private static void lens(LivingEntityUseItemEvent.Tick event){
        if(!(event.getEntity() instanceof ServerPlayer p)||p.tickCount%8!=0||p.isSpectator())return;
        var stack=event.getItem();
        if(!stack.is(Items.SPYGLASS)||!stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getBoolean("fwPrism"))return;
        Vec3 eye=p.getEyePosition(),end=p.pick(40,1,false).getLocation();
        var hit=ProjectileUtil.getEntityHitResult(p,eye,end,new AABB(eye,end).inflate(1),
            e->e instanceof Mob m&&m.isAlive()&&!m.isInvisibleTo(p)&&m.isPickable(),eye.distanceToSqr(end));
        if(hit==null||!(hit.getEntity() instanceof Mob mob)||!p.hasLineOfSight(mob))return;
        p.displayClientMessage(Component.literal("§b"+Math.round(p.distanceTo(mob))+" м §8· §f"+
            (int)Math.ceil(mob.getHealth())+" / "+(int)Math.ceil(mob.getMaxHealth())+" §c♥"),true);
    }
    static ItemStack folio(UUID id){
        ItemStack book=new ItemStack(BOOK.get());
        CompoundTag t=new CompoundTag();t.putUUID("edition",id);
        book.set(DataComponents.CUSTOM_DATA,CustomData.of(t));
        book.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        return book;
    }
    /** Private discovery receipt, never a free rank. No branch tables or
     * per-player identities are embedded in a tradable physical book. */
    static String knowledge(Dungeon d){
        return switch(d){
            case THEATRE -> "Призрак";
            case LYNX -> "Охотник за следами";
            case GLASS -> "Кузнец артефактов";
        };
    }
    static final class Folio extends Item {
        Folio(){super(new Properties().stacksTo(1).rarity(Rarity.RARE));}
        @Override public void appendHoverText(ItemStack s,TooltipContext c,List<Component> lines,TooltipFlag f){
            lines.add(Component.literal("§7Можно передать до изучения."));
            lines.add(Component.literal("§eПКМ §7· Осмотреть     §eShift + ПКМ §7· Изучить"));
        }
        @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
            var stack=player.getItemInHand(hand);
            if(level.isClientSide)return InteractionResultHolder.success(stack);
            if(!(player instanceof ServerPlayer p)||!Returns.active(p.serverLevel())||!p.isAlive()||p.isSpectator()||p.isCreative()
                ||groundwork.Integrated.freezes(level))return InteractionResultHolder.fail(stack);
            var db=Returns.current().data;
            var t=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
            if(t.hasUUID("edition"))for(var e:db.entries.entrySet()){
                var candidates=e.getValue().pages;
                var issued=candidates.values().stream().filter(a->!a.spent&&t.getUUID("edition").equals(a.edition)).findFirst().orElse(null);
                if(issued==null)continue;
                UUID id=p.getUUID();
                String name=knowledge(e.getKey());
                if(candidates.containsKey(id)&&candidates.get(id).learned){
                    p.displayClientMessage(Component.literal("§7Ты уже знаешь этот путь. Передай книгу другому игроку."),true);
                }else if(!p.isShiftKeyDown()){
                    p.sendSystemMessage(Component.literal("§6"+name+" §7· Изучение сохранит открытие без бесплатных рангов. Зажми Shift и нажми ПКМ."));
                }else{
                    issued.spent=true;
                    e.getValue().member(id).learned=true;
                    stack.shrink(1);p.getInventory().setChanged();
                    db.setDirty();p.serverLevel().getDataStorage().save();
                    p.sendSystemMessage(Component.literal("§bЗапись изучена §f· "+name+" §7· Открытие в журнале /dungeons"));
                }
                return InteractionResultHolder.consume(stack);
            }
            p.displayClientMessage(Component.literal("§7Печать погасла или принадлежит другому миру."),true);
            return InteractionResultHolder.fail(stack);
        }
    }
}
