param([ValidateSet("rejoin","winter","tree","events","lucky","raids","snowballs","finale","bunker","mafia")][string]$case)
$mode=switch($case) {
    "winter" {"lobby"}
    "bunker" {"bunker"}
    "mafia" {"bunker"}
    default {"market"}
}
$runner=if($case -in "rejoin","tree","winter","lucky"){"$PSScriptRoot/map/run.ps1"}else{"$PSScriptRoot/../../map/run.ps1"}
$ErrorActionPreference='Stop'
$root=(Resolve-Path "$PSScriptRoot/../..").Path
$instance=$mode+"-"+[guid]::NewGuid().ToString('N')
$folder=Join-Path $root "build/map-$instance"
New-Item -ItemType Directory "$folder/plugins/NewYearGate" | Out-Null
[IO.Compression.ZipFile]::ExtractToDirectory("$PSScriptRoot/WinterCity.zip",$folder)
Copy-Item "$root/map/release/route-grid.bin","$PSScriptRoot/pilot-route.tsv" $folder
Copy-Item "$root/visual/04-signals/config.yml" "$folder/plugins/NewYearGate"
& $runner $mode $instance -CenterX 1680 -CenterZ -1576 -GameJar "$PSScriptRoot/NewYearGate-signals.jar" -QuestProbe "$root/build/quest-probe-deps/node_modules" -QuestScenario $case
exit $LASTEXITCODE





