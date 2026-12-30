package fw.aware;

import com.google.gson.Gson;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Native Aurora skills page. All geometry is in the same design space as the exported art. */
final class SkillBook {
 record Entry(int nativeIndex,String name,int b,int school,int ix,int x,int y,String hint,String desc,String type,int[] cost,String[] stats,int gate,int[][] extra,int[][][] req){}
 record Link(int from,int to,int[] xy,boolean extra){}
 record Layout(int index,int x,int y,int size,int[] label,Link[] links,String rarity,String kind){}
 record Row(int x,int y,int w,int h,int heroH,int bottomY){}
 record Card(Row[] ranks){}
 record Need(int skill,int level,int top){}
 static <T> T data(String path,Class<T> cls){
  try(var stream=SkillBook.class.getResourceAsStream("/assets/frosteye/textures/"+path+".json")){
   return new Gson().fromJson(new java.io.InputStreamReader(stream,java.nio.charset.StandardCharsets.UTF_8),cls);
  }catch(Exception e){throw new IllegalStateException(path,e);}
 }
 // The compact catalogue preserves the server's original IDs, so old books,
 // bindings and rank packets never slide into a different skill after a removal.
 static final int CAPACITY=Chapters.CAP;
 static final Entry[] entries=data("skills/tree",Entry[].class);
 static <T> T[] byId(T[] rows){
  if(rows.length!=entries.length)throw new IllegalStateException("Card or layout count differs from the catalogue");
  T[] result=Arrays.copyOf(rows,CAPACITY);Arrays.fill(result,null);
  for(int n=0;n<entries.length;n++){
   int id=entries[n].nativeIndex;
   if(id<0||id>=result.length||result[id]!=null||rows[n]==null||rows[n] instanceof Layout l&&l.index!=id)
    throw new IllegalStateException("Wrong Atlas key at "+n);
   result[id]=rows[n];
  }
  return result;
 }
 static final Entry[] all=byId(entries);
 static final Layout[] layout=byId(data("folio2/layout",Layout[].class));
 static boolean present(int i){return i>=0&&i<all.length&&all[i]!=null;}
 static final Link[] links=data("folio2/links",Link[].class);
 static final Card[] cards=byId(data("skills/stats",Card[].class));
 static final Double[] aspect=byId(data("folio2/aspect",Double[].class));
 static {ChapterPage.install();}
 static final int W=1672,H=941;
 static final int[] tabs={0,1,2,3,4,6,7,11},centers={451,557,663,795};
 static final int[] slots={-1,-1,-1,-1},levels=new int[all.length];
 static final Set<Integer> known=new HashSet<>();
 static final Map<String,ResourceLocation> textures=new HashMap<>();
 static void reset(){known.clear();Arrays.fill(slots,-1);Arrays.fill(levels,0);}
 static long time(){return net.minecraft.Util.getMillis();}
 final LabScreen s;
 final SeasonPage season=new SeasonPage(this);
 final ChapterPage chapters=new ChapterPage(this);
 boolean openedSpecial;
 final Font font=Minecraft.getInstance().font;
 final Map<Integer,Integer> memory=new HashMap<>();
 final Deque<Integer> history=new ArrayDeque<>();
 SkillRoute guide;int guided=-1,revision;
 final List<Need> requirements=new ArrayList<>();
 int branch=6,school=0,pick=91,drag=-1,from=-1,scroll,prevBranch=6,opening=-1,back=-1;
 int pending=-1,prior;
 int px,py,oldPick=-1,oldRank=-1,flash=-1,viewY,viewEnd,scrollLimit,hot=-1;
 int dragX,dragY;boolean moving,combos,pointer;
 long transition,reveal,hovered,pulse,cardStart,until,lastDrag;
 String message="";
 SkillBook(LabScreen screen){s=screen;QuietPage.invalidate();}
 boolean shown(Entry a){return a!=null&&a.b==branch&&branch!=10&&(branch!=3||a.school==school);}
 boolean unknown(int i){return !present(i)||all[i].b==10&&!known.contains(Chapters.node(i).chapter());}
 int[] magic=new int[CAPACITY];int forms,invested,formY;boolean readMagic,magicPage;
 int[] melee=new int[19],stealth=new int[15];int trans;boolean tomeStarted;
 int[] serverRanks=new int[Loadout.ids.length];
 void syncSlots(){
  var data=s.getMenu().getSlot(40).getItem().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
  int[] quiet=data.getIntArray("stealth");if(quiet.length==stealth.length)stealth=quiet;
  int[] magicRanks=data.getIntArray("arcana");if(magicRanks.length==CAPACITY)magic=magicRanks;
  var trial=data.getIntArray("pilgrimage");
  if(trial.length==4){trialId=trial[0];trialLeft=trial[1];trialProgress=trial[2];trialGoal=trial[3];}else trialId=-1;
  forms=data.getInt("forms");invested=data.getInt("inv");
  if(data.getBoolean("magicEntry")&&!magicPage){magicPage=true;go(3,0);}
  if(data.getBoolean("specialEntry")&&!openedSpecial){openedSpecial=true;go(10,0);}
  int book=data.getInt("revealMagic"),seen=data.getInt("magicBooks");
  for(int qi=0;qi<Pilgrimage.needed.length;qi++){
   int id=Pilgrimage.book(qi);
   if((seen&(1<<qi))==0)known.remove(id);
   else if(id==book&&!readMagic){
    readMagic=true;known.remove(id);select(id);discover(id);
   }else if(opening!=id)known.add(id);
  }
  research=data.getInt("research");trans=data.getInt("trans");
  if((trans&1)==0)known.remove(143);
  else if(data.getBoolean("revealTome")&&!tomeStarted){
   tomeStarted=true;known.remove(143);select(143);discover(143);
  }else if(opening!=143)known.add(143);
  int[] a=data.getIntArray("bindings"),r=data.getIntArray("learned");
  int[] branchRanks=data.getIntArray("melee");if(branchRanks.length==19)melee=branchRanks;
  if(r.length==Loadout.ids.length)serverRanks=r;
  if(a.length==4)for(int j=0;j<4;j++)slots[j]=present(a[j])?a[j]:-1;
  season.sync(data.getIntArray("season"),data.getIntArray("seasonPaid"));
 }
 void bind(int destination){
  if(!Chapters.active(drag)&&!Archery.active(drag)&&!Firearms.active(drag)&&!Defense.active(drag)&&!Arcana.active(drag)&&!(drag>=9&&drag<=27)&&(!(drag==99||drag>=81&&drag<=88)||serverRanks[drag==99?8:drag-81]<1)){note("Навык доступен только в предпросмотре");return;}
  net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,drag,from,destination));
  sound("slot");
 }
 int rank(int i){if(!present(i))return 0;if(Chapters.node(i)!=null||northatlas.ArcherySkills.managed(i)||northatlas.FirearmSkills.managed(i)||northatlas.SurvivalSkills.managed(i)||northatlas.DefenseSkills.managed(i)||Arcana.managed(i))return magic[i];if(i>=9&&i<=27)return melee[i-9];if(i==143)return (trans>>1)&3;var a=all[i];if(Stealth.managed(i))return Math.clamp(stealth[i-76],0,a.cost.length);return a.b==6?Math.clamp(magic[i],0,a.cost.length):levels[i];}
 int spent(boolean includeAlchemy){
  if(includeAlchemy)return invested;
  int value=0;
  for(int i=0;i<all.length;i++)if(present(i)&&(includeAlchemy?all[i].b!=10:!northatlas.ArcherySkills.managed(i)&&!northatlas.FirearmSkills.managed(i)&&!northatlas.SurvivalSkills.managed(i)&&!northatlas.DefenseSkills.managed(i)&&!Arcana.managed(i)&&!Stealth.managed(i)&&all[i].b!=1&&all[i].b!=6&&i!=143))
   for(int j=0;j<rank(i);j++)value+=all[i].cost[j];
  return value;
 }
 // Server purchases are never deducted a second time from the preview budget.
 int balance(){return funds(pick);}
 int funds(int i){
  if(!present(i))return 0;
  var token=s.getMenu().getSlot(40).getItem();
  int real=token.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getInt("points");
  return Chapters.node(i)!=null||northatlas.ArcherySkills.managed(i)||northatlas.FirearmSkills.managed(i)||northatlas.DefenseSkills.managed(i)||northatlas.SurvivalSkills.managed(i)||Arcana.managed(i)||Stealth.managed(i)||all[i].b==1||all[i].b==6?real:Math.max(0,real-spent(false));
 }
 int[][] path(int i){
  if(!present(i))return new int[0][];
  var a=all[i];int[][] best=new int[0][];int deficit=Integer.MAX_VALUE;
  for(var group:a.req){
   int n=0;for(var p:group)n+=Math.max(0,p[1]-rank(p[0]));
   if(n<deficit){best=group;deficit=n;}
  }
  if(rank(i)==0||a.extra.length==0)return best;
  int[][] out=Arrays.copyOf(best,best.length+a.extra.length);
  System.arraycopy(a.extra,0,out,best.length,a.extra.length);return out;
 }
 boolean locked(int i){
  if(unknown(i)||season.blocked(i)!=0||all[i].gate>0&&spent(true)<all[i].gate)return true;
  for(var p:path(i))if(rank(p[0])<p[1])return true;
  return false;
 }
 boolean can(int i){if(!present(i))return false;int lv=rank(i);return lv<all[i].cost.length&&!locked(i)&&funds(i)>=all[i].cost[lv];}
 void sound(String id){
  var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("frosteye","atlas_"+id));
  Minecraft.getInstance().getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound,1f,id.equals("learn")?.22f:.46f));
 }
 void select(int i){
  if(!present(i))return;
  var a=all[i];
  if(a.b!=branch||a.b==3&&school!=a.school){transition=time();prevBranch=branch==10?prevBranch:branch;sound("branch");}
  else sound("click");
  if(a.b!=10)chapters.exit();else chapters.select(i);
  branch=a.b;if(branch==3)school=a.school;pick=i;memory.put(branch==3?30+school:branch,i);scroll=0;cardStart=time();message="";combos=false;requirements.clear();
 }
 void go(int b,int sc){
  if(b==10)chapters.exit();
  if(b!=10&&Arrays.binarySearch(tabs,b)<0)return;
  back=-1;history.clear();Integer last=memory.get(b==3?30+sc:b);if(last!=null){select(last);return;}
  for(int i=0;i<all.length;i++)if(present(i)&&all[i].b==b&&(b!=3||all[i].school==sc)){select(i);return;}
 }
 // A single coordinate frame shared by the rendered book, its hit targets and its animation.
 int left(){return AtlasRibbon.left(s);}
 int top(){return AtlasRibbon.top(s);}
 float scale(){return Math.min(AtlasRibbon.width(s)/(float)W,AtlasRibbon.height(s)/(float)H);}
 int extra(){return round(AtlasRibbon.height(s)/scale())-H;}
 float origin(){return left()+(AtlasRibbon.width(s)-W*scale())*.5f;}
 int x(double a){return round((a-origin())/scale());}
 int y(double a){return round((a-top())/scale());}
 int flow(int y){return y+round(Math.clamp((y-162)/626.,0,1)*extra());}
 static final int TAB_H=95,TAB_STEP=106;
 int tabTop(int i){return 92+TAB_STEP*i+round((i+.5)*extra()/tabs.length);}
 int heroSpace(){return Math.min(59,round(extra()*.30));}
 int railShift(){return extra()/2;}
 void slice(GuiGraphics g,String key,int x,int y,int w,int srcH,int v,int h,int toH){
  if(h<=0||toH<=0)return;
  var id=textures.computeIfAbsent("folio2/"+key,k->ResourceLocation.fromNamespaceAndPath("frosteye","textures/"+k+".png"));
  RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  g.blit(id,x,y,w,toH,0f,v,w,h,w,srcH);
 }
 void paper(GuiGraphics g,String key){
  int delta=extra();
  slice(g,key,1140,80,532,861,0,500,500);
  slice(g,key,1140,580,532,861,500,100,100+delta);
  slice(g,key,1140,680+delta,532,861,600,261,261);
 }
 void tabs(GuiGraphics g){
  String key="nav"+branch;
  int p=0;
  for(int j=0;j<tabs.length;j++){
   int src=8+TAB_STEP*j,dst=tabTop(j)-84;
   if(dst>p)slice(g,key,0,80+p,161,861,0,3,dst-p);
   int h=Math.min(TAB_STEP,861-src);
   slice(g,key,0,80+dst,161,861,src,h,h);p=dst+h;
  }
  slice(g,key,0,80+p,161,861,858,3,861+extra()-p);
 }
 void panelMap(GuiGraphics g,int b){
  int h=861+extra();
  int w=round(1140*861./h);
  var id=textures.computeIfAbsent(b==10&&chapters.inside?"chapters/map"+Chapters.node(pick).chapter():"folio2/map"+b,k->ResourceLocation.fromNamespaceAndPath("frosteye","textures/"+k+".png"));
  RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  g.blit(id,0,80,1140,h,(1140-w)*.5f,0,w,861,1140,861);
 }
 static int round(double v){return (int)Math.round(v);}
 static float ease(double u){u=Math.clamp(u,0,1);return (float)(u*u*(3-2*u));}
 static void tint(int rgb,double a){RenderSystem.setShaderColor((rgb>>16&255)/255f,(rgb>>8&255)/255f,(rgb&255)/255f,(float)Math.clamp(a,0,1));}
 static void white(){RenderSystem.setShaderColor(1,1,1,1);}
 static void tex(GuiGraphics g,String path,int x,int y,int w,int h){
  if(w<=0||h<=0)return;
  var id=textures.computeIfAbsent(path,k->ResourceLocation.fromNamespaceAndPath("frosteye","textures/"+k+".png"));
  RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
  g.blit(id,x,y,w,h,0f,0f,128,128,128,128);
 }
 static void pic(GuiGraphics g,String id,int x,int y,int w,int h){tex(g,"folio2/"+id,x,y,w,h);}
 static void slotIcon(GuiGraphics g,int i,int x,int y,int size){
  icon(g,i,x,y,size);
 }
 static void icon(GuiGraphics g,int i,int x,int y,int size){tex(g,(Chapters.node(i)!=null?"chapters/i":"skills/i")+i,x-size/2,y-size/2,size,size);}
 static void center(GuiGraphics g,String id,int x,int y,int size){pic(g,id,x-size/2,y-size/2,size,size);}
 void text(GuiGraphics g,String str,int x,int y,float z,int color,int limit,boolean mid){
  int w=font.width(str);if(w<1)return;
  z=Math.min(z,(float)limit/w);
  g.pose().pushPose();g.pose().translate(mid?x-w*z*.5f:x,y,0);g.pose().scale(z,z,1);
  g.drawString(font,str,0,0,color,false);g.pose().popPose();
 }
 int node(int x,int y){
  if(branch==10)return chapters.hit(x,y);
  for(int i=0;i<all.length;i++)if(shown(all[i])){
   var n=layout[i];int[] a=n.label;
   if(Math.abs(x-n.x)<=n.size/2&&Math.abs(y-flow(n.y))<=n.size/2||
       a!=null&&x>=a[0]&&x<=a[0]+a[2]&&y>=a[1]+flow(n.y)-n.y&&y<=a[1]+flow(n.y)-n.y+a[3])return i;
  }
  return -1;
 }
 int slot(int x,int y){if(Math.abs(y-extra()-877)<=47)for(int j=0;j<4;j++)if(Math.abs(x-centers[j])<=47)return j;return -1;}
 void note(String text){message=text;until=time()+2000;}
 // These prerequisite ranks are purchased at their Atlas prices, but do
 // not pretend the unintegrated side branches are playable. Open their card
 // first rather than spending points with an unlabeled shortcut.
 void buy(int i){
  if(!present(i))return;
  var a=all[i];if(rank(i)>=a.cost.length||unknown(i))return;
  if(locked(i)){note(season.why(i));return;}
  if(!can(i)){note("Не хватает очков");return;}
  if(Chapters.node(i)!=null){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-11,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(northatlas.ArcherySkills.managed(i)){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-10,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(northatlas.FirearmSkills.managed(i)){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-9,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(northatlas.DefenseSkills.managed(i)){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-8,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(northatlas.SurvivalSkills.managed(i)){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-7,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(Stealth.managed(i)){
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-6,rank(i)));
   if(i!=pick){pending=i;prior=rank(i);}return;
  }
  if(a.b==1||Arcana.managed(i)){net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,i,-2,-2));if(i!=pick){pending=i;prior=rank(i);}return;}
  if(i==143)s.action(41);else if(a.b==6)s.action(s.skillSlot(a.ix));
  else levels[i]++;
  if(i!=pick&&a.b!=6){pulse=time();flash=i;sound("learn");}else if(i!=pick){pending=i;prior=rank(i);}
 }
 void discover(int i){
  if(!present(i)||all[i].b!=10)return;
  chapters.exit();pick=i;memory.put(10,i);opening=i;reveal=time();sound("discovery");requirements.clear();scroll=0;
 }
 void returnToGoal(){int i=back;back=history.isEmpty()?-1:history.pop();select(i);}
 void click(int x,int y){
  if(opening>=0)return;
  drag=from=-1;moving=false;pointer=false;px=x;py=y;
  if(x<0||x>=W||y<0||y>=H+extra())return;
  if(season.shown()){season.click(x,y);return;}
  if(x>=909&&x<1135&&y>=85&&y<=157){season.show(1);sound("click");return;}
  if(branch==11&&(x>=147&&x<400&&y>=95&&y<149||y<80&&x>=1260)){
   history.clear();back=-1;select(northatlas.ArcherySkills.RAIN);return;
  }
  if(y<80){if(x<565)AtlasRibbon.press(s,AtlasRibbon.x(s)+10,AtlasRibbon.top(s)+35);else if(x>=1260)go(branch==10?prevBranch:10,school);return;}
  if(x<145&&y>=92){for(int i=0;i<tabs.length;i++)if(y>=tabTop(i)&&y<tabTop(i)+TAB_H&&x<(tabs[i]==branch?145:115)){go(tabs[i],school);return;}return;}
  if(branch==3&&x>=150&&x<=300&&y>=95&&y<=150){combos=!combos;sound("click");return;}
  if(branch==10&&chapters.click(x,y))return;
  if(combos&&x<1140){comboClick(x,y-railShift());return;}
  if(branch==3&&y>=161&&y<=212&&x>=150&&x<1116){go(3,(x-150)/161);return;}
  int k=slot(x,y);if(k>=0){from=k;drag=slots[k];return;}
  int i=node(x,y);
  if(i>=0){
   if(guide!=null&&"entry".equals(guide.state(i))){if(back>=0)history.push(back);back=pick;}else{back=-1;history.clear();}
   if(unknown(i)){if(Pilgrimage.index(i)>=0){select(i);return;}if(i==143){select(i);note("Сварите три разных состава и прочтите книгу");return;}discover(i);return;}
   select(i);
   if(rank(i)>0&&Set.of("attack","active").contains(all[i].type))drag=i;
   return;
  }
  if(x<1140)return;
  if(unknown(pick)){if(Pilgrimage.index(pick)>=0||pick==143){trialClick(x,y);return;}y-=extra();if(x>=1161&&x<1651&&y>=861&&y<924)discover(pick);return;}
  if(back>=0&&x>=1166&&x<1440&&y>=110&&y<154){returnToGoal();return;}
  if(y>=viewY&&y<viewEnd&&formY>0&&y>=formY&&y<formY+52&&x>=1173&&x<1639){
   int next=Math.floorMod(form()+(x<1406?-1:1),pick==52?6:2);
   net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,pick,-3,next));return;
  }
  if(y>=viewY&&y<viewEnd)for(var req:requirements)if(y+scroll>=req.top&&y+scroll<req.top+58){
   int j=req.skill;
   int rel=y+scroll-req.top;
   if(x<1173||x>=1639)return;
   if(can(j)&&rank(j)<req.level&&x>=(rank(j)>0?1468:1480)){
    if(rel>=7&&rel<54)buy(j);
   }else{if(back>=0)history.push(back);back=pick;select(j);}
   return;
  }
  y-=extra();if(x>=1161&&x<1651&&y>=857&&y<925&&!locked(pick)){
   if(pick==90&&rank(90)>0)net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,90,-5,0));
   else buy(pick);
  }
 }
 boolean trash(int x,int y){return Math.abs(x-958)<48&&Math.abs(y-extra()-878)<48;}
 boolean moved(int x,int y){return Math.abs(x-px)+Math.abs(y-py)>10;}
 void motion(double u,double v){if(drag>=0){pointer=true;dragX=x(u);dragY=y(v);}}
 void release(int x,int y){
  if(season.shown())return;
  pointer=false;
  if(drag<0)return;
  if(moving||moved(x,y)){
   int d=slot(x,y);
   if(from>=0&&trash(x,y)){bind(-1);}
   else if(d>=0&&((d==3)==all[drag].type.equals("attack"))){
    bind(d);
   }else if(d>=0)note("Другая ячейка");
  }
  drag=from=-1;moving=false;
 }
 void wheel(int x,int y,double dy){
  if(season.shown()){season.wheel(x,y,dy);return;}
  if(x>1140&&opening<0)scroll=Math.clamp(scroll-(int)Math.signum(dy)*54,0,scrollLimit);
 }
 boolean escape(){
  if(season.shown()){season.close();return true;}
  if(combos){combos=false;return true;}
  if(opening>=0){reveal=time()-BookScene.duration;return true;}
  if(back>=0){returnToGoal();return true;}
  if(branch==10&&chapters.inside){chapters.shelf();return true;}
  if(s.getMenu().getSlot(52).hasItem()){s.action(52);return true;}
  return false;
 }
 void line(GuiGraphics g,Link edge,String state,double t){
  int[] xy=edge.xy.clone();for(int k=1;k<xy.length;k+=2)xy[k]=flow(xy[k]);
  Layout a0=layout[edge.from],a1=layout[edge.to];
  int end=xy.length-2;
  xy[0]=a0.x;xy[1]=flow(a0.y);xy[end]=a1.x;xy[end+1]=flow(a1.y);
  if(xy.length>6){
   if(Math.abs(xy[2]-xy[0])<8){
    xy[2]=xy[0];int d=xy[3]-xy[1];
    if(Math.abs(d)<a0.size*.94)xy[3]=xy[1]+Integer.signum(d)*Math.min(Math.abs(d),round(a0.size*.45));
   }
   if(Math.abs(xy[end-2]-xy[end])<8){
    xy[end-2]=xy[end];int d=xy[end-1]-xy[end+1];
    if(Math.abs(d)<a1.size*.94)xy[end-1]=xy[end+1]+Integer.signum(d)*Math.min(Math.abs(d),round(a1.size*.45));
   }
  }
  boolean lit=state.equals("met"),focus=state.equals("path"),opt=state.equals("option");
  double alpha=state.equals("dim")?.125:lit||focus?1:opt?.87:.83;
  int color=opt?0xd8adff:lit?0xffc355:focus?0x77efff:0x9bc7fb;
  for(int j=2;j<xy.length;j+=2){
   int x=xy[j-2],y=xy[j-1],dx=xy[j]-x,dy=xy[j+1]-y,d=round(Math.hypot(dx,dy));
   if(d<1)continue;
   g.pose().pushPose();g.pose().translate(x,y,0);g.pose().mulPose(Axis.ZP.rotation((float)Math.atan2(dy,dx)));
   tint(0x08132a,.98*alpha);pic(g,"beam",-2,-11,d+4,22);
   tint(color,focus?.48:.32*alpha);pic(g,"beam",-1,-7,d+2,14);
   tint(color,alpha);int r=lit||focus?4:3;
   if(opt){for(int k=0;k<d;k+=12)pic(g,"beam",k,-r,Math.min(6,d-k),r*2);}
   else pic(g,"beam",-1,-r,d+2,r*2);
   g.pose().popPose();
  }
  for(int j=2;j<xy.length-2;j+=2){
   int x=xy[j],y=xy[j+1];
   if(Math.hypot(x-xy[0],y-xy[1])<a0.size*.51||Math.hypot(x-xy[end],y-xy[end+1])<a1.size*.51)continue;
   double a=alpha*(.94+.06*Math.sin(t*2.7+edge.to));
   int size=round((lit||focus?26:21)*(xy.length>6?.74:1));
   tint(color,a*.8);center(g,"spark",x,y,size+12);
   tint(lit?0xfff5b8:focus?0xf0ffff:0xe0efff,a);center(g,"star",x,y,size);
  }
  if(focus||lit){
   double u=(t*.42+edge.to*.71)%1;int k=2*(int)(u*(xy.length/2-1));double f=u*(xy.length/2-1)-k/2;
   int x=round(xy[k]+(xy[k+2]-xy[k])*f),y=round(xy[k+1]+(xy[k+3]-xy[k+1])*f);
   tint(color,.78);center(g,"spark",x,y,20);tint(0xffffff,.97);center(g,"star",x,y,11);
  }
  white();
 }
 void weather(GuiGraphics g,double t){
  float k=1+extra()/861f,z=scale();
  g.enableScissor(round(origin()+Math.max(0,570-480*k)*z),round(top()+(80+36*k)*z),round(origin()+1140*z),round(top()+(941+extra())*z));
  AuroraWeather.render(g,branch,t,Math.clamp((float)((time()-transition)*.00235),0,1),extra());
  g.disableScissor();
 }
 void drawNode(GuiGraphics g,int i,long now){
  var n=layout[i];boolean chosen=i==pick&&!unknown(i);
  double hover=i==hot&&opening<0?ease((now-hovered)/135.):0;
  int x=n.x,y=flow(n.y);
  double ratio=n.size/103.*(1+hover*.05);
  if(unknown(i)){
   if(pick==i&&opening<0){tint(0xffcd6a,.78);center(g,"spark",x,y,172);white();}
   center(g,"book",x,y,round(150*ratio));
   if(pick==i&&opening<0){tint(0xffeb9f,.85+.15*Math.sin(now*.004));center(g,"star",x-55,y,20);center(g,"star",x+55,y,20);white();}
   return;
  }
  if(chosen||hover>0){
   tint(chosen?0xffb52b:0x8deffe,chosen?.34+.12*Math.sin(now*.003):.35*hover);center(g,"spark",x,y,round(190*ratio));white();
  }
  int lv=rank(i);
  String state=guide==null?"":guide.state(i);
  boolean dim=state.equals("unrelated")&&hot!=i;
  String kind=branch==10&&!chapters.inside?n.rarity:lv>0?(can(i)?"learnedaffordable":"learned"):locked(i)?"locked":can(i)?"affordable":"normal";
  if(state.equals("needed")||state.equals("entry")&&can(i)||state.equals("optional")&&locked(i))kind=state;
  if(dim)tint(0xbdbfce,.39);
  int size=round(170*ratio);
  String rim="node"+kind+(chosen?"on":"");
  int rimY=y+(chosen?0:round(4*ratio));
  center(g,rim,x,rimY,size);
  if(i>=140)icon(g,i,x,y,round((branch==11?85:78)*ratio));
  else{
   int len=round(100*ratio*(chosen?1.075:1));
   String sheet="folio2/sigils"+((locked(i)&&!chosen||dim)?1:0);
   var img=textures.computeIfAbsent(sheet,k->ResourceLocation.fromNamespaceAndPath("frosteye","textures/"+k+".png"));
   g.blit(img,x-len/2,y-len/2,len,len,(float)(i%16*100),i/16*100,100,100,1600,900);
  }
  white();
  if(!dim&&(kind.equals("locked")||kind.equals("needed")||kind.equals("optional")||kind.contains("affordable")||kind.equals("entry"))){
   boolean lock=kind.equals("locked")||kind.equals("needed")||kind.equals("optional");
   int u=lock?104:106,v=lock?98:19;
   int a=round(u*size/170.),b=round(v*size/170.),w=round((lock?25:44)*size/170.);
   if(chosen){a+=2;b+=lock?2:-2;}
   // Redraw just the foreground badge over the icon.
   var id=textures.get("folio2/"+rim);
   if(id!=null)g.blit(id,x-size/2+a,rimY-size/2+b,w,w,(float)a,b,w,w,size,size);
  }
  if(chosen){
   tint(0xffeeac,.6+.39*Math.sin(now*.004));for(int a=0;a<4;a++){
    int dx=a==0?-1:a==1?1:0,dy=a==2?-1:a==3?1:0;
    center(g,"star",x+dx*round(55*ratio),y+dy*round(55*ratio),round(21*ratio));
   }white();
  }
  if(branch==10&&chapters.inside)chapters.label(g,i,x,y);
  if(n.label!=null){int[] r=n.label;pic(g,"label"+i,r[0],r[1]+y-n.y,r[2],r[3]);}
  if(flash==i&&now-pulse<960){
   double u=(now-pulse)/960.;
   tint(0xffcd6e,.88*(1-u));center(g,"spark",x,y,round(220*u+128));
   for(int a=0;a<19;a++){
    double ang=a*2.4+u*.36,r=32+Math.sqrt(u)*(46+a%6*6);
    tint(a%3==0?0xffffff:0xffe483,1-u*u);
    center(g,"star",x+round(r*Math.cos(ang)),y+round(r*Math.sin(ang)),round((19-a%7)*(1-u)));
   }white();
  }
 }
 void strip(GuiGraphics g,int x,int y,long now){
  pic(g,"slotsempty",344,811,558,130);
  for(int j=0;j<4;j++){
   int cx=centers[j],i=slots[j];
   boolean over=j==slot(x,y),allowed=moving&&((j==3)==all[drag].type.equals("attack"));
   if(allowed||over){tint(allowed?0x77ffd5:0xffce71,over?.66:.23);center(g,"spark",cx,877,111);white();}
   if(i<0){int u=cx-344-16;g.blit(textures.computeIfAbsent("folio2/slots",k->ResourceLocation.fromNamespaceAndPath("frosteye","textures/folio2/slots.png")),cx-16,861,32,32,(float)u,50,32,32,558,130);}
   else{if(moving&&j==from)tint(0xffffff,.28);slotIcon(g,i,cx,877,72);white();}
  }
  if(moving&&from>=0){
   double a=ease((now-lastDrag)/155.);
   tint(0xffffff,a);center(g,"remove",958,877,round(82*(.82+.18*a)*(trash(x,y)?1.1:1)));white();
  }
 }
 void header(GuiGraphics g){
  pic(g,branch==10?"special":"header",0,0,W,80);
  g.fill(116,22,537,62,0xff20243a);
  tabs(g);if(branch==10)chapters.header(g);else pic(g,"title"+branch,400,80,467,82);
  if(branch==11)pic(g,"archery_legend",140,80,980,110);
  pic(g,"points",926,90,201,65);
  String pts=Integer.toString(balance());
  if(pts.length()>3)text(g,pts,1079,114,2.4f,0xffffda78,60,true);
  else for(int i=0;i<pts.length();i++)pic(g,"num"+pts.charAt(i),1064+16*i-8*(pts.length()-1),103,26,40);
  if(branch==3)pic(g,"schools"+school,150,161,966,50);
 }
 // A single illustrated atlas. Inset each cell two pixels to exclude adjacent
 // artwork under linear filtering and keep faces visible at every GUI scale.
 static int soloScene(int i){
  return switch(i){
   case 140->0;case 173->1;case 175->2;case 198->3;case 148->4;
   case 203->5;case 204->6;case 158->7;case 245->8;case 249->9;
   default->-1;
  };
 }
 void hero(GuiGraphics g,int i,int h,long now){
  pic(g,"border",1157,97,498,h+8);
  int scene=branch==10&&chapters.inside?soloScene(i):-1;
  String k=scene>=0?"chapters/solo":branch==10?"chapters/"+(chapters.inside?"a":"portrait")+i:"skills/a"+i;
  var id=textures.computeIfAbsent(k,z->ResourceLocation.fromNamespaceAndPath("frosteye","textures/"+z+".png"));
  double image=branch==10?(chapters.inside?500./246:chapters.aspect(i)):aspect[i];
  double ratio=478./(h-10),z=1+.035*(1-ease((now-cardStart)/340.));
  int w=round(10000*Math.min(1,ratio/image)/z),height=round(10000*Math.min(1,image/ratio)/z);
  float anchor=branch!=10?.25f:switch(i){case 150,152,153,154,155->.10f;case 156,157,158->.29f;default->.12f;};
  if(branch==10)anchor=chapters.inside?.50f:chapters.anchor(i);
  if(scene>=0){
   int top=round(1717.*(scene/2)/5)+2,bottom=round(1717.*(scene/2+1)/5)-2;
   int fw=454,fh=bottom-top;
   int sw=Math.min(fw,round(Math.min(fw,fh*ratio)/z)),sh=Math.min(fh,round(Math.min(fh,fw/ratio)/z));
   // The pulse and bandage are lower in their scenes. The faces of the
   // kneeling paladin and the archon sit much closer to the top edge.
   double focus=switch(scene){case 0,1->.34;case 3,7->.24;case 6,9->.47;default->.055;};
   float u=(scene%2)*458+2+(fw-sw)*.5f;
   g.blit(id,1166,106,480,h-10,u,top+(float)((fh-sh)*focus),sw,sh,916,1717);
  }else g.blit(id,1166,106,480,h-10,(10000-w)*.5f,(10000-height)*anchor,w,height,10000,10000);
  String type=branch==10&&!chapters.inside?Chapters.owner(i).kind():layout[i].kind;
  int width=switch(type){case "active"->174;case "context"->205;case "passive"->186;case "attack"->191;case "rare"->142;case "epic"->179;case "legendary"->202;default->188;};
  pic(g,"badge"+type,1160,101+h-61,width,45);
  if(back>=0){
   String label="‹ "+all[back].name;
   g.fill(1166,110,1440,154,0xf321263a);
   text(g,label,1178,123,2.25f,0xffffe8b6,250,false);
  }
 }
 void req(GuiGraphics g,String key,int x,int y,int w,int h){tex(g,"reqs/"+key,x,y,w,h);}
 List<int[]> alternatives(){
  var groups=all[pick].req;
  if(groups.length<2)return Arrays.asList(path(pick));
  var result=new ArrayList<int[]>();var common=new ArrayList<int[]>();
  for(var p:groups[0])if(Arrays.stream(groups).allMatch(group->Arrays.stream(group).anyMatch(q->Arrays.equals(p,q))))common.add(p);
  result.addAll(common);
  if(!common.isEmpty())result.add(new int[]{-2});
  for(int k=0;k<groups.length;k++){
   if(k>0)result.add(new int[]{-1});
   for(var p:groups[k])if(common.stream().noneMatch(q->Arrays.equals(p,q)))result.add(p);
  }
  return result;
 }
 int conditions(GuiGraphics g,int top,boolean draw){
  var a=all[pick];
  if(!locked(pick))return top;
  top+=Math.min(31,extra()/6);
  if(draw)req(g,"heading",1173,top-scroll+8,466,29);
  top+=43;
  if(season.blocked(pick)==2||season.blocked(pick)==3){
   if(draw)text(g,season.why(pick),1175,top-scroll+7,2.1f,0xff8a381d,452,false);
   top+=36;
  }
  if(a.gate>0){
   if(draw){
    text(g,"Вложено в навыки",1175,top-scroll+8,2,0xff653b20,310,false);
    text(g,spent(true)+" / "+a.gate,1575,top-scroll+8,2.2f,spent(true)>=a.gate?0xff14534c:0xff843b24,115,true);
   }
   top+=35;
  }
  for(var p:alternatives()){
   if(p[0]<0){boolean or=p[0]==-1;int h=or?24:29;if(draw)req(g,or?"or":"oneof",1173,top-scroll,466,h);top+=h;continue;}
   int i=p[0],lv=rank(i);boolean met=lv>=p[1];
   if(draw){
    int y=top-scroll;
    requirements.add(new Need(i,p[1],top));
    if(branch==10)chapters.requirement(g,i,p[1],lv,y,met);else req(g,"row"+i+"_"+(met?"met":lv+"_"+p[1]),1173,y,466,59);
    if(!met){
     if(can(i)){int w=lv>0?171:159;req(g,(lv>0?"upgrade":"learn")+all[i].cost[lv],1639-w,y+7,w,47);}
     else req(g,"route",1518,y+7,121,47);
    }
   }
   top+=59;
  }
  return top;
 }
 int form(){return pick==52?forms&7:(forms>>(pick==154?3:4))&1;}
 boolean configurable(){return (pick==52||pick==154||pick==155)&&rank(pick)>0;}
 void forms(GuiGraphics g,int x,int y){
  int value=form();
  String option=pick==52?Arcana.SCHOOL[value]:pick==154?(value==0?"Поле на снегу":"Настил над водой"):(value==0?"Медведь":"Ворон");
  g.fill(1173,formY,1639,formY+52,0xff784525);g.fill(1176,formY+3,1636,formY+49,0xffe6b066);
  g.fill(1178,formY+5,1634,formY+47,y>=formY&&y<formY+52&&x>=1173&&x<1639?0xff285c59:0xff183c40);
  text(g,"‹",1200,formY+9,3,0xffffda8f,30,true);text(g,"›",1611,formY+9,3,0xffffda8f,30,true);
  text(g,option,1406,formY+15,2.4f,0xffffedc5,365,true);
  if(pick==52)text(g,Arcana.BONUS[value],1406,formY+65,2.1f,0xff115451,460,true);
  text(g,"Смена через 30 с вне боя",1406,formY+(pick==52?97:67),1.85f,0xff653b20,460,true);
 }
 // A sealed book explains how to earn it without revealing the reward's name or art.
 int research,trialId=-1,trialLeft,trialProgress,trialGoal;
 int trialNeed(int i){return i<0?91:i==6&&rank(73)>0&&rank(74)<1?74:Pilgrimage.needed[i];}
 boolean withBook(){var p=Minecraft.getInstance().player;return p!=null&&Pilgrimage.plain(p.getMainHandItem());}
 void trialClick(int x,int y){
  int i=Pilgrimage.index(pick),requires=trialNeed(i);
  if(x<1170||x>=1642)return;
  boolean button=y>=830+extra()&&y<911+extra();
  if(y>=636+extra()&&y<727+extra()||button&&rank(requires)==0){
   if(back>=0)history.push(back);back=pick;select(requires);sound("click");return;
  }
  if(!button)return;
  if(i<0){
   if(research<3){back=pick;select(91);sound("click");}else s.onClose();
   return;
  }
  if(trialId==i){s.onClose();return;}
  if(trialId>=0){select(Pilgrimage.book(trialId));sound("click");return;}
  if(!withBook()){note("Нужна обычная книга в основной руке");return;}
  net.neoforged.neoforge.network.PacketDistributor.sendToServer(new Loadout.Request(s.getMenu().containerId,pick,-4,-4));
  sound("click");
 }
 void trialCard(GuiGraphics g,int x,int y){
  int i=Pilgrimage.index(pick),delta=extra(),requires=trialNeed(i);
  boolean brew=i<0,ongoing=!brew&&trialId==i,other=!brew&&trialId>=0&&!ongoing,ready=rank(requires)>0;
  paper(g,"paper");
  slice(g,"sealedcard",1140,80,532,861,0,275,275);
  int ink=0xff412510,bronze=0xff925222,green=0xff13564c;
  String duration=brew?research+" / 3":ongoing?String.format(Locale.ROOT,"%d:%02d",trialLeft/60,trialLeft%60):Pilgrimage.length(i);
  text(g,brew?"Исследование":ongoing?"Испытание идёт":"Испытание книги",1176,375,2.1f,bronze,308,false);
  text(g,duration,1582,375,2.1f,green,112,true);
  g.fill(1176,404,1637,406,0xffb48647);
  text(g,brew?Chapters.owner(143).trial():Pilgrimage.title[i],1176,429,3.2f,ink,459,false);
  var lines=font.getSplitter().splitLines(brew?Chapters.owner(143).task():Pilgrimage.task[i],210,net.minecraft.network.chat.Style.EMPTY);
  float zoom=Math.min(2.16f,(143+Math.min(40,delta))/(float)(lines.size()*13));
  for(int j=0;j<lines.size();j++)text(g,lines.get(j).getString(),1176,479+round(j*zoom*13),zoom,ink,461,false);
  int yy=636+delta;boolean hover=x>=1170&&x<1642&&y>=yy&&y<yy+91;
  g.fill(1171,yy,1641,yy+91,hover?0xff97652e:0xffbb894c);
  g.fill(1173,yy+2,1639,yy+89,hover?0xfffee7b5:0xffe6c894);
  g.fill(1183,yy+11,1252,yy+80,0xff915628);g.fill(1186,yy+14,1249,yy+77,0xff17233a);
  icon(g,requires,1218,yy+46,59);
  text(g,ready?"Изучено":"Нужен навык",1269,yy+17,1.96f,ready?green:bronze,308,false);
  text(g,all[requires].name,1269,yy+48,2.32f,ink,326,false);
  text(g,"›",1614,yy+31,3f,green,23,true);
  String explain=brew?research>=3?"Книга в инвентаре":"Разных составов   "+research+" / 3":ongoing?"Выполнено   "+trialProgress+" / "+trialGoal:other?"Уже идёт другое испытание":"Обычная книга в основной руке";
  text(g,explain,1406,752+delta,2.25f,ink,460,true);
  text(g,brew?research>=3?"Возьмите её в руку и нажмите ПКМ":"Shift + ПКМ по варочной стойке":ongoing?Pilgrimage.hint[i]:other?Pilgrimage.title[trialId]:"Книга изменится после победы",1406,789+delta,1.93f,bronze,467,true);
  String button=brew?research>=3&&ready?"Вернуться в игру":"К основам алхимии":ongoing?"Продолжить":!ready?"К нужному навыку":other?"К текущему заданию":"Начать испытание";
  boolean active=brew||ongoing||!ready||other||withBook(),over=x>=1170&&x<1642&&y>=830+delta&&y<911+delta;
  int color=active?over?0xff20655c:0xff164940:0xff29334b;
  g.fill(1171,830+delta,1641,911+delta,0xff55341d);
  g.fill(1174,833+delta,1638,908+delta,over?0xffffde8e:0xffd49f59);
  g.fill(1177,836+delta,1635,905+delta,color);
  text(g,button,1406,857+delta,2.82f,active?0xffffefcf:0xffe0cba6,414,true);
 }
 void card(GuiGraphics g,long now,int x,int y){
  formY=0;
  requirements.clear();
  if(unknown(pick)){
   if((pick==143||Pilgrimage.index(pick)>=0)&&opening<0){trialCard(g,x,y);return;}
   paper(g,"sealedcard");y-=extra();
   if(opening>=0){pic(g,"reading",1161,858+extra(),490,70);g.fill(1140,80,1672,941+extra(),(round(100*Math.min(ease((now-reveal)/310.),ease((BookScene.duration-now+reveal)/260.)))<<24)|0x0b1021);}
   else if(x>=1161&&x<1651&&y>=861&&y<924)g.fill(1166,866+extra(),1646,918+extra(),0x24fffed5);
   return;
  }
  if(branch==10&&!chapters.inside){chapters.cover(g,now,x,y);return;}
  int lv=rank(pick),cap=all[pick].cost.length;
  boolean max=lv==cap,ready=can(pick);
  var row=cards[pick].ranks[lv];
  paper(g,"paper");
  hero(g,pick,row.heroH+heroSpace(),now);
  if(branch==10)chapters.infoButton(g);
  viewY=row.y+heroSpace();viewEnd=extra()+(max?826:ready?807:814);
  int body=row.h+QuietPage.height(pick)+(configurable()?(pick==52?139:108):0);
  scrollLimit=Math.max(0,conditions(g,viewY+body,false)-viewEnd+6);scroll=Math.clamp(scroll,0,scrollLimit);
  float z=scale();
  g.enableScissor(round(origin()+1161*z),round(top()+viewY*z),round(origin()+1651*z),round(top()+viewEnd*z));
  String duration=pick==northatlas.FirearmSkills.STEP&&rank(2)>0?"_end"+Math.min(3,rank(2)):"";
  tex(g,(branch==10?"chapters/body":"skills/body")+pick+"_"+lv+duration,row.x,viewY-scroll,row.w,row.h);
  QuietPage.draw(this,g,pick,viewY+row.h-scroll,x,y);
  if(configurable()){formY=viewY+row.h+5-scroll;forms(g,x,y);}
  conditions(g,viewY+body,true);
  g.disableScissor();
  if(scrollLimit>0){
   int len=viewEnd-viewY,h=len*len/(len+scrollLimit),pos=viewY+(len-h)*scroll/scrollLimit;
   g.fill(1646,viewY,1650,viewEnd,0x44643625);g.fill(1646,pos,1650,pos+h,0xbb864f24);
  }
  pic(g,"grade"+cap+lv,1161,viewEnd,490,52);
  g.pose().pushPose();g.pose().translate(0,extra(),0);y-=extra();
  if(max&&pick==90){
   g.fill(1167,867,1645,920,0xff523621);g.fill(1170,870,1642,917,0xffdeb374);
   g.fill(1172,872,1640,915,x>=1161&&x<1651&&y>=857&&y<925?0xff216350:0xff19473f);
   text(g,"Осмотреть следы",1406,880,2.77f,0xffffedc6,438,true);
  }else if(max)pic(g,"full",1161,878,490,45);
  else{
   int cost=all[pick].cost[lv];
   if(ready){
    pic(g,(lv==0?"learn":"upgrade")+cost,1161,856,490,68);
    if(x>=1161&&x<1651&&y>=857&&y<925)g.fill(1168,862,1644,919,0x24fffed5);
   }else if(locked(pick))req(g,"cost"+cost,1167,866,478,55);
   else{
    g.fill(1167,866,1645,921,0xff2b263a);
    text(g,"Не хватает очков",1191,884,2.35f,0xffffdda1,322,false);
    text(g,"+"+(cost-balance()),1592,882,2.7f,0xfffbc368,80,true);
   }
  }
  g.pose().popPose();
 }
 final ComboPage combo=new ComboPage();
 void comboClick(int x,int y){combo.click(x,y);sound("click");}
 void comboDraw(GuiGraphics g,int x,int y){if(combos){g.fill(146,80,1140,941+extra(),0xff1d2339);g.pose().pushPose();g.pose().translate(0,railShift(),0);combo.render(g,x,y-railShift());g.pose().popPose();}ComboPage.button(g,x>=150&&x<=300&&y>=95&&y<=150);}
 void render(GuiGraphics g,int mx,int my){
  syncSlots();
  int x=pointer?dragX:x(mx),y=pointer?dragY:y(my),over=node(x,y);long now=time();
  if(opening>=0&&now-reveal>=BookScene.duration&&known.add(opening)){
   pick=opening;scroll=0;cardStart=now;back=-1;oldPick=-1;
  }
  if(hot!=over){hovered=now;hot=over;}
  if(!moving&&pointer&&drag>=0&&moved(x,y)){moving=true;lastDrag=now;}
  if(pending>=0&&rank(pending)>prior){flash=pending;pending=-1;pulse=now;sound("learn");}
  if(oldPick==pick&&rank(pick)>oldRank){flash=pick;pulse=now;sound("learn");}
  oldPick=pick;oldRank=rank(pick);
  g.fill(0,0,s.width,s.height,0x530c1020);g.fill(left()+3,top()+3,left()+AtlasRibbon.width(s)+4,top()+AtlasRibbon.height(s)+5,0xa010111c);
  g.fill(left(),top(),left()+AtlasRibbon.width(s),top()+AtlasRibbon.height(s),0xff191c2e);
  g.pose().pushPose();float z=scale();g.pose().translate(origin(),top(),0);g.pose().scale(z,z,1);
  white();
  if(season.shown()){
   season.draw(g,x,y,now);g.pose().popPose();
   g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель",round(534*scale())),round(origin()+117*scale()),top()+round(40*scale()-4),0xffffedc5,false);
   AtlasRibbon.draw(g,s,mx,my);return;
  }
  double t=now*.001;
  float fade=ease((now-transition)/335.);
  if(fade<1)panelMap(g,prevBranch);
  tint(0xffffff,fade);panelMap(g,branch);white();
  weather(g,t);
  g.pose().pushPose();g.pose().translate(0,(1-fade)*13,0);
  int hash=1;for(int i=0;i<all.length;i++)hash=31*hash+rank(i);
  if(guided!=pick||revision!=hash){guide=SkillRoute.resolve(this,pick);guided=pick;revision=hash;}
  for(int pass=0;pass<2;pass++)for(var e:links)if(shown(all[e.to])){
   String state=guide==null?e.to==pick?"path":rank(e.to)>0&&rank(e.from)>0?"met":"normal":guide.edge(e.from,e.to);
   boolean active=state.equals("met")||state.equals("path");
   if(pass==(active?1:0)&&(!e.extra||active||state.equals("option")))line(g,e,state,t);
  }
  if(branch==10)chapters.map(g,now,t);
  for(var skill:entries)if(shown(skill))drawNode(g,skill.nativeIndex,now);
  g.pose().popPose();
  g.pose().pushPose();g.pose().translate(0,extra(),0);strip(g,x,y,now);g.pose().popPose();
  header(g);
  if(branch==11&&x>=147&&x<400&&y>=95&&y<149)g.fill(149,97,398,146,0x2975f9de);
  card(g,now,x,y);
  if(branch==3)comboDraw(g,x,y);
  if(x>=909&&x<1135&&y>=85&&y<=157&&opening<0&&!moving){
   g.fill(935,100,1118,145,0x26ffdb7b);g.fill(751,161,1124,209,0xffa47439);g.fill(754,164,1121,206,0xff172335);
   text(g,"Доходы и сброс навыков",938,175,2.22f,0xffffedc5,345,true);
  }
  if(moving){
   tint(0x78edff,.75);center(g,"spark",x,y,155);white();
   slotIcon(g,drag,x,y,84);
  }
  if(over>=0&&now-hovered>420&&!moving&&!combos&&opening<0){
   String label=unknown(over)?"Неизвестная книга":branch==10&&!chapters.inside?Chapters.owner(over).name():all[over].name+" · "+rank(over)+"/"+all[over].cost.length;
   int w=Math.min(450,font.width(label)*2+30),left=Math.min(x+19,1664-w),top=Math.min(888+extra(),y+24);
   g.fill(left-2,top-2,left+w+2,top+42,0xffbb8750);g.fill(left,top,left+w,top+40,0xff1d2339);
   text(g,label,left+14,top+11,2,0xffffefcd,w-28,false);
  }
  if(now<until&&!message.isEmpty()){
   g.fill(410,766+extra(),848,812+extra(),0xed151b30);text(g,message,629,779+extra(),2.5f,0xffffe3a3,415,true);
  }
  if(opening>=0){
   var n=chapters.seal(opening);
   g.pose().pushPose();g.pose().translate(0,railShift(),0);BookScene.render(g,now-reveal,Chapters.owner(opening).name(),"i"+opening,n.x,flow(n.y)-railShift(),n.size,railShift());g.pose().popPose();
   if(now-reveal>=BookScene.duration+BookScene.fade)opening=-1;
  }
  white();g.pose().popPose();
  g.drawString(font,font.plainSubstrByWidth("Атлас Северных земель",round(826*scale())),round(origin()+130*scale()),top()+round(40*scale()-4),0xffffedc5,false);
  AtlasRibbon.draw(g,s,mx,my);
 }
}
