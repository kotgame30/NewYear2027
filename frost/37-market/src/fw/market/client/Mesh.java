package fw.market.client;

/** Metric, right handed model space. Reuse the transform stack and scratch buffers for each draw. */
public final class Mesh {
    public interface Surface {void face(double[] xyz,int argb,boolean emissive);}
    private final Surface surface;
    private double[] mat;
    // Columns 12..14 hold the optional eye in each primitive's local frame.
    // Only closed opaque solids may discard their hidden faces. Keep glass,
    // the portrait and turntable draws double sided and independent of the camera.
    private final double[][] frames=new double[48][15];
    private final double[] xyz=new double[12];
    private int depth;
    private boolean lit,view,wet,engine;
    public Mesh(Surface target){
        surface=target;mat=frames[0];mat[0]=mat[5]=mat[10]=1;
    }
    void eye(double x,double y,double z){
        view=true;
        mat[12]=x;mat[13]=y;mat[14]=z;
    }
    void carView(double x,double y,double z,boolean wet,boolean engine){
        eye(x,y,z);this.wet=wet;this.engine=engine;
    }
    private int localSeat=-1;
    void seat(int slot){localSeat=slot;}
    boolean atSeat(int slot){return localSeat==slot;}
    void endView(){view=wet=engine=lit=false;localSeat=-1;}
    // Let an active cycle finish even under an overhang or after parking.
    // The animation is sampled from the game clock, not the frame count.
    private double sweepStart=Double.NEGATIVE_INFINITY;
    double wipe(double tick){
        double age=tick-sweepStart;
        if(age<0||age>=33){
            if(!wet||!engine){sweepStart=Double.NEGATIVE_INFINITY;return 0;}
            sweepStart=tick;age=0;
        }
        return age>=24?0:38*(1-Math.cos(Math.PI*age/12));
    }
    boolean engine(){return engine;}
    boolean near(double metres){
        double dy=mat[13]-1;
        return !view||mat[12]*mat[12]+dy*dy+mat[14]*mat[14]<metres*metres;
    }
    boolean outsideWheel(){return !view||mat[14]>.075;}
    public void push(){double[] parent=mat;mat=frames[++depth];System.arraycopy(parent,0,mat,0,view?15:12);}
    public void pop(){mat=frames[--depth];}
    public void glow(boolean on){lit=on;}
    public void move(double x,double y,double z){
        if(view){mat[12]-=x;mat[13]-=y;mat[14]-=z;}
        for(int i=0;i<12;i+=4)mat[i+3]+=mat[i]*x+mat[i+1]*y+mat[i+2]*z;
    }
    public void scale(double x,double y,double z){
        if(view){mat[12]/=x;mat[13]/=y;mat[14]/=z;}
        for(int i=0;i<12;i+=4){mat[i]*=x;mat[i+1]*=y;mat[i+2]*=z;}
    }
    private void rotate(double a,int p,int q){
        if(a==0)return;
        double c=Math.cos(Math.toRadians(a)),s=Math.sin(Math.toRadians(a));
        if(view){
            double x=mat[p+12],y=mat[q+12];
            mat[p+12]=c*x+s*y;mat[q+12]=c*y-s*x;
        }
        for(int i=0;i<12;i+=4){
            double x=mat[p+i],y=mat[q+i];mat[p+i]=c*x+s*y;mat[q+i]=c*y-s*x;
        }
    }
    public void rx(double d){rotate(d,1,2);}
    public void ry(double d){rotate(d,2,0);}
    public void rz(double d){rotate(d,0,1);}
    private void vertex(int off,double x,double y,double z){
        for(int i=0;i<12;i+=4)xyz[off++]=mat[i]*x+mat[i+1]*y+mat[i+2]*z+mat[i+3];
    }
    public void quad(double x,double y,double z,double X,double Y,double Z,double a,double b,double c,double u,double v,double w,int color){
        vertex(0,x,y,z);vertex(3,X,Y,Z);vertex(6,a,b,c);vertex(9,u,v,w);
        surface.face(xyz,(color>>>24)==0?color|0xff000000:color,lit);
    }
    public void box(double a,double b,double c,double width,double height,double depth,int color){
        double x=a-width*.5,y=b-height*.5,z=c-depth*.5,X=x+width,Y=y+height,Z=z+depth;
        double u=mat[12],v=mat[13],w=mat[14];
        int alpha=color>>>24;
        boolean both=!view||alpha!=0&&alpha!=255||(u>x&&u<X&&v>y&&v<Y&&w>z&&w<Z);
        if(both||w>=Z)quad(x,y,Z,X,y,Z,X,Y,Z,x,Y,Z,color);
        if(both||w<=z)quad(X,y,z,x,y,z,x,Y,z,X,Y,z,color);
        if(both||v>=Y)quad(x,Y,Z,X,Y,Z,X,Y,z,x,Y,z,color);
        if(both||v<=y)quad(x,y,z,X,y,z,X,y,Z,x,y,Z,color);
        if(both||u>=X)quad(X,y,Z,X,y,z,X,Y,z,X,Y,Z,color);
        if(both||u<=x)quad(x,y,z,x,y,Z,x,Y,Z,x,Y,z,color);
    }
    private static final double[][] CIRCLE=new double[17][];
    static {
        for(int n=3;n<CIRCLE.length;n++){
            var unit=CIRCLE[n]=new double[n*2];
            for(int i=0;i<n;i++){
                double t=(i+1)*2*Math.PI/n;
                unit[2*i]=Math.cos(t);unit[2*i+1]=Math.sin(t);
            }
        }
    }
    public void cyl(double cx,double cy,double cz,double r,double length,int n,int color){
        double front=cz+length*.5,back=cz-length*.5,x=cx+r,y=cy;
        var unit=n>=3&&n<CIRCLE.length?CIRCLE[n]:null;
        int alpha=color>>>24;
        boolean both=!view||alpha!=0&&alpha!=255||(mat[14]>back&&mat[14]<front&&
            Math.abs(mat[12]-cx)<r&&Math.abs(mat[13]-cy)<r);
        for(int i=1;i<=n;i++){
            double u=cx+r*(unit==null?Math.cos(i*2*Math.PI/n):unit[2*i-2]);
            double v=cy+r*(unit==null?Math.sin(i*2*Math.PI/n):unit[2*i-1]);
            if(both||(v-y)*(mat[12]-x)>=(u-x)*(mat[13]-y))quad(x,y,front,x,y,back,u,v,back,u,v,front,color);
            if(both||mat[14]>=front)quad(cx,cy,front,x,y,front,u,v,front,u,v,front,color);
            if(both||mat[14]<=back)quad(cx,cy,back,u,v,back,x,y,back,x,y,back,color);
            x=u;y=v;
        }
    }
}
