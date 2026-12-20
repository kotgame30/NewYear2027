package fw.theatre;

import java.io.*;
import java.util.*;

/** Shared transform tables. Model axes: +Y up, +Z front. One unit = one block.
 * Server-side collision and client interpolation both sample the original clip clock.
 * No GL or Minecraft client references on the common path. */
final class SnowRig {
    private static final String PATH="/assets/frosttheatre/decor/stage.rig";
    static final Map<String,SnowRig> ALL=load();
    final String id, code;
    final float width,height,depth;
    final Bone[] bones;
    final Map<String,Clip> clips;
    final float[] rest;
    final double extent;

    record Bone(String name,Box[] boxes){}
    record Box(float x0,float y0,float z0,float x1,float y1,float z1,int tile,int rawMask){
        int mask(){return rawMask&63;}
        boolean solid(){return (rawMask&64)!=0;}
    }
    record Clip(String name,float ticks,boolean repeats,int intervals,float[][] frames) {
        double index(double elapsed){
            if(elapsed<=0)return 0;
            return (repeats ? elapsed%ticks : Math.min(elapsed,ticks)) * intervals / ticks;
        }
        float[] sample(double elapsed,float[] scratch) {
            double index=index(elapsed);
            int i=(int)index;
            if(i>=intervals)return frames[intervals];
            float[] a=frames[i];
            if(index==i)return a;
            float w=(float)(index-i);
            float[] b=frames[i+1];
            for(int j=0;j<a.length;j++)scratch[j]=a[j]+(b[j]-a[j])*w;
            return scratch;
        }
    }

    private SnowRig(DataInputStream in) throws IOException {
        id=in.readUTF(); code=id.substring(0,5);
        width=in.readFloat(); height=in.readFloat(); depth=in.readFloat();
        bones=new Bone[in.readUnsignedShort()];
        rest=new float[12*bones.length];
        for(int i=0;i<bones.length;i++){
            int t=i*12;
            rest[t]=rest[t+5]=rest[t+10]=1;
            String name=in.readUTF();
            Box[] boxes=new Box[in.readUnsignedShort()];
            for(int j=0;j<boxes.length;j++)
                boxes[j]=new Box(in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),in.readFloat(),
                        in.readUnsignedByte(),in.readUnsignedByte());
            bones[i]=new Bone(name,boxes);
        }
        Map<String,Clip> map=new LinkedHashMap<>();
        float travel=0;
        for(int i=in.readUnsignedShort();i>0;i--){
            String name=in.readUTF();
            float ticks=in.readFloat();
            boolean repeats=in.readBoolean();
            int intervals=in.readUnsignedShort();
            float[][] frames=new float[intervals+1][rest.length];
            for(float[] row:frames)for(int j=0;j<row.length;j++){
                row[j]=in.readFloat();
                if(j%4==3)travel=Math.max(travel,Math.abs(row[j]));
            }
            if(map.put(name,new Clip(name,ticks,repeats,intervals,frames))!=null)
                throw new IOException("Duplicate "+id+" / "+name);
        }
        clips=Collections.unmodifiableMap(map);
        extent=travel+Math.hypot(width,depth)*.5+height*.2+.2;
    }

    static SnowRig find(String id) {
        if(id==null||id.length()<5)return null;
        SnowRig rig=ALL.get(id.substring(0,5));
        return rig!=null && (id.length()==5||rig.id.equals(id)) ? rig : null;
    }
    int bone(String name) {
        for(int i=0;i<bones.length;i++)if(bones[i].name.equals(name))return i;
        throw new IllegalArgumentException(id+" missing "+name);
    }
    private static Map<String,SnowRig> load(){
        Map<String,SnowRig> data=new LinkedHashMap<>();
        try(var in=new DataInputStream(new BufferedInputStream(Objects.requireNonNull(SnowRig.class.getResourceAsStream(PATH),PATH)))){
            if(in.readInt()!=0x46575331)throw new IOException("Bad stage file");
            for(int n=in.readUnsignedShort();n>0;n--){
                SnowRig rig=new SnowRig(in);
                if(data.put(rig.code,rig)!=null)throw new IOException("Duplicate "+rig.code);
            }
            if(in.read()!=-1||data.size()!=36||data.values().stream().mapToInt(a->a.clips.size()).sum()!=57)
                throw new IOException("Incomplete theatre decor");
        }catch(IOException failure){throw new UncheckedIOException(failure);}
        return Collections.unmodifiableMap(data);
    }
    // Only selected miniatures loop. Large mechanisms move explicitly from puzzle signals.
    String motion(){
        return switch(code){
            case "00_01","00_03","00_05","01_03","02_04","03_01","03_05","05_02" -> "idle_sway";
            case "01_05" -> "wind";
            case "04_04" -> "reel_in";
            default -> "";
        };
    }
}
