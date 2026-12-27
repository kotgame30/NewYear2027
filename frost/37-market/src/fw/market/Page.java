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
    private static long sequence;
    private final long id=++sequence;
    private final JsonObject data=new JsonObject();
    private final JsonArray parts=new JsonArray();
    private final ArrayList<Runnable> actions=new ArrayList<>();
    private final Map<String,Integer> fields=new HashMap<>();
    private final Map<String,String> values=new HashMap<>();
    private BooleanSupplier guard;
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
    void wrap(int x,int y,int w,int lines,String s){part("wrap",x,y,w,10*lines,s,"",0x382d27,"",0,null);}
    void panel(int x,int y,int w,int h){part("panel",x,y,w,h,"","",0,"",0,null);}
    void icon(int x,int y,String item,String tip){part("icon",x,y,16,16,item,tip,0,"",0,null);}
    void button(int x,int y,int w,int h,String s,Runnable run){button(x,y,w,h,s,"",run);}
    void button(int x,int y,int w,int h,String s,String tip,Runnable run){part("button",x,y,w,h,s,tip,0,"",0,run);}
    void primary(int x,int y,int w,int h,String s,Runnable run){primary(x,y,w,h,s,"",run);}
    void primary(int x,int y,int w,int h,String s,String tip,Runnable run){part("primary",x,y,w,h,s,tip,0,"",0,run);}
    void input(int x,int y,int w,int h,String key,String value,String label,int max){
        max=Math.min(max,240);fields.put(key,max);values.put(key,value);
        part("input",x,y,w,h,value,label,0,key,max,null);
    }
    String value(String key){return values.getOrDefault(key,"");}
    void hint(String s){data.addProperty("hint",s);}
    Page bind(BooleanSupplier guard,Runnable exit,boolean board){this.guard=guard;this.exit=exit;this.board=board;return this;}
    void show(ServerPlayer p){
        Page old=pages.get(p.getUUID());
        if(guard==null&&old!=null)bind(old.guard,old.exit,old.board);
        if(guard==null)guard=()->true;
        viewer=p;pages.put(p.getUUID(),this);Wire.send(p,data.toString());
    }
    static boolean current(ServerPlayer p,Page page){
        return page!=null&&pages.get(p.getUUID())==page&&page.viewer==p&&Market.ready(p)&&
               p.containerMenu==p.inventoryMenu&&p.containerMenu.getCarried().isEmpty()&&page.guard.getAsBoolean();
    }
    static boolean atBoard(ServerPlayer p){var page=pages.get(p.getUUID());return current(p,page)&&page.board;}
    static boolean busy(ServerPlayer p){return pages.containsKey(p.getUUID());}
    static void open(ServerPlayer p,BooleanSupplier guard,boolean board,Runnable show){
        if(!Market.ready(p)||!guard.getAsBoolean())return;
        close(p);
        var anchor=new Page("","","").bind(guard,null,board);
        anchor.viewer=p;pages.put(p.getUUID(),anchor);
        show.run();
        if(pages.get(p.getUUID())==anchor)pages.remove(p.getUUID());
    }
    static void click(ServerPlayer p,long id,int action,Map<String,String> fields){
        Page page=pages.get(p.getUUID());
        if(page==null||page.id!=id)return;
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
        if(!p.hasDisconnected())Wire.send(p,"");
        if(page.exit!=null)page.exit.run();
    }
    static void tick(){
        for(var page:List.copyOf(pages.values()))
            if(pages.get(page.viewer.getUUID())==page&&!current(page.viewer,page))close(page.viewer);
    }
    static void clear(){pages.clear();}
    static void message(ServerPlayer p,String s){if(s!=null&&!p.hasDisconnected())p.displayClientMessage(Component.literal(s),true);}
    static void chime(ServerPlayer p){p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,net.minecraft.sounds.SoundSource.PLAYERS,.42F,1.35F);}
}
