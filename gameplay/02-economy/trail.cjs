const fs=require('fs');
function rows(name,accept){
 return fs.readFileSync(name,'utf8').trim().split(/\r?\n/).slice(1).map(l=>l.split('\t')).filter(r=>accept.includes(r[0])).map(r=>r.slice(1).map(Number));
}
const start=rows('pilot-route.tsv',['festival.pilot.merchant']).reverse();
const finish=rows('../../visual/05-release/logs/quest-route.tsv',['fork','cache']);
const match=start.findIndex(p=>finish.some(q=>String(q)===String(p)));
if(match<0)throw Error('No crossing');
const trail=start.slice(0,match).concat(finish.slice(finish.findIndex(q=>String(q)===String(start[match]))));
for(let i=1;i<trail.length;i++){
 const [x,y,z]=trail[i], [u,v,w]=trail[i-1];
 if(Math.abs(x-u)+Math.abs(z-w)!==1||Math.abs(y-v)>1||Math.hypot(x-1803.5,z+1463.5)<=43)throw Error('Step '+i);
}
console.log(trail.length,trail[0],trail.at(-1));
fs.writeFileSync('ny/TeaTrail.java','package ny;\nfinal class TeaTrail {\n    static final double[][] PATH={\n'+trail.filter((_,i)=>i%3===0||i===trail.length-1).map(p=>'        {'+p+'}').join(',\n')+'\n    };\n}\n');
