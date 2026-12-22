package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import static privateatlas.Folio.*;

/** A narrow horizontal cut. Cell Y is the band number. Links come only from observed movement. */
final class Survey {
    static final int CAP=16384,NOTES=72,LINKS=512;
    static final int WATER=16,DROP=32,STEP=64,LAVA=128;
    final UUID id;
    String title;
    final Map<BlockPos,Integer> cells=new LinkedHashMap<>();
    final Map<BlockPos,Ink> notes=new LinkedHashMap<>();
    final Set<Link> links=new LinkedHashSet<>();
    BlockPos entrance;
    boolean impression;
    final Map<BlockPos,Byte> rises=new HashMap<>(),features=new HashMap<>();
    // Four lower bits mark observed doors at cell edges. Upper nibble is the visible floor finish.
    static final int TIMBER=5,PAVING=6,COURT=7,LADDER=8;
    boolean feature(BlockPos cell,int flags){
        if(!cells.containsKey(cell))return false;
        if(flags==0)return features.remove(cell)!=null;
        return !Objects.equals(features.put(cell,(byte)flags),(byte)flags);
    }
    boolean measured(BlockPos foot){
        var cell=band(foot);
        if(!cells.containsKey(cell))return false;
        byte rise=(byte)(foot.getY()-3*cell.getY());
        return !Objects.equals(rises.put(cell,rise),rise);
    }
    int height(BlockPos cell){return cell.getY()*3+rises.getOrDefault(cell,(byte)0);}
    private PlanView view;
    private PlanFootprint footprint;
    PlanFootprint footprint(){
        if(footprint==null)footprint=new PlanFootprint(this);
        return footprint;
    }
    // Client pages change only when a new measurement packet arrives.
    PlanView view(){
        if(view==null)view=new PlanView(this);
        return view;
    }
    record Link(BlockPos from,BlockPos to){
        BlockPos other(BlockPos a){return a.equals(from)?to:a.equals(to)?from:null;}
        boolean valid(){
            return to.getY()-from.getY()==1&&Math.abs(from.getX()-to.getX())<=1&&Math.abs(from.getZ()-to.getZ())<=1;
        }
    }
    Survey(UUID id,String title){this.id=id;this.title=title;}
    static int floor(int y){return Math.floorDiv(y+1,3);}
    static BlockPos band(BlockPos p){return new BlockPos(p.getX(),floor(p.getY()),p.getZ());}
    List<Integer> floors(){return cells.keySet().stream().map(BlockPos::getY).distinct().sorted().toList();}
    Survey copy(UUID key){
        var s=new Survey(key,title);s.cells.putAll(cells);s.notes.putAll(notes);s.links.addAll(links);s.rises.putAll(rises);s.features.putAll(features);s.entrance=entrance;s.impression=impression;return s;
    }
    Survey excerpt(UUID key,Bounds b,Set<Observation> observations){
        var s=new Survey(key,title);
        cells.forEach((c,v)->{if(b==null||b.contains(c.getX(),c.getZ()))s.cells.put(c,v);});
        copyDetails(s);
        if(!observations.isEmpty())notes.forEach((c,v)->{
            if(s.cells.containsKey(c)&&observations.contains(Observation.note(this,c,v)))s.notes.put(c,v.publicPart());
        });
        for(var link:links)if(s.cells.containsKey(link.from)&&s.cells.containsKey(link.to))s.links.add(link);
        return s;
    }
    private void copyDetails(Survey s){
        s.impression=true;
        if(entrance!=null&&s.cells.containsKey(entrance))s.entrance=entrance;
        for(var c:s.cells.keySet()){
            if(rises.containsKey(c))s.rises.put(c,rises.get(c));
            if(features.containsKey(c))s.features.put(c,features.get(c));
        }
    }
    Survey passage(Set<BlockPos> strip){
        var s=new Survey(UUID.randomUUID(),"По пути");
        for(var p:cells.keySet())if(strip.contains(p))s.cells.put(p,cells.get(p));
        copyDetails(s);s.entrance=null;
        for(var link:links)if(s.cells.containsKey(link.from)&&s.cells.containsKey(link.to))s.links.add(link);
        return s;
    }
    boolean same(Survey other){return Objects.equals(entrance,other.entrance)&&features.equals(other.features)&&rises.equals(other.rises)&&title.equals(other.title)&&cells.equals(other.cells)&&links.equals(other.links)&&notes.equals(other.notes);}
    int overlap(Survey other){
        int n=0;for(var c:other.cells.keySet())if(cells.containsKey(c))n++;return n;
    }
    boolean fits(){return cells.size()<=CAP&&notes.size()<=NOTES&&links.size()<=LINKS;}
    CompoundTag tag(){return patch(cells.keySet(),-1);}
    CompoundTag patch(Collection<BlockPos> batch,int sentLinks){
        var t=ref(id);t.putString("title",title);if(impression)t.putBoolean("impression",true);
        var points=new long[batch.size()];var edges=new byte[batch.size()];int i=0;
        var y=new byte[batch.size()];var finishes=new byte[batch.size()];
        for(var c:batch){points[i]=c.asLong();finishes[i]=features.getOrDefault(c,(byte)0);y[i]=rises.getOrDefault(c,(byte)2);edges[i++]=cells.get(c).byteValue();}
        t.putByteArray("y",y);t.putByteArray("trim",finishes);
        if(entrance!=null)t.putLong("entry",entrance.asLong());
        t.putLongArray("p",points);t.putByteArray("e",edges);
        if(sentLinks!=links.size()){
            long[] steps=new long[links.size()*2];i=0;
            for(var link:links){steps[i++]=link.from.asLong();steps[i++]=link.to.asLong();}
            t.putLongArray("l",steps);
        }
        if(sentLinks>=0)return t; // Live geometry patches leave the existing notes intact.
        var texts=new ListTag();
        notes.forEach((p,v)->{var row=new CompoundTag();row.putLong("c",p.asLong());v.write(row);texts.add(row);});
        t.put("notes",texts);return t;
    }
    static Survey read(CompoundTag t){
        require(t.contains("p",Tag.TAG_LONG_ARRAY)&&t.contains("e",Tag.TAG_BYTE_ARRAY)
            &&t.contains("l",Tag.TAG_LONG_ARRAY)&&t.contains("notes",Tag.TAG_LIST));
        var plan=new Survey(id(t,"id"),t.getString("title"));
        require(!plan.id.equals(NONE)&&name(plan.title));plan.apply(t);
        require(plan.cells.size()==t.getLongArray("p").length&&plan.links.size()*2==t.getLongArray("l").length);
        return plan;
    }
    void apply(CompoundTag t){
        view=null;footprint=null;impression=t.getBoolean("impression");
        var points=t.getLongArray("p");var edges=t.getByteArray("e");
        require(edges.length==points.length&&points.length<=CAP);
        var y=t.getByteArray("y");require(!t.contains("y")||y.length==points.length);
        var trim=t.getByteArray("trim");require(!t.contains("trim")||trim.length==points.length);
        for(int i=0;i<points.length;i++){
            var c=BlockPos.of(points[i]);require(position(c.getX(),c.getZ())&&Integer.bitCount(edges[i]&240)<=1);
            cells.put(c,Byte.toUnsignedInt(edges[i]));
            if(trim.length!=0)feature(c,Byte.toUnsignedInt(trim[i]));
            if(y.length!=0&&y[i]!=2){require(Math.abs(y[i])<=1);rises.put(c,y[i]);}
        }
        if(t.contains("entry")){entrance=BlockPos.of(t.getLong("entry"));require(cells.containsKey(entrance));}
        if(t.contains("l")){
            var steps=t.getLongArray("l");require(steps.length%2==0&&steps.length<=LINKS*2);
            links.clear();
            for(int i=0;i<steps.length;i+=2){
                var link=new Link(BlockPos.of(steps[i]),BlockPos.of(steps[i+1]));
                require(link.valid()&&cells.containsKey(link.from)&&cells.containsKey(link.to));links.add(link);
            }
        }
        if(!t.contains("notes")){require(fits());return;}
        notes.clear();var texts=Folio.list(t,"notes",Tag.TAG_COMPOUND);require(texts.size()<=NOTES);
        for(int i=0;i<texts.size();i++){
            var row=texts.getCompound(i);var c=BlockPos.of(row.getLong("c"));
            require(row.contains("c",Tag.TAG_LONG)&&cells.containsKey(c)&&notes.put(c,Ink.read(row))==null);
        }
        require(fits());
    }
}
