param([ValidateSet("probe","normal","client","group","map","mapcheck")][string]$Mode="probe")
$ErrorActionPreference='Stop'
$runtime=(Resolve-Path "$PSScriptRoot/../../..").Path
$java="$runtime/jdk-21.0.13.1+2/bin/java.exe"
$cache="$PSScriptRoot/neoforge-preview"
$folder=(New-Item -ItemType Directory "$PSScriptRoot/runs/check-$Mode-$([guid]::NewGuid().ToString('N'))").FullName
Copy-Item -LiteralPath "$cache/libraries" -Destination $folder -Recurse
$mods=(New-Item -ItemType Directory "$folder/mods").FullName
Copy-Item -LiteralPath "$PSScriptRoot/vendor-local/lucky-block-neoforge-1.21.6-13.0.jar","$PSScriptRoot/vendor-local/kotlinforforge-5.12.0-all.jar" -Destination $mods
if($Mode -in 'probe','mapcheck'){
    Copy-Item -LiteralPath "$PSScriptRoot/runs/lucky-probe.jar" -Destination $mods
}
if($Mode -in 'map','mapcheck','group'){
    Copy-Item -LiteralPath "$PSScriptRoot/LuckyGroundwork.jar" -Destination $mods
}
if($Mode -in 'mapcheck','group'){
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    [IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterSurvival.zip",$folder)
}
Write-Output $folder
& node "$PSScriptRoot/probe/run.cjs" $folder $java $Mode "$PSScriptRoot/neoforge-client"
exit $LASTEXITCODE
