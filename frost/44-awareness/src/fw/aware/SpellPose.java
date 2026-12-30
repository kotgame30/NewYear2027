package fw.aware;

import net.minecraft.client.*;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.*;
import java.util.*;
import static java.lang.Math.*;
import static fw.aware.Omen.*;
import static fw.aware.SteelPaint.*;

/** Only hands are in camera space. The bolt remains a world object through impact.
 * A magic hit added to a normal attack never replaces Better Combat's swing. */
final class SpellPose {
 record Gesture(int id,double t,double pressure,double reach,double weight,boolean local){}
 static Gesture gesture(Entity actor){
  if(actor==null||!actor.isAlive()||actor.isSpectator())return null;
  double now=SteelHud.clock();
  var list=SpellView.cues;
  for(int n=list.size()-1;n>=0;n--){
   var k=list.get(n);var x=k.cue();
   if(x.actor()!=actor.getId()||!Arcana.magic(x.spell()))continue;
   int id=x.spell(),phase=x.phase();
   boolean work=phase==IMPRINT&&(id==50||id==153||id==152&&x.target()<0);
   boolean instant=Arcana.at(id).prep()==0;
   if(Arcana.attack(id)||phase!=STOP&&phase!=WIND&&phase!=RELEASE&&!work&&phase!=COMMAND)continue;
   double dt=max(0,now-k.start());
   int clip=Arcana.clip(id);var mo=SpellMesh.models.get("caster").motion[clip];
   double time,weight,push,wind;
   if(phase==STOP){
    if(dt>=x.ticks())continue;
    double unwind=ease(dt/x.ticks()),before=x.variant()/1000.;
    time=mo.release()*(.13+.87*before*(1.-unwind*.39));
    weight=(1-unwind)*ease(before*4.4);wind=ease(before*1.6)*(1.-unwind);push=0;
   }else if(phase==WIND||work){
    if(dt>x.ticks()+3)continue;
    double f=sat(dt/x.ticks());
    time=work?mo.seconds()*f:mo.release()*(.13+.87*f);
    weight=ease((dt+.5)/min(3.,x.ticks()*.36))*(work?ease((x.ticks()-dt)/3):1);
    wind=ease(f*1.6);push=ease((f-.72)/.28)*.47;
   }else{
    boolean quick=instant||phase==COMMAND;
    double start=quick?4:0;
    double recovery=id>=154?11:9;
    if(dt>=start+recovery)continue;
    double f=sat((dt-start)/recovery);
    double end=min(mo.seconds(),mo.recover()+.17);
    time=dt<start?mo.release()*(.53+.47*dt/start):mo.release()+f*(end-mo.release());
    weight=ease((1.-f)/.46)*(quick?ease((dt+.3)/2.8):1.);
    wind=(quick?ease((dt+1)/4):1)*(1.-ease(f));
    push=ease((dt-start+2.)/3)*(1.-ease((f-.23)/.77));
   }
   return new Gesture(id,time,wind,push,weight,work);
  }
  return null;
 }
 static Vec3 source(Gesture s,int hand,Minecraft mc){
  var caster=SpellMesh.models.get("caster");
  var mo=caster.motion[Arcana.clip(s.id)];
  double frame=clamp(s.t/mo.seconds(),0.,1.)*(mo.n()-1);
  int n=min(mo.n()-2,(int)frame);
  double k=frame-n;
  int i=(n*caster.parts.length+(hand>0?2:1))*13+9;
  return bone(mo.data(),i).lerp(bone(mo.data(),i+13*caster.parts.length),k);
 }
 static Vec3 bone(float[] d,int i){return new Vec3(d[i],d[i+1],d[i+2]);}
 static double width(Minecraft mc){
  return min(1.09,mc.getWindow().getWidth()/(double)max(1,mc.getWindow().getHeight())/1.65);
 }
 static void hand(RenderHandEvent e){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.getCameraEntity()!=p||!mc.options.getCameraType().isFirstPerson()||p.isUsingItem())return;
  var s=gesture(p);if(s==null)return;
  // Lower the carried item before replacing it and bring it back beneath the gloves.
  if(s.weight<.17){
   e.getPoseStack().translate(0,-s.weight*4.25,0);return;
  }
  e.setCanceled(true);if(e.getHand()!=InteractionHand.MAIN_HAND)return;
  var batch=new SpellMesh.Batch(Vec3.ZERO,65000);
  float sign=p.getMainArm()==HumanoidArm.RIGHT?1f:-1f;
  float aspect=(float)width(mc);
  batch.root.set(e.getPoseStack().last().pose()).translate(0,(float)(-.82*(1-s.weight)),0)
       .scale(sign*aspect*1.15f,1.14f,1f);
  batch.draw(SpellMesh.models.get("caster"),Arcana.clip(s.id),s.t,1);
  batch.finish(null,true);SpellView.arms++;
 }
 static void pose(PlayerModel<?> pm,LivingEntity entity){
  if(!(entity instanceof net.minecraft.world.entity.player.Player p)||p.isUsingItem())return;
  var s=gesture(p);if(s==null)return;
  // The new smithing grip takes over this third-person pose; preserve the
  // original first-person casting rig. Never add both rotations to one arm.
  if(s.id==Chapters.HALLMARK&&s.local&&ChapterView.find(p.getId(),s.id,ChapterFX.BUILD)!=null)return;
  float side=p.getMainArm()==HumanoidArm.LEFT?-1:1;
  int school=Arcana.at(s.id).school();
  float wind=(float)s.pressure,push=(float)s.reach,w=(float)s.weight;
  boolean high=s.id==63||s.id==75||s.id==43||s.id==157;
  float tilt=(float)toRadians(clamp(p.getXRot(),-50,55));
  float twist=(school==4?.45f:.32f)*wind-.58f*push;
  pm.body.yRot+=side*w*twist;pm.body.xRot+=w*(-.12f*wind+.22f*push);
  for(int j=0;j<2;j++){
   boolean right=j==0;
   var arm=right?pm.rightArm:pm.leftArm;
   float hand=right?1:-1;boolean lead=hand==side;
   float arc=high?.85f:school==5?.34f:school==4?.10f:school==2?.29f:0;
   float target=-.75f+tilt*.6f-(lead?.58f+arc:.30f+arc*.8f)*wind-(lead?.66f:.32f)*push;
   arm.xRot+=w*(target-arm.xRot);
   arm.yRot+=w*(hand*((lead?.41f:.63f)*(1-push)-.12f*wind)-arm.yRot);
   arm.zRot+=w*(hand*(-.13f-.29f*wind+.39f*push)-arm.zRot);
   arm.x+=hand*w*1.25f*push;
   arm.z+=side*hand*w*(twist*4.2f)-push*1.4f*w;
  }
  pm.rightLeg.xRot+=w*.24f*side*wind;pm.leftLeg.xRot-=w*.19f*side*wind;
  pm.jacket.copyFrom(pm.body);pm.leftSleeve.copyFrom(pm.leftArm);pm.rightSleeve.copyFrom(pm.rightArm);
  pm.rightPants.copyFrom(pm.rightLeg);pm.leftPants.copyFrom(pm.leftLeg);
 }
 static void label(GuiGraphics g,String text,int x,int y,int c,double opacity){
  if(opacity<.12)return;int w=Minecraft.getInstance().font.width(text)/2;
  g.fill(x-w-5,y-2,x+w+5,y+10,tint(0x0b1626,.62*opacity));
  g.fill(x-w-5,y-1,x-w-4,y+9,tint(c,.9*opacity));
  g.drawCenteredString(Minecraft.getInstance().font,text,x,y,tint(c,opacity));
 }
 static void hud(RenderGuiEvent.Post event){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.getCameraEntity()!=p||mc.options.hideGui||p.isSpectator()||mc.screen!=null)return;
  GuiGraphics g=event.getGuiGraphics();
  int x=g.guiWidth()/2,y=g.guiHeight()/2,lines=0;
  double now=SteelHud.clock();
  for(var k:SpellView.cues){
   Omen m=k.cue();int id=m.spell();
   if(m.actor()!=p.getId()||!Arcana.magic(id))continue;
   double age=max(0,now-k.start()),left=m.ticks()-age;
   if(left<=0)continue;
   int col=SpellScene.light(id);double fade=ease(min(age+1,left)/3);
   switch(m.phase()){
    case WIND,IMPRINT -> {
     if(m.phase()==IMPRINT&&id!=50&&id!=153&&(id!=152||m.target()>=0))continue;
     int cy=y+15;
     g.fill(x-21,cy-1,x+21,cy+2,tint(INK,.78));
     int w=(int)round(20*age/m.ticks());
     g.fill(x-w,cy,x+w,cy+1,tint(col,.91));SteelHud.spark(g,x-w,cy,col,fade);SteelHud.spark(g,x+w,cy,col,fade);
    }
    case COMBO -> {
     if(m.variant()>0&&m.variant()<Weave.names.length)label(g,Weave.names[m.variant()],x,y-39,GOLD,fade);
    }
    case INFO -> {
     if(age>=7||lines>=3||!SpellView.looking(mc,mc.level.getEntity(m.target())))continue;
     String name=switch(id){case 41->"Мороз · Трещина";case 58->"Пламя · Горение";case 64->"Тьма · Печать";default->"Яд";};
     label(g,name+"  "+String.format(Locale.ROOT,"%.1f",left/20.)+" с",x,y+24+lines++*14,col,.96);
    }
   }
  }
 }
}
