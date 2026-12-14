package groundwork;

import java.io.IOException;
import java.util.*;
import mod.lucky.java.game.LuckyBlockEntityData;
import mod.lucky.neoforge.ForgeLuckyRegistry;
import mod.lucky.neoforge.game.LuckyBlockEntity;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** A world has a finite budget. Every generated position is retired permanently on its first opening. */
final class WildLuck {
    private final Integrated mod;
    private final Map<BlockPos,String> marks=new HashMap<>();
    private int remaining;
    WildLuck(Integrated mod) { this.mod=mod; }

    void load() {
        var data=mod.store.view().getCompoundOrEmpty("wild");
        for (String key:data.keySet()) {
            var pos=BlockPos.of(Long.parseLong(key));
            if (!mod.server.overworld().getWorldBorder().isWithinBounds(pos) || mod.mapped(pos))
                throw new IllegalStateException("Invalid wild site");
            marks.put(pos,data.getStringOr(key,""));
        }
        remaining=interval();
        System.out.println("FROST WILD loaded="+marks.size()+" guns="+mod.relics.guns());
    }

    private int interval() { return mod.settings.wild().interval()*20; }
    String site(BlockPos pos) { return marks.containsKey(pos)?"wild-"+pos.asLong():null; }
    boolean matches(BlockPos pos,BlockEntity block) {
        String mark=marks.get(pos);
        return mark!=null && !mark.isEmpty() && mark.equals(block.getPersistentData().getStringOr("frost_mark",""));
    }

    void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("frost")
            .then(Commands.literal("wild").requires(s -> s.source==s.getServer() && s.getEntity()==null)
                .then(Commands.literal("spawn").executes(c -> {
                    if (spawn()) return 1;
                    System.out.println("FROST WILD skipped: no safe spot, inactive world or limit reached");
                    return 0;
                }))
                .then(Commands.literal("status").executes(c -> {
                    if (!mod.ready()) return 0;
                    System.out.println("FROST WILD total="+marks.size()+" limit="+mod.settings.wild().limit()+
                        " ticks="+remaining+" guns="+mod.relics.guns());
                    return 1;
                }))));
    }

    void tick() {
        if (interval()==0 || mod.server.getPlayerCount()==0 || marks.size()>=mod.settings.wild().limit()) return;
        if (--remaining<=0) remaining=spawn()?interval():Math.min(interval(),400);
    }

    private boolean spawn() {
        if (!mod.ready() || mod.arena.active() || marks.size()>=mod.settings.wild().limit()) return false;
        var world=mod.server.overworld();
        var players=world.players().stream().filter(Integrated::survival).filter(ServerPlayer::isAlive)
            .filter(p->!mod.arena.pending(p)).toList();
        if (players.isEmpty()) return false;
        var center=players.get(world.random.nextInt(players.size())).blockPosition();
        for (int attempt=0;attempt<64;attempt++) {
            double angle=world.random.nextDouble()*2*Math.PI;
            int radius=48+world.random.nextInt(41);
            int x=center.getX()+(int)Math.round(Math.cos(angle)*radius);
            int z=center.getZ()+(int)Math.round(Math.sin(angle)*radius);
            var pos=location(world,x,z);
            if (pos==null) continue;
            try { return install(world,pos); }
            catch (IOException | RuntimeException failure) { mod.fail(failure); return false; }
        }
        return false;
    }

    private BlockPos location(ServerLevel world,int x,int z) {
        // Keep the entire inspected patch in a loaded chunk. Never request terrain generation.
        if ((x&15)<3 || (x&15)>12 || (z&15)<3 || (z&15)>12) return null;
        if (Math.hypot(x-1680,z+1576)<100 || Math.abs(x-1680)>835 || Math.abs(z+1576)>835) return null;
        for (var player:world.players()) if (Math.hypot(x-player.getX(),z-player.getZ())<32) return null;
        int nearby=0;
        for (var old:marks.keySet()) {
            double distance=Math.hypot(x-old.getX(),z-old.getZ());
            if (distance<32 || (distance<180 && ++nearby>=6)) return null;
        }
        var chunk=world.getChunkSource().getChunkNow(x>>4,z>>4);
        if (chunk==null || !chunk.getBlockEntities().isEmpty()) return null;
        BlockPos top=Groundwork.surface(chunk,x,z);
        if (top==null) return null;
        if (chunk.getBlockState(top).is(Blocks.SNOW)) top=top.above();
        if (mod.mapped(top) || !world.getWorldBorder().isWithinBounds(top) || !world.canSeeSky(top)
            || !chunk.getBlockState(top).isAir() || !chunk.getBlockState(top.above()).isAir()) return null;
        for (int i=-2;i<=2;i++) for (int j=-2;j<=2;j++) {
            var near=Groundwork.surface(chunk,x+i,z+j);
            if (near==null || Math.abs(near.getY()-top.getY())>2) return null;
        }
        return top.immutable();
    }

    private boolean install(ServerLevel world,BlockPos pos) throws IOException {
        var next=mod.store.edit();
        String mark=UUID.randomUUID().toString();
        int roll=world.random.nextInt(10);
        int luck=roll<2?24:roll<5?-18:0;
        if (!world.isEmptyBlock(pos) || !world.setBlockAndUpdate(pos,mod.luckyBlock().defaultBlockState())) return false;
        if (!(world.getBlockEntity(pos) instanceof LuckyBlockEntity block))
            throw new IOException("Lucky Block entity unavailable");
        block.setComponents(DataComponentMap.builder().addAll(block.components())
            .set(ForgeLuckyRegistry.INSTANCE.getLuckComponent().get(),luck).build());
        block.setData(new LuckyBlockEntityData(List.of(),luck));
        block.getPersistentData().putString("frost_mark",mark);
        block.setChanged();
        SurvivalStore.child(next,"wild").putString(Long.toString(pos.asLong()),mark);
        mod.store.commit(next);
        marks.put(pos,mark);
        world.sendParticles(ParticleTypes.END_ROD,pos.getX()+.5,pos.getY()+1.3,pos.getZ()+.5,20,.4,.5,.4,.05);
        System.out.println("FROST WILD spawned="+marks.size()+" luck="+luck+" site="+pos.getX()+","+pos.getY()+","+pos.getZ());
        return true;
    }
}
