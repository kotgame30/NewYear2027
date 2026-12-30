function step27(x,t){
 const v=t-x.release,r=a=>{a=Math.min(1,Math.max(0,a));return a*a*(3-2*a)}
 const walk=r(v/1.55),run=r((v-.12)/2.22),out=r((v-2.85)/1.07)
 const cam=-4.15+4.15*walk,cx=.39*Math.sin(6.28*walk)
 const z=-7.28+3.99*run,px=.32*Math.sin(run*1.6)+(x.avoid?1.64*r(v/1.1):0)+out*1.52
 const dots=Array.from({length:15},(_,j)=>{
  const u=j/14
  return {x:.39*Math.sin(6.28*u),z:-4.38+4.15*u,age:v-1.55*(.5-Math.sin(Math.asin(1-2*u)/3))}
 })
 return {dots,cam,cx,walk,z,x:px,turn:.89*Math.sin(out*Math.PI),stride:run*6+out*3,on:dots.some(p=>p.age>=0&&p.age<4&&Math.hypot(p.x-px,p.z-z)<.59)}
}


'use strict'
function moment47(x,t){
 const a=x.charge,b=a+.34,c=Math.min(x.duration-.75,b+.68)
 return t<=0||t>=x.duration?['idle',0]:t<a?['charge',t/a]:t<b?['cast',(t-a)/.34]:t<c?['hold',(t-b)/(c-b)]:t<c+.7?['recover',(t-c)/.7]:['idle',0]
}
function build47(canvas){
 const T=THREE,{PI,sin,cos,min,max,abs,pow}=Math,tau=2*PI
 const V=(...a)=>new T.Vector3(...a),Y=V(0,1,0),Z=V(0,0,1)
 const renderer=new T.WebGLRenderer({canvas,antialias:true,powerPreference:'high-performance'})
 const scene=new T.Scene(),camera=new T.PerspectiveCamera(60,1,.02,110),world=winter47(scene)
 scene.add(camera)
 const crowd=[[-1.96,.14],[1.99,.23],[.59,1.56]].map(([x,z])=>{const m=world.target.clone();scene.add(m);m.visible=false;return {m,x,z}})
 const hands=makeHands47(camera),target=world.target,rig=camera.children.slice()
 const day=new T.DirectionalLight('#fff0cf',2);day.position.set(-3,6,3)
 const bounce=new T.PointLight(0xeeccff,0,.39),blast=new T.PointLight(0xeeccff,0,5)
 scene.add(new T.HemisphereLight('#cfebff','#806a93',1.8),day,bounce,blast)
 // Transparent planes follow the floor, avoiding full-screen flashes.
 const pools=[],tile=new T.PlaneGeometry(1,1)
 let poolsUsed=0
 function floorLight(p,r,c,v){
  if(v<.002||r<.001)return
  let g=pools[poolsUsed++]
  if(!g){
   const mat=new T.MeshBasicMaterial({map:world.glow,transparent:true,opacity:v,depthWrite:false,blending:T.AdditiveBlending})
   g=new T.Mesh(tile,mat);g.rotation.x=-PI/2;g.renderOrder=-1;scene.add(g);pools.push(g)
  }
  g.visible=true;g.position.set(p.x,.039,p.z);g.scale.set(r,r,1)
  g.material.opacity=v;g.material.color.set(c)
 }
 const backdrop=new T.Mesh(new T.PlaneGeometry(33,16),new T.MeshBasicMaterial({color:'#050d22',transparent:true,opacity:.81,depthWrite:false}))
 backdrop.material.onBeforeCompile=shader=>{
  shader.fragmentShader=shader.fragmentShader.replace('#include <opaque_fragment>', 'diffuseColor.a*=smoothstep(0.06,0.45,gl_FragCoord.y/resY);\n#include <opaque_fragment>')
  shader.fragmentShader='uniform float resY;\n'+shader.fragmentShader
  shader.uniforms.resY=screenH
 }
 const screenH={value:1}
 backdrop.position.set(0,1.35,-4.09);backdrop.renderOrder=-2;scene.add(backdrop)
 const cube=new T.BoxGeometry(1,1,1)
 function batch(bright){
  let b=new T.InstancedMesh(cube,new T.MeshBasicMaterial({transparent:true,opacity:bright?.87:.97,depthWrite:!bright,blending:bright?T.AdditiveBlending:T.NormalBlending,fog:false}),2600)
  b.count=0;b.frustumCulled=false;b.renderOrder=bright?4:1;b.instanceMatrix.setUsage(T.DynamicDrawUsage);scene.add(b);return b
 }
 const lights=batch(true),blocks=batch(false),tool=new T.Object3D(),color=new T.Color(),sprites=[],pool=new Map()
 const clamp=k=>Math.min(1,Math.max(0,k)),ease=k=>(k=clamp(k),k*k*(3-2*k)),mix=(a,b,k)=>a+(b-a)*k
 const noise=i=>{let a=sin(i*137.1+9.3)*44895.2234;return a-Math.floor(a)}
 let ng,nums
 function draw(b,col,intensity=1){
  if(b.count>=2600||intensity<.001)return
  tool.updateMatrix()
  b.setMatrixAt(b.count,tool.matrix);b.setColorAt(b.count++,color.set(col).multiplyScalar(intensity))
 }
 function mote(p,s,col,rot=0,value=1,solid=false,streak=1){
  if(s<.0002)return
  tool.position.copy(p);tool.scale.set(s,s*streak,s);tool.rotation.set(rot*.21,rot*.7,rot);draw(solid?blocks:lights,col,value)
 }
 function line(a,b,w,col,value=1,solid=false){
  if(w<=.0001||value<=0)return
  const d=b.clone().sub(a),len=d.length();if(len<.00001)return
  tool.scale.set(w,len+w*.23,w);tool.position.copy(a).lerp(b,.5);tool.quaternion.setFromUnitVectors(Y,d.normalize());draw(solid?blocks:lights,col,value)
 }
 function path(fn,n,w,c,v=1,solid=false){
  let a=fn(0)
  for(let i=1;i<=n;i++){let b=fn(i/n);line(a,b,typeof w==='function'?w(i/n):w,c,v,solid);a=b}
 }
 function ring(p,r,w,c,v,off=0,tilt=0,n=40,portion=1){
  if(r<.005||v<=0)return
  path(k=>{let a=k*tau*portion+off;return V(cos(a)*r,sin(a)*r*sin(tilt),sin(a)*r*cos(tilt)).add(p)},n,w,c,v)
 }
 function glow(p,r,c,v){
  if(v<.005||r<=0)return
  if(!sprites[ng]){let sp=world.halo(c,1,1,0,0,0);sp.renderOrder=3;scene.add(sp);sprites.push(sp)}
  let s=sprites[ng++];s.visible=true;s.position.copy(p);s.scale.setScalar(r);s.material.color.set(c);s.material.opacity=min(1,v)
 }
 function cross(p,r,c,v=1){
  if(r<=.0001)return
  line(p.clone().addScaledVector(Y,-r),p.clone().addScaledVector(Y,r),r*.16,c,v)
  line(p.clone().add(V(-r*.64,0,0)),p.clone().add(V(r*.64,0,0)),r*.15,c,v)
  glow(p,r*3,c,.44*v)
 }
 function model(id,p,s,ry=PI,rx=0,rz=0,action=0,ground=false){
  if(s<.0005)return null
  let i=nums[id]=(nums[id]||0)+1,k=id+i
  if(!pool.has(k)){let a=makeModel47(id);scene.add(a);pool.set(k,a)}
  const m=pool.get(k)
  m.visible=true;m.rotation.set(rx,ry,rz,'YXZ');m.scale.setScalar(s)
  m.position.copy(p);if(ground)m.position.y+=m.userData.height*s/2
  m.userData.pose?.(clock,action)
  return m
 }
 function finish(){
  for(let i=ng;i<sprites.length;i++)sprites[i].visible=false
  for(let b of [lights,blocks]){b.instanceMatrix.needsUpdate=true;if(b.instanceColor)b.instanceColor.needsUpdate=true}
  world.update(clock);renderer.render(scene,camera)
 }
 function resize(w,h,dpr){
  renderer.setSize(Math.round(w*dpr),Math.round(h*dpr),false);screenH.value=canvas.height;camera.aspect=w/h;camera.updateProjectionMatrix()
 }
 let clock=0
 function frame(x,t,view=null){
  poolsUsed=0;pools.forEach(g=>g.visible=false);clock=t;ng=0;nums={};lights.count=blocks.count=0;pool.forEach(m=>m.visible=false)
  const [ink,soft,deep,core]=program47.palettes[x.school]
  const focus=x.id==='focus'&&!view&&x.hits,interrupted=focus&&t>=x.fail
  const id=focus?'lance':x.id,k=x.school,[phase,u]=moment47(x,interrupted?x.fail*ease(1-(t-x.fail)/.46):t),inset=t-x.release,post=t-x.impact,flight=x.impact-x.release
  const travel=clamp(inset/flight),pct=ease(travel),power=interrupted?ease(x.fail/x.charge)*ease(1-(t-x.fail)/.13):ease(t/x.charge),end=ease((x.duration-t-.12)/.55)
  const alive=(start=0,fade=.18)=>ease((inset-start)/fade)*end
  const strike=['touch','runeStrike','claw','brand','rune_blade'].includes(id)
  const ally=k==='heal',near=id==="pyromancer"?7.3:id==="meteor"?7.1:id==='wolf'?4.24:id==="circle"?6.45:strike?2.36:5.0
  let hit=post>0?sin(min(PI,post*10))*Math.exp(-post*3):0
  if(['wall','focus','flow','barrier','veil','illusion','affinity','inscription','swap','artisan','spirit_lord','frost_lord','recognition'].includes(id)||ally)hit=0
  const launch=clamp(post/.37),push=id==='pulse'?x.push*(1-(1-launch)**2):0
  target.position.set(0,0,-near-push);target.rotation.set(-hit*.13,0,hit*.05)
  backdrop.visible=!!view
  if(id==='pulse'){
    target.position.y=.5*9.81*.37*.37*launch*(1-launch)
    target.rotation.x-=.19*sin(PI*launch)-.064*sin(PI*clamp((post-.37)/.21))
   }
   if(id==='trap'){
    const walk=x.testMode?0:ease((inset-.59)/1.21)
    target.position.z=x.testMode===1?-4.64:-6.15+2.69*walk
    target.position.y=.054*abs(sin(walk*PI*5))+.07*walk
    target.rotation.z=.041*sin(walk*PI*10)
    if(x.testMode===2)target.rotation.x=0
   }
   target.visible=!view
  if(id==='frost_lord'){
   target.visible=!view&&!x.bridge
   const walk=ease((inset+.88)/1.44)
   target.position.z=-6.1+2.42*walk
   target.position.y=.065*walk+.053*abs(sin(walk*PI*5))+.14*ease(post/.09)*ease((.32-post)/.23)
   target.rotation.z=.046*sin(walk*PI*10)-.09*sin(max(0,post)*21)*Math.exp(-max(0,post)*5)
   target.rotation.x=.18*ease(post/.13)*ease((.56-post)/.43)
  }
  if(id==="circle")target.position.set(-.65,0,-near-.89)
  for(const {m,x:dx,z} of crowd){
   m.visible=!view&&id==='circle'
   m.position.set(dx,0,-near+z);m.rotation.copy(target.rotation)
  }
  rig.forEach(r=>r.visible=!view)
  bounce.intensity=blast.intensity=0
  const swapping=id==='swap'&&!view&&!x.blocked,dest=x.dest||V()
  const move=swapping?ease(inset/flight):0,drift=dest.x*move
  const recoil=id==='swap'||interrupted||id==='recognition'?0:ease(inset/.09)*ease((.32-inset)/.23)
  camera.position.set(drift,1.52+.008*sin(2*t)+recoil*.013,.023*recoil)
  if(swapping){
   camera.position.z=dest.z*move
   camera.position.y-=.088*sin(PI*move)
   target.rotation.y=Math.atan2(dest.x,near+dest.z)*ease((post+.18)/.56)
  }
  if(id==='trail'&&!view){
   const s=step27(x,t)
   camera.position.z=s.cam;camera.position.x=s.cx;camera.position.y+=.023*sin(s.walk*PI*6)
   target.position.set(s.x,.042*abs(sin(s.stride*PI)),s.z)
   target.rotation.set(0,s.turn,.034*sin(s.stride*PI))
  }
  if(id==='meteor'&&!view&&post>=0)camera.position.y+=.063*sin(post*41)*Math.exp(-post*8)
  camera.lookAt(id==='spirit_lord'&&!view?-.59:id==='wolf'&&!view?-1.08:0,id==='wolf'&&!view?.94:id==='trap'&&!view?.73:id==='meteor'&&!view?1.05+1.4*ease(inset/.32)*ease(-post/.38):strike?1.18:id==='trail'&&!view?.59:1.28,id==='trail'&&!view?-6.65:-near);if(focus)for(const h of focus){
   const dt=t-h.at
   if(dt>=0&&dt<.36){
    const kick=sin(dt*29)*Math.exp(-dt*12)*ease((.36-dt)/.12)*(h.failed?1.7:1)
    camera.rotateX(.046*kick);camera.rotateZ(.029*h.side*kick)
   }
  }
  if(swapping){
   camera.rotateZ(.032*sin(PI*move))
   for(const h of x.shots){
    const d=t-h.at
    if(d>=0&&d<.36)camera.rotateX(.005*h.damage*sin(28*d)*Math.exp(-d*11))
   }
  }
  camera.updateMatrixWorld(true)
  const foot=V(0,.045,-near),chest=V(0,1.01,-near+.35),tip=V(0,1.73,-near+.35)
  if(view){
   const p=V(0,1.39,-2.65),s=view.zoom*min(1,camera.aspect)*1.23
   floorLight(p,3.8,ink,.65)
   ring(V(0,.105,-2.65),1,.016,ink,.68,0,0,36)
   ring(V(0,.105,-2.65),.9,.012,ink,.55,0,0,10)
   glow(p,3,ink,.53)
   const m=model(view.id||x.model,p,s,view.yaw,view.pitch,0,.75)
   if(m)m.rotation.set(view.pitch,view.yaw,view.roll,'ZXY')
   return finish()
  }
  if(id==='barrier'){
   hands.drop=x.drop;hands.kick=0
   for(const h of x.shots){const d=t-h.at;if(d>=0)hands.kick+=sin(min(PI,d*14))*Math.exp(-4*d)}
  }
  if(id==='spirit_lord')hands.call=x.orders.reduce((v,n)=>v+ease((t-n+.17)/.22)*ease((n+.61-t)/.56),0)
  if(id==='pyromancer'){hands.solar=ease((post+.07)/.16)*ease((.46-post)/.37);hands.fadeSun=ease(post/.82)}
  if(id==='hex')hands.consume30=x.combo?ease((t-x.start2)/.54)*ease((x.consume+.52-t)/.55):0
  if(id==='claw')hands.shadow32=x.marked
  if(id==='veil'){hands.drop34=x.impact;hands.kick34=x.quiet?0:ease((post+.14)/.18)*ease((.42-post)/.36)}
  if(id==='necromancer')hands.guard36=ease((t-x.order+.14)/.23)*ease((.32-post)/.64)
  if(id==='light')hands.self37=x.self
  const sources=id==='recognition'||id==='swap'&&x.blocked?hands(k,id,'idle',0,t):hands(k,id,phase,u,t),left=sources[0],right=sources[1]
  if(focus){
   const center=V(.43,1.32,-1.34),fade=ease(t/.205)*ease((min(x.release,x.fail+.13)-t)/.18)
   let pressure=0
   for(const h of focus){
    const dt=t-h.at,force=h.failed?1.36:1
    const origin=chest.clone().add(V(.31*h.side,.18,0))
    const parabola=q=>origin.clone().lerp(center,q).addScaledVector(Y,.38*q*(1-q))
    if(dt<0&&dt>-.269){
     const q=1+dt/.269,hot=h.hp>2?'#ff5531':'#ffaf50'
     const v=parabola(q)
     glow(v,.49*force,hot,.76)
     mote(v,.046*force,core,t*4)
     path(z=>parabola(max(0,q-(1-z)*.43)),17,z=>.026*force*z,hot,1.16)
    }
    if(dt>=0&&dt<.69){
     const flash=ease(1-dt/.19)
     pressure+=Math.sin(dt*32)*Math.exp(-dt*10)
     glow(center,.97,h.failed?'#ff6144':soft,.98*flash)
     for(let j=0;j<28;j++){
      const a=j*2.4,r=(.52+noise(j)*1.1)*dt*force
      const p=center.clone().add(V(cos(a)*r,r*sin(a)+dt*.46-3.8*dt*dt,dt*(noise(j+15)-.75)))
      const w=ease((.6-dt)/.41)
      if(h.failed&&j%4===0)model('shard',p,.077*w,a+t*8,a,t*9)
      else mote(p,.014*w,j%4?ink:'#ffb150',a+t*6,1,false,1.9)
     }
     if(!h.failed)ring(center,.18+.31*ease(dt/.37),.012*ease(1-dt/.34),soft,.81,0,PI/2)
    }
   }
   center.z+=.13*pressure
   model('focus',center,.229*fade*(1-.18*pressure),PI+.08*sin(t*7),0,.1*sin(t*6)+pressure*.33)
   glow(center,.69,ink,.5*fade)
   for(let j=0;j<7;j++){
    const q=(t*2.3+j/7)%1
    const p=right.clone().lerp(center,q).add(V(.058*sin(q*PI*2),.04*sin(q*PI),0))
    mote(p,.007*fade*sin(q*PI),soft,j+t)
   }
   if(interrupted&&t>=x.fail+.13)return finish()
  }
  function bolt(a,b,s,c,twist,amp=1){
   let m=24
   const dir=b.clone().sub(a).normalize(),side=dir.clone().cross(Y).normalize(),up=dir.clone().cross(side)
   const curve=(q,off)=>a.clone().lerp(b,q).addScaledVector(side,sin(q*twist+off)*s*sin(q*PI)).addScaledVector(up,cos(q*twist+off)*s*sin(q*PI))
   for(let j=0;j<2;j++)path(q=>curve(q,j*PI),m,q=>s*(.12+.1*sin(q*PI)),j?ink:c,amp)
   path(q=>a.clone().lerp(b,q),10,s*.15,core,amp*.84)
  }
  function sparks(p,dt,size,num,hot=false){
   if(dt<0||dt>1.8)return
   for(let j=0;j<num;j++){
    const a=j*2.39,b=noise(j+300),life=.38+noise(j+99)*.63,q=dt/life
    if(q>1)continue
    let r=size*(.05+(.55+b)*q),y=size*((noise(j+12)*1.9-(hot?.1:.48))*q-(hot?.38:1.45)*q*q),v=V(r*cos(a),y,r*sin(a)).add(p)
    if(v.y<.03)continue
    mote(v,size*.046*(1-q*q)*(.49+b),j%3?ink:soft,a+q*7,1.2-q*.51,j%5===1,hot?1.9:1)
    if(j%6===0)glow(v,size*.3,ink,.44*(1-q))
   }
  }
  function fountain(p,r,h,n,c=ink,dir=1,fade=1){
   for(let j=0;j<n;j++){
    let a=j*2.4+t*.6,q=(noise(j+20)+t*(.33+.47*noise(j+12)))%1,d=r*(.36+noise(j+31)*.67)*(1-q*.29)
    let pos=p.clone().add(V(cos(a)*d,h*(dir>0?q:1-q),sin(a)*d)),w=sin(PI*q)*end*fade
    mote(pos,(.018+.016*noise(j+82))*w,j%4?c:core,a+q,1.2,false,1.5)
    if(j%9===0)cross(pos,.085*w,c)
   }
  }
  function seal(p,r,time,vertical=false,n=8){
   if(r<.02)return
   const tilt=vertical?PI/2:0
   function point(a,b){return V(r*cos(a)*b,r*sin(a)*b*sin(tilt),r*sin(a)*b*cos(tilt)).add(p)}
   ring(p,r,r*.011,ink,.9,time,tilt,48)
   ring(p,r*.78,r*.009,soft,.88,-time,tilt,32)
   for(let i=0;i<n;i++){
    let a=time+i*tau/n
    line(point(a-.16,.77),point(a,.99),r*.016,soft)
    line(point(a+.16,.77),point(a,.99),r*.016,soft)
    line(point(a,.54),point(a,.88),r*.021,ink)
    mote(point(a,.78),r*.04,core,a)
   }
  }
  function burn(p,n=1,r=.46){
   if(n<.01)return
   floorLight(p,2.4,ink,n*.71)
   for(let i=0;i<38;i++){
    let q=(t*(1.22+.42*noise(i))+noise(i+9))%1,a=i*2.4,d=r*(.6+.5*noise(i+88))*(1-q*.58)
    let v=p.clone().add(V(cos(a+q)*d,q*(.42+.85*noise(i+600)),sin(a+q)*d))
    mote(v,n*(.14-.105*q),q<.34?soft:ink,q*.65,.82,false,1.5);if(i%6===0)glow(v,n*.85,ink,.7*(1-q))
   }
  }
  // Sample the hand at release, so a moving wrist cannot pull a projectile backwards.
  const atRelease=()=>{const v=hands(k,id,'cast',.48,x.release)[0].clone();hands(k,id,phase,u,t);return v}
  const focal=strike?right:left
  const aura=(id==="rune_blade"?ease((t-.31)/.22):power)*ease((.2-inset)/.2)
  if(aura>0&&id!=='light_archon'&&id!=='dawn'&&id!=='guardian'&&id!=='cleanse'&&id!=='artifact'&&id!=='spring'&&id!=='light'&&id!=='necromancer'&&id!=='chains'&&id!=='veil'&&id!=='harvest'&&id!=='claw'&&id!=='drain'&&id!=='hex'&&id!=='pyromancer'&&id!=='meteor'&&id!=='trail'&&id!=='heat'&&id!=='brand'&&id!=='swap'&&id!=='recognition'&&id!=='rune_blade'){
   bounce.position.copy(focal);bounce.color.set(ink);bounce.intensity=.047*aura
   const dual=['wall','circle','meteor','dawn','chains','guardian','barrier','frost_lord','veil','wolf','flock','spirit_lord','illusion','necromancer','light_archon'].includes(id)
   for(let c of dual?[left,right]:[focal]){
    glow(c,.29,ink,.74*aura)
    for(let i=0;i<24;i++){
     let q=(noise(i+7)+t*1.35)%1,a=i*2.4+t*4,d=.137*(1-q)+.016
     let v=c.clone().add(V(d*cos(a),d*sin(a),d*cos(a*.8)))
     mote(v,.009*sin(PI*q)*aura,i%3?ink:core,a,1.2)
    }
    if(!strike&&id!=='spirit_lord'&&id!=='flock'&&id!=='illusion'&&id!=='barrier'&&id!=='trap'&&id!=='frost_lord'&&id!=='pulse'){
     const n=k==='rune'?6:k==='frost'?3:k==='spirit'?2:k==='dark'?5:k==='heal'?4:7
     for(let i=0;i<n;i++)ring(c,.058*aura,.0019,i%2?soft:ink,.85,t*3+i*tau/n,1.2+.22*sin(t*4),8,.67/n)
     mote(c,.027*aura,soft,t*3,1)
    }
   }
  }
  if(id!=='swap'&&id!=='recognition'&&!interrupted&&inset>=0&&inset<.21)glow(focal,.45,soft,.7*(1-inset/.21))
  if(id==='veil'){
   const d=post,center=V(0,1.31,-1.62),rune=chest.clone().add(V(0,.04,.16)),violet='#a569ff',pink='#f399ff',amber='#ff9d35'
   const lock=x.quiet?0:ease((d+.28)/.29)*ease((.37-d)/.32),open=ease(t/.76)*ease((.48-d)/.42)
   if(open>0){
    const p=center.clone().add(V(0,-.17*(1-open),.07*lock))
    model('veil',p,(1.33-.19*lock)*ease(t/.45)*ease((.51-d)/.44),0,0,.018*sin(t*4),{lock,open})
    for(const hand of [left,right])glow(hand,.42,violet,.68*open)
    for(let i=0;i<38;i++){
     const a=i*2.4,v=(t*.56+noise(i))%1,s=i%2?1:-1
     const pos=p.clone().add(V(s*(.29+v*.74+.061*sin(t*5+a)),v*.91-.48+.15*sin(a),.12*sin(a)))
     mote(pos,.016*open*sin(v*PI),i%4?violet:pink,a,1,false,1.57)
    }
   }
   if(!x.quiet){
    for(let j=0;j<2;j++){
     const dt=d-j*1.61,from=rune.clone().add(V(j?.35:-.35,.17,0)),to=j?V(.06,1.41,-.29):center
     if(dt<0&&dt>-.67){
      const q=1+dt/.67,curve=u=>from.clone().lerp(to,u).add(V(0,.23*sin(PI*u),0))
      const p=curve(q)
      glow(p,.59,amber,.92);mote(p,.078,'#fff6bb',t*8)
      path(u=>curve(max(0,q-(1-u)*.27)),14,u=>.038*u,amber)
     }
     if(dt>=0&&dt<.41){
      glow(to,j?.39:1.55,j?'#f43929':pink,ease(1-dt/.31))
      if(!j)sparks(center,dt,.74,31)
      else for(const h of [left,right])glow(h,.55,'#ff4328',ease(1-dt/.33))
     }
    }
    if(d>=0&&d<6){
     const q=ease(d/.49),p=center.clone().lerp(rune,q)
     p.y+=.21*sin(q*PI)
     const f=ease((6-d)/.32)
     model('hex',p,(.21+.28*q)*f,0,0,(1-q)*1.13)
     glow(p,.96,violet,.62*f)
     if(q<1)for(let j of [-1,1])path(u=>center.clone().lerp(p,u).add(V(j*.15*sin(PI*u),.094*sin(tau*u),0)),16,u=>.023*u*sin(q*PI),pink)
     for(let i=0;i<6;i++)ring(rune,.49,.018,pink,ease(6-d-i)*q,i*PI/3,.5*PI,9,.128)
    }
   }
   return finish()
  }


  if(id==='chains'){
   const d=post,age=max(0,d),slow=x.immune?0:.35,walk=.73*(age-slow*min(2,age)),purple='#a25aff',pale='#f2bdff'
   target.position.set(-1.22+walk,.039*abs(sin(walk*PI*2)), -near+.22*walk)
   target.rotation.y=.38*ease(d/.47);target.rotation.z=.032*sin(walk*PI*2)
   const pos=target.position,mark=pos.clone().add(V(0,1.08,.46))
   if(x.marked&&d<.11){
    const w=ease((.11-d)/.22)
    model('hex',mark,.49*w,0,0,(1-w)*1.1);glow(mark,1.14,purple,.63*w)
   }
   for(const side of [-1,1]){
    const hand=side<0?left:right
    glow(hand,.38,purple,power*ease((.15-inset)/.28))
    const fixed=.73*min(age,x.immune?.085:2)*(x.immune?1:.65),a=V(side*2.69,.09,-3.94),b=V(-1.22+fixed+side*.33,.95+.16*side,-near+.22*fixed+.22)
    const release=x.immune?.085:2,loose=max(0,d-release),life=ease((.52-loose)/.34),reach=clamp(inset/flight)
    if(life<=0)continue
    const sigil=ease(t/.48)*life
    ring(a,.46*sigil,.023,purple,sigil,t,0,8)
    ring(a,.31*sigil,.016,pale,sigil,-t,0,4)
    glow(a,.86,purple,.62*sigil)
    const curve=u=>{
     const h=sin(PI*u),D=min(d,release),pull=ease((D+.09)/.34),p=a.clone().lerp(b,u)
     p.y+=h*(.86*(1-pull)-.13*pull+.19*sin(9*D)*Math.exp(-4*max(0,D)))
     p.x+=side*h*(.53*(1-pull)+.1*sin(6*max(0,D)+u*5))
     return p
    }
    if(reach>0){
     const n=28,pts=[curve(0)],len=[0]
     for(let j=1;j<=n;j++){pts.push(curve(j/n));len.push(len[j-1]+pts[j].distanceTo(pts[j-1]))}
     const total=len[n],pitch=.193
     for(let j=0;j*pitch<total*reach;j++){
      const dist=total*reach-j*pitch
      let k=1;while(k<n&&len[k]<dist)k++
      const dir=pts[k].clone().sub(pts[k-1]).normalize()
      const p=pts[k-1].clone().addScaledVector(dir,dist-len[k-1])
      const z=loose*(1+noise(j)*.38)
      p.y=max(.072,p.y+z*(.47+noise(j+15))-6*z*z)
      p.x+=side*z*(.17+.8*noise(j+33))
      const s=.185*life*ease(dist/.16)
      const m=model('shadeLink',p,s,0)
      if(m){m.quaternion.setFromUnitVectors(Y,dir);m.rotateY((j%2)*PI/2+.39+z*6);m.rotateX(z*(j%3-1)*5)}
      if(j%3===0)glow(p,.27,purple,.41*life)
     }
     if(d<0)glow(curve(reach),.54,pale,.82)
    }
    if(d>=0&&d<release+.21){
     const w=ease(d/.18)*ease((release+.21-d)/.24)
     for(let j=0;j<15;j++){
      const v=j*2.4+t*3
      mote(b.clone().add(V(.23*cos(v),.33*sin(v),.17)),.018*w,pale,v)
     }
    }
    if(loose>0)sparks(b,loose,.58,13)
   }
   if(d>=0){
    sparks(mark,d,.82,25)
    if(!x.immune&&d<2.22)for(let j=0;j<16;j++){
     const a=j*PI/8+t*.21,w=ease(d/.16)*ease((2.22-d)/.26),p=pos.clone().add(V(.55*cos(a),.92+.17*sin(a),.46*sin(a)))
     const m=model('shadeLink',p,.193*w,-a,0,PI/2)
     if(m)m.rotateY(j%2*PI/2+.25)
    }
    if(x.marked&&d<4){
     const w=ease(d/.22)*ease((4-d)/.29),p=pos.clone().add(V(0,2.25+.045*sin(t*5),0))
     for(let j=0;j<2;j++)for(let side of [-1,1])line(p.clone().add(V(side*.2,.12-j*.14,0)),p.clone().add(V(0,-.013-j*.14,0)),.038*w,j?purple:pale)
     glow(p,.65,purple,.51*w)
    }
   }
   return finish()
  }


  if(id==='necromancer'){
   const d=post,i=x.scenario,order=t-x.order,cast=i===1||i===2,evade=i===2?ease(order/.67):0
   const dest=V(-1.39,.04,-3.49),src=V(.63,1.08,-near+.44),mint='#5dffdf',lilac='#bf7aff'
   target.position.x=.63+2.01*evade;target.position.y=.054*abs(sin(evade*PI*4))
   if(i!==1)target.rotation.set(0,0,0)
   const suck=ease((inset+.36)/.36)
   if(inset<0)model('hex',src,.48*(1-suck),0,0,suck*1.7)
   for(let j=0;j<4;j++){
    const q=clamp((inset+.32-j*.045)/.57)
    const curve=v=>src.clone().lerp(dest,v).add(V(0,sin(v*PI)*(.43+j*.16),.14*sin(v*PI*2+j)*sin(v*PI)))
    path(u=>curve(u*q),15,u=>.023*u*sin(q*PI),j%2?mint:lilac)
    glow(curve(q),.58,lilac,sin(q*PI))
   }
   for(const h of [left,right])glow(h,.43,lilac,power*ease((.66-inset)/.64))
   const rise=ease(inset/.68),gone=ease((d-(i===3?0:.18))/.73),alive36=1-gone
   const block=i===0?ease((d+.56)/.44):0,wind=cast?ease(order/.51)*ease(-d/.21):0,slash=cast?ease((d+.21)/.25)*ease((.48-d)/.31):0
   const lunge=cast?ease((d+.36)/.38):0,step=.39*sin(lunge*PI*2)
   const foot36=dest.clone().add(V(1.09*lunge+.52*block,.062*abs(sin(lunge*PI*2)),-.77*lunge))
   const size=1.45,angle=-.49+ease((inset-.81)/.68)*2.65-.94*block
   const sig=ease((inset+.47)/.48)*alive36
   ring(dest,.88*sig,.022,lilac,sig,t*.4,0,12)
   for(let j=0;j<8;j++)ring(dest,.74*sig,.021,mint,sig,j*PI/4-t*.46,0,5,.075)
   floorLight(foot36,2.38,lilac,rise*alive36*.68)
   const contact=V(-.21,1.23,-3.52);if(rise>0&&gone<1){
    const g=model('guard',foot36,size,angle,0,0,{rise,block,wind,slash,step,breakup:gone},true)
    const body=g.children[0];g.position.copy(foot36).sub(body.position.clone().multiplyScalar(size).applyQuaternion(g.quaternion));g.position.y-=.24*(1-rise);if(i===0&&d<=.18)g.getObjectByName("Ward").getWorldPosition(contact)
    glow(foot36.clone().add(V(0,1.17,0)),.72,mint,.32*rise*alive36)
    if(gone>0)fountain(foot36,.67,1.92,36,lilac,1,sin(gone*PI))
   }
   if(i===0){
    const hit=contact
    if(d<0&&d>-.61){
     const q=1+d/.61,p=src.clone().lerp(hit,q)
     line(p,src.clone().lerp(hit,max(0,q-.29)),.049,'#ffb033')
     glow(p,.59,'#ff7111',.98);mote(p,.089,'#ffeb9e',t*7)
    }
    if(d>=0&&d<.68){
     sparks(hit,d,.95,32);glow(hit,1.74,mint,ease(1-d/.39))
     for(const h of [left,right])glow(h,.43,'#ff5325',.57*sin(PI*clamp(d/.46)))
    }
   }
   if(cast&&d>-.22&&d<.44){
    const q=ease((d+.22)/.29),w=ease((.44-d)/.41)
    path(u=>V(-.46+1.65*q*u,1.84-1.11*q*u+.21*sin(q*u*PI),-4.43+.64*sin(q*u*PI)),23,u=>.057*w*sin(PI*u),mint)
    if(i===1&&d>=0){sparks(src,d,.83,26);glow(src,1.34,lilac,w)}
   }
   return finish()
  }




  if(id==='spring'){
   const d=post,age=max(0,d),mint='#66ffe2',gold='#ffd77c',white='#efffff',teal='#20d7cb'
   const walk=ease((age-1.42)/2.31)
   target.position.set(1.38*walk-.56,.037*abs(sin(walk*PI*5)),-near+.43*walk)
   target.rotation.y=.39*sin(walk*PI)
   const base=V(target.position.x,.046,target.position.z),hub=base.clone().add(V(0,1.05,.34))
   const q=clamp(inset/flight),grow=ease(d/.51),fade=ease((x.total+.81-d)/.67)
   for(const h of [left,right]){
    const f=power*ease((.32-d)/.48)
    glow(h,.34,mint,f*.73)
    const curve=v=>h.clone().lerp(base,v).add(V((h===left?-1:1)*.39*sin(PI*v),.58*sin(PI*v),0))
    path(u=>curve(u*q),22,u=>.017*f*u,mint)
    glow(curve(q),.42,white,.66*f)
   }
   if(d<0)return finish()
   const n=min(x.total,Math.floor(age+1e-6)),dt=age-n,heal=n>0&&n<=20-x.hp0
   const beat=heal?Math.exp(-dt*5):0
   if(x.refresh&&age>2.42&&age<3.41){
    const u=ease((age-2.42)/.58),v=ease((3.41-age)/.41)
    const p=z=>base.clone().add(V(4.5*(1-z),2.3*(1-z)+.76*sin(PI*z),-.48))
    path(z=>p(z*u),25,z=>.043*v*z,gold)
    glow(p(u),.88,gold,v)
   }
   const size=.87*ease(d/.31)*fade
   model('spring',base,size,age*.31,0,0,{grow,beat},true)
   floorLight(base,2.52,teal,(.54+.34*beat)*grow*fade)
   ring(base,.64,.018,mint,.87*fade*grow,t,0,52)
   if(heal&&dt<.79){
    const v=ease(dt/.79)
    ring(base,.58+.65*v,.029*(1-v),gold,1-v,t,0,52)
    glow(hub,1.41,mint,.5*(1-v))
    for(let i=0;i<5;i++){
     const a=i*tau/5+t*1.1,r=.57
     cross(base.clone().add(V(r*cos(a),.51+v*1.64,r*sin(a))),.073*sin(v*PI),gold)
    }
   }
   for(let j=0;j<7;j++){
    const a=j*tau/7+.31*t
    const jet=u=>{const r=.49+.43*u
     return base.clone().add(V(r*cos(a+.16*u),.14+4*u*(1-u)*(.48+.19*sin(3*t+j)+.29*beat)*grow,r*sin(a+.16*u)))}
    path(jet,14,u=>.016*grow*fade*(1-.66*u),j%2?mint:teal,.82)
    const v=(age*1.54+noise(j))%1
    mote(jet(v),.039*grow*fade,white,a)
    for(let k=0;k<3;k++){
     const b=(v+k/3)%1
     mote(jet(1).add(V(.14*b*cos(a+k),.39*b*(1-b),.14*b*sin(a+k))),.022*fade*grow*(1-b),mint,a)
    }
   }
   return finish()
  }

  if(id==='light_archon'){
   const solo=x.solo,d=post,stop=x.cut,back=d-stop,age=max(0,d),gold='#ffbf47',milk='#fffbd2',mint='#64ffdc'
   target.visible=!solo
   const c=solo?V(0,1.52,-1.56):V(0,2.48,-4.92)
   const start=V(0,1.34,-1.38),f=ease(t/.66)*ease((.97-back)/.68),q=ease(inset/flight)
   const s=start.clone().lerp(c,q).add(V(0,.35*sin(q*PI)+.045*sin(t*3),0))
   const link=ease((d+.42)/.42)*ease((.47-back)/.47)
   const gain=x.manual&&x.take>0
   let hit=0
   const palms=[left,right].map((h,i)=>h.clone().add(V((i?1:-1)*.025,.211*h.z,0)));const threads=palms.map((h,i)=>u=>h.clone().lerp(s,u).add(V((i?1:-1)*.29*sin(PI*u),(-.19+.047*sin(t*4+u*5))*sin(PI*u),0)))
   for(let i=0;i<2;i++){
    const lineAt=threads[i],h=palms[i]
    glow(h,.27,gold,f*.67)
    path(lineAt,38,u=>.008*f*(1+.34*sin(9*u+t*4)),i?gold:mint)
    if(!solo&&gain&&back>=0&&back<.71){
     const u=ease(back/.71)
     path(z=>lineAt(max(0,u-(1-z)*.27)),18,z=>.031*z,mint)
     glow(lineAt(u),.42,mint,.79)
    }
   }
   for(let j=0;j<x.events.length;j++){
    const ev=x.events[j],a=d-ev.at,k=j?-1:1
    const p=solo?s:V(.31*k,1.16,-4.62)
    if(a>=-.53&&a<0){
     const u=1+a/.53
     const bolt=v=>p.clone().add(V((solo?1.69:4.23)*k*(1-v),.64*(1-v),0))
     path(w=>bolt(u-.29*(1-w)),14,w=>.034*w,'#ff5533')
     glow(bolt(u),.38,'#ff7338',.8)
    }
    if(a<0)continue
    hit+=Math.exp(-5*a)
    glow(p,.84,'#ff9944',Math.exp(-a*7))
    if(!solo){
     target.rotation.z=-k*.12*sin(min(PI,a*8))*Math.exp(-a*3)
     for(let n=0;n<ev.amount;n++){
      const u=ease((a-.115*n)/.88),i=(j+n)%2
      if(a<.115*n||u>=1||back>=0)continue
      const pt=z=>threads[i](1-z)
      path(w=>pt(max(0,u-.13*(1-w))),12,w=>.022*w,gold)
      cross(pt(u),.084-.043*u,milk);glow(pt(u),.46-.21*u,gold,.89)
     }
    }
   }
   model('star',s,(.18+q*(solo?.09:.47))*f,.23*sin(t*2),0,.12*sin(t*2.7),{open:.29+.71*q,hit})
   glow(s,(solo?.47:1.04)*f,gold,.41+.37*hit)
   if(!solo){
    floorLight(foot,2.1,gold,.47*link)
    path(u=>s.clone().lerp(tip,u),8,u=>.014*link,milk)
    if(gain&&back>.52){
     const v=ease((back-.52)/.97),w=sin(PI*v)
     glow(chest,1.78,mint,.63*w)
     ring(V(0,.09+v*1.94,-5),.88,.038*w,mint,w,t,.12,54)
     for(let i=0;i<23;i++){
      const a=i*2.4+t
      cross(V(.75*cos(a),.12+v*(1.46+noise(i)),.77*sin(a)-5),.067*w,i%2?milk:mint)
     }
    }
   }
   return finish()
  }



  if(id==='dawn'){
   const gold='#ffb439',white='#fff6bf',pink='#ff7955',mint='#72ffcc',d=post
   const rise=ease((t-.21)/1.62),burst=ease((d+.44)/.63),fade=ease((2.35-d)/.91)
   const sun=V(0,1.24+1.49*rise+.16*burst,-1.34-4.1*rise)
   const f=ease(t/.53)*fade
   model('dawn',sun,(.11+.91*rise)*f,0,0,0,{spread:burst})
   glow(sun,(.43+2.42*rise)*f,gold,.57*f)
   glow(sun,1.21*rise,white,.43*f)
   blast.color.set(gold);blast.position.copy(sun);blast.intensity=8*burst*fade
   const group=[null,crowd[0].m,target,crowd[1].m]
   for(let j=1;j<4;j++){
    const m=group[j];m.visible=x.life[j]>0
    m.position.set((j-2)*2.09,0,j===2?-5.34:x.far&&j===3?-6.34:-4.49)
    m.rotation.set(0,(2-j)*.29,0)
   }
   for(const [j,h] of [left,right].entries()){
    const k=j?1:-1,w=ease(t/.39)*ease((.08-d)/.73)
    glow(h,.32,gold,.62*w)
    path(u=>h.clone().lerp(sun,u).add(V(k*.33*sin(PI*u),.19*sin(u*PI),0)),20,u=>.013*w*sin(PI*u),gold)
   }
   for(let j=0;j<4;j++){
    if(!x.gain[j])continue
    const strong=x.life[j]<10,m=group[j],pos=m?m.position.clone():V(0,0,-1.21)
    const col=strong?mint:white,lead=ease((d+.54)/.54)
    for(const h of m?[pos.clone().add(V(0,2.01,.07))]:[left,right]){
     const arc=u=>sun.clone().lerp(h,u).add(V((h.x<0?-1:1)*.24*sin(PI*u),.29*sin(PI*u),0))
     if(lead>0&&d<1.13){
      const tail=ease((d-.48)/.65)
      path(u=>arc(tail+(lead-tail)*u),22,u=>.026*(1-tail)*(.36+.64*u),col)
      glow(arc(lead),m?.6:.21,col,.68*(1-tail))
     }
    }
    if(d<0)continue
    const v=ease(d/1.49),w=sin(PI*v)
    if(m){
     floorLight(pos,2.51,col,fade*.74)
     ring(pos.clone().add(V(0,.05,0)),.79,.019,col,fade,t,0,48)
     for(let i=0;i<(strong?2:1);i++){
      const a=i*PI+t*3
      path(u=>pos.clone().add(V(.64*cos(a-u*3),.12+2.05*v-.51*u*v,.64*sin(a-u*3))),22,u=>.039*w*(1-u),i?gold:col)
     }
     for(let i=0;i<19;i++){
      const a=i*2.4+t*.63,u=clamp((d-noise(i)*.56)/1.45)
      cross(pos.clone().add(V(.81*cos(a),.12+2.25*u,.81*sin(a))),.054*sin(PI*u),i%2?gold:col)
     }
    }else for(const h of [left,right])glow(h,.47,col,.68*fade)
   }
   if(d>=0){
    const u=ease(d/1.22)
    ring(V(0,.07,0),6*u,.042,gold,1-u,t,0,96)
   }
   return finish()
  }


  if(id==='guardian'){
   const self=x.self,sc=self?.265:1,d=post,mint='#77ffdf',gold='#ffd379',white='#ffffeb'
   target.visible=!self
   const c=self?V(0,1.39,-1.36):V(0,1.62,-near-.32)
   const f=ease(t/.48)*ease((.23-d)/.47),q=clamp(inset/flight)
   for(let i=0;i<2;i++){
    const h=i?right:left,k=i?1:-1
    glow(h,.27,gold,.78*f)
    const trace=u=>h.clone().lerp(c,u).add(V(k*.34*sin(u*PI),.46*sin(u*PI),0))
    path(u=>trace(u*q),20,u=>.017*f*u,mint)
    glow(trace(q),.42,white,f*.81)
   }
   if(d<0)return finish()
   const endAt=x.stop,fade=ease((endAt+.69-d)/.69),open=ease(d/.56)*fade
   let hit=0
   for(const [i,at] of x.events.entries()){
    const age=d-at,k=i%2?-1:1
    const a=V(k*.77,.05,1.53).multiplyScalar(sc).add(c)
    const bolt=u=>a.clone().add(V(k*4.9*(1-u),.83*(1-u),.31*(1-u)).multiplyScalar(sc))
    if(age<-.57||age>1)continue
    hit+=ease((age+.29)/.29)*ease((.57-age)/.57)
    if(age<0){
     const u=1+age/.57
     path(w=>bolt(u-.29*(1-w)),12,w=>.052*w*sc,'#ff8150')
     glow(bolt(u),.57*sc,'#ff7338',.78)
     mote(bolt(u),.092*sc,white,t)
    }else{
     const u=clamp(age/.72)
     glow(a,1.49*sc,gold,.96*Math.exp(-age*7))
     for(let j=0;j<18;j++){
      const b=j*2.4,r=(.36+noise(j))*u
      const p=a.clone().add(V(r*cos(b),r*sin(b)+.49*u-.79*u*u,.25*u).multiplyScalar(sc))
      mote(p,.054*sc*(1-u),j%2?white:gold,b+age*7)
     }
    }
   }
   model('guardian',c,3.64*sc*ease(d/.23)*fade,0,0,0,{open,hit})
   glow(c,2.34*sc,mint,.32*fade)
   if(!self)floorLight(foot,2.28,mint,.57*open)
   for(let j=0;j<32;j++){
    const u=(noise(j+18)+d*.54)%1,k=j%2?1:-1
    const p=c.clone().add(V(k*(.62+2.01*noise(j)-.38*u),1.37*noise(j)-1.38*u*u,.41*u).multiplyScalar(sc))
    cross(p,.046*sc*sin(u*PI)*open,j%3?mint:gold)
   }
   return finish()
  }



  if(id==='cleanse'){
   const self=x.self,ice=x.rank===2,d=post,age=max(0,d),gold='#ffce6b',mint='#55ffdc',ivory='#fffbdc'
   target.visible=!self
   const dest=self?V(0,1.34,-1.34):chest.clone().add(V(0,.14,.29))
   const sc=self?.26:1
   const q=clamp(inset/flight),seed=V(0,1.24,-1.14),endPt=dest.clone()
   const course=(v,k)=>seed.clone().lerp(endPt,v).add(V(k*.26*sin(v*PI),.23*sin(v*PI),0))
   const f=ease(t/.31)*ease((.23-d)/.45)
   for(const [i,h] of [left,right].entries()){
    const k=i?1:-1
    glow(h,.27,mint,.66*f)
    path(u=>h.clone().lerp(seed,u).add(V(.06*k*sin(u*PI),.064*sin(u*PI),0)),14,u=>.009*f*sin(u*PI),gold)
    if(q>0&&d<.23)path(u=>course(q*(.12+.88*u),k),22,u=>.012*f*u,ivory)
   }
   const show=ease(t/.25)*ease((1.36-d)/.66)
   const pos=course(q,0),bloom=ease((d+.07)/.45),sink=self?0:ease((d+.06)/.46);pos.y-=1.01*sink;pos.z-=.64*sink
   model('cleanse',pos,(.128+.31*q*q*(self?.12:1)+.54*bloom*sc)*show,.16*sin(4*t)*(1-sink),.06-1.54*sink,.87*q+.44*age,{bloom})
   glow(pos,(.31+q*sc)*show,mint,.41*show)
   for(let j=0;j<21;j++){
    const a=2.4*j+t*1.6,v=(noise(j)+min(t,x.impact)*.59)%1,r=.56+.12*sin(4*j)
    const b=dest.clone().add(V(r*cos(a),1.85*v-.95,.36*sin(a)-.09).multiplyScalar(sc))
    if(d>0)b.lerp(dest,ease(d/.31))
    const z=sc*(1-ease(age/.32))
    if(z>0){mote(b,.056*z,'#a4ea31',a);glow(b,.26*z,'#90ea2e',.38)}
   }
   for(let j=0;j<12;j++){
    const a=j*tau/12+.2*t,k=ice?clamp(age/.66):0
    const band=u=>dest.clone().add(V((.68+.54*k)*cos(a+u),-.77+.09*sin(a*3)+k*(.61+.28*sin(j*2))-k*k, (.66+.52*k)*sin(a+u)-.34).multiplyScalar(sc))
    if(k<1){
     line(band(0),band(.45),.066*sc*(1-k),'#719edf',1,true)
     mote(band(.2),.069*sc*(1-k),'#b6eaff',a+k*6)
    }
   }
   if(d>=0){
    const v=ease(d/1.04),w=sin(PI*v)
    if(w>0){
     const center=dest.clone().add(V(0,(-1+2.35*v)*sc,-.26*sc))
     ring(center,.87*sc,.028*w*sc,ivory,w,t,.12,52)
     for(let i=0;i<3;i++){
      const a=i*tau/3+v*5
      path(u=>center.clone().add(V(.86*cos(a-u),-.44*u,.86*sin(a-u)).multiplyScalar(sc)),18,u=>.032*sc*w*(1-u),mint)
     }
    }
    if(!self)floorLight(foot,2.64,mint,.78*show)
    for(let i=0;i<31;i++){
     const a=i*2.4,u=clamp((age-.19*noise(i))/1.51),r=(.55+noise(i)*.78)*ease(u*3)
     const p=dest.clone().add(V(r*cos(a+.4*u),u*(1.9+noise(i+9))-.55,r*sin(a+.4*u)).multiplyScalar(sc))
     cross(p,.066*sc*sin(u*PI),i%3?gold:ivory)
    }
   }
   return finish()
  }



  if(id==='artifact'){
   const mint='#74ffe6',gold='#ffd77b',f=ease(t/.65)*ease((3.75-t)/.72),open=ease((t-.53)/.79)
   const p=V(0,1.49-.61*(1-f)+.027*sin(3*t),-1.65)
   target.visible=false
   model('artifact',p,.565*f,.26*sin(t*2)+1.5*(1-f),.11,.05*sin(3*t),{open})
   const c=p.clone().add(V(0,0,.205))
   glow(c,.44,mint,.36*f+.42*open*f)
   const scan=ease((t-.5)/1.23)
   if(scan>0&&scan<1){
    const y=.44-.87*scan
    path(u=>c.clone().add(V((u-.5)*1.12,y,0)),18,u=>.008*sin(PI*u)*sin(PI*scan),mint)
   }
   for(let j=0;j<6;j++){
    const m=j%2?1:-1,k=j>>1,a=ease((t-.83-.18*k)/.41)*f
    const h=p.clone().add(V(m*(.56+.083*(k===1))*a,(1-k)*.247,.05))
    const marks=[[[0,-1],[0,1],[.84,.22],[0,-.31],[-.65,.31]],[[0,-1],[-.76,0],[0,1],[.76,0],[0,-1]],[[0,-1],[0,1],[-.71,.32],[.71,.32]]][k]
    const pt=i=>h.clone().add(V(m*marks[i][0]*.064*a,marks[i][1]*.072*a,0))
    if(a>.01){
     for(let i=1;i<marks.length;i++)line(pt(i-1),pt(i),.008*a,k===1?gold:mint)
     glow(h,.22,k===1?gold:mint,.39*a)
     cross(h.clone().add(V(0,.108,0)),.019*a,gold)
    }
   }
   for(let h of [left,right])glow(h,.21,mint,.38*f)
   return finish()
  }
  if(id==='light'){
   const d=post,gold='#ffbe41',mint='#76ffda',ivory='#fff6ca',self=x.self
   target.visible=!self
   if(x.poison39){
    for(let i=0;i<24;i++){
     const a=i*2.4+t,v=(noise(i)+t*.7)%1
     const b=chest.clone().add(V(.64*cos(a),v*1.75-.55,.51*sin(a)))
     mote(b,.044*sin(v*PI),'#adff42',a)
     glow(b,.21,'#8bd832',.31*sin(v*PI))
    }
    for(let i of [-1,1])cross(tip.clone().add(V(.22*i,.55+.12*ease(post/.36),0)),.126*ease(post/.15)*ease((1.5-post)/.51),'#ffdf75')
   }
   const seed=left.clone().lerp(right,.5).add(V(self?0:-.34,.056,-.32))
   const bloom=ease(t/.45)*ease((.66-d)/.53),open=ease((t-.21)/.57)
   model('light',seed,.177*bloom,.12,.19,.31*sin(3*t),{open})
   glow(seed,.45,gold,.28*bloom)
   for(const h of [left,right]){
    const f=ease(t/.44)*ease((.49-d)/.42)
    glow(h,.27,gold,.56*f)
    if(!self||inset<0)path(u=>h.clone().lerp(seed,u).add(V(0,.07*sin(PI*u),0)),14,u=>.005*sin(PI*u)*f*ease(-inset/.24),ivory)
   }
   const q=clamp(inset/flight),tail=ease((d-.11)/.53),dest=self?V(.012,1.18,-.56):chest.clone().add(V(0,.09,.16))
   const flow=(v,i)=>{
    const a=tau*i/3+v*5.2-t*4.9,r=(self?.039:.118)*sin(v*PI)
    if(self)return seed.clone().lerp(i?right:left,v).add(V((i?1:-1)*.063*sin(PI*v),.065*sin(PI*v),-.04*sin(PI*v)));return seed.clone().lerp(dest,v).add(V(r*cos(a)+.045*sin(v*PI),r*sin(a)+(self?.16:.23)*sin(v*PI),0))
   }
   if(q>0&&tail<1){
    const f=ease((.68-d)/.36)
    for(let i=0;i<(self?2:3);i++)path(u=>flow(tail+(q-tail)*u,i),28,u=>(self?.009:i?.014:.029)*f*(.65+.35*sin(PI*u)),i===1?mint:i===2?gold:ivory)
    glow(flow(q,0),.48,gold,.78*f)
    for(let i=0;i<23;i++){
     const v=(noise(i+9)+t*1.7)%1,p=flow(tail+v*(q-tail),i%(self?2:3))
     mote(p,.014*f*sin(v*PI),i%2?mint:ivory,i+t*4)
    }
   }
   if(d>=0){
    const f=ease(d/.13)*ease((1.55-d)/.85),pulse=Math.exp(-d*6)
    if(!self){
     floorLight(foot,2.4,gold,f)
     glow(dest,1.64,mint,.61*f+.44*pulse)
     for(let i=0;i<6;i++){
      const a=i*tau/6+.62*t
      path(u=>{
       const r=.34+.54*sin(PI*u)
       return foot.clone().add(V(r*cos(a+.83*u),.031+.12*sin(PI*u),r*sin(a+.83*u)))
      },14,u=>.034*sin(u*PI)*f,i%2?gold:mint)
     }
     for(let i=0;i<34;i++){
      const a=i*2.4+1.6*d,v=clamp((d-.36*noise(i))/1.18),r=.56+.25*sin(PI*v)
      const p=foot.clone().add(V(r*cos(a),2.24*v,r*sin(a)))
      cross(p,.055*sin(PI*v)*f,i%3?ivory:mint)
     }
    }else for(const h of [left,right]){
     glow(h,.54,mint,.73*f)
     for(let i=0;i<15;i++){
      const a=i*2.4+t,v=clamp((d-.28*noise(i))/1.09)
      cross(h.clone().add(V(.14*cos(a),.28*v,.06*sin(a))),.014*sin(v*PI)*f,i%2?ivory:mint)
     }
    }
   }
   return finish()
  }




  if(id==='harvest'){
   const d=post,src=chest.clone().add(V(0,.04,.16)),violet='#be62ff',cyan='#49efff',light='#cbffff',dest=left.clone().add(V(-.025,.014,-.15))
   if(x.marked&&d<0){
    const a=ease(-d/.19)
    model('hex',src,.49*a,0,0,(1-a)*.85)
    glow(src,1.3,violet,.59*a)
   }
   if(d<0){
    for(const hand of [left,right]){
     const w=ease(t/.5)*ease(-d/.12),q=ease(inset/(x.impact-x.release))
     glow(hand,.43,violet,.68*w)
     path(v=>hand.clone().lerp(src,q*v).add(V(0,.29*sin(PI*q*v),0)),17,v=>.018*w*(.44+v),violet)
    }
   }else if(x.scene===1){
    const w=ease(d/.18)*ease((2-d)/.28)
    if(w>0)for(let i=0;i<34;i++){
     const a=i*.34+t*.46,r=.88-.31*ease(d/.37)
     ring(V(r*cos(a),.34+i*.028,-near+r*sin(a)),.11*w,.031*w,i%2?violet:'#ffbaff',.91,a,i%2?PI*.42:PI*.09,8)
    }
   }else{
    const v=ease(d/.85)
    for(let i=0;i<3;i++){
     const flow=q=>src.clone().lerp(right,q).add(V(.27*sin(PI*q),.22*sin(PI*q)*cos(q*6+i*2),0))
     path(u=>flow(v*u),21,u=>.023*u*sin(PI*v),'#ff5582')
     glow(flow(v),.5,'#ff4979',sin(PI*v))
    }
    glow(right,.42,'#ff6796',ease((d-.59)/.22)*ease((1.28-d)/.47))
   }
   if(d>=0&&x.marked){
    const q=clamp(d/1.24),fade=ease((1.26-d)/.22),strength=ease(d/.28)*fade
    const flow=u=>{
     const h=sin(PI*u),z=1-(1-u)**1.38
     return src.clone().lerp(dest,z).add(V(-.51*h+.11*sin(tau*u),h*(.87-.78*u),0))
    }
    const p=flow(q)
    if(strength>0){
     model('harvest',p,(.43-.26*q)*strength,.19*sin(t*5),-.11,-.29*cos(PI*q))
     glow(p,1.31-.91*q,cyan,.41*strength)
     for(let j=0;j<(x.rank===2?6:3);j++){
      const curve=u=>{
       const a=j*2.4+u*5+t*4,r=.18*(1-u)
       return flow(max(0,q-u*.33)).add(V(r*cos(a),r*sin(a)-.11,0))
      }
      path(curve,19,u=>.014*(1-u)*strength,j%2?cyan:violet,.81)
     }
    }
    for(let i=0;i<19;i++){
     const a=i*2.4,v=clamp((d-.23*noise(i))/1.08),r=(.18+.19*noise(i+9))*(1-v)
     const p=flow(v).add(V(r*cos(a),r*sin(a),.19*sin(v*PI)))
     mote(p,.013*sin(PI*v),i%3?cyan:light,a+4*d,1,false,1.55)
    }
    const w=ease((d-1.06)/.19)*ease((2.08-d)/.77)
    glow(left,.57,cyan,.92*w)
    for(let i=0;i<x.refund;i++){
     const a=i*tau/x.refund+t*3,v=ease((d-1.14)/.71)
     const p=left.clone().add(V(.14*v*cos(a),.14*v*sin(a)+.11*v,-.08))
     cross(p,.036*w,light)
    }
   }
   return finish()
  }



  if(id==='claw'){
   const d=post,grip=sources.grip
   if(!x.marked){
    if(d>=0)sparks(chest,d,.39,8)
    return finish()
   }
   const anchor=V(0,1.05,.43).applyQuaternion(target.quaternion).add(target.position)
   const strong=x.bonus===25,violet='#9444ff',pink=strong?'#ff8bdf':'#cc93ff',pale='#fff2ff'
   const glowHit=d>=0?Math.exp(-7*d):0
   model('hex',anchor,.306+.063*glowHit,0,0,.045*sin(3*t))
   glow(anchor,.78,violet,.35+glowHit)
   const blade=model('claw',V(-.18,0,0).applyMatrix4(grip),.392,0)
   blade.quaternion.setFromRotationMatrix(grip).multiply(new T.Quaternion().setFromAxisAngle(Z,PI/2))
   blade.updateMatrixWorld(true)
   const tips=blade.children[0].children.filter(o=>o.name.startsWith('Talon_')).map(o=>{
    const j=Number(o.name.slice(6))
    return o.localToWorld(V(j*(2.43*sin(2.48)+.48),19.32-3.04*abs(j),2.12+.44*sin(5)))
   })
   const power32=ease(t/.39)*ease((.63-d)/.53)
   for(const tip of tips)glow(tip,.103,pink,power32*.74)
   if(d>-.19&&d<.35){
    const inverse=grip.clone().invert(),local=tips.map(p=>p.clone().applyMatrix4(inverse))
    let prev=tips
    for(let j=1;j<=16;j++){
     const tt=t-.008*j,h=hands(k,id,...moment47(x,tt),tt),w=(1-j/17)*ease((tt-.435)/.12)*ease((.35-d)/.21)
     const now=local.map(p=>p.clone().applyMatrix4(h.grip))
     now.forEach((v,i)=>{
      line(v,prev[i],.024*w,violet,.66)
      line(v,prev[i],.009*w,i===1?pale:pink)
     })
     prev=now
    }
    hands(k,id,phase,u,t)
   }
   if(d>=0&&d<.79){
    const f=ease((.54-d)/.38),q=ease(d/.118)
    for(let j=-1;j<=1;j++){
     const slash=u=>{const v=u*q-.46;return anchor.clone().add(V(-v*.89+j*.15+.12*v*v,-v*1.17-j*.12,.063+.11*sin(PI*u)))}
     path(slash,16,u=>.084*sin(u*PI)*f,violet,.79)
     path(slash,16,u=>.029*sin(u*PI)*f,pale)
    }
    for(let i=0;i<(strong?39:23);i++){
     const a=i*2.4,r=(.36+.71*noise(i))*ease(d/.62)
     const p=anchor.clone().add(V(r*cos(a)-.36*d,r*sin(a)-.87*d*d,.23*d))
     mote(p,.024*ease((.74-d)/.46),i%3?pink:violet,a+4*d,1,false,1.69)
    }
   }
   return finish()
  }

  if(id==='brand'){
   const grip=sources.grip,g=sources.guard.clone(),p=right.clone(),N=x.burnTime||2,fire='#ff5112',gold='#ffb329',white='#fff6ab'
   const blade=model('brand',V(-.18,0,0).applyMatrix4(grip),.392,0)
   blade.quaternion.setFromRotationMatrix(grip).multiply(new T.Quaternion().setFromAxisAngle(Z,PI/2))
   const heat=ease(t/.32)*ease((.32-post)/.36)
   if(heat>0)for(let i=0;i<17;i++){
    const u=i/17,w=heat*ease((t-u*.29)/.13),v=(noise(i)+t*3)%1
    const base=g.clone().lerp(p,u),h=.078*w*sin(PI*v)
    if(i%4===0)glow(base,.135,fire,w*.64)
    path(q=>base.clone().add(V(h*q*.33*sin(i+t*17),h*q,h*q*.26)),5,q=>.014*w*(1-q),i%3?fire:gold,.96)
   }
   if(post>-.15&&post<.32){
    let prev=p,mid=g.clone().lerp(p,.66)
    for(let j=1;j<=14;j++){
     const tt=t-.009*j,h=hands(k,id,...moment47(x,tt),tt),point=h[1].clone(),inside=h.guard.clone().lerp(point,.66)
     const w=(1-j/15)*ease((tt-.49)/.1)*ease((.29-post)/.15)
     line(point,prev,.013*w,gold);line(inside,mid,.008*w,fire)
     prev=point;mid=inside
    }
    hands(k,id,phase,u,t)
   }
   if(post>=0){
    if(post<.32){
     const q=ease(post/.15),f=ease((.32-post)/.23)
     path(v=>chest.clone().add(V((.5-v)*q*.92,(.5-v)*q*1.12,.09)),16,v=>.039*sin(PI*v)*f,white)
    }


    const fade=ease(post/.19)*.79*ease((N+.25-post)/.36),n=Math.floor(post),d=post-n,pulse=n<=N?Math.exp(-d*10):0
    if(n>0)target.rotation.x=-.11*pulse*sin(d*22)
    sparks(chest,post,.92,32,true)
    if(n>0&&n<=N)sparks(chest,d,.52,10,true)
    glow(chest,1.3,fire,.43*fade+1.15*pulse)
    floorLight(foot,2.35,fire,.58*fade+.34*pulse)
    for(let i=0;i<29;i++){
     const b=noise(i+75),a=i*2.4,v=(post*(1.15+b)+noise(i+9))%1
     const f=fade*sin(v*PI),h=(.26+.54*b+.44*pulse)*f
     const loc=u=>chest.clone().add(V(.462*cos(a)+.11*u*sin(t*9+i+u*4),-.73+.97*noise(i+28)+h*u+.21*v,.32*sin(a)-.10+.11*u*u))
     path(loc,6,u=>.172*(1-u)*f,fire,.95)
     path(u=>loc(u*.62).add(V(0,0,.026)),5,u=>.072*(1-u)*f,gold,1.25)
    }
    for(let i=0;i<39;i++){
     const v=(post*(.55+noise(i)*.57)+noise(i+32))%1,a=i*2.4
     mote(chest.clone().add(V((.47+.36*v)*cos(a)+.1*sin(6*v+i),-.62+1.93*v,.56*sin(a))),.019*fade*sin(v*PI),i%3?gold:fire,a+t,1,false,1.8)
    }
   }
   return finish()
  }
  if(id==='pyromancer'){
   const red='#ff5611',gold='#ffbb28',ivory='#fff9b4',s=V(0,2.52+.08*sin(t*4),-near),group=[target,crowd[0].m,crowd[1].m]
   const elapsed=clamp(inset/3),close=ease((elapsed-.19)/.72)
   const positions=v=>[[.95*ease(v/.46),-.87*ease(v/.46)],[-4.53+1.91*ease((v-.19)/.72),.76],[4.66-1.73*ease((v-.19)/.72),.27]]
   const loc=positions(elapsed),locked=positions(clamp(flight/3))
   x.affected=0
   if(x.cover){
    for(let i=0;i<6;i++)line(V(1.63,.24+i*.48,-near-1.34),V(1.63,.24+i*.48,-near+1.53),.485,i%2?'#435170':'#34415c',1,true)
   }
   group.forEach((m,j)=>{
    m.visible=true
    const [a,b]=loc[j],v=j?close:ease(elapsed/.46)
    m.position.set(a,.044*abs(sin(v*PI*5)),-near+b)
    m.rotation.set(0,-Math.sign(a)*.67*sin(v*PI),.034*sin(v*PI*5))
    if(post<0||Math.hypot(...locked[j])>x.radius||x.cover&&j===2)return
    x.affected++
    const dt=post-Math.hypot(...locked[j])*.034
    if(dt>=0&&dt<.59){
     m.rotation.x=-.26*sin(dt*16)*Math.exp(-dt*6)
     const p=m.position.clone().add(V(0,1,.29))
     glow(p,1.52,gold,ease(1-dt/.41));sparks(p,dt,.66,14,true)
    }
   })
   const gather=ease((inset+.46)/.46),life=ease((.11-post)/.24)
   if(inset<0)burn(V(0,.15,-near),1-gather,.57)
   for(let j=0;j<x.charges;j++){
    const a=j*tau/x.charges,q=clamp((inset+.53-.078*j)/.69)
    if(q>0&&q<1){
     const curve=u=>s.clone().add(V(.68*cos(a+5*u)*(1-u),-1.93*(1-u),.61*sin(a+5*u)*(1-u)+.28))
     path(u=>curve(q*(.49+.51*u)),14,u=>.048*u*sin(PI*q),gold)
     glow(curve(q),.52,red,.9)
    }
    if(inset>.09&&post<0){
     const b=a+inset*2.7,r=1.28*ease((inset-.09)/.34)*life,p=s.clone().add(V(r*cos(b),r*.33*sin(b),r*.71*sin(b)))
     glow(p,.46,gold,.75);mote(p,.103,ivory,b)
     path(u=>s.clone().add(V(r*cos(b-u*.73),r*.33*sin(b-u*.73),r*.71*sin(b-u*.73))),11,u=>.034*(1-u),gold)
    }
   }
   if(post<0){
    const w=gather*life*(1-.46*ease((post+.19)/.17))
    model('sun',s,w*(1.07+.119*x.charges+.041*sin(9*t)),.14*sin(t),.11,.1*t)
    glow(s,3.54*w,red,.71);floorLight(foot,5.6,red,.7*w)
    const f=ease(inset/.31)
    ring(foot,4,.038,gold,f*.78,0,0,86)
    for(let j=0;j<12;j++)ring(foot,2,.037,ivory,f*.85,j*PI/6+.19*t,0,6,.053)
    ring(foot,3.9*(1-elapsed),.023,red,f)
    for(const h of [left,right])glow(h,.37,gold,.69*power)
   }else{
    const d=post,r=x.radius,k=ease(d/.42),f=ease((.71-d)/.53)
    glow(s,5.4,ivory,Math.exp(-8*d));glow(s,8,red,Math.exp(-5*d))
    floorLight(foot,2*r,gold,.7*f)
    if(f>0){ ring(s,1.18*r*ease(d/.31),.055*f,ivory,f*.66,0,.2,65);
     ring(foot,r*k,.11*f,gold,f,0,0,80)
     for(let j=0;j<24;j++){
      const a=j*tau/24+.11*noise(j),span=.56+.44*noise(j+18),wave=ease(d/(.25+.28*noise(j+5)))
      const ray=u=>s.clone().add(V(span*r*u*cos(a+.19*u),-2.44*u*u+1.12*sin(PI*u)*sin(3*a),span*r*u*sin(a+.19*u)))
      path(u=>ray(wave*(.33+.67*u)),12,u=>.058*f*u,j%2?gold:red)
     }
    }
    for(let j=0;j<91;j++){
     const a=j*2.4,v=clamp(d/(.69+.87*noise(j))),l=r*(.29+.7*noise(j+44))*ease(v*1.6)
     if(v<1)mote(s.clone().add(V(l*cos(a),v*(noise(j+12)*2-1)-2.34*v*v,l*sin(a))),.043*(1-v),j%3?gold:ivory,a+t*5)
    }
   }
   return finish()
  }


  if(id==='meteor'){
   const up=(p,y)=>p.clone().add(V(0,y,0)),roof=x.scenario===2,dodge=x.scenario===1,c=V(0,roof?2.76:.055,-near),red='#ff5013',gold='#ffad25',hot='#fff1a1'
   const walk=dodge?ease((t-.85)/1.28):0
   target.position.set(3.84*walk,.064*abs(sin(walk*PI*7)),-near-1.42)
   target.rotation.set(0,1.1*sin(PI*walk),.044*sin(walk*PI*7))
   const victims=[target]
   if(!dodge&&!roof)for(let i=0;i<2;i++){
    const m=crowd[i].m;m.visible=true;m.position.set(i?1.95:-1.95,0,-near+.73);m.rotation.set(0,i?-.29:.29,0);victims.push(m)
   }
   if(roof){
    for(let i=-5;i<=5;i++)line(V(-2.16,2.54,-near+i*.42),V(2.16,2.54,-near+i*.42),.43,i%2?'#475372':'#394562',1,true)
    for(const a of [-1,1])for(const b of [-1,1]){
     const p=V(a*1.83,0,-near+b*1.84)
     line(p,up(p,2.4),.37,'#343955',1,true)
     for(const y of [.24,2.12])line(up(p,y),up(p,y+.12),.52,'#966541',1,true)
    }
   }
   const warn=ease(t/.28)*ease((.15-post)/.19)
   if(warn>0){
    ring(roof?c:foot,3,.035,red,warn,0,0,80)
    for(let i=0;i<12;i++){
     const a=i*PI/6
     ring(roof?c:foot,2.86,.049,gold,warn,a+t*.22,0,7,.056)
     const ray=r=>(roof?c:foot).clone().add(V(r*cos(a),0,r*sin(a)))
     line(ray(3),ray(i%3?2.75:2.41),.042,hot,warn)
    }
    ring(roof?c:foot,2.62-2.42*ease(t/x.impact),.026,gold,warn,0,0,55)
    for(const h of [left,right])glow(h,.43,red,.84*power*ease((.14-inset)/.28))
   }
   const pos=q=>c.clone().add(V(-4.4*(1-q),.84+6.9*(1-q*q),-1.55*(1-q)))
   if(inset>=0&&post<0){
    const q=travel,p=pos(q)
    model('meteor',p,1.23,q*3.1,q*2.7,-q*3.6)
    glow(p,3.8,red,.68);if(!roof)floorLight(c,5.4,red,q*q)
    for(let j=0;j<20;j++){
     const a=j*2.4,r=.63+.28*noise(j),len=.21+.44*noise(j+15)
     const strand=u=>{
      const w=r*(1-.64*u),b=a+u*1.2
      return pos(q-u*len).add(V(w*cos(b),-.26*w*cos(b),w*sin(b)))
     }
     path(strand,12,u=>(.13+.16*noise(j))*(1-u)**1.4,j%3?red:gold,.87)
     const v=(noise(j+20)+t*2)%1
     mote(strand(v),.086*(1-v),hot,a+t)
    }
   }
   if(post>=0){
    const d=post,burst=ease(d/.31),f=ease((.68-d)/.53)
    glow(up(c,.55),6,red,Math.exp(-5*d));glow(up(c,.65),3,hot,Math.exp(-10*d))
    if(!roof)floorLight(c,6,red,f)
    if(f>0){
     ring(c,3*burst,.11*f,gold,f,0,0,60)
     for(let i=0;i<16;i++){
      const a=i*2.4,r=burst*(1.3+1.57*noise(i)),p=c.clone().add(V(r*cos(a),0,r*sin(a)))
      model('trail',p,(.37+.54*noise(i+90))*f,a,0,0,i,true)
     }
    }
    for(let i=0;i<92;i++){
     const a=i*2.4,vy=1.28+4.92*noise(i),r=(1+3.1*noise(i+5))*d
     const y=d*(vy-5.8*d)
     if(y<0)continue
     const p=c.clone().add(V(r*cos(a),y,r*sin(a)))
     mote(p,i%4?.043:.134,i%4?gold:'#522639',a+d*8,1,i%4===0,1.38)
     if(i%4===0)glow(p,.41,red,.59)
    }
    if(!roof&&!dodge)for(const m of victims){
     const n=Math.floor(d),dt=d-n,w=ease(d/.16)*ease((3-d)/.39)
     m.rotation.x=-.19*sin(min(PI,d*12))*Math.exp(-3*d)
     if(w>0){
      const p=m.position.clone().add(V(0,.39,.2))
      glow(p,1.36,red,w*(.39+.36*Math.exp(-dt*9)))
      for(let j=0;j<6;j++){
       const a=j*2.4,b=p.clone().add(V(.39*cos(a),-.25+.51*noise(j),.25*sin(a)))
       model('trail',b,w*(.24+.17*noise(j+2)),a,0,0,j,true)
      }
      fountain(p,.43,1.48,18,gold,1,w)
     }
    }
   }
   return finish()
  }



  if(id==='trail'){
   const s=step27(x,t)
   for(const h of [left,right])glow(h,.43,'#ff6a17',.78*power*ease((.56-inset)/.49))
   s.dots.forEach(({x:X,z,age},j)=>{
    if(age<0||age>4.49||z>camera.position.z-.28)return
    const f=ease(age/.19)*ease((4-age)/.43),p=V(X,.035,z)
    floorLight(p,1.31,'#ff5410',.52*f)
    if(f>0){
     const m=model('trail',p,.45+.11*noise(j+33),j*2.4,0,0,j*7)
     m.scale.y*=f;m.scale.x*=1.24
    }
    for(let i=0;i<9;i++){
     const a=i*2.4+j,b=noise(i+j*11),q=(age*(.91+b)+noise(i+j*3))%1
     const pos=p.clone().add(V(.39*cos(a)+q*q*.17,.05+q*(.42+.59*b),.22*sin(a)))
     mote(pos,.016*sin(q*PI)*f,i%3?'#ffc249':'#ff6119',a+t*4,1,false,1.78)
     if(i<4)mote(V(X+.36*cos(a),.045,z+.18*sin(a)),.034*ease(age/.15)*ease((4.48-age)/.8),'#fc4710',a,.94)
    }
   })
   if(s.on)glow(target.position.clone().add(V(0,.15,.31)),.88,"#ff6716",.46);for(const at of x.hits){
    const d=t-at
    if(d<0||d>.55)continue
    const kick=sin(min(PI,d*13))*Math.exp(-4*d)
    target.rotation.x=-.19*kick
    const p=target.position.clone().add(V(0,.29,.26))
    glow(p,1.1,'#ff641c',.69*ease(1-d/.43));sparks(p,d,.58,17,true)
   }
   return finish()
  }


  if((t===0||t>=x.duration)&&id!=='flock'&&id!=='swap'&&id!=='rune_blade')return finish()
  const flash=post<0?0:Math.pow(max(0,1-post/.38),2)
  const iceShot=x.id==='lance'
  if(id==='flare'||id==='heat'){
   const hot=x.burning,kick=hot?1:.63,c=chest.clone().add(V(0,0,.17)),red='#ff4911',sun='#ffb329',milk='#fff5b4'
   if(post<0){
    const pull=ease((post+.33)/.33)
    for(const hand of [left,right]){
     glow(hand,.39,red,power*.76)
     for(let i=0;i<9;i++){
      const a=i*2.4+t*6,r=.112*(1-pull)
      mote(hand.clone().add(V(r*cos(a),r*sin(a),-.04)),.009*power*(1-pull),sun,a)
     }
    }
    if(hot)for(let i=0;i<26;i++){
     const a=i*2.4,b=noise(i+76),v=(noise(i+9)+t*1.3)%1
     const f=(.34+.66*sin(PI*v))*(1-pull),h=(.39+.65*b)*f
     const loc=u=>c.clone().add(V(.51*cos(a)+.11*u*sin(t*9+i+u*4),-.73+.97*noise(i+28)+h*u+.21*v,.36*sin(a)-.23).multiplyScalar(1-pull))
     path(loc,6,u=>.16*(1-u)*f,red,.97)
     path(u=>loc(u*.62).add(V(0,0,.03)),5,u=>.074*(1-u)*f,sun,1.3)
    }
    for(let i=0;i<(hot?8:4);i++){
     const a=i*2.4+t*3,r=(1-pull)*kick
     path(u=>c.clone().add(V(cos(a+u*.85),sin(a+u*.85),.17).multiplyScalar(r*(1-.83*u))),10,u=>.031*sin(PI*u)*sin(PI*pull),sun)
    }
    glow(c,.87,red,power)
    model('flare',c,.37*power*(1-.81*pull),0,0,t*3)
   }else{
    if(id==='heat'&&hot){
     const dt=t-1.46,hand=left.clone().add(V(.012,.065,-.11)),blue='#41ceff'
     for(let i=0;i<5;i++){
      const q=clamp((post-.08-i*.031)/(.66-i*.031)),a=i*tau/5
      if(q<=0||q>=1)continue
      const curve=v=>{
       const u=1-(1-v)**1.62,w=sin(PI*v),angle=a+v*4.6
       return c.clone().lerp(hand,u).add(V(w*(.43*cos(angle)-.55),w*(.57+.39*sin(angle)),w*.22*cos(angle)))
      }
      const p=curve(q),f=sin(PI*q),col=q<.66?sun:blue
      path(v=>curve(max(0,q-(1-v)*.18)),16,v=>.018*v*f,col,.87)
      glow(p,.28*f,col,.86);mote(p,.039*f,milk,a+t*8)
     }
     const size=ease((post-.38)/.3)*ease((.14-dt)/.23)
     if(size>0){
      const p=hand.clone().add(V(0,0,0).multiplyScalar(size))
      model('heat',p,.119*size,.24,-.26,t*2)
      glow(p,.29,blue,.59*size)
     }
     if(dt>=0&&dt<.67){
      const f=ease(1-dt/.67)
      glow(hand,.44,blue,.92*f)
      for(let j=0;j<21;j++){
       const a=j*2.4,r=(.05+noise(j)*.16)*ease(dt/.49)
       const p=hand.clone().add(V(r*cos(a),r*sin(a)+dt*.14,-.12*dt))
       mote(p,.008*f,j%3?blue:milk,a+t*4,1,false,1.48)
      }
     }
    }


    const d=post,burst=ease(d/.128),fade=ease((.39-d)/.28),flash=Math.exp(-d*10)
    target.rotation.x=-kick*.29*sin(d*15)*Math.exp(-5*d)
    target.position.z-=kick*.19*sin(min(PI,d*6))
    if(fade>0&&d<.31)model('flare',c,kick*(.083+1.76*burst)*ease((.31-d)/.19),0,0,2+.24*burst)
    glow(c,3.8*kick,red,1.22*flash);glow(c,1.61*kick,milk,1.48*flash)
    floorLight(foot,4*kick,red,1.3*Math.exp(-d*4))
    if(d<.51)for(let j=0;j<7;j++){
     const a=j*2*PI/7,r=kick*(.14+1.21*(1-Math.exp(-7*d)))
     path(u=>c.clone().add(V(r*cos(a+u*.68),r*sin(a+u*.68),-.08)),10,u=>.034*sin(u*PI)*ease(1-d/.51),j%2?red:sun)
    }
    for(let i=0;i<(hot?67:29);i++){
     const a=i*2.4,b=noise(i+4),life=.38+noise(i+81)*1.24
     if(d>=life)continue
     const pos=z=>{
      const r=kick*(.54+1.46*b)*(1-Math.exp(-z*5))
      return c.clone().add(V(r*cos(a),r*sin(a)*.67+z*.84-(i%3?2.54:.24)*z*z,r*(noise(i+31)-.46)))
     }
     const p=pos(d),f=(1-d/life)*ease(p.y/.15)
     if(f<=0)continue
     mote(p,.031*f,i%3?sun:red,a+d*5,1,false,1.45)
     if(d<.46)line(pos(max(0,d-.046)),p,.018*f,i%3?sun:milk,.91)
     if(i%5===0)glow(p,.28,red,.67*f)
    }
   }
   return finish()
  }


  if(id==='drain'){
   const d=post,rose='#ff326b',softRed='#ffb3cb',violet='#b24cff',src=chest.clone().add(V(0,.04,.14))
   const endPoint=left.clone().lerp(right,.5).add(V(0,.05,-.36))
   const charge=ease(t/.5)*ease((.04-d)/.22)
   if(x.marked&&d<0){
    const f=ease(-d/.17)
    model('hex',src,.49*f,0,0,(1-f)*1.6)
    glow(src,1.08,violet,.56*f)
   }
   for(const hand of [left,right]){
    glow(hand,.36,violet,charge*.84)
    const reach=ease(inset/.54),side=hand===right?1:-1
    if(reach>0&&charge>0){
     const link=u=>hand.clone().lerp(src,u).add(V(side*.39*sin(PI*u),.38*sin(PI*u)*sin(t*4+u*3),0))
     path(u=>link(u*reach),24,u=>.018*charge*(.48+sin(PI*u)),violet)
     const p=link(reach)
     mote(p,.053*charge,softRed,t*5);glow(p,.41,rose,charge)
    }
   }
   if(d<0){
    const z=ease(inset/.57),p=endPoint.clone().add(V(0,.06,-.04)).lerp(src,z);p.y+=.31*sin(PI*z)
    model('drain',p,(.17+((x.marked?.32:.2432)-.17)*z)*ease(t/.45),.32*sin(t*4)*(1-z),0,0)
   }else{
    const q=ease(d/.89),f=ease((1.13-d)/.26),amp=x.marked?1:.76
    const curve=(u,i)=>{
     const a=i*2.4+u*5.2+t*1.65,r=sin(PI*u)
     return src.clone().lerp(endPoint,1-(1-u)**1.43).add(V(r*(.42*cos(a)-.61),r*(.39*sin(a)+.21),r*.19*sin(a)))
    }
    const p=curve(q,0)
    if(d<1.13){
     const size=(.32-.12*q)*amp*f
     model('drain',p,size,.41*sin(q*PI*2),0,-.17*sin(q*PI*2))
     glow(p,size*2.1,rose,.85*f)
     for(let j=0;j<(x.marked?5:3);j++){
      const v=clamp((d-j*.034)/(.89-j*.034)),col=j%2?violet:rose
      path(u=>curve(max(0,v-(1-u)*.52),j),24,u=>.029*amp*u*sin(PI*v),col)
      const pos=curve(v,j)
      glow(pos,.39,col,.71*sin(PI*v))
      mote(pos,.032*sin(PI*v),softRed,t*5+j)
     }
    }
    for(let i=0;i<27;i++){
     const v=clamp((d-.22*noise(i))/.68),a=i*2.4,r=(1-v)*(.26+.43*noise(i+9))
     mote(curve(v,i).add(V(r*cos(a),r*sin(a),0)),.029*sin(v*PI),i%3?rose:violet,a+t*6)
    }
    const w=ease((d-.77)/.16)*ease((1.69-d)/.64)
    if(w>0)for(const h of [left,right]){
     glow(h,.54,'#ff7385',.84*w)
     path(u=>endPoint.clone().lerp(h,u).add(V(0,.079*sin(u*PI),0)),14,u=>.013*w*sin(PI*u),softRed)
     for(let i=0;i<14;i++){
      const a=i*2.4,v=clamp((d-.77-i*.013)/.67)
      const pos=h.clone().add(V(.13*cos(a)*v,.22*v,.13*sin(a)*v))
      mote(pos,.012*w*sin(PI*v),i%3?softRed:rose,a+t*4)
     }
    }
   }
   return finish()
  }


  if(id==='hex'){
   const d=t-x.consume,purple='#a14dff',pink='#f57cff',pale='#ffdcff'
   const drift=ease((post-.14)/.78)*ease((-d+.13)/.72)
   target.position.x=.59*drift*sin(post*2)
   const anchor=V(0,1.04,.443).applyQuaternion(target.quaternion).add(target.position)
   if(post<0){
    const src=(inset<0?left.clone():atRelease()).add(V(.048,.06,-.15))
    const curve=v=>src.clone().lerp(anchor,v).add(V(-.23*sin(PI*v),.34*sin(PI*v),0))
    const q=travel**1.48,p=curve(q),size=power*(.153+.34*ease(q))
    model('hex',p,size,.36*(1-q),.09,.27*sin(PI*q))
    glow(p,2*size,purple,.67)
    for(let i=0;i<3;i++){
     const a=i*tau/3+9*t
     path(u=>{
      const v=q*max(0,1-.86*u),r=size*(.78-.62*u),b=a+4*u
      return curve(v).add(V(r*cos(b),r*sin(b),-.14*u))
     },18,u=>.012*power*(1-u),i?purple:pink)
    }
   }else{
    const f=ease(-d/(x.combo?.24:.56)),pulse=Math.exp(-post*6)
    if(f>0){
     model('hex',anchor,(.5+.18*sin(post*14)*pulse)*f,0,0,.052*sin(t*3))
     glow(anchor,1.16,purple,(.51+.16*sin(t*4))*f)
     sparks(anchor,post,.62,14)
     for(let j=0;j<6;j++){
      const a=PI/2-j*PI/3,s=ease(6-post-j)*f
      ring(anchor,.49,.019,pink,s,a+.1,.5*PI,9,.129)
      if(s>0)mote(anchor.clone().add(V(.49*cos(a),.49*sin(a),0)),.047*s,pale,PI/4)
     }
    }
    if(d>=0&&d<.82)for(let i=0;i<24;i++){
     const a=i*2.4,r=(.17+noise(i)*.45)*(x.combo?ease(1-d/.39):1+d*.3)
     mote(anchor.clone().add(V(r*cos(a),r*sin(a)+d*d,.05)),.032*ease(1-d/.82),i%2?purple:pink,a+d*5)
    }
    if(x.combo===1&&d>=0&&d<1.38){
     for(let i=0;i<4;i++){
      const q=clamp((d-i*.067)/.84),b=i*1.57
      const flow=v=>anchor.clone().lerp(left,v).add(V(.26*cos(b+v*7)*sin(PI*v),(.27+.18*sin(b+v*7))*sin(PI*v),0))
      path(u=>flow(max(0,q-u*.56)),21,u=>.033*(1-u)*sin(PI*q),i%2?'#ff446e':pink)
      glow(flow(q),.48,'#ff4979',sin(PI*q))
     }
     glow(left,.55,'#ff5781',ease((d-.7)/.24)*ease((1.38-d)/.42))
    }
    if(x.combo===2&&d>=0&&d<4){
     const f=ease(d/.18)*ease((2-d)/.28)
     if(f>0)for(let i=0;i<36;i++){
      const a=i*.34+t*.46,r=.88-.31*ease(d/.37)
      const p=V(r*cos(a),.36+i*.034,-near+r*sin(a))
      ring(p,.115*f,.036*f,i%2?purple:pink,.95,a,i%2?PI*.42:PI*.09,8)
     }
     const w=ease(d/.21)*ease((4-d)/.34)
     for(let m of [-1,1])line(V(.25*m,2.18,-near),V(0,1.97,-near),.043*w,pink)
    }
   }
   return finish()
  }

  if(id==='ember'){
   const gold='#ffbb38',fire='#ff5112',white='#fff6ab'
   const src=(inset<0?left.clone():atRelease()).add(V(.048,.051,-.108).multiplyScalar(power))
   const arc=q=>src.clone().lerp(chest,q).add(V(-.2*sin(PI*q),.39*sin(PI*q),0))
   if(post<0){
    const q=travel*(.74+.26*travel),p=arc(q),dir=arc(q+.001).sub(p).normalize(),s=power*(.153+.31*ease(travel/.39))
    model('ember',p,s,Math.atan2(-dir.x,-dir.z),Math.asin(dir.y),t*6)
    glow(p,2.4*s,fire,.86);glow(p,s,white,.78)
    if(inset<0)for(let j=0;j<21;j++){
     const v=(noise(j)+t*1.95)%1,a=j*2.4+v*3,r=.24*(1-v)
     mote(p.clone().add(V(r*cos(a),r*sin(a),-.08*r)),.009*power*sin(v*PI),gold,a)
    }
    for(let j=0;j<4;j++)path(v=>{
     const h=q*(1-v)*.68,r=.085*(1-v)*ease(q/.2),a=j*1.57+h*11
     return arc(q-h).add(V(r*cos(a),r*sin(a)+h*h,0))
    },16,v=>.029*v*ease(q/.2),j%2?gold:fire,.9)
   }else{
    const fade=ease((4.25-post)/.36),n=Math.floor(post),d=post-n,pulse=n<=4?Math.exp(-d*10):0
    target.rotation.x=-.11*pulse*sin(d*22)
    sparks(chest,post,.92,32,true)
    if(n>0&&n<=4)sparks(chest,d,.52,10,true)
    glow(chest,1.3,fire,.43*fade+1.15*pulse)
    floorLight(foot,2.35,fire,.58*fade+.34*pulse)
    for(let i=0;i<29;i++){
     const b=noise(i+75),a=i*2.4,v=(post*(1.15+b)+noise(i+9))%1
     const f=fade*sin(v*PI),h=(.26+.54*b+.44*pulse)*f
     const loc=u=>chest.clone().add(V(.462*cos(a)+.11*u*sin(t*9+i+u*4),-.73+.97*noise(i+28)+h*u+.21*v,.32*sin(a)-.10+.11*u*u))
     path(loc,6,u=>.172*(1-u)*f,fire,.95)
     path(u=>loc(u*.62).add(V(0,0,.026)),5,u=>.072*(1-u)*f,gold,1.25)
    }
    for(let i=0;i<39;i++){
     const v=(post*(.55+noise(i)*.57)+noise(i+32))%1,a=i*2.4
     mote(chest.clone().add(V((.47+.36*v)*cos(a)+.1*sin(6*v+i),-.62+1.93*v,.56*sin(a))),.019*fade*sin(v*PI),i%3?gold:fire,a+t,1,false,1.8)
    }
   }
   return finish()
  }


  const single=['lance','hex'].includes(id)
  if(single){
   const f=id==='lance',q=ease(inset/.29)
   const a=(inset<0?left.clone():atRelease()).add(V(f?.119:.062,f?.042:-.002,f?-.145:-.09).multiplyScalar(power))
   const axis=chest.clone().sub(a).normalize()
   const stop=chest.clone().addScaledVector(axis,-.8*.84)
   const arc=z=>iceShot?a.clone().lerp(stop,z):a.clone().lerp(chest,z).addScaledVector(Y,sin(z*PI)*(f?.24:.45))
   const p=arc(travel)
   if(post<.026){
    const sc=power*mix(f?.385:.088,f?1.13:.46,q)*ease((.026-post)/.072)
    if(f){
     if(iceShot){
      const lock=ease((inset+.22)/.32),size=power*mix(.385,.84,ease(inset/.24))
      if(post<0)model(id,p,size,mix(-.99,Math.atan2(-axis.x,-axis.z),lock),mix(.45,Math.asin(axis.y),lock),t*2+travel*4)
      if(inset<0)for(let i=0;i<12;i++){
       let v=(noise(i+72)+t*1.6)%1,ang=i*2.4+t*3,r=.23*(1-v)
       mote(p.clone().add(V(r*cos(ang),r*sin(ang),r*sin(i))),.009*power*sin(PI*v),soft,ang)
      }
     }else model(id,p,sc,-.99+.91*q,.45-.56*q,t*2)
     const swirl=power*ease((.185-inset)/.19)
     for(let j=0;j<3;j++){
      const point=u=>{
       let ang=t*4.15+u*4.89+2.0944*j,off=.069*sin(ang)*sin(u*PI)
       return p.clone().add(V((u-.56)*.45-off*.54,(u-.56)*.27+off,cos(ang)*.079*sin(u*PI)+.17-.33*u).multiplyScalar(power))
      }
      path(point,27,u=>.0035*sin(u*PI)*swirl,j?ink:core,.82)
      for(let m=0;m<7;m++){
       let v=(noise(m+j*7)+t*1.25)%1,spot=point(v).add(V(.014*sin(32*m),.022*cos(j*32+m),-.014))
       if(m%4) mote(spot,.004*swirl*sin(PI*v),soft,t)
       else cross(spot,.011*sin(PI*v)*swirl,soft,.88)
      }
     }
    }else model(id,p,sc,PI+t*2,t*2)
    glow(p,sc*(f?1.1:3.25),ink,.67)
    if(inset>0){
     const n=ease(inset/.094)*ease((.026-post)/.083)
     const back=max(0,travel-.56)
     for(let j=-1;j<2;j++){
      const tail=v=>arc(mix(back,travel,v)).add(V(j*.119*sin(v*PI),.105*j*sin(v*PI*1.65),0))
      path(tail,22,v=>n*(j===0?.016:.009)*sin(v*PI),j===0?soft:ink,.88)
      for(let m=0;m<11;m++){
       let d=noise(m+17*j),v=tail(d).add(V(sin(m+2*j)*.128,cos(m*5+t)*.093,.02))
       mote(v,.018*d*n,ink,j+t,1)
      }
     }
    }
   }
  }

  const up=(p,n)=>p.clone().addScaledVector(Y,n)
  const enemy=V(0,0,-near+.02)
  floorLight(foot,5.3,ink,flash*.86)
  if(ally)floorLight(foot,3.3,deep,alive(.06,.32)*.49)
  const towards=(p,n)=>p.clone().addScaledVector(Z,n)
  const bloom=(origin,duration,r,angle=0)=>{
    let q=post/duration
    if(q>0&&q<1)ring(origin,r*(1-(1-q)**3),.038*(1-q),soft,1,0,angle)
  }
  if(id==='touch'){
   const n=ease((post+.17)/.14)*ease((.11-post)/.11)
   if(n>0){
    const trail=v=>right.clone().lerp(chest,v*ease((post+.145)/.145)).add(V(.016*sin(PI*v),.03*sin(PI*v),0))
    path(trail,15,v=>.014*sin(v*PI)*n,ink,.86)
   }
   if(post>=0&&post<5){
    const fade=ease((5-post)/.39)
    for(let side of [-1,1]){
     let a=chest.clone()
     for(let i=1;i<=12;i++){
      const dt=post-i*.029
      if(dt<=0)break
      const b=V(side*(.21*ease(i/7)+.013*sin(i*1.6)),1.01-i*.078,chest.z+.026*cos(i))
      const q=ease(dt/.06)*fade
      line(a,b,.018*q,ink,.62)
      if(i%3===0)line(b,b.clone().add(V(.051*side,.043,0)),.009*q,soft)
      a=b
     }
     const footIce=ease((post-.34)/.29)*fade
     for(let i=0;i<7;i++){
      const ang=i*2.4,r=.14+.06*noise(i)
      const pos=V(side*.21+r*cos(ang),.045,-near+.13+r*sin(ang))
      model('shard',pos,(.135+.11*noise(i+9))*footIce,ang,.38,.32*sin(i),0,true)
      const v=(noise(i)+t*.87)%1
      mote(pos.clone().add(V(.05*cos(i+t),v*.48,.18)),.014*sin(PI*v)*footIce,soft,i+t)
     }
    }
   }
  }
  if(id==='runeStrike'){
    const edge=right.clone(),guard=sources.guard.clone()
    // Sample the blade at fixed times, including when seeking backwards.
    if(t>.45&&t<.84){
     let prev=edge,prevInner=edge.clone().lerp(guard,.29)
     for(let i=1;i<=10;i++){
      const tt=t-i*.011
      if(tt<.45)continue
      const pose=hands(k,id,...moment47(x,tt),tt),a=pose[1].clone(),b=a.clone().lerp(pose.guard,.29)
      const w=(1-i/11)*ease((tt-.45)/.073)*ease((.832-t)/.125)
      line(prev,a,.011*w,soft,.9);line(prevInner,b,.005*w,ink,.68)
      prev=a;prevInner=b
     }
     hands(k,id,phase,u,t)
    }
    for(let i=0;i<4;i++){
     const v=ease((t-.05-i*.07)/.14)*ease((.645-t)/.064)
     if(!v)continue
     const c=guard.clone().lerp(edge,.16+.215*i)
     glow(c,.094,ink,.68*v);cross(c,.014*v,core,.87)
    }
    if(post>=0&&post<.74){
     const dt=post,m=ease(dt/.055)*ease((.74-dt)/.38)
     const c=V(0,1.01,.385).applyQuaternion(target.quaternion).add(target.position)
     const point=(a,b)=>c.clone().add(V(a,b,.012))
     const seg=(a,b,d,e)=>line(point(a,b),point(d,e),.025*m,soft,.96)
     for(let side of [-1,1]){
      seg(0,.29,side*.18,.074);seg(side*.18,.074,0,-.12)
      seg(0,.11,side*.23,-.154)
      const q=clamp(dt/.41),r=.29+.42*(1-(1-q)**3)
      ring(c,r,.022*m*(1-q),ink,.91,.27+side*PI+.28*q,PI/2,18,.34)
     }
     seg(0,.29,0,-.31)
     glow(c,.83,ink,.41*m)
     for(let i=0;i<22;i++){
      const a=i*2.4,v=1+3.1*noise(i+12),p=point(cos(a)*v*dt,sin(a)*v*dt-4.9*dt*dt)
      p.z+=dt*(.33+noise(i))
      if(p.y>.03)line(p,p.clone().add(V(.078*cos(a),.078*sin(a)-dt*.2,.018)),.016*ease((.53-dt)/.32),i%4?ink:soft)
     }
    }
   }
  if(strike&&id!=='rune_blade'&&id!=='touch'&&id!=='runeStrike'){
   let count=id==='claw'?3:1
   for(let j=0;j<count;j++){
    const curve=v=>{
     const pos=V()
     if(id==='brand')pos.set(.98-v*1.63,.18+v*1.72,-1.92)
     if(id==='touch')pos.set(.59*(1-v),.64+.32*v,-.46-v*1.55)
     else if(id!=='brand')pos.set(.95-v*1.94,1.82-v*1.55+.18*sin(PI*v)+j*.16,-1.98+.43*(2*v-1)**2)
     return pos
    }
    const a=clamp((post-.023)/.27),b=clamp((post+.17)/.29)
    if(b>a){
     path(v=>curve(mix(a,b,v)),18,v=>.031*sin(v*PI),ink,1.5)
     for(let i=0;i<22;i++)mote(curve(mix(a,b,i/22)),.028*sin(PI*i/22),soft,t+i,.83)
    }
   }
   if(id==='rune_blade')seal(chest,.55*ease(post/.13)*ease((.66-post)/.36),t*.3,true,6)
  }
  if((iceShot||id==="touch")&&post>=0&&post<5){
    const fade=ease((5-post)/.35),origin=chest.clone().applyQuaternion(target.quaternion)
    origin.copy(chest).sub(target.position).applyQuaternion(target.quaternion).add(target.position)
    for(let i=0;i<6;i++){
     let a=origin,ang=i*2.4
     for(let j=1;j<=4;j++){
      const progress=ease((post-.027*(j-1))/.052),r=(j-1+progress)*(.071+.023*noise(i))
      const b=origin.clone().add(V(r*cos(ang),r*sin(ang),.013))
      if(progress>0){line(a,b,.024*fade,ink);line(a,b,.009*fade,core)}
      a=b;ang+=.53*sin(i*7+j*3)
     }
    }
    glow(origin,.8,ink,fade*(.24+.07*cos(post*6)))
   }
  if(!iceShot&&(id==='lance'||id==='shatter')){
    let cracked=id==='shatter'?ease(t/.18)*(1-ease(post/.18)):ease(post/.16)*end
    for(let i=0;i<5;i++){
     let a=chest.clone()
     for(let j=1;j<=4;j++){
      const b=chest.clone().add(V(j*.085*cos(i*1.28)+.039*sin(j*9),j*.153*sin(i*1.28)+.028*cos(i),0))
      line(a,b,.021*cracked,ink);a=b
     }
    }
    if(id==='shatter'&&post>=0){
     for(let i=0;i<13;i++){
      const a=i*2.4,r=(1.5+noise(i)*3)*post,p=chest.clone().add(V(r*cos(a),r*sin(a)+1.4*post-3*post*post,.4*sin(i)*post))
      model('shard',p,(.18+noise(4*i)*.31)*ease((1-post)/.6)*ease(p.y/.31),i,i+t*2,-a)
     }
    }
  }
  if(id==='wall'){
   const p=V(0,0,-3.05),age=inset,fade=ease((3.34-age)/.43)
   const wall=model('wall',p,1.875,PI,0,0,{age},true)
   wall.updateMatrixWorld(true)
   for(let i=-3;i<=3;i++){
    const dt=age-abs(i)*.049-(i<0?.021:0),x0=i*.38
    const base=V(x0,.035,p.z+.22)
    const frost=ease((dt+.25)/.21)*fade
    if(frost>0){
     glow(base,.82,ink,frost*.57)
     for(let j=-1;j<=0;j++){
      const b=base.clone().add(V(j*.13+.11*sin(i*7+j),.002,.13+noise(i*8+j)*.25))
      line(base,b,.009*frost,ink,.56)
      line(b,b.clone().add(V(.09*cos(i+j),0,.072)),.005*frost,ink)
     }
    }
    for(const v of [dt,age-2.85+abs(i)*.047]){
     if(v<0||v>.81)continue
     for(let j=0;j<10;j++){
      const seed=i*38+j+215,h=.04+(1.6+noise(seed)*2.1)*v-4.9*v*v
      if(h<=0)continue
      const pos=V(x0+sin(seed)*v*.58,h,p.z+.28+v*(.42+noise(seed+81)))
      if(j%3)mote(pos,.022*ease(h/.16),soft,j+v*5)
      else model('shard',pos,.073*ease(h/.19),seed,v*7,j)
     }
    }
   }
   for(let i of [-1,0,1]){
    const v=post-.77-i*.49
    if(v<-.28||v>.43)continue
    const dir=V(-i*.26,i===0?-1.12:-.18,i===0?1:-1).normalize(),origin=V(i*.72,1.1+i*.19,p.z).addScaledVector(dir,-2)
    const hit=new T.Raycaster(origin,dir,0,3.8).intersectObject(wall,true)[0]
    if(!hit)continue
    const a=hit.point
    if(v<0){
     const head=a.clone().addScaledVector(dir,v*4)
     line(head,head.clone().addScaledVector(dir,-.34),.023,'#ffb235')
     glow(head,.18,0xffb235,.84)
    }else{
     sparks(a,v,.42,16)
     glow(a,.91,soft,.88*ease((.32-v)/.32))
     for(let j=0;j<7;j++){
      const b=a.clone().add(V(cos(j*2.4)*v, v*(1.3*sin(j*2.4)-4.9*v),-dir.z*v*1.7))
      mote(b,.026*ease((.43-v)/.19),ink,j+v*8)
     }
    }
   }
  }
  if(id==='circle'){
   const frost=ease(t/.48)*ease((1.75-post)/.64)
   const radius=x.radius
   model('circle',foot.clone().setY(0),radius*1.25,0,0,0,{dt:post},true)
   if(frost>0){
    ring(foot,radius,.022*frost,ink,.84,0,0,80)
    for(let i=0;i<24;i++){
     const a=i*tau/24,dt=inset-.043*(1+sin(4*a)),k=ease((dt+.05)/.32)
     const at=(r,off=0)=>V(r*sin(a+off),.048,-near+r*cos(a+off))
     let A=at(radius)
     for(let j=1;j<=5;j++){
      const r=radius-(.26+k*2.35)*j/5,b=at(r,.05*sin(i+4*j))
      line(A,b,.016*frost,j%2?ink:soft,.77)
      if(j===2||j===4)line(b,at(r-.17*k,.095),.011*frost,ink)
      A=b
     }
     if(dt>0&&dt<.72)for(let j=0;j<4;j++){
      const h=(1.68+noise(4*i+j)*1.8)*dt-4.9*dt*dt
      if(h>0)mote(at(2.43+dt*sin(i+j),j*.042).setY(h),.029*ease(h/.12),soft,i+t)
     }
    }
   }
   if(post>=0&&post<5)for(const m of [target,...crowd.map(e=>e.m)]){
    const c=V(0,1.01,.35).applyQuaternion(m.quaternion).add(m.position)
    const b=m.position.clone().setY(.06),n=ease((5-post)/.35)
    glow(b,1.74,ink,ease((1.46-post)/.75))
    if(post<.62){
     sparks(b,post,.65,13)
     glow(c,1.85,soft,flash*.65)
    }
    for(let i=0;i<5;i++){
     let a=c
     for(let j=1;j<4;j++){
      let ang=i*2.45+.23*sin(j*4+i),r=.119*j*ease((post-.023*j)/.09)
      let p=c.clone().add(V(r*cos(ang),r*sin(ang),.013))
      if(r>0)line(a,p,.022*n,j===1?core:ink)
      a=p
     }
    }
    for(let j=0;j<7;j++){
     const a=j*2.4,v=ease((post+.012)/.15)*ease((1.38-post)/.57)
     if(v>0)model('shard',b.clone().add(V(.39*cos(a),-.06-(1-v)*.64,.36*sin(a))),.28+.12*noise(j),a,.44,.28,0,true)
    }
   }
  }
  if(id==='frost_lord'){
   const bridge=x.bridge,z=bridge?-4.05:-3.68,center=V(0,0,z),fade=ease((2.72-inset)/.59)
   if(bridge){
    let lake=pool.get('lordWater')
    if(!lake){
     lake=new T.Mesh(new T.PlaneGeometry(14,3.04),new T.MeshBasicMaterial({color:0x104168}))
     lake.rotation.x=-PI/2;scene.add(lake);pool.set('lordWater',lake)
    }
    lake.visible=true;lake.position.set(0,.018,z)
    for(let i=0;i<96;i++){
     const a=V((noise(i)-.5)*12,.024,z+2.89*(noise(i+197)-.5)+.043*sin(t*2+i))
     line(a,a.clone().add(V(.13+.21*noise(i+51),0,.017)),.011,ink,.38+.28*sin(i+t*2))
    }
   }
   const ice=model(bridge?'lord_bridge':'lord_trap',center,1.875,0,0,0,{age:inset},true)
   ice.scale.setScalar(3/ice.userData[bridge?'depth':'width'])
   for(const side of [-1,1]){
    const hand=side<0?left:right
    const endPoint=V(side*.096,.085,z+(bridge?1.43:0))
    const a=clamp((inset-.014)/.32),b=clamp((inset+.17)/.32)
    if(b>a){
     const ribbon=v=>{let u=mix(a,b,v);return hand.clone().lerp(endPoint,u).add(V(side*.24*sin(PI*u),.3*sin(PI*u),0))}
     path(ribbon,23,v=>.014*sin(PI*v),soft,.94)
     for(let j=0;j<10;j++){let v=noise(j+4);mote(ribbon(v).add(V(.056*sin(j),.046*cos(t*9+j),0)),.012*sin(v*PI),ink,t+j)}
    }
    for(let i=0;i<17;i++){
     let l=(i-8)*.16,dt=inset-(bridge?(8+i)*.047:.45+abs(l)*.123)
     const p=V(bridge?.66*side:l,.09,z+(bridge?-l:side*.48))
     if(dt>0&&dt<.68){
      const h=(bridge?1.47:2.5)+.75*noise(i+7),y=dt*(h-4.9*dt)
      if(y>0){
       const r=p.clone().add(V(.37*dt*sin(i),y,.41*side*dt))
       mote(r,.021*ease(y/.09),soft,t+i)
       if(!bridge&&i%2===0)model('shard',r,.064*ease(y/.09),i,t*6,i)
      }
     }
     if(dt>0)glow(p,.41,ink,fade*(.2+.65*ease((.45-dt)/.38)))
    }
   }
   if(!bridge&&post>0){glow(up(center,.49),1.81,soft,.79*flash);sparks(up(center,.23),post,.57,26)}
  }
  if(id==='rune_blade'){
   const dt=t-x.firstImpact,col=x.sun?ink:0x42caff,pale=x.sun?soft:0xd9fcff
   const grip=sources.grip,guard=sources.guard.clone(),edge=right.clone()
   const sword=model(x.model,V(-.18,0,0).applyMatrix4(grip),.392,0)
   sword.quaternion.setFromRotationMatrix(grip).multiply(new T.Quaternion().setFromAxisAngle(Z,PI/2))
   const charge=ease(dt/.37)*ease((.12-post)/.16)
   if(charge>0){
    for(let i=0;i<5;i++){
     const a=guard.clone().lerp(edge,.08+i*.2)
     glow(a,.098,col,.56*charge*ease((dt-i*.066)/.13))
    }
    const w=sin(PI*clamp((dt-.05)/.48))
    if(w>0)for(let side of [-1,1])path(v=>left.clone().lerp(guard,v).add(V(0,side*.057*sin(v*PI),.037*sin(v*PI*2))),18,v=>.0035*w*sin(v*PI),col,.91)
   }
   if(post>-.17&&post<.247){
    let prev=edge,inner=guard.clone().lerp(edge,.71)
    for(let j=1;j<=10;j++){
     const tt=t-.011*j,h=hands(k,id,...moment47(x,tt),tt),point=h[1].clone(),insetPoint=h.guard.clone().lerp(point,.71)
     const w=(1-j/11)*ease((tt-.815)/.105)*ease((.247-post)/.138)
     line(point,prev,.012*w,col);line(insetPoint,inner,.005*w,pale)
     prev=point;inner=insetPoint
    }
    hands(k,id,phase,u,t)
   }
   if(dt>=0&&post<.68){
    target.rotation.z+=.076*sin(PI*clamp(dt/.28))
    const center=V(0,1.02,.37).applyQuaternion(target.quaternion).add(target.position)
    if(dt<.29){sparks(center,dt,.41,12);glow(center,.58,soft,ease((.22-dt)/.21))}
    const w=ease(dt/.1)*ease((.6-post)/.23)
    for(let side of [-1,1]){
     const at=(a,b)=>center.clone().add(V(side*a,b,.026))
     line(at(0,.32),at(.23,0),.02*w,col)
     line(at(.23,0),at(0,-.32),.02*w,pale)
     if(post>=0)line(at(.24,.18),at(-.24,-.18),.022*w,pale)
    }
    if(post>=0){
     glow(center,1.5,col,flash)
     if(x.sun){
      const q=clamp(post/.37)
      for(let j=0;j<8;j++){
       const a=j*PI/4+q*.44
       ring(center,.3+.69*(1-(1-q)**3),.038*(1-q),ink,.94,a,PI/2,8,.094)
       const p=center.clone().add(V(cos(a),sin(a),.24).multiplyScalar(q))
       mote(p,.06*(1-q),soft,a)
      }
      sparks(center,post,.84,31)
     }else{
      for(let i=0;i<11;i++){
       const a=i*2.4,h=post*3.6-i*.037
       const v=ease(h/.22)*ease((.6-post)/.16)
       if(v>0)model('shard',V(.41*cos(a),.025,-near+.11+.32*sin(a)),(.22+.16*noise(i))*v,a,.42,.18,0,true)
       const p=center.clone().add(V(.52*cos(a)*ease(post/.36),-1.07*ease(post/.42),.15*sin(a)))
       mote(p,.028*w,pale,i+t)
      }
      floorLight(foot,2.3,col,.76*w)
     }
    }
   }
  }
  if(id==='pulse'){
   const q=travel,source=(inset<0?left.clone():atRelease()).add(V(0,.01,-.16))
   const p=source.clone().lerp(chest,q)
   const w=power*ease((.08-post)/.1),ang=.9*power+2.6*q
   model('pulse',p,(.125+.27*q)*w,0,0,ang,w)
   glow(p,.39+q*.89,ink,.47*w)
   if(inset>=0&&post<.32){
    const r=.096+.985*ease(q/.69),n=ease(inset/.13)*ease((.32-post)/.31)
    const at=(u,depth)=>p.clone().add(V(r*1.22*sin(u),r*.9*cos(u),depth+.17*r*sin(u)**2))
    for(let i=0;i<6;i++){
     const a=i*PI/3+.21*q
     for(let j=0;j<2;j++){
      const point=v=>at(a+(v-.5)*.98,j*.14+.18*(2*v-1)**2)
      path(point,16,v=>n*(j?.012:.028)*sin(PI*v),j?ink:soft,.87)
     }
     const v=at(a,.06);cross(v,.058*n,core,.87)
     for(let j=0;j<5;j++){
      const u=noise(i*5+j),d=at(a+u-.5,.14+.69*u*q)
      line(d,towards(d,.13*q),.012*n,ink)
     }
    }
    floorLight(p,r*2.7,ink,.63*n)
   }
   if(x.combo)runeMine(V(0,.02,-3.35),1,t-x.burst,false)
  }
  function runeMine(p,age,dt,dry){
   if(age<=0||dt>.94)return
   const armed=ease(age/.45),lit=armed*(dry?ease(-dt/.34):ease((.48-dt)/.44))
   if(dt<.58)model('trap',p,1.16,0,0,0,{age,dt,dry},true)
   floorLight(p,3.4,ink,lit*(.35+.11*sin(age*5)))
   if(dt<0){
    glow(up(p,.19),.56,ink,lit*(.49+.18*sin(age*5)))
    for(let i=0;i<8;i++){
     const a=i*PI/4+PI/8,q=(age*.7+noise(i))%1
     const n=p.clone().add(V(.68*cos(a),.12+.31*q,.68*sin(a)))
     mote(n,.017*lit*sin(q*PI),i%2?soft:ink,q*3)
     ring(up(p,.035),1.02,.014*lit,i%2?ink:soft,.87,a+.044,0,7,.108)
    }
   }else if(!dry){
    const q=clamp(dt/.44),r=2*(1-(1-q)**3),fade=ease((.68-dt)/.44)
    const center=up(p,.21)
    glow(center,2.47,core,ease((.27-dt)/.27))
    floorLight(p,5.4,ink,fade*.91)
    sparks(center,dt,.88,32)
    ring(up(p,.046),r,.043*fade,soft,.95,0,0,72)
    for(let i=0;i<8;i++){
     const a=i*PI/4+PI/8,h=dt*(4.4+noise(i)*1.25-9.81*dt)
     if(h<=0)continue
     const at=v=>p.clone().add(V(cos(a+v*.39)*(.45+r*v*.47),.06+h*v,sin(a+v*.39)*(.45+r*v*.47)))
     path(at,12,v=>.029*fade*sin(v*PI),i%2?ink:soft,.96)
     cross(at(1),.077*fade,soft)
    }
   }
  }
  if(id==='trap'){
   const center=V(0,.019,-3.46),age=inset-.205
   if(inset>-.09&&inset<.33){
    const a=clamp((inset-.08)/.25),b=clamp((inset+.09)/.30)
    const pathToFloor=v=>{let q=mix(a,b,v);return left.clone().lerp(center,q).add(V(.13*sin(PI*q),.18*sin(PI*q),0))}
    path(pathToFloor,20,v=>.016*sin(PI*v),soft,.94)
    glow(pathToFloor(1),.38,ink,ease((.33-inset)/.15))
   }
   if(x.testMode===1&&post>=-.48&&post<0){
    const q=1+post/.48,c=V(0,1.29,-.74).lerp(up(center,.18),q)
    model('pulse',c,.12+.14*q,0,0,q*3,1)
    ring(c,.54*q,.022,soft,1,0,PI/2,36)
    glow(c,.72,ink,.65)
   }
   runeMine(center,age,post,x.testMode===2)
  }
  if(id==='barrier'){
   const d=t-x.drop,origin=V(0,1.41,-1.91+.13*hands.kick)
   const stock=x.shots.filter(h=>t>=h.at).at(-1)?.stock??x.shield
   const age=inset,fade=ease((age+.28)/.29)*ease((.34-d)/.34)
   model(id,origin,1.04,0,0,0,{age,after:d,stock,broken:x.broken,flash:hands.kick})
   for(const side of [-1,1]){
    const hand=side<0?left:right
    const to=origin.clone().add(V(.63*side,-.06,0))
    const f=power*ease((.22-inset)/.32)
    if(f>0)path(v=>hand.clone().lerp(to,v).add(V(side*.08*sin(v*PI),.105*sin(v*PI),0)),17,v=>.008*f*sin(PI*v),ink,.84)
    glow(to,.42,ink,.31*fade)
   }
   for(const h of x.shots){
    const dt=t-h.at
    if(dt<-.53||dt>.57)continue
    const point=origin.clone().add(V(h.side*.347,h.side*.155,-.069))
    if(dt<0){
     const q=1+dt/.53,p=chest.clone().lerp(point,q)
     p.y+=.21*sin(q*PI)
     const tail=p.clone().addScaledVector(chest.clone().sub(point),.16)
     line(tail,p,.033,'#ff7629');line(p,towards(p,-.16),.017,core)
     glow(p,.59,0xff8421,.86);cross(p,.067,soft)
    }else{
     const v=ease((.44-dt)/.38),r=.036+.381*(1-(1-clamp(dt/.38))**3)
     glow(point,.96,soft,.88*v)
     for(let j=0;j<6;j++)ring(point,r,.017*v,j%2?soft:ink,.95,j*PI/3+dt,PI/2,9,.123)
     sparks(point,dt,.48,18)
    }
   }
   if(d>=0&&d<.72)for(let i=0;i<42;i++){
    const a=i*2.4,r=.51+.23*noise(i),v=x.broken?.72+noise(i+31):.16
    const p=origin.clone().add(V(cos(a)*(r+d*v),sin(a)*(r+d*v)+d*(x.broken?1.3-4.9*d:.62),.19*d))
    if(p.y>0)mote(p,.032*ease((.72-d)/.54),i%3?ink:0x43d6ff,a+d*5)
   }
  }
  if(['veil','focus'].includes(id)){
   const v=V(.25,.99,-2.14),s=alive(0,.21)
   if(id==='veil'){
    for(let i=0;i<7;i++)ring(v,.73+.055*i,.019*s,i%2?ink:deep,.85,t+i*.76,1.4+i*.06,24,.34)
    if(post>0)model('legacyHex',tip,.35*ease(post/.14)*end,PI,0,t*.53)
   }
   const size=id==='focus'?.42:.81
   model(id,v,s*size*(1+flash*.09),PI+.13*sin(t),0,id==='focus'?t:0)
   if(id!=='focus')seal(v,.85*s,-.46*t,true,6)
   if(post<0&&inset>=0)bolt(chest,v.clone().lerp(chest,1-pct),.046,'#ff7733',11)
   if(post>=0){sparks(v,post,1,32);glow(v,2.3,ink,flash);bloom(v,.42,1.3,PI/2)}
  }
  if(id==='recognition'){
   const remain=x.life-post,open=ease((post+.28)/.31)*ease(remain/.28),c=x.color
   if(x.life&&open>0){
    const p=V(0,2.24+.022*sin(3*t),-4.93)
    const eye=model(id,p,.57,0,0,0,{open:open*(1-.83*ease(1-abs(post-1.88)/.128))})
    eye.visible=open>.01
    glow(p,1.18,c,open*.34)
    if(post>=0&&post<.47){
     const u=ease(post/.47),h=1.95*(1-u)
     ring(up(foot,h),.74,.019*sin(PI*u),c,.92,0,0,32)
    }
    let badge=pool.get('sightBadge')
    if(!badge){
     const canvas=document.createElement('canvas');canvas.width=640;canvas.height=108
     const map=new T.CanvasTexture(canvas);map.colorSpace=T.SRGBColorSpace
     badge=new T.Sprite(new T.SpriteMaterial({map,transparent:true,depthWrite:false}))
     pool.set('sightBadge',badge);scene.add(badge)
    }
    const label=x.schoolName+'   ·   '+(Math.ceil(min(x.life,remain)*10)/10).toFixed(1).replace('.',',')+' с'
    if(label!==badge.name){
     const map=badge.material.map,g=map.image.getContext('2d')
     g.clearRect(0,0,640,108)
     const color='#'+c.toString(16)
     g.font='bold 54px Segoe UI';g.textAlign='center';g.textBaseline='middle'
     const w=g.measureText(label).width+86
     g.fillStyle='#06132ce8';g.fillRect(320-w/2,4,w,100)
     g.strokeStyle=color;g.lineWidth=3;g.strokeRect(320-w/2,4,w,100)
     g.fillStyle=color;g.fillText(label,320,51)
     map.needsUpdate=true;badge.name=label
    }
    badge.visible=true;badge.material.opacity=open;badge.position.set(0,2.83,-4.93);badge.scale.set(2.46,.415,1)
    const strength=open*ease((post+.11)/.34)
    if(x.mark===0){
     for(let j=0;j<6;j++){
      let a=chest
      for(let i=1;i<=4;i++){
       let b=chest.clone().add(V(.102*i*cos(j*2.4+i*.076),.101*i*sin(j*2.4)+.04*sin(i*3.9),.041))
       line(a,b,.021*strength,c);a=b
      }
     }
    }else if(x.mark===1){
     for(let j=0;j<41;j++){
      let q=(noise(j+24)+t*(.82+.42*noise(j)))%1
      const v=V(.51*cos(j*2.4)+.071*sin(t*9+j),.17+q*(1.1+.44*noise(j)),-5+.44*sin(j*2.4))
      mote(v,.085*sin(q*PI)*strength,j%3?c:0xffe682,t+j,1,false,1.84)
     }
     floorLight(foot,2.9,c,.67*strength)
    }else{
     for(let j of [-1,1]){
      const a=chest.clone().add(V(.34*j,0,.05))
      for(let k of [-1,1])line(a,chest.clone().add(V(0,.42*k,.06)),.032*strength,c)
     }
     ring(towards(chest,.061),.246,.02*strength,c,.98,t,PI/2,6)
    }
    glow(chest,.98,c,.46*strength)
   }
   if(x.flock){
    const dt=t-x.attack
    for(let j=-1;j<=1;j++){
     let u=clamp((dt+.72-j*.083)/1.33)
     if(u<=0||u>=1)continue
     const p=V((u-.54)*3.94*(j===0?-1:1)+j*.16,1.22+3.1*(u-.48)**2+j*.24,-1.62-5.31*u)
     model('raven',p,.54*sin(PI*u),j===0?.68:-.68,.22-.61*u,j*.24,1)
    }
    if(dt>=0&&dt<.54){
     target.rotation.z=.091*sin(PI*clamp(dt/.29))
     sparks(chest,dt,.67,22);glow(chest,1.75,ink,ease((.28-dt)/.28))
    }
   }
  }
  if(['flow','affinity','inscription','artisan','artifact'].includes(id)){
   let s=power*end,work=id==='inscription'||id==='artisan',scan=id==='recognition'||id==='artifact'
   let p=scan?up(tip,.43):V(0,1.24+.041*sin(t*4),-2.6)
   model(x.model,p,(work?.93:scan?.59:.71)*s,work?2.8+.31*sin(t*2):PI,work?.26:0,id==='affinity'?t*.65:0)
   glow(p,2,ink,s*.64)
   if(scan){
    let h=2*travel
    ring(up(foot,h),.82,.024,ink,(1-travel)*power)
    if(id==='artifact')fountain(foot,.65,1.68,25,'#57d441',1,power)
   }else{
    seal(work?up(p,-.43):p,(work?.88:.93)*s,t*.25,!work,6)
    if(work){
     const tip=towards(up(p,(id==='artisan'?.77:.64)*s-.11*flash),.33*s)
     model('blade',tip,.72*s,PI,0,PI*.49)
     if(post>=0)sparks(tip,post,.78,34,true)
     glow(tip,.77,soft,(.27+flash*.69)*s)
    }
    if(!work&&post>=0)sparks(p,post,1,29)
    if(id==='flow'||id==='affinity')for(let j=0;j<6;j++){
     let a=j*PI/3+t*2,b=p.clone().add(V(.8*cos(a),.48*sin(a),.5*sin(a)))
     const c=id==='flow'?soft:Object.values(program47.palettes)[j][0];glow(b,.52*s,c,.9);mote(b,.069*s,c,t)
    }
   }
  }
  if(id==='illusion'){
   const life=x.lifetime||2,leftTime=life-post
   const reach=ease((post+.06)/.43)*ease(leftTime/.44)
   const shift=ease(post/.81)
   const v=V(1.03+.29*shift,.084+.046*sin(4*t),-3.49-.23*shift)
   const strength=ease((post+.31)/.36)*ease((leftTime+.2)/.39)
   if(!x.immune){
    const attention=ease((post-.05)/.31)*ease((leftTime+.52)/.51)
    const advance=.46*ease((post-.39)/.61)
    target.position.x=advance;target.position.z+=advance*.9
    target.rotation.y=Math.atan2(v.x-advance,v.z-target.position.z)*attention
    target.rotation.x=.046*sin(PI*clamp((post-.22)/.82))
   }
   if(post>-.32&&leftTime>-.22){
    model(id,v,1.21,3.39-2.85*ease((post-.14)/.84),0,0,{age:post,left:leftTime,reach},true)
    floorLight(v,1.79,ink,.68*strength)
    glow(up(v,1.18),1.46,ink,.23*strength)
    for(let i=0;i<38;i++){
     const a=i*2.4+t*1.49,q=(noise(i+31)+t*.51)%1
     const r=.31+.23*noise(i)+.69*ease((.32-leftTime)/.57)
     const p=v.clone().add(V(r*cos(a),q*1.96,r*sin(a)))
     mote(p,.014*strength*sin(PI*q),i%4?ink:soft,t+i)
    }
    for(let i=0;i<3;i++){
     const at=u=>{
      const a=i*2.094+t*2.5+u*4.3,r=.41+.099*sin(PI*u)
      return v.clone().add(V(r*cos(a),.02+.55*u+.08*sin(t*4+i),r*sin(a)))
     }
     path(at,22,u=>.009*sin(PI*u)*strength,ink,.63)
    }
   }
   if(inset>-.23&&post<.17)for(const side of [-1,1]){
    const a=clamp((inset-.02)/.37),b=clamp((inset+.23)/.44)
    const beam=u=>{
     let q=mix(a,b,u)
     return (side<0?left:right).clone().lerp(up(v,1.22),q).add(V(side*.24*sin(q*PI),.37*sin(q*PI),0))
    }
    path(beam,26,u=>.012*sin(u*PI)*sin(PI*(b-a)),soft,.86)
   }
   if(leftTime<.37&&leftTime>-.55){
    for(let j=0;j<55;j++){
     let q=clamp((.36-leftTime-.21*noise(j))/.68),a=j*2.4+q
     let p=v.clone().add(V((.16+q*.5)*cos(a)+q*.47,noise(j+44)*1.58+q*.85,.27*sin(a)))
     mote(p,.03*sin(PI*q),j%3?ink:soft,t+j)
    }
   }
  }
  if(id==='swap'){
   const v=dest.clone().setY(.06+.032*sin(4*t))
   const fade=x.blocked?1:ease((.14-inset)/.17)
   if(fade>0){
    model('illusion',v,1.21,2.78+.12*sin(2*t),0,0,{age:1,left:x.blocked?1:.09-inset,reach:.47},true)
    floorLight(v,2,ink,.65*fade)
    glow(up(v,1.16),1.72,ink,.28*fade)
   }
   if(x.blocked){
    for(let i=0;i<10;i++){
     const p=V(.96,i*.26+.13,-1.91)
     mote(p,.59,i%2?0x293d58:0x344964,0,1,true,.434)
     if(i===2||i===7)mote(p,.63,0x936236,0,1,true,.178)
    }
    const p=V(.87,1.42,-1.58)
    for(const s of [-1,1])line(p.clone().add(V(-.082,.082*s,0)),p.clone().add(V(.082,-.082*s,0)),.019,0xff7154)
   }else{
    if(inset<.043){
     const n=power*ease((.043-inset)/.14)
     model('swap',up(v,2.27),.412*n,0)
     for(const side of [-1,1]){
      const beam=u=>(side<0?left:right).clone().lerp(up(v,1.18),u).add(V(side*.31*sin(u*PI),.185*sin(u*PI*2+side*t*3)*sin(PI*u),0))
      path(beam,28,u=>.012*n*sin(PI*u),side<0?ink:soft,.89)
     }
    }
    if(inset>-.08&&post<.6){
     for(let i=0;i<54;i++){
      const u=noise(i),a=i*2.4+inset*4,r=.43+.32*noise(i+9)
      const p=dest.clone().multiplyScalar(u).add(V(r*cos(a),1.31+r*sin(a),.22*sin(i)))
      const w=ease((inset+.08)/.12)*ease((.42-post)/.46)
      const nearFade=ease((p.distanceTo(camera.position)-.46)/.6);line(p,p.clone().addScaledVector(dest,-.047*w),.009*w*nearFade,i%3?ink:soft)
     }
    }
    const endWard=min(3,x.shots[0].at-x.impact)
    const ward=ease(post/.18)*ease((endWard-post)/.125)
    for(const hand of [left,right])if(ward>0){
     glow(hand,.32,ink,.38*ward)
     for(let j=0;j<3;j++)ring(hand,.066,.0029*ward,soft,.83,t+j*2.094,1.28,7,.16)
    }
    for(const h of x.shots){
     const dt=t-h.at
     if(dt<-.48||dt>.45)continue
     const contact=V(0,-.071,-1.08).applyMatrix4(camera.matrixWorld)
     if(dt<0){
      const p=chest.clone().lerp(contact,1+dt/.48)
      line(p,p.clone().lerp(chest,.34),.029,0xff8a38)
      cross(p,.065,0xffbd66);glow(p,.41,0xff752b,.78)
     }else{
      const k=ease((.39-dt)/.38),col=h.protectedHit?ink:0xff8643
      glow(contact,.74,col,.68*k)
      for(let j=0;j<16;j++){
       const a=j*2.4,r=.059+dt*(.68+noise(j))
       const p=V(r*cos(a),r*sin(a)-dt*dt,-1.12).applyMatrix4(camera.matrixWorld)
       mote(p,.019*k,col,a)
      }
      if(h.protectedHit)model('swap',contact,.29*k,Math.atan2(dest.x,near+dest.z),0,t*3)
     }
    }
   }
  }
    if(id==='wolf'||id==='flock'&&x.withWolf){
   const age=id==='wolf'?t-x.release:4+post-.31
   if(age>0&&age<6.68){
    const cycle=min(2,max(0,Math.floor((age-.96)/2)))
    const dt=age-2-cycle*2,style=[.62,.12,1][cycle]
    const run=ease((age-.18)/.21)*ease((1.37-age)/.32)
    const crouch=ease((dt+.72)/.28)*ease((-.19-dt)/.25)
    const leap=clamp((dt+.33)/.65),flight=4*leap*(1-leap)*style
    const stretch=ease((dt+.34)/.32)*ease((.49-dt)/.41)
    const land=ease((dt-.19)/.14)*ease((.61-dt)/.28)
    const jaw=.046+.95*ease((dt+.31)/.19)*ease((.026-dt)/.12)+.12*land
    const snap=ease((dt+.08)/.09)*ease((.22-dt)/.22)
    const opacity=id==="flock"?1:ease(age/.32)*ease((6.64-age)/.54)
    const heading=age=>-1.57+.94*ease((1.17-age)/.76)
    const spot=age=>{
     const h=ease((age-.12)/1.16)
     let X=-1.42-.74*h,Z=-2.41-1.54*h
     for(let j=0;j<3;j++){
      const d=age-2-j*2
      X+=.53*ease((d+.36)/.36)*ease((.77-d)/.63)-.102*ease((d+.73)/.26)*ease((-d-.22)/.24)
      Z+=[.025,-.104,.094][j]*ease((d+1)/.61)*ease((.83-d)/.52)
     }
     return V(X,.015,Z+4.24-near)
    }
    const p=spot(age),yaw=heading(age),scale=.087
    const retreat=ease((dt-.16)/.14)*ease((.88-dt)/.23),stride=max(run,retreat,cycle===1?ease((dt+.43)/.16)*ease((.23-dt)/.16):0)
    const feet={},phase=age*2.39
    for(let side of [-1,1])for(let rear of [0,1]){
     const z=rear?4.7:-3.24,off=(side===1?0:.5)+(rear?.5:0)
     const u=(phase+off)%1
     const anchor=time=>{
      const a=heading(time),base=spot(time)
      return base.add(V(side*1.84,0,z).applyAxisAngle(Y,a).multiplyScalar(scale))
     }
     const start=age-u/2.39
     const plant=anchor(start+.104).lerp(anchor(start+.523),ease((u-.5)*2))
     const local=plant.sub(p).applyAxisAngle(Y,-yaw).multiplyScalar(1/scale)
     const walk=stride*max(0,-sin(u*tau))
     const toe=rear?2.36:-2.92
     const fwd=mix(z+.41*side+toe*flight,local.z,stride)
     feet[(rear?'hind':'fore')+side]=[fwd,.64+walk*1.95+flight*(rear?1.88:1.04)+land*(rear?.34:0)]
    }
    const bob=.11*sin(t*4.8)+run*.26*sin(phase*tau*2)
    const a={feet,bob,flight,land,stretch,crouch,jaw,snap,alpha:opacity}
    const base=up(p,.29*flight+.21*ease((age-6.12)/.5))
    const wolf=model('wolf',base,1,yaw,0,0,a,false)
    const unit=wolf.userData.rawUnit
    wolf.scale.setScalar(scale/unit)
    wolf.position.sub(wolf.children[0].position.clone().multiplyScalar(scale/unit).applyAxisAngle(Y,yaw))
    wolf.updateMatrixWorld(true)
    const pos=(node,dx,dy,dz)=>V(dx,dy,dz).applyMatrix4(wolf.getObjectByName(node).matrixWorld)
    const eye=pos('skull',2.24,.69,-3.84)
    const mouth=pos('skull',0,-1.13,-6.12)
    const heart=pos('spine',0,1,-2)
    glow(heart,1.81,ink,.21*opacity)
    glow(eye,.27,soft,.93*opacity);cross(eye,.045*opacity,core)
    floorLight(p,2.26,ink,.3*opacity)
    for(let j=0;j<4;j++){
     const source=pos(j<2?'plume2':'spine',j%2?1:-1,j<2?0:3.25,j<2?1:-1.4)
     const trail=u=>{
      const former=spot(max(0,age-u*.46))
      return source.clone().add(former.sub(p).multiplyScalar(.69)).add(V(-u*(.47+.39*stretch),u*(.14+.086*sin(t*4-u*6+j))-.2*u*flight,u*.13*cos(t*3+j)))
     }
     path(trail,15,u=>.012*(1-u)*opacity,j%2?ink:soft,.57)
     for(let i=0;i<6;i++){
      const u=(noise(i+9*j)+age*.9)%1
      mote(trail(u).add(V(0,.134*sin(i+t*2)*u,.04*i*u)),.017*opacity*sin(PI*u),ink,u*5)
     }
    }
    if(age<.71||age>6.04){
     const u=age<.71?1-ease(age/.71):ease((age-6.04)/.64)
     for(let i=0;i<52;i++){
      const r=.31+.76*u,ang=i*2.4+u*1.42
      const v=base.clone().add(V(r*cos(ang),noise(i)*1.24+u*.44,.65*r*sin(ang)))
      mote(v,.028*sin(PI*u),i%3?ink:soft,ang)
     }
    }
    if(dt>=0&&dt<.41&&(id==='wolf'||cycle===1)){
     const at=mouth.clone();at.x=Math.max(-.61,Math.min(-.46,at.x));at.z+=.08
     target.rotation.z=-.109*sin(PI*dt/.41)
     target.rotation.x=-.082*sin(PI*dt/.41)
     glow(at,.87,ink,.84*ease((.23-dt)/.22))
     sparks(at,dt,.41,14)
    }
   }
  }

    if(id==='spirit_lord'){
   const age=t-x.release,life=ease(age/.55)*ease((25.58-age)/.58)
   const arc=(a,b,c)=>ease((t-a)/(b-a))*ease((c-t)/(c-b))
   const order=x.orders.filter(v=>v<=t).at(-1),d=order===undefined?-10:t-order
   const cmd=order!==undefined?ease(d/.23)*ease((3-d)/.39):0
   if(x.scout){
    const p=V(-1.32+1.88*sin(age*1.65),1.96+.38*cos(age*2.38),-3.98+.66*cos(age*1.65))
    model('raven',p,1.05,-PI/2-age*1.65,0,.33*cos(age*1.65),{alpha:life,flare:cmd,seed:1.75})
    glow(p,1.05,ink,.44*life)
    for(const [i,b] of x.seen.entries()){
     const k=cmd*ease((d-i*.16)/.33)
     if(k>0){
      const v=V(b[0],.05,b[1])
      ring(v,.32,.022*k,ink,.9,t,0,6);floorLight(v,1.42,ink,.61*k)
      const mark=up(v,.54+.069*sin(t*4+i))
      cross(mark,.15*k,soft);glow(mark,.51,ink,.58*k)
      path(u=>p.clone().lerp(mark,u).addScaledVector(Y,.4*sin(u*PI)),23,u=>.008*k*sin(PI*u)*ease((1.36-d)/.41),ink)
     }
    }
   }else if(life>0){
    const yaw=-2.17,scale=.084
    const travel=v=>ease((v-.26)/1.52)*.64
    const dist=travel(age),axis=V(0,0,-1).applyAxisAngle(Y,yaw)
    const p=V(-2.04,.007,-4.13).addScaledVector(axis,dist)
    const lift=order?ease(d/.51)*ease((.88-d)/.37):0
    const roar=order?ease((d-.11)/.34)*ease((.89-d)/.38):0
    const brace=cmd*ease((d-.59)/.32),walk=ease((age-.19)/.39)*ease((1.98-age)/.46)
    const jolt=x.hits.reduce((v,h)=>v+arc(h.at,h.at+.085,h.at+.46)*(h.absorb/1.26),0)
    const feet={},strides=[.19,.53,.76,1.04]
    for(const m of [-1,1])for(let rear of [0,1]){
     const z=rear?5.48:-4.98,step=strides[(m>0?2:0)+rear],u=clamp((age-step)/.68)
     const height=1.14+sin(PI*u)*2.22+(rear?0:lift*(6.47+m*.78))
     feet[(rear?'rear':'front')+m]=[z+.36*m+(dist-.64*ease(u))/scale-(rear?0:2.05*lift),height]
    }
    const a={feet,lift,brace,roar,jolt,roll:walk*sin(age*6.28),breath:.21*sin(3.43*t)+walk*.24*sin(age*11),look:-.56*(1-cmd)+.086*sin(t*2.7),alpha:life}
    const m=model('bear',p,1,yaw,0,0,a)
    m.scale.setScalar(scale/m.userData.rawUnit)
    m.position.sub(m.children[0].position.clone().multiplyScalar(m.scale.x).applyAxisAngle(Y,yaw))
    m.updateMatrixWorld(true)
    const node=(name,u,v,w)=>m.getObjectByName(name).localToWorld(V(u,v,w))
    const heart=node('hump',0,-.8,-8.6),shoulder=node('hump',0,2,-3)
    glow(shoulder,2.4,0x697bff,.31*life)
    floorLight(p,3.8,ink,.43*life)
    for(const side of [-1,1]){
     const eye=node('head',side*2.59,1.38,-6.14)
     glow(eye,.246,ink,.82*life);cross(eye,.039*life,core)
     const w=cmd*ease((3-d)/.5)
     if(w>0){
      const arcPoint=u=>V(.26+side*.82*sin(u*PI),.19+u*1.98,-2.62-.32*sin(u*PI))
      for(let j=0;j<4;j++){
       const strip=u=>arcPoint((j+.04+.92*u)/4)
       path(strip,12,u=>.016*w*sin(PI*u),j%2?ink:soft,.89)
       const joint=arcPoint(j/4);mote(joint,.052*w,ink,PI/4)
      }
      const tip=arcPoint(1)
      path(u=>heart.clone().lerp(tip,u).addScaledVector(Y,.22*sin(PI*u)),25,u=>.013*w*sin(PI*u),soft)
      glow(tip,.42,ink,.68*w)
      if(side===1)model('swap',tip,.18*w,0)
     }
     if(d>.83&&d<1.38){
      const foot=node('front'+side+'Paw',0,-1.03,-.57),q=clamp((d-.83)/.55)
      ring(foot,.65*ease(q),.026*sin(PI*q),soft,.93)
      sparks(foot,d-.83,.63,14)
     }
    }
    for(let i=0;i<5;i++){
     const start=node('hump',3+i*.66,6.1-i*1.15,-3)
     const tail=u=>start.clone().add(V(-u*(.87+.34*walk),u*(.29+.12*sin(t*4-u*6+i)),.14*u*sin(u*5+t+i)))
     path(tail,19,u=>.012*life*sin(PI*u),i%2?ink:0x9eafff,.86)
     for(let j=0;j<6;j++){
      const u=(noise(i*8+j)+t*.72)%1
      mote(tail(u).addScaledVector(Y,.094*sin(j+u*5)),.018*life*sin(PI*u),soft,i+t)
     }
    }
    if(life<1)for(let i=0;i<68;i++){
     const r=.57+(1-life)*.83
     mote(p.clone().add(V(r*cos(i*2.4+t),noise(i)*1.91+(1-life)*.45,r*sin(i*2.4+t))),.03*sin(PI*life),i%3?ink:soft,t+i)
    }
    for(const h of x.hits){
     const dt=t-h.at
     if(dt<-.59||dt>.57)continue
     const contact=V(.24,1.24,-2.57)
     if(dt<0){
      const head=chest.clone().lerp(contact,1+dt/.59)
      line(head,head.clone().lerp(chest,.134),.031,'#ffb438');glow(head,.49,0xff8821,.86)
      if(h.absorb>0){const k=ease((dt+.5)/.29);glow(contact,.53,ink,.35*k)}
     }else{
      const k=ease((.4-dt)/.38)
      glow(contact,.81,0xffa641,k);sparks(contact,dt,.4,14)
      if(h.absorb>0){
       const point=contact.clone().lerp(heart,ease(dt/.19));glow(point,.82,ink,k);
       glow(heart,1.6,ink,k);sparks(heart,dt,.75,25)
       ring(heart,.65*ease(dt/.36),.022*k,soft,.96,t,PI/2,8)
      }
     }
    }
   }
  }


  if(id==='necromancer'){
   const guard=id==='necromancer',bear=id==='spirit_lord',wolf=id==='wolf',span=bear?1.33:guard?1.23:1.32
   const age=max(0,inset),sw=guard?ease((inset-.48)/.7)*ease((.17-post)/.33):0
   let bite=bear?0:guard?ease((post+.27)/.25)*ease((.5-post)/.45):max(...[0,2,4].map(z=>ease((post-z+.37)/.34)*ease((.52-post+z)/.45)))
   const q=ease((age-.19)/(flight-.37)),sz=span*alive(0,.32)*(guard?ease((.95-post)/.54):1)
   const p=V(mix(-1.10,-1.34,q)+.39*bite,.042,mix(-3.13,bear?-3.62:-4.6,q)-.1*bite)
   let yaw=bear?PI+.44:mix(-.03,-PI*.49,q)
   if(guard)yaw=-.99+sw*.54
   if(guard){
    const n=ease(t/.21)*ease((.43-inset)/.48)
    seal(chest,.68*n,t*.43,true,5)
    model('legacyHex',chest,.5*n,PI,0,-t*.58)
    if(inset>0)for(let i=0;i<8;i++){
     let z=clamp(inset/.54-i*.046),s=sin(z*PI)
     const ribbon=v=>chest.clone().lerp(up(p,.48),v).add(V(cos(i*2.39)*s*.36,1.1*sin(v*PI),sin(7*v+i)*s*.29))
     model('shard',ribbon(z),.17*s,t,t,i)
     path(v=>ribbon(max(0,z-.31+.31*v)),11,v=>v*s*.022,ink)
    }
   }
   if(wolf){p.x=mix(-.83,-1.72,q)+.74*bite;yaw=mix(-.55,-PI*.5,q)}
   const jump=wolf?.41*bite+.063*abs(sin(t*11))*(1-q):0
   model(x.model,up(p,jump),sz,yaw,wolf?-.21*bite:0,0,guard?sw:bear?.1:.17+.74*(1-q)+.83*bite,true)
   floorLight(p,3.05*sz,ink,.47*ease(sz/.79))
   seal(p,sz*(wolf?.63:.87),t*.58,false,5)
   glow(up(p,.72),2.13*sz,bear?'#c986fe':ink,.48)
   if(sz>.01)fountain(p,.65*sz,1.52*sz,25,bear?'#cab3ff':ink,1,ease(sz/.53))
   if(wolf&&sz>0){
    for(let j=-1;j<=1;j++){
     let tail=z=>p.clone().add(V(.23-1.76*z,.9+j*.16+.17*sin(t*5+5*z+j)+.21*z,.1+.19*sin(z*8+j*4+t*6)).multiplyScalar(sz)).addScaledVector(Y,jump*(1-z))
     path(tail,21,z=>.024*sz*sin(PI*z)*(.66+bite),j?ink:soft,.77)
     for(let i=0;i<11;i++){let f=(i/11+t*.92)%1;mote(tail(f),.031*sz*sin(f*PI),ink,i+t)}
    }
   }
   if(bear){model('old_guard',V(.52,1.09,-2.6),.5*alive(.45,.32));seal(V(.52,1.09,-2.61),.65*alive(.45,.32),t,true)}
   if(!guard&&!bear)for(let j of [0,2,4]){sparks(up(chest,-.25),post-j,.83,19);if(post>j&&post<j+.34)target.rotation.z=.07*sin((post-j)*9)}
   if(guard&&age>0&&post<0)bolt(up(p,1),chest,.045*ease((age-.45)/.31)*ease(-post/.17),'#7effd0',8)
  }
  if(id==='flock'){
   for(let j=0;j<5;j++){
    const side=[-1,1,-1,1,-1][j],lag=[0,.105,.25,.38,.54][j],dt=post-lag
    const age=dt+.86,seed=j*2.39
    if(age<=0||dt>1.17)continue
    const alpha=ease(age/.18)*ease((1.17-dt)/.38)
    const fold=ease((dt+.43)/.28)*ease((.04-dt)/.15)
    const flare=ease((dt+.14)/.16)*ease((.49-dt)/.35)
    const approach=V(side*(1.85+.22*(j%3)),[2.26,1.93,2.63,2.48,1.78][j],-3.1)
    const start=V(side*(.48+j*.073),1.19+.078*j,-1.56)
    const contact=V(side*.34,[1.34,.9,1.68,1.46,1.04][j],-near+.57)
    const out=V(-side*(2.94+.28*j),[3.44,2.38,1.64,3.54,2.52][j],-near-1.42)
    const speed=V(-side*3.44,-1.52,-2.16)
    const curve=d=>{
     const h=d<0?.86:1.17,u=clamp(d<0?1+d/h:d/h),v=1-u
     const A=d<0?start:contact,B=d<0?approach:contact.clone().addScaledVector(speed,h/3)
     const C=d<0?contact.clone().addScaledVector(speed,-h/3):V(-side*2.82,[2.62,1.37,.81,2.86,1.68][j],-near+.12)
     const D=d<0?contact:out
     return A.clone().multiplyScalar(v*v*v).addScaledVector(B,3*v*v*u).addScaledVector(C,3*v*u*u).addScaledVector(D,u*u*u)
    }
    const p=curve(dt),dir=curve(dt+.018).sub(curve(dt-.018)).normalize()
    const yaw=Math.atan2(-dir.x,-dir.z),pitch=Math.asin(dir.y)*.65
    const bank=side*(.57*sin(PI*clamp(age/.8))-.68*sin(PI*clamp(dt/.83)))
    const bird=model('raven',p,j===0?.85:.71,yaw,pitch,bank,{seed,fold,flare,bank,freq:12.5+j*.87,alpha})
    bird.updateMatrixWorld(true)
    const at=bird.getObjectByName('crown').localToWorld(V(0,0,-4.32));glow(at,.139,soft,.39*alpha)
    glow(p,.91,ink,.31*alpha)
    for(let k of [-1,1]){
     const wing=bird.getObjectByName('quill'+k+'_1').localToWorld(V(k*7.42,.16,0))
     const tail=v=>curve(dt-v*.185).add(wing.clone().sub(p).multiplyScalar(1-.48*v)).addScaledVector(Y,.052*v*sin(v*6+t*7))
     path(tail,10,v=>.008*alpha*(1-v),k===1?ink:soft,.65)
     for(let i=0;i<4;i++){const u=(noise(i+9*j)+3*t)%1;mote(tail(u),.015*sin(PI*u)*alpha,ink,t+i)}
    }
    if(dt>=0&&dt<.31){
     const point=V(side*.24,contact.y-.075,-near+.36)
     glow(point,.78,ink,.79*ease((.26-dt)/.26));sparks(point,dt,.42,10)
     target.rotation.z+=side*.072*sin(PI*dt/.31)
     for(let k=0;k<4;k++){
      const chip=point.clone().add(V(dt*side*(.54+noise(k+j)),dt*(1.4*noise(k)-4.9*dt),dt*.64))
      mote(chip,.036*ease((.31-dt)/.15),k%2?ink:soft,t*5+j,1,false,2.14)
     }
    }
   }
   if(x.marked){
    for(let i=0;i<6;i++)line(chest,chest.clone().add(V(.31*cos(i*PI/3),.31*sin(i*PI/3),.025)),.018,0x70dcff)
   }
  }

  if(id==='meteor'||id==='pyromancer'){
   const sun=id==='pyromancer',q=clamp(inset/flight)
   const pos=v=>sun?V(.16,2.38+.09*sin(v*9),-5):V(-3.76*(1-v),.57+3.51*(1-v*v),-7+2*v)
   seal(foot,(sun?1+q*2.7:2.22)*power*ease((.23-post)/.36),t*.24,false,9)
   if(post<.09){
    const p=pos(q),s=(sun?1.05:1.34)*power*ease((.09-post)/.13)*(sun?ease(inset/.55)*(.42+.58*q):1)
    if(sun){
     burn(towards(foot,.26),ease(t/.18)*ease((.68-inset)/.62),.56)
     for(let i=0;i<6;i++){
      let v=clamp(inset/.96-i*.084),w=sin(v*PI)
      let flame=z=>up(foot,.22).lerp(p,z).add(V(cos(i*2.4+z*4.6)*(.65-.42*z),0,sin(i*2.4+z*4.6)*.43+.43))
      path(z=>flame(max(0,v-.58+.58*z)),22,z=>.059*z*w,i%2?ink:soft)
      glow(flame(v),.83*w,ink,.86)
      mote(flame(v),.13*w,soft,i+t)
     }
    }
    floorLight(p,5.5*s,ink,.83*ease(1-p.y/4))
    model(x.model,p,s,t*1.55,t*.62,t*.69)
    glow(p,4*s,ink,.96)
    if(!sun){
     let len=.51+2.83*ease(q/.72)
     for(let j=0;j<11;j++){
      const a=j*2.4,r=.43+noise(j)*.25
      const streak=z=>p.clone().add(V(-z*len*.87+r*sin(a)*(1-z*.64),z*len*(.44+q*.55)+.12*sin(t*8+z*9+j)+r*cos(a)*.59,.48-.74*z+.17*cos(a)).multiplyScalar(s))
      path(streak,19,z=>s*(1-z)**1.4*(j%3?.092:.051),j%3?'#fb4811':'#ffb629',.74)
      for(let i=0;i<11;i++){
       let u=(noise(i*31+j)+t*(.96+noise(i)*.67))%1
       let m=streak(u);m.y+=sin(i*7+j)*u*.65
       mote(m,s*(.114-.099*u)*sin(u*PI),i%3?ink:soft,j+2*t,.95)
      }
     }
     glow(p.clone().add(V(.28,-.38,.47)),1.77*s,'#fe6c0b',.89)
    }
    else for(let j=0;j<3;j++)mote(p.clone().add(V(1.09*cos(j*2.09+t*3),.73*sin(j*2.09+t*3),.42*sin(j+t))),.119*s,soft,t)
   }
   if(post>=0){sparks(sun?up(chest,1.3):up(foot,.5),post,2.3,96,true);bloom(foot,.67,sun?3.5:2.42)}
  }

  if(['brand','meteor'].includes(id)&&post>=0)burn(towards(foot,.27),end*ease(post/.13))
  if(id==='chains'){
   const a=alive(.03,.46)
   const mark=power*(1-ease(post/.18))
   model('legacyHex',chest,.44*mark,PI,0,t*.32)
   for(let side of [-1,1]){
    let start=V(2.64*side,.066,-4.58),stop=up(chest,.18*side)
    for(let i=0;i<4;i++){
     let v=(i+.5)*.25*a,p=start.clone().lerp(stop,v)
     model('chains',p,.49*a,0,.06,side*1.16)
     glow(p,.8*a,ink,.5)
    }
    if(post>=0)ring(chest,.58*end,.04*end*ease(post/.09),ink,.94,0,.24*side)
   }
  }
  if(id==='hex'||id==='claw'||id==='chains'){
   const p=up(chest,.12),n=id==='claw'?power*end:alive(flight-.05,.19)
   if(id!=='chains')model('legacyHex',p,.46*n,PI,0,sin(t)*.12)
   seal(p,.74*n*(id==='chains'?ease((.63-post)/.36):1),t*.39,true,5)
  }
  if(['drain','harvest'].includes(id)){
   const a=chest.clone(),b=left
   const c=id==='heat'?soft:id==='drain'?'#ff739b':'#70ffc8'
   if(id!=='heat')model('legacyHex',a,.48*power*ease((.1-post)/.47),PI)
   if(inset>=0){
    for(let j=0;j<3;j++){
     const v=clamp((inset-j*.09)/flight)
     const curve=f=>a.clone().lerp(b,f).add(V(sin(f*6+2.09*j)*.42*sin(f*PI),sin(PI*f)*(.47+.25*cos(f*6+j*2.09)),0))
     const p=curve(v),n=sin(v*PI)
     path(z=>curve(max(0,v-.47+.47*z)),25,z=>.031*z*n,j===0?c:ink,1)
     glow(p,.64*n,c,.88)
     model(id,p,n*(id==='harvest'?.19:.12),PI,.08,t)
    }
    glow(left,.34,ink,flash)
   }
  }
  if(ally){
   let n=alive(.01,.36)
   if(id==='cleanse'||id==='artifact'){
    let q=power*(id==='artifact'?end:ease((.44-post)/.4))
    if(q>0){for(let j=0;j<6;j++)ring(up(foot,.16+.29*j),.62,.023*q,'#8dde41',.76,t+j,0,12,.51)}
   }
   if(id==='light'||id==='light_archon'){
    const a=left,b=towards(chest,.24)
    if(inset>=0){
     let p=a.clone().lerp(b,pct)
     const vis=id==='light'?ease((.54-post)/.4):end
     bolt(a,p,.042*vis,core,16,.91)
     if(id==='light_archon'){
      let f=post<0?1-pct:ease(post/.82)
      for(let j=0;j<4;j++){let v=a.clone().lerp(b,clamp(f+.04*j));cross(v,.062*vis,soft)}
     }
     model(x.model,p,(id==='light'?.27:.4)*n,PI,0,sin(t)*.23)
     glow(p,1.75*n,ink,.68)
    }
   }
   if(id==='spring'||id==='cleanse'){
    model(id,foot,.97*n,PI,t*.04,0,0,true)
    if(id==='cleanse'){
     for(let i=0;i<15;i++){
      const t0=clamp((post-noise(i)*.18)/.77),a=i*2.4,p=V(cos(a)*(.48+t0*1.11),.41+i*.067+sin(PI*t0)*.78,-5+sin(a)*.89)
      mote(p,.126*power*(1-t0),'#71a639',a+t*5,1,true)
      if(t0>0)cross(p,.083*sin(PI*t0),soft)
     }
     if(post>0)ring(up(foot,.061+2.43*ease(post/.61)),.91,.042*ease((.73-post)/.24),core,1)
    }
    else for(let i=0;i<3;i++){
     let q=(max(0,post)+i*.53)%1.6/1.6
     ring(up(foot,q*2.33),.78+.21*q,.026*n,soft,sin(PI*q),t+i)
    }
   }
   if(id==='guardian'){
    model(id,up(enemy,1.18),2.48*n,PI,.03*sin(5*t))
    ring(up(foot,2.16),.5*n,.028,soft,1)
    for(let i=0;i<4;i++)ring(chest,(1.25+i*.12)*n,.017,ink,.84,t*.4+i*PI/2,1.52,19,.19)
   }
   if(id==='dawn'){
    model(id,up(tip,1.07),.84*n,PI,0,t*.53)
    for(let i of [-1,1]){const v=V(1.78*i,0,-5.5);model('illusion',v,1.08*power*end,PI-i*.34,0,0,0,true);if(post>=0)fountain(v,.54,2.14,25,ink,1,ease(post/.16))}
    seal(foot,2.7*n,t*.27,false,12)
    bloom(up(foot,.1),.87,3.98)
   }
   if(!['guardian','artifact','cleanse'].includes(id)&&post>=0){
    fountain(foot,.72,2.38,57,ink,1,ease(post/.13))
    for(let i=0;i<5;i++){
     let q=(post*.76+i*.196)%1,v=V(.77*cos(i*2.4),.15+1.97*q,-4.38+sin(i*2.4)*.43)
     let r=.104*sin(PI*q)*end*ease(post/.14)
     line(v.clone().add(V(-r,0,0)),v.clone().add(V(r,0,0)),r*.5,deep)
     line(up(v,r),up(v,-r),r*.5,deep)
    }
   }
  }
  if(post>=0&&!['flock','rune_blade','trap','frost_lord','circle','drain','harvest','heat','flow','affinity','inscription','artisan','focus','barrier','veil','illusion','recognition','swap','wall','artifact','wolf'].includes(id)){
   const p=['trap','circle','meteor','trail','frost_lord'].includes(id)?up(foot,.21):chest
   const size=id==="runeStrike"?.42:id==="touch"?.46:strike?.7:1.08
   glow(p,3.3*size,ink,flash);glow(p,1.82*size,core,flash*.65)
   sparks(p,post,size,k==='fire'?52:35,k==='fire'||k==='heal')
   if(!ally&&k==='frost'&&id!=='frost_lord'&&id!=='shatter'){
    if(iceShot||id==="touch"){
     for(let i=0;i<15&&post<1.1;i++){
      const a=i*2.4,v=1.2+noise(i)*2.1,h=1.6+sin(a)*v
      const floorTime=(h+Math.sqrt(h*h+19.62*(p.y-.055)))/9.81
      const dt=max(0,post-floorTime),s=min(post,floorTime)
      const y=dt>0?.055+max(0,dt*(1.12-4.905*dt)):p.y+h*s-4.905*s*s
      model('shard',V(v*cos(a)*(s+.24*dt),y,p.z+.12+(.4+noise(i+13)*2)*(id==='touch'?.38:1)*(s+.24*dt)),(.052+.088*noise(i+37))*ease((1.1-post)/.4),i+s*4,a+s*8,-a)
     }
    }else for(let i=0;i<9;i++){
     const a=i*2.4,u=clamp(post/.58),d=size*u*(1.12+noise(i)*1.12)
     model('shard',p.clone().add(V(cos(a)*d,sin(a)*d+u*.88-1.68*u*u,.05+sin(i)*d*.34)),.22*size*sin(PI*u),i,t*3,-a)
    }
   }else if(k==='rune'&&id!=='trap'&&id!=='runeStrike')bloom(p,.37,size,1.54)
   else if(k==='dark'&&post<.6)for(let i=0;i<5;i++){
    let q=post/.6;ring(p,size*(1.3-q),.026*sin(q*PI),ink,.82,t*2+i*tau/5,1.51,9,.12)
   }
   blast.position.copy(p);blast.color.set(ink);blast.intensity=flash*3
  }
  return finish()
 }
 return {frame,resize,renderer}
}
