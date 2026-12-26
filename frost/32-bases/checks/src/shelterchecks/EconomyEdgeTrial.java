package shelterchecks;

import frostbases.*;
import java.util.function.*;
import java.nio.file.*;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;
import static frostbases.PowerMenu.Reading.*;

/** Real private workshop scenario. No production-side hooks.
 * First mode saves a cold, isolated reserve; the return mode checks a real world restart.
 * A QA-only NBT seed starts with 90% and the reserve floor instead of waiting hours. */
final class EconomyEdgeTrial {
    private static final BlockPos ENGINE=new BlockPos(67,61,69), STORE=new BlockPos(70,61,69),
        CUT=new BlockPos(71,61,69), LIGHT=new BlockPos(68,64,68), OTHER=new BlockPos(72,64,68), SIDE=new BlockPos(76,63,68);
    private final ServerLevel w;
    private final ServerPlayer p;
    private final Path save;
    private int capacity,fuel,charge;
    EconomyEdgeTrial(ServerLevel w,ServerPlayer p,Path save){this.w=w;this.p=p;this.save=save;}
    private static void check(boolean yes,String message){if(!yes)throw new AssertionError(message);}
    private static void pass(String message){System.out.println("FROSTBASES OK "+message);}
    private PowerNode node(BlockPos pos){
        if(w.getBlockEntity(pos) instanceof PowerNode n)return n;
        throw new AssertionError("machine absent "+pos);
    }
    private void lights(boolean expected){
        for(var pos:new BlockPos[]{LIGHT,OTHER,SIDE})
            check(w.getBlockState(pos).getValue(BlockStateProperties.LIT)==expected,"lamp "+pos+" expected "+expected);
    }
    private void seed(int fe){
        var b=node(STORE);
        var tag=b.saveWithoutMetadata(w.registryAccess());
        tag.putInt("fe",fe);
        b.loadCustomOnly(tag,w.registryAccess());b.setChanged();
    }
    private void modes(Function<BlockPos,PowerMenu> open, boolean engine, boolean battery){
        var m=open.apply(ENGINE);
        check(m.read(ENGINE_AUTO)==1 && m.read(ENABLED)==(engine?1:0),"saved engine mode and ignition");
        p.closeContainer();
        m=open.apply(STORE);
        check(m.read(RESERVE_MODE)==1 && m.read(ENABLED)==(battery?1:0),"saved reserve mode and isolation");
        p.closeContainer();
    }
    void schedule(boolean restart, Consumer<Runnable> run, IntConsumer wait,
                  Function<BlockPos,PowerMenu> open, BiConsumer<BlockPos,Integer> flip,
                  Consumer<BlockPos> face, BiConsumer<BlockPos,String> place){
        if(restart){
            run.accept(()->{
                try{
                    String[] expected=Files.readString(save.resolve("energy-lifecycle-expected.txt")).trim().split(" ");
                    check(node(STORE).charge()==Integer.parseInt(expected[0]) &&
                        node(ENGINE).charge()==Integer.parseInt(expected[1]),"exact FE after actual world restart");
                    var menu=open.apply(ENGINE);
                    check(menu.getSlot(0).getItem().getCount()==Integer.parseInt(expected[2]),"exact fuel stack after restart");
                    p.closeContainer();
                }catch(java.io.IOException e){throw new AssertionError(e);}
                modes(open,false,false);lights(false);flip.accept(STORE,0);wait.accept(10);
            });
            run.accept(()->{
                lights(false);var port=w.getCapability(Capabilities.EnergyStorage.BLOCK,STORE,Direction.DOWN);
                check(port!=null && port.extractEnergy(200,true)==0 && port.extractEnergy(200,false)==0,
                    "restored floor cannot leak through external FE");
                flip.accept(ENGINE,0);wait.accept(12);
            });
            run.accept(()->{
                lights(true);modes(open,true,true);
                check(node(ENGINE).localRate()>0 && node(STORE).localRate()>0,"deliberate restart recovers service");
                pass("reserve FE and fuel survive genuine stop/restart; ordinary floor and automatic recovery remain intact");
            });
            return;
        }
        run.accept(()->{
            lights(true);
            var menu=open.apply(STORE);capacity=menu.read(MAX);
            check(menu.read(RESERVE_MODE)==0 && menu.clickMenuButton(p,7),"configure 25% reserve");p.closeContainer();
            seed(capacity*9/10);flip.accept(ENGINE,7);wait.accept(370);
        });
        run.accept(()->{
            lights(true);
            var menu=open.apply(ENGINE);
            check(menu.read(ENGINE_PAUSED)==1 && node(ENGINE).localRate()==0,"auto pauses on high charge");
            p.closeContainer();fuel=node(ENGINE).charge();
            face.accept(CUT);check(p.gameMode.destroyBlock(CUT),"physical outgoing cable removal");
            wait.accept(12);
        });
        run.accept(()->{
            lights(false);
            check(node(ENGINE).localRate()>0 && node(ENGINE).charge()<fuel,"split invalidates stale auto standby");
            modes(open,true,true);
            place.accept(CUT,"cable_despicable");wait.accept(12);
        });
        run.accept(()->{
            lights(true);
            flip.accept(ENGINE,0);seed(capacity/4);wait.accept(12);
        });
        run.accept(()->{
            lights(false);
            check(node(STORE).charge()==capacity/4,"ordinary consumers leave exact protected floor");
            var external=w.getCapability(Capabilities.EnergyStorage.BLOCK,STORE,Direction.DOWN);
            check(external!=null && external.extractEnergy(10000,true)==0 && external.extractEnergy(10000,false)==0,
                "reserve does not leak through external FE after reconnection");
            flip.accept(STORE,0);wait.accept(12);
        });
        run.accept(()->{
            modes(open,false,false);lights(false);
            var engine=open.apply(ENGINE);
            try{
                Files.writeString(save.resolve("energy-lifecycle-expected.txt"),node(STORE).charge()+" "+
                    node(ENGINE).charge()+" "+engine.getSlot(0).getItem().getCount());
            }catch(java.io.IOException e){throw new AssertionError(e);}
            p.closeContainer();
            pass("physical outage and reconnect, auto wakes on split, exact reserve and isolated modes checkpoint");
        });
    }
}