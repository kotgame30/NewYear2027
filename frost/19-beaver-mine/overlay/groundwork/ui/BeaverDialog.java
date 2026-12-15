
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
 @SubscribeEvent public static void register(RegisterMenuScreensEvent e){e.register(BeaverMenu.TYPE.get(),BeaverDialog::new);}
 public BeaverDialog(BeaverMenu menu,Inventory inv,Component title){super(menu,inv,title);imageWidth=316;imageHeight=174;}
 @Override protected void init(){
  super.init();
  for(int i=0;i<3;i++){final int pick=i;addRenderableWidget(Button.builder(Component.literal(ROUTES[i]), b->{choice=pick;rebuildWidgets();}).bounds(leftPos+12+i*99,topPos+98,94,20).build());}
  var confirm=addRenderableWidget(Button.builder(Component.literal("Открыть штольню"),b->{if(choice>=0&&minecraft!=null&&minecraft.gameMode!=null){int picked=choice;choice=-1;b.active=false;minecraft.gameMode.handleInventoryButtonClick(menu.containerId,picked);}}).bounds(leftPos+12,topPos+141,145,20).build());
  confirm.active=choice>=0;
  addRenderableWidget(Button.builder(Component.literal("Уйти"),b->onClose()).bounds(leftPos+166,topPos+141,138,20).build());
 }
 @Override public void render(GuiGraphics g,int mx,int my,float dt){super.render(g,mx,my,dt);}
 @Override protected void renderBg(GuiGraphics g,float dt,int mx,int my){
  g.fill(leftPos,topPos,leftPos+imageWidth,topPos+imageHeight,0xffdbad68);
  g.fill(leftPos+2,topPos+2,leftPos+imageWidth-2,topPos+imageHeight-2,0xff211913);
  g.fill(leftPos+6,topPos+33,leftPos+imageWidth-6,topPos+89,0xff33271e);
 }
 @Override protected void renderLabels(GuiGraphics g,int x,int y){
  g.drawCenteredString(font,title,imageWidth/2,13,0xffedb45f);
  g.drawString(font,"За одной штольней богатая жила, за другой пауки.",12,39,0xfff3e5cb,false);
  g.drawString(font,"А за третьей хоть шаром покати.",12,53,0xfff3e5cb,false);
  g.drawString(font,"Связка у меня одна. Куда идём?",12,69,0xffefb66d,false);
  g.drawString(font,choice>=0?"Выбрана: "+ROUTES[choice]+" · шанс один на весь мир":"Сначала выбери путь. Фонари не выдают добычу.",12,125,0xffe6d7bd,false);
 }
}
