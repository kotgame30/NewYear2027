package fw.theatre;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/** Baked floor marks. Slot order is part of the save schema, independent of living entities. */
record CastTable(String key, int east, int floor, int north, int rx, int rz, List<Mark> marks) {
    record Mark(RoomPlan.Type type,int delay,double x,double z) {}
    // Clearing the performers at a control must never solve that control.
    static String clearKey(String key){return switch(key){case "jump","guard" -> key; default -> "cast."+key;};}
    static String slotKey(String key,int size,int slot){
        return size==1?clearKey(key):clearKey(key)+".mob"+slot;
    }
    boolean[] restored(Predicate<String> done){
        boolean[] dead=new boolean[marks.size()];
        boolean clear=done.test(clearKey(key));
        for(int i=0;i<dead.length;i++)dead[i]=clear||done.test(slotKey(key,dead.length,i));
        return dead;
    }
    String hintKey(){
        if(key.equals("jump"))return "jumper";
        if(key.equals("guard"))return "guard";
        boolean prompt=false,thread=false;
        for(var mark:marks)switch(mark.type()){
            case CURTAIN -> {return "curtain";}
            case PROMPT -> prompt=true;
            case THREAD -> thread=true;
            default -> {}
        }
        return prompt?(thread?"duet":"prompt"):thread?"thread":"rag";
    }
    static String lock(String control){
        return switch(control){
            case "mask0","mask1","mask2" -> "masks";
            case "light1" -> "light1";
            case "light2" -> "light2";
            case "rest" -> "rest";
            default -> null;
        };
    }
    static List<CastTable> load() {
        var entries=new ArrayList<CastTable>();
        Set<String> ids=new HashSet<>();
        try(var stream=CastTable.class.getResourceAsStream("/casting.tsv")){
            if(stream==null)throw new IOException("Missing theatre cast marks");
            try(var in=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
                for(String line;(line=in.readLine())!=null;){
                    String[] f=line.split("\t",-1);
                    String key=f[0];
                    if(!key.matches("[a-z][a-z0-9]*") || !ids.add(key) ||
                            Set.of("step","stage","out","box").contains(key))throw new IOException("Invalid encounter "+key);
                    int rx=Integer.parseInt(f[4]),rz=Integer.parseInt(f[5]);
                    if(f.length<7 || f.length>13)throw new IOException("Invalid room size "+key);
                    var marks=new ArrayList<Mark>();
                    for(int i=6;i<f.length;i++) {
                        String[] p=f[i].split(",",-1);
                        if(p.length!=4)throw new IOException("Invalid mark "+key);
                        var mark=new Mark(RoomPlan.Type.valueOf(p[0]),Integer.parseInt(p[1]),
                                .5*Integer.parseInt(p[2]),.5*Integer.parseInt(p[3]));
                        if(mark.delay()<0 || mark.delay()>60 || Math.abs(mark.x())>=rx || Math.abs(mark.z())>=rz ||
                                mark.type().elite()!=(f.length==7) ||
                                (mark.type()==RoomPlan.Type.JUMPER)!=key.equals("jump") ||
                                (mark.type()==RoomPlan.Type.GUARD)!=key.equals("guard"))
                            throw new IOException("Invalid cast "+key);
                        for(var prev:marks)if(Math.hypot(prev.x()-mark.x(),prev.z()-mark.z())<1.6)
                            throw new IOException("Overlapping actor marks "+key);
                        marks.add(mark);
                    }
                    entries.add(new CastTable(key,Integer.parseInt(f[1]),Integer.parseInt(f[2]),Integer.parseInt(f[3]),rx,rz,List.copyOf(marks)));
                }
            }
            if(entries.size()!=65)throw new IOException("Incomplete theatre cast");
            return List.copyOf(entries);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
}
