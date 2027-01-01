package fw.market;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;

/**
 * A view of letters already accepted at the counter. Only the reader's own
 * ready/active entries are read. Nothing is stored on the wallet, on a sign,
 * in a transferable book or in the public recipe feed. A page turn is not a
 * conversation. Native quest actions remain at the physical counter.
 */
final class PocketLetters {
    private PocketLetters(){}
    private record Sheet(int q,int phase,int steps){}
    private static List<Sheet> sheets(ServerPlayer p,String station){
        var list=new ArrayList<Sheet>();
        if(!Market.active(p))return list;
        for(int q=0;q<JobCounter.COUNT;q++){
            String id=JobCounter.sender(q);
            if(!station.isEmpty()&&!station.equals(id)||!SiteBook.visible(id))continue;
            int phase=JobCounter.stage(p,q);
            if(phase!=1&&phase!=2)continue;
            int step=JobCounter.steps(p,q);
            if(step>=0)list.add(new Sheet(q,phase,step));
        }
        // Ready letters first. A turn always uses the letter id, not a row
        // index that could change as the inventory changes.
        list.sort((a,b)->Integer.compare(b.phase,a.phase));
        return list;
    }
    static void pocket(ServerPlayer p,Page page,String station,Runnable back){
        var active=sheets(p,station);
        if(active.isEmpty())return;
        int n=active.size();
        boolean purse=station.isEmpty();
        int q=active.getFirst().q;
        String label=n==1?"Письмо":"Письма · "+n;
        if(!purse)label=n==1?"Моё письмо":"Мои письма · "+n;
        page.button(purse?21:28,purse?164:212,purse?95:129,19,label,
            JobCounter.title(q)+(active.getFirst().phase==2?" · можно сдавать":" · в работе"),
            ()->open(p,station,q,back));
    }
    private static void open(ServerPlayer p,String station,int want,Runnable back){
        var list=sheets(p,station);
        if(list.isEmpty()){back.run();return;}
        int n=list.size(),at=0;
        for(int i=1;i<n;i++)if(list.get(i).q==want){at=i;break;}
        Sheet line=list.get(at);
        var page=new Page("letter",JobCounter.title(line.q),"");
        page.skin("stationery");
        var form=page.form();
        form.addProperty("pocket",true);
        form.addProperty("number",at+1);
        form.addProperty("total",n);
        describe(p,line.q,line.steps,line.phase,form);
        page.button(26,202,157,24,station.isEmpty()?"К кошельку":"К указателю",back);
        if(n==1)page.button(209,202,164,24,"Сверить",()->open(p,station,line.q,back));
        else{
            int prev=list.get((at+n-1)%n).q,next=list.get((at+1)%n).q;
            page.button(200,202,83,24,"‹ Назад",JobCounter.title(prev),()->open(p,station,prev,back));
            page.button(288,202,85,24,"Дальше ›",JobCounter.title(next),()->open(p,station,next,back));
        }
        page.show(p);
    }
    private static boolean has(ServerPlayer p,Item item){
        // This is also the native counter's matching rule. A lucky coin does
        // not stand in for the ordinary nugget on the Raven's shelf.
        return p.getInventory().contains(new ItemStack(item));
    }
    static void describe(ServerPlayer p,int q,int steps,int phase,JsonObject out){
        out.addProperty("q",q);out.addProperty("phase",phase);out.addProperty("step",steps);
        out.addProperty("reward",JobCounter.reward(q));out.addProperty("points",JobCounter.points(q));out.addProperty("prerequisite",JobCounter.prerequisite(q));
        if(phase!=1&&phase!=2)return;
        String dest=JobCounter.sender(q);
        int bits=0;
        if(phase==1){
            if(q==1||q==2||q==6)bits=JobCounter.marks(p,q);
            if(q==1){
                if(steps==0)dest="walrus";
                out.addProperty("bread",has(p,Items.BREAD));
                out.addProperty("plate",((bits&4)!=0&&has(p,Items.COOKED_COD))||
                    ((bits&8)!=0&&has(p,Items.COOKED_SALMON)));
            }else if(q==4){
                bits=(has(p,Items.AMETHYST_SHARD)?1:0)|(has(p,Items.GOLD_NUGGET)?2:0)|(has(p,Items.GLOW_INK_SAC)?4:0);
                if(bits==3&&SiteBook.enabled("walrus"))dest="walrus";
            }else if(q==9)bits=JobCounter.outing(p);
            else if(q>=10){Item[] need=switch(q){case 10->new Item[]{Items.SPRUCE_SAPLING,Items.SNOWBALL};case 11->new Item[]{Items.LANTERN,Items.CHAIN};case 12->new Item[]{Items.SWEET_BERRIES,Items.GLASS_BOTTLE};default->new Item[]{Items.SPRUCE_FENCE,Items.COPPER_INGOT};};bits=(has(p,need[0])?1:0)|(has(p,need[1])?2:0);}
            out.addProperty("ink",bits);
        }
        var anchor=Market.noticeAnchor();
        var end=SiteBook.here(dest);
        if(end!=null&&anchor!=null&&SiteBook.visible(dest)&&SiteBook.visible("board")){
            var a=end.anchor();
            int x=a.getX()-anchor.getX(),z=a.getZ()-anchor.getZ();
            // Always from the square. No live tracking from successive positions.
            out.addProperty("way",Math.hypot(x,z)<105?8:Math.floorMod((int)Math.round(Math.atan2(x,-z)*4/Math.PI),8));
            out.addProperty("stop",dest);
        }
    }
}
