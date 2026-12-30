package fw.aware;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.*;
import static fw.aware.SteelPaint.*;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class SteelHud {
 static double clock(){
  var mc=Minecraft.getInstance();
  return mc.level==null?0:mc.level.getGameTime()+(double)mc.getTimer().getGameTimeDeltaPartialTick(false);
 }
 static void spark(GuiGraphics g,int x,int y,int c,double a){
  if(a<=.01)return;
  g.fill(x-2,y,x+3,y+1,tint(c,.86*a));g.fill(x,y-2,x+1,y+3,tint(c,.86*a));
  g.fill(x,y,x+1,y+1,tint(WHITE,a));
 }
 static void stamina(GuiGraphics g,int x,int y,int w){
  double t=clock(),age=t-SteelView.restored;
  if(SteelView.breath>0&&t-SteelView.breath<10&&t>=SteelView.breath){
   double u=(t-SteelView.breath)/10;
   int edge=x+(int)(w*ease(u));
   spark(g,edge,y,IVORY,Math.sin(Math.PI*u)*.94);
   g.fill(Math.max(x,edge-8),y,edge,y+1,tint(JADE,Math.sin(Math.PI*u)*.66));
  }
  if(SteelView.planted>=0&&t-SteelView.planted<9&&Minecraft.getInstance().player.isBlocking()){
   double u=sat((t-SteelView.planted)/9.);
   double a=Math.sin(Math.PI*u);
   int cx=x+w-5;
   spark(g,cx+(int)(4*(ease(u)-1)),y,GOLD,a);
   spark(g,cx-(int)(4*(ease(u)-1)),y,IVORY,a);
  }
  if(SteelView.tempoEnd>t){
   double left=(SteelView.tempoEnd-t)/60;int length=(int)Math.ceil(w*left);
   int hot=tint(GOLD,sat(7*left));
   g.fill(x+w-length,y+2,x+w,y+3,hot);
   spark(g,x+w-length,y+2,GOLD,sat(8*left));
  }
  if(SteelView.restored>0&&age>=0&&age<14){
   int px=x+(int)(w*ease(age/11));double fade=1-ease((age-5)/8);
   g.fill(x,y-1,x+w,y+2,tint(JADE,fade*.33));
   for(int j=0;j<4;j++)spark(g,px-j*4,y-(j%2)*2,JADE,fade*(1-.18*j));
  }
 }
 // Only the cooling-down techniques appear. The row hugs the end of the
 // hotbar opposite the off-hand. Reflow follows the outgoing icon's fade.
 private record Watch(int id,double since,double until,int span,boolean followUp){}
 private static final Watch[] timers=new Watch[4];
 static void reset(){java.util.Arrays.fill(timers,null);}
 static void update(SteelTimers msg){
  double t=clock();
  for(int j=0;j<4;j++){
   int code=msg.data(j);
   if(code==0){timers[j]=null;continue;}
   int id=SteelTimers.id(code);
   if(!Loadout.fits(id,j)||(!Chapters.active(id)&&!Archery.active(id)&&!Firearms.active(id)&&!Defense.active(id)&&!Arcana.active(id)&&(id<13||id>25)&&(id<81||id>88))||SteelTimers.length(code)<1){timers[j]=null;continue;}
   var old=timers[j];
   boolean same=old!=null&&old.id==id&&old.until>t;
   timers[j]=new Watch(id,same?old.since:t,t+SteelTimers.left(code)*(id==Chapters.RESCUE?2:1),SteelTimers.length(code)*(id==Chapters.RESCUE?2:1),SteelTimers.followUp(code));
  }
 }
 static int watched(int slot){return timers[slot]==null?-1:timers[slot].id;}
 static void timers(GuiGraphics g,net.minecraft.world.entity.player.Player p){
  var mc=Minecraft.getInstance();
  if(mc.gameMode==null||mc.getCameraEntity()!=p||mc.gameMode.getPlayerMode()==net.minecraft.world.level.GameType.SPECTATOR)return;
  int side=p.getMainArm()==net.minecraft.world.entity.HumanoidArm.RIGHT?1:-1;
  int width=g.guiWidth()/2,h=g.guiHeight();
  // Reserve the vanilla attack indicator's 18-pixel lane even at full
  // strength, so a swing can't shove a running cooldown sideways.
  int pad=mc.options.attackIndicator().get()==net.minecraft.client.AttackIndicatorStatus.HOTBAR?116:96;
  int columns=width-pad>=64?4:2;
  int pitch=Math.min(22,(width-pad)/columns);
  if(pitch<12)return;
  int radius=(pitch-3)/2;
  double offset=pad+radius;
  int visible=0;
  double t=clock();
  for(int slot=0;slot<4;slot++){
   Watch w=timers[slot];if(w==null)continue;
   double left=w.until-t;
   if(left<=-10||t<w.since-4){timers[slot]=null;continue;}
   double enter=ease((t-w.since)/3),leave=ease((10+left)/6);
   double fade=enter*leave,progress=sat(1-left/w.span);
   int row=columns==4?0:visible/2;
   int cx=width+side*(columns==4?(int)Math.round(offset):pad+radius+pitch*(visible%2));
   int cy=h-12-row*pitch+(int)Math.round(2*(1-enter));
   visible++;
   offset+=pitch*leave;
   if(fade<.06)continue;
   boolean ready=left<=0;
   int edge=w.followUp?GOLD:ready?IVORY:slot==3?GOLD:Stealth.managed(w.id)?0xcaa7ff:CYAN;
   int a=cx-radius,b=cx+radius+1,u=cy-radius,v=cy+radius+1;
   g.fill(a+2,u,b-2,v,tint(0x0b1628,.91*fade));
   g.fill(a,u+2,b,v-2,tint(0x0b1628,.91*fade));
   g.fill(a+1,u+1,b-1,v-1,tint(INK,.79*fade));
   g.fill(a+2,u,b-2,u+1,tint(edge,.43*fade));
   for(int sign=-1;sign<=1;sign+=2){
    int x=cx+sign*radius;
    g.fill(x,u+2,x+1,v-2,tint(edge,.60*fade));
    g.fill(x-sign,u+1,x-sign+1,u+2,tint(edge,.70*fade));
    g.fill(x-sign,v-2,x-sign+1,v-1,tint(edge,.75*fade));
   }
   int icon=radius*2-2;
   g.setColor(1,1,1,(float)fade);
   SkillBook.slotIcon(g,w.id,cx,cy,icon);
   g.setColor(1,1,1,1);
   int dark=(int)Math.round((1-progress)*(2*radius-1));
   if(w.followUp&&slot<3&&left>0){
    spark(g,cx,u,GOLD,fade*(.78+.22*Math.sin(t*.38)));
    var key=SlotKeys.keys[slot].getTranslatedKeyMessage().getString();
    if(mc.font.width(key)<=2*radius+6){
     int len=mc.font.width(key)/2+2;g.fill(cx-len,u-11,cx+len+1,u-2,tint(INK,.84*fade));
     g.drawCenteredString(mc.font,key,cx,u-10,tint(IVORY,fade));
    }
   }else if(dark>0)g.fill(a+1,u+1,b-1,u+1+dark,tint(0x071327,.64*fade));
   int start=a+2,end=b-2,n=(int)Math.round((end-start)*progress);
   g.fill(start,v-1,end,v,tint(INK,fade));
   if(n>0)g.fill(start,v-1,start+n,v,tint(edge,fade));
   if(ready){
    int glint=(int)Math.round(start+(end-start)*ease(-left/7));
    spark(g,glint,v-1,edge,fade);
    spark(g,cx,u+1,JADE,fade*(1-ease(-left/6)));
   }
  }
 }
 @SubscribeEvent public static void window(RenderGuiEvent.Post event){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||!p.isAlive()){reset();return;}
  if(mc.screen!=null||mc.options.hideGui)return;
  timers(event.getGuiGraphics(),p);
  if(!Shadow.blade(p))return;
  var g=event.getGuiGraphics();double left=SteelView.shiftEnd-clock();
  if(left>0&&left<=20){
   int x=g.guiWidth()/2,y=g.guiHeight()/2;
   double a=ease((20-left)/3)*ease(left/5.);
   for(int side:new int[]{-1,1}){
    int u=x+side*(12+(int)(left*.19));
    for(int j=-2;j<=2;j++){
     int px=u+side*Math.abs(j);
     g.fill(px-1,y+j,px+2,y+j+1,tint(INK,.84*a));
     g.fill(px,y+j,px+1,y+j+1,tint(SteelView.shift==19?GOLD:CYAN,a));
    }
   }
  }
 }
 // Derive savings from the actual output instead of guessing at the cost.
 // Short repairs, renaming, enchantment transfer and tool repairs have no note.
 @SubscribeEvent public static void quote(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||!(mc.screen instanceof AnvilScreen screen))return;
  var menu=screen.getMenu();var result=menu.getSlot(2).getItem();
  if(e.getItemStack()!=result||result.isEmpty())return;
  var blade=menu.getSlot(0).getItem();
  var material=menu.getSlot(1).getItem();
  int mastery=Melee.forgeRank(p,blade),units=menu.repairItemCountCost;
  if(units<1||!result.is(blade.getItem())||!blade.getItem().isValidRepairItem(blade,material))return;
  int field=Trail.active(p,northatlas.SurvivalSkills.REPAIR);
  String name=result.getHoverName().getString();
  if(!northatlas.SurvivalSkills.repairEligible(blade,material,name)
      ||blade.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)!=result.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME))field=0;
  int per=blade.getMaxDamage()/4,gain=blade.getDamageValue()-result.getDamageValue();
  if(per<=0||gain<=0)return;
  int prior=blade.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST,0)
      +material.getOrDefault(net.minecraft.core.component.DataComponents.REPAIR_COST,0);
  int saved=Math.min(northatlas.SurvivalSkills.discount(prior+units,field),Math.max(0,prior+units-menu.getCost()));
  int extra=Math.max(0,gain-per*units);
  // Only identify the winning bonuses. Do not count the same material twice.
  boolean sword=units>=2&&mastery>0&&gain>units*(per+(per*15*field+50)/100);
  if(extra==0&&saved==0||field==0&&!sword)return;
  var tip=e.getToolTip();
  if(field>0)tip.add(net.minecraft.network.chat.Component.literal("Походный ремонт "+(field==2?"II":"I")).withColor(GOLD));
  if(sword)tip.add(net.minecraft.network.chat.Component.literal("Мастерский ремонт "+(mastery==2?"II":"I")).withColor(GOLD));
  tip.add(net.minecraft.network.chat.Component.literal("Прочность  +"+gain+" за "+units+" ед. материала").withColor(CYAN));
  if(extra>0)tip.add(net.minecraft.network.chat.Component.literal("Бонус прочности  +"+extra).withColor(JADE));
  if(saved>0)tip.add(net.minecraft.network.chat.Component.literal("Цена в уровнях  "+(prior+units)+" → "+menu.getCost()).withColor(JADE));
 }
 @SubscribeEvent public static void forge(ScreenEvent.Render.Post e){
  if(!(e.getScreen() instanceof AnvilScreen screen))return;
  var p=Minecraft.getInstance().player;var menu=screen.getMenu();
  var left=menu.getSlot(0).getItem();var material=menu.getSlot(1).getItem();var result=menu.getSlot(2).getItem();
  if(p==null||material.isEmpty()||result.isEmpty()||!result.is(left.getItem())||left.getDamageValue()<=result.getDamageValue()
     ||!left.getItem().isValidRepairItem(left,material))return;
  boolean mastered=Melee.forgeRank(p,left)>0&&material.getCount()>=2&&left.getDamageValue()>left.getMaxDamage()/4;
  if(!mastered&&(Trail.active(p,northatlas.SurvivalSkills.REPAIR)==0
     ||!northatlas.SurvivalSkills.repairEligible(left,material,result.getHoverName().getString())))return;
  // Small moving glints inside the existing result arrow, clear of the cost label.
  var g=e.getGuiGraphics();int x=screen.getGuiLeft()+100,y=screen.getGuiTop()+55;
  double phase=(clock()%29)/29;
  for(int j=0;j<3;j++){
   double t=(phase+.16*j)%1;
   spark(g,x+(int)(t*23),y+(int)(Math.sin(6.28*t+j)*2),j==0?IVORY:GOLD,Math.sin(t*Math.PI));
  }
 }
}
