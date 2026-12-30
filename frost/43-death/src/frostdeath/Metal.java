package frostdeath;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import static java.lang.Math.*;

/** Small baked model vocabulary for the three-dimensional shop, in metres.
 * The only texture atlas belongs to the project. Paint, denim, steel and wood
 * occupy separate strips. No image, skeleton, or mesh from another mod. */
final class Metal {
    static final int MATTE=0, CLOTH=1, PAINT=2, WOOD=3, RUBBER=4, STEEL=5, SHINE=6, LAMP=7;
    static final int SKIN=8, HAIR=9, GLASS=10, SATIN=11, LEATHER=12, TILE=13, DUST=14, BLACK=15;
    static final int ENAMEL=16,POLISH=17,WINDSCREEN=18;
    record Side(float[] v,int color,int material,float x,float y,float z,float plane,boolean both){}
    // Bounds are baked once in model space. Keep neighbouring faces together in
    // drawing order so the culler cannot change the order of the glass pass.
    record Batch(int from,int to,float x,float y,float z,float x1,float y1,float z1){
        boolean visible(org.joml.FrustumIntersection clip){return clip.testAab(x,y,z,x1,y1,z1);}
    }
    private final Side[] faces;
    private final Batch[] groups;
    private final Batch body;
    final boolean coated;
    Side[] faces(){return faces;}
    Batch[] groups(){return groups;}
    Batch body(){return body;}
    private Metal(ArrayList<Side> sides){
        faces=sides.toArray(Side[]::new);
        coated=sides.stream().anyMatch(side->side.material()>=ENAMEL);
        body=enclose(0,faces.length);
        if(faces.length<=72){groups=new Batch[]{body};return;}
        int step=42;
        groups=new Batch[(faces.length+step-1)/step];
        for(int i=0;i<groups.length;i++)groups[i]=enclose(i*step,min((i+1)*step,faces.length));
    }
    private Batch enclose(int from,int to){
        if(from==to)return new Batch(from,to,0,0,0,0,0,0);
        float x=Float.MAX_VALUE,y=x,z=x,u=-x,v=-x,w=-x;
        for(int i=from;i<to;i++){
            float[] a=faces[i].v();
            for(int j=0;j<a.length;j+=5){
                x=min(x,a[j]);y=min(y,a[j+1]);z=min(z,a[j+2]);
                u=max(u,a[j]);v=max(v,a[j+1]);w=max(w,a[j+2]);
            }
        }
        float e=.018f;
        return new Batch(from,to,x-e,y-e,z-e,u+e,v+e,w+e);
    }
    static Metal cast(Consumer<Forge> drawing){
        var forge=new Forge();drawing.accept(forge);
        if(!forge.stack.isEmpty())throw new IllegalStateException("Unbalanced geometry");
        return new Metal(forge.faces);
    }
    static int light(int rgb,double amount){
        return rgb&0xff000000|Math.min(255,(int)((rgb>>16&255)*amount))<<16|
            Math.min(255,(int)((rgb>>8&255)*amount))<<8|Math.min(255,(int)((rgb&255)*amount));
    }
    static final class Forge {
        final ArrayList<Side> faces=new ArrayList<>();
        private record Frame(Matrix4f m,int mat){}
        private final Deque<Frame> stack=new ArrayDeque<>();
        private Matrix4f frame=new Matrix4f();
        private int mat;
        Forge at(double x,double y,double z){frame.translate((float)x,(float)y,(float)z);return this;}
        Forge x(double a){frame.rotateX((float)toRadians(a));return this;}
        Forge y(double a){frame.rotateY((float)toRadians(a));return this;}
        Forge z(double a){frame.rotateZ((float)toRadians(a));return this;}
        Forge scale(double x,double y,double z){frame.scale((float)x,(float)y,(float)z);return this;}
        Forge save(){stack.push(new Frame(new Matrix4f(frame),mat));return this;}
        Forge back(){var v=stack.pop();frame=v.m;mat=v.mat;return this;}
        Forge mat(int material){mat=material;return this;}
        private Vec3 v(double x,double y,double z){
            var v=frame.transformPosition((float)x,(float)y,(float)z,new Vector3f());
            return new Vec3(v.x,v.y,v.z);
        }
        void panel(int color,double... coords){
            if(coords.length!=12)throw new IllegalArgumentException("Need four vertices");
            face(color,v(coords[0],coords[1],coords[2]),v(coords[3],coords[4],coords[5]),
                v(coords[6],coords[7],coords[8]),v(coords[9],coords[10],coords[11]),true);
        }
        private void face(int color,Vec3 a,Vec3 b,Vec3 c,Vec3 d,boolean both){
            Vec3 edge=b.subtract(a),span=d.subtract(a),raw=edge.cross(c.subtract(a));
            double len=raw.length();if(len<1e-10)return;
            var n=raw.scale(1./len);
            int k=switch(mat){case ENAMEL->PAINT;case POLISH->STEEL;case WINDSCREEN->GLASS;default->mat;};
            double width=max(.012,min(.96,edge.length()*1.34)),height=max(.012,min(.96,span.length()*1.34));
            double u=(k%4+.02)/16.,v=(k/4+.02)/16.;
            double du=width*.0625,dv=height*.0625;
            float[] data={(float)a.x,(float)a.y,(float)a.z,(float)u,(float)(v+dv),
                          (float)b.x,(float)b.y,(float)b.z,(float)(u+du),(float)(v+dv),
                          (float)c.x,(float)c.y,(float)c.z,(float)(u+du),(float)v,
                          (float)d.x,(float)d.y,(float)d.z,(float)u,(float)v};
            if((color>>>24)==0)color|=0xff000000;
            faces.add(new Side(data,color,mat,(float)n.x,(float)n.y,(float)n.z,(float)n.dot(a),both));
        }
        /** Hand-painted atlas plate, facing local +Z. One texel grid at any site orientation. */
        void plate(int left,int top,int width,int height,double x,double y,double z,double w,double h){
            double x0=x-w/2,x1=x+w/2,y0=y-h/2,y1=y+h/2;
            face(0xffffff,v(x0,y0,z),v(x1,y0,z),v(x1,y1,z),v(x0,y1,z),false);
            map(left,top,width,height);
        }
        /** Four vertices in bottom-left, bottom-right, top-right, top-left order.
         * Surface detail uses authored masks in the upper half of the same sheet. */
        void patch(int left,int top,int width,int height,int tint,double... coords){
            int before=faces.size();panel(tint,coords);
            if(faces.size()!=before)map(left,top,width,height);
        }
        private void map(int left,int top,int width,int height){
            float[] a=faces.getLast().v();
            for(int i=0;i<4;i++){
                a[i*5+3]=(left+(i==1||i==2?width-.23f:.23f))/512;
                a[i*5+4]=(top+(i<2?height-.23f:.23f))/512;
            }
        }
        void box(int color,double x,double y,double z,double w,double h,double d){
            if(w<=0||h<=0||d<=0)return;
            double l=x-w*.5,r=x+w*.5,b=y-h*.5,t=y+h*.5,f=z+d*.5,k=z-d*.5;
            var a=v(l,b,k);var c=v(l,b,f);var e=v(r,b,f);var g=v(r,b,k);
            var j=v(l,t,k);var m=v(l,t,f);var o=v(r,t,f);var p=v(r,t,k);
            face(color,a,c,m,j,false);face(color,c,e,o,m,false);
            face(color,e,g,p,o,false);face(color,g,a,j,p,false);
            face(color,j,m,o,p,false);face(color,g,e,c,a,false);
        }
        void cap(int color,Vec3[] ring,boolean top){
            int n=ring.length;
            for(int i=1;i<n-1;i+=2){
                int j=min(n-1,i+2);
                // Triangular last face uses a repeated fourth vertex.
                if(top)face(color,ring[0],ring[i],ring[i+1],ring[j],false);
                else face(color,ring[i+1],ring[i],ring[0],ring[j],false);
            }
        }
        void bridge(int color,Vec3[] under,Vec3[] over){
            for(int i=0;i<under.length;i++){
                int next=(i+1)%under.length;
                face(color,under[i],under[next],over[next],over[i],false);
            }
        }
        Vec3[] edge(double x,double y,double z,double width,double depth,double chamfer){
            double w=width*.5,d=depth*.5,r=max(.00001,min(min(w,d)*.98,chamfer));
            return new Vec3[]{v(x-w,y,z-d+r),v(x-w,y,z+d-r),v(x-w+r,y,z+d),v(x+w-r,y,z+d),
                v(x+w,y,z+d-r),v(x+w,y,z-d+r),v(x+w-r,y,z-d),v(x-w+r,y,z-d)};
        }
        void bevel(int color,double x,double y,double z,double wide,double tall,double deep,double edge){
            var a=edge(x,y-tall/2,z,wide,deep,edge);
            var b=edge(x,y+tall/2,z,wide,deep,edge);
            cap(color,a,false);bridge(color,a,b);cap(color,b,true);
        }
        /** One horizontal level per group, y, full width, full depth, centre z, bevel. */
        void shape(int color,double... levels){
            if(levels.length%5!=0)throw new IllegalArgumentException("Bad levels");
            Vec3[] old=null;
            for(int i=0;i<levels.length;i+=5){
                var row=edge(0,levels[i],levels[i+3],levels[i+1],levels[i+2],levels[i+4]);
                if(i==0)cap(color,row,false);else bridge(color,old,row);
                old=row;
            }
            cap(color,old,true);
        }
        /** Rings run along +Y. y, X radius, Z radius, centre Z per group. */
        void rings(int color,int n,double power,double... levels){
            if(levels.length%4!=0||n<4)throw new IllegalArgumentException("Bad profile");
            Vec3[] old=null;
            for(int i=0;i<levels.length;i+=4){
                var row=new Vec3[n];
                for(int j=0;j<n;j++){
                    double a=(j+.5)*2*PI/n,s=sin(a),c=cos(a);
                    row[j]=v(levels[i+1]*copySign(pow(abs(s),power),s),levels[i],
                        levels[i+3]+levels[i+2]*copySign(pow(abs(c),power),c));
                }
                if(i==0)cap(color,row,false);else bridge(color,old,row);
                old=row;
            }
            cap(color,old,true);
        }
        void disk(int color,double x,double y,double z,double radius,double depth,int n){
            save().at(x,y,z);rings(color,n,1,-depth/2,radius,radius,0,depth/2,radius,radius,0);back();
        }
        void circle(int color,double x,double y,double z,double radius,double depth,int n){
            save().at(x,y,z).x(90);disk(color,0,0,0,radius,depth,n);back();
        }
        void bar(int color,double x,double y,double z,double x2,double y2,double z2,double w,double d){
            double a=x2-x,b=y2-y,c=z2-z,len=sqrt(a*a+b*b+c*c);if(len<1e-5)return;
            save().at(x,y,z);
            frame.rotate(new Quaternionf().rotationTo(0,1,0,(float)a,(float)b,(float)c));
            box(color,0,len/2,0,w,len,d);back();
        }
        void link(int color,Vec3 a,Vec3 b,double w){bar(color,a.x,a.y,a.z,b.x,b.y,b.z,w,w);}
    }
}
