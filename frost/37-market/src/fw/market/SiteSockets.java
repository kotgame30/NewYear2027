package fw.market;

import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Private supplement to the operator's current.tsv. Taken from the exact
 * design / frozen track. No world reads, skin, UUIDs, names, orders or packets. */
final class SiteSockets {
    private final StringBuilder rows=new StringBuilder(
        "# Overworld, for the host only. Use with current.tsv and bounds.txt of the same revision.\n"+
        "# Local block is relative to the anchor cell. Point rotation pivots on the cell centre.\n"+
        "# Actor positions are design positions. Entry marks the outside step. Yaw is Minecraft degrees.\n"+
        "site\trev\tkind\tattachment\tunit\tx\ty\tz\tyaw\tlocal_x\tlocal_y\tlocal_z\n");

    private void block(SiteFrame f,String kind,String what,BlockPos p){
        var at=f.local(p.getX(),p.getY(),p.getZ());
        first(f,kind,what,"block");
        rows.append(at.getX()).append('\t').append(at.getY()).append('\t').append(at.getZ()).append("\t-\t")
            .append(p.getX()).append('\t').append(p.getY()).append('\t').append(p.getZ()).append('\n');
    }
    private void point(SiteFrame f,String kind,String what,Vec3 v,float yaw,Vec3 local){
        first(f,kind,what,"point");
        rows.append(String.format(Locale.ROOT,"%.4f\t%.4f\t%.4f\t%.2f\t%.4f\t%.4f\t%.4f\n",
            v.x,v.y,v.z,net.minecraft.util.Mth.wrapDegrees(yaw),local.x,local.y,local.z));
    }
    private void first(SiteFrame f,String kind,String what,String unit){
        rows.append(f.id()).append('\t').append(f.revision()).append('\t').append(kind).append('\t')
            .append(what).append('\t').append(unit).append('\t');
    }
    void lane(SiteFrame f,Course c){
        for(int i=0;i<2;i++){
            var p=c.at(c.start(i));
            var v=f.source(p.pos()).subtract(Vec3.atLowerCornerOf(f.origin()));
            point(f,"stop",Integer.toString(i),p.pos(),(float)(180-p.yaw()),v);
        }
    }
    void home(SiteFrame f,SitePlan h){
        int n=0;
        for(var step:h.access)block(f,"entry",Integer.toString(n++),step);
        for(var socket:h.actors){
            var v=f.local(socket.x(),socket.y(),socket.z());
            point(f,"actor",socket.type(),v,f.yaw(socket.yaw()),new Vec3(socket.x(),socket.y(),socket.z()));
        }
        if(f.id().equals("board")){block(f,"use","orders",BlockPos.ZERO);return;}
        for(var cell:h.cells.entrySet()){
            var offset=cell.getKey();var state=cell.getValue();
            if(state.isAir())continue;
            var at=f.local(offset.getX(),offset.getY(),offset.getZ());
            if(Semaphore.handle(f,at,state))block(f,"use","semaphore",offset);
            if(BenchService.surface(f,at,state))block(f,"use","counter",offset);
            if(f.id().equals("yeti")&&Banya.grate(f,at)&&state.is(Blocks.CAMPFIRE))
                block(f,"use","stove",offset);
            if(f.id().equals("walrus")&&Lifeline.hit(f,at,state))
                block(f,"use",state.is(Blocks.CHEST)?"dive":"line",offset);
            if(f.id().equals("beaver")&&state.is(Blocks.STRIPPED_SPRUCE_LOG)&&at.equals(f.local(5,0,5)))
                block(f,"use","drive",offset);
        }
    }
    String file(){return rows.toString();}
}
