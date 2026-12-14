const net=require('node:net');
const path=require('node:path');
const fs=require('node:fs');
const assert=require('node:assert/strict');
const {createInterface}=require('node:readline');
const {spawn}=require('node:child_process');
const {setTimeout:sleep}=require('node:timers/promises');
const [cwd,java,mode,clientRoot]=process.argv.slice(2);
async function main(){
    const portHolder=net.createServer();
    await new Promise((resolve,reject)=>{portHolder.once('error',reject);portHolder.listen(0,'127.0.0.1',resolve);});
    const port=portHolder.address().port;
    await new Promise(resolve=>portHolder.close(resolve));
    const probe=mode==='probe';
    const properties=[
        'server-ip=127.0.0.1','server-port='+port,'online-mode=false','enable-rcon=false','enable-query=false',
        'management-server-enabled=false','gamemode=survival','difficulty=normal','spawn-protection=0',
        'pause-when-empty-seconds=-1','simulation-distance=4','view-distance=5',
        'level-seed=20270101','level-name='+(probe?'ProbeFlat':'WinterSurvival'),
        'level-type='+(probe?'minecraft:flat':'minecraft:normal')
    ];
    fs.writeFileSync(path.join(cwd,'server.properties'),properties.join('\n')+'\n');
    fs.writeFileSync(path.join(cwd,'eula.txt'),'eula=true\n');
    const options=['-Xms512m','-Xmx3g','-XX:ActiveProcessorCount=6','-Dfile.encoding=UTF-8'];
    if(probe)options.push('-Dluckysurvival.probe=true');
    if(mode==='map')options.push('-Dluckysurvival.prepare=true');
    if(mode==='mapcheck')options.push('-Dluckysurvival.mapcheck=true');
    if(mode==='mapcheck' && clientRoot==='routes')options.push('-Dluckysurvival.routes=true');
    options.push('@libraries/net/neoforged/neoforge/21.8.57/win_args.txt','nogui');
    const server=spawn(java,options,{cwd});
    const finished=new Promise((resolve,reject)=>{server.on('error',reject);server.on('close',resolve);});
    const lines=[];
    const clients=[], clientPids=[];
    for(const input of [server.stdout,server.stderr])createInterface({input}).on('line',line=>{
        lines.push(line);
        console.log(line);
    });
    const find=async (regex,seconds=140,from=0)=>{
        const end=Date.now()+seconds*1000;
        do {
            const line=lines.slice(from).find(line=>regex.test(line));
            if(line)return line;
            if(server.exitCode!==null)throw new Error('Java exited '+server.exitCode);
            if(clients.some(client=>client.exitCode!==null))throw new Error('Local client exited before validation');
            await sleep(100);
        }while(Date.now()<end);
        throw new Error('Timed out: '+regex);
    };
    const send=(line,result)=>{
        const from=lines.length;
        server.stdin.write(line+'\n');
        return find(result,15,from);
    };
    try {
        await find(/Done \(/);
        assert(lines.some(l=>l.includes('Starting Minecraft server on 127.0.0.1:'+port)));
        if(probe){
            const result=await find(/LUCKY PROBE (PASS|FAIL)/,150);
            assert(result.includes('PASS'),result);
        }else if(mode==='map'){
            const result=await find(/LUCKY MAP (READY|WRONG|INCOMPLETE)/,600);
            assert(result.includes('READY'),result);
        }else if(mode==='mapcheck'){
            const result=await find(/LUCKY MAP CHECK (PASS|FAIL)/,250);
            assert(result.includes('PASS'),result);
            if(clientRoot==='routes'){
                const seen=lines.flatMap(line=>{
                    const match=line.match(/^FROST ROUTES (\w+) sites=(\d+) dry=(\d+) within200=(\d+)/);
                    if(!match)return [];
                    assert(+match[4]<=+match[3] && +match[3]<=+match[2],line);
                    return [match[1]];
                });
                assert.deepEqual(seen,['N','NE','E','SE','S','SW','W','NW']);
            }
        }else if(mode==='client'||mode==='group'){
            const names=mode==='group'?['LuckyLocal1','LuckyLocal2','LuckyLocal3']:['LuckyLocalClient'];
            for(const name of names){
                const client=spawn(process.execPath,[path.join(__dirname,'client.cjs'),clientRoot,java,String(port),name],{windowsHide:true});
                clients.push(client);
                for(const input of [client.stdout,client.stderr])createInterface({input}).on('line',line=>{
                    const match=line.match(/^Local client PID (\d+)$/);
                    if(match)clientPids.push(+match[1]);
                    console.log('['+name+'] '+line);
                });
            }
            await Promise.all(names.map(name=>find(new RegExp(name+' joined the game'),150)));
            for(const name of names){
                server.stdin.write('give '+name+' lucky:lucky_block 1\n');
                await find(new RegExp('Gave 1.*Lucky Block.*'+name));
                server.stdin.write('data get entity '+name+' Inventory\n');
                await find(new RegExp(name+' has the following entity data:.*lucky:lucky_block'));
            }
            if(mode==='group'){
                server.stdin.write('list\n');
                const group=await find(/There are 3 of a max/);
                assert(names.every(name=>group.includes(name)));
                assert.deepEqual(JSON.parse(fs.readFileSync(path.join(cwd,'ops.json'),'utf8')),[]);
                if(fs.existsSync(path.join(cwd,'WinterSurvival','lucky-sites.tsv'))){
                    for(const name of names){
                        server.stdin.write('execute as '+name+' if entity @s[gamemode=survival] run say LUCKY GUEST SURVIVAL '+name+'\n');
                        await find(new RegExp('LUCKY GUEST SURVIVAL '+name));
                        server.stdin.write('data get entity '+name+' Pos\n');
                        const line=await find(new RegExp(name+' has the following entity data: \\[-?[0-9.]'));
                        const pos=line.match(/\[(-?[\d.]+)d, (-?[\d.]+)d, (-?[\d.]+)d\]$/);
                        assert(pos && Math.abs(+pos[1]-1680.5)<2 && Math.abs(+pos[3]+1570.5)<3,'shelter spawn');
                    }
                    await sleep(3500);
                    const [attacker,victim]=names;
                    const health=async()=>{
                        const line=await send('data get entity '+victim+' Health',new RegExp(victim+' has the following entity data: [\\d.]+f'));
                        return +line.match(/([\d.]+)f$/)[1];
                    };
                    const attack=()=>send('damage '+victim+' 4 minecraft:player_attack by '+attacker,/Applied .* damage|invulnerable/);
                    const safe=await health();
                    await attack();
                    assert.equal(await health(),safe,'inside damage');
                    for(const x of [1705,1706]){
                        await send('setblock '+x+' 78 -1576 minecraft:stone',/Changed the block/);
                    }
                    await send('tp '+attacker+' 1705.5 79 -1575.5',new RegExp('Teleported '+attacker));
                    await attack();
                    assert.equal(await health(),safe,'outside to inside damage');
                    await send('tp '+victim+' 1706.5 79 -1575.5',new RegExp('Teleported '+victim));
                    const before=await health();
                    await attack();
                    assert((await health())<before,'normal outside damage');
                    console.log('LUCKY PVP PASS native player-attributed damage blocked at shelter and allowed outside');
                }
            }
            console.log('LUCKY CLIENT PASS '+names.length+' simultaneous native NeoForge guests and native item delivery');
        }else if(mode==='boot'){
            await find(/LUCKY INTEGRATED READY sites=288 offers=4/);
            console.log('LUCKY BOOT PASS');
        }else{
            server.stdin.write('setblock 0 170 0 lucky:lucky_block\n');
            await find(/Changed the block/);
            server.stdin.write('execute if block 0 170 0 lucky:lucky_block run say LUCKY NORMAL PASS\n');
            await find(/LUCKY NORMAL PASS/);
            server.stdin.write('setblock 0 170 0 minecraft:air\n');
        }
    } finally {
        for(const pid of clientPids) {
            try{process.kill(pid);}catch(error){if(error.code!=='ESRCH')throw error;}
        }
        for(const client of clients)if(client.exitCode===null)client.kill();
        if(server.exitCode===null)server.stdin.write('stop\n');
        assert.equal(await finished,0);
        assert(lines.some(l=>l.includes('All dimensions are saved')));
    }
}
main().catch(e=>{console.error(e);process.exitCode=1;});
