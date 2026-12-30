// Item sprites are drawn at actual texel resolution. The book, hotbar and trade use the same PNG.
const fs=require('fs'),p=require('path'),z=require('zlib'),root=p.join(__dirname,'assets/frosteye')
function save(f,v){const name=p.join(root,f);fs.mkdirSync(p.dirname(name),{recursive:true});fs.writeFileSync(name,typeof v==='string'||Buffer.isBuffer(v)?v:JSON.stringify(v,null,2))}
function be(n){const b=Buffer.alloc(4);b.writeUInt32BE(n>>>0);return b}
function chunk(t,data){let raw=Buffer.concat([Buffer.from(t),data]),crc=-1;for(let byte of raw){crc^=byte;for(let i=8;i--;){crc=crc&1?0xedb88320^(crc>>>1):crc>>>1}}return Buffer.concat([be(data.length),raw,be(~crc)])}
function png(a){let h=a.length,w=a[0].length;return Buffer.concat([Buffer.from('89504e470d0a1a0a','hex'),chunk('IHDR',Buffer.concat([be(w),be(h),Buffer.from([8,6,0,0,0])])),chunk('IDAT',z.deflateSync(Buffer.concat(a.map(row=>Buffer.concat([Buffer.from([0]),...row.map(rgb=>be(rgb==null?0:(parseInt(rgb,16)<<8)|255))]))))),chunk('IEND',Buffer.alloc(0))])}
function sprite(great){
 let a=Array.from({length:32},()=>Array(32).fill(null))
 function dot(x,y,c){if(x>=0&&x<32&&y>=0&&y<32)a[y][x]=c}
 function stamp(x,y,rows){rows.forEach((s,j)=>{[...s].forEach((t,i)=>{if(pal[t])dot(i+x,j+y,pal[t])})})}
 let pal={X:'20182b',d:'51313a',r:'905236',o:'c78342',a:'dfa85b',b:'ffe39a',c:'fff5c5',w:'fffef1',k:'13213b',
  h:great?'45386a':'125458',i:great?'7652ac':'118684',j:great?'bb8bf1':'41beb2',q:great?'e7c7ff':'b6ffe3',
  v:'973f2a',f:'f29626',g:'ffe07a',m:'fffed5'}
 // Parchment from upper right to bottom left with a torn rune border.
 stamp(1,1,[
 '..............XXXXXXX',
 '............XXbbccccaXX',
 '...........XbcwwccbaaorX',
 '..........XbcbbbbbaoorrX',
 '.........XbcbaaaorraaorX',
 '........XbcbodddrrdbborX',
 '.......XbcbrrXorrXabborX',
 '......XbcbroXXdrXbcbaorX',
 '.....XbcbrodXXXbcwbaorX',
 '....XbcbroorXXbcwbaorX',
 '...XbcbrooabbbcwbborX',
 '..XbcbrrabbcccwbborX',
 '.XbcbrrabcccwbbaorX',
 '.XcbrrabcccwbbaorX',
 'XbcbbaaaccwbbaorX',
 'XbcwwcccbbbaoorX',
 'XcooaabbbbaoorX',
 'XboooraaoaaoorX',
 'XroddroabaoorX',
 '.XrdXrobaoorrX',
 '..XXXaabaoorX',
 '...XbaabaorX',
 '...XcbbaorX',
 '...XbbaorX',
 '....XoooX',
 '.....XXX'
  ])
 // Heavy upper curl, inner spiral and rear edge.
 stamp(12,1,[
 '...XXXXXXX',
 '..XbccwwccXX',
 '.XcbbaabbbbcXX',
 'XbaordddraabbcXX',
 'XXrrXXXXdraabbccX',
 '..XX....XdrabbbbbX',
 '.........XorXXraabX',
 '.........XaaodXrooX',
 '..........XbaXXrdX',
 '...........XorddX',
 '............XXXX'])
 stamp(2,7,[
 '..........XcbaaaabbbaarX',
 '.........XccbaaaabbbaorX',
 '........XwccbaaaabborX',
 '.......XwccbaaaabborX',
 '......XwcbrrbaabborX',
 '.....XwccbraaabborX',
 '....XwccbbaaabborX',
 '...XwccbbaabbborX',
 '..XwccbbaabbborX',
 '.XwccbbaabbborX',
 'XwccbbabbbborX',
 'XbbbbaaaboorX',
 'XaaorrraoorX',
 '.XrdXXraorX',
 '..XrodXorX',
 '...XrrXrX',
 '....XXX'])
 stamp(1,16,[
 '..XXXX',
 '.XcbabXX',
 'XwcbabbbXX',
 'XcbrroabbcX',
 'XbadXdabbcbX',
 '.XorXXrabbcbX',
 '..XodXrabbbaX',
 '...XrXoaoobX',
 '....XbbaXoarX',
 '.....XaaXdorX',
 '......XooorX',
 '.......XXXX'])
 // Woven ribbon under a faceted clasp.
 stamp(7,8,[
 '....XX',
 '...XggX',
 '..XgijgX',
 '.XgijijgX',
 'XgijhiijgX',
 '.XgihhiijgX',
 '..XgihhiiigX',
 '...XgihhiiigX',
 '....XgihhhiigX',
 '.....XgihhhigX',
 '......XgiiigX',
 '.......XgggX',
 '........XXX'])
 stamp(15,18,[
 '..XhhX',
 '.XiiijX..XX',
 'XijijhhXXijX',
 'XjhhXihhhijX',
 'XihhXXhiijjX',
 'XhhX.XhjjiX',
 'XhX..XhiiiX',
 'XX....XihihX',
 '......XhhXXhX',
 '.......XX..XX'])
 stamp(10,11,[
 '....XXXXX',
 '..XXgggggXX',
 '.XggmmiijggX',
 '.XgqjiiihifX',
 'XgmjiihhihiX',
 'XgqjihmhihioX',
 'XgiijmmmihioX',
 'XfihihmhhiioX',
 '.XoihhhhiiovX',
 '.XvoiiijjovX',
 '..XvoofgovX',
 '...XXXvvXX',
 '......XX'])
 stamp(12,14,great?['....m','...gm','...gmg','.ggmmmgg','...gmg','...gm','....m']:['...qqq','..qm','..m','..mq','...qmqq'])
 if(great){
  stamp(0,3,['.....m','.....g','....gmg','..ggmmmgg','....gmg','.....g','.....m'])
  stamp(25,11,['..q','..j','.jmj','..j','..q'])
  stamp(7,27,['..g','.gmg','..g'])
 }else{
  stamp(4,6,['.q','qmq','.q'])
  stamp(25,14,['.j','jmj','.j'])
 }
 for(let y=5;y<21;y++) for(let x=3;x<22;x++) if(!a[y][x]&&x+y>16&&x+y<30)a[y][x]=pal.a
 return a
}
for(let n=0;n<2;n++){
 const id=(n?'greater':'lesser')+'_oblivion'
 save('textures/item/'+id+'.png',png(sprite(n)))
 save('models/item/'+id+'.json',{parent:'minecraft:item/generated',textures:{layer0:'frosteye:item/'+id}})
}
save('lang/ru_ru.json',{'item.frosteye.lesser_oblivion':'Малый свиток забвения','item.frosteye.greater_oblivion':'Великий свиток забвения'})
save('lang/en_us.json',{'item.frosteye.lesser_oblivion':'Lesser Scroll of Oblivion','item.frosteye.greater_oblivion':'Greater Scroll of Oblivion'})
