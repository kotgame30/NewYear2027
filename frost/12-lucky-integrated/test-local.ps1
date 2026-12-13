param([ValidateSet(3,6)][int]$Players=3,[switch]$Map,[ValidateSet('','raid','interruptions','automatic')][string]$Focus='')
$ErrorActionPreference='Stop'
$runtime=(Resolve-Path "$PSScriptRoot/../../..").Path
$java="$runtime/jdk-21.0.13.1+2/bin/java.exe"
$profiles=(Resolve-Path "$PSScriptRoot/../11-lucky-survival/neoforge-client").Path
$prepared=& "$PSScriptRoot/preview-neoforge.ps1" -PrepareOnly
$folder=$prepared[0]
Write-Output ("LUCKY TEST JAR SHA256 "+(Get-FileHash "$folder/mods/LuckyGroundwork.jar").Hash)
if($Map){
    & "$PSScriptRoot/build.ps1" -Probe
    Copy-Item "$PSScriptRoot/runs/lucky-probe.jar" "$folder/mods"
    & node "$PSScriptRoot/probe/run.cjs" $folder $java mapcheck
}else{
    & "$PSScriptRoot/probe/build-client.ps1" -Output "$folder/lucky-client-probe.jar"
    & node "$PSScriptRoot/probe/integrated.cjs" $folder $java $profiles $Players $Focus
}
if($LASTEXITCODE){throw "Probe failed. Stopped fixture retained at $folder"}
