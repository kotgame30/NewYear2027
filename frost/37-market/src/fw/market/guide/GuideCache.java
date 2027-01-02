package fw.market.guide;

import java.util.List;
import java.util.function.BiConsumer;
import fw.market.guide.MarketBook.Row;

/** Client thread only, no JEI classes. Feed full snapshots from the current connection.
 * Call disconnect on every logout, even if JEI has already shut down. */
public final class GuideCache {
    private static long remote=-1, local=0;
    private static List<Row> rows=List.of();
    private static int removed;
    static int removed(){return removed;}
    private static BiConsumer<Long,List<Row>> listener;
    private GuideCache(){}
    public static void accept(long revision,List<Row> full){
        accept(revision,full,0);
    }
    public static void accept(long revision,List<Row> full,int mask){
        if (revision<0 || revision<=remote || full.size()>512) return;
        var copy=List.copyOf(full);
        if(copy.stream().map(r->r.route().id()).distinct().count()!=copy.size())return;
        removed=mask;
        remote=revision;
        rows=copy;
        notifyListener();
    }
    public static void disconnect(){
        remote=-1;
        removed=0;
        rows=List.of();
        notifyListener();
    }
    static void bind(BiConsumer<Long,List<Row>> callback){
        listener=callback;
        notifyListener();
    }
    static void unbind(){ listener=null; }
    private static boolean warned;
    private static void notifyListener(){
        if(listener==null)return;
        try{listener.accept(++local,rows);}
        catch(RuntimeException|LinkageError unavailable){
            if(!warned){
                warned=true;
                System.err.println("[FrostMarket] Recipe viewer integration is unavailable. Trading is unaffected.");
            }
        }
    }
}
