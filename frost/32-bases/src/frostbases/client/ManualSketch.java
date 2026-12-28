package frostbases.client;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import static frostbases.client.ManualScreen.*;
import static frostbases.client.ManualIndex.item;

/** A measured diagram has the same width as the reader. Positions are
 * integer GUI units and every item is an entry into the live recipe book. */
final class ManualSketch {
    @FunctionalInterface interface Target {boolean add(String part,int x,int y,String label);}
    static final int SHAFT=0xff87d8c6, FE=0xffffbb51, LOGIC=0xffff8774, AIR=0xff79d4fa, LOAD=0xfff8eaca;
    final GuiGraphics g;final Font f;
    final int left,w,center;
    int y;
    final boolean back;
    final Target link;
    private ManualSketch(GuiGraphics g,Font f,boolean back,int left,int y,int w,Target link){
        this.g=g;this.f=f;this.left=left;this.w=w;this.y=y;this.back=back;this.link=link;center=left+w/2;
    }
    static int draw(GuiGraphics g,Font f,String plan,boolean back,int left,int y,int w,Target link){
        var s=new ManualSketch(g,f,back,left,y,w,link);
        s.make(plan);return s.y+5;
    }
    void rect(int x,int yy,int dx,int dy,int c){g.fill(x,yy,x+dx,yy+dy,c);}
    void mark(String msg,int x,int yy,int c){g.drawString(f,msg,x-f.width(msg)/2,yy,c,false);}
    void note(String msg){
        for(var line:f.split(Component.literal(msg),w-8)){
            g.drawString(f,line,left+3,y,TEXT,false);
            y+=f.lineHeight+3;
        }
        y+=5;
    }
    void slate(int height,String head){
        rect(left,y,w,height,DARK);
        for(int x=left+5;x<left+w-2;x+=9)for(int z=y+4;z<y+height-2;z+=9)rect(x,z,1,1,0xff435151);
        rect(left+1,y+1,w-2,15,0xff304c48);
        mark(head,center,y+4,PALE);
    }
    void pin(String part,int x,int py){
        var item=item(part);
        if(item.isEmpty())return;
        boolean hot=link.add(part,x-10,py-10,item.getHoverName().getString());
        rect(x-10,py-10,20,20,hot?GOLD:0xff708477);
        rect(x-9,py-9,18,18,hot?PALE:SHADE);
        g.renderItem(item,x-8,py-8);
    }
    // A hollow shaft, a dotted command, a solid electric rail, a dashed
    // material track and a wavy fluid path are distinct without colour.
    void arrow(int x0,int x1,int yy,int colour){
        int dir=x1>x0?1:-1;
        for(int i=0;i<Math.abs(x0-x1)-2;i++){
            int x=x0+i*dir;
            if(colour==SHAFT){rect(x,yy-2,1,1,colour);rect(x,yy+2,1,1,colour);}
            else if(colour==LOGIC){if(i%4<2)rect(x,yy,1,2,colour);}
            else if(colour==LOAD){if(i%8<5)rect(x,yy,1,2,colour);}
            else if(colour==AIR)rect(x,yy+(int)Math.round(1.7*Math.sin(i*.62)),1,2,colour);
            else rect(x,yy,1,2,colour);
        }
        for(int i=0;i<5;i++){rect(x1-i*dir,yy-i,1,2,colour);rect(x1-i*dir,yy+i,1,2,colour);}
    }
    void chain(int color,String header,String... pieces){
        int n=pieces.length,span=Math.min(w-8,n*109);
        int start=center-span/2,step=span/n;
        int py=y+11;
        for(int i=0;i<n;i++){
            int x=start+step/2+i*step;
            if(i+1<n)arrow(x+12,x+step-13,py,color);
            String[] part=pieces[i].split(" ",2);
            pin(part[0],x,py);
            mark(part[1],x,py+14,LOAD);
        }
        y+=41;
    }
    void flow(int color,String header,String... parts){
        int start=y;
        slate(58,header);
        y+=18;chain(color,header,parts);y=start+64;
    }
    void bell(){
        int h=126;slate(h,back?"Над дверью · внутри стены":"Вход · взгляд из комнаты");
        int x=center-44,z=y+42;
        for(int i=-1;i<=4;i++)for(int j=0;j<4;j++){
            int left=x+i*22-11,top=z+j*19-9;
            rect(left,top,21,18,j==0?0xff79684c:0xff475351);
            rect(left+2,top+2,17,1,0xff8a805f);
            rect(left+2,top+4,17,1,0xff5b5950);
        }
        // Exactly two cells of door and a completely free lintel feeler.
        rect(x-10,z+10,20,38,0xffc69452);rect(x-9,z+11,18,36,0xff805333);
        for(int i=0;i<3;i++)rect(x-8+i*6,z+12,4,34,0xffa2703d);
        rect(x-10,z+17,20,2,0xff503d2c);rect(x-10,z+39,20,2,0xff503d2c);
        rect(x+4,z+27,4,3,GOLD);
        if(back){
            for(int i=0;i<4;i++)pin("cable",x+i*22,z);
            arrow(x-4,x+70,z-15,LOGIC);
            mark("1",x,z+52,GOLD);mark("4",x+66,z+52,GOLD);
            mark("К чаше",x+106,z-4,PALE);
            mark("Кабель идёт через перемычку над дверью",center,y+110,PALE);
        }else{
            pin("trip",x,z);pin("bell",x+66,z);
            rect(x-1,z+9,3,7,FE);
            rect(x+1,z+15,4,2,FE);
            mark("Язычок",x-67,z+13,GOLD);arrow(x-47,x-6,z+17,LOGIC);
            mark("1",x,z-20,GOLD);mark("2",x+66,z-20,GOLD);
            mark("Чаша",x+107,z-4,PALE);
            mark("Под язычком оставь воздух",center,y+110,PALE);
        }
        y+=h+6;
        note(back?"Здесь снята внешняя обшивка. Провод лежит в самой стене. На первом участке висит концевик, на четвёртом звонок. Поставь их со стороны комнаты.":"1. Над верхней половиной двери находится первый кабель. Прикрепи концевик к той грани этого кабеля, которая смотрит на тебя.");
        if(!back)note("2. Переведи взгляд на три блока вправо и закрепи чашу. Переверни схему, чтобы увидеть скрытые за приборами четыре участка кабеля.");
    }
    void energy(){
        int h=112;slate(h,back?"Сверху · за корпусами":"Вид из комнаты");
        int x=center-71,z=y+40;
        if(back){
            for(int i=0;i<5;i++)pin("cable",x+i*35,z);
            pin("crank",x,z+27);pin("cell",x+70,z+27);pin("lamp",x+140,z+27);
            arrow(x+3,x+138,z-16,FE);
            mark("Тыл к кабелю",x+4,z+44,PALE);
            mark("Лицом к тебе",x+134,z+44,PALE);
        }else{
            pin("crank",x,z);pin("cell",center,z);pin("lamp",x+140,z);
            arrow(x+15,center-15,z,FE);arrow(center+14,x+126,z,FE);
            mark("Рукоять",x,z+15,PALE);mark("Запас",center,z+15,PALE);mark("Свет",x+140,z+15,PALE);
            mark("×",center,z-21,LOGIC);
            mark("Сверху нет контакта",center,z+44,LOGIC);
        }
        y+=h+5;
        note(back?"Обе крайние машины повернуты к комнате. Задние гнёзда выходят на общую шину. У ячейки работает и боковой контакт. Для короткой линии убери лишние участки кабеля.":"Крути рукоять. Часть энергии уйдёт на свет, остаток сохранится. Посмотри с обратной стороны, чтобы увидеть электрические контакты.");
    }
    void room(){
        int py=y,h=120;slate(h,back?"Высокий порог · вид сбоку":"Низкий выход · вид сбоку");
        int x=center-76,ground=py+92;
        rect(x,ground,169,7,0xff87938c);
        rect(x,ground-54,9,54,0xff87938c);
        rect(x+9,ground-34,137,34,0xff226285);
        rect(x+9,ground-34,137,2,AIR);
        for(int j=0;j<2;j++)for(int i=0;i<8;i++){
            rect(x+10+17*i,ground-17*(j+1),1,17,0xff3d8aa6);
            rect(x+10+17*i,ground-17*(j+1),17,1,0xff3d8aa6);
        }
        int sill=back?17:0;
        rect(x+146,ground-sill,8,sill,0xff87938c);
        rect(x+146,ground-55,8,18-sill,0xff87938c);
        rect(x+147,ground-37-sill,2,36,ROPE);
        arrow(x+113,x+185,ground-8-sill,AIR);
        pin("sluice",x+2,ground-10);pin("cistern",x-24,ground-10);
        mark("Вентиль",x-24,ground-33,PALE);
        mark("Воздух",center,ground-50,PALE);
        mark(back?"Останется один ряд":"Вода уйдёт до пола",center,ground+12,GOLD);
        y+=h+6;
        note("Слева бак и доступ с сухой стороны. Справа показан открытый проём. Посмотри оба положения порога. От его высоты зависит, какую часть воды можно вернуть.");
    }

    void press(){
        int h=133;
        slate(h,back?"Пайка · за станцией":"Рабочий ход · сбоку");
        int x=center-31,z=y+34;
        if(back){
            for(int i=-2;i<=2;i++)pin("cable",center+i*22,z);
            pin("generator",center-44,z+23);pin("fabricator",center+44,z+23);
            arrow(center-31,center+31,z+24,FE);
            mark("Задние контакты",center,z+42,FE);
            pin("substrate",center-72,z+70);pin("minecraft:redstone",center-24,z+70);
            pin("minecraft:gold_nugget",center+24,z+70);pin("board",center+72,z+70);
            arrow(center+38,center+57,z+70,LOAD);
            mark("Топливо",center-93,z+19,GOLD);
            mark("Платы",center+88,z+19,GOLD);
        }else{
            pin("create:water_wheel",x-56,z);
            pin("create:shaft",x-19,z);pin("create:mechanical_press",x+19,z);
            arrow(x-44,x-31,z,SHAFT);arrow(x-7,x+7,z,SHAFT);
            rect(x+7,z+12,24,24,0xff435551);
            rect(x+18,z+12,2,13,LOAD);rect(x+13,z+23,12,2,LOAD);
            mark("Зазор в 1 блок",x+80,z+20,LOAD);
            pin("create:basin",x+19,z+48);
            mark("Чаша",x+62,z+46,LOAD);
            pin("create:copper_sheet",x-65,z+48);
            pin("minecraft:brick",x-43,z+48);
            pin("minecraft:redstone",x-21,z+48);arrow(x-9,x+7,z+48,LOAD);
            pin("substrate",x+19,z+75);
            mark("2 подложки",x+80,z+73,LOAD);
        }
        y+=h+5;
        note(back?"Проложи сеть позади корпусов. Лист нужен в чаше, подложка нужна в станции. Если нижний выход свободен, готовые платы можно забирать автоматически.":"Под участком для хода штампа сначала поставь опору. Получишь лист из слитка. Затем замени опору чашей и брось в неё все три материала.");
    }
    void feed(){
        int h=129;slate(h,back?"Подача · с тыла":"Подача · сбоку");
        int x=center-46,z=y+31;
        String[] parts={"minecraft:hopper","fabricator","create:chute","minecraft:barrel"};
        String[] names={"Сырьё сверху","Пайка","Выход вниз","Платы в бочке"};
        for(int i=0;i<4;i++){
            int py=z+24*i;
            pin(parts[i],x,py);
            mark(names[i],x+75,py-4,PALE);
            if(i<3){rect(x,py+10,1,6,LOAD);rect(x-1,py+12,3,1,LOAD);}
        }
        if(back){pin("cable",x-56,z+24);arrow(x-44,x-13,z+24,FE);}
        y+=h+6;
        note(back?"Подведи ток сзади. На нижней стороне уже висит жёлоб. Если бочка забита, освободи её и дождись, пока жёлоб потянет следующую партию.":"Собирай снизу вверх. Направь воронку вниз. Сделай плату вручную, выбери работу на линии, а затем подай сырьё.");
    }
    void strokeDiagram(String plan){
        var type=frostbases.PowerType.valueOf(plan.toUpperCase(java.util.Locale.ROOT));
        if(back){
            flow(FE,"Питание · общий провод","cell Запас","cable Кабель",plan+" Привод");
            note(switch(type){
                case DROP_FLOOR -> "Кабель подходит с любой боковой стороны. Оставь под настилом пустоту. Для пары соедини обе секции и выбери одну линию.";
                case CUT_GATE -> "Подвод к низу стойки, сбоку или под полом. Обе скобы остаются доступны. На верхней кассете гнезда нет.";
                case TINES -> "Подведи питание снизу либо с узкого торца. Прорези должны пересекать путь.";
                default -> "Гнездо с тыла и под корпусом. Метку направления проверь при установке. Ключ поворачивает только снятый с охраны прибор.";
            });
            flow(LOGIC,"Вариант · внешний спуск","beam Луч","cable Линия",plan+" Привод");
            note("Выбери «По тревоге», сверь общий номер у обоих приборов и снова взведи. Один свежий сигнал даст один ход, если рядом с приводом уже стоит чужой. Для местного спуска верхней схемы достаточно.");
            return;
        }
        slate(92,"Слева · ожидание    Справа · ход");
        TrapCard.diagram(g,type,center-78,y+24,frostbases.TrapGeometry.REST,false,true);
        TrapCard.diagram(g,type,center+21,y+24,frostbases.TrapGeometry.STRIKE,false,true);
        arrow(center-17,center+16,y+50,FE);y+=97;
        note(switch(type){
            case DROP_FLOOR -> "Створки падают вдоль стен. Освободи пространство между ними. Снизу видна красная скоба.";
            case CUT_GATE -> "Красная планка уходит вниз между двумя стойками. Чтобы поднять её, держись за боковую скобу.";
            case SHOVE -> "Плита идёт по прямой. Подготовь мягкое приземление сбоку от мостика. Сам привод не наносит рану.";
            case PAINT_JET -> "Сопло выпускает краску на высоте ботинка. Питание и краситель нужны отдельно. Вода смоет след с ног.";
            default -> "Ступай только после того, как кончики уйдут в прорези. Дуга показывает, как перепрыгнуть.";
        });
        if(type==frostbases.PowerType.PAINT_JET)
            flow(LOAD,"Заправка при снятой охране","minecraft:red_dye Краска","paint_jet Сопло");
        note("Переверни схему, чтобы посмотреть подключение.");
    }
    void make(String plan){
        switch(plan){
            case "drop_floor","shove","tines","cut_gate","paint_jet" -> strokeDiagram(plan);
            case "door" -> bell();
            case "light" -> energy();
            case "water" -> room();
            case "shop" -> press();
            case "feed" -> feed();
            case "home" -> {
                if(back){
                    flow(LOAD,"Выход с добычей","lock_probe Замок","vault Сейф","minecraft:chest Добыча");
                    note("Проверяй путь от замка до выхода. Для вскрытия придётся оставаться у сейфа. Подготовь отход и место в инвентаре заранее.");
                }else{
                    flow(LOAD,"Постройка и границы","core Ядро","builders_chalk Разметка","vault Сейф");
                    note("Выбери место внутри дома. Осмотри границы, затем поставь сейф в глубине. Оставь место перед створкой и защити подход.");
                }
            }
            case "watch" -> {
                if(back){
                    flow(FE,"Заряд перед выходом","generator Источник","cable Провод","charger Зажим","finder Приёмник");
                    note("Убедись, что индикатор заряда растёт. Сними приёмник и проверь связь у самого дома. Только потом иди на дальнюю проверку.");
                }else{
                    flow(LOGIC,"От входа до поля","watch Сектор","patrol Пост","dispatch Эфир","finder Приёмник");
                    note("Сигнал идёт по линии до поста и передатчика. Последний участок до полевого прибора проходит по радио. Не забудь про питание дома.");
                }
            }
            case "wireless" -> {
                if(back){
                    flow(LOAD,"Один отпечаток","minecraft:paper Бумага","viewer Экран","lens Камера");
                    note("Заложи бумагу у экрана. Проверь, что видишь нужную сцену. Если связи нет, бумага сама не превратится в снимок.");
                }else{
                    flow(LOGIC,"Что видел объектив","lens Камера","dispatch Связь","viewer Экран");
                    note("Проверь питание камеры. Начни с кабеля и живого изображения. Отдельно проверь дальнюю связь. В стене сигнал слабеет.");
                }
            }
            case "shaft" -> {
                if(back){
                    flow(SHAFT,"Передача на соседнюю ось","create:shaft Вал","create:cogwheel Зубья","create:cogwheel Зубья","create:shaft Вал");
                    note("На соседних параллельных осях малые шестерни вращаются в разные стороны. Одна из них должна быть соединена с колесом.");
                }else{
                    flow(SHAFT,"От колеса к штампу","create:water_wheel Колесо","create:shaft Вал","create:mechanical_press Пресс");
                    note("Поток идёт по одной стороне колеса. Выведи вал из центра колеса в боковой разъём пресса. У всех ось лежит на одной прямой.");
                }
            }
            case "clutch" -> {
                if(back){
                    flow(LOGIC,"Когда кожух поднят","minecraft:spruce_trapdoor Люк","trip Контакт","minecraft:redstone Пыль","create:clutch Муфта");
                    note("Контакт замкнут, красная пыль светится. Муфта разомкнула привод. Если люк не закрывается, отнеси дорожку пыли в сторону.");
                }else{
                    flow(SHAFT,"Когда кожух опущен","create:shaft Вал","create:clutch Муфта","create:shaft Вал","create:mechanical_press Пресс");
                    note("На муфте нет красного сигнала. Вращение проходит насквозь. Теперь переверни схему и подними кожух.");
                }
            }
            case "reverse" -> {
                flow(SHAFT,"Привод · крыльчатка к корпусу","create:shaft Вал","create:gearshift Реверс","create:encased_fan Обдув","blower Машина");
                if(back){
                    flow(AIR,"Вытяжка","grille Приём","duct Канал","blower Сбор","air_filter Фильтр");
                    note("Рычаг на переключателе передач разворачивает поток. По ленте у решётки проверь, что тяга направлена внутрь.");
                }else{
                    flow(AIR,"Подача","blower Машина","duct Канал","damper Заслонка","grille Выход");
                    note("Если решётка тянет в себя, переключи направление вращения рычагом. Не путай остановку вала и обратную тягу.");
                }
            }
            case "air" -> {
                if(back){
                    flow(AIR,"От помещения до фильтра","grille Приём","damper Заслонка","duct Канал","blower Вытяжка");
                    note("Осмотри нижнюю секцию машины. Поставь чистый фильтр. Дай вытяжке поработать. Проверь остаток взвеси у выхода.");
                }else{
                    flow(AIR,"От машины в комнату","blower Машина","duct Канал","damper Заслонка","grille Выход");
                    note("Открой заслонку. Посмотри, куда отклонена лента. Сначала проверь одну ветку. Откроешь вторую, и порция разделится.");
                }
            }
            case "guest" -> {
                if(back){
                    flow(LOAD,"По пути поставщика","hatch Вход","minecraft:coal Топливо","generator Загрузка");
                    note("Проведи гостя по маршруту до прибора. Разрешение сдать груз и право пройти мимо охраны проверяются отдельно.");
                }else{
                    flow(LOGIC,"Доступ по месту","pass Пропуск","hatch Дверь","lancer Охрана");
                    note("Передай пропуск у двери. Проверь срок. За дверью осмотри все огневые точки на маршруте. Оформи белый проход заранее.");
                }
            }
            case "snow" -> {
                if(back){
                    flow(FE,"Стражу нужна отдельная мощность","cell Батарея","cable Провод","sentry Сопло");
                    flow(LOAD,"На полу · питание не нужно","minecraft:string Нить","snare Петля");
                    note("У аккумулятора свободен бок, у снегомёта гнездо сзади. Оставь подвод для отдельной линии, если хочешь повесить ещё и световую нить. Петля работает самостоятельно.");
                }else{
                    flow(LOAD,"Проверка с настоящим снежком","minecraft:snowball Снежок","sentry Страж","minecraft:armor_stand Мишень");
                    note("Целься вдоль свободного прохода. Оставь между стойкой и соплом два пустых блока. Переверни схему, чтобы посмотреть подключение и вариант без электричества.");
                }
            }
            case "gun" -> {
                if(back){
                    flow(FE,"С тыла · энергия","battery Запас","cable Шина","lancer Приём");
                    flow(LOAD,"С тыла · магазин","round Заряд","lancer Лоток");
                    note("Сначала переведи установку в безопасное положение. Подойди сзади. Для первого прогона оставь магазин пустым и работай в учебном режиме.");
                }else{
                    flow(LOGIC,"Спереди · свободный сектор","lancer Ствол","minecraft:armor_stand Мишень","minecraft:stone Упор");
                    note("Проверь стойку в учебном режиме. Поставь между ней и стволом сплошной блок. Убедись, что сопровождение прервалось. Убери мишень перед дежурством.");
                }
            }
            case "priority" -> {
                if(back){
                    flow(FE,"Линия выхода отдельно","crank Динамо","battery Запас","cable Провод","lamp Выход");
                    flow(AIR,"Дым уходит в фильтр","grille Приём","duct Канал","blower Тяга","air_filter Фильтр");
                    note("Подай аварийную команду при работающем свете. Погаснуть должна только рабочая лампа за верхним выходом щитка.");
                }else{
                    flow(FE,"Отвод к верхней клемме","battery Запас","distributor Щиток","cable Провод","fabricator Пайка");
                    flow(LOGIC,"Аварийный останов","minecraft:lever Рычаг","minecraft:redstone Сигнал","distributor Щиток");
                    note("На рабочем ответвлении зажим и станция. Для выбора важной нагрузки разреши ей расход резерва. Переверни, чтобы посмотреть второй контур.");
                }
            }
            case "coupling" -> {
                if(back){
                    flow(SHAFT,"Получаем ток · в одну сторону","create:water_wheel Колесо","create:shaft Вал","create_new_age:generator_coil Катушка","create_new_age:carbon_brushes Щётки");
                    flow(FE,"Плоским торцом к переходнику","create_new_age:carbon_brushes Щётки","inlet Приём","cable Бок","battery Запас");
                    note("Окружи катушку рамкой из магнетита. Сними показания сначала без нагрузки, затем с одной лампой.");
                }else{
                    flow(FE,"Запускаем мотор","battery Запас","cable Бок","inlet Выдача","create_new_age:basic_motor Мотор");
                    flow(SHAFT,"Механическая часть","create_new_age:basic_motor Мотор","create:shaft Вал","create:clutch Муфта","create:mechanical_press Пресс");
                    note("У мотора один торец принимает ток, второй отдаёт вращение. Чтобы получить ток с вала, переверни страницу.");
                }
            }
            case "wall" -> {
                if(back){
                    flow(LOGIC,"Защитить слабое место","masonry Стена","geophone Датчик","cable Провод","horn Рупор");
                    note("Датчику и рупору нужно питание. Прикрой их со стороны улицы. Оставь место изнутри, чтобы подобраться к клеммам.");
                }else{
                    flow(LOAD,"Дороже замедлить, чем заметить","timber Дерево","masonry Кладка","concrete Бетон","steel Сталь");
                    note("Наращивай прочность в порядке слева направо. Закрой полосу на высоту человека. Проверь углы, верх двери и пол.");
                }
            }
            case "recover" -> {
                if(back){
                    flow(LOGIC,"Пока топка погасла","minecraft:spruce_door Дверь","trip Контакт","cable Провод","bell Чаша");
                    note("Пусть помощник откроет дверь, пока ты у чаши. Если условие тревоги исключает своих, обговорите проверку заранее.");
                }else{
                    flow(LOAD,"Сначала верни доступ","repair_kit Ремонт","core Ядро","vault Сейф");
                    note("Закрой проход, проверь границы дома и состояние ядра. При отключении сети попробуй открыть сейф штатно.");
                }
            }
            case "evac" -> {
                if(back){
                    flow(LOAD,"После осадки","repair_kit Ремонт","core Ядро","vault Сейф");
                    note("Дождись тишины. Проверь проходы и подойди со стороны уцелевшей стены. Начни с ядра и убедись, что обратный путь остаётся свободен.");
                }else{
                    flow(LOAD,"До пуска","cassette Кассета","last_seal Пульт","hatch Выход");
                    note("Сначала пройди весь путь наружу без кассеты. Убедись, что выход работает и при остановке общей сети. Обрушение разрушит постройку.");
                }
            }
            default -> {
                if(back){
                    flow(LOGIC,"Проверка команды","trip Вход","cable Линия","bell Ответ");
                    note("Подай пробу со стороны контакта. Если на том конце тишина, проверь имя и номер линии, затем её физический путь.");
                }else{
                    flow(FE,"Проверка под нагрузкой","crank Источник","tester Щуп","battery Запас","lamp Расход");
                    note("Сними показание на выходе источника, потом у потребителя. Щуп держи в руке. Это точка измерения, ставить его в разрыв кабеля не нужно.");
                }
            }
        }
    }
}
