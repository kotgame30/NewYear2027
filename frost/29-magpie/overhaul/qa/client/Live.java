package magpieqa;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.nbt.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;
import net.minecraft.util.Mth;
import fw.theatre.Performer;

/** Client-side test driver. Loads the clothes from the dedicated run on the last landing.
 * Once the performance starts this driver can only turn, walk, raise the shield and attack.
 * It knows neither server AI internals nor clock. The current pose and flags have already
 * been delivered to the viewer by ordinary entity tracking. Never shipped with the mod. */
final class Live {
    private static final Vec3 STAGE=new Vec3(-325.5,-31,-3371.5);
    private final Path folder=Path.of("shots",Gallery.run);
    private Recorder recorder;
    private volatile boolean ready;
    private volatile Throwable error;
    private boolean started,rolling,finish,phase;
    private int t,step,absent,fade,swings,shots,previous=-12;
    private final Set<String> seen=new HashSet<>();
    boolean passed;
    boolean secondPhase(){return phase;}
    int attacks(){return swings;}
    private int priorSwings;
    String play(Minecraft m){
        String action=fight(m);
        t++;
        return action;
    }
    private String last="";
    private void dress(ServerPlayer p)throws Exception{
        if(!p.serverLevel().getServer().isSingleplayer()||!Files.isRegularFile(Path.of("gallery.qa")))throw new IllegalStateException();
        var n=NbtIo.readCompressed(Path.of("saves","Grove_World","qa-costume.nbt"),NbtAccounter.create(65536));
        p.getInventory().clearContent();
        for(var slot:EquipmentSlot.values())if(n.contains(slot.getName()))
            p.setItemSlot(slot,ItemStack.parse(p.registryAccess(),n.get(slot.getName())).orElseThrow());
        p.setHealth(n.getFloat("health"));
        p.getFoodData().setFoodLevel(n.getInt("food"));
        p.getFoodData().setSaturation(n.getFloat("saturation"));
        p.teleportTo(p.serverLevel(),STAGE.x,-18,-3338.5,180,13);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        System.out.println("LIVE costume hp="+p.getHealth()+" food="+p.getFoodData().getFoodLevel()+
                " shield wear="+p.getOffhandItem().getDamageValue()+" steel="+p.getMainHandItem());
        ready=true;
    }
    static void look(LocalPlayer p,Vec3 q){
        var delta=q.subtract(p.getEyePosition());
        float yaw=(float)Math.toDegrees(Math.atan2(-delta.x,delta.z));
        float pitch=(float)Math.toDegrees(-Math.atan2(delta.y,delta.horizontalDistance()));
        p.setYRot(Mth.approachDegrees(p.getYRot(),yaw,25f));
        p.setXRot(Mth.approachDegrees(p.getXRot(),pitch,13f));
        p.setYHeadRot(p.getYRot());
    }
    static void still(Minecraft client){
        var o=client.options;
        o.keyUp.setDown(false);o.keyDown.setDown(false);
        o.keyLeft.setDown(false);o.keyRight.setDown(false);
        o.keyUse.setDown(false);
    }
    static void move(Minecraft client,Vec3 point,double radius){
        var p=client.player;var dir=point.subtract(p.position());
        if(dir.horizontalDistance()<=radius)return;
        var o=client.options;
        double angle=Math.atan2(-dir.x,dir.z)-Math.toRadians(p.getYRot());
        double fore=Math.cos(angle),side=Math.sin(angle);
        o.keyUp.setDown(fore>.37);o.keyDown.setDown(fore<-.37);
        o.keyRight.setDown(side>.37);o.keyLeft.setDown(side<-.37);
    }
    // Stay in genuine sword range while keeping enough distance to see the hands.
    private static void fence(Minecraft m,Vec3 q,double spacing){
        var p=m.player;
        var v=p.position().subtract(q).multiply(1,0,1);
        if(v.horizontalDistance()<.04)v=new Vec3(0,0,1);
        Vec3 foot=q.add(v.normalize().scale(spacing));
        move(m,foot,.23);
    }
    private static void shield(Minecraft m){
        if(!m.player.getOffhandItem().is(Items.SHIELD))return;
        m.options.keyUse.setDown(true);
    }
    private boolean hit(Minecraft m,Performer a,boolean cut){
        var p=m.player;
        if(!p.canInteractWithEntity(a,0)||!p.hasLineOfSight(a)||!a.isPickable())return false;
        Vec3 eye=p.getEyePosition();
        if(a.getBoundingBox().inflate(a.getPickRadius()).clip(eye,eye.add(p.getViewVector(1).scale(p.entityInteractionRange()))).isEmpty())return false;
        if(!cut&&p.getAttackStrengthScale(.5f)<.99f||t-previous<4)return false;
        if(p.isUsingItem())m.gameMode.releaseUsingItem(p);
        m.gameMode.attack(p,a);
        p.swing(InteractionHand.MAIN_HAND);
        previous=t;swings++;
        return true;
    }
    String fight(Minecraft m){
        var p=m.player;
        still(m);
        if(!p.isAlive()){finish=true;return "death";}
        var actors=m.level.getEntitiesOfClass(Performer.class,p.getBoundingBox().inflate(51,26,51),e->e.isAlive()&&e.part()!=3);
        Performer bird=null;
        for(var a:actors)if(a.part()==2)bird=a;
        if(bird==null){
            if(passed){if(++fade>13)finish=true;return "bow";}
            if(++absent>280)throw new IllegalStateException("No boss on the landing");
            look(p,STAGE.add(0,5,-4));move(m,STAGE,1.3);return "approach";
        }
        absent=0;
        var q=bird.getBoundingBox().getCenter();
        String action=bird.clip();
        if((bird.flags()&64)!=0&&!phase){
            phase=true;System.out.println("LIVE second phase frame="+t);
        }
        if("defeat".equals(action)){passed=true;look(p,q.add(0,-.015*bird.age(),0));fence(m,bird.anchor(),3.98);return "defeat";}
        if(p.getZ()>STAGE.z+13.8){
            look(p,STAGE.add(0,2.4,-3));move(m,STAGE,1.3);return "aisle";
        }
        if((bird.flags()&2)!=0){
            look(p,q);
            if(action.equals("dive")||action.equals("thrust")||p.getOffhandItem().isEmpty()){
                var out=p.position().subtract(bird.mark());
                if(out.horizontalDistance()<bird.radius()+.512){
                    var v=out.horizontalDistance()<.62?new Vec3(0,0,bird.mark().z>STAGE.z?-1:1):new Vec3(out.x,0,out.z).normalize();
                    move(m,bird.mark().add(v.scale(bird.radius()+.83)),.08);
                }
            }else {fence(m,bird.anchor(),2.64);shield(m);}
            return action;
        }
        if((bird.flags()&16)!=0){
            look(p,q);fence(m,bird.anchor(),2.78);
            hit(m,bird,false);return "strike";
        }
        Performer near=null;
        for(var a:actors)if(a.part()<2&&(a.flags()&1)!=0&&(near==null||p.distanceToSqr(a)<p.distanceToSqr(near)))near=a;
        if(near!=null){
            look(p,near.getBoundingBox().getCenter());fence(m,near.anchor(),2.48);
            if(!hit(m,near,true)&&near.impact()>0&&near.impact()-near.age()<7)shield(m);
            return "cut"+near.part();
        }
        look(p,q);
        switch(action){
            case "drop"->fence(m,bird.mark(),2.74);
            case "chase","slash","thrust","backhand","recover","stagger"->fence(m,bird.anchor(),2.87);
            default->move(m,STAGE,3.08);
        }
        return action;
    }
    void tick(Minecraft m)throws Exception{
        if(error!=null)throw new IllegalStateException(error);
        var server=m.getSingleplayerServer();
        m.options.hideGui=false;
        if(!started){
            started=true;m.options.fov().set(77);
            server.execute(()->{try{dress(server.getPlayerList().getPlayers().getFirst());}catch(Throwable ex){error=ex;}});
            return;
        }
        if(!ready)return;
        if(!rolling){
            if(++step<242)return;
            server.execute(()->server.getPlayerList().getPlayers().getFirst().setGameMode(GameType.SURVIVAL));
            recorder=new Recorder(m,folder);
            rolling=true;
            return;
        }
        var p=m.player;
        String s=fight(m);
        String id=(phase?"second_":"first_")+s;
        if(!last.equals(id)||swings!=priorSwings||t%120==0||finish){
            last=id;priorSwings=swings;
            System.out.println("LIVE "+id+" frame="+t+" hp="+p.getHealth()+" swings="+swings+" pos="+p.position()+" fps="+m.getFps());
        }
        recorder.frame(m,seen.add(id)&&++shots<38?folder.resolve(id+".png"):null);
        if(++t>5500||finish){
            still(m);recorder.close();
            System.out.println("LIVE result="+(passed&&phase&&p.isAlive()?"victory":"incomplete")+" frames="+t+" swings="+swings);
            System.out.println("GALLERY DONE");m.stop();
        }
    }
}
