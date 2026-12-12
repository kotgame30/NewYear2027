const fs=require('node:fs');
const path=require('node:path');
const read=name=>fs.readFileSync(path.join(__dirname,name),'utf8').trim().split(/\r?\n/).slice(1).map(line=>line.split('\t'));
const edits=read('changes.tsv');
const route=read('pilot-route.tsv');
const colors={SHROOMLIGHT:'#ffab42',OCHRE_FROGLIGHT:'#ffcc68',GOLD_BLOCK:'#ffda58',RED_WOOL:'#d74340',WHITE_WOOL:'#f0f3ff',SNOW_BLOCK:'#d2e7fb',SPRUCE_LOG:'#674333',SPRUCE_SIGN:'#60eed2',ORANGE_WOOL:'#e68943'};
const svg=['<svg xmlns="http://www.w3.org/2000/svg" width="1160" height="700" viewBox="0 0 1160 700"><rect width="1160" height="700" fill="#101e2c"/><g font-family="Segoe UI, sans-serif" fill="#f3f6f7">'];
function label(x,y,size,text){svg.push(`<text x="${x}" y="${y}" font-size="${size}">${text}</text>`);}
label(38,42,26,'Зимняя улица · схема с карты');
label(38,73,16,'Вид сверху. Показаны только изменённые блоки и проверенная линия прохода. Север вверху.');
for(const [i,title] of ['До · архив','После · демонстрационный участок'].entries()){
    const X=x=>385+i*555+(x-1680)*2.5;
    const Z=z=>157+(z+1735)*2.5;
    label(38+i*555,118,20,title);
    svg.push(`<rect x="${28+i*555}" y="132" width="540" height="504" rx="8" fill="#20354b"/>`);
    const cells=new Map();
    for(const [x,y,z,before,after] of edits){
        const material=i?after:before;
        const key=x+','+z;
        if(material==='AIR'||cells.get(key)?.y>=+y)continue;
        cells.set(key,{x,y:+y,z,material});
    }
    for(const {x,z,material} of cells.values())svg.push(`<rect x="${X(x)}" y="${Z(z)}" width="2.6" height="2.6" fill="${colors[material]||'#ad8061'}"/>`);
    svg.push(`<polyline points="${route.map(([,x,,z])=>X(x)+','+Z(z)).join(' ')}" fill="none" stroke="#90d5d9" stroke-width="1.3"/>`);
    for(const [x,z,name] of [[1680,-1734,'Спавн'],[1680,-1702,'Арка'],[1680,-1576,'Ель'],[1552,-1604,'Лаки 3.1'],[1723,-1573,'Рынок']])label(X(x)+9,Z(z)-6,13,name);
}
label(38,670,15,'Бирюзовая линия — путь к торговцу и лаки. Янтарные точки — свет. Красно-белые полосы — навесы.');
svg.push('</g></svg>');
fs.writeFileSync(path.join(__dirname,'comparison.svg'),svg.join('\n'));
