param([Parameter(Mandatory)][string]$Baseline,[Parameter(Mandatory)][string]$Jars,[Parameter(Mandatory)][string]$Out,[Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$AtlasSha256,[Parameter(Mandatory)][ValidatePattern('^[0-9A-Fa-f]{64}$')][string]$GroundworkSha256)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.9.4-Trust'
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
            @("groundwork/TrustCampaign.class","groundwork/TrustMenu.class","groundwork/ui/TrustScreen.class","groundwork/QuestBridge.class")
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
foreach($type in 'Server-Setup.zip','Guest.mrpack'){
    $isServer=$type -eq 'Server-Setup.zip'
    $source="$Baseline/FrostWar-0.9.3-Northern-Quests-$type"
    $expected=if($isServer){'A8B59A3CF28C6161F2EDCBF81D9A74D3E7206756DC37ABFDFBF7122A3F0E872D'}else{'129F19B1A5B310A9D64087874556BEA45188473C4F55656054B8C6C635C3E1D5'}
    if((Get-FileHash $source).Hash -ne $expected){throw "Unverified official 0.9.3 archive: $type"}
    $old=[IO.Compression.ZipFile]::OpenRead($source)
    $dest="$Out/$prefix-$type"
    $new=[IO.Compression.ZipFile]::Open($dest,'Create')
    try {
        $path=if($isServer){''}else{'overrides/mods/'}
        $skip=@($names | ForEach-Object {"$path$_"})
        if($isServer){
            $skip+=@('SHA256SUMS.txt','README.md')
            Add-Text $new 'SHA256SUMS.txt' ($hashes+"`n")
            Add-Text $new 'README.md' (Get-Content "$PSScriptRoot/README-Release-094.md" -Encoding UTF8 -Raw)
        }else{
            $skip+='modrinth.index.json'
            $meta=Read-Entry $old 'modrinth.index.json' | ConvertFrom-Json
            $meta.versionId='0.9.4';$meta.name='FROST WAR: Trial of Trust';$meta.summary='Six-player Trial of Trust, Northern Atlas, and the 5500-block winter map.'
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
Get-ChildItem "$Out/$prefix-*" -File | Sort-Object Name | ForEach-Object {"$((Get-FileHash $_.FullName).Hash)  $($_.Name)"} | Set-Content "$Out/SHA256SUMS.txt" -Encoding ascii
Get-Content "$Out/SHA256SUMS.txt"
