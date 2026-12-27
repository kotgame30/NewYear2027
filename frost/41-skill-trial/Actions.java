package qa.skills;
import java.util.*;
import static qa.skills.Probe.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.core.BlockPos;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;

/** Uses the ServerPlayer game mode's useItemOn, including right-click events,
 * protection and the actual block picked by the ray. No change of gate flags here. */
final class Actions implements Trial.Extra {
    record Act(String key,String held){}
    static final List<Act> STEPS=List.of(new Act("handle","empty"),new Act("handle","sks_tactical"),
        new Act("signal","glock_17"),new Act("signal","empty"),new Act("handle","m870"),
        new Act("light1","empty"),new Act("light1","sks_tactical"),
        new Act("vent","empty"),new Act("vent","glock_17"),new Act("drain","m870"),
        new Act("lock2","glock_17"),new Act("lock1","sks_tactical"),new Act("lock1","empty"),
        new Act("lock2","m870"));
    static final List<String> SNAP=List.of("signal","handle","light1","vent","lock1","lock2");
    Trial.Guest p;
    Reach.Pose spot;
    boolean before;
    void snapshot(String stage)throws Exception{
        var state=new TreeMap<String,Boolean>();for(String k:SNAP)state.put(k,Reach.active(p,k));
        row("savedRoute","stage",stage,"states",state);
    }
    public boolean run(Trial trial,int tick)throws Exception{
        if(tick==0){
            p=trial.a;trial.clear(p);
            if(!name.startsWith("route-read")){
                // SteamLine runs on the tenth level tick with both endpoints loaded.
                for(int cx=130;cx<=132;cx++){
                    var chunk=new net.minecraft.world.level.ChunkPos(cx,-177);
                    if(trial.w.setChunkForced(cx,-177,true))trial.tickets.add(chunk);
                    trial.w.getChunk(cx,-177);
                }
            }
        }
        if(tick<53)return false;
        int i=(tick-53)/43,phase=(tick-53)%43;
        if(tick==53){snapshot("load");if(name.startsWith("route-read"))return true;}
        if(i==STEPS.size()){snapshot("leave");return true;}
        Act step=STEPS.get(i);String k=step.key;
        if(phase==0){
            p.ready();p.stopUsingItem();p.getInventory().clearContent();
            if(!step.held.equals("empty"))p.setItemInHand(InteractionHand.MAIN_HAND,GunItemBuilder.create().setId(
                ResourceLocation.parse("tacz:"+step.held)).setAmmoCount(2).setAmmoInBarrel(true)
                .setFireMode(FireMode.SEMI).build(trial.w.registryAccess()));
            spot=Reach.find(p,k);
            if(spot==null){
                var states=new ArrayList<String>();for(BlockPos q:Reach.targets(k))states.add(q.toShortString()+" "+trial.w.getBlockState(q));
                row("use","key",k,"held",step.held,"error","no ray","blocks",states);
                return false;
            }
            p.setPos(spot.feet());p.setYRot(spot.yaw());p.setXRot(spot.pitch());
        }
        if(spot!=null&&phase==12){
            p.setPos(spot.feet());p.ready();p.ui.clear();
            before=Reach.active(p,k);
            var pos=spot.ray().getBlockPos();
            var view=spot.ray().getLocation().subtract(p.getEyePosition());
            var check=trial.w.clip(new net.minecraft.world.level.ClipContext(p.getEyePosition(),p.getEyePosition().add(view).add(view.normalize().scale(.012)),net.minecraft.world.level.ClipContext.Block.OUTLINE,net.minecraft.world.level.ClipContext.Fluid.NONE,p));
            var held=p.getMainHandItem();
            var hit=spot.ray();
            var answer=p.gameMode.useItemOn(p,trial.w,held,InteractionHand.MAIN_HAND,hit);
            row("use","key",k,"held",step.held,"at",hit.getBlockPos().toShortString(),
                "tagged",p.getTags().contains("aurora_init"),"picked",check.getBlockPos().equals(pos)&&check.getType()==HitResult.Type.BLOCK,
                "block",trial.w.getBlockState(pos).getBlock().toString(),"distance",p.getEyePosition().distanceTo(hit.getLocation()),"result",answer.name(),
                "before",before,"after",Reach.active(p,k),"message",List.copyOf(p.ui),
                "left",held.getItem() instanceof IGun gun?gun.getCurrentAmmoCount(held)+(gun.hasBulletInBarrel(held)?1:0):0);
        }
        return false;
    }
}
