const fs=require('node:fs/promises');
const path=require('node:path');
const crypto=require('node:crypto');
const {spawn}=require('node:child_process');
const [root,java,port,username='LuckyLocalClient',profiles,testMod]=process.argv.slice(2);
const feature={has_custom_resolution:true,has_quick_plays_support:true,is_quick_play_multiplayer:true};
const hashes=(bytes,algorithm='sha1')=>crypto.createHash(algorithm).update(bytes).digest('hex');
const json=async name=>JSON.parse(await fs.readFile(name,'utf8'));
const official=new Set(['piston-meta.mojang.com','resources.download.minecraft.net','libraries.minecraft.net','maven.neoforged.net']);

async function download(url,file,sha,cache){
    const matches=async p=>{
        try {return !sha || hashes(await fs.readFile(p))===sha;}catch {return false;}
    };
    if(await fs.stat(file).catch(()=>false) && await matches(file))return;
    await fs.mkdir(path.dirname(file),{recursive:true});
    if(cache && await matches(cache)){await fs.copyFile(cache,file);return;}
    if(profiles)throw Error('Missing preinstalled client artifact: '+path.basename(file));
    const parsed=new URL(url);
    if(parsed.protocol!=='https:' || !official.has(parsed.hostname))throw Error('Unexpected artifact host: '+parsed.hostname);
    for(let n=0;n<3;n++) {
        try{
            const response=await fetch(url,{signal:AbortSignal.timeout(45000),redirect:'error'});
            if(!response.ok)throw Error('HTTP '+response.status+' for '+url);
            const bytes=Buffer.from(await response.arrayBuffer());
            if(sha && hashes(bytes)!==sha)throw Error('SHA-1 mismatch');
            await fs.writeFile(file,bytes);
            return;
        }catch(e){if(n===2)throw e;}
    }
}

function permitted(rules){
    if(!rules)return true;
    let allowed=false;
    for(const rule of rules){
        if(rule.os?.name && rule.os.name!=='windows')continue;
        if(rule.os?.arch && rule.os.arch!=='x86_64')continue;
        if(rule.features && Object.entries(rule.features).some(([k,v])=>!!feature[k]!==v))continue;
        allowed=rule.action==='allow';
    }
    return allowed;
}

async function main(){
    const vanilla=await json(path.join(root,'versions/1.21.1/1.21.1.json'));
    const neo=await json(path.join(root,'versions/neoforge-21.1.268/neoforge-21.1.268.json'));
    const libs=path.join(root,'libraries'), assets=path.join(root,'assets');
    const unique=new Map();
    for(const lib of [...neo.libraries,...vanilla.libraries]){
        if(!permitted(lib.rules) || !lib.downloads?.artifact)continue;
        const key=lib.name.split(':').filter((_,i)=>i!==2).join(':');
        if(!unique.has(key))unique.set(key,lib.downloads.artifact);
    }
    const artifacts=[...unique.values()];
    await Promise.all(artifacts.map(a=>download(a.url,path.join(libs,a.path),a.sha1)));
    const index=path.join(assets,'indexes',vanilla.assetIndex.id+'.json');
    await download(vanilla.assetIndex.url,index,vanilla.assetIndex.sha1);
    const objects=[...new Set(Object.values((await json(index)).objects).map(entry=>entry.hash))];
    let cursor=0;
    await Promise.all(Array.from({length:20},async()=>{
        while(cursor<objects.length){
            const hash=objects[cursor++], key=hash.slice(0,2)+'/'+hash;
            const cached=process.env.APPDATA&&path.join(process.env.APPDATA,'.minecraft','assets','objects',key);
            await download('https://resources.download.minecraft.net/'+key,path.join(assets,'objects',key),hash,cached);
        }
    }));
    console.log('Verified official asset objects '+objects.length);
    if(!port || port==='prepare')return;
    if(!/^LuckyLocal(?:Client|[1-6])$/.test(username))throw Error('Use an isolated test username');
    const game=path.join(profiles||path.join(root,'sessions'),username);
    await fs.mkdir(game,{recursive:true});
    await fs.mkdir(path.join(game,'mods'),{recursive:true});
    await fs.copyFile(path.join(__dirname,'../LuckyGroundwork.jar'),path.join(game,'mods','LuckyGroundwork.jar'));
    const language=process.env.FROST_PROBE_RU==='1'?'lang:ru_ru\n':'';
    const six=process.env.FROST_PROBE_SIX==='1';
    const field=process.env.FROST_PROBE_FIELD==='1';
    const quality=six?"renderDistance:2\nsimulationDistance:4\nmaxFps:12\ngraphicsMode:0\nguiScale:2\nparticles:1\nbiomeBlendRadius:0\nmipmapLevels:0\nentityShadows:false\n":"renderDistance:6\nsimulationDistance:5\nmaxFps:30\nparticles:0\n";
    await fs.writeFile(path.join(game,"options.txt"),language+quality+(field?"guiScale:2\n":"")+"pauseOnLostFocus:false\ntutorialStep:none\n");
    if(testMod)await fs.copyFile(testMod,path.join(game,'mods','lucky-client-probe.jar'));
    const natives=path.join(game,'natives');await fs.mkdir(natives,{recursive:true});
    const vars={
        natives_directory:natives,library_directory:libs,classpath_separator:';',
        launcher_name:'local-isolated',launcher_version:'1',version_name:neo.id,
        classpath:artifacts.map(a=>path.join(libs,a.path)).join(';'),
        auth_player_name:username,game_directory:game,assets_root:assets,
        assets_index_name:vanilla.assetIndex.id,auth_uuid:hashes(Buffer.from(username),'md5'),
        auth_access_token:'0',clientid:'0',auth_xuid:'0',user_type:'legacy',version_type:'release',
        resolution_width:six?'800':field?'1280':'1024',resolution_height:six?'480':field?'720':'576',quickPlayPath:path.join(game,'quick-play','local.json'),
        quickPlayMultiplayer:'127.0.0.1:'+port
    };
    const expand=list=>list.flatMap(a=>typeof a==='string'?[a]:permitted(a.rules)?[a.value].flat():[])
        .map(a=>a.replace(/\$\{([^}]+)\}/g,(_,key)=>{
            if(!(key in vars))throw Error('Unknown client argument '+key);
            return vars[key];
        }));
    const heap=six?['-Xms128m','-Xmx864m','-XX:+UseSerialGC']:['-Xms256m','-Xmx1250m'];
    const args=[...heap,'-XX:ActiveProcessorCount=2',
        ...expand([...vanilla.arguments.jvm,...neo.arguments.jvm]),neo.mainClass,
        ...expand([...vanilla.arguments.game,...neo.arguments.game])];
    const file=path.join(game,'client.args');
    await fs.writeFile(file,args.map(arg=>'"'+arg.replaceAll('\\','/').replaceAll('"','\\"')+'"').join('\n'));
    const client=spawn(java,['@'+file],{cwd:game,stdio:'inherit',windowsHide:true});
    console.log('Local client PID '+client.pid);
    process.on('SIGTERM',()=>client.kill());
    const code=await new Promise((resolve,reject)=>{client.on('error',reject);client.on('close',resolve);});
    if(code!==0)throw Error('Local client exited with '+code);
}
main().catch(e=>{console.error(e);process.exitCode=1;});
