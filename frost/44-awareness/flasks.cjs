const fs=require('fs'),s=require('sharp'),dir=__dirname+'/res/assets/frosteye/'
for(let p of ['textures/item','models/item'])fs.mkdirSync(dir+p,{recursive:true});
const palette=['ff832e','ff3c23','3a82ff','fa447c','ac59fa','86addc','35ffcf','a6e62c','b4fc17','5bdafa','ffcc27','af5af5','ffce2c','ff4b11','53e42b','ff3889']
const marks=[
['00100','01110','11011','11111','01110'],['00111','01110','11111','00110','01100'],['00100','01110','11111','01110','00100'],['00100','00100','11111','00100','00100'],['01110','11111','10101','11111','10101'],['11111','11111','11111','01110','00100'],['00100','01110','11011','01110','00100'],['01010','00100','01110','10101','00100'],
['01110','11111','10101','01110','01010'],['10101','01110','11111','01110','10101'],['01010','01010','11111','01010','01010'],['11011','01010','00100','01010','11011'],
['0001000','0011100','0011100','0111110','0110110','0011100','1100011'],['0001000','0011000','0011101','1011111','1110111','1100011','0110110'],['0111110','1111111','1111111','1001001','1111111','0111110','0101010'],['0011100','0011100','1111111','1111111','1111111','0011100','0011100']]
;(async()=>{let grid=[]
for(let i=0;i<16;i++){
 const v=Buffer.alloc(4096),name='elixir_'+i,bomb=i>=12,oil=i>=8&&!bomb,raw={width:32,height:32,channels:4};
 const dot=(x,y,c)=>{if(x>=0&&y>=0&&x<32&&y<32)v.writeUInt32BE(c*256+255,(x+32*y)*4)}
 const tint=(a,b=0)=>palette[i].match(/../g).reduce((n,k)=>n*256+Math.min(255,Math.round(a*parseInt(k,16)+b)),0);
 const outline=0x100e23,metal=[0x72412e,0xffdc89,0xe29b43,0x98502a,0xffc15b],steel=[0x443852,0xecfaff,0x90b2d8,0x506098,0xb6dbeb],alloy=i==9||i==12||i==15||i==5?steel:metal;
 function band(y,w,mat){for(let x=0;x<w*2;x++)dot(16-w+x,y,x==0||x==w*2-1?outline:mat[x<3?0:x<6?1:x<w+1?2:x<2*w-3?3:4])}
 for(let y=1;y<=30;y++){
  let h=bomb?9:11,w=y<h?5:bomb?Math.min(14,9+y-h,37-y):oil?Math.min(10,6+(y-h)*2,38-y):Math.min(13,6+(y-h)*2,Math.floor(Math.sqrt(Math.max(0,164-(y-20)**2))))
  for(let x=-w;x<w;x++){
   let edge=Math.min(w+x,w-1-x)
   let c=edge==0||y==30?outline:edge==1?x<0?0xc6f7ff:0x7886aa:edge==2?0x213058:y<=h+1?0x66789c:y==h+2?tint(1,105):y>=28?tint(.36):tint(.52+.55*Math.max(0,1-Math.abs(x+4)/12)+.14*Math.sin(y*.6),y<18?8:0)
   if(edge==3&&x<0&&y>h+2&&y<h+9)c=0xfaffff
   if(edge==4&&x<0&&y==h+3)c=0xffffff
   if(edge==3&&x>0&&y>21&&y<26)c=tint(1,90)
   dot(x+16,y,c)
  }
 }
 for(let y=1;y<=4;y++)band(y,bomb?7:5,y==1?Array(5).fill(outline):[0x824227,0xffcb77,0xc57844,0x70412b,0xa55731])
 band(5,bomb?10:7,Array(5).fill(outline));band(6,bomb?10:7,alloy);band(7,bomb?10:7,alloy.map((a,j)=>alloy[j==1?2:0]));band(8,bomb?10:7,Array(5).fill(outline))
 if(!bomb){band(10,6,alloy);band(11,7,Array(5).fill(outline))}
 if(bomb||oil){
  for(let j=0;j<3;j++){band(27+j,bomb?11:10,j==0?Array(5).fill(outline):alloy)}
  if(bomb)for(let y=11;y<=25;y++){let d=Math.min(12,9+y-11,35-y);for(let z of [0,1]){let x=16+(z?d-1:-d);dot(x,y,y%6==0?0xffefb5:alloy[z?3:2]);dot(x+(z?-1:1),y,outline)}}
 }
 let mark=marks[i],scale=bomb||oil?1:1,cy=bomb?18:20;
 for(let pass=0;pass<2;pass++)mark.forEach((row,j)=>[...row].forEach((a,k)=>{if(a=='1'){
 let x=16+k-(row.length>>1),y=cy+j-(row.length>>1);
 if(pass)dot(x,y,bomb&&i!=15?0x21142b:0xfff9d9)
 else for(let u=-1;u<=1;u++)for(let v=-1;v<=1;v++)dot(x+u,y+v,bomb&&i!=15?tint(1,110):tint(.25))
 }}))
 for(let [x,y] of [[6,13],[25,23],[9,17]])if(!oil||x!=6){dot(x,y,0xffffff);dot(x,y+1,0xdefaff)}
 let png=await s(v,{raw}).png().toBuffer()
 fs.writeFileSync(dir+'textures/item/'+name+'.png',png)
 fs.writeFileSync(dir+'models/item/'+name+'.json',JSON.stringify({parent:'minecraft:item/generated',textures:{layer0:'frosteye:item/'+name}}))
 grid.push({input:await s(png).resize(96,96,{kernel:'nearest'}).png().toBuffer(),left:i%8*108+6,top:Math.floor(i/8)*112+6})
}
await s({create:{width:864,height:224,channels:3,background:'#142039'}}).composite(grid).png().toFile(__dirname+'/flasks.png')
})()
