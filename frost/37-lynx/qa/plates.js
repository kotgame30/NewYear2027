// Pair a project sheet with the actual current in-game angle. The
// lamplighter has a canonical W11 model, shown in its original client.
const sheet=$('referencePair'),sourceSide=$('sheetSelect'),viewSide=$('viewSelect');
const plateFor={
 A:[4,1,0,10], B:[5,1,10,0], C:[6,2,7,11], D:[8,2,11,0], E:[9,3,11,0],
 A2:[4,11,1], A5:[4,11,1,0], B5:[5,11,1], B8:[5,6,1,2], C2:[6,11,2], C3:[7,6,11,2],
 C4:[7,6,2], C5:[7,11,6,2], D1:[8,11,2], D7:[11,8,2], E1:[3,9,11], E3:[3,9,2,0],
 M1:[12,5], M2:[13,4], M3:[14,6], M4:[15,8], M5:[16,7], M6:[-1,9,3],
 M7:[13,-1,5], M8:[16,-1,7],
 L1:[17,4,10], L2:[17,4,10], L3:[17,5,10], L4:[17,7,10], L5:[17,9,10],
 L6:[17,4], L7:[17,8,2]
};
function renderPair(){
 const r=data.items[index], a=Number(viewSide.value), k=Number(sourceSide.value);
 const p=r.views[a];
 let sourceTitle=k<0?'Игровая модель W11':data.refs[k][1];
 $('sourceArt').href=$('sourceImg').src=k<0?photo('before',p[0]):'refs/'+data.refs[k][0];
 $('sourceImg').alt=sourceTitle;
 $('gameArt').href=$('gameImg').src=photo('after',p[1]);
 $('gameImg').alt=r.title+' в игре';
 $('pairText').textContent=k===17?'Исходный пример освещения и настоящий кадр с перевала. Рисунок стекла, оправа и текстура фонарей сохранены.':r.text;
 if(k===17&&r.id==='L6')$('pairText').textContent='Контрольный кадр за каменной стеной. Свет скрытого фонаря здесь гаснет.';
 if(k===17&&r.id==='L5'&&a===1)$('pairText').textContent='Контрольный кадр после тушения огня в бою. Погасший фонарь больше не даёт ореола.';
 $('sourceType').textContent=k===17?'Пример освещения':k<0?'Исходная сборка':'Референс Рыси';
}
$('study').hidden=false;
$('study').onclick=()=>{
 const r=data.items[index];
 const list=plateFor[r.id]||plateFor[r.id[0]];
 $('pairTitle').textContent=r.id+' · '+r.title;
 sourceSide.replaceChildren();
 list.filter(i=>i<data.refs.length).forEach(i=>{
  sourceSide.append(new Option(i<0?'Модель W11':data.refs[i][1],i));
 });
 viewSide.replaceChildren();
 r.views.forEach((v,a)=>viewSide.append(new Option(r.id==='L5'?['Горит','Погас'][a]:'Вид '+(a+1),a)));
 viewSide.value=String(angle);viewSide.hidden=r.views.length<2;
 renderPair();sheet.showModal();sheet.scrollTop=0;
};
viewSide.onchange=sourceSide.onchange=renderPair;
$('closeStudy').onclick=()=>sheet.close();
sheet.addEventListener('click',e=>{
 const b=sheet.getBoundingClientRect();
 if(e.target===sheet&&(e.clientX<b.left||e.clientX>b.right||e.clientY<b.top||e.clientY>b.bottom))sheet.close();
});
sheet.addEventListener('close',()=>{
 const v=Number(viewSide.value);
 if(v!==angle)show(index,v);
});
