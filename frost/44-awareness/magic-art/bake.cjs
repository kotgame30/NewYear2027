/* node frost/44-awareness/magic-art/bake.cjs. Art compiler only, no JS required at runtime.
 * The stage has more recent authored motions than the static model exports.
 * Bake those exact articulated transforms. No screen captures or particle movies.
 */
const fs=require('fs'),u=__dirname+"/",fx=JSON.parse(fs.readFileSync(u+"Magic-FX-47.json","utf8")),path=require('path'); function open(id){let bin=fs.readFileSync(u+"export47/"+(id=="caster"?"caster/caster47":"models/"+id)+".glb");const len=bin.readUInt32LE(12);let f=JSON.parse(bin.subarray(20,20+len).toString()); f.bin=bin.subarray(28+len);return f;}
const vm=require("vm"),ctx={window:{},console:{warn(){},log(){},error:console.error}};vm.createContext(ctx);for(let file of ['vendor47/three.min.js','models47.js'])vm.runInContext(fs.readFileSync(u+file,'utf8'),ctx); const make=ctx.window.makeModel47, T=ctx.THREE;
const root=u+'../res/assets/frosteye/',out=root+'arcana/';
fs.mkdirSync(out,{recursive:true});
let b,at;
function init(){b=Buffer.allocUnsafe(50*1024*1024);at=0}
function i(a){b.writeInt32BE(a,at);at+=4}
function f(n){if(!Number.isFinite(n))throw Error("Nonfinite pose: "+n);b.writeFloatBE(n,at);at+=4}
function str(s){const buf=Buffer.from(s);b.writeUInt16BE(buf.length,at);at+=2;buf.copy(b,at);at+=buf.length}
function end(id){fs.writeFileSync(out+id.toLowerCase()+'.bin',b.subarray(0,at));return at;}
const clamp=a=>Math.min(1,Math.max(0,a)),smooth=a=>clamp(a)**2*(3-2*clamp(a)),{sin,cos,PI,max,min,exp}=Math,tau=PI*2;
const gamma=c=>Math.round(255*clamp(c<.0031308?c*12.92:1.055*(c**(1/2.4))-.055));
function tint(c,n,scale=1){return (gamma(c[n]*scale)<<16)|(gamma(c[n+1]*scale)<<8)|gamma(c[n+2]*scale)}
function mesh(name,verts,indices){
 str(name);i(verts.length/4);i(indices.length);
 for(let j=0;j<verts.length;j+=4){f(verts[j]);f(verts[j+1]);f(verts[j+2]);i(verts[j+3])}
 for(let k of indices){if(k<0||k>=verts.length/4)throw Error('index');i(k)}
}
function xf(mat,opacity){let a=mat.elements;for(let j of [0,1,2,4,5,6,8,9,10,12,13,14])f(Math.abs(a[j])<1e-8?0:a[j]);f(opacity)}
function pose(id,t,u,mode){
 const blink=Math.exp(-((u-.64)**2)*410),beat=max(0,sin(u*2*PI))**5;
 if(id==='wolf'||id==='bear'){
  const bear=id==='bear',feet={},walk=mode===1?1:0,snap=mode===2?smooth(u/.38)*(1-smooth((u-.46)/.51)):0;
  const coil=mode===2?smooth(u/.18)*(1-smooth((u-.2)/.24)):0;
  const land=mode===2?smooth((u-.46)/.21)*(1-smooth((u-.65)/.35)):0;
  for(let m of [-1,1])for(let rear of [0,1]){
   let z=bear?(rear?5.48:-4.98):(rear?4.7:-3.24),k=(bear?rear?'rear':'front':rear?'hind':'fore')+m;
   const phase=(u+(m>0?0:.5)+(rear?(bear?.68:.5):0))%1;
   let travel=phase-.25-smooth((phase-.5)*2),v=-sin(phase*tau);
   feet[k]=[z+.36*m+travel*(bear?8:11)*walk-(rear?-.6:2.6)*snap,(bear?1.14:.64)+max(0,v)*walk*(bear?1.5:2.18)+(rear?0:bear?6.0+m*.59:1.8)*snap];
  }
  return bear?{feet,alpha:1,lift:snap,brace:coil+land*.6,roar:snap,jolt:land,roll:walk*sin(u*tau),breath:.21*sin(u*tau)+walk*.24*sin(u*tau*2),look:-.2+.22*sin(t*2.7)}:
    {feet,alpha:1,run:walk,bob:.12*sin(t*4.8)+walk*.32*sin(u*tau*2),jaw:.07+.04*sin(t*4.4)+.88*snap,snap,crouch:coil,stretch:snap,land,flight:snap*.65};
 }
 if(id==='guard')return {rise:mode===3?smooth(u/.8):1,block:mode===1?sin(u*PI):0,wind:mode===2?smooth(u/.45)*(1-smooth((u-.46)/.22)):0,slash:mode===2?smooth((u-.43)/.28)*(1-smooth((u-.72)/.28)):0,step:mode===1?.4*sin(u*tau):0,breakup:0};
 if(id==='illusion')return {age:1,left:1,reach:.3+.26*sin(t*3)};
 if(id==='raven'||id==='flock')return {alpha:1,seed:1.75,flare:mode===2?sin(u*PI):0,freq:4*PI,bank:0,fold:0};
 if(id==='wall'||id.startsWith('lord_'))return {age:t};
 if(id==='circle')return {dt:t-.32};
 if(id==='trap')return {age:t,dt:t-1.42,dry:false};
 if(id==='barrier')return {age:t-.37,after:t-1.55,stock:1,broken:false,flash:beat*.48};
 if(id==='spring')return {grow:smooth(t/.46),beat:max(0,sin(t*tau))**5};
 if(id==='recognition')return {open:.98-blink*.84};
 if(id==='guardian'||id==='star'||id==='light'||id==='artifact')return {open:smooth(t/.43),hit:beat*.3};
 if(id==='dawn')return {spread:smooth(t/.65)};
 if(id==='cleanse')return {bloom:smooth(t/.44)};
 if(id==='veil')return {open:smooth(t/.32),lock:beat};
 return 0;
}
const durations={wall:3.38,lord_bridge:2.8,lord_trap:2.8,circle:2.1,trap:2.06,barrier:2.18,spring:3,guardian:2.2};
function model(id){
 const obj=make(id),parts=[];obj.traverse(x=>{if(x.isMesh)parts.push(x)});
 let anim={wolf:[2.05,.42,.53],bear:[2.36,.74,1.1],guard:[2.1,.75,.73,.68],raven:[1,1,.8]}[id]||[durations[id]??2];
 init();i(0x46574d32);i(parts.length);i(anim.length);f(obj.userData.height);f(obj.userData.width);f(obj.userData.depth);
 for(let part of parts){
  const g=part.geometry,colors=g.attributes.color?.array,v=g.attributes.position.array,verts=[];
  for(let j=0;j<v.length;j+=3)verts.push(v[j],v[j+1],v[j+2],colors?tint(colors,j):part.material.color.getHex());
  mesh(part.name,verts,g.index?.array??Array.from({length:v.length/3},(_,k)=>k));
 }
 for(let [mode,duration] of anim.entries()){
  let frames=Math.ceil(duration*30);
  i(frames+1);f(duration);f(0);f(0);
  for(let frame=0;frame<=frames;frame++){
   let u=frame/frames,t=duration*u;
   obj.userData.pose(t,pose(id,t,u,mode));obj.updateMatrixWorld(true);
   for(let part of parts){
    let alpha=part.material.opacity;
    for(let n=part;n;n=n.parent)if(!n.visible){alpha=0;break}
    xf(part.matrixWorld,alpha);
   }
  }
 }
 return end(id);
}
let models=[...make.ids,'lord_bridge','lord_trap','shadeLink','blade_sun'];
let bytes=0;
for(let id of models)try{bytes+=model(id)}catch(e){console.error(id);throw e}
console.log(models.length,'world assets',bytes);

// The hand export uses rigid skinning (a single bone per face). Keep bone pivots, camera sockets,
// interpolable keyframes and the author's palette. Exclude inactive costume variants before batching.
function hands(){
 const gl=open("caster"),markers=JSON.parse(fs.readFileSync(u+"export47/caster/markers.json","utf8")).clips;
 function data(k){
  let a=gl.accessors[k],v=gl.bufferViews[a.bufferView],base=(v.byteOffset||0)+(a.byteOffset||0);
  let length=a.count*({VEC2:2,VEC3:3,VEC4:4,SCALAR:1,MAT4:16}[a.type]);
  let t=({5126:Float32Array,5123:Uint16Array,5121:Uint8Array,5125:Uint32Array}[a.componentType]);
  if(!t||v.byteStride&&v.byteStride!==length*t.BYTES_PER_ELEMENT/a.count)throw Error('accessor layout');
  return new t(gl.bin.buffer,gl.bin.byteOffset+base,length);
 }
 let skin=gl.skins[0],ib=data(skin.inverseBindMatrices),parts=skin.joints.map((id,j)=>({
   id,name:gl.nodes[id].name,bind:new T.Matrix4().fromArray(ib,j*16),map:new Map(),verts:[],indices:[]
 }));
 let nodes=gl.nodes.map(n=>{
  const o=new T.Object3D();
  if(n.translation)o.position.fromArray(n.translation);if(n.rotation)o.quaternion.fromArray(n.rotation);if(n.scale)o.scale.fromArray(n.scale);return o;
 });
 gl.nodes.forEach((v,n)=>v.children?.forEach(j=>nodes[n].add(nodes[j])));
 for(let primitive of gl.meshes[0].primitives){
  let {POSITION,NORMAL,COLOR_0,JOINTS_0,WEIGHTS_0}=primitive.attributes;
  let points=data(POSITION),colors=data(COLOR_0),joints=data(JOINTS_0),weights=data(WEIGHTS_0),indices=data(primitive.indices),normals=data(NORMAL);
  for(let j=0;j<indices.length;j++){
   let k=indices[j],p=parts[joints[4*k]],index=p.map.get(k);
   if(weights[4*k]!=1||joints[4*indices[j-j%3]]!=joints[4*k])throw Error('non-rigid hand');
   if(index==null){
    index=p.verts.length/4;p.map.set(k,index);
    let at=new T.Vector3().fromArray(points,k*3).applyMatrix4(p.bind);
    let light=primitive.material===1?1.32:.78+.24*normals[k*3+1]+.1*normals[k*3+2]-.06*normals[k*3];
    p.verts.push(at.x,at.y,at.z,tint(colors,3*k,light));
   }
   p.indices.push(index);
  }
 }
 init();i(0x46574d32);i(parts.length);i(gl.animations.length);f(1);f(1);f(1);
 for(let part of parts)mesh(part.name,part.verts,part.indices);
 for(let [index,anim] of gl.animations.entries()){
  let marker=markers[index];if(anim.name!==marker.id||anim.name!==fx.list[index].id)throw Error("animation order");
  let sam=anim.samplers.map(s=>({t:data(s.input),v:data(s.output)}));
  let duration=marker.events.end,frames=Math.ceil(duration*45);
  i(frames+1);f(duration);f(marker.events.release);f(marker.events.recover);
  for(let frame=0;frame<=frames;frame++){
   let t=duration*frame/frames;
   for(let c of anim.channels){
    let {node,path}=c.target;let {t:times,v}=sam[c.sampler];
    let j=0;while(j<times.length-2&&times[j+1]<t)j++;
    if(times.length===1){
     if(path==="rotation")nodes[node].quaternion.fromArray(v);
     else nodes[node][path==="translation"?"position":"scale"].fromArray(v);
     continue;
    }
    let d=anim.samplers[c.sampler].interpolation==="STEP"?(t>=times[j+1]?1:0):clamp((t-times[j])/(times[j+1]-times[j]));
    if(path==='rotation')nodes[node].quaternion.fromArray(v,j*4).slerp(new T.Quaternion().fromArray(v,j*4+4),d);
    else nodes[node][path==='translation'?'position':'scale'].fromArray(v,j*3).lerp(new T.Vector3().fromArray(v,j*3+3),d);
   }
   nodes[60].updateMatrixWorld(true);
   let cuffs=0,sigils=0;
   for(let p of parts){
    const tr=nodes[p.id].matrixWorld;
    if(!tr.elements.every(Number.isFinite))throw Error("Nonfinite "+p.name);
    let visible=tr.getMaxScaleOnAxis()>.001;
    if(visible&&p.name.includes("wool_cuff"))cuffs++;
    if(visible&&p.name.includes("wrist_sigil"))sigils++;
    xf(visible?tr:empty,visible?1:0);
   }
   if(cuffs!==2||sigils!==2)throw Error(anim.name+" sleeve or sigil selection "+cuffs+" "+sigils);
  }
 }
 return end("caster");
}
const empty=new T.Matrix4().makeScale(0,0,0);
console.log("43 hands",hands());
const files=fs.readdirSync(root+"sounds/arcana").filter(x=>x.endsWith('.ogg')).map(s=>s.slice(0,-4));
const names=fx.list.map(c=>c.id.toLowerCase()),sounds={};
for(const name of files)sounds["arcana."+name]={sounds:["frosteye:arcana/"+name]};
for(const c of fx.list)for(let [t,id] of c.audio)if(!files.includes(id.toLowerCase()))throw Error('missing '+id);
fs.writeFileSync(out+"sounds.json",JSON.stringify(sounds));
fs.writeFileSync(out+"library.json",JSON.stringify({models:models.map(x=>x.toLowerCase()),clips:names,schools:Object.keys(fx.schools),count:files.length}));
