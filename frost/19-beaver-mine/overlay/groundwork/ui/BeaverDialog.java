package groundwork.ui;

import groundwork.BeaverMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid="luckygroundwork",bus=EventBusSubscriber.Bus.MOD,value=Dist.CLIENT)
public final class BeaverDialog extends AbstractContainerScreen<BeaverMenu> {
 private static final String[] ROUTES={"Левая","Средняя","Правая"};private int choice=-1;
 private static final int PAPER=0xffeed9af, INK=0xff38261d, NAVY=0xff252b40, BRASS=0xffbd9251, BROWN=0xff735138, TEAL=0xff285260;
 @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(BeaverMenu.TYPE.get(),BeaverDialog::new);}
 public BeaverDialog(BeaverMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=316;imageHeight=174;}
 private void addPixelButton(String text,int x,int y,int w,int h,Button.OnPress press,boolean primary,boolean active){
  var widget=new Button(leftPos+x,topPos+y,w,h,Component.literal(text),press,narration->narration.get()){
   @Override protected void renderWidget(GuiGraphics g,int mx,int my,float dt){
    int color=!this.active?0xffb49b77:primary?(isHoveredOrFocused()?0xff386a76:TEAL):(isHoveredOrFocused()?0xffd9ba84:0xffcfb280);
    frame(g,getX(),getY(),getX()+getWidth(),getY()+getHeight(),primary?BRASS:BROWN,color);
    g.drawString(font,getMessage(),getX()+(getWidth()-font.width(getMessage()))/2,getY()+6,primary&&this.active?0xffffefce:INK,false);
   }
  };
  widget.active=active;addRenderableWidget(widget);
 }
 @Override protected void init(){
  super.init();
  for(int i=0;i<3;i++){final int pick=i;addPixelButton(ROUTES[i],12+i*99,96,94,20,b->{choice=pick;rebuildWidgets();},choice==i,true);}
  addPixelButton("Открыть штольню",12,141,145,20,b->{if(choice>=0&&minecraft!=null&&minecraft.gameMode!=null){int picked=choice;choice=-1;b.active=false;minecraft.gameMode.handleInventoryButtonClick(menu.containerId,picked);}},true,choice>=0);
  addPixelButton("Уйти",166,141,138,20,b->onClose(),false,true);
 }
 private static void frame(GuiGraphics g,int x,int y,int r,int b,int edge,int color){
  g.fill(x+3,y,r-3,b,edge);g.fill(x,y+3,r,b-3,edge);g.fill(x+1,y+1,r-1,b-1,edge);g.fill(x+2,y+2,r-2,b-2,color);
 }
 @Override public void render(GuiGraphics g,int mx,int my,float dt){super.render(g,mx,my,dt);}
 @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){
  frame(g,leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,BRASS,PAPER);
  frame(g,leftPos+3,topPos+3,leftPos+313,topPos+31,BRASS,NAVY);
  frame(g,leftPos+10,topPos+37,leftPos+306,topPos+86,BROWN,0xfff3e0ba);
 }
 @Override protected void renderLabels(GuiGraphics g,int x,int y){
  String t=title.getString();g.drawString(font,t,(imageWidth-font.width(t))/2,11,0xffffedc0,false);
  g.drawString(font,"За одной штольней богатая жила, за другой пауки.",18,43,INK,false);
  g.drawString(font,"А за третьей хоть шаром покати.",18,56,INK,false);
  g.drawString(font,"Связка у меня одна. Куда идём?",18,69,TEAL,false);
  g.drawString(font,choice>=0?"Выбрана: "+ROUTES[choice]+" · шанс один на весь мир":"Сначала выбери путь. Фонари не выдают добычу.",12,125,INK,false);
 }
}
