package d03;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.Vec3;
import fw.ll.Actor;
import static d03.GlassQA.*;

/**
 * Staged reference shots only. Player and boss start each take on surveyed floor.
 * The actual server AI chooses the attack, turns towards the player, detects
 * pane contact and opens its own weak point. No animation sampling or manual
 * writes to mirror state. Controlled camera and attack positions, not a run.
 */
final class Tactics {
    static final UUID BOSS=UUID.nameUUIDFromBytes("fwnocturne--1".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final int[] facing={-65,55,147};
    final GlassQA q;
    final Minecraft m;
    volatile String failure;
    volatile int hits;
    int take=-1,from;
    final String[] names={"stroke","ray","shard","strike","silver","facet"};
    final int[] mirrors={1,0,0,0,1,2};
    final int[] lengths={60,69,67,61,83,83};
    Vec3 origin,axis,side;
    Tactics(GlassQA qa){
        q=qa;m=q.m;
        q.track.enable();
    }
    static void set(Actor a,String name,Object v)throws Exception{
        Field f=Actor.class.getDeclaredField(name);f.setAccessible(true);f.set(a,v);
    }
    static Object method(Actor a,String name,Class<?> p,Object v)throws Exception{
        Method f=p==null?Actor.class.getDeclaredMethod(name):Actor.class.getDeclaredMethod(name,p);
        f.setAccessible(true);
        return p==null?f.invoke(a):f.invoke(a,v);
    }
    static void need(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
    void setup(ServerPlayer p){
        try{
            cmd(p,"gamemode survival @s");
            cmd(p,"time set 13200");cmd(p,"weather clear");
            for(String flag:new String[]{"vent","heat","solved"})cmd(p,"scoreboard players set "+flag+" llglass 1");
            cmd(p,"scoreboard players set gateTravel llglass 36");
            for(String s:List.of("head helmet","chest chestplate","legs leggings","feet boots")){
                var pair=s.split(" ");
                cmd(p,"item replace entity @s armor."+pair[0]+" with minecraft:diamond_"+pair[1]);
            }
            cmd(p,"item replace entity @s hotbar.0 with minecraft:diamond_sword");
            cmd(p,"item replace entity @s weapon.offhand with minecraft:shield");
            p.setInvulnerable(true);
            p.teleportTo(p.serverLevel(),2204.1,65,-2831.5,90,0);
            p.setDeltaMovement(Vec3.ZERO);
            System.out.println("D03 TACTICS staged cinematography, protected performer, real AI and contacts");
        }catch(Throwable ex){problem(ex);}
    }
    void problem(Throwable ex){ex.printStackTrace();failure=ex.toString();}
    Vec3 point(double forward,double lateral,double height){
        return origin.add(axis.scale(forward)).add(side.scale(lateral)).add(0,height,0);
    }
    void start(int n){
        take=n;from=q.age;
        int pane=mirrors[n];
        double a=Math.toRadians(facing[pane]);
        axis=new Vec3(-Math.sin(a),0,Math.cos(a));side=new Vec3(axis.z,0,-axis.x);
        origin=new Vec3(2168.5,65,-2831.5).subtract(axis.scale(17));
        boolean ray=n==1||n==2,cut=n==0;
        var boss=point(ray?9.1:cut?7.2:5.5,ray?4.7:0,0);
        var player=point(ray?8.2:cut?4.14:1.71,ray?-4.5:0,0);
        q.server(p->{
            try{
                need(p.getTags().contains("aurora_arena"),"not through east entrance "+p.position());
                var level=p.serverLevel();
                var actor=(Actor)level.getEntity(BOSS);
                need(actor!=null&&actor.isAlive(),"no boss after entry");
                actor.moveTo(boss.x,65,boss.z,0,0);
                actor.setDeltaMovement(Vec3.ZERO);
                p.teleportTo(level,player.x,65,player.z,facing[pane],0);
                p.setDeltaMovement(Vec3.ZERO);p.setOnGround(true);
                need(level.noCollision(actor)&&level.noCollision(p),"occupied stage "+n+" "+boss+" "+player);
                method(actor,"face",Vec3.class,player);
                method(actor,"begin",String.class,"awaken");
                System.out.println("D03 TACTICS take="+names[n]+" pane="+pane+" position="+boss+" opponent="+player);
            }catch(Throwable ex){problem(ex);}
        });
    }
    void decide(int n){
        q.server(p->{
            try{
                var a=(Actor)p.serverLevel().getEntity(BOSS);
                need(a!=null,"missing actor");
                method(a,"begin",String.class,"idle");
                set(a,"victim",p);set(a,"last","");set(a,"cycle",n<3?0:1);set(a,"ready",0);
                set(a,"closeStrikes",0);set(a,"pathToGlass",null);
            }catch(Throwable ex){problem(ex);}
        });
    }
    void describe(int n,int tick){
        q.server(p->{
            try{
                var a=(Actor)p.serverLevel().getEntity(BOSS);
                String clip=(String)method(a,"clip",null,null);
                float frame=(float)method(a,"frame",null,null);
                int broken=val(p,"silver"+mirrors[n]);
                System.out.printf(Locale.US,"D03 TAKE %s t=%d clip=%s frame=%.4f pos=%.4f,%.4f glass=%d%n",names[n],tick,clip,frame,a.getX(),a.getZ(),broken);
                if(tick==5)need(clip.equals(n==0?"sweep":n<3?"reflect":"ram"),"unexpected action "+clip+" in "+n);
                if(n>=3&&tick==34){
                    need(clip.equals("breach")&&broken==1,"did not shatter pane "+mirrors[n]);
                    need((boolean)method(a,"exposed",null,null),"expected counter window");
                    hits++;
                }
            }catch(Throwable ex){problem(ex);}
        });
    }
    Track.Lens camera(double now){
        int n=take;
        if(n<0||n>=names.length)return null;
        double f=Math.max(0,Math.min(1,(q.age-from)/(double)lengths[n]));
        Vec3 at,aim;double fov;
        switch(n){
        case 0 -> {at=point(3.43,5.75-.61*f,1.81);aim=point(5.96,.14,1.94);fov=56;}
        case 1 -> {at=point(9.52+1.49*f,12.41,4.23);aim=point(5.56,1.58,2.1);fov=54;}
        case 2 -> {at=point(13.71,.26+2.25*f,8.35);aim=point(5.7,.6,1.86);fov=62;}
        case 3 -> {at=point(3.63,6.16-.56*f,1.72);aim=point(2.48,0,1.97);fov=54;}
        case 4 -> {at=point(1.63,6.56-1.11*f,1.54);aim=point(2.18,.18,1.99);fov=52;}
        default -> {at=point(3.36,-6.27+.79*f,2.2);aim=point(2.67,0,1.93);fov=54;}
        }
        return new Track.Lens(names[n],at,aim,fov,false);
    }
    void tick()throws Exception{
        if(failure!=null)throw new AssertionError(failure);
        m.options.keyUp.setDown(false);m.options.keyRight.setDown(false);
        if(q.age==1){q.server(this::setup);return;}
        if(q.age<105)return;
        if(q.age<186){
            m.player.setYRot(90);m.player.setXRot(0);
            if(m.player.getX()>2194.8)m.options.keyUp.setDown(true);
            return;
        }
        if(q.age<207)return;
        if(take<0||q.age-from>=lengths[take]){
            if(take==names.length-1){
                need(hits==3,"missing breaks");
                System.out.println("D03 TACTICS PASS panes="+hits);q.finished=true;return;
            }
            start(take+1);
        }
        int pos=q.age-from,elapsed=pos-20;
        if(elapsed==0)decide(take);
        if(elapsed==5||elapsed==34||take>=3&&elapsed>=14&&elapsed<=24)describe(take,elapsed);
        if(take>=3){
            m.player.setYRot(facing[mirrors[take]]);m.player.setXRot(0);
            if(elapsed>=9&&elapsed<=19)m.options.keyRight.setDown(true);
        }else q.look(take==0?point(7.2,0,2):point(9.1,4.7,2));
        if(pos>=9&&q.filming)q.capture.frame(m,names[take],q.age);
        boolean shot=take==0?Set.of(-5,5,11,14,17,20,23).contains(elapsed):
                     take<3?Set.of(5,14,20,24,26,28,30,32,34).contains(elapsed):
                     Set.of(10,14,16,19,21,23,26,29,33,38).contains(elapsed);
        if(shot)q.shot(names[take]+"-"+elapsed);
    }
}
