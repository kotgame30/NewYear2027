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
        const manual=mode==='manual', total=manual?30:120;
        const bar=(p,s)=>p.bars.at(-1)?.includes(s);
        const pause=async()=>{
            await command('ny event lobby','Лобби открыто.');
            await waitFor(()=>bar(b,'Лобби'),'pause');
            const left=clock(b);assert(left>0);
            await sleep(2300);assert.equal(clock(b),left);
            console.log('pause frozen',left);
        };
        const resume=async()=>{await command('ny event start 999','Фестиваль продолжен.');await waitFor(()=>!bar(b,'Лобби'),'resume');};
        await choose(a,10);await choose(b,16);
        await command('ny event launch '+total,'Готовых гостей: 2.');
        await waitFor(()=>bar(b,'Разведка') && clock(b)>0,'phase 1',25000);
        assert(clock(b)>=total-2);
        if(manual){
            await command('ny event raid 25','время на предупреждение');
            await command('ny event scenario blizzard 24','Событие запущено: Метель');
            await command('ny event raid 5','свободная зона');
            await waitFor(()=>bar(b,'Середина') && bar(b,'Метель'),'manual middle',16000);
            await waitFor(()=>bar(b,'К ёлке') && bar(b,'Метель'),'manual final',18000);
            assert.equal(b.count('разгружают свежий хлеб'),0);
            console.log('PASS 30s match, manual storm survives both boundaries, no automatic overlap');
            await command('ny event end','Фестиваль завершён.');
            await command('ny event reset','Фестиваль сброшен.');
            await command('ny event start 300','Фестиваль запущен.');
            await move(b,trader,0,2);await b.use(trader);
            await waitFor(()=>clock(b)>290,'repeat');
            await command('ny event raid 5','Рейд запланирован.');
            await command('ny tree','Сцена недоступна');
            await command('ny event scenario blizzard 10','Событие недоступно');
            await pause();await resume();
            await waitFor(()=>bar(b,'Рейд ·'),'raid live',16000);
            await pause();await resume();
            await command('ny tree','Сцена недоступна');
            await command('ny event raid off','Рейд закрыт.');
            await command('ny tree','Сцена ёлки запущена');
            await command('ny event raid 5','свободная зона');
            await command('ny event scenario blizzard 10','Событие недоступно');
            await command('ny event end','Фестиваль завершён.');
            console.log('PASS raid warning, raid pause/resume, tree mutual exclusion, manual end');
            return;
        }
        await move(a,trader,0,2);await a.use(trader);
        await waitFor(()=>tooltip(a,8).includes('Разведка'),'shop phase');a.dismiss();
        await waitFor(()=>clock(b)===82,'before boundary',50000);
        await pause();assert(clock(b)>80);await resume();
        await waitFor(()=>bar(b,'Середина') && bar(b,'Караван'),'middle');
        assert.equal(clock(b),80);
        await sleep(1500);await pause();
        const frozen=clock(b);
        a=await reconnect(a);
        await waitFor(()=>clock(a)===frozen && bar(a,'Караван'),'rejoin');
        await resume();
        await waitFor(()=>bar(b,'К ёлке'),'return',65000);
        assert.equal(clock(b),30);assert(!bar(b,'Караван'));
        assert.equal(b.count('разгружают свежий хлеб'),1);
        console.log('PASS launch 120, shop, 82 pause, 80 caravan once, reconnect, 30 return');
        await waitFor(()=>lines.some(l=>l.includes('Фестиваль завершён. Участников: 2')),'natural finish',40000);
        await command('ny event reset','Фестиваль сброшен.');
        await command('ny event start 30','Фестиваль запущен.');
        await move(b,trader,0,2);await b.use(trader);
        await waitFor(()=>bar(b,'Разведка'),'fresh start');
        await waitFor(()=>bar(b,'Караван') && bar(b,'12 с'),'short event',16000);
        await waitFor(()=>bar(b,'К ёлке') && clock(b)===8,'short final',18000);
        await waitFor(()=>lines.filter(l=>l.includes('Фестиваль завершён. Участников:')).length===2,'second finish',15000);
        console.log('PASS natural finish twice, reset and short 30s match with 12s caravan');
    } finally {
        for (const player of players) player.client.end('test complete');
        if (server.exitCode===null && !server.killed) send('stop');
        try { assert.equal(await exited,0,'Clean shutdown'); } finally { clearTimeout(timer); }
        console.log(cwd);
    }
}

main().catch(error => { console.error(error); process.exitCode=1; });





