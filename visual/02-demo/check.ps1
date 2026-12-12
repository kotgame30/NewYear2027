$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$base=[IO.Compression.ZipFile]::OpenRead("$root/visual/01-baseline/NewYearGate.jar")
$demo=[IO.Compression.ZipFile]::OpenRead("$PSScriptRoot/NewYearGate-demo.jar")
try {
    foreach($e in $base.Entries | Where-Object Name){
        $other=$demo.GetEntry($e.FullName)
        if(!$other){throw $e.FullName}
        if((Get-FileHash -InputStream $e.Open()).Hash -ne (Get-FileHash -InputStream $other.Open()).Hash){
            if($e.FullName -notmatch '^ny/(GatePlugin|InteractiveMarkers)(\$.*)?\.class$'){throw $e.FullName}
            "Overlay $($e.FullName)"
        }
    }
    'PASS baseline gameplay classes preserved'
} finally {$base.Dispose();$demo.Dispose()}
[xml]$comparison=Get-Content "$PSScriptRoot/comparison.svg" -Raw
$pack=[IO.Compression.ZipFile]::OpenRead("$PSScriptRoot/WinterIcons.zip")
try {
    foreach($entry in $pack.Entries){
        $stream=$entry.Open()
        if($entry.Name.EndsWith('.png')){
            $image=[Drawing.Bitmap]::new($stream)
            if($image.Width -ne 16 -or $image.Height -ne 16){throw $entry.Name}
            $image.Dispose()
        } else {
            $reader=[IO.StreamReader]::new($stream)
            $null=ConvertFrom-Json $reader.ReadToEnd()
            $reader.Dispose()
        }
        $stream.Dispose()
    }
    if($pack.Entries.Count -ne 10){throw 'ZIP layout'}
    'PASS 3 decoded PNG 16x16, 6 model/item JSON and metadata, comparison SVG'
} finally {$pack.Dispose()}
foreach($name in 'walk','lucky','repeat'){
    $fixture=Get-Content "$PSScriptRoot/logs/$name.log" -Tail 1
    if((Get-FileHash "$fixture/plugins/NewYearGate.jar").Hash -ne (Get-FileHash "$PSScriptRoot/NewYearGate-demo.jar").Hash){throw $name}
    Get-Content "$fixture/logs/latest.log" | Select-String 'Loading Paper 1.21.11-132|Starting Minecraft server on 127.0.0.1|Enabling NewYearGate|Stopping server' | ForEach-Object {$_.Line}
}

