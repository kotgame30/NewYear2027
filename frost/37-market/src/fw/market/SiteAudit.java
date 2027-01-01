package fw.market;
import java.io.IOException;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

final class SiteAudit {
    // Verify both ends of each joint in world space. A round trip alone
    // also succeeds for the old all-false fence posts.
    private static void joints(SitePlan h,SiteFrame f)throws IOException{
        for(int[] edge:new int[][]{{-1,4,-1,1,0},{0,4,-1,1,0},{-3,8,-4,1,0},
                                   {-1,8,-3,0,1},{-1,8,-2,0,1},{-1,8,-1,0,1},{-1,8,0,0,1}}){
            for(int side:new int[]{0,1}){
                var p=new BlockPos(edge[0]+side*edge[3],edge[1],edge[2]+side*edge[4]);
                var state=h.cells.get(p);
                if(state==null)throw new IOException("Башня · опора");
                if(state.is(Blocks.STRIPPED_DARK_OAK_LOG)&&p.equals(new BlockPos(-1,8,-2)))continue;
                Direction dir=edge[3]==1?Direction.EAST:Direction.SOUTH;
                dir=f.spin().rotate(side==0?dir:dir.getOpposite());
                var key=switch(dir){
                    case WEST->FenceBlock.WEST;case EAST->FenceBlock.EAST;case SOUTH->FenceBlock.SOUTH;
                    default->FenceBlock.NORTH;
                };
                if(!state.is(Blocks.DARK_OAK_FENCE)||!h.turn(state,f).getValue(key))
                    throw new IOException("Башня · обрыв перил "+p+" при "+f.degrees()+"°");
            }
        }
    }
    static String templates(SiteBook book)throws IOException{
        int cells=0,poses=0,points=0,doors=0;
        for(int angle:new int[]{0,90,180,270}){
            for(var id:book.defaults.keySet())for(String variant:id.equals("walrus")?
                List.of("v1",NorthHouses.VERSION,NorthHouses.DRY):id.equals("beaver")?
                List.of("v1",NorthHouses.VERSION,NorthHouses.HOIST):id.equals("sable")?
                List.of("v1",NorthHouses.VERSION,NorthHouses.LOOM):id.equals("crow")?
                List.of("v1",NorthHouses.VERSION,NorthHouses.ARCHIVE):NorthHouses.ids().contains(id)?
                List.of("v1",NorthHouses.VERSION):List.of("v1")){
                var origin=book.defaults.get(id).origin();
                var f=new SiteFrame(id,origin,new BlockPos(102,106,-213),angle,1,id.startsWith("foma.")?"route":"build",variant);
                if(f.road()){
                    var raw=book.paths.get(id);var road=book.path(f,"");
                    var before=raw.samples();var after=road.samples();
                    if(road.stops.size()!=2||Math.abs(road.length-raw.length)>.001)throw new IOException(id+" · длина");
                    for(int i=0;i<before.size();i++){
                        var a=before.get(i);var z=after.get(i);var home=f.source(z.pos());
                        // Vec3.yRot uses the vanilla 65536-entry sine table. The angular quantisation is below 0.0005 blocks here.
                        if(a.pos().distanceTo(home)>1e-5||Math.abs(a.yaw()-angle-z.yaw())>1e-5||
                           f.source(z.local(-1.61,-1.50)).distanceTo(a.local(-1.61,-1.50))>.0005)
                            throw new IOException(id+" · место водителя "+i);
                        points++;
                    }
                    continue;
                }
                var h=book.design(f);var taken=new HashSet<BlockPos>();
                if(variant.equals(NorthHouses.ARCHIVE))joints(h,f);
                var box=h.box(f);
                for(var e:h.cells.entrySet()){
                    var pos=f.anchor().offset(e.getKey().rotate(f.spin()));
                    var turn=h.turn(e.getValue(),f);
                    if(!box.has(pos)||!taken.add(pos)||!f.source(pos).subtract(f.origin()).equals(e.getKey()))
                        throw SiteCheck.bad("Разрыв "+id,pos);
                    if(e.getValue().getBlock() instanceof DoorBlock){
                        var top=turn.getValue(DoorBlock.HALF)==DoubleBlockHalf.UPPER;
                        var other=h.cells.get(e.getKey().above(top?-1:1));
                        if(other==null||other.getValue(DoorBlock.HALF)==turn.getValue(DoorBlock.HALF))throw new IOException(id+" · дверь");
                        doors++;
                    }
                    if(turn.is(Market.BOARD.get())){
                        if(turn.getValue(NoticeBlock.FACING)!=f.spin().rotate(RomaLayout.boardFacing()))throw new IOException("board · поворот");
                    }else if(!turn.rotate(f.undo()).equals(e.getValue()))throw new IOException(id+" · поворот блока "+e.getValue());
                    cells++;
                }
                for(var socket:h.actors){
                    var dest=f.local(socket.x(),socket.y(),socket.z());
                    if(!box.area().contains(dest)||f.source(dest).distanceTo(new Vec3(socket.x()+origin.getX(),
                        socket.y()+origin.getY(),socket.z()+origin.getZ()))>.00001)throw new IOException(id+" · актёр");
                    poses++;
                }
            }
        }
        Course.editable(Course.circuit().localFile());
        return "0/90/180/270 · блоки "+cells+" · половины дверей "+doors+" · места "+poses+" · точки маршрутов "+points;
    }
    static String installed(SiteBook b,String key)throws IOException{
        StringBuilder text=new StringBuilder();
        if(!key.isEmpty()&&!b.defaults.containsKey(key))throw new IOException("Неизвестный ID");
        for(String id:b.defaults.keySet()){
            if(!key.isBlank()&&!key.equals(id))continue;
            var f=b.get(id);text.append(id).append(" · ");
            if(f.mode().equals("off")){text.append("выключено\n");continue;}
            if(f.road()){
                var course=b.road(id);
                text.append("остановок ").append(course.stops.size()).append(" · ").append(Math.round(course.length)).append(" м");
                if(id.equals(Journey.currentSite()))text.append(Foma.live!=null?" · экипаж здесь":" · текущий район");
                text.append('\n');continue;
            }
            var h=b.design(f);
            if(!SiteActors.loaded(b.level,h.box(f))){text.append("вне загрузки\n");continue;}
            int errors=0;
            for(var k:h.core){
                var pos=f.anchor().offset(k.rotate(f.spin()));
                var expected=h.turn(h.cells.get(k),f);
                if(!SiteMove.similar(expected,b.level.getBlockState(pos))&&!(id.equals("beaver")&&k.getZ()==0&&SiteActors.openLane(b.level,k.getX())))errors++;
            }
            for(var p:h.actors){
                var e=b.level.getEntity(p.uuid());if(e==null||!SiteActors.belongs(id,e)||!h.box(f).area().contains(e.position()))errors++;
            }
            text.append(errors==0?"готово":"конфликтов "+errors).append(" · r").append(f.revision()).append('\n');
        }
        return text.toString().strip();
    }
}
