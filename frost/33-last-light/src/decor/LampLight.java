package fw.orangery;

import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import static fw.orangery.NorthAssets.*;

/** W11 light sources. Compute centres once from the luminous glass inside each frame.
 * Frame and bulb geometry, placement, source pixels and UV coordinates are read-only.
 */
final class LampLight {
    record Source(double x,double y,double z,float scale,boolean chandelier){}
    static boolean fixture(String name){
        return switch(name){
            case "workshop_lamp","oven_lamp","chandelier","nightpost","sconce","dome_lantern" -> true;
            default -> false;
        };
    }
    // Warm transmitted light instead of neutral fullbright on the emissive faces only.
    static int light(String name,int tile){
        if(!fixture(name))return 0xffffffff;
        return tile==30?0xfffffcf3:0xfffff8f2;
    }
    static List<Source> sources(Place p){
        var m=p.model();boolean chandelier=m.name().equals("chandelier");
        List<Source> result=new ArrayList<>(chandelier?5:1);
        Matrix4f frame=p.base(new Matrix4f(),p.x(),p.y(),p.z()),bone=new Matrix4f(),root=new Matrix4f();
        for(int j=0;j<m.parts().length;j++){
            pose(bone,m,null,-1,j);frame.mul(bone,root);
            float[] q=m.parts()[j].quads();
            // The W11 bank stores the six faces of a cuboid as twelve consecutive triangles.
            Vector3f lo=new Vector3f(Float.POSITIVE_INFINITY),hi=new Vector3f(Float.NEGATIVE_INFINITY),tmp=new Vector3f();
            int faces=0;
            for(int i=0;i<q.length;i+=STRIDE){
                if(q[i+3]!=1)continue;
                for(int k=i+4;k<i+STRIDE;k+=5){
                    tmp.set(q[k],q[k+1],q[k+2]);
                    lo.min(tmp);hi.max(tmp);
                }
                if(++faces==12){
                    root.transformPosition(tmp.set(lo).add(hi).mul(.5f));
                    result.add(new Source(p.x()+tmp.x,p.y()+tmp.y,p.z()+tmp.z,p.scale(),chandelier));
                    faces=0;lo.set(Float.POSITIVE_INFINITY);hi.set(Float.NEGATIVE_INFINITY);
                }
            }
        }
        return result;
    }
}
