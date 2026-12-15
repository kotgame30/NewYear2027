package groundwork;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;
import static groundwork.SignalRound.*;

final class LuckySignal {
    private static final DustParticleOptions GOLD = new DustParticleOptions(new Vector3f(1f,.7f,.06f),1.25f);
    private static final DustParticleOptions TEAL = new DustParticleOptions(new Vector3f(.08f,1f,.9f),1.25f);
    private final BlockPos pos;
    private final SignalRound round = new SignalRound();

    LuckySignal(ServerLevel level, BlockPos pos) {
        this.pos = pos.immutable();
        for (var player : nearby(level)) {
            player.sendSystemMessage(Component.literal("Перекличка • Присядь у блока на 4 с — аметист.")
                .withStyle(ChatFormatting.GOLD));
            player.sendSystemMessage(Component.literal("Вдвоём 2 с • центр и кольцо. По осколку и зрение. Звон!")
                .withStyle(ChatFormatting.AQUA));
        }
    }

    private List<ServerPlayer> nearby(ServerLevel level) {
        return level.players().stream().filter(p -> p.isAlive() && !p.isRemoved() && !p.hasDisconnected()
            && Integrated.survival(p) && pos.closerToCenterThan(p.position(),14)).toList();
    }

    private Zone zone(ServerPlayer p) {
        double x = p.getX()-pos.getX()-.5, z = p.getZ()-pos.getZ()-.5;
        return SignalRound.zone(x*x+z*z,p.getY()-pos.getY());
    }

    boolean tick(ServerLevel level) {
        var players = nearby(level);
        var candidates = new ArrayList<Candidate>(players.size());
        for (var p : players) {
            if (p.isShiftKeyDown() && !p.isPassenger() && !p.isSleeping() && !p.isChangingDimension())
                candidates.add(new Candidate(p.getUUID(),zone(p)));
        }
        Result result = round.step(candidates);
        if (result != Result.WAIT) {
            finish(level,players,result);
            return true;
        }
        if (players.isEmpty()) return false;
        int left = round.left();
        if (left % 8 == 0) {
            rim(level,CENTRE,16,GOLD,round.caller()!=null);
            rim(level,INNER,20,TEAL,round.answer()!=null);
            rim(level,OUTER,32,TEAL,round.answer()!=null);
        }
        if (left % 5 == 0) for (var p : players) hint(p);
        if (left % 20 == 0 && (left <= 60 || round.solo() > 0))
            level.playSound(null,pos,SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.BLOCKS,.8f,
                round.pair()>0 ? 1.8f : 1f + round.solo()*.008f);
        return false;
    }

    private static String meter(int ticks,int goal) {
        return (ticks*100/goal)+"%";
    }

    private void hint(ServerPlayer p) {
        UUID id = p.getUUID();
        Zone zone = zone(p);
        boolean caller = id.equals(round.caller()), answer = id.equals(round.answer());
        String hint;
        ChatFormatting colour = ChatFormatting.AQUA;
        if ((caller || answer) && round.pair()>0) {
            hint = "Вместе • "+meter(round.pair(),PAIR);
            if (SOLO-round.solo() < PAIR-round.pair()) hint = "Поздний ответ • соло "+meter(round.solo(),SOLO);
        } else if (caller) {
            hint = "Один • "+meter(round.solo(),SOLO);
            colour = ChatFormatting.GOLD;
        } else if (answer) hint = "Кольцо • жди напарника в центре";
        else if (zone==Zone.CENTRE) {
            colour = ChatFormatting.GOLD;
            hint = round.caller()!=null ? "Центр занят • кольцо в 4–8 м" : "Центр • присядь на 4 с";
        } else if (zone==Zone.RING) {
            hint = round.answer()!=null ? "Кольцо занято" : "Кольцо • присядь для ответа";
        } else hint = "Перекличка • центр или кольцо 4–8 м";
        p.displayClientMessage(Component.literal(hint+" • "+((round.left()+19)/20)+" с").withStyle(colour),true);
    }

    // Follow nearby ground within the accepted height band, without loading chunks or placing blocks.
    private void rim(ServerLevel level, int radius, int points, DustParticleOptions colour, boolean lit) {
        for (int i=0;i<points;i++) {
            double angle = 2*Math.PI*i/points + round.left()*.008;
            double x = pos.getX()+.5+radius*Math.cos(angle), z = pos.getZ()+.5+radius*Math.sin(angle);
            var feet = BlockPos.containing(x,pos.getY(),z);
            if (!level.hasChunkAt(feet)) continue;
            for (int j=0;j<HEIGHT && level.getBlockState(feet).blocksMotion();j++) feet=feet.above();
            for (int j=0;j<HEIGHT && !level.getBlockState(feet.below()).blocksMotion();j++) feet=feet.below();
            level.sendParticles(colour,x,feet.getY()+(lit?.55:.28),z,1,.03,.06,.03,0);
        }
    }

    private void finish(ServerLevel level,List<ServerPlayer> players,Result result) {
        boolean pair = result==Result.PAIR;
        if (pair) {
            level.playSound(null,pos,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,4f,1.25f);
            level.sendParticles(ParticleTypes.GLOW,pos.getX()+.5,pos.getY()+1.5,pos.getZ()+.5,50,1,1,1,.05);
        }
        for (var p : players) {
            if (result==Result.TIMEOUT || !(p.getUUID().equals(round.caller()) || pair && p.getUUID().equals(round.answer()))) {
                String text = result==Result.TIMEOUT ? "Перекличка • время вышло" :
                    pair ? "Перекличка • двое успели!" : "Перекличка • осколок забрали";
                p.displayClientMessage(Component.literal(text),true);
                continue;
            }
            var shard = new ItemStack(Items.AMETHYST_SHARD);
            boolean full = !p.addItem(shard);
            if (full) p.drop(shard,false);
            if (pair) p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION,600,0));
            String reward = pair ? "На двоих • каждому аметист и 30 с ночного зрения." : "Тихо • ты забрал аметист.";
            p.displayClientMessage(Component.literal(reward).withStyle(ChatFormatting.GOLD),true);
            p.sendSystemMessage(Component.literal(full ? "Рюкзак полон! Ищи осколок у ног." :
                "Аметист можно обменять у вороны на вышке к северу от площади."));
            WinterTrail.chime(p);
        }
        System.out.println("FROST SIGNAL "+result);
    }
}
