package fw.ll;

import java.io.*;
import java.util.zip.GZIPInputStream;
import java.util.Locale;
import static java.lang.Math.*;

public class GlassMotion {
    static int keys,blends,clips;
    static float maxError,stretch;
    static float[] read(DataInputStream s)throws Exception{
        var v=new float[s.readInt()];
        for(int i=0;i<v.length;i++){v[i]=s.readFloat();assert Float.isFinite(v[i]);}
        return v;
    }
    static void validate(float[] dst,float[] current){
        assert dst.length==current.length;
        for(int i=0;i<dst.length;i+=12){
            float scale=current[i+4];
            for(int j=0;j<3;j++){
                for(int k=j;k<3;k++){
                    float a=0;
                    for(int t=i;t<=i+8;t+=4)a+=dst[t+j]*dst[t+k];
                    float diff=abs(a/(scale*scale)-(j==k?1:0));
                    assert diff<.00001f:diff;
                    stretch=max(diff,stretch);
                }
            }
            blends++;
        }
    }
    public static void main(String[] args)throws Exception{
        for(int kind:new int[]{0,1,2,4,5}){
            try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(
                 GlassMotion.class.getResourceAsStream("/assets/fwnocturne/"+kind+".bin"))))){
                int bones=in.readInt(),size=bones*12;
                for(int i=0;i<bones;i++){in.readUTF();read(in);}
                float[] pose=new float[size],prev=new float[size],cur=new float[size];
                boolean got=false;
                for(int j=in.readInt();j>0;j--){
                    String name=in.readUTF();int n=in.readInt();
                    float[] track=read(in),baseline=track.clone();
                    read(in);
                    assert track.length==n*size;
                    RigidPose.encode(track);clips++;
                    for(int frame=0;frame<n;frame++){
                        int a=frame*size,b=min(frame+1,n-1)*size;
                        RigidPose.sample(track,a,b,0,prev,1,cur,pose);
                        for(int t=0;t<size;t++){
                            float error=abs(pose[t]-baseline[a+t]);
                            maxError=max(maxError,error);
                            assert error<.000015f:kind+" "+name+" "+frame+" err="+error;
                        }
                        keys+=bones;
                        for(float t:new float[]{.25f,.5f,.75f}){
                            RigidPose.sample(track,a,b,t,prev,1,cur,pose);validate(pose,cur);
                            if(got){RigidPose.sample(track,a,b,t,prev,t,cur,pose);validate(pose,cur);}
                        }
                    }
                    System.arraycopy(cur,0,prev,0,size);got=true;
                }
                assert in.read()==-1;
            }
        }
        System.out.printf(Locale.US,"PASS %d clips, %d bone keys, %d interpolations, max key error %.9f, max scale error %.9f%n",clips,keys,blends,maxError,stretch);
    }
}
