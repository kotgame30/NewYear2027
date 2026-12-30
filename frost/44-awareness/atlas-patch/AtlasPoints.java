package northatlas;
import net.minecraft.server.level.ServerPlayer;
public final class AtlasPoints {
 public static int hardening(ServerPlayer p){return SkillData.level(p,Skill.FREEZE);}
 private AtlasPoints(){}
 public static int balance(ServerPlayer p){
  return SkillData.of(p).player(p).points(groundwork.SkillBridge.luckyPoints(p));
 }
 public static boolean chargeAlchemy(ServerPlayer p,int price){
  if(price<=0||!SkillData.active(p)||!p.getServer().isSameThread()||balance(p)<price)return false;
  var db=SkillData.of(p);
  db.player(p).alchemySpent+=price;
  db.setDirty();
  SkillPackets.send(p,0);
  return true;
 }
 public static boolean chargeMelee(ServerPlayer p,int price){
  if(price<=0||!SkillData.active(p)||!p.getServer().isSameThread()||balance(p)<price)return false;
  var db=SkillData.of(p);db.player(p).meleeSpent+=price;db.setDirty();SkillPackets.send(p,0);return true;
 }
 public static int special(ServerPlayer p,String key){
  return SkillData.of(p).player(p).special.getOrDefault(key,0);
 }
 public static boolean chargeSpecial(ServerPlayer p,String key,int from,int price){
  if(!key.startsWith("fw.spec.")||from<0||from>=3||price<=0||price>5||!p.getServer().isSameThread()||!canUse(p))return false;
  var db=SkillData.of(p);var user=db.player(p);
  if(user.special.getOrDefault(key,0)!=from||balance(p)<price)return false;
  user.special.put(key,from+1);user.specialSpent+=price;
  db.setDirty();SkillPackets.send(p,0);return true;
 }
 public static void clearSpecial(ServerPlayer p,String key,int[] prices){
  var db=SkillData.of(p);var user=db.player(p);
  var lv=user.special.remove(key);if(lv==null)return;
  for(int n=0;n<lv&&n<prices.length;n++)user.specialSpent=Math.max(0,user.specialSpent-prices[n]);
  db.setDirty();
 }
 public static int arcane(ServerPlayer p,String key){
  var s=SkillData.of(p).player(p);
  int id=SurvivalSkills.index(key);if(id>=0)return SurvivalSkills.rank(s,id);
  id=DefenseSkills.index(key);if(id>=0)return DefenseSkills.rank(s,id);
  return SkillData.retired(key)?0:s.arcana.getOrDefault(key,0);
 }
 public static int stealth(ServerPlayer p,String key){
  return SkillData.of(p).player(p).stealth.getOrDefault(key,0);
 }
 public static int spentStealth(ServerPlayer p){
  return SkillData.of(p).player(p).stealthSpent;
 }
 public static boolean chargeStealth(ServerPlayer p,String key,int from,int price){
  if(price<=0||from<0||from>=3||!SkillData.active(p)||!p.getServer().isSameThread()||balance(p)<price)return false;
  var db=SkillData.of(p);var s=db.player(p);
  if(s.stealth.getOrDefault(key,0)!=from)return false;
  s.stealthSpent+=price;s.stealth.put(key,from+1);
  db.setDirty();SkillPackets.send(p,0);return true;
 }
 public static boolean chargeArcane(ServerPlayer p,String key,int from,int price){
  if(key.startsWith("defense.")||DefenseSkills.index(key)>=0||SkillData.retired(key)||SurvivalSkills.index(key)>=0||price<=0||from<0||from>=3||!SkillData.active(p)||!p.getServer().isSameThread()||balance(p)<price||arcane(p,key)!=from)return false;
  var db=SkillData.of(p);var s=db.player(p);
  s.arcanaSpent+=price;s.arcana.put(key,from+1);
  db.setDirty();SkillPackets.send(p,0);return true;
 }
 public static void resetArcane(ServerPlayer p){
  var db=SkillData.of(p);var s=db.player(p);s.arcanaSpent=0;s.arcana.clear();db.setDirty();SkillPackets.send(p,0);
 }
 public static boolean canUse(ServerPlayer p){return SkillData.active(p);}
 public static void resetAlchemy(ServerPlayer p){
  var db=SkillData.of(p);db.player(p).alchemySpent=0;db.setDirty();SkillPackets.send(p,0);
 }
}
