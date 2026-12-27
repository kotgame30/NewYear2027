package d03;

import java.nio.file.*;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import static d03.GlassQA.*;

/** Isolate eight exits from the ring of the tree. Each initial location and
 * the cleared post flag are staged, the walk and the plate are the real ones.
 * Never included in either the survival timing or reward-control samples. */
final class Roots {
    private static final Vec3 center=new Vec3(2168.5,65,-2831.5);
    private static final Vec3 landing=new Vec3(2168.5,141,-2782.5);
    private static final Vec3[] origins={
        new Vec3(2165.699999988079,67,-2831.849200550099),
        new Vec3(2158.53,65,-2835.56),
        center.add(-2,2,2),center.add(0,2,-3),center.add(0,2,3),
        center.add(2,2,-2),center.add(3,2,0),center.add(-1,1,-6)};
    final GlassQA q;
    final Minecraft m;
    final List<Vec3> old=new ArrayList<>();
    final StringBuilder evidence=new StringBuilder("run,tick,x,y,z,health\n");
    int step,age,first,ptr,hold;
    List<Vec3> route;
    Vec3 last;
    double length;
    volatile int staged=-1;
    Roots(GlassQA qa) throws Exception{
        q=qa;m=qa.m;
        for(var l:Files.readAllLines(Path.of("route.txt")))if(l.startsWith("8 ")){
            int[] p=Arrays.stream(l.split(" ")).mapToInt(Integer::parseInt).toArray();
            old.add(new Vec3(p[1]+2144.5,p[2],p[3]-2831.5));
        }
    }
    void place(ServerPlayer p,int n){
        if(n==0){
            cmd(p,"gamemode survival @s");
            cmd(p,"tag @s add aurora_init");
            for(String flag:List.of("vent","heat","solved"))cmd(p,"scoreboard players set "+flag+" llglass 1");
            cmd(p,"scoreboard players set gateTravel llglass 36");
            cmd(p,"scoreboard players set cleared llposts 1");
        }
        cmd(p,"tag @s add aurora_arena");
        var v=origins[n];
        p.teleportTo(p.serverLevel(),v.x,v.y,v.z,0,0);
        p.setDeltaMovement(Vec3.ZERO);
        System.out.println("D03 ROOT staged id="+n+" mode="+p.gameMode.getGameModeForPlayer()+" at="+p.position());
        staged=n;
    }
    void tick()throws Exception{
        var player=m.player;
        var opt=m.options;
        opt.keyUp.setDown(false);opt.keyJump.setDown(false);opt.keyShift.setDown(false);
        var pos=player.position();
        if(++age==1){
            int n=step;
            q.server(p->place(p,n));return;
        }
        if(staged!=step){if(age>180)throw new IllegalStateException("Root staging timed out");return;}
        if(age<54){
            q.look(center.add(0,3.8,0));
            return;
        }
        if(age==54){
            q.shot("root"+step);
            if(pos.distanceTo(origins[step])>.12)throw new IllegalStateException("Wrong staged position "+pos);
            route=ExitPath.adapt(m.level,pos,old);
            first=q.age;ptr=hold=0;last=pos;length=0;
        }
        evidence.append(step).append(',').append(q.age-first);
        for(double v:new double[]{pos.x,pos.y,pos.z,player.getHealth()})evidence.append(',').append(v);
        evidence.append('\n');
        if(!player.isAlive()||age>=678)throw new IllegalStateException("Root walk failed "+step+" pos="+pos+" ptr="+ptr);
        if(pos.y>120){
            if(pos.distanceTo(landing)>1||ptr!=route.size()||hold<5||length<21)
                throw new IllegalStateException("Wrong return "+step+" pos="+pos+" hold="+hold+" length="+length);
            q.mark("ROOT pass id="+step+" steps="+ptr+" duration="+(q.age-first)+" length="+length);
            age=0;q.step=++step;
            if(step==origins.length){
                Files.writeString(out.resolve("root-walk.csv"),evidence,StandardOpenOption.CREATE_NEW);
                q.mark("ROOT complete runs="+step);q.finished=true;
            }
            return;
        }
        double d=pos.distanceTo(last);
        if(d>1.54)throw new IllegalStateException("Discontinuity "+d);
        last=pos;length+=d;
        while(ptr<route.size()&&route.get(ptr).subtract(pos).horizontalDistance()<.48
               &&Math.abs(route.get(ptr).y-pos.y)<1.02)ptr++;
        if(ptr==route.size()){opt.keyShift.setDown(++hold>5);return;}
        var goal=route.get(ptr);
        q.look(goal);
        player.setXRot(4);
        opt.keyUp.setDown(true);
        opt.keyJump.setDown(goal.y>pos.y+.55);
    }
}
