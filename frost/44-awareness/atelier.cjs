const sharp=require("sharp"),W=308,H=220,b=Buffer.alloc(W*H*3)
let seed=79;function rand(){seed=(seed*16807)%2147483647;return seed/2147483647}
function rect(x,y,w,h,c,a=1){
 for(let j=Math.max(0,y|0);j<Math.min(H,(y+h)|0);j++)for(let i=Math.max(0,x|0);i<Math.min(W,(x+w)|0);i++)for(let k=0;k<3;k++){
 let q=3*(j*W+i)+k;b[q]=Math.round(b[q]*(1-a)+((c>>(16-8*k))&255)*a)}
}
function glow(x,y,r,c,a){for(let j=-r;j<=r;j++)for(let i=-r;i<=r;i++)rect(x+i,y+j,1,1,c,a*Math.max(0,1-Math.hypot(i,j)/r)**2)}
const black=0x110e19,br=0x663724,wood=0xa96032,gold=0xd1974b,light=0xffdb85
function edge(x,y,w,h,c,d){rect(x,y,w,h,c);rect(x+1,y+1,w-2,h-2,d)}
function ledge(x,y,w){rect(x,y,w,6,black);rect(x,y,w,1,gold);rect(x+1,y+1,w-2,2,br);rect(x+1,y+1,w-2,1,wood);for(let i=0;i<w/6;i++)rect(x+rand()*(w-5),y+2,4,1,0x331523,.6)}
function beam(x,y,h){edge(x,y,7,h,black,br);rect(x+1,y,1,h,wood);for(let j=0;j<h;j+=21){rect(x,y+j,7,3,black);rect(x+1,y+j,5,1,gold)}}
function bolt(x,y){rect(x-2,y-1,5,3,br);rect(x-1,y-2,3,5,gold);rect(x,y-1,1,2,light)}
function jar(x,y,w,h,c){let m=x+(w>>1);edge(m-3,y-h-5,6,6,black,0x567485);rect(m-2,y-h-6,4,3,wood);edge(x,y-h,w,h,black,0x536479);rect(x+1,y-h+1,w-2,h-3,0x172039);rect(x+1,y-h+3,w-2,h-4,c);rect(x+2,y-h+2,1,h-5,0xe5ffff,.65);rect(x+2,y-h+3,w-4,1,0xffffbf,.46)}
function candle(x,y,h){rect(x,y-h,5,h,0xc58244);rect(x+1,y-h,3,h,0xffdb92);rect(x+2,y-h-6,1,6,0xffb514);rect(x+1,y-h-4,3,3,0xffffad);glow(x+2,y-h-3,23,0xff881a,.83);rect(x+2,y-h-4,1,3,0xfffee1)}
edge(0,0,W,H,black,br);edge(2,2,304,216,gold,black);edge(5,5,298,210,wood,0x172237)
for(let y=7;y<213;y++)rect(7,y,112,1,0x070c1e,y/300)
for(let y of [65,91,130,169])ledge(8,y,112)
for(let x of [6,116,296])beam(x,5,210)
edge(126,6,170,208,gold,0x1c2438)
edge(128,126,166,86,br,0xefd09a)
for(let i=0;i<14;i++){rect(129+i,127,1,84,wood,.18-i*.012);rect(292-i,127,1,84,wood,.18-i*.012)}
for(let i=0;i<900;i++)rect(130+rand()*161,128+rand()*81,1,1,rand()<.5?wood:light,.06)
rect(129,31,164,92,0x191320)
for(let y=31;y<107;y++)rect(162,y,102,1,0x205d92,(y-31)/76)
for(let i=0;i<96;i++){
 let x=i+165,y=48+9*Math.sin(i*.065);
 for(let j=0;j<20;j++)rect(x,y-j,1,2,0x20ffd6,(1-j/20)*(.1+rand()*.32))
 if(rand()<.4)rect(x,33+rand()*31,1,1,0xfff8d4)
 for(let m=0;m<2;m++){let h=72+11*m+7*Math.sin(i*.1+m)+4*Math.cos(i*.29)+rand()*3;rect(x,h,1,106-h,m?0x1a3351:0x5076a1);rect(x,h,1,2,0x97c6dc)}
}
for(let x=165;x<260;x+=5){
 let y=71+rand()*21;for(let i=0;i<106-y;i++){let w=Math.floor(i*.25)%6;rect(x-w,y+i,2*w+1,1,0x0b1a2e)}}
for(let x of [173,190,240,257]){rect(x,31,3,78,black);rect(x,31,1,78,0x73443c)}
for(let x of [129,260]){
 for(let y of [58,82,106]){ledge(x,y,33);for(let i=0;i<3;i++){let u=x+2+i*10;if(rand()<.55)jar(u,y,8,9+rand()*6,[0x54897e,0x95424b,0x3e5582][i]);else for(let j=0;j<2;j++){let h=11+rand()*8;edge(u+5*j,y-h,5,h,black,[0x70412c,0x3c5961,0x72374d][i]);rect(u+1+5*j,y-h+3,3,1,gold)}}}}
ledge(128,28,166);ledge(128,105,166);rect(128,109,166,16,0x482524)
for(let i=0;i<110;i++)rect(128+rand()*150,109+rand()*15,14,1,rand()<.5?0x1b1115:0xb25729,.44)
for(let x of [178,250]){beam(x,58,56);bolt(x+3,64);bolt(x+3,94);edge(x-4,110,15,5,black,gold)}
for(let x of [181,222])ledge(x,62,32)
jar(140,116,17,17,0x1c9380);jar(153,119,12,11,0xa04d79);jar(268,117,15,16,0x69489b)
candle(165,113,19);candle(171,116,11);candle(260,114,15)
glow(216,104,43,0xff8810,.85)
edge(186,106,61,11,black,br);edge(191,108,51,7,wood,black);for(let i=0;i<10;i++)rect(193+i*5,109,2,5,0xffac23)
ledge(183,116,67);ledge(128,123,166)
for(let x of [4,303])for(let y of [4,215]){let dx=x==4?1:-1,dy=y==4?1:-1;for(let n=0;n<11;n++){rect(x+dx*n,y,1,1,light);rect(x,y+dy*n,1,1,light)}bolt(x+dx*3,y+dy*3)}
sharp(b,{raw:{width:W,height:H,channels:3}}).png().toFile(__dirname+'/res/assets/frosteye/textures/atelier.png')
