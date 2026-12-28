package shelterchecks;

import static com.mojang.blaze3d.platform.InputConstants.*;
import static shelterchecks.PowerTrial.*;
import frostbases.client.ManualScreen;
import net.minecraft.client.*;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;

/** Drive ordinary widgets. Reflection reads layout and navigation for assertions
 * only. We don't assign pages, bypass the handoff or prepare the search results. */
final class GuideClient {
    static int from;
    static Object inspect(Object subject,String name){
        try{
            var f=subject.getClass().getDeclaredField(name);f.setAccessible(true);
            return f.get(subject);
        }catch(Exception e){throw new AssertionError(e);}
    }
    static int x(Screen s,String name){return (Integer)inspect(s,name);}
    static void click(Screen s,int x,int y){
        check(s.mouseClicked(x,y,0),"no action near "+x+","+y);
        s.mouseReleased(x,y,0);
    }
    static void query(Screen s,String text){
        var box=(EditBox)inspect(s,"search");
        click(s,box.getX()+10,box.getY()+7);
        check(box.isFocused(),"focus");
        for(char c:text.toCharArray())check(s.charTyped(c,0),"query "+c);
        check(box.getValue().equals(text),"typed "+box.getValue());
    }
    static void page(Screen s,String id){
        check(id.equals(inspect(s,"id")),"expected "+id+" got "+inspect(s,"id"));
    }
    static boolean action(Minecraft mc,String id,int tick){
        try{
            if(tick>0)return true;
            String name=id.substring("book-".length());
            if(name.equals("index") && mc.screen==null){
                if(waiting++==0){
                    if("guidebare".equals(System.getProperty("frostbases.check"))){
                        // Render at 720p without moving the test window or the OS pointer.
                        mc.getWindow().setWidth(1280);mc.getWindow().setHeight(720);
                        mc.resizeDisplay();
                    }
                    KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate(KEY_F7));
                }
                check(waiting<70,"F7 was not registered");
                return false;
            }
            if((name.equals("at-trip") || name.equals("yard") || name.equals("paper")) && !(mc.screen instanceof ManualScreen)){
                if(mc.screen==null)return false;
                var icon=mc.screen.children().stream().filter(c->c.getClass().getSimpleName().equals("Ribbon"))
                    .map(c->(AbstractWidget)c).findFirst().orElseThrow(()->new AssertionError("manual ribbon missing"));
                click(mc.screen,icon.getX()+9,icon.getY()+8);
                return false;
            }
            if(name.equals("demo-back") || name.equals("native-back")){
                check(mc.screen!=null && mc.screen.getClass().getName().endsWith("$FromBook"),"lesson disappeared");
                mc.screen.onClose();
                check(mc.screen==saved,"no return to manual");
                page(mc.screen,name.equals("native-back")?"#shaft":"#clutch");
                check(from==x(mc.screen,"offset"),"lost page on return");
                pass("exact scene and scroll position on return");
                return true;
            }
            if(!(mc.screen instanceof ManualScreen s))throw new AssertionError("expected manual, got "+mc.screen);
            int x=x(s,"left")+14,y=x(s,"top")+x(s,"h")-16;
            switch(name){
                case "index" -> {
                    page(s,"");
                    var win=mc.getWindow();
                    if("guidebare".equals(System.getProperty("frostbases.check"))){
                        check(win.getWidth()==1280 && win.getHeight()==720 && win.getGuiScale()==3,"target GUI");
                        check(mc.player.getInventory().isEmpty(),"empty hands before opening");
                        check(!net.neoforged.fml.ModList.get().isLoaded("jei"),"no JEI on this pass");
                    }
                    pass("open guide by key, "+win.getWidth()+"x"+win.getHeight()+" GUI x"+win.getGuiScale());
                }
                case "find" -> {
                    query(s,"кто-то открыл дверь");
                    check(((java.util.List<?>)inspect(s,"results")).getFirst().equals("#door"),"everyday query");
                }
                case "longread" -> {
                    query(s,"Хочу защитить проход");s.keyPressed(KEY_RETURN,0,0);page(s,"#defence");
                }
                case "lastline" -> {
                    page(s,"#defence");s.keyPressed(KEY_END,0,0);
                    check(x(s,"offset")>0 && x(s,"offset")==x(s,"extent")-x(s,"bh"),"last paragraph");
                    check(x(s,"by")+x(s,"bh")<=x(s,"top")+x(s,"h")-16,"above navigation");
                    pass("read end of defence, "+s.width+"x"+s.height+" reach "+x(s,"offset"));
                }
                case "closing" -> {
                    page(s,"#defence");
                    // Scroll back from the end through the appendix. Last paragraph plus first two links.
                    s.mouseScrolled(100,100,0,12);
                    check(x(s,"offset")>0 && x(s,"offset")+x(s,"bh")==x(s,"extent")-384,"end of article");
                }
                case "contents" -> {
                    s.keyPressed(KEY_LEFT,0,0);
                    if("?".equals(inspect(s,"id")))s.keyPressed(KEY_LEFT,0,0);
                    page(s,"");
                }
                case "first" -> {s.keyPressed(KEY_RETURN,0,0);page(s,"#door");}
                case "mount" -> {click(s,x,y);page(s,"=#door");}
                case "inside" -> {click(s,x,y);check((boolean)inspect(s,"rear"),"reverse side");}
                case "back" -> {click(s,x+140,y);page(s,"#door");s.mouseScrolled(100,100,0,-3);from=x(s,"offset");}
                case "recipe" -> {click(s,x+67,y);page(s,"~bell");}
                case "return" -> {
                    check(s.keyPressed(KEY_LEFT,0,0),"back key");
                    page(s,"#door");
                    check(from>0 && x(s,"offset")==from,"scroll recovery");
                    pass("search, front, rear, recipe, back at "+from);
                }
                case "at-trip" -> page(s,"trip");
                case "yard" -> {page(s,"#yard");pass("yard routes through the field book");}
                case "paper" -> {page(s,"#stash");pass("printed article opens its full help without consuming the paper book");}
                case "symptom" -> {query(s,"не видит дверь");s.keyPressed(KEY_RETURN,0,0);page(s,"#doorfail");}
                case "shop" -> {query(s,"Хочу собрать мастерскую");s.keyPressed(KEY_RETURN,0,0);page(s,"#shop");}
                case "end" -> {s.keyPressed(KEY_END,0,0);from=x(s,"offset");check(from==x(s,"extent")-x(s,"bh") && from>0,"end");}
                case "press" -> {click(s,x,y);page(s,"=#shop");}
                case "electric" -> {click(s,x,y);check((boolean)inspect(s,"rear"),"back of press");}
                case "remember" -> {
                    click(s,x+141,y);page(s,"#shop");check(x(s,"offset")==from,"preserve place after diagram");
                    pass("last paragraph and return from two sides, position "+from);
                }
                case "clutch" -> {query(s,"Как остановить пресс у входа");s.keyPressed(KEY_RETURN,0,0);page(s,"#clutch");}
                case "shaft" -> {query(s,"Вал не вращается");s.keyPressed(KEY_RETURN,0,0);page(s,"#shaft");}
                case "energy" -> {query(s,"Как превратить ток во вращение");s.keyPressed(KEY_RETURN,0,0);page(s,"#coupling");}
                case "axle" -> {click(s,x,y);page(s,"=#coupling");}
                case "brushes" -> {click(s,x,y);check((boolean)inspect(s,"rear"),"generator scheme");}
                case "native","demo" -> {
                    s.mouseScrolled(100,100,0,-3);from=x(s,"offset");saved=s;
                    click(s,x+136,y);
                    var v=mc.screen;
                    check(v!=null && v.getClass().getName().endsWith("$FromBook"),"direct clutch scene did not open "+v);
                    try{
                        var sc=Class.forName("net.createmod.ponder.foundation.ui.PonderUI").getMethod("getActiveScene").invoke(v);
                        var sceneId=sc.getClass().getMethod("getId").invoke(sc).toString();
                        check(name.equals("native")?sceneId.startsWith("create:"):"frostbases:bench_interlock".equals(sceneId),"scene "+sceneId);
                        pass("Ponder from book "+sceneId);
                    }catch(ReflectiveOperationException e){throw new AssertionError(e);}
                }
                default -> throw new AssertionError("name "+name);
            }
            return true;
        }catch(AssertionError | RuntimeException e){
            blocked=e.toString();e.printStackTrace();return false;
        }
    }
    static Screen saved;
    private static int waiting;
    static void close(Minecraft mc,String id){
        if(!id.equals("book-paper") && !id.equals("book-yard") && !id.equals("book-return") && !id.equals("book-symptom") && !id.equals("book-brushes"))return;
        if(mc.screen instanceof ManualScreen s)s.keyPressed(KEY_ESCAPE,0,0);
        if(id.equals("book-paper") || id.equals("book-yard")){
            if(!(mc.screen instanceof net.minecraft.client.gui.screens.inventory.BookViewScreen))
                blocked="yard should return to the book";
            else mc.setScreen(null);
        }
        if(id.equals("book-symptom") && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>))
            blocked="did not return to same menu";
    }
}
