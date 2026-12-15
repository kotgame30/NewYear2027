param(
 [Parameter(Mandatory)][string]$JdkDirectory,
 [Parameter(Mandatory)][string]$LibrariesDirectory,
 [Parameter(Mandatory)][string]$ClientDirectory,
 [Parameter(Mandatory)][string]$GeckoLibJar,
 [Parameter(Mandatory)][string]$OutputDirectory
)
$ErrorActionPreference='Stop'
$jdk=(Resolve-Path -LiteralPath $JdkDirectory).Path
$libs=(Resolve-Path -LiteralPath $LibrariesDirectory).Path
$client=(Resolve-Path -LiteralPath $ClientDirectory).Path
$gecko=(Resolve-Path -LiteralPath $GeckoLibJar).Path
$dest=(New-Item -ItemType Directory -Force $OutputDirectory).FullName
$work=(New-Item -ItemType Directory (Join-Path ([IO.Path]::GetTempPath()) ('frost-yeti-crow-build-'+[Guid]::NewGuid().ToString('N')))).FullName
Copy-Item -LiteralPath "$PSScriptRoot/../13-frost-1211/groundwork" -Destination $work -Recurse
Get-ChildItem -LiteralPath "$PSScriptRoot/overlay" -Recurse -File | ForEach-Object {
 $tail=$_.FullName.Substring((Resolve-Path "$PSScriptRoot/overlay").Path.Length+1)
 $target=Join-Path $work $tail
 New-Item -ItemType Directory -Force (Split-Path $target) | Out-Null
 Copy-Item -LiteralPath $_.FullName -Destination $target -Force
}
& "$work/build.ps1" -JdkDirectory $jdk -LibrariesDirectory $libs -OutputDirectory $dest -ClientDirectory $client -GeckoLibJar $gecko