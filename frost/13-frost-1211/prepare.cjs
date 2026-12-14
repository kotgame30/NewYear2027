// Run from the isolated server directory after the NeoForge installer.
const fs=require('node:fs');
const {spawn}=require('node:child_process');
const readline=require('node:readline');
const assert=require('node:assert/strict');
const path=require('node:path');
const java=process.argv[2]||'java';
const props=fs.readFileSync('server.properties','utf8');
for(const rule of ['server-ip=127.0.0.1','level-name=Frost1211','level-seed=20270101'])
    assert(props.split(/\r?\n/).includes(rule),rule);
assert(!fs.existsSync('Frost1211'),'Preparation requires a new world');
const proc=spawn(java,['-Xms512m','-Xmx4g','-XX:ActiveProcessorCount=6','-Dfile.encoding=UTF-8',
    '-Dluckysurvival.prepare=true','@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'],{windowsHide:true});
let success=false,saved=false;
const timeout=setTimeout(()=>proc.stdin.write('stop\n'),1200000);
for(const stream of [proc.stdout,proc.stderr])readline.createInterface({input:stream}).on('line',line=>{
    console.log(line);
    if(line.includes('All dimensions are saved'))saved=true;
    if(/^LUCKY MAP (READY|WRONG|INCOMPLETE)/.test(line)){
        success=line.startsWith('LUCKY MAP READY 288 ');
        proc.stdin.write('stop\n');
    }
});
proc.on('close',code=>{
    clearTimeout(timeout);
    if(code!==0 || !success || !saved || !fs.existsSync('Frost1211/lucky-sites.tsv'))process.exitCode=1;
});
