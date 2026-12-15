'use strict';
const fs=require('node:fs'),path=require('node:path'),A=require('node:assert/strict');
const [clean,prepared,limit]=process.argv.slice(2);
A(clean&&prepared&&path.resolve(clean)!==path.resolve(prepared),'separate clean base required');
const cutoff=Number(limit);A(Number.isInteger(cutoff)&&cutoff>0,'pre-play cutoff required');
const W=830,N=-2426,E=2530,S=-726, sector=4096;
function overlaps(x,z){return x*16<E&&(x+1)*16>W&&z*16<S&&(z+1)*16>N;}
function load(dir,name){const f=path.join(dir,name);return fs.existsSync(f)?fs.readFileSync(f):null;}
function entry(b,i){
 if(!b)return null;
 const off=b.readUIntBE(i*4,3),n=b[i*4+3];
 if(!off||!n)return null;
 A(off>=2&&off*sector+5<=b.length,'invalid region start');
 const start=off*sector; A(!(b[start+4]&128),'external chunks need separate review');
 const len=b.readUInt32BE(start);A(len>0&&len+4<=n*sector&&start+4+len<=b.length,'invalid region payload'); const bytes=Buffer.alloc(n*sector);b.copy(bytes,0,start,start+4+len);return {bytes,n,time:b.readUInt32BE(sector+i*4)};
}
const base=path.join(clean,'region'),outer=path.join(prepared,'region');
const re=/^r\.(-?\d+)\.(-?\d+)\.mca$/;
const names=new Set([...fs.readdirSync(base),...fs.readdirSync(outer)].filter(s=>re.test(s)));
const imported=new Set();let kept=0,skipped=0;
for(const name of names){
 const [,rx,rz]=name.match(re).map(Number);
 const a=load(base,name), b=load(outer,name), parts=[Buffer.alloc(sector*2)];
 let off=2, changed=false;
 for(let i=0;i<1024;i++){
    const x=rx*32+(i%32),z=rz*32+(i>>5);
    let src=null;
    if(!overlaps(x,z)){
      const e=entry(b,i);
      if(e&&e.time>0&&e.time<cutoff){src=e;imported.add(x+','+z);changed=true;}
      else if(e)skipped++;
    }
    if(!src){src=entry(a,i);if(src&&overlaps(x,z))kept++;}
    if(!src)continue;
    parts[0].writeUIntBE(off,i*4,3);parts[0][i*4+3]=src.n;parts[0].writeUInt32BE(src.time,sector+i*4);
    off+=src.n;parts.push(src.bytes);
 }
 if(changed)fs.writeFileSync(path.join(base,name),Buffer.concat(parts));
}
const index='frost-outer-lucky.tsv';
const rows=fs.readFileSync(path.join(prepared,index),'utf8').trimEnd().split(/\r?\n/);A.equal(rows.length,2727);
const safe=rows.filter(l=>{const [,x,,z]=l.split('\t').map(Number);return imported.has((x>>4)+','+(z>>4));});
fs.writeFileSync(path.join(clean,index),safe.join('\n')+'\n');
console.log(JSON.stringify({retainedCleanCoreChunks:kept,importedOuterChunks:imported.size,excludedLateChunks:skipped,savedOuterSites:safe.length,needsRegeneration:2727-safe.length}));