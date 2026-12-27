package shelterchecks;

import frostbases.PowerNode;
import frostbases.PowerMenu;
import java.util.function.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import static frostbases.PowerMenu.Reading.*;

/** Real chunk unload/reload, isolated test copy only. No production hooks or chunk scans. */
final class ChunkEdgeTrial {
    private static final BlockPos BATTERY=new BlockPos(511,61,512), CABLE=BATTERY.east(), LAMP=CABLE.above();
    private final ServerLevel w; private final ServerPlayer p;
    private PowerNode departed;
    private int saved, prior;
    ChunkEdgeTrial(ServerLevel w,ServerPlayer p){this.w=w;this.p=p;}
    @FunctionalInterface interface Mount{void apply(BlockPos support,Direction side,String series);}
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private PowerNode node(BlockPos pos){if(w.getBlockEntity(pos) instanceof PowerNode n)return n;throw new AssertionError("missing fixture "+pos);}
    private boolean loaded(BlockPos pos){return w.getChunkSource().getChunkNow(pos.getX()>>4,pos.getZ()>>4)!=null;}
    private boolean lit(){return w.getBlockState(LAMP).getValue(BlockStateProperties.LIT);}
    private void force(boolean active){w.setChunkForced(BATTERY.getX()>>4,BATTERY.getZ()>>4,active);w.setChunkForced(CABLE.getX()>>4,CABLE.getZ()>>4,active);}
    private void go(boolean home){if(home)p.teleportTo(w,510.5,61,510.5,0,0);else p.teleportTo(w,1024.5,80,1024.5,0,0);}
    void schedule(Consumer<Runnable> run,IntConsumer wait,BiConsumer<BlockPos,String> place,Mount mount,
                  BiConsumer<BlockPos,Integer> flip,Function<BlockPos,PowerMenu> open){
        run.accept(()->{p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);force(true);go(true);wait.accept(60);});
        run.accept(()->{
            check(loaded(BATTERY)&&loaded(CABLE),"cross-chunk fixture loaded");
            // Deliberately use an otherwise empty area. Floor support belongs solely to this test.
            for(int x=508;x<=515;x++)for(int z=509;z<=514;z++)w.setBlockAndUpdate(new BlockPos(x,60,z),Blocks.SMOOTH_STONE.defaultBlockState());
            place.accept(BATTERY,"battery_standard");place.accept(CABLE,"cable_standard");mount.apply(CABLE,Direction.UP,"standard");
            var n=node(BATTERY);var tag=n.saveWithoutMetadata(w.registryAccess());tag.putInt("fe",20000);n.loadCustomOnly(tag,w.registryAccess());n.setChanged();
            var menu=open.apply(BATTERY);boolean enabled=menu.read(ENABLED)==1;p.closeContainer();if(!enabled)flip.accept(BATTERY,0);wait.accept(30);
        });
        run.accept(()->{
            check(lit() && node(BATTERY).charge()<20000,"actual conducting cross-chunk line");
            flip.accept(BATTERY,0);wait.accept(20);
        });
        run.accept(()->{
            check(!lit(),"manual isolation before departure");saved=node(BATTERY).charge();departed=node(BATTERY);force(false);go(false);wait.accept(260);
        });
        run.accept(()->{
            check(!loaded(BATTERY)&&!loaded(CABLE),"both chunks actually unloaded, not only outside simulation distance");
            check(departed.charge()==saved,"detached disabled battery unchanged");wait.accept(60);
        });
        run.accept(()->{check(!loaded(BATTERY)&&!loaded(CABLE),"network does not keep chunks loaded");go(true);wait.accept(80);});
        run.accept(()->{
            check(loaded(BATTERY)&&loaded(CABLE),"return reloaded both chunks");
            check(node(BATTERY)!=departed && node(BATTERY).charge()==saved && !lit(),"new block entity preserved exact charge and isolation");
            var menu=open.apply(BATTERY);check(menu.read(ENABLED)==0,"stored disabled mode");p.closeContainer();flip.accept(BATTERY,0);wait.accept(20);
        });
        run.accept(()->{
            check(lit() && node(BATTERY).charge()<saved,"service rebuilt after unforced load");departed=node(BATTERY);go(false);wait.accept(260);
        });
        run.accept(()->{check(!loaded(BATTERY)&&!loaded(CABLE),"active network also unloads");prior=departed.charge();check(prior>0,"energy remains");wait.accept(60);});
        run.accept(()->{check(departed.charge()==prior && !loaded(BATTERY)&&!loaded(CABLE),"unloaded network stops drawing and requesting chunks");go(true);wait.accept(80);});
        run.accept(()->{
            var n=node(BATTERY);check(n!=departed && lit() && n.charge()>0 && n.charge()<=prior,"active line resumes with persisted energy, no duplication");
            System.out.println("FROSTBASES OK actual two-chunk unload/load twice, disabled and active battery, exact isolation, no forced load, resumed circuit");
        });
    }
}