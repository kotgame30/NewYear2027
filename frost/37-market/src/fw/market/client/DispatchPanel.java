package fw.market.client;

import com.google.gson.JsonObject;
import fw.market.Foma;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static fw.market.client.MarketScreen.Part;

/** Public stop dial. The five lamps label the road, not the driver's location. */
final class DispatchPanel extends EnamelBox {
    private static final ResourceLocation ROAD=MarketScreen.art("winter_line");
    private static final String[] SHORT={"Ворота","Разъезд","Гараж","Мыс","Шахта"};
    private final int stop;
    private boolean dismiss=true,expired;
    boolean dismiss(){return dismiss;}
    private boolean allowed,waiting,here,closing,trade,riders,delay,danger,snow;
    private int seconds,seats,next;
    DispatchPanel(JsonObject form){
        stop=Math.clamp(form.get("stop").getAsInt(),0,SHORT.length-1);
        update(form);
    }
    void update(JsonObject form){
        if(form.get("stop").getAsInt()!=stop)return;
        allowed=form.get("allowed").getAsBoolean();
        boolean queued=form.get("waiting").getAsBoolean();
        if(waiting&&!queued)expired=true;
        waiting=queued;
        here=form.get("here").getAsBoolean();
        closing=form.get("closing").getAsBoolean();
        if(here||closing||waiting)expired=false;
        trade=form.get("trade").getAsBoolean();
        riders=form.get("riders").getAsBoolean();
        delay=form.get("delay").getAsBoolean();
        danger=form.get("danger").getAsBoolean();
        seconds=form.get("seconds").getAsInt();
        seats=form.get("seats").getAsInt();
        next=form.get("next").getAsInt();
        snow=form.get("snow").getAsBoolean();
    }
    private boolean atStop(){return (here||closing)&&seats>0;}
    private String headline(){
        if(!allowed)return "Посадка недоступна";
        if(atStop())return closing?"Заканчивается посадка":"Фома у навеса";
        if(waiting)return "Вызов принят";
        if(expired)return "Время вызова истекло";
        if(here||closing)return "Все места заняты";
        if(danger)return "Перерыв в рейсе";
        return "Гелик по требованию";
    }
    private String status(){
        if(!allowed)return "Фома пока не принимает от тебя вызовы";
        if(atStop())return "Свободно мест  ·  "+seats+" из 3";
        if(danger)return "Опасность на маршруте. Ждём отбоя";
        if(delay)return "Помеха на дороге. Возможна задержка";
        if(here||closing)return waiting?"Ждём свободное кресло":"Запроси место на следующую посадку";
        if(trade)return "Фома заканчивает сделку с покупателем";
        if(riders)return "Фома везёт попутчиков";
        return "Торговля у багажника  ·  3 места в салоне";
    }
    private String estimate(){
        if(delay||danger)return "Время уточняется";
        int s=Math.max(15,((seconds+14)/15)*15);
        String eta=s<60?s+" с":(s/60)+" мин"+(s%60==0?"":" "+(s%60)+" с");
        return (trade?"После сделки":waiting?"Прибытие":"Подача")+"  ≈  "+eta;
    }
    private void glass(GuiGraphics g,int x,int y,int colour){
        g.blit(ROAD,25,36,350,76,0f,0f,700,152,700,152);
        long now=Util.getMillis();
        if(snow)for(int i=0;i<38;i++){
            int u=32+Math.floorMod(i*73-(int)(now*(.044+.008*(i%4))),327);
            int v=38+Math.floorMod(i*177+(int)(now*(.003+.001*(i%6))),48);
            g.fill(u,v,u+5+i%3,v+1,0x88eafcff);
        }
        // Only the lamp at this shelter can light up.
        for(int i=0;i<SHORT.length;i++){
            int cx=60+70*i;
            boolean selected=i==stop;
            int c=selected?colour:0xff9caab5;
            if(selected){
                int glow=waiting?(int)(54+30*Math.sin(now*.006)):47;
                g.fill(cx-6,86,cx+6,96,(glow<<24)|(colour&0xffffff));
                g.fill(cx-4,87,cx+4,95,0xff293a3e);
            }
            g.fill(cx-2,89,cx+2,93,c);
            if(selected)g.fill(cx-2,89,cx+1,90,PAPER);
            label(g,SHORT[i],cx,99,61,selected?c:0xffd5decc);
            if(Math.abs(x-cx)<34&&y>=48&&y<111)hover=Foma.stopName(i)+(selected?"  ·  вы здесь":"");
        }
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";
        int shade=!allowed?0xffffa491:atStop()?JADE:waiting?BRASS:0xffa4d5dc;
        g.blit(GAUGE,0,0,400,226,0f,0f,800,452,800,452);
        glass(g,x,y,shade);
        label(g,Foma.stopName(stop),199,13,136,PAPER);
        gauge(g,53,atStop()?.94:waiting?.56:.06,allowed&&(waiting||atStop()));
        gauge(g,346,snow?.89+.045*Math.sin(Util.getMillis()*.005):.23,snow);
        label(g,headline(),199,127,201,shade);
        label(g,status(),199,144,236,0xffe6f4f1);
        String primary=!allowed?"":atStop()?"Дальше  ·  "+Foma.stopName(next):
            waiting?"Жди здесь, у этого навеса":expired?"Можно вызвать машину ещё раз":"Фома приедет к этому навесу";
        label(g,primary,199,157,236,PAPER);
        String footer=atStop()?"Выбери остановку в салоне":here||closing?"":estimate();
        if(allowed)label(g,footer,199,171,190,atStop()?JADE:BRASS);
        label(g,"×",377,18,14,close?0xffff6948:PAPER);
        if(x>25&&x<81&&y>118&&y<165)hover=waiting?"Вызов действует до 14 минут игры. Окно можно закрыть.":"Индикатор вызова";
        if(x>321&&x<373&&y>118&&y<165)hover=snow?"В метель ехать дольше":"У навеса метели нет";
        if(x>93&&x<306&&y>=140&&y<156&&!danger&&!atStop()&&allowed){
            hover=delay?"Оставь проезд свободным. Жди под навесом.":
                "В пути можно голосовать с обочины. Присядь с пустой рукой лицом к машине.";
        }
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int k=disabled?3:hot?2:1;
        int x=p.x(),y=p.y(),w=p.w(),h=p.h(),v=229+k*28;
        blit(g,x,y,16,h,5,v,16,26);blit(g,x+16,y,w-32,h,21,v,133,26);blit(g,x+w-16,y,16,h,154,v,16,26);
        // Send the action the player actually saw. A pulse between drawing
        // and clicking must not convert a dismissal into another request.
        dismiss=!allowed||atStop()||waiting;
        String action=!allowed?"Отойти":atStop()?"К машине":waiting?"Закрыть и ждать":
            here||closing?"Запросить место":p.text();
        label(g,action,x+w/2,y+(h-8)/2,w-28,hot?0xffffdf8b:PAPER);
        if(hot&&waiting&&!atStop())hover="Вызов останется в очереди. Жди здесь.";
    }
}
