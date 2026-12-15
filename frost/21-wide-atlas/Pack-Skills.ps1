param([Parameter(Mandatory)][string]$Baseline,[Parameter(Mandatory)][string]$Jars,[Parameter(Mandatory)][string]$Out)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.IO.Compression.FileSystem
$utf=[Text.UTF8Encoding]::new($false)
$prefix='FrostWar-0.9.2-Northern-Skills'
New-Item $Out -ItemType Directory -Force | Out-Null
$names=@('LuckyGroundwork.jar','FrostNorthernAtlas.jar')
$hashes=($names | ForEach-Object {"$((Get-FileHash "$Jars/$_").Hash)  $_"}) -join "`n"
function Read-Entry($zip,$name){
    $reader=[IO.StreamReader]::new($zip.GetEntry($name).Open())
    try {$reader.ReadToEnd()} finally {$reader.Dispose()}
}
function Add-Text($zip,$name,$text){
    $writer=[IO.StreamWriter]::new($zip.CreateEntry($name).Open(),$utf)
    try {$writer.Write($text)} finally {$writer.Dispose()}
}
function Entry-Hash($zip,$name){
    $stream=$zip.GetEntry($name).Open()
    try {(Get-FileHash -InputStream $stream).Hash} finally {$stream.Dispose()}
}
foreach($type in 'Server-Setup.zip','Guest.mrpack'){
    $isServer=$type -eq 'Server-Setup.zip'
    $source="$Baseline/FrostWar-0.9.1-Northern-Atlas-$type"
    $expected=if($isServer){'919F442F4B6C9B0F7BFAF97EFA92748128C94DBADB512759D7CAEC6D1A9C97E4'}else{'185A07120044D17436A4DBC0DD30C21F1258F341A146C3C1614B29D72A2575C9'}
    if((Get-FileHash $source).Hash -ne $expected){throw "Unverified official 0.9.1 archive: $type"}
    $old=[IO.Compression.ZipFile]::OpenRead($source)
    $dest="$Out/$prefix-$type"
    $new=[IO.Compression.ZipFile]::Open($dest,'Create')
    try {
        $path=if($isServer){''}else{'overrides/mods/'}
        $skip=@($names | ForEach-Object {"$path$_"})
        if($isServer){
            $skip+=@('SHA256SUMS.txt','README.md')
            Add-Text $new 'SHA256SUMS.txt' ($hashes+"`n")
            Add-Text $new 'README.md' (Get-Content "$PSScriptRoot/README.md" -Encoding UTF8 -Raw)
        }else{
            $skip+='modrinth.index.json'
            $meta=Read-Entry $old 'modrinth.index.json' | ConvertFrom-Json
            $meta.versionId='0.9.2';$meta.name='FROST WAR: Northern Skills';$meta.summary='Northern Atlas with 16 skills for the 5500-block winter map.'
            Add-Text $new 'modrinth.index.json' ($meta | ConvertTo-Json -Depth 50)
        }
        foreach($name in $names){
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($new,"$Jars/$name","$path$name",[IO.Compression.CompressionLevel]::NoCompression)|Out-Null
        }
        foreach($entry in $old.Entries){
            if($entry.FullName -in $skip -or $entry.FullName.EndsWith('/')){continue}
            $compression=if($entry.FullName -eq 'Frost1211.zip'){[IO.Compression.CompressionLevel]::NoCompression}else{[IO.Compression.CompressionLevel]::Fastest}
            $target=$new.CreateEntry($entry.FullName,$compression)
            $inputStream=$entry.Open();$outputStream=$target.Open()
            try {$inputStream.CopyTo($outputStream)} finally {$inputStream.Dispose();$outputStream.Dispose()}
        }
    }finally{$old.Dispose();$new.Dispose()}
    $z=[IO.Compression.ZipFile]::OpenRead($dest)
    try {
        foreach($name in $names){if((Entry-Hash $z "$path$name") -ne (Get-FileHash "$Jars/$name").Hash){throw "Pack JAR mismatch: $name"}}
        if($isServer -and (Entry-Hash $z 'Frost1211.zip') -ne (Read-Entry $z 'world.sha256').Trim()){throw 'Clean world mismatch'}
        if($isServer -and (Read-Entry $z 'server.ps1') -match 'skillsPreview'){throw 'Test launch flag shipped'}
        if(@($z.Entries.FullName|Group-Object|Where-Object Count -gt 1).Count){throw 'Duplicate zip entries'}
    }finally{$z.Dispose()}
}
Get-ChildItem "$Out/$prefix-*" -File | Sort-Object Name | ForEach-Object {"$((Get-FileHash $_.FullName).Hash)  $($_.Name)"} | Set-Content "$Out/SHA256SUMS.txt" -Encoding ascii
Get-Content "$Out/SHA256SUMS.txt"
