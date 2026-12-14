// Read-only audit of stage 12. No server, npm packages or individual site coordinates in the output.
const {readFileSync}=require('node:fs');
const {join}=require('node:path');
const assert=require('node:assert/strict');

const file=process.argv[2] || join(__dirname,'../frost/12-lucky-integrated/lucky-sites.tsv');
const [header,...rows]=readFileSync(file,'utf8').trim().split(/\r?\n/);
assert.equal(header,'x\tfeet-y\tz\ttier\tbiome\tapproaches\tdistrict\twalkable');
assert.equal(rows.length,288,'Expected the original 288 sites');
const seen=new Set();
const sectors=Array.from({length:8},()=>[]);
for(const [i,row] of rows.entries()){
    const fields=row.split('\t');
    assert(fields.length===8 && [0,1,2,5].every(n=>/^-?\d+$/.test(fields[n])), 'Invalid line '+(i+2));
    const [x,y,z,,,approaches]=fields.map(Number);
    const key=[x,y,z].join(',');
    assert(!seen.has(key),'Duplicate site on line '+(i+2));
    seen.add(key);
    // Compare block centres with the shared player spawn (1680.5, -1570.5), not the shop.
    const dx=x+0.5-1680.5, dz=z+0.5+1570.5;
    const sector=(Math.round(Math.atan2(dx,-dz)*4/Math.PI)+8)%8;
    sectors[sector].push({distance:Math.hypot(dx,dz),approaches});
}
const labels=['N','NE','E','SE','S','SW','W','NW'];
console.log('dir | first | third | within 200 | within 300 | >=3 approaches within 300 | total');
for(const [index,sites] of sectors.entries()){
    sites.sort((a,b)=>a.distance-b.distance);
    const within=r=>sites.filter(p=>p.distance<=r);
    const distance=i=>sites[i]?.distance.toFixed(1)??'-';
    console.log([labels[index],distance(0),distance(2),within(200).length,within(300).length,
        within(300).filter(p=>p.approaches>=3).length,sites.length].join(' | '));
}
