package d03;

import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.InteractionHand;
import static d03.GlassQA.*;

/** Staged mechanical tests in an expendable copy. Resistance only here to isolate geometry
 * from ambient monsters. Actual keyboard input, aim, right click, height and server state. */
final class Regress {
    static final String[] cases={"wheel","reset","shortcut-locked","shortcut-east","shortcut-west",
        "rail74-walk","rail82-walk","rail74-jump","rail82-jump","rail74-along","rail82-along","rail-gaps","ground","floor"};
    final GlassQA q;
    final Minecraft m;
    volatile int count,done;
    volatile boolean fault;
    Regress(GlassQA qa){q=qa;m=qa.m;}
    void log(String label, boolean ok, String detail){
        System.out.println("D03 REGRESS "+(ok?"OK ":"FAIL ")+label+" "+detail);
        if(!ok)fault=true;
        count++;
    }
    void set(ServerPlayer p,String k,int v){cmd(p,"scoreboard players set "+k+" llglass "+v);}
    static boolean lamps(ServerPlayer p, boolean on){
        for(int x=2256;x<=2258;x++)
            if(!p.serverLevel().getBlockState(new BlockPos(x,150,-2841)).is(on?Blocks.OCHRE_FROGLIGHT:Blocks.POLISHED_BLACKSTONE))return false;
        return true;
    }
    void scan(ServerPlayer p){
        var w=p.serverLevel();
        int n=0,solid=0,gaps=0;
        for(int y:new int[]{74,82}){
            for(int j=0;j<48;j++){
                if(j==0||j==47||j==35||j==36)continue;
                double a=Math.toRadians(3.75+j*7.5);
                double x=2168.5+25.9*Math.sin(a),z=-2831.5-25.9*Math.cos(a);
                for(double h:new double[]{.5,1.42}){
                    n++;
                    if(w.getBlockCollisions(p,new AABB(x-.10,y+h-.03,z-.10,x+.10,y+h+.03,z+.10)).iterator().hasNext())solid++;
                }
            }
            for(int a:new int[]{0,270}){
                double rad=Math.toRadians(a);
                var pos=BlockPos.containing(2168.5+25.9*Math.sin(rad),y,-2831.5-25.9*Math.cos(rad));
                if(w.getBlockState(pos).is(Blocks.OXIDIZED_CUT_COPPER)
                    &&w.getBlockState(pos.above()).is(y==82?Blocks.OXIDIZED_CUT_COPPER:a==0?Blocks.LIGHT_BLUE_STAINED_GLASS:Blocks.YELLOW_STAINED_GLASS))gaps++;
            }
        }
        log("rail-ring",solid==n&&n==176,solid+"/"+n);
        log("native-glass-copper",gaps==4,gaps+"/4");
    }
    void stage(ServerPlayer p,int n,Vec3 v,float yaw){
        if(n==0){
            cmd(p,"gamemode survival @s");cmd(p,"effect give @s minecraft:resistance infinite 4 true");
            cmd(p,"attribute @s minecraft:generic.knockback_resistance base set 1");
            cmd(p,"clear @s"); // Let aurora:entry assign both the tag and the player's lift lock.
        }
        if(n==1)set(p,"vent",0);
        if(n==2){set(p,"vent",1);set(p,"heat",1);}
        if(n==3){set(p,"solved",1);set(p,"gateTravel",36);}
        if(n>=5&&n<13)cmd(p,"tag @s add aurora_arena");
        if(n!=4&&n!=1){
            p.teleportTo(p.serverLevel(),v.x,v.y,v.z,yaw,0);
            p.setDeltaMovement(Vec3.ZERO);
        }
    }
    void verify(ServerPlayer p, int n, Vec3 start,Vec3 client){
        var v=p.position();var w=p.serverLevel();
        boolean ok=switch(n){
            case 0,1 -> val(p,"vent")==1-n&&lamps(p,n==0);
            case 2,3,4 -> v.distanceToSqr(new Vec3(n==3?2255.5:2202.5,103,-2831.5))<1;
            case 5,6,7,8 -> v.y>=start.y-.1&&v.x>=2194.4&&v.x<start.x-.15;
            case 9,10 -> v.y>=start.y-.1&&v.z>start.z+.4;
            case 11 -> {scan(p);yield true;}
            case 12 -> w.getBlockState(new BlockPos(2194,65,-2833)).getCollisionShape(w,new BlockPos(2194,65,-2833)).isEmpty()
                    && w.getBlockState(new BlockPos(2199,65,-2832)).getCollisionShape(w,new BlockPos(2199,65,-2832)).isEmpty();
            case 13 -> v.y==141&&v.z< -2825&&w.getBlockState(p.blockPosition().below()).is(Blocks.GLASS);
            default -> false;
        };
        log(cases[n],ok&&client.distanceTo(v)<.25,"server="+v+" client="+client+" vent="+val(p,"vent"));
        done=n+1;
    }
    void tick(){
        int n=q.step,t=q.time;
        if(n==cases.length){q.mark((fault?"FAIL":"PASS")+" regression checks="+count);q.finished=true;return;}
        boolean along=n==9||n==10;
        float yaw=n<2?180:n<5?-90:along?0:n==13?180:90;
        Vec3 v=switch(n){
            case 0,1 -> new Vec3(2257.3,146,-2837.52);
            case 2,3,4 -> new Vec3(2202.5,103,-2831.5);
            case 12 -> new Vec3(2199.5,65,-2831.5);
            case 13 -> new Vec3(2168.5,141,-2821.5);
            default -> new Vec3(along?2195.6:n%2==1?2196.2:2196.1,n%2==1?74:82,-2833.2);
        };
        if(t==1)q.server(p->stage(p,n,v,yaw));
        if(t>=16){m.player.setYRot(yaw);m.player.setXRot(n<2?-15:n==13?53:4);}
        if(n==0){
            if(t==62){m.options.hideGui=true;q.shot("wheel-before");q.server(p->log("vent-initial",val(p,"vent")==0&&lamps(p,false),"three lamps off"));}
            if(t==76){
                q.look(new Vec3(2255.282,147.27,-2839.823));m.gameRenderer.pick(1);
                if(m.hitResult instanceof EntityHitResult h){
                    var e=h.getEntity();
                    var r=m.gameMode.interactAt(m.player,e,h,InteractionHand.MAIN_HAND);
                    if(!r.consumesAction())r=m.gameMode.interact(m.player,e,InteractionHand.MAIN_HAND);
                    log("vent-target",r.consumesAction()&&id(e).equals("minecraft:interaction"),id(e)+" "+e.position());
                }else log("vent-target",false,String.valueOf(m.hitResult));
            }
        }
        if(n>=2&&n<=4){
            if(t==30)q.server(p->log(cases[n]+"-origin",p.getTags().contains("aurora_init")&&
                    value(p,"aurLock",p.getScoreboardName())==0&&p.position().distanceToSqr(new Vec3(n==4?2255.5:2202.5,103,-2831.5))<1,
                    "pos="+p.position()+" lock="+value(p,"aurLock",p.getScoreboardName())));
            m.options.keyShift.setDown(t>=36&&t<=45);
        }
        if(n>=5&&n<=10||n==13){
            m.options.keyUp.setDown(t>=26&&t<=(n==13?48:60));
            m.options.keyJump.setDown((n==7||n==8)&&t>=26&&t<=60);
        }
        int end=n==0?119:80;
        if(n==2&&t==1)m.options.hideGui=false;
        if(n==13){
            m.options.hideGui=true;
            if(t>=21&&t<43)m.player.setXRot(t<31?61:84);
            if(t==30||t==36||t==42)q.shot("court-"+t);
        }
        if(t==end){
            q.shot(cases[n]);
            var client=m.player.position();
            q.server(p->verify(p,n,v,client));
        }
        if(t>=end+6&&done==n+1){q.step++;q.time=0;}
        if(t>=end+150){q.mark("FAIL server timeout "+cases[n]);q.finished=true;}
    }
}
