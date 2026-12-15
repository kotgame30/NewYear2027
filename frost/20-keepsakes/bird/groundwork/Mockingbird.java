package groundwork;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Short, local sounds only. A playback retains no reference to the player or their later path. */
final class Mockingbird extends Item {
    private static final String DEADLINE = "FrostMockingbirdUntil";
    private static final int COOLDOWN = 25*20;
    private static final int DELAY = 5*20, STEPS = 12, BEAT = 6;
    private static final float[] NOTES = {.75f,1.125f,1.5f};

    static void register(IEventBus bus) {
        var items = DeferredRegister.createItems("luckygroundwork");
        items.register("mockingbird",Mockingbird::new);
        items.register(bus);
    }

    private Mockingbird() { super(new Properties().stacksTo(1)); }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        var stack = player.getItemInHand(hand);
        if (hand!=InteractionHand.MAIN_HAND) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) return InteractionResultHolder.success(stack);
        if (player instanceof ServerPlayer p && Integrated.playBird(p)) return InteractionResultHolder.consume(stack);
        return InteractionResultHolder.fail(stack);
    }

    @Override public void appendHoverText(ItemStack stack,TooltipContext context,List<Component> lines,TooltipFlag flag) {
        lines.add(Component.literal("ПКМ • три ноты для всех в радиусе 64 м").withStyle(ChatFormatting.AQUA));
        lines.add(Component.literal("Shift + ПКМ • через 5 с шаги вперёд").withStyle(ChatFormatting.GOLD));
        lines.add(Component.literal("В конце — скрип сундука. Стена прервёт след.").withStyle(ChatFormatting.GRAY));
        lines.add(Component.literal("Вне укрытия • перерыв 25 с").withStyle(ChatFormatting.GRAY));
    }

    private static boolean usable(ServerLevel level,BlockPos pos) {
        return !level.isOutsideBuildHeight(pos) && level.getWorldBorder().isWithinBounds(pos)
            && !Groundwork.protects(level,pos) && level.hasChunkAt(pos);
    }

    private static boolean clear(ServerLevel level,BlockPos pos) {
        var state=level.getBlockState(pos);
        return state.getFluidState().isEmpty() && (state.is(Blocks.SNOW) || state.getCollisionShape(level,pos).isEmpty());
    }

    private static boolean freeColumn(ServerLevel level,BlockPos pos) {
        return usable(level,pos) && clear(level,pos) && clear(level,pos.above());
    }

    private static BlockPos nextFloor(ServerLevel level,BlockPos previous,int dx,int dz) {
        if (!freeColumn(level,previous)) return null;
        // Don't cut through a closed corner when looking diagonally.
        if (dx!=0 && dz!=0 && (!freeColumn(level,previous.offset(dx,0,0))
                || !freeColumn(level,previous.offset(0,0,dz)))) return null;
        var next=previous.offset(dx,0,dz);
        if (!usable(level,next)) return null;
        for (int dy : new int[]{0,1,-1}) {
            if (dy>0 && !clear(level,previous.above(2))) continue;
            if (dy<0 && !clear(level,next.above())) continue;
            var feet=next.above(dy);
            if (!freeColumn(level,feet)) continue;
            var floor=feet.below();
            var state=level.getBlockState(floor);
            if (state.getFluidState().isEmpty() && state.isFaceSturdy(level,floor,Direction.UP)) return feet;
        }
        return null;
    }

    static final class Voices {
        private final Integrated mod;
        private final List<Playback> active = new ArrayList<>();
        Voices(Integrated mod) { this.mod=mod; }

        boolean play(ServerPlayer p) {
            var level=p.serverLevel();
            var pos=p.blockPosition();
            if (!mod.ready() || level!=mod.server.overworld() || mod.arena.active() || mod.arena.pending(p)
                || !Integrated.survival(p) || !p.isAlive() || p.isRemoved() || p.isSleeping() || p.isPassenger()
                || !usable(level,pos)) {
                p.displayClientMessage(Component.literal("Свисток работает в выживании вне укрытия в Верхнем мире."),true);
                return false;
            }
            boolean decoy=p.isShiftKeyDown();
            if (decoy && (!p.onGround() || !freeColumn(level,pos))) {
                p.displayClientMessage(Component.literal("Для ложных шагов встань на землю."),true);
                return false;
            }
            // Game time freezes with the Overworld. PlayerPersisted survives death, relog and server restarts.
            var data=SurvivalStore.child(p.getPersistentData(),Player.PERSISTED_NBT_TAG);
            long now=level.getGameTime(), left=data.getLong(DEADLINE)-now;
            if (left>0) {
                p.displayClientMessage(Component.literal("Пересмешник • ещё "+((left+19)/20)+" с"),true);
                return false;
            }
            var item=p.getMainHandItem().getItem();
            if (!(item instanceof Mockingbird)) return false;
            active.add(new Playback(pos,p.getYRot(),decoy,now));
            data.putLong(DEADLINE,now+COOLDOWN);
            p.getCooldowns().addCooldown(item,COOLDOWN);
            p.displayClientMessage(Component.literal(decoy ? "Через 5 с отсюда зазвучат шаги. Уходи!" :
                "Пересмешник • три ноты слышны всем вокруг."),true);
            if (Boolean.getBoolean("frost.previewTrace")) System.out.println("FROST BIRD "+(decoy?"DECOY":"CALL"));
            return true;
        }

        void tick() {
            if (!active.isEmpty()) active.removeIf(voice->voice.tick(mod.server.overworld()));
        }
        void clear() { active.clear(); }
    }

    private static final class Playback {
        private BlockPos pos;
        private final int dx,dz;
        private final boolean decoy;
        private long next;
        private int index;

        Playback(BlockPos start,float yaw,boolean decoy,long now) {
            pos=start.immutable();
            double angle=Math.toRadians(yaw);
            dx=(int)Math.round(-Math.sin(angle));
            dz=(int)Math.round(Math.cos(angle));
            this.decoy=decoy;
            next=now+(decoy?DELAY:0);
        }

        boolean tick(ServerLevel level) {
            if (level.getGameTime()<next) return false;
            if (!usable(level,pos)) return true;
            next=level.getGameTime()+BEAT;
            if (!decoy) {
                level.playSound(null,pos,SoundEvents.NOTE_BLOCK_FLUTE.value(),SoundSource.RECORDS,4f,NOTES[index]);
                level.sendParticles(ParticleTypes.NOTE,pos.getX()+.5,pos.getY()+1.8,pos.getZ()+.5,
                    0,(7+index*5)/24d,0,0,1);
                return ++index==NOTES.length;
            }
            if (index==STEPS) {
                if (freeColumn(level,pos))
                    level.playSound(null,pos,SoundEvents.CHEST_OPEN,SoundSource.RECORDS,1.15f,1f);
                return true;
            }
            var dest=nextFloor(level,pos,dx,dz);
            if (dest==null) return true;
            pos=dest;
            var material=level.getBlockState(pos).is(Blocks.SNOW) ? level.getBlockState(pos) : level.getBlockState(pos.below());
            level.playSound(null,pos,material.getSoundType().getStepSound(),SoundSource.RECORDS,.85f,
                index++%2==0?.93f:1.04f);
            return false;
        }
    }
}
