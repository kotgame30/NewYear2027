const fs=require("fs"),sharp=require("sharp");
for(const [id,n] of [["dagger",8],["short_sword",12]]){
 const p=Buffer.alloc(32*32*4), art=new Map();
 function put(x,y,c){if(x>=0&&y>=0&&x<32&&y<32)art.set(x+32*y,c)}
 function band(d,w,colors){for(let z=-w;z<=w;z++){let x=d+Math.floor(z/2),y=31-d-Math.floor(-z/2);put(x,y,colors[Math.floor((z+w)*colors.length/(2*w+1))]);}}
 for(let d=3;d<10;d++)band(d,2,[0x412039,d%2?0xb55950:0x703148,0x281a39]);
 let brass=[0x874325,0xf5a333,0xffefa0,0xc07736,0x6a362d];
 band(3,3,brass);band(4,3,brass);
 for(let d=10;d<=10+n*1.5;d++){
 let t=d-10,w=Math.min(n==8?3:4,Math.ceil((n*1.5-t)*.6));
 band(d,w,t==n*1.5?[0xffffff]:[0xe9fcff,0xa3ceef,0x6593b9,0x383458,0x98b3dc,0xfefbff]);
 }
 for(let z=-7;z<=7;z++)for(let d=9;d<11;d++){
 let u=d+(Math.abs(z)>=5?(n==8?1:-1):0);put(u+Math.floor(z/2),31-u-Math.floor(-z/2),brass[d==10?2:4]);}
 band(10,3,brass);band(10,1,[0xb988ff,0xffd5ff,0x642bc9]);band(11,1,[0x6837ab]);
 function set(i,c){if(i>=0&&i<1024)p.writeUInt32BE(c*256+255,i*4)}
 for(let i of art.keys())for(let j of [-32,32,1,-1])set(i+j,0x171226);
 for(let [i,c] of art)set(i,c);
 const out="res/assets/frosteye/",data="res/data/frosteye/weapon_attributes/";
 for(let dir of [out+"models/item/",out+"textures/item/",data])fs.mkdirSync(dir,{recursive:true});
 fs.writeFileSync(out+"models/item/"+id+".json",JSON.stringify({parent:"minecraft:item/handheld",textures:{layer0:"frosteye:item/"+id}}));
 fs.writeFileSync(data+id+".json",JSON.stringify({parent:"bettercombat:"+(n==8?"dagger":"sword")}));
 sharp(p,{raw:{width:32,height:32,channels:4}}).png().toFile(out+"textures/item/"+id+".png");
}
