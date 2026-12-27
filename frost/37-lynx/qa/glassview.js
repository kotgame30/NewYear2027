// Compare the two real captures using a single decoder. Split position
// follows the W11 lens projected onto the unmodified Minecraft camera.
function setupGlassWalk(){
 const {fps,frames,scenes,x}=data.lightWalk;
 const vid=$('twinLight'),seek=$('glassSeek'),control=$('glassSplit'),view=$('glassView');
 const place=$('lanternPlace'),pen=view.getContext('2d',{alpha:false});
 const times=['Мост у водопада · D2','Оружейная · A4','У коек · B3','Под приводом · C5','Фонарь во дворе · E2','Тропа · A1'];
 let follow=true,shown=-1,ready=false,handle=0,current=-1;
 const press=(id,on)=>$(id).setAttribute('aria-pressed',String(on));
 const frame=(t)=>Math.min(frames-1,Math.max(0,Math.floor(t*fps+.0001)));
 const clock=i=>String(Math.floor(i/fps)).padStart(2,'0')+','+String(Math.round(i%fps*100/fps)).padStart(2,'0')+' с';
 const cap=i=>Math.max(0,Math.min(frames-1,i));
 seek.max=frames-1;
 scenes.forEach((s,i)=>place.add(new Option(times[i],i)));
 function draw(i){
  if(vid.readyState<2||vid.seeking)return;
  shown=i;seek.value=i;
  let n=0;
  while(n+1<scenes.length&&scenes[n+1].at<=i)n++;
  if(current!==n){
   current=n;
   const s=scenes[n];
   place.value=n;
   $('flightCaption').textContent='Камера '+(n+1)+' из 6. В этом проходе '+s.length+' пар кадров. Время в мире задано в начале пролёта. Частицы и пламя движутся в каждом дубле самостоятельно.';
  }
  $('filmClock').textContent=clock(i);
  if(follow)control.value=x[i];
  const edge=Number(control.value);
  if(edge>0)pen.drawImage(vid,0,0,edge,720,0,0,edge,720);
  if(edge<1280)pen.drawImage(vid,edge,720,1280-edge,720,edge,0,1280-edge,720);
  $('glassLine').style.left=(100*edge/1280)+'%';
  $('glassLine').hidden=edge===0||edge===1280;
  $('glassLeft').hidden=edge<300;$('glassRight').hidden=edge>980;
  press('glassFollow',follow);press('glassOff',edge===1280);press('glassOn',!edge);
  $('frameBack').disabled=i===0;$('frameNext').disabled=i===frames-1;
  view.dataset.frame=i;
 }
 function loadFilm(){
  if(!ready){ready=true;vid.preload='auto';vid.load()}
 }
 function move(i){
  loadFilm();vid.pause();
  const want=cap(i);seek.value=want;
  // Seek inside the selected sample, avoiding the floating-point boundary.
  vid.currentTime=(want+.15)/fps;
 }
 function dispatch(){
  if(!vid.requestVideoFrameCallback||handle!==0)return;
  handle=vid.requestVideoFrameCallback((now,m)=>{
   handle=0;draw(frame(m.mediaTime));
   if(!vid.paused)dispatch();
  });
 }
 vid.onloadeddata=vid.onseeked=()=>draw(frame(vid.currentTime));
 vid.ontimeupdate=()=>{if(!vid.requestVideoFrameCallback)draw(frame(vid.currentTime))};
 vid.onplay=()=>{
  stop();for(const el of document.querySelectorAll('video'))if(el!==vid)el.pause();
  $('filmGo').textContent='Пауза';dispatch();
 };
 vid.onpause=()=>{
  $('filmGo').textContent='Смотреть';
  if(handle){vid.cancelVideoFrameCallback(handle);handle=0}
  draw(frame(vid.currentTime));
 };
 vid.onended=()=>draw(frames-1);
 vid.onerror=()=>{$('glassError').hidden=false};
 $('filmGo').onclick=()=>{
  loadFilm();
  if(!vid.paused){vid.pause();return;}
  if(vid.ended||shown===frames-1)vid.currentTime=0;
  vid.play().catch(e=>{if(e.name!=='AbortError')$('glassError').hidden=false});
 };
 seek.oninput=()=>move(Number(seek.value));
 place.onchange=()=>move(scenes[Number(place.value)].at);
 $('frameBack').onclick=()=>move(Number(seek.value)-1);
 $('frameNext').onclick=()=>move(Number(seek.value)+1);
 function splitHere(value){
  loadFilm();follow=value==null;
  if(!follow)control.value=value;
  if(shown>=0)draw(shown);
 }
 control.oninput=()=>splitHere(control.value);
 $('glassOff').onclick=()=>splitHere(1280);
 $('glassOn').onclick=()=>splitHere(0);
 $('glassFollow').onclick=()=>splitHere(null);
 if('IntersectionObserver'in window){
  const arrival=new IntersectionObserver(entries=>{
   if(entries.some(e=>e.isIntersecting)){arrival.disconnect();loadFilm()}
  },{rootMargin:'200px'});
  arrival.observe(view);
 }else loadFilm();
 document.querySelector('#movie video').addEventListener('play',()=>vid.pause());
 $('audio').addEventListener('play',()=>vid.pause());
}
setupGlassWalk();
