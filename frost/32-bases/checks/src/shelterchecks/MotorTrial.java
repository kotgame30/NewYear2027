package shelterchecks;

import static shelterchecks.PowerTrial.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.capabilities.Capabilities;

/** New Age is a test dependency, never linked by the production module.
 * Feed a native motor from three small known reserves. Observe the actual
 * output of a native coil with no additional shaft and no creative source.
 * Then close that same loop. Neither case may gain FE. */
final class MotorTrial {
    final PowerTrial t;
    final ReleaseTrial fit;
    final BlockPos hub=new BlockPos(179,82,-23);
    final BlockPos motor=hub.west(),brush=hub.east(),out=motor.west(),in=brush.east();
    final List<BlockPos> source=List.of(out.north(),out.south(),out.above());
    final List<BlockPos> sinks=List.of(in.north(),in.south(),in.above());
    final List<BlockPos> buffers=new ArrayList<>(List.of(out,in));
    int start;
    MotorTrial(PowerTrial t){this.t=t;fit=new ReleaseTrial(t);buffers.addAll(source);buffers.addAll(sinks);}
    static void schedule(PowerTrial t){new MotorTrial(t).plan();}
    BlockState block(String key){
        var b=BuiltInRegistries.BLOCK.get(ResourceLocation.parse("create_new_age:"+key));
        check(b!=Blocks.AIR,"missing workshop dependency "+key);return b.defaultBlockState();
    }
    void cell(BlockPos p,int n){
        fit.install(p,"cell",p.getZ()<hub.getZ()?Direction.NORTH:Direction.SOUTH);
        var b=t.node(p);
        var tag=b.saveWithoutMetadata(t.w.registryAccess());
        tag.putInt("fe",n);b.loadCustomOnly(tag,t.w.registryAccess());b.setChanged();
    }
    void init(){
        var w=t.w;
        for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++){
            for(int y=-2;y<=4;y++)check(w.getBlockState(hub.offset(x,y,z)).isAir(),"dedicated air bench");
            w.setBlockAndUpdate(hub.offset(x,-3,z),Blocks.POLISHED_TUFF.defaultBlockState());
        }
        // Ordinary magnetite, not the higher-tier layered magnet of the earlier fixture.
        for(int y=-2;y<=2;y++)for(int z=-2;z<=2;z++)
            if(Math.max(Math.abs(y),Math.abs(z))==2 && Math.abs(y)+Math.abs(z)<4)
                w.setBlockAndUpdate(hub.offset(0,y,z),block("magnetite_block"));
        w.setBlockAndUpdate(brush,block("carbon_brushes").setValue(BlockStateProperties.FACING,Direction.EAST));
        w.setBlockAndUpdate(hub,block("generator_coil").setValue(BlockStateProperties.AXIS,Direction.Axis.X));
        w.setBlockAndUpdate(motor,block("basic_motor").setValue(BlockStateProperties.FACING,Direction.EAST));
        var m=w.getBlockEntity(motor);
        var mt=m.saveWithoutMetadata(w.registryAccess());
        // Full magnet ring consumes 36 SU per rpm. 32 rpm would
        // overload the base motor (1152 > 512). Choose 8 rpm.
        mt.putInt("ScrollValue",8);
        m.loadCustomOnly(mt,w.registryAccess());m.setChanged();
        fit.install(out,"inlet",Direction.WEST);
        fit.install(in,"inlet",Direction.EAST);
        var adapter=t.node(out);
        var settings=adapter.saveWithoutMetadata(w.registryAccess());
        settings.putBoolean("export",true);settings.putInt("tap",3);
        adapter.loadCustomOnly(settings,w.registryAccess());adapter.setChanged();
        source.forEach(pos->cell(pos,950));
        sinks.forEach(pos->cell(pos,0));
        start=measure("empty motor, before first tick");
        check(start==2850,"prepaid small cells");
    }
    int sum(List<BlockPos> l){return l.stream().mapToInt(p->t.node(p).charge()).sum();}
    int nativeStored(BlockPos pos,Direction face){
        var cap=t.w.getCapability(Capabilities.EnergyStorage.BLOCK,pos,face);
        check(cap!=null,"missing FE face at "+pos);
        return cap.getEnergyStored();
    }
    int measure(String phase){
        int rotor=nativeStored(motor,Direction.WEST),carbon=nativeStored(brush,Direction.EAST);
        int stock=sum(buffers)+rotor+carbon;
        pass("ENERGY "+phase+" total="+stock+" in="+sum(source)+" motor="+rotor+" coilRPM="+t.rpm(hub)+
            " brushes="+carbon+" returned="+sum(sinks)+" held="+(sum(buffers)-sum(source)-sum(sinks)));
        return stock;
    }
    void plan(){
        var w=t.w;
        t.run(()->{
            t.p.setGameMode(GameType.CREATIVE);
            t.p.getAbilities().flying=true;t.p.onUpdateAbilities();
            t.hand(ItemStack.EMPTY);t.view(173.6,81.4,-28.3,179.6,82,-23);t.delay=45;
        });
        t.run(()->{init();t.delay=61;});
        t.run(()->{
            int total=measure("split");
            check(total<start && t.rpm(hub)!=0 && t.node(out).outbound() && !t.node(in).outbound(),"motor turned and FE spent");
            check(sum(sinks)>0 && sum(sinks)<start-sum(source),"a real, lossy path from the coil");
            // Reading and simulating at the same time through two different faces
            // must not generate a second allowance.
            BlockPos p=source.get(0);
            var one=w.getCapability(Capabilities.EnergyStorage.BLOCK,p,Direction.WEST);
            var two=w.getCapability(Capabilities.EnergyStorage.BLOCK,p,Direction.EAST);
            var before=t.node(p).charge();
            check(one!=null && two!=null,"both views of the small store");
            for(int i=0;i<32;i++){
                one.getEnergyStored();two.getEnergyStored();
                one.extractEnergy(4096,true);two.receiveEnergy(4096,true);
            }
            check(before==t.node(p).charge(),"read-only FE faces");
            int drained=one.extractEnergy(4096,false)+two.extractEnergy(4096,false);
            check(drained<=8 && t.node(p).charge()==before-drained,"no doubled FE rate");
        });
        t.photo("coil-loop",172.7,83.5,-29.3,179.45,82.48,-22.55);
        t.run(()->{
            var at=hub.below();
            for(int dx=-2;dx<=2;dx++){
                var spot=at.offset(dx,0,0);
                fit.install(spot,"cable",Direction.SOUTH);buffers.add(spot);
            }
            t.delay=70;
        });
        t.run(()->{
            check(measure("closed")<start,"no energy gain after closing both ports");
            t.delay=285;
        });
        t.run(()->{
            int left=measure("settled");
            check(left<start/5 && t.rpm(hub)==0,"a closed shaft cannot sustain itself");
            t.delay=45;
        });
        t.run(()->{
            check(measure("settled again")<start/5 && t.rpm(hub)==0,"no spontaneous restart");
            pass("two directional FE adapters and a real New Age motor / coil / brushes");
        });
    }
}
