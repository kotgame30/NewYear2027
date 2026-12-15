param([Parameter(Mandatory)][string]$Baseline,[Parameter(Mandatory)][string]$Prepared,[Parameter(Mandatory)][string]$Jars,[Parameter(Mandatory)][string]$Out)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.9.1-Northern-Atlas'
New-Item $Out -ItemType Directory -Force | Out-Null
$bsetup="$Baseline/FrostWar-0.8.9-Beaver-Server-Setup.zip"
$bguest="$Baseline/FrostWar-0.8.9-Beaver-Guest.mrpack"
if((Get-FileHash $bsetup).Hash -ne '2A10C3440D0DE64D793F447D008A8E9DEFС14871C78D841CD320656535E57CF6'.Replace('С','C')){throw 'Wrong setup template'}
if((Get-FileHash $bguest).Hash -ne '16653389A6FE9436398B77A2352ADC214173ADD6DA460A7495EE477FF7EDF035'){throw 'Wrong guest template'}
if(Test-Path "$Prepared/playerdata"){
 if((Get-ChildItem "$Prepared/playerdata" -File|Measure-Object).Count){throw 'Private player data in release world'}
}
foreach($n in 'advancements','stats'){if((Test-Path "$Prepared/$n") -and (Get-ChildItem "$Prepared/$n" -File|Measure-Object).Count){throw "Private history: $n"}}
if((Get-Content "$Prepared/lucky-sites.tsv").Count -ne 289 -or (Get-Content "$Prepared/frost-outer-lucky.tsv").Count -ne 2727){throw 'Invalid release site count'}
$world="$Out/Frost1211.zip"
if(Test-Path $world){throw 'Destination world archive exists'}
$wa=[IO.Compression.ZipFile]::Open($world,'Create')
try{
 foreach($f in Get-ChildItem -LiteralPath $Prepared -File -Recurse | Sort-Object FullName){
  $rel=[IO.Path]::GetRelativePath($Prepared,$f.FullName).Replace('\','/')
  if($rel -match '^(session\.lock|level\.dat_old|playerdata/|advancements/|stats/)'){continue}
  [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($wa,$f.FullName,"Frost1211/$rel",[IO.Compression.CompressionLevel]::Fastest)|Out-Null
 }
}finally{$wa.Dispose()}
$jar1="$Jars/LuckyGroundwork.jar";$jar2="$Jars/FrostNorthernAtlas.jar"
$h1=(Get-FileHash $jar1).Hash;$h2=(Get-FileHash $jar2).Hash
$wh=(Get-FileHash $world).Hash
function ReadEntry($a,$name){$rd=[IO.StreamReader]::new($a.GetEntry($name).Open());try{return $rd.ReadToEnd()}finally{$rd.Dispose()}}
function AddEntry($z,$name,$s){
 $e=$z.CreateEntry($name,[IO.Compression.CompressionLevel]::NoCompression);$w=[IO.StreamWriter]::new($e.Open(),$utf);try{$w.Write($s)}finally{$w.Dispose()}
}
foreach($type in 'Server-Setup.zip','Guest.mrpack'){
 $isServer=$type -eq 'Server-Setup.zip'
 $old=[IO.Compression.ZipFile]::OpenRead($(if($isServer){$bsetup}else{$bguest}))
 $dest="$Out/$prefix-$type"
 $arc=[IO.Compression.ZipFile]::Open($dest,'Create')
 try {
  if($isServer){
   $exclude=@('server.ps1','README.md','LuckyGroundwork.jar','SHA256SUMS.txt','world.sha256','Frost1211.zip','Start-DeepWinter.ps1')
   $server=ReadEntry $old 'server.ps1'
   $server=$server.Replace("'-Dfrost.beaver=true'","'-Dfrost.beaver=true' '-Dfrost.expand5500=true'")
   $marker="Assert-FrostDigest 'mods/LuckyGroundwork.jar' "+'$jarHash'
   $server=$server.Replace($marker,($marker+[char]10+@'
    $atlasHash=((Get-Content "$root/SHA256SUMS.txt" | Where-Object {$_ -match 'FrostNorthernAtlas\.jar$'}) -split ' ')[0]
    Assert-FrostDigest "$root/FrostNorthernAtlas.jar" $atlasHash
    if(!(Test-Path mods/FrostNorthernAtlas.jar)){Copy-Item "$root/FrostNorthernAtlas.jar" mods}
    Assert-FrostDigest 'mods/FrostNorthernAtlas.jar' $atlasHash
'@))
   $server=$server.Replace("'Incomplete world. Expected 288 Lucky Blocks.'","'Incomplete base world. Expected 288 core sites.'")
   $marker='    Write-Output "FROST 1.21.1 ready in $runtime"'
   $server=$server.Replace($marker,(@'
    if(!(Test-Path Frost1211/frost-outer-lucky.tsv) -or (Get-Content Frost1211/frost-outer-lucky.tsv).Count -ne 2727){throw 'Expected 2727 outer sites.'}
'@+[char]10+$marker))
   if(!$server.Contains('frost.expand5500=true') -or !$server.Contains('Assert-FrostDigest ''mods/FrostNorthernAtlas.jar''') -or !$server.Contains('Expected 2727 outer sites.')){throw 'Server template integration incomplete'}
   $starter=ReadEntry $old 'Start-DeepWinter.ps1'
   $needle="+'LuckyGroundwork.jar'"
   if(!$starter.Contains($needle)){throw 'Invalid installer allowlist'}
   AddEntry $arc 'Start-DeepWinter.ps1' ($starter.Replace($needle,"+@('LuckyGroundwork.jar','FrostNorthernAtlas.jar')"))
   AddEntry $arc 'server.ps1' $server
   AddEntry $arc 'README.md' (Get-Content "$PSScriptRoot/README.md" -Encoding utf8 -Raw)
   AddEntry $arc 'SHA256SUMS.txt' "$h1  LuckyGroundwork.jar`n$h2  FrostNorthernAtlas.jar`n"
   AddEntry $arc 'world.sha256' "$wh`n"
   [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arc,$world,'Frost1211.zip',[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
   [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arc,$jar1,'LuckyGroundwork.jar',[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
   [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arc,$jar2,'FrostNorthernAtlas.jar',[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
  }else{
   $exclude=@('modrinth.index.json','overrides/mods/LuckyGroundwork.jar')
   $meta=ReadEntry $old 'modrinth.index.json' | ConvertFrom-Json
   $meta.versionId='0.9.1';$meta.name='FROST WAR: Northern Atlas 5500';$meta.summary='Wide winter map client: Northern Atlas, Mockingbird and Talisman.'
   AddEntry $arc 'modrinth.index.json' ($meta|ConvertTo-Json -Depth 50)
   [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arc,$jar1,'overrides/mods/LuckyGroundwork.jar',[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
   [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($arc,$jar2,'overrides/mods/FrostNorthernAtlas.jar',[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
  }
  foreach($e in $old.Entries){
   if($e.FullName -in $exclude -or $e.FullName.EndsWith('/')){continue}
   $to=$arc.CreateEntry($e.FullName,[IO.Compression.CompressionLevel]::Fastest)
   $s=$e.Open();$d=$to.Open();try{$s.CopyTo($d)}finally{$s.Dispose();$d.Dispose()}
  }
 }finally{$arc.Dispose();$old.Dispose()}
}
Get-ChildItem "$Out/$prefix-*" -File | Sort-Object Name | ForEach-Object {"$((Get-FileHash $_.FullName).Hash)  $($_.Name)"} | Set-Content "$Out/SHA256SUMS.txt" -Encoding ascii
Get-Content "$Out/SHA256SUMS.txt"