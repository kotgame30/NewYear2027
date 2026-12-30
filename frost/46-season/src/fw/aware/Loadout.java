package fw.aware;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import io.netty.buffer.ByteBuf;
import java.util.Arrays;

final class Loadout {
 // Stable save keys, distinct from the current display order.
 static final String[] oldKeys={"shadow","pierce","cloak","smoke","dash","knife","rush","mark","aid","lunge","counter","duet","charge","whirl","frostcut","cross","leap","reflect","side"};
 static final int[] oldIds={81,82,83,84,85,86,87,88,99,13,14,15,19,20,21,22,23,24,25};
 static final int[] ids=java.util.stream.Stream.of(oldIds,Arcana.ACTIVE,Defense.ACTIVE,Firearms.ACTIVE,Archery.ACTIVE,Chapters.ACTIVE).flatMapToInt(Arrays::stream).toArray();
 static final String[] keys=java.util.stream.Stream.of(oldKeys,Arcana.keys(),Arrays.stream(Defense.ACTIVE).mapToObj(northatlas.DefenseSkills::key).toArray(String[]::new),Arrays.stream(Firearms.ACTIVE).mapToObj(northatlas.FirearmSkills::key).toArray(String[]::new),Arrays.stream(Archery.ACTIVE).mapToObj(northatlas.ArcherySkills::key).toArray(String[]::new),Arrays.stream(Chapters.ACTIVE).mapToObj(Chapters::key).toArray(String[]::new)).flatMap(Arrays::stream).toArray(String[]::new);
 static int rank(ServerPlayer p,int id){
  if(Chapters.added(id))return Chapters.rankOf(p,id);
  if(northatlas.ArcherySkills.managed(id)||northatlas.FirearmSkills.managed(id)||northatlas.DefenseSkills.managed(id)||Arcana.managed(id))return Codex.rank(p,id);
  if(id>=9&&id<=27)return Melee.rank(p,id);
  if(id==99)return Alchemy.r(p,9);
  return Stealth.managed(id)?Stealth.rank(p,id):0;
 }
 static int[] ranks(ServerPlayer p){
  int[] out=new int[ids.length];for(int i=0;i<ids.length;i++)out[i]=rank(p,ids[i]);return out;
 }
 static boolean fits(int id,int slot){
  boolean listed=false;for(int active:ids)if(active==id){listed=true;break;}
  return listed&&slot>=0&&slot<4&&((Chapters.attack(id)||Firearms.attack(id)||Arcana.attack(id)||id==81||id==82||id>=13&&id<=15)==(slot==3));
 }
 static int get(ServerPlayer p,int slot){
  if(slot<0||slot>=4)return -1;
  String key=Alchemy.state(p).getString("bind"+slot);
  for(int j=0;j<ids.length;j++)if(keys[j].equals(key)&&fits(ids[j],slot)&&rank(p,ids[j])>0)return ids[j];
  return -1;
 }
 static int[] read(ServerPlayer p){return new int[]{get(p,0),get(p,1),get(p,2),get(p,3)};}
 static boolean edit(ServerPlayer p,int id,int from,int to){
  if(!fits(id,to<0?from:to)||rank(p,id)<=0||from< -1||from>3||to< -1||to>3||from==to)return false;
  int[] a=read(p);
  if((Chapters.active(id)||to>=0&&Chapters.active(a[to]))&&Mastery.busy(p)){
   Cloak.msg(p,"Завершите действие специализации");return false;
  }
  if((Chapters.magic(id)||to>=0&&Chapters.magic(a[to]))&&Magic.locked(p)){Cloak.msg(p,"Меняйте заклинания вне боя");return false;}
  if(Archery.preparing(p)&&(Archery.active(id)||to>=0&&Archery.active(a[to]))){Cloak.msg(p,"Завершите выстрел или уберите лук");return false;}
  if(Defense.acting(p)&&(Defense.active(id)||to>=0&&Defense.active(a[to])))return false;
  if(Stealth.occupied(p)&&(Stealth.managed(id)||to>=0&&Stealth.managed(a[to]))){
   Cloak.msg(p,"Завершите текущий приём");return false;
  }
  if((Arcana.magic(id)||to>=0&&Arcana.magic(a[to]))&&Magic.locked(p)){Cloak.msg(p,"Меняйте заклинания вне боя");return false;}
  if(from>=0&&a[from]!=id)return false;
  if(to<0)a[from]=-1;
  else{
   if(!fits(id,to)||a[to]==id)return false;
   for(int j=0;j<4;j++)if(a[j]==id)a[j]=a[to];
   a[to]=id;
  }
  var d=Alchemy.state(p);
  for(int i=0;i<4;i++){
   d.remove("bind"+i);
   for(int j=0;j<ids.length;j++)if(ids[j]==a[i])d.putString("bind"+i,keys[j]);
  }
  Melee.state(p).clockChanged=true;Mastery.refresh(p);
  return true;
 }
 record Request(int menu,int id,int from,int to) implements CustomPacketPayload{
  static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","skill_slot"));
  public Type<Request> type(){return TYPE;}
  static final StreamCodec<ByteBuf,Request> CODEC=new StreamCodec<>(){
   public void encode(ByteBuf b,Request v){b.writeInt(v.menu).writeInt(v.id).writeInt(v.from).writeInt(v.to);}
   public Request decode(ByteBuf b){return new Request(b.readInt(),b.readInt(),b.readInt(),b.readInt());}
  };
  void handle(ServerPlayer p){
   if(!p.isAlive()||p.isSpectator())return;
   if(menu>=0){
    if(!(p.containerMenu instanceof LabMenu m)||m.containerId!=menu||m.mode!=0||!m.stillValid(p))return;
    if(from==-14){
     SurveyRoute.openHeld(p,id);
     return;
    }
    if(from==-12||from==-13){
     SeasonScroll.request(p,m,id,from==-13,to);
    }else if(from==-11){Chapters.purchase(p,id,to);}
    else if(from==-10){Archery.learn(p,id,to);}
    else if(from==-9){northatlas.FirearmSkills.learn(p,id,to);}
    else if(from==-8){Codex.defend(p,id,to);}
    else if(from==-7){northatlas.SurvivalSkills.learn(p,id,to);}
    else if(from==-6){Stealth.learn(p,id,to);}
    else if(from==-5&&id==90&&to==0){Stealth.inspect(p);return;}
    else if(from==-2&&to==-2&&!northatlas.ArcherySkills.managed(id)&&!northatlas.FirearmSkills.managed(id)&&!northatlas.SurvivalSkills.managed(id)&&!northatlas.DefenseSkills.managed(id)){
     if(Arcana.managed(id))Codex.learn(p,id);else Melee.learn(p,id);
    }else if(from==-4&&to==-4&&Pilgrimage.index(id)>=0){
     if(!Pilgrimage.trials.containsKey(p)&&Pilgrimage.begin(p,Pilgrimage.index(id)+1)==1){p.closeContainer();return;}
    }else if(from==-3)Codex.choose(p,id,to);
    else edit(p,id,from,to);
    m.syncPoints();m.broadcastChanges();return;
   }
   if(menu==-5&&id==0&&from==0&&to==0){Firearms.readyForShots(p);return;}
   if(NightMoves.busy(p))return;
   if(menu==-4&&id==Chapters.LANTERN&&from==0&&to==0){var book=Magic.active.get(p);if(book!=null)NorthIce.light(book);return;}
   if(menu==-3&&id==38&&from==0&&to==0){Gear11.inspect(p);return;}
   if(menu==-2&&from==0&&to==0&&id>=0&&id<64){Mastery.input(p,id);return;}
   if(menu!=-1||id<0||id>=3||p.containerMenu!=p.inventoryMenu)return;
   int skill=get(p,id);if(!Stealth.ready(p,skill))return;if(Chapters.active(skill)){Mastery.cast(p,skill,Integer.signum(to));return;}if(Archery.active(skill)){Archery.cast(p,skill);return;}if(Firearms.active(skill)){Firearms.cast(p,skill,Integer.signum(to));return;}if(Defense.active(skill)){Defense.cast(p,skill);return;}if(Arcana.magic(skill)){Magic.cast(p,skill);return;}if(skill>=19&&skill<=25){Melee.cast(p,skill,Integer.signum(to));return;}
   switch(skill){
    case 83->Cloak.cast(p);
    case 84->Smoke.cast(p);
    case 85->Dash.cast(p,new Dash.Request(Integer.signum(from),Integer.signum(to)));
    case 86->Knife.start(p);
    case 87->Rush.start(p);
    case 88->Mark.cast(p);
    case 99->Elixir.aid(p);
    default->Cloak.msg(p,"Ячейка пуста");
   }
  }
 }
}
