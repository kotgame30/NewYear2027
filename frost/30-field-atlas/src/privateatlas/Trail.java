package privateatlas;

import java.io.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import static privateatlas.Folio.*;
import static privateatlas.Transfers.check;

/** Immutable, ordered, three-dimensional walk. The edge belongs to its destination. */
final class Trail {
    static final int LIMIT=8192, SIGNS=32, STAGE=24;
    static final byte WALK=0, WATER=1, DROP=2, LEAP=3, CLIMB=4, UNKNOWN=5, BREAK=6;
    static final String[] LEGEND={"Заметка","Сундук","Опасность","Механизм","Проход","Босс","Выход"};
    static final int[] ICONS={9,5,2,27,4,28,25};
    record Sign(int type,String text){
        Sign{require(type>=0&&type<LEGEND.length&&clean(text,88));}
        String caption(){return text.isBlank()?LEGEND[type]:text;}
    }
    record Step(BlockPos pos,byte edge){
        Step{require(edge>=WALK&&edge<=BREAK&&position(pos.getX(),pos.getZ())&&pos.getY()>=-2048&&pos.getY()<2048);}
        boolean uncertain(){return edge!=WALK&&edge!=CLIMB;}
    }
    static final Trail EMPTY=new Trail(List.of(),Map.of());
    final List<Step> steps;
    final NavigableMap<Integer,Sign> signs;
    final List<Integer> gates;
    final int low,high;
    private byte[] bytes;
    Trail(List<Step> path,Map<Integer,Sign> signs){
        require(path.size()<=LIMIT&&signs.size()<=SIGNS);
        steps=List.copyOf(path);
        this.signs=Collections.unmodifiableNavigableMap(new TreeMap<>(signs));
        for(int k:signs.keySet())require(k>=0&&k<steps.size());
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
        var ends=new ArrayList<Integer>();
        for(int i=0;i<size();i++){
            var p=point(i);min=Math.min(min,p.getY());max=Math.max(max,p.getY());
            if(i==0||i==last()||signs.containsKey(i)||i-ends.getLast()>=STAGE||
                steps.get(i).edge==BREAK||steps.get(i).uncertain()&&!steps.get(i-1).uncertain())ends.add(i);
        }
        gates=List.copyOf(ends);low=min;high=max;
    }
    int size(){return steps.size();}
    int last(){return size()-1;}
    BlockPos point(int i){return steps.get(i).pos;}
    String label(int i){
        var sign=signs.get(i);
        if(sign!=null)return sign.caption();
        if(i==0)return "Начало";
        if(i==last())return "Конец пути";
        return warning(steps.get(i).edge).isEmpty()?"По пути":warning(steps.get(i).edge);
    }
    static String warning(int edge){
        return switch(edge){
            case WATER -> "Вода";
            case DROP -> "Высокий уступ";
            case LEAP -> "Прыжок через разрыв";
            case CLIMB -> "Лестница";
            case UNKNOWN -> "Проверь проход";
            case BREAK -> "Путь между точками неизвестен";
            default -> "";
        };
    }
    Stop stop(int i){
        var p=point(i);var label=label(i);
        if(label.length()>80)label=label.substring(0,Character.isHighSurrogate(label.charAt(79))?79:80);
        return new Stop(p.getX(),p.getZ(),label);
    }
    Trail slice(int from,int to){
        if(from==0&&to==last())return this;
        require(from>=0&&from<=to&&to<size());
        var notes=new TreeMap<Integer,Sign>();
        signs.subMap(from,true,to,true).forEach((k,v)->notes.put(k-from,v));
        var parts=new ArrayList<>(steps.subList(from,to+1));
        parts.set(0,new Step(point(from),WALK));return new Trail(parts,notes);
    }
    Trail leg(int stage){
        return stage==gates.size()?EMPTY:slice(stage==0?0:gates.get(stage-1),gates.get(stage));
    }
    Trail withoutNotes(){return signs.isEmpty()?this:new Trail(steps,Map.of());}
    static boolean near(BlockPos a,BlockPos b){
        return Math.abs(a.getX()-b.getX())<=1&&Math.abs(a.getZ()-b.getZ())<=1&&Math.abs(a.getY()-b.getY())<=1;
    }
    // A neighbouring move fits into a byte. Fold consecutive identical moves.
    // A distant landing or a missing stretch uses an absolute block position.
    private int code(int i){
        var b=point(i);int kind=steps.get(i).edge;
        if(i==0||!near(point(i-1),b))return 192+kind;
        var a=point(i-1);
        return kind*27+(b.getX()-a.getX()+1)*9+(b.getY()-a.getY()+1)*3+b.getZ()-a.getZ()+1;
    }
    private byte[] encode(){
        if(bytes!=null)return bytes;
        try{
            var data=new ByteArrayOutputStream();var out=new DataOutputStream(data);
            for(int i=0;i<size();){
                int c=code(i);
                if(c>=192){out.writeByte(c);out.writeLong(point(i++).asLong());continue;}
                int n=1;while(n<255&&i+n<size()&&code(i+n)==c)n++;
                if(n>=4){out.writeByte(255);out.writeByte(n);out.writeByte(c);}
                else for(int j=0;j<n;j++)out.writeByte(c);
                i+=n;
            }
            return bytes=data.toByteArray();
        }catch(IOException e){throw new IllegalStateException(e);}
    }
    static void writeSigns(CompoundTag t,Map<Integer,Sign> annotations){
        var list=new ListTag();
        annotations.forEach((k,v)->{
            var r=new CompoundTag();r.putInt("at",k);r.putInt("kind",v.type);r.putString("text",v.text);list.add(r);
        });
        t.put("marks",list);
    }
    static NavigableMap<Integer,Sign> readSigns(CompoundTag t,int count){
        var list=list(t,"marks",Tag.TAG_COMPOUND);require(list.size()<=SIGNS);
        var marks=new TreeMap<Integer,Sign>();
        for(int i=0;i<list.size();i++){
            var r=list.getCompound(i);integers(r,"at","kind");int at=r.getInt("at");
            require(at>=0&&at<count&&r.contains("text",Tag.TAG_STRING));
            require(marks.put(at,new Sign(r.getInt("kind"),r.getString("text")))==null);
        }
        return marks;
    }
    CompoundTag tag(){
        var t=new CompoundTag();t.putByteArray("moves",encode());t.putInt("length",size());writeSigns(t,signs);return t;
    }
    static Trail read(CompoundTag t){
        integers(t,"length");int count=t.getInt("length");
        require(count>=0&&count<=LIMIT&&t.contains("moves",Tag.TAG_BYTE_ARRAY));
        var encoded=t.getByteArray("moves");require(encoded.length<=count*9);
        var path=new ArrayList<Step>(count);
        try{
            var in=new DataInputStream(new ByteArrayInputStream(encoded));
            while(in.available()>0){
                int c=in.readUnsignedByte(),n=1;
                if(c==255){n=in.readUnsignedByte();c=in.readUnsignedByte();require(n>=4&&c<189);}
                require(path.size()+n<=count);
                if(c>=192){
                    require(c<=192+BREAK);path.add(new Step(BlockPos.of(in.readLong()),(byte)(c-192)));
                }else{
                    require(!path.isEmpty()&&c<189);
                    for(int j=0;j<n;j++){
                        var p=path.getLast().pos.offset(c/9%3-1,c/3%3-1,c%3-1);
                        path.add(new Step(p,(byte)(c/27)));
                    }
                }
            }
        }catch(IOException e){throw new IllegalArgumentException("Invalid trail",e);}
        require(path.size()==count);return new Trail(path,readSigns(t,count));
    }
    // Cropping strips all outside annotations. A sign protects a detour from erasure.
    // A loop may only close at the same XYZ, without skipping a hazardous edge.
    Trail edit(int from,int to,Map<Integer,Sign> notes,boolean tidy,int dx,int dz){
        check(from>=0&&from<to&&to<size(),"Выбери два разных шага");
        require(Math.abs((long)dx)<=8192&&Math.abs((long)dz)<=8192);
        var out=new ArrayList<Step>();var marks=new TreeMap<Integer,Sign>();
        var seen=new HashMap<BlockPos,Integer>();int anchor=0;
        for(int i=from;i<=to;i++){
            var s=steps.get(i);var pos=s.pos.offset(dx,0,dz);var note=notes.get(i);
            if(i>from&&s.uncertain())anchor=out.size();
            Integer back=tidy&&note==null?seen.get(pos):null;
            if(back!=null&&back>=anchor&&i!=to){
                while(out.size()>back+1)seen.remove(out.removeLast().pos);
                continue;
            }
            if(note!=null){marks.put(out.size(),note);anchor=out.size()+1;}
            if(tidy)seen.put(pos,out.size());
            out.add(new Step(pos,i==from?WALK:s.edge));
        }
        return new Trail(out,marks);
    }
    Trail edit(CompoundTag t,boolean copy){
        integers(t,"from","to");
        return edit(t.getInt("from"),t.getInt("to"),readSigns(t,size()),t.getBoolean("tidy"),
            copy?t.getInt("dx"):0,copy?t.getInt("dz"):0);
    }
    @Override public boolean equals(Object other){
        return other instanceof Trail t&&steps.equals(t.steps)&&signs.equals(t.signs);
    }
    @Override public int hashCode(){return Objects.hash(steps,signs);}
}
