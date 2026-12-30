package frostdeath;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;

/** Private work order. Never an inventory or currency. Its cursor lives in the same journal as the
 * reserved cash operation. Tool numbers 0..2 are the legacy bench, also used on hand-built maps. */
record JobPlan(int station,int part,boolean mistake) {
    static final int CUT=0, POLISH=1, PRESS=2, IN=3, BIN=4, TRAY=7, WHEEL=8, LAST=11;
    private static final String[] STAMP={"Круг","Треугольник","Две полосы"};
    static boolean full(GarageLayout layout){return layout!=null&&!layout.bind()&&layout.template()>=7;}
    static boolean assigned(Lot l){return Workshop.job(l).contains("station");}
    boolean dock(){return station>=IN&&station<TRAY;}
    boolean car(){return station>=WHEEL;}
    boolean press(){return station==PRESS;}
    int side(){return station%2==0?-1:1;}
    boolean front(){return station<WHEEL+2;}
    Vec3 wheel(){return Blocking.car(side()*.98,.356,front()?1.626:-1.346);}
    String wheelName(){return (front()?"Переднее":"Заднее")+(side()<0?" у стойки":" у окна");}
    Fitting fitting(){return Fitting.of(part);}
    String task(){
        return switch(station){
            case IN->"Ящик на роликах · у боковой двери";
            case BIN,BIN+1,BIN+2->"Ящик «"+STAMP[part]+"» · найди такой же знак";
            case TRAY->fitting().name+" · лоток у пресса";
            case CUT->fitting().cut+" · дисковая пила";
            case POLISH->fitting().name+" · снять кромку на точиле";
            case PRESS->"Пресс · метка "+third(part);
            default->"Подтяни колесо · "+wheelName().toLowerCase(java.util.Locale.ROOT);
        };
    }
    String prompt(){
        return switch(station){
            case IN->"Шкаф слева от входа. Сними ящик с нижней полки.";
            case BIN,BIN+1,BIN+2->"Сверь рисунок на ящике и на створке. Нажми на совпавший знак.";
            case TRAY->"Справа от пресса лежат втулка, обойма и шестерня. Сравни их с образцом в рамке.";
            case CUT,POLISH->"Нажми на нужный станок. Побудь рядом, пока погаснут огни.";
            case PRESS->"Нажми на жёлтую риску под губками. Точная посадка ускорит работу.";
            default->"У машины пройди к отмеченному колесу. Нажми на шину сбоку.";
        };
    }
    String place(){
        return switch(station){
            case IN->"Подача";case BIN,BIN+1,BIN+2->"Разгрузка";case TRAY->"Лоток";
            case CUT->"Резка";case POLISH->"Точило";case PRESS->"Посадка";default->"Чарджер";
        };
    }
    static String third(int i){return i==0?"слева":i==1?"по центру":"справа";}
    static JobPlan of(Lot l){
        var job=Workshop.job(l);
        int station=job.contains("station")?job.getInt("station"):Math.min(2,Workshop.step(l));
        return new JobPlan(station,Fitting.chosen(l).ordinal(),job.getBoolean("missed"));
    }
    static void start(Lot l,boolean dock,boolean service){
        var j=Workshop.job(l);
        if(assigned(l))return;
        int code=l.id.hashCode();
        j.putInt("station",dock?IN:TRAY);
        j.putInt("jig",Math.floorMod(code,3));
        if(service)j.putInt("wheel",WHEEL+Math.floorMod(code>>>8,4));
        l.policy.put("job28",j);
    }
    // A round has one matching unload and one fitted part. Alternate the operations and
    // change the jig even when the previous piece, reservation and ticket are still around.
    void advance(Lot l){
        var j=Workshop.job(l);
        if(!assigned(l))return;
        j.remove("missed");
        int next=switch(station){
            case IN->BIN+part;
            case TRAY->part==1?POLISH:CUT;
            case CUT,POLISH->PRESS;
            case PRESS->j.contains("wheel")&&Workshop.remaining(l)>=8?j.getInt("wheel"):IN;
            case BIN,BIN+1,BIN+2->TRAY;
            default->IN;
        };
        if(next>=WHEEL)j.remove("wheel");
        if(next==TRAY||next==IN){
            int delta=1+((l.id.hashCode()>>>((Workshop.step(l)+3)%28))&1);
            j.putInt("jig",(part+delta)%3);
        }
        j.putInt("station",next);
    }
    // A blank taken from the tray must still be machined and seated. A box must reach its bin.
    private int reserve(){return switch(station){case IN,CUT,POLISH->1;case TRAY->2;default->0;};}
    int estimatedTicks(Lot l){return (int)Math.min(Integer.MAX_VALUE,20L*Workshop.remaining(l)/3);}
    // The full ticket is always visible. Only completed, accurately matched pieces can
    // earn extra credited seconds. The last action finishes a real piece, not an empty pick.
    int seconds(Lot l){
        int cycle=switch(station){
            case IN,TRAY->3;case CUT,POLISH->6;case PRESS->5;
            case BIN,BIN+1,BIN+2->5;default->6;
        };
        int left=Workshop.remaining(l);
        if(mistake&&reserve()==0&&left<=cycle+2)return left;
        return Math.clamp(left-reserve(),1,cycle);
    }
    int credit(Lot l,boolean accurate){
        int duration=seconds(l);
        int rest=Workshop.remaining(l);
        // A contribution must never put the whole order in a slower bracket.
        // Price the active piece against the remaining seconds only. Even for a large
        // legacy debt, one more second of debt adds at most one second of credit.
        int extra=(int)(Math.max(0L,rest-540L)*duration/92);
        int precision=press()||car()?duration:station==IN||station==TRAY?0:3;
        int best=accurate&&!mistake?duration*3+precision+extra:duration;
        int floor=reserve();
        if(floor==0&&best>=rest-2)return rest;
        return Math.min(Math.max(1,rest-floor),best);
    }
    BlockPos target(GarageLayout layout){
        return switch(station){
            case CUT->layout.sleeve();case POLISH->layout.press();case PRESS->layout.lever();
            case TRAY->layout.at(-3,2,0);
            case IN->layout.at(-8,1,4);
            case BIN->layout.at(-8,2,4);case BIN+1->layout.at(-8,2,3);case BIN+2->layout.at(-8,1,3);
            default->{var v=wheel();yield BlockPos.containing(layout.at(v.x,1+v.y,v.z));}
        };
    }
    static int dockSlot(GarageLayout layout,BlockPos pos){
        if(!full(layout))return -1;
        for(int s=IN;s<TRAY;s++)if(new JobPlan(s,0,false).target(layout).equals(pos))return s;
        return -1;
    }
}
