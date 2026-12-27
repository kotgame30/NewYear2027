package fw.theatre;

import java.util.List;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;
import static fw.theatre.Pilot.*;
import static fw.theatre.SnowPlay.at;

/** Independent contact fixtures on the existing level floor of the box office.
 * Register no extra campaign room and never defeat the actor. Re-stage the
 * healthy player between takes. All damage, motion and shielding use the game. */
final class Stroke {
    private static final RoomPlan.Type[] TYPES={RoomPlan.Type.CURTAIN,RoomPlan.Type.PROMPT,RoomPlan.Type.THREAD};
    private static final String[] CASES={"stand","guard","evade","push"};
    private static RoomActor actor;
    private static RoomPlan.Type type;
    private static int i,stamp,restart,hit0,block0;
    private static Vec3 root,axis;
    private static void must(boolean condition,String name){
        if(!condition)throw new IllegalStateException(type+" "+CASES[i%4]+" "+name+" "+actor.position()+" "+p.position());
    }
    private static void prepare(){
        var centre=at(0,68,2);
        type=TYPES[i/4];
        var plan=new CastTable("teststroke",0,68,2,6,4,List.of(new CastTable.Mark(type,0,0,0)));
        var room=new RoomFights.Room(plan,centre);
        actor=switch(type){
            case CURTAIN->StageMob.CURTAIN.get().create(w);
            case PROMPT->StageMob.PROMPTER.get().create(w);
            case THREAD->Threader.TYPE.get().create(w);
            default->throw new IllegalArgumentException();
        };
        room.running=true;
        actor.slot=room.cast[0];
        actor.slot.actor=actor;
        var a=Vec3.atBottomCenterOf(centre);
        actor.moveTo(a.x,a.y,a.z,-90,0);
        actor.setYBodyRot(-90);actor.setYHeadRot(-90);
        actor.setOnGround(true);
        p.stopUsingItem();p.setHealth(20);stop();
        p.teleportTo(a.x+(type==RoomPlan.Type.CURTAIN?1.57:2.48),a.y,a.z);
        p.fallDistance=0;
        face(actor.getBoundingBox().getCenter());
        must(w.noCollision(actor)&&w.noCollision(p),"blocked start");
        must(room.contains(p)&&actor.eligible(p)&&w.addFreshEntity(actor),"spawn");
        hit0=hits;block0=blocks;stamp=t;root=axis=null;
    }
    private static void displace(){
        Vec3 side=new Vec3(-axis.z,0,axis.x);
        double r=type==RoomPlan.Type.CURTAIN?2.104:2.23;
        double width=switch(type){
            case PROMPT->StageMobRules.width(r-.46)+.107;
            case THREAD->ThreaderRules.HALF_WIDTH+.107;
            default->0;
        };
        Vec3 point=root.add(axis.scale(r)).add(side.scale(width));
        p.move(MoverType.SELF,point.subtract(p.position()));
        var moved=type==RoomPlan.Type.CURTAIN?axis:side;
        actor.move(MoverType.SELF,moved.scale(.237));
        must(p.position().distanceTo(point)<.01&&actor.position().distanceTo(root)>.223,"displaced");
        // Positive control: ignoring the locked mark would report this player inside.
        Vec3 v=p.position().subtract(actor.position());
        double front=v.x*axis.x+v.z*axis.z,lateral=v.x*axis.z-v.z*axis.x;
        must(switch(type){
            case CURTAIN -> StageMobRules.sweep(v.x,v.y,v.z,axis.x,axis.z,true);
            case PROMPT -> Math.abs(lateral)<StageMobRules.width(front-.46);
            default -> ThreaderRules.hit(v.x,v.y,v.z,axis.x,axis.z,ThreaderRules.REACH);
        },"control is inside displaced shape");
    }
    static void step(){
        if(t==45){p.teleportTo(-428.5,68,-3309.5);stop();restart=t+15;return;}
        if(t<restart)return;
        if(actor==null){prepare();return;}
        must(t-stamp<92&&p.isAlive()&&actor.isAlive(),"timing");
        var clip=actor instanceof StageMob m?m.activeClip():((Threader)actor).activeClip();
        if(!List.of("curtain_snap","sound_cone","string_line").contains(clip))return;
        int age=actor instanceof StageMob m?m.clipAge():((Threader)actor).clipAge();
        int scenario=i%4;
        if(age==5){
            root=actor.position();axis=Vec3.directionFromRotation(0,actor.getYRot()).normalize();
            face(actor.getBoundingBox().getCenter());
            if(scenario==1)p.startUsingItem(InteractionHand.OFF_HAND);
            if(scenario==3)displace();
        }
        if(age<5)return;
        must(root!=null,"missing warning");
        if(scenario==2&&age<13){
            var dir=type==RoomPlan.Type.CURTAIN?axis:new Vec3(-axis.z,0,axis.x);
            p.move(MoverType.SELF,dir.scale(.18));
        }
        if(age<=13&&scenario!=3)must(actor.position().distanceTo(root)<.018,"tracking after lock");
        if(age<23)return;
        must(hits-hit0==(scenario==0?1:0)&&blocks-block0==(scenario==1?1:0),"unexpected strike");
        log("verified contact "+type+" "+CASES[scenario]+" hit="+(hits-hit0)+" blocked="+(blocks-block0));
        p.stopUsingItem();actor.slot.cleanup();actor=null;restart=t+15;
        if(++i==12)exit(hits==3&&blocks==3,"ground marks");
    }
}
