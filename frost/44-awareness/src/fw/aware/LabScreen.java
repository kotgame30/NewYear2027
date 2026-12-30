package fw.aware;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

@EventBusSubscriber(modid="frosteye",value=Dist.CLIENT)
public class LabScreen extends AbstractContainerScreen<ChestMenu>{
 LabScreen(ChestMenu m,Component t){super(m,Minecraft.getInstance().player.getInventory(),t);imageHeight=222;}
 @SubscribeEvent public static void onOpen(ScreenEvent.Opening e){
  if(e.getNewScreen() instanceof AbstractContainerScreen<?> s&&!(s instanceof LabScreen)&&s.getMenu() instanceof ChestMenu m&&m.getRowCount()==6&&
   java.util.Set.of("✦ Алхимия · навыки","✦ Лаборатория · варка","✦ Сумка · нажмите на предмет").contains(s.getTitle().getString()))e.setNewScreen(new LabScreen(m,s.getTitle()));
 }
 static final int gold=0xffdca95e,ink=0xff101728,cream=0xffffe6af;
 void panel(GuiGraphics g,int x,int y,int w,int h){
  g.fill(x-2,y-2,x+w+2,y+h+2,0xff080d18);g.fill(x,y,x+w,y+h,gold);
  g.fillGradient(x+1,y+1,x+w-1,y+h-1,0xff222e49,0xff121929);
  for(int xx:new int[]{x+2,x+w-6})for(int yy:new int[]{y+2,y+h-6}){g.fill(xx,yy,xx+4,yy+4,gold);g.fill(xx+1,yy+1,xx+3,yy+3,ink);}
 }
 @Override protected void init(){super.init();if(width>=350)leftPos=(width-324)/2;}
 String page(){return menu.getSlot(10).hasItem()?"Варка":menu.getSlot(11).hasItem()?"Навыки":"Сумка";}
 @Override protected void renderBg(GuiGraphics g,float t,int x,int y){
  if(tree()||bag()||lab())return;
  int l=leftPos,h=topPos;
  panel(g,l-1,h-2,178,226);
  g.fill(l+8,h+15,l+168,h+16,0xff8e7759);
  g.fill(l+8,h+107,l+168,h+108,0xff8e7759);
  for(int i=0;i<menu.slots.size();i++){
   var slot=menu.getSlot(i);int a=l+slot.x,b=h+slot.y;
   if(i<54&&!slot.hasItem()&&!(page().equals("Сумка")&&i>=18&&i<36))continue;
   boolean over=x>=a&&x<a+16&&y>=b&&y<b+16;
   g.fill(a-1,b-1,a+16,b+16,over?cream:i>=54?0xff45526b:i>=45?gold:0xff708ba3);
   g.fillGradient(a,b,a+16,b+16,over?0xff26726c:0xff213653,ink);
  }
  if(page().equals("Варка")){
   for(int line:new int[]{52,88})g.fill(l+12,h+line+1,l+164,h+line+2,0xff796545);
  }
  g.drawCenteredString(font,"✦  "+page()+"  ✦",l+88,h+4,cream);
  g.drawString(font,"Инвентарь",l+8,h+128,cream);
  if(width<350)return;
  int sx=l+184;
  panel(g,sx,h-2,141,226);
  g.drawCenteredString(font,"АЛХИМИЯ",sx+70,h+9,gold);
  g.fill(sx+9,h+23,sx+132,h+24,0xff8e7759);
  var choice=menu.getSlot(page().equals("Варка")?10:page().equals("Навыки")?11:40).getItem();
  for(int i=0;i<54;i++){var sl=menu.getSlot(i);if(sl.hasItem()&&x>=l+sl.x&&x<l+sl.x+16&&y>=h+sl.y&&y<h+sl.y+16)choice=sl.getItem();}
  if(choice.isEmpty())return;
  g.pose().pushPose();g.pose().translate(sx+54,h+30,0);g.pose().scale(2,2,1);g.renderItem(choice,0,0);g.pose().popPose();
  int py=h+68;
  for(var line:font.split(choice.getHoverName(),121)){g.drawString(font,line,sx+10,py,cream);py+=10;}
  var lore=choice.get(net.minecraft.core.component.DataComponents.LORE);
  if(lore!=null)for(var part:lore.lines()){py+=3;for(var line:font.split(part,122)){if(py<h+194)g.drawString(font,line,sx+10,py,0xffd9ecff);py+=10;}}
  g.fill(sx+10,h+199,sx+131,h+200,0xff8e7759);
  String note=menu.getSlot(4).getItem().getHoverName().getString();if(choice==menu.getSlot(4).getItem())note="Северный атлас";
  var notes=font.split(Component.literal(note),125);
  for(int j=0;j<Math.min(2,notes.size());j++)g.drawString(font,notes.get(j),sx+8,h+202+j*10,gold);
 }
 @Override protected void renderLabels(GuiGraphics g,int x,int y){}
 boolean suppress;
 int selected=0,stamp=-1;long sync;
 boolean lab(){return menu.getSlot(10).hasItem()&&menu.getSlot(1).getItem().is(Items.NETHER_WART);}
 int lx(){return (width-308)/2;}int ly(){return (height-220)/2;}
 int recipe(int i){return 10+(i/4)*9+i%4*2;}
 int row(int i){return 43+i/4*26+(i>=8?13:0)+(i>=12?13:0);}
 int pick(int a,int b){
  for(int i=0;i<16;i++){int x=13+i%4*26;if(a>=x&&a<x+24&&b>=row(i)&&b<row(i)+24)return i;}
  return -1;
 }
 boolean busy(){return menu.getSlot(0).getItem().is(Items.CLOCK);}
 boolean press(int x,int y,int button){
  if(busy())return true;
  int i=pick(x,y),id=-1;
  if(i>=0){suppress=true;selected=i;if(button==1&&i<8)id=recipe(i);}
  else if(button==0){
   if(x>=137&&x<297&&y>=189&&y<209)id=recipe(selected);
   if(x>=137&&x<297&&y>=166&&y<185)id=40;
   if(x>=11&&x<119&&y>=189&&y<209)id=x<67?46:48;
   if(x>=11&&x<119&&y>=174&&y<188)id=7;
  }
  if(id>=0)suppress=false;
  if(id>=0)slotClicked(menu.getSlot(id),id,button,ClickType.PICKUP);
  return true;
 }
 static final int[] palette=Alchemy.COLOURS;
 int mix(int a,int b,double n){return net.minecraft.util.FastColor.ARGB32.lerp((float)Math.clamp(n,0,1),a|0xff000000,b|0xff000000);}
 void center(GuiGraphics g,String str,int x,int y,int color){g.drawString(font,str,x-font.width(str)/2,y,color,false);}
 double finishedAt=-1000;
 int priorColour,priorTint;
 void drawLab(GuiGraphics g,int mx,int my,float delta){
  renderBackground(g,mx,my,delta);
  int x=mx-lx(),y=my-ly(),hot=pick(x,y);
  g.pose().pushPose();g.pose().translate(lx(),ly(),0);
  g.blit(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("frosteye","textures/atelier.png"),0,0,0,0,308,220,308,220);
  center(g,"✦  Рецепты  ✦",65,13,cream);
  for(int i:new int[]{0,8,12}){
   g.fill(12,row(i)-8,118,row(i)-7,0xff87663f);
   String name=i==0?"Зелья":i==8?"Масла":"Колбы";
   int w=font.width(name)/2+5;g.fill(65-w,row(i)-13,65+w,row(i)-2,0xff1d2b40);
   center(g,name,65,row(i)-12,gold);
  }
  int pair=Alchemy.id(menu.getSlot(2).getItem());
  for(int i=0;i<16;i++){
   int a=14+i%4*26,b=row(i);
   boolean chosen=selected==i;
   if(chosen||i==pair||hot==i)box(g,a,b-1,23,22,chosen?gold:i==pair?0xff61e7ce:cream,0xff327776,0xff102934);
   else g.fillGradient(a+1,b+3,a+22,b+21,0x00223456,0x442d5e79);
   g.pose().pushPose();g.pose().translate(a+2,b,0);g.pose().scale(1.25f,1.25f,1);g.renderItem(menu.getSlot(recipe(i)).getItem(),0,0);g.pose().popPose();
   var lore=menu.getSlot(recipe(i)).getItem().get(net.minecraft.core.component.DataComponents.LORE);
   if(lore!=null&&lore.lines().get(2).getString().startsWith("Нужно")){g.fill(a+1,b+1,a+22,b+22,0x91070b18);g.fill(a+15,b+15,a+21,b+20,gold);g.fill(a+16,b+12,a+20,b+16,cream);g.fill(a+17,b+13,a+19,b+15,ink);}
  }
  center(g,pair<0?"ПКМ · синтез":"Отмена синтеза",65,176,pair<0?0xffbad4df:gold);
  for(int j=0;j<2;j++){int a=11+j*56;box(g,a,189,52,19,gold,0xff314c61,ink);center(g,j==0?"Навыки":"Сумка",a+26,195,cream);}
  int brown=0xff492511;
  String title=Alchemy.recipes[selected].name();
  if(pair>=0)title=Alchemy.recipes[pair].name()+" + "+title;
  var lines=font.split(Component.literal(title),160);
  for(int j=0;j<Math.min(lines.size(),2);j++){var l=lines.get(j);g.drawString(font,l,216-font.width(l)/2,(lines.size()>1?8:14)+10*j,cream,false);}
  int ticks=busy()?menu.getSlot(0).getItem().getCount()-1:-1;long now=minecraft.level.getGameTime();
  String status=menu.getSlot(4).getItem().getHoverName().getString();
  if(stamp!=ticks){
   if(stamp>=0&&ticks<0&&(status.startsWith("Готово")||status.equals("Синтез завершён")))finishedAt=now;
   if(ticks>=0)finishedAt=-1000;
   stamp=ticks;sync=now;
  }
  double time=now+minecraft.getTimer().getGameTimeDeltaPartialTick(false);
  double f=Math.clamp((ticks+Math.min(4,time-sync))/60,0,1);
  int color=palette[selected];if(pair>=0)color=mix(palette[pair],color,.5);
  int reagent=pair>=0?palette[pair]:mix(palette[selected],0xffb145,.32);
  double age=time-finishedAt;
  if(busy()){priorColour=color;priorTint=reagent;}
  else if(age>=0&&age<18){
   double q=BladeFilm.gate(age,7,18);
   color=mix(priorColour,color,q);reagent=mix(priorTint,reagent,q);
  }
  StillGlass.render(g,time,f,color,reagent,palette[selected],busy(),age);
  ItemStack tip=hot<0?ItemStack.EMPTY:menu.getSlot(recipe(hot)).getItem();
  var inputs=new java.util.ArrayList<Item>(java.util.List.of(Items.GLASS_BOTTLE,Items.NETHER_WART,Alchemy.recipes[selected].ingredient()));
  if(pair>=0){inputs.add(Alchemy.recipes[pair].ingredient());inputs.add(Items.GLOWSTONE_DUST);}
  int offset=216-inputs.size()*12;
  for(int j=0;j<inputs.size();j++){
   int a=offset+j*24;Item it=inputs.get(j);boolean has=minecraft.player.getInventory().items.stream().anyMatch(v->Alchemy.plain(v,it));
   box(g,a,129,22,20,has?0xff886335:0xffb53618,has?0xff374462:0xff702a29,ink);
   g.renderItem(it.getDefaultInstance(),a+3,131);
   if(x>=a&&x<a+22&&y>=129&&y<149)tip=it.getDefaultInstance();
  }
  var lore=menu.getSlot(recipe(selected)).getItem().get(net.minecraft.core.component.DataComponents.LORE);
  if(lore!=null&&(suppress||status.startsWith("Нагрузка")))status=lore.lines().get(lore.lines().get(2).getString().startsWith("Нужно")?2:0).getString();
  if(status.equals("Синтез завершён"))status="Смесь готова · в инвентаре";
  if(busy())status=f<.28?"Нагрев":f<.78?"Кипение":"Настаивание";
  var info=font.split(Component.literal(status),158);
  for(int i=0;i<Math.min(2,info.size());i++)g.drawString(font,info.get(i),216-font.width(info.get(i))/2,(info.size()==1?154:149)+10*i,brown,false);
  boolean free=menu.getSlot(1).getItem().get(net.minecraft.core.component.DataComponents.LORE).lines().get(1).getString().equals("Без топлива");
  g.fill(142,167,288,168,0xffbc8543);g.renderItem(menu.getSlot(40).getItem(),141,169);
  center(g,free?"Без топлива":menu.getSlot(40).getItem().getHoverName().getString()+"  ↔",221,173,brown);
  box(g,136,187,157,23,0xff693616,cream,gold);
  box(g,138,189,153,19,ink,busy()?0xff364356:y>=189?0xff318577:0xff176054,0xff0a3436);
  center(g,"✦",149,194,gold);center(g,"✦",279,194,gold);
  center(g,busy()?"Варка · "+(int)(100*f)+"%":pair>=0?"Смешать":"Сварить",216,195,cream);
  g.pose().popPose();if(!tip.isEmpty()&&!busy())g.renderTooltip(font,tip,mx,my);
 }
 boolean classic;
 boolean tree(){return !classic&&menu.getSlot(40).getItem().is(Items.EXPERIENCE_BOTTLE);}
 final SkillBook book=new SkillBook(this);
 int skillSlot(int n){return 11+(n-1)/5*9+(n-1)%5;}
 int rank(int i){return menu.getSlot(skillSlot(i)).getItem().getCount()-1;}
 void action(int id){slotClicked(menu.getSlot(id),id,0,ClickType.PICKUP);}
 @Override public boolean keyPressed(int key,int scan,int mods){
  if(tree()){
   if(key==256&&book.escape())return true;
   if(key==66){action(48);return true;}
   if(key==73){classic=true;action(50);return true;}
  }
  return super.keyPressed(key,scan,mods);
 }
 @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
  if(tree()){if(button==0)book.motion(x,y);return true;}
  return super.mouseDragged(x,y,button,dx,dy);
 }
 @Override public boolean mouseReleased(double x,double y,int button){if(tree()){book.release(book.x(x),book.y(y));return true;}return super.mouseReleased(x,y,button);}
 @Override public boolean mouseScrolled(double x,double y,double dx,double dy){if(tree()){book.wheel(book.x(x),book.y(y),dy);return true;}return super.mouseScrolled(x,y,dx,dy);}
 void backAtlas(){onClose();minecraft.getConnection().sendCommand("alchemy atlas");}
 boolean bag(){return menu.getSlot(40).getItem().is(Items.CHEST);}
 int rows(){for(int i=27;i<36;i++)if(!menu.getSlot(i).getItem().is(Items.GRAY_STAINED_GLASS_PANE))return 2;return 1;}
 int bh(){return 187+rows()*20;}
 int bx(){return (width-206)/2;}
 int by(){return (height-bh())/2;}
 int hit(double x,double y){
  int a=(int)x-bx()-13,b=(int)y-by()-41;
  if(a<0||a>=180)return -1;
  if(b>=0&&b<20*rows())return 18+b/20*9+a/20;
  b-=20*rows()+25;
  if(b>=0&&b<60)return 54+b/20*9+a/20;
  if(b>=64&&b<84)return 81+a/20;
  if(b>=90&&b<110){if(!menu.getSlot(52).hasItem())return a<87?46:a>=93?50:-1;if(a<52)return 46;if(a>=56&&a<125)return 50;if(a>=129&&menu.getSlot(52).hasItem())return 52;}
  return -1;
 }
 @Override public boolean mouseClicked(double x,double y,int button){
  if(tree()){if(button==0&&book.opening<0&&AtlasRibbon.press(this,x,y))return true;if(button==0)book.click(book.x(x),book.y(y));return true;}
  if(lab())return press((int)x-lx(),(int)y-ly(),button);
  if(!bag())return super.mouseClicked(x,y,button);
  int i=hit(x,y);if(i>=0&&button==0)slotClicked(menu.getSlot(i),i,0,ClickType.PICKUP);return true;
 }
 void box(GuiGraphics g,int x,int y,int w,int h,int edge,int top,int bottom){
  g.fill(x+1,y,x+w-1,y+h,edge);g.fill(x,y+1,x+w,y+h-1,edge);
  g.fillGradient(x+1,y+1,x+w-1,y+h-1,top,bottom);
 }
 void drawBag(GuiGraphics g,int mx,int my,float t){
  renderBackground(g,mx,my,t);
  int h=bh(),n=rows()*9,s=41+rows()*20,over=hit(mx,my),used=0;
  for(int i=18;i<36;i++)if(menu.getSlot(i).hasItem()&&!menu.getSlot(i).getItem().is(Items.GRAY_STAINED_GLASS_PANE))used++;
  g.pose().pushPose();g.pose().translate(bx(),by(),0);
  box(g,-2,-2,210,h+5,0xff100c13,0xff392020,0xff1a1012);
  box(g,0,0,206,h,0xffb57a40,0xff85432a,0xff482222);
  box(g,5,5,196,h-10,0xff321c19,0xff244248,0xff10212d);
  for(int x:new int[]{2,202}){
   for(int i=7;i<h-7;i+=4)g.fill(x,i,x+1,i+2,0xffd69a58);
   for(int y:new int[]{2,h-7,s+6})box(g,x-1,y,4,5,0xff79451c,cream,gold);
  }
  box(g,7,6,192,29,0xffad763a,0xff27344c,ink);
  for(int x:new int[]{12,179}){
   box(g,x,0,15,32,0xff311d17,0xffad6336,0xff633323);
   box(g,x-1,12,17,12,0xff6a381b,cream,0xffcb893a);
   g.fill(x+2,15,x+13,21,0xff62311d);g.fill(x+7,17,x+9,23,gold);
  }
  g.drawCenteredString(font,"Алхимическая сумка",103,10,cream);
  String load=menu.getSlot(4).getItem().getHoverName().getString();
  String count=used+"/"+n;
  g.drawCenteredString(font,load.startsWith("Нагрузка")?count+"  ✦  "+load.replace(" · "," "):font.plainSubstrByWidth(load,146),103,22,0xff9adfd5);
  box(g,9,38,188,20*rows()+6,0xff936236,0xff0a1620,0xff162125);
  box(g,7,s+8,192,99,0xffbf8846,0xfff3d9a4,0xffc5955e);
  g.drawString(font,"Инвентарь",14,s+13,0xff492812,false);
  g.fill(17+font.width("Инвентарь"),s+17,191,s+18,0xffad773e);
  for(int j=0;j<n+36;j++){
   boolean top=j<n;int k=top?j:j-n,i=top?18+k:54+k,x=13+k%9*20,y=top?41+k/9*20:s+25+k/9*20+(k>=27?4:0);
   var stack=menu.getSlot(i).getItem();if(top&&stack.is(Items.GRAY_STAINED_GLASS_PANE))continue;
   box(g,x,y,19,19,i==over?0xffffed93:top?stack.isEmpty()?0xff456465:0xffbd9450:0xff69442b,i==over?0xff287271:top?0xff0b1924:0xff222333,i==over?0xff154044:top?0xff295358:0xff414357);
   if(!stack.isEmpty()){g.renderItem(stack,x+2,y+2);g.renderItemDecorations(font,stack,x+2,y+2);}
  }
  for(int i:new int[]{46,50,52}){
   boolean active=menu.getSlot(i).hasItem();
   int x=i==46?13:i==50?69:142,w=i==50?69:51;
   if(!active)continue;
   if(!menu.getSlot(52).hasItem()){x=i==46?13:106;w=87;}
   box(g,x,s+115,w,19,i==over?cream:gold,i==over?0xff397a73:0xff23454a,0xff102731);
   g.drawCenteredString(font,i==46?"Навыки":i==50?"Опознать":"Варка",x+w/2,s+121,cream);
  }
  g.pose().popPose();
  if(over>=0&&menu.getSlot(over).hasItem())g.renderTooltip(font,menu.getSlot(over).getItem(),mx,my);
 }
 @Override public void render(GuiGraphics g,int x,int y,float t){if(tree()){renderBackground(g,x,y,t);book.render(g,x,y);return;}if(lab()){classic=false;drawLab(g,x,y,t);return;}if(bag()){classic=false;drawBag(g,x,y,t);return;}super.render(g,x,y,t);if(width<350||hoveredSlot!=null&&(hoveredSlot.index>=54||hoveredSlot.getItem().getHoverName().getString().length()>26))renderTooltip(g,x,y);}
 @Override protected void slotClicked(Slot slot,int id,int button,ClickType type){
  if(slot==null||type!=ClickType.PICKUP)return;
  minecraft.getConnection().send(new net.minecraft.network.protocol.game.ServerboundContainerClickPacket(menu.containerId,menu.getStateId(),id,button,type,ItemStack.EMPTY,new it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap<>()));
 }
}
