const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const readline = require('node:readline');
const { spawn } = require('node:child_process');
const { setTimeout: sleep } = require('node:timers/promises');
const { guest,waitFor,reservePort } = require('../../src/test/market-smoke.cjs');
const [cwd,java,paper,cx,cz,modules] = process.argv.slice(2);
const data=require(path.join(modules,'minecraft-data'))('1.21.11');
const countVoice=(client,id)=>client.receivedSounds.filter(p=>JSON.stringify(p.sound).includes('newyeargate:voice.'+id)).length;
const flag=(client,slot,name)=>JSON.stringify(client.shop.items[slot] ?? {}).includes(name);

function points(name) {
    return Object.fromEntries(fs.readFileSync(path.join(cwd,name),'utf8').trim().split(/\r?\n/).slice(1).map(row=>{
        const [id,x,y,z]=row.split('\t');
        return [id,{x:+x,y:+y,z:+z}];
    }));
}

async function main() {
    const fixture=path.resolve(cwd);
    assert.equal(path.dirname(fixture),path.resolve(__dirname,'..','..','build'));
    assert.match(path.basename(fixture),/^map-lobby-/);
    const port=await reservePort();
    const server=spawn(java,['-Xms256m','-Xmx2g','-Dfile.encoding=UTF-8','-jar',paper,'--port',port,'nogui'],{cwd});
    const closed=new Promise((resolve,reject)=>{server.on('error',reject); server.on('close',resolve);});
    const deadline=setTimeout(()=>server.kill(),165000);
    const logs=[], clients=[];
    for (const stream of [server.stdout,server.stderr]) readline.createInterface({input:stream}).on('line',line=>{
        logs.push(line);
        if (/MAP |Done \(|ERROR|Фестиваль завершён/.test(line)) console.log(line);
    });
    const send=text=>server.stdin.write(text+'\n','utf8');
    const seen=(text,start=0)=>logs.slice(start).some(line=>line.includes(text));
    async function control(text,reply) {
        const start=logs.length;
        send(text);
        await waitFor(()=>seen(reply,start),reply,15000);
    }
    function connect(name) {
        const client=guest(port,name);
        client.receivedSounds=[];
        client.packs=[];
        client.client.on('sound_effect',packet=>client.receivedSounds.push(packet));
        client.client.on('add_resource_pack',packet=>client.packs.push(packet));
        clients.push(client);
        return client;
    }
    async function stage(player,at,offset=2) {
        const old=player.teleports();
        send('tp '+player.username+' '+at.x+' '+at.y+' '+(at.z+offset));
        await waitFor(()=>player.teleports()>old,player.username+' fixture position');
    }
    function frame(player) {
        assert(player.shop.title.includes('❄'),'consistent winter title');
        assert.equal(player.shop.items[0]?.itemId,data.itemsByName.light_blue_stained_glass_pane.id);
        assert.equal(player.shop.items[7]?.itemId,data.itemsByName.light_blue_stained_glass_pane.id);
    }
    function shortSound(packets,volume) {
        return packets.some(p=>Math.abs(p.volume-volume)<0.001 && !JSON.stringify(p.sound).includes('newyeargate:voice.'));
    }

    try {
        await waitFor(()=>seen('Done ('),'Paper boot',65000);
        await control('villagebuilder lobby '+cx+' '+cz,'MAP DONE lobby');
        const {npc}=points('lobby-points.tsv');
        const market=points('market-points.tsv'), coin=market['fox-1'], trader=market['pilot.merchant'];
        let alpha=connect('WinterGuest');
        const outsider=connect('WinterOutsider');
        await waitFor(()=>alpha.ready() && outsider.ready(),'two guests without pack');
        assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'ops.json'),'utf8')),[]);
        await stage(alpha,npc);
        await alpha.use(npc,0,2);
        await waitFor(()=>flag(alpha,13,'Готов'),'existing readiness slot');
        frame(alpha);
        const first=alpha.receivedSounds.length;
        alpha.click(13); alpha.click(13);
        await waitFor(()=>flag(alpha,13,'Готов ✓') && shortSound(alpha.receivedSounds.slice(first),0.28),'one quiet confirmation');
        assert.equal(alpha.receivedSounds.slice(first).filter(p=>Math.abs(p.volume-0.28)<0.001).length,1);
        assert.equal(countVoice(alpha,'gate'),0); assert.equal(alpha.receivedSounds.slice(first).filter(p=>JSON.stringify(p.sound).includes('newyeargate:cue.ok')).length,1);
        await control('ny event launch 150','Отсчёт запущен');
        await waitFor(()=>alpha.titles.some(text=>text.includes('Ворота открываются')) && countVoice(alpha,'gate')===1,
            'gate title and one optional identifier');
        assert(shortSound(alpha.receivedSounds,0.38));
        await waitFor(()=>alpha.has('Маршрут · Короткий'),'normal play opens with no pack');
        assert.equal(countVoice(outsider,'gate'),0);

        await stage(alpha,coin);
        await alpha.use(coin);
        await waitFor(()=>alpha.wallet()>=2,'normal festive loot');
        await stage(alpha,trader);
        await alpha.use(trader);
        await waitFor(()=>flag(alpha,11,'Снежки') && flag(alpha,22,'Баланс:'),'original merchant slots');
        frame(alpha);
        const purchase=alpha.receivedSounds.length;
        alpha.click(11);
        alpha.click(11);
        await waitFor(()=>alpha.has('Снежки куплены.') && shortSound(alpha.receivedSounds.slice(purchase),0.28),
            'quiet success on actual purchase');
        assert.equal(countVoice(alpha,'raid'),0); assert.equal(alpha.receivedSounds.slice(purchase).filter(p=>JSON.stringify(p.sound).includes('newyeargate:cue.ok')).length,1);
        alpha.dismiss();

        const beforeRaid=alpha.receivedSounds.length;
        await control('ny event raid 5','Рейд запланирован.');
        await waitFor(()=>alpha.has('Рейд через 10 с.'),'visible advance warning'); assert.equal(countVoice(alpha,'raid'),0);
        await waitFor(()=>alpha.has('Рейд открыт. До закрытия: 5') && countVoice(alpha,'raid')===1,'raid voice only on actual opening',17000);
        assert(shortSound(alpha.receivedSounds.slice(beforeRaid),0.38));
        await waitFor(()=>alpha.has('Время рейда вышло'),'raid expires',10000);
        assert.equal(countVoice(alpha,'raid'),1);
        assert.equal(countVoice(outsider,'raid'),0);
        const finale=alpha.receivedSounds.length;
        await control('ny event end','Фестиваль завершён.');
        await waitFor(()=>alpha.has('Фестиваль завершён.') && countVoice(alpha,'finale')===1,'finale text and one optional voice');
        assert(shortSound(alpha.receivedSounds.slice(finale),0.38));
        assert.equal(countVoice(outsider,'finale'),0);
        await waitFor(()=>alpha.has('Лобби открыто.'),'finale wraps');
        const logout=logs.length;
        alpha.client.end('relogin after final cue');
        await waitFor(()=>seen('WinterGuest left the game',logout),'reconnect preparation');
        alpha=connect('WinterGuest');
        await waitFor(()=>alpha.ready() && alpha.has('Итоги прошлого фестиваля'),'rejoin only receives textual summary');
        assert.deepEqual(['gate','raid','finale'].map(id=>countVoice(alpha,id)),[0,0,0]);
        assert(clients.every(client=>client.packs.length===0),'server never offers or requires a resource pack');
        console.log('WINTER PASS unchanged slots, winter frame/title, cue.ok and quiet fallback once per double click, written warning before raid, gate/raid/finale once for the enrolled player, no pack offer or replay');
    } finally {
        for (const client of clients) client.client.end('test complete');
        if (server.exitCode===null && !server.killed) send('stop');
        try { assert.equal(await closed,0,'Clean shutdown'); } finally { clearTimeout(deadline); }
        console.log(cwd);
    }
}
main().catch(error=>{console.error(error); process.exitCode=1;});


