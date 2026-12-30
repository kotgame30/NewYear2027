const fs=require('fs'),s=require('sharp');
const read=f=>fs.readFileSync(f,'utf8'),write=(f,v)=>fs.writeFileSync(f,v);
const db=JSON.parse(read('data46.js').slice(15)),old=db.all.filter(x=>x.b===6),rows=[
['Основы алхимии',1,[],'Откройте рецепты морозостойкости и бальзама. Нажмите на чужой образец в меню алхимии, чтобы узнать его ингредиент.','Рецептов',2,'Shift + ПКМ по варочной стойке открывает лабораторию.'],
['Боевые настойки',2,[1],'Варите адреналин и зелье зрения охотника. На II ранге доступны каменная кожа и призрачная настойка.','Рецептов',[2,4],'Призрачная настойка использует общий откат маскировки.'],
['Противоядие',2,[1],'Варите противоядие из паучьего глаза. Оно снимает яд, сохраняя полезные эффекты. На II ранге также снимает слабость.','Защита от яда',['3 с','3 с'],'Без подходящего эффекта бутылка не тратится.'],
['Бережливая варка',3,[10],'Экономьте огненный порошок при варке. Стойка заранее показывает, когда топливо не понадобится.','Без топлива',['Каждая 3-я','Каждая 2-я'],'Бутылка, нарост и ингредиенты нужны всегда.'],
['Устойчивый организм',1,[1],'Зелья дают меньше нагрузки. При 75 единицах появляются слабость и замедление.','Нагрузка',['−20%','−40%'],'Спадает на одну единицу в секунду.'],
['Полевой лекарь',2,[3],'Возьмите бальзам и нажмите ПКМ по раненому товарищу из вашей команды. Останавливает кровотечение и лечит.','Лечение',['4 HP','6 HP'],'До 3 блоков. Общая пауза помощи на цели — 10 с.'],
['Алхимическая сумка',2,[1],'Храните зелья, масла, колбы и компоненты отдельно. Нажмите на предмет в сумке или инвентаре, чтобы переложить его.','Ячеек',[9,18],'Открыть командой /alchemy bag.'],
['Оружейные масла',3,[12],'Морозное масло замедляет врага. На II ранге можно замедлить его атаки или ослабить приток маны у игрока.','Ударов',[5,8],'Клинок в другой руке. Удерживайте ПКМ 1,1 с.'],
['Экстренная помощь',5,[6,5],'Мгновенно примените бальзам к себе или союзнику в прицеле. Останавливает кровотечение и лечит до 6 HP.','Откат','45 с','/alchemy aid · 25 выносливости · до 3 блоков.'],
['Точный состав',1,[1],'Усиливает действие или продлевает срок ваших составов. Качество сохраняется при продаже.','Усиление',['+15%','+30%'],'Действует на новые партии.'],
['Метательные колбы',3,[2],'Бросайте лечебные и ядовитые колбы. На II ранге открываются кислотные и зажигательные.','Рецептов',[2,4],'ПКМ для броска. Общий откат колб — 3 с.'],
['Отравленный клинок',2,[3],'Нанесите змеиный яд на меч. Попадания отравляют врага и вызывают кровотечение.','Ударов',[5,8],'Клинок в другой руке. Удерживайте ПКМ 1,1 с.'],
['Катализатор',3,[11],'Увеличивает радиус действия всех изготовленных вами метательных колб.','Радиус',['3 бл.','3,5 бл.'],'Обычная колба действует в радиусе 2,5 блока.'],
['Концентрация эссенций',3,[2],'Открывает эфир. Ваши эфир и адреналин восстанавливают больше маны и выносливости соответственно.','К базовым 35',['+10','+20'],'Дополнительно учитывается качество.'],
['Великий синтез',5,[10,14],'Соедините два разных питьевых эликсира в одной бутылке. В лаборатории нажмите ПКМ по первому и ЛКМ по второму.','Доплата','1 светопыль','Нагрузка обоих составов складывается.']
];
let ids=old.slice(0,11).map(x=>x.id).concat(['alchemy.venom','alchemy.catalyst','alchemy.essence','alchemy.synthesis']);ids[7]='alchemy.oils';
const layout=[[9,8,15,13],[6,12,4,14,11],[5,3,7,10,2],[1]];
let skills=rows.map(([name,cost,req,description,label,val,limits],i)=>{
let n=i+1,row=layout.findIndex(a=>a.includes(n)),col=layout[row].indexOf(n),values=[val].flat();
return {id:ids[i],ref:'4.7.'+n,name,branch:'Alchemy',branchIndex:6,b:6,type:n===9?'active':[4,5,10,13].includes(n)?'passive':'context',tier:'T'+(4-row),cost:values.map(()=>cost),prereq:req.length?[req.map(k=>({id:ids[k-1],rank:k===6||n===15&&k===10?2:1}))]:[],rawGroup:null,rankData:values.map(value=>({value})),effect:description,description,limits,display:[{key:'value',label,format:'#'}],bridgeAlternatives:[],groups:['alchemy'],x:628+(col-(layout[row].length-1)/2)*195,y:200+row*155,size:114,presentationIndex:300+n,icon:i<11&&n!==8?old[i].icon:'assets/alchemy/'+n+'.png',art:i<11&&n!==8?old[i].art:'assets/alchemy/art'+n+'.png'}
});
db.all.splice(db.all.indexOf(old[0]),old.length,...skills);
write('data46.js','window.catalog='+JSON.stringify(db).replaceAll('alchemy.mask','alchemy.recipes'));
write('ui47.js',read('ui47.js').replace('x.school||x.b===4)','x.school||x.b===4||x.b===6)').replace("+(x.b===4?'<p","+(x.b===4||x.b===6?'<p"));
write('preview44.js',read('preview44.js').replace(' if(x.school){',' if(x.b===6){for(const z of x.display)add([z.label,...x.rankData.map(d=>String(d.value))]);return {stats,comparison:""}}\n if(x.school){'));
write('index.html',read('index.html').replace(/(data46|ui47|preview44)\.js\?v=\d+/g,'$1.js?v=63'));
fs.mkdirSync('assets/alchemy',{recursive:true});
(async()=>{for(const [n,k,l] of [[8,9,10],[12,8,7],[13,13,12],[14,2,1],[15,6,4]]){
 const item=j=>s(__dirname+'/res/assets/frosteye/textures/item/elixir_'+j+'.png');
 const sprite=async(j,w)=>item(j).resize(w,w,{kernel:'nearest'}).png().toBuffer();
 if(!fs.existsSync('assets/alchemy/'+n+'.png'))await item(k).resize(128,128,{kernel:'nearest'}).png().toFile('assets/alchemy/'+n+'.png');
 let bg=await s('assets/bg6.png').resize(480,260).modulate({brightness:.57}).png().toBuffer();
 const stand=Buffer.from('<svg width="480" height="260"><path fill="#482b29" d="M0 180H480V260H0Z"/><path stroke="#b48153" stroke-width="4" d="M0 180H480M0 220H480M0 235H480"/><ellipse cx="243" cy="215" rx="159" ry="11" fill="#281927"/></svg>');
 await s(bg).composite([{input:stand},{input:await sprite(l,130),left:245,top:92},{input:await sprite(k,210),left:92,top:25}]).png().toFile('assets/alchemy/art'+n+'.png');
}})()
