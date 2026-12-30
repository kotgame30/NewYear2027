package fw.aware;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.FastColor;
import static java.lang.Math.*;

/** The same clock that controls the server transaction drives the liquid level.
 * The finishing gleam is triggered only by a successful server response. */
final class StillGlass {
 static final int ink=0xff0f1726,brass=0xffa25a28,gold=0xffffbd59,ivory=0xffffedb3;
 static int mix(int a,int b,double n){return FastColor.ARGB32.lerp((float)clamp(n,0.,1.),a|0xff000000,b|0xff000000);}
 static int alpha(int c,double n){return (c&0xffffff)|((int)round(clamp(n,0.,1.)*255)<<24);}
 static double gate(double u){u=clamp(u,0.,1.);return u*u*(3-2*u);}
 static int ir(double x){return (int)round(x);}
 static final int C=216,Y=84;
 static void spark(GuiGraphics g,int x,int y,int c,double opacity){
  if(opacity<.03)return;
  g.fill(x-2,y,x+3,y+1,alpha(c,.84*opacity));g.fill(x,y-2,x+1,y+3,alpha(c,.84*opacity));
  g.fill(x,y,x+1,y+1,alpha(0xffffff,opacity));
 }
 static void trim(GuiGraphics g,int left,int top,int width){
  g.fill(left-1,top-1,left+width+1,top+4,ink);g.fill(left,top,left+width,top+3,brass);
  g.fill(left,top,left+width,top+1,gold);g.fill(left+2,top,left+6,top+2,ivory);
  g.fill(left+width-3,top,left+width-1,top+2,0xffffa546);
 }
 static void brassware(GuiGraphics g,int sign,int colour,double f,boolean active,double done){
  int x=C+sign*44;
  g.fill(x-7,75,x+8,78,ink);g.fill(x-5,78,x+6,85,ink);
  g.fill(x-8,84,x+9,100,ink);g.fill(x-6,99,x+7,102,ink);
  g.fill(x-3,78,x+4,85,0xff427084);g.fill(x-6,84,x+7,99,0xff214460);
  g.fill(x-5,99,x+6,100,0xff7cabb1);g.fill(x-6,84,x+7,85,0xff93cad0);
  int y=87+ir((active?gate((f-.07)/.61):done>=0?1-gate((done-2)/11.):0)*8);
  g.fillGradient(x-6,y,x+7,99,mix(colour,0xffffff,.23),mix(colour,0x0b1438,.52));
  g.fill(x-5,y,x+6,y+1,mix(colour,0xffffff,.7));
  g.fill(x-6,85,x-5,98,0xff8cbdbc);g.fill(x-4,86,x-3,94,0xafffffff);
  g.fill(x+6,85,x+7,98,0xff72b6be);g.fill(x+2,96,x+5,98,0x74ffebc1);
  trim(g,x-5,75,11);
  // A brass capillary leads up from each reservoir to the neck.
  g.fill(x-2,58,x+3,75,ink);g.fill(x-1,58,x+2,75,0xff8f5121);g.fill(x-1,58,x,75,gold);
  int lo=min(C+sign*8,x),hi=max(C+sign*8,x);
  g.fill(lo-1,56,hi+2,61,ink);g.fill(lo,57,hi+1,60,brass);
  g.fill(lo,57,hi+1,58,gold);g.fill(lo,58,hi+1,59,0xff512d28);
  trim(g,x-3,56,7);
  if(!active)return;
  double lead=sign<0?.035:.158;
  for(int j=0;j<3;j++){
   double a=(f-lead-.083*j)/.36;
   if(a<=0||a>=1)continue;
   for(int i=6;i>=0;i--){
    double u=a*51-i;
    if(u<0)continue;
    int px=u<16?x:x-sign*ir(u-16),py=u<16?74-ir(u):58;
    g.fill(px-1,py,px+2,py+1,mix(colour,0xffffff,(6-i)*.112));
   }
  }
 }
 static void flame(GuiGraphics g,double t,double heat){
  for(int j=-7;j<=7;j++){
   double u=j/8.,wave=.56+.25*sin(1.71*j+t*.58)+.19*cos(.71*j-.41*t);
   int high=ir((4+heat*(7+8*wave)+2*sin(t*.4+j))*(1-.59*u*u));
   int x=C+j*3;
   int edge=mix(0x33b6d2,0xff4b09,heat),middle=mix(0x81edff,0xffb829,heat);
   g.fillGradient(x-1,105-high,x+2,106,alpha(edge,.53),middle);
   int tip=ir(2*sin(j+t*.29));g.fill(x+tip,103-high,x+tip+1,108-high,alpha(edge,.84));
   g.fill(x,105-high/2,x+2,106,mix(middle,0xfffbc4,.68));
  }
  for(int j=0;j<8;j++){
   double a=(t/(16+j%5)+j*.618)%1;
   int x=C+ir((j%2==0?1:-1)*(17+6*a+2*cos(t*.27+j))),y=104-ir(22*a);
   g.fill(x,y,x+1,y+2,alpha(0xffbf4f,sin(a*PI)*heat));
  }
 }
 static void render(GuiGraphics g,double t,double f,int colour,int first,int second,boolean active,double done){
  g.drawManaged(()->draw(g,t,f,colour,first,second,active,done));
 }
 static void draw(GuiGraphics g,double t,double f,int col,int first,int second,boolean active,double done){
  double heat=active?gate(f/.22)*(1-.83*gate((f-.76)/.24)):0;
  double settle=done<0?0:1-gate(done/13.);
  double froth=active?gate((f-.17)/.19)*(1-gate((f-.72)/.25)):0;
  double strength=active?gate(f/.72):1;
  int tone=mix(0x4389b9,col,.23+.77*strength);
  int spec=mix(tone,0xffffff,.74);
  brassware(g,-1,first,f,active,done);brassware(g,1,second,f,active,done);
  flame(g,t,heat);
  for(int j=0;j<14;j++){
   double a=(t/(18+j%6)+j*.61803399)%1;
   int x=C+ir(sin(a*5+j*.33+t*.1)*(2+a*7)),y=46-ir(a*12),w=1+ir(a*2);
   g.fill(x-w,y,x+w,y+2,alpha(spec,(1-a)*(.1+.41*heat)));
  }
  // Body, counterlight and dark glass edge. The inner meniscus is clipped
  // per-column so the moving liquid cannot spill outside the silhouette.
  int head=active?91-ir(12*gate(f/.58)):79;
  for(int j=-32;j<=18;j++){
   int w=j<-16?7:(int)sqrt(361-j*j);
   int y=Y+j;
   g.fill(C-w-1,y,C+w+2,y+1,ink);
   g.fill(C-w,y,C+w+1,y+1,0xff638eaa);
   g.fill(C-w+1,y,C+w,y+1,0xff183c54);
   if(j>-16)g.fill(C-w+3,y,C+w-2,y+1,0xff24435e);
   g.fill(C-w,y,C-w+1,y+1,0xffc7e9dd);
   if(j<5)g.fill(C+w-1,y,C+w,y+1,0xff87bec7);
  }
  for(int j=-17;j<=17;j++){
   int d=(int)sqrt(307-j*j),x=C+j,bottom=Y+d;
   double ripple=(.58+1.05*froth)*sin(.28*j+.34*t)+froth*cos(.43*j-.61*t);
   int y=max(Y-d,head+ir(ripple));
   if(y>=bottom)continue;
   int upper=mix(tone,0xffffff,.23+.077*cos(j*.31+t*.33)),lower=mix(tone,0x100b38,.56);
   g.fillGradient(x,y,x+1,bottom,upper,lower);
   g.fill(x,y,x+1,y+1,spec);
   g.fill(x,bottom-1,x+1,bottom,mix(tone,0xffbf46,.35));
  }
  if(active){
   for(int j=0;j<6;j++){
    double u=(f-.34-.078*j)/.16;
    if(u<0||u>=1)continue;
    int x=C+(j%2==0?-2:2),y=57+ir((head-57)*u*u);
    g.fill(x-1,y-2,x+2,y+1,j%2==0?first:second);
    g.fill(x-1,y-3,x,y,spec);
   }
  }
  for(int j=0;j<16;j++){
   double a=(t/(13+j%6)+j*.618)%1;
   int x=C+ir(sin(j*39+a*2)*(8+a*5)),y=96-ir(a*(95-head));
   int size=(j%3==0&&froth>.2)?2:1;
   g.fill(x,y,x+size,y+size,alpha(spec,sin(a*PI)*(j<4?.82:.87*froth)));
  }
  // Rotating streaks of the two ingredients and light catching the glass.
  for(int side:new int[]{-1,1})for(int j=0;j<23;j++){
   double u=j/22.,a=u*2.85+t*.42+side*1.57;
   int x=C+ir(13*sin(a)),y=88+ir(3*cos(a)-4*(u-.5));
   if(y>=head)g.fill(x,y,x+2,y+1,alpha(side==1?second:first,.9*sin(u*PI)*froth));
  }
  g.fill(C-5,54,C-3,65,0xffb0e1e2);
  for(int j=-12;j<=6;j++){
   int w=(int)sqrt(19*19-j*j),x=C-w+3,y=Y+j;
   g.fill(x,y,x+(j<1?2:1),y+1,alpha(0xe4ffff,.6+.22*cos(t*.12+j*.16)));
  }
  g.fill(C+10,72,C+13,74,0xffe6f4cd);g.fill(C+13,74,C+15,78,0xffb3ecfb);
  g.fill(C+10,94,C+12,96,0x9dffffe0);
  trim(g,C-11,49,23);trim(g,C-9,62,19);
  g.fill(C-8,47,C+9,49,0xff19273c);g.fill(C-8,47,C+9,48,0xffc7ece0);
  double shine=active?0:gate((done+.5)/2.2)*settle;
  if(shine>0){
   spark(g,C-12,73,ivory,shine);spark(g,C+16,88,0xcfffff,shine);
   for(int j=0;j<9;j++){
    double a=j*2.4,r=22+6*(1-shine);
    spark(g,C+ir(r*cos(a)),Y+ir(19*sin(a)-6),spec,.83*shine);
   }
  }
  if(active){
   int length=(int)(154*f);
   g.fill(136,121,290,125,ink);
   if(length>0){g.fill(136,122,136+length,124,tone);g.fill(136,122,136+length,123,spec);}
   spark(g,136+length,123,ivory,1);
  }
 }
}
