$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$instance="lobby-"+[guid]::NewGuid().ToString('N')
$folder=Join-Path $root "build/map-$instance"
New-Item -ItemType Directory "$folder/plugins/NewYearGate" | Out-Null
[IO.Compression.ZipFile]::ExtractToDirectory("$root/visual/02-demo/WinterStreet.zip",$folder)
Copy-Item "$root/map/release/route-grid.bin" $folder
Copy-Item "$root/visual/03-city/config.yml" "$folder/plugins/NewYearGate"
New-Item "$folder/paint.flag" -ItemType File | Out-Null
& "$PSScriptRoot/map/run.ps1" lobby $instance -CenterX 1680 -CenterZ -1576 -GameJar "$root/visual/02-demo/NewYearGate-demo.jar"
if($LASTEXITCODE){throw 'Map patch failed'}
Copy-Item "$folder/changes.tsv","$folder/pilot-route.tsv" $PSScriptRoot

