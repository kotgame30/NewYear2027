$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$instance="lobby-"+[guid]::NewGuid().ToString('N')
$folder=Join-Path $root "build/map-$instance"
New-Item -ItemType Directory "$folder/plugins/NewYearGate" | Out-Null
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterCity.zip",$folder)
Copy-Item "$root/map/release/route-grid.bin","$PSScriptRoot/pilot-route.tsv" $folder
Copy-Item "$root/visual/03-city/config.yml" "$folder/plugins/NewYearGate"
& "$PSScriptRoot/map/run.ps1" lobby $instance -CenterX 1680 -CenterZ -1576 -GameJar "$PSScriptRoot/NewYearGate-city.jar"
if($LASTEXITCODE){throw "Audit failed"}
Copy-Item "$folder/city-exits.tsv","$folder/VERIFY-city.txt","$folder/quest-route.tsv","$folder/lucky-walks.tsv" "$PSScriptRoot/logs"


