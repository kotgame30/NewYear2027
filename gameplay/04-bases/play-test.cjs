const cp=require('node:child_process'),rl=require('node:readline'),assert=require('node:assert/strict');
const proc=cp.spawn('powershell.exe',['-NoProfile','-ExecutionPolicy','RemoteSigned','-File','./play.ps1'],{cwd:__dirname});
const lines=[];
for(const input of [proc.stdout,proc.stderr])rl.createInterface({input}).on('line',line=>{
 lines.push(line); console.log(line);
 if(line.includes('Done ('))proc.stdin.write('plugins\nlist\nstop\n');
});
proc.on('close',code=>{
 assert.equal(code,0);
 for(const text of ['Starting Minecraft server on 127.0.0.1:', 'Enabling NewYearGate v0.23.4-bases','Done (','Stopping server','All dimensions are saved'])assert(lines.some(l=>l.includes(text)),text);
 console.log('PREVIEW PASS');
});




