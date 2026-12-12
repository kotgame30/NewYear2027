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
        await choose(a,10);await choose(b,16);
        await sleep(350); b.click(17);
        await waitFor(()=>!b.shop.items[17]?.itemCount,"optional contract withdrawn");
        await sleep(350); b.click(16);
        await waitFor(()=>tooltip(b,16).includes("Выбрано") && tooltip(b,13).includes("Готов ✓"),"new choice keeps readiness");
        await command('ny event launch 300','Готовых гостей: 2.');
        await waitFor(()=>a.has('На первой развилке') && b.has('Забери хлеб'),'assigned at gate',20000);
        console.log('PASS lobby previews, duplicate selection, ready, real gate and assignments');
        await move(a,book,0,2);
        await a.use(book,1);
        await sleep(300);
        assert(!a.has('Лисьи следы'));
        await hit(a,book,'Лисьи следы');
        await hit(b,bread,'Хлеб закреплён');
        assert.equal(b.amount('bread'),0);
        const old=await hit(a,pine,'Это не твой этап');
        await command('ny event lobby','Лобби открыто.');
        await move(b,pine,0,2);
        stale(b,old);
        await sleep(500);
        assert(!a.has('контракт выполнен') && !b.has('контракт выполнен'));
        await command('ny event start','Фестиваль продолжен.');
        b=await reconnect(b);
        await waitFor(()=>b.has('Хлеб закреплён'),'private order restored');
        await hit(b,pine,'контракт выполнен');
        await hit(a,fox,'контракт выполнен');
        await waitFor(()=>[a,b].every(p=>p.wallet()===0 && p.bars.at(-1).includes('Очки: 1')),'points separate from coins');
        for(const p of [a,b])assert.equal(p.count('контракт выполнен'),1);
        console.log('PASS offhand, wrong owner, pause/stale, reconnect, double turn-in, 1 point each 0 coins');
        b=await reconnect(b);
        await move(b,npc,1,1);await b.use(npc);
        await waitFor(()=>b.shop.id!==null && tooltip(b,10).includes('уже выполнен'),'locked after reconnect');
        b.click(10);await sleep(350);b.dismiss();
        await command('ny tree','Сцена ёлки запущена');
        for(const [p,at,n] of [[a,{x:1529.5,y:86,z:-1575.5},1],[b,{x:1557.5,y:77,z:-1679.5},2]]){
            await hit(p,at,'Деталь получена');
            await hit(p,star,'Установлено деталей: '+n);
        }
        await waitFor(()=>[a,b].every(p=>p.wallet()===2 && p.bars.at(-1).includes('Очки: 1')),'tree bonus only coins');
        await command('ny event end','Фестиваль завершён.');
        await waitFor(()=>[a,b].every(p=>p.has('Ничья на первом:') && p.has('Фестиваль · очки: 1 · монеты: 2')),'final result');
        console.log('PASS tree shared win, final tie 1 point + 2 coins, second contract blocked');
        await command('ny event reset','Фестиваль сброшен.');
        await choose(a,16);
        await command('ny event launch 300','Готовых гостей: 1.');
        await waitFor(()=>a.has('Забери хлеб') && a.wallet()===0,'solo reboot',20000);
        await hit(a,bread,'Хлеб закреплён');
        await move(a,pine,0,2);
        const target=await waitFor(()=>a.find(pine),'pending delivery');
        const offset=a.messages.length;
        await command('ny event end','Фестиваль завершён.');
        await move(a,pine,0,2);
        stale(a,target.entityId);
        await waitFor(()=>a.has('Фестиваль · очки: 0 · монеты: 0',offset),'no stale payout');
        await command('ny event reset','Фестиваль сброшен.');
        await command('ny event start 300','Фестиваль запущен.');
        await move(a,npc,0,2);await a.use(npc);
        await waitFor(()=>a.shop.id!==null && tooltip(a,16).includes('Выбрать'),'fresh guest');
        a.click(16);
        await waitFor(()=>a.has('Забери хлеб',offset),'active enrollment');
        a.dismiss();
        await hit(a,bread,'Хлеб закреплён');
        await hit(a,pine,'контракт выполнен');
        await command('ny event end','Фестиваль завершён.');
        await waitFor(()=>a.has('Первое место: FoxScout',offset),'solo win');
        console.log('PASS reset, solo assignment, end mid-contract, clean repeat from active menu and solo winner');
    } finally {
        for (const player of players) player.client.end('test complete');
        if (server.exitCode===null && !server.killed) send('stop');
        try { assert.equal(await exited,0,'Clean shutdown'); } finally { clearTimeout(timer); }
        console.log(cwd);
    }
}

main().catch(error => { console.error(error); process.exitCode=1; });




