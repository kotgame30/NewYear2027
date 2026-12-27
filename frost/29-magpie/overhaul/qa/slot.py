"""Read-only slot check for the shared Windows QA machine. No launcher state or IPC."""
import subprocess as sp
import shutil,json,time,os,random
from build import RT

def status():
    # Keep command lines private. Return just PIDs plus free RAM.
    ps=shutil.which("pwsh") or shutil.which("powershell")
    data=sp.check_output([ps,"-NoLogo","-NoProfile","-NonInteractive","-Command",r"""
$ErrorActionPreference='Stop'
$ids=@(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
   Where-Object {$_.CommandLine -match '--gameDir|neoforgeclient|net.minecraft.client'} |
   ForEach-Object {$_.ProcessId})
ConvertTo-Json -Compress -InputObject @{game=$ids;ram=(Get-CimInstance Win32_OperatingSystem).FreePhysicalMemory}
"""],creationflags=sp.CREATE_NO_WINDOW)
    return json.loads(data)
def gate():
    assert os.name=='nt'
    start=time.monotonic()
    available=0
    budget=210 if os.environ.get('MAGPIE_LAST_CAPTURE')=='1' else 5400
    while time.monotonic()-start<budget:
        q=status()
        free=shutil.disk_usage(RT.parent).free/2**30
        if free<6:raise SystemExit("Insufficient free space on the QA volume")
        if not q['game'] and q['ram']/2**20>11:
            values=sp.check_output(['nvidia-smi','--query-gpu=memory.free,utilization.gpu',
                                    '--format=csv,noheader,nounits'],creationflags=sp.CREATE_NO_WINDOW)
            memory,usage=map(int,values.decode('ascii').splitlines()[0].split(','))
            if memory>4200 and usage<50:
                if available:
                    print(f"GPU ready {memory} MiB free, {usage}% used, RAM free {q['ram']/2**20:.1f} GiB",flush=True)
                    return
                available=1
                time.sleep(random.uniform(1.47,3.54))
                continue
        available=0
        time.sleep(random.uniform(.93,2.96))
    raise SystemExit("No shared GPU slot. No clients were stopped.")
class Busy(RuntimeError):pass

def cooperate(proc,game,tag):
    """Cover two processes entering in the same polling interval. The stop file is
    consumed by the QA mod in this specific profile. Never signal other clients.
    """
    if proc.poll() is not None:return
    q=status()
    if any(n!=proc.pid for n in q['game']):
        print("Yielding only this QA client",tag,proc.pid,flush=True)
        (game/'end.capture').touch()
        proc.wait(timeout=120)
        raise Busy("Shared GPU became busy "+tag)
    print("Sole gaming client",tag,proc.pid,flush=True)

def benchmark(proc,tag):
    """Sample competing Minecraft jobs. Do not retain PIDs, arguments or machine names."""
    assert tag.isalnum() and 'meter' in tag
    ps=shutil.which("pwsh") or shutil.which("powershell")
    command=r"""
$ErrorActionPreference='Stop'
$start=[Diagnostics.Stopwatch]::StartNew()
$game=Get-Process -Id _PID_ -ErrorAction Stop
while(-not $game.HasExited -and $start.Elapsed.TotalSeconds -lt 360){
   $guests=@(Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" |
       Where-Object {$_.ProcessId -ne _PID_ -and $_.CommandLine -match '--gameDir|neoforgeclient|net.minecraft.client'})
   '{0},{1}' -f $start.ElapsedMilliseconds,$guests.Count
   if($game.WaitForExit(2850)){break}
}
""".replace('_PID_',str(proc.pid))
    with (RT.parent/(tag+'.metrics.csv')).open('wb') as out:
        return sp.Popen([ps,"-NoLogo","-NoProfile","-NonInteractive","-Command",command],
                        stdout=out,creationflags=sp.CREATE_NO_WINDOW)
