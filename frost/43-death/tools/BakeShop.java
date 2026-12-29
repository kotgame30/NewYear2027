import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Random;
import javax.imageio.ImageIO;

/** Technical material swatches used by vertex tinting on the shop models. */
public final class BakeShop {
    static int intensity(int strip,int x,int y,Random r){
        return switch(strip){
            case 1->(x%4==1?247:254)-((x/4+y/7)%4==0?3:0)-(y%17==0&&x%2==0?4:0);
            case 2->(y%15==7&&x/3==6)?232:250;
            case 3->249-(y*17+(x/13))%7*4-(y==5||y==25?16:0);
            case 4->(y/3+x/4)%3==0?219:247;
            case 5->247-(y/2*3+x/10)%5*3;
            case 6->y<5?237:y<13?251:y<16?218:255;
            case 8->252-r.nextInt(4);
            case 9->221+r.nextInt(32);
            case 10->(x+y<7||x+y==12)?247:220;
            case 11->248-(x/5+y/8)%4*3;
            case 12->(x==1||x==30)&&y%3==0?217:245-(x+y/7)%6;
            case 13->(x==0||y==0)?210:253;
            case 14->240-r.nextInt(30);
            default->255;
        };
    }
    public static void main(String[] args)throws Exception{
        BufferedImage image=new BufferedImage(512,512,BufferedImage.TYPE_INT_ARGB);
        Random rng=new Random(122912);
        for(int i=0;i<16;i++)for(int x=0;x<32;x++)for(int y=0;y<32;y++){
            int white=intensity(i,x,y,rng);
            image.setRGB((i%4)*32+x,(i/4)*32+y,0xff000000|white*0x010101);
        }
        new Signs(image).paint();
        var dir=Path.of(args[0],"assets","frostdeath","textures","entity");
        Files.createDirectories(dir);
        ImageIO.write(image,"png",dir.resolve("workshop.png").toFile());
    }

    // All lettering and the little group photograph are hand-drawn in texels. No OS fonts or external logos.
    static final class Signs {
        final BufferedImage page;
        final Random grain=new Random(1229);
        final static int PINE=0x203b39,SEA=0x315452,SKY=0x668694,GOLD=0xf2bc68,
            CREAM=0xffecd0,OX=0xa8432c,STAIN=0x792e1f,DARK=0x15262b,BLUE=0x21365d;
        Signs(BufferedImage page){this.page=page;}
        String glyph(char c){
            return switch(c){
                case 'А','A'->"0e11111f111111";
                case 'Б'->"1f10101e11111e";
                case 'В','B'->"1e11111e11111e";
                case 'Г'->"1f101010101010";
                case 'Д'->"0e0a0a0a0a1f11";
                case 'Е','E','Ё'->"1f10101e10101f";
                case 'Ж'->"1515150e151515";
                case 'З'->"1e01010e01011e";
                case 'И'->"11111315191111";
                case 'К'->"11121418141211";
                case 'Л'->"0f090909091111";
                case 'М'->"111b1515111111";
                case 'N'->"11191915131311";
                case 'Н'->"1111111f111111";
                case 'О','O'->"0e11111111110e";
                case 'П'->"1f111111111111";
                case 'Р'->"1e11111e101010";
                case 'R'->"1e11111e141211";
                case 'С','C'->"0f10101010100f";
                case 'Т','T'->"1f040404040404";
                case 'У'->"1111110f01011e";
                case 'Ы'->"1111111d15151d";
                case 'Х','X'->"11110a040a1111";
                case 'Ч'->"1111110f010101";
                case 'Ш'->"1515151515151f";
                case 'Ь'->"1010101e11111e";
                case 'Я'->"0f11110f050911";
                case '0'->"0e11131519110e";
                case '1'->"040c040404040e";
                case '2'->"0e11010204081f";
                case '3'->"1e01010e01011e";
                case '7'->"1f010102040808";
                case '4'->"02060a121f0202";
                case '5'->"1f10101e01011e";
                case '6'->"0e10101e11110e";
                case '8'->"0e11110e11110e";
                case '/'->"01010204081010";
                case 'F'->"1f10101e101010";
                case 'W'->"11111115151b11";
                case 'H'->"1111111f111111";
                case 'G'->"0e11101711110e";
                case 'D'->"1e11111111111e";
                case 'I'->"0e04040404040e";
                case 'L'->"1010101010101f";
                case 'S'->"0f10100e01011e";
                case 'V'->"111111110a0a04";
                case '9'->"0e11110f01021c";
                case 'Ю'->"1215151d151512";
                case ' '->"00000000000000";
                default->throw new IllegalArgumentException("Missing workshop glyph " + c);
            };
        }
        void rect(int x,int y,int w,int h,int color){
            for(int j=0;j<h;j++)for(int i=0;i<w;i++)page.setRGB(x+i,y+j,color|0xff000000);
        }
        void type(int x,int y,String s,int scale,int rgb){
            x-=(6*s.length()-1)*scale/2;
            for(char c:s.toCharArray()){
                String bits=glyph(c);
                if(c=='Ё')for(int i:new int[]{1,3})rect(x+i*scale,y-scale*2,scale,scale,rgb);
                for(int j=0;j<7;j++){
                    int mask=Integer.parseInt(bits.substring(2*j,2*j+2),16);
                    for(int i=0;i<5;i++)if((mask&(16>>i))!=0)rect(x+scale*i,y+scale*j,scale,scale,rgb);
                }
                x+=scale*6;
            }
        }
        void plate(int x,int y,int w,int h,int fill,int edge){
            rect(x,y,w,h,DARK);rect(x+1,y+1,w-2,h-2,edge);rect(x+2,y+2,w-4,h-4,fill);
            for(int a:new int[]{x+2,x+w-4})for(int b:new int[]{y+2,y+h-4})rect(a,b,2,2,DARK);
        }
        void stamp(int x,int y,int width,int h,String title){
            plate(x,y,width,h,PINE,GOLD);
            type(x+width/2,y+(h-7)/2,title,1,CREAM);
        }
        // Gauges are real discs with separate moving needles. These paint masks
        // supply only the dial marks, fresnel lenses, vents, seams and stamps.
        void clocks(){
            for(int j=0;j<4;j++){
                int x0=256+j*32;
                for(int y=0;y<32;y++)for(int x=0;x<32;x++){
                    double a=x-15.5,b=y-15.5,r=Math.hypot(a,b);
                    if(r>15.6)continue;
                    int col=r>14.7?0xcbd1ce:r>13.8?0x4f565d:r>13?0x111921:0x18222a;
                    if(r>4&&r<12.5&&y==7)col=0x293737;
                    if(y==21&&x>10&&x<21)col=0xbcb89a;
                    rect(x0+x,y,1,1,col);
                }
                for(int k=0;k<=24;k++){
                    double a=(150+240*k/24.)*Math.PI/180;
                    int col=k>20?0xef553e:k%3==0?0xffe6b9:0x8caa9b;
                    for(int t=k%3==0?9:11;t<=12;t++)
                        rect(x0+16+(int)Math.round(t*Math.cos(a)),16+(int)Math.round(t*Math.sin(a)),1,1,col);
                }
                type(x0+16,10,""+(j==0?7:j==1?3:j==2?8:4),1,0x89939b);
            }
            plate(384,0,72,26,0xe6dbad,0xbfb799);
            rect(387,3,66,2,0xa53b29);type(420,7,"FW1970",2,0x263645);
            rect(457,0,55,17,0x182528);type(483,2,"С/8",2,0xd54733);
            rect(456,19,56,11,0x192125);type(484,21,"СЕВЕР",1,0xd0d5d9);
            for(int l=0;l<2;l++){
                for(int y=0;y<32;y++)for(int x=0;x<32;x++){
                    double r=Math.hypot(x-15.5,y-15.5);
                    if(r>15.83)continue;
                    int col=l==1?(r<8?0xfffbe0:r>13?0xf9b565:0xffe298):
                        r>14?0x47535d:r>13?0xe9f1ea:r<4?0xf4ddae:y<14?0x768895:0xa8adb0;
                    if(l==0&&r<12&&r>5)col=x%4==0?0xd5ccab:x%4==1?0x828786:col;
                    if(l==0&&Math.abs(y-15)<2&&r<14)col=y==16?0x364350:0xc2bdb2;
                    if(Math.hypot(x-9,y-9)<3.2||y==24&&r<11)col=0xfffdf3;
                    rect(256+x+32*l,32+y,1,1,col);
                }
            }
            for(int l=0;l<2;l++)for(int y=0;y<16;y++)for(int x=0;x<96;x++){
                int col=l==0?0x741d19:0xe32f18;
                if(x%4==1)col=l==0?0x9e261c:0xff4924;
                if(y==4||y==11)col=l==0?0xb43b32:0xff6d3e;
                if(y==2&&x>7&&x<90)col=l==0?0xc57663:0xffb797;
                if(x<2||x>93||y<1||y>14||x%24==23)col=0x481319;
                rect(320+x,32+y+l*16,1,1,col);
            }
            // The dark grille retreats behind the continuous chrome surround.
            rect(256,64,152,30,0x0c1116);
            for(int x=257;x<408;x+=3){
                rect(x,65,1,28,0x34404a);
                rect(x+1,65,1,28,0x151d27);
            }
            rect(256,77,152,2,0x202830);
            for(int y=0;y<29;y++)for(int x=0;x<80;x++){
                int col=(y%3==1?0x293138:0x101419);
                if(x%14==1)col=0x363f45;
                rect(416+x,64+y,1,1,col);
            }
            // Sidewall lettering follows the rim. Use two opposing arcs.
            for(int i=0;i<88;i++){
                double a=i*Math.PI/44;
                int x=(int)Math.round(320+57*Math.sin(a)),y=(int)Math.round(160-57*Math.cos(a));
                rect(x,y,1,1,i%4==0?0x56595c:0x383c3f);
            }
            for(int j=0;j<2;j++){
                String word=j==0?"RADIAL GT":"STREET 70";
                for(int k=0;k<word.length();k++){
                    var bits=glyph(word.charAt(k));
                    for(int y=0;y<7;y++)for(int x=0;x<5;x++){
                        if((Integer.parseInt(bits.substring(2*y,2*y+2),16)&(16>>x))==0)continue;
                        double a=(6.1*(k-(word.length()-1)*.5)+(x-2))/48+j*Math.PI;
                        rect((int)Math.round(320+(55-y)*Math.sin(a)),(int)Math.round(160-(55-y)*Math.cos(a)),1,1,
                            j==0?0xb3af9f:0x898c88);
                    }
                }
            }
            // Door cards, horizontal radio scale and heater controls.
            plate(384,96,128,64,0x332d2a,0x5b463b);
            for(int x=390;x<508;x+=7){
                rect(x,103,2,42,0x292423);rect(x+2,104,1,40,0x604739);
                rect(x,148,3,1,0x9d8162);
            }
            rect(387,112,121,2,0x998874);rect(387,138,121,3,0x47372c);
            plate(384,160,80,20,0x222522,0xaaa18c);
            for(int x=388;x<460;x+=4)rect(x,165,1,x%8==0?6:3,0xa3b997);
            rect(427,164,1,12,0xff653e);rect(390,173,68,1,0x717668);
            for(int i=0;i<7;i++)rect(391+i*9,176,4,1,0xbbb594);
            plate(384,180,48,20,0x1d2121,0xe9cf91);
            type(408,186,"V8",1,0xf2bc68);
            // Lamination on the side of the battery and the cover of the manual.
            plate(384,202,64,22,0xc6582a,0x211d1a);
            type(416,207,"12 V",1,0xffebb2);
            rect(389,216,54,2,0xffd564);
            plate(448,201,64,44,0x814031,0xc08a52);
            type(480,208,"СЕВЕР",1,0xf2e5b8);
            type(480,223,"70",2,0xffeac3);
            rect(456,218,49,1,0xf1dfb3);
        }
        void graph(int col,int... q){
            for(int j=2;j<q.length;j+=2){
                int dx=q[j]-q[j-2],dy=q[j+1]-q[j-1],len=Math.max(Math.abs(dx),Math.abs(dy));
                if(len==0)continue;
                for(int k=0;k<=len;k++)rect(q[j-2]+Math.round(dx*(k/(float)len)),q[j-1]+Math.round(dy*(k/(float)len)),1,1,col);
            }
        }
        void ring(int x,int y,int r,int col){
            for(int i=0;i<96;i++){
                double a=i*Math.PI/48;
                rect(x+(int)Math.round(r*Math.sin(a)),y+(int)Math.round(r*Math.cos(a)),1,1,col);
            }
        }
        void workshop(){
            int paper=0x203f65,rule=0x587891,nib=0xc6dbcb;
            // Dimensioned shop copy. Side elevation of the workshop coupe, scale based on its chassis.
            plate(0,256,256,96,paper,0x82969b);
            for(int i=6;i<252;i+=8)rect(i,260,1,88,i%32==6?0x305477:0x27496d);
            for(int j=262;j<348;j+=8)rect(4,j,248,1,j%32==6?0x305477:0x27496d);
            graph(nib,11,308,10,294,16,292,40,290,70,275,111,275,134,289,181,292,186,296,185,308,165,310);
            graph(nib,11,308,28,310,30,304,33,300,38,298,45,298,51,301,54,306,55,310,139,310,141,304,146,299,154,298,161,301,164,305,165,310);
            graph(rule,15,295,99,296,165,295,180,296);
            graph(nib,49,290,73,278,108,278,127,290,49,290);
            graph(nib,73,278,66,290,66,305,69,308,117,308,119,303,119,291);
            graph(nib,125,287,125,280,139,280,139,288);
            graph(rule,84,290,86,278,84,291,81,291,82,278);
            rect(69,293,5,1,nib);rect(14,297,7,2,0xa77652);rect(172,297,6,2,CREAM);
            for(int x:new int[]{42,152}){
                ring(x,309,10,nib);ring(x,309,6,nib);ring(x,309,2,rule);
                graph(rule,x-14,309,x+14,309);graph(rule,x,295,x,329);
            }
            graph(rule,10,314,10,339,186,339,186,313);
            graph(nib,39,324,42,326,152,326,155,324);
            rect(80,322,35,10,paper);type(97,323,"2972",1,CREAM);
            rect(80,335,35,10,paper);type(97,336,"5281",1,CREAM);
            type(38,264,"СЕВЕР",1,nib);type(229,264,"1970",1,CREAM);
            graph(nib,194,298,194,287,197,285,204,285,207,277,236,277,240,285,249,287,249,298,194,298);
            for(int x:new int[]{199,206,237,244})ring(x,292,3,nib);
            rect(211,289,21,6,rule);rect(217,282,10,5,nib);
            graph(rule,194,302,194,317,249,317,249,302);
            type(222,306,"1946",1,nib);
            for(int j=0;j<4;j++)rect(196,324+j*6,51,1,rule);
            type(221,328,"V8",1,GOLD);
            // Oiled hardboard with outlines left behind by removed tools.
            rect(256,256,160,80,0x855937);
            for(int y=256;y<336;y++)for(int x=256;x<416;x++){
                int shade=grain.nextInt(14)+(((x/13)&1)*5);
                rect(x,y,1,1,0x724730+shade*0x010101);
                if((x&3)==1&&(y&3)==1){
                    rect(x,y,1,1,0x291e18);rect(x,y+1,1,1,0x9a6b46);
                }
            }
            for(int i=0;i<6;i++){
                int x=266+i*14;
                ring(x,279,3,0x5c3926);
                graph(0x573626,x-1,282,x-1,302+i*2,x+2,306+i*2,x+2,282);
            }
            for(int j=0;j<4;j++){
                int x=416+(j%2)*48,y=256+j/2*40;
                plate(x,y,48,40,j%2==0?0xdaac57:0xd9d3ba,DARK);
                rect(x+2,y+5,44,11,j%2==0?0x81351b:0x183048);
                type(x+24,y+7,new String[]{"МАСЛО","СВЕЧИ","СМАЗКА","ДЕТАЛИ"}[j],1,CREAM);
                if(j==0)type(x+24,y+20,"5W/30",1,DARK);
                else{graph(DARK,x+9,y+29,x+17,y+20,x+25,y+27,x+32,y+20,x+40,y+28);rect(x+6,y+32,36,1,DARK);}
            }
            // Transparent islands. Use the same masks on the floor and runner.
            for(int y=352;y<416;y++)for(int x=0;x<128;x++){
                double j=(y-384)/26.,u=(x-63)/59.,r=j*j+u*u+.15*Math.sin(.20*x)+.12*Math.cos(y*.33);
                if(r<.76+grain.nextDouble()*.22){
                    int q=grain.nextInt(14);
                    rect(x,y,1,1,(r>.64?0x544e44:0x3e382e)+q*0x010101);
                }else if(grain.nextInt(31)==1)rect(x,y,1,1,0x6b5c45);
            }
            for(int y=352;y<416;y++)for(int x=128;x<160;x++){
                int d=Math.abs(143-x);
                if(d<14&&(y+(d/2))%8<5&&d>1&&grain.nextInt(5)>0)
                    rect(x,y,1,1,0x584f41+grain.nextInt(22)*0x010101);
            }
            plate(160,352,64,64,0xd4cfb3,0x56372a);
            type(192,356,"V8",1,OX);
            ring(192,379,11,0x525b52);ring(192,379,6,0x525b52);
            graph(0x53594e,165,382,174,372,205,372,217,380,202,393,182,393,165,382);
            for(int i=0;i<4;i++)rect(167,398+3*i,36+grain.nextInt(14),1,0x795b46);
            for(int i=0;i<8;i++){
                int x=224+32*(i%4),y=352+(i/4)*24;
                plate(x,y,32,24,i<4?0xc0ad85:0x212c31,0x4c4335);
                type(x+16,y+5,new String[]{"06","08","10","12","14","17","19","22"}[i],1,i<4?DARK:CREAM);
                rect(x+7,y+16,18,2,i<4?OX:GOLD);
            }
            // Fluted portable floodlight and corrugated wire.
            for(int i=0;i<2;i++){
                int x=352+i*48;
                plate(x,352,48,32,0xc0a465,DARK);
                rect(x+3,355,42,26,0x3e3d38);
                ring(x+24,368,11,CREAM);ring(x+24,368,9,0xc6ad83);
                for(int a=-6;a<7;a++)rect(x+24+a,365,1,6,(a%2==0?0xffefb7:0xd9ae62));
                if(i==1)for(int j=0;j<6;j++)rect(x+4+j*7,355,2,26,DARK);
            }
            plate(448,352,64,32,PINE,GOLD);type(480,359,"БЛОК",1,CREAM);
            type(480,370,"V8",1,CREAM);
            for(int x=352;x<512;x++)for(int y=384;y<416;y++){
                boolean thread=y%7==1||x%19==2;
                rect(x,y,1,1,(thread?0x763528:0xab4430)+grain.nextInt(13)*0x010101);
            }
        }
        // Physical enamel and leaf stencils, frost on the bottom edge of cold glass,
        // two soft footprints of light and a worn boot mat.
        void winter(){
            plate(0,416,128,28,SEA,GOLD);type(64,423,"ВХОД",2,CREAM);
            for(int d:new int[]{-1,1}){
                int start=d<0?14:98;
                for(int k=0;k<4;k++){
                    rect(start,425+k*2,16,2,k==1?0x954328:STAIN);
                    rect(start+1,424+k*2,13,1,CREAM);
                }
            }
            stamp(0,444,62,18,"ВЫХОД");
            plate(64,444,64,18,OX,CREAM);type(96,449,"НЕ КУРИТЬ",1,CREAM);
            // Slipped paint on the door where shoes scrape the bottom, and wood grain.
            var r=new Random(710042L);
            for(int phase=0;phase<2;phase++){
                int a=128+32*phase;
                rect(a,416,32,96,0x21413b);
                for(int plank=0;plank<6;plank++){
                    int x=a+plank*5+1;
                    rect(x,417,4,94,(plank+phase)%2==0?0x355d50:0x416456);
                    for(int j=0;j<20;j++){
                        int y=418+r.nextInt(90);
                        rect(x+r.nextInt(4),y,1,Math.min(511-y,r.nextInt(13)+1),
                            (j+plank)%2==0?0x38564d:0x406554);
                    }
                    int len=2+r.nextInt(12);
                    for(int j=0;j<len;j++){
                        int y=510-r.nextInt(len);
                        rect(x+r.nextInt(4),y,1,Math.min(511-y,r.nextInt(4)+1),r.nextBoolean()?0x936a42:0x70604a);
                    }
                }
            }
            for(int i=0;i<60;i++){
                int x=r.nextInt(128),y=416+r.nextInt(28);
                if(x<33||x>94)rect(x,y,1,1,r.nextBoolean()?0x684d34:GOLD);
            }
            // Edge frost has a short dense lip and a few individual branches.
            for(int x=0;x<96;x++){
                int high=2+r.nextInt(3)+(int)(9*Math.exp(-Math.min(x,95-x)/15.));
                for(int y=0;y<high;y++)page.setRGB(x+192,447-y,(185-8*y)<<24|0xd4e7ed);
            }
            for(int i=0;i<13;i++){
                int x=198+r.nextInt(84),n=5+r.nextInt(16);
                for(int j=0;j<n;j++){
                    int xo=x+j/5*(i%2*2-1);
                    page.setRGB(xo,445-j,(174-3*j)<<24|0xe6f4f4);
                    if(j%3==0)for(int k=1;k<4;k++)page.setRGB(xo+(((i+j)&1)*2-1)*k,445-j-k,(172-5*j)<<24|0xdce9e9);
                }
            }
            // Low beams and rear glow. Near the source use two lobes, at the end blend into one.
            for(int y=0;y<96;y++)for(int x=0;x<96;x++){
                double v=y/95.,u=(x-47.5)/47.5;
                double lateral=Math.max(0,1.0-u*u);
                double cutoff=Math.min(1,v*23)*Math.pow(1.0-v,1.35);
                double split=1-.5*Math.exp(-u*u*48-v*8);
                double g=cutoff*lateral*lateral*split;
                page.setRGB(288+x,416+y,((int)(g*225))<<24|0xffedb5);
                page.setRGB(384+x,416+y,((int)(cutoff*lateral*205))<<24|0xff4122);
            }
            // Ridged mat below the staff door.
            rect(0,464,128,48,0x171f20);
            for(int y=0;y<11;y++)for(int x=0;x<30;x++)
                rect(4+x*4,466+y*4,3,3,(x+y)%2==0?0x343e40:0x303935);
            for(int j=0;j<122;j++){
                int x=2+r.nextInt(119),y=466+r.nextInt(43);
                rect(x,y,r.nextInt(4)+1,r.nextInt(3)+1,r.nextBoolean()?0x171b1b:0x48483d);
            }
            plate(192,448,96,32,0x663428,0xd18c45);
            type(240,457,"ГАРАЖ",2,CREAM);
            // A pale, shallow cone falling from a wall sconce.
            for(int y=0;y<32;y++)for(int x=0;x<96;x++){
                double u=x/47.5-1.0,v=y/31.;
                double k=Math.max(0,1.-u*u*1.04-(v-.11)*(v-.11)*1.32);
                page.setRGB(192+x,480+y,(int)(k*k*164)<<24|0xffbc53);
            }
        }
        void paint(){
            winter();
            clocks();
            workshop();
            // The nut at each end is a painted octagon with a punch in its centre.
            plate(0,128,256,48,OX,0xe29f54);
            rect(6,132,244,1,STAIN);rect(6,171,244,1,STAIN);
            for(int edge:new int[]{20,236}){
                for(int i=0;i<7;i++){
                    int span=6+Math.min(i,6-i);
                    rect(edge-span,142+i*3,2*span,3,CREAM);
                }
                rect(edge-4,147,8,11,STAIN);rect(edge-5,149,10,7,STAIN);
            }
            type(129,143,"МАСТЕРСКАЯ",3,STAIN);
            type(128,141,"МАСТЕРСКАЯ",3,CREAM);
            for(int i=0;i<220;i++){
                int x=grain.nextInt(246)+3,y=132+grain.nextInt(40);
                int c=page.getRGB(x,y)&0xffffff;
                if(c==OX||i%4==0)rect(x,y,grain.nextInt(4)+1,1,c==CREAM?0xd4a26d:i%2==0?0x913724:0xc0593d);
            }
            plate(128,0,96,26,PINE,GOLD);type(176,8,"ПРИЁМ",2,CREAM);
            stamp(128,26,64,18,"ЗАКАЗ");stamp(192,26,64,18,"НА ВЫДАЧУ");
            stamp(128,238,93,18,"ЗАГОТОВКИ");
            stamp(128,44,64,18,"1 РЕЗКА");stamp(192,44,64,18,"2 КРОМКА");
            stamp(128,62,64,18,"3 ПРЕСС");stamp(192,62,64,18,"КЛЮЧИ");
            rect(128,80,48,32,CREAM);rect(128,97,48,11,BLUE);rect(128,96,48,1,GOLD);
            type(152,88,"СЕВЕР",1,BLUE);type(152,99,"КВАС",1,CREAM);
            rect(147,84,11,3,GOLD);for(int i=0;i<3;i++)rect(147+4*i,82,3,3,0xd7a13b);
            rect(176,80,72,24,0x6bb2a0);rect(176,83,72,18,BLUE);type(212,88,"СЕВЕР",1,CREAM);
            stamp(128,112,64,16,"ГРУЗ");stamp(192,112,64,16,"ХОЛОД");
            // Framed, sun-faded picnic on a ridge. Original silhouettes at thumbnail size.
            rect(0,176,64,48,CREAM);rect(2,178,60,42,0xe2b073);
            for(int i=0;i<60;i++){
                int y=(int)(188+5*Math.sin(i/6.)+2*Math.cos(i/3.));
                rect(2+i,y,1,217-y,0x899083);rect(2+i,y,1,3,0xebd2a7);
                int k=(int)(196+2*Math.cos(i/6.));rect(2+i,k,1,220-k,0x746249);
            }
            for(int i=0;i<5;i++){
                int x=11+i*10,y=187+(i==1?4:i==4?8:0);
                rect(x-3,y,7,8,0x7d4631);rect(x-2,y+2,5,6,0xc58254);
                rect(x-4,y+8,9,13,new int[]{BLUE,OX,CREAM,SEA,STAIN}[i]);
                for(int d:new int[]{-1,1})rect(x+d*5,y+9,2,11,0xa55d3d);
            }
            rect(4,210,56,4,0xc6985e);rect(4,214,56,2,0x4b372a);
            for(int i=0;i<7;i++)rect(8+i*7,206,3,5,i%2==0?PINE:CREAM);
            plate(64,176,60,48,0xb7af8e,STAIN);rect(66,178,56,12,OX);
            type(94,181,"ДЕКАБРЬ",1,CREAM);type(94,194,"29",3,DARK);
            rect(128,176,128,61,BLUE);
            for(int i=0;i<16;i++)rect(128+i*8,176,1,61,0x344972);
            for(int i=0;i<8;i++)rect(128,176+i*8,128,1,0x344972);
            type(194,182,"1970",1,CREAM);
            rect(144,210,92,8,0x91bfd2);rect(146,205,36,6,0x91bfd2);
            rect(184,206,47,3,CREAM);rect(178,199,24,12,0x91bfd2);
            for(int i=0;i<8;i++)rect(166+i,205-i,46-2*i,1,CREAM);
            rect(176,199,15,7,BLUE);rect(193,199,11,7,BLUE);
            for(int x:new int[]{161,218}){
                rect(x-7,211,15,12,DARK);rect(x-5,209,11,16,DARK);
                rect(x-4,213,9,8,CREAM);rect(x-2,215,5,4,SKY);
            }
            rect(137,228,108,1,CREAM);
            for(int x:new int[]{137,161,218,244})rect(x,226,1,5,CREAM);
        }
    }
}
