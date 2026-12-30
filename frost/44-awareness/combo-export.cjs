// Optional authoring tool: node combo-export.cjs <Aurora05>. Uses @napi-rs/canvas.
// Runtime reads only the four bundled PNGs. Keep sprite regions in sync with ComboPage.java.
const fs = require('node:fs');
const path = require('node:path');
const assert = require('node:assert/strict');
const {createCanvas, loadImage, GlobalFonts} = require('@napi-rs/canvas');
const root = path.resolve(process.argv[2]);
const tex = path.join(__dirname, 'res/assets/frosteye/textures');
const out = path.join(tex,'combopage');
const data = file => JSON.parse(fs.readFileSync(file, 'utf8'));
const {pairs,cooldownMs} = data(path.join(root,'Combos-45.json'));
const {all} = data(path.join(root,'atlas46.json'));
const tree = data(path.join(tex,'skills/tree.json'));
assert.equal(pairs.length,15);
assert.equal(new Set(pairs.map(p=>[...p.schools].sort().join('+'))).size,15);
assert(GlobalFonts.registerFromPath(path.join(root,'assets/PixelifySans.ttf'),'Pixelify'));

const cream='#ffefcb', gold='#ffda87', ink='#442513', teal='#0b5556';
const menu=createCanvas(1680,861);
let c=menu.getContext('2d');
const gradient=(y,h,a,b)=>{
    const g=c.createLinearGradient(0,y,0,y+h);
    g.addColorStop(0,a); g.addColorStop(1,b); return g;
};
function box(x,y,w,h,fill) {
    c.fillStyle=fill; c.fillRect(x,y,w,h);
}
function bevel(x,y,w,h,r,fill) {
    c.beginPath(); c.moveTo(x+r,y);c.lineTo(x+w-r,y);c.lineTo(x+w,y+r);
    c.lineTo(x+w,y+h-r);c.lineTo(x+w-r,y+h);c.lineTo(x+r,y+h);
    c.lineTo(x,y+h-r);c.lineTo(x,y+r);c.closePath();c.fillStyle=fill;c.fill();
}
function text(s,x,y,size,color,anchor='center',style='pixel',limit=580){
    c.font=size+'px '+(style==='pixel'?'Pixelify':'"Segoe UI"');
    c.textAlign=anchor;c.textBaseline='middle';
    assert(c.measureText(s).width<=limit,'Text too wide: '+s);
    c.fillStyle=color;c.fillText(s,x,y);
}
function paragraph(s,y,maxLines) {
    c.font='23px "Segoe UI"';
    let line='', lines=[];
    for (const word of s.replace(/(\d+) (HP|с)(?=\s|[.,]|$)/g,'$1\u00a0$2').split(' ')) {
        const next=line?line+' '+word:word;
        if(c.measureText(next).width>536){lines.push(line);line=word;}
        else line=next;
    }
    lines.push(line);
    assert(lines.length<=maxLines,'Text too tall: '+s);
    lines.forEach((v,j)=>text(v,32,y+30*j,23,ink,'left','body',536));
}
function spark(x,y,r,color) {
    c.beginPath();c.moveTo(x,y-r);
    for(const [a,b] of [[.25,-.25],[.8,0],[.25,.25],[0,1],[-.25,.25],[-.8,0],[-.25,-.25]])
        c.lineTo(x+r*a,y+r*b);
    c.closePath();c.fillStyle=color;c.fill();
}
function rule(y,title) {
    spark(42,y,12,'#94622b');
    text(title,61,y,26,teal,'left');
    const x=75+Math.ceil(c.measureText(title).width);
    box(x,y,566-x,2,'#bb9057');
}
function row(p,i,x,y,state){
    box(x,y,342,50,'#121d31');
    if(state===1) {
        bevel(x,y+1,342,48,9,gradient(y,48,cream,'#d59d48'));
        bevel(x+3,y+4,336,42,7,gradient(y,49,'#227f7a','#11434a'));
        spark(x+321,y+25,12,gold);
    }else{
        box(x+2,y,338,49,state===2?'#344c6b':i%2?'#1a2841':'#202f49');
        box(x+9,y+49,324,1,'#50617a');
    }
    c.drawImage(p.a.icon,x+10,y+6,38,38);
    c.drawImage(p.b.icon,x+51,y+6,38,38);
    text(p.pair,x+102,y+25,22,state===1?cream:'#e3edf8','left','body',210);
}
function toggle(x,on){
    const y=760;
    bevel(x,y,150,55,12,gradient(y,55,cream,on?'#ffc355':'#be9254'));
    bevel(x+3,y+3,144,49,10,gradient(y,55,on?'#227375':'#2e425f',on?'#11454f':'#152035'));
    spark(x+22,y+27,12,gold);
    text('Связки',x+88,y+26,26,on?'#fffbdc':cream);
}
function details(p,i,frame,sky){
    box(0,0,600,750,'#684326');
    box(3,3,594,744,'#ffd78c');
    box(6,6,588,738,'#ab7a43');
    const paper=c.createLinearGradient(9,0,591,0);
    for(const [t,col] of [[0,'#e1bd82'],[.04,'#efd5a2'],[.5,'#f8e2b5'],[.96,'#efd5a2'],[1,'#e1bd82']])
        paper.addColorStop(t,col);
    box(9,9,582,732,paper);
    c.drawImage(sky,180,83,915,315,9,9,582,202);
    box(9,9,582,202,gradient(9,202,'#101931ca','#0a1125bb'));
    text(p.title,301,37,35,'#201623'); text(p.title,300,34,35,cream);
    for (const [pos,skill] of [[158,p.a],[442,p.b]]){
        c.drawImage(frame,pos-82,32,164,164);
        c.drawImage(skill.icon,pos-40,71,80,80);
        text(skill.name,pos,183,23,cream,'center','body',265);
    }
    box(228,109,137,4,gold);
    for(let n=0;n<5;n++)box(350+n*4,95+n*3,5,32-n*6,gold);
    spark(300,111,18,'#15243a'); spark(300,111,13,cream);
    box(9,209,582,3,'#c99254');
    box(9,212,582,48,'#23304c');
    box(9,260,582,3,'#ab7540');
    for (const x of [180,380]) box(x,222,2,28,'#99815e');
    text('Окно '+p.seconds+' с',95,235,23,gold,'center','body',160);
    text('Базовая мана '+p.baseMana,280,235,22,'#95ecff','center','body',192);
    text('Откат '+cooldownMs/1000+' с',486,235,23,gold,'center','body',190);
    rule(290,'Действие');
    paragraph(p.effect,326,4);
    rule(455,'Ограничения');
    paragraph(p.limits.replace(' На стенде кнопка имитирует рывок врага.',''),489,4);
    box(32,609,536,2,'#bc9054');
    c.drawImage(p.next.icon,32,618,44,44);
    text('Можно продолжить',90,638,21,'#73431f','left','body',210);
    text(p.next.name,567,638,23,teal,'right','body',264);
    box(32,667,536,2,'#bc9054');
    text('Нужен I ранг обоих навыков. Успейте завершить',300,686,20,ink,'center','body',536);
    text('второе заклинание до конца окна. Откат общий.',300,712,20,ink,'center','body',536);
}

(async()=>{
    fs.mkdirSync(out,{recursive:true});
    const sky=await loadImage(path.join(tex,'folio2/map3.png'));
    const frame=await loadImage(path.join(tex,'folio2/nodelearned.png'));
    const spells={};
    for(const id of new Set(pairs.flatMap(p=>[p.first,p.second,p.third]))) {
        const idx=all.findIndex(s=>s.id==='magic.'+id);
        assert(idx>=0,id);assert.equal(all[idx].name,tree[idx].name);
        spells[id]={...all[idx],icon:await loadImage(path.join(tex,'skills/i'+idx+'.png'))};
    }
    c.drawImage(sky,146,0,994,861,0,0,994,861);
    box(0,0,994,861,'#1019324d');
    text('Межшкольные связки',499,46,36,'#1d101c');
    text('Межшкольные связки',497,43,36,cream);
    text('15 пар школ',970,43,23,gold,'right','body');
    bevel(14,80,350,758,9,'#b4844d');
    toggle(994,false);toggle(1146,true);
    pairs.forEach((p,i)=>{
        p.a=spells[p.first];p.b=spells[p.second];p.next=spells[p.third];
        assert.deepEqual(p.schools,[p.a.school,p.b.school]);
        row(p,i,18,84+50*i,0);row(p,i,994,50*i,1);row(p,i,1336,50*i,2);
    });
    const files=[['menu',menu]];
    for(let group=0;group<3;group++){
        const canvas=createCanvas(1800,1500); c=canvas.getContext('2d');
        pairs.slice(group*6,group*6+6).forEach((p,i)=>{
            c.save(); c.translate(i%3*600,Math.floor(i/3)*750);
            details(p,i,frame,sky);
            c.restore();
        });
        files.push(['sheet'+group,canvas]);
    }
    for(const [name,canvas] of files)
        fs.writeFileSync(path.join(out,name+'.png'),canvas.toBuffer('image/png'));
    console.log('Validated and exported '+pairs.length+' school pairs');
})().catch(err=>{console.error(err);process.exitCode=1;});
