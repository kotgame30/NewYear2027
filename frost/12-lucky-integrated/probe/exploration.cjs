// Optional headless acceptance checks. Use only a disposable loopback test-local.ps1 fixture.
const assert=require('node:assert/strict');
const fs=require('node:fs');
const path=require('node:path');
const {setTimeout:sleep}=require('node:timers/promises');
const mc=require('minecraft-protocol');

module.exports=async function exploration({root,port,names,focus,start,stop,command,find,lines,pos,health,data,tp,spread}){
    const users=new Map();
    const waypoints=[];
    const [a,b]=names;
    const props=fs.readFileSync(path.join(root,'server.properties'),'utf8');
    assert.match(props,/^online-mode=false\r?$/m);
    assert.match(props,/^server-ip=127\.0\.0\.1\r?$/m);
    async function join(name){
        const from=lines.length;
        const client=mc.createClient({username:name,host:'127.0.0.1',port:Number(port),version:'1.21.8',auth:'offline'});
        users.set(name,client);
        client.messages=[];
        client.tracked=new Set();
        client.on('login',p=>{
            client.localId=p.entityId;
            client.reducedDebugInfo=p.reducedDebugInfo;
        });
        client.on('spawn_entity',p=>client.tracked.add(p.entityId));
        client.on('entity_destroy',p=>p.entityIds.forEach(id=>client.tracked.delete(id)));
        client.on('game_state_change',p=>{
            if(p.reason==='win_game')client.write('client_command',{actionId:'perform_respawn'});
        });
        client.on('error',e=>console.error(name,e.message));
        client.on('ping',p=>client.write('pong',p));
        client.on('chunk_batch_finished',()=>client.write('chunk_batch_received',{chunksPerTick:6}));
        client.on('position',p=>{
            client.write('teleport_confirm',{teleportId:p.teleportId});
            client.write('position_look',{x:p.x,y:p.y,z:p.z,yaw:p.yaw,pitch:p.pitch,
                flags:{onGround:true,hasHorizontalCollision:false}});
            client.write('player_loaded',{});
        });
        client.on('system_chat',p=>client.messages.push(JSON.stringify(p.content)));
        client.on('initialize_world_border',p=>client.border=[p.x,p.z,p.newDiameter]);
        client.on('declare_commands',p=>client.commands=p.nodes[p.rootIndex].children.map(i=>p.nodes[i].extraNodeData.name));
        client.on('tracked_waypoint',p=>waypoints.push(p));
        await find(new RegExp(name+' joined the game'),from,60);
    }
    const coords=async()=>JSON.parse((await pos(a)).replaceAll('d',''));
    async function checkWorld(key,center){
        for(let i=0;i<40;i++){
            if((await data(a,'Dimension')).includes('"'+key+'"')){
                await sleep(900);
                assert.deepEqual(users.get(a).border,[...center,1700],key+' client border');
                assert(await health(a)>0,'survived '+key);
                return;
            }
            await sleep(300);
        }
        throw Error('Did not arrive in '+key);
    }
    async function portalRun(){
        // A temporary frame on a disposable map, 70 blocks from the north-west edges.
        await command('gamerule playersNetherPortalDefaultDelay 1',/now set to: 1/);
        await command('forceload add 900 -2350',/Marked chunk/);
        await sleep(2500);
        await command('fill 899 144 -2350 902 148 -2350 obsidian',/Successfully filled/);
        await command('fill 900 145 -2350 901 147 -2350 nether_portal[axis=x]',/Successfully filled/);
        const observer=users.get(b), id=users.get(a).localId;
        await tp(a,'1685.5 66 -1571.5');
        for(let i=0;i<30 && !observer.tracked.has(id);i++)await sleep(100);
        assert(observer.tracked.has(id),'nearby guest visible at shelter');
        const distant=[];
        observer.on('packet',(p,m)=>{
            if(['entity_teleport','spawn_entity','sync_entity_position'].includes(m.name) &&
                p.entityId===id && Math.hypot(p.x-1680,p.z+1576)>200)distant.push(m.name);
        });
        await tp(a,'899.5 149 -2349.5');
        await sleep(1200);
        assert(!observer.tracked.has(id),'guest removed from tracking outside view distance');
        assert.deepEqual(distant,[],'distant coordinates sent to guest at shelter');
        console.log('FROST TRACKING PASS nearby guest removed after dispersal');
        await tp(a,'900.5 145 -2349.5');
        const normal=[1680.5,-1575.5], centered=[0,0];
        await checkWorld('minecraft:the_nether',normal);
        const [x,y,z]=await coords();
        assert(Math.hypot(x-900/8,z+2350/8)<26,'scaled Nether destination');
        await command('frost pause',/FROST PAUSE START/);
        await checkWorld('luckygroundwork:arena',centered);
        await command('frost resume',/FROST PAUSE END/);
        await checkWorld('minecraft:the_nether',normal);
        assert.deepEqual(await coords(),[x,y,z]);
        // Wait out portal cooldown on a solid platform above the portal.
        const nx=Math.floor(x), ny=Math.floor(y)+5, nz=Math.floor(z);
        await command('execute in minecraft:the_nether run fill '+[nx-1,ny,nz-1,nx+1,ny,nz+1].join(' ')+' obsidian',/Successfully filled/);
        await command('execute in minecraft:the_nether run fill '+[nx-1,ny+1,nz-1,nx+1,ny+3,nz+1].join(' ')+' air');
        const netherTp=height=>command('execute in minecraft:the_nether run tp '+a+' '+[x,height,z].join(' '),
            new RegExp('Teleported '+a));
        await netherTp(ny+1);
        await sleep(17000);
        await netherTp(y);
        await checkWorld('minecraft:overworld',normal);
        const [rx,,rz]=await coords();
        assert(rx>830.5 && rx<2530.5 && rz>-2425.5 && rz< -725.5,'return inside the border');
        console.log('FROST NETHER PASS return',rx,rz);
        await tp(a,'899.5 149 -2349.5');
        await sleep(17000);
        await command('setblock 907 145 -2350 end_portal',/Changed the block/);
        await tp(a,'907.5 145 -2349.5');
        await checkWorld('minecraft:the_end',centered);
        const [ex,,ez]=await coords();
        assert(Math.hypot(ex-100,ez)<5,'End arrival platform');
        const from=lines.length;
        users.get(a).end();
        await find(new RegExp(a+' left the game'),from);
        await join(a);
        await checkWorld('minecraft:the_end',centered);
        await command('frost pause',/FROST PAUSE START/);
        await checkWorld('luckygroundwork:arena',centered);
        await command('frost resume',/FROST PAUSE END/);
        await checkWorld('minecraft:the_end',centered);
        await sleep(17000);
        await command('execute at '+a+' run setblock ~ ~ ~ end_portal',/Changed the block/);
        await checkWorld('minecraft:overworld',normal);
        const [sx,,sz]=await coords();
        assert(Math.hypot(sx-1680,sz+1571)<5,'return to shared spawn from the End');
        console.log('FROST END PASS platform, reconnect, lobby and return to spawn');
    }
    try{
        await start();
        if(focus==='privacy'){
            return await require('./privacy.cjs')({root,names,users,join,start,stop,command,find,lines,pos,data,tp});
        }
        if(focus==='firework'||focus==='quiet'){
            await Promise.all(names.map(join));
            await command('effect give @a minecraft:resistance 90 4 true',/Applied effect/);
            await tp(b,'1189.5 68 -1308.5'); // 107 blocks from the opening
            const observer=users.get(b), sparks=[];
            observer.on('world_particles',p=>{
                if(p.particle.type==='firework' && p.x===1093.5 && p.z===-1356.5) sparks.push(p);
            });
            let seq=1;
            async function open(){
                await tp(a,'1093.5 64 -1356.5');
                await sleep(900);
                const from=observer.messages.length;
                const dig=status=>users.get(a).write('block_dig',{status,location:{x:1093,y:63,z:-1357},face:1,sequence:seq++});
                dig(0);
                await sleep(900);
                dig(2);
                await sleep(1300);
                assert.doesNotMatch(observer.messages.slice(from).join(' '),/1093|1357|1356/);
                await command('execute unless block 1093 63 -1357 lucky:lucky_block run say OPENED',/OPENED/);
            }
            await open();
            if(focus==='firework'){
                assert(sparks.every(p=>p.longDistance && p.alwaysShow));
                assert(sparks.some(p=>p.y<70));
                assert.equal(sparks.filter(p=>p.y===99 && p.amount>=100).length,1);
                sparks.length=0;
                await command('setblock 1093 63 -1357 lucky:lucky_block',/Changed the block/);
                await open();
            }else await find(/LUCKY COIN GRANT/,0);
            assert.equal(sparks.length,0);
            console.log('FROST SIGNAL PASS '+focus+' at 107 blocks, no coordinates in observer chat');
            return;
        }
        if(focus==='wild'||focus==='plus'){
            return await require('./wild.cjs')({names,focus,users,join,start,stop,command,find,lines,data,tp});
        }
        if(focus==='winter'||focus==='rotation'){
            return await require('./winter.cjs')({root,names,focus,users,join,start,stop,command,find,lines,data,tp});
        }
        if(focus==='warm'){
            const from=lines.length;
            const began=performance.now();
            await command('frost warmup start',/WARMUP running/);
            const result=await find(/WARMUP (complete|timeout|interrupted)/,from,2400);
            assert.match(result,/complete chunks=11556\/11556 pending=0/);
            await stop();
            console.log('FROST PREPARATION including stop, seconds='+Math.round((performance.now()-began)/1000));
            await start();
        }
        if(focus==='exploration'){
            await command('frost warmup start',/WARMUP running/);
            await command('frost warmup start',/WARMUP refused/);
            await command('frost warmup cancel',/WARMUP cancelled.*pending=0/);
            await command('frost warmup start',/WARMUP running/);
        }
        const from=lines.length;
        if(focus==='exploration'){
            // Let the observer finish the first chunk batch before the traveller arrives.
            await join(b);
            await sleep(1800);
            await Promise.all(names.filter(name=>name!==b).map(join));
        }else await Promise.all(names.map(join));
        await sleep(1200);
        assert.deepEqual(JSON.parse(fs.readFileSync(path.join(root,'ops.json'),'utf8')),[]);
        await command('frost warmup start',/WARMUP refused/);
        await command('execute if entity @e[type=minecraft:villager,tag=lucky_shelter_vendor]',/Test passed, count: 1$/);
        assert(!lines.some(l=>l.includes('UUID of added entity already exists: Villager')));
        if(focus!=='exploration')return await spread();
        await find(/WARMUP joined.*pending=0/,from);
        await command('gamerule locatorBar',/locatorBar is currently set to: false/);
        await command('gamerule reducedDebugInfo',/reducedDebugInfo is currently set to: true/);
        for(const client of users.values()){
            assert.equal(client.reducedDebugInfo,true);
            assert(client.commands.includes('frost'));
            for(const cmd of ['tp','teleport','data','seed','execute','locate','waypoint'])
                assert(!client.commands.includes(cmd),cmd+' should not be available to guests');
        }
        const guest=users.get(b);
        for(const cmd of ['tp '+a,'data get entity '+a+' Pos','seed','frost warmup start']){
            const from=guest.messages.length;
            guest.write('chat_command',{command:cmd});
            await sleep(550);
            assert.match(guest.messages.slice(from).join(' '),/command.unknown|command.context|unknown.command/i,cmd);
        }
        console.log('FROST PRIVACY PASS guest commands and locator rule');
        await portalRun();
        assert.deepEqual(waypoints,[]);
        await command('list',new RegExp('There are '+names.length+' of a max'));
        console.log('FROST EXPLORATION PASS');
    }finally{
        for(const client of users.values())client.end();
    }
};
