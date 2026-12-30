package fw.aware;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/** Reproduce the private Northern Atlas tabs in GUI pixels, outside the skill page transform. */
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class AtlasRibbon{
 private static final int SKILLS=4;
 private static final String[] TIPS={"Карта","НПС","Достижения","Квесты и награды","Навыки"};
 private static final int[] RIBBON={0xffa03e35,0xff427e9d,0xff628441,0xffa57630,0xff526991};
 // AtlasScreen.TAB_SHAPES (frost/33-last-light). The atlas is a separate, optional JAR.
 private static final String[][] TAB_SHAPES={
  {"..xxxx.......",".x....xxx....","x..x.....xxxx","x..x..x.x...x","x..x....x.x.x","x..x.x..xxx.x","xx.x..x.x.x.x",".xxx....x...x","...xx.x.x..xx","....xxxxxxxx.","......xxx...."},
  {"....xxxxx....","...xxxxxxx...","...xx.x.xx...","...xxxxxxx...","....xxxxx....",".....xxx.....","....xxxxx....","...xxxxxxx...","..xxxxxxxxx..",".xxxxxxxxxxx.",".xxxxxxxxxxx."},
  {"..xxxxxxxxx..","xxxxxx.xxxxxx","x.xxxxxxx.x.x","x.xxxxxxx.x.x",".xxxxxxxxxxx.","...xxxxxxx...","....xxxxx....",".....xxx.....",".....xxx.....","...xxxxxxx...","..xxxxxxxxx.."},
  {"..xxxxxxxx...","..xxxxxxxxxx.","..xx.....xxx.","..xxxxxxx.xx.","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..","..xxxxxxx.x..","..xx.....xx..",".xxxxxxxxxx..","xxxxxxxxxx..."},
  {".....xxx.....",".....x.x.....",".....xxx.....","......x......","...xxxxxxx...","..xx..x..xx..",".xx...x...xx.","..x..xxx..x..","xxx..x.x..xxx","x.x..xxx..x.x","xxx.......xxx"}
 };

 static boolean atlas(Screen s){return s!=null&&s.getClass().getName().equals("northatlas.AtlasScreen");}
 static int width(Screen s){return Math.min(440,s.width-45);}
 static int height(Screen s){return Math.min(306,s.height-15);}
 static int left(Screen s){return (s.width-width(s)-26)/2;}
 static int top(Screen s){return (s.height-height(s))/2;}
 static int x(Screen s){return left(s)+width(s);}
 static int y(Screen s){return tabY(s,SKILLS);}
 private static int tabY(Screen s,int i){return top(s)+25+i*Math.min(29,(height(s)-40)/5);}
 private static int tabEnd(Screen s,int i){return x(s)+(i==SKILLS?27:22);}
 // On the original screen the intercepted fifth tab is always inactive.
 static boolean hit(Screen s,double a,double b){return a>=x(s)-2&&a<x(s)+23&&b>=y(s)&&b<y(s)+22;}
 private static int tabAt(Screen s,double a,double b){
  if(a>=x(s)-2)for(int i=0;i<TIPS.length;i++){
   int y=tabY(s,i);
   if(a<tabEnd(s,i)+1&&b>=y&&b<y+22)return i;
  }
  return -1;
 }
 private static int tone(int rgb,int n){
  return 0xff000000|Math.clamp((rgb>>16&255)+n,0,255)<<16|
   Math.clamp((rgb>>8&255)+n,0,255)<<8|Math.clamp((rgb&255)+n,0,255);
 }
 private static void glyph(GuiGraphics g,String[] rows,int a,int b,int rgb){
  for(int j=0;j<rows.length;j++)for(int i=0;i<rows[j].length();i++)if(rows[j].charAt(i)=='x')
   g.fill(a+i,b+j,a+i+1,b+j+1,rgb);
 }
 static void draw(GuiGraphics g,LabScreen s,int mouseX,int mouseY){
  int left=x(s)-4,hover=tabAt(s,mouseX,mouseY);
  for(int i=0;i<TIPS.length;i++){
   int yy=tabY(s,i),edge=tabEnd(s,i);
   boolean active=i==SKILLS;
   g.fill(left-1,yy+2,edge+1,yy+24,0xff232237);
   for(int j=0;j<22;j++){
    int r=edge-Math.max(0,5-Math.abs(j-10));
    int t=j<3?25:j>=19?-27:j%3==0?3:0;
    g.fill(left,yy+j,r,yy+j+1,tone(RIBBON[i],t+(active?13:hover==i?9:0)));
    if(j%4==2)g.fill(left+4,yy+j,left+5,yy+j+1,0x77ffdca1);
    if(active){
     int rim=j<=2?0xffffd58a:0xffe8b96a;
     g.fill(j==0||j==21?left:r-1,yy+j,r,yy+j+1,rim);
    }
   }
   g.fill(left,yy+2,left+2,yy+20,0x44000000);
   int ix=left+(edge-left-13)/2+1;
   glyph(g,TAB_SHAPES[i],ix+1,yy+7,0xff50372a);
   glyph(g,TAB_SHAPES[i],ix,yy+6,active?0xffffeabe:0xffead7b2);
  }
  if(hover>=0)g.renderTooltip(Minecraft.getInstance().font,Component.literal(TIPS[hover]),mouseX,mouseY);
 }

 private static Screen previous;
 private static int pending=-1;
 private static long deadline;
 @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut e){
  previous=null;pending=-1;SkillBook.reset();
 }
 @SubscribeEvent public static void click(ScreenEvent.MouseButtonPressed.Pre e){
  if(!atlas(e.getScreen())||e.getButton()!=0||!hit(e.getScreen(),e.getMouseX(),e.getMouseY()))return;
  e.setCanceled(true);
  // Keep the atlas visible until the server actually opens the skills menu.
  var connection=Minecraft.getInstance().getConnection();
  if(connection!=null)connection.sendCommand("alchemy");
 }
 // LabScreen.onOpen replaces the vanilla chest at NORMAL priority.
 @SubscribeEvent(priority=EventPriority.LOWEST) public static void opening(ScreenEvent.Opening e){
  if(e.getNewScreen() instanceof LabScreen&&atlas(e.getCurrentScreen()))previous=e.getCurrentScreen();
  if(!atlas(e.getNewScreen()))pending=-1;
 }
 @SubscribeEvent public static void closed(ScreenEvent.Closing e){
  if(e.getScreen() instanceof LabScreen)previous=null;
 }
 private static void select(Screen atlas,int tab){
  // Native input also runs the page's open logic (including expedition requests).
  atlas.mouseClicked(x(atlas)+8,tabY(atlas,tab)+10,0);
 }
 @SubscribeEvent public static void initialized(ScreenEvent.Init.Post e){
  if(pending<0||!atlas(e.getScreen()))return;
  int tab=pending;pending=-1;
  if(Util.getMillis()<=deadline&&Minecraft.getInstance().screen==e.getScreen())select(e.getScreen(),tab);
 }
 static boolean press(LabScreen s,double x,double y){
  int tab=tabAt(s,x,y);
  if(tab<0)return false;
  var mc=Minecraft.getInstance();
  if(tab==SKILLS||mc.screen!=s||mc.player==null||mc.getConnection()==null)return true;
  Screen parent=previous;
  if(parent!=null){
   s.onClose(); // Close the server menu before returning to the client-only atlas.
   mc.setScreen(parent);
   if(mc.screen==parent)select(parent,tab);
   return true;
  }
  // Direct entry via the laboratory has no atlas instance. Request a fresh snapshot once.
  var inventory=mc.player.getInventory();
  var key=ResourceLocation.parse("frostwar:northern_atlas");
  for(int i=0;i<inventory.getContainerSize();i++){
   if(!key.equals(BuiltInRegistries.ITEM.getKey(inventory.getItem(i).getItem())))continue;
   pending=tab;
   deadline=Util.getMillis()+10000;
   s.backAtlas();
   return true;
  }
  s.book.note("Нужен Атлас Северных земель");
  return true;
 }
}
