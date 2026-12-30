package fw.aware;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.effect.MobEffects;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public final class VitalsView {
 static Vitals.Values stats=new Vitals.Values(100,100,false);
 @SubscribeEvent public static void leave(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e){
  stats=new Vitals.Values(100,100,false);
 }
 // The local observer sees only an item's own mark. No inventory requests
 // or access to a remote container, a merchant's equipment or another player.
 @SubscribeEvent public static void inspect(net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e){
  var self=Minecraft.getInstance().player;
  if(self==null||e.getEntity()!=self||!stats.runeSight())return;
  var line=Relics.inspect(self,e.getItemStack());
  if(line.isEmpty())return;
  e.getToolTip().add(net.minecraft.network.chat.Component.literal("✧ Распознавание артефактов").withColor(0x71eeca));
  e.getToolTip().add(net.minecraft.network.chat.Component.literal(line).withColor(0xffdb94));
 }
 static void receive(Vitals.Values v){stats=v;}
 static final String[][] icons={
 {"...........",".rrr...rrr.","rhhrr.rrrrr","rhrrrrrrrrr","rrrrrrrrrrd",".rrrrrrrrd.","..rrrrrrd..","...rrrrd...","....rrd....",".....d....."},
 {".....h.....","....hhr....","...hhhrv...","..hcchrvv..",".hccchrvvd.",".cccrhhvvd.","..rrhrrvd..","...rhrvd...","....hrd....",".....v....."},
 {"......rrr..","....rhhrrr.","...rhhrrrrd","...rhrrrrrd","...rrrrrrdd","...rrrrrdd.","..hhdddd...","hhhr.......","hhhh.......","..hh......."},
 {".....rrrr..","....rhrr...","...rhrr....","..rhrr.....",".rrrrrrrrr.","....rrrrd..","....rrrd...","...rrd.....","..rr.......",".r........."}
 };
 static final int[][] colors={{0xfffd4654,0xffff9391,0xff971734},{0xff466aff,0xff88dfff,0xff4b2fad},{0xffeb922b,0xffffd783,0xff953820},{0xff36c483,0xffa4ffb2,0xff086457},{0xff92ae38,0xffdef884,0xff475720},{0xff746784,0xffc7adc7,0xff383142},{0xffffbe3e,0xffffec93,0xffaa6414},{0xff54c9ef,0xffe6ffff,0xff426198}};
 static void rect(GuiGraphics g,int x,int y,int w,int h,int c){if(w>0)g.fill(x,y,x+w,y+h,c);}
 static float previous,trail;
 static long hurt;
 static Object owner;
 static void badge(GuiGraphics g,int cx,int y,int i,int[] c){
  for(int j=0;j<10;j++)for(int k=0;k<11;k++){
   if(icons[i][j].charAt(k)!='.')rect(g,cx+k-6,y+j-6,3,3,0xff121627);
  }
  for(int j=0;j<10;j++)for(int k=0;k<11;){
   char ch=icons[i][j].charAt(k);int start=k++;
   while(k<11&&icons[i][j].charAt(k)==ch)k++;
   if(ch!='.')rect(g,cx+start-5,y+j-5,k-start,1,ch=='v'?0xff8754ff:ch=='c'?0xff69eeff:ch=='h'?(i==1?0xffffffff:0xffffefcf):ch=='r'?c[0]:c[2]);
  }
 }
 static void bar(GuiGraphics g,int x,int y,int i,int color,float n,float max,float absorb){
  int[] c=colors[color];boolean right=i>=2;
  boolean main=i==0||i==2;
  int b=x+(right?1:14),cx=x+(right?82:6),ink=0xff121727;
  int w=74;
  int h=main?5:3,top=y-h/2;
  rect(g,b-1,top,w+2,h,ink);
  rect(g,b,top-1,w,h+2,ink);
  rect(g,b,top,w,h,0xff343748);
  float cap=Math.max(1,max);
  int filled=Math.clamp((int)Math.ceil(w*n/cap),0,w);
  int left=b+(right?w-filled:0);
  if(i==0){
   var p=Minecraft.getInstance().player;long now=net.minecraft.Util.getMillis();
   if(owner!=p){owner=p;previous=trail=n;}
   if(n<previous){hurt=now;trail=previous;}
   previous=n;
   float fade=1-Indicator.ease((now-hurt-175)/410f);
   if(trail>n&&fade>0)rect(g,b,y-2,Math.min(w,(int)Math.ceil(w*(n+(trail-n)*fade)/cap)),5,0xffffcfb3);
  }
  rect(g,left,top,filled,h,c[2]);
  rect(g,left,top,filled,h-1,c[0]);
  rect(g,left,top,filled,1,c[1]);
  if(filled>1&&filled<w)rect(g,right?left:left+filled-1,top,1,h,c[1]);
  if(i==3)SteelHud.stamina(g,b,y,w);
  if(main)for(int j=1;j<4;j++)rect(g,b+Math.round(j*w/4f),top,1,h,0x50201b30);
  if(absorb>0){int a=Math.clamp((int)Math.ceil(absorb*w/cap),1,w);rect(g,b,top,a,2,colors[6][0]);rect(g,b,top,a,1,colors[6][1]);}
  g.pose().pushPose();g.pose().translate(cx,y,0);g.pose().scale(.75f,.75f,1);
  badge(g,0,0,i,c);g.pose().popPose();
 }
 static void armor(GuiGraphics g,int x,int y,int armor){
  if(armor<=0)return;
  for(int i=0;i<10;i++){
   int u=x+14+i*7,v=Math.clamp(armor-2*i,0,2)*3;
   rect(g,u-1,y-2,8,4,0xff131928);
   rect(g,u,y-1,6,2,0xff404658);
   rect(g,u,y-1,v,2,0xff8aa7cd);
   rect(g,u,y-1,v,1,0xffd5efff);
  }
  for(int j=0;j<7;j++){
   int w=4-Math.max(0,j-3);
   rect(g,x+6-w,y-3+j,2*w+1,1,0xff0b1222);
   if(j>0&&j<6){rect(g,x+7-w,y-3+j,2*w-1,1,0xffd5efff);
   rect(g,x+6,y-3+j,w-1,1,0xff7c9cc3);}
  }
 }
 @SubscribeEvent public static void layer(RenderGuiLayerEvent.Pre e){
  boolean hp=e.getName().equals(VanillaGuiLayers.PLAYER_HEALTH),steel=e.getName().equals(VanillaGuiLayers.ARMOR_LEVEL);
  if(!hp&&!steel&&!e.getName().equals(VanillaGuiLayers.FOOD_LEVEL))return;
  var mc=Minecraft.getInstance();var p=mc.player;
  if(p==null||mc.options.hideGui||mc.gameMode==null||!mc.gameMode.canHurtPlayer()||mc.getCameraEntity()!=p)return;
  var g=e.getGuiGraphics();int x=g.guiWidth()/2,y=g.guiHeight()-(hp?mc.gui.leftHeight:mc.gui.rightHeight);
  e.setCanceled(true);
  if(steel){armor(g,x-91,g.guiHeight()-mc.gui.leftHeight+4,p.getArmorValue());if(p.getArmorValue()>0)mc.gui.leftHeight+=8;return;}
  if(hp){
   int color=p.hasEffect(MobEffects.WITHER)?5:p.hasEffect(MobEffects.POISON)?4:p.isFullyFrozen()?7:0;
   bar(g,x-91,y-7,0,color,p.getHealth(),p.getMaxHealth(),p.getAbsorptionAmount());
   bar(g,x-91,y+3,1,1,stats.mana(),100,0);
   mc.gui.leftHeight+=22;
  }else{
   bar(g,x+3,y-7,2,p.hasEffect(MobEffects.HUNGER)?4:2,p.getFoodData().getFoodLevel(),20,0);
   bar(g,x+3,y+3,3,3,stats.stamina(),100,0);
   mc.gui.rightHeight+=22;
  }
 }
}
