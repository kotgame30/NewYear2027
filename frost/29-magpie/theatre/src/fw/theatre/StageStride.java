package fw.theatre;

import java.io.*;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/** Read-only run cycles. Kept off the server and separate from hit keys,
 * knot placement and existing rig files. One lazy allocation for all clients' actors. */
final class StageStride {
    private static final StageStride[] ALL={new StageStride(0),new StageStride(1),new StageStride(2)};
    final float length,stance;
    final float[][] pose;

    private StageStride(int part){
        var rig=Rig.RIGS[part];
        try(var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(Objects.requireNonNull(
                Rig.class.getResourceAsStream("/assets/frosttheatre/walk/"+rig.slug+".stride.gz")))))){
            if(in.readInt()!=0x53545231)throw new IOException("Unknown stride format");
            length=in.readFloat();stance=in.readFloat();
            int rows=in.readUnsignedShort();
            if(rows<36||rows>320||in.readUnsignedShort()!=rig.name.length||length<1||length>4||stance<=0||stance>=.5)
                throw new IOException("Invalid stride for "+rig.slug);
            pose=new float[rows+1][rig.name.length*12];
            for(var key:pose)for(int j=0;j<key.length;j++)key[j]=in.readFloat();
            if(in.read()!=-1)throw new IOException("Long stride file");
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    static StageStride of(int part){return ALL[part];}
    static boolean active(int part,String clip){
        return part<2?"walk".equals(clip):"chase".equals(clip)||"beam".equals(clip);
    }
    double key(double metres){
        double cycles=metres/length;
        return (cycles-Math.floor(cycles))*(pose.length-1);
    }
}
