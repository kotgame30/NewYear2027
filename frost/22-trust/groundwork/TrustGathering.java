package groundwork;

import java.io.IOException;
import java.util.function.IntSupplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Explicit pre-campaign gathering inside Arena's normal pause. No separate inventory or roster. */
final class TrustGathering {
    private static final String FLAG="trustGather";
    // On the wrapped present in front of the lodge tree.
    static final BlockPos BELL=new BlockPos(-48,102,-3);
    private static final int[] ANGLES={-12,12,-37,37,-62,62};
    private final Integrated mod;
    private final Arena arena;
    private final IntSupplier size;
    private final ServerBossEvent bar=new ServerBossEvent(Component.empty(),
        BossEvent.BossBarColor.BLUE,BossEvent.BossBarOverlay.NOTCHED_6);
    private boolean requested;
    private boolean armed;
    private int lastOnline=-1,lastReady=-1;

    TrustGathering(Integrated mod,Arena arena,IntSupplier size){
        this.mod=mod;
        this.arena=arena;
        this.size=size;
    }

    boolean active(){return armed||requested;}
    boolean full(){return active()&&mod.server.getPlayerCount()>size.getAsInt();}
    void save(CompoundTag event){if(requested)event.putBoolean(FLAG,true);}
    void clearFlag(CompoundTag next){next.getCompound("event").remove(FLAG);}
    private void updateFlag(boolean value)throws IOException{
        var next=mod.store.edit();
        if(value)next.getCompound("event").putBoolean(FLAG,true);
        else clearFlag(next);
        mod.store.commit(next);
    }

    int begin(){
        if(!mod.ready()||mod.store.view().contains("trustIntro")||active()
            ||arena.active()&&!arena.inLodge()||mod.server.getPlayerCount()>size.getAsInt()){
            System.out.println("FROST TRUST GATHER REFUSED | Проверьте состав, состояние забега и кампании.");
            return 0;
        }
        try{
            requested=true;
            boolean previous=arena.inLodge();
            if(previous)updateFlag(true);
            else if(arena.pause()!=1)return 0;
            arena.resetReady();
            load();
            for(var p:mod.server.getPlayerList().getPlayers())welcome(p);
            System.out.println("FROST TRUST GATHER OPEN | После сбора участников введите frost trust start");
            return 1;
        }catch(IOException failure){mod.fail(failure);return 0;}
        finally{requested=false;}
    }

    int cancel(){
        if(!mod.ready()||!armed||mod.store.view().contains("trustIntro"))return 0;
        try{
            updateFlag(false);
            close();
            arena.resetReady();
            System.out.println("FROST TRUST GATHER CANCELLED | Перерыв продолжается. Возврат через frost resume.");
            return 1;
        }catch(IOException failure){mod.fail(failure);return 0;}
    }

    void load()throws IOException{
        bar.removeAllPlayers();
        lastOnline=lastReady=-1;
        armed=mod.store.view().getCompound("event").getBoolean(FLAG);
        if(armed&&(!arena.inLodge()||mod.store.view().contains("trustIntro")))
            throw new IOException("Gathering without an isolated lodge");
        if(armed){
            arena.level().setBlock(BELL,Blocks.BELL.defaultBlockState(),3);
            refresh();
        }else if(arena.level().getBlockState(BELL).is(Blocks.BELL)){
            arena.level().setBlock(BELL,Blocks.AIR.defaultBlockState(),3);
        }
    }

    void close(){
        if(!armed)return;
        armed=false;
        bar.removeAllPlayers();
        if(arena.level().getBlockState(BELL).is(Blocks.BELL))
            arena.level().setBlock(BELL,Blocks.AIR.defaultBlockState(),3);
    }

    void welcome(ServerPlayer p){
        if(!armed)return;
        // Keep sight lines and the bell within reach, even when everyone logs in together.
        for(int angle:ANGLES){
            double x=BELL.getX()+.5+3.65*Math.sin(Math.toRadians(angle));
            double z=BELL.getZ()+.5+3.65*Math.cos(Math.toRadians(angle));
            if(bar.getPlayers().stream().anyMatch(other->other!=p&&other.distanceToSqr(x,101,z)<1))continue;
            if(!arena.level().noCollision(p,p.getBoundingBox().move(x-p.getX(),101-p.getY(),z-p.getZ())))continue;
            p.connection.teleport(x,101,z,180-angle,-6);
            break;
        }
        bar.addPlayer(p);
        p.displayClientMessage(Component.literal("Сбор у ёлки  •  позвоните в колокол, когда будете готовы.")
            .withStyle(ChatFormatting.GOLD),true);
    }
    void leave(ServerPlayer p){bar.removePlayer(p);}
    void hint(ServerPlayer p,boolean ready){
        int step=Math.floorMod(mod.server.getTickCount()/100,3);
        String text=switch(step){
            case 1->"Жребий определит напарника. Итог узнаете только вы двое.";
            case 2->"От вашего выбора зависят припасы и порядок выхода.";
            default->ready?"Вы готовы  •  повторный звон снимет отметку":"ПКМ по колоколу у ёлки  •  отметить готовность";
        };
        p.displayClientMessage(Component.literal(text).withStyle(ready?ChatFormatting.AQUA:ChatFormatting.GOLD),true);
    }
    private void refresh(){
        int online=bar.getPlayers().size(),ready=arena.readyCount(),target=size.getAsInt();
        if(lastOnline==online&&lastReady==ready)return;
        lastOnline=online;
        lastReady=ready;
        bar.setName(Component.literal("Два обещания  •  в зале "+online+"/"+target+"  •  готовы "+ready+"/"+target));
        bar.setProgress(Math.min(1f,(float)ready/target));
        bar.setColor(ready==target?BossEvent.BossBarColor.GREEN:BossEvent.BossBarColor.BLUE);
        if(ready==target)for(var p:bar.getPlayers())
            p.playNotifySound(SoundEvents.AMETHYST_BLOCK_CHIME,SoundSource.PLAYERS,1.0f,1.6f);
    }
    void tick(){
        if(mod.server.getTickCount()%10!=0)return;
        refresh();
        arena.level().sendParticles(ParticleTypes.END_ROD,BELL.getX()+.5,BELL.getY()+.95,BELL.getZ()+.5,
            2,.22,.07,.22,.015);
    }
    boolean interact(PlayerInteractEvent.RightClickBlock e){
        if(!armed||!(e.getEntity() instanceof ServerPlayer p)||p.level()!=arena.level()
                ||!e.getPos().equals(BELL)||!arena.pending(p)||!WinterLodge.contains(p))return false;
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
        if(e.getHand()==InteractionHand.MAIN_HAND){
            arena.toggleReady(p);
            arena.level().playSound(null,BELL,SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,.7f,1.12f);
            refresh();
        }
        return true;
    }
}
