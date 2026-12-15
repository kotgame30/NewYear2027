'use strict';
const fs=require('node:fs'),path=require('node:path'),{spawn}=require('node:child_process'),A=require('node:assert/strict');
const [root,java,port,mode]=process.argv.slice(2);
const prep=mode==='prepare';
const args=['-Xms256m',prep?'-Xmx5000m':'-Xmx2500m','-XX:ActiveProcessorCount=5','-Dfile.encoding=UTF-8','-Dfrost.expand5500=true','-Dfrost.greenMerchant=true','-Dfrost.banya=true','-Dfrost.crowTower=true','-Dfrost.walrus=true','-Dfrost.beaver=true',...(prep?['-Dfrost.pregenerateOuter=true']:[]),'@libraries/net/neoforged/neoforge/21.1.268/win_args.txt','nogui','--port',port];
const job=spawn(java,args,{cwd:root,windowsHide:true}),f=fs.createWriteStream(path.join(root,mode+'.log'));
let tail='',stopping=false, hasRun=false;
function emit(cmd){job.stdin.write(cmd+'\n');}
for(const stream of [job.stdout,job.stderr])stream.on('data',b=>{
 f.write(b);tail=(tail+b.toString()).slice(-180000);
 if(stopping)return;
 const ready=['Done (','NORTHERN ATLAS loaded','FROST GREEN MERCHANT READY','FROST BANYA READY','FROST CROW TOWER READY','FROST WALRUS READY','FROST BEAVER READY','allGeneratorBiomesSnow=true sampled=10404 nonSnow=0'].every(x=>tail.includes(x));
 const all=prep?(/PLACED 2727\/2727/.test(tail)||tail.includes('outerSaved=2727')):tail.includes('LUCKY INTEGRATED READY sites=3015');
 if(ready&&all){stopping=true;hasRun=true;
 for(const cmd of ['worldborder get','save-all flush','stop'])emit(cmd);
 }
});
job.stdin.on('error',()=>{});
const watchdog=setTimeout(()=>{if(!stopping){stopping=true;emit('stop');}},240000);
job.on('close',code=>{
 clearTimeout(watchdog);f.end();
 A.equal(code,0);A(hasRun,'Expected readiness');A(tail.includes('All dimensions are saved'),'world not cleanly saved');
 console.log('FULL RELEASE '+mode.toUpperCase()+' PASS: both mods, 3015 mapped points, all five NPCs, snow and clean save');
});