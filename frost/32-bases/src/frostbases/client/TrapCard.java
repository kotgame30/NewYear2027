package frostbases.client;

import frostbases.PowerType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import static frostbases.PowerType.*;
import static frostbases.TrapGeometry.*;

/** The panel and the book use the same cutaway, viewed along the timber
 * lintel. The plate shows the real position; the book shows one full stroke. */
final class TrapCard {
    private TrapCard(){}
    static String heading(PowerType type, CompoundTag t){
        return switch(type){
            case PAINT_JET -> t.getString("stock")+" · "+t.getString("exit");
            case SHOVE -> "Толчок "+t.getString("exit")+" · от стены";
            case CUT_GATE -> "Кассета вверху · скобы с обеих сторон";
            case DROP_FLOOR -> t.getBoolean("pair")?"Две секции · общий спуск":"Одна секция · створки вниз";
            case TINES -> "Зубья вдоль прорезей в пороге";
            default -> "";
        };
    }
    static String instruction(PowerType type, CompoundTag t){
        boolean on=t.getBoolean("on");
        if(!t.getBoolean("foundation"))return switch(type){
            case DROP_FLOOR -> "Секция заменяет пол. Под ней оставь пустой блок и путь из подвала.";
            case CUT_GATE,TINES -> "Под основанием нужен прочный блок или кабель.";
            default -> "Заднюю часть корпуса лучше опереть о стену.";
        };
        if(!on)return switch(type){
            case DROP_FLOOR -> "ПКМ доской по створке меняет отделку. Для пары взведи рядом такую же секцию на той же линии.";
            case SHOVE -> "Поставь сбоку у края. Монтажный ключ поворачивает плиту, пока охрана снята.";
            case CUT_GATE -> "Закрепи кассету над проходом. При застревании держи ПКМ пустой рукой на стойке.";
            case PAINT_JET -> t.getInt("charge")==0?"Закрой панель и нажми ПКМ обычным красителем по соплу на уровне ботинок.":"Один выброс тратит одну порцию. Остаток можно забрать, пока охрана снята.";
            case TINES -> "Положи поперёк пути к рубильнику. Прыгать надо до порога. После щелчка зубья выходят сразу.";
            default -> "";
        };
        if(!t.getBoolean("live"))return "На ход нужно "+t.getInt("driveCost")+" FE/т. Проверь источник и место подключения.";
        if(t.getInt("function")==1 && type!=CUT_GATE)return "На тревоге ждёт чужого у прибора. Поставь луч по пути к ловушке и задай обоим одну линию.";
        if(t.getInt("function")==2)return "Подай сигнал, когда чужой рядом. Сними сигнал и освободи проход перед следующим ходом.";
        return switch(type){
            case DROP_FLOOR -> "Прыгай до края настила. У пары секций общий спуск. Снизу нажми пустой рукой на створку.";
            case SHOVE -> "Удар идёт от стены. Повернись к плите, подними щит и присядь перед шагом на мост.";
            case CUT_GATE -> {
                String time=String.format(java.util.Locale.ROOT,"%.2f",t.getInt("pullTicks")/20.)
                    .replaceAll("0+$","").replaceAll("[.]$","").replace('.',',');
                yield (t.getInt("function")==1?"Луч между двумя воротами запирает оба выхода. ":"Уловит приближение с обеих сторон. ")+
                    "Откроется через "+t.getInt("holdSeconds")+" с. Держи ПКМ пустой рукой "+time+" с для выхода.";
            }
            case PAINT_JET -> "На обуви до "+t.getInt("soleSeconds")+" с или "+t.getInt("steps")+" шагов. Вода смоет краску с обуви. Каждый след на полу виден "+t.getInt("printLife")+" с.";
            case TINES -> "Опасны только поднятые зубья. Они заденут и того, кто зайдёт вслед за первым.";
            default -> "";
        };
    }
    static void diagram(GuiGraphics g, PowerType type, int x, int y, int phase,boolean pair, boolean on){
        g.pose().pushPose();g.pose().translate(x,y,0);
        int ink=0xff252f34,fe=0xff687a71,iron=0xffced0bc,red=0xffb5412a,can=0xffc28e43;
        boolean warn=phase==WIND_UP, work=phase==STRIKE || phase==DOWN || phase==WAIT;
        g.fill(0,0,57,51,0xff897f62);g.fill(1,1,56,50,0xffeee6ce);
        for(int i=6;i<56;i+=6)g.fill(i,2,i+1,49,0x19527868);
        for(int i=6;i<50;i+=6)g.fill(2,i,55,i+1,0x19527868);
        switch(type){
            case DROP_FLOOR -> {
                g.fill(4,23,11,29,ink);g.fill(46,23,53,29,ink);
                g.fill(4,43,53,46,ink);g.fill(7,44,50,45,fe);
                for(int i=0;i<2;i++){
                    int lo=i==0?10:43;
                    if(work)g.fill(lo,22,lo+4,39,red);
                    else g.fill(i==0?10:29,warn?24:21,i==0?28:46,warn?28:25,fe);
                    g.fill(lo,21,lo+4,25,ink);g.fill(lo+1,22,lo+3,24,can);
                }
                if(pair){g.fill(27,12,30,18,red);g.fill(32,12,35,18,red);}
                g.fill(28,27,30,37,red);
                for(int i=0;i<5;i++)g.fill(24+i,33+i,34-i,34+i,red);
            }
            case SHOVE -> {
                int front=work?33:warn?21:17;
                g.fill(5,9,16,43,ink);g.fill(6,10,14,42,fe);
                for(int k=0;k<2;k++){
                    int h=17+k*14;g.fill(9,h,front+4,h+5,ink);g.fill(10,h+1,front+4,h+3,iron);
                }
                g.fill(front,13,front+5,39,ink);g.fill(front+2,14,front+5,38,can);
                g.fill(front+6,25,51,27,red);
                for(int i=0;i<6;i++)g.fill(46+i,20+i,47+i,32-i,red);
                g.fill(15,42,34,45,fe);g.fill(32,42,34,48,ink);
            }
            case CUT_GATE -> {
                int h=work?40:warn?20:14;
                g.fill(6,8,51,14,ink);
                for(int i=0;i<5;i++)g.fill(14+i*7,12,16+i*7,h,fe);
                g.fill(9,h,48,h+4,red);
                for(int k:new int[]{7,46}){
                    g.fill(k,10,k+4,44,ink);g.fill(k+1,12,k+2,44,iron);g.fill(k-1,24,k+5,30,can);
                }
                if(!work)for(int i=0;i<4;i++)g.fill(27,21+i*6,29,24+i*6,fe);
            }
            case PAINT_JET -> {
                g.fill(6,9,19,40,ink);g.fill(8,11,17,38,fe);
                g.fill(12,21,16,34,can);g.fill(16,30,23,36,ink);
                for(int i=0;i<4;i++)g.fill(23+i*7,32,28+i*7,34,work?red:can);
                g.fill(3,40,54,43,ink);
                for(int i=0;i<3;i++){
                    int h=10+i*3;g.fill(28+i*8,h,33+i*8,h+6,red);g.fill(29+i*8,h+7,32+i*8,h+9,red);
                }
            }
            case TINES -> {
                g.fill(5,37,52,43,ink);g.fill(8,39,49,41,fe);
                for(int j=0;j<6;j++){
                    int k=9+j*7;g.fill(k,work?24:warn?32:36,k+4,38,work?red:ink);
                    g.fill(k+1,work?21:warn?31:35,k+3,37,work?red:can);
                }
                for(int i=0;i<=12;i++){
                    int h=12+(int)(.39*(i-6)*(i-6));
                    g.fill(4+i*4,h,7+i*4,h+2,fe);
                }
            }
            default -> {}
        }
        g.fill(4,4,10,7,on?warn?red:can:fe);
        g.pose().popPose();
    }
}
