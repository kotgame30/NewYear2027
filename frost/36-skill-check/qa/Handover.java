package qa.skills;

import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.saveddata.SavedData;
import static qa.skills.Probe.*;
import static qa.skills.Trial.*;

/** A synthetic save goes from 0.9.13 to W11, then through restart with the guard.
 * Dispatch is the W11 delivery routine with a deliberately pending receipt.
 * It does not simulate a kill, admission, victory or a player's account.
 */
@SuppressWarnings("unchecked")
final class Handover {
    static final Class<?>[] ID = { UUID.class };
    static int balance(Trial t,Trial.Guest p) throws Exception {
        return (int)call(t.skills(p),"points",new Class[]{int.class},groundwork.SkillBridge.luckyPoints(p));
    }
    static void set(Object value, String key, Object content)throws Exception{
        var f=value.getClass().getDeclaredField(key);
        f.setAccessible(true);
        f.set(value,content);
    }
    static void run(Trial t)throws Exception{
        boolean initial=name.equals("bridge-before");
        boolean up=name.equals("bridge-up");
        var a=t.a;
        Object owner=t.skills(a);
        Object atlas=call(ATLAS,"data",SP,a);
        Object book=call(atlas,"page",ID,a.getUUID());
        Object neighbor=call(atlas,"page",ID,t.b.getUUID());
        Object questDb=call("northatlas.QuestLedger","of",SP,a);
        Object quest=call(questDb,"page",SP,a);
        int[] phase=(int[])field(quest,"phase");
        int[] progress=(int[])field(quest,"marks");
        byte[] coarse=(byte[])field(book,"cells");
        byte[] detail=(byte[])field(book,"detail");
        var pins=(Map<Long,Object>)field(book,"marks");
        var receipts=(Set<String>)field(owner,"quests");
        if(initial){
            if(!receipts.isEmpty()||!pins.isEmpty()||balance(t,a)!=0)
                throw new IllegalStateException("Start with a clean copy");
            coarse[30]=6;
            detail[600]=4;
            detail[601]=3;
            set(book,"seen",3);
            set(owner,"seen",3);
            var pin=construct("northatlas.AtlasPackets$Pin",
                    new Class[]{int.class,int.class,int.class,String.class},1696,-1568,2,"Память");
            pins.put((1696L<<32)|(-1568L&0xffffffffL),pin);
            phase[0]=1;
            phase[1]=2;
            progress[0]=3;
            call(quest,"remember",new Class[]{int.class,int.class},0,1);
            // Give exactly enough credits for one varied rank in every index plus one point left over.
            int[] desired={3,1,1,2,1,2,1,2,3,1,1,1,2,3,1,2};
            int total=Arrays.stream(desired).map(v->v*(v+1)/2).sum();
            for(int i=0;i<total-1;i++)receipts.add("qa.earned."+i);
            for(int i=0;i<desired.length;i++)for(int n=0;n<desired[i];n++)
                if(!t.buy(a,i,n))throw new IllegalStateException("Unpaid rank "+i);
            for(var db:List.of(atlas,questDb,t.db))((SavedData)db).setDirty();
        }
        int before=balance(t,a);
        var gains=new ArrayList<Integer>();
        var replays=new ArrayList<Integer>();
        var receiptsCleared=new ArrayList<Boolean>();
        var traces=new ArrayList<String>();
        int otherBefore=balance(t,t.b);
        if(!initial){
            var ledger=construct("fw.trials.RunLedger",NONE);
            var sites=(Map<?,?>)field(ledger,"entries");
            var sig=new Class[]{ServerPlayer.class,ledger.getClass()};
            for(int i=0;i<a.getInventory().items.size();i++)
                a.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
            for(var entry:sites.entrySet()){
                Object page=call(entry.getValue(),"member",ID,a.getUUID());
                set(page,"clears",up?1:2);
                for(int pass=0;pass<2;pass++){
                    set(page,"pendingPoint",true);
                    int n=balance(t,a);
                    call("fw.trials.Spoils","deliver",sig,a,ledger);
                    (pass==0?gains:replays).add(balance(t,a)-n);
                    receiptsCleared.add(!(boolean)field(page,"pendingPoint"));
                }
                traces.add((String)field(entry.getKey(),"key"));
            }
        }
        var mark=pins.values().stream().findFirst().orElse(null);
        row("handover","ranks",t.ranks(a),"map",List.of(coarse[30],detail[600],detail[601]),
                "seen",field(book,"seen"),"skillSeen",field(owner,"seen"),
                "marker",pins.size()==1&&mark!=null&&"Память".equals(field(mark,"label")),
                "private",((Map<?,?>)field(neighbor,"marks")).isEmpty()&&((byte[])field(neighbor,"cells"))[30]==0,
                "phase",List.of(phase[0],phase[1],progress[0]),"history",((int[][])field(quest,"history"))[0],
                "receipts",receipts.size(),"before",before,"after",balance(t,a),"spent",call(owner,"spent",NONE),
                "otherBefore",otherBefore,"otherAfter",balance(t,t.b),"full",a.getInventory().getFreeSlot()<0,
                "sources",traces,"gains",gains,"replays",replays,"consumed",receiptsCleared);
    }
}
