const fs=require('node:fs');
const path=require('node:path');
const zlib=require('node:zlib');
const assert=require('node:assert/strict');
const [world,deps,output]=process.argv.slice(2);
const nbt=require(path.join(deps,'prismarine-nbt'));
const files=new Map(), chunks=new Map(), surfaces=new Map();
const deltas=[[1,0],[-1,0],[0,1],[0,-1]];
const origin=[1680,-1576];
const id=(x,z)=>((z-origin[1]+900)*1801)+(x-origin[0]+900);

function packed(a,index,bits){
    const per=Math.floor(64/bits),word=a[Math.floor(index/per)];
    const value=typeof word==='bigint'?word:(BigInt(word[0])<<32n)|BigInt(word[1]>>>0);
    return Number(value>>BigInt(index%per*bits)&((1n<<BigInt(bits))-1n));
}
function chunkAt(x,z){
    const key=id(x,z);
    if(chunks.has(key))return chunks.get(key);
    const file=path.join(world,'region','r.'+(x>>5)+'.'+(z>>5)+'.mca');
    if(!files.has(file))files.set(file,fs.existsSync(file)?fs.readFileSync(file):null);
    const region=files.get(file),entry=((x&31)+(z&31)*32)*4;
    const sector=region?.readUIntBE(entry,3);
    if(!sector){chunks.set(key,null);return null;}
    const off=sector*4096,payload=region.subarray(off+5,off+4+region.readUInt32BE(off));
    const raw=region[off+4]===2?zlib.inflateSync(payload):region[off+4]===1?zlib.gunzipSync(payload):payload;
    const c=nbt.simplify(nbt.parseUncompressed(raw,'big'));
    c.sectionsByY=new Map(c.sections.map(s=>[s.Y,s.block_states]));
    chunks.set(key,c);
    return c;
}
function block(c,x,y,z){
    const s=c?.sectionsByY.get(y>>4);
    if(!s)return 'air';
    const i=s.palette.length===1?0:packed(s.data,(x&15)+(z&15)*16+(y&15)*256,Math.max(4,Math.ceil(Math.log2(s.palette.length))));
    return s.palette[i].Name.replace('minecraft:','');
}
const air=new Set(['air','cave_air','void_air']);
const floor=new Set(('grass_block dirt podzol snow_block stone andesite granite diorite sand gravel coarse_dirt ice packed_ice '
    +'cyan_wool orange_wool polished_andesite spruce_planks stone_bricks').split(' '));
function at(x,z){
    const key=id(x,z);
    if(surfaces.has(key))return surfaces.get(key);
    const c=chunkAt(x>>4,z>>4),heights=c?.Heightmaps?.MOTION_BLOCKING_NO_LEAVES;
    let result=null;
    if(heights){
        let y=packed(heights,(x&15)+(z&15)*16,9)+16*c.yPos;
        if(block(c,x,y-1,z)==='snow')y--;
        const feet=block(c,x,y,z);
        if(floor.has(block(c,x,y-1,z)) && (air.has(feet)||feet==='snow') && air.has(block(c,x,y+1,z)))
            result={x,y,z,c};
    }
    surfaces.set(key,result);
    return result;
}
function safeStep(a,b){
    if(!a||!b||Math.abs(a.y-b.y)>1)return false;
    const lower=a.y<=b.y?a:b;
    return a.y===b.y || air.has(block(lower.c,lower.x,lower.y+2,lower.z));
}
function parseSites(){
    return fs.readFileSync(path.join(world,'lucky-sites.tsv'),'utf8').trim().split(/\r?\n/).slice(1).map(row=>{
        const [x,y,z,tier,biome,approaches,district,walkable]=row.split('\t');
        return {x:+x,y:+y,z:+z,tier,biome,approaches:+approaches,district:+district,walkable:+walkable,c:chunkAt(+x>>4,+z>>4)};
    });
}
function flood(seeds,limit,override){
    const road=new Map(), queue=[];
    for(const a of seeds.filter(Boolean)){road.set(id(a.x,a.z),{a,prev:null});queue.push(a);}
    for(let i=0;i<queue.length;i++){
        const a=queue[i];
        for(const [dx,dz] of deltas){
            const x=a.x+dx,z=a.z+dz,key=id(x,z);
            if(!limit(x,z)||road.has(key))continue;
            const b=override?.(x,z)??at(x,z);
            if(!safeStep(a,b))continue;
            road.set(key,{a:b,prev:id(a.x,a.z)});
            queue.push(b);
        }
    }
    return road;
}
const sites=parseSites();
assert(sites.length>=250&&sites.length<=350);
let independent=0;
const unique=new Set();
for(const site of sites){
    const {x,y,z,c}=site;
    assert(!unique.has(id(x,z)) && Math.abs(x-origin[0])<850 && Math.abs(z-origin[1])<850);
    unique.add(id(x,z));
    assert.equal(block(c,x,y,z),'lucky:lucky_block');
    const tile=c.block_entities?.find(entry=>entry.x===x && entry.y===y && entry.z===z && entry.id==='lucky:lucky_block');
    assert(tile,'saved native block entity');
    assert.equal(tile.components?.['lucky:luck']??0,{NORMAL:0,FAVORABLE:24,VOLATILE:-18}[site.tier]);
    const sides=deltas.map(([dx,dz])=>[at(x+dx,z+dz),at(x+2*dx,z+2*dz)]);
    const directions=sides.filter(([near,far])=>safeStep(site,near)&&safeStep(near,far));
    assert(directions.length>=2,'two approaches at '+site.district);
    // The target tile itself is occupied after generation. Prove a corridor to an adjacent tile without crossing it.
    const road=flood(directions.map(([near])=>near),(xx,zz)=>(xx>>4)===(x>>4)&&(zz>>4)===(z>>4)&&!(xx===x&&zz===z));
    assert(road.size>=35,'walkable cells around site '+site.district);
    independent++;
}
console.log('PASS archive NBT: '+independent+' unique native blocks inside 1700; each has two approaches and >=35 connected neighboring walkable cells');
const nav=fs.createWriteStream(output,{encoding:'utf8'});
nav.write('route\tstep\tx\ty\tz\n');
for(let q=0;q<4;q++){
    const dx=q%2===0?-1:1,dz=q<2?-1:1;
    const raw=[at(origin[0]+16*dx,origin[1]),at(origin[0],origin[1]+16*dz)].filter(Boolean);
    assert(raw.length>0,'shelter exits');
    const reach=flood(raw,(x,z)=>Math.abs(x-origin[0])<=230&&Math.abs(z-origin[1])<=230);
    const down=[];
    for(const site of sites.filter(s=>s.district===q)){
        for(const [sx,sz] of deltas){
            const walk=reach.get(id(site.x+sx,site.z+sz));
            if(walk&&safeStep(walk.a,site))down.push(walk);
        }
    }
    assert(down.length,'walk from shelter to district '+q);
    const chain=walk=>{
        const steps=[];
        for(let point=walk;point;point=reach.get(point.prev))steps.push(point.a);
        return steps.reverse();
    };
    const route=down.map(chain).sort((a,b)=>a.length-b.length)[0];
    route.forEach(({x,y,z},step)=>nav.write(q+'\t'+step+'\t'+x+'\t'+y+'\t'+z+'\n'));
    console.log('PASS shelter exit to district '+q+': '+route.length+' walkable tiles');
}
nav.end();
