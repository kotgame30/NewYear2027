/* Northern Atlas • 47. Low-poly spell library, made of faceted crystal and cut voxels.
   Each articulated part is one indexed mesh, with baked sRGB palette lighting stored
   as linear glTF-compatible vertex colours. No external textures or GPU shader hooks.
   Anchor at model centre. Forward = -Z, up = Y. Local size = 1.6 along longest axis.
   userData.pose(timeInSeconds, actionWeight) is optional. */
;(()=>{'use strict'
const T=THREE,pi=Math.PI,ta=pi*2,{sin,cos,abs,min,max}=Math
const ids='focus lance touch wall circle shatter flow pulse runeStrike trap inscription barrier affinity illusion recognition swap wolf flock ember flare brand heat trail meteor hex drain claw harvest veil chains light spring artifact cleanse guardian dawn bear guard skull raven shard sun star blade forge shield'.split(' ')
const pals={
 ice:'162951 15478f 2182d2 27b8ff 67eaff b2f6ff f1ffff',
 rune:'191936 61344a 9f552c d58c3f ffc65d fff1a6 fffff0',
 soul:'0d1730 153268 106980 00afad 3cedcf 9ffff0 efffff',
 flame:'241123 641f32 bc2e1f ff6010 ffac16 fff363 fffde0',
 void:'100c23 291846 5a2c83 8d42d9 d668ff ffadfc fff5ff',
 dawn:'392039 974620 c5751a ffac20 ffd662 fff4ad fffff8',
 bone:'281c38 554252 9f8c87 c6ad91 eddbb0 fff0cd ffffff',
 steel:'0e1327 23314b 3f5773 637d9e 9bb6c9 d4e5e9 ffffff',
 rose:'451233 702442 a03b65 d65273 f98f89 ffc6af ffffff'
}
for(let k in pals)pals[k]=pals[k].split(' ').map(s=>parseInt(s,16))
const {ice:I,rune:G,soul:S,flame:F,void:V,dawn:L,bone:B,steel:K,rose:R}=pals
const lut=Array.from({length:256},(_,i)=>T.ColorManagement.toWorkingColorSpace?new T.Color(i/255,i/255,i/255).convertSRGBToLinear().r:(i/255)**2.2)

const vertex=(a,b,c)=>new T.Vector3(a,b,c)

function make(id){
 id=id.replace(/^magic\./,'')
 const mat=new T.MeshBasicMaterial({vertexColors:true,toneMapped:false})
 mat.name='47 • Faceted pixels'
 let seed=93157, index=0
 const rng=()=>((seed=Math.imul(seed,1664525)+1013904223>>>0)/4294967296)
 const root=new T.Group(),body=new T.Group(),animations=[],pieces=[]
 root.name='frostwar.'+id;body.name='body';root.add(body)
 let current=body
 function part(name,x,y,z,draw,move){
  const was=current,obj=new T.Group()
  obj.name=name;obj.position.set(x,y,z);was.add(obj);current=obj;draw(obj);current=was
  if(move)animations.push((t,a)=>move(obj,t,a))
  return obj
 }
 // Shared vertices within each face, discontinuous across edges.
 function buffer(){
  if(!current.raw47)pieces.push(current)
  return current.raw47||(current.raw47={p:[],c:[],i:[]})
 }
 function face(points,colour,light=1){
  const {p,c,i}=buffer(),n=p.length/3
  const r=lut[colour>>16&255]*light,g=lut[colour>>8&255]*light,b=lut[colour&255]*light
  for(const v of points){p.push(v.x,v.y,v.z);c.push(Math.min(1,r),Math.min(1,g),Math.min(1,b))}
  i.push(n,n+1,n+2);if(points.length===4)i.push(n,n+2,n+3)
 }
 // Eight corners, outward normals. Positive tilt is counter-clockwise around Z.
 function box(x,y,z,w,h,d,c,rz=0,rx=0,ry=0){
  // A subpixel offset avoids shimmer between abutting voxel trims.
  const bias=(index++*17%53)*.000067
  w+=bias;h+=bias;d+=bias
  const turn=rz||rx||ry?new T.Quaternion().setFromEuler(new T.Euler(rx,ry,rz,'ZYX')):null
  const points=[]
  for(let j=0;j<8;j++){
    const v=vertex((j&1?.5:-.5)*w,(j&2?.5:-.5)*h,(j&4?.5:-.5)*d)
    if(turn)v.applyQuaternion(turn)
    v.x+=x;v.y+=y;v.z+=z;points.push(v)
  }
  const f=(a,b,c0,d0,l)=>{
    const A=points[a],B=points[b],C=points[c0],D=points[d0]
    const lenX=A.distanceTo(B),lenY=A.distanceTo(D)
    if(lenX<1.6||lenY<1.6||lenX*lenY<5.6)return face([A,B,C,D],c,l)
    // Each patch uses a flat value across a whole texel. Coarser mosaics on large stones.
    const nx=Math.min(8,Math.round(lenX)),ny=Math.min(8,Math.round(lenY))
    const sample=(x,y)=>A.clone().lerp(B,x/nx).addScaledVector(D.clone().sub(A),y/ny)
    let upper=Array.from({length:nx+1},(_,x)=>sample(x,0))
    for(let y=0;y<ny;y++){
      const lower=Array.from({length:nx+1},(_,x)=>sample(x,y+1))
      let band=1
      for(let x=0;x<nx;x++){
        if(x===0||rng()<.54)band=.86+.23*rng()
        const light=band*(rng()<.12?1.19:1)*(y===0||x===nx-1?.89:1)
        face([upper[x],upper[x+1],lower[x+1],lower[x]],c,l*light)
      }
      upper=lower
    }
  }
  f(0,2,3,1,.97);f(4,5,7,6,.86);f(0,4,6,2,.77);f(1,3,7,5,.65);f(2,6,7,3,1.14);f(0,1,5,4,.52)
 }
 const mirror=fn=>{fn(-1);fn(1)}
 function spin(n,fn,offset=0){for(let i=0;i<n;i++)fn(i*ta/n+offset,i)}
 function stroke(x1,y1,x2,y2,z,w,d,c){box((x1+x2)/2,(y1+y2)/2,z,w,Math.hypot(x2-x1,y2-y1),d,c,Math.atan2(x1-x2,y2-y1))}
 function facets(x,y,z,r,h,pal,lean=0,axis=6){
   const rim=[],base=[],upper=vertex(x+lean,y+h,z)
   spin(axis,a=>{rim.push(vertex(x+r*cos(a),y+h*.42,z+r*sin(a)));base.push(vertex(x+r*.36*cos(a),y,z+r*.36*sin(a)))},pi/axis)
   for(let i=0;i<axis;i++){
    const j=(i+1)%axis,k=[4,2,3,5,4,3,5,2][i%8]
    face([base[i],rim[i],rim[j],base[j]],pal[max(1,k-2)])
    face([rim[i],upper,rim[j]],pal[k])
    face([base[i],base[j],vertex(x,y,z)],pal[1])
    if(k>3)face([rim[i],upper,rim[i].clone().lerp(rim[j],.17).lerp(vertex(x,y+h*.42,z),-.005)],pal[6])
   }
 }
 function ring(r,t,z,pal,n=12){
  spin(n,(a,i)=>box(r*cos(a),r*sin(a),z,t,2*r*Math.tan(pi/n)+.02,t*(i%3?1:1.04),pal[i%2?4:3],a))
 }
 function spark(x,y,z,s,p=L){
  box(x,y,z,s*.26,s*1.95,s*.26,p[4]);box(x,y,z,s*1.55,s*.26,s*.24,p[5])
  box(x,y,z,s*.66,s*.66,s*.64,p[5],pi/4)
  box(x,y,z,s*.46,s*.46,s*.7,p[6],pi/4)
 }
 function gem(x,y,z,s,p){
  box(x,y,z,s*1.15,s*1.15,s*.46,p[1],pi/4)
  box(x,y,z,s,s,s*.54,p[3],pi/4)
  box(x,y,z,s*.68,s*.68,s*.69,p[4],pi/4)
  box(x,y,z,s*.4,s*.4,s*.73,p[6],pi/4)
 }
 function eye(x,y,z,s,p){mirror(m=>{box(x+m*s*.32,y,z,s*.3,s*.21,s*.27,p[0]);box(x+m*s*.32,y,z,s*.21,s*.15,s*.31,p[5]);box(x+m*s*.31,y+s*.02,z,s*.08,s*.13,s*.34,p[6])})}
 function orb(x,y,z,r,p){
  box(x,y,z,1.84*r,1.08*r,r,p[3])
  box(x,y,z,r,1.85*r,1.09*r,p[4])
  box(x,y,z,1.45*r,1.45*r,1.42*r,p[4])
  box(x,y,z,.94*r,1.07*r,1.95*r,p[5])
  box(x+r*.11,y+r*.12,z,r*.55,r*.55,2*r,p[6])
 }
 function skull(x,y,z,p,s=1){
  part('skull',x,y,z,jaw=>{
   jaw.scale.setScalar(s)
   box(0,.5,0,7,5.6,6,p[3]);box(0,3.55,.3,5.5,1.1,4.7,p[4])
   box(0,.95,-2.9,6.45,3.8,.56,p[4])
   box(0,-1.7,-2.7,4.6,1.7,1.5,p[3])
   mirror(m=>{
    box(1.71*m,.2,-3.35,2.1,1.86,.5,p[0]);box(1.61*m,.02,-3.66,1.25,1.2,.25,p[4]);box(1.64*m,.06,-3.82,.72,.74,.15,p[6])
    box(m*1.68,1.46,-3.4,2.55,.85,.85,p[5],m*.23)
    box(m*2.7,-1.24,-3.03,1.1,.94,1.35,p[4])
    box(m*2.88,2.4,-2.45,.82,1.1,1,p[5])
   })
   box(0,-.96,-3.47,.74,1.15,.88,p[0]);box(0,2.4,-3.24,.47,1.5,.4,p[3])
   for(let i=-1.5;i<2;i++)box(i*1.17,-2.86,-2.95,.87,1.55-abs(i)*.24,1.2,p[i<1?5:4])
  })
 }
 function spectralWolf(){
  const P=[0x072156,0x11497c,0x117eac,0x23bbcf,0x53f6ef,0xb0fff9,0xffffff]
  const smooth=x=>{x=max(0,min(1,x));return x*x*(3-2*x)}
  const action=(t,o)=>typeof o==='object'?o:{run:0,crouch:0,stretch:0,land:0,bob:.15*sin(t*3),jaw:.05+.04*sin(t*2),snap:0,flight:0,phase:0,alpha:1}
  // Polygon sections perpendicular to the spine, with a bright dorsal ridge.
  function loft(rows,shade=0){
   const bands=rows.map(([z,y,w,h,x=0])=>[[-.56,1],[.56,1],[1,.54],[.94,-.55],[.45,-1],[-.45,-1],[-.94,-.55],[-1,.54]].map(([u,v])=>vertex(x+w*u,y+h*v,z)))
   for(let j=1;j<bands.length;j++)for(let i=0;i<8;i++){
    const n=(i+1)%8,a=bands[j-1],b=bands[j]
    const c=[3,2,1,2,3,2,1,2][i]
    face([a[i],b[i],b[n]],P[min(5,c+shade)])
    face([a[i],b[n],a[n]],P[min(5,c+shade+(j%2))])
   }
   for(let j of [0,bands.length-1]){
    const p=bands[j],r=rows[j]
    for(let i=0;i<8;i++){const v=[p[i],p[(i+1)%8],vertex(r[4]||0,r[1],r[0])];face(j?v.reverse():v,P[2+shade])}
   }
  }
  part('spine',0,8,0,()=>{
   loft([[-5.7,1.3,1.72,2.1],[-3.4,.51,3.05,3.59],[-.66,.25,2.7,3.01],[2.65,.42,2.16,2.18],[4.92,.14,2.73,2.83],[6.68,.04,1.77,2.04]])
   loft([[-7.14,2.78,1.83,1.67],[-4.34,2,2.86,3.36],[-1.45,1.3,2.42,2.48]],1)
   for(let m of [-1,1]){
    for(let i=0;i<4;i++){
     const y=3.54-i*1.25,z=-4.53+i*.27
     loft([[z,y, .56,.68,m*2.35],[z+1.6,y-.08,.48,.76,m*3.03],[z+4.25-i*.29,y+.56,.04,.055,m*3.59]],i%2+1)
    }
    for(let j=0;j<3;j++)box(m*2.66,1.57-j*.68,1.38+j*.37,.16,.17,2.48-j*.39,P[4],0,-.34)
   }
   part('skull',0,3,-6.32,()=>{
    loft([[-4.04,.05,1.83,1.28],[-2.64,.52,2.52,2.05],[-.57,.79,2.76,2.43],[1.09,.51,2.17,1.9]])
    loft([[-6.74,-.45,1.05,.48],[-4.43,-.29,1.44,.75],[-3.22,.04,1.61,1.09]],1)
    box(0,-.36,-6.7,2.07,.89,.73,P[0]);box(0,.1,-6.75,1.59,.13,.61,P[4])
    box(0,-1.03,-5.18,2.18,.27,2.81,P[0])
    for(let m of [-1,1]){
     box(m*1.71,.65,-3.85,1.47,.76,.53,P[0],m*.22,0,-m*.39)
     box(m*1.79,.68,-4.13,1.24,.29,.28,P[6],m*.22,0,-m*.39)
     box(m*2.24,.69,-3.52,.23,.27,1.41,P[5],0,-.17,-m*.47)
     box(m*1.04,-1.36,-5.76,.36,.83,.33,P[6],0,.09)
     loft([[-2.8,-.52,.36,.58,m*2.19],[-1.1,-.48,.54,1.03,m*2.61],[1.65,-1.46,.06,.12,m*3.58]],1)
     part('ear'+m,m*1.78,2.25,-.38,()=>{
      box(0,1.03,0,1.69,2.46,1.26,P[2],-m*.18,.24)
      box(m*.27,2.38,.36,1.09,1.39,.89,P[4],-m*.14,.25)
      box(m*.4,3.25,.57,.58,.74,.57,P[5])
      box(.08*m,1.26,-.59,.74,1.88,.29,P[1],-m*.18,.24)
     },(g,t,o)=>{const a=action(t,o);g.rotation.x=.15+.069*sin(t*5+m)+.69*a.stretch+.33*a.crouch})
    }
    part('jaw',0,-1.08,-3.38,()=>{
     box(0,-.27,-1.52,2.19,.58,3.38,P[2])
     box(0,-.52,-1.8,1.79,.26,2.61,P[4])
     mirror(m=>box(.87*m,.13,-2.83,.24,.49,.35,P[5]))
    },(g,t,o)=>g.rotation.x=-action(t,o).jaw)
   },(g,t,o)=>{const a=action(t,o);g.rotation.x=.054*sin(4*t)+.18*a.jaw-.14*a.snap-.15*a.crouch;g.rotation.y=.095*sin(t*3)*(1-a.stretch);g.position.z=-6.32-.81*a.stretch})
   function tail(j){
    part('plume'+j,0,j?0:.34,j?2.45:5.82,()=>{
     const r=[1,1.34,1.15,.62][j]
     loft([[-.39,0,r*.78,r*.88],[1,0,r,r*1.21],[2.76,.03,j===3?.04:r*.77,j===3?.07:r]],j>1?2:1)
     if(j<3)tail(j+1)
    },(g,t,o)=>{const a=action(t,o);g.rotation.x=(j===0?.37:-.18)+.16*sin(t*4-j*.93)-.26*a.stretch;g.rotation.y=.19*sin(t*3.7-j*.79)})
   }
   tail(0)
  },(g,t,o)=>{const a=action(t,o);g.position.y=8+a.bob-1.68*a.crouch-.94*a.land;g.rotation.x=-.075*a.crouch+.08*a.flight-.061*a.land})
  for(let m of [-1,1])for(let rear of [0,1]){
   const x=m*1.84,z=rear?4.7:-3.24,key=(rear?'hind':'fore')+m
   const upper=part(key+'Upper',x,8,z,()=>{
    box(0,-.49,0,rear?2.63:1.99,1.24,rear?2.86:2.05,P[2])
    box(m*(rear?1.26:.96),-.44,0,.24,.68,1.22,P[3])
   })
   const shin=part(key+'Shin',x,4,z,()=>{box(0,-.49,0,1.49,1.18,1.4,P[2]);box(0,-.77,0,1.55,.09,1.45,P[4])})
   const paw=part(key+'Paw',x,.64,z,()=>{
    box(0,0,-.31,1.94,1.23,2.34,P[3])
    for(let n=-1;n<=1;n++)box(n*.56,-.24,-1.52,.43,.48,.55,P[5])
   })
   function link(g,y1,z1,y2,z2){
    g.position.set(x,y1,z1);g.rotation.x=Math.atan2(z1-z2,y1-y2);g.scale.y=Math.hypot(y2-y1,z2-z1)
   }
   function place(a){
    const foot=a.feet?.[key]||[z+(rear?.51:-.32)+m*.61,.64]
    const y=8+a.bob-1.68*a.crouch-.94*a.land-z*(.075*a.crouch-.08*a.flight+.061*a.land)
    const kneeY=y*.48+foot[1]*.52,kneeZ=(z+foot[0])*.5+(rear?-1:1)*(1.02+.45*max(0,7-y)+.26*foot[1])
    link(upper,y,z,kneeY,kneeZ);link(shin,kneeY,kneeZ,foot[1],foot[0])
    paw.position.set(x,foot[1],foot[0]);paw.rotation.x=-.21*a.flight
   }
   place({bob:0,crouch:0,land:0,flight:0});animations.push((t,o)=>place(action(t,o)))
  }
 }

 function ursine(){
  const P=[0x0b163f,0x1c306b,0x314b9e,0x417ecc,0x4bdbe8,0x9ffff9,0xf5ffff]
  function form(rows){
   const bands=rows.map(([z,y,w,h])=>[[-.56,1],[.56,1],[1,.49],[.99,-.51],[.53,-1],[-.53,-1],[-1,-.51],[-1,.49]].map(([u,v])=>vertex(w*u,y+h*v,z)))
   for(let j=1;j<bands.length;j++)for(let i=0;i<8;i++){
    const n=(i+1)%8,a=bands[j-1],b=bands[j],k=[3,2,1,1,2,1,1,2][i]
    face([a[i],b[i],b[n]],P[k]);face([a[i],b[n],a[n]],P[k+1])
   }
   for(let j of [0,bands.length-1]){
    let a=bands[j],r=rows[j]
    for(let i=0;i<8;i++){const f=[a[i],a[(i+1)%8],vertex(0,r[1],r[0])];face(j?f.reverse():f,P[2])}
   }
  }
  const state=(t,o)=>typeof o==='object'?o:{lift:0,brace:0,jolt:0,walk:0,roll:0,roar:0,breath:.28*sin(t*2.6),look:-.25+.16*sin(t*1.5)}
  part('hump',0,10,0,()=>{
   form([[-8,2,3.8,4.1],[-6,2.4,6.15,6.42],[-3,2.9,6.52,6.7],[.3,1.58,5.97,6.14],[4.35,1.15,5.65,5.51],[6.88,1,5.26,4.98],[8.49,.95,3.89,3.29]])
   box(0,.82,8.48,2.99,2.92,2.32,P[3],0,.43)
   for(let m of [-1,1]){
    for(let i=0;i<5;i++){
     const y=6.6-i*1.67,x=m*(5.32+.46*sin(i*.88))
     box(x,y,-4.87+i*.31,1.48,2.56,6.38-i*.46,P[2+i%2],m*.17,-.28)
     box(x+m*.71,y+.39,-4.38+i*.32,.25,.4,5.98-i*.52,P[i===1?5:4],0,-.35)
    }
    for(let j=0;j<3;j++){
     box(m*(3.46+j*.7),6.28-j*.52,-1.28,1.39,1.14,6.47-j*.22,P[3],0,-.26)
     box(m*5.81,3.38-j*.99,2.52+j,.34,.23,3.76-j*.38,P[4],0,-.38)
    }
    box(m*2.3,.51,-8.07,1.05,5.36,.63,P[4],-m*.69)
    box(m*2.48,-1.1,-7.95,.49,4.17,.51,P[5],-m*.69)
   }
   gem(0,-.8,-8.35,2.83,P)
   part('head',0,3.3,-7.32,()=>{
    form([[-5.66,.47,3.12,2.77],[-4.34,.66,4.3,3.73],[-1.28,.6,4.54,4.03],[1.25,.25,3.55,3.04]])
    box(0,-.74,-6.02,4.86,2.51,3.51,P[3],0,-.09)
    box(0,-.52,-7.52,3.87,1.9,1.42,P[4])
    box(0,.08,-8.23,3.21,1.46,1.05,P[0]);box(0,-.74,-8.35,1.91,.54,.67,P[0])
    box(0,-1.81,-6.09,4.34,.65,3.54,P[0])
    for(let m of [-1,1]){
     box(m*2.57,1.41,-5.51,2.13,1.37,.91,P[0],m*.21,0,-m*.28)
     box(m*2.59,1.38,-5.99,1.39,.46,.43,P[6],m*.2,0,-m*.26)
     box(m*2.57,2.28,-5.43,3.31,.72,1.08,P[4],m*.29,0,-m*.39)
     box(m*3.93,.11,-3.69,1.27,2.74,2.88,P[2],m*.36,.32)
     box(m*1.6,-2.14,-7.28,.57,1.43,.57,P[5],0,.12)
     box(m*1.02,3.14,-5.12,.43,2.15,.42,P[5],-m*.65)
     part('ear'+m,m*3.32,3.42,-1.24,()=>{
      box(0,.94,0,2.93,2.55,1.52,P[2]);box(0,2.24,0,1.96,.68,1.34,P[4])
      box(0,.99,-.84,1.78,1.72,.38,P[0]);box(0,1.27,-1.03,1.14,.36,.19,P[4])
     },(g,t,o)=>{const a=state(t,o);g.rotation.z=-m*(.31+.078*sin(3*t+m)+.33*a.brace);g.rotation.x=.16+.62*a.jolt})
    }
    part('jaw',0,-2.12,-4.1,()=>{
     box(0,-.52,-1.69,4.39,1.22,3.67,P[2]);box(0,.16,-1.68,3.66,.24,3.22,P[0])
     mirror(m=>box(m*1.32,.42,-3.11,.41,.81,.41,P[5]))
    },(g,t,o)=>g.rotation.x=-.042-.84*state(t,o).roar)
   },(g,t,o)=>{const a=state(t,o);g.rotation.y=a.look;g.rotation.x=.05*sin(t*2.66)+.24*a.roar-.19*a.brace+.18*a.jolt;g.position.y=3.3+.38*a.breath})
  },(g,t,o)=>{const a=state(t,o);g.rotation.x=.43*a.lift-.092*a.brace+.11*a.jolt;g.rotation.z=.052*a.roll;g.position.y=10+a.breath+2.35*a.lift-.73*a.brace-.69*a.jolt;g.position.z=.86*a.lift+1.24*a.jolt})
  for(const m of [-1,1])for(let rear of [0,1]){
   const x=m*4.04,z=rear?5.48:-4.98,key=(rear?'rear':'front')+m
   const upper=part(key+'Arm',x,10,z,()=>{
    box(0,-.34,0,4.57,1.46,4.76,P[1])
    box(m*1.57,-.29,0,1.82,1.19,3.54,P[2])
    box(m*2.39,-.29,0,.32,.56,2.75,P[3])
   })
   const lower=part(key+'Wrist',x,5,z,()=>{
    box(0,-.46,0,3.39,1.32,3.48,P[2])
    box(0,-.62,0,3.64,.14,3.66,P[4]);box(0,-.84,0,3.67,.074,3.68,P[5])
   })
   const paw=part(key+'Paw',x,1.14,z,()=>{
    box(0,0,-.67,4.01,2.22,4.34,P[2])
    for(let j=0;j<4;j++){
     box(j-.15*j-1.28,-.33,-2.61,.78,1.45,1.28,P[3])
     box(j*.85-1.28,-.66,-3.27,.45,.61,.77,P[5],0,-.14)
    }
   })
   function link(g,y,r,Y,Z){g.position.set(x,y,r);g.scale.y=Math.hypot(Y-y,Z-r);g.rotation.x=Math.atan2(r-Z,y-Y)}
   function place(a){
    const y=10+a.breath+(rear?.12:4.54)*a.lift-(rear?.3:1.26)*a.brace-.69*a.jolt+m*.21*a.roll
    const f=a.feet?.[key]||[z+m*.42,1.14],k=(f[1]+y)/2,b=(z+f[0])/2+(rear?-1:1)*(1.26+.54*a.brace)
    link(upper,y,z+1.24*a.jolt,k,b);link(lower,k,b,f[1],f[0])
    paw.position.set(x,f[1],f[0]);paw.rotation.x=rear?0:-.51*a.lift
   }
   place(state(0,0));animations.push((t,o)=>place(state(t,o)))
  }
 }


 function raven(phase=0){
  const P=[0x091238,0x162755,0x254588,0x277cb4,0x31c8cf,0x89fff5,0xf0ffff]
  const pose=(t,o)=>{
   const p=typeof o==='object'?o:{},a=phase+(p.seed||0)+t*(p.freq||12.4)
   return {a,fold:p.fold||0,flare:p.flare||0,bank:p.bank||0,beat:sin(a)-.14*sin(2*a)}
  }
  box(0,.1,.4,3.54,3.27,5.87,P[1],0,.09)
  box(0,.42,-1.69,3.85,3.72,3.21,P[2],0,.19)
  box(0,-1.04,-1.93,2.38,1.52,2.96,P[3],0,.38)
  mirror(m=>{
   for(let j=0;j<3;j++)box(m*(1.56-.19*j),-.24-j*.44,-1.3,1.02,.66,3.45-.37*j,P[3+j%2],0,.26)
   box(.73*m,-1.47,1.64,.42,.55,2.21,P[2],0,.28)
   box(.73*m,-1.77,2.37,.37,.31,.89,P[5])
  })
  part('crown',0,1.37,-3.04,()=>{
   box(0,.23,-.52,3.54,2.93,3.13,P[1])
   box(0,1.43,-.29,3.02,1.12,2.64,P[2])
   box(0,.28,-2.61,1.77,.97,1.82,P[0],0,-.13)
   box(0,.06,-3.98,1.22,.67,1.37,P[1],0,-.22)
   box(0,-.29,-4.58,.81,.65,.56,P[4],0,-.42)
   mirror(m=>{
    box(m*1.41,.63,-1.91,.94,.85,.77,P[0])
    box(m*1.53,.61,-2.12,.78,.34,.63,P[6],m*.22)
    box(m*1.78,.65,-1.42,.22,.33,1.51,P[5],0,-.14)
    box(m*1.57,1.03,-.52,.62,.44,2.98,P[3],0,-.18)
    box(m*1.23,.52,-2.65,.18,.18,1.95,P[4],0,-.12,m*.28)
    for(let i=0;i<3;i++)box(m*(1.42-.19*i),-.34-i*.47,-.56,.84,.62,3.22,P[2+i%2],0,.45)
   })
   part('mandible',0,-.53,-1.92,()=>box(0,0,-1.1,1.32,.37,2.64,P[2],0,.03),(g,t,o)=>g.rotation.x=-pose(t,o).flare*.51)
  },(g,t,o)=>{const p=pose(t,o);g.rotation.x=.066*p.beat+.22*p.fold-.31*p.flare;g.rotation.y=.086*sin(p.a*.37)-p.bank*.34})
  for(let i=-2;i<=2;i++)part('fan'+i,i*.49,.14,2.52,()=>{
   const L=5.54-.68*abs(i)
   box(0,0,L*.47,1.14,.49,L,P[2])
   box(0,.01,L*.9,.87,.53,L*.24,P[3])
   box(0,0,L,.48,.43,.38,P[5])
  },(g,t,o)=>{const p=pose(t,o);g.rotation.y=i*(.18+.16*p.flare-.12*p.fold);g.rotation.x=.064*sin(p.a-.78)+.37*p.flare-.11*p.fold})
  mirror(m=>{
   part('shoulder'+m,m*1.31,1.1,-1.11,()=>{
    box(m*2.37,0,.49,5.11,1.36,3.71,P[2])
    box(m*2.57,.44,-1.29,5.22,.62,.64,P[4],0,0,m*.055)
    for(let j=0;j<5;j++){
     box(m*(.54+j*.96),-.11,2.4-j*.15,1.23,.51,3.74-j*.24,P[j%2?2:3],0,.13,m*.17)
     box(m*(.89+j*.96),-.27,3.81-j*.24,.8,.42,1.15,P[4],0,.13,m*.17)
    }
    part('wrist'+m,m*4.68,.06,-.34,()=>{
     box(m*1.65,0,.19,3.67,.88,3.18,P[2])
     for(let j=0;j<7;j++){
      const len=[6.62,7.53,7.19,6.51,5.27,4.36,3.19][j]
      part('quill'+m+'_'+j,m*.79,.12-j*.082,-1.11+.69*j,()=>{
       const f=(r,w,y)=>vertex(m*r*len,y,w)
       const a=f(0,-.67,0),b=f(0,.67,0),c=f(.71,.55,.09),d=f(1,.03,.19),e=f(.7,-.53,.09),h=f(.57,0,.38)
       for(const [A,B,col] of [[a,b,1],[b,c,2],[c,d,4],[d,e,j%2?5:3],[e,a,3]]){
        face([A,B,h],P[col]);face([B,A,h],P[col])
       }
       box(m*len*.41,.28,0,len*.76,.15,.13,P[j%2?4:3])
      },(g,t,o)=>{const p=pose(t,o);g.rotation.y=-m*(.027+j*.126+p.fold*.54-p.flare*.09);g.rotation.z=m*(.11*sin(p.a-1.42-j*.08)+.05*j-.16)})
     }
    },(g,t,o)=>{const p=pose(t,o);g.rotation.z=m*(-.29+.47*sin(p.a-1.08)*(1-p.fold)+.21*p.flare);g.rotation.y=-m*(.09+.47*p.fold+.13*cos(p.a))})
   },(g,t,o)=>{const p=pose(t,o);g.rotation.z=m*(.19+.78*p.beat*(1-.83*p.fold)+.31*p.flare);g.rotation.y=-m*(.54*p.fold-.1*p.flare);g.rotation.x=.19*cos(p.a)*(1-p.fold)})
  })
 }

 function phantom(){
   const P=[0x0b1437,0x183364,0x24558d,0x267bab,0x34c8d3,0x89fff7,0xf2ffff]
   const reach=o=>typeof o==='object'?o.reach:.34
   part('cowl',0,20,0,()=>{
    box(0,.35,.34,7.28,6.45,6.42,P[1])
    box(0,3.54,.46,5.63,1.05,5.98,P[2])
    box(0,.18,-2.97,5.88,5.16,.47,P[0])
    box(0,2.77,-3.39,5.48,.78,1.26,P[3])
    box(0,2.35,-4.04,1.13,1.13,.34,P[5],pi/4)
    for(const m of [-1,1]){
     box(3.12*m,.13,-3.1,.88,5.44,1.18,P[3],m*.065)
     box(2.42*m,2.24,-3.62,2.31,.51,.5,P[4],-m*.46)

     box(m*3.59,.78,.49,.35,4.35,5.33,P[2])
     box(m*3.16,-2.33,-2.47,.66,1.96,2.81,P[4],m*.14)
    }
    box(0,-1.92,-3.32,5.82,1.43,.67,P[2])
   },(g,t,o)=>{g.rotation.y=.27*sin(t*2.35)+.25*reach(o);g.rotation.x=.07*sin(t*3)-.14*reach(o)})
   part('gaze',0,20,0,()=>{for(const m of [-1,1])box(1.38*m,.15,-3.42,1.32,.49,.22,P[6],m*.14)},(g,t,o)=>{g.rotation.y=.27*sin(t*2.35)+.25*reach(o);g.rotation.x=.07*sin(t*3)-.14*reach(o)})
   part('mantle',0,13,0,()=>{
    box(0,0,0,6.1,7.13,3.84,P[1]);box(0,3.32,0,8.48,1.64,5.46,P[2])
    box(0,-3.16,0,6.46,1.15,4.32,P[3]);box(0,-3.11,-2.24,1.43,1.43,.41,P[5],pi/4)
    for(const m of [-1,1]){
     box(m*1.72,.23,-2.07,.62,5.28,.5,P[3],-m*.38)
     for(let j=0;j<3;j++)box(m*(2.18+.28*j),2.88-j*.62,-2.54,4.22-j*.54,.64,.65,P[4-j%2],m*.28)
    }
    gem(0,1.66,-2.94,1.84,P)
   },(g,t)=>g.rotation.z=.037*sin(t*2.83))
   for(let m of [-1,1]){
    part('sleeve'+m,m*4.25,15.89,0,()=>{
     box(0,-1.94,0,2.38,4.46,2.83,P[2])
     box(0,-.17,0,3.12,1.61,3.61,P[3],m*.29)
     box(0,.44,0,3.14,.28,3.65,P[5],m*.29)
     part('forearm'+m,0,-4,0,()=>{
      box(0,-1.59,0,2.29,3.61,2.59,P[1])
      for(let j of [0,1])box(0,-1.76-j*1.18,0,2.57,.49,2.84,P[4+j])
      box(0,-4,0,1.92,1.87,2.02,P[3])
      gem(0,-2.31,-1.45,.91,P)
     },(g,t,o)=>g.rotation.x=.37+.12*sin(3*t+m)+reach(o)*(m===1?.59:.31))
    },(g,t,o)=>{g.rotation.z=m*(.24+.085*sin(t*3+m)+.27*reach(o));g.rotation.x=.13+.12*sin(t*3+m)+(m===1?1.18:.38)*reach(o)})
    part('leg'+m,m*1.67,9.43,0,()=>{
     box(0,-3.45,0,2.66,6.87,3.13,P[1]);box(0,-5.27,0,2.91,2.77,3.46,P[2])
     box(0,-6.97,-.46,2.88,1.32,4.32,P[3]);box(0,-7.64,-.39,2.82,.31,4.24,P[4])
    },(g,t)=>{g.rotation.x=m*(.22+.098*sin(t*2.6));g.rotation.z=m*.075})
   }
   for(let j=-2;j<=2;j++)part('veil'+j,j*1.72,15.91,2.46,()=>{
    let h=11.6+1.9*cos(j*2.5)
    box(0,-h/2,0,1.83,h,.56,P[2])
    box(0,-h+.43,0,1.84,.85,.66,P[4])
    box(0,-h-1.11,0,1.18,1.78,.44,P[3])
    box(.27,-h-2.37,0,.62,.62,.39,P[5])
   },(g,t)=>{g.rotation.x=-.36-.16*sin(3*t+j*.85);g.rotation.z=.086*j+.108*cos(t*2+j)})
  }
 function sentinel(){
  const ivory=0xffe6b2,bone=0xd1ad87,shade=0x886577,iron=0x242038,rim=0x65517d,blue=0x65ffe3,cloth=0x522286
  const pose=a=>typeof a==='object'?a:{}
  const seg=(name,x,y,z,draw,move)=>{
   const i=serial++
   part(name,x,y,z,draw,(g,t,a)=>{
    const p=pose(a),u=p.breakup||0,r=p.rise??1
    g.position.set(x+(1-r)*sin(i*4)*6+u*7*cos(i*2.4),y-(1-r)*(6+i%4)+u*(6+i%5)-u*u*15,z+u*6*sin(i*2.4))
    g.scale.setScalar(max(.001,(1-u*u)*r))
    g.rotation.set(0,0,0);move?.(g,t,p)
    g.rotation.z+=u*3*sin(i*5)+(1-r)*cos(i)
   })
  }
  let serial=0
  const brass=0xb58a52,gold=0xf1c77d,deep=0x100e23,purple=0x392659,edge=0x735681,light=0x98fff1
  for(const m of [-1,1]){
   seg('Greave_'+m,m*2.09,9,0,()=>{
    box(0,-2,0,1.88,4.41,2.1,iron)
    box(0,-6.5,0,2.15,3.8,2.29,deep)
    box(0,-6.17,1.15,1.62,3.31,.38,purple)
    for(const y of [-7.63,-5.27])box(0,y,0,2.39,.38,2.56,brass)
    box(0,-4.21,.43,2.38,1.82,2.12,iron)
    box(0,-4.21,1.53,1.39,1.43,.39,rim,pi/4)
    for(const j of [-1,1])box(j*.47,-6.34,0,.62,3.54,.87,ivory)
    box(0,-8.19,.55,2.45,1.62,3.85,iron)
    for(let j=-1;j<2;j++)box(j*.71,-8.34,2.34,.59,1.13,1.1,bone)
   },(g,t,p)=>{g.rotation.x=m*(p.step||0);g.rotation.z=m*.062})
  }
  seg('Spine',0,9.37,0,()=>{
   box(0,3.98,-.19,5.36,7.23,3.2,deep)
   box(0,.15,0,6.8,1.65,4.38,iron)
   for(let j of [-1,1])box(0,.15+j*.69,0,6.91,.25,4.52,brass)
   gem(0,.12,2.39,1.47,G)
   for(let j=-3;j<=3;j++){
    const l=6.9-abs(j)*.87
    box(j*.98,-l/2,1.83,1.04,l,.46,j===0?purple:iron,j*.068,.12)
    box(j*1.14,-l+.21,2.4,.95,.45,.39,brass)
   }
   for(let j=0;j<3;j++)box(0,-1.58-j*1.44,2.42,.65,.65,.23,j===0?blue:brass,pi/4)
   for(let j=0;j<3;j++)box(0,7.76+j*.51,-.66,9.3-j*.9,.89,5.18, j===1?purple:iron)
   for(const m of [-1,1]){
    box(m*2.52,6.72,2.21,5.39,.81,.97,purple,m*.34)
    box(m*2.53,6.52,2.78,5.31,.21,.23,brass,m*.34)
   }
   for(let j=0;j<7;j++)box(0,1+j*1.14,-.94,1.46,.86,1.55,bone)
   box(0,7.63,0,8.85,1.18,2.3,iron)
   for(const m of [-1,1]){
    for(let j=0;j<4;j++){
     box(m*(2.27+.16*j),2.1+j*1.35,0,.76,.69,3.54,bone,0,.13)
     box(m*(1.56+.21*j),1.69+j*1.35,1.86,2.06,.68,.85,ivory,m*.32)
    }
    seg('Shroud_'+m,m*2,7,-2.14,()=>{
     for(let j=0;j<4;j++){
      const len=[14.8,12.7,14,10.6][j]
      box(m*(j-.98)*1.32,-len/2,-.54+.14*j,1.54,len,.71,[0x281642,purple,0x281642,edge][j],m*.065)
      box(m*((j-.98)*1.32+.065*len),.5-len,-.55+.14*j,1.35,.49,.79,brass)
     }
    },(g,t,p)=>{g.rotation.x=.24+.093*sin(t*4+m)+.41*(p.slash||0);g.rotation.z=m*.13})
   }
   part('Heart',0,4.83,2.3,()=>gem(0,0,0,2.23,S),(g,t)=>g.scale.setScalar(.91+.086*sin(t*6)))
   seg('Death_mask',0,11.06,.26,()=>{
    box(0,.66,-1.34,6.99,6.24,5.39,deep)
    box(0,3.06,-.37,6.72,2.02,6.58,purple)
    box(0,4.17,-.87,4.81,.89,5.4,iron)
    box(0,4.79,-1.55,2.75,.51,3.75,purple)
    box(0,.06,1.09,4.92,4.26,3.48,bone)
    box(0,-.29,2.87,4.32,2.07,.3,deep)
    for(const m of [-1,1]){
     box(m*3.23,.03,-.12,1.18,6.22,5.72,purple,m*.12)
     box(m*3.05,.15,2.99,.64,5.72,.8,iron,m*.13)
     box(m*3.1,.38,3.45,.21,5.42,.29,brass,m*.13)
     box(m*1.69,2.59,3.14,3.81,1.47,1.26,iron,-m*.36)
     box(m*1.7,1.99,3.89,3.72,.27,.25,gold,-m*.36)
     box(m*1.18,.79,3.01,2.14,.81,.59,ivory,m*.23)
     box(m*1.17,-.19,3.15,.82,.59,.22,blue,m*.17)
     box(m*1.14,-.17,3.31,.27,.38,.16,0xffffff)
     box(m*1.86,-1.22,2.94,1.22,.74,.72,ivory,-m*.37)
     box(m*.74,-1.41,2.96,.81,.68,.44,bone)
     box(m*3.81,-1.16,1.95,.38,2.5,.4,brass)
     box(m*3.81,-2.53,1.95,.61,.61,.67,blue,pi/4)
    }
    gem(0,3.04,3.51,1.58,G);box(0,3.04,4.24,.71,.71,.31,blue,pi/4)
    for(let j=-2;j<=2;j++)box(j*.57,-2.01,2.77,.44,.84,.69,ivory)
    part('Jaw',0,-2.57,.83,()=>box(0,0,.34,3.98,.67,2.77,bone),(g,t,a)=>g.rotation.x=.12+.43*(pose(a).slash||0))
   },(g,t,p)=>{g.rotation.y=.22*sin(t*2.4)-.39*(p.block||0);g.rotation.x=.08+.27*(p.slash||0)})
   for(const m of [-1,1])seg(m===1?'Shield_arm':'Cleaver_arm',m*4.85,7.41,.03,()=>{
    box(0,-1.83,0,1.49,4.22,1.51,bone)
    box(0,0,0,3.36,2.35,3.97,iron,m*.19)
    box(0,.91,0,3.56,.53,4.07,rim,m*.19)
    for(let j=0;j<3;j++){
     box(m*(.54+j*.49),.46-j*.96,0,3.73-j*.54,1.47,5.32-j*.46, j===0?purple:iron,m*.19)
     box(m*(.54+j*.49),-.08-j*.96,.06,3.79-j*.54,.32,5.39-j*.46,brass,m*.19)
    }
    for(let j=0;j<2;j++){
     box(m*(1.21+j*.94),1.69,-j*.76,.82,2.86,1.12,bone,-m*.61)
     box(m*(2.08+j*.94),3.12,-j*.76,.47,1.16,.65,ivory,-m*.28)
    }
    part('Elbow',0,-3.89,0,()=>{
     for(const j of [-1,1])box(j*.55,-1.77,0,.62,3.91,.89,ivory)
     box(0,-3.79,0,2.06,1.82,2,iron)
     if(m===1){
      part('Ward',.42,-3.67,.66,()=>{
       for(let j=-4;j<=4;j++){
        const w=abs(j),top=4.75-.13*w*w,bottom=-6.66+1.09*w,z=.78-.16*w
        box(j*.92,(top+bottom)/2,z,.96,top-bottom,.93,w%2?purple:iron)
        for(const y of [top,bottom])box(j*.92,y,z,.99,.69,1.26,brass)
       }
       for(const k of [-1,1]){
        box(k*3.73,.26,.68,.48,5.19,.56,brass)
        box(k*1.46,-2.96,1.41,.4,4.32,.42,bone,-k*.68)
        box(k*1.98,.61,1.44,.38,3.97,.41,brass,k*.49)
       }
       box(0,.46,1.48,2.95,2.95,.62,deep,pi/4)
       gem(0,.46,1.91,2.52,S)
       box(0,.46,3.08,.38,1.32,.27,deep)
      },(g,t,a)=>{g.rotation.x=1.07+.54*(pose(a).block||0);g.rotation.y=.2-.64*(pose(a).block||0)})
     }else{
      box(0,-3.82,1.46,.82,.86,11.8,deep)
      for(const z of [-4.26,-1.83,1.28,5.1,6.44])box(0,-3.82,z,1.15,1.14,.44,brass)
      box(0,-3.82,6.92,1.41,4.07,1.52,iron)
      const point=(u,j,m)=>{
       const z=5.8+3.46*sin(u*2.7),y=-2.51-u*8.46,w=1.81*(1-u*u)
       return vertex(m*[.07,.53,.64,.27][j]*(1-u*.77),y,z+w*[-1,-.69,.55,1][j])
      }
      for(let j=0;j<3;j++)for(let i=0;i<12;i++)for(let m of [-1,1]){
       const u=i/12,v=(i+1)/12,q=[point(u,j,m),point(u,j+1,m),point(v,j+1,m),point(v,j,m)]
       if(m<0)q.reverse()
       face(q,[blue,i%3===0?0x443862:0x33284e,blue][j])
       if(j!==1&&m===1){
        const k=j===0?0:3,a=[point(u,k,1),point(v,k,1),point(v,k,-1),point(u,k,-1)]
        face(a,k?light:blue);face([...a].reverse(),k?light:blue)
       }
      }
      for(const k of [-1,1])box(k*.82,-3.82,6.74,.33,1.24,1.24,blue,pi/4,pi/4)
     }
    },(g,t,a)=>g.rotation.x=m===1?-.93-.24*(pose(a).block||0):-.41-.37*(pose(a).wind||0))
   },(g,t,p)=>{g.rotation.x=m===1?-.14-.3*(p.block||0):-.07-1.17*(p.wind||0)+.32*(p.slash||0);g.rotation.z=m===1?.13-.46*(p.block||0):-.18-.63*(p.wind||0)+.81*(p.slash||0)})
  },(g,t,p)=>{g.rotation.x=.05+.028*sin(3*t)+.25*(p.slash||0);g.rotation.y=.68*(p.wind||0)-.66*(p.slash||0)-.22*(p.block||0)})
 }




 function humanoid(undead){
  const P=undead?S:I,A=undead?K:S
  box(0,12.76,0,6.87,7.53,4.32,P[2]);box(0,15.48,-.41,7.63,3.88,4.64,A[1])
  box(0,9.37,-.31,7.45,1.44,4.68,A[1]);box(0,9.4,-2.76,2,1.72,.69,P[4]);gem(0,13.85,-2.73,1.87,P)
  mirror(m=>{
   for(let j=0;j<3;j++)box(m*2.39,15.6-j*1.41,-2.59,2.7,.74,.96,undead?B[3]:P[4],m*.21)
   box(m*3.05,11,0,1.42,3.11,4.87,P[3])
   box(m*2.38,8,.64,3.14,2.63,4.96,A[2],m*.16)
   part(m<0?'boot_L':'boot_R',m*1.85,8.48,0,()=>{
    box(0,-3.32,0,3.15,7,3.34,P[1])
    box(0,-4.89,0,3.48,3.65,3.68,A[2]);box(0,-7.07,-.48,3.57,2.3,4.7,P[1])
    box(0,-6.29,-1.27,3.7,.72,3.39,P[4]);box(0,-7.91,-.6,3.68,.74,4.81,P[3])
   },(g,t,a)=>g.rotation.x=m*(undead?.09:.4)*a*sin(t*7))
   part('pauldron'+m,m*5.2,15.96,0,()=>{
    box(0,-2.47,0,3.18,7.15,3.19,P[1]);box(0,-.26,0,4.44,3.02,4.63,A[2],m*.11)
    box(0,.99,-.01,4.1,.81,4.68,P[4],m*.11)
    box(0,-1.61,0,4.56,.84,4.79,P[3],m*.11)
    part(m<0?'hand_L':'hand_R',0,-4,0,()=>{
     box(0,-1.85,0,3.62,3.97,3.61,A[2]);box(0,-2.86,0,3.9,.81,3.89,P[4]);box(0,-4.28,-.04,3.41,2.37,3.47,undead?B[3]:P[3])
     if(undead&&m===1){
      box(0,-4.36,-1.6,1.44,1.49,4,K[1]);box(0,-4.39,-3.76,5.9,1.01,1.15,G[3]);box(0,-4.31,-8.33,2.76,.94,8.24,S[3]);box(0,-4.33,-12.51,1.68,.87,2.26,S[4]);box(0,-4.32,-8.97,.87,1.19,9.69,S[5])
     }
    },(g,t,a)=>g.rotation.x=.15+.11*sin(t*2+m)+a*.21)
   },(g,t,a)=>{g.rotation.x=.1+m*sin(t*2.6)*.08+(undead?(m===1?1.32:.63):.86)*a;g.rotation.z=m*(.18+.15*a)})
   for(let i=0;i<3;i++){
    part('cloak'+m+'_'+i,m*(.71+i*1.34),15.88,2.51,g=>{
     const h=13-i*1.47
     box(0,-h/2,0,1.62,h,1.1,P[i+1])
     box(0,-h+.61,.48,1.64,.55,.41,P[5])
     box(0,-h*.55,.6,.51,1.42,.34,P[4])
    },(g,t,a)=>{g.rotation.x=-.14-.058*sin(t*2.81+i*.43)-a*.3;g.rotation.z=m*(.045+i*.01)})
   }
  })
  gem(0,13.43,4.35,2.2,G)
  part('hood',0,19.84,-.14,()=>{
   if(undead){
    skull(0,.1,0,B,.99);mirror(m=>box(m*1.7,.3,-3.98,1.44,.72,.44,S[4]))
    box(0,3.18,0,7.21,1.65,6.67,K[2]);box(0,3.76,0,6.24,1.11,6.82,S[3])
    gem(0,3.15,-3.8,1.8,S);mirror(m=>box(m*2.81,4.25,.27,1.04,3.1,1.7,K[4],-m*.29))
   }else{
    box(0,.58,.67,7.62,7.22,7.52,I[2]);box(0,.3,-2.23,6.63,6.46,3.08,I[1])
    box(0,3.59,-1.76,7.9,1.59,5.59,I[4]);box(0,4.39,.6,6.91,1.04,6.5,I[3])
    mirror(m=>{box(m*3.62,.21,-2.01,1.31,6.55,4.46,I[4],m*-.08);box(m*3.02,-1.7,-1.1,1.03,3.21,5.73,S[3])})
    box(0,3.51,-4.67,1.34,1.32,.57,G[4],pi/4);box(0,3.51,-4.98,.82,.82,.25,I[5],pi/4)
    eye(0,.64,-3.67,4.16,I);box(0,-1.84,-2.91,6.22,2.22,2.55,S[2]);box(0,-1.37,-3.3,6.33,.68,2,S[4])
   }
  },(g,t,a)=>{g.rotation.x=.062*sin(t*2)-a*.12;g.rotation.y=.19*sin(t*1.2)})
 }
 function sword(){
  if(id==='claw'){
   box(0,-9,0,1.42,8,1.35,V[0])
   for(let j=0;j<7;j++)box(0,-11.64+j*.88,0,1.55,.47,1.55,j%2?K[2]:V[2],.16)
   box(0,-13,0,1.96,1.96,1.67,V[2],pi/4)
   box(0,-5.58,0,8.5,1.32,1.7,K[1])
   for(let m of [-1,1]){
    box(m*3.54,-4.88,0,3.83,1.12,1.81,V[2],m*.57)
    box(m*4.86,-3.69,0,.59,2.38,1.25,V[4],-m*.28)
    box(0,-5.36,m*.84,2.93,2.93,.75,V[3],pi/4)
    box(0,-5.36,m*1.35,2.21,2.21,.46,V[0],pi/4)
    box(0,-5.36,m*1.64,.71,2.08,.32,V[5])
   }
   for(let m=-1;m<=1;m++)part('Talon_'+m,m*2.35,-4.94,0,()=>{
    const edge=(u,k)=>{
     const w=(1.03+.34*sin(pi*u))*(1-u**3)
     return vertex(m*(2.43*sin(u*2.48)+.48*u)+w*[-1,-.72,.28,.8,1][k],(19.32-3.04*abs(m))*u,2.12*u**3+.44*sin(5*u)+w*[0,.36,.66,.28,0][k])
    }
    for(let i=0;i<10;i++)for(let k=0;k<4;k++){
     const a=i/10,b=(i+1)/10,q=[edge(a,k),edge(a,k+1),edge(b,k+1),edge(b,k)]
     const c=[V[5],V[2],V[3],V[6]][k]
     face(q,c);face([...q].reverse().map(v=>vertex(v.x,v.y,4.24*(v.y/(19.32-3.04*abs(m)))**3+.88*sin(5*v.y/(19.32-3.04*abs(m)))-v.z)),c)
    }
   })
   return
  }
  if(id==='brand'){
   box(0,-9,0,1.36,7.7,1.34,K[0])
   for(let j=0;j<8;j++)box(0,-11.8+.8*j,0,1.52,.38,1.53,j%3?0x87362a:G[3],-.22)
   box(0,-13,0,2,2,1.7,G[3],pi/4);gem(0,-13,0,1.24,F)
   box(0,-5.7,0,7.8,1.27,1.65,G[2])
   mirror(m=>{
    box(m*3.13,-5,0,2.77,1.03,1.76,G[4],m*.52)
    box(m*4.27,-3.6,0,.81,2.65,1.23,G[3],-m*.28)
    box(m*4.67,-2.16,0,.77,1.35,.9,F[5],-m*.21)
    box(m*1.35,-4.32,0,.71,3.54,1.48,G[3],-m*.46)
   })
   const ys=[-5.5,-2.6,-1.7,6,9,11.8,14.4],width=[1.54,2.15,1.67,1.49,1.88,1.24,.015]
   for(let m of [-1,1])for(let n of [-1,1]){
    for(let i=0;i<6;i++)for(let j=0;j<4;j++){
     const v=(a,b)=>vertex(m*width[a]*[0,.13,.61,.8,1][b],ys[a],n*[.55,.52,.33,.23,0][b]*(a===6?.02:1))
     const q=[v(i,j),v(i,j+1),v(i+1,j+1),v(i+1,j)]
     if(m*n<0)q.reverse()
     face(q,[F[5],m===n?0x582133:0x351b2a,F[3],m>0?F[5]:F[4]][j])
    }
    for(let i=0;i<3;i++)box(m*.41,-1+i*3,n*.51,.17,1.08,.12,F[4],-m*.65)
    box(0,-5.3,n*.91,2.59,2.59,.52,G[4],pi/4)
    box(0,-5.3,n*1.24,2.12,2.12,.21,K[0],pi/4)
    box(0,-5.3,n*1.41,1.28,1.28,.22,F[4],pi/4)
    box(0,-5.3,n*1.54,.56,.56,.16,F[6],pi/4)
   }
   return
  }
  if(id==='blade'||id==='blade_sun'){
   const P=id==='blade'?I:G
   box(0,-9,0,1.42,7,1.45,K[0])
   for(let j=0;j<7;j++)box(0,-11.6+.83*j,0,1.58,.44,1.58,j%3?K[2]:G[3],.14)
   box(0,-12.86,0,2.24,2.24,1.81,G[3],pi/4);gem(0,-12.86,0,1.53,P)
   box(0,-5.7,0,8.48,1.36,1.81,G[2])
   mirror(m=>{
    box(m*3.67,-4.88,0,1.07,3.54,1.52,G[4],-m*.69)
    box(m*4.68,-3.47,0,1.32,1.32,1.47,P[5],pi/4)
    box(m*2.8,-6.69,0,.76,2.57,1.21,K[2],m*.39)
    box(m*1.14,-3.57,0,.67,3.95,1.64,G[4],m*.48)
   })
   const widths=[1.54,2.34,1.83,1.83,2.22,1.29,.04],ys=[-5,-2.3,.3,7.2,9.2,11.1,14.4]
   for(let i=0;i<6;i++)for(let m of [-1,1])for(let n of [-1,1]){
    const at=(j,r,h)=>vertex(m*r*widths[j],ys[j],n*h*(j===6?.03:1))
    function panel(r,z,R,Z,c){const v=[at(i,r,z),at(i,R,Z),at(i+1,R,Z),at(i+1,r,z)];face(m*n>0?v:v.reverse(),c)}
    panel(0,.68,.59,.56,K[1]);panel(.59,.56,.73,.45,P[4]);panel(.73,.45,1,0,m>0?K[5]:K[4])
   }
   for(let j=0;j<4;j++)mirror(m=>{
    box(m*.45,-.48+j*2.67,0,.34,1.57,1.42,P[5],-m*.63)
    box(m*.45,-1.47+j*2.67,0,.25,1.22,1.43,P[3],m*.76)
   })
   box(0,9,0,1.45,1.45,1.45,P[5],pi/4)
   gem(0,-5.51,0,2.78,P)
   return
  }
   const p={touch:I,runeStrike:G,claw:V,brand:F,blade:S}[id]
   box(0,-10,0,1.68,6.84,1.71,K[0])
   for(let i=0;i<4;i++)box(0,-12.17+i*1.26,0,1.8,.66,1.86,p[i%2?1:2],.14)
   box(0,-13.21,0,2.81,1.49,2.62,G[3]);gem(0,-13.27,0,1.44,p)
   box(0,-6.69,0,8.24,1.27,2.49,G[3]);box(0,-7.47,0,5.35,.91,2.42,G[2])
   mirror(m=>{
    box(m*4.11,-5.93,0,2.15,1.53,2.18,G[4],m*.48)
    box(m*4.85,-5.31,0,1.13,1.31,2.28,p[4])
   })
   gem(0,-6.41,0,2.8,p)
   for(let i=0;i<5;i++){
    const heights=[4,9,3,2,1],w=[4.25,3.77,3.01,2.17,1.05][i],h=heights[i],y=[-3.85,2.64,8.63,11.12,12.61][i]
    box(0,y,0,w,h,1.21,p[2]);box(0,y,0,w*.42,h*.98,1.47,p[4])
    mirror(m=>box(m*w*.43,y,0,w*.18,h,1.35,p[m===1?5:3]))
   }
   if(id==='runeStrike'){
    mirror(m=>{
     box(m*3.48,-5.12,0,.72,3.8,1.26,G[2],m*.46)
     box(m*2.88,-3.65,0,.72,.72,1.34,I[5],pi/4)
     for(let j=0;j<4;j++){
      box(m*.48,-2.33+j*2.79,0,.31,1.59,1.66,G[6],-m*.69)
      box(m*.48,-3.36+j*2.79,0,.29,1.46,1.65,I[4],m*.72)
     }
    })
   }else for(let i=0;i<4;i++)box(0,-2.71+i*2.69,0,.98,.98,1.58,p[6],pi/4)
   if(id==='claw'||id==='brand')mirror(m=>{for(let i=0;i<3;i++){box(m*(2.29+i*.77),-2+i*4,0,1.25,3.51-i*.69,.88,p[4],-m*.23);box(m*(2.91+i*.77),-.13+i*3.66,0,.66,1.48,.61,p[5],m*.19)}})
   if(id==='touch')mirror(m=>facets(m*1.79,-5,0,.99,5.21,I,m*1.55,5))
 }

 function ice(){
  if(id==='lance'){
   part('spear',0,0,0,g=>{
    g.rotation.x=-pi/2
    box(0,-8.51,0,1.49,14,1.49,I[2])
    mirror(m=>{box(m*.76,-8.65,0,.24,13.43,.77,I[5]);box(0,-8.65,m*.76,.77,13.43,.24,I[5])})
    for(let i=0;i<4;i++)box(0,-13+i*3.13,0,1.92,.74,1.93,I[4])
    // Four serrated vanes encase the cyan spine so the bevel reads even edge-on.
    spin(4,(a,i)=>{
     function point(x,y,z){return vertex(x*cos(a)-z*sin(a),y,x*sin(a)+z*cos(a))}
     for(const [tip,tail,width,root] of [[16,5.7,3.8,8.2],[11.3,.51,5,4.1],[6.3,-5.6,6.1,-.33],[.4,-7.95,3.35,-4.75],[-9.2,-15.5,2.13,-13.7]]){
      const start=point(0,tip,0),out=point(width,tail,0),end=point(0,root,0)
      for(let m of [-1,1]){
       const ridge=point(.32,root+1.02,m*(tip<0?.66:1.55))
       const inner=out.clone().lerp(ridge,tip<0?.32:.19)
       const f=(pts,c)=>face(m===-1?pts.reverse():pts,I[c])
       f([start,inner,out],m===1?6:5);f([start,ridge,inner],m===1?3:4)
       f([inner,end,out],3);f([ridge,end,inner],m===1?2:1)
       f([start,end,ridge],1)
      }
     }
    })
    facets(0,-6,0,2.2,21.5,I,0,4)
   })
   return
  }
  if(id==='wall'){
   function floe(i,x,z,w,h,d,lean,delay){
    const slant=(i%2?1:-1)*(.09+rng()*.13),base=rng()*.32-.16
    part('floe'+i,x,0,z,()=>{
     const ring=(y,r,l,k)=>[[-.5,-.6],[-.32,-1],[.37,-1],[.5,-.45],[.5,.57],[.28,1],[-.36,1],[-.5,.54]].map(([u,v])=>vertex(l+r*w*u,y+h*k*(u*slant+v*.035),v*d*r+base*y/h))
     const low=ring(0,1.08,0,0),mid=ring(h*.65,.98,lean*.52,.31),high=ring(h*.9,.83,lean,1),cap=ring(h*.963,.55,lean-w*.16*Math.sign(slant),.49)
     for(let j=0;j<8;j++){
      const n=(j+1)%8,c=[2,2,4,1,3,2,4,1][j]
      const A=low[j],B=low[n],C=mid[n],D=mid[j],E=high[n],F=high[j]
      face([A,D,B],I[c],.58)
      face([B,D,C],I[c],.9+i%3*.14)
      face([D,F,C],I[c+1],.81)
      face([F,E,C],I[c+1])
      face([F,cap[j],cap[n],E],I[4+j%3])
      face([cap[j],vertex(lean,h,0),cap[n]],I[5+j%2])
      face([A,B,vertex(0,0,0)],I[1])
      if(j===1||j===5){
       const glint=(u,v)=>A.clone().lerp(B,u).lerp(D,v).add(vertex(0,0,j===1?-.012:.012))
       face([glint(.72,.11),glint(.72,.92),glint(.83,.37)],I[4])
      }
     }
    },(g,t,act)=>{
     if(!act||typeof act!=='object'){g.position.y=0;g.visible=true;return}
     const smooth=v=>{v=max(0,min(1,v));return v*v*(3-2*v)}
     const p=smooth((act.age-delay)/.31),q=smooth((act.age-2.8+delay)/.54)
     g.position.y=-1.05*h*(1-p+q)
     g.visible=p>0&&q<1
    })
   }
   ;[17,20,19,24,21,22,16].forEach((h,i)=>floe(i,(i-3)*4.15,(i%3-1)*.39,5.25,h,2.1,(i-3)*.51+.43*sin(i*8),abs(i-3)*.049+(i<3?.021:0)))
   for(let j=0;j<2;j++)for(let i=0;i<8;i++)floe(7+j*8+i,(i-3.5)*3.58,(j?1:-1)*(2.1+rng()*.54),2.6+rng()*1.8,3.8+rng()*7,1.05,(i-3.5)*.51,.13+abs(i-3.5)*.037)
   return
  }
  if(id==='shard'){facets(0,-5,0,2,10,I,.8,5);return}
  if(id==='shatter'){spin(8,(a,i)=>part('prism'+i,3.1*sin(a),3.1*cos(a),i%3-1,g=>{g.rotation.z=-a;g.rotation.x=.21*(i%3-1);facets(0,0,0,1.3,4+i%3,I,0,4)}));gem(0,0,0,2.72,I);return}
  if(id==='circle'){
   spin(24,(a,i)=>{
    const h=(3.3+rng()*2.6+(i%3===0?2:0))*(1.09-.57*cos(a))
    const delay=.036*(i%3)+.052*(1+sin(a*4))
    part('iceFan'+i,11.3*sin(a),0,11.3*cos(a),g=>{
     g.rotation.y=a
     function blade(x,z,w,H,lean,tilt){
      const tier=(v,r)=>[[-1,0],[-.38,-.58],[.72,-.39],[1,.12],[.15,.62]].map(([u,d])=>vertex(x+lean*v+w*u*r,H*v,z+tilt*v+w*d*r))
      const A=tier(0,1),B=tier(.57,.82),C=vertex(x+lean,H,z+tilt)
      for(let j=0;j<5;j++){
       const n=(j+1)%5,k=[2,3,4,2,3][j]
       face([A[j],B[j],A[n]],I[k-1])
       face([A[n],B[j],B[n]],I[k])
       face([B[j],C,B[n]],I[k+1])
       face([A[j],A[n],vertex(x,0,z)],I[1])
       if(j===1||j===4){const off=vertex(0,0,j===1?-.012:.012);face([B[j].clone().add(off),C.clone().add(off),B[j].clone().lerp(B[n],.15).add(off)],I[6])}
      }
     }
     blade(0,0,1.22,h,.36+.6*sin(i*7),.33*h)
     blade(-1,-.37,.68,h*.63,-.71,.12*h)
     blade(.83,-.67,.52,h*.43,.69,-.39)
    },(g,t,act)=>{
     if(typeof act!=='object'){g.visible=true;g.position.y=0;return}
     const step=x=>{x=max(0,min(1,x));return x*x*(3-2*x)}
     const p=step((act.dt+.31-delay)/.24),q=step((act.dt-1.17+delay)/.57)
     g.position.y=-h*(1-p+q);g.visible=p>0&&q<1
    })
   })
   return
  }
  if(id==='focus'){ring(5.28,.6,0,I);spin(4,a=>{box(5.5*cos(a),5.5*sin(a),0,2.1,2.44,2.07,K[3],a+.24);box(5.11*cos(a),5.11*sin(a),0,.53,2.72,2.4,I[5],a)});gem(0,0,0,3.18,I)}
 }
 function rune(){
  if(id==='trap'){
   const smooth=v=>{v=max(0,min(1,v));return v*v*(3-2*v)}
   part('heart',0,0,0,g=>{
    g.rotation.x=-pi/2
    box(0,0,.37,5.9,5.9,.74,K[0],pi/4)
    box(0,0,.8,5.33,5.33,.23,G[3],pi/4)
    box(0,0,.96,4.94,4.94,.18,K[1],pi/4)
    gem(0,0,1.3,2.77,G)
    mirror(m=>box(0,m*3,1.22,.63,.63,.46,I[5],pi/4))
   },(g,t,a)=>{
    if(typeof a!=='object'){g.visible=true;g.position.y=0;return}
    g.visible=a.age>0&&a.dt<.06
    g.position.y=-2.5*(1-smooth(a.age/.15))+(a.dry?-2.5*smooth((a.dt+.32)/.32):0)
   })
   spin(8,(angle,i)=>{
    const r=7.1,odd=i%2
    part('lock'+i,r*cos(angle),0,-r*sin(angle),g=>{
     g.rotation.order='YXZ';g.rotation.y=angle;g.rotation.x=-pi/2
     box(0,0,.32,4.08,4.05,.64,K[0])
     box(.18,0,.69,3.98,3.68,.22,K[2])
     box(.19,0,.83,3.7,3.38,.13,K[0])
     box(2.07,0,.85,.39,4.24,.49,G[3])
     box(2.07,0,1.13,.21,3.12,.12,G[5])
     for(const m of [-1,1]){
      const rune=i%4,c=odd?I[5]:G[5]
      if(rune===0){
       box(.48,m*.58,1.02,.29,1.62,.24,c,-m*.77)
       box(-.17,0,1.04,2.58,.28,.21,c)
      }else if(rune===1){
       box(.4,m*.51,1.02,.28,1.49,.22,c,-m*.77)
       box(-.61,m*.51,1.02,.28,1.49,.22,c,m*.77)
      }else if(rune===2){
       box(.14,m*.58,1.02,1.62,.29,.22,c,m*.74)
       box(-.74,m*.98,1.02,1.11,.26,.23,c)
       if(m>0)box(-.13,0,1.04,2.46,.28,.23,c)
      }else{
       box(m*.54,0,1.03,1.53,.28,.22,c,.73)
       box(m*.99,-m*.54,1.02,.28,1.07,.23,c)
      }
      box(-2.01,m*1.28,.65,.56,.58,.73,G[3],pi/4)
     }
     box(-2.55,0,.6,.87,.87,.91,I[4],pi/4)
     if(!odd){box(2.33,0,.77,1.86,1.86,.51,G[2],pi/4);box(2.33,0,1.12,1.24,1.24,.32,G[5],pi/4)}
    },(g,t,a)=>{
     const active=typeof a==='object',dt=active?a.dt:-1
     const open=active?1-smooth((a.age-.037*i)/.27):0
     const life=.42+.05*(i%4),u=max(0,dt/life)
     const turn=angle+open*.41
     const radius=r+3.1*open+(!active||a.dry?0:8*u)
     g.visible=!active||(a.age>.037*i&&u<1)
     g.position.set(radius*cos(turn),active&&a.dry?-2*smooth((dt+.28)/.28):4*open+life*life*48*u*(1-u),-radius*sin(turn))
     g.rotation.y=turn+u*1.7;g.rotation.x=-pi/2+open*.91+u*4
     g.scale.setScalar(1-open*.99-smooth((u-.38)/.62))
    })
   },pi/8)
   return
  }
  if(id==='inscription'){
   box(-3,-3,0,4.4,3.21,4.53,I[1]);box(-3,-1.35,0,3.14,1.38,3.18,G[3]);box(-3,-.56,0,3.62,.45,3.6,I[4])
   gem(-3,-3,-2.46,1.53,I)
   part('quill',-1,0,0,g=>{
    g.rotation.z=-.61
    box(0,1.45,0,.52,11.86,.52,G[4])
    for(let i=0;i<6;i++)mirror(m=>box(m*.9,i*1.04+1,0,2.32,.86,.54,K[m>0?5:4],m*.51))
    box(0,7.37,0,.98,1.24,.57,K[6],.33)
   });return
  }
  if(id==='flow'){
   mirror(m=>{for(let i=0;i<18;i++){let a=i*.34;box(m*cos(a)*3.54,i*.69-6,m*sin(a)*3.54,.99,.97,1.6,I[i%3+3],0,0,-a)}});orb(0,0,0,1.85,G);return
  }
  if(id==='shield'){
   for(let i=-3;i<=3;i++){
    const h=14-abs(i)*1.12
    box(i*1.69,7-h/2,0,1.71,h,1.71,G[abs(i%2)+1])
    box(i*1.69,7-h,-.27,1.76,1.42,2.14,K[4])
   }
   box(0,7,0,11.89,1.26,2.24,K[4]);mirror(m=>{box(5.55*m,1.57,0,1,11,2.26,K[3]);for(let j of [-3,1,6])box(5.55*m,j,-1.26,.85,.85,.6,G[4])})
   gem(0,1,-1.28,5.58,K);spark(0,1,-3.22,3.41,I);return
  }
  if(id==='pulse'){
   // Paired angular runes frame a suspended amber core.
   spin(6,(a,i)=>part('sigil'+i,0,0,0,g=>{
    g.rotation.z=a
    for(const side of [-1,1]){
     box(5.24,side*1.08,0,.49,2.52,.62,G[4],side*.39)
     box(4.09,side*.69,.06,.32,1.63,.43,I[5],side*.52)
    }
    box(6.34,0,0,.97,.97,.74,G[5],pi/4)
    box(6.34,0,.4,.55,.55,.14,G[2],pi/4)
    box(6.34,0,-.4,.55,.55,.14,G[2],pi/4)
   },(g,t,w)=>g.rotation.z=a+.13*sin(t*4)*w))
   ring(2.84,.29,0,G,6);gem(0,0,0,2.08,G)
   return
  }
  const p=G
  if(id==='barrier'){
   const smooth=x=>{x=max(0,min(1,x));return x*x*(3-2*x)}
   const edge=[[0,8],[4.9,6.6],[7,4.4],[6.35,-1.7],[4.5,-4.55],[0,-8.25]]
   const bar=(x,y,X,Y,w,z,c)=>box((x+X)/2,(y+Y)/2,z,Math.hypot(X-x,Y-y),w,w*.79,c,Math.atan2(Y-y,X-x))
   for(let m of [-1,1])for(let i=0;i<5;i++){
    let [x,y]=edge[i],[X,Y]=edge[i+1];x*=m;X*=m
    const a=(x+X)/2,b=(y+Y)/2
    part('arch'+m+'_'+i,a,b,0,g=>{
     const beam=(k,w,z,c)=>bar(k*x-a,k*y-b,k*X-a,k*Y-b,w,z,c)
     beam(1,.68,0,K[1]);beam(1.038,.16,.28,G[4]);beam(.957,.13,.29,G[5]);beam(.857,.073,.12,I[4])
     box(0,0,.4,.75,.75,.31,G[3],pi/4);box(0,0,.61,.41,.41,.18,I[5],pi/4)
     if(i===2){
      for(let j of [-1,0,1]){
       let h=j*1.56
       bar(-m*.36,h+.41,-m*.86,h,.12,.43,G[5]);bar(-m*.86,h,-m*.43,h-.44,.12,.43,G[5])
      }
     }
     const geom=new T.BufferGeometry()
     geom.setAttribute('position',new T.Float32BufferAttribute([x-a,y-b,0,X-a,Y-b,0,-a,-b,-1.53],3));geom.computeVertexNormals()
     const pane=new T.Mesh(geom,new T.MeshBasicMaterial({color:i%2?0x36bcf7:0x2887c5,transparent:true,opacity:.18,depthWrite:false,side:T.DoubleSide}))
     pane.name='glass';g.add(pane)
    },(g,t,o)=>{
     const active=typeof o==='object',v=active?o.age:1,d=active?o.after:-1
     const build=1-smooth((v+.38-.038*i)/.225),broken=active&&o.broken
     const fall=smooth((d-.014*i)/(broken?.46:.49))
     const shift=build*.63+fall*(broken?.81:-.38)
     g.position.set(a*(1+shift),b*(1+shift)-build*3-(broken?fall*fall*6:0),build*2+fall*2)
     g.rotation.set(fall*(broken?1.7:0),m*(build*.9+fall*.94),m*fall*.54)
     g.visible=build<1&&fall<1;g.scale.setScalar((1-build)*(1-fall))
     g.children[0].material.opacity=(.17+(active?o.flash*.28:0))*(1-build)*(1-fall)
    })
   }
   for(let i=0;i<3;i++)part('charge'+i,(i-1)*1.62,6.19-.53*abs(i-1),.18,g=>{
    box(0,0,0,1.56,1.56,.54,K[0],pi/4);box(0,0,.34,1.27,1.27,.28,G[4],pi/4)
    gem(0,0,.61,1.02,I)
   },(g,t,o)=>{
    const active=typeof o==='object',f=active?smooth((o.age+.21)/.2)*(1-smooth(o.after/.22)):1
    g.visible=f>0;g.scale.setScalar(f)
    g.position.z=.18-(active?.5*(1-min(1,max(0,o.stock-i))):0)
    g.rotation.y=active?pi*(1-min(1,max(0,o.stock-i))):0
   })
   return
  }
  if(id==='old_guard'){
   spin(12,(a,i)=>box(4.41*cos(a),4.41*sin(a),0,3.81,2.79,1.02+i*.026,K[1+(i%2)],a))
   box(0,0,0,5.06,5.06,.92,K[1],pi/4)
   ring(6.23,.86,0,G);ring(5.15,.42,0,I);ring(1.81,.49,0,I,6)
   spin(6,a=>{
    box(3*cos(a),3*sin(a),0,2.58,.44,1.49,I[4],a)
    box(4.44*cos(a),4.44*sin(a),0,1.31,1.31,1.66,G[4],a+pi/4)
   })
   gem(0,0,0,2.46,I)
  }else{
   ring(6.34,.73,0,p,12)
   spin(6,a=>{box(5.2*cos(a),5.2*sin(a),0,2.28,.77,1.22,p[5],a);box(6.5*cos(a),6.5*sin(a),0,.9,1.41,1.5,G[4],a)})
   gem(0,0,0,3.6,G)
  }
 }
 function flames(){
  if(id==='trail'){
   for(let j=0;j<9;j++){
    const a=j*2.4,r=j?1.38+.85*(j%3):0
    const x=r*cos(a),z=r*sin(a)
    box(x,.15,z,1.8,.29,1.42,F[j%2?2:3],0,0,a)
    box(x,.32,z,1.4,.15,1.07,F[4],0,0,a)
    part('Tongue_'+j,x,.36,z,o=>{
     o.rotation.y=a
     const edge=(u,k)=>{
      const w=(j?1.06:1.55)*(1-u**1.4),b=k*pi/2
      return vertex(w*cos(b)+u*sin(6*u+j)*.58,u*(j?2.45+j%4:6.48),w*sin(b)+u*u*.85)
     }
     for(let k=0;k<4;k++)for(let l=0;l<5;l++){
      const u=l/5,v=(l+1)/5
      face([edge(u,k),edge(v,k),edge(v,k+1),edge(u,k+1)],F[[5,4,4,3,2][l]+(k===1?1:0)])
     }
    },(o,t,b)=>{const s=t*(6+j%4)+a+(b||0);o.scale.y=(.78+.22*sin(s)+.09*sin(2.4*s))*(1-.83*(b?.fade||0));o.rotation.z=.19*cos(s*.7)})
   }
   return
  }
  if(id==='heat'){
   orb(0,0,0,1.52,I)
   gem(0,0,1.03,1.9,I)
   for(let j=0;j<6;j++){
    const a=ta*j/6
    part('Cinder_'+j,0,0,0,o=>{
     o.rotation.z=a
     const edge=(u,s)=>{const b=.93*u+s*.34*sin(pi*u),d=1.48+2.42*u+.44*sin(pi*u)
      return vertex(d*cos(b),d*sin(b),s===0?1.18*sin(pi*u):-.34)}
     for(let k=0;k<6;k++)for(let s of [-1,1]){
      const u=k/6,v=(k+1)/6,q=[edge(u,0),edge(u,s),edge(v,s),edge(v,0)]
      if(s>0)q.reverse()
      face(q,[F[6],F[5],F[4],F[3],F[2],F[1]][k]);face([...q].reverse(),F[2])
     }
     box(2.11,-.26,0,.49,.49,.53,F[5],pi/4)
    },(o,t)=>{o.rotation.z=a+t*.65;o.scale.setScalar(.97+.06*sin(t*6+j))})
   }
   return
  }
  if(id==='meteor'){
   const geo=new T.IcosahedronGeometry(1,1),pos=geo.attributes.position
   for(let i=0;i<pos.count;i+=3){
    const tri=[0,1,2].map(j=>new T.Vector3().fromBufferAttribute(pos,i+j))
    const center=tri.reduce((a,b)=>a.add(b),vertex(0,0,0)).multiplyScalar(1/3)
    const depth=6.91+rng()*2.2,vent=i%27===0
    const ring=(s,d)=>tri.map(p=>{
     const v=p.clone().lerp(center,s).multiplyScalar(d)
     const b=1+.073*sin(v.x*1.6+v.y*.8)+.045*cos(v.z*2);v.multiplyScalar(b);v.x*=1.08;v.y*=.95;return v
    })
    const layers=[ring(0,6.5),ring(.08,6.54),ring(.15,6.72),ring(.19,depth),ring(.38,depth+.34)]
    const tint=[0xffe270,0xff8511,0xc53313,vent?0xff6512:0x742437]
    for(let n=0;n<4;n++)for(let j=0;j<3;j++){
     const a=layers[n],b=layers[n+1],k=(j+1)%3
     face([a[j],a[k],b[k],b[j]],tint[n],.81+rng()*.33)
    }
    face(layers[4],vent?0xffad29:[0x1b1829,0x382338,0x292034,0x4e2937][i%4],.75+rng()*.65)
   }
   geo.dispose()
   for(let i=0;i<11;i++){
    const a=ta*i/11
    part('Spall_'+i,0,0,0,()=>{const p=9.2+rng()
     box(p*cos(a),p*sin(a),sin(a*3)*2,.72,1.04,.91,i%3?0x522237:F[4],a,.48,a)
    },(o,t)=>{o.rotation.z=t*.49;o.rotation.y=.31*sin(t*3+i);o.scale.setScalar(.97+.046*sin(t*6+i))})
   }
   return
  }
  if(id==='flare'){
   orb(0,0,0,1.06,[F[2],F[3],F[4],F[5],F[6],F[6],F[6]])
   for(let j=0;j<12;j++){
    const a=j*ta/12,L=j%2?3.4:j%3?5:6.25
    part('Corona_'+j,0,0,0,o=>{
     o.rotation.z=a
     const edge=(u,s)=>{
      const r=.78+u*L,b=(j%2?.15:-.12)*u*u+s*(.25*(1-u)**1.4)
      return vertex(r*cos(b),r*sin(b),sin(u*pi)*(.8*cos(j*pi)+.48*(s===0))-u*u*.63)
     }
     for(let k=0;k<6;k++)for(let s of [-1,1]){
      const u=k/6,v=(k+1)/6,q=[edge(u,0),edge(u,s),edge(v,s),edge(v,0)]
      face(q,F[6-Math.floor(k*.65)-(s>0?0:1)]);face([...q].reverse(),F[5-Math.floor(k*.61)])
     }
    },(o,t)=>{o.rotation.z=a+.13*sin(t*5);o.scale.x=.92+.08*sin(t*9+j*2)})
   }
   return
  }
  if(id==='sun'){
   const geo=new T.IcosahedronGeometry(3.42,2),pos=geo.attributes.position
   for(let i=0;i<pos.count;i+=3){
    const tri=[0,1,2].map(j=>new T.Vector3().fromBufferAttribute(pos,i+j))
    const z=abs(tri[0].z)/3.42
    face(tri,z>.76?(rng()>.45?0xfffbc3:0xfff571):z>.42?0xffca33:0xff7611)
   }
   geo.dispose()
   for(let j=0;j<3;j++)part('Orbit_'+j,0,0,0,o=>{
    o.rotation.z=j*ta/3;o.rotation.x=1.12
    for(let i=0;i<32;i++){
     const a=i*ta/32
     box(5.1*cos(a),5.1*sin(a),0,.19,1.04,.18,i%5?F[4]:F[6],a)
    }
   },(o,t)=>{o.rotation.z=j*ta/3+t*.48;o.rotation.x=1.18+.23*sin(t*2+j)})
   for(let i=0;i<12;i++){
    const a=ta*i/12
    part('Prominence_'+i,0,0,0,o=>{
     o.rotation.z=a
     const edge=(u,s)=>vertex(3.13+(i%3?2.16:3.37)*u,.47*s*(1-u)+.87*sin(pi*u),s===0?.52:0)
     for(let k=0;k<6;k++)for(let s of [-1,1]){
      const u=k/6,v=(k+1)/6,q=[edge(u,0),edge(u,s),edge(v,s),edge(v,0)]
      face(q,F[5-Math.floor(k*.55)]);face([...q].reverse(),F[4-Math.floor(k*.42)])
     }
    },(o,t)=>{o.rotation.z=a-.33*t;o.scale.x=.94+.09*sin(t*7+i)})
   }
   return
  }
  if(id==='ember'){
   orb(0,0,-2,2.38,F)
   orb(0,0,-3.22,1.58,[...F.slice(4),F[6],F[5],F[6],F[6]])
   for(let j=0;j<7;j++){
    const a=j*ta/7,L=5+j*13%6
    part('Flame_'+j,0,0,0,o=>{
     o.rotation.z=a
     const edge=(u,s)=>{
      const r=1.18+1.53*sin(u*pi)+.66*u,b=.81*u+.18*sin(pi*u)+s*.39*(1-u*u)
      return vertex(r*cos(b),r*sin(b),-3.1+L*u+(s===0?-.44:0))
     }
     for(let k=0;k<6;k++)for(let s of [-1,1]){
      const u=k/6,v=(k+1)/6,q=[edge(u,0),edge(u,s),edge(v,s),edge(v,0)]
      if(s<0)q.reverse()
      face(q,F[5-Math.floor(k*.55)+(s>0?0:-1)]);face([...q].reverse(),F[3])
     }
    },(o,t)=>{o.rotation.z=a+.13*sin(t*9+j);o.scale.z=.91+.13*sin(t*13+j*3)})
   }
   return
  }
  if(id==='heat'){for(let i=-1;i<2;i++)box(i*3.33,-2,0,3.41,3,4.21,K[1],.17*i);box(0,-1,0,8,.84,4.6,F[3])}
  for(let i=-2;i<=2;i++){
   let h=8-abs(i)*1.84+i*.47
   const x=i*1.92
   box(x,h*.24,0,2.14,h*.57,3.3,F[2]);box(x+.41,h*.49,0,1.61,h*.96,2.44,F[3],-.13)
   box(x,h*.31,0,1.58,h*.67,3.48,F[4]);box(x-.11,h*.17,0,.97,h*.39,3.55,F[5]);box(x+1.07,h*.98,0,1.19,1.51,1.18,F[4],-.46)
  }
 }

 function dark(){
  if(id==='harvest'){
   part('Mask',0,1.05,0,()=>{
    const ys=[-2.24,-1.23,.86,1.91,2.38],rs=[.06,1.63,2.09,1.43,.2]
    const v=(j,i)=>vertex(rs[j]*cos(i*ta/8),ys[j],rs[j]*.77*sin(i*ta/8))
    for(let i=0;i<8;i++)for(let j=0;j<4;j++)face([v(j,i),v(j+1,i),v(j+1,i+1),v(j,i+1)], [0x204680,0x231649,0x4c3392,0xa478fb][j],.87+.09*(i%3))
    mirror(m=>{
     box(m*.79,.09,1.51,1.03,.37,.27,0xaaffff,m*.34)
     box(m*1.52,-.65,1.03,.34,1.83,.5,0x66deff,-m*.53)
     box(m*1.89,1.68,.17,.64,2.38,.83,0x8852d1,-m*.44)
     box(m*2.35,2.96,.21,.34,1.11,.45,0xc0fffe,m*.08)
    })
    gem(0,1.18,1.41,.84,S)
   },(o,t)=>o.rotation.y=.18*sin(t*4))
   for(let j=-2;j<=2;j++){
    part('Wisp_'+j,j*1.04,.39,-.18,o=>{
     for(let i=0;i<5;i++){
      const w=(1-i*.17)*.88
      box(j*.16*sin(i),-i*(1.15-.13*abs(j)),-.12*i*i,w,1.33,w, [0x744bde,0x438de5,0x4ad9ff,0x75fff9,0xc4ffff][i],j*.084,i*.18)
     }
    },(o,t)=>{o.rotation.z=.21*sin(5*t+j*.8)+j*.17;o.rotation.x=.18*cos(t*5+j*.7);o.scale.y=.94+.09*sin(t*6+j)})
   }
   return
  }
  if(id==='drain'){
   part('Pulse',0,0,0,()=>{
    const ys=[-3.1,-1.7,.26,1.48,2.4,3.98],rs=[.01,1.74,2.18,1.54,.8,.01]
    const v=(j,i)=>vertex(rs[j]*cos(i*ta/8),ys[j],rs[j]*sin(i*ta/8))
    for(let i=0;i<8;i++)for(let j=0;j<5;j++)face([v(j,i),v(j+1,i),v(j+1,i+1),v(j,i+1)],[0x9e1255,0xe71963,0xff4274,0xff86ac,0xffddda][j],.67+.12*(i%4))
    box(-.66,.53,2.02,.37,1.15,.22,0xffefce,-.17)
    box(-.36,1.38,1.58,.27,.39,.21,0xffc7d7)
   },(o,t)=>o.scale.setScalar(.91+.1*Math.max(0,cos(t*9))**4))
   for(let m of [-1,1])part('Talon_'+m,0,-4,0,()=>{
    const points=[[0,-.96],[2.12,.73],[3.3,2.76],[3.46,4.86],[2.56,6.3],[2.64,7.99]]
    for(let j=0;j<5;j++){
     const [a,b]=points[j],[c,d]=points[j+1],rot=-m*Math.atan2(c-a,d-b)
     const bar=(w,z,tint)=>box(m*(a+c)/2,(b+d)/2,z,w,Math.hypot(c-a,d-b)+.21,.89,tint,rot)
     bar(1.13-.14*j,0,V[1]);bar(.44-.052*j,.27,V[j===4?5:3])
     if(j===2)box(m*3.92,4,.02,.65,2.47,.65,V[2],-m*.46)
    }
   },(o,t)=>o.rotation.z=m*(.045*cos(4*t)-.024))
   gem(0,-4.21,.42,1.66,V)
   return
  }
  if(id==='harvest'||id==='skull'){skull(0,0,0,id==='skull'?S:V);if(id==='harvest')mirror(m=>{box(m*2.52,4.6,0,1.3,3,1.37,V[3],-m*.48);box(m*3.47,6.51,0,.84,2,.73,V[4],m*.12)});return}
  if(id==='chains'||id==='shadeLink'){
   const single=id==='shadeLink'
   for(let j=0;j<(single?1:7);j++)part('Shackle_'+j,0,single?0:(j-3)*3.94,0,o=>{
    o.rotation.y=j%2?pi/2:0
    const c=[[-.84,2.52],[.84,2.52],[1.56,1.71],[1.56,-1.71],[.84,-2.52],[-.84,-2.52],[-1.56,-1.71],[-1.56,1.71]]
    for(let i=0;i<8;i++){
     const [a,b]=c[i],[x,y]=c[(i+1)%8],r=Math.atan2(y-b,x-a),l=Math.hypot(x-a,y-b)
     box((x+a)/2,(y+b)/2,0,l+.32,.94,.86,V[1],r)
     for(const m of [-1,1]){
      box((x+a)/2,(y+b)/2,m*.42,l+.17,.67,.16,i%2?V[3]:V[2],r)
      box((x+a)/2,(y+b)/2,m*.53,l*.88,.19,.085,V[4],r)
     }
    }
    for(const m of [-1,1]){
     box(1.55*m,0,0,1.27,1.27,1.24,V[2],pi/4)
     for(const z of [-1,1])box(1.55*m,0,z*.67,.61,.61,.19,V[5],pi/4)
    }
   })
   return
  }
  if(id==='hex'){
   const stroke=(x,y,X,Y,w,z,c)=>box((x+X)/2,(y+Y)/2,z,Math.hypot(X-x,Y-y)+.09,w,.45,c,Math.atan2(Y-y,X-x))
   for(let m of [-1,1]){
    for(let i=0;i<9;i++){
     const a=-1.05+i*.231,b=a+.231
     stroke(m*5.2*cos(a),5.2*sin(a),m*5.2*cos(b),5.2*sin(b),.71,0,V[2])
     stroke(m*5.24*cos(a),5.24*sin(a),m*5.24*cos(b),5.24*sin(b),.21,.36,V[4])
    }
    for(let s of [-1,1]){
     stroke(m*2.7,s*4.4,m*4.12,s*6.28,.51,0,V[4])
     stroke(m*.03,s*3.47,m*1.54,s*5.07,.42,.12,V[3])
     stroke(m*1.54,s*5.07,0,s*7.42,.39,.12,V[4])
     box(0,5.25*s,.41,1.08,1.08,.7,V[5],pi/4)
    }
   }
   part('Iris',0,0,0,()=>{
    for(let i=-6;i<=6;i++){
     const h=2.86*(1-(abs(i)/7)**1.62)
     box(i*.72,0,0,.76,2*h,1,V[0])
     for(let s of [-1,1])box(i*.72,h*s,.52,.78,.46,.64,V[4])
    }
    gem(0,0,.84,3.54,V)
    box(0,0,2.4,.78,3.21,.31,V[0])
    box(.52,.97,2.61,.62,.62,.22,V[6])
   },(o,t)=>o.scale.y=1-.87*Math.max(0,cos(t*2.68-1.6))**72)
   return
  }
  if(id==='legacyHex'){
   ring(5.41,.7,0,V,16);ring(3.35,.41,0,V,8)
   spin(4,a=>{box(5.23*cos(a),5.23*sin(a),0,5.08,.61,1.22,V[4],a);box(5.35*cos(a),5.35*sin(a),0,1.51,1.51,1.43,V[5],a+pi/4)})
   mirror(m=>box(m*1.12,-6.38,0,.54,3.59,.66,V[4],m*.37))
   gem(0,0,0,2.42,V);return
  }
  if(id==='veil'){
   part('Brooch',0,-2.16,0,()=>{
    box(0,0,0,2.31,2.31,.86,V[2],pi/4)
    gem(0,0,.51,2.4,V)
    box(0,0,1.42,.4,1.68,.22,V[6])
    mirror(m=>{box(m*1.52,.46,0,.53,2.52,.68,V[4],-m*.67);box(m*1.3,-1.2,0,.41,2.54,.48,V[3],-m*.41)})
   })
   for(const m of [-1,1])for(let j=0;j<8;j++){
    part('Mantle_'+m+'_'+j,m*(.79+.15*j),-2.24+.19*j,-.09*j,()=>{
     const edge=(u,k)=>{
      const w=(.38+.63*sin(u*pi))*(1-u**4)
      return vertex(m*((6.15+.52*sin(j*.7))*u+1.44*sin(u*pi)),u*(7.68-1.42*j)+w*k+.76*sin(5*u),1.8*u*u+.48*(k===0)+.34*sin(u*pi))
     }
     for(let l=0;l<8;l++)for(let k of [-1,1]){
      const u=l/8,v=(l+1)/8,q=[edge(u,0),edge(v,0),edge(v,k),edge(u,k)]
      const col=k===1?(l>5?0x9861ed:0x502890):(l>5?0x4c32af:0x171436)
      face(q,col);face([...q].reverse(),col)
      if(k===1){
       const a=q[2].clone().lerp(q[1],.12),b=q[3].clone().lerp(q[0],.12)
       const band=[q[3],q[2],a,b].map(p=>p.clone().add(vertex(0,0,.035)))
       face(band,l>5?0xf0bfff:0x9463ed);face([...band].reverse(),0x996afa)
      }
     }
    },(o,t,a)=>{
     const lock=a?.lock||0,open=a?.open??1
     o.rotation.z=m*(.05*sin(t*3-j*.65)+.13*(1-open)+lock*(.79-.055*j))
     o.rotation.y=m*(.14*sin(t*2.7+j*.52)-.47*lock)
     o.scale.setScalar(.05+.95*open)
    })
   }
   return
  }
  orb(0,0,0,3.42,V)
  for(let i=0;i<12;i++){const a=i*.52;box(4.11*sin(a),4.11*cos(a),.31*i,1.03,1.48,2.15,V[2+i%3],.3*i)}
 }
 function healing(){
  if(id==='star'){
   const sea=[0x112341,0x153c57,0x117d89,0x27c6bb,0x74ffdf,0xeeffda,0xffffff]
   ring(3.41,.52,0,L,24)
   ring(2.84,.29,.12,sea,16)
   part('Heart',0,0,.17,()=>{gem(0,0,0,3.54,L);gem(0,0,.78,2.77,sea);spark(0,0,1.98,1.34,L)},(o,t,a)=>o.scale.setScalar(.91+.065*sin(t*4)+.17*(a?.hit||0)))
   for(let j=0;j<8;j++){
    const a=ta*j/8
    part('Dawn_point_'+j,3.22*cos(a),3.22*sin(a),0,o=>{
     o.rotation.z=a
     const h=j%2?2.16:j%4?5.01:4.09
     for(let m of [-1,1]){
      const v=[vertex(-.38,0,.24),vertex(.88,m*1.14,0),vertex(h,0,.04),vertex(.98,0,1.09)]
      face(v,m>0?0xffefac:0xe6972f);face([...v].reverse(),0xbd6822)
      stroke(.78,m*.84,h,0,-.08,.22,.29,L[5])
     }
     gem(.86,0,1.04,.8,sea)
    },(o,t,b)=>{o.rotation.z=a+.036*sin(3*t+j);o.scale.x=(.83+.11*sin(t*3+j))*(b?.open??1)})
   }
   for(let i=0;i<4;i++)part('Orbit_'+i,0,0,-.53,o=>{o.rotation.z=i*pi/2
    for(let k=0;k<6;k++){
     const a=ta*k/32
     box(5.41*cos(a),5.41*sin(a),0,.19,1.12,.28,L[4],a)
    }
    gem(5.41,0,.1,.91,L)
   },(o,t)=>{o.rotation.z=i*pi/2+t*.66})
   return
  }

  if(id==='dawn'){
   const rose=[0x4d2142,0x972d4a,0xe04436,0xfa7625,0xffb335,0xffe189,0xffffda]
   part('Helios',0,0,0,()=>{
    for(let i=0;i<24;i++){
     const a=ta*i/24
     const v=(b,r,z)=>vertex(r*cos(b),r*sin(b),z)
     for(let k=0;k<4;k++){
      const b=a+ta/24,r=k*.8,h=(k+1)*.8
      face([v(a,r,1.3-k*.22),v(a,h,1.08-k*.22),v(b,h,1.08-k*.22),v(b,r,1.3-k*.22)],rose[6-k+(i%3===0&&k>0?1:0)])
     }
     face([v(a,3.2,.42),v(a+ta/24,3.2,.42),vertex(0,0,-1)],rose[4])
    }
    ring(3.64,.35,0,L,24)
    for(let j=0;j<20;j++){
     const a=j*ta/20
     part('Ray_'+j,3.98*cos(a),3.98*sin(a),0,o=>{
      o.rotation.z=a
      const len=j%2?1.82:j%5?3.29:4.19
      for(let m of [-1,1]){
       const q=[vertex(0,0,.26),vertex(.82,m*.51,0),vertex(len,0,.04),vertex(.84,0,.51)]
       face(q,m>0?0xfff1a2:0xff9a28);face([...q].reverse(),0xf37c31)
      }
      if(!(j%2))gem(len+.63,0,0,.54,L)
     },(o,t,a)=>o.scale.x=.03+.97*(a?.spread??1)*(.94+.09*sin(4*t+j)))
    }
   },(o,t,a)=>{o.rotation.z=.14*sin(1.7*t);o.position.y=-1.85*(1-(a?.spread??1))})
   mirror(m=>{
    for(let j=0;j<3;j++){
     const y=-3.3-.78*j
     stroke(m*.45,y,m*(6.9-j*1.41),y+.24,1.03,.37,.45,rose[5-j])
     gem(m*(7.43-j*1.41),y+.25,1.04,.59,L)
    }
   })
   spark(0,-4.21,1.33,1.67,L)
   return
  }

  if(id==='cleanse'){
   for(let j=0;j<12;j++){
    const a=ta*j/12
    part('Calyx_'+j,0,0,0,obj=>{obj.rotation.z=a;
     const point=(u,k)=>{
      const w=sin(pi*u)*(1.02+.46*u)
      return vertex(k*w,.82+(j%2?4.7:6.25)*u,.88*w*(k===0)+.59*u*u+(j%2?-.67:0))
     }
     for(let i=0;i<6;i++)for(let k of [-1,1]){
      const u=i/6,v=(i+1)/6,q=[point(u,0),point(u,k),point(v,k),point(v,0)]
      const c=(j%2?[0x063b50,0x098575,0x19bca6,0x40eacc,0xa7ffe6,0xffe491]:k>0?[0x179891,0x4bd5c3,0x9fffe9,0xc3fffb,0xfff8cf,0xffcf61]:[0x095b6c,0x1199a3,0x4aded2,0x70ffde,0xffe38b,0xffac31])[i]
      face(q,c);face([...q].reverse(),c)
     }
     gem(0,2.1,.95,.52,G)
    },(o,t,b)=>{o.rotation.order='ZXY';o.rotation.z=a;o.rotation.x=(j%2?-.8:.94)*(1-(b?.bloom??1))+.09*sin(t*4+j)})
   }
   ring(1.71,.56,1,G,12);gem(0,0,1.3,1.85,L)
   return
  }
  if(id==='spring'){
   for(let j=0;j<12;j++){
    const a=ta*j/12
    part('Reed_'+j,0,0,0,o=>{
     o.rotation.y=a
     const edge=(u,k)=>{
      const w=sin(pi*u)*1.44
      return vertex(4.66+u*2.39+sin(pi*u)*1.13,(j%2?2.54:4.71)*u*u+.43*w*(k===0),k*w)
     }
     for(let i=0;i<6;i++)for(let k of [-1,1]){
      const u=i/6,v=(i+1)/6,q=[edge(u,0),edge(u,k),edge(v,k),edge(v,0)]
      const c=(k===1?[0x145057,0x138778,0x17b49b,0x51e9be,0x8affda,0xeaffeb]:[0x0b3847,0x115668,0x146e78,0x209687,0x38bf9f,0x9eeea6])[i]
      face(q,c);face([...q].reverse(),c)
     }
     box(5.03,.22,0,1.39,.38,2.78,j%2?G[3]:L[4])
     box(5.28,.53,0,.68,.5,.68,L[5],pi/4)
    },(o,t,a)=>{o.scale.y=(.84+.13*sin(t*3+j))*(a?.grow??1)+.28*(a?.beat||0)})
   }
   for(let j=0;j<6;j++){
    const a=ta*j/6
    part('Dew_'+j,5.51*cos(a),3,5.51*sin(a),()=>{
     for(let k=0;k<6;k++){
      const v=i=>vertex(.55*cos(i*ta/6),0,.55*sin(i*ta/6))
      face([v(k+1),v(k),vertex(0,1.27,0)],k%2?0x92fff8:0xe1ffff)
      face([v(k),v(k+1),vertex(0,-.59,0)],0x3bd6e1)
     }
    },(o,t,a)=>{o.position.y=(3.47+.59*sin(t*3+j)+1.5*(a?.beat||0))*(a?.grow??1);o.rotation.y=t*2})
   }
   return
  }
  if(id==='light'){
   for(let j=0;j<8;j++){
    const a=ta*j/8
    part('Petal_'+j,0,0,0,o=>{
     o.rotation.z=a
     const edge=(u,k)=>{
      const w=sin(u*pi)*1.45
      return vertex((1.26+(j%2?4.01:5.72)*u),k*w,1.3*u*u+.48*(k===0)*sin(u*pi)-.8*(j%2))
     }
     for(let l=0;l<6;l++)for(const k of [-1,1]){
      const u=l/6,v=(l+1)/6,q=[edge(u,0),edge(v,0),edge(v,k),edge(u,k)]
      const c=k<0?[0x8c471b,0xc97925,0xf5a523,0xffcb49,0xffea86,0xffffff][l]:[0xffc635,0xffda73,0xffefb4,0xfff5cc,0xfff9df,0xffffff][l]
      face(q,c);face([...q].reverse(),c)
     }
    },(o,t,p)=>{o.rotation.order='ZXY';o.rotation.y=-.12*sin(3*t+j*.71)-1.12*(1-(p?.open??1));o.rotation.z=a+.06*cos(3*t+j*.74)})
   }
   part('Seed',0,0,.7,()=>{
    for(let i=0;i<8;i++){
     const v=j=>vertex(1.86*cos(ta*j/8),1.86*sin(ta*j/8),.44)
     face([v(i),v(i+1),vertex(0,0,3.55)],i%2?0x83ffde:0xe6fff6)
     face([v(i+1),v(i),vertex(0,0,-1.7)],0x49bcc8)
    }
    ring(2.07,.31,.05,L,12)
   },(o,t)=>o.rotation.z=t*.86)
   return
  }
  if(id==='guardian'){
   const ivory=[0x16637a,0x249d9c,0x54d8ca,0x91f4de,0xdffff4,0xfff7ce,0xffcf6a]
   gem(0,0,0,2.4,G);gem(0,0,.65,1.98,ivory)
   mirror(m=>part('Mantle_'+m,m*1.35,0,0,()=>{
    stroke(0,0,m*4.4,3.8,0,1.64,1.13,G[2])
    stroke(0,.35,m*4.4,4.14,.28,.59,1.19,G[5])
    for(let row=0;row<3;row++)for(let i=0;i<9-row;i++){
     const x=4.2-i*.43,y=3.82-i*.58,z=.14*i+row*.63
     const len=(11.9-.76*i)*(1-row*.276),lift=(7.4-i*1.83+.072*i*i)*(1-row*.25)
     part('Plume_'+m+'_'+row+'_'+i,m*x,y,z,()=>{
      const point=(u,k)=>{
       const w=(row?.76:.99)*[.42,.84,1,.97,.72,.44,.0][u]*k
       const v=u/6
       return vertex(m*(len*v-.32*w),lift*v-1.42*sin(pi*v)+w,.35*sin(pi*v)+.28*(k===0)+.29*v)
      }
      for(let j=0;j<6;j++)for(let k of [-1,1]){
       const q=[point(j,0),point(j,k),point(j+1,k),point(j+1,0)]
       const color=(row===2?[0x143055,0x13526a,0x17898b,0x35ccbc,0xffda73,0xfff1ad]:row?[0x16465b,0x178990,0x3acabb,0x71edda,0xa6ffed,0xfff2be]:ivory)[j]
       const v=k>0?1:.64
       face(q,color,v);face([...q].reverse(),color,v)
      }
      if(row===2)stroke(0,0,m*len*.46,lift*.46-1.27,.64,.18,.17,G[5])
     },(o,t,a)=>{
       const f=1-(a?.open??1)
       o.rotation.z=m*(.045*sin(t*3-i*.36)+f*(.57+i*.059)-.16*(a?.hit||0))
       o.rotation.y=-m*(.06*sin(t*3-i*.27)+.18*(a?.hit||0))
     })
    }
    gem(m*4,3.69,1.56,1.48,G);gem(m*4,3.69,2,1.06,ivory)
   },(o,t,a)=>{
    const f=1-(a?.open??1),h=a?.hit||0
    o.rotation.y=-m*(.15+.09*sin(2.6*t)+.83*f+.63*h)
    o.rotation.z=m*(.073*sin(2.6*t)-.46*f+.045*h)
   }))
   return
  }


  if(id==='artifact'){
   const jade=[0x072233,0x093647,0x10556a,0x148b93,0x39dfbe,0x89ffdc,0xf4ffec]
   gem(0,0,0,5.6,G);gem(0,0,1.3,4.7,jade)
   ring(1.13,.37,3.2,G,8)
   stroke(0,-.8,0,.8,3.34,.4,.32,0xffffbf)
   ring(1.27,.55,-.4,G,8)
   for(let m of [-1,1]){
    stroke(0,4,m*1.52,5.75,0,.54,.93,G[4])
    stroke(m*1.52,5.75,0,7,0,.54,.93,G[3])
    part('Quills_'+m,m*2.7,.1,0,()=>{
     for(let j=0;j<4;j++){
      const y=2.8-j*1.57,x=m*(4.1-.63*j)
      stroke(0,y-1.6,x,y+.83,-.4,1.49,1.2,G[3])
      stroke(0,y-1.53,x*.94,y+.63,.35,1.06,.54,0x132344)
      stroke(m*.45,y-1.29,x*.79,y+.34,.7,.32,.32,jade[5-j])
      gem(x,y+.83,.12,.74,G)
     }
    },(o,t,a)=>{o.rotation.z=m*(.64*(1-(a?.open??1))+.045*sin(t*3));o.position.x=m*(2.7+.66*(a?.open??1))})
   }
   for(let j=-1;j<=1;j++)part('Pendant_'+j,j*1.93,-3+Math.abs(j),0,()=>{
    const h=j?2:3.3
    box(0,-h/2,0,.29,h,.33,G[4]);gem(0,-h,0,j?.99:1.55,G);gem(0,-h,.34,j?.69:1.17,jade)
   },(o,t)=>{o.rotation.z=.14*sin(3*t+j)})
   return
  }
  if(id==='spring'||id==='cleanse'){
   spin(id==='spring'?8:4,(a,i)=>part('leaf'+i,0,0,0,g=>{
    g.rotation.y=a
    stroke(0,0,4.31,2.6,0,2.76,1.75,i%2?S[3]:L[4]);stroke(2.11,1.21,5.63,4.34,0,1.73,1.54,i%2?S[4]:L[5])
   }));spark(0,6,0,3.1,id==='spring'?S:L)
   return
  }
  spark(0,0,0,8,L)
  if(id==='dawn'){ring(4.45,.62,0,L);spin(8,(a,i)=>box(5.85*cos(a),5.85*sin(a),0,3.22,.81,1.44,L[4+i%2],a),pi/8)}
  else if(id==='star')ring(4.26,.49,0,L,16)
  else mirror(m=>box(m*2.2,0,0,.76,9,1.25,L[5],m*.67))
 }
 function other(){
  if(id==='forge'){
   box(0,-3,0,8.6,2.12,6.44,K[1]);box(0,-.8,0,5.44,4.88,4.26,K[2]);box(0,1.53,0,9.3,3,6,K[3]);box(0,3.07,0,10.38,.69,6.43,K[4]);box(-5.41,2.27,0,3,1.84,4.77,K[4]);box(-7.23,2.72,0,1.25,.84,2.81,K[5]);gem(0,.74,-3.11,2.6,G);return
  }
  if(id==='swap'){
    for(let i=0;i<2;i++){
     const P=i?I:S
     part('current'+i,0,0,0,g=>{
      for(let j=0;j<9;j++){
       const a=.32*j,r=5.9-.18*j
       box(r*cos(a),r*sin(a),.33*sin(a*2),1.36-.106*j,2.1-.057*j,.82,P[2+j%3],a)
       box((r+.48)*cos(a),(r+.48)*sin(a),.45+.33*sin(a*2),.22,1.66,.25,P[5],a)
      }
      gem(5.85,-.68,0,1.89,P)
      stroke(5.86,-1.47,4.41,-3.39,0,.81,.56,P[5])
      stroke(4.41,-3.39,4.32,-1.83,0,.46,.61,G[5])
     },(g,t)=>{g.rotation.z=i*pi-t*1.82;g.rotation.x=.16*cos(t*2+i*pi)})
    }
    gem(0,0,0,2.65,S);ring(2.84,.22,0,G,8)
    return
  }
  if(id==='recognition'){
    // Suspended iris and two independent eyelids.
    const C=id==='recognition'?S:I
    part('iris',0,0,0,()=>{
     ring(1.86,.34,0,C,8)
     box(0,0,0,2.38,2.38,.54,C[1],pi/4)
     box(0,0,.37,.64,2.67,.43,C[5])
     box(-.49,.62,.68,.52,.52,.3,C[6])
    },(g,t,o)=>{
     g.position.x=.29*sin(t*2.7);g.scale.y=typeof o==='object'?o.open:1
    })
    for(let n of [-1,1]){
     part('lid'+n,0,0,0,()=>{
      for(let m of [-1,1]){
       stroke(0,n*3.2,m*3.5,n*2.13,0,.58,.68,C[4])
       stroke(m*3.5,n*2.13,m*6.28,0,0,.56,.63,C[5])
       stroke(m*2.71,n*3.22,m*4.68,n*2.61,-.12,.27,.39,G[5])
       box(m*6.44,0,0,.88,.88,.78,G[4],pi/4)
      }
      box(0,n*3.92,0,1.05,1.05,.74,G[5],pi/4)
     },(g,t,o)=>g.scale.y=typeof o==='object'?o.open:1)
    }
    for(let m of [-1,1])part('plume'+m,6.56*m,0,0,()=>{
     for(let j=0;j<3;j++){
      const y=1.13-1.11*j
      stroke(m*.45,y,m*(3.52-.75*j),y+.92,-.19,.47,.42,j===0?C[5]:C[4-j])
     }
    },(g,t,o)=>{g.rotation.z=m*.13*sin(t*4);g.scale.x=typeof o==='object'?o.open:1})
    return
  }
  spin(6,(a,i)=>{const p=[I,G,S,F,V,L][i];part('stone'+i,4*cos(a),4*sin(a),0,g=>{g.rotation.z=a-pi/2;facets(0,-1.15,0,1.7,4.57,p,0,4)})})
  spark(0,0,0,2.7,I)
 }
 function winterCrown(bridge){
   const smooth=x=>{x=min(1,max(0,x));return x*x*(3-2*x)}
   function lift(delay,h){return (g,t,a)=>{
    if(typeof a!=='object'){g.visible=true;g.position.y=0;return}
    const rise=smooth((a.age-delay)/.25),fall=smooth((a.age-2.28+delay*.35)/.48)
    g.position.y=-h*(1-rise+fall);g.visible=rise>0&&fall<1
   }}
   // Interlocking irregular sheets share their boundary vertices.
   const rows=bridge?13:15,cols=bridge?5:4
   const grid=Array.from({length:rows+1},(_,i)=>Array.from({length:cols+1},(_,j)=>{
    const u=i/rows-.5,v=j/cols-.5,edge=!j||j===cols
    const l=3*u+((!i||i===rows)?0:(rng()-.5)*.11),w=v*(bridge?1.32:1.04)+(rng()-.5)*(edge?.16:.09)
    return vertex(bridge?w:l,.047+rng()*.024,bridge?-l:w)
   }))
   for(let i=0;i<rows;i++){
    const delay=bridge?i*.062:abs(i-7)*.036
    part('rime'+i,0,0,0,()=>{
     for(let j=0;j<cols;j++){
      const A=grid[i][j],B=grid[i][j+1],C=grid[i+1][j+1],D=grid[i+1][j],edge=j===0||j===cols-1
      const shade=edge?4:2
      face([A,B,C],I[shade],.67+rng()*.29);face([A,C,D],I[shade],.74+rng()*.35)
      const lo=v=>vertex(v.x,0,v.z)
      for(const [a,b] of [[A,B],[B,C],[C,D],[D,A]])face([a,lo(a),lo(b),b],I[2])
      face([lo(A),lo(D),lo(C),lo(B)],I[1])
      if(edge||rng()<.22){
       const n=vertex(0,.002,0)
       face([A.clone().add(n),B.clone().lerp(A,.82).add(n),C.clone().add(n)],I[5])
      }
     }
    },lift(delay,.076))
   }
   for(const side of [-1,1])for(let i=0;i<17;i++){
    const l=(i-8)*.16,w=(bridge?.67:.46)*side,h=bridge?.09+rng()*.19:(.39+rng()*.55+.41*(i%4===0))*(side>0&&abs(l)<.6?.46:1)
    part('talon'+side+'_'+i,bridge?w:l,0,bridge?-l:w,g=>{
     g.rotation.y=bridge?side*pi/2:side<0?pi:0
     const bend=bridge?.04:-.32*h,lean=bridge?0:l*side*.17
     const ring=(y,r,z,x)=>[[-1,0],[-.35,-1],[.85,-.54],[.93,.48],[0,1],[-.72,.57]].map(([u,v])=>vertex(x+r*u,y,r*v+z))
     const low=ring(0,.14,0,0),mid=ring(.38*h,.126,.078,lean*.66),neck=ring(.79*h,.061,bend*.32,lean),tip=vertex(lean,h,bend)
     for(let j=0;j<6;j++){
      const k=(j+1)%6,b=[2,3,2,4,3,2][j]
      face([low[j],mid[j],mid[k],low[k]],I[b-1])
      face([mid[j],neck[j],mid[k]],I[b]);face([mid[k],neck[j],neck[k]],I[b+1])
      face([neck[j],tip,neck[k]],I[b+2])
      face([low[j],low[k],vertex(0,0,0)],I[1])
     }
    },lift(bridge?(8+i)*.047:.45+abs(l)*.123+rng()*.061,h))
   }
 }
 switch(id){
 case 'lord_trap':case 'lord_bridge':winterCrown(id==='lord_bridge');break
 case 'wolf':spectralWolf();break;case 'bear':ursine();break
 case 'flock':
  for(let i=0;i<5;i++){
   const k=[0,-1,1,-2,2][i]
   const bird=part('raven_'+i,k*13,abs(k)*5,abs(k)*12,g=>{
    g.rotation.set(-.12,.1*k,-.12*k)
    g.scale.setScalar(i?.72:1);raven(i*2.39)
   },(g,t)=>{g.position.y=abs(k)*5+.67*sin(t*12.4+i*2.39)})
   bird.traverse(n=>{if(n!==bird)n.name='raven_'+i+'_'+n.name})
  }
  break
 case 'raven':raven();break
 case 'illusion':phantom();break
 case 'guard':sentinel();break
 case 'brand':case 'runeStrike':case 'touch':case 'claw':case 'blade_sun':case 'blade':sword();break
 case 'focus':case 'lance':case 'shatter':case 'wall':case 'circle':case 'shard':ice();break
 case 'old_guard':case 'pulse':case 'flow':case 'barrier':case 'inscription':case 'shield':case 'trap':rune();break
 case 'meteor':case 'sun':case 'flare':case 'ember':case 'heat':case 'trail':flames();break
 case 'shadeLink':case 'legacyHex':case 'hex':case 'skull':case 'drain':case 'harvest':case 'veil':case 'chains':dark();break
 case 'light':case 'dawn':case 'cleanse':case 'star':case 'guardian':case 'spring':case 'artifact':healing();break
 default:other()
 }
 for(let node of pieces){
  const g=new T.BufferGeometry(),raw=node.raw47
  g.setAttribute('position',new T.Float32BufferAttribute(raw.p,3));g.setAttribute('color',new T.Float32BufferAttribute(raw.c,3));g.setIndex(raw.i)
  g.computeVertexNormals();g.computeBoundingBox();g.computeBoundingSphere()
  const mesh=new T.Mesh(g,mat);mesh.name=id+'.'+node.name;node.add(mesh)
  if(id==='illusion'){
   const material=mesh.material=mat.clone()
   material.transparent=true;material.depthWrite=node.name==='cowl';if(node.name==='gaze')mesh.renderOrder=3
   const mist=node.name.startsWith('veil'),alpha=mist?.49:node.name==='cowl'?.94:.8
   const delay=mist?.08:['cowl','gaze'].includes(node.name)?.19:node.name.startsWith('leg')?0:.1
   material.opacity=alpha
   animations.push((t,o)=>{
    const fade=x=>{x=max(0,min(1,x));return x*x*(3-2*x)}
    material.opacity=alpha*(typeof o==='object'?fade((o.age+.32-delay)/.18)*fade((o.left+delay)/.29):1)
   })
  }
  if(id==='wolf'){
   const m=mesh.material=mat.clone()
   m.transparent=true;m.depthWrite=node.name==='skull'
   const alpha=node.name==='skull'?.77:node.name.startsWith('plume')?.44:node.name==='spine'?.53:.7
   m.opacity=alpha
   animations.push((t,o)=>m.opacity=alpha*(o?.alpha??1))
  }
  if(id==='flock'||id==='raven'){
   const m=mesh.material=mat.clone()
   const alpha=node.name.includes('crown')?.92:node.name.includes('quill')?.66:.78
   m.transparent=true;m.depthWrite=node.name.includes('crown');m.opacity=alpha
   animations.push((t,o)=>m.opacity=alpha*(o?.alpha??1))
  }
  if(id==='bear'){
   const m=mesh.material=mat.clone()
   m.transparent=true;m.depthWrite=node.name==='head'
   const alpha=node.name==='head'?.84:node.name==='hump'?.56:.69
   m.opacity=alpha
   animations.push((t,o)=>m.opacity=alpha*(o?.alpha??1))
  }
  if(id==='harvest'){
   const m=mesh.material=mat.clone()
   m.transparent=true;m.depthWrite=node.name==='Mask'
   m.opacity=m.depthWrite?.93:.54
  }
  if(id==='veil'&&node.name.startsWith('Mantle')){
   const m=mesh.material=mat.clone();m.transparent=true;m.depthWrite=false;m.opacity=.78
   animations.push((t,a)=>m.opacity=.74+.19*(a?.lock||0))
  }
  delete node.raw47
 }
 const bounds=new T.Box3().setFromObject(root,true),size=bounds.getSize(new T.Vector3()),factor=1.6/max(size.x,size.y,size.z)
 body.scale.setScalar(factor);body.position.copy(bounds.getCenter(new T.Vector3())).multiplyScalar(-factor)
 root.userData.rawUnit=factor;root.userData.height=size.y*factor;root.userData.width=size.x*factor;root.userData.depth=size.z*factor
 root.userData.pose=(time=0,action=0)=>{for(let f of animations)f(time,action)}
 root.updateMatrixWorld(true)
 return root
}
make.ids=ids;window.makeModel47=make
})()
