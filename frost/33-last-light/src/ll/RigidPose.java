package fw.ll;

/** Rigid transform tracks in the 12-float bank slots.
 * Encode once on load. Blend scale, translation and the shorter rotation separately.
 * The original FX and contact samples are separate arrays and are never resampled.
 */
final class RigidPose {
    private static float magnitude(float x){return (float)Math.sqrt(x);}
    // Layout in memory only: unit quaternion xyzw, uniform scale, translation xyz.
    static void encode(float[] track){
        for(int i=0;i<track.length;i+=12){
            float a=track[i],b=track[i+1],c=track[i+2];
            float d=track[i+4],e=track[i+5],f=track[i+6];
            float g=track[i+8],h=track[i+9],j=track[i+10];
            float scale=magnitude((a*a+b*b+c*c+d*d+e*e+f*f+g*g+h*h+j*j)/3);
            if(!(scale>1e-6f))throw new IllegalArgumentException("Invalid rigid mesh scale");
            float x,y,z,w;
            // Pick the best conditioned component at half turns. Normalize only once.
            if(a+e+j>0){w=scale+a+e+j;x=h-f;y=c-g;z=d-b;}
            else if(a>e&&a>j){w=h-f;x=scale+a-e-j;y=b+d;z=g+c;}
            else if(e>j){w=c-g;x=b+d;y=scale-a+e-j;z=f+h;}
            else{w=d-b;x=g+c;y=f+h;z=scale-a-e+j;}
            float r=1/magnitude(x*x+y*y+z*z+w*w);
            track[i+5]=track[i+3];track[i+6]=track[i+7];track[i+7]=track[i+11];
            track[i]=x*r;track[i+1]=y*r;track[i+2]=z*r;track[i+3]=w*r;track[i+4]=scale;
        }
    }
    static void mix(float[] first,int a,float[] next,int b,float t,float[] result,int dst){
        float x=first[a],y=first[a+1],z=first[a+2],w=first[a+3];
        float u=next[b],v=next[b+1],m=next[b+2],n=next[b+3];
        float s=x*u+y*v+z*m+w*n<0?-t:t;
        float back=1-t;
        x=back*x+s*u;y=back*y+s*v;z=back*z+s*m;w=back*w+s*n;
        float r=1/magnitude(x*x+y*y+z*z+w*w);
        result[dst]=x*r;result[dst+1]=y*r;result[dst+2]=z*r;result[dst+3]=w*r;
        for(int q=4;q<=7;q++)result[dst+q]=first[a+q]*back+next[b+q]*t;
    }
    static void decode(float[] packed,float[] pose,int k){
        float x=packed[k],y=packed[k+1],z=packed[k+2],w=packed[k+3],scale=packed[k+4];
        float s=2*scale;
        pose[k]=scale-s*(y*y+z*z);pose[k+1]=s*(x*y-z*w);pose[k+2]=s*(x*z+y*w);
        pose[k+4]=s*(x*y+z*w);pose[k+5]=scale-s*(x*x+z*z);pose[k+6]=s*(y*z-x*w);
        pose[k+8]=s*(x*z-y*w);pose[k+9]=s*(y*z+x*w);pose[k+10]=scale-s*(x*x+y*y);
        pose[k+3]=packed[k+5];pose[k+7]=packed[k+6];pose[k+11]=packed[k+7];
    }
    static void sample(float[] clip,int a,int b,float h,float[] previous,float w,float[] current,float[] pose){
        for(int j=0;j<pose.length;j+=12){
            mix(clip,a+j,clip,b+j,h,current,j);
            if(w<1)mix(previous,j,current,j,w,current,j);
            decode(current,pose,j);
        }
    }
}
