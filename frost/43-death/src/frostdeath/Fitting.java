package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** One jig per held work order. A jig only changes the machining operation,
 * never the value, order duration, selected goods, drop list or a cash ticket. */
enum Fitting {
    SLEEVE("Втулка","Развернуть втулку","Запрессовать втулку"),
    COLLAR("Обойма","Проточить обойму","Обжать обойму"),
    COG("Шестерня","Насечь зубья","Посадить шестерню");
    final String name,cut,press;
    Fitting(String name,String cut,String press){this.name=name;this.cut=cut;this.press=press;}
    static final Fitting[] ALL=values();
    static Fitting of(int n){return ALL[Math.clamp(n,0,ALL.length-1)];}
    static Fitting chosen(Lot job){
        var saved=Workshop.job(job);
        return saved.contains("jig")?of(saved.getInt("jig")):SLEEVE;
    }
    static String label(Lot l){
        var v=chosen(l);
        return switch(Math.floorMod(Workshop.step(l),3)){
            case 0->v.cut+" · камнерез";
            case 1->"Снять заусенцы · точило";
            default->v.press+" · пресс";
        };
    }
    static BlockPos tray(Shipping road){
        var layout=road.move.current();
        return layout!=null&&!layout.bind()&&layout.template()>=5?layout.at(-3,1,0):null;
    }
    static boolean tray(Shipping road,BlockPos block){
        var root=tray(road);
        if(!road.enabled||root==null||!block.equals(root)&&!block.equals(root.above()))return false;
        var level=road.game.server.overworld();
        if(!level.hasChunkAt(block))return false;
        if(block.equals(root))return level.getBlockState(root).is(Blocks.DARK_OAK_PLANKS);
        return road.move.current().template()>=7&&Arbor.has(level.getBlockState(block),Arbor.Part.TRAY);
    }
    static Fitting hit(Shipping road,BlockPos block,Vec3 v){
        var local=Blocking.rot(v.subtract(tray(road).getCenter()),road.move.current().turn());
        if(!Double.isFinite(local.x)||!Double.isFinite(local.y)||!Double.isFinite(local.z)||
            Math.abs(local.x)>.501||Math.abs(local.z)>.501||Math.abs(v.y-block.getY()-.5)>.501)return null;
        return of((int)Math.floor((local.x+.5)*3));
    }
}
