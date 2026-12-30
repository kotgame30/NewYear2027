/* Northern Atlas / stage 07. Right-handed model, mirrored for the off hand.
   time = playback seconds, angles in radians. All keys can be sampled out of order.
   Group / mesh names double as pivots for authoring a non-browser version. */
(function(){
'use strict'
const T=THREE, {sin,cos,PI}=Math
const XYZ=(x=0,y=0,z=0)=>new T.Vector3(x,y,z), ZAXIS=XYZ(0,0,1)
const clamp=n=>Math.min(1,Math.max(0,n)), mix=(a,b,k)=>a+(b-a)*k
function ease(k){k=clamp(k);return k*k*(3-2*k)}
const ramp=(k,a,b)=>ease((k-a)/(b-a)), arc=(u,a,b,c)=>ramp(u,a,b)*(1-ramp(u,b,c))
const palette={
 frost:[0x673820,0x211c28,0x46d1ff,0xd7fcff],
 rune:[0x474358,0x252731,0xffbb39,0xffefb4],
 spirit:[0x315157,0x142431,0x63ecca,0xd8fff5],
 fire:[0x922226,0x3c1419,0xff581b,0xffef80],
 dark:[0x4c285f,0x21162c,0xc96bff,0xf5c1ff],
 heal:[0xebe1bb,0x26524a,0xffc845,0xfff6d2]}
const groups={
 lance:1,ember:1,pulse:1,light:1,hex:1,flock:1,
 touch:2,runeStrike:2,brand:2,claw:2,rune_blade:2,
 wall:3,barrier:3,guardian:3,veil:3,
 circle:4,trap:4,trail:4,frost_lord:4,spring:4,
 meteor:5,pyromancer:5,dawn:5,light_archon:5,
 hexmark:6,inscription:6,focus:6,flow:6,affinity:6,recognition:6,harvest:6,artifact:6,heat:6,artisan:6,
 shatter:7,flare:7,chains:7,cleanse:7,swap:7,drain:7,
 wolf:8,illusion:8,spirit_lord:8,necromancer:8}
const families={
 // horizontal reach, height, pitch, roll, curl, finger spread, rhythm
 frost:[.39,-.405,.39,-.62,.31,.095,1.3],
 rune:[.355,-.45,.335,-.28,.52,.06,1.12],
 spirit:[.375,-.37,.42,-1.34,.4,.13,1.45],
 fire:[.425,-.405,.23,-1.74,.61,.104,1.88],
 dark:[.32,-.34,.375,-.82,.82,.145,1.16],
 heal:[.32,-.475,.19,-1.83,.24,.082,.85]}
function group(parent,name){
 let root=new T.Group();root.name=name;parent.add(root);return root
}
// Batch cuboids per joint, with a different value on each face. Unit = mm.
function blocks(parent,name,material){
 let pos=[],rgb=[],normals=[],indexes=[],tints=[]
 function box(x,y,z,w,h,d,col,turn=0,axis='z',value=1){
  const center=XYZ(x,y,z),rot=new T.Quaternion().setFromAxisAngle(XYZ(axis==='x'?1:0,axis==='y'?1:0,axis==='z'?1:0),turn)
  let c=new T.Color(typeof col==='number'?col:0xffffff),count=pos.length/3
  for(let f=0;f<6;f++){
   let k=f%3,a=(k+1)%3,b=(k+2)%3,sign=f<3?1:-1
   let start=pos.length/3,n=XYZ().setComponent(k,sign).applyQuaternion(rot)
   let shade=value*[.83,1,.93,.95,.72,.865][f]
   for(let [i,j] of [[-1,-1],[1,-1],[1,1],[-1,1]]){
    let v=XYZ().setComponent(k,sign).setComponent(a,i*sign).setComponent(b,j)
    v.multiply(XYZ(w*.5,h*.5,d*.5)).applyQuaternion(rot).add(center)
    pos.push(v.x*.001,v.y*.001,v.z*.001);normals.push(n.x,n.y,n.z)
    rgb.push(c.r*shade,c.g*shade,c.b*shade)
   }
   indexes.push(start,start+1,start+2,start,start+2,start+3)
  }
  if(typeof col==='string')tints.push([count,Number(col),value])
 }
 function bake(){
  const geo=new T.BufferGeometry()
  geo.setAttribute('position',new T.Float32BufferAttribute(pos,3))
  geo.setAttribute('normal',new T.Float32BufferAttribute(normals,3))
  geo.setAttribute('color',new T.Float32BufferAttribute(rgb,3))
  geo.setIndex(indexes)
  let mesh=new T.Mesh(geo,material);mesh.name=name;parent.add(mesh)
  if(tints.length)mesh.userData.recolor=colors=>{
   let attr=geo.attributes.color
   for(let [count,channel,gain] of tints){
    let c=colors[channel]
    for(let i=0;i<24;i++){
     let shade=gain*[.83,1,.93,.95,.72,.865][Math.floor(i/4)]
     attr.setXYZ(count+i,c.r*shade,c.g*shade,c.b*shade)
    }
   }
   attr.needsUpdate=true
  }
  return mesh
 }
 return {box,bake}
}
const leather=0x243450,shadow=0x151f33,steel=0x475f7c,stitch=0x825c40,gold=0xd69345,cream=0xffdb94
function hand(camera,side,mat,gem){
 const base=group(camera,side<0?'caster.left':'caster.right');base.scale.x=side
 const wrist=group(base,'wrist'),sleeve=group(base,'sleeve'),finger=[]
 // tapered sleeve extending from wrist towards the elbow on local +Z
 {
 let {box:B,bake}=blocks(sleeve,'wool.cuff',mat)
 B(0,0,180,112,106,304,'0')
 B(0,0,254,127,116,270,'0',0,'z',.85)
 B(0,0,299,143,128,240,'0')
 for(let j=0;j<4;j++){
  const theta=j*PI/2,c=cos(theta),s=sin(theta)
  const detail=(x,y,z,w,h,d,col,value=1)=>B(x*c-y*s,x*s+y*c,z,w,h,d,col,theta,'z',value)
  let r=j%2?71:64
  detail(-41,r,253,26,5,148,'0',.63);detail(40,r,216,20,5,74,'0',1.25)
  detail(-39,r+3,205,13,4,19,'0',.84);detail(32,r+3,224,8,4,28,'0',.65)
  detail(0,r,240,12,4,122,'1');detail(0,r+1,193,6,4,28,gold)
  detail(0,r+1,214,11,4,12,stitch)
  detail(15,r-5,130,13,4,18,0xedc175)
  detail(15,r-4,130,7,5,9,stitch)
 }
 B(0,0,148,118,113,36,'1')
 B(0,0,133,121,116,8,gold)
 B(0,0,159,120,115,5,0xa96532)
 B(0,0,92,115,110,14,0x452a26)
 B(0,0,90,116,111,6,0xc68a49)
 for(let s of [-1,1]){
  B(0,s*55,116,18,3,33,'1');B(0,s*57,112,7,2,24,stitch)
  B(s*57,0,116,3,22,33,'1')
  B(0,s*60,173,22,6,12,'0',0,'z',1.2)
 }
 B(0,0,48,121,120,50,0xe3c190)
 // tufts of pale fur offset in height along all four seams
 const wool=[0xf3d4a0,0xe4b688,0xffe5b7,0xd09c73,0xffdaa4]
 for(let i=0;i<4;i++){
  const n=i*PI/2
  for(let j=0;j<7;j++){
   let l=j*17-51,h=58+(j*9+i*3)%5,z=45+(7*j+5*i)%13
   B(cos(n)*l-sin(n)*h,sin(n)*l+cos(n)*h,z,18,15,37+((9*j+2*i)%17),wool[(j*3+i)%5],n)
   if(j===1||j===2||j===4||j===5)B(cos(n)*l-sin(n)*(h+8),sin(n)*l+cos(n)*(h+8),z+9-(j%2)*18,14,9,13+(j%3)*6,wool[(j+2*i)%5],n)
  }
 }
 sleeve.scale.set(.86,.85,1)
 B(0,0,15,94,83,27,shadow)
 B(0,0,4,91,77,8,stitch)
 B(0,0,-6,77,67,16,leather)
 bake()
 }
 {
 const {box:B,bake}=blocks(wrist,'glove',mat)
 B(0,0,-18,76,51,54,shadow);B(0,0,-53,90,46,74,leather)
 B(0,-2,-67,87,46,53,leather)
 B(-19,-18,-47,37,26,51,0x21304b,.12,'y')
 B(0,0,-16,88,60,21,0x343546)
 B(0,0,-9,90,62,7,0x6d4634);B(0,0,-22,90,61,4,stitch)
 B(-2,24,-51,72,8,42,0x2a3952)
 B(0,26,-48,42,6,44,0x35405a,.785,'y')
 B(0,30,-48,30,4,30,gold,.785,'y')
 B(0,33,-48,23,4,23,0x11192d,.785,'y')
 B(-38,23,-60,5,6,31,steel)
 for(let sign of [-1,1]){
 B(sign*44,6,-49,5,11,33,steel)
 B(sign*46,7,-54,5,7,9,stitch)
 B(sign*22,29,-16,11,5,10,0xc2833e)
 B(sign*22,31,-16,6,5,7,0xffd88f)
 }
 for(let i=0;i<4;i++){
  B(-33+i*22,20,-79,17,8,20,i===0?0x40516a:steel)
  B(-33+i*22,24,-86,11,3,4,0x5a6a83)
 }
 bake()
 const {box:E,bake:lit}=blocks(wrist,'sigil',gem)
 E(0,36,-48,16,4,16,'2',.785,'y');E(0,38,-48,5,2,14,'3')
 E(0,38,-48,13,2,5,'3')
 for(let i of [-1,1])E(i*26,29,-48,5,3,5,'2',.785,'y')
 lit()
 }
 const digits=['index','middle','ring','little','thumb']
 for(let j=0;j<5;j++){
  const thumb=j===4,L=[41,45,41,33,38][j],W=[20.5,21,20,18,24][j],D=[35,38,34,29,30][j]
  let a=group(wrist,digits[j]),b=group(a,digits[j]+'.tip')
  a.position.set(...(thumb?[-.035,-.011,-.038]:[(-33+j*22)*.001,-.003,-.087+(j===3?.006:0)]))
  b.position.set(0,0,-L*.001)
  {
   const {box:B,bake}=blocks(a,'leather',mat)
   B(0,0,-L/2,W,24,L+12,leather)
   B(0,9,-L/2,W-3,9,L-4,steel)
   B(0,0,-L+5,W+1,26,8,shadow)
   B(0,10,-L+6,W-3,7,4,stitch)
   bake()
  }
  {
   const {box:B,bake}=blocks(b,'suede',mat)
   B(0,0,-8,W-.4,22,26,shadow)
   B(0,6,-9,W-3,12,15,0x435574)
   B(0,-2,-D+9,W-2,20,24,0x844732)
   B(0,5,-D+9,W-3,10,19,0xc78050)
   B(0,0,-D+2,W-4,17,10,0xaa6948)
   bake()
  }
  finger.push({a,b})
 }
 let sword,source
 if(side===1){
  sword=group(wrist,'blade.grip');sword.position.set(0,-.034,-.061)
  const {box:B,bake}=blocks(sword,'blade',mat)
  B(0,0,0,182,23,24,0x381e19)
  for(let j=-4;j<=4;j++)B(j*18,0,0,5,25,26,stitch)
  B(92,0,0,25,33,34,gold);B(108,0,0,11,20,23,cream)
  B(-79,0,0,20,29,135,0x87562d)
  B(-83,0,0,13,30,114,gold)
  for(let i of [-1,1]){
   B(-96,0,i*66,25,23,22,gold);B(-112,0,i*75,14,16,15,cream)
  }
  B(-87,0,0,51,35,51,gold,PI/4,'y')
  B(-89,0,0,34,38,35,0x29233c,PI/4,'y')
  B(-267,0,0,332,12,54,0x9dbbd1)
  B(-259,0,0,316,14,43,0x57759a)
  B(-237,0,0,257,17,16,0x344163)
  B(-267,0,-24,333,14,7,0xe5faff)
  B(-267,0,24,333,14,7,0xb8daee)
  for(let j=0;j<5;j++){
   B(-436-j*10,0,0,11,11-j,45-j*9,0xddf6ff)
   if(j<4)B(-434-j*10,0,0,10,13-j,29-j*8,0x6392b9)
  }
  bake()
  const {box:E,bake:lit}=blocks(sword,'blade.inlay',gem)
  E(-89,0,0,23,40,23,'2',PI/4,'y')
  E(-89,0,0,11,42,11,'3',PI/4,'y')
  for(let i=0;i<4;i++){E(-147-i*47,0,0,10,20,10,'2',PI/4,'y')}
  E(-269,0,0,303,18,4,'2')
  lit()
  source=XYZ(-.449,0,0)
 }
 return {base,wrist,sleeve,finger,sword,source,side,anchor:XYZ()}
}

window.makeHands47=function(camera){
 const cloth=new T.MeshLambertMaterial({vertexColors:true,emissive:0x100e13})
 const glow=new T.MeshBasicMaterial({vertexColors:true,toneMapped:false})
 const hands=[hand(camera,-1,cloth,glow),hand(camera,1,cloth,glow)],ret=hands.map(h=>h.anchor)
 let prev
 const incoming=XYZ(),outgoing=XYZ(),across=XYZ(),matrix=new T.Matrix4(),line=XYZ()
 function animate(school,id,phase,u,t){
  if(!palette[school])school='frost'
  if(prev!==school){
   prev=school
   let c=palette[school].map(k=>new T.Color(k))
   for(let h of hands)h.base.traverse(o=>o.userData.recolor?.(c))
  }
  u=clamp(u||0);t=t||0
  id=(id||'').replace(/^magic\./,'')
  const type=groups[id]||0,blade=type===2
  const charging=phase==='charge',throwing=phase==='cast',holding=phase==='hold',restoring=phase==='recover'
  const aspect=camera.aspect,view=Math.tan(camera.fov*PI/360)/.577350269
  const [chX,chY,chPitch,chRoll,chCurl,chFan,tempo]=families[school]
  const magicPower=charging?ramp(u,.02,.94):throwing||holding?1:restoring?1-ramp(u,.06,.98):0
  const snap=throwing?ramp(u,.04,.62):holding||restoring?1:0
  const push=throwing?arc(u,.1,.56,1):0, recoil=throwing?arc(u,.56,.81,1):0
  const wind=charging?arc(u,0,.24,.63):0,
        flick=charging?arc(u,.22,.59,1):0,
        drift=holding?ramp(u,0,1):restoring?1:0,
        follow=restoring?arc(u,0,.38,1):0
  const down=type===4, calm=type===6
  const bow=charging?ramp(u,.45,1):throwing?1-ramp(u,0,.35):0
  const breath=sin(t*2.14),offset=sin(tempo*3.1*t)
  camera.updateWorldMatrix(true,false)
  for(const h of hands){
   const {wrist,sleeve,side,finger,sword}=h
   const right=side===1, leader=!right&&type===1, trailer=right&&type===1
   const wield=right&&blade
   if(sword)sword.visible=blade&&!(id==='claw'&&animate.shadow32)&&id!=='brand'&&id!=='rune_blade'
   const f=magicPower
   const trace=flick*side
   const relax=right?.035:0, breathe=.015*breath+.005*sin(4*t+side)
   let x0=.512+relax+.009*sin(t*1.65+side),y0=-.665-relax+breathe,depth=.546
   let x=chX+.04+relax*.55,y=chY-relax,roll=chRoll,pitch=chPitch,turn=.585,curl=chCurl,fan=chFan
   let x1=.35,y1=-.355,z1=.685,r1=-.24,p1=.38,yaw1=.63,c1=.085
   if(school==='rune'){x+=trace*.091;y+=flick*.115;roll+=trace*.45;c1=.13}
   if(school==='spirit'){y+=trace*.165;roll-=flick*.61;y1=-.285;r1=-1.05}
   if(school==='fire'){pitch+=flick*.22;x+=.07*flick;y1=-.325;r1=-.72}
   if(school==='dark'){x-=trace*.058;y+=flick*.125;turn+=.11*flick;c1=.46;y1=-.31;r1=-.72}
   if(school==='heal'){x+=flick*.098;y-=.065*flick;r1=-1.32;p1=.33}
   if(type===1){
    if(leader){x+=.101;y+=.01;turn=.805;pitch+=.23;roll+=.66;x1=.325;y1=-.34;z1=.66;r1=.15;yaw1=.63;p1=.54}
    if(trailer){x+=.055;y-=.19;turn=.73;x1=.57;y1=-.64;z1=.54;r1=-1.25;c1=.56}
   }else if(type===3){
    roll=-.29;turn=.47;pitch=.47;curl=.53;x=.365;y=-.51
    x1=.423;y1=-.31;p1=.565;r1=.03;yaw1=.36;z1=.69
   }else if(type===4){
    y=-.32;roll=-.34;curl=.39;x1=.30;y1=-.59;p1=-.21;r1=.03;yaw1=.48;z1=.67
   }else if(type===5){
    x=.52;y=-.26;turn=.57;pitch=.68;roll=-1.52;curl=.45
    x1=.38;y1=-.325;p1=.44;r1=-.42;z1=.72
   }else if(type===6){
    x=.434;y=-.45;turn=.84;pitch=.36;roll=-1.23;curl=.355
    x1=.35;y1=-.44;p1=.26;r1=-1.52;yaw1=.76;c1=.39;z1=.57
   }else if(type===7){
    x=.369;y=-.37;pitch=.50;roll=-.64;curl=.48
    x1=.56;y1=-.492;p1=.43;r1=-1.38;c1=.54;z1=.54
    if(id==='chains'||id==='drain'){x=.44;curl=.13;x1=.297;c1=1.03;r1=-.95;y1=-.54}
   }else if(type===8){
    x=.465;y=-.48;roll=-1.33;pitch=.25;curl=.51
    x1=.425;y1=-.30;p1=.38;r1=-1.25;yaw1=.53
   }else if(blade&&!right){
    x=.36;y=-.53;turn=.85;roll=-.55;curl=.47
    x1=.635;y1=-.69;p1=.3;r1=-1;c1=.73;z1=.51
   }
   // Characterful strokes. All deltas reach zero at the same boundaries as the main gestures.
   const sign=charging?2*PI*ease(u):0
   const loopX=flick*cos(sign),loopY=flick*sin(sign)
   switch(id){
    case 'flare':x-=side*.123*trace;y+=.108*trace;roll-=side*.53*trace;break;case 'circle':x-=.089*loopX;y+=.154*loopY;break
    case 'trap':case 'inscription':case 'artifact':case 'artisan':
     x+=right?.085*loopX:-.052*loopX;y+=(right?.125:-.07)*loopY;roll+=trace*.43;break
    case 'meteor':y+=.098*flick;roll-=.25*trace;break
    case 'ember':y+=trace*(right?.035:.065);x1-=side*.059*trace;break;case 'spirit_lord':case 'illusion':case 'wolf':y+=.095*trace;x1+=.075*side;break
    case 'drain':x+=.102*trace;y-=.09*loopX;break
    case 'cleanse':case 'flock':x+=.067*loopY;y+=.082*loopX;break
    case 'light':case 'hex':x+=.086*loopY;roll-=.2*loopX;break
    case 'affinity':case 'veil':case 'dark':case 'dawn':case 'light_archon':y+=.091*trace;break
    case 'swap':case 'chains':roll-=.56*trace;y+=.158*trace;break
    case 'pyromancer':x+=.054*trace;roll-=.25*trace;break
    case 'frost_lord':case 'spring':x+=.065*trace;y1-=.036;break
    case 'wall':y+=.14*trace;break
    case 'necromancer':x+=.066*loopY;y1+=.086*side;break
   }
   const hot=trailer?.3:calm?.22:1
   let X=mix(x0,mix(x,x1,snap),f)+.065*wind+.01*offset*f+.065*follow
   let Y=mix(y0,mix(y,y1,snap),f)-.09*wind+breathe*.65*f+.042*push*hot-.065*drift*f-.06*follow
   let Z=mix(depth,mix(.51,z1,snap),f)-.033*bow+.059*push*hot-.025*recoil-.042*drift*f
   let Pitch=mix(.515,mix(pitch,p1,snap),f)-.11*wind+.088*recoil+.095*follow
   let Turn=mix(.63,mix(turn,yaw1,snap),f)+.022*offset-.09*follow
   let Roll=mix(.12,mix(roll,r1,snap),f)+side*.026*breath-.135*recoil
   let Curl=mix(.36,mix(curl,c1,snap),f)+.022*breath+.165*wind+.124*bow-.11*push*hot+.1*follow
   let Fan=mix(.106,mix(fan,down?.088:.128,snap),f)+.022*push
   if(id==='illusion'){
     const bind=arc(t,.03,.35,.68),part=arc(t,.43,.81,1.32),rest=ramp(t,.87,1.51)
     X=mix(X-.19*bind+.118*part,.64,rest);Y=mix(Y+.109*bind-.15*part,-.76+breathe,rest)
     Z+=.079*part;Roll+=.46*bind-.21*part;Curl+=.32*bind-.23*part
    }
    if(id==='pyromancer'){
     const bind=arc(t,.08,.68,1.21),lift=ramp(t,.56,1.25),blast=animate.solar||0,rest=animate.fadeSun||0
     X=.57-.26*bind+.16*blast;Y=-.61+(.34*lift+.23*bind-.16*blast+.031*sin(4*t+side))*(1-rest)+breathe
     Z=.56+.12*bind+.17*blast;Curl=.35+.44*bind-.24*blast;Roll+=.49*bind-.25*blast
    }
    if(id==='meteor'){
     const lift=ramp(t,.08,1.36),slam=ramp(t,1.4,1.69),relax=ramp(t,1.87,2.7),pull=lift*(1-relax)
     X=.56+.16*pull-.19*arc(t,1.33,1.67,1.98)
     Y=-.62+breathe+pull*(.96-1.08*slam)+.038*side*sin(t*5)*pull
     Z=.54+.17*arc(t,1.38,1.7,2.1);Roll+=pull*.53;Curl=.35-.23*pull+.48*arc(t,1.33,1.65,2.03)
    }
    if(id==='trail'){
     const sweep=arc(t,.08,.54,1.1),run=ramp(t,.55,.94)*(1-ramp(t,1.91,2.4))
     X=.57+.13*sweep+.035*run*sin(12*t);Y=-.64+.29*sweep+.08*side*run*sin(12*t)+breathe
     Z=.56+.12*sweep+.052*side*run*cos(12*t);Curl=.27+.39*run;Roll+=.51*sweep
    }
    if(id==='heat'){
     const receive=arc(t,.65,1.44,2.25),close=arc(t,1.32,1.59,2.1)
     if(!right){X+=.064*receive;Y+=.145*receive-.095*close;Z+=.08*receive;Roll-=.56*receive;Curl+=.63*close-.15*receive;Fan+=.065*receive}
     else{Y-=.23*receive;X+=.1*receive}
    }
    if(id==='wolf'){
     const open=arc(t,.15,.54,.88),lower=ramp(t,.55,1.08)
     X=mix(X+.11*open,.69,lower);Y=mix(Y-.09*open,-.847+breathe,lower);Curl-=open*.19
    }
    if(id==='spirit_lord'){
     const rest=ramp(t,.96,1.52),cmd=animate.call||0
     X=mix(X,.64,rest)-.27*cmd;Y=mix(Y,-.81+breathe,rest)+.39*cmd
     Z+=.09*cmd;Roll+=.53*cmd;Curl-=.21*cmd
    }
    if(id==='flock'){
     const coil=arc(t,.03,.43,.715),fanout=arc(t,.43,.74,1.22),relax=ramp(t,.83,1.45)
     X=mix(X-.19*coil+.13*fanout,.65,relax);Y=mix(Y+.08*coil+.15*fanout,-.8+breathe,relax)
     Curl+=.28*coil-.21*fanout;Roll+=.37*coil-.44*fanout;Fan+=.065*fanout
    }
    if(id==='swap'){
     const coil=arc(t,0,.42,.69),crossing=arc(t,.4,.678,.93),spread=arc(t,.68,.99,1.46)
     X-=coil*.16+crossing*.38-spread*.13
     Y+=coil*.12+side*.18*crossing-.083*spread
     Z+=.09*crossing-.065*spread
     Curl+=.36*crossing-.17*spread;Roll+=.49*coil-.37*spread
     const rest=ramp(t,1.23,1.92)
     X=mix(X,.59,rest);Y=mix(Y,-.69+breathe,rest)
    }
    if(id==='barrier'){
     const bind=arc(t,.03,.325,.66),brace=ramp(t,.34,.635)*(1-ramp(t,animate.drop,animate.drop+.52))
     X=mix(X,.51,brace)-.22*bind;Y=mix(Y,-.16+.018*sin(5*t),brace)+.07*bind
     Z=mix(Z,.63,brace)-.083*animate.kick
     Roll=mix(Roll,.17,brace)+.45*bind;Pitch=mix(Pitch,.63,brace)+.15*animate.kick
     Curl=mix(Curl,.12,brace)+.27*animate.kick;Fan+=.065*brace
    }
    if(id==='trap'){
     const bind=arc(t,.03,.45,.82),press=arc(t,.49,.72,1.16)
     X-=.18*bind-.13*press;Y+=.095*bind-.09*press
     Z+=.104*press;Roll+=.49*bind;Curl+=.32*bind-.23*press
     if(!right){Pitch+=.34*press;Fan+=.064*press}
    }
    if(id==='pulse'){
     const coil=arc(t,.03,.43,.612),palm=arc(t,.44,.613,.936),kick=arc(t,.613,.718,1.16)
     if(!right){
      X+=.18*coil-.12*palm+.064*kick;Y+=.095*coil-.05*kick
      Z+=.145*palm-.071*coil-.056*kick
      Curl+=.28*coil-.27*palm;Fan+=.065*palm;Pitch+=.21*kick;Roll-=.33*coil
     }else{X-=.19*coil;Y+=.12*coil-.105*palm;Roll+=.31*coil}
    }
    if(id==='frost_lord'){
     const coil=arc(t,.08,.72,1.14),press=arc(t,.83,1.24,1.94),sweep=arc(t,1.13,1.63,2.24)
     X-=coil*.16-sweep*.19;Y+=coil*.09-press*.12+sweep*.14;Z+=press*.09
     Roll+=coil*.42-sweep*.26;Pitch+=press*.29;Curl+=.19*coil-.12*sweep
    }
    if(!wield){Pitch+=.14*f*(1-snap);Turn+=.065;Fan+=.036}
   if(!right&&(id==='wolf'||id==='spirit_lord')){
    // Clear the summoning lane as soon as the spirit passes the hand.
    const clear=throwing?ramp(u,.48,.99):holding?1:restoring?1-ramp(u,.02,.92):0
    X=mix(X,.855+.008*offset,clear);Y=mix(Y,-.907+breathe,clear)
    Z=mix(Z,.512,clear);Pitch=mix(Pitch,.165,clear);Turn=mix(Turn,.49,clear)
    Roll=mix(Roll,.17,clear);Curl=mix(Curl,.46,clear)
   }
   if(id==='light_archon'){
    const cup=arc(t,0,.61,1.19),lift=arc(t,.56,1.14,1.91),hold=Math.min(1,Math.max(0,(t-1.1)*2))
    X=.59-.31*cup+.08*lift-.09*hold;Y=-.65+.27*cup+.35*lift+.11*hold+breathe
    Z=.53+.13*lift;Roll+=.58*cup-.47*lift;Curl=.35+.2*cup-.26*lift;Fan+=.065*lift
   }
   if(id==='dawn'){
    const cup=arc(t,0,.51,1.31),lift=arc(t,.4,1.32,1.99),release42=arc(t,1.19,1.8,2.77)
    X=.57-.28*cup-.09*lift+.23*release42;Y=-.67+.26*cup+.55*lift+.23*release42+breathe
    Z=.53+.15*lift;Roll+=.58*cup-.75*release42;Curl=.35+.2*cup-.26*lift;Fan+=.065*release42
   }
   if(id==='guardian'){
    const gather=arc(t,0,.62,1.05),spread=arc(t,.63,1.19,1.83),fall=arc(t,1.12,1.64,2.38)
    X=.59-.31*gather+.21*spread;Y=-.65+.29*gather+.37*spread+.07*fall+breathe
    Z=.56+.17*spread;Roll+=.51*gather-.69*spread;Curl=.38+.2*gather-.33*spread;Fan+=.065*spread
   }
   if(id==='cleanse'){
    const cup=arc(t,0,.32,.72),cast=arc(t,.31,.73,1.31),unfold=arc(t,.66,1.11,1.92)
    X=.59-.31*cup+.13*unfold;Y=-.65+.26*cup+.33*cast+.11*unfold+breathe
    Z=.56+.2*cast;Roll+=.49*cup-.53*cast;Curl=.38+.21*cup-.31*cast;Fan+=.064*unfold
   }
   if(id==='artifact'){
    const f=arc(t,0,.76,3.68),sweep=arc(t,.46,1.36,2.4)
    X=.64-.12*f+.16*sweep;Y=-.65+breathe+.19*f+(right?.16:-.075)*sweep
    Roll+=.47*f-.6*sweep;Curl=.39-.26*f;Fan+=.065*sweep
   }
   if(!right&&id==='claw'){const brace=arc(t,.05,.41,.83);X=.58-.21*brace;Y=-.67+.29*brace+breathe;Curl=.35+.44*brace;Roll+=.31*brace}
   if(!right&&id==='rune_blade'){
    const seal=arc(t,.32,.69,1.06);X-=seal*.32;Y+=seal*.2;Roll-=seal*.44;Fan+=seal*.036
    const brace=arc(u,.15,.487,.93)
    X+=brace*.155;Y-=brace*.144;Curl+=.15*brace
   }
   if(wield){
    let cutting=throwing?ramp(u,.045,.85):holding||restoring?1:0
    const thrust=id==='touch'
    if(thrust)cutting=ramp(t,.385,.5582)*(1-ramp(t,.65,1.08))
    const lift=thrust?magicPower*(1-ramp(t,1.1,1.64)):magicPower
    X=mix(.55,mix(.68,thrust?.24:.301,cutting),lift)
    Y=mix(-.61,mix(-.355,thrust?-.39:-.53,cutting),lift)+breathe
    Z=mix(.539,mix(.51,thrust?.76:.626,cutting),lift)+push*.05
    let bladeX=mix(-.21,mix(.33,thrust?-.38:-.81,cutting),lift),bladeY=mix(.72,mix(.87,thrust?.16:.09,cutting),lift)
    let bladeZ=mix(-.62,mix(-.43,thrust?-.95:-.56,cutting),lift)-push*.42
    // Each weapon animation keeps the grip and crossguard rigidly attached to the palm.
    if(id==='runeStrike'){
     const prep=ramp(t,.025,.404),swing=ramp(t,.449,.731),back=ramp(t,.82,1.46),effort=prep*(1-back)
     const reach=arc(t,.46,.6132,.802),settle=arc(t,.65,.79,1.18)
     X=mix(.63,.71-.47*swing,effort)
     Y=mix(-.62,-.31-.235*swing+.105*settle,effort)+.038*reach-.06*settle+breathe
     Z=.55+.23*reach-.012*effort+.064*settle
     bladeX=mix(-.21,.26-1.42*swing,effort)
     bladeY=mix(.72,.71-1.04*swing+.13*settle,effort)+.15*back*(1-back)
     bladeZ=-.62+.09*effort-.39*reach
    }else if(id==='brand'){
     const prep=ramp(t,.03,.49),cut=ramp(t,.468,.792),back=ramp(t,.89,1.62),f=prep*(1-back),reach=arc(t,.51,.6482,.86)
     X=.56+f*(.14-.54*cut);Y=-.61+f*(.36-.4*cut)+.1*reach+breathe
     Z=.55+.23*reach+.035*f
     bladeX=-.28+f*(.63-1.93*cut)
     bladeY=.69+f*(.16-1.38*cut)
     bladeZ=-.66-.42*reach
    }else if(id==='claw'){
     const wind=ramp(t,.025,.435),cut=ramp(t,.46,.762),rest=ramp(t,.86,1.52),f=wind*(1-rest)
     const reach=arc(t,.46,.6332,.831),bounce=arc(t,.65,.79,1.11)
     X=.57+f*(.16-.58*cut);Y=-.61+f*(.35-.41*cut)+.13*reach-.05*bounce+breathe
     Z=.56+.25*reach+.035*f
     bladeX=-.31+f*(.72-1.76*cut);bladeY=.66+f*(.18-1.36*cut)
     bladeZ=-.66-.41*reach+.09*bounce
    }else if(id==='rune_blade'){
     const stab=arc(t,.09,.31,.59),windup=arc(t,.32,.76,1.13),sweep=ramp(t,.827,1.13)*(1-ramp(t,1.25,1.89))
     const cut=arc(t,.79,1.002,1.28),recover=arc(t,1.12,1.42,1.9)
     X=.59-.31*stab+.094*windup-.39*sweep
     Y=-.57+.21*stab+.22*windup+.025*sweep+.12*cut+.21*recover+breathe
     Z=.555+.22*stab+.224*cut+.047*windup
     bladeX=-.17-.31*stab+.43*windup-.94*sweep
     bladeY=.69-.59*stab+.12*windup-1.08*sweep+.18*recover
     bladeZ=-.67-.4*stab-.073*windup-.36*cut
    }
    if(thrust){
     const brace=arc(t,.19,.365,.54),bounce=arc(t,.5582,.615,.79),lower=ramp(t,.69,1.34)
     Z-=.064*brace+.048*bounce
     X+=.055*brace+.04*lower+.18*(1-lift)*ramp(t,1.1,1.64)
     Y-=.09*bounce+.21*lower
     bladeY-=.18*lower+.086*cutting
     bladeX-=.09*cutting+.17*lower
    }
    across.set(-bladeX,-bladeY,-bladeZ).normalize()
    incoming.set(.65,.48,1).normalize()
    outgoing.crossVectors(incoming,across).normalize()
    incoming.crossVectors(across,outgoing).normalize()
    wrist.quaternion.setFromRotationMatrix(matrix.makeBasis(across,outgoing,incoming))
   }else wrist.rotation.set(Pitch,Turn,Roll,'YXZ')
   const ratio=Math.max(1.44,Math.min(aspect,1.98))
   wrist.position.set(Math.max(.157,X*ratio*Z*.577),Y*Z*.577,-Z)
   sleeve.position.copy(wrist.position)
   line.set(.445*ratio,.12*Y-.34,-.16).sub(wrist.position)
   sleeve.scale.z=line.length()/.385
   sleeve.quaternion.setFromUnitVectors(ZAXIS,line.normalize())
   sleeve.rotateZ(.44*Roll)
   for(let j=0;j<5;j++){
    const {a,b}=finger[j]
    const curl=clamp(Curl+(j-1)*.056+.03*sin(t*3.3+j*1.2)+.18*arc(u,.18,.4,.7)*Number(charging))
    if(j===4){
     a.rotation.set(-.35-mix(curl,.85,Number(wield))*.64,wield?.32:1.04-.73*curl,-.34,'YXZ')
     b.rotation.set(wield?-.53:-.12-.43*curl,wield?-1.21:-.125-.47*curl,.04,'YXZ')
    }else{
     let point=(leader||id==='inscription')?(j>=2?.24:-.17)*f:0
     let flex=clamp(curl+point)
     a.rotation.set(wield?-1.56:.038-1.255*flex,(1.5-j)*(wield?.01:Fan),0,'YXZ')
     b.rotation.set(wield?-1.565:-.083-1.28*flex,0,0)
    }
   }
   h.base.scale.set(side*view,view,view)
   h.base.updateWorldMatrix(false,true)
   if(wield&&(id==='claw'||id==='brand'||id==='rune_blade')){
    ret.grip=sword.matrixWorld.clone()
    ret.guard=XYZ(-.088,0,0).applyMatrix4(ret.grip)
   }
   if(wield&&id==='runeStrike')ret.guard=XYZ(-.11,0,0).applyMatrix4(sword.matrixWorld)
   if(wield)h.anchor.copy(h.source).applyMatrix4(sword.matrixWorld)
   else h.anchor.copy(wrist.position).add(line.set(-.103,.174-.074*Number(down)*snap*f,-.158)).applyMatrix4(h.base.matrixWorld)
  }
  return ret
 }
 animate('frost','lance','idle',0,0)
 return animate
}
})()
