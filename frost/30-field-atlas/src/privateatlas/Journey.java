package privateatlas;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import static privateatlas.Folio.*;
import static privateatlas.Trail.*;

/** Bounded journal of one book in one dimension. Appending does not rebuild the
 * return stack or delete the way into a dead end. Never stored in a sheet index. */
final class Journey {
    private final Deque<Step> track=new ArrayDeque<>();
    private final NavigableMap<Long,Sign> signs=new TreeMap<>();
    private long end,entry;
    private Trail frozen;
    private boolean dirty;
    long first(){return end-track.size();}
    long end(){return end;}
    int entry(){return (int)Math.clamp(entry-first(),0L,Math.max(0L,track.size()-1L));}
    int size(){return track.size();}
    BlockPos last(){return track.isEmpty()?null:track.getLast().pos();}
    void entrance(){
        entry=Math.max(first(),end-1);dirty=true;
    }
    void add(BlockPos at,byte edge){
        if(at.equals(last())||!position(at.getX(),at.getZ())||at.getY()<-2048||at.getY()>2047)return;
        if(track.isEmpty())edge=WALK;
        else if((edge==WALK||edge==CLIMB)&&!near(last(),at))edge=BREAK;
        if(track.size()==LIMIT){signs.remove(first());track.removeFirst();}
        track.addLast(new Step(at.immutable(),edge));end++;
        if(edge==BREAK)entry=end-1;
        frozen=null;dirty=true;
    }
    boolean consumeDirty(){boolean change=dirty;dirty=false;return change;}
    void note(long serial,Sign note){
        Transfers.check(serial>=first()&&serial<end,"Открой свежую запись пути");
        if(note==null)signs.remove(serial);
        else{
            Transfers.check(signs.containsKey(serial)||signs.size()<SIGNS,"На этом пути уже "+SIGNS+" подсказки");
            signs.put(serial,note);
        }
        frozen=null;dirty=true;
    }
    Trail trail(){
        if(frozen==null){
            var marks=new TreeMap<Integer,Sign>();signs.forEach((k,v)->marks.put((int)(k-first()),v));
            frozen=new Trail(new ArrayList<>(track),marks);
        }
        return frozen;
    }
    CompoundTag tag(){
        var t=trail().tag();t.putLong("first",first());t.putInt("entry",entry());return t;
    }
    void read(CompoundTag t){
        var path=Trail.read(t);long n=t.getLong("first");
        require(n>=0&&n<Long.MAX_VALUE-LIMIT&&t.getInt("entry")>=0&&t.getInt("entry")<Math.max(path.size(),1));
        track.clear();signs.clear();frozen=path;track.addAll(path.steps);
        end=n+path.size();entry=n+t.getInt("entry");path.signs.forEach((k,v)->signs.put(k+n,v));dirty=false;
    }
    void copyTo(Journey dest){if(!track.isEmpty())dest.read(tag());}
    Trail snapshot(CompoundTag t){
        long start=t.getLong("first");int n=t.getInt("count");
        Transfers.check(n>=2&&start>=first()&&start<=end-n,"Этот участок вышел за пределы недавнего пути");
        int offset=(int)(start-first());
        return trail().slice(offset,offset+n-1);
    }
    /** Follow only actually traversed, reversible edges. Repeated positions can
     * shorten a walk, but two passages with equal X/Z never join across floors. */
    Trail wayBack(int target){
        var path=trail();
        if(target<0||target>=path.last())return EMPTY;
        var src=path.point(path.last());var goal=path.point(target);
        var edges=new HashMap<BlockPos,List<BlockPos>>();
        for(int i=1;i<path.size();i++){
            if(path.steps.get(i).uncertain())continue;
            var a=path.point(i-1);var b=path.point(i);if(!near(a,b))continue;
            edges.computeIfAbsent(a,k->new ArrayList<>()).add(b);
            edges.computeIfAbsent(b,k->new ArrayList<>()).add(a);
        }
        var prev=new HashMap<BlockPos,BlockPos>();var queue=new ArrayDeque<BlockPos>();
        queue.add(src);prev.put(src,src);
        while(!queue.isEmpty()&&!prev.containsKey(goal)){
            var p=queue.removeFirst();
            for(var q:edges.getOrDefault(p,List.of()))if(prev.putIfAbsent(q,p)==null)queue.addLast(q);
        }
        if(!prev.containsKey(goal))return EMPTY;
        var steps=new ArrayList<Step>();
        for(var p=goal;!p.equals(src);p=prev.get(p))steps.add(new Step(p,WALK));
        steps.add(new Step(src,WALK));Collections.reverse(steps);return new Trail(steps,Map.of());
    }
}
