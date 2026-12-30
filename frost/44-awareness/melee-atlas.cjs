// Source of the Russian player-facing copy for the 19 stable 4.2 skills.
// Run in a staging copy of the browser atlas before exporting the native panels.
const fs=require('node:fs'),path=require('node:path');
const web=path.resolve(process.argv[2]);
const ui=path.join(web,'ui47.js'),catalogue=path.join(web,'data46.js'),tree=path.join(__dirname,'res/assets/frosteye/textures/skills/tree.json');
const read=f=>fs.readFileSync(f,'utf8');
const descriptions=[
 ['handling','Бейте быстрее и сильнее одним или двумя клинками. Полностью заряженный обычный удар возвращает выносливость.','Возврат срабатывает раз в секунду. Из двух бонусов скорости действует сильнейший.'],
 ['grip','Во время замаха удар врага слабее отбрасывает вас. Доведите взмах до цели, чтобы оттолкнуть врага в ответ.','Работает с клинком в руке до момента удара. Смена оружия и отмена замаха прерывают приём.'],
 ['read','Заблокируйте удар вблизи. Над нападавшим появится метка. Попадите по нему мечом, пока она горит.','Голубая метка усиливает обычный удар. Золотая открывает «Контрудар» вместо этого бонуса.'],
 ['parry','Поднимите щит перед ударом. Точный блок оттолкнёт врага и уменьшит урон, прошедший через щит.','Один раз за подъём щита. Отсчёт начинается, когда щит уже защищает. На ответ есть 2 с.'],
 ['lunge','Цельтесь остриём и нажмите ЛКМ. Клинок достанет одного врага без шага вперёд.','Поставьте в ячейку атаки. Если до цели больше 3 блоков, откат короче на 1 с. Предел — 3,5 блока.'],
 ['counter','После блока отпустите щит и ударьте отмеченного врага. После парирования удар сильнее оттолкнёт его.','Поставьте в ячейку атаки. Промах гасит метку. Без метки вы бьёте как обычно.'],
 ['duet','Возьмите два клинка и держите врага на прицеле. Через 0,3 с за первым ударом последует второй.','Ячейка атаки. Процент берётся от более сильного меча, но каждая рука ограничена своим уроном. Смена оружия прерывает серию.'],
 ['rhythm','Чередуйте руки. После трёх попаданий выберите быстрый взмах или скидку 8 выносливости на «Перекрёстный удар».','На каждый удар даётся 2 с, на ускоренный — 3 с. Промах сбивает ритм. «Дуэт» считается один раз.'],
 ['heavy','Заденьте широким взмахом клеймора до двух соседей цели. Удар сверху в следующие 2,5 с сильнее оттолкнёт врага.','Рассечение срабатывает только при попадании по главной цели. Удар сверху бьёт одного врага.'],
 ['shield','Держите щит перед собой. Вы идёте быстрее и меньше отступаете от заблокированных ударов.','Стойте с поднятым щитом 0,5 с. Следующий сильный блок сбережёт до 1 или 2 ед. прочности в зависимости от ранга.'],
 ['dash','Сделайте рывок вперёд. Пройдите хотя бы 80% дистанции и в течение 1 с ударьте мечом, чтобы оттолкнуть врага.','Остановка перед стеной, противником или обрывом. Во время движения можно получить урон.'],
 ['whirl','Развернитесь с клинком. Взмах заденет каждого врага один раз. С третьего попадания отбрасывание сильнее.','Урон проходит в момент касания. Стена, выход из радиуса или смена оружия спасут от удара.'],
 ['frost_arc','Направьте клинок на врага. Ледяная дуга ранит первую цель и замедлит её на 2 с.','Пока держится ваш иней, попадите обычным ударом по той же цели. Откат разреза сократится на 2 с. Стены останавливают дугу.'],
 ['cross','Сведите два клинка перед собой. По группе каждая рука бьёт свою цель. Оба удара в одного врага замедляют его на 2 с.','Удерживайте направление и оба клинка. После третьего удара «Ритма» приём стоит 24 выносливости вместо 32.'],
 ['crush','Прыгните вперёд с клинком. При приземлении ударьте одного врага перед собой и отбросьте остальных.','После 4 блоков полёта толчок сильнее. Соседи не получают урон, боссы остаются на месте. Нужен запас высоты.'],
 ['deflect','Поднимите щит и примените заслон. Он отведёт встречные стрелы в сторону. Золотые грани показывают запас отражений.','Только обычные стрелы спереди. Не отражает бронебойные стрелы, пули и магию. Опустите щит — заслон спадёт.'],
 ['sidestep','Выберите сторону клавишей движения и примените навык. Без направления вы шагнёте вправо.','Пройдите 80% шага. В течение 1 с обычный удар клинком оттолкнёт цель. Урон во время шага проходит.'],
 ['tempo','После блока начните боевой приём и успейте попасть до исчезновения золотой полоски у выносливости.','Один возврат за блок, максимум потраченные силы. Обычные удары, промахи и шаги сил не дают.'],
 ['repair','Положите клинок и материалы на наковальню. Второй и четвёртый материалы за раз восстановят больше прочности.','Счёт начинается заново при каждом ремонте. Наковальня покажет точную цену и оставит лишние материалы.']
];
const txt=read(catalogue);
if(!txt.startsWith('window.catalog='))throw Error('Unsupported catalogue');
const data=JSON.parse(txt.slice(15)),native=JSON.parse(read(tree));
for(let j=0;j<descriptions.length;j++){
 const i=j+9,x=data.all[i],n=native[i],[key,desc,hint]=descriptions[j];
 if(x.id!=='fw.melee.'+key||x.name!==n.name||x.b!==1||n.b!==1)throw Error('Index mismatch '+i);
 if(x.cost.join()!==n.cost.join())throw Error('Cost mismatch '+i);
 x.description=n.desc=desc;x.effect=desc;x.limits=n.hint=hint;
 if(j===0){
  if(!x.display.some(z=>z.key==='bladeRecovery'))x.display.push({key:'bladeRecovery',label:'Возврат сил',format:'+#'});
  x.rankData.forEach((v,i)=>v.bladeRecovery=i+2);
  n.stats=x.rankData.map(v=>[v.attackSpeed,v.damage,v.bladeRecovery].join(" · "));
 }
 if(j===3)x.display[1].label='Прошедший урон';
 if(j===18)x.display[0].label='2-й и 4-й материалы';
}
let client=read(ui).replaceAll('x.b===4||x.b===6?', 'x.b===1||x.b===4||x.b===6?')
 .replaceAll('x.school||x.b===4||x.b===6)?x.description','x.school||x.b===1||x.b===4||x.b===6)?x.description')
 .replaceAll('x.b===1||x.b===1||','x.b===1||');
if(!client.includes('x.b===1||x.b===4||x.b===6)?x.description'))throw Error('Missing description');
// Use the original Atlas frame and paint a distinct pictogram for each
// melee-specific stat, including the ones that used a generic star.
const symbols={
 'Отбрасывание':'M4 5l7-2 6 2v7l-6 7-7-7zM20 6v11M8 10h6m-3-3-3 3 3 3',
 'Каждый удар':'M4 20l5-5M6 11l7 7M9 13l9-10h3v3l-10 9',
 'За оба удара':'M3 4v4l13 12m-2-2 6-6M21 4v4L8 20M4 12l6 6M4 4l16 16M20 4 4 20',
 'Ширина взмаха':'M4 17L8 5m-4 12 16-2M9 6q8 1 11 8m-4-1 4 1 1-4',
 'Штраф ходьбы':'M7 3h7v8l5 3 1 4H4v-5l3-3zM4 21h16M8 7h3',
 'Стрел':'M3 21 20 4m-7 1 7-1-1 7M7 17v-6M7 17h6M4 20v-4M4 20h4',
 'Возврат сил':'M19 11a8 8 0 1 0-3 7M20 5v6h-6M13 6l-4 7h4l-1 4',
 '2-й и 4-й материалы':'M3 5h18v5l-6 3H9L3 9zM10 14v3l-4 3h13l-4-3v-3',
 'Прошедший урон':'M4 5l8-2 8 2v7l-8 9-8-9zM13 4l-3 6 5 1-4 6',
 'Радиус толчка':'M3 12h18M6 9l-3 3 3 3M18 9l3 3-3 3M8 6q4-4 8 0M8 18q4 4 8 0'
};
const mark='function metricMark(k){';
if(!client.includes('const bladeMarks='))client=client.replace(mark+'\n const path=',mark+'\n const bladeMarks='+JSON.stringify(symbols)+';\n const path=bladeMarks[k]||(').replace(/(const path=bladeMarks[^\n]*?)(;?\n return '<svg)/,'$1)$2');
else client=client.replace(/const bladeMarks=.+;/,'const bladeMarks='+JSON.stringify(symbols)+';');
if(!client.includes('const path=bladeMarks[k]||('))throw new Error('Stat icon adapter missing');
const heading="$('h1').textContent=branches[b>5?b-1:b]";
if(!client.includes("document.title='Северный атлас · '"))client=client.replace(heading,heading+"\ndocument.title='Северный атлас · '+$('h1').textContent");

const entry=path.join(web,'index.html');
const doc=read(entry).replace(/(data46|ui47)\.js\?v=\d+/g,'$1.js?v=62');
fs.writeFileSync(entry,doc);fs.writeFileSync(ui,client);fs.writeFileSync(tree,JSON.stringify(native));fs.writeFileSync(catalogue,'window.catalog='+JSON.stringify(data)+'\n');
console.log('Updated',descriptions.length,'skills');
