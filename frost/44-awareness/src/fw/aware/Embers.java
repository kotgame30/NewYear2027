package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import java.util.*;
import static fw.aware.Chapters.*;

final class Embers {
    static final class State {
        Vec3 from,to,back,pocket;
        long flare,move;
        int damage;
        boolean crown,armed,dark;
        final Map<Integer,Double> pulls=new HashMap<>();
    }
    static final Map<ServerPlayer,State> records=new IdentityHashMap<>();
    static void start(Magic m){records.put(m.p,new State());}
    static void cinder(Magic m,int strength){
        if(strength<3||!has(m.p,CINDER))return;
        HighMagic.state(m.p).cinder=m.now()+120;
        ChapterFX.at(m.p,CINDER,ChapterFX.AURA,m.p.position(),120,1);Mastery.sound(m.p,CINDER);
    }
    static void explode(Magic m,boolean manual){
        var sun=m.sun;if(sun==null)return;
        var p=m.p;var s=records.computeIfAbsent(p,a->new State());
        m.sun=null;Omen.stop(p,null,SUN);
        if(manual&&has(p,LENS)&&p.isShiftKeyDown()){
            var x=Aim.pick(p,14,false,.19);
            Vec3 from=sun.at().add(0,1.08,0);
            if(x!=null&&Aim.enemy(p,x)&&x.getBoundingBox().getCenter().distanceToSqr(from)<=25&&Melee.clear(p,from,x.getBoundingBox().getCenter())){
                s.flare=m.now()+8;s.from=from;s.to=x.getBoundingBox().getCenter().subtract(from).normalize();s.damage=4+sun.strength();
                ChapterFX.send(p,LENS,ChapterFX.BUILD,null,8,1,from,from.add(s.to.scale(5)));return;
            }
        }
        Omen.pulse(p,SUN,manual?2:4,sun.at());int hits=0;
        for(var x:Aim.around(p,sun.at(),manual?2:4,3,null))if(Runes.damage(m,x,SUN,3+sun.strength())>0){
            hits++;Omen.impact(p,x,SUN,manual?2:4);
            if(!manual&&Melee.floorGap(sun.at(),x)>=4&&has(p,RING)&&!DefenseTargets.boss(x)){
                Runes.slow(m,x,.2,30);ChapterFX.hit(p,RING,x);
            }
        }
        if(hits>0)cinder(m,sun.strength());
        double d=sun.at().distanceToSqr(p.position());
        if(!manual&&hits>=2&&has(p,REKINDLE)&&d>16&&d<=100){
            s.back=sun.at().add(0,.92,0);s.pocket=p.getBoundingBox().getCenter();
            s.move=m.now();
            var hit=p.level().clip(new ClipContext(s.back,s.pocket,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p));
            Vec3 to=hit.getLocation();
            ChapterFX.send(p,REKINDLE,ChapterFX.RIBBON,null,Math.max(1,(int)Math.round(16*to.distanceTo(s.back)/s.back.distanceTo(s.pocket))),1,s.back,to);
            if(hit.getType()!=HitResult.Type.MISS)s.back=null;
        }
    }
    static void lens(Magic m,State s){
        s.flare=0;var p=m.p;
        Vec3 end=m.level.clip(new ClipContext(s.from,s.from.add(s.to.scale(5)),ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,p)).getLocation();
        var wall=Fields.wall(m.level,s.from,end);if(wall!=null)end=wall.at();
        LivingEntity x=null;
        for(var test:m.level.getEntitiesOfClass(LivingEntity.class,new AABB(s.from,end).inflate(.16))){
            if(!Aim.enemy(p,test)||!test.isPickable())continue;
            var bb=test.getBoundingBox().inflate(.09);
            var point=bb.contains(s.from)?s.from:bb.clip(s.from,end).orElse(null);
            if(point!=null&&(x==null||s.from.distanceToSqr(point)<s.from.distanceToSqr(end))){x=test;end=point;}
        }
        float power=s.damage;
        var pane=Oaths.plane(m.level,p,s.from,end);
        if(pane!=null){power-=Oaths.eat(pane,power);if(power<=0)end=pane.at();}
        if(x==null&&wall!=null&&power>0)wall.pane().block(wall.book(),end,false,power);
        if(x!=null&&power>0&&Runes.damage(m,x,SUN,power)>0){cinder(m,s.damage-4);ChapterFX.hit(p,LENS,x);}
        ChapterFX.send(p,LENS,ChapterFX.CUT,null,11,1,s.from,end);Mastery.sound(p,LENS);
    }
    static void pull(Magic m,State s){
        Vec3 at=m.sun.at();
        for(var x:Aim.around(m.p,at,4,12,null)){
            if(!(x instanceof Mob)||x instanceof Eidolon||Crush.fixed(x)||DefenseTargets.boss(x)||x.isPassenger())continue;
            Vec3 dir=at.subtract(x.position()).multiply(1,0,1);
            double remain=1.5-s.pulls.getOrDefault(x.getId(),0.);
            double step=Math.min(Math.min(.112,remain),dir.length()-.43);
            if(step<=0)continue;
            Vec3 by=dir.normalize().scale(step);
            if(!x.level().noCollision(x,x.getBoundingBox().move(by))||Aim.floor(m.p,x.position().add(by),.65,.85)==null)continue;
            Vec3 before=x.position();x.move(MoverType.SELF,by);s.pulls.merge(x.getId(),x.position().distanceTo(before),Double::sum);
        }
    }
    static void tick(Magic m,long t){
        var p=m.p;var s=records.get(p);if(s==null)return;
        if(s.flare>0&&t>=s.flare)lens(m,s);
        if(s.back!=null){
            long age=t-s.move;Vec3 at=s.back.lerp(s.pocket,Math.min(1,age/16.));
            if(age>56||!Melee.clear(p,s.back,at))s.back=null;
            else if(p.getBoundingBox().inflate(.48).contains(at)&&Melee.clear(p,p.getEyePosition(),at)){
                s.back=null;m.give(8);Mastery.sound(p,REKINDLE);ChapterFX.at(p,REKINDLE,ChapterFX.END,p.position(),1,0);
            }else if(age==16)ChapterFX.at(p,REKINDLE,ChapterFX.LIGHT,s.pocket,40,1);
        }
        if(m.sun==null)return;
        var sun=m.sun;long age=t-sun.started();
        if(age>=47&&!s.crown&&has(p,RING)){
            s.crown=true;ChapterFX.at(p,RING,ChapterFX.CIRCLE,sun.at(),14,40);
        }
        if(age==39&&!s.armed&&sun.strength()==3&&has(p,ECLIPSE)&&HighMagic.held(p,SUN)&&m.mana()>=10){
            s.armed=true;s.dark=true;m.spend(10);
            ChapterFX.at(p,ECLIPSE,ChapterFX.BUILD,sun.at(),21,1);
        }
        if(s.dark&&!HighMagic.held(p,SUN)){
            s.dark=false;ChapterFX.at(p,ECLIPSE,ChapterFX.END,sun.at(),1,0);
        }
        if(age>=40&&s.dark&&age<60)pull(m,s);
    }
}
