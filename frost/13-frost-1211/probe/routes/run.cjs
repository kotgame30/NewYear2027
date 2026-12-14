// Launch the disposable route-only mod. No clients or server commands are needed.
const fs=require('node:fs');
const path=require('node:path');
const assert=require('node:assert/strict');
const {spawn}=require('node:child_process');
const {createInterface}=require('node:readline');
const [root,java,port]=process.argv.slice(2);
assert(fs.existsSync(path.join(root,'routes-fixture')));
const config=fs.readFileSync(path.join(root,'server.properties'),'utf8');
assert.match(config,/^server-ip=127\.0\.0\.1\r?$/m);
assert(!fs.existsSync(path.join(root,'Frost1211/lucky-integrated.nbt')));
const log=fs.createWriteStream(path.join(root,'routes.log'),{flags:'wx'});
const proc=spawn(java,['-Xms256m','-Xmx2g','-XX:ActiveProcessorCount=3','-Dfile.encoding=UTF-8',
    '-Dfrost.routeFixture=true','@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui'],
    {cwd:root,windowsHide:true});
let bound=false,loaded=false,passed=false,saved=false,results=0,timedOut=false;
const timer=setTimeout(()=>{timedOut=true;proc.stdin.write('stop\n');},165000);
const emergency=setTimeout(()=>{timedOut=true;proc.kill();},240000);
for(const stream of [proc.stdout,proc.stderr])createInterface({input:stream}).on('line',line=>{
    log.write(line+'\n');
    if(line.includes('Starting Minecraft server on 127.0.0.1:'+port))bound=true;
    if(line.includes('LUCKY INTEGRATED READY sites=288'))loaded=true;
    if(/^FROST ROUTES [NEWS]{1,2} sites=/.test(line))results++;
    if(line.includes('FROST ROUTES PASS'))passed=true;
    if(line.includes('All dimensions are saved'))saved=true;
    if(/FROST ROUTES|LUCKY INTEGRATED READY|Starting Minecraft server on|All dimensions are saved|Exception:|ERROR/.test(line))
        console.log(line);
});
proc.on('close',code=>{
    clearTimeout(timer);
    clearTimeout(emergency);
    log.end();
    if(code!==0 || !bound || !loaded || !passed || !saved || results!==8 || timedOut)process.exitCode=1;
});
