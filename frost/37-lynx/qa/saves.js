/* Read-only Anvil scan. Only the four relevant file names per tree can be
   selected. Comparison uses the typed values themselves, including all 64 bits
   of a long and the order of inventory slots. No loot table is ever executed. */
'use strict';
const check=(condition,message)=>{if(!condition)throw Error(message)};
const sizes=[0,1,2,4,8,4,8,0,0,0,0,0,0];
const names=new Set(['xPos','zPos','sections','block_entities','Entities','Position']);
const where=(k,x,z)=>k+'/r.'+x+'.'+z+'.mca';
const expected=[];
for(let dir of ['region','entities'])for(let x of [7,8])for(let z of [-1,0])expected.push(where(dir,x,z));

function bytes(a){
 let s='';
 for(let i=0;i<a.length;i+=4096)s+=String.fromCharCode(...a.subarray(i,i+4096));
 return s;
}
class Reader{
 constructor(a){this.a=a;this.v=new DataView(a.buffer,a.byteOffset,a.length);this.i=0;this.work=0}
 take(n){
  let start=this.i;this.i+=n;
  check(n>=0&&this.i<=this.a.length,'Обрезанная запись NBT');
  return start;
 }
 octet(){return this.a[this.take(1)]}
 length(){
  const n=this.v.getInt32(this.take(4));
  check(n>=0&&n<=this.a.length,'Некорректная длина в NBT');return n;
 }
 string(store=true){
  const n=this.v.getUint16(this.take(2)),p=this.take(n);
  return store?bytes(this.a.subarray(p,p+n)):'';
 }
 tag(t,depth,keep){
  check(t>0&&t<13&&depth<80&&++this.work<600000,'Неизвестный или слишком большой NBT');
  const start=this.i;
  let v,kind;
  if(sizes[t]){
   const n=this.take(sizes[t]);
   if(keep){
    switch(t){
     case 1:v=this.v.getInt8(n);break;
     case 2:v=this.v.getInt16(n);break;
     case 3:v=this.v.getInt32(n);break;
     case 4:v=this.v.getBigInt64(n).toString();break;
     case 5:v=this.v.getFloat32(n);break;
     case 6:v=this.v.getFloat64(n);break;
    }
   }
  }else if(t===8)v=this.string(keep);
  else if(t===9){
   kind=this.octet();
   const n=this.length();
   check(n<500000&&kind<=12&&(kind||!n),'Неизвестный тип списка');
   if(!keep&&sizes[kind])this.take(n*sizes[kind]);
   else{
    if(keep)v=[];
    for(let i=0;i<n;i++){
     let c=this.tag(kind,depth+1,keep);
     if(keep)v.push(c);
    }
   }
  }else if(t===10){
   if(keep)v=new Map;
   for(let id;(id=this.octet())!==0;){
    const key=this.string(keep);
    const store=keep&&(depth!==0||names.has(key));
    let c=this.tag(id,depth+1,store);
    if(store){
     check(!v.has(key),'Повтор ключа NBT');
     v.set(key,c);
    }
   }
  }else{
   const n=this.length()*(t===7?1:t===11?4:8);
   const p=this.take(n);
   if(keep)v=new DataView(this.a.buffer,this.a.byteOffset+p,n);
  }
  if(keep)return {t,v,kind,raw:this.a.subarray(start,this.i)};
 }
 root(){
  check(this.octet()===10,'Ожидался составной NBT');
  this.string(false);
  const r=this.tag(10,0,true).v;
  check(this.i===this.a.length,'Непрочитанные данные NBT');
  return r;
 }
}
// Canonicalise compounds by the *bytes* of their field names. Lists keep
// order and element type. All numeric payloads retain the exact stored bits.
function typed(n){
 if(!n)return null;
 if(n.t===10)return [10,[...n.v.keys()].sort().map(k=>[k,typed(n.v.get(k))])];
 if(n.t===9)return [9,n.kind,n.v.map(typed)];
 return [n.t,bytes(n.raw)];
}
const token=n=>JSON.stringify(typed(n));
const get=(m,k)=>m.get(k)?.v;
const needed=(m,k,t)=>{
 let f=m.get(k);check(f?.t===t,'Нет корректного поля '+k);return f.v;
};
function state(section){
 const bs=section.get('block_states');
 if(!bs)return null;
 const palette=needed(bs.v,'palette',9);
 const data=bs.v.get('data');
 const w=Math.max(4,Math.ceil(Math.log2(palette.length))),div=Math.floor(64/w),mask=(1n<<BigInt(w))-1n;
 check(palette.length>0&&palette.length<=4096,'Некорректная палитра секции');
 if(palette.length>1)check(data?.t===12&&data.v.byteLength===8*Math.ceil(4096/div),'Нет таблицы блоков секции');
 const at=i=>{
  if(palette.length===1)return palette[0];
  const word=data.v.getBigUint64(Math.floor(i/div)*8);
  const slot=Number((word>>BigInt((i%div)*w))&mask);
  check(slot<palette.length,'Неизвестный блок в секции');
  return palette[slot];
 };
 return {at,palette};
}
function register(b,kind,key,pos,block){
 const id=needed(b.v,'id',8);
 if(kind==='entity'&&!/(minecart|boat)/.test(id))return;
 if(![...b.v.keys()].some(s=>['Items','LootTable','LootTableSeed','Item','RecordItem','Book','item','inventory'].includes(s))
    && !/(chest|barrel|shulker|furnace|smoker|dropper|dispenser|hopper|pot|crafter|brewing|lectern|vault|jukebox|bookshelf|campfire|shelf|storage|depot|basin|crate|cache|lucky)/.test(id))return;
 const t=b.v.get('LootTable'),s=b.v.get('LootTableSeed');
 check(!t||t.t===8,'Некорректная LootTable');
 check(!s||s.t===4,'Некорректный LootTableSeed');
 const contents=['Items','Item','RecordItem','Book','item','inventory'].map(k=>typed(b.v.get(k)));
 const slots=get(b.v,'Items');
 const items=slots?.map(c=>{
  const slot=get(c.v,'Slot'),name=get(c.v,'id'),count=get(c.v,'count')??get(c.v,'Count')??1;
  return String(slot??'·')+'  '+name+' × '+count;
 })??[];
 return {key,kind,id,pos,table:t?.v??null,seed:s?.v??null,items,body:token(b),
         fields:new Map([...b.v.keys()].map(k=>[k,token(b.v.get(k))])),
         state:block?[get(block.v,'Name'),...[...(get(block.v,'Properties')??new Map)].map(([k,v])=>k+'='+v.v)].join(' '):null,
         props:token(block),slots:JSON.stringify(contents)};
}
function scan(root,x,z,dir,add){
 if(dir==='region'){
  check(needed(root,'xPos',3)===x&&needed(root,'zPos',3)===z,'Запись региона лежит не в своём чанке');
  const sections=new Map;
  for(let section of needed(root,'sections',9)){
   const h=needed(section.v,'Y',1);
   check(!sections.has(h),'В чанке два яруса с одной высотой');
   const p=state(section.v);
   if(!p)continue;
   sections.set(h,p);
   if(x<234||x>=262||z< -20||z>=3||h<2||h>=12)continue;
   const hit=p.palette.filter(tag=>needed(tag.v,'Name',8).startsWith('luckygroundwork:'));
   if(!hit.length)continue;
   for(let i=0;i<4096;i++){
    const block=p.at(i);
    if(!hit.includes(block))continue;
    const pos=[x*16+i%16,h*16+(i>>8),z*16+((i>>4)&15)];
    add({key:'lucky/'+pos,kind:'lucky',id:get(block.v,'Name'),pos,body:token(block),props:token(block),table:null,seed:null,items:[]});
   }
  }
  for(const b of needed(root,'block_entities',9)){
   const pos=['x','y','z'].map(k=>needed(b.v,k,3)),[a,h,c]=pos;
   check((a>>4)===x&&(c>>4)===z,'Координаты блока вне чанка');
   const block=sections.get(h>>4)?.at((a&15)+16*(c&15)+256*(h&15));
   const entry=register(b,'block','block/'+pos,pos,block);
   if(entry){check(block,'У хранилища нет секции блоков');add(entry)}
  }
 }else{
  const at=needed(root,'Position',11);
  check(at.byteLength===8&&at.getInt32(0)===x&&at.getInt32(4)===z,'Файл сущностей не совпал с регионом');
  for(const b of needed(root,'Entities',9)){
   if(!/(minecart|boat)/.test(needed(b.v,'id',8)))continue;
   const pos=needed(b.v,'Pos',9).map(t=>t.v);
   check(pos.length===3&&pos.every(Number.isFinite),'Положение транспорта повреждено');
   const key=b.v.has('UUID')?'entity/'+token(b.v.get('UUID')):'entity/'+pos;
   const entry=register(b,'entity',key,pos);
   if(entry)add(entry);
  }
 }
}
async function expand(a,mode){
 const max=16*1024*1024;
 if(mode===3)return a;
 check(mode===1||mode===2,'Поддерживаются внутренние записи W11, сжатые zlib, gzip или без сжатия');
 const stream=new Blob([a]).stream().pipeThrough(new DecompressionStream(mode===1?'gzip':'deflate'));
 const r=stream.getReader();let pieces=[],size=0;
 for(;;){
  const {done,value}=await r.read();if(done)break;
  size+=value.length;
  if(size>max){await r.cancel();throw Error('Секция превышает 16 МиБ')}
  pieces.push(value);
 }
 if(pieces.length===1)return pieces[0];
 const result=new Uint8Array(size);let offset=0;
 for(const part of pieces){result.set(part,offset);offset+=part.length}
 return result;
}
async function inspect(input,progress){
 const rows=new Map;
 const add=v=>{
  check(!rows.has(v.key),'Повторное хранилище в '+v.pos.join(' '));
  rows.set(v.key,v);
 };
 let count=0,entities=0;
 for(const dir of ['region','entities']){
  for(let rx of [7,8])for(let rz of [-1,0]){
   const name=where(dir,rx,rz),file=input[name];
   if(!file&&dir==='entities'&&rx===8&&rz===0)continue;
   check(file,'Отсутствует '+name);
   check(file.size>=8192&&file.size%4096===0,'Размер региона не кратен 4096 байтам');
   const index=new DataView(await file.slice(0,4096).arrayBuffer());
   const sectors=new Set();
   for(let i=0;i<1024;i++){
    let x=32*rx+i%32,z=32*rz+(i>>5);
    if(x<230||x>270||z< -26||z>10)continue;
    const cell=index.getUint32(i*4);
    if(!cell&&dir==='entities')continue;
    check(cell,'Нет чанка '+x+' '+z+' в '+name);
    const start=cell>>>8,n=cell&255;
    check(start>=2&&n>0&&(start+n)*4096<=file.size,'Повреждён заголовок региона '+name);
    for(let j=start;j<start+n;j++){check(!sectors.has(j),'Наложение секторов '+name);sectors.add(j)}
    const a=await file.slice(start*4096,(start+n)*4096).arrayBuffer();
    const length=new DataView(a).getUint32(0);
    check(length>=2&&length<=a.byteLength-4,'Неверная длина в '+name);
    try{
     const packed=new Uint8Array(a,5,length-1);
     const block=await expand(packed,new DataView(a).getUint8(4));
     scan(new Reader(block).root(),x,z,dir,add);
    }catch(error){throw Error(name+' · '+x+' '+z+' · '+error.message)}
    if(dir==='region')count++;else entities++;
    if((count+entities)%96===0)progress(count,entities);
   }
  }
 }
 check(count===1517,'Область W11 прочитана не целиком');
 check(rows.size>0&&entities>0,'Нужна полная копия мира W11 с сущностями');
 return {rows,entities,count};
}
function compare(a,b){
 let entries=[],shared=0;
 const ordered=new Set([...a.keys(),...b.keys()]);
 for(const key of ordered){
  const l=a.get(key),r=b.get(key),why=[],fields=[];
  if(!l)why.push('Добавлено');
  else if(!r)why.push('Пропало');
  else{
   if(l.id!==r.id)why.push('Тип');
   if(l.pos+''!==r.pos+'')why.push('Координаты');
   if(l.table!==r.table)why.push('LootTable');
   if(l.seed!==r.seed)why.push('LootTableSeed');
   if(l.slots!==r.slots)why.push('Содержимое');
   if(l.props!==r.props)why.push('Состояние блока');
   if(l.body!==r.body&&l.fields&&r.fields){
    for(const k of new Set([...l.fields.keys(),...r.fields.keys()]))if(l.fields.get(k)!==r.fields.get(k))fields.push(k);
   }
   if(!why.length&&l.body!==r.body)why.push('Поля NBT');
  }
  if(!why.length)shared++;
  const publicView=v=>v?{id:v.id,kind:v.kind,pos:v.pos,state:v.state??null,table:v.table,seed:v.seed,items:v.items}:null;
  entries.push({old:publicView(l),next:publicView(r),why,fields});
 }
 entries.sort((a,b)=>{
  const p=(a.old||a.next).pos,q=(b.old||b.next).pos;
  return b.why.length-a.why.length||p[0]-q[0]||p[1]-q[1]||p[2]-q[2];
 });
 const info=rows=>{
  let v=[...rows.values()];
  return {storage:v.filter(r=>r.kind!=='lucky').length,lucky:v.filter(r=>r.kind==='lucky').length,
          table:v.filter(r=>r.table!==null).length,seed:v.filter(r=>r.seed!==null).length};
 };
 return {shared,changed:entries.length-shared,entries,left:info(a),right:info(b)};
}
if(typeof self!=='undefined')self.onmessage=async e=>{
 try{
  const left=await inspect(e.data[0],(n,m)=>self.postMessage({step:0,n,m}));
  const right=await inspect(e.data[1],(n,m)=>self.postMessage({step:1,n,m}));
  const result=compare(left.rows,right.rows);
  result.chunks=[left.count,right.count];result.entityChunks=[left.entities,right.entities];
  self.postMessage({result});
 }catch(error){self.postMessage({error:error.message})}
};
if(typeof module!=='undefined')module.exports={Reader,scan,register,compare,inspect,expected,token};
