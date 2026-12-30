package fw.aware;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** A private snapshot of the four assigned slots, only on changes. Ordinary
 * skill ranks, time left and skill prices remain server-authoritative. */
record SteelTimers(int first,int second,int third,int attack) implements CustomPacketPayload {
 static final Type<SteelTimers> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath("frosteye","steel_timers"));
 @Override public Type<SteelTimers> type(){return TYPE;}
 static final StreamCodec<ByteBuf,SteelTimers> CODEC=StreamCodec.composite(
  ByteBufCodecs.VAR_INT,SteelTimers::first,ByteBufCodecs.VAR_INT,SteelTimers::second,
  ByteBufCodecs.VAR_INT,SteelTimers::third,ByteBufCodecs.VAR_INT,SteelTimers::attack,SteelTimers::new);
 int data(int slot){return switch(slot){case 0->first;case 1->second;case 2->third;default->attack;};}
 // Two eleven-bit tick fields cover camouflage (1,500 ticks), the ninth ID bit uses bit 31 (preserve the existing follow-up bit).
 static int pack(int skill,int total,long remaining){
  if(remaining<=0||total<1||(skill<13||skill>25)&&(skill<81||skill>88)&&!Chapters.active(skill)&&!Arcana.active(skill)&&!Archery.active(skill)&&!Firearms.active(skill)&&!Defense.active(skill))return 0;
  return (skill&255)<<22|(skill&256)<<23|Math.min(total,2047)<<11|Math.clamp(remaining,1,2047);
 }
 static int id(int code){return (code>>>22&255)|(code>>>23&256);}
 static boolean followUp(int code){return (code&0x40000000)!=0;}
 static int length(int code){return code>>>11&2047;}
 static int left(int code){return code&2047;}
 static int slot(ServerPlayer p,int slot,long now){
  int id=Loadout.get(p,slot);
  if(Chapters.active(id))return Mastery.timer(p,id,now);
  if(Archery.active(id))return Archery.timer(p,id,now);
  if(Firearms.active(id))return Firearms.timer(p,id,now);
  if(Defense.active(id))return pack(id,Defense.cooldown(id),Defense.until(p,id)-now);
  if(Arcana.active(id)){
   int code=pack(id,Arcana.at(id).cooldown(),Codex.time(p,id)-now);
   var m=Magic.active.get(p);
   if(code!=0&&m!=null&&id>=155&&id<=158&&(m.commands&(1<<(id-155)))!=0)code|=0x40000000;
   return code;
  }
  var d=p.getPersistentData();
  if(id>=81&&id<=88){
   long left=d.getLong(Stealth.COOLDOWNS[id-81])-now;
   int duration=switch(id){
    case 81->160;case 82->140;case 83->Cloak.span(p,left);case 84->Smoke.COOLDOWN;
    case 85->240;case 86->200;case 87->360;default->900;
   };
   if(id==85||id==87){
    long shared=Math.max(d.getLong("fwSharedDashUntil"),d.getLong("fwStealthAfterMelee"))-now;
    if(shared>left)return pack(id,200,shared);
   }
   return pack(id,Trail.span(p,id,duration),left);
  }
  if(id<13||id>25)return 0;
  int duration=Melee.cooldown(id,Melee.rank(p,id));
  long left=p.getPersistentData().getLong("fwMelee"+id)-now;
  if(id==19||id==23||id==25){
   long shared=d.getLong("fwSharedDashUntil")-now;
   if(shared>left&&shared>0)return pack(id,200,shared);
  }
  return pack(id,Trail.span(p,id,duration),left);
 }
 static SteelTimers snapshot(ServerPlayer p){
  long t=Melee.now(p);
  return new SteelTimers(slot(p,0,t),slot(p,1,t),slot(p,2,t),slot(p,3,t));
 }
 static void sync(ServerPlayer p,Melee.State s){
  if(!s.clockChanged||p.connection==null||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
  s.clockChanged=false;
  PacketDistributor.sendToPlayer(p,snapshot(p));
 }
}
