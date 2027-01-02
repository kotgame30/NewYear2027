package fw.market;
import com.google.gson.*;
import java.util.*;
import java.util.function.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.sounds.SoundEvents;

final class Page {
    private static final Map<UUID,Page> pages=new HashMap<>();
    private static long sequence=java.util.concurrent.ThreadLocalRandom.current().nextLong(1L<<47);
    private String place;
    private final long id=++sequence;
    private final JsonObject data=new JsonObject();
    private final JsonArray parts=new JsonArray();
    private final ArrayList<Runnable> actions=new ArrayList<>();
    private final Map<String,Integer> fields=new HashMap<>();
    private final Map<String,String> values=new HashMap<>();
    private BooleanSupplier guard;
    private Supplier<String> inspection;
    // Updates an instrument in an existing guarded window. Responses carry
    // the same page id; a closing client can never reopen the window.
    private Supplier<JsonObject> pulse;
    void pulse(Supplier<JsonObject> poll){pulse=poll;}
    void refresh(JsonObject form){
        if(!showing(viewer,this))return;
        var patch=new JsonObject();patch.addProperty("id",id);patch.add("instrument",form);
        Wire.send(viewer,patch.toString());
    }
    private Runnable exit;
    private boolean board;
    private ServerPlayer viewer;
    Page(String face,String title,String subtitle) {
        data.addProperty("id",id);data.addProperty("face",face);data.addProperty("title",title);
        data.addProperty("subtitle",subtitle);data.addProperty("hint","Esc  ·  Закрыть");data.add("parts",parts);
    }
    private void part(String kind,int x,int y,int w,int h,String text,String tip,int color,String key,int max,Runnable click){
        var o=new JsonObject();
        o.addProperty("kind",kind);o.addProperty("x",x);o.addProperty("y",y);o.addProperty("w",w);o.addProperty("h",h);
        o.addProperty("text",text==null?"":text);o.addProperty("tip",tip==null?"":tip);
        o.addProperty("color",color);o.addProperty("key",key);o.addProperty("max",max);
        o.addProperty("action",click==null?-1:actions.size());
        if(click!=null)actions.add(click);
        parts.add(o);
    }
    void text(int x,int y,int w,String s){text(x,y,w,s,0x382d27);}
    void text(int x,int y,int w,String s,int color){part("text",x,y,w,10,s,"",color,"",0,null);}
    void wrap(int x,int y,int w,int lines,String s){wrap(x,y,w,lines,s,0x382d27);}
    void wrap(int x,int y,int w,int lines,String s,int color){part("wrap",x,y,w,10*lines,s,"",color,"",0,null);}
    void panel(int x,int y,int w,int h){part("panel",x,y,w,h,"","",0,"",0,null);}
    void icon(int x,int y,String item,String tip){part("icon",x,y,16,16,item,tip,0,"",0,null);}
    void gear(int x,int y,int size,int direction){part("gear",x,y,size,size,"create:cogwheel","Шестерня",direction,"",0,null);}
    JsonObject form(){
        JsonObject form=new JsonObject();data.add("form",form);return form;
    }
    void leaf(String kind,String key,String text,String tip,int color,int max,Runnable run){
        part(kind,0,0,0,0,text,tip,color,key,max,run);
    }
    void strike(int x,int y,int w,String value){part("strike",x,y,w,10,value,"",0x986444,"",0,null);}
    void button(int x,int y,int w,int h,String s,Runnable run){button(x,y,w,h,s,"",run);}
    void button(int x,int y,int w,int h,String s,String tip,Runnable run){part("button",x,y,w,h,s,tip,0,"",0,run);}
    void primary(int x,int y,int w,int h,String s,Runnable run){primary(x,y,w,h,s,"",run);}
    void primary(int x,int y,int w,int h,String s,String tip,Runnable run){part("primary",x,y,w,h,s,tip,0,"",0,run);}
    void input(int x,int y,int w,int h,String key,String value,String label,int max){
        max=Math.min(max,240);fields.put(key,max);values.put(key,value);
        part("input",x,y,w,h,value,label,0,key,max,null);
    }
    // Quick adjustments are local to an EditBox. Only publishing sends a value.
    void adjust(int x,int y,int w,int h,String key,String text,int delta,int max){
        part("adjust",x,y,w,h,text,"",delta,key,max,null);
    }
    void preset(int x,int y,int w,int h,String key,String text,int n){
        part("preset",x,y,w,h,text,"",0,key,n,null);
    }
    void remaining(int x,int y,int w,String key,int available){
        part("remaining",x,y,w,10,"","",0,key,available,null);
    }
    void sources(int x,int y,int w,Bag bag){
        int hand=Cash.isCoin(bag.get(36))?bag.get(36).getCount():0;
        part("sources",x,y,w,20,""+hand,"",bag.loose()-hand,"coins",bag.balance(),null);
    }
    void hand(int x,int y,int w,String text,String icon,String tip,Runnable run){
        part("hand",x,y,w,21,text,tip,0,icon,0,run);
    }
    void seal(int x,int y,int w,int h,String s,String tip,Runnable run){
        part("seal",x,y,w,h,s,tip,0,"",0,run);
    }
    void badge(int x,int y,String text,boolean sealed,boolean own){
        part("badge",x,y,97,16,text,"",sealed?1:0,own?"own":"peer",0,null);
    }
    void large(int x,int y,int w,String text,int color){
        part("large",x,y,w,14,text,"",color,"",0,null);
    }
    void meter(int x,int y,int w,int amount,int max){
        part("meter",x,y,w,6,"","",amount,"",max,null);
    }
    void note(int x,int y,int w,int h,String type){
        part("note",x,y,w,h,"","",0,type,0,null);
    }
    void art(int x,int y,int w,int h,String key){
        part("art",x,y,w,h,"","",0,key,0,null);
    }
    void fabric(int x,int y,int size,String item,int rgb,String tip){
        part("fabric",x,y,size,size,item,tip,rgb,"",0,null);
    }
    void bigIcon(int x,int y,int size,String item,String tip){
        part("icon",x,y,size,size,item,tip,0,"",0,null);
    }
    void offer(int x,int y,int w,String item,String text,int count,String tip,String delta,Runnable run){
        part("offer",x,y,w,19,text,tip,0,item,count,run);
        if(!delta.isEmpty())parts.get(parts.size()-1).getAsJsonObject().addProperty("delta",delta);
    }
    void read(int x,int y,int w,int lines,String text){
        part("read",x,y,w,lines*10,text,"",0,"",0,null);
    }
    void skin(String key){data.addProperty("skin",key);}
    void trade(long flow){data.addProperty("flow",flow);}
    void inspect(Supplier<String> summary){inspection=summary;}
    static void notice(ServerPlayer p,String text){notice(p,text,false);}
    static void notice(ServerPlayer p,String text,boolean peerSealed){
        var page=pages.get(p.getUUID());if(page==null||!page.data.has("flow"))return;
        var o=new JsonObject();o.addProperty("id",page.id);o.addProperty("notice",text);
        if(page.inspection!=null)o.addProperty("inspection",page.inspection.get());
        if(peerSealed)o.addProperty("peerSealed",true);
        Wire.send(p,o.toString());
    }
    static void receipt(ServerPlayer p,String name,String paid,String received){
        var o=new JsonObject();o.addProperty("receipt",name);o.addProperty("paid",paid);o.addProperty("received",received);
        Wire.send(p,o.toString());
    }
    String value(String key){return values.getOrDefault(key,"");}
    void hint(String s){data.addProperty("hint",s);}
    Page bind(BooleanSupplier guard,Runnable exit,boolean board){this.guard=guard;this.exit=exit;this.board=board;return this;}
    void show(ServerPlayer p){
        Page old=pages.get(p.getUUID());
        if(guard==null&&old!=null)bind(old.guard,old.exit,old.board);
        if(old!=null&&place==null&&!data.has("flow"))place=old.place;
        if(board)place="board";
        if(place==null&&data.get("face").getAsString().equals("foma"))place=Journey.currentSite();
        if(guard==null)guard=()->true;
        viewer=p;pages.put(p.getUUID(),this);Wire.send(p,data.toString());
    }
    static boolean current(ServerPlayer p,Page page){
        return page!=null&&pages.get(p.getUUID())==page&&page.viewer==p&&(page.place==null||!SiteBook.locked(page.place))&&Market.ready(p)&&
               p.containerMenu==p.inventoryMenu&&p.containerMenu.getCarried().isEmpty()&&page.guard.getAsBoolean();
    }
    static boolean atCounter(ServerPlayer p,net.minecraft.world.entity.Entity clerk){
        var page=pages.get(p.getUUID());
        return page!=null&&page.viewer==p&&page.guard instanceof BenchService.Contact desk&&
            desk.viewer()==p&&desk.clerk()==clerk&&desk.getAsBoolean();
    }
    static boolean atBoard(ServerPlayer p){var page=pages.get(p.getUUID());return current(p,page)&&page.board;}
    static boolean showing(ServerPlayer p,Page page){return pages.get(p.getUUID())==page;}
    static boolean busy(ServerPlayer p){return pages.containsKey(p.getUUID());}
    static void open(ServerPlayer p,BooleanSupplier guard,boolean board,Runnable show){
        if(!Market.ready(p)||!guard.getAsBoolean())return;
        close(p);
        var anchor=new Page("","","").bind(guard,null,board);
        anchor.viewer=p;pages.put(p.getUUID(),anchor);
        show.run();
        if(pages.get(p.getUUID())==anchor)pages.remove(p.getUUID());
    }
    static void locate(ServerPlayer p,String id){var u=pages.get(p.getUUID());if(u!=null)u.place=id;}
    static void closeSite(String id){
        for(var page:List.copyOf(pages.values()))if(id.equals(page.place))close(page.viewer);
    }
    static void click(ServerPlayer p,long id,int action,Map<String,String> fields){
        Page page=pages.get(p.getUUID());
        if(page==null)return;
        // A close can cross a new revision in flight. It still belongs to the
        // same encounter. No stale action, including an approval, is replayed.
        if(page.id!=id){
            if(action==-1&&page.data.has("flow")&&page.data.get("flow").getAsString().equals(fields.get("leave")))close(p);
            return;
        }
        if(action<0||!current(p,page)){close(p);return;}
        if(action>=page.actions.size())return;
        for(var e:page.fields.entrySet()){
            String value=fields.getOrDefault(e.getKey(),"");
            if(value.length()>e.getValue()||value.codePoints().anyMatch(c->c==167||Character.isISOControl(c)
                ||Character.getType(c)==Character.FORMAT||Character.getType(c)==Character.SURROGATE))return;
            page.values.put(e.getKey(),value);
        }
        page.actions.get(action).run();
    }
    static void close(ServerPlayer p){
        var page=pages.remove(p.getUUID());if(page==null)return;
        if(!p.hasDisconnected()){Wire.send(p,"");if(page.board)MarketAsides.boardClosed(p);}
        if(page.exit!=null)page.exit.run();
    }
    static void tick(){
        for(var page:List.copyOf(pages.values())){
            if(!showing(page.viewer,page))continue;
            if(!current(page.viewer,page))close(page.viewer);
            else if(page.pulse!=null&&page.viewer.tickCount%20==0)page.refresh(page.pulse.get());
        }
    }
    static void clear(){pages.clear();}
    static void message(ServerPlayer p,String s){if(s!=null&&!p.hasDisconnected())p.displayClientMessage(Component.literal(s),true);}
    static void stamp(ServerPlayer p){p.playNotifySound(SoundEvents.BOOK_PUT,net.minecraft.sounds.SoundSource.PLAYERS,.24F,1.08F);}
}
