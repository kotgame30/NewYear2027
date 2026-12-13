const { spawn } = require('node:child_process');
const { createInterface } = require('node:readline');
const path = require('node:path');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {createHash}=require('node:crypto');

const [script=path.join(__dirname,'../preview-neoforge.ps1'),...extra]=process.argv.slice(2);
const digest=createHash('sha256').update(fs.readFileSync(path.join(path.dirname(script),'LuckyGroundwork.jar'))).digest('hex').toUpperCase();
console.log('LUCKY TEST JAR SHA256 '+digest);
const server=spawn('powershell.exe',['-NoProfile','-ExecutionPolicy','Bypass','-File',script,...extra],{windowsHide:true});
let bound=false;
let ready=false;
let saved=false;
let timeout=false;
const limit=setTimeout(()=>{
    timeout=true;
    server.stdin.write('stop\n');
},150000);
for(const input of [server.stdout,server.stderr])createInterface({input}).on('line',line=>{
    console.log(line);
    if(line.includes('Starting Minecraft server on 127.0.0.1:'))bound=true;
    if(line.includes('LUCKY INTEGRATED READY')){
        ready=true;
        server.stdin.write('stop\n');
    }
    if(line.includes('All dimensions are saved'))saved=true;
});
server.on('close',code=>{
    clearTimeout(limit);
    assert(!timeout && bound && ready && saved && code===0);
    console.log('LUCKY PREVIEW PASS Windows PowerShell 5.1 actual launcher, loopback and graceful stop');
});
