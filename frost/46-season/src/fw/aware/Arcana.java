package fw.aware;

/** Server rules extracted from the approved Atlas. Keys, not display indices, are saved. */
final class Arcana {
 static final String[] SCHOOL={"Мороз","Руны","Духи","Пламя","Тьма","Лечение"}, BONUS={"+10% урона копья и круга","+10% урона Импульса","+10% времени жизни двойника","Горение длится на 1 с дольше","Похищение с печатью лечит ещё на 1 HP","+10% к прямому лечению"};
 static final int[] TRACKED={40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,152,153,154,155,156,157,158,140,0,3,5,8,106,107};
 static final int[] ACTIVE={41,42,43,44,45,47,48,49,51,53,55,56,57,58,59,60,62,63,64,65,66,68,69,70,71,73,74,75,152,154,155,156,157,158};
 static final int[] CLIPS={40,41,42,43,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70,71,72,73,74,75,154,155,152,153,156,157,158};
 record Spell(int id,String key,String name,int school,String type,int price,int prep,int cooldown,int group,int range,int[] costs,int gate,int[][] needs,int[][] extra){}
 static final Spell[] spells=new Spell[159];
 static void add(Spell s){spells[s.id]=s;}
 static {
  add(new Spell(40,"magic.focus","Концентрация",0,"passive",0,0,0,0,0,new int[]{1,1},0,new int[][]{},new int[][]{}));
  add(new Spell(41,"magic.lance","Ледяное копьё",0,"active",24,13,200,24,12,new int[]{2,2},0,new int[][]{{40,1}},new int[][]{}));
  add(new Spell(42,"magic.touch","Сковывающее касание",0,"attack",14,0,160,24,3,new int[]{2,2},0,new int[][]{{40,1}},new int[][]{}));
  add(new Spell(43,"magic.wall","Ледяная стена",0,"active",26,9,300,120,5,new int[]{3,3},0,new int[][]{{41,1}},new int[][]{}));
  add(new Spell(44,"magic.circle","Морозный круг",0,"active",32,19,320,24,7,new int[]{5},0,new int[][]{{42,1}},new int[][]{}));
  add(new Spell(45,"magic.shatter","Раскол",0,"active",20,6,240,24,12,new int[]{5},0,new int[][]{{43,1},{44,1}},new int[][]{}));
  add(new Spell(46,"magic.flow","Контроль потока",1,"passive",0,0,0,0,0,new int[]{1,1,2},0,new int[][]{},new int[][]{}));
  add(new Spell(47,"magic.pulse","Импульс",1,"active",18,9,160,24,8,new int[]{2,2,3},0,new int[][]{{46,1}},new int[][]{}));
  add(new Spell(48,"magic.runeStrike","Рунный удар",1,"attack",12,0,120,24,3,new int[]{2,2},0,new int[][]{{46,1}},new int[][]{}));
  add(new Spell(49,"magic.trap","Рунная ловушка",1,"active",22,10,280,24,6,new int[]{3,3},0,new int[][]{{47,1}},new int[][]{}));
  add(new Spell(50,"magic.inscription","Начертание",1,"context",0,0,0,0,0,new int[]{2,2},0,new int[][]{{48,1}},new int[][]{}));
  add(new Spell(51,"magic.barrier","Рунный заслон",1,"active",26,0,280,120,0,new int[]{3,3},0,new int[][]{{49,1},{50,1}},new int[][]{}));
  add(new Spell(52,"magic.affinity","Сродство",2,"passive",0,0,0,0,0,new int[]{1},0,new int[][]{},new int[][]{}));
  add(new Spell(53,"magic.illusion","Иллюзорный образ",2,"active",20,0,300,0,5,new int[]{3,3},0,new int[][]{{52,1}},new int[][]{}));
  add(new Spell(54,"magic.recognition","Распознавание чар",2,"passive",0,0,0,0,0,new int[]{2},0,new int[][]{{52,1}},new int[][]{}));
  add(new Spell(55,"magic.swap","Обмен тенями",2,"active",12,0,240,0,5,new int[]{3,3},0,new int[][]{{53,1}},new int[][]{}));
  add(new Spell(56,"magic.wolf","Призрачный волк",2,"active",26,8,320,24,9,new int[]{3,3},0,new int[][]{{54,1}},new int[][]{}));
  add(new Spell(57,"magic.flock","Воронья стая",2,"active",28,11,300,24,12,new int[]{5},0,new int[][]{{55,1},{56,1}},new int[][]{}));
  add(new Spell(58,"magic.ember","Огненная искра",3,"active",18,8,140,24,11,new int[]{1,1},0,new int[][]{},new int[][]{}));
  add(new Spell(59,"magic.flare","Вспышка",3,"active",24,5,180,24,10,new int[]{2,2},0,new int[][]{{58,1}},new int[][]{}));
  add(new Spell(60,"magic.brand","Пылающий клинок",3,"attack",13,0,140,24,3,new int[]{2,2},0,new int[][]{{58,1}},new int[][]{}));
  add(new Spell(61,"magic.heat","Жар углей",3,"passive",0,0,0,0,0,new int[]{3,3},0,new int[][]{{59,1}},new int[][]{}));
  add(new Spell(62,"magic.trail","Огненный след",3,"active",24,0,280,24,0,new int[]{3,3},0,new int[][]{{60,1}},new int[][]{}));
  add(new Spell(63,"magic.meteor","Метеор",3,"active",40,28,440,24,12,new int[]{5},0,new int[][]{{61,1},{62,1}},new int[][]{}));
  add(new Spell(64,"magic.hex","Печать тьмы",4,"active",14,7,160,24,10,new int[]{1,1},0,new int[][]{},new int[][]{}));
  add(new Spell(65,"magic.drain","Похищение",4,"active",26,14,240,24,9,new int[]{2,2},0,new int[][]{{64,1}},new int[][]{}));
  add(new Spell(66,"magic.claw","Коготь тени",4,"attack",12,0,100,24,3,new int[]{2,2},0,new int[][]{{64,1}},new int[][]{}));
  add(new Spell(67,"magic.harvest","Сбор душ",4,"passive",0,0,0,0,0,new int[]{3,3},0,new int[][]{{65,1}},new int[][]{}));
  add(new Spell(68,"magic.veil","Покров тьмы",4,"active",24,0,300,120,0,new int[]{3,3},0,new int[][]{{66,1}},new int[][]{}));
  add(new Spell(69,"magic.chains","Сумрачные цепи",4,"active",30,10,320,24,9,new int[]{5},0,new int[][]{{67,1},{68,1}},new int[][]{}));
  add(new Spell(70,"magic.light","Луч света",5,"active",24,13,180,0,10,new int[]{1,1},0,new int[][]{},new int[][]{}));
  add(new Spell(71,"magic.spring","Живой источник",5,"active",30,9,300,0,9,new int[]{2,2},0,new int[][]{{70,1}},new int[][]{}));
  add(new Spell(72,"magic.artifact","Распознавание артефактов",5,"passive",0,0,0,0,0,new int[]{1},0,new int[][]{{70,1}},new int[][]{}));
  add(new Spell(73,"magic.cleanse","Очищение",5,"active",18,4,240,0,9,new int[]{3,3},0,new int[][]{{71,1}},new int[][]{}));
  add(new Spell(74,"magic.guardian","Крылья хранителя",5,"active",28,0,320,0,10,new int[]{3,3},0,new int[][]{{72,1}},new int[][]{}));
  add(new Spell(75,"magic.dawn","Второй рассвет",5,"active",42,22,520,0,0,new int[]{5},0,new int[][]{{73,1},{74,1}},new int[][]{}));
  add(new Spell(140,"fw.secret.uncommon.medic","Чумной доктор",-1,"context",0,0,0,0,0,new int[]{3,3},5,new int[][]{{96,1},{100,1}},new int[][]{{93,1}}));
  add(new Spell(152,"fw.secret.epic.rune_blade","Рунный клинок",1,"active",26,7,300,24,3,new int[]{3,3},northatlas.SeasonRates.gate(152),new int[][]{{48,1},{50,1},{9,1}},new int[][]{{42,1},{47,1},{15,1}}));
  add(new Spell(153,"fw.secret.epic.artisan","Кузнец артефактов",1,"context",0,0,0,0,0,new int[]{3,3},northatlas.SeasonRates.gate(153),new int[][]{{27,2},{5,1},{50,1}},new int[][]{{106,2}}));
  add(new Spell(154,"fw.secret.legendary.frost_lord","Повелитель мороза",0,"active",40,0,700,120,6,new int[]{5},northatlas.SeasonRates.gate(154),new int[][]{{41,2},{40,2},{0,2},{3,1},{44,1}},new int[][]{}));
  add(new Spell(155,"fw.secret.legendary.spirit_lord","Повелитель духов",2,"active",30,0,900,120,6,new int[]{5},northatlas.SeasonRates.gate(155),new int[][]{{53,1},{40,2},{107,1},{56,1}},new int[][]{}));
  add(new Spell(156,"fw.secret.legendary.pyromancer","Пиромант",3,"active",32,0,480,24,10,new int[]{5},northatlas.SeasonRates.gate(156),new int[][]{{58,2},{61,1},{63,1}},new int[][]{}));
  add(new Spell(157,"fw.secret.legendary.necromancer","Некромант",4,"active",30,0,520,24,9,new int[]{5},northatlas.SeasonRates.gate(157),new int[][]{{64,2},{67,1},{69,1}},new int[][]{}));
  add(new Spell(158,"fw.secret.legendary.light_archon","Архонт света",5,"active",34,0,560,120,10,new int[]{5},northatlas.SeasonRates.gate(158),new int[][]{{70,2},{74,1},{75,1}},new int[][]{}));
  add(new Spell(0,"fw.survival.freeze","Закалка",-1,"passive",0,0,0,0,0,new int[]{1,1,2},0,new int[][]{},new int[][]{}));
  add(new Spell(3,"fw.survival.soft_step","Лёгкая поступь",-1,"passive",0,0,0,0,0,new int[]{2,2},0,new int[][]{{0,1}},new int[][]{}));
  add(new Spell(5,"fw.survival.repair","Походный ремонт",-1,"passive",0,0,0,0,0,new int[]{2,2},0,new int[][]{{8,1}},new int[][]{}));
  add(new Spell(8,"fw.survival.porter","Носильщик",-1,"passive",0,0,0,0,0,new int[]{1,2,3},0,new int[][]{},new int[][]{}));
  add(new Spell(106,"defense.skin","Стальная кожа",-1,"passive",0,0,0,0,0,new int[]{1,1,2},0,new int[][]{},new int[][]{}));
  add(new Spell(107,"defense.crossfire","Под обстрелом",-1,"passive",0,0,0,0,0,new int[]{1,1},0,new int[][]{},new int[][]{}));
 }
 static Spell at(int i){return i>=0&&i<spells.length?spells[i]:null;}
 static boolean managed(int i){return at(i)!=null;}
 static boolean magic(int i){return i>=40&&i<=75||i>=152&&i<=158;}
 static boolean attack(int i){return i==42||i==48||i==60||i==66;}
 static boolean active(int i){return magic(i)&&(attack(i)||at(i).type.equals("active"));}
 static int clip(int id){for(int i=0;i<CLIPS.length;i++)if(CLIPS[i]==id)return i;return -1;}
 static String[] keys(){return java.util.Arrays.stream(ACTIVE).mapToObj(i->at(i).key).toArray(String[]::new);}
}
