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
        if (!title.includes('Базы ·') && !title.includes('Зимняя лавка') && !title.includes('Зимнее лобби') && !title.includes('Бункер') && !title.includes('Мафия') && !title.includes('Итоги у ёлки') && !title.includes('Снежки') && !title.includes('Пульт')) return;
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
                && models.some(e => e.type===data.entitiesByName.item_display.id && itemId.test(e.text));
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
    const timer = setTimeout(() => server.kill(),['tree','events','snowballs'].includes(mode) ? 360000 : 200000);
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
        const star={x:1678.5,y:72,z:-1596.5};
        const solo=[{x:1680.5,y:72,z:-1587.5},{x:1693.5,y:72,z:-1585.5}];
        const group=[{x:1529.5,y:86,z:-1575.5},{x:1557.5,y:77,z:-1679.5}];
        const sounds=[];
        alpha.client.on('sound_effect',p=>sounds.push(p));
        const count=id=>sounds.filter(p=>JSON.stringify(p.sound).includes('newyeargate:cue.'+id)).length;
        const blocks=[];
        alpha.client.on('multi_block_change',p=>blocks.push(p));
        async function begin(players){
            await control('ny event start 300','Фестиваль запущен.');
            for(const p of players){
                await stage(p,trader);
                await p.use(trader);
                await waitFor(()=>p.balance()===0,'new member');
                p.dismiss();
            }
            await control('ny tree','Сцена ёлки запущена');
            await control('ny tree','Сцена недоступна');
            await control('ny event scenario tower 10','Событие недоступно');
        }
        async function collect(p,site){
            const offset=p.messages.length;
            await stage(p,site);
            await p.use(site,1);
            await sleep(350);
            assert(!p.has('Деталь получена',offset));
            await p.use(site,0,2);
            await waitFor(()=>p.has('Деталь получена',offset),'part acquired '+JSON.stringify(site));
        }
        async function install(p,n){
            const offset=p.messages.length;
            await stage(p,star);
            await p.use(star,0,2);
            await waitFor(()=>p.has('Установлено деталей: '+n+'/2',offset),'installed part '+n);
        }
        alpha.client.chat('/ny tree');
        await waitFor(()=>alpha.has('доступна ведущему'),'guest denied');
        await begin([alpha]);
        await collect(alpha,solo[0]);
        await install(alpha,1);
        await collect(alpha,solo[1]);
        await install(alpha,2);
        await waitFor(()=>alpha.wallet()===2 && !alpha.find(star),'solo payout');
        assert(blocks.length>0);
        assert.deepEqual(['dark','ok','lit','end'].map(count),[1,2,1,0]);
        assert.equal(sounds.filter(p=>Math.abs(p.volume-0.32)<0.001).length,2);
        await control('ny tree','Сцена недоступна');
        console.log('TREE PASS solo, guest denied, offhand and double, timed light packets, one bonus');
        await control('ny event reset','Фестиваль сброшен.');
        await begin([alpha,beta]);
        await collect(alpha,group[0]);
        await control('ny event lobby','Лобби открыто.');
        await sleep(2300);
        await control('ny event start','Фестиваль продолжен.');
        await install(alpha,1);
        await collect(beta,group[1]);
        await install(beta,2);
        await waitFor(()=>alpha.wallet()===2 && beta.wallet()===2,'team payout');
        assert.deepEqual(['dark','ok','lit','end'].map(count),[2,3,2,0]);
        console.log('TREE PASS distinct district contributions, pause, two winners');
        await control('ny event reset','Фестиваль сброшен.');
        await begin([alpha]);
        await stage(alpha,star);
        await waitFor(()=>alpha.find(star),'timeout target');
        await waitFor(()=>alpha.has('Свет восстановлен без бонуса') && !alpha.find(star),'180s natural expiry',196000);
        assert.equal(alpha.wallet(),0);
        assert.deepEqual(['dark','ok','lit','end'].map(count),[3,3,2,1]);
        console.log('CUES PASS dark=3 pickup=3 lit=2 timeout=1, no duplicates across pause/reset');
        await control('ny event scenario tower 10','Событие запущено');
        console.log('TREE PASS natural timeout, no payout, marker gone, next event accepted');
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




