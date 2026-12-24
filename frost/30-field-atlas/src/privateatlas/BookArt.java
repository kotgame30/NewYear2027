package privateatlas;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import static privateatlas.Stationery.*;

/** Original pixel art for the binding, dyed fabric, brass fittings and small woodcuts.
 * The contents of the chart never enter these two small, disposable texture caches. */
final class BookArt {
    static final int[] DYE={0xff235946,0xff354e6a,0xff895022,0xff65455f,0xff89392a,0xff932d21};
    private static final int BRASS=0xffc99143,GLINT=0xffffdd8c,ETCH=0xff653b20;
    private static final int S=512;
    private static ResourceLocation sprites,leather;
    private static int lastW,lastH;

    static int epoch;
    static void release(){
        epoch++;
        var tm=Minecraft.getInstance().getTextureManager();
        if(sprites!=null)tm.release(sprites);
        if(leather!=null)tm.release(leather);
        sprites=leather=null;
    }

    /** Coordinates in the artwork are GUI pixels. NativeImage expects ABGR on 1.21.1. */
    private static final class Plate {
        final NativeImage img;
        final int width,height;
        int x0,y0;
        Plate(int w,int h){width=w;height=h;img=new NativeImage(w,h,true);}
        ResourceLocation upload(String name){
            return Minecraft.getInstance().getTextureManager().register("atlas_"+name,new DynamicTexture(img));
        }
        void origin(int x,int y){x0=x;y0=y;}
        void point(int x,int y,int c){
            x+=x0;y+=y0;
            if(x<0||x>=width||y<0||y>=height)return;
            img.setPixelRGBA(x,y,(c&0xff00ff00)|((c&255)<<16)|((c>>>16)&255));
        }
        void bar(int a,int b,int w,int h,int c){
            for(int y=b;y<b+h;y++)for(int x=a;x<a+w;x++)point(x,y,c);
        }
        void line(int x,int y,int a,int b,int c){
            int dx=Math.abs(a-x),dy=-Math.abs(b-y),sx=x<a?1:-1,sy=y<b?1:-1,err=dx+dy;
            for(;;){
                point(x,y,c);if(x==a&&y==b)return;
                int twice=err*2;
                if(twice>=dy){err+=dy;x+=sx;}
                if(twice<=dx){err+=dx;y+=sy;}
            }
        }
        void disc(int x,int y,int r,int c){
            for(int i=-r;i<=r;i++){
                int k=(int)Math.sqrt(r*r-i*i+.4*r);
                bar(x-k,y+i,k*2+1,1,c);
            }
        }
        void nail(int x,int y){
            disc(x,y,2,0xff452718);disc(x,y,1,BRASS);
            point(x,y-1,GLINT);point(x-1,y,GLINT);point(x+1,y,ETCH);
        }
    }
    private static int noise(int x,int y){
        int k=(x*71261+y*3571)^0x14e783;
        k=(k^(k>>>13))*1580030173;
        return (k^(k>>>16))&255;
    }
    private static int tone(int c,int shift){
        return c&0xff000000|Math.clamp((c>>>16&255)+shift,0,255)<<16
            |Math.clamp((c>>>8&255)+shift,0,255)<<8|Math.clamp((c&255)+shift,0,255);
    }

    static void binding(GuiGraphics g,int x,int y,int w,int h){
        int a=w+24,b=h+24;
        int tw=Math.min(3072,a),th=Math.min(2048,b);
        if(leather==null||tw!=lastW||th!=lastH){
            if(leather!=null)Minecraft.getInstance().getTextureManager().release(leather);
            lastW=tw;lastH=th;
            var p=new Plate(tw,th);hide(p);leather=p.upload("binding");
        }
        RenderSystem.setShaderColor(1,1,1,1);
        cut(g,x-12,y-8,w+27,h+25,0x51090606);cut(g,x-11,y-10,w+24,h+24,0x80090708);
        g.blit(leather,x-12,y-12,a,b,0f,0f,tw,th,tw,th);
        int mid=x+w/2;
        // A short piece of woven tape emerges from the sewn spine.
        for(int i=-5;i<=5;i++){
            int length=10+Math.abs(i)/2;
            g.fill(mid+i,y+h+1,mid+i+1,y+h+length,Math.abs(i)==4?0xffd49b4f:Math.abs(i)==5?0xff501e1d:0xff9f3a29);
        }
    }
    private static void hide(Plate p){
        int w=p.width,h=p.height;
        for(int y=0;y<h;y++)for(int x=0;x<w;x++){
            int u=Math.min(x,w-1-x),v=Math.min(y,h-1-y);
            if(u>12&&v>12){x=w-14;continue;}
            if(u+v<5)continue;
            int d=Math.min(u,v),n=noise(x,y);
            int brown=0xff6a3825;
            if(Math.abs(x-w/2)<13)brown=0xff4b291f;
            int leather=tone(brown,(n&15)-7+(noise(x/3,y/2)&15)-8+((x+3*y)%7==1?4:0));
            int c=switch(d){
                case 0 -> 0xff241811;
                case 1 -> y<h/2?0xffbd8051:0xff8c4f30;
                case 2 -> tone(leather,17);
                case 3 -> 0xff4a241b;
                case 5 -> ((u<v?y:x)%5<3)?0xffc28e52:0xff3d241b;
                case 7 -> 0xff402015;
                case 8 -> 0xff271d15;
                case 9 -> tone(0xff9b754f,n%15-7);
                case 10 -> tone(0xffe6c68c,n%20-10);
                case 11 -> tone(0xffaf8a5a,n%16-8);
                case 12 -> 0xfffcdfab;
                default -> leather;
            };
            p.point(x,y,c);
        }
        for(int sx:new int[]{1,-1})for(int sy:new int[]{1,-1}){
            int a=sx>0?0:w-1,b=sy>0?0:h-1;
            for(int v=0;v<=26;v++)for(int u=0;u<=26;u++){
                if(u+v<5||u+v>29||Math.min(u,v)>9)continue;
                int r=Math.min(u,v),bent=u+v;
                int c=r==0||r==9||bent>=29||bent==5?0xff442a1a:
                    r==1||bent==6?GLINT:r==2?0xffffc968:r==7||bent==27?0xff865021:
                    tone(BRASS,noise(u,v)%19-8);
                p.point(a+sx*u,b+sy*v,c);
            }
            p.nail(a+sx*5,b+sy*5);
            for(int i=-3;i<=3;i++){
                int k=3-Math.abs(i);
                p.line(a+sx*(16+i),b+sy*(5-k/2),a+sx*(16+i),b+sy*(5+k/2),ETCH);
                p.line(a+sx*(5-k/2),b+sy*(16+i),a+sx*(5+k/2),b+sy*(16+i),ETCH);
            }
            p.point(a+16*sx,b+5*sy,GLINT);p.point(a+5*sx,b+16*sy,GLINT);
            for(int dx=8;dx<=13;dx++){
                int c=dx==8||dx==13?0xff251913:dx==10?BRASS:0xff87532b;
                p.line(w/2+dx*sx,b,w/2+dx*sx,b+10*sy,c);
            }
        }
    }

    private static ResourceLocation sprites(){
        if(sprites!=null)return sprites;
        var p=new Plate(S,S);
        for(int i=0;i<6;i++){
            for(int hot=0;hot<2;hot++){
                p.origin(0,(i*2+hot)*18);
                tape(p,tone(DYE[i],hot*22),true);
                p.origin(398,96+(i*2+hot)*18);
                tape(p,tone(DYE[i],hot*22),false);
            }
        }
        for(int i=0;i<5;i++)for(int k=0;k<4;k++){
            p.origin(112+76*i,k*24);
            tab(p,DYE[i],k>=2,(k&1)==1);
        }
        p.origin(112,98);compass(p);
        for(int i=0;i<9;i++){
            p.origin(154+20*i,102);stud(p,i);
        }
        p.origin(0,218);ticket(p,false,true);
        p.origin(112,218);ticket(p,false,false);
        p.origin(0,238);ticket(p,true,true);
        p.origin(112,238);ticket(p,true,false);
        for(int i=0;i<5;i++){
            p.origin((i%2)*200,264+(i/2)*62);
            landscape(p,i);
        }
        stones(p);
        // Flat quads in the first-person model sample the centre of this white patch.
        p.origin(0,0);p.bar(366,186,8,8,0xffffffff);
        sprites=p.upload("trimmings");return sprites;
    }
    private static void piece(GuiGraphics g,int x,int y,int w,int h,int u,int v,int tw,int th){
        if(w<=0||h<=0)return;
        g.blit(sprites(),x,y,w,h,(float)u,(float)v,tw,th,S,S);
    }
    private static void strip(GuiGraphics g,int x,int y,int w,int h,int u,int v,int width,int height,int cap){
        if(w<2*cap+1){piece(g,x,y,w,h,u,v,width,height);return;}
        piece(g,x,y,cap,h,u,v,cap,height);
        piece(g,x+cap,y,w-2*cap,h,u+cap,v,width-2*cap,height);
        piece(g,x+w-cap,y,cap,h,u+width-cap,v,cap,height);
    }
    private static void tab(Plate p,int ink,boolean active,boolean hot){
        int dye=tone(ink,hot?18:0);
        for(int j=0;j<23;j++){
            int left=Math.max(0,3-j),right=72-Math.max(0,6-j);
            for(int i=left;i<right;i++){
                int edge=Math.min(i-left,right-i-1);
                int n=(noise(i,j)&7)-4;
                int c;
                if(j==0||edge==0||!active&&j==22)c=0xff291b17;
                else if(!active&&j>=19)c=tone(dye,-8*(j-18)+n);
                else if(j==1||edge==1)c=tone(dye,49+n);
                else if(active)c=tone(PAPER,6+n);
                else c=tone(dye,n+(j%3==1?4:-2)+(i%2==0?1:0));
                if(active&&j>=19)c=tone(PAPER,2+n);
                if(!active&&j==3&&edge>1&&i%4!=3)c=0x9fe5b464;
                p.point(i,j,c);
            }
        }
        // Exposed fold on the outside corner, with a different lining on the selected leaf.
        for(int i=0;i<6;i++)for(int j=0;j<=i;j++)
            p.point(65-i+j,i,tone(ink,j==i?59:j==0?-23:19));
        if(active){
            for(int i=4;i<19;i++){
                int n=18-Math.min(i-4,18-i)/2;
                p.line(i,1,i,n,tone(dye,i==4||i==18?-18:0));
                p.point(i,2,BRASS);
                p.point(i,n,tone(dye,22));
            }
        }
    }
    static void tab(GuiGraphics g,int i,int x,int y,int width,boolean selected,boolean hot,boolean compact){
        int state=(selected?2:0)+(hot?1:0);
        if(compact&&selected){
            cut(g,x,y,width,21,0xff3c2a1e);cut(g,x+1,y+1,width-2,21,PAPER);
            g.fill(x+2,y+2,x+width-2,y+4,DYE[i]);return;
        }
        strip(g,x,y,width,23,112+76*i,24*state,72,23,20);
    }

    private static void tape(Plate p,int dye,boolean studs){
        for(int j=0;j<17;j++){
            int k=Math.min(j,16-j),t=k*5/8;
            for(int i=t;i<106-t;i++){
                int d=Math.min(i,105-i),n=noise(i,j)%10-5;
                int c=tone(dye,n+(j%2==1?1:-2));
                if(d==t||k==0)c=tone(dye,-23);
                else if(d==t+1||k==1)c=tone(dye,j>8?-9:33);
                else if(k==2&&d%5!=1&&d>7)c=tone(dye,67);
                else if(studs&&(d==8||d==9))c=d==8?tone(dye,-18):tone(dye,20);
                if(studs&&d>=11&&d<=15&&Math.abs(d-13)+Math.abs(j-8)<=2)c=d==13&&j==8?GLINT:BRASS;
                p.point(i,j,c);
            }
        }
    }
    static void ribbon(GuiGraphics g,int dye,int x,int y,int w,int h,boolean hot,int text){
        int v=(dye*2+(hot?1:0))*18;
        if(w>=text+35)strip(g,x,y,w,h,0,v,106,17,17);
        else strip(g,x,y,w,h,398,v+96,106,17,Math.max(3,Math.min(11,(w-text)/2)));
    }
    private static void ticket(Plate p,boolean hot,boolean studs){
        for(int j=0;j<18;j++)for(int i=0;i<104;i++){
            int a=Math.min(i,103-i),b=Math.min(j,17-j);
            if(a+b<3)continue;
            int edge=Math.min(a,b);
            int c=tone(0xffedce92,noise(i,j)%9-4+(hot?17:0)-(j>12?7:0));
            if(edge==0||a+b==3)c=0xff4a2d18;
            else if(edge==1)c=b==j?GLINT:0xffaf7736;
            else if(edge==2)c=0xff996537;
            p.point(i,j,c);
        }
        if(studs){p.nail(5,8);p.nail(98,8);}
    }
    static void ticket(GuiGraphics g,int x,int y,int w,int h,boolean hot,boolean studs){
        strip(g,x,y,w,h,studs?0:112,hot?238:218,104,18,8);
    }
    private static void stud(Plate p,int i){
        int c=switch(i){
            case 0 -> 0xfff3dea8;
            case 1 -> 0xffffeebb;
            case 2 -> DYE[0];
            case 3 -> 0xff367260;
            case 4 -> 0xff9f3021;
            case 5 -> 0xffbf452a;
            case 7 -> 0xff9cd7b5;
            case 8 -> 0xffffcc71;
            default -> 0xffb49d75;
        };
        boolean wax=i==4||i==5;
        p.disc(8,9,8,0x69402117);
        p.disc(8,8,8,wax?0xff562016:0xff57391f);
        p.disc(8,8,7,wax?0xffd26d3d:i==6?0xff978766:BRASS);p.disc(8,8,6,c);
        p.line(5,2,10,2,wax?0xfffa9966:GLINT);
        p.line(3,3,4,3,GLINT);p.point(2,5,GLINT);
        p.line(6,15,10,15,wax?0xff651f18:ETCH);
    }
    static void stud(GuiGraphics g,int x,int y,int kind){
        piece(g,x-8,y-8,17,18,154+20*kind,102,17,18);
    }

    // Hand-cut marks for the cyanotype. They describe only already measured floor.
    // 32 dry pieces, then 8 each for ripples, lava, stairs and sheer drops.
    private static void stones(Plate p){
        for(int tile=0;tile<64;tile++){
            int kind=tile<32?0:tile/8-3;
            int base=switch(kind){
                case 1->0xff2589aa;case 2->0xffc95434;case 3->0xff608887;
                case 4->0xff1d3841;default->0xff4c7879;
            };
            p.origin(224+(tile%8)*16,128+tile/8*16);
            for(int j=0;j<16;j++)for(int i=0;i<16;i++){
                int x=(tile%8)*16+i,y=tile/8*16+j;
                int k=(int)(2.4*Math.sin(y*.34+x*.19)+2.1*Math.cos(x*.58+y*.13));
                p.point(i,j,tone(base,k+noise(x,y)%9-4));
            }
            int a=noise(tile,36);
            if(kind==0){
                p.point(1+a%12,1+(a/10)%13,tone(base,16));
                if(tile%3==0){
                    int x=2+a%6,y=5+(a/7)%9;
                    p.line(x,y,x+2,y-2,tone(base,-14));
                    p.line(x+3,y,x+4,y-1,tone(base,-10));p.point(x+1,y,tone(base,14));
                }
                if(tile%4==0){
                    int x=2+a%10,y=2+(a/6)%3;
                    p.line(x,y,x+1,y,tone(base,-16));p.point(x+2,y+2,tone(base,-15));
                    p.point(x+1,y+1,tone(base,18));
                }
            }else if(kind==1||kind==2){
                for(int j=0;j<2;j++){
                    int x=1+(a+5*j)%6,y=4+7*j+(a+j)%3-1;
                    int c=kind==1?0xff94e6de:0xffffcb6a;
                    p.line(x,y+1,x+2,y+1,tone(base,-25));
                    p.line(x,y,x+2,y,c);p.line(x+3,y-1,x+5,y-1,c);
                    p.line(x+6,y,x+8,y,c);
                    if(kind==2)p.line(x+3,y-2,x+4,y-3,0xffffa048);
                }
            }else if(kind==3){
                // STEP includes uneven natural ground, not only constructed stairs.
                for(int j=0;j<2;j++){
                    int y=5+j*4+(a/6)%3-1,x=5+a%3-1;
                    p.line(x-j,y+1,x+j+5,y+1,tone(base,-19));
                    p.line(x-j,y,x+j+5,y,0xff99b4a1);
                }
            }else{
                for(int j=-7;j<16;j+=6)for(int i=0;i<16;i++){
                    int y=j+8-i;
                    if(y>=0&&y<16)p.point(i,y,tone(base,10));
                }
                p.line(4,5,11,12,0xff823e30);p.line(11,5,4,12,0xff823e30);
                p.line(4,4,11,11,0xffffa179);p.line(11,4,4,11,0xffffa179);
            }
        }
    }
    static int stoneIndex(int x,int z,int ink){
        int seed=(x*7219713)^(z*33107);seed^=seed>>>13;
        int tile=switch(ink&240){
            case Survey.WATER->32;case Survey.LAVA->40;case Survey.STEP->48;case Survey.DROP->56;default->0;
        };
        return tile+(seed&(tile==0?31:7));
    }
    static ResourceLocation planTexture(){return sprites();}

    // A removable drawing slip, held to the page with two brass pins.
    static void slip(GuiGraphics g,int x,int y,int w,int h,boolean cyan){
        cut(g,x+1,y+2,w,h,0x76271c16);
        cut(g,x-1,y-1,w+2,h+2,cyan?0xff152329:0xff694c2f);
        cut(g,x,y,w,h,cyan?0xffad9568:0xfff9e3ac);
        paper(g,x+1,y+1,w-2,h-2,cyan);
        int edge=cyan?0xff64837e:0xffb69960;
        g.fill(x+4,y+h-4,x+w-4,y+h-3,edge);
        g.fill(x+6,y+16,x+w-6,y+17,edge);
        for(int i=0;i<2;i++){
            int u=i==0?x+3:x+w-4;
            piece(g,u-2,y+5,5,5,3,224,5,5);
            g.fill(u,y+15,u+1,y+h-3,edge);
        }
    }
    static void plate(GuiGraphics g,int x,int y,int w,int h,int color){
        cut(g,x+1,y+1,w,h,0x70231c13);
        cut(g,x,y,w,h,0xff937448);
        cut(g,x+1,y+1,w-2,h-2,color);
        for(int a:new int[]{x+2,x+w-3}){
            g.fill(a,y+2,a+1,y+3,GOLD);
            g.fill(a,y+h-3,a+1,y+h-2,GOLD);
        }
    }

    private static void compass(Plate p){
        int x=18,y=18;
        p.disc(x,y+1,17,0x6a462717);p.disc(x,y,17,0xff452e1e);
        p.disc(x,y,16,BRASS);p.disc(x,y,15,GLINT);
        p.disc(x,y,14,0xff916136);p.disc(x,y,13,0xfff9e9bd);
        for(int i=0;i<32;i++){
            double a=i*Math.PI/16,u=Math.sin(a),v=Math.cos(a);
            int k=i%4==0?10:12;
            p.line(x+(int)Math.round(k*u),y+(int)Math.round(k*v),x+(int)Math.round(13*u),y+(int)Math.round(13*v),MUTED);
        }
        for(int d:new int[]{-1,1}){
            for(int j:new int[]{-1,1})p.line(x,y,x+d*8,y+j*8,0xffa38862);
            for(int i=0;i<=11;i++){
                int k=(11-i)/3;
                p.line(x+i*d,y-k,x+i*d,y,BLUE);
                p.line(x+i*d,y+1,x+i*d,y+Math.max(1,k),0xff8f8c71);
            }
            for(int i=0;i<=13;i++){
                int k=(13-i)/4;
                p.line(x-k,y+i*d,x,y+i*d,d==-1?0xffbf3523:0xff28404b);
                if(k>0)p.line(x+1,y+i*d,x+k,y+i*d,d==-1?0xff812416:0xff57717a);
            }
            p.nail(18+16*d,18);
        }
        p.nail(18,18);
    }
    static void compass(GuiGraphics g,int x,int y){
        piece(g,x-18,y-18,37,37,112,98,37,37);
    }
    private static void pine(Plate p,int x,int y,int h,int ink){
        p.line(x,y-h,x,y,ink);
        for(int i=2;i<h;i++){
            if(i%4==0)continue;
            int k=1+(i-1)/5;
            int level=y-h+i;
            p.line(x-k,Math.min(y,level+2),x,level,ink);
            p.line(x,level,x+k,Math.min(y,level+2),ink);
            if(i%3==0)p.line(x-k+1,level+1,x,level,tone(ink,24));
        }
    }
    private static void mountain(Plate p,int x,int y,int h,int span,int ink,int snow){
        for(int u=-span;u<=span;u++){
            int fuzz=noise(u/3,h)%4-2;
            int top=y-h+h*Math.abs(u)/span+fuzz;
            top=Math.min(y,top);
            int split=top+Math.min(y-top,(h-Math.abs(u)*h/span)/3+noise(u/2,1)%3);
            int c=u<0?tone(ink,28):ink;
            p.line(x+u,top,x+u,y,tone(c,(noise(u/2,h)&7)-4));
            if(top<y-h/2){
                p.line(x+u,top,x+u,split,snow);
                if(u>0&&u%3!=0)p.line(x+u,top,x+u,split-1,tone(snow,-24));
            }
            if(u%4==0&&split<y-3)p.line(x+u,split,x+u+(u>0?2:-2),split+3,tone(c,-10));
            p.point(x+u,top,tone(c,-32));
        }
    }
    // A small original woodcut is only printed in unused space below the last action.
    private static void landscape(Plate p,int chapter){
        int ink=0xff4a5547,stone=0xff858875,leaf=0xff6a755d;
        if(chapter==1){ink=0xff374c55;stone=0xff788382;leaf=0xff5d7073;}
        if(chapter==3){ink=0xff5e4d4a;stone=0xff92806c;leaf=0xff7e7055;}
        int sun=chapter==4?79:chapter==1?65:108;
        p.disc(sun,15,11,0xffdeb571);p.disc(sun,15,9,0xffefcd83);
        for(int i=0;i<16;i++){
            double a=i*Math.PI/8;
            p.line(sun+(int)Math.round(12*Math.cos(a)),15+(int)Math.round(12*Math.sin(a)),
                sun+(int)Math.round(14*Math.cos(a)),15+(int)Math.round(14*Math.sin(a)),0xffca9f5c);
        }
        for(int i=0;i<6;i++){
            int x=25+noise(i,chapter)%143,y=6+noise(chapter,i)%13;
            if(Math.abs(x-sun)<18)continue;
            p.line(x-2,y,x+2,y,0xffbb995e);p.line(x,y-2,x,y+2,0xffbb995e);
        }
        mountain(p,85,38,23,39,0xffaaab97,0xfffbefcf);
        mountain(p,131,38,29,44,0xffa39f8a,0xfff9edce);
        mountain(p,56,39,30,38,stone,0xfffcf0d1);
        mountain(p,151,40,19,30,tone(stone,6),0xfff9e6c6);
        for(int x=18;x<182;x++){
            int u=Math.min(x,200-x);
            if(u<20+noise(x,1)%9)continue;
            int y=35+(int)(2.0*Math.sin(x*.07));
            p.line(x,y,x,39,leaf);
            if(x%2==0)pine(p,x,38,3+noise(x,chapter)%7,leaf);
            if(u>=31)p.line(x,40,x,47,0xffa1a48b);
            if(u>32&&noise(x/5,chapter)%5==0)p.line(x,42,x+3,42,0xfff7dfb4);
            if(u>36&&noise(x/6,chapter+1)%5==0)p.line(x,45,x+3,45,0xfff7dfb4);
        }
        for(int i=0;i<5;i++){
            int x=5+i*3;
            p.line(x,46+i,62+i*4,46+i,leaf);
            p.line(141-i*5,46+i,198-x,46+i,leaf);
        }
        for(int i=0;i<11;i++){
            int x=9+i*5;
            pine(p,x,46,5+noise(i,chapter)%13,ink);
            pine(p,198-x,46,5+noise(i,chapter+7)%15,ink);
        }
        pine(p,24,48,31,ink);pine(p,35,47,24,ink);
        pine(p,165,47,29,ink);pine(p,183,47,22,ink);
        if(chapter==1){
            // A timber portal and tapering tracks.
            for(int i=0;i<51;i++){
                int y=Math.min(48,27+(int)(Math.abs(25-i)*.8)+noise(i/3,1)%3);
                p.line(76+i,y,76+i,48,stone);
            }
            p.bar(91,32,20,16,ink);p.bar(89,30,24,3,ETCH);
            for(int a:new int[]{91,109}){p.bar(a,33,2,16,ETCH);p.bar(a,33,1,16,BRASS);}
            p.line(92,39,98,33,BRASS);p.line(103,33,109,39,BRASS);
            p.bar(105,37,2,3,GLINT);
            for(int i=0;i<5;i++)p.bar(97-i*2,46+i*2,8+i*4,1,ink);
            p.line(99,44,91,55,ETCH);p.line(103,44,111,55,ETCH);
        }else if(chapter==4){
            // Merchant cutter.
            p.bar(100,17,1,30,ink);
            p.line(101,18,111,20,RED);p.line(101,21,111,20,RED);
            p.line(101,19,108,20,RED);
            for(int i=0;i<18;i++){
                p.line(99-i,40,99-i,40-i,0xff9f6039);
                p.line(102+i,40,102+i,24+i,0xfff8e4ba);
            }
            p.line(101,22,118,40,ink);
            p.line(98,24,82,40,ink);p.line(81,41,98,41,ink);
            for(int i=0;i<=4;i++)p.line(78+i,43+i,121-2*i,43+i,ink);
            p.line(83,44,116,44,BRASS);
        }else if(chapter==3){
            for(int x=61;x<142;x++){
                int v=32+Math.abs(x-105)/3;
                p.line(x,v,x,48,stone);
                if(x%4==0)p.line(x,v,x-2,v+2,ink);
            }
            p.bar(104,11,2,23,ink);
            for(int i=0;i<18;i++)p.bar(106+i,12+(int)(Math.sin(i*.22)*2),1,7-i/3,RED);
            for(int i=0;i<7;i++)p.bar(100-i*i/2,35+i*3,3,1,0xfffce9c0);
        }else{
            int a=chapter==2?112:64;
            if(chapter==2){
                p.bar(a-13,35,25,12,0xff825d3f);
                p.bar(a+5,23,4,12,ETCH);
                for(int i=0;i<10;i++)p.line(a-15+i,36-i,a+15-i,36-i,ink);
                p.line(a-16,35,a-5,25,WHITE);p.line(a+5,25,a+16,35,WHITE);
                p.bar(a-9,38,5,4,0xffffda80);p.bar(a+4,38,5,4,0xffffda80);
                p.bar(a-1,39,3,8,ETCH);
                for(int i=0;i<12;i++)p.bar(a+6+(int)(Math.sin(i*.45)*2),22-i,3,1,0xffd0c3a4);
            }else{
                for(int j=0;j<16;j++){
                    p.line(a-j,32+j,a+j,32+j,0xffac6639);
                    p.line(a,32+j,a+j,32+j,0xffd6a559);
                    if(j>6)p.line(a-j/3,32+j,a+j/3,32+j,ink);
                }
                p.line(a-16,48,a+3,29,ink);p.line(a+16,48,a-3,29,ink);
            }
            p.line(a-18,48,a+19,48,ink);
        }
        for(int i=0;i<32;i++){
            int x=14+noise(i,4)%164,y=51+noise(i,7)%4;
            if(noise(i,chapter)%3==0)p.bar(x,y,5,1,stone);
        }
    }
    static void engraving(GuiGraphics g,int chapter,int x,int y,int width){
        int w=Math.min(width,198),h=(int)Math.round(w*56./198);
        piece(g,x+(width-w)/2,y-h,w,h,(chapter%2)*200,264+(chapter/2)*62,198,56);
    }
    private BookArt(){}
}
