package frostbases.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import static frostbases.client.StationScreen.*;

/** Owner-only local plan. Nine by nine sections, north up. The amber corners
 * are preserved material, including deliberate chalk exclusions. */
final class SealPanel {
    private static final int RED=0xff922c17, SAFE=0xff165954, GOLD=0xffffd477, MAP=0xff202f31;
    private static void label(GuiGraphics g,Font font,String text,int x,int y,int width,int color){
        Dials.line(g,font,text,x,y,width,color,false);
    }
    private static int value(byte[] list,int i){return list.length==81?list[i]:0;}
    private static void map(GuiGraphics g,Font font,CompoundTag t){
        byte[] counts=t.getByteArray("map"),keep=t.getByteArray("blocked"),fall=t.getByteArray("expected");
        int core=t.getInt("core"),safe=t.getInt("safe"),here=t.getInt("here");
        boolean valid=t.getInt("span")>0;
        g.fill(17,65,84,132,BLACK);
        for(int i=0;i<81;i++){
            int x=19+i%9*7,y=67+i/9*7;
            int k=fall.length==81?value(fall,i):value(counts,i);
            boolean hold=value(keep,i)>0;
            int tint=k>5?0xffffa058:k>2?0xffe26b38:k>0?0xffbe4d32:
                value(counts,i)>0 && !hold?0xff687677:MAP;
            g.fill(x,y,x+6,y+6,tint);
            if(hold){
                g.fill(x,y,x+3,y+1,GOLD);g.fill(x,y+1,x+2,y+2,GOLD);
                if(k==0)g.fill(x+2,y+2,x+4,y+4,GOLD);
            }
            if(!valid)continue;
            if(i==core)g.fill(x+1,y+1,x+5,y+5,0xff85ff91);
            if(i==safe)g.fill(x+1,y+1,x+5,y+5,0xff69eaff);
            if(i==here){g.fill(x,y+2,x+6,y+4,-1);g.fill(x+2,y,x+4,y+6,-1);}
        }
        label(g,font,"Север ↑",18,135,64,BLACK);
    }
    private static String advice(CompoundTag t,int state){
        String reason=t.getString("reason");
        if(state==3)return "Не заходи под своды. Отбой уже невозможен.";
        if(state==2 && !t.getBoolean("ownConsole"))return "Отбой доступен на пульте, с которого начали пуск.";
        if(state==2 && t.getInt("outage")==0)return "Остановить отсчёт — «Отбой» или пустая рука.";
        if(!reason.isBlank())return reason;
        if(!t.getBoolean("loaded"))return t.getBoolean("spare")?"Вставь кассету из рюкзака.":"Вставь кассету. Её делают на станции.";
        if(!t.getBoolean("live"))return "Обесточено. Подключи резервное питание.";
        if(!t.getBoolean("ready"))return "Пуск блокирует защита игроков.";
        if(state!=1)return "Сними предохранитель кнопкой «Взвод».";
        if(!t.getBoolean("current"))return "Нужно "+t.getInt("run")+" FE/т под нагрузкой.";
        if(!t.getBoolean("released"))return "Предохранитель отходит…";
        return "«Пуск» начнёт отсчёт. Закрой пульт для отбоя.";
    }
    static void draw(GuiGraphics g,Font font,CompoundTag t){
        int state=t.getInt("stage"),seconds=t.getInt("seconds"),loss=t.getInt("outage");
        boolean active=state==2 || state==3;
        int accent=state==1 || active?HAZARD:BRASS;
        String title=switch(state){
            case 4->"КАССЕТА В ГНЕЗДЕ · ПРЕДОХРАНИТЕЛЬ";
            case 1->"ВЗВЕДЕНО · ОПАСНО ДЛЯ ЖИЗНИ";
            case 2->(loss>0?"ОБЕСТОЧЕНО · ОТСЧЁТ СТОИТ":"ЭВАКУАЦИЯ · "+seconds+" с");
            case 3->"ОБРУШЕНИЕ · УЙДИ ОТ СТЕН";
            default->"ПЛАН ПОДРЫВА · ГНЕЗДО ПУСТО";
        };
        g.fill(12,33,270,57,active || state==1?0xff461e1c:MAP);
        for(int i=14;i<265;i+=10){
            g.fill(i,34,i+5,37,accent);g.fill(i+4,53,i+9,56,accent);
        }
        label(g,font,title,20,41,242,active || state==1?GOLD:PAPER);
        g.fill(12,61,270,146,PAPER);
        for(int i=74;i<145;i+=12)g.fill(88,i,267,i+1,0x34524023);
        map(g,font,t);
        int all=t.getInt("all"),seen=t.getInt("examined"),span=t.getInt("span");
        String light=t.getBoolean("exit")?(t.getBoolean("manual")?"К ручной двери":"К открытой двери")+" · ламп "+t.getInt("guides"):
            t.getInt("lamps")==0?"Нет ламп на этой ветви":t.getInt("fed")==0?"Лампы обесточены":"Нет лампы у выхода";
        if(active){
            label(g,font,state==3?"Возможен повторный удар":loss>0?
                "До отмены "+((loss+19)/20)+" с":"Покинь убежище",91,65,175,RED);
            label(g,font,state==3?"Секций осталось "+t.getInt("left"):light,91,77,175,SAFE);
            label(g,font,"За стеной удар слабее",91,89,175,BLACK);
            label(g,font,"Сейф цел · ядро под ремонт",91,101,175,BLACK);
            label(g,font,state==2?"До нуля можно дать отбой":"Не стой под перекрытием",91,113,175,RED);
            int max=state==3?all:t.getInt("evacuate"),left=state==3?t.getInt("left"):seconds;
            g.fill(91,126,265,131,MAP);
            g.fill(92,127,92+Math.clamp(172*left/Math.max(1,max),0,172),130,loss>0?GOLD:0xffff7042);
        }else{
            label(g,font,"Дом "+span+" × "+span+" · высота "+t.getInt("depth"),91,65,175,BLACK);
            label(g,font,seen<all?"Проверено "+seen+" из "+all:
                "Обвал ≈ "+t.getInt("expectedCount")+" · мимо "+t.getInt("excluded"),91,77,175,RED);
            label(g,font,light,91,89,175,t.getBoolean("exit")?SAFE:RED);
            label(g,font,(t.getBoolean("horn")?"Сирена есть":"Без сирены")+" · нужно "+t.getInt("run")+" FE/т",91,101,175,BLACK);
            label(g,font,"Сейф цел · ядро под ремонт",91,113,175,BLACK);
            label(g,font,"На выход "+t.getInt("evacuate")+" с после пуска",91,125,175,RED);
        }
        g.fill(91,137,97,143,0xffbd4929);label(g,font,"обвал",99,136,35,BLACK);
        g.fill(135,137,141,143,0xffaa750b);label(g,font,"мимо",143,136,30,BLACK);
        g.fill(175,137,181,143,0xff298352);label(g,font,"ядро",183,136,30,BLACK);
        g.fill(214,137,220,143,0xff13788b);label(g,font,"сейф",222,136,39,BLACK);
        label(g,font,advice(t,state),15,184,253,active||state==1?GOLD:PAPER);
    }
}
