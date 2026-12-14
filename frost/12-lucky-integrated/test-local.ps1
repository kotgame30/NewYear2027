param(
    [ValidateSet(3,6)][int]$Players=3,
    [switch]$Routes,
    [switch]$Map,
    [ValidateSet('','raid','interruptions','automatic','spread','exploration','cold','warm','winter','rotation','wild','plus','firework','quiet','privacy')][string]$Focus='',
    [string]$JdkDirectory="$PSScriptRoot/../../../jdk-21.0.13.1+2",
    [string]$VendorDirectory="$PSScriptRoot/../11-lucky-survival/vendor-local",
    [string]$LibrariesDirectory="$PSScriptRoot/../11-lucky-survival/neoforge-preview/libraries",
    [string]$ClientDirectory="$PSScriptRoot/../11-lucky-survival/neoforge-client"
)
$ErrorActionPreference='Stop'
$java=(Resolve-Path -LiteralPath "$JdkDirectory/bin/java.exe").Path
$prepared=& "$PSScriptRoot/preview-neoforge.ps1" -PrepareOnly -WithGuns:($Focus -eq 'plus') -JavaExe $java -VendorDirectory $VendorDirectory -LibrariesDirectory $LibrariesDirectory
$folder=$prepared[-2]
Write-Output ("LUCKY TEST JAR SHA256 "+(Get-FileHash "$folder/mods/LuckyGroundwork.jar").Hash)
if($Map -or $Routes){
    & "$PSScriptRoot/build.ps1" -Probe -JdkDirectory $JdkDirectory -VendorDirectory $VendorDirectory -LibrariesDirectory "$folder/libraries"
    Copy-Item "$PSScriptRoot/runs/lucky-probe.jar" "$folder/mods"
    if($Routes){
        & node "$PSScriptRoot/probe/run.cjs" $folder $java mapcheck routes
        if($LASTEXITCODE){throw "Route probe failed. Stopped fixture retained at $folder"}
        return
    }
    & node "$PSScriptRoot/probe/run.cjs" $folder $java mapcheck
}elseif($Focus -in @('exploration','cold','warm','winter','rotation','wild','plus','firework','quiet','privacy')){
    & node "$PSScriptRoot/probe/integrated.cjs" $folder $java '-' $Players $Focus
}else{
    $profiles=(Resolve-Path -LiteralPath $ClientDirectory).Path
    & "$PSScriptRoot/probe/build-client.ps1" -Output "$folder/lucky-client-probe.jar" -JdkDirectory $JdkDirectory -ClientDirectory $profiles -LibrariesDirectory "$folder/libraries"
    & node "$PSScriptRoot/probe/integrated.cjs" $folder $java $profiles $Players $Focus
}
if($LASTEXITCODE){throw "Probe failed. Stopped fixture retained at $folder"}
