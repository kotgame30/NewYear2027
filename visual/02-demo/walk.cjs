const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const readline = require('node:readline');
const { spawn } = require('node:child_process');
const { setTimeout: sleep } = require('node:timers/promises');
const { guest, waitFor, reservePort } = require('../../src/test/market-smoke.cjs');

const [cwd, java, paper, cx, cz] = process.argv.slice(2);
const READY = 13;

function points(name) {
    return Object.fromEntries(fs.readFileSync(path.join(cwd,name),'utf8').trim().split(/\r?\n/).slice(1).map(row => {
        const [id,x,y,z] = row.split('\t');
        return [id,{x:+x,y:+y,z:+z}];
    }));
}

function near(at, center, range = 3) {
    return at && Math.hypot(at.x-center.x,at.y-center.y,at.z-center.z)<=range;
}

async function main() {
    const fixture = path.resolve(cwd);
    assert.equal(path.dirname(fixture),path.resolve(__dirname,'..','..','build'));
    assert.match(path.basename(fixture),/^map-lobby-/);
    const port = await reservePort();
    const server = spawn(java,['-Xms256m','-Xmx2g','-Dfile.encoding=UTF-8','-jar',paper,'--port',port,'nogui'],{cwd});
    const exit = new Promise((resolve,reject) => {
        server.on('error',reject); server.on('close',resolve);
    });
    const deadline = setTimeout(() => server.kill(),220000);
    const lines = [];
    for (const stream of [server.stdout,server.stderr]) {
        readline.createInterface({input:stream}).on('line',line => {
            lines.push(line);
            if (/MAP |Done \(|ERROR|Отсчёт запущен|Старт отменён|Сцена фестивальных ворот|Фестиваль продолжен/.test(line)) console.log(line);
        });
    }
    let alpha, beta;
    const seen = (text,since=0) => lines.slice(since).some(line => line.includes(text));
    const command = text => server.stdin.write(text+'\n','utf8');
    async function control(text,reply) {
        const since = lines.length;
        command(text);
        await waitFor(() => seen(reply,since),reply);
    }
    async function stage(player,at,offset=2) {
        const times = player.teleports();
        command(`tp ${player.username} ${at.x} ${at.y} ${at.z+offset}`);
        await waitFor(() => player.teleports()>times,player.username+' fixture position');
    }
    async function open(player,at,hand=0,repeat=1) {
        const previous = player.shop.opens;
        const id = await player.use(at,hand,repeat);
        if (hand===0) await waitFor(() => player.shop.opens===previous+1 && player.shop.items[READY]?.itemCount,
            player.username+' lobby menu');
        return id;
    }
    function readyIcon(player) { return JSON.stringify(player.shop.items[READY] ?? {}).includes('Готов ✓'); }
    async function ready(player,value) {
        await sleep(350);
        player.click(READY); player.click(READY,0,1); player.click(READY,6);
        await waitFor(() => player.shop.id!==null && readyIcon(player)===value,player.username+' readiness changed once');
    }
    function seconds(player) {
        const match = player.bars.at(-1)?.match(/До финала: (\d+)/);
        return match ? +match[1] : null;
    }
    try {
        await waitFor(() => seen('Done ('),'Paper boot',65000);
        await control(`villagebuilder lobby ${cx} ${cz}`,'MAP DONE lobby');
        const {npc,return:plaza,view} = points('lobby-points.tsv');
        assert.deepEqual(npc,{x:1680.5,y:70,z:-1726.5},'Use the deployed steward coordinates');
        assert.deepEqual(plaza,{x:1678.5,y:72,z:-1591.5},'Return remains at the tree');
        assert.deepEqual(view,{x:1680.5,y:69,z:-1709.5},'Gate view remains unchanged');
        assert(!near(npc,plaza,32),'Regression must exercise a distant return');
        const market = points('market-points.tsv');
        const coin = market['fox-1'], trader = market['pilot.merchant'];
        alpha=guest(port,'LobbyAlpha'); beta=guest(port,'LobbyBeta');
        await waitFor(() => alpha.ready() && beta.ready(),'two normal players logged in');
        await waitFor(() => alpha.hints.some(text=>text.includes('Распорядитель')),'first join action-bar hint');
        assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'ops.json'),'utf8')),[]);
        assert.deepEqual([alpha.position().x,alpha.position().y,alpha.position().z],[1680.5,70,-1734.5]);
        const spawnTeleports = alpha.teleports();
        for (let z = -1733.5; z <= -1728.5; z++) {
            alpha.client.write('position',{x:1680.5,y:70,z,flags:{onGround:true}});
            alpha.client.write('tick_end',{});
            await sleep(60);
        }
        await stage(beta,npc,-2);
        await open(alpha,npc,1,2);
        await sleep(360);
        assert.equal(alpha.shop.opens,0,'Off hand must not open');
        const firstNpc = await open(alpha,npc,0,2);
        assert.equal(alpha.teleports(),spawnTeleports,'Guest walked from spawn to the steward');
        assert(alpha.shop.title.includes('Зимнее лобби'));
        assert(JSON.stringify(alpha.shop.items[11]).includes('3 монеты = 1 очко'));
        assert(JSON.stringify(alpha.shop.items[15]).includes('под цветными навесами'));
        const rules=JSON.stringify(alpha.shop.items[11]);
        assert(rules.includes('Цель: набери больше всех очков') && ['1. ','2. ','3. '].every(n=>rules.includes(n)));
        const privateParticles=beta.particles.length;
        const oldChat=alpha.messages.length;
        alpha.click(15);
        await waitFor(() => alpha.shop.id===null && alpha.hints.some(text=>text.includes('Следуй за искрами'))
            && alpha.particles.some(p=>p.x===1680.5 && p.z===-1706.5),'reread guide and see particles toward gate');
        assert.equal(beta.particles.length,privateParticles,'route is sent to its viewer only');
        assert.equal(alpha.messages.length,oldChat,'guide does not use chat');
        await open(alpha,npc);
        assert(!readyIcon(alpha),'Compass preserves readiness');
        await ready(alpha,true);
        assert.equal(alpha.count('Готовность отмечена.'),1);
        assert(!seen('Отсчёт запущен'),'Player cannot start it');
        await ready(alpha,false);

        await open(beta,npc);
        await ready(beta,true);
        beta.client.end('reconnect test');
        await waitFor(() => seen('LobbyBeta left the game'),'second guest disconnects');
        beta=guest(port,'LobbyBeta');
        await waitFor(() => beta.ready(),'second guest rejoins');
        await waitFor(() => beta.hints.some(text=>text.includes('Распорядитель')),'rejoin hint');
        await open(beta,npc);
        assert(!readyIcon(beta),'Ready state clears on logout');
        beta.click(22);
        await waitFor(() => beta.shop.title.includes('Бункер'),'Bunker menu from intro');
        beta.dismiss();
        await open(beta,npc);
        beta.click(24);
        await waitFor(() => beta.shop.title.includes('Мафия'),'Mafia menu from intro');
        beta.dismiss();
        await open(beta,npc);
        await control('ny event launch 90','Нужен хотя бы один гость');
        await ready(alpha,true);
        await ready(beta,true);
        const initial = lines.length;
        await control('ny event launch 90','Готовых гостей: 2.');
        await waitFor(() => alpha.titles.some(text => text.includes('"value":"5"')) &&
            beta.titles.some(text => text.includes('"value":"5"')),'both clients receive countdown');
        await control('ny event launch 90','Старт уже идёт.');
        await control('ny event start','Старт уже идёт.');
        await control('ny start','Перед раундом у ворот');
        await control('ny event cancel','Старт отменён.');
        await sleep(5200);
        assert(!seen('Сцена фестивальных ворот запущена.',initial),'Cancelled countdown must not start gate');
        assert(!seen('Фестиваль запущен.',initial),'Cancelled countdown must not start game');
        await open(beta,npc);
        assert(readyIcon(beta),'Cancel preserves readiness');
        await ready(beta,false);
        beta.dismiss();

        await Promise.all([stage(alpha,coin),stage(beta,coin,-2)]);
        await waitFor(() => !alpha.find(npc) && !beta.find(npc),'out of steward tracking range');
        await sleep(11500);
        await Promise.all([stage(alpha,npc),stage(beta,npc,-2)]);
        const loadedNpc = await open(alpha,npc);
        assert.notEqual(loadedNpc,firstNpc,'Steward respawned after chunk unload');
        assert(readyIcon(alpha),'Travel preserves readiness');
        alpha.dismiss();
        console.log('LOBBY PASS two clients, off hand, paired readiness, rejoin, cancel and chunk regeneration');

        const betaOutside = beta.teleports();
        const cancelledFilm = lines.length;
        await control('ny event launch 90','Готовых гостей: 1.');
        await control('ny event launch 90','Старт уже идёт.');
        await waitFor(() => seen('Сцена фестивальных ворот запущена.',cancelledFilm),'solo gate stage');
        await waitFor(() => near(alpha.position(),view),'ready guest moved to viewing area');
        assert.equal(beta.teleports(),betaOutside);
        const flashes=()=>alpha.particles.filter(p=>(p.x===1678.5 || p.x===1682.5) && p.z===-1694.5).length;
        await waitFor(()=>flashes()>0,'wave visible before cancel');
        await control('ny event cancel','Старт отменён.');
        await waitFor(() => near(alpha.position(),plaza),'cancelled film returns only ready guest');
        const off=alpha.particles.length;
        await sleep(3900);
        assert(!alpha.particles.slice(off).some(p=>p.x===1678.5 && p.z===-1594.5),'cancelled wave leaked');
        await control('execute unless entity @e[type=minecraft:block_display,nbt={block_state:{Name:"minecraft:ochre_froglight"}}] run say CLEAN_WAVE','CLEAN_WAVE');
        console.log('DEMO PASS cancelled wave, no remaining froglight display');
        assert(!seen('Фестиваль запущен.',cancelledFilm),'Cancelled gate callback cannot start festival');
        const start = lines.length;
        const waveStart=alpha.particles.length;
        const titleOffset = alpha.titles.length;
        await control('ny event launch 90','Готовых гостей: 1.');
        await waitFor(() => seen('Фестиваль запущен.',start),'solo festival after opening scene',18000);
        await waitFor(() => alpha.titles.slice(titleOffset).some(text => text.includes('Ворота открываются')) &&
            alpha.titles.slice(titleOffset).some(text => text.includes('Фестиваль открыт!')),'shared gate and festival titles');
        assert.equal(beta.teleports(),betaOutside,'Unready user was never teleported');
        assert(!alpha.has('Крыша бела'),'Festival does not start the gift quest');
        await control('execute if entity @e[type=minecraft:block_display,nbt={transformation:{translation:[-1.5f,3.2f,-0.125f]}}]',
            'Test passed. Count: 1');
        await waitFor(() => seconds(alpha)!==null,'festival clock');
        const wave=alpha.particles.slice(waveStart).filter(p=>p.x===1678.5 || p.x===1682.5);
        console.log('DEMO wave rows',Array.from(new Set(wave.map(p=>p.z))));
        assert(wave.some(p=>p.z===-1694.5) && wave.some(p=>p.z===-1594.5));

        const route=fs.readFileSync(path.join(cwd,'pilot-route.tsv'),'utf8').trim().split(/\r?\n/).slice(1).map(row=>{
            const [leg,x,y,z]=row.split('\t');
            return {leg,x:+x,y:+y,z:+z};
        });
        const beforeWalk=alpha.teleports();
        let current=alpha.position();
        async function move(to,onGround) {
            alpha.client.write('position',{x:to.x,y:to.y,z:to.z,flags:{onGround}});
            alpha.client.write('tick_end',{});
            current=to;
            await sleep(58);
        }
        let cursor=route.findIndex(p=>p.z===-1709.5);
        const first=route.findIndex(p=>p.leg.includes('lucky'));
        const target=route.findLastIndex(p=>p.leg.includes('lucky'));
        async function walk(end) {
            for(;cursor<=end;cursor++){
                const next=route[cursor];
                if(next.y>current.y) await move({...current,y:next.y+0.01},false);
                if(next.y<current.y) await move({...next,y:current.y},false);
                await move(next,true);
                assert.equal(alpha.teleports(),beforeWalk,'position correction at step '+cursor);
            }
        }
        await walk(first-3);
        await alpha.use(trader);
        await waitFor(()=>alpha.balance()===0,'market opened on foot');
        alpha.dismiss();
        await walk(target-2);
        console.log('DEMO PASS gate to tree, merchant and fox-1 on foot without corrections');

        await alpha.use(coin,0,2);
        await waitFor(() => alpha.has('ЛАКИ 3.1: +'),'festival’s lucky block');
        const coins = +alpha.messages.find(msg => msg.includes('ЛАКИ 3.1: +')).match(/\+(\d+) монет/)[1];
        await walk(route.length-3);
        await alpha.use(trader);
        await waitFor(()=>alpha.balance()===coins,'walked back to merchant with reward');
        alpha.dismiss();
        console.log('DEMO PASS return to merchant with coins on foot');
        const beforePause = seconds(alpha);
        const atPause = alpha.teleports();
        await control('ny event lobby','Лобби открыто.');
        await waitFor(() => alpha.teleports()>atPause && near(alpha.position(),plaza),'participant returned to plaza');
        assert.equal(beta.teleports(),betaOutside,'Pause leaves outsider in place');
        await sleep(2300);
        const atResume = alpha.teleports();
        const resumeTitles = alpha.titles.length;
        await control('ny event start','Фестиваль продолжен.');
        await waitFor(() => alpha.teleports()>atResume && near(alpha.position(),plaza),'resume meeting place');
        await waitFor(() => seconds(alpha)!==null,'clock after resume');
        assert(seconds(alpha)<=beforePause && beforePause-seconds(alpha)<=2,'clock paused instead of restarting');
        assert.equal(beta.teleports(),betaOutside,'Resume leaves outsider in place');
        assert(!alpha.titles.slice(resumeTitles).some(text => text.includes('Ворота открываются')));

        await stage(alpha,coin);
        await alpha.use(coin);
        await waitFor(() => alpha.has('Ты уже открыл этот лаки-блок.'),'opened point survives pause');
        await stage(alpha,trader);
        await alpha.use(trader);
        await waitFor(() => alpha.balance()===coins,'balance survives pause');
        alpha.click(13); alpha.click(13,0,1);
        await waitFor(() => alpha.balance()===coins-2 && alpha.amount('pumpkin_pie')===1,'ordinary shop purchase after resume');
        await control('ny event reset','Фестиваль сброшен.');
        await waitFor(() => alpha.shop.id===null,'reset closes shop');
        await stage(alpha,npc);
        await open(alpha,npc);
        if (!readyIcon(alpha)) await ready(alpha,true);
        alpha.dismiss();
        const repeat=lines.length;
        const oldFlashes=flashes();
        await control('ny event launch 90','Готовых гостей: 1.');
        await waitFor(()=>seen('Фестиваль запущен.',repeat),'second complete start',18000);
        assert(flashes()>oldFlashes);
        await control('execute unless entity @e[type=minecraft:block_display,nbt={block_state:{Name:"minecraft:ochre_froglight"}}] run say REPEAT_CLEAN','REPEAT_CLEAN');
        console.log('DEMO PASS second full opening after reset, light restored');
        await control('ny event reset','Фестиваль сброшен.');
        console.log('LOBBY PASS solo launch, cancel during gate lift, outsider preserved, clock/wallet/point after pause and shop');
    } finally {
        alpha?.client.end('test complete'); beta?.client.end('test complete');
        if (server.exitCode===null && !server.killed) command('stop');
        try {
            assert.equal(await exit,0,'Paper clean shutdown');
        } finally {
            clearTimeout(deadline);
        }
        console.log(cwd);
    }
}

main().catch(error => {
    console.error(error);
    process.exitCode = 1;
});

