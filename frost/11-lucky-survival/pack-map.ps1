param([Parameter(Mandatory=$true)][string]$RunDirectory)
$ErrorActionPreference='Stop'
$runs=(Resolve-Path "$PSScriptRoot/runs").Path.TrimEnd('\') + '\'
$run=(Resolve-Path -LiteralPath $RunDirectory).Path
if(!$run.StartsWith($runs,[StringComparison]::OrdinalIgnoreCase) -or (Split-Path -Parent $run) -ne $runs.TrimEnd('\')){
    throw 'Package only a stopped test run inside this project'
}
$world="$run/WinterSurvival"
$manifest="$world/lucky-sites.tsv"
$rows=@(Import-Csv -LiteralPath $manifest -Delimiter ([char]9))
if($rows.Count -lt 250 -or $rows.Count -gt 350){throw 'Map manifest does not contain 250–350 points'}
foreach($name in 'playerdata','stats','advancements'){
    $folder="$world/$name"
    if((Test-Path -LiteralPath $folder) -and (Get-ChildItem -LiteralPath $folder -Force | Select-Object -First 1)){
        throw 'Map run contains player data'
    }
}
$out="$PSScriptRoot/WinterSurvival.zip"
if(Test-Path -LiteralPath $out){throw 'Prior export exists'}
$stage=(New-Item -ItemType Directory "$runs/export-$([guid]::NewGuid().ToString('N'))").FullName
$copy=(New-Item -ItemType Directory "$stage/WinterSurvival").FullName
foreach($name in 'region','entities','poi','data','DIM-1','DIM1','serverconfig','datapacks','level.dat','lucky-sites.tsv'){
    $source="$world/$name"
    if(Test-Path -LiteralPath $source){Copy-Item -LiteralPath $source -Destination $copy -Recurse}
}
Add-Type -AssemblyName System.IO.Compression.FileSystem
[IO.Compression.ZipFile]::CreateFromDirectory($copy,$out,[IO.Compression.CompressionLevel]::Fastest,$true)
Copy-Item -LiteralPath $manifest -Destination "$PSScriptRoot/lucky-sites.tsv"
Get-FileHash "$PSScriptRoot/LuckyGroundwork.jar",$out,"$PSScriptRoot/lucky-sites.tsv" |
    ForEach-Object {$_.Hash+"  "+(Split-Path $_.Path -Leaf)} | Set-Content "$PSScriptRoot/SHA256SUMS.txt"
