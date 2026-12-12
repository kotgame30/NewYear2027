param([ValidateSet("places","bases","contracts","phases","economy","manual","panel")][string]$case="contracts")
$ErrorActionPreference="Stop"
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$mode=if($case -eq "quest"){"quest"}elseif($case -in "lucky","tactics"){"market"}else{"lobby"}
$instance="$mode-bases-"+[guid]::NewGuid().ToString("N")
$folder=Join-Path $root "build/map-$instance"
if(Test-Path -LiteralPath $folder){throw "Existing fixture"}
New-Item -ItemType Directory $folder|Out-Null
$folder|Add-Content "$PSScriptRoot/logs/created.txt"
New-Item -ItemType Directory "$folder/plugins/NewYearGate"|Out-Null
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterCity.zip",$folder)
Copy-Item "$root/map/release/route-grid.bin","$PSScriptRoot/pilot-route.tsv" $folder
Copy-Item "$PSScriptRoot/config.yml" "$folder/plugins/NewYearGate"
$runner=if($case -eq "panel"){"$root/map/run.ps1"}else{"$PSScriptRoot/map/run.ps1"}
& $runner $mode $instance -CenterX 1680 -CenterZ -1576 -GameJar "$PSScriptRoot/NewYearGate-bases.jar" -QuestProbe "$root/build/quest-probe-deps/node_modules" -QuestScenario $case
exit $LASTEXITCODE





