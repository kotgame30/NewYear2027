/* Offline preview. The binary mesh and the PNG atlas are read straight from the release.
 * The motion stream contains the local transform, opacity and tint of each bone at 20 Hz. */
const payloads=new Map(),fetching=new Map();
function archiveModel(model){payloads.set(model.id,model)}
const loadModel=async key=>{
 if(!payloads.has(key)){
   if(!fetching.has(key))fetching.set(key,new Promise((resolve,reject)=>{
    const node=document.createElement('script');
    node.src='models/'+key+'.js';node.onload=resolve;node.onerror=reject;document.head.append(node);
   }));
   await fetching.get(key);
 }
 const record=payloads.get(key);
 if(!record.decoded)record.decoded=(async()=>{
   const inflate=async s=>new Response(new Blob([Uint8Array.from(atob(s),x=>x.charCodeAt(0))]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer();
   let sampler=new Image();sampler.src='data:image/png;base64,'+record.atlas;
   const [mesh,animation]=await Promise.all([inflate(record.rig),inflate(record.poses),sampler.decode()]);
   const view=new DataView(mesh);
   let pos=0;
   function u(){const v=view.getUint16(pos);pos+=2;return v}
   function f(){const v=view.getFloat32(pos);pos+=4;return v}
   if(view.getUint32(pos)!==0x46574d31)throw Error('rig header');pos+=4;
   const count=u(),size=u(),bones=[],verts=[],indices=[];
   const decoder=new TextDecoder();
   for(let b=0;b<count;b++){
    let len=u(),name=decoder.decode(new Uint8Array(mesh,pos,len));pos+=len;
    let parent=view.getInt16(pos);pos+=2;
    let base=Array.from({length:6},f);
    bones.push({name,parent,base});
    let faces=u();
    for(let j=0;j<faces;j++){
     let normal=[view.getInt8(pos)/127,view.getInt8(pos+1)/127,view.getInt8(pos+2)/127];pos+=3;
     let glow=view.getUint8(pos++)/255,alpha=view.getUint8(pos++)/255;
     let x=u(),y=u(),w=u(),h=u(),first=verts.length/11;
     for(let q=0;q<4;q++){
      const s=(x+((q===1||q===2)?w-.08:.08))/size,t=(y+(q>=2?h-.08:.08))/size;
      verts.push(f(),f(),f(),...normal,s,t,b,alpha,glow);
     }
     indices.push(first,first+1,first+2,first,first+2,first+3);
    }
   }
   const frames=new Float32Array(animation);
   if(pos!==mesh.byteLength||frames.length!==record.clips.reduce((a,t)=>a+t[2],0)*bones.length*11)throw Error('wrong asset');
   return {bones,frames,clips:record.clips,vertices:new Float32Array(verts),indices:new Uint16Array(indices),sampler};
 })();
 return record.decoded;
};
function GPUView(canvas){
 const gl=canvas.getContext('webgl2',{alpha:true,antialias:true,premultipliedAlpha:true,preserveDrawingBuffer:true,powerPreference:'low-power'});
 if(!gl)throw Error('WebGL 2');
 const prog=gl.createProgram();
 function shader(type,source){
  let s=gl.createShader(type);
  gl.shaderSource(s,source);gl.compileShader(s);
  if(!gl.getShaderParameter(s,gl.COMPILE_STATUS))throw Error(gl.getShaderInfoLog(s));
  gl.attachShader(prog,s);gl.deleteShader(s);
 }
 const vertex=[
 '#version 300 es','precision highp float;','precision highp sampler2D;',
 'layout(location=0) in vec3 point;',
 'layout(location=1) in vec3 normal;',
 'layout(location=2) in vec2 st;',
 'layout(location=3) in vec3 material;',
 'uniform mat4 view; uniform vec3 camera; uniform sampler2D rig;',
 'out vec2 tex; out vec4 paint;',
 'void main(){',
 ' int id=int(material.x);',
 ' mat4 m=mat4(texelFetch(rig,ivec2(0,id),0),texelFetch(rig,ivec2(1,id),0),texelFetch(rig,ivec2(2,id),0),texelFetch(rig,ivec2(3,id),0));',
 ' vec4 tint=texelFetch(rig,ivec2(4,id),0);',
 ' vec4 p=m*vec4(point,1.0); p.y-=camera.z; p=view*p;',
 ' vec3 n=normalize(mat3(view)*transpose(inverse(mat3(m)))*normal);',
 ' float key=max(0.0,dot(n,normalize(vec3(-.52,.83,.44))));',
 ' float rim=max(0.0,dot(n,normalize(vec3(.84,.72,-.55))));',
 ' float luminance=.74+.38*key+.31*rim+.055*n.z;',
 ' paint=vec4(tint.rgb*mix(luminance,1.21,material.z),tint.a*material.y);tex=st;',
 ' gl_Position=vec4(p.x*camera.x,p.y*camera.y,-p.z*.005,1.0);',
 '}'].join('\n');
 const fragment=['#version 300 es','precision highp float;','in vec2 tex; in vec4 paint; uniform sampler2D atlas; uniform bool glass; out vec4 rgba;',
 'void main(){vec4 c=texture(atlas,tex)*paint; if(c.a<.004||(c.a<.998)!=glass)discard; rgba=vec4(c.rgb*c.a,c.a);}'].join('\n');
 shader(gl.VERTEX_SHADER,vertex);shader(gl.FRAGMENT_SHADER,fragment);
 gl.linkProgram(prog);
 if(!gl.getProgramParameter(prog,gl.LINK_STATUS))throw Error(gl.getProgramInfoLog(prog));
 gl.useProgram(prog);
 let at=n=>gl.getUniformLocation(prog,n);
 const glass=at('glass'),camera=at('camera'),view=at('view');
 const buffer=gl.createBuffer(),ibo=gl.createBuffer();
 gl.bindBuffer(gl.ARRAY_BUFFER,buffer);gl.bindBuffer(gl.ELEMENT_ARRAY_BUFFER,ibo);
 let offset=0;
 for(let [i,n] of [3,3,2,3].entries()){
   gl.vertexAttribPointer(i,n,gl.FLOAT,false,44,offset*4);gl.enableVertexAttribArray(i);offset+=n;
 }
 for(let i=0;i<2;i++){
  gl.activeTexture(gl.TEXTURE0+i);gl.bindTexture(gl.TEXTURE_2D,gl.createTexture());
  for(let tag of [gl.TEXTURE_MAG_FILTER,gl.TEXTURE_MIN_FILTER])gl.texParameteri(gl.TEXTURE_2D,tag,gl.NEAREST);
  for(let tag of [gl.TEXTURE_WRAP_S,gl.TEXTURE_WRAP_T])gl.texParameteri(gl.TEXTURE_2D,tag,gl.CLAMP_TO_EDGE);
 }
 gl.uniform1i(at('atlas'),0);gl.uniform1i(at('rig'),1);
 gl.enable(gl.DEPTH_TEST);gl.depthFunc(gl.LEQUAL);gl.clearColor(0,0,0,0);
 gl.blendFunc(gl.ONE,gl.ONE_MINUS_SRC_ALPHA);
 let model,bones,frames,matrices,loc=new Float32Array(16),v=new Float32Array(16),pitchM=new Float32Array(16),yawM=new Float32Array(16);
 let zoom=1,pitch=6,yaw=0,base,span,wide,hub,clip=0,clock=0,play=true,visible=false,raf=0,last=0;
 const rad=Math.PI/180;
 function matrix(o,x,y,z,rx,ry,rz,a=1,b=1,c=1){
    const ci=Math.cos(rad*rx),si=Math.sin(rad*rx),cj=Math.cos(rad*ry),sj=Math.sin(rad*ry),ck=Math.cos(rad*rz),sk=Math.sin(rad*rz);
    o[0]=a*cj*ck;o[1]=a*cj*sk;o[2]=-a*sj;o[3]=0;
    o[4]=b*(ck*sj*si-sk*ci);o[5]=b*(sk*sj*si+ck*ci);o[6]=b*cj*si;o[7]=0;
    o[8]=c*(ck*sj*ci+sk*si);o[9]=c*(sk*sj*ci-ck*si);o[10]=c*cj*ci;o[11]=0;
    o[12]=x;o[13]=y;o[14]=z;o[15]=1;
 }
 function mul(dst,i,m,k,n){
  for(let j=0;j<16;j+=4){
   for(let r=0;r<4;r++)dst[i+j+r]=m[k+r]*n[j]+m[k+4+r]*n[j+1]+m[k+8+r]*n[j+2]+m[k+12+r]*n[j+3];
  }
 }
 const tmp=new Float32Array(11);
 function draw(){
  if(!model||!visible||!canvas.clientWidth)return;
  const density=Math.min(2,window.devicePixelRatio||1);
  let w=Math.max(1,Math.round(canvas.clientWidth*density)),h=Math.max(1,Math.round(canvas.clientHeight*density));
  if(canvas.width!==w||canvas.height!==h){canvas.width=w;canvas.height=h}
  gl.viewport(0,0,w,h);gl.depthMask(true);gl.clear(gl.COLOR_BUFFER_BIT|gl.DEPTH_BUFFER_BIT);
  const [,start,count]=model.clips[clip],time=(clock*.02)%count,begin=Math.floor(time);
  const frac=time-begin,now=(start+begin)*bones.length*11,next=(start+(begin+1)%count)*bones.length*11;
  for(let i=0;i<bones.length;i++){
    const bone=bones[i],u=bone.base,parent=bone.parent,ii=i*20,pp=parent*20,j=i*11;
    for(let k=0;k<10;k++){
      const x=frames[now+j+k];let d=frames[next+j+k]-x;
      if(k>=6&&k<9)d-=360*Math.round(d/360);
      tmp[k]=x+frac*d;
    }
    const rgb=frames[(frac<.5?now:next)+j+10]|0;
    matrix(loc,u[0]+tmp[0],u[1]+tmp[1],u[2]+tmp[2],u[3]+tmp[6],u[4]+tmp[7],u[5]+tmp[8],
           Math.max(.001,tmp[3]),Math.max(.001,tmp[4]),Math.max(.001,tmp[5]));
    if(parent===-1)matrices.set(loc,ii);else mul(matrices,ii,matrices,pp,loc);
    for(let k=0;k<3;k++)matrices[ii+16+k]=((rgb>>(16-k*8))&255)/255*(parent<0?1:matrices[pp+16+k]);
    matrices[ii+19]=tmp[9]*(parent<0?1:matrices[pp+19]);
  }
  gl.activeTexture(gl.TEXTURE1);
  gl.texSubImage2D(gl.TEXTURE_2D,0,0,0,5,bones.length,gl.RGBA,gl.FLOAT,matrices);
  matrix(pitchM,0,0,0,pitch,0,0);matrix(yawM,0,0,0,0,yaw,0);
  mul(v,0,pitchM,0,yawM);
  gl.uniformMatrix4fv(view,false,v);
  let scale=2*zoom/Math.max(span,wide*h/w);
  gl.uniform3f(camera,scale*h/w,scale,hub);
  gl.uniform1i(glass,0);gl.disable(gl.BLEND);gl.drawElements(gl.TRIANGLES,model.indices.length,gl.UNSIGNED_SHORT,0);
  gl.uniform1i(glass,1);gl.depthMask(false);gl.enable(gl.BLEND);gl.drawElements(gl.TRIANGLES,model.indices.length,gl.UNSIGNED_SHORT,0);
 }
 function loop(t){
   raf=0;
   if(!visible||!play||!model)return;
   if(!document.hidden&&t-last>=1000/55){clock+=Math.min(85,t-last);last=t;draw()}
   raf=requestAnimationFrame(loop);
 }
 function run(){
    cancelAnimationFrame(raf);raf=0;
    draw();
    if(visible&&play&&model){last=performance.now();raf=requestAnimationFrame(loop)}
 }
 function set(m,preset,moving){
   model=m;bones=m.bones;frames=m.frames;
   matrices=new Float32Array(bones.length*20);
   [base,span,wide,hub]=preset;
   gl.bufferData(gl.ARRAY_BUFFER,m.vertices,gl.STATIC_DRAW);gl.bufferData(gl.ELEMENT_ARRAY_BUFFER,m.indices,gl.STATIC_DRAW);
   gl.activeTexture(gl.TEXTURE0);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA,gl.RGBA,gl.UNSIGNED_BYTE,m.sampler);
   gl.activeTexture(gl.TEXTURE1);gl.texImage2D(gl.TEXTURE_2D,0,gl.RGBA32F,5,bones.length,0,gl.RGBA,gl.FLOAT,null);
   pitch=6;yaw=base;zoom=1;play=moving;clip=0;clock=0;visible=true;run();
 }
 function zoomTo(z){zoom=Math.max(.56,Math.min(2.3,z));draw()}
 function reset(){pitch=6;yaw=base;zoom=1;draw()}
 let ptr;
 canvas.addEventListener('pointerdown',e=>{canvas.setPointerCapture(e.pointerId);ptr=[e.clientX,e.clientY,yaw,pitch]});
 canvas.addEventListener('pointermove',e=>{
   if(!ptr)return;
   yaw=ptr[2]+(e.clientX-ptr[0])*.43;pitch=Math.max(-48,Math.min(54,ptr[3]-(e.clientY-ptr[1])*.4));draw()
 });
 for(let event of ['pointerup','lostpointercapture','pointercancel'])canvas.addEventListener(event,()=>ptr=null);
 canvas.addEventListener('wheel',e=>{e.preventDefault();zoomTo(zoom*Math.exp(-e.deltaY*.0012))},{passive:false});
 canvas.addEventListener('dblclick',reset);
 canvas.addEventListener('keydown',e=>{
   if(e.key==='ArrowRight')yaw+=12;else if(e.key==='ArrowLeft')yaw-=12;
   else if(e.key==='ArrowUp')pitch=Math.min(54,pitch+8);else if(e.key==='ArrowDown')pitch=Math.max(-48,pitch-8);
   else if(e.key==='+'||e.key==='=')zoomTo(zoom*1.14);else if(e.key==='-')zoomTo(zoom/1.14);else if(e.key==='Home')reset();else return;
   e.stopPropagation();e.preventDefault();draw()
 });
 new ResizeObserver(draw).observe(canvas);
 return {set,reset,show(on){visible=on;run()},motion(c){clip=c;clock=play||c<2?0:(model.clips[c][2]*.36)*50;run()},
   playing(on){play=on;run()},scale(z){zoomTo(zoom*z)},angle(value){yaw+=value;draw()}};
}
