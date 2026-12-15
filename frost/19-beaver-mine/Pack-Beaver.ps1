
param(
 [Parameter(Mandatory)][string]$Baseline,
 [Parameter(Mandatory)][string]$Jar,
 [Parameter(Mandatory)][string]$Out
)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.8.9-Beaver'
$templates=@{
 'Server-Setup.zip'='8688AECC22440FF36D4D489E87CC0C726583B3CF1DB272AEE57F91ACD89C76EB'
 'Guest.mrpack'='77707A6E14BE2F244ED86064EF7BD479613869D1FE48D18E78F8CA6D9DC15002'
}
$bytes=[IO.File]::ReadAllBytes((Resolve-Path -LiteralPath $Jar))
$modSum=(Get-FileHash -LiteralPath $Jar).Hash
$za=[IO.Compression.ZipFile]::OpenRead((Resolve-Path -LiteralPath $Jar))
function Get-Bytes($entry){if($null -eq $entry){throw 'Missing archive entry'};$stream=$entry.Open();$m=[IO.MemoryStream]::new();try{$stream.CopyTo($m);return ,$m.ToArray()}finally{$stream.Dispose();$m.Dispose()}}
function Get-Sum([byte[]]$data){$sha=[Security.Cryptography.SHA256]::Create();try{return (([BitConverter]::ToString($sha.ComputeHash($data))).Replace('-',''))}finally{$sha.Dispose()}}
function Set-Entry($arc,$name,[byte[]]$data){
 $ent=$arc.CreateEntry($name,[IO.Compression.CompressionLevel]::NoCompression);$ent.LastWriteTime=[DateTimeOffset]::new(2000,1,1,0,0,0,[TimeSpan]::Zero)
 $st=$ent.Open();try{$st.Write($data,0,$data.Length)}finally{$st.Dispose()}
}
try{
 if($utf.GetString((Get-Bytes $za.GetEntry('META-INF/neoforge.mods.toml'))) -notmatch '(?m)^version="0\.8\.9"$'){throw 'Expected v0.8.9'}
 foreach($name in 'groundwork/FishingPier.class','groundwork/LuckySignal.class','groundwork/NpcBuildGuard.class','groundwork/ui/BeaverDialog.class','assets/luckygroundwork/animations/entity/beaver_miner.animation.json','assets/luckygroundwork/geo/entity/beaver_cart.geo.json','assets/luckygroundwork/geo/entity/beaver_charge.geo.json'){if(!$za.GetEntry($name)){throw "Not found in jar: $name"}}
}finally{$za.Dispose()}
[void](New-Item -ItemType Directory -Force $Out)
$sums=@()
foreach($kind in 'Server-Setup.zip','Guest.mrpack'){
 $orig=Join-Path $Baseline ("FrostWar-0.8.8-Walrus-"+$kind)
 if((Get-FileHash -LiteralPath $orig).Hash -ne $templates[$kind]){throw "Baseline checksum mismatch: $kind"}
 $dest=Join-Path $Out "$prefix-$kind"
 if(Test-Path -LiteralPath $dest){throw "Already exists: $dest"}
 $old=[IO.Compression.ZipFile]::OpenRead($orig);$new=[IO.Compression.ZipFile]::Open($dest,'Create')
 $manifest=@{};$patch=@{}
 try{
  if($kind -eq 'Server-Setup.zip'){
   $script=$utf.GetString((Get-Bytes $old.GetEntry('server.ps1')))
   if(!$script.Contains("'-Dfrost.walrus=true'")){throw 'Wrong server script'}
   $patch['server.ps1']=$utf.GetBytes($script.Replace("'-Dfrost.walrus=true'","'-Dfrost.walrus=true' '-Dfrost.beaver=true'"))
   $read=$utf.GetString((Get-Bytes $old.GetEntry('README.md')))
   $patch['README.md']=$utf.GetBytes($read.Replace('0.8.8','0.8.9') + [char]10 + (Get-Content -LiteralPath "$PSScriptRoot/README.md" -Encoding UTF8 -Raw))
   $patch['LuckyGroundwork.jar']=$bytes
   $patch['SHA256SUMS.txt']=$utf.GetBytes("$modSum  LuckyGroundwork.jar"+[char]10)
  } else {
   $meta=$utf.GetString((Get-Bytes $old.GetEntry('modrinth.index.json'))) | ConvertFrom-Json
   $meta.versionId='0.8.9';$meta.name='FROST WAR Deep Winter: Beaver Mine';$meta.summary='Deep Winter, Beaver Mine, NPC build protection.'
   $patch['modrinth.index.json']=$utf.GetBytes(($meta|ConvertTo-Json -Depth 50))
   $patch['overrides/mods/LuckyGroundwork.jar']=$bytes
  }
  foreach($e in ($old.Entries|Sort-Object FullName)){
   $d=if($patch.ContainsKey($e.FullName)){,$patch[$e.FullName]}else{Get-Bytes $e}
   Set-Entry $new $e.FullName $d
   $manifest[$e.FullName]=Get-Sum $d
  }
 }finally{$new.Dispose();$old.Dispose()}
 $check=[IO.Compression.ZipFile]::OpenRead($dest)
 try{
  if($check.Entries.Count -ne $manifest.Count){throw 'Archive file count mismatch'}
  foreach($entry in $check.Entries){if((Get-Sum (Get-Bytes $entry)) -ne $manifest[$entry.FullName]){throw "Package verify failed: $($entry.FullName)"}}
 }finally{$check.Dispose()}
 $sums+=((Get-FileHash -LiteralPath $dest).Hash+'  '+[IO.Path]::GetFileName($dest))
}
[IO.File]::WriteAllLines((Join-Path $Out 'SHA256SUMS.txt'),[string[]]$sums,$utf)
$sums
