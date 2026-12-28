package frostfield;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * Painted boards on the two masonry jambs. World-space lettering keeps
 * the ordinary depth test. No translucent label through a wall, HUD
 * takeover, invisible interaction entity or per-sign server tick.
 */
final class StreetSigns {
    private static final int CREAM=0xFFFFF1CF,MINT=0xFF8DEBD8,GOLD=0xFFFFC361,
        RED=0xFFFF9983,BLUE=0xFF9DCFFF,WHITE=0xFFF9FBFF,MUTED=0xFFB2C7CA;
    private static final int[] COLOURS={MINT,GOLD,BLUE,RED};
    private final PoseStack pose;
    private final MultiBufferSource.BufferSource buffers;
    private final Font font;
    private final Vec3 eye;
    private static final Map<String,List<String>> WRAPS=new HashMap<>();
    private static final String[] TITLES=Street.ALL.stream().map(b->b.number()+"   "+b.title()
        .toUpperCase(java.util.Locale.ROOT)).toArray(String[]::new);
    private static final String[] SIGNS=java.util.Arrays.stream(Street.DISTRICTS)
        .map(t->t.toUpperCase(java.util.Locale.ROOT)).toArray(String[]::new);
    private static final LinkedHashMap<String,Integer> WIDTHS=new LinkedHashMap<>(512,.75f,true);
    private static final Map<String,String[]> BLADES=new HashMap<>();
    private final Frustum view;
    private double originX,originY,originZ;
    private int axisX,axisZ;
    private boolean painted;
    private static volatile boolean refresh;
    static void reload(){refresh=true;}
    static void clear(){
        refresh=false;
        WIDTHS.clear();BLADES.clear();WRAPS.clear();
    }
    private int width(String text){
        var measured=WIDTHS.get(text);
        if(measured!=null)return measured;
        int next=font.width(text);
        // Includes transient timing and hit totals. Limit even a very
        // long day at the firing range to a fixed number of widths.
        if(WIDTHS.size()>=1536)WIDTHS.pollFirstEntry();
        WIDTHS.put(text,next);
        return next;
    }
    private StreetSigns(RenderLevelStageEvent e){
        Minecraft mc=Minecraft.getInstance();
        pose=e.getPoseStack();
        buffers=mc.renderBuffers().bufferSource();
        font=mc.font;
        eye=e.getCamera().getPosition();
        view=e.getFrustum();
    }
    private void face(double x,double y,double z,float degrees){
        pose.pushPose();
        originX=x;originY=y;originZ=z;
        // Every board is mounted on a cardinal face. The text advances
        // along X or Z according to the same Y rotation used below.
        axisX=degrees==0?1:Math.abs(degrees)==180?-1:0;
        axisZ=degrees==90?-1:degrees== -90?1:0;
        pose.translate(x-eye.x,y-eye.y,z-eye.z);
        pose.mulPose(Axis.YP.rotationDegrees(degrees));
    }
    private void line(String s,float u,float y,float total,float scale,int color){
        if(view!=null){
            double x=originX+axisX*u,z=originZ+axisZ*u;
            // Keep a margin for glyph overhang, replacement fonts,
            // camera bob and the small tilt at the edge of the screen.
            double rx=Math.abs(axisX)*total*.5+.17,rz=Math.abs(axisZ)*total*.5+.17;
            double ry=scale*10+.08;
            if(!view.isVisible(new AABB(x-rx,originY+y-ry,z-rz,x+rx,originY+y+ry,z+rz)))return;
        }
        int w=width(s);
        if(w==0)return;
        painted=true;
        float unit=Math.min(total/w,scale);
        pose.pushPose();
        pose.translate(u,y,0);
        pose.scale(unit,-unit,unit);
        font.drawInBatch(s,-w*.5f,-4f,color,false,pose.last().pose(),buffers,
            Font.DisplayMode.NORMAL,0,LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
    private List<String> wrap(String s){
        return WRAPS.computeIfAbsent(s,key->{
            var out=new ArrayList<String>();String here="";
            for(var word:key.split(" ")){
                var candidate=here.isEmpty()?word:here+" "+word;
                if(!here.isEmpty() && width(candidate)>189){out.add(here);here=word;}
                else here=candidate;
            }
            if(!here.isEmpty())out.add(here);
            return out;
        });
    }
    private static final int[] DISTRICT={GOLD,RED,BLUE,0xffffa174,MINT,0xff78e1ff,
        0xffc2e891,0xffffde7c,0xffdcbcff,0xffdcff96,0xffffc67e,0xff89eadb};
    // Hanging enamel signs can be read on approach in either direction.
    // Nothing is drawn on the reverse face through the solid overhang.
    private void blade(Street.Bay b){
        double z=b.z()+7.5;
        int view=eye.z>z?1:-1;
        if(Math.abs(eye.z-z)<.5 || Math.abs(eye.z-z)>34 || Math.abs(eye.x-139.5)>8)return;
        face(139.5+2.5*b.side(),0,z+.514*view,view>0?0:180);
        int group=Street.district(b.row());
        boolean left=b.side()*view<0;
        line((left?"◀  ":"")+b.number()+(left?"":"  ▶"),0,64.78f,1.82f,.033f,DISTRICT[group]);
        String[] parts=BLADES.computeIfAbsent(b.title(),this::splitTitle);
        if(parts.length==2){
            line(parts[0],0,64.47f,1.88f,.025f,CREAM);
            line(parts[1],0,64.20f,1.88f,.025f,CREAM);
        }else line(parts[0],0,64.34f,1.86f,.028f,CREAM);
        pose.popPose();
    }
    private String[] splitTitle(String s){
        int best=0,cost=Integer.MAX_VALUE;
        if(width(s)>75)for(int i=1;i<s.length()-1;i++)if(s.charAt(i)==' '){
            int score=Math.max(width(s.substring(0,i)),width(s.substring(i+1)));
            if(score<cost){best=i;cost=score;}
        }
        return best==0?new String[]{s}:new String[]{s.substring(0,best),s.substring(best+1)};
    }
    // This small field card follows the player into the work area. Each
    // pair of lines is a verb and the actual place to aim, in that order.
    private static final String[][] CARDS={
        {"2   ПРИЁМНИК","ПКМ в воздух → «Маячки».","Нажми на трубу → «Закрепить».",
            "Выбери трубу в ячейке 5.","Брось её на зелёную площадку.",
            "На жёлтой плитке → «Связь».","«Слушать» → поворачивайся."},
        {"2   ПРОВЕРКА","ПКМ в воздух → «Маячки».","Нажми «Проверить всё».",
            "Проверь выбор лопаты в ячейке 5.","Нажми «Снять маячок».",
            "Кусачки сработают сами.","Брось маячок как приманку."},
        {"2   ЭЛЕКТРОБУР","Встань вплотную к жёлтой плитке.","Держи ПКМ на образце выше неё.",
            "Не отходи до конца бурения.","Открой бочку в проёме.",
            "Мало заряда? Не меняй инструмент.","Держи ПКМ на высоком накопителе."},
        {"2   РЕМКОМПЛЕКТ","Нажми ПКМ по треснувшему блоку.","За шов уходит один ремкомплект.",
            "В ячейке 5 лежат клинья.","Примени клин к целой стали.",
            "Взгляни на свежую трещину.","Снова возьми набор и запаяй шов."},
        {"2   ПЕРЕМЫЧКА","Подойди к замку снаружи.","ПКМ по двери → «Вставить модуль».",
            "Поверни дорожки нажатием.","Проведи ток от входа к выходу.",
            "Одна перемычка на попытку.","Для новой нажми «Повтор» у ворот."},
        {"2   ТЕСТЕР","Коснись им жилы над полосой.","Посмотри, куда бежит ток.",
            "Возьми кусачки в ячейке 5.","Нажми на стык двух отрезков.",
            "Снова проверь кабель тестером.","Соедини тот же стык кусачками."},
        {"2   АККУМУЛЯТОР","Нажми ПКМ в воздух.","Выбери бур → «Передать».",
            "В ячейке 5 теперь рабочий бур.","Зажми ПКМ на сером образце.",
            "Верни аккумулятор в руку.","Поставь его в зарядный зажим."},
        {"2   ПЕРЕМЫЧКА","Не пересекай полосу сразу.","Целься в выключатель под линзой.",
            "Игла между метками? Жми!","Нужно замкнуть три контакта.",
            "На переход есть 16 секунд.","Дождись света и пройди обратно."}
    };
    private static final String[] RESISTANCE={"Дерево","Кладка","Бетон","Сталь","Композит","Стекло"};
    private static final String[] LINING={"Маскировка","Акустика","Взрывозащита","Сталь","Композит","Стекло"};
    // The sample joints and valves use their ordinary client block states.
    // These are inscriptions on the stands, never a survival HUD or a second sensor.
    private void bench(Street.Bay b,double u,double v){
        var level=Minecraft.getInstance().level;
        if(level==null || u< -3 || u>14)return;
        int dir=b.side();
        double x=b.x()+.5,z=b.z()+.5;
        switch(b.key()){
            case "wire" -> {
                if(v< -2.46 || !level.hasChunkAt(b.device()))return;
                var contact=net.minecraft.world.level.block.PipeBlock.PROPERTY_BY_DIRECTION.get(
                    dir>0?net.minecraft.core.Direction.EAST:net.minecraft.core.Direction.WEST);
                var state=level.getBlockState(b.device());
                if(!state.hasProperty(contact))return;
                boolean joined=state.getValue(contact);
                face(x+dir*7.5,0,z-2.484,0);
                line(joined?"СТЫК ЗАМКНУТ":"СТЫК РАЗОМКНУТ",0,62.59f,1.90f,.022f,0xff292119);
                line(joined?"ПКМ  ·  разомкнуть":"ПКМ  ·  соединить",0,62.23f,1.90f,.017f,0xff3d2c26);
                line("▼",0,61.96f,.32f,.026f,0xff2e2119);
                pose.popPose();
            }
            case "smoke" -> {
                if(u>4.45)return;
                var lever=b.device().offset(0,1,-5);
                if(!level.hasChunkAt(lever) || !(level.getBlockEntity(lever) instanceof frostbases.PowerNode n)
                        || n.type()!=frostbases.PowerType.ESCAPE)return;
                boolean down=(n.dial()&4)!=0;
                face(x+dir*4.479,0,z-5,b.yaw());
                line(down?"ПРОМЫВКА ВКЛЮЧЕНА":"ВЫТЯНУТЬ ДЫМ",0,64.68f,2.77f,.025f,down?MINT:GOLD);
                line(down?"Верни ручку вверх для повтора":"ПКМ по жёлтой ручке",0,64.28f,2.76f,.018f,CREAM);
                line("▼",0,63.3f,.65f,.033f,WHITE);
                pose.popPose();
            }
            case "blower" -> {
                if(v>2.42 || !level.hasChunkAt(b.device()) ||
                        !(level.getBlockEntity(b.device()) instanceof frostbases.PowerNode motor)
                        || motor.type()!=frostbases.PowerType.BLOWER)return;
                int data=motor.dial();
                boolean running=(data&4)!=0,into=(data&1<<11)!=0,mixed=(data&1<<17)!=0;
                boolean shaft=(data&1<<19)!=0;
                face(x+dir*7,0,z+2.481,180);
                line(!running?"НЕТ ТЯГИ":!into?"ВЫТЯЖКА  ·  ИЗ КОМНАТЫ":
                    mixed?"ПОДАЧА  ·  СМЕСЬ":"ПОДАЧА  ·  ЧИСТЫЙ ВОЗДУХ",0,64.68f,6.52f,.033f,!running?RED:into?MINT:BLUE);
                line(!shaft?"Проверь вентилятор за корпусом.":!running?
                    "Проверь вал и заслонку перед комнатой.":!into?
                    "Для подачи разверни рычаг на редукторе.":mixed?
                    "Один выпуск. Реверс закроет клапан.":"Нажми на край корпуса. Выбери «Подача» → «Применить».",
                    0,64.18f,6.54f,.024f,WHITE);
                line("Рычаг меняет тягу. Смесь подаёт клапан на машине.",0,63.8f,6.55f,.022f,CREAM);
                // Seen from the green path, world east is on the left.
                line("КЛАПАН  ▼",-2.65f,63.33f,1.96f,.022f,GOLD);
                line("РЕВЕРС  ▼",1.24f,63.33f,1.9f,.022f,GOLD);
                pose.popPose();
            }
            case "bank" -> {
                var socket=b.device().offset(3*dir,0,1);
                if(v< -4.46 || !level.hasChunkAt(socket) ||
                        !(level.getBlockEntity(socket) instanceof frostbases.PowerNode dock)
                        || dock.type()!=frostbases.PowerType.CHARGER)return;
                int segments=dock.segments();
                boolean empty=dock.displayedTool()==0,done=!empty && segments==10;
                face(x+dir*8,0,z-4.481,0);
                line(empty?"ШКАФ РЕЗЕРВА  /  ДВЕ ЛАМПЫ":done?"ЗАРЯДКА ЗАВЕРШЕНА":dock.moving()?
                    "ЗАРЯДКА  /  "+segments+" ИЗ 10":"ЗАРЯДКА ПРИОСТАНОВЛЕНА",0,64.69f,6.56f,.034f,done?MINT:GOLD);
                line(empty?"Сначала запомни показание счётчика.":done?
                    "Сравни расход. Полная батарея больше не берёт ток.":dock.moving()?
                    "На счётчике виден расход ламп и зарядного зажима.":"Проверь выход шкафа и питание зажима.",
                    0,64.19f,6.55f,.0235f,WHITE);
                line(empty?"Возьми батарею из бочки слева. Вставь в зажим под лампами.":
                    "Чтобы забрать инструмент, нажми на зажим пустой рукой.",0,63.78f,6.54f,.022f,CREAM);
                line("ШКАФ  ▼",-2.04f,63.29f,1.9f,.022f,BLUE);
                line("СЧЁТЧИК  ▼",-.36f,63.29f,1.65f,.022f,MINT);
                line("ЗАЖИМ  ▼",1.37f,63.29f,1.6f,.022f,GOLD);
                pose.popPose();
            }
            case "damper" -> {
                if(u>7.47)return;
                var gate=b.device();
                if(!level.hasChunkAt(gate))return;
                var state=level.getBlockState(gate);
                var open=net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
                if(!state.hasProperty(open))return;
                boolean through=state.getValue(open);
                for(int sign=-1;sign<=1;sign+=2){
                    face(x+dir*7.485,0,z+sign*2.5,b.yaw());
                    line(sign<0?"ПРЯМАЯ":"ЗАСЛОНКА",0,63.69f,1.84f,.022f,sign<0?MINT:GOLD);
                    line(sign<0?"Свободный ход":through?"Открыта":"Закрыта",0,63.31f,1.82f,.02f,sign>0 && !through?RED:WHITE);
                    pose.popPose();
                }
            }
            case "duct","grille" -> {
                if(u>2.47 || Math.abs(v)<2.5)return;
                int end=v>0?1:-1;
                var mouth=new net.minecraft.core.BlockPos(b.x()+2*dir,61,b.z()+end*4);
                if(!level.hasChunkAt(mouth))return;
                var state=level.getBlockState(mouth);
                var open=net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN;
                if(!state.hasProperty(open))return;
                boolean free=state.getValue(open);
                face(x+dir*2.481,0,z+end*5,b.yaw());
                line(free?"ЛАЗ   /   ОТКРЫТ":"ЛАЗ   /   ЗАПЕРТ",0,62.60f,2.80f,.025f,free?MINT:GOLD);
                line("Ручка у верхнего края",0,62.17f,2.82f,.02f,WHITE);
                line("ПКМ  ·  за ручку",0,61.89f,2.84f,.02f,CREAM);
                line("Присядь и иди прямо",0,61.45f,2.76f,.021f,BLUE);
                pose.popPose();
            }
        }
    }
    private void tradeCard(Street.Bay b,Street.Panel state,double u,double v){
        bench(b,u,v);
        int dir=b.side();
        double z=b.z()+.5;
        int lesson=b.tour()?switch(b.key()){case "tag"->64;case "boring"->66;case "solder"->67;default->-1;}:b.id();
        if(lesson>=64 && lesson<72 && u<4.48 && u> -3){
            var card=CARDS[lesson-64];
            face(b.x()+.5+dir*4.479,0,z+5.5,b.yaw());
            line("ЯЧЕЙКА "+card[0],0,64.66f,3.8f,.029f,GOLD);
            for(int j=0;j<3;j++){
                line("0"+(j+1)+"   "+card[2*j+1],0,64.19f-j*.79f,j==2?3.18f:3.7f,.0198f,MINT);
                line(card[2*j+2],0,63.89f-j*.79f,j==2?3.18f:3.7f,.0198f,WHITE);
            }
            pose.popPose();
        }
        if(b.comparison() && u<11.45 && u> -7){
            boolean gates=b.key().equals("compare_shutter");
            if(gates && u>=5.48)return;
            face(b.x()+.5+dir*(gates?5.48:11.48),0,z,b.yaw());
            for(int j=-1;j<=1;j++){
                int n=(state.finishes()[b.id()]+2+j)%3;
                line(Street.STYLES[n],j*5,gates?64.52f:66.33f,4.4f,.038f,n==0?MINT:n==1?GOLD:0xffe6c6ff);
                if(!gates && j==0)line("«Серия» у входа меняет порядок",0,65.6f,4.4f,.024f,WHITE);
            }
            pose.popPose();
        }
        if((b.key().equals("bell") || b.key().equals("trip")) && u<6.45 && u> -3){
            var level=Minecraft.getInstance().level;
            var at=b.key().equals("trip")?b.device().south(2):b.device();
            if(level!=null && level.hasChunkAt(at) && level.getBlockEntity(at) instanceof frostbases.PowerNode n){
                int data=n.dial();
                boolean fake=(data&1<<22)!=0,quiet=(data&128)!=0;
                face(b.x()+.5+dir*6.478,0,z,b.yaw());
                String label=(data&1)==0?"ЗВОНОК ВЫКЛЮЧЕН":fake?"ЛОЖНЫЕ ШАГИ":quiet?"ТИХИЙ УДАР":"ТРИ УДАРА";
                line(label,0,64.68f,2.95f,.028f,GOLD);
                line(fake?"Вернуть звон · снять кулачок":b.key().equals("trip")?
                    "Открой и закрой с паузой в 3 с":"Открой дверь как нарушитель",0,64.31f,2.96f,.018f,CREAM);
                pose.popPose();
            }
        }
        if(b.key().equals("diffuser") && u>0 && v< -2.51){
            var level=Minecraft.getInstance().level;
            var at=b.device();
            if(level!=null && level.hasChunkAt(at) && level.getBlockEntity(at) instanceof frostbases.PowerNode n){
                int data=n.dial(),stock=data>>>23&63;
                String name=stock==0?"Пусто":switch(data>>>14&31){
                    case 1->"Иней";case 2->"Смола";case 3->"Слабость";case 4->"Дым";default->"Смесь";
                };
                face(b.x()+.5+dir*9,0,z-2.515,180);
                line("ЗАПРАВКА    /    "+name+"   "+stock+"   ·   "+((data&1)==0?"Снято":"Взведено"),0,64.68f,4.76f,.026f,GOLD);
                line("1   Возьми порцию или зелье из бочки.",0,64.27f,4.74f,.020f,CREAM);
                line("2   ПКМ по колбе → «Заправка» → «Снять взвод».",0,63.96f,4.74f,.020f,WHITE);
                line("3   Извлеки остаток. Раствор из зелья придётся слить.",0,63.64f,4.74f,.019f,CREAM);
                line("4   Выбери смесь в рюкзаке и вложи или налей её.",0,63.32f,4.74f,.019f,WHITE);
                line("5   «Назад» → «Взвести». Беги по голубой полосе.",0,63.00f,4.74f,.019f,MINT);
                line("▼   КОЛБА",-1,62.43f,1.66f,.023f,BLUE);
                line("БОЧКА   ▼",1,62.43f,1.66f,.023f,GOLD);
                pose.popPose();
            }
        }
        boolean repair=b.key().equals("solder"),drill=b.key().equals("boring");
        if((repair || drill) && v> -8.47 && v<.4 && u>0 && u<16){
            face(b.x()+.5,0,z-8.477,0);
            for(int j=0;j<6;j++){
                float h=dir*(1.5f+j*2);
                line((repair?LINING:RESISTANCE)[j],h,63.66f,1.93f,.023f,j%2==0?GOLD:MINT);
                String sub=repair?"Целая  ·  Пробой":j==5?"Обзор":"Панель  ·  Блок";
                line(sub,h,63.31f,1.89f,.016f,WHITE);
            }
            pose.popPose();
        }
        if((repair || drill) && u>0 && u<8.48){
            face(b.x()+.5+dir*8.48,0,z,b.yaw());
            line("ДЕРЕВО",-dir*3,63.51f,.97f,.021f,WHITE);
            line("БЕТОН",0,63.51f,.97f,.021f,WHITE);
            line("СТАЛЬ",dir*3,63.51f,.97f,.021f,WHITE);
            pose.popPose();
        }
        if(b.key().equals("hatch") && u>0 && u<6.45){
            face(b.x()+.5+dir*6.477,0,z,b.yaw());
            line("ПЛОМБА",-dir*2,63.47f,.87f,.022f,WHITE);
            line("ПРОВЕРКА ПЛОМБЫ",dir*2.5f,63.58f,3.8f,.029f,GOLD);
            line("1   Открой за ручку под лентой.",dir*2.5f,63.11f,3.72f,.020f,MINT);
            line("Хозяин оставляет пломбу целой.",dir*2.5f,62.80f,3.72f,.020f,WHITE);
            line("2   Закрой. Присядь и нажми ПКМ",dir*2.5f,62.34f,3.72f,.020f,MINT);
            line("пустой рукой по красному воску.",dir*2.5f,62.04f,3.72f,.020f,WHITE);
            line("3   Возьми пломбу из ячейки 2.",dir*2.5f,61.59f,3.72f,.020f,MINT);
            line("Нажми ею прямо на разрыв.",dir*2.5f,61.29f,3.72f,.020f,WHITE);
            pose.popPose();
        }
        if(b.key().equals("core") && u>0 && v<.48){
            face(b.x()+6,0,z+.48,180);
            boolean right=state.roles()[b.id()]==2;
            line(right?"ВСКРЫТИЕ   /   ОБЩИЙ ЛИМИТ":"СЕЙФ   /   ПРОВЕРКА ДОСТУПА",0,65.63f,5.75f,.032f,right?RED:GOLD);
            line(right?"2   Тихий резонатор        5   Силовой бур":"Пустой рукой открой дверцу и осмотри ячейки.",0,65.16f,5.76f,.023f,WHITE);
            line(right?"ПКМ по сейфу → «Начать вскрытие»":"Для вскрытия вернись к красной кнопке «Роль».",0,64.77f,5.76f,.023f,MINT);
            line(right?"Стой у замка. Не меняй инструмент.":"Возьми резонатор или бур. Подойди снова.",0,64.34f,5.76f,.023f,CREAM);
            pose.popPose();
        }
        if(b.key().equals("works") && u>0 && v> -6.46){
            face(b.x()+.5+dir*5.5,0,z-6.478,0);
            line("НИИ «МОРОЗ»     /     ЦЕХ  3",0,65.48f,5.9f,.032f,CREAM);
            line("1   Питание",-1.5f,64.78f,2.4f,.028f,GOLD);
            line("Нажми на ручку",-1.5f,64.34f,2.54f,.020f,MINT);
            line("2   Видеопост",1.5f,64.78f,2.62f,.028f,GOLD);
            line("Выбери другую камеру",1.5f,64.34f,2.54f,.020f,MINT);
            pose.popPose();
        }
        if(b.tour() && b.key().equals("viewer") && u>0 && v<6.45){
            face(b.x()+.5+dir*4.5,0,z+6.478,180);
            line("КНОПКА  /  БЕЗОПАСНО",0,64.56f,3.8f,.027f,GOLD);
            line("Нажми на красный колпак",0,64.08f,3.68f,.024f,MINT);
            line("пустой рукой и смотри на ящик.",0,63.74f,3.68f,.021f,WHITE);
            line("Запас бумаги в бочке.",0,63.24f,3.68f,.022f,CREAM);
            pose.popPose();
        }
        boolean solder=b.key().equals("fabricator");
        if(solder && b.tour()){
            if(u>0 && v> -4.46){
                face(b.x()+.5+dir*7,0,z-4.478,0);
                line("ПАЙКА   /   ПЛАТА ЛОГИКИ",0,64.62f,5.37f,.032f,GOLD);
                line("1   Коснись лотка пустой рукой.",0,64.09f,5.4f,.026f,WHITE);
                line("2   Открой станок и нажми «Подать детали».",0,63.61f,5.8f,.024f,MINT);
                line("3   Когда жало поднимется, забери плату.",0,63.14f,5.8f,.024f,WHITE);
                line("За спиной — ручное динамо. Держи ПКМ на ручке.",0,62.63f,5.8f,.022f,CREAM);
                pose.popPose();
            }
            return;
        }
        if((solder || b.key().equals("charger")) && u>0 && v> -4.46){
            face(b.x()+.5+dir*6,0,z-4.478,0);
            line(solder?"ПАЙКА   /   ПЛАТА":"ЗАРЯДКА   /   НАКОПИТЕЛЬ",0,64.62f,4.72f,.029f,GOLD);
            line("1   Отпусти рычаг на жёлтой стойке.",0,64.05f,4.72f,.023f,WHITE);
            line(solder?"2   Проследи за жалом над платой.":"2   Дождись полной шкалы.",0,63.6f,4.72f,.023f,MINT);
            line(solder?"3   Пустой рукой нажми на лоток.":"3   Пустой рукой сними батарею.",0,63.14f,4.72f,.023f,WHITE);
            line(solder?"Плата нужна для сложных приборов.":"С батареей в руке нажми ПКМ в воздух.",0,62.59f,4.72f,.021f,CREAM);
            pose.popPose();
        }
    }
    private void board(Street.Bay b,Street.Panel state){
        int dir=b.side();
        double v=b.z()+.5,depth=b.depth(eye.x);
        double dz=eye.z-v;
        blade(b);
        if(Math.abs(dz)>27 || Math.abs(depth)>26 || Math.abs(eye.y-63)>14)return;
        if(Math.abs(dz)<15)tradeCard(b,state,depth,dz);
        if(dir<0 && Math.abs(dz+7)<7 && depth< -1.5 && depth> -11 && Math.abs(eye.y-62)<4){
            var where=StreetReturns.locker(b.z());
            var level=Minecraft.getInstance().level;
            if(level!=null && level.hasChunkAt(where) &&
                    level.getBlockState(where).is(net.minecraft.world.level.block.Blocks.ENDER_CHEST)){
                float yaw=Math.abs(dz+7)>Math.abs(eye.x-where.getX()-.5)?(dz+7>0?0:180):90;
                face(where.getX()+.5,0,where.getZ()+.5,yaw);
                line("Личный сундук",0,62.38f,1.66f,.0215f,0xFFEAC5FF);
                line("Вещи доступны на всей улице",0,62.14f,2f,.015f,CREAM);
                pose.popPose();
            }
        }
        if(depth<-.5){
            face(b.x()+.5-dir*.516,0,v,b.yaw());
            int finish=state.finishes()[b.id()];
            String name=b.finishName(finish);
            int tint=finish==1?MINT:finish==2?GOLD:0xFFEDB5FF;
            var role=Street.role(b,state.roles()[b.id()]);
            line(TITLES[b.id()],0,65.53f,10.8f,.051f,CREAM);
            line(name+"  ·  "+role,0,64.49f,4.65f,.026f,role.startsWith("н")?RED:tint);
            if(Math.abs(dz)<18 && depth> -13){
                float c=dir*4.5f;
                if(b.lane()){
                    line(b.key().equals("dummy")?"ОЧЕРЕДЬ":"ЗАБЕГ",dir*2,63.62f,.91f,.025f,GOLD);
                    line(b.key().equals("dummy")?"УКРЫТИЕ":"ПОПЕРЁК",-dir*2,63.62f,.91f,.021f,WHITE);
                    for(int i=-2;i<=2;i+=4)line("▼",i,63.24f,.43f,.023f,GOLD);
                }
                if(b.key().equals("horn")){
                    boolean active=Minecraft.getInstance().level.getBlockEntity(b.device()) instanceof frostbases.PowerNode n &&
                        (n.dial()&7)==7;
                    line(active?"ОТБОЙ":"ВЫЗОВ",dir*2,63.62f,.91f,.025f,active?RED:GOLD);
                    line("▼",dir*2,63.24f,.43f,.023f,GOLD);
                }
                line(SIGNS[Street.district(b.row())],c,64.54f,3.8f,.028f,DISTRICT[Street.district(b.row())]);
                line(name,c,64.05f,3.7f,.023f,tint);
                String feedback=state.results()[b.id()];
                if(StreetAudition.playing(b.id()))feedback="Слушай  ·  нажми ещё раз для остановки";
                if(feedback==null || feedback.isBlank())feedback=b.lane()?"Мишень стартует с кнопок у ворот":"ПКМ по кнопке или по подписи";
                line(feedback,c,63.48f,3.7f,.020f,CREAM);
                for(int i=0;i<4;i++){
                    var x=dir*(3f+i);
                    line(switch(i){case 0->"↻";case 1->"◆";case 2->"♫";default->"↔";},x,62.93f,.74f,.042f,COLOURS[i]);
                    line(Street.CONTROL[i],x,62.48f,.925f,.023f,COLOURS[i]);
                    line("▼",x,62.16f,.53f,.02f,COLOURS[i]);
                }
                if(b.voiceButton()){
                    boolean voices=frostbases.LocalSound.enabled();
                    line(voices?"ВКЛ":"ВЫКЛ",dir*7,62.91f,.89f,.032f,voices?MINT:WHITE);
                    line("Голоса",dir*7,62.48f,.925f,.023f,WHITE);
                    line("▼",dir*7,62.16f,.53f,.02f,WHITE);
                }
                line("ПРОВЕРКА  "+b.number(),-c,64.62f,3.75f,.029f,MINT);
                var a=wrap(b.shortText());var detail=wrap(b.manual());
                float step=Math.min(.312f,(b.lane()?2.45f:2.95f)/(a.size()+detail.size()));
                float scale=Math.min(.0194f,step/11.2f);
                float y=64.16f;
                for(var s:a){line(s,-c,y,3.8f,scale,GOLD);y-=step;}
                y-=.13f;
                for(var s:detail){line(s,-c,y,3.8f,scale,WHITE);y-=step;}
                if(b.key().equals("dummy")){
                    line("Останься у ворот. Каждый запуск",-c,61.53f,3.76f,.0189f,GOLD);
                    line("даёт полный магазин и новую цель.",-c,61.26f,3.76f,.0189f,GOLD);
                }else if(b.lane()){
                    line("Для цели в броне нажми кнопку старта",-c,61.53f,3.76f,.0189f,GOLD);
                    line("со щитом в основной руке.",-c,61.26f,3.76f,.0189f,GOLD);
                }
            }
            pose.popPose();
        }else if(depth>.5){
            face(b.x()+.5+dir*.516,0,v,-b.yaw());
            line("К УЛИЦЕ   ·   "+b.number()+"   "+b.title(),0,65.53f,9f,.042f,MINT);
            String report=state.results()[b.id()];
            if(report==null || report.isBlank())report="Повтор и смена роли снаружи";
            line(report,0,64.55f,4.65f,.024f,CREAM);
            pose.popPose();
        }
    }
    private static final String[] SPANS={
        "01 – 08","09 – 16","17 – 22","23 – 30","31 – 36","37 – 40","41 – 46","47 – 58","59 – 64","65 – 72","73 – 80"
    };
    private static final String[] ADVICE={
        "Начни с мостика или настила",
        "Красная полоса для проверки. Зелёная ведёт к посту.",
        "Измени что-нибудь за стеной и проверь экран.",
        "Жёлтый старт ведёт прямо. Белый пересекает огонь.",
        "Открой дверь и посмотри, куда потянется туман.",
        "Найди вентиль со стороны медной плитки.",
        "Открой проход. Потом вернись с другой стороны.",
        "Осмотри рычаги и пройди вдоль медной линии.",
        "Отпусти жёлтый стопор для пайки и зарядки.",
        "Инструмент в руке. Карточка на зелёной дорожке.",
        "Поставь три серии рядом и выбери свою."
    };
    private void section(Street.Bay b){
        if(b.tour() || b.side()>0 || b.row()==0 || Math.abs(eye.x-139.5)>10)return;
        int n=Street.district(b.row());
        if(n==Street.district(b.row()-1))return;
        double z=b.z()+11.5;
        int s=eye.z>z?1:-1;
        if(Math.abs(eye.z-z)<.5 || Math.abs(eye.z-z)>36)return;
        face(139.5,0,z+.516*s,s==1?0:180);
        int target=s==1?n:n-1;
        line(SPANS[target],0,66.65f,4.7f,.034f,DISTRICT[target]);
        line(SIGNS[target],0,66.05f,4.73f,.045f,CREAM);
        line(s==1?ADVICE[n]:"К началу улицы   ·   вход за стендом 01",0,65.41f,4.65f,.022f,MINT);
        pose.popPose();
    }
    private static final String[] STOPS={"81   Луч   ·   82   Очередь","83   Толкатель   ·   84   Настил",
        "85   Краска   ·   86   Решётки","87   Пайка   ·   88   Копир","89   Ремонт   ·   90   Цех НИИ",
        "91   Бур   ·   92   Маячок"};
    private void intro(){
        double front=Street.ALL.get(80).z()+12.016;
        if(eye.z<front || eye.z>front+21 || Math.abs(eye.x-139.5)>12)return;
        face(139.5,0,front,0);
        line("НА СЛУХ",0,66.54f,6,.067f,WHITE);
        line("Испытательная улица",0,65.71f,5.4f,.037f,CREAM);
        line("Пройди под аркой и поверни налево",0,65.26f,5.4f,.023f,GOLD);
        line("ШЕСТЬ ОСТАНОВОК",-6.5f,64.63f,3.8f,.031f,MINT);
        for(int i=0;i<STOPS.length;i++)
            line(STOPS[i],-6.5f,64.10f-i*.39f,3.8f,.023f,i%2==0?CREAM:WHITE);
        line("Дальше — стенды 01–80. Сейф в 04.",-6.5f,61.43f,3.72f,.021f,GOLD);
        line("ПЕРВЫЙ ОПЫТ",6.5f,64.63f,3.8f,.031f,MINT);
        line("Зайди в 81 и пересеки луч.",6.5f,64.16f,3.75f,.025f,CREAM);
        line("Для хозяина он молчит.",6.5f,63.79f,3.75f,.023f,WHITE);
        line("Вернись к воротам. Нажми «Роль».",6.5f,63.31f,3.75f,.021f,RED);
        line("Снова пройди и послушай 12 секунд.",6.5f,62.94f,3.75f,.022f,WHITE);
        line("Отбой — золотая кнопка на входе.",6.5f,62.48f,3.75f,.022f,GOLD);
        line("Белая кнопка меняет только голоса.",6.5f,61.96f,3.74f,.021f,CREAM);
        line("F6   ·   переход     F7   ·   справочник",6.5f,61.45f,3.74f,.022f,MINT);
        pose.popPose();
    }
    private void arrival(){
        if(eye.z<25 || eye.z>46 || Math.abs(eye.x-139.5)>12)return;
        face(139.5,0,25.016,0);
        line("ПОЛИГОН   /   МОРОЗ",0,66.54f,6,.053f,WHITE);
        line("Испытательная улица",0,65.71f,4.8f,.032f,CREAM);
        line("Иди прямо   ·   F6 для быстрого перехода",0,65.26f,4.82f,.02f,GOLD);
        line("МАРШРУТ",-6.5f,64.63f,3.8f,.031f,MINT);
        for(int i=0;i<SPANS.length;i++){
            float y=64.14f-i*.28f;
            line(SPANS[i],-7.77f,y,1.08f,.0215f,DISTRICT[i]);
            line(Street.DISTRICTS[i],-5.91f,y,2.52f,.021f,CREAM);
        }
        line("У КАЖДОГО ВХОДА",6.5f,64.63f,3.73f,.031f,MINT);
        line("Нажми ПКМ по цветной кнопке",6.5f,64.16f,3.67f,.022f,CREAM);
        line("Повтор   ·   вернуть установку в строй",6.5f,63.66f,3.7f,.020f,MINT);
        line("Серия   ·   сменить оформление",6.5f,63.30f,3.7f,.020f,GOLD);
        line("Звук   ·   послушать прибор",6.5f,62.94f,3.7f,.020f,BLUE);
        line("Роль   ·   хозяин или нарушитель",6.5f,62.58f,3.7f,.020f,RED);
        line("Личный сундук у нечётных ворот.",6.5f,61.98f,3.7f,.022f,CREAM);
        line("F7   ·   справочник по устройствам",6.5f,61.49f,3.74f,.021f,MINT);
        pose.popPose();
    }
    static void render(RenderLevelStageEvent e){
        if(e.getStage()!=RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS)return;
        var state=Street.view();
        if(state==null || !FieldTravel.available(Minecraft.getInstance()))return;
        if(refresh)clear();
        var draw=new StreetSigns(e);
        draw.intro();
        draw.arrival();
        // A section reaches 36 blocks from z+11.5. Boards, blades and
        // their exact distance checks fit inside the same window.
        for(int i=Street.first(draw.eye.z-48);i<Street.BY_Z.size();i++){
            var b=Street.BY_Z.get(i);
            if(b.z()>draw.eye.z+36)break;
            draw.section(b);
            draw.board(b,state);
        }
        if(draw.painted)draw.buffers.endBatch();
    }
}
