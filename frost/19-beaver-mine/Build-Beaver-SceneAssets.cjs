
const fs=require('node:fs'),path=require('node:path'),z=require('node:zlib');
const source=process.argv[2],base=process.argv[3],asset=(...args)=>path.join(base,...args);
const geo=JSON.parse(fs.readFileSync(path.join(source,'beaver_miner.geo.json'))),g=geo['minecraft:geometry'][0],S=g.description.texture_width;
const sourcePng=fs.readFileSync(path.join(source,'beaver_miner.png')),idat=[];
for(let i=8;i<sourcePng.length;){const n=sourcePng.readUInt32BE(i);if(sourcePng.toString('ascii',i+4,i+8)==='IDAT')idat.push(sourcePng.subarray(i+8,i+8+n));i+=12+n;}
const pixels=z.inflateSync(Buffer.concat(idat)),stride=1+S*4;
if(pixels.length!==stride*S||Array.from({length:S},(_,i)=>pixels[i*stride]).some(Boolean))throw Error('Expect original unfiltered voxel atlas');
const colors={red:[204,34,32],lit:[241,49,42],edge:[155,27,36],tape:[238,213,167],tapeEdge:[196,167,119],fuse:[56,48,53],pants:[117,66,42],pantsLight:[139,79,45],boot:[89,48,34],bootTrim:[155,93,43],bootLight:[111,59,38],sole:[52,36,29]};
const names=['north','south','west','east','up','down'];
const maxUV=Math.max(...g.bones.flatMap(b=>b.cubes.flatMap(q=>Object.values(q.uv).map(u=>u.uv[1]+u.uv_size[1]))));
if(maxUV>=975)throw Error('Original atlas overlaps prop');
let tile=0;
function paint(color){
 const ox=4+(tile++%64)*15,oy=981+Math.floor((tile-1)/64)*14;if(oy+11>=S)throw Error('Extra atlas overflow');
 const v=colors[color];
 for(let y=-1;y<11;y++)for(let x=-1;x<11;x++){
  const i=(oy+y)*stride+1+(ox+x)*4,d=((x>>1)+(y>>1))%5*2-4;
  for(let k=0;k<3;k++)pixels[i+k]=Math.max(0,Math.min(255,v[k]+d));
  pixels[i+3]=255;
 }
 return {uv:[ox,oy],uv_size:[10,10]};
}
const uv=Object.fromEntries(Object.keys(colors).map(color=>[color,Object.fromEntries(names.map(n=>[n,paint(color)]))]));
function box(x,y,z,w,h,d,m){return {origin:[x,y,z],size:[w,h,d],uv:uv[m]};}
const q=[box(-2.2,0,-1.7,2.1,5,2.08,'red'),box(.08,0,-1.72,2.12,4.76,2.12,'lit'),box(-1.08,-.02,.37,2.16,5.75,2.10,'edge'),
 box(-2.36,1.08,-1.89,4.72,.66,2.58,'tape'),box(-2.36,3.37,-1.89,4.72,.67,2.58,'tape'),
 box(-1.26,1.05,.60,2.55,.73,2.07,'tapeEdge'),box(-1.26,3.33,.60,2.55,.72,2.07,'tapeEdge'),
 box(-.32,5.61,1.34,.66,.85,.66,'fuse'),box(.18,6.17,1.30,.71,.46,.64,'fuse')];
const originalCart=g.bones.find(b=>b.name==='minecart');if(!originalCart)throw Error('Cart bone missing');
g.bones=g.bones.filter(b=>b.name!=='minecart');
const slots=g.bones.find(b=>b.name==='legs'), legs=slots.cubes;slots.cubes=[];
for(const [i,name] of ['leg_l','leg_r'].entries()){const side=i===0?-1:1;g.bones.push({name,parent:'legs',pivot:[side*5,12,-5.7],cubes:legs.filter(c=>Math.sign(c.origin[0]+c.size[0]/2)===side)});}
const offset=(c,v)=>({...c,origin:c.origin.map((x,i)=>x+v[i])});
g.bones.push({name:'held_charge',parent:'map_arm',pivot:[-13.25,24.45,-11.60],cubes:q.map(c=>offset(c,[-13.65,23.1,-11.3]))});
function saveGeo(file,stem,bones){
 const obj={'format_version':geo.format_version,'minecraft:geometry':[{description:{...g.description,identifier:'geometry.'+stem},bones}]};
 fs.writeFileSync(asset('geo','entity',file+'.geo.json'),JSON.stringify(obj,null,2)+'\n');
}

for(const [i,s] of [[0,-1],[1,1]]){
 const x=s*4.4,h='stand_hip_'+i,n='stand_shin_'+i;
 g.bones.push({name:h,parent:'root',pivot:[x,12,-.9],cubes:[
  box(x-3.13,6.45,-4.40,6.26,6.84,7.05,'pants'),
  box(x-2.94,7.50,-4.66,5.88,4.36,1.56,'pantsLight')
 ]});
 g.bones.push({name:n,parent:h,pivot:[x,7.3,-1.7],cubes:[
  box(x-2.71,2.50,-3.75,5.42,5.15,5.13,'boot'),
  box(x-2.96,5.90,-4.00,5.92,1.23,5.62,'bootTrim'),
  box(x-2.97,.78,-6.12,5.94,3.10,7.30,'bootLight'),
  box(x-3.07,.15,-6.30,6.14,.91,7.55,'sole')
 ]});
}

saveGeo('beaver_miner','beaver_miner',g.bones);
const root={name:'root',pivot:[0,0,0],cubes:[]};
saveGeo('beaver_cart','beaver_cart',[root,originalCart]);
saveGeo('beaver_charge','beaver_charge',[{...root,cubes:q}]);
const buf=Buffer.alloc(13);buf.writeUInt32BE(S,0);buf.writeUInt32BE(S,4);buf[8]=8;buf[9]=6;
function chunk(type,b){const t=Buffer.from(type),h=Buffer.alloc(4),c=Buffer.alloc(4);h.writeUInt32BE(b.length);c.writeUInt32BE(z.crc32(Buffer.concat([t,b])));return Buffer.concat([h,t,b,c]);}
fs.writeFileSync(asset('textures','entity','beaver_miner.png'),Buffer.concat([sourcePng.subarray(0,8),chunk('IHDR',buf),chunk('IDAT',z.deflateSync(pixels,{level:9})),chunk('IEND',Buffer.alloc(0))]));
const an=JSON.parse(fs.readFileSync(path.join(source,'beaver_miner.animation.json'))),a=an.animations;
const vm=(...x)=>x;
const vec=(lo,hi,end)=>({'0.00':lo,[end.toFixed(2)]:hi});
const nm=n=>'animation.beaver_miner.'+n;
const add=(n,len,loop,bones)=>{for(const b of Object.keys(bones))if(!g.bones.some(v=>v.name===b))throw Error('Unknown bone '+b);a[nm(n)]={loop,animation_length:len,bones};};
const st=[-38,0,0], zero=[0,0,0];
const pose=(l,r,front=0,arm=-15)=>({leg_l:{rotation:l},leg_r:{rotation:r},chest:{rotation:[front,0,0],position:[0,1.2,0]},map_arm:{rotation:[arm,0,-8]},cart_arm:{rotation:[-12,0,10]}});
add('rise',.9,false,{leg_l:{rotation:vec(zero,st,.9)},leg_r:{rotation:vec(zero,st,.9)},chest:{position:vec(zero,[0,1.2,0],.9),rotation:{'0.00':zero,'0.34':[15,0,0],'0.90':zero}},cart_arm:{rotation:{'0':[0,0,0],'0.32':[12,0,-14],'0.9':[-12,0,10]}}});
function walking(n,len,amp,front,carrying){
 const rot=(m)=>({'0.00':[-38+amp*m,0,0],[(len/2).toFixed(2)]:[-38-amp*m,0,0],[len.toFixed(2)]:[-38+amp*m,0,0]});
 const b=pose(st,st,front);
 b.leg_l.rotation=rot(1);b.leg_r.rotation=rot(-1);
 b.chest.position={'0.00':[0,1.10,0],[(len/4).toFixed(2)]:[0,1.52,0],[(len/2).toFixed(2)]:[0,1.10,0],[(len*.75).toFixed(2)]:[0,1.52,0],[len.toFixed(2)]:[0,1.10,0]};
 b.cart_arm.rotation={'0.00':[carrying?-21:-25,0,9],[(len/2).toFixed(2)]:[carrying?-16:15,0,9],[len.toFixed(2)]:[carrying?-21:-25,0,9]};
 if(!carrying)b.map_arm.rotation={'0.00':[15,0,-12],[(len/2).toFixed(2)]:[-26,0,-9],[len.toFixed(2)]:[15,0,-12]};
 add(n,len,true,b);
}
walking('walk',.72,22,4,false);walking('carry_walk',.76,18,5,true);walking('run',.50,32,14,false);
add('grab',.8,false,{...pose(st,st,15),map_arm:{rotation:{'0':[9,0,-11],'0.36':[34,-10,-14],'0.8':[-14,0,-8]}}});
add('carry',.4,false,pose(st,st,4));
add('place',.75,false,{...pose(st,st,24,-15),map_arm:{rotation:{'0':[-13,0,-8],'0.55':[34,-8,-14],'0.75':[42,-8,-16]}}});
add('spark',.48,false,{...pose(st,st,14,26),head:{rotation:{'0':[9,0,0],'0.48':[3,0,-3]}}});
add('duck',.92,false,{...pose([-51,0,4],[-49,0,-4],27),head:{rotation:{'0':[21,0,3],'0.45':[27,0,-3],'0.92':[22,0,0]}},map_arm:{rotation:[-32,0,-38]},cart_arm:{rotation:[-26,0,34]}});
add('sit',.9,false,{leg_l:{rotation:vec(st,zero,.9)},leg_r:{rotation:vec(st,zero,.9)},chest:{position:vec([0,1.2,0],zero,.9),rotation:{'0':zero,'0.36':[11,0,0],'0.9':zero}}});

const frames=v=>Object.fromEntries(v.map(([t,value])=>[t.toFixed(3),value]));
function rotate(array,r){
 let [x,y,z]=array,[a,b,c]=r.map(k=>k*Math.PI/180);
 [y,z]=[y*Math.cos(a)-z*Math.sin(a),y*Math.sin(a)+z*Math.cos(a)];
 [x,z]=[x*Math.cos(b)+z*Math.sin(b),-x*Math.sin(b)+z*Math.cos(b)];
 [x,y]=[x*Math.cos(c)-y*Math.sin(c),x*Math.sin(c)+y*Math.cos(c)];
 return [x,y,z];
}
const legBones=['leg_l','leg_r'].map(n=>g.bones.find(b=>b.name===n));
function sole(b,theta){
 let low=Infinity;
 for(const cube of b.cubes)for(const x of [0,1])for(const y of [0,1])for(const z of [0,1]){
  const p=cube.origin.map((x,i)=>x+cube.size[i]*[0,0,0][i]),h=[x,y,z];
  const corner=p.map((v,i)=>v+h[i]*cube.size[i]);
  const pivot=cube.pivot||cube.origin;
  const local=rotate(corner.map((v,i)=>v-pivot[i]),cube.rotation||[0,0,0]).map((v,i)=>v+pivot[i]-b.pivot[i]);
  const result=rotate(local,[-theta,0,0])[1]+b.pivot[1];
  low=Math.min(low,result);
 }
 return low;
}
const stance=39;
function step(clip,len,amp,lift){
 for(const [i,b] of legBones.entries()){
  const paths=Array.from({length:9},(_,k)=>{
   const x=(k/8+i*.5)%1,theta=stance+amp*Math.cos(x*2*Math.PI);
   const swing=x<.5?Math.sin(x*2*Math.PI)*lift:0;
   return [k*len/8,theta, .24+swing-sole(b,theta)];
  });
  const n=a[nm(clip)].bones[b.name];
  n.rotation=frames(paths.map(([t,ang])=>[t,[ang,0,0]]));
  n.position=frames(paths.map(([t,ang,y])=>[t,[0,Math.round(y*100)/100,0]]));
 }
}
step('walk',.72,22,2.4);step('carry_walk',.76,18,1.9);step('run',.50,30,3.8);
for(const b of legBones){
 const end=[0,.24-sole(b,stance),0];
 for(const name of ['grab','carry','place','spark','duck']){const bone=a[nm(name)].bones[b.name];bone.rotation=[stance,0,0];bone.position=end;}
 const rise=a[nm('rise')].bones[b.name];
 rise.rotation=vec(zero,[stance,0,0],.9);rise.position=vec(zero,end,.9);
 const sit=a[nm('sit')].bones[b.name];
 sit.rotation=vec([stance,0,0],zero,.9);sit.position=vec(end,zero,.9);
}


const contact=(hip,shin,th,knee)=>{
 let low=Infinity;const p=hip.pivot,q=shin.pivot;
 for(const cube of shin.cubes)for(const x of [0,1])for(const y of [0,1])for(const z of [0,1]){
  const h=[x,y,z],c=cube.origin.map((v,i)=>v+h[i]*cube.size[i]-q[i]);
  const f=rotate(c,[-knee,0,0]).map((v,i)=>v+q[i]-p[i]);
  low=Math.min(low,rotate(f,[-th,0,0])[1]+p[1]);
 }
 return .20-low;
};
for(const name of ['walk','carry_walk','run','grab','carry','place','spark','duck']){
 const b=a[nm(name)].bones,len=a[nm(name)].animation_length,moving=/walk|run/.test(name);
 const amp=name==='run'?24:name==='carry_walk'?14:17;
 b.chest.position=moving?frames([[0,[0,1.03,0]],[len/4,[0,1.43,0]],[len/2,[0,1.03,0]],[len*.75,[0,1.43,0]],[len,[0,1.03,0]]]):[0,1.05,0];
 b.chest.rotation=[name==='duck'?23:name==='place'?17:name==='grab'?10:name==='run'?7:0,0,0];
 for(let i=0;i<2;i++){
  const h=g.bones.find(t=>t.name==='stand_hip_'+i),s=g.bones.find(t=>t.name==='stand_shin_'+i);
  if(!moving){
   const th=name==='duck'?14:0,knee=name==='duck'?19:0;
   b[h.name]={rotation:[th,0,0],position:[0,contact(h,s,th,knee),0]};b[s.name]={rotation:[knee,0,0]};
   continue;
  }
  const gait=Array.from({length:13},(_,j)=>{
   const w=(j/12+i*.5)%1, wave=Math.cos(w*Math.PI*2);
   const swing=w<.5?Math.sin(w*Math.PI*2):0;
   const th=amp*wave,knee=swing*(name==='run'?29:19);
   const v=contact(h,s,th,knee)+swing*(name==='run'?2.55:1.75);
   return [j*len/12,th,knee,Math.round(v*100)/100];
  });
  const pack=(column)=>frames(gait.map(v=>[v[0],column===3?[0,v[column],0]:[v[column],0,0]]));
  b[h.name]={rotation:pack(1),position:pack(3)};b[s.name]={rotation:pack(2)};
 }
}

fs.writeFileSync(asset('animations','entity','beaver_miner.animation.json'),JSON.stringify(an,null,2)+'\n');
console.log(JSON.stringify({cubes:g.bones.reduce((s,b)=>s+b.cubes.length,0),cart:originalCart.cubes.length,prop:q.length,clips:Object.keys(a).length}));
