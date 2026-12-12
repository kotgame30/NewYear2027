$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$instance="market-"+[guid]::NewGuid().ToString('N')
$folder=Join-Path $root "build/map-$instance"
New-Item -ItemType Directory "$folder/plugins/NewYearGate" | Out-Null
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterStreet.zip",$folder)
Copy-Item "$root/map/release/route-grid.bin","$PSScriptRoot/pilot-route.tsv" $folder
Copy-Item "$root/visual/01-baseline/config.yml" "$folder/plugins/NewYearGate"
& "$root/map/run.ps1" market $instance -CenterX 1680 -CenterZ -1576 -GameJar "$PSScriptRoot/NewYearGate-demo.jar" -QuestProbe "$root/build/quest-probe-deps/node_modules" -QuestScenario lucky
exit $LASTEXITCODE

