package qa.skills;
import static qa.skills.Probe.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.server.level.*;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;

/** Find the theatre's own populated room slots and stand on supported tiles inside.
 * Don't grant ownership, change admission or mark an encounter complete. */
final class TheatreShots implements Trial.Extra {
    final String[] guns={"glock_17","sks_tactical","m870","bow"};
    final int[] order={0,1,3,2};
    record Mark(Object room,Object slot,String key,Vec3 at) {}
    final Map<String,List<Mark>> cast=new LinkedHashMap<>();
    final List<Mark> selected=new ArrayList<>();
    final Set<net.minecraft.world.level.ChunkPos> wanted=new HashSet<>();
    IGunOperator op;
    Vec3 point;
    Mob actor;
    float start;
    String result;
    boolean inside;
    void fetch(Trial t)throws Exception{
        var rooms=(Map<?,?>)field("fw.theatre.RoomFights","rooms");
        for(var room:rooms.values())for(Object slot:(Object[])field(room,"cast")){
            var mark=(Enum<?>)call(field(slot,"part"),"type",new Class[0]);
            if((boolean)field(slot,"defeated"))continue;
            var options=cast.computeIfAbsent(mark.name(),key->new ArrayList<>());
            if(options.size()<4)options.add(new Mark(room,slot,(String)field(slot,"key"),(Vec3)field(slot,"mark")));
        }
        if(cast.size()!=6)throw new IllegalStateException("Roster "+cast.keySet());
        for(var marks:cast.values())for(var role:marks){
            var cell=BlockPos.containing(role.at);
            for(int i=-1;i<=1;i++)for(int j=-1;j<=1;j++){
                var ck=new net.minecraft.world.level.ChunkPos(cell.offset(i*16,0,j*16));
                if(!wanted.add(ck))continue;
                if(t.w.setChunkForced(ck.x,ck.z,true))t.tickets.add(ck);
                t.w.getChunk(ck.x,ck.z);
            }
        }
        row("castList","kinds",cast.keySet(),"rooms",rooms.size());
    }
    boolean valid(Trial t,Mark role)throws Exception{
        return (boolean)call(role.room,"contains",new Class[]{ServerPlayer.class},t.a);
    }
    Vec3 find(Trial t,Mark role)throws Exception{
        var a=t.a;
        for(double dist:new double[]{4.0,3.55,3.0,2.4,2.0}){
            for(int i=0;i<32;i++){
                double angle=i*Math.PI/16;
                Vec3 dest=new Vec3(actor.getX()+Math.cos(angle)*dist,role.at.y,actor.getZ()+Math.sin(angle)*dist);
                var tile=BlockPos.containing(dest.add(0,-.12,0));
                if(!t.w.getBlockState(tile).isFaceSturdy(t.w,tile,Direction.UP))continue;
                a.setPos(dest);
                if(!valid(t,role)||!t.w.noCollision(a)||!a.hasLineOfSight(actor))continue;
                var from=a.getEyePosition();var end=actor.getBoundingBox().getCenter();
                var ray=t.w.clip(new net.minecraft.world.level.ClipContext(from,end,
                       net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,a));
                if(ray.getType()!=HitResult.Type.MISS)continue;
                if(t.w.getEntitiesOfClass(LivingEntity.class,new AABB(from,end).inflate(1.0),e->
                   e!=a&&e!=actor&&e.isAlive()&&e.getBoundingBox().inflate(.12).clip(from,end).isPresent()).isEmpty())return dest;
            }
        }
        return null;
    }
    public boolean run(Trial t,int tick)throws Exception{
        var w=t.w;var a=t.a;
        if(tick==10){fetch(t);op=IGunOperator.fromLivingEntity(a);}
        if(tick<85)return false;
        int n=(tick-85)/44,frame=(tick-85)%44,id=order[n%4];
        if(frame==0){
            a.getInventory().clearContent();t.clear(a);a.ready();
            var marks=List.copyOf(cast.values()).get(n/4);
            for(Mark candidate:marks){
                actor=(Mob)field(candidate.slot,"actor");
                if(actor==null||!actor.isAlive())continue;
                point=find(t,candidate);
                if(point==null)continue;
                selected.add(candidate);
                break;
            }
            if(selected.size()<=n)throw new IllegalStateException("No actor "+marks.get(0).key);
            if(id<3){
                a.setItemInHand(InteractionHand.MAIN_HAND,GunItemBuilder.create().setId(ResourceLocation.parse("tacz:"+guns[id]))
                    .setAmmoCount(2).setAmmoInBarrel(true).setFireMode(FireMode.SEMI).build(w.registryAccess()));
                op.initialData();op.draw(a::getMainHandItem);
            }else{
                a.held(Items.BOW);a.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.ARROW,2));
            }
        }
        var role=selected.get(n);
        if(frame==28){
            var better=find(t,role);
            if(better!=null)point=better;
        }
        a.doTick();a.setPos(point);a.setDeltaMovement(0,0,0);
        var delta=actor.getBoundingBox().getCenter().subtract(a.getEyePosition());
        float pitch=(float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance()));
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        a.setYRot(yaw);a.setXRot(pitch);
        if(frame==12&&id<3)op.aim(true);
        if(frame==28){
            start=actor.getHealth();inside=valid(t,role);
            if(id<3)result=op.shoot(()->pitch,()->yaw).name();
            else{
                var stack=a.getMainHandItem();
                Items.BOW.releaseUsing(stack,w,a,stack.getUseDuration(a)-20);
                result=a.getOffhandItem().getCount()==1?"fired":"empty";
            }
        }
        if(frame!=43)return false;
        var cause=actor.getLastDamageSource();
        row("inTheatre","key",role.key,"gun",guns[id],"shot",result,"inside",inside,
            "model",BuiltInRegistries.ENTITY_TYPE.getKey(actor.getType()).toString(),"loss",start-actor.getHealth(),
            "distance",a.distanceTo(actor),"height",actor.getBbHeight(),"alive",actor.isAlive(),"seen",a.hasLineOfSight(actor),"freeze",groundwork.Integrated.freezes(w),
            "owner",cause!=null&&cause.getEntity()==a);
        if(id<3)op.aim(false);
        if(actor.isAlive())actor.setHealth(start);
        return n==cast.size()*4-1;
    }
}
