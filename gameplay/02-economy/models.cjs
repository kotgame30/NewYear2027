const assert = require('node:assert/strict');
const fs = require('node:fs');
const net = require('node:net');
const path = require('node:path');
const readline = require('node:readline');
const { spawn } = require('node:child_process');
const { setTimeout: sleep } = require('node:timers/promises');

const [cwd, java, paper, cx, cz, modules, mode] = process.argv.slice(2);
const protocol = require(path.join(modules, 'minecraft-protocol'));
const data = require(path.join(modules, 'minecraft-data'))('1.21.11');

async function waitFor(test, label, timeout = 10000) {
    const deadline = Date.now()+timeout;
    do {
        const result = test();
        if (result) return result;
        await sleep(30);
    } while (Date.now() < deadline);
    throw new Error('Timed out: '+label);
}

async function reservePort() {
    const socket = net.createServer();
    await new Promise((resolve,reject) => {
        socket.once('error',reject);
        socket.listen(0,'127.0.0.1',resolve);
    });
    const port = socket.address().port;
    await new Promise(resolve => socket.close(resolve));
    return port;
}

function guest(port, username) {
    const client = protocol.createClient({host:'127.0.0.1',port,username,auth:'offline',version:'1.21.11'});
    const marker = new Map(), storage = new Map(), visuals = new Map();
    const messages = [], effects = [], particles = [], titles = [], bars = [], hints = [];
    const shop = {id:null, items:[], state:0, opens:0, title:''};
    let position, teleports = 0, lastUse = 0, failure, entityId, health, sneaking = false;
    client.on('error',error => { failure = error; });
    client.on('end',reason => { failure = reason; });
    client.on('position',packet => {
        client.write('teleport_confirm',{teleportId:packet.teleportId});
        if (!position) client.write('player_loaded',{});
        position = packet;
        teleports++;
        client.write('position_look',{x:packet.x,y:packet.y,z:packet.z,yaw:packet.yaw,pitch:packet.pitch,flags:{onGround:true}});
    });
    client.on('login',packet => { entityId = packet.entityId; });
    client.on('update_health',packet => { health = packet.health; });
    client.on('chunk_batch_finished',() => client.write('chunk_batch_received',{chunksPerTick:12}));
    client.on('spawn_entity',packet => {
        if (packet.type===data.entitiesByName.interaction.id) marker.set(packet.entityId,packet);
        if ([data.entitiesByName.text_display.id,data.entitiesByName.item_display.id].includes(packet.type))
            visuals.set(packet.entityId,{...packet,text:''});
    });
    client.on('entity_destroy',packet => packet.entityIds.forEach(id => {marker.delete(id); visuals.delete(id);}));
    client.on('entity_metadata',packet => {
        const model = visuals.get(packet.entityId);
        if (model) model.text += JSON.stringify(packet.metadata,(_,value) => typeof value==='bigint' ? String(value) : value);
    });
    client.on('entity_effect',packet => effects.push(packet));
    client.on('world_particles',packet => particles.push(packet));
    client.on('system_chat',packet => messages.push(JSON.stringify(packet.content)));
    client.on('set_title_text',packet => titles.push(JSON.stringify(packet.text)));
    client.on('action_bar',packet => hints.push(JSON.stringify(packet.text)));
    client.on('boss_bar',packet => { if (packet.title) bars.push(JSON.stringify(packet.title)); });
    client.on('open_window',packet => {
        const title = JSON.stringify(packet.windowTitle);
        if (!title.includes('Зимняя лавка') && !title.includes('Зимнее лобби') && !title.includes('Бункер') && !title.includes('Мафия') && !title.includes('Итоги у ёлки') && !title.includes('Снежки') && !title.includes('Пульт')) return;
        shop.title=title;
        shop.id=packet.windowId; shop.state=0; shop.items=[]; shop.opens++;
    });
    client.on('close_window',packet => { if (shop.id===packet.windowId) shop.id=null; });
    client.on('window_items',packet => {
        if (packet.windowId===shop.id) {
            shop.state=packet.stateId; shop.items=packet.items;
            packet.items.slice(packet.items.length===90 ? 54 : 27).forEach((item,index) => storage.set(index+9,item));
        } else if (packet.windowId===0) {
            packet.items.slice(9,45).forEach((item,index) => storage.set(index+9,item));
        }
    });
    client.on('set_slot',packet => {
        if (packet.windowId===shop.id) {
            shop.state=packet.stateId; shop.items[packet.slot]=packet.item;
            if (packet.slot>=27) storage.set(packet.slot-18,packet.item);
        } else if (packet.windowId===0 && packet.slot>=9 && packet.slot<45) storage.set(packet.slot,packet.item);
    });
    client.on('set_player_inventory',packet => {
        const slot = packet.slotId<9 ? packet.slotId+36 : packet.slotId;
        storage.set(slot,packet.contents);
        if (shop.id!==null && shop.items.length>=63 && slot<45) shop.items[slot+18]=packet.contents;
    });
    function find(at) {
        return [...marker.values()].find(entity => entity.x===at.x && entity.y===at.y && entity.z===at.z);
    }
    return {
        username, client, shop, messages, effects, particles, titles, bars, hints, find,
        rendered(at,label,emblem,detail) {
            const models = [...visuals.values()].filter(e => e.x===at.x && e.z===at.z && e.y>=at.y && e.y<at.y+2);
            const itemId = new RegExp('"itemId":'+data.itemsByName[emblem].id+'[,}]');
            return models.some(e => e.type===data.entitiesByName.text_display.id && e.text.includes(label) && e.text.includes(detail))
                && models.some(e => e.type===data.entitiesByName.item_display.id && itemId.test(e.text) && e.text.includes('winter_demo'));
        },
        ready:() => position && storage.size && !failure,
        position:() => position,
        health:() => health,
        wallet:() => {
            const match = bars.at(-1)?.match(/Монеты: (\d+)/);
            return match ? +match[1] : null;
        },
        sneak(shift) { sneaking=shift; client.write('player_input',{inputs:{shift}}); },
        entityId:() => entityId,
        attack(target) { client.write('use_entity',{target:target.entityId(),mouse:1,sneaking:false}); },
        teleports:() => teleports,
        has:(text,since=0) => messages.slice(since).some(msg => msg.includes(text)),
        count:text => messages.filter(msg => msg.includes(text)).length,
        amount:material => [...storage.values()].reduce((sum,item) =>
            sum+(item?.itemId===data.itemsByName[material].id ? item.itemCount : 0),0),
        balance:() => {
            if (shop.id===null) return null;
            const match = JSON.stringify(shop.items[22] ?? {}).match(/Баланс: (\d+) монет/);
            return match ? +match[1] : null;
        },
        async use(at, hand=0, repeat=1) {
            const target = await waitFor(() => find(at),username+' visible marker');
            await sleep(Math.max(0,lastUse+355-Date.now()));
            lastUse = Date.now();
            for (let i=0;i<repeat;i++) {
                client.write('use_entity',{target:target.entityId,mouse:2,x:0,y:0.6,z:0,hand,sneaking});
                client.write('use_entity',{target:target.entityId,mouse:0,hand,sneaking});
            }
            return target.entityId;
        },
        click(slot,mode=0,mouseButton=0) {
            client.write('window_click',{windowId:shop.id,stateId:shop.state,slot,mode,mouseButton,
                changedSlots:[],cursorItem:null});
        },
        dismiss() {
            if (shop.id!==null) client.write('close_window',{windowId:shop.id});
            shop.id=null;
        }
    };
}

async function main() {
    const fixture = path.resolve(cwd);
    assert.equal(path.dirname(fixture),path.resolve(__dirname,'..','..','build'));
    assert.match(path.basename(fixture),/^map-market-/);
    const port = await reservePort();
    const server = spawn(java,['-Xms256m','-Xmx2g','-Dfile.encoding=UTF-8','-jar',paper,'--port',port,'nogui'],{cwd});
    const stopped = new Promise((resolve,reject) => {
        server.on('error',reject);
        server.on('close',resolve);
    });
    const timer = setTimeout(() => server.kill(),['events','snowballs'].includes(mode) ? 360000 : 200000);
    const lines = [];
    for (const stream of [server.stdout,server.stderr]) {
        readline.createInterface({input:stream}).on('line',line => {
            lines.push(line);
            if (/MAP |Done \(|ERROR|Exception|Фестиваль сброшен|Фестиваль завершён/.test(line)) console.log(line);
        });
    }
    const seen = (text,since=0) => lines.slice(since).some(line => line.includes(text));
    const command = text => server.stdin.write(text+'\n','utf8');
    async function control(text,reply) {
        const since = lines.length;
        command(text);
        await waitFor(() => seen(reply,since),reply);
    }
    async function stage(player,at,offset=2) {
        const old = player.teleports();
        command(`tp ${player.username} ${at.x} ${at.y} ${at.z+offset}`);
        await waitFor(() => player.teleports()>old,player.username+' positioned by fixture');
    }
    let alpha, beta, gamma;
    try {
        await waitFor(() => seen('Done ('),'Paper boot',65000);
        await control(`villagebuilder market ${cx} ${cz}`,'MAP DONE market');
        const points = Object.fromEntries(fs.readFileSync(path.join(cwd,'market-points.tsv'),'utf8').trim()
            .split(/\r?\n/).slice(1).map(line => {
                const [id,x,y,z] = line.split('\t');
                return [id,{x:+x,y:+y,z:+z}];
            }));
        const trader = points['pilot.merchant'], coin = points['fox-1'], supplies = points['fox-2'], extraBread = points['fox-3'];
        alpha = guest(port,'MarketAlpha');
        if (mode!=='restart') beta = guest(port,'MarketBeta');
        await waitFor(() => alpha.ready() && (!beta || beta.ready()),'regular clients joined');
        assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'ops.json'),'utf8')),[]);
        if (mode==='restart') {
            assert(!alpha.find(trader),'Restart must begin with a closed festival');
            await control('ny event start 300','Фестиваль запущен.');
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => alpha.balance()===0 && alpha.amount('potion')===1 && alpha.amount('snowball')===4,
                'wallet is reset, bought goods persist');
            console.log('MARKET PASS restart: fresh wallet and recreated trader, purchased items kept');
            return;
        }
        if (mode==='snowballs') {
            const npc = {x:1680.5,y:70,z:-1726.5};
            const exit = {x:1680.5,y:72,z:-1480.5};
            const close = (position,at,offset=0) => Math.abs(position.x-at.x)<0.02
                && Math.abs(position.y-at.y)<0.02 && Math.abs(position.z-at.z-offset)<0.02;
            const signed = player => JSON.stringify(player.shop.items[13] ?? {}).includes('Снять запись');
            async function signUp(player,offset) {
                await stage(player,npc,offset);
                await player.use(npc);
                await waitFor(() => player.shop.title.includes('Зимнее лобби') && player.shop.items[20],'steward offers snowballs');
                player.click(20);
                await waitFor(() => player.shop.title.includes('Снежки') && player.shop.items[13],'snowball menu');
                player.click(13);
                player.click(13);
                await waitFor(() => signed(player),'single queue entry despite double click');
            }
            function throwBall(player,yaw) {
                player.client.write('look',{yaw,pitch:2,flags:{onGround:true}});
                player.client.write('arm_animation',{hand:0});
            }
            async function begin() {
                await control('ny snowballs open','Запись на Снежки открыта.');
                await Promise.all([signUp(alpha,2),signUp(beta,-2)]);
                await control('ny snowballs start 120','Матч «Снежки» начался.');
                await waitFor(() => [alpha,beta].every(p => p.bars.at(-1)?.includes('Снежки')),
                    'score and timer visible to both players');
            }
            await control('give MarketAlpha minecraft:stick 2','Gave 2');
            await control('give MarketBeta minecraft:snowball 5','Gave 5');
            gamma = guest(port,'MarketGamma');
            await waitFor(() => gamma.ready(),'outsider connected');
            const outside = gamma.teleports();
            await begin();
            assert(alpha.has('Твоя команда:') && beta.has('Твоя команда:'));
            assert.equal(gamma.teleports(),outside);
            assert.equal(alpha.amount('stick'),2);
            assert.equal(beta.amount('snowball'),5);
            await control('ny bunker open','Заверши текущую игру');
            await control('ny mafia open','Заверши текущую игру');
            const west={x:1676.5,y:72,z:-1478.5}, east={x:1684.5,y:72,z:-1478.5};
            await Promise.all([stage(alpha,west,0),stage(beta,east,0)]);
            const betaHealth=beta.health();
            throwBall(alpha,-90);
            await waitFor(() => alpha.hints.some(text => text.includes('Попадание!')),'real projectile scores');
            assert.equal(beta.health(),betaHealth);
            assert.match(alpha.bars.at(-1),/Лёд (1 : 0|0 : 1) Клюква/);
            await stage(gamma,{x:1680.5,y:72,z:-1478.5},0);
            const bystanderHealth=gamma.health();
            await sleep(650);
            throwBall(alpha,-90);
            await sleep(1000);
            assert.equal(gamma.health(),bystanderHealth);
            assert.match(alpha.bars.at(-1),/Лёд (1 : 0|0 : 1) Клюква/,'bystander earns no point');
            await stage(gamma,exit,-3);
            throwBall(beta,90);
            await waitFor(() => beta.bars.at(-1)?.includes('Лёд 1 : 1 Клюква'),'opponent ties with real projectile');
            const finish=alpha.messages.length;
            await waitFor(() => alpha.has('Снежки завершены. Ничья. Лёд 1 : 1 Клюква',finish),
                'native 120-second match expires in tie',135000);
            assert(close(alpha.position(),npc,2) && close(beta.position(),npc,-2));
            assert.equal(alpha.amount('stick'),2);
            assert.equal(beta.amount('snowball'),5);

            await begin();
            await stage(alpha,exit,1);
            await alpha.use(exit);
            await waitFor(() => close(alpha.position(),npc,2) && close(beta.position(),npc,-2)
                && beta.has('команда осталась без игроков'),'exit bell restores both in a duo');
            await begin();
            const left=lines.length;
            alpha.client.end('leave snowball match');
            await waitFor(() => seen('MarketAlpha left the game',left) && close(beta.position(),npc,-2),
                'quitting ends duo and remaining player returns');
            alpha=guest(port,'MarketAlpha');
            await waitFor(() => alpha.ready() && close(alpha.position(),npc,2),'rejoin restores original position');
            assert.equal(alpha.amount('stick'),2);

            await control('ny event start 300','Фестиваль запущен.');
            await stage(alpha,coin);
            await alpha.use(coin);
            await waitFor(() => alpha.wallet()>=2,'actual festival progress before intermission');
            const wallet=alpha.wallet();
            const time=()=>+(alpha.bars.filter(text => text.includes('До финала:')).at(-1)?.match(/До финала: (\d+)/)?.[1] ?? 0);
            const before=time();
            await control('ny event lobby','Лобби открыто.');
            await begin();
            const stays = alpha.teleports();
            alpha.client.chat('/ny join');
            await waitFor(() => alpha.has('Ты участвуешь в Снежках'),'legacy join cannot escape arena');
            assert.equal(alpha.teleports(),stays);
            await control('ny snowballs cancel','Снежки отменены.');
            await waitFor(() => close(alpha.position(),npc,2) && close(beta.position(),npc,-2),'cancel restores both');
            await control('ny event start','Фестиваль продолжен.');
            await waitFor(() => alpha.bars.at(-1)?.includes('До финала:'),'festival clock restored');
            assert(Math.abs(time()-before)<=2);
            assert.equal(alpha.wallet(),wallet);
            await stage(alpha,coin);
            await alpha.use(coin);
            await waitFor(() => alpha.has('уже открыл'),'used point remains used');
            await control('ny event lobby','Лобби открыто.');
            await begin();
            await control('ny event reset','Фестиваль сброшен.');
            await waitFor(() => close(alpha.position(),npc,2) && close(beta.position(),npc,-2),'festival reset returns both');
            console.log('SNOWBALL PASS real hits and tie timeout, bystander protection, items, exit, relog, cancel, paused festival and reset');
            return;
        }
        if (mode==='events') {
            const sites = Object.fromEntries(fs.readFileSync(path.join(cwd,'event-points.tsv'),'utf8').trim()
                .split(/\r?\n/).slice(1).map(line => {
                    const [id,x,y,z] = line.split('\t');
                    return [id,{x:+x,y:+y,z:+z}];
                }));
            const {blizzard,caravan,tower} = sites;
            const blizzardTime = player => +(player.bars.at(-1)?.match(/Метель · (\d+) с/)?.[1] ?? -1);
            const voucher = player => JSON.stringify(player.shop.items[22] ?? {}).includes('Талоны на подсказки: 1');
            const staleClick = (player,target) => player.client.write('use_entity',
                {target,mouse:2,x:0,y:0.6,z:0,hand:0,sneaking:false});
            await control('ny event start 300','Фестиваль запущен.');
            for (const player of [alpha,beta]) {
                await stage(player,trader);
                await player.use(trader);
                await waitFor(() => player.balance()===0,'new event guest registered');
                player.dismiss();
            }
            alpha.client.chat('/ny event scenario tower 9');
            await waitFor(() => alpha.has('Эта команда доступна ведущему'),'guest cannot force a scenario');
            assert(!alpha.has('Смотритель оставил'));
            await control('ny event scenario blizzard 16','Событие запущено: Метель.');
            await control('ny event scenario tower 12','Событие недоступно');
            await waitFor(() => alpha.has('Лисьей слободе') && alpha.has('снег скрывает поворот'),'public route and risk');
            assert(!alpha.has('фиолетовый камень') && !beta.has('фиолетовый камень'));
            const trace = {x:1628.5,y:66,z:-1601.5};
            await stage(alpha,trace,0);
            await waitFor(() => alpha.particles.some(p => p.x===trace.x && p.z===trace.z),'snow marks on the actual trail');
            await stage(alpha,blizzard);
            await alpha.use(blizzard,1,2);
            await sleep(350);
            assert.equal(alpha.wallet(),0);
            const snowMarker = await alpha.use(blizzard,0,2);
            await waitFor(() => alpha.wallet()===3 && alpha.has('Снежный схрон'),'three coins from public cache');
            assert.equal(alpha.amount('amethyst_shard'),0);
            await alpha.use(blizzard);
            await waitFor(() => alpha.has('уже получил награду'),'one cache payout per guest');
            await control('ny event lobby','Лобби открыто.');
            await waitFor(() => alpha.bars.at(-1)?.includes('(пауза)'),'event clock labeled frozen');
            const frozen = blizzardTime(alpha);
            assert(frozen>1);
            await stage(alpha,trace,0);
            const traceCount = alpha.particles.length;
            staleClick(alpha,snowMarker);
            await sleep(2300);
            assert.equal(blizzardTime(alpha),frozen);
            assert.equal(alpha.particles.length,traceCount);
            assert.equal(alpha.wallet(),3);
            const logout = lines.length;
            alpha.client.end('relogin in event pause');
            await waitFor(() => seen('MarketAlpha left the game',logout),'old event client leaves');
            alpha = guest(port,'MarketAlpha');
            await waitFor(() => alpha.ready() && alpha.has('пауза') && blizzardTime(alpha)===frozen,
                'same event and time on relog');
            await control('ny event start','Фестиваль продолжен.');
            await Promise.all([stage(alpha,blizzard),stage(beta,blizzard,-2)]);
            await Promise.all([alpha.use(blizzard),beta.use(blizzard)]);
            await waitFor(() => alpha.has('уже получил награду') && beta.wallet()===3,'claim retention and other guest eligibility');
            await waitFor(() => beta.has('Метель · время вышло') && !beta.find(blizzard),'natural expiry removes snow cache',20000);
            staleClick(alpha,snowMarker);
            assert.equal(alpha.wallet(),3);
            console.log('EVENTS PASS guest permission, visible tracks, duplicate/offhand, frozen time, rejoin and real expiry');

            await control('ny event scenario caravan 28','Событие запущено: Караван.');
            await Promise.all([stage(alpha,caravan,0),stage(beta,caravan,-1)]);
            await control('give MarketAlpha minecraft:dirt 2304','Gave 2304');
            await waitFor(() => alpha.amount('dirt')===2304,'all storage occupied');
            await alpha.use(caravan);
            await waitFor(() => alpha.has('Монета сохранена'),'full inventory refuses temporary deal');
            assert.equal(alpha.wallet(),3);
            await control('clear MarketAlpha minecraft:dirt','Removed 2304');
            await alpha.use(caravan,0,2);
            await waitFor(() => alpha.amount('bread')===3 && alpha.wallet()===2 && alpha.has('Караван: 3 хлеба за 1 монету'),
                'one local purchase, old wallet pays');
            await alpha.use(caravan);
            await waitFor(() => alpha.has('уже получил награду'),'no second deal');
            await control('ny event raid 6','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 6'),'raid opens during caravan',16000);
            const health = beta.health();
            alpha.attack(beta);
            await sleep(650);
            assert(beta.health()>=health,'market remains protected during active raid');
            await waitFor(() => alpha.has('Караван · время вышло') && !alpha.find(caravan),
                'caravan expiry',24000);

            await control('ny event scenario tower 15','Событие запущено: Сигнал башни.');
            await Promise.all([stage(alpha,{...tower,x:tower.x-1},0),stage(beta,{...tower,x:tower.x+1},0)]);
            await waitFor(() => alpha.particles.some(p => p.x===1774.5 && p.z===-1714.5),'signal over the actual tower');
            const [towerMarker] = await Promise.all([alpha.use(tower,0,2),beta.use(tower,0,2)]);
            await waitFor(() => [alpha,beta].filter(p => p.has('редкий талон на подсказку')).length===1
                && [alpha,beta].some(p => p.has('уже забрали')),'one winner under competing real clicks');
            const winner = [alpha,beta].find(p => p.has('редкий талон на подсказку'));
            await stage(winner,trader);
            await winner.use(trader);
            await waitFor(() => voucher(winner),'tower voucher is real and in shop wallet');
            await control('ny event reset','Фестиваль сброшен.');
            await waitFor(() => winner.shop.id===null,'reset closes shop and event');
            await control('ny event start 300','Фестиваль запущен.');
            staleClick(alpha,towerMarker);
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => alpha.balance()===0 && JSON.stringify(alpha.shop.items[22]).includes('Талоны на подсказки: 0'),
                'new run has no residual tower reward');
            assert(!alpha.find(tower));
            console.log('EVENTS PASS caravan trade, full inventory, protected market, shared tower reward and reset');

            const arrived = alpha.messages.length;
            await waitFor(() => ['разгружают свежий хлеб','оставил один талон','проступили следы']
                .some(text => alpha.has(text,arrived)),'automatic event without host command',100000);
            console.log('EVENTS PASS autonomous scheduling');
            return;
        }
        if (mode==='lucky') {
            const book = {x:1684.5,y:69,z:-1705.5};
            const normal = new Set(['berry-1','berry-2','pine-1','pine-2','fox-1','fox-2','fox-3',
                'star-1','star-2','bell-1','bell-2']);
            const rare = new Set(['berry-3','pine-3']);
            const risk = new Set(['star-3','bell-3']);
            const clicked = [];
            await control('ny event start 300','Фестиваль запущен.');
            const riskAt = points['star-3'];
            await stage(alpha,riskAt);
            await waitFor(() => alpha.rendered(riskAt,'Рискованный','magma_cream','замедление на 6 с'),
                'risk visibly announced with emblem before opening');
            await alpha.use(riskAt,1,2);
            await sleep(350);
            assert(!alpha.has('ЛАКИ 4.3:') && alpha.effects.length===0);
            await control('effect give MarketAlpha minecraft:slowness 20 1 true','Slowness');
            await waitFor(() => alpha.effects.length>0,'preexisting status');
            await alpha.use(riskAt);
            await waitFor(() => alpha.has('Попытка сохранена'),'existing slowness refuses payout without consuming the roll');
            assert.equal(alpha.wallet(),0);
            await control('effect clear MarketAlpha minecraft:slowness','Removed effect');
            const priorEffects = alpha.effects.length;
            await alpha.use(riskAt,0,2);
            await waitFor(() => alpha.wallet()===5 && alpha.has('Замедление I на 6 с')
                && alpha.effects.slice(priorEffects).some(effect => effect.duration===120),'risk awards five coins and actual timed slowness');
            await alpha.use(riskAt);
            await waitFor(() => alpha.has('уже открыл'),'double click does not farm the risk');
            assert.equal(alpha.count('ЛАКИ 4.3:'),1);
            clicked.push('star-3');

            for (const [id,at] of Object.entries(points)) {
                if (id==='star-3' || !normal.has(id) && !rare.has(id) && !risk.has(id)) continue;
                if (id==='bell-3') await sleep(6400);
                const [region,n] = id.split('-');
                const number = {berry:1,pine:2,fox:3,star:4,bell:5}[region];
                const [label,emblem,detail] = rare.has(id) ? ['Редкий','amethyst_shard','Талон']
                    : risk.has(id) ? ['Рискованный','magma_cream','замедление']
                    : ['Обычный','snowball',n==='1' ? 'Монеты' : 'Хлеб'];
                await stage(alpha,at);
                await waitFor(() => alpha.rendered(at,label,emblem,detail),'visible category and emblem of '+id);
                await alpha.use(at,0,2);
                await waitFor(() => alpha.count('ЛАКИ '+number+'.'+n+':')===1,'one payout from '+id);
                clicked.push(id);
            }
            assert.equal(clicked.length,15);
            assert(alpha.bars.at(-1).includes("Очки: 0"));
            assert(alpha.wallet()>=24 && alpha.wallet()<=29);
            console.log("TIERS PASS 11 ordinary (bread or coins), 2 vouchers, 2 frost; wallet="+alpha.wallet()+" bread="+alpha.amount("bread")+" points=0");
            assert.equal(alpha.amount('bread'),20);
            console.log('LUCKY PASS all 15 live openings and matching category/vanilla-emblem packets with winter_demo; risky refusal and single timed payout');

            await stage(beta,points['berry-3']);
            await beta.use(points['berry-3']);
            await waitFor(() => beta.count('талон на одну подсказку')===1,'independent rare payout');
            await stage(alpha,trader);
            await alpha.use(trader);
            const balanceText = (player,count) => JSON.stringify(player.shop.items[22] ?? {}).includes('Талоны на подсказки: '+count);
            await waitFor(() => balanceText(alpha,2) && alpha.balance()>=20,'two rare vouchers and coin rewards');
            alpha.click(19);
            await waitFor(() => alpha.has('Подсказка доступна только'),'no open quest prevents redemption');
            const logout = lines.length;
            alpha.client.end('relogin after lucky points');
            await waitFor(() => seen('MarketAlpha left the game',logout),'old client leaves');
            alpha = guest(port,'MarketAlpha');
            await waitFor(() => alpha.ready(),'player returns');
            await stage(alpha,points['berry-3']);
            await alpha.use(points['berry-3']);
            await waitFor(() => alpha.has('уже открыл'),'rare point remembers relog');
            await control('ny event lobby','Лобби открыто.');
            await stage(beta,book,0);
            await control('ny start','Сцена запущена.');
            await waitFor(() => beta.has('Снег на крыше'),'quest starts in safe pause');
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => balanceText(alpha,2) && JSON.stringify(alpha.shop.items[19]).includes('Цена: 1 талон'),
                'vouchers survive pause and relog; menu shows token price');
            const carriedCoins = alpha.balance();
            alpha.click(19);
            alpha.click(19);
            await waitFor(() => balanceText(alpha,1) && alpha.has('Талон использован') && alpha.has('фиолетовый камень'),
                'one voucher buys same hint without coins');
            assert.equal(alpha.balance(),carriedCoins);
            await sleep(400);
            alpha.click(19);
            await sleep(400);
            assert(balanceText(alpha,1));
            assert.equal(alpha.balance(),carriedCoins);
            assert.equal(alpha.count('Талон использован'),1);
            await control('ny reset','Ворота закрыты');
            await control('ny event start','Фестиваль продолжен.');
            await stage(alpha,points['fox-1']);
            const prior = alpha.messages.length;
            await alpha.use(points['fox-1']);
            await waitFor(() => alpha.has('уже открыл',prior),'ordinary point remains spent after pause/relog');
            await control('ny event reset','Фестиваль сброшен.');
            await control('ny event start 300','Фестиваль запущен.');
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => balanceText(alpha,0) && alpha.balance()===0,'reset removes vouchers and coins');
            alpha.dismiss();
            await stage(alpha,riskAt);
            await alpha.use(riskAt);
            await waitFor(() => alpha.wallet()===5 && alpha.has('Замедление I на 6 с'),'reset restores a used risky roll');
            console.log('LUCKY PASS independent guest, pause/relog, same-round no redemption twice, reset and fresh risk');
            return;
        }
        if (mode==='finale') {
            const [x,y,z] = fs.readFileSync(path.join(cwd,'finale-point.tsv'),'utf8').trim().split('	').map(Number);
            const board = {x,y,z};
            const fort = {x:1780.5,y:86,z:-1453.5};
            const book = {x:1684.5,y:69,z:-1705.5};
            const cache = {x:1628.5,y:66,z:-1607.5};
            const stand = {x:1690.5,y:72,z:-1582.5};
            const tree = {x:1678.5,y:72,z:-1591.5};
            const distance = (a,b) => Math.hypot(a.x-b.x,a.y-b.y,a.z-b.z);
            const exchange = async player => {
                await stage(player,points.shop);
                const old = points.shop;
                player.client.write('block_place',{hand:0,location:{x:Math.floor(old.x),y:old.y-1,z:Math.floor(old.z)},direction:1,
                    cursorX:0.5,cursorY:1,cursorZ:0.5,insideBlock:false,worldBorderHit:false,sequence:1});
                await waitFor(() => player.has('Обмен: −3 монеты, +1 очко.'),'exchange gives one point');
            };
            await stage(beta,fort,0);
            await control('ny event setbase MarketBeta','Точка сохранена: bases.');
            await control('ny event start 300','Фестиваль запущен.');
            for (const id of ['fox-1','berry-1']) {
                for (const player of [alpha,beta]) {
                    await stage(player,points[id]);
                    await player.use(points[id]);
                }
            }
            await waitFor(() => alpha.wallet()>=5 && beta.wallet()>=5,'both players have distinct coin balances');
            await Promise.all([exchange(alpha),exchange(beta)]);
            await Promise.all([stage(alpha,fort,2),stage(beta,fort,1)]);
            beta.sneak(true);
            await beta.use(fort);
            await waitFor(() => beta.has('Щит базы взведён'),'owner arms shield');
            beta.sneak(false);
            await control('ny event raid 5','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 5'),'raid window',16000);
            await alpha.use(fort);
            await waitFor(() => beta.has('Твой щит отразил кражу'),'actual defense for award');
            await control('ny event lobby','Лобби открыто.');
            await stage(alpha,book,0);
            await control('ny start','Сцена запущена.');
            await waitFor(() => alpha.has('Снег на крыше'),'quest opens on intermission');
            await stage(alpha,cache);
            await alpha.use(cache);
            await waitFor(() => alpha.amount('amethyst_shard')===1,'quest shard');
            await stage(alpha,stand);
            await alpha.use(stand,0,2);
            await waitFor(() => alpha.has('Осколок сдан'),'completing quest qualifies for award');
            await stage(alpha,book,0);
            await control('ny reset','Ворота закрыты');
            await control('ny event start','Фестиваль продолжен.');
            await stage(alpha,fort);
            await stage(beta,fort,-2);
            const logout = lines.length;
            beta.client.end('offline at finish');
            await waitFor(() => seen('MarketBeta left the game',logout),'second ranked guest offline');
            gamma = guest(port,'MarketGamma');
            await waitFor(() => gamma.ready(),'outsider at spawn');
            const outsiderPosition = gamma.position();
            const outsiderTeleports = gamma.teleports();
            const alphaTeleports = alpha.teleports();
            await control('ny event end','Фестиваль завершён.');
            await waitFor(() => alpha.teleports()>alphaTeleports && distance(alpha.position(),tree)<3,
                'active participant gathers at verified square');
            await waitFor(() => alpha.has('Ничья на первом: MarketAlpha, MarketBeta') && alpha.has('Твоя награда: «Лучший разведчик»'),
                'tie and real scout award');
            assert(!alpha.has('Твоя награда: «Хранитель»'));
            await waitFor(() => alpha.particles.filter(p => distance(p,board)<6).length>=8,'short particle scene');
            assert.deepEqual(gamma.position(),outsiderPosition);
            assert.equal(gamma.teleports(),outsiderTeleports);
            assert(!gamma.has('Фестиваль завершён') && !gamma.titles.some(title => title.includes('Итоги фестиваля')));

            beta = guest(port,'MarketBeta');
            await waitFor(() => beta.ready() && distance(beta.position(),tree)<3 && beta.has('Твоя награда: «Хранитель»'),
                'offline ranked guest returns and sees award');
            assert(distance(alpha.position(),beta.position())>=1,'guests take separate standing spots');
            await stage(alpha,board,2);
            await alpha.use(board);
            await waitFor(() => alpha.shop.title.includes('Итоги у ёлки') && alpha.shop.items[42],'finale board menu');
            const menuText = slot => JSON.stringify(alpha.shop.items[slot]);
            assert(menuText(9).includes('1. MarketAlpha') && menuText(9).includes('Очки победы: 1'));
            assert(menuText(10).includes('1. MarketBeta') && menuText(10).includes('Очки победы: 1'));
            assert(menuText(38).includes('MarketAlpha') && !menuText(38).includes('MarketBeta'));
            assert(menuText(42).includes('MarketBeta') && !menuText(42).includes('MarketAlpha'));
            await waitFor(() => alpha.has('Лобби открыто.'),'explicit lobby transition after scene');
            alpha.click(49);
            await waitFor(() => alpha.has('Ты в лобби') && Math.abs(alpha.position().z+1726.5)<5,'return button at steward');
            await stage(gamma,board,2);
            await gamma.use(board);
            await waitFor(() => gamma.shop.title.includes('Итоги у ёлки') && gamma.shop.items[42],'late guest can read board');
            const beforeLateClick = gamma.teleports();
            gamma.click(49);
            await sleep(500);
            assert.equal(gamma.teleports(),beforeLateClick,'late guest has no participant return');
            assert(!JSON.stringify(gamma.shop.items[49] ?? {}).includes('В лобби'));

            await control('ny event start 30','Фестиваль запущен.');
            await waitFor(() => !gamma.find(board) && gamma.shop.id===null,'new festival removes old marker and menu');
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => alpha.balance()===0 && JSON.stringify(alpha.shop.items[23]).includes('Очки победы: 0'),
                'fresh economy and points');
            const end = alpha.messages.length;
            await control('ny event end','Фестиваль завершён.');
            await waitFor(() => alpha.has('Очков победы нет',end),'zero-point session has no champion');
            await stage(alpha,board,2);
            await alpha.use(board);
            await waitFor(() => alpha.shop.items[42] && alpha.shop.title.includes('Итоги у ёлки'),'clean final board');
            assert(menuText(38).includes('Награда не присуждена') && menuText(42).includes('Награда не присуждена'));
            await control('ny event reset','Фестиваль сброшен.');
            await waitFor(() => !alpha.find(board) && alpha.shop.id===null,'reset clears finale UI and pending scene');
            console.log('FINALE PASS tie and scores, real awards, safe collection and reconnect, outsider, return, fresh festival and zero points');
            return;
        }
        if (mode==='tactics') {
            const fort = {x:1780.5,y:86,z:-1453.5};
            const book = {x:1684.5,y:69,z:-1705.5};
            const cache = {x:1628.5,y:66,z:-1607.5};
            const stand = {x:1690.5,y:72,z:-1582.5};
            const waitClick = () => sleep(375);
            await stage(beta,fort,0);
            await control('ny event setbase MarketBeta','Точка сохранена: bases.');
            await control('ny event start 300','Фестиваль запущен.');
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => alpha.balance()===0,'new buyer balance');
            assert(JSON.stringify(alpha.shop.items[23]).includes('Очки победы: 0'));
            assert(JSON.stringify(alpha.shop.items[19]).includes('Цена: 2 монеты'));
            assert(JSON.stringify(alpha.shop.items[25]).includes('Цена: 2 монеты'));
            alpha.click(19);
            await waitFor(() => alpha.has('Подсказка доступна только'),'no target, no charge');
            await waitClick();
            alpha.click(25);
            await waitFor(() => alpha.has('владельцу базы'),'no base, no charge');
            assert.equal(alpha.balance(),0);
            alpha.dismiss();

            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()===0,'owner starts without funds');
            beta.click(25);
            await waitFor(() => beta.has('Не хватает монет'),'shield price enforced');
            assert.equal(beta.balance(),0);
            beta.dismiss();
            await stage(beta,fort,1);
            await beta.use(fort);
            await waitFor(() => beta.wallet()===2,'base coins');
            for (const [id,label] of [['fox-1','ЛАКИ 3.1:'],['berry-1','ЛАКИ 1.1:']]) {
                await stage(beta,points[id]);
                await sleep(600);
                await beta.use(points[id]);
                await waitFor(() => beta.has(label),id+' grant acknowledged before travel');
            }
            await waitFor(() => beta.wallet()>=7,'owner has a tactical budget');

            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()>=7,'funded owner menu');
            const preShield = beta.balance();
            beta.click(25);
            beta.click(25);
            await waitFor(() => beta.has('Щит базы оплачен') && beta.balance()===preShield-2,'single purchase despite double click');
            await waitClick();
            beta.click(25);
            await waitFor(() => beta.has('Щит уже взведён'),'cannot stack a shield');
            assert.equal(beta.balance(),preShield-2);
            beta.dismiss();

            await stage(alpha,fort,1);
            await control('ny event raid 5','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 5'),'raid starts',16000);
            await alpha.use(fort);
            await waitFor(() => beta.has('Твой щит отразил кражу'),'bought shield blocks a real raid');
            assert.equal(beta.wallet(),preShield-2);
            await control('ny event lobby','Лобби открыто.');
            await waitFor(() => !beta.find(trader),'ordinary pause has no vendor');
            await stage(alpha,book,0);
            await control('ny start','Сцена запущена.');
            await waitFor(() => alpha.has('Снег на крыше'),'quest opens inside intermission');
            await stage(beta,trader);
            await control('give MarketBeta minecraft:stick 1','Gave 1');
            await beta.use(trader);
            await waitFor(() => beta.balance()===preShield-2 && beta.amount('stick')===1,'quest merchant shows retained balance');
            assert(JSON.stringify(beta.shop.items[19]).includes('купить'));
            beta.click(13);
            await waitFor(() => beta.has('Обычные товары после продолжения'),'wrong phase blocks ordinary goods');
            await waitClick();
            beta.click(19);
            beta.click(19);
            await waitFor(() => beta.has('фиолетовый камень') && beta.balance()===preShield-4,'private one-shot hint purchased');
            assert(!alpha.has('Подсказка: под заснеженным'));
            assert.equal(beta.amount('stick'),1);
            assert.equal(beta.amount('compass'),0);
            beta.client.end('relogin after hint');
            await control('list','MarketAlpha');
            beta = guest(port,'MarketBeta');
            await waitFor(() => beta.ready(),'buyer returns in the same round');
            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()===preShield-4 && JSON.stringify(beta.shop.items[19]).includes('перечитать бесплатно'),
                'purchase is retained after relog');
            beta.click(19);
            await waitFor(() => beta.has('фиолетовый камень'),'private hint can be reread');
            assert.equal(beta.balance(),preShield-4);

            await stage(alpha,cache,2);
            await alpha.use(cache);
            await waitFor(() => alpha.amount('amethyst_shard')===1,'quest chest gives one shard');
            await waitFor(() => !beta.find(trader) && beta.shop.id===null,'hint disappears when cache is taken');
            await stage(alpha,stand,2);
            await alpha.use(stand,0,2);
            await waitFor(() => alpha.has('Твой счёт: 1') && alpha.count('Осколок сдан')===1,'quest awards one point');
            await stage(alpha,book,0);
            await control('ny reset','Ворота закрыты');
            await control('ny start','Сцена запущена.');
            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()===preShield-4 && JSON.stringify(beta.shop.items[19]).includes('купить'),
                'new round replaces old hint offer');
            beta.click(19);
            await waitFor(() => beta.balance()===preShield-6,'new round can buy once');
            await control('ny reset','Ворота закрыты');
            await control('ny event start','Фестиваль продолжен.');
            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()===preShield-6,'resume keeps deductions');
            assert(JSON.stringify(beta.shop.items[23]).includes('Очки победы: 0'));
            await control('ny event reset','Фестиваль сброшен.');
            await control('ny event start 300','Фестиваль запущен.');
            await stage(beta,trader);
            await beta.use(trader);
            await waitFor(() => beta.balance()===0,'festival reset clears wallet and purchases');
            assert(JSON.stringify(beta.shop.items[25]).includes('Не хватает монет'));
            console.log('TACTICS PASS regular guests, correct phase, no target/base/funds, double clicks, purchased shield, private hint with relog, new round and reset');
            return;
        }
        if (mode==='raids') {
            const fort = {x:1780.5,y:86,z:-1453.5};
            const safe = {x:1697.5,y:72,z:-1566.5};
            gamma = guest(port,'MarketGamma');
            await waitFor(() => gamma.ready(),'third non-OP guest joined');
            await Promise.all([stage(beta,fort,0),stage(gamma,safe,0)]);
            await control('ny event setbase MarketBeta','Точка сохранена: bases.');
            await control('ny event setbase MarketGamma','Точка сохранена: bases.');
            await control('ny event start 300','Фестиваль запущен.');
            await Promise.all([stage(beta,fort,1),stage(gamma,safe,1),stage(alpha,fort,2)]);
            await Promise.all([beta.use(fort),gamma.use(safe)]);
            await waitFor(() => beta.wallet()===2 && gamma.wallet()===2,'two owners collect their base supplies');
            await alpha.use(fort);
            await waitFor(() => alpha.has('Рейд закрыт'),'base rejects theft before warning');
            await control('ny event raid 5','Рейд запланирован.');
            await alpha.use(fort);
            await waitFor(() => alpha.has('Рейд через'),'base still closed during warning');
            assert.equal(beta.wallet(),2);
            beta.sneak(true);
            await sleep(250);
            await beta.use(fort,0,2);
            await waitFor(() => beta.has('Щит базы взведён'),'owner arms shield using crouch and right click');
            beta.sneak(false);
            await waitFor(() => beta.has('Рейд открыт. До закрытия: 5'),'raid starts after warning',16000);
            await alpha.use(fort,1,2);
            await sleep(300);
            assert(!beta.has('Твой щит отразил'),'off hand cannot consume shield');
            await alpha.use(fort,0,2);
            await waitFor(() => beta.has('Твой щит отразил') && alpha.wallet()===0,'shield blocks transfer');
            assert.equal(beta.wallet(),2);
            await alpha.use(fort);
            await waitFor(() => alpha.has('Лимит кражи достигнут'),'blocked attacker spent the window');
            await waitFor(() => alpha.has('Время рейда вышло'),'five-second raid closes automatically');
            assert.equal(alpha.count('Рейд базы: +1 монета'),0);
            console.log('RAIDS PASS warning/expiry, offhand ignored, shield blocks one theft and spends attempt');

            await control('ny event raid 30','Рейд запланирован.');
            await stage(alpha,safe,2);
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 30'),'second raid opens',16000);
            await alpha.use(safe);
            await waitFor(() => alpha.has('Кража возможна только'),'protected market base resists during raid');
            await stage(alpha,fort,2);
            await control('give MarketBeta minecraft:bread 1','Gave 1');
            await waitFor(() => beta.amount('bread')===1,'ordinary item in owner inventory');
            const oldCoins = beta.wallet(), attackerCoins = alpha.wallet();
            await alpha.use(fort,0,2);
            await waitFor(() => beta.wallet()===oldCoins-1 && alpha.wallet()===attackerCoins+1,'exactly one coin moves');
            assert.equal(beta.amount('bread'),1);
            assert.equal(beta.count('украли одну фестивальную монету'),1);

            await stage(gamma,fort,-2);
            await gamma.use(fort);
            await waitFor(() => gamma.has('Лимит кражи достигнут'),'second attacker cannot farm same victim');
            beta.client.end('raid reconnect');
            await control('ny event lobby','Лобби открыто.');
            beta = guest(port,'MarketBeta');
            await waitFor(() => beta.ready() && beta.bars.some(text => text.includes('Лобби')),'owner reconnects during pause');
            const retained = beta.wallet();
            await control('ny event start','Фестиваль продолжен.');
            await stage(alpha,fort);
            await alpha.use(fort);
            await waitFor(() => alpha.messages.at(-1)?.includes('Рейд закрыт'),'pause canceled open raid');
            assert.equal(beta.wallet(),retained);
            assert.equal(beta.amount('bread'),1);
            const reopen = alpha.messages.length;
            await control('ny event raid 30','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 30',reopen),'raid reopens',16000);
            const since = alpha.messages.length;
            await alpha.use(fort);
            await waitFor(() => alpha.has('Лимит кражи достигнут',since),'victim cap survives pause and reconnect');
            await Promise.all([stage(alpha,fort,1),stage(beta,fort,2)]);
            await control('attribute MarketBeta minecraft:max_health base set 1','base value for attribute Max Health');
            await control('effect give MarketBeta minecraft:instant_health 1 4 true','Instant Health');
            await waitFor(() => beta.health()===1,'victim staged at one health');
            const beforeRescue = beta.teleports();
            alpha.attack(beta);
            await waitFor(() => beta.teleports()>beforeRescue && beta.has('можешь продолжать фестиваль'),'raid knockout returns victim safely');
            assert.equal(beta.amount('bread'),1);
            assert(beta.health()>0);
            await control('attribute MarketBeta minecraft:max_health base set 20','base value for attribute Max Health');

            await control('ny event reset','Фестиваль сброшен.');
            await waitFor(() => !alpha.find(fort),'base marker disappears on reset');
            await control('ny event start 300','Фестиваль запущен.');
            await stage(beta,fort,1);
            await beta.use(fort);
            await waitFor(() => beta.wallet()===2,'new festival has fresh base supplies');
            beta.sneak(true);
            await beta.use(fort);
            await waitFor(() => beta.count('Щит базы взведён')===1,'shield can be used after reset');
            beta.sneak(false);
            console.log('RAIDS PASS market protection, exact transfer, repeat cap, reconnect/pause, safe knockout, reset');
            return;
        }
        if (mode==='zones') {
            const raid = {x:1803.5,y:87,z:-1463.5};
            await stage(alpha,trader);
            await control('ny event start 300','Фестиваль запущен.');
            await alpha.use(trader);
            await waitFor(() => JSON.stringify(alpha.shop.items[4] ?? {}).includes('Рейд закрыт'),'closed raid in market guide');
            alpha.dismiss();
            await stage(alpha,coin);
            await alpha.use(coin);
            await waitFor(() => alpha.messages.some(text => /ЛАКИ 3\.1: \+[23] монет/.test(text)),'near coins');
            await stage(alpha,points['berry-1']);
            await alpha.use(points['berry-1']);
            await waitFor(() => alpha.messages.some(text => /ЛАКИ 1\.1: \+[34] монет/.test(text)),'far coins');
            await stage(alpha,raid);
            await sleep(600);
            assert(!alpha.find(raid),'closed raid has no loot');
            await control('ny event raid 30','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 30'),'raid opens after warning',16000);
            await alpha.use(raid,1,2);
            await sleep(300);
            assert.equal(alpha.count('Рейдовая добыча:'),0,'offhand must not grant');
            await alpha.use(raid,0,2);
            await waitFor(() => alpha.messages.some(text => /Рейдовая добыча: \+[67] монет/.test(text)),'raid coins');
            await stage(beta,raid,-2);
            await beta.use(raid);
            await waitFor(() => beta.count('Рейдовая добыча:')===1,'second guest eligible');
            await stage(beta,raid,1);
            await sleep(600);
            const beforeFight = beta.health();
            assert(Number.isFinite(beforeFight) && Number.isInteger(beta.entityId()));
            alpha.attack(beta);
            await waitFor(() => beta.health()<beforeFight,'active raid permits damage inside sphere');
            await Promise.all([stage(alpha,trader,1),stage(beta,trader,2)]);
            await sleep(800);
            const inMarket = beta.health();
            alpha.attack(beta);
            await sleep(600);
            assert(beta.health()>=inMarket,'market protected during active raid');
            await Promise.all([stage(alpha,raid,1),stage(beta,raid,2)]);
            await control('ny event raid off','Рейд закрыт.');
            await sleep(600);
            const closedRaid = beta.health();
            alpha.attack(beta);
            await sleep(600);
            assert(beta.health()>=closedRaid,'closed raid blocks damage');
            await waitFor(() => !alpha.find(raid),'reward hides when closed');
            await control('ny event raid 20','Рейд запланирован.');
            await waitFor(() => alpha.has('Рейд открыт. До закрытия: 20'),'raid opens after warning',16000);
            await alpha.use(raid,0,2);
            await waitFor(() => alpha.has('уже открыл'),'reopening does not reset raid claim');
            assert.equal(alpha.count('Рейдовая добыча:'),1);
            await stage(alpha,trader);
            await alpha.use(trader);
            await waitFor(() => JSON.stringify(alpha.shop.items[4] ?? {}).includes('Рейд открыт'),'open raid in market guide');
            console.log('ZONES PASS two non-OP guests, near/far/raid coins, guide and raid no refarm');
            return;
        }
        await stage(alpha,trader);
        await control('ny event start 300','Фестиваль запущен.');
        await alpha.use(trader,1,2);
        await sleep(300);
        assert.equal(alpha.shop.opens,0,'Off hand cannot open trader');
        await alpha.use(trader,0,2);
        await waitFor(() => alpha.balance()===0,'initial balance');
        assert.equal(alpha.shop.opens,1);
        for (const [slot,label,price] of [[11,'Снежки',2],[13,'Праздничный пирог',2],[15,'Горячий чай',3]]) {
            const icon = JSON.stringify(alpha.shop.items[slot]);
            assert(icon.includes(label) && icon.includes('Цена: '+price+' монеты'));
        }
        alpha.click(15);
        await waitFor(() => alpha.has('Не хватает монет'),'zero funds rejected');
        alpha.dismiss();

        await Promise.all([stage(alpha,coin,2),stage(beta,coin,-2)]);
        await alpha.use(coin,1,2);
        await sleep(300);
        assert.equal(alpha.count('ЛАКИ 3.1: +'),0);
        await Promise.all([alpha.use(coin,0,2),beta.use(coin,0,2)]);
        for (const player of [alpha,beta]) {
            await waitFor(() => player.count('ЛАКИ 3.1: +')===1,player.username+' one independent grant');
            await waitFor(() => player.particles.filter(p => p.x===coin.x && p.z===coin.z).length>=2,
                player.username+' animation');
        }
        await alpha.use(coin);
        await waitFor(() => alpha.has('уже открыл'),'repeat rejected');
        const firstCoins = player => Number(player.messages.find(text => text.includes('ЛАКИ 3.1: +')).match(/\+(\d+) монет/)[1]);
        const betaCoins = firstCoins(beta);
        assert(betaCoins>=2 && betaCoins<=3);
        console.log('MARKET PASS two guests click one block concurrently; both get one independent grant');

        await stage(alpha,supplies);
        await control('give MarketAlpha minecraft:dirt 2304','Gave 2304');
        await waitFor(() => alpha.amount('dirt')===2304,'full player inventory');
        await alpha.use(supplies);
        await waitFor(() => alpha.has('Попытка сохранена'),'full inventory protects opening');
        assert.equal(alpha.amount('bread'),0);
        await control('clear MarketAlpha minecraft:dirt','Removed 2304');
        await alpha.use(supplies,0,2);
        await waitFor(() => alpha.amount('bread')===2 && alpha.has('ЛАКИ 3.2: получено'),'retry supplies');
        await stage(alpha,extraBread);
        await alpha.use(extraBread);
        await waitFor(() => alpha.amount('bread')===6 && alpha.has('ЛАКИ 3.3: получено'),'far ordinary bread');
        await waitFor(() => alpha.rendered(extraBread,'Обычный','snowball','Хлеб'),'ordinary emblem and label');

        await stage(beta,trader);
        await control('give MarketBeta minecraft:dirt 2304','Gave 2304');
        await beta.use(trader);
        await waitFor(() => beta.balance()===betaCoins && beta.amount('dirt')===2304,'full buyer sees unchanged balance');
        beta.click(11);
        await waitFor(() => beta.has('Монеты сохранены'),'full buyer refused');
        assert.equal(beta.balance(),betaCoins);
        assert.equal(beta.amount('snowball'),0);
        beta.dismiss();
        await control('clear MarketBeta minecraft:dirt','Removed 2304');

        for (const [id,at] of Object.entries(points)) {
            const [region,n] = id.split('-');
            if (!n || region==='fox') continue;
            const number = {berry:1,pine:2,star:4,bell:5}[region];
            if (id==='bell-3') await sleep(6400);
            await stage(alpha,at);
            await alpha.use(at);
            await waitFor(() => alpha.has(`ЛАКИ ${number}.${n}: `),'award from '+id);
        }
        assert.equal(alpha.messages.filter(text => /ЛАКИ [1-5]\.[1-3]:/.test(text)).length,15);
        assert.equal(alpha.amount('bread'),20);
        console.log('MARKET PASS all 15 live clicks, inventory retry and timed effects');

        await stage(alpha,trader);
        await alpha.use(trader);
        await waitFor(() => alpha.balance()>=10,'wallet after coin points');
        const beforePause = alpha.balance();
        await control('ny event lobby','Лобби открыто.');
        await waitFor(() => alpha.shop.id===null && !alpha.find(trader),'pause closes UI and hides trader');
        await control('ny event start','Фестиваль продолжен.');
        await alpha.use(trader);
        await waitFor(() => alpha.balance()===beforePause,'resume retains wallet');
        alpha.click(11,1);
        alpha.click(13,2);
        alpha.click(15,6);
        alpha.click(-999,5,0);
        alpha.click(11,5,1);
        alpha.click(-999,5,2);
        await sleep(350);
        assert.equal(alpha.balance(),beforePause);
        assert.equal(alpha.amount('snowball')+alpha.amount('potion')+alpha.amount('pumpkin_pie'),0);
        for (const [slot,material,count,price,receipt] of [
            [11,'snowball',4,2,'Снежки куплены.'], [13,'pumpkin_pie',1,2,'Пирог куплен.'], [15,'potion',1,3,'Чай куплен.']
        ]) {
            await sleep(350);
            const before = alpha.balance();
            alpha.click(slot); alpha.click(slot,0,1);
            await waitFor(() => alpha.amount(material)===count && alpha.balance()===before-price && alpha.has(receipt),'buy '+material);
            await sleep(350);
            const since = alpha.messages.length;
            alpha.click(slot);
            await waitFor(() => alpha.has('Ты уже купил',since),'duplicate product refused');
            assert.equal(alpha.count(receipt),1);
        }
        const beforeExchange = alpha.balance();
        alpha.dismiss();
        await stage(alpha,points.shop);
        const old = points.shop;
        alpha.client.write('block_place',{hand:0,location:{x:Math.floor(old.x),y:old.y-1,z:Math.floor(old.z)},direction:1,
            cursorX:0.5,cursorY:1,cursorZ:0.5,insideBlock:false,worldBorderHit:false,sequence:1});
        await waitFor(() => alpha.has('Обмен: −3 монеты, +1 очко.'),'legacy physical exchange');
        await stage(alpha,trader);
        await alpha.use(trader);
        await waitFor(() => alpha.balance()===beforeExchange-3,'legacy debit shared in UI');

        await control('ny event end','Фестиваль завершён.');
        await waitFor(() => alpha.shop.id===null && alpha.has('Фестиваль · очки: 1 · монеты: '+(beforeExchange-3)),
            'final score and balance retained');
        await control('ny event reset','Фестиваль сброшен.');
        await control('ny event start','Фестиваль запущен.');
        await stage(alpha,trader);
        await alpha.use(trader);
        await waitFor(() => alpha.balance()===0,'new session clears balance');
        await stage(alpha,coin);
        const count = alpha.count('ЛАКИ 3.1: +');
        await alpha.use(coin);
        await waitFor(() => alpha.count('ЛАКИ 3.1: +')===count+1,'next session allows same point');
        await stage(alpha,trader);
        console.log('MARKET PASS protected three-product menu, pause/resume, legacy exchange, final and reset');
    } finally {
        alpha?.client.end('test complete');
        beta?.client.end('test complete');
        gamma?.client.end('test complete');
        if (server.exitCode===null && !server.killed) command('stop');
        try {
            assert.equal(await stopped,0,'Paper clean shutdown');
        } finally {
            clearTimeout(timer);
        }
        console.log(cwd);
    }
}

if (require.main === module) main().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
module.exports = { guest, waitFor, reservePort };


