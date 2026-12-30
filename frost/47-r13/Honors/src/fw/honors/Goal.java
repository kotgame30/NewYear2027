package fw.honors;

import java.util.Locale;
import net.minecraft.resources.ResourceLocation;

/** Wire order is fixed for protocol 1. Stable lower-case keys are used in saves. */
public enum Goal {
    LEAF(0,"Первый разворот","Открой северный атлас",1,"frostwar:northern_atlas",
        "Возьми «Атлас Северных земель» в руку и нажми ПКМ. В нём сохраняются твои открытия."),
    PINS(0,"Своя карта","Оставь 3 метки на карте",3,"minecraft:red_banner",
        "Щёлкни правой кнопкой по карте и сохрани метку. Нужны три разных места на карте одновременно."),
    LOCAL(0,"Круг знакомых","Встреть всех шестерых НПС",6,"minecraft:player_head",
        "Найди шесть жителей Северных земель. Атлас хранит их портреты и места встреч на вкладке «НПС»."),
    HIKE(0,"Долгая дорога","Пройди пешком 5 000 м",5000,"minecraft:leather_boots",
        "Пройди пять километров по суше. Учитываются обычный шаг, бег и ходьба крадучись за всё время игры."),
    BOAT(0,"Ледовый ход","Преодолей 1 000 м на лодке",1000,"minecraft:spruce_boat",
        "Пройди километр на лодке. Подойдут и вода, и ледяная трасса. Можно сделать несколько рейсов."),

    MERCURY(1,"Ниже нуля","Положи градусник на панель",1,"cold_sweat:thermometer",
        "Положи градусник Cold Sweat в одну из девяти ячеек быстрого доступа. Он измеряет температуру воздуха."),
    FUR(1,"Зимний гардероб","Надень весь меховой комплект",4,"cold_sweat:goat_fur_chestplate",
        "Заполни все четыре голубые ячейки одежды. Нужны шапка, пуховик, штаны и ботинки из козьего меха."),
    GUARD(1,"Полная готовность","Совмести мех и броню",4,"minecraft:iron_chestplate",
        "Надень полный комплект брони поверх меховой одежды. Считаются пары, например шлем и шапка. Нужны все четыре пары сразу."),
    STORM(1,"Сквозь метель","Проведи в метели 60 секунд",60,"minecraft:powder_snow_bucket",
        "Находись под открытым небом в снежной буре Weather2. Время разных метелей складывается. Надень тёплую одежду."),
    ROOF(1,"В укрытие!","Укройся во время метели",1,"minecraft:spruce_stairs",
        "Проведи секунду на улице в метель. В той же буре укройся на секунду под крышей, закрывающей тебя и четыре соседних блока."),

    HUNTER(2,"Ночной дозор","Победи 25 монстров",25,"minecraft:iron_sword",
        "Победи 25 существ категории «Монстры». Подойдут зомби, скелеты и другие противники. Учитывается личная статистика мира."),
    SHIELD(2,"Крепкая рука","Отбей щитом 50 урона",50,"minecraft:shield",
        "Заблокируй щитом 50 единиц урона. Сумма всех отражённых ударов сохраняется между боями."),
    ARROW(2,"Дальний выстрел","Срази монстра стрелой с 25 м",1,"minecraft:bow",
        "Добей монстра стрелой из лука или арбалета. В момент попадания между вами должно быть хотя бы 25 блоков."),
    GUN(2,"На мушке","Срази 10 монстров из оружия TaCZ",10,"tacz:modern_kinetic_gun",
        "Нанеси десяти монстрам последний удар пулей из огнестрельного оружия TaCZ. Учитываются твои убийства в выживании."),
    LAST(2,"На волоске","Победи с двумя сердцами или меньше",1,"minecraft:golden_apple",
        "Победи монстра в выживании, когда здоровья осталось не больше двух сердец. Дополнительные золотые сердца тоже учитываются."),

    FURNITURE(3,"Новоселье","Смастери 3 вида мебели",3,"another_furniture:spruce_chair",
        "Создай три разных предмета Another Furniture. Например, стул, стол и полку. Разные породы дерева тоже считаются."),
    COOK(3,"Своя кухня","Создай 3 кухонных предмета",3,"farmersdelight:cooking_pot",
        "Сделай кухонную плиту, котёл и разделочную доску из Farmer’s Delight. Рецепты есть в JEI."),
    SOUP(3,"Горячее меню","Попробуй 4 разных блюда",4,"farmersdelight:chicken_soup",
        "Съешь четыре разных блюда из списка Farmer’s Delight. Каждое учитывается один раз."),
    FISH(3,"Подлёдный лов","Вылови 10 рыб удочкой",10,"minecraft:fishing_rod",
        "Поймай десять рыб обычной удочкой в любом водоёме. Мусор и сокровища в улове не учитываются."),
    PET(3,"Верный друг","Приручи животное",1,"minecraft:bone",
        "Приручи волка, кошку или другое животное. Учитывается достижение Minecraft за приручение."),

    WHEEL(4,"Сила течения","Запусти водяное колесо",1,"create:water_wheel",
        "Установи водяное колесо Create и направь на него поток воды. Дождись достижения Create за водяное колесо."),
    PRESS(4,"Под давлением","Спрессуй металлический лист",1,"create:mechanical_press",
        "Подведи вращение к механическому прессу Create. Положи слиток под пресс и изготовь лист металла."),
    BRASS(4,"Золотой сплав","Получи латунный слиток",1,"create:brass_ingot",
        "Сплавь медь с цинком в нагретой чаше под механическим смешивателем Create. Забери слиток латуни."),
    STEAM(4,"Паровой век","Запусти паровой двигатель",1,"create:steam_engine",
        "Собери котёл Create, подведи тепло и воду и получи вращение от парового двигателя."),
    TRAIN(4,"Первый рейс","Собери поезд на станции",1,"create:railway_casing",
        "Построй состав на железнодорожной станции Create и заверши сборку поезда. Просто проехать пассажиром недостаточно."),

    IRON(5,"Железная жила","Добудь 32 блока железной руды",32,"minecraft:raw_iron",
        "Сломай 32 блока железной руды. Учитываются руды в камне и глубинном сланце, независимо от количества выпавших кусков."),
    TOOLS(5,"Дело мастера","Выкуй 4 железных инструмента",4,"minecraft:iron_pickaxe",
        "Изготовь железные кирку, лопату, топор и мотыгу. Инструменты можно делать в любом порядке."),
    DIAMOND(5,"Огранка","Добудь 5 блоков алмазной руды",5,"minecraft:diamond",
        "Добудь пять блоков алмазной руды в камне или глубинном сланце. Считаются блоки, а не количество выпавших алмазов."),
    ENCHANT(5,"Тайная письменность","Зачаруй 3 предмета",3,"minecraft:enchanting_table",
        "Трижды зачаруй предмет на столе зачарований. Перенос готовых чар на наковальне не учитывается."),
    BREW(5,"Первый эликсир","Свари зелье",1,"minecraft:brewing_stand",
        "Приготовь зелье и забери его из зельеварки. Учитывается достижение Minecraft за зельеварение.");

    public static final Goal[] ALL=values();
    public static final int EACH=5;
    public static final String[] GROUP={"Разведка","Зима","Бой","Дом","Механика","Ремёсла"};
    public static final String[] RANK={"Путник","Следопыт","Разведчик","Проводник","Знаток Севера","Хранитель","Легенда Севера"};
    public static final String[] KITCHEN={"Плита","Котёл","Доска"};
    public static final String[] KIT={"Кирка","Лопата","Топор","Мотыга"};
    public static final String[] DISHES={"Куриный суп","Овощной суп","Лапшичный суп","Тыквенный суп","Луковый суп","Тушёная рыба","Треска","Говядина"};
    public static final String[] SMALL_DISHES={"С курицей","С овощами","С лапшой","С тыквой","С луком","Рыба","Треска","Говядина"};
    private static ResourceLocation[] items(String mod,String... names){
        return java.util.Arrays.stream(names).map(n->ResourceLocation.fromNamespaceAndPath(mod,n)).toArray(ResourceLocation[]::new);
    }
    static final ResourceLocation[] KITCHEN_ITEMS=items("farmersdelight","stove","cooking_pot","cutting_board");
    static final ResourceLocation[] TOOL_ITEMS=items("minecraft","iron_pickaxe","iron_shovel","iron_axe","iron_hoe");
    static final ResourceLocation[] DISH_ITEMS=items("farmersdelight","chicken_soup","vegetable_soup","noodle_soup","pumpkin_soup","onion_soup","fish_stew","baked_cod_stew","beef_stew");
    private static final ResourceLocation BIOME=ResourceLocation.parse("minecraft:spyglass"), TRADE=ResourceLocation.parse("minecraft:emerald");
    public final int group,max;
    public final String key,title,shortText,how;
    public final ResourceLocation icon;
    Goal(int group,String title,String shortText,int max,String icon,String how) {
        this.group=group;
        this.title=title;
        this.shortText=shortText;
        this.max=max;
        this.icon=ResourceLocation.parse(icon);
        this.how=how;
        this.key=name().toLowerCase(Locale.ROOT);
    }
    public String[] parts(){return switch(this){case TOOLS->KIT; case COOK->KITCHEN; case SOUP->DISHES; default->null;};}
    public ResourceLocation partIcon(int index){return switch(this){case TOOLS->TOOL_ITEMS[index];case COOK->KITCHEN_ITEMS[index];case SOUP->DISH_ITEMS[index];default->icon;};}
    // Separate saved counters for activities that only exist outside the campaign.
    public String saveKey(boolean ordinary){return ordinary?switch(this){case PINS->"biomes";case LOCAL->"deals";default->key;}:key;}
    public String heading(boolean ordinary){return ordinary?switch(this){case PINS->"За горизонтом";case LOCAL->"Выгодный обмен";default->title;}:title;}
    public ResourceLocation symbol(boolean ordinary){return ordinary?switch(this){case PINS->BIOME;case LOCAL->TRADE;default->icon;}:icon;}
    public String subtitle(boolean ordinary){return ordinary?switch(this){case PINS->"Посети 3 биома";case LOCAL->"Заключи 6 сделок";default->shortText;}:shortText;}
    public String condition(boolean ordinary){
        return ordinary?switch(this){
            case PINS->"Побывай в трёх разных биомах Верхнего мира. Их отмечает достижение Minecraft «Время приключений».";
            case LOCAL->"Соверши шесть сделок с жителями деревень. Подойдёт даже один торговец, если у него хватит товара.";
            default->how;
        }:how;
    }
    public String unit(){return switch(this){case HIKE,BOAT->" м"; case STORM->" с";default->"";};}
    public String count(int n){return Math.min(n,max)+" / "+max+unit();}
}
