package fw.aware;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class RhythmView {
 static int count;static boolean off;static long start,until;
 static void receive(Shadow.Fx f){
  var p=Minecraft.getInstance().player;if(p==null||p.getId()!=f.id())return;
  count=Math.abs(f.ticks());off=f.ticks()<0;start=p.level().getGameTime();until=start+(count==3?60:40);
  p.getPersistentData().putLong("fwRhythmUntil",count==3?until:0);
 }
 @SubscribeEvent public static void clear(LevelEvent.Unload e){if(e.getLevel().isClientSide())count=0;}
 @SubscribeEvent public static void hud(RenderGuiEvent.Post e){
  var mc=Minecraft.getInstance();var p=mc.player;
  if(count==0||p==null||mc.options.hideGui||mc.screen!=null||!Shadow.blade(p)||!Melee.sword(p.getOffhandItem()))return;

  double now=SteelHud.clock();if(now>=until||now<start)return;
  var g=e.getGuiGraphics();int x=g.guiWidth()/2,y=g.guiHeight()/2+19;
  double left=SteelPaint.sat((until-now)/(until-start)),alpha=SteelPaint.ease((until-now)/5);
  double strike=1-SteelPaint.ease((now-start)/5.5);
  boolean charged=count==3;
  // Three bevelled notches. Each successive hand fills a notch, with a
  // travelling edge once the faster attack is primed. Nothing under the aim.
  for(int j=0;j<3;j++){
   int u=x+(j-1)*7;
   boolean filled=j<count;
   int edge=charged?SteelPaint.GOLD:((count-1-j)%2==0)==off?SteelPaint.CYAN:SteelPaint.GOLD;
   double glint=charged?Math.max(0,1-Math.abs((now-start)%20-2.2*j-1.6)/2.6):0;
   for(int i=-3;i<=3;i++){
    int cx=u-Math.floorDiv(i+1,2),w=Math.abs(i)==3?1:2;
    g.fill(cx-w,y+i,cx+w+1,y+i+1,SteelPaint.tint(0x0b1628,.90*alpha));
    if(w>1){
     int c=!filled?0x64778d:i<=0?edge:charged?0xf08d36:edge;
     g.fill(cx-1,y+i,cx+2,y+i+1,SteelPaint.tint(c,alpha*(filled?1:.7)));
     if(filled&&i<2)g.fill(cx-1,y+i,cx,y+i+1,SteelPaint.tint(SteelPaint.WHITE,(.77+glint*.23)*alpha));
    }
   }
   if(j==count-1||glint>0)SteelHud.spark(g,u+2,y-2,edge,Math.max(j==count-1?strike:0,glint)*alpha);
  }
  int w=(int)Math.ceil(10.*left);
  g.fill(x-10,y+5,x+11,y+6,SteelPaint.tint(SteelPaint.INK,.82*alpha));
  g.fill(x-w,y+5,x+w+1,y+6,SteelPaint.tint(charged?SteelPaint.GOLD:SteelPaint.CYAN,.95*alpha));
 }
}
