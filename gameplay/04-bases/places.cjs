const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const readline = require('node:readline');
const { spawn } = require('node:child_process');
const { setTimeout: sleep } = require('node:timers/promises');
const { guest,waitFor,reservePort } = require('./tree.cjs');
const [cwd,java,paper,cx,cz,,mode] = process.argv.slice(2);
const count = mode==='scale-3' ? 3 : 15;
const compact = new Set(['fox-1','fox-2','berry-3','berry-1']);
const label = count===3 ? 'Короткий' : 'Полный';
const duration = count===3 ? 210 : 270;
const numberOfPoints = count===3 ? 4 : 15;

function points(name) {
    return Object.fromEntries(fs.readFileSync(path.join(cwd,name),'utf8').trim().split(/\r?\n/).slice(1).map(row => {
        const [id,x,y,z] = row.split('\t');
        return [id,{x:+x,y:+y,z:+z}];
    }));
}
function near(position,at) { return position && Math.hypot(position.x-at.x,position.y-at.y,position.z-at.z)<=3; }
function tooltip(player,slot) { return JSON.stringify(player.shop.items[slot] ?? {}); }
function clock(player) { return +(player.bars.at(-1)?.match(/До финала: (\d+)/)?.[1] ?? -1); }

async function main() {
    const fixture=path.resolve(cwd);
    assert.equal(path.dirname(fixture),path.resolve(__dirname,'..','..','build'));
    assert.match(path.basename(fixture),/^map-lobby-/);
    const port=await reservePort();
    const server=spawn(java,['-Xms256m','-Xmx2g','-Dfile.encoding=UTF-8','-jar',paper,'--port',port,'nogui'],{cwd});
    const exited=new Promise((resolve,reject) => { server.on('error',reject); server.on('close',resolve); });
    const timer=setTimeout(() => server.kill(),230000);
    const lines=[], players=[];
    for (const stream of [server.stdout,server.stderr]) readline.createInterface({input:stream}).on('line',line => {
        lines.push(line); if(line.includes('METRIC')) console.log(line);
        if (/MAP |Done \(|ERROR|Фестиваль запущен|Отсчёт запущен|Фестиваль продолжен|Событие запущено/.test(line)) console.log(line);
    });
    const send = text => server.stdin.write(text+'\n','utf8');
    async function command(text,reply) {
        const at=lines.length;
        send(text);
        await waitFor(() => lines.slice(at).some(line => line.includes(reply)),reply,15000);
    }
    async function move(player,at,dx=0,dz=0) {
        const old=player.teleports();
        send('tp '+player.username+' '+(at.x+dx)+' '+at.y+' '+(at.z+dz));
        await waitFor(() => player.teleports()>old,player.username+' at fixture position',15000);
    }
    async function signUp(player,npc,i) {
        await move(player,npc,i%5-2,Math.floor(i/5)-1);
        await player.use(npc);
        await waitFor(() => player.shop.items[13]?.itemCount,player.username+' steward menu');
        player.click(13);
        await waitFor(() => tooltip(player,13).includes('Готов ✓'),player.username+' ready through GUI');
    }
    async function merchant(player,at) {
        await move(player,at,0,2);
        await player.use(at);
        await waitFor(() => player.shop.title.includes('Зимняя лавка') && player.shop.items[8]?.itemCount,player.username+' profile in shop');
        assert(tooltip(player,8).includes(label+' · точек: '+numberOfPoints+' · '+duration+' с'));
    }

    try {
        await waitFor(() => lines.some(line => line.includes('Done (')),'Paper boot',65000);
        await command('villagebuilder lobby '+cx+' '+cz,'MAP DONE lobby');
        const {npc,return:plaza,view}=points('lobby-points.tsv');
        const map=points('market-points.tsv'), trader=map['pilot.merchant'], sites=points('event-points.tsv');
        const book={x:1603.5,y:70,z:-1576.5}, fox={x:1526.5,y:86,z:-1575.5};
        const bread={x:1723.5,y:75,z:-1575.5}, pine={x:1806.5,y:89,z:-1678.5};
        const star={x:1678.5,y:72,z:-1596.5};
        const connect=name=>{const p=guest(port,name);players.push(p);return p;};
        let a=connect('FoxScout'),b=connect('BreadRunner');
        await waitFor(()=>a.ready() && b.ready(),'two guests',25000);
        assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'ops.json'),'utf8')),[]);
        async function choose(p,slot){
            const last=p.shop.opens;await move(p,npc,1,1);
            await p.use(npc);
            await waitFor(()=>p.shop.opens>last && p.shop.id!==null && tooltip(p,10).includes('Разведчик') && tooltip(p,16).includes('Курьер'),'both contracts');
            for(const i of [10,16])assert(tooltip(p,i).includes('+1 очко'));
            p.click(slot);p.click(slot);
            await waitFor(()=>tooltip(p,slot).includes('Выбрано'),'selected');
            await sleep(350);
            p.click(13);
            await waitFor(()=>tooltip(p,13).includes('Готов ✓'),'ready');
        }
        async function hit(p,at,msg){
            const offset=p.messages.length;
            await move(p,at,0,2);
            const id=await p.use(at,0,2);
            await waitFor(()=>p.has(msg,offset),msg);
            return id;
        }
        function stale(p,target){
            p.client.write('use_entity',{target,mouse:0,hand:0,sneaking:false});
        }
        async function reconnect(p){
            const at=lines.length;
            p.client.end('rejoin');
            await waitFor(()=>lines.slice(at).some(l=>l.includes(p.username+' left the game')),'left');
            const q=connect(p.username);
            await waitFor(()=>q.ready(),'back',15000);
            return q;
        }
        const locations=fs.readFileSync(path.join(__dirname,'bases.tsv'),'utf8').trim().split(/\r?\n/).map(line=>{
            const [id,,world,x,y,z]=line.split('\t');return {x:+x,y:+y,z:+z};
        });
        assert.equal(locations.length,15);
        const crowd=[a,b];
        for(let i=2;i<15;i++){crowd.push(connect('Winter'+i));await sleep(300);}
        await waitFor(()=>crowd.every(p=>p.ready()),'15 guests',35000);
        for(const [i,p] of crowd.entries()){
            await move(p,npc,i%5-2,Math.floor(i/5)-1);await p.use(npc);
            await waitFor(()=>tooltip(p,12).includes('Моя база'),'steward door');
            await sleep(300);p.click(12);await sleep(400);if(!tooltip(p,14).includes('Колокольный'))console.log('debug',p.shop.title,tooltip(p,14),p.messages.slice(-2));await waitFor(()=>tooltip(p,14).includes('Колокольный край 3'),'base menu');
            p.click(i);await waitFor(()=>p.has('База выбрана'),'reserved '+i);
            p.dismiss();
        }
        console.log('PASS 15 guests, 15 different reservations');
        await command('ny event start 300','Фестиваль запущен.');
        for(const [i,p] of crowd.entries()){
            await hit(p,locations[i],'Тайник базы: +2');
            console.log('PASS place',i+1,p.username);
        }
        await waitFor(()=>crowd.every(p=>p.wallet()===2),'15 unique payouts');
        await command('ny event end','Фестиваль завершён.');
        console.log('PASS all 15 markers and wallets');
    } finally {
        for (const player of players) player.client.end('test complete');
        if (server.exitCode===null && !server.killed) send('stop');
        try { assert.equal(await exited,0,'Clean shutdown'); } finally { clearTimeout(timer); }
        console.log(cwd);
    }
}

main().catch(error => { console.error(error); process.exitCode=1; });







