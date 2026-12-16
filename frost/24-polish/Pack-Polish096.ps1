param([Parameter(Mandatory)][string]$Baseline,[Parameter(Mandatory)][string]$Jars,[Parameter(Mandatory)][string]$Backpack,[Parameter(Mandatory)][string]$Out,[Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$AtlasSha256,[Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$GroundworkSha256)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.9.6-Sable'
New-Item $Out -ItemType Directory -Force | Out-Null
$releaseTimestamp=[DateTimeOffset]::new(2000,1,1,0,0,0,[TimeSpan]::Zero)
$verified=@{
    'LuckyGroundwork.jar'=$GroundworkSha256
    'FrostNorthernAtlas.jar'=$AtlasSha256
}
foreach($name in $verified.Keys){
    $path="$Jars/$name"
    if((Get-FileHash $path).Hash -ne $verified[$name]){throw "Not the tested release JAR: $name"}
    $z=[IO.Compression.ZipFile]::OpenRead($path)
    try{
        $required=if($name -eq "LuckyGroundwork.jar"){
            @("groundwork/TrustCampaign.class","groundwork/TrustMenu.class","groundwork/ui/TrustScreen.class","groundwork/QuestBridge.class","groundwork/SableTailor.class","groundwork/TailorBridge.class","groundwork/ui/SableWorkshopClient.class")
        }else{@("northatlas/AtlasPackets.class","northatlas/QuestPackets.class","northatlas/AtlasScreen.class")}
        foreach($member in $required){if(!$z.GetEntry($member)){throw "Missing $member in $name"}}
        if(@($z.Entries.FullName -match '(^|/)(AtlasQa|[A-Za-z0-9_]*Probe|[A-Za-z0-9_]*Check)\.class$|(^|/)(qa|test|playerdata|logs|cache)/').Count){throw "QA or private entries in $name"}
    }finally{$z.Dispose()}
}
$names=@('LuckyGroundwork.jar','FrostNorthernAtlas.jar')
$hashes=($names | ForEach-Object {"$((Get-FileHash "$Jars/$_").Hash)  $_"}) -join "`n"
function Read-Entry($zip,$name){
    $reader=[IO.StreamReader]::new($zip.GetEntry($name).Open())
    try {$reader.ReadToEnd()} finally {$reader.Dispose()}
}
function Add-Text($zip,$name,$text){
    $entry=$zip.CreateEntry($name)
    $entry.LastWriteTime=$releaseTimestamp
    $writer=[IO.StreamWriter]::new($entry.Open(),$utf)
    try {$writer.Write($text)} finally {$writer.Dispose()}
}
function Entry-Hash($zip,$name){
    $stream=$zip.GetEntry($name).Open()
    try {(Get-FileHash -InputStream $stream).Hash} finally {$stream.Dispose()}
}
$bp=[ordered]@{
 slug='travelersbackpack';version='10.1.41';file='travelersbackpack-neoforge-1.21.1-10.1.41.jar'
 sha512='3ccd52fd53286ef109fec63b246a4031ad71e830d2ac112a339b50fb087cebe991dd8a7662a2cf2cca82098627c0d0b17fcf33765dd3b88bde3211ee7f078ec0'
 sha1=(Get-FileHash $Backpack -Algorithm SHA1).Hash.ToLowerInvariant()
 size=(Get-Item $Backpack).Length
 url='https://cdn.modrinth.com/data/rlloIFEV/versions/JrOhWsXk/travelersbackpack-neoforge-1.21.1-10.1.41.jar'
}
if((Get-FileHash $Backpack -Algorithm SHA512).Hash -ine $bp.sha512){throw 'Backpack does not match the official pinned file'}
if(Test-Path "$Out/FrostWar-0.9.6-manifest.json"){throw 'Choose a new release output directory'}
$world=''
foreach($type in 'Server-Setup.zip','Guest.mrpack'){
    $isServer=$type -eq 'Server-Setup.zip'
    $source="$Baseline/FrostWar-0.9.4-Trust-$type"
    $expected=if($isServer){'79BBD1A258F18BB982F1779880BA67653093851E08603D8DEE6972642F9B8E3C'}else{'4AF57C9D7973038A9A99E8AC7BCFD63EDF4B60841A9516C518CD0544195FE7AD'}
    if((Get-FileHash $source).Hash -ne $expected){throw "Unverified official 0.9.4 archive: $type"}
    $old=[IO.Compression.ZipFile]::OpenRead($source)
    $dest="$Out/$prefix-$type"
    $new=[IO.Compression.ZipFile]::Open($dest,'Create')
    try {
        $path=if($isServer){''}else{'overrides/mods/'}
        $skip=@($names | ForEach-Object {"$path$_"})
        if($isServer){
            $skip+=@('SHA256SUMS.txt','README.md','mods.lock.json')
            $lock=@(Read-Entry $old 'mods.lock.json' | ConvertFrom-Json)+@($bp)
            Add-Text $new 'mods.lock.json' ($lock | ConvertTo-Json -Depth 20)
            $world=(Read-Entry $old 'world.sha256').Trim()
            Add-Text $new 'SHA256SUMS.txt' ($hashes+"`n")
            Add-Text $new 'README.md' (Get-Content "$PSScriptRoot/README-Release-096.md" -Encoding UTF8 -Raw)
        }else{
            $skip+='modrinth.index.json'
            $meta=Read-Entry $old 'modrinth.index.json' | ConvertFrom-Json
            $meta.versionId='0.9.6';$meta.name='FROST WAR: Northern Workshop';$meta.summary='Smoother Sable animations, more Crow trade inputs and the existing 5500-block winter map.'
            $meta.files=@($meta.files)+@([ordered]@{path="mods/$($bp.file)";hashes=[ordered]@{sha512=$bp.sha512;sha1=$bp.sha1};env=[ordered]@{client='required';server='required'};downloads=@($bp.url);fileSize=$bp.size})
            Add-Text $new 'modrinth.index.json' ($meta | ConvertTo-Json -Depth 50)
        }
        foreach($name in $names){
            $entry=$new.CreateEntry("$path$name",[IO.Compression.CompressionLevel]::NoCompression)
            $entry.LastWriteTime=$releaseTimestamp
            $inputStream=[IO.File]::OpenRead("$Jars/$name");$outputStream=$entry.Open()
            try {$inputStream.CopyTo($outputStream)} finally {$inputStream.Dispose();$outputStream.Dispose()}
        }
        foreach($entry in $old.Entries){
            if($entry.FullName -in $skip -or $entry.FullName.EndsWith('/')){continue}
            $compression=if($entry.FullName -eq 'Frost1211.zip'){[IO.Compression.CompressionLevel]::NoCompression}else{[IO.Compression.CompressionLevel]::Fastest}
            $target=$new.CreateEntry($entry.FullName,$compression)
            $target.LastWriteTime=$releaseTimestamp
            $inputStream=$entry.Open();$outputStream=$target.Open()
            try {$inputStream.CopyTo($outputStream)} finally {$inputStream.Dispose();$outputStream.Dispose()}
        }
    }finally{$old.Dispose();$new.Dispose()}
    $z=[IO.Compression.ZipFile]::OpenRead($dest)
    try {
        foreach($name in $names){if((Entry-Hash $z "$path$name") -ne (Get-FileHash "$Jars/$name").Hash){throw "Pack JAR mismatch: $name"}}
        if($isServer -and (Entry-Hash $z 'Frost1211.zip') -ne (Read-Entry $z 'world.sha256').Trim()){throw 'Clean world mismatch'}
        if($isServer -and (Read-Entry $z 'server.ps1') -match '(?i)skillsPreview|previewTrace|online-mode=false|frost\.trust\.test|test-fixture'){throw 'Test launch flag shipped'}
        if(@($z.Entries.FullName|Group-Object|Where-Object Count -gt 1).Count){throw 'Duplicate zip entries'}
    }finally{$z.Dispose()}
}
$dist=@(Get-ChildItem "$Out/$prefix-*" -File | Sort-Object Name)
$manifest=[ordered]@{
 version='0.9.6';minecraft='1.21.1';neoforge='21.1.268'
 base='v0.9.4';world=[ordered]@{width=5500;depth=5500;luckyBlocks=3015;archiveSha256=$world}
 artifacts=@($dist | ForEach-Object {[ordered]@{file=$_.Name;bytes=$_.Length;sha256=(Get-FileHash $_.FullName).Hash}})
 firstPartyMods=@($names | ForEach-Object {[ordered]@{file=$_;sha256=$verified[$_]}})
 serverModLock=$lock
}
$manifestPath="$Out/FrostWar-0.9.6-manifest.json"
[IO.File]::WriteAllText($manifestPath,(ConvertTo-Json $manifest -Depth 20)+"`n",$utf)
@($dist)+@(Get-Item $manifestPath) | ForEach-Object {"$((Get-FileHash $_.FullName).Hash)  $($_.Name)"} | Set-Content "$Out/SHA256SUMS.txt" -Encoding ascii
Get-Content "$Out/SHA256SUMS.txt"
