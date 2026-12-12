const { spawn } = require('node:child_process');
const { createInterface } = require('node:readline');
const path = require('node:path');
const assert = require('node:assert/strict');

async function main(){
    const script=path.join(__dirname,'..','preview-neoforge.ps1');
    const preview=spawn('powershell.exe',['-NoProfile','-ExecutionPolicy','Bypass','-File',script],{windowsHide:true});
    const lines=[];
    let stopSent=false;
    for(const input of [preview.stdout,preview.stderr])createInterface({input}).on('line',line=>{
        lines.push(line);
        console.log(line);
        if(!stopSent&&line.includes('Done (')){
            stopSent=true;
            preview.stdin.write('stop\n');
        }
    });
    const deadline=setTimeout(()=>{
        if(!stopSent)preview.stdin.write('stop\n');
        console.error('PREVIEW TIMEOUT');
    },120000);
    const exit=await new Promise((resolve,reject)=>{preview.on('error',reject);preview.on('close',resolve);})
        .finally(()=>clearTimeout(deadline));
    assert.equal(exit,0);
    assert(stopSent && lines.some(l=>l.includes('Starting Minecraft server on 127.0.0.1:')));
    assert(lines.some(l=>l.includes('LUCKY SHELTER ACTIVE radius=13')));
    assert(lines.some(l=>l.includes('All dimensions are saved')));
    console.log('PREVIEW PASS Windows PowerShell, exported world, local address, shelter and graceful stop');
}
main().catch(e=>{console.error(e);process.exitCode=1;});
