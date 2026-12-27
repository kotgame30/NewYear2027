package fw.witchvisual;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;
import net.minecraft.world.phys.Vec3;

/** Read only original authored projectile centers from FWC1 data. No renderer classes on a dedicated server. */
public final class WitchHitTracks {
    private static final Map<String,Map<String,Vec3[]>> CACHE=new HashMap<>();
    private static Map<String,Vec3[]> load(int clip,int phase)throws IOException {
        String key=(clip==11?"11_needle_fan":"17_crystals_of_eternal_frost")+"_p"+phase;
        Map<String,Vec3[]> out=CACHE.get(key);if(out!=null)return out;
        out=new HashMap<>();
        InputStream input=WitchTracks.open(key+".bin.gz");
        try(DataInputStream s=new DataInputStream(new BufferedInputStream(new GZIPInputStream(input),65536))){
            if(s.readInt()!=0x46574331)throw new IOException("Invalid animation");
            s.readUTF();s.readInt();int t=s.readInt(),frames=s.readInt(),n=s.readInt();
            if(t<1||frames!=t+1||n<1||n>50000)throw new IOException("Invalid clip counts");
            for(int i=0;i<n;i++){String name=s.readUTF();s.readInt();int morph=s.readInt();
                boolean selected=clip==11?name.matches("P[12]\\.needle_main_[0-4]\\.geo"):name.matches("P2\\.eternal_c[012]_needle_main\\.geo");
                if(selected){Vec3[] values=new Vec3[frames];for(int f=0;f<frames;f++){float x=0,y=0,z=0;for(int a=0;a<12;a++){float v=s.readFloat();if(a==3)x=v;if(a==7)y=v;if(a==11)z=v;}values[f]=new Vec3(x,y,z);}out.put(name,values);}
                else s.skipNBytes((long)frames*12*4);
                s.skipNBytes((long)frames*morph*4);
            }
        }
        if(out.size()!=(clip==11?5:3))throw new IOException("Incomplete projectile tracks "+key);
        CACHE.put(key,out);return out;
    }
    public static synchronized Vec3 sample(int clip,int phase,int index,int t) throws IOException {
        String name=clip==11?"P"+phase+".needle_main_"+index+".geo":"P2.eternal_c"+index+"_needle_main.geo";
        Vec3[] points=load(clip,phase).get(name);
        return points[Math.max(0,Math.min(points.length-1,t))];
    }
}
