package fw.aware;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;
import static java.lang.Math.*;

/** Northern volumes. Two translucent passes, separated by the hinged book mesh. */
final class VolumeFX {
    private static final ResourceLocation TEX=ResourceLocation.fromNamespaceAndPath("frosteye","textures/scene10/effects.png");
    private static final int GOLD=0xffd184,CREAM=0xffefcf,INK=0x080c1d;
    private static final int[] LIGHT={0x7affb5,0x68dfff,0xd396ff,0xffce64},
        CORE={0xebffbf,0xddffff,0xf8e6ff,0xfff5c3},SHADOW={0x12c983,0x226bff,0x9541ff,0xff8020};
    private static final double[] BORN={.13,.436,.234,.207},FLASH={.282,.478,.29,.239},
        START={.235,.458,.27,.227},START_X={511,640,642,640},START_Y={338,260,307,368},
        SCALE={.26,.51,.28,.16},YAW={.78,-1.2,-2.1,-1.7};
    private static final String[] LABEL={"Необычная","Редкая","Эпическая","Легендарная"};
    private final GuiGraphics g;
    private final Matrix4f matrix;
    private final double w,h,screenTop,p,r,t,fade,cx,cy,opening,spread,amp,take,flash,surge;
    private final int root,i,light,hot,shade;
    private final boolean read;
    private BufferBuilder buf;
    private VolumeFX(GuiGraphics gui,int id,double phase,boolean reading,double width,double height,double top){
        g=gui;matrix=g.pose().last().pose();w=width;h=height;screenTop=top;
        root=id;i=VolumeScene.tier(root);read=reading;
        light=LIGHT[i];hot=CORE[i];shade=SHADOW[i];
        p=read?1:phase;r=read?phase:0;
        t=(p*VolumeScene.pickupMs(id)+r*VolumeScene.readMs(id))*.001;
        fade=ease(0,.044,phase)*(1-ease(read?.95:.916,1,phase));
        take=ease(START[i],START[i]+.355,p);amp=ease(BORN[i],BORN[i]+.28,p);
        opening=ease(.02,.394,r);spread=ease(.035,.283,r);
        flash=bell(p-FLASH[i],.055);surge=bell(r-.26,.096);
        double kick=(flash*.6+surge*.38)*i*1.85;
        cx=mix(START_X[i],640,ease(.194,.59,p))+sin(t*1.48)*3+sin(t*62)*kick;
        cy=mix(START_Y[i],264,take)-sin(PI*take)*(i==0?61:31)+6*cos(t*2.88)-8*surge-2*spread+cos(t*52)*kick;
    }
    static void render(GuiGraphics gui,int id,double phase,boolean reading,double width,double height,double top){
        new VolumeFX(gui,id,phase,reading,width,height,top).frame();
    }
    private static double clip(double d){return max(0,min(1,d));}
    private static double mix(double a,double b,double s){return a+(b-a)*s;}
    private static double ease(double a,double b,double x){double d=clip((x-a)/(b-a));return d*d*(3-2*d);}
    private static double out(double d){d=1-clip(d);return 1-d*d*d;}
    private static double bell(double x,double w){return exp(-x*x/(w*w));}
    private static double noise(int j){double n=sin((j+49)*129.519)*43758.5453;return n-floor(n);}
    private int rgba(int color,double a){return color|((int)round(255*clip(a*fade))<<24);}
    private void vertex(double x,double y,double u,double v,int c){
        buf.addVertex(matrix,(float)x,(float)y,0).setColor(c)
            .setUv((float)(u/2048),(float)(v/1280)).setLight(0xf000f0).setNormal(0,0,1);
    }
    private void quad(double x,double y,double u,double v,double a,double b,double c,double d,int col,double alpha){
        int tint=rgba(col,alpha);
        vertex(x,y,1930,10,tint);vertex(u,v,1930,10,tint);vertex(a,b,1930,10,tint);vertex(c,d,1930,10,tint);
    }
    private void band(double x,double y,double right,double bottom,int col,double topA,double bottomA){
        int a=rgba(col,topA),b=rgba(col,bottomA);
        vertex(x,y,1930,10,a);vertex(x,bottom,1930,10,b);vertex(right,bottom,1930,10,b);vertex(right,y,1930,10,a);
    }
    private void tile(double x,double y,double width,double height,double angle,int u,int v,int tw,int th,int col,double alpha){
        if(alpha<.003||width<.01||height<.01)return;
        double c=cos(angle)*.5,s=sin(angle)*.5,l=c*width,m=s*width,n=-s*height,q=c*height;
        int b=rgba(col,alpha);
        vertex(x-l-n,y-m-q,u+.5,v+.5,b);vertex(x-l+n,y-m+q,u+.5,v+th-.5,b);
        vertex(x+l+n,y+m+q,u+tw-.5,v+th-.5,b);vertex(x+l-n,y+m-q,u+tw-.5,v+.5,b);
    }
    private void rect(double x,double y,double width,double height,double angle,int col,double a){
        tile(x,y,width,height,angle,1921,1,20,20,col,a);
    }
    private void line(double x,double y,double u,double v,double size,int col,double a){
        double dx=u-x,dy=v-y,len=sqrt(dx*dx+dy*dy);
        if(len<.01)return;
        double nx=-dy*size/(2*len),ny=dx*size/(2*len);
        quad(x-nx,y-ny,x+nx,y+ny,u+nx,v+ny,u-nx,v-ny,col,a);
    }
    private void glow(double x,double y,double radius,double aspect,int col,double a){
        tile(x,y,2*radius,2*radius*aspect,0,1536,0,256,256,col,a);
    }
    private void star(double x,double y,double size,int c,double a){
        if(size>7)glow(x,y,size*4.25,1,c,.74*a);
        tile(x,y,size*2,size*2,0,1792,0,128,128,c,a);
    }
    private void ring(double x,double y,double radius,double aspect,double angle,double a){
        tile(x,y,2.14*radius,2.14*radius*aspect,angle,i==2?0:768,0,768,768,light,a);
    }
    private void wave(double u,double y,double extent,double aspect){
        if(u<=0||u>=1)return;
        double rad=out(u)*extent;
        ring(cx,y,rad,aspect,0,.72*(1-u));
        glow(cx,y,rad,aspect,light,.4*(1-u));
    }
    private void pass(boolean front){
        var old=RenderSystem.getShader();int oldTex=RenderSystem.getShaderTexture(0);
        // The standard GUI texture shader discards alpha below 10%, leaving hard circles
        // around every star. The vanilla beam shader preserves the full radial falloff.
        float oldNear=RenderSystem.getShaderFogStart(),oldFar=RenderSystem.getShaderFogEnd();
        RenderSystem.setShaderFogStart(1.0e8f);RenderSystem.setShaderFogEnd(2.0e8f);
        RenderSystem.setShader(GameRenderer::getRendertypeBeaconBeamShader);
        RenderSystem.setShaderTexture(0,TEX);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(false);RenderSystem.disableCull();
        try{
            buf=Tesselator.getInstance().begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.BLOCK);
            if(front)foreground();else background();
            var mesh=buf.build();
            if(mesh!=null)BufferUploader.drawWithShader(mesh);
        }finally{
            RenderSystem.setShaderFogStart(oldNear);RenderSystem.setShaderFogEnd(oldFar);
            RenderSystem.enableCull();RenderSystem.depthMask(true);RenderSystem.setShaderTexture(0,oldTex);
            if(old!=null)RenderSystem.setShader(()->old);
        }
    }
    private void frame(){
        pass(false);
        double front=ease(START[i],START[i]+.068,p);
        if(front>.001){
            double roll=mix(-.087+.045*sin(t*1.96)+.25*sin(PI*take),.012*sin(t*1.47),spread);
            double yaw=mix(-.37+.154*sin(t*2.04+1)+YAW[i]*(1-take),.037*sin(t*1.8),ease(0,.27,r));
            double tilt=mix(.14+.085*sin(t*1.8)+.3*(1-take),.158+.026*cos(t*2.2),spread);
            RenderSystem.setShaderColor(1,1,1,(float)(fade*front));
            VolumeMesh.draw(g,root,(float)cx,(float)cy,(float)scale(),(float)yaw,(float)tilt,(float)roll,
                (float)spread,(float)ease(.117,.418,r),(float)clip((p-.582)/.269),(float)t);
            RenderSystem.setShaderColor(1,1,1,1);
        }
        pass(true);
        captions(false);
    }
    private double scale(){
        return mix(SCALE[i],1.18,take)+.175*bell(take-.72,.225)+.022*cos(t*2.9)+.355*opening-.165*bell(r-.146,.093);
    }
    private void background(){
        double left=640-w/2,right=640+w/2,top=screenTop;
        band(left,top,right,top+h,INK,read?.45:.38,read?.56:.41);
        glow(640,300,872,.68,INK,.59);
        double radius=140+take*202+opening*225;
        glow(cx,cy,radius*1.39,.8,shade,.85*amp);
        glow(cx,cy,radius,.72,light,.81*amp);
        glow(cx,cy,radius*.61,1,hot,.76*amp);
        glow(cx,cy+139,radius*.94,.21,shade,.65*amp);
        for(int j=0;j<12;j++){
            double a=j*PI/6+t*.221,sz=radius*(.75+noise(j)*.42),delta=.026+noise(j*4)*.06;
            quad(cx,cy,cx,cy,cx+cos(a+delta)*sz,cy+sin(a+delta)*sz*.78,cx+cos(a-delta)*sz,cy+sin(a-delta)*sz*.78,light,.125*amp);
        }
        dust(false);
        switch(i){
            case 0 -> remedy();
            case 1 -> fragments();
            case 2 -> starlit();
            case 3 -> coronation();
        }
    }
    private void dust(boolean front){
        for(int j=front?1:0;j<96+i*24;j+=2){
            double u=(noise(j+857)+t*(.09+.13*noise(j+18)))%1;
            double x=cx+(noise(j+324)-.5)*(822+453*opening)+16*sin(j*8+t*1.2),y=509-u*535;
            double size=1+noise(j+750)*3;
            double a=sin(PI*u)*(.4+.58*amp)*(.7+.3*sin(j+t*3));
            if(j%9==0)star(x,y,size*2.45,hot,a);
            else rect(x,y,size,size,j+t*.68,j%3==0?hot:light,a);
        }
    }
    private void burst(double seconds,int count,double extent){
        if(seconds<0||seconds>1.47)return;
        for(int j=0;j<count;j++){
            double u=seconds/(.78+noise(j+997)*.68);
            if(u>1)continue;
            double angle=noise(j+183)*PI*2,dist=extent*(.33+.67*noise(j+1))*out(u);
            double x=cx+cos(angle)*dist,y=cy+sin(angle)*dist*.65+u*u*105;
            double s=(1-u)*(2+6*noise(j+40)),a=1-u*u;
            if(j%5==1)star(x,y,1.52*s,hot,a);
            else tile(x,y,s*5.2,s*.8,angle,1920,64,126,32,j%3==0?hot:light,a);
        }
    }
    private void papers(double u,double radius,int count){
        if(u<=0||u>=1)return;
        for(int j=0;j<count;j++){
            double a=PI*2*j/count+t*.46,dist=radius*out(u);
            double size=23+noise(j+15)*23;
            tile(cx+dist*cos(a),cy+dist*sin(a)*.56+84*u*u,size*(.25+.75*abs(cos(j+u*5))),size,
                a+t*1.6,1795,130,82,104,0xffffff,.82*sin(PI*u));
        }
    }
    private static final int[] PULSE_X={-108,-62,-45,-24,-5,17,42,58,109},PULSE_Y={0,0,-22,13,-65,53,-12,0,0};
    private void remedy(){
        for(int n=0;n<36&&p<.58;n++){
            double u=ease(0,.35,p)-n/37.;
            if(u<0)break;
            star(mix(1000,507,u),mix(273,348,u)-sin(PI*u)*172+16*sin(u*PI*4),20*(1-n/36.),n%3==0?hot:light,1-ease(.25,.58,p));
        }
        for(int j=0;j<3;j++){
            double px=0,py=0,b=ease(.08,.38,p)*(.38+.17*sin(t*1.6+j));
            for(int n=0;n<=80;n++){
                double u=n/80.,a=u*5.5+t*2+j*2.095;
                double x=cx+(170+opening*145)*cos(a)*sin(PI*u),y=cy-168+u*345+23*sin(a);
                if(n>0){line(px,py,x,y,7,light,b*.32);line(px,py,x,y,2.2,0xb3ffcb,b);}
                if(n==round((sin(t*1.75+j)+1)*40))star(x,y,14,hot,b);
                px=x;py=y;
            }
        }
        if(read)for(int side=-1;side<=1;side+=2){
            double x=640+side*390,y=265+sin(t*3)*6,b=ease(0,.36,r)*(.82+.18*cos(t*5));
            glow(x,y,172,1,shade,b*.75);
            for(int j=0;j<8;j++){
                double u=x+PULSE_X[j],v=y+PULSE_Y[j],x1=x+PULSE_X[j+1],y1=y+PULSE_Y[j+1];
                line(u,v,x1,y1,11,light,b*.28);line(u,v,x1,y1,3.8,hot,b);
                double k=(t*1.24)%1*8-j;
                if(k>=0&&k<1)star(mix(u,x1,k),mix(v,y1,k),16,hot,b);
                double m=(j*.123+t*.33)%1,xx=x-76+noise(j+9)*144,yy=372-m*247;
                rect(xx,yy,8,24,0,light,b*sin(m*PI));rect(xx,yy,24,8,0,light,b*sin(m*PI));
            }
        }
        papers((p-.173)*1.84,279,9);papers((r-.17)*1.91,444,14);
    }
    private static final int[] EDGE_X={0,90,133,142,63,90,54,0},EDGE_Y={-149,-111,-51,26,122,30,-33,-149};
    private void fragments(){
        if(p<.555){
            int index=root==149?3:root-144;
            double v=ease(0,.105,p),lastX=0,lastY=0;
            for(int j=0;j<3;j++){
                double u=ease(.235+.04*j,.478+.025*j,p),s=j-1;
                double x=cx+s*223*(1-u),y=cy+(16*sin(t*2+j*1.8)+30*abs(s))*(1-u)-sin(u*PI)*45;
                double a=(.62+.38*v)*(1-ease(.445+.03*j,.505+.02*j,p)),angle=s*(.29-.29*u)+.038*sin(t*3+j);
                double size=190*(.86+.14*v);
                glow(x,y,164,1,shade,.67*a);
                tile(x-18*sin(angle),y+18*cos(angle)+(1-v)*(j%2==1?-44:58),size,size*1.25,angle,128*(index*3+j),1024,128,160,0xffffff,a);
                if(j>0&&p<.47)for(int side=-1;side<=1;side+=2){
                    double f=ease(.09,.41,p),b=f*(1-ease(.31,.47,p));
                    double end=mix(lastX+62,x-62,f),ey=mix(lastY,y,f)+26*side;
                    line(lastX+62,lastY+26*side,end,ey,9,shade,b*.5);
                    line(lastX+62,lastY+26*side,end,ey,2,hot,b);star(end,ey,12,hot,b);
                }
                lastX=x;lastY=y;
            }
        }
        double a=ease(.04,.31,p)*(1-.66*ease(.2,.6,r));
        double width=347-165*ease(.404,.59,p)+opening*160;
        for(int s=-1;s<=1;s+=2){
            for(int j=0;j<5;j++){
                double f=j/4.,x=cx+s*(width+44*sin(f*PI)+8*cos(t*2+f*PI)),y=cy+(f-.5)*291;
                glow(x,y,45,1,shade,a);glow(x,y,25,1,light,a);
                tile(x,y,30,30,-s*(f-.5)*.8,1536+64*(j+3),256,64,64,hot,a);
            }
            if(read){
                double v=ease(.05,.4,r),x=cx+s*mix(32,322,out(v)),sn=sin(-.27+.25*ease(.2,.58,r)),cs=sqrt(1-sn*sn);
                glow(x+s*60,cy,215,1,shade,v*.89);
                double lastX=0,lastY=0;
                for(int j=0;j<EDGE_X.length;j++){
                    double xx=x+s*(EDGE_X[j]*cs-EDGE_Y[j]*sn),yy=cy+EDGE_Y[j]*cs+EDGE_X[j]*sn;
                    if(j!=0){
                        quad(x+s*85,cy-30,x+s*85,cy-30,lastX,lastY,xx,yy,light,v*.39);
                        line(lastX,lastY,xx,yy,3,light,v);
                        if(j==1||j==3||j==6)line(x+s*85,cy-30,xx,yy,2,hot,v);
                    }
                    if(j==1)star(xx,yy,15+sin(t*4)*6,hot,v);
                    lastX=xx;lastY=yy;
                }
            }
        }
        wave((p-.46)*2.87,cy,438,.74);wave((r-.2)*2.14,cy,730,.6);
    }
    private static final int[] SKY_X={414,467,545,595,677},SKY_Y={133,94,57,106,91},
        ARC_X={0,64,106,115,98,71,0},ARC_Y={111,155,217,273,338,399,447};
    private void starlit(){
        double q=ease(.07,.5,r),a=ease(.235,.52,p)*(1-.5*q),rad=197+q*102;
        ring(cx,cy,rad,1,t*.35,a*.94);ring(cx,cy,rad+23,1,-t*.26,a*.59);
        if(p<.43){
            double b=1-ease(.196,.32,p);
            for(int j=0;j<5;j++){
                double u=ease(.158+j*.01,.311+j*.012,p),x=SKY_X[j],y=SKY_Y[j],xx=mix(x,cx,u),yy=mix(y,cy,u);
                double f=clip(ease(0,.188,p)*5-j);
                if(j>0)line(SKY_X[j-1],SKY_Y[j-1],mix(SKY_X[j-1],x,f),mix(SKY_Y[j-1],y,f),3,light,b);
                line(x,y,xx,yy,2,light,b);star(xx,yy,19,hot,f*(1-ease(.27,.42,p)));
            }
        }
        if(read)for(int s=-1;s<=1;s+=2){
            double x=640+s*(283+q*52);
            line(x,111,x+s*(32-28*q),275,2,light,q);line(x,447,x+s*(32-28*q),275,2,light,q);
            line(x-12*s,275,x+s*166,275,3,hot,q);
            line(x+s*145,262,x+s*166,275,3,hot,q);line(x+s*145,287,x+s*166,275,3,hot,q);
            for(int j=0;j<7;j++){
                double xx=x+s*ARC_X[j],yy=ARC_Y[j],v=clip(ease(.12,.49,r)*7-j);
                if(j!=0){
                    double ox=x+s*ARC_X[j-1],oy=ARC_Y[j-1];
                    line(ox,oy,mix(ox,xx,v),mix(oy,yy,v),10,light,q*.22);
                    line(ox,oy,mix(ox,xx,v),mix(oy,yy,v),3,0xf2ccff,q);
                }
                star(xx,yy,14+4*sin(t*4+j),hot,v);
            }
            for(int j=0;j<4;j++){
                double u=clip((r-j*.023-.22)*4),b=ease(0,.2,u)*ease(1,.74,u);
                double xx=cx+s*(36+u*615),yy=cy+23-u*(240-j*84);
                tile(xx,yy,152,4,atan2(yy-cy-23,xx-cx),1920,64,126,32,light,b);star(xx,yy,25,hot,b);
            }
        }
        wave((p-.275)*2.99,cy+153,610,.205);
    }
    private void coronation(){
        double power=ease(.02,.23,p),wing=ease(.18,.58,r),show=ease(.11,.35,p);
        double ray=power*(.15+.83*(1-ease(.33,.86,p))+.31*bell(r-.27,.17));
        double size=140+175*sin(PI*clip((p-.1)/.665));
        double top=screenTop;
        quad(640-size*.55,top,640-size*.32,434,640+size*.32,434,640+size*.55,top,0xffcb61,ray*.22);
        glow(640,209,size*.78,2.4,light,ray*.87);
        for(int j=0;j<25;j++){
            double x=640+(noise(j+991)-.5)*size*.75+sin(j+t*3)*20;
            band(x,top,x+2+noise(j+31)*9,375+sin(j+t)*15,hot,ray*.21,ray*.31);
        }
        band(630,top,650,387,hot,ray*.63,ray*.86);band(636,top,644,389,hot,ray,ray);
        glow(640,379,357,.21,0xffaa30,.82*(1-wing)*show);
        ring(cx,cy,201+opening*70,1,t*.29,show*.92);
        ring(cx,cy,250+opening*70,1,-t*.2,show*.57);
        for(int n=0;n<22;n++){
            double a=PI*n/11+.077*t,len=(407+wing*245)*(.66+.22*noise(n)+.12*sin(t*2+n));
            tile(cx+len*cos(a)/2,cy+len*sin(a)/2,len,len*.04,a,1920,64,126,32,0xffdd82,show*.34);
        }
        if(wing>0){
            for(int s=-1;s<=1;s+=2){
                double x=640+s*210;
                glow(x+s*160,257,334,1,shade,wing*.87);
                for(int j=10;j>=0;j--){
                    double u=j/10.,fold=1-out((r-.145-.012*j)/.30);
                    double y=mix(-189,170,u)+5*cos(t*2.4+u*1.8)+fold*109;
                    double f=s*(332-194*u)*(1-fold*.76);
                    double x0=x+s*26,y0=305+u*52,x1=x+f*.61,y1=242+y*.56,x2=x+f,y2=257+y;
                    double x3=x+f*.74,y3=308+y,x4=x+s*37,y4=374+u*21;
                    int col=u<.55?0xffedab:0xffd36d;
                    quad(x0,y0,x4,y4,x3,y3,x1,y1,col,wing);
                    quad(x1,y1,x3,y3,x+f*.95,y2+22,x2,y2,col,wing);
                    line(x4,y4,x3,y3,6,0xc96a17,wing);line(x3,y3,x+f*.95,y2+22,6,0xc96a17,wing);
                    line(x+f*.95,y2+22,x2,y2,4,0xffb53d,wing);
                    line(x0,y0,x1,y1,4,hot,wing);line(x1,y1,x2,y2,4,hot,wing);
                    line(x+s*55,333+u*38,x+f*.68,284+y*.67,3,0xf3a332,wing);
                    line(x+f*.68,284+y*.67,x+f*.94,y2+13,3,0xf3a332,wing);
                }
                star(x+s*300,118,22+7*sin(t*3),hot,wing);
            }
            double yy=57+sin(t*3)*4;
            glow(640,yy,177,1,light,.87*wing);star(640,yy,35,hot,wing);
            tile(640,yy,48,48,PI/4,1792,0,128,128,hot,wing);
        }
        wave((p-.21)*2.16,386,796,.195);wave((p-.293)*2.6,376,580,.21);wave((r-.255)*2.4,cy,786,.78);
    }
    private void foreground(){
        double size=scale();
        if(read){
            double a=ease(.14,.46,r),crest=70+3*sin(t*2),y=cy+103*size;
            glow(cx,cy,191,1.3,light,.49*surge);
            glow(cx,y,105,1,light,.44*a);
            rect(cx,y,crest*1.05,crest*1.05,PI/4,0x151326,a);
            rect(cx,y,crest*.98,crest*.98,PI/4,GOLD,a);
            rect(cx,y,crest*.86,crest*.86,PI/4,INK,a);
            int k=Chapters.owner(root).number()-1;
            tile(cx,y,crest*1.07,crest*1.07,0,k%12*128,768+k/12*128,128,128,0xffffff,a);
            star(cx+crest*.48,y-crest*.14,9,hot,a);
            double wake=ease(.34,.63,r),x=cx+27+204*wake;
            glow(x,cy,48,3.11,light,sin(wake*PI)*.69);
            star(x,cy-88+165*wake,17*sin(PI*wake),hot,1);
        }
        star(cx+size*61,cy-size*99,11+6*sin(6*t),hot,amp*(1-spread));
        star(cx-78*size,cy+68*size,9+4*sin(5*t+1),light,amp*(1-spread));
        dust(true);
        burst((p-FLASH[i])*VolumeScene.pickupMs(root)*.001,37+i*29+(i==3?26:0),318+i*68);
        if(read)burst((r-.269)*VolumeScene.readMs(root)*.001,52+i*31,489+i*53);
        double peak=(i==0?.69:1)*flash;
        glow(cx,cy,420,1,shade,.66*peak);glow(cx,cy,300,1,hot,peak);glow(cx,cy,514,.088,hot,peak);
        glow(cx,cy,521,.19,hot,surge*.77);
        double l=640-w/2,b=640+w/2;
        band(l,421,b,482,INK,0,.15);band(l,482,b,524,INK,.15,.71);
        band(l,524,b,635,INK,.71,.88);band(l,635,b,702,INK,.88,.71);
        band(l,702,b,read?screenTop+h:730,INK,.71,read?.63:0);
        captions(true);
        for(int sx=-1;sx<=1;sx+=2)for(int sy=-1;sy<=1;sy+=2){
            double x=640-sx*(w/2-9),y=screenTop+9+(sy==1?0:h-18);
            rect(x+sx*(w/4-4),y,w/2-8,2,0,0xd7a24f,read?.85:.46);
            rect(x,y+sy*(h/4-4),2,h/2-8,0,0xd7a24f,read?.85:.46);
            for(int j=0;j<3;j++){
                double len=50-j*19,dx=x+sx*5*j,dy=y+sy*5*j;
                rect(dx+sx*len/2,dy,len,4-j,0,j==1?GOLD:0xd7a24f,1);
                rect(dx,dy+sy*len/2,4-j,len,0,j==1?GOLD:0xd7a24f,1);
            }
            rect(x+sx*24,y+sy*24,11,11,PI/4,0xd7a24f,1);
            rect(x+sx*24,y+sy*24,7,7,PI/4,hot,1);
        }
    }
    private void text(String str,double y,double size,int col,double alpha,int width){
        if(alpha*fade<.025)return;
        var font=Minecraft.getInstance().font;
        int n=font.width(str);
        float s=(float)min(size,(double)width/max(1,n));
        g.pose().pushPose();g.pose().translate(640-n*s*.5f,(float)y-s*4,1);
        g.pose().scale(s,s,1);g.drawString(font,str,0,0,rgba(col,alpha),true);g.pose().popPose();
    }
    private void banner(boolean shapes,String str,double y,double alpha){
        if(!shapes){text(str,y,3.42,light,alpha,735);return;}
        double width=min(387,Minecraft.getInstance().font.width(str)*1.71+34);
        for(int side=-1;side<=1;side+=2){
            double x=640+side*width;
            for(int j=0;j<22;j++)rect(x+side*(4+j*9),y,9.1,2,0,light,alpha*(1-j/22.));
            rect(x,y,10,10,PI/4,light,alpha);rect(x+18*side,y,5,5,PI/4,light,alpha);
        }
    }
    private void captions(boolean shapes){
        double initial=1-ease(i==1?.36:.215,i==1?.466:.34,p);
        double title=ease(i==1?.52:.43,i==1?.68:.61,p)*(1-ease(.022,.23,r));
        double learned=ease(.3,.48,r);
        var book=Chapters.owner(root);
        if(initial>0){
            String where=switch(i){
                case 0 -> "Заброшенная мастерская";
                case 1 -> "Сборка книги";
                case 2 -> AtlasCatalog.sources(root)[0];
                default -> "Четыре подземелья";
            };
            String how=switch(i){
                case 0 -> "Находка в старом сундуке";
                case 1 -> "Три разных фрагмента";
                case 2 -> "Победа над странником";
                default -> "Одна из пяти легендарных книг";
            };
            if(!shapes)text(where,556+(1-initial)*14,5.08,CREAM,initial,1050);
            banner(shapes,how,620,initial);
        }
        if(title>0){
            double y=(1-title)*28;
            banner(shapes,LABEL[i]+" книга",525+y,title);
            if(!shapes)text(book.name(),597+y,5.76,CREAM,title,1080);
            else{
                star(640,661,11+3*cos(t*4),hot,title);
                for(int s=-1;s<=1;s+=2){
                    rect(640+s*54,661,65,2,0,GOLD,title);rect(640+s*95,661,6,6,PI/4,GOLD,title);
                }
            }
        }
        if(learned>0){
            double y=(1-learned)*34;
            banner(shapes,"Специализация открыта",520+y,learned);
            if(!shapes){
                text(book.name(),581+y,5.86,CREAM,learned,1080);
                double a=ease(.43,.58,r);
                text("Чертёж  ·  "+NorthArms.plan(book.number()).name(),649+22*(1-a),3.6,GOLD,a,1120);
            }
        }
    }
}
