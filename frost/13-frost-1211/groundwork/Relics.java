package groundwork;

import java.util.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class Relics {
    private static final ResourceLocation GUN=ResourceLocation.parse("gun_mods:gun");
    private final Integrated mod;
    Relics(Integrated mod) { this.mod=mod; }
    boolean guns() { return BuiltInRegistries.ITEM.containsKey(GUN); }

    private ItemStack rune(boolean veil) {
        var stack=new ItemStack(veil?Items.ECHO_SHARD:Items.PRISMARINE_SHARD);
        var tag=new CompoundTag();
        tag.putString("frost_rune",veil?"veil":"flare");
        stack.set(DataComponents.CUSTOM_DATA,CustomData.of(tag));
        stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE,true);
        stack.set(DataComponents.CUSTOM_NAME,Component.literal(veil?"Руна тени":"Руна откровения")
            .withStyle(veil?ChatFormatting.LIGHT_PURPLE:ChatFormatting.AQUA));
        String text=veil?"ПКМ • исчезни на 12 сек. Броня и вещи в руках видны.":"ПКМ • подсвети всех в радиусе 16 блоков на 6 сек. Себя тоже.";
        stack.set(DataComponents.LORE,new ItemLore(List.of(Component.literal(text),Component.literal("Одно применение • вне укрытия"))));
        return stack;
    }

    void drop(BlockPos pos) {
        var world=mod.server.overworld();
        ItemStack stack;
        String id;
        if (guns() && world.random.nextInt(100)<mod.settings.wild().gun()) {
            stack=new ItemStack(BuiltInRegistries.ITEM.get(GUN));
            id=GUN.toString();
        } else {
            int roll=world.random.nextInt(10);
            if (roll<7) {
                stack=rune(roll<4);
                id=roll<4?"veil":"flare";
            } else {
                id=roll==7?"minecraft:ender_pearl":"minecraft:golden_apple";
                stack=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)));
            }
        }
        if (stack.isEmpty()) throw new IllegalStateException("Missing relic "+id);
        var entity=new ItemEntity(world,pos.getX()+.5,pos.getY()+.8,pos.getZ()+.5,stack);
        entity.setDefaultPickUpDelay();
        if (world.addFreshEntity(entity)) System.out.println("FROST RELIC drop="+id);
    }

    void use(PlayerInteractEvent.RightClickItem e) {
        if (!mod.ready() || e.isCanceled() || !(e.getEntity() instanceof ServerPlayer p)) return;
        var stack=e.getItemStack();
        boolean gun=BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(GUN);
        boolean veil=stack.is(Items.ECHO_SHARD);
        if (!gun) {
            if (!veil && !stack.is(Items.PRISMARINE_SHARD)) return;
            String mark=stack.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag().getString("frost_rune");
            if (!mark.equals(veil?"veil":"flare")) return;
        }
        if (mod.arena.active() || mod.arena.pending(p) || !Integrated.survival(p) ||
            Groundwork.protects(p.level(),p.blockPosition()) || p.getCooldowns().isOnCooldown(stack.getItem())) {
            e.setCancellationResult(InteractionResult.FAIL);
            e.setCanceled(true);
            return;
        }
        if (gun) {
            p.getCooldowns().addCooldown(stack.getItem(),40);
            return;
        }
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        var world=p.serverLevel();
        if (veil) {
            p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY,240,0,false,false,true));
            world.sendParticles(ParticleTypes.REVERSE_PORTAL,p.getX(),p.getY()+1,p.getZ(),40,.5,.75,.5,.1);
            p.sendSystemMessage(Component.literal("Тень • 12 секунд. Сними броню и спрячь вещи в руках, чтобы исчезнуть."));
        } else {
            for (var target:world.players()) {
                if (!target.isAlive() || !Integrated.survival(target) || target.distanceToSqr(p)>256 ||
                    Groundwork.protects(world,target.blockPosition())) continue;
                target.addEffect(new MobEffectInstance(MobEffects.GLOWING,120,0,false,true,true));
                target.sendSystemMessage(Component.literal("Руна откровения • на 6 секунд все рядом видны, включая заклинателя."));
            }
            world.sendParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1,p.getZ(),45,2,1,2,.15);
        }
        p.getCooldowns().addCooldown(stack.getItem(),60);
        stack.shrink(1);
        WinterTrail.chime(p);
        System.out.println("FROST RELIC cast="+(veil?"veil":"flare"));
    }

    // The optional mod's native balance is unsuitable for a short survival session.
    void balance(LivingIncomingDamageEvent e) {
        if (!mod.ready() || e.isCanceled()) return;
        var source=e.getSource().getDirectEntity();
        if (source!=null && BuiltInRegistries.ENTITY_TYPE.getKey(source.getType()).getNamespace().equals("gun_mods"))
            e.setAmount(Math.min(e.getAmount(),6f));
    }
}
