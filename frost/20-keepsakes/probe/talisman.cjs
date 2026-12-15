// Isolated Deep Winter fixture only. Inspect the menu on each client and the real inventory on the server.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async function talisman({names,profiles,guestInput,command,tp,inv,data,logout,stop,start,launch,give,health}){
    assert.equal(names.length,2);
    const [a,b]=names;
    const gem='minecraft:diamond',tool='minecraft:diamond_pickaxe',bird='luckygroundwork:mockingbird';
    const home='1680.5 66 -1570.5';
    const empty=s=>s.count===0;
    const single=(s,id)=>s.count===1 && s.id===id;
    const both=v=>single(v.left,gem) && single(v.right,tool);
    const toolName='Зуб бобра';
    let capacity=2;
    // Keep console input ASCII on Windows. The JSON component is decoded by Minecraft.
    const title=JSON.stringify(JSON.stringify({text:toolName}).replace(/[^\x00-\x7f]/g,c=>
        '\\u'+c.charCodeAt(0).toString(16).padStart(4,'0')));
    const named=tool+'[minecraft:custom_name='+title+',minecraft:damage=7,'+
        'minecraft:enchantments={levels:{"minecraft:efficiency":6,"minecraft:unbreaking":3}}]';

    async function view(who){
        await guestInput(who,'talisman-state');
        return JSON.parse(fs.readFileSync(path.join(profiles,who,'talisman-view.json'),'utf8'));
    }
    async function read(who,expected,description){
        const deadline=Date.now()+12000;
        let v;
        do{
            v=await view(who);
            if(expected(v))return v;
            await sleep(180);
        }while(Date.now()<deadline);
        throw Error(description+' for '+who+': '+JSON.stringify(v));
    }
    async function open(who,expected=()=>true){
        await guestInput(who,'talisman-open');
        return read(who,v=>v && v.capacity===capacity && expected(v),'Talisman did not open or sync');
    }
    const closed=who=>read(who,v=>v===null,'Talisman stayed open');
    async function close(who){
        await guestInput(who,'close');
        await closed(who);
    }
    async function refused(who){
        await guestInput(who,'talisman-open');
        await sleep(900);
        assert.equal(await view(who),null,'Talisman unexpectedly available');
    }
    async function click(who,index,twice=false){
        if(twice)await guestInput(who,'talisman-click '+index+' twice');
        else{
            await sleep(350); // Allow the real client button to refresh after network sync.
            await guestInput(who,'talisman-press '+index);
        }
        await sleep(600);
    }
    const here=(who,x)=>tp(who,x+'.5 155 -1650.5');
    async function clear(who){
        await command('clear '+who);
        assert.match(await inv(who),/entity data: \[\]/);
    }
    function checkTool(stack){
        assert(single(stack,tool));
        assert.equal(stack.name,toolName);
        assert.equal(stack.damage,7);
        assert(stack.enchanted,'tool lost enchantments');
    }

    await command('effect clear @a');
    await command('gamerule keepInventory false');
    await command('gamerule doImmediateRespawn true');
    await command('gamerule doMobSpawning false');
    await command('weather clear');
    await command('time set day');
    await command('clear @a');
    await command('forceload add 1720 -1658 1748 -1643');
    await tp(a,home);
    await tp(b,'1677.5 66 -1572.5');
    await sleep(2200);
    await command('fill 1720 154 -1658 1748 154 -1643 stone',/Successfully filled/);

    // Writing directly to a disabled button must be harmless even for a loaded container.
    await give(a,'minecraft:shulker_box[minecraft:container=[{slot:0,item:{id:"minecraft:diamond",count:32}}]]');
    const before=(await inv(a)).split('entity data: ').at(-1);
    const box=await open(a,v=>v.hand.id==='minecraft:shulker_box');
    assert(!box.accepts && !box.wait && empty(box.left) && empty(box.right));
    await click(a,0,true);
    const blocked=await view(a);
    assert(empty(blocked.left) && empty(blocked.right));
    assert.equal((await inv(a)).split('entity data: ').at(-1),before);
    await close(a);
    await clear(a);
    console.log('FROST TALISMAN CONTAINER PASS filled shulker rejected by server');

    await give(a,gem+' 4');
    await open(a,v=>v.hand.count===4 && v.accepts && !v.wait);
    await click(a,0,true);
    await read(a,v=>v && single(v.left,gem) && v.hand.count===3 && empty(v.right),'split one unit');
    assert.match(await data(a,'SelectedItem'),/count: 3\b/);
    await close(a);
    await clear(a);
    await give(a,named);
    const preview=await open(a,v=>v.hand.id===tool && v.accepts);
    checkTool(preview.hand);
    await click(a,1);
    const sealed=await read(a,v=>v && both(v) && empty(v.hand),'two occupied slots');
    checkTool(sealed.right);
    assert.doesNotMatch(await inv(a),/minecraft:diamond/);
    await close(a);
    await give(a,bird);
    await guestInput(a,'talisman-key');
    await read(a,v=>v && both(v) && single(v.hand,bird),'K did not open the saved items');
    await guestInput(a,'talisman-clean');
    await sleep(1000);
    await guestInput(a,'talisman-photo');
    await sleep(1100);
    assert(fs.existsSync(path.join(profiles,a,'screenshots','talisman.png')));
    const other=await open(b);
    assert(empty(other.left) && empty(other.right),'private items leaked');
    await click(b,2,true);
    assert.doesNotMatch(await inv(b),/minecraft:diamond/);
    await close(b);
    assert(both(await view(a)));
    console.log('FROST TALISMAN SEAL PASS one of four, named enchanted tool, separate menus, no double deposit');

    await command('frost pause',/FROST PAUSE START/);
    await closed(a);
    await refused(a);
    assert(!(await inv(a)).includes(bird),'item leaked into lodge');
    await command('frost resume',/FROST PAUSE END/);
    await sleep(1300);
    const restored=await open(a,v=>both(v) && single(v.hand,bird));
    checkTool(restored.right);
    await close(a);
    await clear(a);
    await give(a,'minecraft:dirt 2304');
    assert.equal((await inv(a)).split('minecraft:dirt').length-1,36);
    await open(a,both);
    await click(a,3,true);
    await read(a,v=>v && both(v) && v.reason===2,'inventory-full refusal');
    assert.doesNotMatch(await inv(a),/minecraft:diamond_pickaxe/);
    await close(a);
    await clear(a);
    await give(a,bird);
    console.log('FROST TALISMAN LOBBY PASS closed during pause, restored slots, no spill into full inventory');

    // Outside the shelter a player must stay put. Force an early click before the UI enables it.
    await here(b,1742);
    await give(b,'minecraft:emerald 2');
    await sleep(1150);
    await open(b,v=>v.wait>0 && v.hand.count===2);
    await click(b,0,true);
    const early=await view(b);
    assert(early.wait>0 && empty(early.left) && early.hand.count===2);
    await here(b,1738);
    await closed(b);
    await sleep(800);
    await open(b,v=>v.wait>0 && v.hand.count===2);
    await read(b,v=>v && v.wait===0 && empty(v.left),'stationary timer');
    await click(b,0);
    await read(b,v=>v && single(v.left,'minecraft:emerald') && v.hand.count===1,'delayed deposit');
    // Attribute damage to another player. The server must close both players' menus.
    await here(a,1736);
    await sleep(1000);
    await open(a,both);
    const hp=await health(b);
    const gameTime=async()=>Number((await command('time query gametime',/The time is/)).match(/The time is (\d+)/)[1]);
    await command('damage '+b+' 3 minecraft:player_attack by '+a);
    const hit=await gameTime();
    await closed(a);
    await closed(b);
    assert(await health(b)<hp,'damage did not reach player');
    await refused(a);
    await refused(b);
    await tp(b,'1677.5 66 -1572.5');
    await sleep(850);
    await refused(b);
    console.log('FROST TALISMAN FIELD PASS early click denied, movement closes menu, PvP locks both players and follows victim to spawn');

    await here(a,1728);
    await sleep(1000);
    await command('kill '+a,new RegExp('Killed '+a));
    await sleep(2200);
    assert(await health(a)>0);
    assert.doesNotMatch(await inv(a),/minecraft:diamond|luckygroundwork:mockingbird/);
    const item=id=>'@e[type=minecraft:item,nbt={Item:{id:"'+id+'"}}]';
    await command('execute if entity '+item(bird)+' unless entity '+item(gem)+' unless entity '+item(tool)+
        ' run say TALISMAN_DROP_OK',/TALISMAN_DROP_OK/);
    const afterDeath=await open(a,both);
    checkTool(afterDeath.right);
    await close(a);
    console.log('FROST TALISMAN DEATH PASS ordinary whistle dropped, two keepsakes intact after respawn');

    for (const who of names)await logout(who);
    await stop();
    capacity=1; // The fixture starts the second server with -Dfrost.talismans=1.
    await start();
    await Promise.all(names.map(who=>launch(who)));
    await sleep(3500);
    const afterRestart=await open(a,both);
    checkTool(afterRestart.right);
    await click(a,2,true);
    await read(a,v=>v && empty(v.left) && single(v.right,tool),'first withdrawal after restart');
    await click(a,3,true);
    await read(a,v=>v && empty(v.left) && empty(v.right),'second withdrawal after restart');
    await close(a);
    const returned=await inv(a);
    assert.equal(returned.split('"'+gem+'"').length-1,1);
    assert.equal(returned.split('"'+tool+'"').length-1,1);
    assert.match(await data(a,'SelectedItem'),/count: 1\b/);
    assert.match(returned,/minecraft:efficiency/);
    assert.match(returned,/minecraft:unbreaking/);
    await open(a,v=>empty(v.left) && empty(v.right));
    await click(a,1,true);
    assert(empty((await view(a)).right),'disabled slot accepted a deposit');
    await click(a,2,true);
    assert.equal((await inv(a)).split('entity data: ').at(-1),returned.split('entity data: ').at(-1));
    await close(a);
    console.log('FROST TALISMAN RESTART PASS recovered once with reduced capacity, tool data intact, disabled slot refused deposit');

    // A real atlas retains its page number and private marker through a second death.
    await clear(a);
    await give(a,'luckygroundwork:field_atlas');
    await sleep(700);
    async function atlas(check){
        const deadline=Date.now()+9000;
        do {
            await guestInput(a,'atlas-state');
            const page=JSON.parse(fs.readFileSync(path.join(profiles,a,'atlas-view.json'),'utf8'));
            if(page && check(page))return page;
            await sleep(150);
        }while(Date.now()<deadline);
        throw Error('Atlas did not sync');
    }
    await guestInput(a,'atlas-open');
    await atlas(p=>p.pins.length===0);
    await guestInput(a,'atlas-label '+Buffer.from('Север').toString('hex'));
    await guestInput(a,'atlas-save');
    const paper=await atlas(p=>p.pins.some(pin=>pin.label==='Север'));
    await guestInput(a,'atlas-close');
    await open(a,v=>v.accepts && v.hand.id==='luckygroundwork:field_atlas');
    await click(a,0);
    await read(a,v=>v && single(v.left,'luckygroundwork:field_atlas') && empty(v.hand),'seal atlas');
    await close(a);
    await here(a,1723);
    await sleep(900);
    await command('kill '+a,new RegExp('Killed '+a));
    await sleep(2400);
    await open(a,v=>single(v.left,'luckygroundwork:field_atlas'));
    await click(a,0);
    await read(a,v=>v && empty(v.left) && single(v.hand,'luckygroundwork:field_atlas'),'withdraw atlas');
    await close(a);
    await sleep(650);
    await guestInput(a,'atlas-open');
    const restoredPage=await atlas(p=>p.id===paper.id);
    assert.deepEqual(restoredPage.pins,paper.pins);
    await guestInput(a,'atlas-close');
    console.log('FROST TALISMAN ATLAS PASS same private page and marker after a second death');
    // The survivor should regain access without dying, with their original item.
    const deadline=Date.now()+35000;
    while(await gameTime()<hit+601){
        assert(Date.now()<deadline,'world clock did not advance after restart');
        await sleep(500);
    }
    await open(b,v=>single(v.left,'minecraft:emerald') && empty(v.right));
    await close(b);
    console.log('FROST TALISMAN RECOVERY PASS second player regained private access after lock expired');
    for (const who of names)await logout(who);
};
