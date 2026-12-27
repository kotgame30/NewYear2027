package bench;

import java.lang.reflect.*;
import java.util.*;
import net.minecraft.server.level.*;
import net.minecraft.world.phys.*;
import net.minecraft.world.entity.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import fw.ll.Actor;
import static bench.Drills.*;

/** Controlled reach, refuge and occlusion checks at the two original W11 posts. */
final class Keepers {
    static Actor keeper(GlassBench b,int n)throws Exception{
        var id=UUID.nameUUIDFromBytes(("fwnocturne-"+n).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        Actor a=(Actor)b.w.getEntity(id);
        b.check(a!=null&&a.isAlive()&&(boolean)method(Actor.class,"keeper").invoke(a),"original keeper at post "+n);
        return a;
    }
    static void set(Actor a,String name,Object value)throws Exception{
        var f=Actor.class.getDeclaredField(name);f.setAccessible(true);f.set(a,value);
    }
    static void put(Actor a,Vec3 v){
        a.moveTo(v.x,v.y,v.z,0,0);
        a.setDeltaMovement(Vec3.ZERO);
    }
    static void root(GlassBench b)throws Exception{
        var a=keeper(b,44);
        var p=b.players.getFirst();
        Vec3 foot=new Vec3(2254.5,146,-2835.5);
        put(a,foot);p.moveTo(foot.x,foot.y,foot.z-1.85,0,0);
        b.check(b.w.noCollision(a)&&b.w.noCollision(p),"nursery test feet on open floor");
        set(a,"victim",p);set(a,"secondCast",false);
        method(Actor.class,"face",Vec3.class).invoke(a,p.position());
        action(a,"miss");
        method(combat(),"finish",Actor.class,String.class).invoke(null,a,"miss");
        b.check(clip(a).equals("brace"),"miss gives one more telegraphed brace");
        action(a,"snare");
        var data=(net.minecraft.network.syncher.EntityDataAccessor<Integer>)GlassBench.field(Actor.class,"START");
        a.getEntityData().set(data,(int)b.w.getGameTime()-10);
        method(Actor.class,"updateSpots",ServerLevel.class).invoke(a,b.w);
        Entity[] points=(Entity[])GlassBench.field(a,"spots");
        b.check(points[0]!=null&&points[1]!=null,"two live root sockets at frame 20");
        Entity at=points[0];
        b.check(p.getEyePosition().distanceTo(at.getBoundingBox().getCenter())<3,"root in normal reach");
        b.check(at.hurt(b.w.damageSources().playerAttack(p),4f)&&clip(a).equals("sever"),"attack at root severs the follow-up");
        method(Actor.class,"updateSpots",ServerLevel.class).invoke(a,b.w);
        b.check(at.isRemoved()&&points[1]==null,"no lingering weak spots");
    }
    static void cast(GlassBench b,int n)throws Exception{
        var a=keeper(b,137);
        var origin=new Vec3(2210.5,103,-2831.5);
        put(a,origin);
        for(int i=0;i<3;i++){
            var p=(GlassBench.Defender)b.players.get(i);
            p.moveTo(origin.x+2.42,origin.y,origin.z+(i-1)*.776,90,0);
            p.setDeltaMovement(Vec3.ZERO);
            p.setInvulnerable(false);p.vulnerable=true;
            var immunity=ServerPlayer.class.getDeclaredField("spawnInvulnerableTime");immunity.setAccessible(true);immunity.setInt(p,0);
            p.setHealth(20);p.invulnerableTime=0;
            b.check(b.w.noCollision(p),"glassworks party position "+i);
        }
        set(a,"cycle",n);
        method(Actor.class,"face",Vec3.class).invoke(a,origin.add(1,0,0));
        action(a,"charge");
        var advance=method(combat(),"advance",Actor.class,ServerLevel.class,String.class,float.class);
        set(a,"oldFrame",16f);advance.invoke(null,a,b.w,"charge",18f);
        // The tell is now fixed. Strike the caster sideways while the glass is charging.
        put(a,origin.add(0,0,.49));
        action(a,"flash");
        BlockPos wall=new BlockPos(2212,103,-2832);
        if(n==3){
            for(var pos:List.of(wall,wall.above())){
                b.check(b.w.getBlockState(pos).isAir(),"empty staged cover site");
                b.w.setBlockAndUpdate(pos,Blocks.STONE_BRICKS.defaultBlockState());
            }
        }
        advance.invoke(null,a,b.w,"flash",5f);
        b.check(b.players.stream().allMatch(p->p.getHealth()==20),"no hit before flash "+n);
        set(a,"oldFrame",5f);advance.invoke(null,a,b.w,"flash",6f);
        System.out.println("BENCH prism cast="+n+" health="+b.players.stream().map(p->p.getHealth()).toList());
        if(n==3){
            b.check(b.players.get(1).getHealth()==20,"solid masonry shelters player from flash");
            b.w.setBlockAndUpdate(wall,Blocks.AIR.defaultBlockState());
            b.w.setBlockAndUpdate(wall.above(),Blocks.AIR.defaultBlockState());
        }else for(int i=0;i<3;i++){
            boolean safe=i==(n==1?2:0);
            b.check((b.players.get(i).getHealth()==20)==safe,"locked floor cast "+n+" lane "+i+" safe="+safe);
        }
        for(var p:b.players){
            ((GlassBench.Defender)p).vulnerable=false;p.setInvulnerable(true);
        }
    }
    static void tick(GlassBench b)throws Exception{
        if(b.tick==15){b.set("vent",1);b.set("heat",1);}
        if(b.tick==46){
            root(b);
            b.load(2210,-2832,1);b.move(2212.5,103,-2831.5);
        }
        if(b.tick==73){
            for(int i=1;i<=3;i++)cast(b,i);
            b.stores();
            b.end();
        }
    }
}
