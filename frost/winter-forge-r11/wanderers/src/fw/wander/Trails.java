package fw.wander;

import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import java.util.*;
import static fw.wander.Move.*;

/** Deterministic telegraphs reconstructed client-side from the attack clock.
 * Only one-shot impacts need a particle packet. */
public final class Trails {
    static final double TAU=2*Math.PI;
    private static final Map<Integer,DustParticleOptions> colors=new HashMap<>();
    static DustParticleOptions dust(int rgb){
        synchronized(colors){
            return colors.computeIfAbsent(rgb,k->new DustParticleOptions(new Vector3f(
                ((k>>16)&255)/255f,((k>>8)&255)/255f,(k&255)/255f),.76f));
        }
    }
    static final DustParticleOptions LINE=new DustParticleOptions(new Vector3f(.64f,.83f,1f),.31f);
    static void burst(ServerLevel w,Vec3 at,int color,int count,double spread){
        w.sendParticles(dust(color),at.x,at.y,at.z,count,spread,spread*.56,spread,.015);
    }
    static void shatter(Walker m){
        var w=(ServerLevel)m.level();
        w.playSound(null,m.blockPosition(),SoundEvents.GLASS_BREAK,m.getSoundSource(),.73f,1.52f);
        burst(w,m.position().add(0,1.32,0),0x92FFF0,27,.56);
        w.sendParticles(ParticleTypes.END_ROD,m.getX(),m.getY()+1.3,m.getZ(),9,.43,.69,.43,.027);
    }
    static void farewell(Walker m){
        var w=(ServerLevel)m.level();
        burst(w,m.position().add(0,m.kind.height*.49,0),m.kind.color,36,.64);
        w.sendParticles(ParticleTypes.END_ROD,m.getX(),m.getY()+1,m.getZ(),19,.53,.73,.53,.038);
        w.sendParticles(ParticleTypes.ENCHANT,m.getX(),m.getY()+.65,m.getZ(),25,.8,.82,.8,.07);
    }
    public static int gem(Walker m){return switch(m.charge()){case 1->0xd288ff;case 2->0x5DFFC3;default->0xff5030;};}
    static void dot(Level w,Vec3 p,int rgb){w.addParticle(dust(rgb),p.x,p.y,p.z,0,0,0);}
    static void mark(Level w,Vec3 at,Vec3 d,double length,int c,int step){
        for(int i=-step;i<=step;i++)dot(w,at.add(d.scale(i*length/step)),c);
    }
    static Vec3 turn(double a){return new Vec3(Math.sin(a),0,Math.cos(a));}
    public static Vec3 forward(Walker m){return Tactics.forward(m);}
    public static final double GAP_COS=.868;
    public static Vec3 passage(Walker m,int n){return forward(m).yRot((float)(n%2==0?.96:-.96));}
    static boolean gap(Walker m,int n,Vec3 d){
        return passage(m,n).dot(d)>GAP_COS;
    }
    public static double wave(double step){return .67+step*.67;}
    public static Vec3 slash(Walker m,boolean second){
        return Tactics.forward(m).yRot(second?.84f:-.84f);
    }
    static void tracer(Comet shot){
        var w=shot.level();var v=shot.getDeltaMovement();
        int rgb=shot.form()==Comet.STAR?0x7affdb:shot.form()==Comet.ICE?0xdaeeff:0x68baff;
        int n=(int)Math.ceil(v.length()*3);
        for(int i=0;i<n;i++)dot(w,shot.position().add(v.scale((double)i/n)),rgb);
        if(shot.form()!=Comet.ICE)w.addParticle(ParticleTypes.END_ROD,shot.getX(),shot.getY(),shot.getZ(),0,.01,0);
    }
    // Project the mark to the local block top so it follows ordinary slopes and snow.
    public static Vec3 ground(Level l,Vec3 at){
        var pos=net.minecraft.core.BlockPos.containing(at).above();
        for(int y=0;y<4;y++,pos=pos.below()){
            var shape=l.getBlockState(pos).getCollisionShape(l,pos);
            if(!shape.isEmpty())return new Vec3(at.x,pos.getY()+shape.max(net.minecraft.core.Direction.Axis.Y)+.1,at.z);
        }
        return at.add(0,.14,0);
    }
    static void client(Walker m){
        if(!m.isAlive())return;
        var l=m.level();int f=m.phase(),t=m.tickCount,c=m.kind.color;
        var a=m.motion();var p=m.position();
        var r=m.getRandom();
        switch(m.kind){
            case WIDOW->{
                if(t%3==0)l.addParticle(ParticleTypes.END_ROD,m.getX()+r.nextDouble()-.5,m.getY()+.57,m.getZ()+r.nextDouble()-.5,0,-.021,0);
                if(m.echo&&t%2==0)dot(l,p.add(turn(t*.39).scale(.64)).add(0,.18+(t%10)*.21,0),c);
            }
            case SMITH->{
                if(t%6==0){
                    double angle=Math.toRadians(-m.yBodyRot);
                    Vec3 at=p.add(turn(angle).scale(-.51)).add(turn(angle+Math.PI/2).scale(.69)).add(0,2.45,0);
                    l.addParticle(ParticleTypes.SMOKE,at.x,at.y,at.z,.003,.036,.003);
                    if(t%12==0)l.addParticle(ParticleTypes.SMALL_FLAME,at.x,at.y,at.z,0,.012,0);
                }
                if(m.pace>.3&&t%4==0)dot(l,p.add(0,.06,0),0xff7722);
            }
            case LYNX->{
                if(t%8==0&&a!=SCRIPT)dot(l,p.add(.09,2.1,0).add(turn(t*.27).scale(.65)),c);
            }
            case STAG->{
                if(t%6==0)dot(l,p.add(turn(.22*t).scale(.48)).add(0,3.55,0),c);
            }
            case BELL->{
                if(m.aura()>0&&t%2==0)for(int j=0;j<4;j++)dot(l,p.add(turn(t*.148+j*TAU/4).scale(1.34)).add(0,.3+t%14*.14,0),c);
            }
            case OWL->{
                if(t%5==0&&m.pace>.25)l.addParticle(ParticleTypes.SNOWFLAKE,m.getX(),m.getY()+.22,m.getZ(),0,.02,0);
            }
            default->{}
        }
        if(a==IDLE||f>=a.length)return;
        var dir=Tactics.forward(m);
        if(a==TOLL){
            int d=f-a.impact;
            int n=Math.max(0,d/20),frame=d%20;
            if(d>=0&&n<3&&frame<14){
                for(int j=0;j<38;j++){
                    var vector=turn(TAU*(j+.5*(t%2))/38);
                    if(!gap(m,n,vector))dot(l,ground(l,p.add(vector.scale(wave(frame)))),n==1?0xffea80:c);
                }
            }
        }else if(a==CROSS){
            for(int j=0;j<2;j++){
                int phase=f-CROSS.impact-j*14;
                if(phase<=1&&(phase>=-11&&t%3==0||phase==0)){
                    var line=slash(m,j==1);
                    for(int i=-10;i<=10;i++){
                        Vec3 v=ground(l,m.focus().add(line.scale(i*.34)));
                        dot(l,phase==0?v.add(0,1+.07*i,0):v,j==1?0xffcf5a:0xbf7cff);
                    }
                }
            }
        }else if(a==FORGE){
            if(f<=a.impact&&t%3==0)for(int i=0;i<38;i++){
                var spot=p.add(dir.scale(1.4)).add(turn(TAU*i/38).scale(3.92));
                dot(l,ground(l,spot),gem(m));
            }
            if(f==a.impact)for(int i=0;i<27;i++){
                var v=turn(TAU*i/27);var v0=p.add(dir.scale(1.4));
                l.addParticle(m.charge()==0?ParticleTypes.FLAME:ParticleTypes.END_ROD,v0.x,v0.y+.32,v0.z,v.x*.17,.025,v.z*.17);
            }
        }else if(a==SCOPE&&f<=a.impact&&f>=a.lock()&&f%3==0){
            Vec3 v=p.add(0,1.29,0);
            var ray=l.clip(new net.minecraft.world.level.ClipContext(v,m.focus(),net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE,m)).getLocation();
            int samples=(int)Math.min(54,v.distanceTo(ray)*2);
            for(int j=4;j<samples-2;j++){
                Vec3 point=v.lerp(ray,(double)j/samples);
                l.addParticle(LINE,point.x,point.y,point.z,0,0,0);
            }
        }else if(a==SCRIPT&&f<a.impact&&f>9&&f%3==0){
            for(int j=1;j<=20;j++)dot(l,ground(l,p.lerp(m.focus(),j/20.)),c);
        }else if(a==WARD&&f>=7&&f<=26){
            Vec3 right=dir.yRot(1.57f);
            for(int j=0;j<4;j++){
                double v=t*.33+TAU*j/4;
                dot(l,p.add(0,1.4+Math.sin(v)*.84,0).add(dir.scale(.87)).add(right.scale(Math.cos(v)*.84)),c);
            }
        }else if(a==CUT||a==STAB||a==RIPOSTE||a==CRUSH||a==BUTT){
            if(f==a.impact)l.addParticle(ParticleTypes.SWEEP_ATTACK,m.getX()+dir.x,m.getY()+1.05,m.getZ()+dir.z,0,0,0);
        }
    }
}
