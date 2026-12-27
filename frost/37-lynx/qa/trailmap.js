// Offline playback of the actual samples from the integrated client.
// The terrain and the player path use the same X/Z projection, north is up.
function makeTrailMap(info,seek){
 const {steps,pins}=info;
 const board=$('topo'),profile=$('profile');
 const surface=document.createElement('canvas');
 surface.width=180;surface.height=150;
 const sht=surface.getContext('2d');
 const height=atob(info.height);
 const h=(x,y)=>height.charCodeAt(180*Math.max(0,Math.min(149,y))+Math.max(0,Math.min(179,x)));
 const clamp=x=>Math.max(0,Math.min(1,x));
 const fmt=v=>String(Math.round(v*100)/100).replace('.',',');
 const stamp=t=>Math.floor(t/60)+':'+String(Math.floor(t%60)).padStart(2,'0');
 for(let y=0;y<150;y++)for(let x=0;x<180;x++){
  const v=h(x,y);
  const relief=Math.max(-8,Math.min(11,(h(x-1,y)+h(x,y-1)-h(x+1,y)-h(x,y+1))*.55));
  const edge=(Math.floor(v/12)!==Math.floor(h(x-1,y)/12)||Math.floor(v/12)!==Math.floor(h(x,y-1)/12))?6:0;
  const shade=Math.round(clamp((v-72)/105)*38+relief+edge);
  sht.fillStyle='rgb('+(shade+9)+','+(shade+24)+','+(shade+38)+')';sht.fillRect(x,y,1,1);
 }
 const px=x=>(x-3800)*2, py=z=>(z+266)*2;
 const times=steps.length-1, span=lo=>lo/times*594+88;
 function setup(canvas){
  const c=canvas.getContext('2d');
  c.setTransform(2,0,0,2,0,0);c.lineJoin='round';c.lineCap='round';
  c.textBaseline='middle';c.textAlign='left';return c;
 }
 const g=setup(board),u=setup(profile);
 const trace=(c,from,to,project,color,width,dots=[])=>{
   c.beginPath();c.setLineDash(dots);c.strokeStyle=color;c.lineWidth=width;
   for(let j=from;j<=to;j++){
    const [x,y]=project(steps[j],j);
    if(j===from)c.moveTo(x,y);else c.lineTo(x,y);
   }
   c.stroke();c.setLineDash([]);
 };
 const position=([x,,z])=>[px(x),py(z)];
 const dash=(c,x,y,w,v,color,weight=1)=>{
   c.strokeStyle=color;c.lineWidth=weight;c.beginPath();c.moveTo(x,y);c.lineTo(w,v);c.stroke();
 };
 const dot=(c,x,y,r,color,outline='#07121c')=>{
   c.beginPath();c.arc(x,y,r,0,Math.PI*2);c.fillStyle=color;c.fill();c.strokeStyle=outline;c.lineWidth=1.8;c.stroke();
 };
 function label(c,text,x,y,size,color,align='left'){
   c.font='bold '+size+'px Consolas, monospace';c.textAlign=align;
   c.strokeStyle='#09141eee';c.lineWidth=4;c.strokeText(text,x,y);
   c.fillStyle=color;c.fillText(text,x,y);
 }
 const anchors={A1:[25,-3],A4:[-5,28],A5:[-24,-17],B5:[-26,3],B7:[-26,20],C2:[0,-22],
               C4:[-12,-19],C5:[0,-22],D1:[25,12],D5:[0,-20],D7:[24,14],E2:[22,15],E3:[-12,26]};
 const visible=pins.map((p,i)=>[data.journal[i].key,i]).filter(([k])=>k in anchors);
 let current=0;
 function render(i,sample=null,clock=data.journal[i].stamp){
  current=i;
  const [cut,x,z]=sample===null?pins[i]:[sample,steps[sample][0],steps[sample][2]];
  g.imageSmoothingEnabled=false;
  g.drawImage(surface,0,0,720,600);
  for(let n=0;n<720;n+=80)dash(g,n,0,n,600,'#b4d2ec13');
  for(let n=0;n<600;n+=80)dash(g,0,n,720,n,'#b4d2ec13');
  trace(g,0,times,position,'#021424af',5.5);
  trace(g,0,times,position,'#a8c9da',2.4,[4,6]);
  trace(g,0,cut,position,'#ffc075',3.2);
  for(const [name,j]of visible){
    let [,cx,cz]=pins[j];cx=px(cx);cz=py(cz);const [sx,sy]=anchors[name];
    const col=j===i?'#fff':j< i?'#ffcd92':'#c3dceb';
    dot(g,cx,cz,4,col);if(i!==j&&Math.hypot(cx+sx-px(x),cz+sy-py(z))>24)label(g,name,cx+sx,cz+sy,19,col,'center');
  }
  g.beginPath();g.arc(px(x),py(z),14,0,Math.PI*2);g.strokeStyle='#ffe7c0';g.lineWidth=2;g.stroke();
  dot(g,px(x),py(z),7,'#fff0c8');
  label(g,'С',38,35,20,'#fff','center');dash(g,38,53,38,87,'#d7e9f2',3);
  dash(g,38,53,31,66,'#d7e9f2',2);dash(g,38,53,45,66,'#d7e9f2',2);
  for(let j=0;j<4;j++)dash(g,570+25*j,554,595+25*j,554,j%2?'#617d93':'#d7e9f2',5);
  label(g,'50 бл.',620,578,17,'#d7e9f2','center');
  label(g,'X '+x.toFixed(1)+'   Z '+z.toFixed(1),310,570,19,'#fff2de');
  u.fillStyle='#0c1926';u.fillRect(0,0,720,292);
  const f=span(cut);
  for(const [lo,hi,mid,b,t,c] of [[60,160,110,1,48,'#a8d7f0'],[0,20,10,3,179,'#f8be88']]){
    const sy=y=>t+(hi-y)/(hi-lo)*77;
    const project=(row,j)=>[span(j),sy(row[b])];
    label(u,b===1?'ВЫСОТА  /  Y':'ЗДОРОВЬЕ  /  HP',88,t-26,17,c);
    for(let v of [hi,mid,lo]){
      dash(u,87,sy(v),683,sy(v),'#6891b040');
      label(u,String(v),68,sy(v),17,'#aec2cf','right');
    }
    trace(u,0,times,project,'#567282',1.8);
    trace(u,0,cut,project,c,2.4);
    dash(u,f,t-6,f,t+82,'#eaf6ffcc',1.5);
    dot(u,f,sy(steps[cut][b]),5,'#fff7dd');
  }
  for(const r of [0,.25,.5,.75,1])label(u,stamp((times/4)*r),span(times*r),278,17,'#c9d8e2','center');
  label(u,clock,680,22,18,'#ffcb8a','right');
  $('trackPin').textContent=clock+'  /  '+data.journal[i].title;
  $('trailDepth').textContent='Минимум здоровья за весь путь — '+fmt(info.hpMin)+' HP. Путь по координатам игрока — '+info.distance.toLocaleString('ru-RU')+' бл.';
 }
 function nearest(x,y,isPlan){
  let j=current,d=Infinity;
  for(let i=0;i<pins.length;i++){
    const [t,cx,cz]=pins[i];
    let gap=isPlan?Math.hypot(x-px(cx),y-py(cz)):Math.abs(x-span(t));
    if(gap<d){j=i;d=gap;}
  }
  return j;
 }
 for(let el of [board,profile]){
  function hit(e){
    let box=el.getBoundingClientRect();
    return nearest((e.clientX-box.left)*720/box.width,(e.clientY-box.top)*(el.height/2)/box.height,el===board);
  }
  el.onpointermove=e=>{let j=hit(e);el.title=data.journal[j].stamp+' · '+data.journal[j].title};
  el.onclick=e=>seek(hit(e));
  el.onkeydown=e=>{
    const jump={ArrowLeft:current-1,ArrowRight:current+1,Home:0,End:pins.length-1};
    if(e.key in jump){e.preventDefault();seek(Math.max(0,Math.min(pins.length-1,jump[e.key])))}
  };
 }
 return render;
}
