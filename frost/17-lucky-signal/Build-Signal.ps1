param(
    [Parameter(Mandatory)][string]$JdkDirectory,
    [Parameter(Mandatory)][string]$LibrariesDirectory,
    [Parameter(Mandatory)][string]$ClientDirectory,
    [Parameter(Mandatory)][string]$GeckoLibJar,
    [Parameter(Mandatory)][string]$OutputDirectory,
    [switch]$CheckRules
)
$ErrorActionPreference='Stop'
$base=(Resolve-Path "$PSScriptRoot/../13-frost-1211").Path
$overlay=(Resolve-Path "$PSScriptRoot/../16-yeti-and-crow/overlay").Path
$work=(New-Item -ItemType Directory (Join-Path ([IO.Path]::GetTempPath()) ('frost-signal-'+[Guid]::NewGuid().ToString('N')))).FullName
# Use the exact source order of Build-YetiAndCrow. Only patch a fresh copy.
Copy-Item -LiteralPath "$base/groundwork","$base/probe" -Destination $work -Recurse
Copy-Item -Path "$overlay/*" -Destination $work -Recurse -Force
Copy-Item -Path "$PSScriptRoot/groundwork/*.java" -Destination "$work/groundwork"
# Git for Windows can check out both the sources and the patch with CRLF.
foreach($path in @("$PSScriptRoot/hooks.patch") + @(Get-ChildItem "$work/groundwork/*" -File -Include '*.java','*.properties','*.toml','*.json' | ForEach-Object FullName)){
    $file=if($path -like '*.patch'){"$work/hooks.patch"}else{$path}
    [IO.File]::WriteAllText($file,[IO.File]::ReadAllText($path).Replace("`r`n","`n"))
}
& git -C $work apply --no-index --whitespace=error hooks.patch
if($LASTEXITCODE){throw 'Stage 13/16 source mismatch. Review hooks.patch.'}
& "$work/build.ps1" -JdkDirectory $JdkDirectory -LibrariesDirectory $LibrariesDirectory -OutputDirectory $OutputDirectory -ClientDirectory $ClientDirectory -GeckoLibJar $GeckoLibJar -CheckRules:$CheckRules
if ($CheckRules) {
    $bin=(Resolve-Path "$JdkDirectory/bin").Path
    & "$bin/javac.exe" --release 21 -encoding UTF-8 -proc:none -d "$work/check" "$work/groundwork/SignalRound.java" "$work/groundwork/LuckyTable.java" "$PSScriptRoot/probe/SignalCheck.java"
    if($LASTEXITCODE){throw 'Signal check compile failed'}
    & "$bin/java.exe" -ea -cp "$work/check" groundwork.SignalCheck "$work/groundwork/lucky-integrated.properties" "$base/groundwork/lucky-integrated.properties"
    if($LASTEXITCODE){throw 'Signal check failed'}
}
