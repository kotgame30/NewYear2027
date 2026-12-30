const fs=require('fs'),path=require('path')
const root=process.argv[2];global.window={};require(path.resolve(root,'data46.js'))
const archery=process.argv.includes('--archery');
if(archery){
 if(!window.catalog.archery)require(path.resolve(root,'archer10.js'));
 for(const x of window.catalog.all)if(x.b===11||x.ref==='5.2.20')x.nativeIndex=x.b===11?158+Number(x.ref.split('.').pop()):171;
}
const d=window.catalog,a=d.all,out=__dirname+'/res/assets/frosteye/textures/skills/'
fs.mkdirSync(out,{recursive:true})
const cp=(s,k)=>fs.copyFileSync(path.resolve(root,s),out+k+'.png')
const firearms=process.argv.includes('--firearms');
const defense=process.argv.includes('--defense'),included=i=>archery?i>=159:firearms?i>=28&&i<=39:!defense||i>=106&&i<=116||i===144;
if(archery){cp('assets/archery/bow.png','tab11');cp('assets/archery/glade.png','bg11');cp('assets/archery/rain.png','rain')}
const list=archery||defense||firearms?[]:d.branchIds
for(let b of list){cp('assets/bg'+b+'.png','bg'+b);if(b<10)cp(b===3?'assets/sigils48/magic.png':'assets/sigils49/nav'+b+'.png','tab'+b)}
let resolve=id=>a.find(x=>x.ref===id||x.id===id)?.nativeIndex??-1
const rows=a.map(x=>{
const i=x.nativeIndex; if(!Number.isInteger(i))throw Error('Missing native index for '+x.id)
if(included(i)){cp(x.icon,'i'+i);cp(x.art,'a'+i)}
let req=x.book?[x.requires.map(([id,rank])=>({id,rank}))]:x.prereq
let same=a.filter(y=>y.b===x.b&&y.school===x.school),ys=[...new Set(same.map(y=>y.y))].sort((a,b)=>a-b)
let stats=x.rankData?.map(v=>x.display?.[0]?.label&&v.value!=null?x.display[0].label+'   '+v.value:Object.values(v).filter(k=>['number','string'].includes(typeof k)).slice(0,3).join(' · '))||[]
return {nativeIndex:i,name:x.name,b:x.b,school:['frost','rune','spirit','fire','dark','heal'].indexOf(x.school),ix:+x.ref.split('.').pop(),x:Math.round(207+(x.x-628)*.34),y:Math.round(65+ys.indexOf(x.y)*158/(ys.length-1)),hint:x.limits||"",desc:x.description||x.mastery?.role||x.book?.sourceCategory||x.effect||x.name,type:x.type,cost:x.cost,stats,gate:x.gate||0,extra:(x.rank2Requires||[]).map(([id,r])=>[resolve(id),r]),req:req.map(g=>g.map(p=>[resolve(p.id),p.rank]))}
})
console.log(rows.filter(x=>x.req.flat().some(p=>p[0]<0)||!x.cost||!x.y),rows.length)
if(archery||defense||firearms){
 const aspectPath=out+'../folio2/aspect.json',aspect=require(aspectPath),old=require(out+'tree.json');
 for(const [k,row] of rows.entries()){
   const i=row.nativeIndex;
   if((old[k]||!archery||i<159)&&old[k]?.nativeIndex!==i)throw Error('Incorrect native index');
   if(!included(i))continue;
   old[k]=row;
   const h=fs.readFileSync(out+'a'+i+'.png');aspect[k]=h.readUInt32BE(16)/h.readUInt32BE(20)
 }
 fs.writeFileSync(aspectPath,JSON.stringify(aspect)+'\n');fs.writeFileSync(out+'tree.json',JSON.stringify(old)+'\n');
}else fs.writeFileSync(out+'tree.json',JSON.stringify(rows))
