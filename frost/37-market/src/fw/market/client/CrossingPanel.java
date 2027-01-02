package fw.market.client;

import com.google.gson.JsonObject;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import static fw.market.client.MarketScreen.Part;

/** Painted glass and stamped lettering on the roadside call box. No live
 * position is drawn and no button in this panel can move a rider. */
final class CrossingPanel extends EnamelBox {
    private static final String[] BEARING={"на север","на северо-восток","на восток","на юго-восток",
        "на юг","на юго-запад","на запад","на северо-запад"};
    private static final String[] HEAD={"Попутка по требованию","Флаг поднят","Фома едет сюда",
        "Гелик на остановке","Сигнал отправлен","Рейс недоступен"};
    private static final String[] BODY={"Подними флаг у столба, это не телепорт.","Вызов принят. Жди рядом со столбом.",
        "Фома направляется сюда. Жди зелёного.","Иди от столба к месту посадки.",
        "Фома занят другой дорогой. Вызов в очереди.","Фома сейчас не возьмёт пассажиров."};
    private final int lamp,steps,turn,leg;
    private final boolean east,blizzard;
    CrossingPanel(JsonObject data){
        lamp=Math.clamp(data.get("lamp").getAsInt(),0,HEAD.length-1);
        turn=data.get("turn").getAsInt();steps=data.get("steps").getAsInt();leg=data.get("fare").getAsInt();
        east=data.get("east").getAsBoolean();blizzard=data.get("snow").getAsBoolean();
    }
    private void glass(GuiGraphics g,int mode,double t){
        int shade=switch(mode){
            case 2,3->JADE;
            case 1,4->BRASS;
            case 5->0xffff967b;
            default->0xffb0ced6;
        };
        gauge(g,53,mode==0?.04:mode==5?0:mode==3?.93:mode==2?.76:.36,mode>0&&mode<5);
        gauge(g,346,blizzard?.86+.055*Math.sin(t*.005):.21+.014*Math.sin(t*.002),blizzard);
        if(blizzard)for(int i=0;i<33;i++){
            int u=32+Math.floorMod(i*73-(int)(t*(.053+.008*(i%4))),327);
            int v=38+Math.floorMod(i*177+(int)(t*(.003+.001*(i%6))),50);
            g.fill(u,v,u+6+i%3,v+1,0x88eafcff);
        }
        // One lit side is the stop where this box stands.
        int x=east?327:74;
        g.fill(x-29,110,x+29,111,shade);
        if(mode==3||mode==2&&Math.sin(t*.008)>.16||mode==1||mode==4){
            for(int i:new int[]{96,303}){
                g.fill(i-3,128,i+3,134,shade);g.fill(i-2,128,i,130,PAPER);
            }
        }else for(int i:new int[]{96,303})g.fill(i-3,130,i+3,132,shade);
        if(mode==2||mode==3){
            int car=(east?223:171)+(int)Math.round((east?1:-1)*Math.sin(t*.0016)*.8);
            g.fill(car-10,81,car+10,89,0xff1a2532);
            g.fill(car-8,77,car+7,83,0xff162536);g.fill(car-6,78,car+5,82,0xff93adc1);
            g.fill(car-1,78,car+1,82,0xff192133);
            for(int i:new int[]{-6,6})g.fill(car+i-2,88,car+i+1,91,0xff1c1a21);
            int nose=car+(east?9:-9);
            g.fill(nose-1,84,nose+1,86,PAPER);
        }
    }
    @Override void render(GuiGraphics g,int x,int y,boolean close){
        hover="";
        g.blit(GAUGE,0,0,400,226,0f,0f,800,452,800,452);
        int mode=lamp==5?5:CrossingDisplay.current(east,lamp);
        glass(g,mode,Util.getMillis()-began);
        label(g,"Ледовая переправа",199,13,130,PAPER);
        label(g,"Баня Йети",74,100,75,!east?BRASS:PAPER);
        label(g,"≈ "+leg+" м",198,100,76,0xffffefb8);
        label(g,"Пристань Моржа",327,100,78,east?BRASS:PAPER);
        label(g,HEAD[mode],199,127,178,mode==3?JADE:mode==5?0xffffb398:BRASS);
        String where="Посадка от столба: "+BEARING[((turn+2)/4)&7]+" · "+steps+" м";
        label(g,where,199,145,232,0xffddf2ea);
        label(g,BODY[mode],199,157,238,PAPER);
        label(g,blizzard?"Метель  ·  3 места":"Бесплатно  ·  3 места",199,170,182,blizzard?0xffffbc73:0xff8ad4c4);
        label(g,"×",373,18,14,close?0xffff6948:PAPER);
        if(x>25&&x<81&&y>118&&y<165)hover="Слева — ответ водителя";
        if(x>321&&x<373&&y>118&&y<165)hover=blizzard?"Рядом снежный фронт":"Сигнала метели нет";
        if(x>26&&x<376&&y>36&&y<110)hover="Флаг принят на 6 мин активной игры. Не бронь и не телепорт.\nДистанция — от столба к месту посадки, не до машины.\nЖди зелёного. Чужой рейс и торговля не прерываются.";
    }
    @Override void button(GuiGraphics g,Part p,boolean hot,boolean disabled){
        int k=disabled?3:hot?2:p.kind().equals("primary")?1:0;
        int x=p.x(),y=p.y(),w=p.w(),h=p.h(),v=229+k*28;
        blit(g,x,y,16,h,5,v,16,26);blit(g,x+16,y,w-32,h,21,v,133,26);blit(g,x+w-16,y,16,h,154,v,16,26);
        String caption=p.text();
        if(lamp!=3&&lamp!=5&&CrossingDisplay.current(east,lamp)==3&&!caption.equals("Отойти"))caption="Проверить сигнал";
        label(g,caption,x+w/2,y+(h-8)/2,w-28,disabled?0xffc7baad:hot?0xffffdf8b:PAPER);
        if(hot)hover=p.tip();
    }
}
