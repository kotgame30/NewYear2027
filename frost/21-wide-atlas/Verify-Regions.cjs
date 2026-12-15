const fs=require('node:fs'),path=require('node:path'),zlib=require('node:zlib'),assert=require('node:assert/strict');
const nbt=require('./nbt.cjs');
const r=process.argv[2];
const src=process.argv[3];
function lines(file){return fs.readFileSync(file,'utf8').trimEnd().split(/\r?\n/);}
function world(w){return nbt(zlib.gunzipSync(fs.readFileSync(path.join(w,'level.dat')))).Data;}
const start=world(src), now=world(r);
assert.equal(now.BorderSize,5500);assert.equal(now.BorderCenterX,start.BorderCenterX);assert.equal(now.BorderCenterZ,start.BorderCenterZ);
for(const field of ['SpawnX','SpawnY','SpawnZ']) assert.equal(now[field],start[field],field);
const manifest=lines(path.join(r,'lucky-sites.tsv'));
assert.equal(manifest.length,289);
assert.deepEqual(manifest,lines(path.join(src,'lucky-sites.tsv')));
const fresh=lines(path.join(r,'frost-outer-lucky.tsv')), keys=new Set, cols=new Set;
const limit=process.argv.includes('--all')?2727:fresh.length;
assert.equal(fresh.length,limit);
function blocks(w){
 let current, region;
 return function(x,y,z){
  const div=(n,v)=>Math.floor(n/v), mod=(n,v)=>((n%v)+v)%v;
  const cx=div(x,16),cz=div(z,16), file='r.'+div(cx,32)+'.'+div(cz,32)+'.mca';
  if(file!==current){region=fs.readFileSync(path.join(w,'region',file));current=file;}
  const i=(mod(cx,32)+mod(cz,32)*32)*4;
  const offset=region.readUIntBE(i,3)*4096;
  assert.ok(offset>0, 'saved region offset for '+x+','+z);
  const bytes=region.subarray(offset+5,offset+4+region.readInt32BE(offset));
  const chunk=nbt(region[offset+4]===2?zlib.inflateSync(bytes):region[offset+4]===1?zlib.gunzipSync(bytes):bytes);
  const section=chunk.sections.find(v=>v.Y===div(y,16))?.block_states;
  if(!section)return 'minecraft:air';
  const bits=Math.max(4,Math.ceil(Math.log2(section.palette.length))), p=mod(y,16)*256+mod(z,16)*16+mod(x,16), slots=div(64,bits);
  const key=section.data?Number((section.data[div(p,slots)]>>BigInt(mod(p,slots)*bits))&((1n<<BigInt(bits))-1n)):0;
  return section.palette[key].Name;
 };
}
const originalblock=blocks(src), newblock=blocks(r), types={};
let oldIntact=0;
for(const row of manifest.slice(1)){
 const [x,y,z]=row.split('\t').map(Number), old=originalblock(x,y,z);
 assert.equal(newblock(x,y,z),old,'core point changed: '+row);
 if(old.startsWith('luckygroundwork:'))oldIntact++;
}
const parsed=fresh.map(line=>line.split('\t').map(Number)).sort((a,b)=>Math.floor(a[1]/512)-Math.floor(b[1]/512)||Math.floor(a[3]/512)-Math.floor(b[3]/512));
for(const [id,x,y,z] of parsed){
 assert(!keys.has(id)); keys.add(id);
 assert(x>=-1070&&x<4430&&z>=-4326&&z<1174);
 assert(x<830||x>=2530||z< -2426||z>= -726);
 assert.equal(Math.floor((x+1070)/100)+55*Math.floor((z+4326)/100),id);
 assert(!cols.has(x+','+z)); cols.add(x+','+z);
 const got=newblock(x,y,z);
 assert(['lucky_block','aurora_block','eclipse_block'].map(x=>'luckygroundwork:'+x).includes(got),[x,y,z,got].join(','));
 types[got]=(types[got]??0)+1;
}
console.log(JSON.stringify({border:now.BorderSize,center:[now.BorderCenterX,now.BorderCenterZ],spawn:[now.SpawnX,now.SpawnY,now.SpawnZ],coreSitesUnchanged:288,coreBlocksUnbroken:oldIntact,outerBlocksVerified:parsed.length,types}));