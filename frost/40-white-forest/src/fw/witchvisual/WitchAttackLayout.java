package fw.witchvisual;

import net.minecraft.world.phys.Vec3;

/** Same locked-origin coordinate mapping on server and client. Terrain-conforming FX use the same collision-shape surface. */
public final class WitchAttackLayout {
    public final int clip,spent; public int launched; public WitchTerrain.Projector terrain;
    public final Vec3 origin,aim;
    public final float yaw;
    public WitchAttackLayout(int clip,Vec3 origin,Vec3 target,float yaw,int spent){
        this.clip=clip;this.origin=origin;this.yaw=yaw;this.spent=spent;this.aim=local(target);
    }
    public Vec3 world(Vec3 local){double a=Math.toRadians(yaw),c=Math.cos(a),s=Math.sin(a);return origin.add(c*local.x-s*local.z,local.y,s*local.x+c*local.z);}
    public Vec3 local(Vec3 world){Vec3 d=world.subtract(origin);double a=Math.toRadians(yaw),c=Math.cos(a),s=Math.sin(a);return new Vec3(c*d.x+s*d.z,d.y,-s*d.x+c*d.z);}
    static double clamp(double x,double lo,double hi){return Math.max(lo,Math.min(hi,x));}
    static double lerp(double a,double b,double t){return a+(b-a)*t;}
    public Vec3 fan(Vec3 p,float tick){
        // Keep the five original charge poses; expand the visible travel after release to 18 blocks.
        double u=clamp((tick-17)/2.0,0,1),stretch=1+.9*u;
        double x=.27+(p.x-.27)*stretch,z=2.2+(p.z-2.2)*stretch;
        if(p.z<1.8)return p;
        double horizontal=Math.hypot(x,z);if(horizontal>18){x*=18/horizontal;z*=18/horizontal;}
        double slope=clamp((aim.y+1.12-2.30)/Math.max(1.0,aim.z-2.2),-1.25,1.25);
        return new Vec3(x,p.y+slope*Math.max(0,z-2.2)*u,z);
    }
    public Vec3 crystal(Vec3 p,int i){
        double endZ=i==1?7.2:6.8,endX=(i-1)*1.15;
        double startZ=i==1?1.34:.92;
        double u=clamp((p.z-startZ)/(endZ-startZ),0,1);
        return p.add((aim.x-endX)*u,(aim.y+1.15-1.15)*u,(aim.z-endZ)*u);
    }
    private Vec3 root(Vec3 p,String name){
        if(name.contains("roots_staff")||name.contains("roots_plant")||name.contains("roots_palm"))return p;
        Vec3 delta=aim.subtract(new Vec3(.12,0,3.15));
        double t=(name.contains("roots_track")||name.contains("path_comet"))?clamp((p.z-.81)/(3.15-.81),0,1):1;
        return p.add(delta.scale(t));
    }
    private Vec3 silence(Vec3 p,String n){
        if(n.contains("casting")||n.contains("palm")||n.contains("staff")||n.contains("charge_shard"))return p;
        Vec3 delta=aim.subtract(new Vec3(0,0,4.6));
        return p.add(delta.scale(n.contains("spell_stream")?clamp(p.z/4.6,0,1):1));
    }
    public boolean needleNode(String n,int i){
        if(clip==11)return n.contains("needle_main_"+i+".")||n.contains("needle_trail_"+i+"_")||n.contains("needle_dust_"+i+"_");
        if(clip==17)return n.contains("eternal_c"+i+"_")&&(n.contains("needle_main")||n.contains("needle_tail")||n.contains("needle_core")||n.contains("trail_splinter"));
        return false;
    }
    public boolean hide(String n){
        if(clip==11){for(int i=0;i<5;i++)if(((spent|launched)&(1<<i))!=0&&needleNode(n,i))return true;}
        if(clip==17){for(int i=0;i<3;i++)if(((spent|launched)&(1<<(5+i)))!=0&&(needleNode(n,i)||(n.contains("eternal_c"+i+"_")&&(n.contains("hit_halo")||n.contains("hit_shard")||n.contains("hit_star")))))return true;}
        return false;
    }
    public void retarget(String n,float tick,float[] m){
        Vec3 p=new Vec3(m[3],m[7],m[11]),v=p;
        if(clip==11&&(n.contains("needle_main_")||n.contains("needle_trail_")||n.contains("needle_dust_")||n.contains("needle_ground_frost")||n.contains("needle_release_streak")))v=fan(p,tick);
        else if(clip==12&&n.contains(".roots_"))v=root(p,n);
        else if(clip==16&&n.contains(".silence_"))v=silence(p,n);
        else if(clip==17){for(int i=0;i<3;i++)if(n.contains("eternal_c"+i+"_")){
            if(n.contains("target_reticle")||n.contains("hit_halo")||n.contains("hit_shard")||n.contains("hit_star")){
                double x=(i-1)*1.15,z=i==1?7.2:6.8;v=p.add(aim.x-x,aim.y,aim.z-z);
            }else if(n.contains("needle")||n.contains("trail_splinter")||n.contains("aim_dash"))v=crystal(p,i);
            break;
        }}
        m[3]=(float)v.x;m[7]=(float)v.y;m[11]=(float)v.z;
    }
}
