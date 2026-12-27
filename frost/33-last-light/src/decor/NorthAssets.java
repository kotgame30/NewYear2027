package fw.orangery;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import org.joml.Matrix4f;

/** The binary reader and placement contract are independent of all game classes. */
final class NorthAssets {
    static final int STRIDE=24; // normal.xyz, emission, then 4 vertices of XYZuv
    static final String DATA="/assets/fwlastlightdecor/north.bin";
    record Part(String name,float[] quads) {}
    record Motion(String name,int samples,float[] frames) {}
    record Model(String name,Part[] parts,float[] rest,Map<String,Motion> clips,float[] bounds) {}
    record Place(String id,Model model,double x,double y,double z,float yaw,String flag,
                 Model alt,boolean hide,Motion motion,boolean repeat,float scale) {
        Matrix4f base(Matrix4f dst,double cx,double cy,double cz){
            return dst.translation((float)(x-cx),(float)(y-cy),(float)(z-cz))
                .rotateY((float)java.lang.Math.toRadians(-yaw)).scale(scale);
        }
        boolean moving(){return !flag.isEmpty()||motion!=null;}
        boolean active(int state){return state>0||(flag.isEmpty()&&repeat);}
        float sample(int state,double now){
            if(motion==null||!active(state))return -1;
            double n=java.lang.Math.max(0,now-(flag.isEmpty()?0:state))*3.0;
            return (float)(repeat?n%(motion.samples-1):java.lang.Math.min(motion.samples-1,n));
        }
        Model variant(int state,float frame){
            if(active(state)&&(motion==null||(!repeat&&frame>=motion.samples-1))){
                if(hide)return null;
                if(alt!=null)return alt;
            }
            return model;
        }
    }

    private static float[] floats(DataInputStream s,int n)throws IOException{
        float[] r=new float[n];
        for(int i=0;i<n;i++)r[i]=s.readFloat();
        return r;
    }
    static Map<String,Model> load() throws IOException{
        try(DataInputStream s=new DataInputStream(new BufferedInputStream(
                 Objects.requireNonNull(NorthAssets.class.getResourceAsStream(DATA),"missing north.bin")))){
            if(s.readInt()!=0x4e544831)throw new IOException("Invalid North version");
            int count=s.readInt();
            Map<String,Model> bank=new HashMap<>();
            for(int j=0;j<count;j++){
                String name=s.readUTF();
                Part[] parts=new Part[s.readInt()];
                for(int p=0;p<parts.length;p++)parts[p]=new Part(s.readUTF(),floats(s,s.readInt()*STRIDE));
                float[] rest=floats(s,12*parts.length);
                int clips=s.readInt();
                Map<String,Motion> animated=new HashMap<>();
                for(int i=0;i<clips;i++){
                    String code=s.readUTF();
                    int samples=s.readInt();
                    animated.put(code,new Motion(code,samples,floats(s,samples*rest.length)));
                }
                bank.put(name,new Model(name,parts,rest,Map.copyOf(animated),floats(s,6)));
            }
            if(s.read()!=-1||bank.size()!=count)throw new IOException("Bad North length");
            return Map.copyOf(bank);
        }
    }

    static List<String> placementLines() throws IOException{
        try(var r=new BufferedReader(new InputStreamReader(NorthAssets.class.getResourceAsStream("/assets/fwlastlightdecor/placements.csv"),java.nio.charset.StandardCharsets.UTF_8))){return r.lines().toList();}
    }
    static List<Place> read(Map<String,Model> bank)throws IOException{
        List<Place> result=new ArrayList<>();Set<String> ids=new HashSet<>();
        for(String line:placementLines()){
            line=line.replace("\ufeff","").strip();
            if(line.isEmpty()||line.startsWith("#"))continue;
            String[] f=line.split(",",-1);
            if(f.length<6||f.length>10)throw new IOException("placements.csv invalid column count at "+line);
            int size=f.length;
            f=Arrays.copyOf(f,10);
            for(int k=0;k<10;k++)f[k]=k<size?f[k].strip():"";
            if(f[0].equalsIgnoreCase("id")&&f[1].equalsIgnoreCase("model"))continue;
            Model m=bank.get(f[1].replace(".glb",""));
            boolean hide=f[7].equals("-"),loop=f[8].startsWith("loop:");
            String clip=loop?f[8].substring(5):f[8];
            Model alt=hide||f[7].isEmpty()?null:bank.get(f[7].replace(".glb",""));
            if(m==null||(!f[7].isEmpty()&&!hide&&alt==null)||(!clip.isEmpty()&&!m.clips.containsKey(clip)))
                throw new IOException("Unknown North model or clip in "+line);
            if(f[0].isEmpty()||!ids.add(f[0]))throw new IOException("Invalid placement ID "+f[0]);
            double x=Double.parseDouble(f[2]),y=Double.parseDouble(f[3]),z=Double.parseDouble(f[4]);
            // All 48 column shafts in W11 have a barrier directly underneath.
            // Centre the copper shoes on those blocks, clear of the exit lane.
            if(m.name().equals("colonnade")){
                x=Math.floor(x)+.5;z=Math.floor(z)+.5;
            }
            if((m.name().equals("winter_bed")||m.name().equals("d03_spruce"))&&y>=65&&y<66&&Math.hypot(x-2168.5,z+2831.5)<28){
                // Seat the four corner tubs in the masonry recesses.
                x+=Math.copySign(.345,x-2168.5);z+=Math.copySign(.345,z+2831.5);
            }
            if(m.name().equals("frost_tuft")&&y==65&&x==2203.5)x+=.91;
            float yaw=Float.parseFloat(f[5]),scale=f[9].isEmpty()?1:Float.parseFloat(f[9]);
            if(m.name().equals("winter_bed")&&y==65&&Math.hypot(x-2168.5,z+2831.5)<28)scale*=.853f;
            if(!Double.isFinite(x+y+z)||!Float.isFinite(yaw)||!(scale>0&&scale<=16))
                throw new IOException("Invalid transform in "+line);
            result.add(new Place(f[0],m,x,y,z,yaw,f[6],alt,hide,m.clips.get(clip),loop,scale));
        }
        return List.copyOf(result);
    }

    // Matrices already include all local-parent transforms including the shortcut latch.
    static void pose(Matrix4f dst,Model model,Motion clip,float frame,int part) {
        float[] a=model.rest;
        int from=part*12,to=from;
        float t=0;
        if(clip!=null&&frame>=0){
            a=clip.frames;
            from+=(int)frame*model.rest.length;
            to=(int)frame+1<clip.samples?from+model.rest.length:from;
            t=frame-(int)frame;
        }
        dst.set(lerp(a,from,to,0,t),lerp(a,from,to,4,t),lerp(a,from,to,8,t),0,
                lerp(a,from,to,1,t),lerp(a,from,to,5,t),lerp(a,from,to,9,t),0,
                lerp(a,from,to,2,t),lerp(a,from,to,6,t),lerp(a,from,to,10,t),0,
                lerp(a,from,to,3,t),lerp(a,from,to,7,t),lerp(a,from,to,11,t),1);
    }
    private static float lerp(float[] a,int i,int j,int k,float f){
        return a[i+k]+f*(a[j+k]-a[i+k]);
    }
}
