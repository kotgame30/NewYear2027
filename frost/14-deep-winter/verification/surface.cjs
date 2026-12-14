const fs=require('fs'),nbt=require('./nbt.cjs'),z=require('zlib'),assert=require('assert/strict');
const root='final/Frost1211/region/';
const allowed=new Set(['minecraft:frozen_river','minecraft:frozen_ocean','minecraft:snowy_plains','minecraft:snowy_taiga','windswept:snowy_chestnut_forest','windswept:snowy_pine_barrens']);
let full=0,columns=0,snow=0,ice=0;const counts={};
function val(d,i,bits){const n=Math.floor(64/bits);return d?Number(d[Math.floor(i/n)]>>BigInt(i%n*bits)&((1n<<BigInt(bits))-1n)):0}
for(const name of fs.readdirSync(root).filter(n=>n.endsWith('.mca'))){
 const b=fs.readFileSync(root+name);
 for(let i=0;i<4096;i+=4){
  const pos=b.readUIntBE(i,3)*4096;if(!pos)continue;
  const c=nbt(z.inflateSync(b.subarray(pos+5,pos+4+b.readUInt32BE(pos))));
  if(c.Status!=='minecraft:full')continue;
  full++;
  const sections=new Map(c.sections.map(s=>[s.Y,s]));
  for(let k=0;k<256;k++){
   const y=val(c.Heightmaps.WORLD_SURFACE,k,9)-65;
   const s=sections.get(y>>4),p=s.biomes;
   const id=p.palette[val(p.data,(y&12)*4+((k>>4)&12)+((k&15)>>2),Math.ceil(Math.log2(p.palette.length)))];
   assert(allowed.has(id),id);counts[id]=(counts[id]||0)+1;columns++;
   const t=s.block_states,block=t.palette[val(t.data,(y&15)*256+k,Math.max(4,Math.ceil(Math.log2(t.palette.length))))].Name;
   if(block==='minecraft:snow'||block==='minecraft:snow_block')snow++;
   if(block==='minecraft:ice'||block==='minecraft:packed_ice')ice++;
  }
 }
}
console.log({full,columns,snow,ice,counts});assert(snow&&ice&&Object.keys(counts).length===6);
