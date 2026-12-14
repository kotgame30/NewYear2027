
const fs=require('node:fs'),zlib=require('node:zlib'),path=require('node:path'),A=require('node:assert/strict');
function nbt(b){
 let p=0; const u=()=>b[p++], i=()=>{const v=b.readInt32BE(p);p+=4;return v}, s=()=>{const n=b.readUInt16BE(p);p+=2;const v=b.toString('utf8',p,p+n);p+=n;return v};
 const array=(count,f)=>Array.from({length:count},f);
 function payload(t){
  let x;switch(t){
   case 1:return b.readInt8(p++);
   case 2:x=b.readInt16BE(p);p+=2;return x;
   case 3:return i();
   case 4:x=b.readBigInt64BE(p);p+=8;return x;
   case 5:x=b.readFloatBE(p);p+=4;return x;
   case 6:x=b.readDoubleBE(p);p+=8;return x;
   case 7:x=i();p+=x;return null;
   case 8:return s();
   case 9:{const t=u(), n=i();return array(n,()=>payload(t))}
   case 10:{const v=Object.create(null);let z;while((z=u())!==0){const k=s();v[k]=payload(z)}return v;}
   case 11:return array(i(),i);
   case 12:return array(i(),()=>payload(4));
   default:throw Error('NBT unsupported '+t+' at '+p);
  }
 }
 const t=u();s();return payload(t);
}
const root=__dirname,div=(n,d)=>Math.floor(n/d),mod=(n,d)=>((n%d)+d)%d;
for(const stage of ['final']){
 const world=path.join(root,stage,'Frost1211');
 const level=nbt(zlib.gunzipSync(fs.readFileSync(path.join(world,'level.dat')))).Data;
 A.equal(level.Version.Name,'1.21.1');A.equal(level.BorderSize,1700);A.equal(level.SpawnX,1680);A.equal(level.SpawnZ,-1571);
  const regions=new Map,seen=new Set(),tiers={},districts=Array(8).fill(0);let total=0;
 for(const row of fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trimEnd().split(/\r?\n/).slice(1)){
  const [xs,ys,zs,t]=row.split('\t'),x=+xs,y=+ys,z=+zs, cx=div(x,16),cz=div(z,16);
  const name='r.'+div(cx,32)+'.'+div(cz,32)+'.mca';
  if(!regions.has(name))regions.set(name,fs.readFileSync(path.join(world,'region',name)));
  const b=regions.get(name), header=(mod(cx,32)+mod(cz,32)*32)*4;
  const start=b.readUIntBE(header,3)*4096,len=b.readInt32BE(start);
  A.equal(b[start+4],2,'unexpected chunk compression');
  const data=nbt(zlib.inflateSync(b.subarray(start+5,start+4+len)));
  const section=data.sections.find(v=>v.Y===div(y,16)).block_states;
  const bits=Math.max(4,Math.ceil(Math.log2(section.palette.length))), idx=mod(y,16)*256+mod(z,16)*16+mod(x,16);
  const slots=div(64,bits), val=section.data?Number((section.data[div(idx,slots)]>>BigInt(mod(idx,slots)*bits))&((1n<<BigInt(bits))-1n)):0;
  A.equal(section.palette[val].Name,'luckygroundwork:'+({NORMAL:'lucky_block',FAVORABLE:'aurora_block',VOLATILE:'eclipse_block'}[t]),row);
  A.ok(!seen.has([x,y,z].join()));seen.add([x,y,z].join());A.ok(Math.abs(x-1680)<850&&Math.abs(z+1576)<850);
  const fields=row.split('\t');districts[+fields[6]]++;tiers[t]=(tiers[t]||0)+1; A.ok(+fields[5]>=1);
  total++;
 }
 A.deepEqual(districts,Array(8).fill(36));A.equal(Object.keys(tiers).length,3);console.log(districts,tiers);A.equal(total,288);console.log(stage+': 288 saved physical blocks, border 1700, valid spawn / 1.21.1');
}
