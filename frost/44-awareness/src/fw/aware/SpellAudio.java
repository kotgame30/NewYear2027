package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import java.util.*;
import static fw.aware.Omen.*;

/** Author's original CC0 layers. Do not mix in the menu preview, music or a global sound source. */
final class SpellAudio {
 private record Voice(int actor,String sample){}
 private static final Map<Voice,Double> keys=new HashMap<>();
 private static final Map<Integer,SimpleSoundInstance> charges=new HashMap<>();
 private static final RandomSource random=RandomSource.create();
 static int played;
 static void reset(){
  var mgr=Minecraft.getInstance().getSoundManager();
  for(var v:charges.values())mgr.stop(v);
  charges.clear();keys.clear();
 }
 static void sweep(double at){keys.values().removeIf(t->at-t>=45||t>at+2);}
 static void cue(Omen x,double t) {
  var mc=Minecraft.getInstance();var mgr=mc.getSoundManager();
  int id=x.spell(),phase=x.phase();
  if(phase==FADE||phase==STOP||phase==RELEASE||phase==DISSOLVE&&(id==50||id==152||id==153)){
   var v=charges.remove(x.actor());if(v!=null&&phase!=RELEASE)mgr.stop(v);
  }
  if(!Arcana.magic(id))return;
  String family=SpellMesh.lib.schools()[Arcana.at(id).school()];
  String clip=family+"-"+SpellMesh.clip(id)+"-hit";
  Vec3 at=x.a();String sample;float vol,pitch=1;
  int gate=4;
  switch(phase){
   case WIND -> {sample=family+"-charge";vol=.42f;}
   case RELEASE -> {
    sample=family+"-cast";vol=Arcana.attack(id)?.26f:.52f;
   }
   case CONTACT -> {
    sample=id==56?"dark-claw-hit":clip;vol=.68f;gate=6;
    if(id==43||id==51||id==74||id==155||id==157){vol=.45f;pitch=1.08f;}
   }
   case COMMAND -> {sample=family+"-cast";vol=.39f;pitch=1.15f;}
   case IMPRINT -> {
    if(id==50||id==153||id==152&&x.target()<0){sample=family+"-charge";vol=.47f;}else{sample=clip;vol=.54f;}
   }
   case PULSE -> {sample=x.variant()==-1?family+"-hit":clip;vol=x.variant()==-1?.34f:.78f;}
   case COMBO -> {
    // Layer each pair from its two own schools. Keep it softer than a direct hit.
    if(x.variant()<1||x.variant()>=Weave.first.length)return;
    sample=family+"-hit";vol=.39f;pitch=1.13f+(x.variant()%3)*.035f;
   }
   case PASSIVE -> {sample=clip;vol=id==46?.14f:.29f;pitch=1.07f;gate=13;}
   case AURA -> {
    if(id==41||id==58&&x.variant()!=3||id==59||id==55||id==157||id==155||id==156||id==64||id==75)return;
    sample=clip;vol=.54f;
    if(id==62){vol=.32f;gate=14;}
    if(id==49){vol=.35f;pitch=1.26f;}
   }
   case LINK -> {if(id==71||id==45||id==67||id==61){vol=.30f;at=x.b();}else vol=.60f;sample=clip;}
   case STOP -> {sample=family+"-hit";vol=.28f;pitch=.71f;}
   case RECALL -> {sample=clip;vol=.3f;gate=21;}
   case INFO -> {
    if(x.variant()<0)return;
    sample=id==72?clip:"spirit-recognition-hit";vol=.23f;gate=40;
   }
   default -> {return;}
  }
  var key=new Voice(x.actor(),sample);
  if(t-keys.getOrDefault(key,-100.)<gate||mc.gameRenderer.getMainCamera().getPosition().distanceToSqr(at)>32*32)return;
  keys.put(key,t);
  var event=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosteye","arcana."+sample));
  var sound=new SimpleSoundInstance(event,SoundSource.PLAYERS,vol,pitch*(.978f+random.nextFloat()*.044f),random,at.x,at.y,at.z);
  mgr.play(sound);played++;
  if(phase==COMBO){
   int first=Weave.first[x.variant()];
   String source=SpellMesh.lib.schools()[Arcana.at(first).school()];
   var tail=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosteye","arcana."+source+"-cast"));
   mgr.playDelayed(new SimpleSoundInstance(tail,SoundSource.PLAYERS,.21f,.83f+.028f*Arcana.at(first).school(),random,at.x,at.y,at.z),2);
   played++;
  }
  if(phase==WIND)charges.put(x.actor(),sound);
 }
}
