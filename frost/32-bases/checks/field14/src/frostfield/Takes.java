package frostfield;

import frostbases.EquipmentSeries;
import java.util.ArrayList;
import java.util.List;
import static frostbases.EquipmentSeries.*;

/** The test field's projectionist. Timing is in ticks from first movement;
 * '*' plays the personal event associated with the take. */
final class Takes {
    record Sound(int at,String event,boolean personal){}
    record Take(String key,String title,EquipmentSeries series,String device,int length,
                int turn,String caption,List<Sound> sounds){
        String maker(){return switch(series){
            case DESPICABLE->"Грю";case PHINEAS->"Фуфелшмертц";default->"НИИ «Мороз»";
        };}
        boolean local(){return sounds.stream().anyMatch(Sound::personal);}
        String label(){
            var row=Stops.lookup(Stops.CATALOGUE,device);
            return maker()+"  /  "+(row==null?device:row.title());
        }
    }
    static final List<String> CHAPTERS=List.of("Грю · смена","Грю · пост","Грю · цех","Грю · детали",
        "Фуфел · Перри","Фуфел · кнопки","Фуфел · цех","НИИ · смена","НИИ · ловушки","НИИ · детали","НИИ · пост","НИИ · рубеж","Грю · рубеж","Фуфел · рубеж");
    static final List<Take> ALL=new ArrayList<>();
    static final List<Integer> CODES=new ArrayList<>();
    private static final java.util.Map<String,String> BY_SOUND=new java.util.HashMap<>();
    static String forSound(Stops.Stop row){return BY_SOUND.get(row.sound().getPath());}
    static int chapter(int index){return CODES.get(index);}
    static int first(int group){return CODES.indexOf(group);}
    static int locate(String key){
        for(int i=0;i<ALL.size();i++)if(ALL.get(i).key.equals(key))return i;
        return -1;
    }
    private static void shot(int group,String key,String device,int length,int turn,String effects,String label,String caption){
        var style=group>=11?EquipmentSeries.values()[group-11]:group<4?DESPICABLE:group<7?PHINEAS:STANDARD;
        var card=Stops.lookup(Stops.AUDIO,key);
        if(label.isEmpty())label=card.title();
        if(caption.isEmpty())caption=card.note();
        var list=new ArrayList<Sound>();
        if(!effects.isBlank())for(String e:effects.split(" ")){
            var parts=e.split("/");
            boolean voice=parts[1].equals("*");
            String path=voice?card.sound().getPath():"device."+style.getSerializedName()+"."+parts[1];
            list.add(new Sound(Integer.parseInt(parts[0]),path,voice));
        }
        if(locate(key)>=0 || Stops.lookup(Stops.CATALOGUE,device)==null)
            throw new IllegalStateException("Нет отдельного стенда для "+key);
        for(var s:list){
            if(s.at()<0 || s.at()>=length)throw new IllegalStateException("Момент звука "+key);
            BY_SOUND.putIfAbsent(s.event(),key);
        }
        CODES.add(group);ALL.add(new Take(key,label,style,device,length,turn,caption,List.copyOf(list)));
    }
    static {
        shot(0,"helper","core",62,-4,"1/quiet_tap 20/*","","Два работника у пульта. Проследи за бананом между ними.");
        shot(0,"gallery","core",207,15,"0/*","","Свист и подъём в лабораторию. В мире музыка звучит один раз на своё первое знакомство с этой серией.");
        shot(0,"taste","diffuser",47,14,"2/quiet_tap 12/*","","Лаборант берёт пробу и поднимает колпак. Реакция сопровождает проверку заправленного распылителя.");
        shot(0,"misfire","diffuser",56,7,"1/valve 14/*","","Выход перекрыт. Колба остаётся полной, а работник на секунду теряет самообладание.");
        shot(0,"mishap","diffuser",57,13,"1/valve 14/*","","Другая реакция на тот же отказ выпуска. Порция осталась в колбе.");
        shot(0,"laundry","vault",69,177,"1/*","","Загляни за сейф. В мире нажми по прищепке пустыми руками, присев. Музыкальную шутку можно повторить через полчаса.");
        shot(0,"proof","viewer",59,7,"0/paper_print 15/*","","Лист выходит из видеопоста. Смешная печать остаётся на экране. Сам снимок чистый.");
        shot(0,"pair","viewer",59,-9,"0/paper_print 15/*","","На отпечатке нашлось место для напарника. Присмотрись к правому краю листа.");
        shot(1,"curtain","dummy",82,126,"4/*","","Длинная проба муляжа. Облачко и заминка работника входят в одну запись. В мире удерживай Shift при проверке с тыла.");
        shot(1,"pennant","dummy",43,146,"4/*","","Пружинка на макете умеет удивлять. В мире выбери обычную проверку с тыла.");
        shot(1,"watch","horn",53,-13,"4/drill_call 18/*","","Короткий дубль для сравнения. Полный вызов и ответ услышь на стенде 81, пройдя через луч нарушителем.");
        shot(1,"salute","horn",48,10,"4/*","","Короткий дубль из архива. Тревога у ворот 81 начинается с длинной записи, после неё второй работник отвечает.");
        shot(1,"stamp","lock",48,-7,"0/access_granted 5/open 11/* 23/door_stop","","Смотри на сканер у косяка. Охранник отдаёт честь после подтверждения допуска.");
        shot(1,"winter","squall",62,-32,"5/aim 17/fix 23/freeze_shot_1 37/cool","Снежная смена","У турели Грю «Сдуватель премий» иногда дежурит работник в праздничной шапке. Смотри, как расходятся заслонки.");
        shot(1,"load","ratchet",69,-42,"3/reload 22/pawl 43/empty_feed","Последний патрон","Работник принимает новую обойму и ныряет за лотком, когда запас кончается.");
        shot(1,"evac","last_seal",65,-11,"4/evacuation 21/seal_stop","Все за шторку","Два дежурных прячутся за бронёй. На экране показан механизм шторки, без запуска заряда.");
        shot(2,"stroke","crank",47,19,"3/crank 6/* 19/pawl","","Короткая реакция на первый уверенный ход. При удержании рукояти реплики не повторяются по кругу.");
        shot(2,"cover","fabricator",70,-16,"4/solder 36/*","","Смотри на приёмный лоток. Работник отмечает готовое изделие и опускает крышку.");
        shot(2,"gauge","sluice",57,12,"3/valve 13/flow_start 17/*","","На корпусе начинают двигаться колесо и стрелка. Работник реагирует на реальное появление напора.");
        shot(2,"idea","generator",70,16,"5/engine_start 11/bulb 55/engine_stop","Есть идея","На первом пуске мастер поднимает инструмент. Над кабиной загорается лампочка.");
        shot(2,"nap","bank",80,9,"5/contact 41/cheer","Кто спал у рубильника","Под током сонный дежурный просыпается и встречает полный заряд.");
        shot(2,"filter","blower",79,178,"5/air_change 42/cartridge 57/contact","Смена фильтра","Встань сзади у привода. Работник надевает маску и проверяет пустое гнездо.");
        shot(2,"turbo","turbo",68,-9,"4/engine_start 52/engine_stop","Варежки у турбины","Зимний механик и тяжёлый маховик. Подай нагрузку и посмотри на передачу.");
        shot(2,"warning","bank",69,-9,"3/reserve 22/low 45/contact","Последнее деление","При разряде дежурный поглядывает на клемму. Когда остаётся два деления, улыбка пропадает.");
        shot(3,"drill","core",64,-6,"6/alarm 48/contact","Оба на посту","По тревоге один работник глядит на маяк, второй поднимает руки. Следи за их взглядами после отбоя.");
        shot(3,"moon","charger",80,-22,"5/contact 15/transformer 61/charged","Луна напрокат","На подвижной губке зарядника Грю спрятана крохотная Луна. Когда идёт заряд, шар вращается между вилками.");
        shot(3,"greet","vault",49,10,"0/safe_dial 5/safe_unlock 13/shelf_slide","Караул у сейфа","Проследи за ободом, парой засовов и дежурным на карауле. Открываются обе створки.");
        shot(3,"briquette","generator",49,17,"3/fuel 19/latch","Уголёк","Крышка топливника откидывается, брикет проскальзывает на колосник. Повтори ролик и проследи за противовесом.");
        shot(3,"reel","viewer",88,169,"5/crt_on 12/tuner 32/radio_lock 58/crt_off","Бобины","Плёнка идёт с катушки на катушку. Посмотри, как они набирают ход и останавливаются после отключения.");
        shot(3,"pivot","booster",78,173,"5/valve 12/flow_start 56/valve","Одна ось","За корпусом насоса ходит красная метка. Поверни его к себе передней стороной и сравни с движением поршня.");
        shot(4,"drawer","core",103,0,"1/quiet_tap 9/spring 28/* 70/quiet_tap","","Сначала из ящика показывается гость. Дождись, пока на его голову сядет шляпа.");
        shot(4,"peek","core",103,-11,"1/quiet_tap 9/spring 15/* 70/quiet_tap","","Ещё один показ. На этот раз посетитель подаёт голос до того, как на него опустилась шляпа.");
        shot(4,"escape","generator",104,-11,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/spring 41/contact 54/*","Побег из ловушки","Смотри на маленькую клетку у бутафорской кнопки. Перри достаёт до защёлки и прыгает через край лотка.");
        shot(4,"office","core",84,14,"0/*","","Первое раскрытие своей лаборатории с вывеской, аппаратурой и антенной.");
        shot(4,"ridge","core",62,-19,"0/*","","Заставка заснеженной лаборатории высоко в горах. На экране показан тот же пульт.");
        shot(4,"revenge","turbo",58,7,"1/engine_stop 8/revenge","Ответ из капота","Владелец выключил двигатель. Из корпуса появляется запасной план изобретателя.");
        shot(5,"spring","inlet",89,8,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/spring 73/spring","Кнопка на пружине","На исходе обратного отсчёта кнопка летит прямо на зрителя и возвращается на пружине.");
        shot(5,"clockwork","turbo",85,-8,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/canopy 41/spring 49/quiet_tap","Изобретение для кнопки","Шестерёнки заводят рычаг. Тот нажимает совсем крошечную кнопку.");
        shot(5,"coverup","solar",107,9,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/canopy 41/canopy 91/quiet_tap","Ещё один колпак","За каждым предохранителем скрывается следующий. Загляни под самый последний.");
        shot(5,"note","crank",85,2,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/spring 49/quiet_tap","Бумажная катастрофа","Вместо взрыва аппарат с серьёзным видом разматывает записку.");
        shot(5,"truce","vault",86,1,"1/quiet_tap 11/quiet_tap 21/quiet_tap 31/spring 64/quiet_tap","Сдаюсь","На сейфе выдвигается маленький флаг. Механизм заедает, когда флаг складывается обратно.");
        shot(5,"antenna","dispatch",78,17,"2/tuner 32/radio_lock","Эфир пойман","Следи за поворотом антенны и ходом индикатора, когда приходит сигнал.");
        shot(6,"gnome","charger",92,-22,"5/contact 13/transformer 50/charged","Гном на подработке","Взгляни на крошечный заводной ключ за спиной садового гнома. Когда зарядник закончит работу, гном помашет.");
        shot(6,"fizz","turbo",84,7,"4/engine_start 18/pawl 62/engine_stop","Три степени кипения","Пусковая стрелка подскакивает. Три поплавка ходят по очереди, а после остановки плавно оседают.");
        shot(6,"welcome","vault",48,-7,"0/safe_dial 6/safe_unlock 14/shelf_slide","Я же его закрыл","На сейфе Фуфела защёлки расходятся с небольшой заминкой одна за другой. Загляни внутрь.");
        shot(6,"backup","bank",80,13,"5/contact 24/reserve 56/low","На всякий меня","Стрелка пересекает шкалу и возвращается, когда накопитель переключается с заряда на отдачу.");
        shot(6,"clutch","patrol",81,174,"5/line_live 20/contact 40/pawl 63/line_fault","На всякий случай","Стрелка на тыльной стороне ходит вместе с рычагом спереди. Сравни три положения флажка.");
        shot(7,"drum","generator",132,16,"5/engine_start 101/engine_stop","Запуск «Мороза»","За работающим мотором по лотку ползёт шайба. Дойдя до болта, она останавливается и после выключения возвращается.");
        shot(7,"step","crank",52,-17,"3/crank 16/crank 32/pawl","Храповик","На оси деревянная втулка. При вращении привода рукоятка сохраняет вертикальное положение.");
        shot(7,"bolt","lock",52,0,"1/access_granted 6/open 20/door_stop","Отход ригелей","Сначала слышно подтверждение, затем уходит засов и открывается створка.");
        shot(7,"pump","sluice",66,15,"2/valve 13/flow_start 50/valve","Насосная","Колесо трогается только после того, как пошла вода. Сравни рывок стрелки с подачей.");
        shot(7,"shreds","shredder",58,17,"5/paper_cut 29/paper_cut","Секретный отдел","Лист подают к зубцам, на выходе появляются отдельные полоски.");
        shot(7,"screen","viewer",76,-11,"2/crt_on 16/tuner 59/crt_off","ЭЛТ и развёртка","Лабораторный видеопост с трубкой, разогревом и бегущим лучом.");
        shot(7,"turn","periscope",89,20,"5/tuner 36/pawl 61/radio_lock","Поворот оптики","Головка переходит из крайнего положения в центр и ловит новый сектор.");
        shot(7,"barrel","ratchet",60,22,"4/aim 16/fix 23/burst 35/cool","Очередь","Приёмная кассета, прицел и поочерёдный ход стволов. Поверни установку, чтобы увидеть обратную сторону.");
        shot(8,"pit","drop_floor",73,13,"4/trap_catch 13/trap_floor 52/trap_lift","Провал","Маскировка пола поворачивается вместе с половинками. Обойди механизм снизу.");
        shot(8,"push","shove",63,38,"4/trap_compress 15/trap_ram 33/trap_retract","Толчок","Пружины сжимаются перед коротким ударом. Пустое пространство впереди входит в ход поршня.");
        shot(8,"gate","cut_gate",86,-14,"4/trap_gate_warn 20/trap_gate 28/trap_gate_stop 54/trap_winch","Отсечка","Предупреждение предшествует броску решётки. Затем лебёдка поднимает прутья.");
        shot(8,"paint","paint_jet",53,21,"3/trap_catch 12/trap_paint","Метка","Следи за иглой и выдвижным соплом. На стенде краска не попадает в мир.");
        shot(8,"teeth","tines",60,-18,"4/trap_catch 13/trap_spikes","Гребёнка","Из тонкой рамки выходит ряд зубьев, затем он прячется обратно.");
        shot(9,"snow","lens",65,6,"6/quiet_tap 21/latch 37/quiet_tap 52/latch","Снег на объективе","Под открытым небом в снегопад на камере срабатывает дворник. Здесь можно разглядеть два взмаха подряд.");
        shot(9,"air","blower",92,8,"6/air_change 30/air_flap 48/quiet_tap","Выбег вентилятора","Без внешнего вала крыльчатка после выключения замедляется и в конце немного откатывается назад.");
        shot(9,"paper","grille",72,-21,"4/air_flap 31/air_change 54/air_flap","Из цеховой инструкции","Край старого листа показывает направление потока. Сравни подачу с вытяжкой и проследи за отстающим кончиком.");
        shot(9,"scope","core",102,7,"6/crt_on 28/alarm 54/power_lost 80/crt_off","Сигнал в диспетчерской","Реле срабатывает до развёртки. Дежурная сетка меняется по тревоге. После выключения остаётся тонкая полоска.");
        shot(9,"weight","turbo",96,9,"2/engine_start 30/engine_stop 64/pawl","Забытый грузик","После остановки горячего двигателя стрелка проходит ноль. С запозданием падает противовес и раскачивается брелок.");
        shot(9,"keeper","vault",60,-15,"0/safe_dial 5/safe_unlock 14/shelf_slide","Выносить первым","Заметь, как туго уходит ригель, и посмотри на внутреннюю сторону дверцы. Модель открывает обе половины.");
        shot(9,"chime","bell",82,14,"3/contact_bell 35/footfall","Хитрый звонок","Сначала молоточек отрабатывает звонок. Затем дополнительный кулачок изображает удаляющиеся шаги.");
        shot(9,"rebound","shutter",48,17,"5/access_denied","Стопор","При отказе замок коротко дёргает ригель, полотно при этом остаётся на месте.");
        shot(10,"branches","distributor",78,-9,"10/breaker_cut 25/breaker_cut 44/contact 59/contact","Рубильники","Смотри на три лампы. Сначала отключается средняя линия, потом крайняя. При возврате рукояток свет появляется в обратном порядке.");
        shot(10,"paperout","viewer",67,14,"2/crt_on 15/tuner 25/paper_print 53/latch","Контрольный отпечаток","На видеопосту загорелась трубка. После щелчка принтера в лотке появляется чистый бланк. Снимки игроков здесь не используются.");
        shot(10,"refill","diffuser",80,-14,"8/cartridge 22/valve 32/air_flap 59/valve","Заправка распылителя","Следи за уровнем в колбе. После заправки открывается кран, стрелка поднимается. При расходе смеси поплавок идёт вниз.");
        for(int i=0;i<3;i++){
            int group=i+11;String k=EquipmentSeries.values()[i].getSerializedName();
            shot(group,k+"_watch","horn",49,8,"4/watch_alarm","Сигнал тревоги","Сравни три штатные сирены. С голосами Грю на действующем посту звучит длинная тревога из двух частей.");
            shot(group,k+"_jet","torchjet",86,21,"3/jet_valve 15/jet_burst 20/jet_burst 25/jet_burst 30/jet_burst 35/jet_burst 41/cool",
                "Струя в тамбуре","Щелчок клапана. Створки раздвигаются, пока идёт подача. Возвратная пружина закрывает сопло. В тире можно прервать струю водой.");
            shot(group,k+"_rail","railgun",93,-25,"1/aim 5/rail_charge 11/rail_charge 17/rail_charge 23/rail_charge 29/rail_charge 32/fix 35/rail_charge 41/rail_shot",
                "Набор заряда","Заряд идёт от крышки к направляющим. Привод замирает до выстрела. В тире попробуй за это время уйти за опору.");
            shot(group,k+"_valve","damper",53,-18,"7/air_stop 34/air_stop","До упора","Поворот заслонки закрывает сечение. Защёлка срабатывает после перемещения створки.");
            shot(group,k+"_reverse","blower",64,10,"12/air_reverse","Реверс","Вал тормозит и раскручивается в другую сторону. При чистой тяге подача смеси молчит.");
            shot(group,k+"_burst","ratchet",63,28,"4/aim 16/fix 23/burst 36/burst 44/cool","Две подачи","Два выстрела за одну очередь. После второй очереди привод охлаждается.");
            shot(group,k+"_reload","ratchet",49,162,"5/reload 32/empty_feed","Магазин","Сначала подача заряда в лоток, затем звук взвода пустого механизма.");
            shot(group,k+"_bolts","vault",58,10,"2/safe_unlock 36/safe_close","Ригели сейфа","Отвод ригелей и опускание защёлки различаются на слух.");
        }
        for(var item:Stops.ALL)if(item.audio() && forSound(item)==null)
            throw new IllegalStateException(item.key());
    }
    private Takes(){}
}
