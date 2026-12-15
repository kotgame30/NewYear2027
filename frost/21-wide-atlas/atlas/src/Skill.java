package northatlas;
final class Skill {
    record Def(String name,String item,String hint,int... steps){
        int max(){return steps.length;}
        int value(int level){return level<=0?0:steps[Math.min(level,steps.length)-1];}
    }
    static final int SCOUT=0, WINTER=1, STORM=2, FALL=3, SHIELD=4, BOW=5, TOOLS=6, FREEZE=7,
        WOOD=8, EAT=9, FIRE=10, SWEEP=11, FURNACE=12, XP=13, ENCHANT=14, LUCK=15;
    static final Def[] ALL={
        new Def("Следопыт","compass","Карта",65,80,100),
        new Def("Зимовщик","campfire","После 10 с у костра или в бане",15,25,35),
        new Def("Чутьё на метель","snowball","Атлас показывает направление",1),
        new Def("Акробатика","feather","Урон при падении",10,20,30),
        new Def("Стойкость","shield","Отключение щита",10,20),
        new Def("Быстрые руки","bow","Скорость натяжения лука",5,10),
        new Def("Бережливость","iron_pickaxe","Кирка, лопата и мотыга",5,10,15),
        new Def("Закалка","powder_snow_bucket","Набор замерзания в снегу",15,30,45),
        new Def("Лесоруб","iron_axe","Рубка брёвен топором",10,20,30),
        new Def("Быстрый перекус","bread","После 10 с вне боя",25),
        new Def("Огнестойкость","flint_and_steel","Горение после выхода из огня",15,30,45),
        new Def("Точный замах","iron_sword","Только размашистый удар",1),
        new Def("Плавильщик","furnace","Обычная печь, пока ты рядом",10,20,30),
        new Def("Охотник за опытом","experience_bottle","Не со спавнеров",5,10,20),
        new Def("Зачарователь","enchanting_table","Не меняет требование к уровню",1,2,2),
        new Def("Фартовый","gold_nugget","Пробный эффект; шанс монеты прежний",5,10,15)
    };
    static int value(int id,int level){return ALL[id].value(level);}
    static String effect(int id,int level){
        if(level<=0)return "Эффект ещё закрыт";
        int v=value(id,level);
        return switch(id){
            case SCOUT->"Радиус разведки: "+v+" блоков";
            case WINTER->"Расход сытости на спринт: −"+v+"%";
            case STORM->"Предупреждает о приближении метели";
            case FALL->"Урон от падения: −"+v+"%";
            case SHIELD->"Щит готов на "+(v==10?"0,5":"1")+" с раньше";
            case BOW->"Скорость натяжения: +"+v+"%";
            case TOOLS->"Шанс сберечь прочность: "+v+"%";
            case FREEZE->"Скорость замерзания: −"+v+"%";
            case WOOD->"Скорость рубки: +"+v+"%";
            case EAT->"Скорость перекуса: +25%";
            case FIRE->"Горение после выхода: −"+v+"%";
            case SWEEP->"Размашистый удар не заденет союзника";
            case FURNACE->"Скорость плавки: +"+v+"%";
            case XP->"Опыт за мобов: +"+v+"%";
            case ENCHANT->level==3?"Наковальня: −2, стол: 3 → 2":"Наковальня: −"+v+" ур. опыта";
            case LUCK->"Шанс избежать неприятности: "+v+"%";
            default->"";
        };
    }
}
