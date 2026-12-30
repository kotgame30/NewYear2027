// Item sprites are separate from the 128px book illustrations. Every texture
// is an authored 32px item atlas entry. Rebuild with node expedition-items.cjs.
const fs=require('node:fs'),sharp=require('sharp');
const home=__dirname+'/res/assets/frosteye/',rows=[],raw={width:32,height:32,channels:4};
const pal=s=>s.split(' ').map(x=>parseInt(x,16));
const ink=0x100e21,shine=0xfff9d6;
const metal=pal("222139 363754 565e7b 8095a8 c2d8e5 f6f9ff"),
 wood=pal("2a1b29 55303a 84442b b0693f d59859 ffce80"),
 sun=pal("542336 823119 a65a1c e38d1f ffca44 fff8ac"),
 cloth=pal("372339 71414a ae7870 d3aa80 f6dca5 fff9e1"),
 red=pal("370f2b 711328 992133 d12e37 ff5c52 ffa661"),
 cold=pal("152248 144572 1787ab 39bfde a4fdff eeffff"),
 jade=pal("092133 0e3c4a 115d59 368567 78b85e ddff92"),
 arc=pal("271843 512b69 7e42a2 ab78c3 e4b9fa ffffff"),
 glass=pal("1a233e 344563 53758b 80abc4 c6e8df eaffff");
let pic;
function px(x,y,c){x=Math.round(x);y=Math.round(y);if(x>=0&&y>=0&&x<32&&y<32)pic[y*32+x]=c;}
function box(x,y,w,h,c){for(let j=y;j<y+h;j++)for(let i=x;i<x+w;i++)px(i,j,c)}
function line(x,y,z,t,c){let n=Math.max(Math.abs(x-z),Math.abs(y-t))||1;for(let i=0;i<=n;i++)px(x+(z-x)*i/n,y+(t-y)*i/n,c)}
function path(c,...q){for(let i=0;i+3<q.length;i+=2)line(q[i],q[i+1],q[i+2],q[i+3],c)}
function plane(c,...a){
 for(let y=0;y<32;y++){
  let xs=[];
  for(let i=0;i<a.length;i+=2){let j=(i+2)%a.length;if((a[i+1]>y)!=(a[j+1]>y))xs.push(a[i]+(a[j]-a[i])*(y-a[i+1])/(a[j+1]-a[i+1]));}
  xs.sort((a,b)=>a-b);
  for(let i=0;i<xs.length;i+=2)line(Math.ceil(xs[i]),y,Math.floor(xs[i+1]),y,c);
 }
 path(c,...a,a[0],a[1]);
}
function oval(x,y,w,h,c){for(let j=-h;j<=h;j++)for(let i=-w;i<=w;i++)if(i*i*h*h+j*j*w*w<=w*w*h*h)px(x+i,y+j,c)}
function cut(x,y,w,h,r,c){for(let j=0;j<h;j++){let i=Math.max(0,r-Math.min(j,h-1-j));box(x+i,y+j,w-2*i,1,c)}}
function glint(x,y,m=shine){px(x,y,0xffffff);for(let z of [-1,1]){px(x+z,y,m);px(x,y+z,m)}}
function frame(x,y,w,h,p){
 cut(x,y,w,h,2,ink);cut(x+1,y+1,w-2,h-2,1,p[1]);cut(x+1,y+1,w-3,h-4,1,p[3]);
 line(x+2,y+1,x+w-4,y+1,p[4]);box(x+1,y+2,1,h-5,p[4]);box(x+w-3,y+3,1,h-5,p[2]);
 px(x+2,y+1,p[5]);px(x+w-3,y+h-3,p[3])
}
function start(){pic=new Array(1024).fill(null)}
function save(name){
 let b=Buffer.alloc(4096);
 for(let y=0;y<32;y++)for(let x=0;x<32;x++){
   let c=pic[y*32+x];
   if(c==null&&[[1,0],[0,1],[-1,0],[0,-1]].some(([i,j])=>x+i>=0&&x+i<32&&pic[(y+j)*32+x+i]!=null))c=ink;
   if(c!=null)b.writeUInt32BE((c*256+255)>>>0,(y*32+x)*4);
 }
 rows.push([name,b]);
}
function stopper(x,y){
 cut(x-4,y-1,9,6,1,ink);cut(x-3,y,7,5,1,wood[2]);box(x-3,y+1,2,3,wood[4]);box(x+2,y+1,2,3,wood[1]);
 line(x-2,y,x+2,y,wood[5]);px(x-1,y+1,wood[3]);px(x,y+3,wood[0]);
 box(x-5,y+4,11,3,ink);for(let i=-4;i<=4;i++)line(x+i,y+4,x+i,y+5,metal[i==-3?5:i<0?4:i==3?3:i==4?1:2]);
}
function jewel(x,y,w,h,P){
 plane(ink,x-w-1,y,x-1,y-h-1,x+1,y-h-1,x+w+1,y,x+1,y+h+1,x-1,y+h+1);
 plane(P[1],x-w,y,x,y-h,x+w,y,x,y+h);
 plane(P[3],x-w,y,x,y-h,x+w,y);
 plane(P[2],x-w,y,x,y+h-1,x+1,y);
 path(P[5],x-w,y,x,y-h,x+1,y-h+1);line(x-w+1,y,x-1,y,P[4]);px(x+w-1,y+1,P[3]);
}
function mix(x,y,P,dot=true){
 frame(x-6,y,13,16,glass);box(x-5,y+2,11,12,glass[0]);cut(x-4,y+1,9,13,2,glass[2]);
 cut(x-4,y+5,9,9,1,P[1]);cut(x-4,y+5,8,7,1,P[3]);
 line(x-3,y+5,x+3,y+5,P[5]);line(x-4,y+7,x-4,y+10,P[4]);line(x+4,y+6,x+4,y+11,P[2]);
 box(x-4,y+2,1,3,glass[5]);px(x-3,y+2,glass[5]);px(x+3,y+3,glass[4]);px(x+2,y+9,P[5]);px(x-2,y+12,P[5]);
 if(dot)jewel(x,y+9,2,3,P)
}
function med(P,green){
 start();frame(9,4,14,9,wood);box(12,7,8,4,ink);box(13,8,6,2,metal[3]);
 frame(3,10,26,17,wood);cut(5,13,22,10,1,wood[2]);
 for(let x of [6,23]){box(x-1,9,5,17,wood[0]);box(x,9,2,15,wood[4]);box(x,15,3,9,wood[1]);box(x,15,1,8,wood[3]);frame(x-1,16,5,6,sun);box(x,18,3,2,wood[1]);px(x+1,19,sun[5])}
 cut(10,9,12,14,1,ink);box(11,10,10,12,cloth[3]);box(11,10,10,10,cloth[5]);box(12,11,8,1,cloth[4]);box(12,21,8,1,cloth[2]);
 if(!green){box(14,12,4,8,P[2]);box(12,14,8,4,P[2]);box(14,12,3,7,P[3]);box(12,14,7,3,P[3]);box(14,12,3,1,P[4]);px(12,14,0xffac79);}
 else{plane(P[1],12,18,13,14,19,12,19,16,16,19);path(P[3],12,17,14,14,18,13);line(12,19,17,14,P[4]);px(18,13,0x84cd59);}
 box(10,24,12,1,wood[1]);px(21,24,wood[4]);glint(4,11,wood[5]);
 save(green?'antidote_kit':'balm_kit');
}
med(red,false);med(jade,true);
// Coiled linen with a loose tongue and stitched edges
start();
for(let j=0;j<14;j++){
 let y=10+j;oval(13,y,9,5,j==13?ink:cloth[1]);if(j==13)continue;
 for(let i=-8;i<=8;i++)px(13+i,y+Math.round(Math.sqrt(1-i*i/90)*4),cloth[i>5?2:i>2?3:i<-6?3:i<-2?5:4]);
}
for(let i=-8;i<=8;i++)for(let y=10;y<=22;y++){
 let v=y-Math.round(Math.sqrt(1-i*i/90)*4);if(v>19)continue;
 px(13+i,y,cloth[i<-5?3:i<=-3?5:i<4?4:3]);
}
for(let j of [16,21])path(j==16?cloth[3]:red[3],4,j-1,7,j+1,11,j+2,17,j+2,20,j+1,22,j-1);
oval(13,10,9,5,cloth[1]);oval(13,9,9,5,cloth[5]);oval(13,9,7,4,cloth[2]);oval(13,9,6,3,cloth[4]);oval(13,9,5,2,cloth[1]);oval(12,9,4,2,cloth[3]);line(11,8,14,8,cloth[5]);
oval(13,10,2,1,wood[0]);plane(ink,14,28,16,18,19,14,25,14,28,16,29,25,24,25);
plane(cloth[4],15,27,17,18,20,15,25,15,27,17,28,24,22,24);
path(cloth[5],15,27,17,19,20,15,24,15);path(cloth[2],24,15,26,19,26,22);
path(red[3],16,24,20,22,27,21);path(red[2],16,25,20,23,27,22);line(20,22,24,22,red[4]);save('linen_wrap');
// Replacement cog, locking pin with brass cross head
start();
for(let k=0;k<8;k++){let a=Math.PI*k/4;let x=Math.round(13+9*Math.cos(a)),y=Math.round(13+9*Math.sin(a));frame(x-2,y-2,5,5,metal);}
oval(13,14,9,9,ink);oval(13,13,9,9,metal[1]);oval(13,12,8,8,metal[4]);oval(13,13,7,7,metal[2]);oval(13,13,6,6,metal[3]);
oval(13,13,5,5,ink);oval(13,13,4,4,sun[3]);oval(13,13,3,3,sun[1]);oval(13,13,2,2,ink);
line(8,7,11,5,shine);glint(15,9);
plane(ink,10,28,23,15,27,19,17,29,10,29);plane(metal[2],12,27,22,17,25,20,17,28,12,28);
for(let i=0;i<5;i++){path(metal[3],12+i*2,27-i*2,16+i*2,28-i*2);path(metal[4],12+i*2,26-i*2,16+i*2,27-i*2);px(12+i*2,26-i*2,0xffffff)}
cut(20,13,9,10,2,ink);cut(21,14,7,8,2,sun[2]);cut(21,14,7,6,1,sun[4]);path(sun[5],21,16,23,14,26,14);line(22,16,26,19,wood[1]);
save('metal_part');
for(let h of [true,false]){
 start();let p=h?sun:cold;mix(16,12,p,false);stopper(16,6);
 path(wood[0],10,14,13,12,22,12,24,16,27,19);path(sun[4],10,13,13,11,22,11,24,15,27,18);
 if(h){
  for(let [x,y] of [[5,22],[10,25],[10,19]]){cut(x-3,y-3,7,7,2,wood[0]);cut(x-2,y-2,5,5,1,sun[4]);box(x-1,y-1,3,3,sun[2]);line(x-1,y-2,x+1,y-2,shine);}
  path(sun[5],17,18,18,18,18,20,20,20);
 }else{
  for(let [x,y] of [[6,24],[9,20],[12,24]]){
   plane(glass[1],x-3,y+2,x-3,y-2,x,y-4,x+3,y-2,x+3,y+3,x,y+4);box(x-2,y-1,5,4,glass[3]);
   box(x-2,y-1,2,4,glass[4]);plane(0xffffff,x-2,y-2,x,y-3,x+2,y-2,x,y-1);px(x+1,y+2,glass[2]);
  }
  glint(6,16,cold[4]);
 }
 jewel(25,18,2,3,p);glint(19,5,h?sun[4]:cold[5]);save(h?'honey_buffer':'sugar_buffer')
}
start();
plane(wood[0],3,23,10,14,16,9,21,16,28,22,23,25,12,26);
for(let [x,y,s] of [[8,21,4],[12,17,3],[15,11,3],[17,17,5],[23,21,4],[14,23,3],[5,26,1],[25,26,1],[27,16,1],[8,11,1]])jewel(x,y,s,s,sun);
glint(19,8,sun[4]);save('amber_sediment');
start();
frame(5,5,21,22,wood);frame(7,7,17,18,sun);box(8,8,15,16,arc[0]);
for(let i=0;i<5;i++){let x=i%2==0?6:23;box(x,8+i*4,2,1,sun[5]);}
jewel(13,17,4,5,arc);jewel(19,16,4,6,glass);glint(18,14);path(sun[5],4,6,6,4,12,4);save('quartz_sample');

start();
// Iron cooking pot. Bail remains legible at the native sixteen-pixel size.
for(let i=0;i<3;i++)path(i==1?metal[4]:ink,5+i,15,5+i,10,10+i,5,20+i,5,25+i,10,25+i,15);
for(let x of [7,20])frame(x,23,5,5,metal);
cut(4,12,24,14,4,metal[0]);cut(5,13,22,12,4,metal[2]);cut(9,13,16,11,3,metal[1]);
path(metal[4],5,16,6,20,8,22,11,23);path(metal[3],8,17,9,20,12,21);box(23,18,1,3,metal[2]);
for(let x of [2,25])frame(x,13,5,5,sun);
for(let i=0;i<=2;i++){oval(16,14-i,11,3,[ink,metal[4],metal[0]][i]);}
oval(16,12,9,2,ink);path(metal[3],8,14,14,15,18,15,24,14);
glint(8,15,metal[4]);save('camp_pot');
start();
// Bowl with steam, a spoon, carrots and chives
for(let x of [8,14]){
 path(glass[2],x+1,12,x-1,9,x+2,6,x+1,4);
 path(glass[4],x+2,12,x,9,x+3,6,x+2,4);
}
cut(9,24,14,4,1,wood[1]);box(11,25,10,2,wood[3]);
for(let y=0;y<11;y++){
 const inset=Math.floor(7*(y/11)**2);
 box(3+inset,16+y,26-2*inset,1,wood[0]);box(4+inset,16+y,24-2*inset,1,wood[2]);box(5+inset,16+y,7-inset,1,wood[3]);
}
path(wood[4],4,19,8,22,15,23,21,23,27,19);path(wood[0],4,20,8,23,14,24,21,24,26,21);
oval(16,16,13,5,wood[4]);oval(16,16,12,4,wood[1]);oval(16,16,11,3,sun[3]);
plane(ink,19,16,25,5,27,4,29,6,22,16);path(wood[4],20,15,26,6,28,5);path(wood[2],21,15,28,6);
for(let [x,y,t] of [[11,15,red],[16,17,red],[20,15,jade],[14,14,jade],[8,17,cloth],[21,17,cloth]]){
 box(x,y,3,2,t[2]);box(x,y,2,1,t[4]);px(x+2,y,t[3]);
}
line(11,20,16,20,cloth[4]);save('camp_soup');
start();
// Folded shelter, leather fastenings and a pair of stakes
for(let d=0;d<2;d++){
 let n=d*3;
 plane(wood[0],2+n,21+n,22+n,5+n,27+n,5+n,27+n,8+n,6+n,25+n);
 line(4+n,21+n,26+n,6+n,wood[4]);line(5+n,22+n,26+n,7+n,wood[2]);
}
for(let i=0;i<=17;i++){
 let x=i+6,y=19-Math.floor(i*.54);
 oval(x,y,5,7,ink);oval(x,y,4,6,cold[1]);box(x-3,y-5,4,3,cold[2]);box(x-3,y-5,2,1,cold[3]);
}
for(let i of [4,13]){
 let x=i+6,y=19-Math.floor(i*.54);
 plane(ink,x-4,y-5,x,y-7,x+4,y-4,x+5,y+5,x+2,y+7,x,y-1);
 plane(wood[3],x-3,y-5,x,y-6,x+3,y-3,x+4,y+5,x+2,y+6,x+1,y-2);
 path(wood[5],x-2,y-5,x,y-5,x+2,y-3);frame(x-1,y-2,6,6,sun);box(x+1,y,2,2,wood[1]);
}
oval(6,19,5,7,ink);oval(6,19,4,6,cold[3]);oval(6,19,3,5,cold[1]);oval(6,19,2,4,cold[2]);oval(6,19,1,2,ink);
line(4,16,5,14,cold[4]);px(6,15,0xffffff);save('field_tent');
start();
// Cut glass lantern
oval(16,6,4,4,metal[2]);oval(16,6,2,2,ink);path(metal[4],13,6,14,4,17,3);
plane(metal[1],5,11,15,7,17,7,27,11,25,24,16,28,7,25);
plane(cold[2],7,12,16,14,25,12,23,23,16,26,9,23);plane(cold[1],7,12,15,14,15,24,10,22);
plane(cold[3],8,13,14,15,14,23,10,22);plane(cold[4],17,15,23,13,21,22,17,24);
plane(0xffffff,16,23,13,18,15,19,16,14,18,19,20,16,19,22);
path(ink,5,12,16,15,27,12);path(metal[5],6,11,16,14,25,11);path(metal[3],7,10,16,7,25,10);
path(cold[4],5,12,7,21,8,22);path(metal[4],7,24,16,27,25,24);line(10,26,16,28,metal[2]);
jewel(16,11,2,3,sun);glint(21,17,cold[4]);save('frozen_lantern');
(async()=>{
 const sheets=[];
 if(rows.length!==12)throw new Error('incomplete expedition inventory');
 for(let i=0;i<rows.length;i++){
    const [name,b]=rows[i];
    const png=await sharp(b,{raw}).png().toBuffer();
    fs.writeFileSync(home+'textures/item/'+name+'.png',png);
    fs.writeFileSync(home+'models/item/'+name+'.json',JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'frosteye:item/'+name}})+'\n');
    sheets.push({left:i%6*142+6,top:Math.floor(i/6)*140+6,input:await sharp(png).resize(128,128,{kernel:'nearest'}).png().toBuffer()})
 }
 if(process.argv[2])await sharp({create:{width:852,height:280,channels:3,background:'#25324c'}}).composite(sheets).png().toFile(process.argv[2]);
})().catch(err=>{console.error(err);process.exit(1)})
