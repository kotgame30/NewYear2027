// Run only in Test-Winter's isolated two-client world.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {setTimeout:sleep}=require('node:timers/promises');

module.exports=async({names,profiles,guestInput,command,tp,logout,clientLines,find,lines})=>{
    const [a,b]=names;
    for(const who of names)fs.writeFileSync(path.join(profiles,who,'privacy-probe'),'');
    await command('gamerule announceAdvancements',/announceAdvancements is currently set to: false/);
    await command('gamerule doImmediateRespawn false');
    await command('gamerule doMobSpawning false');
    await command('effect clear @a');
    const notices=()=>clientLines.filter(s=>s.includes('FROST NOTICE '));
    const capture=async name=>{
        await guestInput(a,'trust-photo '+name);
        await sleep(600);
        assert(fs.existsSync(path.join(profiles,a,'screenshots',name+'.png')));
    };
    for(const id of ['minecraft:story/smelt_iron','naturalist:husbandry/feed_bear_honeycomb','travelersbackpack:backpack_tanks']){
        for(const who of names)await guestInput(who,'talisman-clean');
        await command('advancement grant '+a+' only '+id,/Granted/);
        await command('execute if entity @a[name='+a+',advancements={'+id+'=true}] run say SAVED',/SAVED/);
        await sleep(750);
        for(const who of names){
            const from=clientLines.length;
            await guestInput(who,'privacy-toast');
            await find(new RegExp(who+'.*FROST TOAST '+(who===a)),from,3,clientLines);
        }
        await capture(id.split(':')[0]);
        assert(!notices().some(s=>s.includes('chat.type.advancement.')));
        console.log('FROST PRIVACY PASS personal toast only '+id);
    }
    await guestInput(a,'privacy-page');
    await sleep(650);
    await capture('page');
    await guestInput(a,'close');
    await command('frost awards show',/FROST AWARDS show/);
    await command('say CHAT_OK',/CHAT_OK/);
    await sleep(600);
    assert(!notices().some(s=>s.includes('Итоги вечера')));
    assert(names.every(who=>notices().some(s=>s.includes(who)&&s.includes('CHAT_OK'))));
    await command('forceload add 1720 -1658 1748 -1643');
    await command('fill 1720 154 -1658 1748 154 -1643 stone',/Successfully filled/);
    await tp(a,'1723.5 155 -1650.5');
    await tp(b,'1725.5 155 -1650.5');
    await command('item replace entity '+a+' weapon.mainhand with minecraft:stick[minecraft:custom_name=\'{"text":"PRIVATE_TEST"}\']',/Replaced/);
    await sleep(1200);
    await command('damage '+b+' 100 minecraft:player_attack by '+a);
    await sleep(2200);
    await guestInput(b,'privacy-death');
    assert(clientLines.some(s=>s.startsWith('['+b+'] FROST PRIVATE DEATH ')&&s.includes('PRIVATE_TEST')),
        'private screen should contain the original item');
    const death=notices().filter(s=>s.includes('death.attack.'));
    assert(!lines.some(s=>s.includes(b)&&s.includes('PRIVATE_TEST')),'server broadcast should be anonymous about equipment');
    assert(names.every(who=>death.some(s=>s.startsWith('['+who+']')&&s.includes(a)&&s.includes(b))));
    assert(!death.some(s=>/PRIVATE_TEST|show_item|death\.attack\.player\.item/.test(s)));
    console.log('FROST PRIVACY PASS public death omits item, console awards private, ordinary chat available');
    for(const who of names)await logout(who);
};
