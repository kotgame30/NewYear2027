package privateatlas;

import java.io.*;
import java.security.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import static privateatlas.Folio.*;
import static privateatlas.Transfers.check;

/**
 * An observation has one address in the source book. No client-provided text is published.
 * Names, positions and text disambiguate a stale choice. A changed page must be reviewed again.
 */
record Observation(UUID owner,BlockPos cell,int x,int z,String title,String text) {
    private static final int CAP=PINS+PLANS*Survey.NOTES;
    static Observation pin(Pin p){return new Observation(p.id(),null,p.x(),p.z(),p.title(),p.ink().seen());}
    static Observation note(Survey plan,BlockPos at,Ink ink){return new Observation(plan.id,at,at.getX(),at.getZ(),plan.title,ink.seen());}

    static List<Observation> rows(Page page){
        var result=new ArrayList<Observation>();
        for(var p:page.pins.values())if(!p.ink().seen().isBlank())result.add(pin(p));
        for(var plan:page.plans.values())plan.notes.forEach((at,ink)->{
            if(!ink.seen().isBlank())result.add(note(plan,at,ink));
        });
        return result;
    }

    // Plans may arrive over multiple ticks. Index a stable ordering only on preview, never per frame.
    private static List<Observation> ordered(Page p){
        var rows=rows(p);
        rows.sort(Comparator.comparing(Observation::owner)
            .thenComparing(Observation::cell,Comparator.nullsFirst(BlockPos::compareTo)));
        return rows;
    }
    private static byte[] order(List<Observation> rows){
        try{
            var md=MessageDigest.getInstance("SHA-256");
            try(var out=new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(),md))){
                for(var row:rows){
                    out.writeLong(row.owner.getMostSignificantBits());
                    out.writeLong(row.owner.getLeastSignificantBits());
                    out.writeInt(row.x);out.writeInt(row.z);
                    out.writeBoolean(row.cell!=null);
                    if(row.cell!=null)out.writeLong(row.cell.asLong());
                    out.writeUTF(row.title);out.writeUTF(row.text);
                }
            }
            return md.digest();
        }catch(IOException|NoSuchAlgorithmException impossible){throw new IllegalStateException(impossible);}
    }
    // Even 256 pins and 16 full plans need only 176 bytes for the selection.
    static void select(CompoundTag request,Page source,Set<Observation> selected){
        if(selected.isEmpty())return;
        var rows=ordered(source);var mask=new BitSet();
        for(int i=0;i<rows.size();i++)if(selected.contains(rows.get(i)))mask.set(i);
        request.putByteArray("observations",mask.toByteArray());
        request.putByteArray("observationOrder",order(rows));
    }
    static Set<Observation> read(CompoundTag request,Page source){
        if(!request.contains("observations"))return Set.of();
        var bytes=request.getByteArray("observations");
        check(bytes.length<=(CAP+7)/8,"Слишком много наблюдений");
        var rows=ordered(source);var mask=BitSet.valueOf(bytes);
        check(mask.length()<=rows.size()&&Arrays.equals(request.getByteArray("observationOrder"),order(rows)),
            "Состав изменился. Проверь наблюдения ещё раз");
        var selected=new HashSet<Observation>();
        for(int i=mask.nextSetBit(0);i>=0;i=mask.nextSetBit(i+1))selected.add(rows.get(i));
        return selected;
    }
}
