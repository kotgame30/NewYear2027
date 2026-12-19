package fw.lynx;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static net.minecraft.world.level.block.Blocks.*;

/** Small vanilla block displays only. Every piece has a site-scoped UUID, never a collision box. */
final class TowerDetails {
    private static final String TAG="frostlynx_tower";
    private final ServerLevel level;
    private final BlockPos origin;
    private int pieces;

    private TowerDetails(ServerLevel w,BlockPos o){level=w;origin=o;}
    static void place(ServerLevel w,BlockPos o){
        TowerDetails d=new TowerDetails(w,o);
        d.compass(8,4);
        d.compass(12,11);
        // link_7 anchor = start plus signed (13.17197,54,27)/16, two opposite approaches.
        d.eye(8-13.17197/16,3.375,4+25.0/16,4.50);
        d.eye(12+13.17197/16,3.375,11-25.0/16,4.50);
        d.eye(1.5+9.89651/16,41.38437/16,7+7.85498/16,3.50);
        d.pennant();
        d.piece("beacon",SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING,true),
                20.50,2.50,3.50,1,1,1,0,0);
        System.out.println("BLUE WATCH fittings: "+(d.pieces+1)+" displays");
    }
    private static UUID id(BlockPos o,String name){
        return UUID.nameUUIDFromBytes(("frostlynx:blue_watch:"+o.asLong()+":"+name).getBytes(StandardCharsets.UTF_8));
    }
    static void tickBeacon(ServerLevel w,BlockPos o){
        long t=w.getGameTime();
        if((t&31L)!=0L)return; // getEntity(UUID) only resolves already loaded entities.
        if(w.getEntity(id(o,"beacon")) instanceof Display.BlockDisplay lamp &&
                lamp.getTags().contains(TAG) && w.hasNearbyAlivePlayer(lamp.getX(),lamp.getY(),lamp.getZ(),56)) {
            lamp.setPos(o.getX()+20.50+((t&32L)==0L?.105:-.105),o.getY()+2.50,o.getZ()+3.50);
        }
    }

    /** Inlaid eight-sided rose. No blue emission on dormant floor marks. */
    private void compass(double x,double z) {
        double apothem=1.375*Math.cos(Math.PI/8);
        for(int i=0;i<8;i++){
            double yaw=Math.PI*i/4;
            box(POLISHED_ANDESITE,x+apothem*Math.sin(yaw),.003,z+apothem*Math.cos(yaw),
                    1.04,.006,.065,yaw,0);
        }
        // A two-tone compass needle with brass centre, matching the rear pennant.
        box(POLISHED_TUFF,x,.002,z,1.20,.004,1.20,Math.PI/4,0);
        box(POLISHED_BLACKSTONE,x,.005,z,.95,.004,.95,Math.PI/4,0);
        box(SMOOTH_STONE,x,.008,z,1.97,.004,.14,0,0);
        box(SMOOTH_STONE,x,.011,z,.14,.004,1.97,0,0);
        box(WAXED_CUT_COPPER,x,.014,z,.31,.004,.31,Math.PI/4,0);
    }
    private void eye(double x,double y,double z,double beam){
        // Keep the ironwork to one side of the ears. Only the timber is solid.
        box(POLISHED_BLACKSTONE,x,beam+.11,z,.34,.25,1.16,0,0);
        box(IRON_BLOCK,x,(beam+y+.16)/2,z,.088,beam-y-.16,.088,0,0);
        for(int sign:new int[]{-1,1}){
            box(POLISHED_BLACKSTONE,x+.12*sign,y,z,.06,.27,.11,0,0);
            box(WAXED_CUT_COPPER,x,y+.12*sign,z,.25,.06,.112,0,0);
        }
    }
    private void pennant(){
        // Deep red hanging in front of the north wall. Shorter side tails frame the point.
        box(STRIPPED_DARK_OAK_LOG,8.5,7.99,.18,4.2,.19,.24,0,0);
        for(int s=-1;s<=1;s++){
            double h=s==0?5.39:4.83;
            box(s==0?RED_TERRACOTTA:RED_WOOL,8.5+s,7.97-h/2,.095,1,h,.13,0,0);
            if(s!=0)box(WAXED_CUT_COPPER,8.5+s*1.35,5.55,.18,.07,4.76,.05,0,0);
        }
        box(WAXED_CUT_COPPER,8.5,5.62,.178,1.49,1.49,.044,0,Math.PI/4);
        box(RED_TERRACOTTA,8.5,5.62,.209,1.30,1.30,.036,0,Math.PI/4);
        box(WAXED_CUT_COPPER,8.5,5.62,.236,2.58,.116,.032,0,0);
        box(WAXED_CUT_COPPER,8.5,5.62,.258,.116,3.69,.035,0,0);
        box(RAW_GOLD_BLOCK,8.5,5.62,.294,.40,.40,.049,0,Math.PI/4);
    }
    private static ListTag vec(float... coords){
        ListTag list=new ListTag();
        for(float f:coords) list.add(FloatTag.valueOf(f));
        return list;
    }
    private void box(Block b,double x,double y,double z,double w,double h,double d,double yaw,double roll){
        piece("fitting"+pieces++,b.defaultBlockState(),x,y,z,w,h,d,yaw,roll);
    }
    private void piece(String name,BlockState b,double x,double y,double z,double w,double h,double d,
                       double yaw,double roll){
        UUID key=id(origin,name);
        if(level.getEntity(key)!=null)return;
        var entity=EntityType.BLOCK_DISPLAY.create(level);
        if(entity==null)throw new IllegalStateException("Cannot create Blue Watch fixture "+name);
        entity.setUUID(key);
        entity.moveTo(origin.getX()+x,origin.getY()+y,origin.getZ()+z,0f,0f);
        entity.setInvulnerable(true);
        entity.addTag(TAG);
        entity.addTag(TAG+"_"+Long.toUnsignedString(origin.asLong()));
        var q=new Quaternionf().rotateY((float)yaw).rotateZ((float)roll);
        var v=new Vector3f(-.5f*(float)w,-.5f*(float)h,-.5f*(float)d).rotate(q);
        var pose=new CompoundTag();
        pose.put("translation",vec(v.x,v.y,v.z));
        pose.put("scale",vec((float)w,(float)h,(float)d));
        pose.put("left_rotation",vec(q.x,q.y,q.z,q.w));
        pose.put("right_rotation",vec(0f,0f,0f,1f));
        var data=entity.saveWithoutId(new CompoundTag());
        data.put("block_state",NbtUtils.writeBlockState(b));
        data.put("transformation",pose);
        data.putFloat("view_range",.75f);
        if("beacon".equals(name)){
            data.putInt("teleport_duration",32);
            CompoundTag glow=new CompoundTag();
            glow.putInt("sky",15); glow.putInt("block",15);
            data.put("brightness",glow);
            data.putFloat("view_range",1.25f);
        }
        entity.load(data);
        if(!level.addFreshEntity(entity))throw new IllegalStateException("Blue Watch fixture rejected: "+name);
    }
}
