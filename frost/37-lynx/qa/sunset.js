if(data.sunset){
 const {example,places}=data.sunset,select=$('fireSite');
 let lit=true;
 function actual(item){
  if(item.startsWith('data:image/png;base64,')){
   const raw=Uint8Array.from(atob(item.split(',')[1]),ch=>ch.charCodeAt(0));
   return URL.createObjectURL(new Blob([raw],{type:'image/png'}));
  }
  return item;
 }
 $('exampleFull').href=$('exampleShot').src=actual(example);
 places.forEach((v,i)=>select.append(new Option(v.title,i)));
 function update(){
  const place=places[Number(select.value)],slot=lit?1:0;
  place.pictures[slot]=actual(place.pictures[slot]);
  $('sceneFull').href=$('sceneShot').src=place.pictures[slot];
  const title=place.title+(lit?' · со светом':' · без ореола');
  $('sceneShot').alt=$('sceneLabel').textContent=title;
  $('fireOld').setAttribute('aria-pressed',String(!lit));
  $('fireNow').setAttribute('aria-pressed',String(lit));
 }
 select.onchange=update;
 $('fireOld').onclick=()=>{lit=false;update()};
 $('fireNow').onclick=()=>{lit=true;update()};
 update();
}
