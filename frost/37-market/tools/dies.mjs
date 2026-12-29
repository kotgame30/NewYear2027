// Pixel enamel and metal dies. Inputs are dimensions and a palette, no imported images.
import {deflateSync} from "node:zlib";
import {writeFileSync,mkdirSync} from "node:fs";
import {fileURLToPath} from "node:url";
const root=fileURLToPath(new URL('../resources/assets/frostmarket/',import.meta.url));
const {PI,abs,sqrt,floor,ceil,round,min,max,sin,cos,hypot,atan2,pow}=Math;
const clamp=(x,a,b)=>min(b,max(a,x)), sat=x=>clamp(x,0,1);
const TAU=2*PI;
function png(name,b){
 const crc=x=>{let c=~0;for(let i of x){c^=i;for(let j=0;j<8;j++)c=c>>>1 ^ (c&1?0xedb88320:0)}return ~c>>>0}
 const int=x=>{let d=Buffer.alloc(4);d.writeUInt32BE(x);return d};
 const chunk=(tag,val)=>{let data=Buffer.concat([Buffer.from(tag),val]);return Buffer.concat([int(val.length),data,int(crc(data))])};
 const data=Buffer.alloc((4*b.w+1)*b.h);
 for(let y=0;y<b.h;y++)for(let x=0;x<b.w;x++){
  const c=b.get(x,y);let o=(4*b.w+1)*y+x*4+1;
  if(c){data[o]=c>>16;data[o+1]=c>>8;data[o+2]=c;data[o+3]=255}
 }
 mkdirSync(name.substring(0,max(name.lastIndexOf('/'),name.lastIndexOf('\\'))),{recursive:true});
 writeFileSync(name,Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([int(b.w),int(b.h),Buffer.from([8,6,0,0,0])])),chunk('IDAT',deflateSync(data,{level:9})),chunk('IEND',Buffer.alloc(0))]));
}
function surface(w,h=w,c=0){
 const v=new Uint32Array(w*h).fill(c);
 const b={w,h,get:(x,y)=>x>=0&&y>=0&&x<w&&y<h?v[floor(x)+floor(y)*w]:0,
  set:(x,y,c)=>{if(x>=0&&y>=0&&x<w&&y<h)v[floor(x)+floor(y)*w]=c},
  area(x,y,u,r,c){for(let j=y;j<=r;j++)for(let i=x;i<=u;i++)b.set(i,j,c)},
  plot(x1,y1,x2,y2,c,t=1){let n=max(1,abs(x1-x2),abs(y1-y2));for(let i=0;i<=n;i++){let x=round(x1+(x2-x1)*i/n),y=round(y1+(y2-y1)*i/n);b.area(x,y,x+t-1,y+t-1,c)}},
  stamp(a,x,y,w=a.w,h=a.h){for(let j=0;j<h;j++)for(let i=0;i<w;i++){let c=a.get((i+.5)*a.w/w,(j+.5)*a.h/h);if(c)b.set(i+x,j+y,c)}}
 };return b
}
const paint=s=>s.split(" ").map(a=>parseInt(a,16));
const gold=paint("281b28 472330 703229 954028 b95a27 dc7a2a f49f35 ffbd49 ffd664 ffe990 fff6b7 fffff0");
const teal=paint("10182a 10203a 0d3045 0d4455 115e6a 177e83 32a6a0 68d6c1 9dfbe0 f4ffea");
const ice=paint("08192d 0c2e47 16516f 3689a0 59bfcc 8ee3de c1f9f0 e3fff4 fffff2 ffffff");
const choose=(arr,t)=>arr[clamp(round(t),0,arr.length-1)];
const noise=(x,y)=>(Math.imul(x+173,1503113)^Math.imul(y+109,1613777)^Math.imul(x*y,1763969))>>>0;
function lineDist(x,y,u,v,a,b) {
 let i=a-u,j=b-v,t=sat(((x-u)*i+(y-v)*j)/(i*i+j*j));
 return hypot(x-u-i*t,y-v-j*t);
}
// a six-armed cut snow crystal, with split branches and hollow shoulders
function flake(x,y,tiny=false){
 let th=atan2(x,-y),r=hypot(x,y);
 let t=th-PI/3*round(th*3/PI);
 const X=abs(r*sin(t)),Y=r*cos(t);
 const f=min(lineDist(X,Y,0,0,0,17.4)-(tiny?1.88:1.64),
   lineDist(X,Y,0,8.35,4.87,12.95)-(tiny?1.59:1.4),
   tiny?99:lineDist(X,Y,0,4.35,3.8,6.6)-1.12,
   abs(Y-16.35)+X-3.95,
   r-5.45);
 return f;
}
function relief(x,y,d,sm,material=ice){
 const h=sm?1.55:.88;
 let a=d(x-h,y-h),b=d(x+h,y+h),s=d(x,y);
 if(s>0)return material[0];
 if(a>0&&b>0)return material[7];
 if(a>0)return material[8];
 if(b>0)return material[sm?4:3];
 return choose(material,6+clamp((-x-y)/14,-2,2));
}
function diamond(x,y){
 let d=abs(x)+abs(y);
 if(d>6.05)return 0;
 if(d>4.65)return 0x3e2430;
 if(d<1.69)return gold[11];
 return gold[x-y>=0?(x+y>=0?6:9):(x+y>=0?4:10)];
}
function evergreen(x,y){
 function pine(x,y){
  let a=abs(x);
  let score=max(a-1.6,abs(9-y)-4);
  for(let [top,bottom,w] of [[-12.5,-1.7,7.65],[-7.6,5.85,11.1],[-1.95,13.6,15.2]]){
   score=min(score,max((a-(y-top)*w/(bottom-top))*.75,y-bottom+2.9*(1-a/w),a-w));
  }return score;
 }
 let d=pine(x,y);
 if(d<=1.2){
  if(d>0)return ice[0];
  const t=abs(x);
  let tone=x<0?8:6;
  if(y<-1.7&&y>-4.7+2.9*t/7.6||y<5.85&&y>2.95+2.9*t/11.1)tone=3;
  if(pine(x-.88,y-.92)>0)tone=10;
  if(t>2&&y>9&&y>11-.07*t&&y<12+.09*t)tone-=2;
  if(pine(x+.65,y+1.1)>0)tone=4;
  if(t<1.1&&y<10)tone=9;
  return gold[tone];
 }
 if(abs(x)*.97+abs(y+15.6)<2.95||abs(x)<.85&&abs(y+15.6)<4.6||abs(y+15.6)<.68&&abs(x)<4.5)return abs(x)+abs(y+15.6)>2.3?gold[8]:ice[9];
 for(let [a,b,t]of [[-11,-9,2.4],[13,-6,2.2],[9,-14,1.3],[-16,-3,1.1],[16,8,1.1],[10,0,1.4],[-14,4,1.2]]){
  if(abs(x-a)+abs(y-b)<t)return t>1.5?ice[8]:teal[7];
 }
 const ridge=abs(abs(x)-16)*1.2+1;
 if(y>14-.22*abs(x))return y<16-.22*abs(x)?ice[7]:teal[2];
 if(y>=ridge)return y<ridge+2?ice[6]:teal[3];
 if(y<-2.4&&y>-12.5&&cos(x*.53+y*.3)>.32&&abs(x)>3.9)return choose(teal,5+.62*cos(y*.68)-abs(y+6)*.22);
 return 0;
}
function face(n,tail=false,flat=false) {
 let b=surface(n),sm=n<45,unit=64/n,rr=flat?30.9:32.05;
 for(let j=0;j<n;j++)for(let i=0;i<n;i++){
 let x=((i+.5)*unit-32)*32/rr,y=((j+.5)*unit-32)*32/rr,r=hypot(x,y);
 if(flat&&r>32)continue;
 let a=atan2(y,x),l=(-.72*x-.95*y)/max(r,.1),q=sin(2.5*a-1.73);
 let spec=pow(abs(cos(a+.64)),13)+.6*pow(abs(cos(a-1.56)),32);
 let tooth=((a/TAU+1)*32+.55)%1;
 let spark=cos(a*8+.4)>.95;
 let color;
 if(flat&&r>(sm?29.7:30.6))color=gold[0];
 else if(r>29.45)color=choose(gold,4.9+l*3.2+spec*2);
 else if(r>27.5)color=choose(gold,8+l*1.7+2*spec);
 else if(r>24.2)color=choose(gold,5.25+l*1.7+(tooth<.21?-2.4:tooth>.73?1.65:0)+2.5*spec);
 else if(r>(sm?21.9:22.6))color=choose(gold,8-l*1.8+1.2*spec);
 else if(r>20.92)color=gold[l>0?1:2];
 else{
  let hue=2.5+.081*y+.48*cos(x*.28+y*.37)+(noise(i,j)%6===1?.39:0);
  if(r>19)hue-=.8;
  color=choose(teal,hue);
  if(tail){let tree=evergreen(x,y);if(tree)color=tree;}
  else {
   const d=(u,v)=>flake(u,v,sm);
   if(d(x,y)<(sm?.22:.95))color=relief(x,y,d,sm);
   const v=abs(r*sin(a-PI/3*round(a*3/PI)));
   if(abs(r-16.5)+v<(sm?1.85:2.05))color=v+abs(r-16.5)<1.32?gold[10]:gold[7];
   if(sm?abs(x)+abs(y)<6.85:abs(x)+abs(y)<6)color=sm?diamond(x*.91,y*.91):diamond(x,y);
  }
 }
 if(!sm&&abs(r-26)<2.7&&abs(sin(a*4))<.39){
   let d=hypot(r-25.93,6.22*sin(a*4));
   if(d<2.55)color=d<1.65?(sin(a*4)+.43*(r-26)<0?gold[10]:gold[6]):gold[2];
 }
 if(flat&&r<29.4&&r>26.7&&l>1.07)color=gold[11];
 // Year of issue, recessed in the lower rim of the reverse.
 if(tail && y>19 && abs(x)<10.3 && r>22.1 && r<29.75){
   let u=floor(x)+10, col=u%5, row=floor(y)-(abs(x)<5?23:22);
   const nums=[["111","001","111","100","111"],["111","101","101","101","111"],["111","001","111","100","111"],["111","001","001","010","010"]];
   let d=floor(u/5);
   color=choose(gold,(r<22.35||r>29.45)?6:7+(x<0?.44:0)+floor((28-r)/3));
   if(row>=0&&row<5&&col>0&&col<4&&nums[d]?.[row][col-1]==="1")color=gold[1];
 }
 b.set(i,j,color);
 }
 return b
}
function side(){
 const b=surface(32,16);
 for(let x=0;x<32;x++)for(let y=0;y<16;y++){
 let t=x%8, v=[2,4,7,9,7,6,5,3][t]+(y<7?.8:0);
 if(y==0||y==15)v=2;
 if(y==1||y==13)v=6;
 if(y==2||y==14)v=9;
 if(y==3||y==12)v=4;
 b.set(x,y,choose(gold,v));
 }
 return b;
}
const heads=face(64),tails=face(64,true),rim=side(),mark=face(32,false,true);
const ahead=surface(64),behind=surface(64);
for(let y=0;y<64;y++)for(let x=0;x<64;x++)if(hypot(x-31.5,y-31.5)<32){ahead.set(x,y,heads.get(x,y));behind.set(x,y,tails.get(x,y))}
const out=(name,b)=>png(root+'textures/'+name+'.png',b);
out('item/mint_heads',heads);out('item/mint_tails',tails);out('item/mint_edge',rim);out('item/lucky_coin',mark);

const leather=paint("211724 381b24 512328 6b2b26 85352a 9f442e b85835 cd6939 df8546 f0a756 ffd276 fff2af");
const brass=paint("46242b 754627 a86227 d38833 f3aa3e fcd161 fff39d fffad8");
// Hand-stamped leather billfold. Soft corners are stair-stepped on the game's native GUI grid.
function box(b,x,y,w,h,t,c){
 for(let j=0;j<h;j++){let i=max(0,t-min(j,h-1-j));b.area(x+i,y+j,x+w-1-i,y+j,c)}
}
function slot(b,x,y,w,h,t,ramp,small=false){
 box(b,x,y,w,h,t,ramp[0]);
 box(b,x+1,y+1,w-2,h-2,max(0,t-1),ramp[2]);
 box(b,x+1,y+1,w-3,h-4,max(0,t-1),ramp[small?5:6]);
 box(b,x+2,y+2,w-5,h-6,max(0,t-2),ramp[small?6:9]);
 if(small)return;
 for(let j=3;j<h-4;j++)for(let i=3;i<w-3;i++){
    let d=min(i,j,w-1-i,h-1-j);
    if(d==3&&t>=6&&(i==3||i==w-4)&&(j==3||j==h-4))continue;
    let grain=((noise(i+2,j+3)%117)/117-.5)*.8;
    let tone=5.7-1.42*(j/h)-.87*(i/w)+grain+max(0,1-abs(.42-j/h)*5)*.5;
    b.set(x+i,y+j,choose(ramp,tone+(d<5?1:0)));
 }
}
function saddlestitch(b,x,y,w,h){
 function sew(a,v,dx,dy){b.plot(a,v+1,a+dx,v+1+dy,leather[2]);b.plot(a,v,a+dx,v+dy,leather[9]);}
 for(let i=0;i<w-5;i+=5){sew(x+3+i,y,2,0);sew(x+3+i,y+h,2,0);}
 for(let j=3;j<h-2;j+=5){sew(x,y+j,0,2);sew(x+w,y+j,0,2);}
}
function moneybag(grade){
 let b=surface(104,80);
 // Back panel and gussets, with individual dark seams.
 slot(b,6,20,89,55,6,leather);
 box(b,11,24,80,40,4,leather[0]);
 box(b,13,26,76,15,3,leather[2]);
 b.plot(14,26,86,26,leather[4]);
 if(grade>=4){b.stamp(behind,4,13,29,29);b.stamp(ahead,54,10,26,26);b.stamp(behind,69,14,30,30);}
 if(grade>=3){b.stamp(behind,16,6,32,32);b.stamp(ahead,61,9,29,29);}
 if(grade>=1)b.stamp(ahead,grade==1?34:33,grade>2?1:8,36,36);
 if(grade>=2)b.stamp(behind,57,15,30,30);
 if(grade>=4){b.stamp(mark,21,17,28,28);b.stamp(mark,76,20,21,21);}
 if(grade==0){
   b.plot(11,29,89,29,leather[1]);b.plot(10,30,90,30,leather[5]);
 }
 box(b,3,33,90,45,6,leather[0]);
 slot(b,3,31,90,46,6,leather);
 b.plot(7,33,87,33,leather[10]);b.plot(9,72,86,72,leather[3]);
 saddlestitch(b,9,37,77,32);
 // Tooled winter motif on the front, framed by tiny brass lozenges.
 for(let y=-13;y<=13;y++)for(let x=-22;x<=22;x++){
   let d=hypot(x,y);
   if(abs(d-12.4)<.46)b.set(x+38,y+53,y<0?leather[4]:leather[7]);
   let wing=abs(x);
   if(abs(y)<.5&&wing>=14&&wing<21)b.set(x+38,y+53,leather[8]);
   if(abs(y)+abs(20-wing)<=1)b.set(x+38,y+53,brass[5]);
   if(flake(1.84*x,1.84*y,true)<-0.65){
     b.set(x+38,y+54,leather[2]);b.set(x+38,y+53,leather[9]);
   }
 }
 box(b,36,51,5,5,2,brass[1]);box(b,37,52,3,3,1,brass[6]);
 box(b,65,41,33,27,5,leather[1]);slot(b,65,39,35,27,5,leather);
 box(b,68,42,29,19,3,leather[2]);box(b,69,43,27,17,3,teal[6]);
 box(b,70,44,26,16,3,teal[3]);box(b,71,45,24,14,2,teal[2]);
 b.stamp(mark,69,42,20,20);
 b.area(91,49,92,55,brass[1]);b.area(91,49,92,53,brass[5]);
 return b
}
function billfold(grade){
 let b=surface(32);
 box(b,2,7,26,23,2,leather[0]);
 box(b,3,8,24,20,1,leather[6]);
 b.area(4,9,25,11,leather[1]);
 if(grade>=4)b.stamp(behind,18,3,13,13);
 if(grade>=3)b.stamp(behind,2,4,12,12);
 if(grade>=2)b.stamp(behind,13,3,13,13);
 if(grade>=1)b.stamp(mark,grade==1?9:5,grade>=3?1:3,14,14);
 if(grade>=3)b.stamp(mark,12,4,12,12);
 box(b,1,11,28,20,3,leather[0]);
 box(b,2,12,26,18,2,leather[3]);
 box(b,2,12,26,16,2,leather[6]);
 box(b,3,12,24,14,1,leather[8]);
 box(b,3,14,24,14,1,leather[5]);
 b.area(4,26,24,27,leather[4]);
 for(let i=4;i<25;i+=3){b.area(i,14,i+1,14,leather[10]);b.area(i,26,i+1,26,leather[9]);}
 for(let y=-4;y<=4;y++)for(let x=-4;x<=4;x++){
   if(abs(x)+abs(y)==4||x==0||y==0)b.set(x+10,y+20,leather[9]);
 }
 b.area(9,19,11,21,brass[3]);b.set(10,20,brass[7]);
 box(b,16,15,16,12,2,leather[0]);box(b,17,16,14,10,1,brass[2]);box(b,17,16,13,9,1,teal[1]);box(b,18,17,12,7,1,teal[4]);
 box(b,18,17,7,7,2,leather[0]);box(b,19,18,5,5,1,brass[4]);box(b,19,18,4,4,1,brass[6]);b.set(20,19,brass[7]);
 return b
}
for(let i=0;i<5;i++){
 out("gui/billfold_"+i,moneybag(i));
 out("item/billfold_"+i,billfold(i));
}
// The same engraved token at counter scale. Arrows always keep a dark keyline.
function arrow(b,x,y,tail,blade,n,metals,flip=false){
 const dot=(i,j,c)=>flip?b.set(b.w-i-1,b.h-j-1,c):b.set(i,j,c);
 const full=tail+blade;
 const inside=(i,j)=>i>=0 && i<full && (i<tail?abs(j)<=n:abs(j)<full-i);
 for(let j=-blade-1;j<=blade+1;j++)for(let i=-1;i<=full;i++){
   let c=0;
   if(inside(i,j)){
     c=j===-n&&i<tail?metals[4]:j<0?metals[3]:j===0?metals[2]:metals[1];
     if(i>=tail&&abs(j)===full-i-1)c=j<=0?metals[4]:metals[1];
     if(i===tail&&j<-n)c=metals[4];
   } else if(inside(i-1,j)||inside(i+1,j)||inside(i,j-1)||inside(i,j+1))c=metals[0];
   if(c)dot(x+i,y+j,c);
 }
}
const spruce=paint("0a1c2a 137174 30b99e 83f5cf e4ffcc");
const honey=paint("321d2d b4592e f59936 ffd269 fff4ae");
const deposit=surface(32);
deposit.stamp(mark,0,0,24,24);
arrow(deposit,12,23,11,8,3,spruce);
out("gui/advance",deposit);
const exchange=surface(32);
arrow(exchange,5,7,17,7,2,honey);
arrow(exchange,5,7,17,7,2,spruce,true);
exchange.stamp(mark,7,7,18,18);
out("gui/trade",exchange);
out("gui/coin",mark);
out("gui/purse",moneybag(3));
out("item/wallet",billfold(2));
