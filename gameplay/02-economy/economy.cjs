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
        async function shop(p){
            const last=p.shop.opens;
            await move(p,trader,0,2); await p.use(trader);
            await waitFor(()=>p.shop.opens>last && p.balance()!==null,'live shop');
        }
        async function buy(p,slot,reply){
            const at=p.messages.length;
            await sleep(400);
            p.click(slot);p.click(slot);
            await waitFor(()=>p.has(reply,at),reply);
            await sleep(120);
        }
        const compass=p=>p.hints.filter(s=>s.includes('Компас ·'));
        const fire=p=>p.particles.filter(v=>v.x===1692.5 && v.y===72.3 && v.z===-1569.5).length;
        await shop(a);
        assert(tooltip(a,21).includes('Цена: 2 монеты') && tooltip(a,15).includes('Цена: 1 монета'));
        await buy(a,21,'Не хватает монет');
        await buy(a,15,'Чай доступен только');
        assert.equal(a.balance(),0); a.dismiss();
        await hit(a,map['berry-3'],'талон на одну подсказку');
        await shop(a);
        assert(tooltip(a,21).includes('Цена: 1 талон'));
        await buy(a,21,'Списан талон');
        await buy(a,21,'Компас уже работает');
        assert.equal(a.balance(),0);
        assert(tooltip(a,22).includes('Талоны на подсказки: 0'));
        a.dismiss();
        await waitFor(()=>compass(a).some(t=>t.includes('Книга следов')),'scout bearing');
        await hit(b,map['fox-1'],'ЛАКИ 3.1:');
        await shop(b); const coins=b.balance();
        assert(coins>=2 && coins<=3);
        await buy(b,21,'только разведчику');
        assert.equal(b.balance(),coins);assert.equal(compass(b).length,0);
        console.log('PASS voucher, repeated click, no funds, outside blizzard, courier refused; only scout gets compass');
        await command('ny event scenario blizzard 24','Событие запущено: Метель');
        await waitFor(()=>tooltip(b,15).includes('Купить · иди'),'tea enabled');
        await buy(b,15,'Чай выпит');
        await buy(b,15,'Чай уже выпит');
        assert.equal(b.balance(),coins-1);b.dismiss();
        await waitFor(()=>fire(b)>0,'private warm path');
        assert.equal(fire(a),0);
        await command('ny event lobby','Лобби открыто.');
        await sleep(500);
        const shots=compass(a).length;
        await move(b,trader,0,2);
        const frozen=fire(b);
        await sleep(1800);
        assert.equal(compass(a).length,shots);assert.equal(fire(b),frozen);
        await command('ny event start','Фестиваль продолжен.');
        a=await reconnect(a); b=await reconnect(b);
        await shop(b);
        await waitFor(()=>fire(b)>0 && compass(a).length>0,'both personal guides resume');
        await buy(b,15,'Чай уже выпит');
        assert.equal(b.balance(),coins-1);b.dismiss();
        await hit(a,book,'Лисьи следы');
        await waitFor(()=>compass(a).some(s=>s.includes('Знак лисы')),'changed compass target');
        await hit(a,fox,'контракт выполнен');
        await sleep(500);const completed=compass(a).length;
        await sleep(1800);assert.equal(compass(a).length,completed);
        await waitFor(()=>b.has('Метель · время вышло'),'blizzard expiry',28000);
        const ended=fire(b);await sleep(1800);assert.equal(fire(b),ended);
        assert(b.bars.at(-1).includes('Очки: 0'));
        console.log('PASS tea buyer only, one debit, pause/relogin, no heat after expiry, compass retarget and stop after completion');
        await command('ny event reset','Фестиваль сброшен.');
        await command('ny event start 300','Фестиваль запущен.');
        await move(a,npc,1,1);await a.use(npc);
        await waitFor(()=>a.shop.id!==null && tooltip(a,10).includes('Выбрать'),'fresh menu');a.click(10);
        await waitFor(()=>a.has('На первой развилке'),'scout again');
        a.dismiss();
        await hit(a,map['berry-1'],'ЛАКИ 1.1:');
        await shop(a);
        const budget=a.balance();assert(budget>=3 && budget<=4);
        await buy(a,21,'Компас включён');await buy(a,21,'Компас уже работает');
        assert.equal(a.balance(),budget-2);
        await command('ny event scenario blizzard 22','Событие запущено: Метель');
        await waitFor(()=>tooltip(a,15).includes('Купить · иди'),'fresh tea');
        await buy(a,15,'Чай выпит');assert.equal(a.balance(),budget-3);
        a.dismiss();
        await waitFor(()=>fire(a)>0,'fresh trail');
        await hit(a,{x:1628.5,y:66,z:-1607.5},'Снежный схрон: +3 монеты');
        await move(a,trader,0,2);
        await sleep(400);const taken=fire(a);
        await sleep(1700);assert.equal(fire(a),taken);
        await command('ny event reset','Фестиваль сброшен.');
        await sleep(400);const reset=compass(a).length;
        await sleep(1500);assert.equal(compass(a).length,reset);
        console.log('PASS 2-coin compass, fresh tea, trail ends on cache claim, no guidance after reset');
    } finally {
        for (const player of players) player.client.end('test complete');
        if (server.exitCode===null && !server.killed) send('stop');
        try { assert.equal(await exited,0,'Clean shutdown'); } finally { clearTimeout(timer); }
        console.log(cwd);
    }
}

main().catch(error => { console.error(error); process.exitCode=1; });





