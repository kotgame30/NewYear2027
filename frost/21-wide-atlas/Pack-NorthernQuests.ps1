param([Parameter(Mandatory)][string]$Baseline,[Parameter(Mandatory)][string]$Jars,[Parameter(Mandatory)][string]$Out)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.9.3-Northern-Quests'
New-Item $Out -ItemType Directory -Force | Out-Null
$releaseTimestamp=[DateTimeOffset]::new(2000,1,1,0,0,0,[TimeSpan]::Zero)
$verified=@{
    'LuckyGroundwork.jar'='C7095D8C95E6C2985FEF3EEF5B588207F392D73E25B04284A5610990FA58E555'
    'FrostNorthernAtlas.jar'='51AAD69096D576A13BC249AC8C32F6E85FAA7635DB24D2939036A2CD68E4571C'
}
foreach($name in $verified.Keys){
    $path="$Jars/$name"
    if((Get-FileHash $path).Hash -ne $verified[$name]){throw "Not the tested release JAR: $name"}
    $z=[IO.Compression.ZipFile]::OpenRead($path)
    try{
        if(@($z.Entries.FullName -match '(^|/)(AtlasQa|[A-Za-z0-9_]*Probe)\.class$|(^|/)(qa|test|playerdata)/').Count){throw "QA or private entries in $name"}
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
    $source="$Baseline/FrostWar-0.9.2-Northern-Skills-$type"
    $expected=if($isServer){'CD2E59E800767090001824845A96DBD6FF0B33666285EBD008E84A37C7DECEBA'}else{'1A50F81D9D4A10A662087C180A047C5F07343AF9BE0C49A852F41E1F49BAB784'}
    if((Get-FileHash $source).Hash -ne $expected){throw "Unverified official 0.9.2 archive: $type"}
    $old=[IO.Compression.ZipFile]::OpenRead($source)
    $dest="$Out/$prefix-$type"
    $new=[IO.Compression.ZipFile]::Open($dest,'Create')
    try {
        $path=if($isServer){''}else{'overrides/mods/'}
        $skip=@($names | ForEach-Object {"$path$_"})
        if($isServer){
            $skip+=@('SHA256SUMS.txt','README.md')
            Add-Text $new 'SHA256SUMS.txt' ($hashes+"`n")
            Add-Text $new 'README.md' (Get-Content "$PSScriptRoot/README-Release-093.md" -Encoding UTF8 -Raw)
        }else{
            $skip+='modrinth.index.json'
            $meta=Read-Entry $old 'modrinth.index.json' | ConvertFrom-Json
            $meta.versionId='0.9.3';$meta.name='FROST WAR: Northern Quests';$meta.summary='Northern Atlas with eight quests, NPC dossiers, and an illustrated 5500-block winter map.'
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
        if($isServer -and (Read-Entry $z 'server.ps1') -match '(?i)skillsPreview|previewTrace|online-mode=false'){throw 'Test launch flag shipped'}
        if(@($z.Entries.FullName|Group-Object|Where-Object Count -gt 1).Count){throw 'Duplicate zip entries'}
    }finally{$z.Dispose()}
}
Get-ChildItem "$Out/$prefix-*" -File | Sort-Object Name | ForEach-Object {"$((Get-FileHash $_.FullName).Hash)  $($_.Name)"} | Set-Content "$Out/SHA256SUMS.txt" -Encoding ascii
Get-Content "$Out/SHA256SUMS.txt"
