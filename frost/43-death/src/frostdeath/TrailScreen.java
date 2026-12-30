package frostdeath;

import static frostdeath.WinterPlate.*;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** One signed server page at a time. Only piles and quantities chosen on that page are sent back. */
final class TrailScreen extends FolioScreen {
    Wire.Page page;
    final Map<Integer,Integer> cart=new LinkedHashMap<>();
    private final Loadout equipment=new Loadout(this);
    private final Manifest manifest=new Manifest(this);
    int selected,n=1,scroll,visible=4,ticks;
    boolean review,reveal;
    final ExchangePanel panel=new ExchangePanel(this);
    final FieldRoll fieldRoll=new FieldRoll(this);
    final ParcelRoll roll=new ParcelRoll(this);
    final Waybill bill=new Waybill(this);
    final JobSheet sheet=new JobSheet(this);
    int priority;

    TrailScreen(Wire.Page page){super(Component.literal(page.title()));update(page);}
    int mode(){return page.mode();}
    Wire.Line row(){return page.lines().isEmpty()?null:page.lines().get(selected);}
    void update(Wire.Page next){
        sheet.remember();
        int key=page!=null&&next.mode()==mode()&&row()!=null?row().key():-1;
        enterPage();reveal=true;
        boolean keepDraft=roll.retry(next);
        page=next;review=false;if(!keepDraft)cart.clear();sent=false;priority=next.priority();panel.reset();fieldRoll.reset(key>=0);
        ticks=page.ticks();reset();scroll=0;selected=0;
        equipment.first=0;
        int suggested=-1;
        for(int i=0;i<page.lines().size();i++){
            var r=page.lines().get(i);
            if(r.key()==key){suggested=i;break;}
            if(suggested>=0)continue;
            if(r.has(Wire.CROWDED)||r.has(Wire.ACTIVE))suggested=i;
            if((mode()==Wire.PRICE||mode()==Wire.VAULT)&&!r.has(Wire.CLOSED_ROW)&&!r.has(Wire.SPECIAL)&&r.cost()<=page.budget())suggested=i;
        }
        select(Math.max(0,suggested));sheet.update();roll.update(keepDraft);bill.update();
    }
    boolean stock(){return mode()==Wire.PRICE||mode()==Wire.VAULT;}
    int priceFor(Wire.Line row,int q){
        if(q<=0)return 0;
        if(mode()==Wire.PUBLIC||mode()==Wire.REDEEM)return Math.toIntExact(((long)q*row.cost()+row.portion()-1)/row.portion());
        return mode()==Wire.FIXED?0:price(row,q);
    }
    static int price(Wire.Line row,int q){return q<=0?0:((q-1)/row.portion()+1)*row.cost();}
    int sum(int family){
        int all=0;
        for(var row:page.lines())if(row.family()==family)all+=cart.getOrDefault(row.key(),0);
        return all;
    }
    int subtotal(){
        int cost=0;
        var done=new HashSet<Integer>();
        for(var row:page.lines())if(cart.containsKey(row.key())&&done.add(row.family()))cost+=priceFor(row,sum(row.family()));
        return cost;
    }
    int increment(Wire.Line r,int q){
        int already=sum(r.family())-cart.getOrDefault(r.key(),0);
        return priceFor(r,already+q)-priceFor(r,already);
    }
    int max(Wire.Line r){
        if(r==null||r.has(Wire.CLOSED_ROW))return 0;
        if(mode()==Wire.INSPECT){
            if(r.cost()<=0)return 0;
            if(r.has(Wire.SPECIAL))return 1;
            return Math.min(r.count(),Math.max(0,page.budget())/r.cost()*r.portion());
        }
        if(!stock())return r.count();
        if(r.cost()<=0)return 0;
        int grouped=sum(r.family());
        int points=page.budget()-subtotal()+price(r,grouped);
        return Math.clamp(points/r.cost()*r.portion()-grouped+cart.getOrDefault(r.key(),0),0,r.count());
    }
    void select(int i){
        if(page.lines().isEmpty())return;
        selected=Math.clamp(i,0,page.lines().size()-1);
        var r=row();
        n=cart.getOrDefault(r.key(),Math.max(1,Math.min(max(r),(stock()||mode()==Wire.FIXED)?r.portion():mode()==Wire.QUICK?r.count():1)));
        panel.select();
        if(selected<scroll)scroll=selected;
        else if(selected>=scroll+visible)scroll=selected-visible+1;
        if(mode()==Wire.OWN||mode()==Wire.DONE)equipment.reveal(selected);
    }
    void change(int count){
        int cap=max(row());if(cap<1)return;
        n=Math.clamp(count,1,cap);
    }
    void setAmount(Wire.Line r,int amount){
        if(amount<=0)cart.remove(r.key());else if(amount<=max(r))cart.put(r.key(),amount);
        select(selected);
    }
    void flip(boolean preview){
        enterPage();reveal=true;review=preview;
        scroll=0;
        if(!preview)select(selected);
    }
    void send(int action,int id,int amount){
        send(action,id,amount,Map.of());
    }
    void send(int action,int id,int amount,Map<Integer,Integer> items){
        if(sent)return;
        sent=true;
        PacketDistributor.sendToServer(new Wire.Intent(page.id(),action,id,amount,Map.copyOf(items)));
    }
    @Override public void onClose(){
        if(!sent&&!Wire.NONE.equals(page.id()))send(Wire.CANCEL,0,0);
        super.onClose();
    }
    void openPack(){
        var mc=net.minecraft.client.Minecraft.getInstance();
        if(sent||mc.player==null||mc.screen!=this||mc.player.containerMenu!=mc.player.inventoryMenu)return;
        // Close only our one-use ticket. Vanilla owns all subsequent inventory
        // actions. A fresh click on the physical counter rechecks the contents.
        if(!Wire.NONE.equals(page.id()))send(Wire.CANCEL,0,0);
        mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
    }
    void stepper(int x,int y,int w,Wire.Line r){
        int max=max(r),a=w<127?15:18,d=Math.max(16,Math.min(31,(w-54)/2));
        boolean less=n>1,more=n<max;
        button("one",x,y,a,17,"«",false,less,()->change(1));
        button("minus",x+a,y,a,17,"−",false,less,()->change(n-1));
        button("plus",x+w-a-d,y,a,17,"+",false,more,()->change(n+1));
        button("max",x+w-d,y,d,17,d<25?"»":"Все",false,more,()->change(max));
        var v=String.valueOf(n);
        center(v,x+(w+a-d)/2,y+4,INK);
        help(x+2*a,y,w-3*a-d,17,"Выбрано "+n+" из "+r.count()+". Колесо меняет количество. С Shift шаг больше.");
        help(x+w-d,y,d,17,stock()?"Сколько помещается в лимит · "+max:"Вся стопка · "+max);
    }
    @Override public void tick(){
        if(priority>0&&!minecraft.isPaused()&&minecraft.level!=null&&minecraft.level.tickRateManager().runsNormally())priority--;
        if(ticks>0&&!minecraft.isPaused()&&minecraft.level!=null&&minecraft.level.tickRateManager().runsNormally()&&--ticks==0){
            // The server owns the clock. Ask for the current rights instead of pretending payment succeeded.
            if(!sent)PacketDistributor.sendToServer(new Wire.Intent(Wire.NONE,Wire.LIST,-1,0));
        }
    }
    @Override public void render(GuiGraphics graphics,int mx,int my,float partial){
        if(roll.choose()){roll.render(graphics,mx,my);end();return;}
        if(bill.handles()){bill.render(graphics,mx,my);end();return;}
        if(sheet.supports()){sheet.render(graphics,mx,my);end();return;}
        if(mode()==Wire.OWN||mode()==Wire.DONE){equipment.render(graphics,mx,my);end();return;}
        if(panel.inField()){
            fieldRoll.render(graphics,mx,my);end();return;
        }
        start(graphics,mx,my,page.lines().isEmpty()?150:panel.handles()?296:276);
        if(panel.handles()){panel.draw();end();return;}
        String tag=switch(mode()){
            case Wire.BOOK,Wire.LOSSES->"";
            case Wire.VAULT->"ОБЩИЙ ЛИМИТ";case Wire.INSPECT->"БЕЗ СПИСАНИЯ";
            case Wire.LESSON->"РАЗБОР";case Wire.PRICE->review?"СВЕРКА":"ПРИЁМКА";default->"БЕЛЫЙ СЛЕД";
        };
        caption(review?"Проверь перед выдачей":page.title(),tag,ticks,this::onClose);
        switch(mode()){
            default -> manifest.draw();
        }
        end();
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(!sent&&b==1&&roll.choose()&&roll.right(x,y))return true;
        return super.mouseClicked(x,y,b);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
        if(vertical==0||row()==null)return false;
        hideHover();
        int delta=vertical>0?1:-1;
        if(roll.choose())return roll.wheel(x,y,delta);
        if(bill.handles()){bill.turn(-delta);return true;}
        if(sheet.supports())return sheet.scroll(x,y,delta,hasShiftDown());
        if(panel.inField()){fieldRoll.page(-delta);return true;}
        if(panel.handles())return panel.scroll(x,y,delta,hasShiftDown());
        if(mode()==Wire.VAULT||mode()==Wire.INSPECT){
            if(mode()==Wire.VAULT&&x>=manifest.ticketX)change(n+delta*(hasShiftDown()?8:1));
            else select(selected-delta);
            return true;
        }
        if(mode()==Wire.DONE||mode()==Wire.OWN&&x<equipment.ticketX)equipment.turn(-delta);
        else if(!review&&(mode()==Wire.OWN||stock())&&x>=(mode()==Wire.OWN?equipment.ticketX:manifest.ticketX))
            change(n+delta*(hasShiftDown()?8:1));
        else scroll=Math.clamp(scroll-delta*(hasShiftDown()?visible:1),0,Math.max(0,(review?cart.size():page.lines().size())-visible));
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        hideHover();
        if(roll.choose())return roll.key(key)||super.keyPressed(key,scan,mods);
        if(bill.handles())return bill.key(key)||super.keyPressed(key,scan,mods);
        if(sheet.supports()){
            if(sheet.key(key))return true;
            return super.keyPressed(key,scan,mods);
        }
        if(panel.inField()&&fieldRoll.key(key))return true;
        if(panel.handles()&&panel.key(key)){
            if(key==GLFW.GLFW_KEY_TAB||key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_SPACE||key==GLFW.GLFW_KEY_KP_ENTER)return super.keyPressed(key,scan,mods);
            return true;
        }
        if((mode()==Wire.OWN||mode()==Wire.VAULT)&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT)){
            change(n+(key==GLFW.GLFW_KEY_LEFT?-1:1)*(hasShiftDown()?8:1));return true;
        }
        if(key==GLFW.GLFW_KEY_ESCAPE&&review){flip(false);return true;}
        if(!review&&(key==GLFW.GLFW_KEY_DOWN||key==GLFW.GLFW_KEY_UP)){
            select(selected+(key==GLFW.GLFW_KEY_DOWN?1:-1));return true;
        }
        if(key==GLFW.GLFW_KEY_PAGE_DOWN||key==GLFW.GLFW_KEY_PAGE_UP){
            int delta=key==GLFW.GLFW_KEY_PAGE_DOWN?1:-1;
            if(mode()==Wire.OWN||mode()==Wire.DONE)equipment.turn(delta);
            else if(review)scroll=Math.clamp(scroll+visible*delta,0,Math.max(0,cart.size()-visible));
            else select(selected+delta*visible);
            return true;
        }
        return super.keyPressed(key,scan,mods);
    }
}
